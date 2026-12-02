// The web app needs WebTransport (Safari has it from 26.4; Playwright's WebKit doesn't). In a
// browser without it the app must say so, and the test stops there with that reason.
import { check } from '../../core/beam-web/e2e/harness.mjs';

export async function needsWebTransport(page) {
    if (await page.evaluate(() => 'WebTransport' in window)) {
        return;
    }
    const told = page.getByRole('heading', { name: 'This browser can’t open a beam' });
    await told.waitFor({ timeout: 30_000 });
    check(true, 'without WebTransport, the app says this browser can’t open a beam');
    throw new Error('this browser has no WebTransport, so the test can’t go on');
}
