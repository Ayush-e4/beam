/**
 * This browser's identity and its trusted phones, in IndexedDB. Only this site can read it,
 * and nothing in it ever leaves the browser.
 */
import type { TrustedPhone } from './protocol';

const DATABASE = 'beam';
const VERSION = 1;
const KEYS = 'keys';
const PHONES = 'phones';
const IDENTITY = 'identity';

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

function open(): Promise<IDBDatabase> {
  const req = indexedDB.open(DATABASE, VERSION);
  req.onupgradeneeded = () => {
    const db = req.result;
    db.createObjectStore(KEYS);
    db.createObjectStore(PHONES, { keyPath: 'key' });
  };
  return request(req);
}

/** The stored IndexedDB, opened once per worker. */
export class Storage {
  private constructor(private readonly db: IDBDatabase) {}

  static async open(): Promise<Storage> {
    return new Storage(await open());
  }

  private store(name: string, mode: IDBTransactionMode): IDBObjectStore {
    return this.db.transaction(name, mode).objectStore(name);
  }

  /** The browser's private key, or undefined before the first start. */
  async privateKey(): Promise<Uint8Array | undefined> {
    const value: unknown = await request(this.store(KEYS, 'readonly').get(IDENTITY));
    return value instanceof Uint8Array ? value : undefined;
  }

  async savePrivateKey(key: Uint8Array): Promise<void> {
    await request(this.store(KEYS, 'readwrite').put(key, IDENTITY));
  }

  /** Trusted phones, most recently paired first. */
  async phones(): Promise<TrustedPhone[]> {
    const phones = (await request(this.store(PHONES, 'readonly').getAll())) as TrustedPhone[];
    return phones.sort((a, b) => b.pairedAt - a.pairedAt);
  }

  async savePhone(phone: TrustedPhone): Promise<void> {
    await request(this.store(PHONES, 'readwrite').put(phone));
  }
}
