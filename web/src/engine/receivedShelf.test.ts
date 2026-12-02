import { MemoryKeptStore } from '../test/memoryKeptStore';

import type { EngineEvent, ReceivedFile } from './protocol';
import { ReceivedShelf, type Landed } from './receivedShelf';

type FakeLanded = Landed & { removed: boolean };

/** Landed files whose `keep` is their name, so a revive can find them again. */
function landedWith(name: string, files: ReceivedFile[]): FakeLanded {
  const landed = {
    removed: false,
    files: () => Promise.resolve(files),
    remove: () => {
      landed.removed = true;
      return Promise.resolve();
    },
    keep: () => new TextEncoder().encode(name),
  };
  return landed;
}

const photo = { path: 'photo.jpg', file: new File(['data'], 'photo.jpg') };
const notes = { path: 'Trip/notes.txt', file: new File(['hello'], 'notes.txt') };
const listed = (files: ReceivedFile[]) =>
  files.map(({ path, file }) => ({ path, size: file.size }));

/** A shelf whose revive finds the landed files in `opfs`, as after a reload. */
function setUp() {
  const store = new MemoryKeptStore();
  const opfs = new Map<string, FakeLanded>();
  const revive = (kept: Uint8Array) => {
    const found = opfs.get(new TextDecoder().decode(kept));
    return found ? Promise.resolve(found) : Promise.reject(new Error('not in OPFS'));
  };
  let now = 1000;
  const shelf = new ReceivedShelf(Promise.resolve(store), revive, { now: () => now++ });
  const land = (id: string, files: ReceivedFile[]) => {
    const landed = landedWith(id, files);
    opfs.set(id, landed);
    shelf.add(id, landed, listed(files));
    return landed;
  };
  return { store, shelf, opfs, revive, land };
}

/** Says transfer `id` landed at `at`. */
async function landedAt(store: MemoryKeptStore, id: string, at: number) {
  const kept = (await store.list()).find((each) => each.id === id);
  if (!kept) {
    throw new Error(`${id} isn't kept`);
  }
  await store.put({ ...kept, at });
}

describe('ReceivedShelf', () => {
  it('has received files at once and lists them, not copies of them, for a reload', async () => {
    const { store, shelf, land } = setUp();
    land('in-1', [photo]);

    expect(await shelf.files('in-1')).toEqual([photo]);
    await shelf.settled();
    expect(store.kept.get('in-1')).toEqual({
      id: 'in-1',
      at: 1000,
      files: [{ path: 'photo.jpg', size: 4 }],
      kept: new TextEncoder().encode('in-1'),
    });
  });

  it('removes saved or dismissed files everywhere', async () => {
    const { store, shelf, land } = setUp();
    const landed = land('in-1', [photo]);
    await shelf.settled();

    await shelf.forget('in-1');
    await shelf.settled();

    expect(await shelf.files('in-1')).toBeNull();
    expect(landed.removed).toBe(true);
    expect(store.kept.size).toBe(0);
  });

  it('keeps nothing of a transfer saved before storage got to it', async () => {
    const { store, shelf, land } = setUp();
    land('in-1', [photo]);
    await shelf.forget('in-1');
    await shelf.settled();
    expect(store.kept.size).toBe(0);
  });

  it('keeps the files for this page when storage fails, and says so', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const { store, shelf, land } = setUp();
    store.failWrites = new DOMException('Full', 'QuotaExceededError');

    land('in-1', [photo]);
    await shelf.settled();

    expect(await shelf.files('in-1')).toEqual([photo]);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('in-1'), store.failWrites);
    warn.mockRestore();
  });

  it('works without storage at all', async () => {
    const shelf = new ReceivedShelf(Promise.resolve(null), () => Promise.reject(new Error()));
    shelf.add('in-1', landedWith('in-1', [photo]), listed([photo]));
    await shelf.settled();
    expect(await shelf.files('in-1')).toEqual([photo]);
  });

  it('brings back kept transfers as landed, oldest first, read from where they landed', async () => {
    const first = setUp();
    first.land('in-2', [notes]);
    first.land('in-1', [photo, notes]);
    await first.shelf.settled();
    await landedAt(first.store, 'in-1', 10);
    await landedAt(first.store, 'in-2', 20);

    // A reload: a new shelf over the same storage.
    const shelf = new ReceivedShelf(Promise.resolve(first.store), first.revive);
    const posted: EngineEvent[] = [];
    await shelf.restore((event) => posted.push(event));

    expect(posted).toEqual([
      {
        type: 'transfer',
        transfer: {
          id: 'in-1',
          direction: 'in',
          files: [
            { path: 'photo.jpg', size: 4 },
            { path: 'Trip/notes.txt', size: 5 },
          ],
          totalBytes: 9,
          doneBytes: 9,
          status: 'landed',
          at: 10,
        },
      },
      expect.anything(),
    ]);
    expect(posted[1]).toMatchObject({ transfer: { id: 'in-2', at: 20 } });
    expect(await shelf.files('in-1')).toEqual([photo, notes]);

    await shelf.forget('in-1');
    await shelf.settled();
    expect([...first.store.kept.keys()]).toEqual(['in-2']);
    expect(first.opfs.get('in-1')?.removed).toBe(true);
  });

  it('removes, rather than brings back, files saved while downloads still read them', async () => {
    const first = setUp();
    const landed = first.land('in-1', [photo]);
    first.shelf.release('in-1');
    await first.shelf.settled();
    expect(await first.shelf.files('in-1')).toEqual([photo]); // the downloads still read it

    const shelf = new ReceivedShelf(Promise.resolve(first.store), first.revive);
    const posted: EngineEvent[] = [];
    await shelf.restore((event) => posted.push(event));

    expect(posted).toEqual([]);
    expect(landed.removed).toBe(true);
    expect(first.store.kept.size).toBe(0);
  });

  it('lets go of a kept transfer whose files are gone', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const first = setUp();
    first.land('in-1', [photo]);
    await first.shelf.settled();
    first.opfs.clear(); // the browser cleared site storage, say

    const shelf = new ReceivedShelf(Promise.resolve(first.store), first.revive);
    const posted: EngineEvent[] = [];
    await shelf.restore((event) => posted.push(event));

    expect(posted).toEqual([]);
    expect(first.store.kept.size).toBe(0);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('in-1'), expect.any(Error));
    warn.mockRestore();
  });
});
