/**
 * Received files waiting to be saved, in the worker. The files stay in OPFS where they landed;
 * a `KeptStore` lists each transfer so it comes back after a reload. Storage is only a
 * backup: if it fails, the files are still here until the page closes, and a warning is logged.
 */
import type { TransferFile } from '../beam/model';

import type { KeptStore, KeptTransfer } from './keptStore';
import type { EngineEvent, ReceivedFile, TransferUpdate } from './protocol';

/** A received transfer's files, where they landed. */
export interface Landed {
  files(): Promise<ReceivedFile[]>;
  /** Deletes the files from where they landed. */
  remove(): Promise<void>;
  /** What finds the files again after a reload, for `revive`. */
  keep(): Uint8Array;
}

/** The transfer `keep` described, found again after a reload. */
export type Revive = (kept: Uint8Array) => Promise<Landed>;

export interface ShelfOptions {
  now?: () => number;
}

export class ReceivedShelf {
  private readonly here = new Map<string, Landed>();
  /** Storage work runs one task at a time, in the order asked, so a delete follows its put. */
  private work: Promise<void> = Promise.resolve();

  constructor(
    private readonly store: Promise<KeptStore | null>,
    private readonly revive: Revive,
    private readonly options: ShelfOptions = {},
  ) {}

  /** Transfer `id` landed with `files`: they can be read at once, and after a reload. */
  add(id: string, landed: Landed, files: TransferFile[]): void {
    this.here.set(id, landed);
    const at = (this.options.now ?? Date.now)();
    this.queue(`keep transfer ${id}`, async (store) => {
      if (this.here.has(id)) {
        await store.put({ id, at, files, kept: landed.keep() });
      }
    });
  }

  /** Transfer `id`'s files, or null if they are no longer here. */
  async files(id: string): Promise<ReceivedFile[] | null> {
    const landed = this.here.get(id);
    return landed ? landed.files() : null;
  }

  /**
   * Transfer `id` is saved, but downloads still read its files until `forget`. If the page
   * reloads before then, its files are removed rather than brought back.
   */
  release(id: string): void {
    this.queue(`let transfer ${id} go`, async (store) => {
      const kept = (await store.list()).find((each) => each.id === id);
      if (kept) {
        await store.put({ ...kept, released: true });
      }
    });
  }

  /** Transfer `id` is saved or dismissed: its files leave this browser. */
  async forget(id: string): Promise<void> {
    const landed = this.here.get(id);
    this.here.delete(id);
    this.queue(`forget transfer ${id}`, (store) => store.delete(id));
    await landed?.remove();
  }

  /**
   * Brings back what was kept before a reload, posting each transfer as landed, oldest first.
   * Transfers saved before the reload are removed instead.
   */
  restore(post: (event: EngineEvent) => void): Promise<void> {
    this.queue('bring back received files', async (store) => {
      const kept = await store.list();
      for (const transfer of kept.sort((a, b) => a.at - b.at)) {
        if (!this.here.has(transfer.id)) {
          await this.bringBack(store, transfer, post);
        }
      }
    });
    return this.settled();
  }

  /** Resolves once the storage work asked for so far is done. */
  settled(): Promise<void> {
    return this.work;
  }

  private async bringBack(
    store: KeptStore,
    transfer: KeptTransfer,
    post: (event: EngineEvent) => void,
  ): Promise<void> {
    try {
      const landed = await this.revive(transfer.kept);
      if (transfer.released) {
        await landed.remove();
        await store.delete(transfer.id);
        return;
      }
      this.here.set(transfer.id, landed);
      post({ type: 'transfer', transfer: landedUpdate(transfer) });
    } catch (error) {
      console.warn(`Received transfer ${transfer.id} can’t be brought back`, error);
      await store.delete(transfer.id);
    }
  }

  private queue(what: string, task: (store: KeptStore) => Promise<void>): void {
    this.work = this.work.then(async () => {
      try {
        const store = await this.store;
        if (store) {
          await task(store);
        }
      } catch (error) {
        console.warn(`Could not ${what} in this browser’s storage`, error);
      }
    });
  }
}

function landedUpdate({ id, at, files }: KeptTransfer): TransferUpdate {
  const totalBytes = files.reduce((sum, { size }) => sum + size, 0);
  return {
    id,
    direction: 'in',
    files,
    totalBytes,
    doneBytes: totalBytes,
    status: 'landed',
    at,
  };
}
