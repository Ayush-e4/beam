import '@fontsource/instrument-sans/400.css';
import '@fontsource/instrument-sans/500.css';
import '@fontsource/instrument-sans/600.css';
import '@fontsource/martian-mono/400.css';
import '@fontsource/martian-mono/500.css';
import '@fontsource/martian-mono/600.css';
import { lazy, StrictMode, Suspense } from 'react';
import { createRoot } from 'react-dom/client';

import { EngineApp } from './app/EngineApp';
import { installTheme } from './app/theme';
import { browserName, currentBrowser } from './device/browserName';
import { EngineClient, startEngineWorker } from './engine/client';
import { registerServiceWorker } from './pwa/register';
import './styles/base.css';
import './styles/motion.css';

installTheme();
registerServiceWorker();

const container = document.getElementById('root');
if (!container) {
  throw new Error('Root element #root is missing from index.html');
}

const thisDevice = browserName(currentBrowser());

/**
 * The signaling service (signal/): VITE_SIGNAL_URL if set, else `wrangler dev` while
 * developing and the deployed Worker in production builds.
 */
const signalUrl =
  import.meta.env.VITE_SIGNAL_URL ??
  (import.meta.env.DEV ? 'ws://localhost:8787' : 'wss://beam-signal.frisbee.workers.dev');

// `npm run dev`, then open /?preview to see every screen and state with sample data.
const Preview =
  import.meta.env.DEV && new URLSearchParams(window.location.search).has('preview')
    ? lazy(() => import('./dev/Preview'))
    : null;

function startEngine(): EngineClient {
  const client = new EngineClient({
    browserName: thisDevice,
    signalUrl,
    worker: startEngineWorker(),
    visible: () => document.visibilityState === 'visible',
    navigate: (hash) => {
      window.location.hash = hash;
    },
  });
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') {
      client.pageShown();
    }
  });
  return client;
}

createRoot(container).render(
  <StrictMode>
    {Preview ? (
      <Suspense>
        <Preview thisDevice={thisDevice} />
      </Suspense>
    ) : (
      <EngineApp client={startEngine()} thisDevice={thisDevice} />
    )}
  </StrictMode>,
);
