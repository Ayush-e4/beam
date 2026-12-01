import { useSyncExternalStore } from 'react';

import type { EngineClient } from '../engine/client';
import { shownLink } from '../engine/transfers';

import { App } from './App';

/** The app, fed by the real engine. */
export function EngineApp({ client, thisDevice }: { client: EngineClient; thisDevice: string }) {
  const snapshot = useSyncExternalStore(client.subscribe, client.getSnapshot);
  return (
    <App
      link={shownLink(snapshot.link, snapshot.transfers, snapshot.offer !== null)}
      pairing={snapshot.pairing}
      clips={snapshot.clips}
      transfers={snapshot.transfers}
      offer={snapshot.offer}
      filesReady
      thisDevice={thisDevice}
      actions={client.actions}
    />
  );
}
