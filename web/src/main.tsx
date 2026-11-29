import '@fontsource/instrument-sans/400.css';
import '@fontsource/instrument-sans/500.css';
import '@fontsource/instrument-sans/600.css';
import '@fontsource/martian-mono/400.css';
import '@fontsource/martian-mono/500.css';
import '@fontsource/martian-mono/600.css';
import { lazy, StrictMode, Suspense } from 'react';
import { createRoot } from 'react-dom/client';

import { App, type AppActions } from './app/App';
import { installTheme } from './app/theme';
import { browserName, currentBrowser } from './device/browserName';
import './styles/base.css';
import './styles/motion.css';

installTheme();

const container = document.getElementById('root');
if (!container) {
  throw new Error('Root element #root is missing from index.html');
}

const thisDevice = browserName(currentBrowser());

// Until the engine is connected, the app waits on the pairing screen.
const idle: AppActions = {
  newCode: () => undefined,
  confirmPhone: () => undefined,
  rejectPhone: () => undefined,
  sendText: () => Promise.reject(new Error('The engine is not connected yet')),
  sendImage: () => Promise.reject(new Error('The engine is not connected yet')),
  sendFiles: () => Promise.reject(new Error('The engine is not connected yet')),
  cancelTransfer: () => undefined,
  saveTransfer: () => Promise.reject(new Error('The engine is not connected yet')),
  acceptOffer: () => undefined,
  declineOffer: () => undefined,
};

// `npm run dev`, then open /?preview to see every screen and state with sample data.
const Preview =
  import.meta.env.DEV && new URLSearchParams(window.location.search).has('preview')
    ? lazy(() => import('./dev/Preview'))
    : null;

createRoot(container).render(
  <StrictMode>
    {Preview ? (
      <Suspense>
        <Preview thisDevice={thisDevice} />
      </Suspense>
    ) : (
      <App
        link={{ kind: 'off' }}
        pairing={{ kind: 'starting' }}
        clips={[]}
        transfers={[]}
        offer={null}
        thisDevice={thisDevice}
        actions={idle}
      />
    )}
  </StrictMode>,
);
