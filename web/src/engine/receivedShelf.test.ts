import { MemoryKeptStore } from '../test/memoryKeptStore';

import type { EngineEvent, ReceivedFile } from './protocol';
import { ReceivedShelf, type Landed } from './receivedShelf';

function landedWith(files: ReceivedFile[]): Landed & { removed: boolean } {
  const landed = {
    removed: false,
    files: () => Promise.resolve(files),
    remove: () => {
      landed.removed = true;
      return Promise.resolve();
    },
  };
  return landed;
}

const photo = { path: 'photo.jpg', file: new File(['data'], 'photo.jpg') };
const notes = { path: 'Trip/notes.txt', file: new File(['hello'], 'notes.txt') };

function setUp(limits = { maxFileBytes: 100, maxTotalBytes: 100 }) {
  const store = new MemoryKeptStore();
  let now = 1000;
  const shelf = new ReceivedShelf(Promise.resolve(store), { limits, now: () => now++ });
  return { store, shelf };
}

describe('ReceivedShelf', () => {
  it('has received files at once and keeps them for a reload', async () => {
    const { store, shelf } = setUp();
    shelf.add('in-1', landedWith([photo]));

    expect(await shelf.files('in-1')).toEqual([photo]);
    await shelf.settled();
    expect(store.kept.get('in-1')).toEqual({ id: 'in-1', at: 1000, files: [photo] });
  });

  it('removes saved files everywhere', async () => {
    const { store, shelf } = setUp();
    const landed = landedWith([photo]);
    shelf.add('in-1', landed);
    await shelf.settled();

    await shelf.forget('in-1');
    await shelf.settled();

    expect(await shelf.files('in-1')).toBeNull();
    expect(landed.removed).toBe(true);
    expect(store.kept.size).toBe(0);
  });

  it('lets a downloaded transfer go from storage while its files stay for the download', async () => {
    const { store, shelf } = setUp();
    shelf.add('in-1', landedWith([photo]));

    shelf.release('in-1');
    await shelf.settled();

    expect(store.kept.size).toBe(0);
    expect(await shelf.files('in-1')).toEqual([photo]);
  });

  it('keeps nothing of a transfer saved before storage got to it', async () => {
    const { store, shelf } = setUp();
    shelf.add('in-1', landedWith([photo]));
    await shelf.forget('in-1');
    await shelf.settled();
    expect(store.kept.size).toBe(0);
  });

  it('keeps the files in memory when storage fails, and says so', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const { store, shelf } = setUp();
    store.failWrites = new DOMException('Full', 'QuotaExceededError');

    shelf.add('in-1', landedWith([photo]));
    await shelf.settled();

    expect(await shelf.files('in-1')).toEqual([photo]);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('in-1'), store.failWrites);
    warn.mockRestore();
  });

  it('works without storage at all', async () => {
    const shelf = new ReceivedShelf(Promise.resolve(null));
    shelf.add('in-1', landedWith([photo]));
    await shelf.settled();
    expect(await shelf.files('in-1')).toEqual([photo]);
  });

  it('skips transfers over the limits, and lets the oldest go for new ones', async () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => undefined);
    const { store, shelf } = setUp({ maxFileBytes: 5, maxTotalBytes: 9 });
    const big = { path: 'big.bin', file: new File(['123456'], 'big.bin') };

    shelf.add('in-big', landedWith([big]));
    shelf.add('in-1', landedWith([photo]));
    shelf.add('in-2', landedWith([notes]));
    shelf.add('in-3', landedWith([photo]));
    await shelf.settled();

    expect([...store.kept.keys()]).toEqual(['in-2', 'in-3']);
    expect(await shelf.files('in-big')).toEqual([big]); // still here until the page closes
    expect(await shelf.files('in-1')).toEqual([photo]);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('in-big won’t survive a reload'));
    warn.mockRestore();
  });

  it('brings back kept transfers as landed, oldest first', async () => {
    const { store, shelf } = setUp();
    await store.put({ id: 'in-2', at: 20, files: [notes] });
    await store.put({ id: 'in-1', at: 10, files: [photo, notes] });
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
    expect([...store.kept.keys()]).toEqual(['in-2']);
  });
});
