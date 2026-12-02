// What the browser end-to-end tests share: the native peer that plays the phone, a page that
// serves the engine, and the check that prints each result.
import { spawn } from 'node:child_process';
import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import path from 'node:path';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';

import { newContext } from './browser.mjs';

const STEP_MS = 20_000;
const here = path.dirname(fileURLToPath(import.meta.url));

// Starts the peer (`webtransport_peer <args>`). `line(prefix)` waits for its next stdout line,
// which must start with `prefix`, and returns the rest.
export function startPeer(peerBin, args) {
  const peer = spawn(peerBin, args, { stdio: ['ignore', 'pipe', 'pipe'] });
  const reader = createInterface({ input: peer.stdout });
  const seen = [];
  reader.on('line', (line) => seen.push(line));
  const lines = reader[Symbol.asyncIterator]();
  let stderr = '';
  peer.stderr.on('data', (chunk) => (stderr += chunk));
  const exited = new Promise((resolve) => peer.on('exit', (code) => resolve(code)));
  async function line(prefix, ms = STEP_MS) {
    let timer;
    const timeout = new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error(`peer: no "${prefix}" line`)), ms);
    });
    const { value, done } = await Promise.race([lines.next(), timeout]).finally(() =>
      clearTimeout(timer),
    );
    if (done || !value.startsWith(prefix)) {
      throw new Error(`peer: expected "${prefix}", got ${done ? 'EOF' : value}\n${stderr}`);
    }
    return value.slice(prefix.length);
  }
  return { line, exited, seen, kill: () => peer.kill(), stderr: () => stderr };
}

// The sealed offer (hex) the peer would post in the signaling room, once it serves. The
// browser opens it with its invite to learn where to connect and which certificate to pin.
export const offered = (peer) => peer.line('OFFER sealed=');

// Reads the peer's pairing lines: its verification code and the name the browser gave.
export async function paired(peer) {
  const code = await peer.line('PAIRED code=');
  const browserName = await peer.line('BROWSER name=');
  return { code, browserName };
}

// Serves the engine (`/beam_web.js`, `/beam_web_bg.wasm` from `pkgDir`) and the scripts in this
// folder (`/worker.mjs`) on 127.0.0.1, a secure context. A real server, not Playwright's
// routing: Firefox holds back WebTransport sessions while a page's requests are routed.
const origins = new Map();
function serveEngine(pkgDir) {
  if (!origins.has(pkgDir)) {
    const server = createServer(async (request, response) => {
      const name = path.basename(new URL(request.url ?? '/', 'http://x').pathname);
      if (name === '') {
        response.writeHead(200, { 'content-type': 'text/html' });
        return response.end('<!doctype html><title>beam</title>');
      }
      const dir = name.startsWith('beam_web') ? pkgDir : here;
      const type = name.endsWith('.wasm') ? 'application/wasm' : 'text/javascript';
      try {
        const body = await readFile(path.join(dir, name));
        response.writeHead(200, { 'content-type': type }).end(body);
      } catch {
        response.writeHead(404).end();
      }
    });
    server.unref(); // the tests end when they're done, not when the server is
    const listening = new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
    origins.set(pkgDir, listening.then(() => `http://127.0.0.1:${server.address().port}`));
  }
  return origins.get(pkgDir);
}

// A page that loads the engine served above as `globalThis.beam`.
export async function openPage(browser, pkgDir) {
  const origin = await serveEngine(pkgDir);
  const context = await newContext(browser);
  const page = await context.newPage();
  page.on('pageerror', (error) => console.error('page error:', error));
  await page.goto(`${origin}/`);
  await page.evaluate(async () => {
    const beam = await import('/beam_web.js');
    await beam.default();
    globalThis.beam = beam;
  });
  return page;
}

// In the page: starts the engine worker and `globalThis.ask(message)` to talk to it.
export async function startWorker(page) {
  await page.evaluate(async () => {
    const engine = new Worker('/worker.mjs', { type: 'module' });
    const reply = () =>
      new Promise((resolve, reject) => {
        engine.onmessage = ({ data }) => resolve(data);
        engine.onerror = (event) => reject(new Error(`worker: ${event.message}`));
      });
    await reply(); // { ready: true }
    globalThis.ask = (message) => {
      const answer = reply();
      engine.postMessage(message);
      return answer;
    };
  });
}

export const ask = (page, message) => page.evaluate((m) => globalThis.ask(m), message);

export function check(ok, message) {
  if (!ok) throw new Error(message);
  console.log(`ok - ${message}`);
}
