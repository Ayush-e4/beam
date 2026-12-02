// Files between the real web app and the phone app's engine (`browser_files_peer`), the way
// people will move them: after pairing through the signaling service, the user drops a file
// on the Files screen (the phone accepts it), then another (the phone declines it), then a big
// one they cancel part way (the phone sees it cancelled). The phone then offers a file; the
// user receives it and saves it (as a download, the path every browser has). The clipboard
// link keeps working alongside.
// Usage (tools/web-app-test.sh runs it):
//   node files.e2e.mjs <web/dist built for the signaling service> <browser_files_peer> <ws://signaling>
import { createHash, randomBytes } from 'node:crypto';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';

import { launchBrowser, newContext } from '../../core/beam-web/e2e/browser.mjs';
import { check, offered, startPeer } from '../../core/beam-web/e2e/harness.mjs';

import { serve } from './serve.mjs';
import { needsWebTransport } from './webtransport.mjs';

const [dist, peerBin, signaling] = process.argv.slice(2);
const STEP_MS = 30_000;
const MIB = 1024 * 1024;
const sha256 = (bytes) => createHash('sha256').update(bytes).digest('hex');

/** Posts `hex` (the sealed offer) in the signaling room, as the phone app does. */
async function postInRoom(room, hex) {
    const socket = new WebSocket(`${signaling}/rooms/${room}`);
    socket.binaryType = 'arraybuffer';
    await new Promise((resolve, reject) => {
        socket.addEventListener('open', resolve);
        socket.addEventListener('error', () => reject(new Error('could not join the room')));
    });
    socket.send(Uint8Array.from(hex.match(/../g), (pair) => parseInt(pair, 16)));
    return socket;
}

/** Pairs the app with the peer and opens the beam, naming the phone "Desk phone". */
async function pair(page, peer) {
    const code = page.locator('svg[data-invite]');
    await code.waitFor({ timeout: STEP_MS });
    const socket = await postInRoom(await code.getAttribute('data-room'), await offered(peer));
    await page.getByRole('textbox', { name: 'Name this phone' }).fill('Desk phone');
    await page.getByRole('button', { name: 'Open the beam' }).click();
    await page.getByRole('region', { name: 'Beamline' }).waitFor({ timeout: STEP_MS });
    await peer.line('LINKED', STEP_MS);
    return socket;
}

const dir = await mkdtemp(path.join(tmpdir(), 'beam-app-files-'));
const server = await serve(path.resolve(dist));
const browser = await launchBrowser();
try {
    const accepted = randomBytes(5 * MIB);
    const fromPhone = randomBytes(2 * MIB);
    await mkdir(path.join(dir, 'inbox'));
    const picks = {
        accepted: path.join(dir, 'report.bin'),
        declined: path.join(dir, 'skip.txt'),
        cancelled: path.join(dir, 'too-big.bin'),
    };
    await writeFile(picks.accepted, accepted);
    await writeFile(picks.declined, 'not wanted');
    await writeFile(picks.cancelled, randomBytes(64 * MIB));
    const toSend = path.join(dir, 'from-phone.bin');
    await writeFile(toSend, fromPhone);

    const context = await newContext(browser, { acceptDownloads: true });
    // No pickers, so saving takes the download path every browser has.
    await context.addInitScript(() => {
        delete window.showSaveFilePicker;
        delete window.showDirectoryPicker;
    });
    const page = await context.newPage();
    page.on('pageerror', (error) => console.error('page error:', error));
    await page.goto(server.url);
    await needsWebTransport(page);
    const code = page.locator('svg[data-invite]');
    await code.waitFor({ timeout: STEP_MS });
    const invite = await code.getAttribute('data-invite');

    process.env.BEAM_PEER_CANCEL = '1'; // the peer receives the third offer slowly
    const peer = startPeer(peerBin, [invite, path.join(dir, 'inbox'), toSend]);
    let socket;
    try {
        socket = await pair(page, peer);
        await page.evaluate(() => (window.location.hash = '#/files'));
        const picker = page.locator('input[type=file]');

        await picker.setInputFiles(picks.accepted);
        await peer.line('OFFERED ', STEP_MS);
        await peer.line('RECEIVED files=1', STEP_MS);
        await page.getByText(/^Sent · .* · delivered to Desk phone$/).waitFor({ timeout: STEP_MS });
        const saved = await readFile(path.join(dir, 'inbox', 'report.bin'));
        check(sha256(saved) === sha256(accepted), 'a dropped file reaches the phone intact');

        await picker.setInputFiles(picks.declined);
        await peer.line('DECLINED files=1', STEP_MS);
        await page.getByText('Not sent · Desk phone said no').waitFor({ timeout: STEP_MS });
        check(true, 'the app shows when the phone says no');

        await picker.setInputFiles(picks.cancelled);
        const moving = page.getByRole('progressbar', { name: /too-big\.bin/ });
        await moving.waitFor({ timeout: STEP_MS });
        await page.waitForFunction(
            () =>
                Number(
                    document.querySelector('[role=progressbar]')?.getAttribute('aria-valuenow'),
                ) > 0,
            undefined,
            { timeout: STEP_MS },
        );
        await page.getByRole('button', { name: 'Cancel' }).first().click();
        await page.getByText(/^Cancelled · /).waitFor({ timeout: STEP_MS });
        check(
            (await peer.line('CANCELLED ', STEP_MS)) === 'files=1',
            'cancelling stops the phone too',
        );

        await page.getByRole('button', { name: /^Receive 1 item/ }).click({ timeout: STEP_MS });
        await peer.line('SENT Delivered', STEP_MS);
        const save = page.getByRole('button', { name: 'Save from-phone.bin' });
        await save.waitFor({ timeout: STEP_MS });

        await page.evaluate(() => (window.location.hash = '#/clipboard'));
        await page.getByRole('textbox', { name: 'Send to Desk phone' }).fill('still linked');
        await page.getByRole('button', { name: 'Beam it' }).click();
        check(
            (await peer.line('CLIP ', STEP_MS)) === 'text=still linked',
            'the clipboard still works',
        );

        // A reload ends the link; the received file waits in OPFS, not copied anywhere else.
        await page.reload();
        await peer.line('ENDED ', 60_000);
        check((await peer.exited) === 0, 'the phone engine exited cleanly');
        await page.evaluate(() => (window.location.hash = '#/files'));
        await save.waitFor({ timeout: STEP_MS });
        const [download] = await Promise.all([page.waitForEvent('download'), save.click()]);
        const got = await readFile(await download.path());
        check(
            download.suggestedFilename() === 'from-phone.bin' && sha256(got) === sha256(fromPhone),
            'a file from the phone comes back after a reload and is saved intact',
        );
        await page.getByText(/^Received · .* · saved$/).waitFor({ timeout: STEP_MS });
        check(true, 'the app shows it saved');

        // Saved: after the next reload it is gone from the screen and from OPFS.
        await page.reload();
        await page.evaluate(() => (window.location.hash = '#/files'));
        await page.waitForFunction(
            async () => {
                const root = await navigator.storage.getDirectory();
                const receiving = await root.getDirectoryHandle('beam-receiving');
                for await (const _ of receiving.keys()) {
                    return false;
                }
                return true;
            },
            undefined,
            { timeout: STEP_MS },
        );
        check(
            (await save.count()) === 0,
            'a saved file is not brought back, and leaves the browser’s storage',
        );
    } finally {
        socket?.close();
        peer.kill();
    }
} finally {
    await browser.close();
    server.close();
    await rm(dir, { recursive: true, force: true });
}
