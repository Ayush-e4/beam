import { useSyncExternalStore } from 'react';

import type { EngineClient } from '../engine/client';

import { App } from './App';

/** The app, fed by the real engine. */
export function EngineApp({ client, thisDevice }: { client: EngineClient; thisDevice: string }) {
  const snapshot = useSyncExternalStore(client.subscribe, client.getSnapshot);
  return (
    <App
      link={snapshot.link}
      pairing={snapshot.pairing}
      clips={snapshot.clips}
      transfers={snapshot.transfers}
      offer={snapshot.offer}
      filesReady={false}
      thisDevice={thisDevice}
      actions={client.actions}
    />
  );
}
