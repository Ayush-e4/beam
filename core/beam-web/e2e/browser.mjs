// Which browser the end-to-end tests run in: BEAM_BROWSER picks Playwright's chromium (the
// default), firefox or webkit (`npx playwright-core install firefox webkit`). CHROMIUM_PATH
// points chromium at a local Chromium or Chrome instead of the one Playwright installed.
import { mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import path from 'node:path';

import * as playwright from 'playwright-core';

const ENGINES = ['chromium', 'firefox', 'webkit'];

/** The engine BEAM_BROWSER names, checked so a typo fails before any test starts. */
export function engineName() {
  const name = process.env.BEAM_BROWSER || 'chromium';
  if (!ENGINES.includes(name)) {
    throw new Error(`BEAM_BROWSER is "${name}"; use one of ${ENGINES.join(', ')}`);
  }
  return name;
}

/**
 * WebKit with a profile on disk for each context. Its throwaway contexts have no origin
 * private file system (every `getDirectory()` fails), so they couldn't run the engine.
 */
function webkitWithProfiles() {
  const contexts = [];
  const browser = {
    browserType: () => playwright.webkit,
    async newContext(options = {}) {
      const dir = await mkdtemp(path.join(tmpdir(), 'beam-webkit-'));
      const context = await playwright.webkit.launchPersistentContext(dir, options);
      contexts.push({ context, dir });
      return context;
    },
    newPage: async () => (await browser.newContext()).newPage(),
    async close() {
      for (const { context, dir } of contexts) {
        await context.close();
        await rm(dir, { recursive: true, force: true });
      }
    },
  };
  return browser;
}

/** Launches the chosen browser, headless. */
export async function launchBrowser() {
  const name = engineName();
  console.log(`# in ${name}`);
  if (name === 'webkit') {
    return webkitWithProfiles();
  }
  const executablePath = name === 'chromium' ? process.env.CHROMIUM_PATH || undefined : undefined;
  return playwright[name].launch({ executablePath });
}

/**
 * A new context in `browser`, allowed to reach the phone on 127.0.0.1 or the LAN. Chromium asks
 * for that (Local Network Access); WebKit has no such permission and refuses the name.
 */
export async function newContext(browser, options = {}) {
  const context = await browser.newContext(options);
  if (browser.browserType().name() !== 'webkit') {
    await context.grantPermissions(['local-network-access']);
  }
  return context;
}
