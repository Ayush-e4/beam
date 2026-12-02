// The real files test: the web app in headless Chromium on this Mac pairs with the Android
// app's code on a phone over Wi-Fi (BrowserFilesOnDeviceTest), through the signaling service
// running here (the phone reaches it through `adb reverse`). Through the app's screens the
// user sends a file the phone accepts, then one it declines, then receives and saves a file
// from the phone. Hashes logged on the phone (tag BeamE2E) prove each file arrived intact.
// tools/phone-files-test.sh runs it.
// Usage: node phone-files.e2e.mjs <web/dist built for the signaling service> <adb> <ws://signaling>
import { spawn } from 'node:child_process';
import { createHash, randomBytes } from 'node:crypto';
import { mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { createInterface } from 'node:readline';

import { launchBrowser, newContext } from '../../core/beam-web/e2e/browser.mjs';
import { check } from '../../core/beam-web/e2e/harness.mjs';

import { serve } from './serve.mjs';
import { needsWebTransport } from './webtransport.mjs';

const [dist, adb, signaling] = process.argv.slice(2);
const RUNNER = 'app.beam.core.test/androidx.test.runner.AndroidJUnitRunner';
const TEST = 'app.beam.core.clipboard.BrowserFilesOnDeviceTest';
const STEP_MS = 120_000;
const MIB = 1024 * 1024;
const sha256 = (bytes) => createHash('sha256').update(bytes).digest('hex');

// Waits for the phone test's next log line starting with `prefix` and returns the rest.
function phoneLog() {
    const logcat = spawn(adb, ['logcat', '-v', 'raw', '-s', 'BeamE2E:I'], {
        stdio: ['ignore', 'pipe', 'inherit'],
    });
    const lines = createInterface({ input: logcat.stdout })[Symbol.asyncIterator]();
    async function line(prefix, ms = STEP_MS) {
        const deadline = Date.now() + ms;
        while (Date.now() < deadline) {
            const { value, done } = await lines.next();
            if (done) break;
            if (value.startsWith(prefix)) return value.slice(prefix.length);
        }
        throw new Error(`phone: no "${prefix}" line`);
    }
    return { line, stop: () => logcat.kill() };
}

await new Promise((resolve) => spawn(adb, ['logcat', '-c']).on('exit', resolve));
const dir = await mkdtemp(path.join(tmpdir(), 'beam-phone-files-'));
const server = await serve(path.resolve(dist));
const browser = await launchBrowser();
const log = phoneLog();
try {
    const toPhone = randomBytes(8 * MIB);
    const picks = {
        accepted: path.join(dir, 'to-phone.bin'),
        declined: path.join(dir, 'skip.txt'),
    };
    await writeFile(picks.accepted, toPhone);
    await writeFile(picks.declined, 'not wanted');

    const context = await newContext(browser, { acceptDownloads: true });
    await context.addInitScript(() => {
        delete window.showSaveFilePicker; // save as a download, which the test can read
        delete window.showDirectoryPicker;
    });
    const page = await context.newPage();
    page.on('pageerror', (error) => console.error('page error:', error));
    await page.goto(server.url);
    await needsWebTransport(page);
    const shown = page.locator('svg[data-invite]');
    await shown.waitFor({ timeout: STEP_MS });
    const code = await shown.getAttribute('data-invite');

    const instrument = spawn(
        adb,
        [
            'shell',
            'am',
            'instrument',
            '-w',
            '-e',
            'class',
            TEST,
            '-e',
            'browserCode',
            `'${code}'`,
        ].concat(['-e', 'signaling', signaling, RUNNER]),
        { stdio: ['ignore', 'pipe', 'inherit'] },
    );
    let report = '';
    instrument.stdout.on('data', (chunk) => (report += chunk));
    const finished = new Promise((resolve) => instrument.on('exit', resolve));
    const ended = finished.then(() => {
        throw new Error(`the phone test ended early\n${report.trim()}`);
    });
    await Promise.race([log.line('ANNOUNCED'), ended]);
    ended.catch(() => undefined); // later lines are awaited on their own

    await page.getByRole('heading', { name: 'Locked on.' }).waitFor({ timeout: STEP_MS });
    const digits = (text) => text.replace(/\D/g, '');
    const phoneCode = digits(await log.line('CODE '));
    const shownCode = await page.getByLabel(/^Verification code:/).getAttribute('aria-label');
    check(digits(shownCode) === phoneCode, `the app and the phone show one code (${phoneCode})`);
    await page.getByRole('textbox', { name: 'Name this phone' }).fill('Test phone');
    await page.getByRole('button', { name: 'Open the beam' }).click();
    await page.getByRole('region', { name: 'Beamline' }).waitFor({ timeout: STEP_MS });
    await log.line('LINKED ');
    check(true, 'linked with the phone');

    await page.evaluate(() => (window.location.hash = '#/files'));
    const picker = page.locator('input[type=file]');
    const started = Date.now();
    await picker.setInputFiles(picks.accepted);
    const received = await log.line('RECEIVED ');
    check(
        received === `to-phone.bin sha=${sha256(toPhone)}`,
        'a dropped file reaches the phone intact',
    );
    console.log(`# 8 MiB to the phone in ${Date.now() - started} ms (accept included)`);
    await page.getByText(/delivered to Test phone$/).waitFor({ timeout: STEP_MS });

    await picker.setInputFiles(picks.declined);
    await log.line('DECLINED');
    await page.getByText('Not sent · Test phone said no').waitFor({ timeout: STEP_MS });
    check(true, 'the app shows when the phone says no');

    const sending = await log.line('SENDING sha=');
    await page.getByRole('button', { name: /^Receive 1 item/ }).click({ timeout: STEP_MS });
    await log.line('SENT');
    const save = page.getByRole('button', { name: /^Save/ });
    await save.waitFor({ timeout: STEP_MS });
    const [download] = await Promise.all([page.waitForEvent('download'), save.click()]);
    const got = await readFile(await download.path());
    check(sha256(got) === sending, 'a file from the phone is received and saved intact');

    await page.close();
    await log.line('ENDED');
    await finished;
    check(/OK \(1 test\)/.test(report), `the phone test passed\n${report.trim()}`);
} finally {
    log.stop();
    await browser.close();
    server.close();
    await rm(dir, { recursive: true, force: true });
}
