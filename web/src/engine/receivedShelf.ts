/**
 * Received files waiting to be saved, in the worker. They are here at once, in memory, and
 * copied to a `KeptStore` in the background so they come back after a reload. Storage is only
 * ever a backup: if it fails, the files stay here as before and a warning is logged.
 */
import { DEFAULT_LIMITS, planKeep, type KeepLimits } from './keepPlan';
import type { KeptStore, KeptTransfer } from './keptStore';
import type { EngineEvent, ReceivedFile, TransferUpdate } from './protocol';

/** A received transfer's files, wherever they are. */
export interface Landed {
  files(): Promise<ReceivedFile[]>;
  /** Deletes the files from where they landed. */
  remove(): Promise<void>;
}

export interface ShelfOptions {
  limits?: KeepLimits;
  now?: () => number;
}

export class ReceivedShelf {
  private readonly here = new Map<string, Landed>();
  /** Storage work runs one task at a time, in the order asked, so a delete follows its put. */
  private work: Promise<void> = Promise.resolve();

  constructor(
    private readonly store: Promise<KeptStore | null>,
    private readonly options: ShelfOptions = {},
  ) {}

  /** Transfer `id` landed: its files are here now, and kept for a reload when they fit. */
  add(id: string, landed: Landed): void {
    this.here.set(id, landed);
    const at = (this.options.now ?? Date.now)();
    this.queue(`keep transfer ${id}`, (store) => this.keep(store, { id, at }, landed));
  }

  /** Transfer `id`'s files, or null if they are no longer here. */
  async files(id: string): Promise<ReceivedFile[] | null> {
    const landed = this.here.get(id);
    return landed ? landed.files() : null;
  }

  /**
   * Transfer `id` is saved: it no longer comes back after a reload, though its files stay here
   * until `forget` (downloads read them after saving returns).
   */
  release(id: string): void {
    this.queue(`let transfer ${id} go`, (store) => store.delete(id));
  }

  /** Transfer `id` is saved or dismissed: its files leave this browser. */
  async forget(id: string): Promise<void> {
    const landed = this.here.get(id);
    this.here.delete(id);
    this.release(id);
    await landed?.remove();
  }

  /** Brings back what was kept before a reload, posting each transfer as landed, oldest first. */
  restore(post: (event: EngineEvent) => void): Promise<void> {
    this.queue('bring back received files', async (store) => {
      const kept = await store.list();
      for (const transfer of kept.sort((a, b) => a.at - b.at)) {
        if (this.here.has(transfer.id)) {
          continue;
        }
        this.here.set(transfer.id, restored(transfer));
        post({ type: 'transfer', transfer: landedUpdate(transfer) });
      }
    });
    return this.settled();
  }

  /** Resolves once the storage work asked for so far is done. */
  settled(): Promise<void> {
    return this.work;
  }

  private async keep(store: KeptStore, kept: { id: string; at: number }, landed: Landed) {
    if (!this.here.has(kept.id)) {
      return; // saved or dismissed before its turn came
    }
    const files = await landed.files();
    const existing = (await store.list()).filter((each) => each.id !== kept.id);
    const plan = planKeep(
      existing.map(({ id, at, files: theirs }) => ({ id, at, bytes: totalSize(theirs) })),
      files.map(({ file }) => file.size),
      this.options.limits ?? DEFAULT_LIMITS,
    );
    if (!plan.keep) {
      console.warn(`Transfer ${kept.id} won’t survive a reload: ${plan.reason}`);
      return;
    }
    for (const id of plan.evict) {
      await store.delete(id);
    }
    await store.put({ ...kept, files });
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

/**
 * A transfer kept from before a reload. Its files are read from the store; where it first
 * landed can't be found again after a reload, so removing leaves that to the store's delete.
 */
function restored(transfer: KeptTransfer): Landed {
  return {
    files: () => Promise.resolve(transfer.files),
    remove: () => Promise.resolve(),
  };
}

function landedUpdate({ id, at, files }: KeptTransfer): TransferUpdate {
  const totalBytes = totalSize(files);
  return {
    id,
    direction: 'in',
    files: files.map(({ path, file }) => ({ path, size: file.size })),
    totalBytes,
    doneBytes: totalBytes,
    status: 'landed',
    at,
  };
}

function totalSize(files: readonly ReceivedFile[]): number {
  return files.reduce((sum, { file }) => sum + file.size, 0);
}
