/**
 * Received transfers listed in IndexedDB, so files waiting to be saved come back after a
 * reload. Only what finds the files again is kept here; the files stay in OPFS where they
 * landed. A database of its own, apart from the identity and trusted phones in `storage.ts`,
 * so the two can change without a shared version.
 */
import type { TransferFile } from '../beam/model';

/** A received transfer as kept. */
export interface KeptTransfer {
  id: string;
  /** When it landed, in milliseconds since the epoch. */
  at: number;
  /** Its files, in the order offered. */
  files: TransferFile[];
  /** What finds its files in OPFS again (`ReceivedTransfer.keep`). */
  kept: Uint8Array;
  /** Saved, with downloads still reading it: removed, not brought back, after a reload. */
  released?: boolean;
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
/** 2: the files stay in OPFS. Version 1 kept a copy of them in a `transfers` store. */
const VERSION = 2;
const TRANSFERS = 'landed';
const COPIES = 'transfers';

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
      const db = req.result;
      if (db.objectStoreNames.contains(COPIES)) {
        db.deleteObjectStore(COPIES);
      }
      db.createObjectStore(TRANSFERS, { keyPath: 'id' });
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
