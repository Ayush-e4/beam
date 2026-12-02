// Pairs the real web app with the phone app's engine (`browser_pairing_peer`), the way people
// will: the app shows a code, the "phone" scans it (reads its text off the page) and posts its
// sealed offer in the code's room on the signaling service (`signal/` under `wrangler dev`).
// The app connects, both show the same verification code, the user names the phone and opens
// the beam, and after a reload the app remembers the phone.
// Usage (tools/web-app-test.sh runs it):
//   node pairing.e2e.mjs <web/dist built for the signaling service> <browser_pairing_peer> <ws://signaling>
import path from 'node:path';

import { launchBrowser, newContext } from '../../core/beam-web/e2e/browser.mjs';
import { check, offered, startPeer } from '../../core/beam-web/e2e/harness.mjs';

import { serve } from './serve.mjs';
import { needsWebTransport } from './webtransport.mjs';

const [dist, peerBin, signaling] = process.argv.slice(2);
const STEP_MS = 30_000;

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

const server = await serve(path.resolve(dist));
const browser = await launchBrowser();
try {
    const context = await newContext(browser);
    const page = await context.newPage();
    page.on('pageerror', (error) => console.error('page error:', error));
    await page.goto(server.url);
    await needsWebTransport(page);

    const code = page.locator('svg[data-invite]');
    await code.waitFor({ timeout: STEP_MS });
    const invite = await code.getAttribute('data-invite');
    const room = await code.getAttribute('data-room');
    check(
        invite?.startsWith('BEAM') && /^[0-9a-f]+$/.test(room ?? ''),
        'the app shows a pairing code',
    );

    const peer = startPeer(peerBin, [invite]);
    let socket;
    try {
        await peer.line('PHONE key=');
        socket = await postInRoom(room, await offered(peer));

        await page.getByRole('heading', { name: 'Locked on.' }).waitFor({ timeout: STEP_MS });
        const [phoneCode] = (await peer.line('PAIRED code=')).split(' name=');
        const shown = await page.getByLabel(/^Verification code:/).textContent();
        check(shown === phoneCode, `the app and the phone show the same code (${phoneCode})`);
        const name = page.getByRole('textbox', { name: 'Name this phone' });
        check((await name.inputValue()) === 'Test phone', 'the app suggests the phone’s own name');

        await name.fill('Desk phone');
        await page.getByRole('button', { name: 'Open the beam' }).click();
        const beamline = page.getByRole('region', { name: 'Beamline' });
        await beamline.waitFor({ timeout: STEP_MS });
        check(
            (await beamline.textContent()).includes('Desk phone'),
            'the app trusts the phone by its new name',
        );

        await page.reload();
        await beamline.waitFor({ timeout: STEP_MS });
        check(
            (await beamline.textContent()).includes('Desk phone'),
            'after a reload the app remembers it',
        );
        check((await peer.exited) === 0, 'the phone engine exited cleanly');
    } finally {
        socket?.close();
        peer.kill();
    }
} finally {
    await browser.close();
    server.close();
}
