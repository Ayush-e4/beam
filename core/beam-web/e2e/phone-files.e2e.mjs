// Files between headless Chromium and the phone app's engine next to their clipboard link:
// `browser_files_peer` drives the same `Engine`, `ClipLink` and `IncomingOffer` calls the
// Android app makes. The browser sends files the phone accepts, then files it declines, then
// receives files from the phone, each on a stream of its own; the link keeps working
// throughout and ends cleanly.
// Usage (tools/web-engine-test.sh runs it):
//   node phone-files.e2e.mjs <dir with beam_web.js + beam_web_bg.wasm> <browser_files_peer>
// CHROMIUM_PATH picks a local Chromium instead of the one Playwright installed.
import { createHash, randomBytes } from 'node:crypto';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { chromium } from 'playwright-core';

import { check, offered, openPage, startPeer, startWorker } from './harness.mjs';

const [pkgDir, peerBin] = process.argv.slice(2);
const MIB = 1024 * 1024;
const TRANSFER_MS = 60_000;
const sha256 = (bytes) => createHash('sha256').update(bytes).digest('hex');

const dir = await mkdtemp(path.join(tmpdir(), 'beam-phone-files-'));
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined });
try {
  const accepted = randomBytes(6 * MIB);
  const fromPhone = randomBytes(3 * MIB);
  await mkdir(path.join(dir, 'picked'));
  await mkdir(path.join(dir, 'inbox'));
  const picks = {
    accepted: path.join(dir, 'picked', 'accepted.bin'),
    declined: path.join(dir, 'picked', 'declined.txt'),
  };
  await writeFile(picks.accepted, accepted);
  await writeFile(picks.declined, 'not wanted');
  const toSend = path.join(dir, 'from-phone.bin');
  await writeFile(toSend, fromPhone);

  const page = await openPage(browser, pkgDir);
  await startWorker(page);
  const { invite } = await page.evaluate(() => globalThis.ask({ op: 'invite' }));
  const peer = startPeer(peerBin, [invite, path.join(dir, 'inbox'), toSend]);
  try {
    const sealed = await offered(peer);
    await page.evaluate(() => {
      for (const id of ['accepted', 'declined']) {
        const input = document.createElement('input');
        input.type = 'file';
        input.id = id;
        document.body.append(input);
      }
    });
    await page.locator('#accepted').setInputFiles([picks.accepted]);
    await page.locator('#declined').setInputFiles([picks.declined]);
    const result = await page.evaluate(
      (sealed) =>
        globalThis.ask({
          op: 'linkedFiles',
          sealed,
          first: [...document.querySelector('#accepted').files],
          second: [...document.querySelector('#declined').files],
        }),
      sealed,
    );
    check(!result.failed, result.failed ? `files: ${result.failed}\n${peer.stderr()}` : 'ran');
    await peer.line('LINKED');
    check(
      (await peer.line('OFFERED ')) === `files=1 bytes=${accepted.length} trusted=true`,
      "the phone sees the linked browser's offer as from a trusted device",
    );
    await peer.line('RECEIVED files=1', TRANSFER_MS);
    const saved = await readFile(path.join(dir, 'inbox', 'accepted.bin'));
    check(
      result.accepted === 'delivered' && sha256(saved) === sha256(accepted),
      'files the phone accepts arrive intact',
    );
    await peer.line('DECLINED files=1');
    check(result.declined === 'declined', 'the browser hears when the phone declines');
    await peer.line('SENT Delivered', TRANSFER_MS);
    const [got] = result.received;
    check(
      result.received.length === 1 && got.sha256 === sha256(fromPhone),
      "the phone's files arrive intact in the browser",
    );
    check((await peer.line('CLIP ')) === 'text=still linked', 'the clipboard link kept working');
    check((await peer.line('ENDED ')) === 'clean', 'stopping ends the link cleanly for the phone');
    check((await peer.exited) === 0, 'the phone engine exited cleanly');
  } finally {
    peer.kill();
  }
} finally {
  await browser.close();
  await rm(dir, { recursive: true, force: true });
}
