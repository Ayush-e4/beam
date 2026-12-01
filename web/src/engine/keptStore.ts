/**
 * Received files kept in IndexedDB, so files waiting to be saved come back after a reload.
 * A database of its own, apart from the identity and trusted phones in `storage.ts`, so the
 * two can change without a shared version.
 */
import type { ReceivedFile } from './protocol';

/** A received transfer as kept: its files, in the order offered. */
export interface KeptTransfer {
  id: string;
  /** When it landed, in milliseconds since the epoch. */
  at: number;
  files: ReceivedFile[];
}

/** Where kept transfers live; tests pass an in-memory one. */
export interface KeptStore {
  /** Every kept transfer, in no particular order. */
  list(): Promise<KeptTransfer[]>;
  /** Keeps `transfer`, replacing one with the same ID. */
  put(transfer: KeptTransfer): Promise<void>;
  delete(id: string): Promise<void>;
}

const DATABASE = 'beam-received';
const VERSION = 1;
const TRANSFERS = 'transfers';

function request<T>(req: IDBRequest<T>): Promise<T> {
  return new Promise((resolve, reject) => {
    req.onsuccess = () => {
      resolve(req.result);
    };
    req.onerror = () => {
      reject(req.error ?? new Error('IndexedDB request failed'));
    };
  });
}

/** Resolves once `transaction` is committed; quota errors show up here. */
function committed(transaction: IDBTransaction): Promise<void> {
  return new Promise((resolve, reject) => {
    transaction.oncomplete = () => {
      resolve();
    };
    transaction.onerror = () => {
      reject(transaction.error ?? new Error('IndexedDB transaction failed'));
    };
    transaction.onabort = () => {
      reject(transaction.error ?? new Error('IndexedDB transaction was aborted'));
    };
  });
}

export class IndexedDbKeptStore implements KeptStore {
  private constructor(private readonly db: IDBDatabase) {}

  /** Opens the database; rejects where IndexedDB is missing or blocked (some private modes). */
  static async open(
    factory = (globalThis as { indexedDB?: IDBFactory }).indexedDB,
  ): Promise<KeptStore> {
    if (!factory) {
      throw new Error('This browser has no IndexedDB');
    }
    const req = factory.open(DATABASE, VERSION);
    req.onupgradeneeded = () => {
      req.result.createObjectStore(TRANSFERS, { keyPath: 'id' });
    };
    return new IndexedDbKeptStore(await request(req));
  }

  async list(): Promise<KeptTransfer[]> {
    const store = this.db.transaction(TRANSFERS, 'readonly').objectStore(TRANSFERS);
    return (await request(store.getAll())) as KeptTransfer[];
  }

  async put(transfer: KeptTransfer): Promise<void> {
    const transaction = this.db.transaction(TRANSFERS, 'readwrite');
    transaction.objectStore(TRANSFERS).put(transfer);
    await committed(transaction);
  }

  async delete(id: string): Promise<void> {
    const transaction = this.db.transaction(TRANSFERS, 'readwrite');
    transaction.objectStore(TRANSFERS).delete(id);
    await committed(transaction);
  }
}

/** The kept transfers' store, or null (with a warning) where storage isn't available. */
export async function openKeptStore(): Promise<KeptStore | null> {
  try {
    return await IndexedDbKeptStore.open();
  } catch (error) {
    console.warn('Received files won’t survive a reload: storage is unavailable', error);
    return null;
  }
}
