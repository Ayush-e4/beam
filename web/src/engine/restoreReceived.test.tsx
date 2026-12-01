import { render, screen } from '@testing-library/react';

import { FilesScreen } from '../screens/files/FilesScreen';
import { MemoryKeptStore } from '../test/memoryKeptStore';

import { EngineClient, type EngineWorker } from './client';
import type { Command, EngineEvent } from './protocol';
import { ReceivedShelf } from './receivedShelf';

const landedAt = new Date(2026, 11, 1, 9, 30).getTime();
const now = landedAt + 4 * 60_000;

/** The page's client, with the shelf answering the worker's side of received files. */
function pageAfterReload(shelf: ReceivedShelf) {
  const sent: Command[] = [];
  let emit: (event: EngineEvent) => void = () => undefined;
  const worker: EngineWorker = {
    send: (command) => {
      sent.push(command);
      if (command.type === 'readTransfer') {
        void shelf.files(command.id).then((files) => {
          emit({ type: 'received', id: command.id, files });
        });
      } else if (command.type === 'releaseTransfer') {
        shelf.release(command.id);
      } else if (command.type === 'forgetTransfer') {
        void shelf.forget(command.id);
      }
    },
    listen: (handler) => {
      emit = handler;
    },
  };
  const download = vi.fn();
  const client = new EngineClient({
    browserName: 'Chrome on Mac',
    signalUrl: 'ws://signal',
    worker,
    now: () => now,
    saveTarget: { download },
    later: () => undefined,
  });
  const post = (event: EngineEvent) => {
    emit(event);
  };
  return { client, sent, download, post };
}

describe('received files after a reload', () => {
  it('come back to the Files screen, ready to save', async () => {
    const store = new MemoryKeptStore();
    const photo = new File(['data'], 'IMG_2231.jpg');
    const kept = new Uint8Array([1, 2, 3]);
    await store.put({ id: 'in-7', at: landedAt, files: [{ path: 'IMG_2231.jpg', size: 4 }], kept });
    const inOpfs = {
      files: () => Promise.resolve([{ path: 'IMG_2231.jpg', file: photo }]),
      remove: vi.fn(() => Promise.resolve()),
      keep: () => kept,
    };
    const shelf = new ReceivedShelf(Promise.resolve(store), (found) =>
      found === kept ? Promise.resolve(inOpfs) : Promise.reject(new Error('not kept')),
    );
    const { client, download, post } = pageAfterReload(shelf);

    await shelf.restore(post);
    render(
      <FilesScreen
        transfers={client.getSnapshot().transfers}
        phoneName="Galaxy S21 FE"
        canSend={false}
        onSendFiles={() => Promise.resolve()}
        onCancel={() => undefined}
        onSave={client.actions.saveTransfer}
        onDismiss={client.actions.dismissTransfer}
        clock={() => now}
      />,
    );

    expect(screen.getByRole('heading', { name: 'Landed' })).toBeInTheDocument();
    expect(screen.getByText('Received · 4 B · waiting to be saved')).toBeInTheDocument();
    expect(screen.getByText('4 min ago')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Save IMG_2231.jpg' })).toBeEnabled();

    await client.actions.saveTransfer('in-7');
    expect(download).toHaveBeenCalledWith(photo, 'IMG_2231.jpg');
    await shelf.settled();
    // Saved: it won't come back again, and its files go once downloads are done.
    expect(store.kept.get('in-7')?.released).toBe(true);
  });
});
