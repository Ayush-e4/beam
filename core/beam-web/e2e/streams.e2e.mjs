// Files travel on further streams of the session a browser already has with the phone, while
// the first stream (the clipboard link's) stays open: the browser sends on a stream it opens,
// then receives on one the phone opens, each with its own handshake for the paired keys, and
// the first stream still works afterwards.
// Usage (tools/web-engine-test.sh runs it):
//   node streams.e2e.mjs <dir with beam_web.js + beam_web_bg.wasm> <webtransport_peer binary>
// CHROMIUM_PATH picks a local Chromium instead of the one Playwright installed.
import { createHash, randomBytes } from 'node:crypto';
import { mkdir, mkdtemp, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { chromium } from 'playwright-core';

import { check, offered, openPage, paired, startPeer, startWorker } from './harness.mjs';

const [pkgDir, peerBin] = process.argv.slice(2);
const MIB = 1024 * 1024;
const TRANSFER_MS = 60_000;
const CLIPBOARD_FRAME = 0x08;
const sha256 = (bytes) => createHash('sha256').update(bytes).digest('hex');

const dir = await mkdtemp(path.join(tmpdir(), 'beam-streams-'));
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || undefined });
try {
  const fromBrowser = randomBytes(6 * MIB);
  const fromPhone = randomBytes(4 * MIB);
  await mkdir(path.join(dir, 'picked'));
  await mkdir(path.join(dir, 'inbox'));
  const picked = path.join(dir, 'picked', 'from-browser.bin');
  const toSend = path.join(dir, 'from-phone.bin');
  await writeFile(picked, fromBrowser);
  await writeFile(toSend, fromPhone);

  const page = await openPage(browser, pkgDir);
  await startWorker(page);
  const { invite } = await page.evaluate(() => globalThis.ask({ op: 'invite' }));
  const peer = startPeer(peerBin, [invite, 'streams', path.join(dir, 'inbox'), toSend]);
  try {
    const sealed = await offered(peer);
    await page.evaluate(() => {
      const input = document.createElement('input');
      input.type = 'file';
      document.body.append(input);
    });
    await page.locator('input').setInputFiles([picked]);
    const result = await page.evaluate(
      ({ sealed, frameType }) =>
        globalThis.ask({
          op: 'streams',
          sealed,
          frameType,
          files: [...document.querySelector('input').files],
        }),
      { sealed, frameType: CLIPBOARD_FRAME },
    );
    check(!result.failed, result.failed ? `streams: ${result.failed}\n${peer.stderr()}` : 'ran');
    await paired(peer);
    await peer.line('STREAM opened_by=browser');
    await peer.line(`OFFERED files=1 bytes=${fromBrowser.length}`);
    await peer.line('RECEIVED files=1', TRANSFER_MS);
    check(result.outcome === 'delivered', 'a stream the browser opened carried its files');
    const saved = await readFile(path.join(dir, 'inbox', 'from-browser.bin'));
    check(sha256(saved) === sha256(fromBrowser), 'they arrived intact on the phone');
    await peer.line('STREAM opened_by=phone');
    await peer.line('SENT outcome=Delivered', TRANSFER_MS);
    const [got] = result.received;
    check(
      result.received.length === 1 && got.sha256 === sha256(fromPhone),
      'a stream the phone opened carried its files intact to the browser',
    );
    check(result.stillOpen, 'the first stream kept working alongside');
    await peer.line('ECHOED frames=1');
  } finally {
    peer.kill();
  }
} finally {
  await browser.close();
  await rm(dir, { recursive: true, force: true });
}
