import type { KeptStore, KeptTransfer } from '../engine/keptStore';

/** A `KeptStore` in memory, for tests (jsdom has no IndexedDB). */
export class MemoryKeptStore implements KeptStore {
  readonly kept = new Map<string, KeptTransfer>();
  /** Set to make every write fail, like a full disk. */
  failWrites: Error | null = null;

  list(): Promise<KeptTransfer[]> {
    return Promise.resolve([...this.kept.values()]);
  }

  put(transfer: KeptTransfer): Promise<void> {
    if (this.failWrites) {
      return Promise.reject(this.failWrites);
    }
    this.kept.set(transfer.id, transfer);
    return Promise.resolve();
  }

  delete(id: string): Promise<void> {
    this.kept.delete(id);
    return Promise.resolve();
  }
}
