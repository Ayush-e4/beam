import { FilesGone, saveFiles, type SaveTarget } from './saveFiles';

function file(name: string, text = 'beam') {
  return new File([text], name);
}

/** A target that records where each file was written. */
function recording() {
  const written: Record<string, string> = {};
  const handle = (path: string) => ({
    createWritable: () =>
      Promise.resolve({
        write: async (data: Blob) => {
          written[path] = await data.text();
        },
        close: () => Promise.resolve(),
      }),
  });
  const folder = (at: string) => ({
    getDirectoryHandle: (name: string) => Promise.resolve(folder(`${at}${name}/`)),
    getFileHandle: (name: string) => Promise.resolve(handle(`${at}${name}`)),
  });
  return { written, handle, folder };
}

describe('saveFiles', () => {
  it('asks where to save a single file, then writes it there', async () => {
    const { written, handle } = recording();
    const showSaveFilePicker = vi.fn(() => Promise.resolve(handle('chosen.txt')));
    const target: SaveTarget = { showSaveFilePicker, download: vi.fn() };
    const fetch = vi.fn(() => Promise.resolve([{ path: 'notes.txt', file: file('notes.txt') }]));

    expect(await saveFiles([{ path: 'notes.txt', size: 4 }], fetch, target)).toBe('written');

    expect(showSaveFilePicker).toHaveBeenCalledWith({ suggestedName: 'notes.txt' });
    expect(written).toEqual({ 'chosen.txt': 'beam' });
  });

  it('saves several files into a picked folder, keeping their folders', async () => {
    const { written, folder } = recording();
    const target: SaveTarget = {
      showDirectoryPicker: () => Promise.resolve(folder('')),
      download: vi.fn(),
    };
    const files = [
      { path: 'Trip/a.jpg', file: file('a.jpg', 'A') },
      { path: 'Trip/../b.jpg', file: file('b.jpg', 'B') },
    ];
    const listed = files.map(({ path }) => ({ path, size: 1 }));

    await saveFiles(listed, () => Promise.resolve(files), target);

    expect(written).toEqual({ 'Trip/a.jpg': 'A', 'Trip/b.jpg': 'B' });
  });

  it('saves nothing when the person closes the picker', async () => {
    const closed = new DOMException('closed', 'AbortError');
    const target: SaveTarget = {
      showDirectoryPicker: () => Promise.reject(closed),
      download: vi.fn(),
    };
    const fetch = vi.fn(() => Promise.resolve([]));

    expect(await saveFiles([], fetch, target)).toBe('dismissed');
    expect(fetch).not.toHaveBeenCalled();
  });

  it('downloads each file where the browser has no pickers', async () => {
    const download = vi.fn();
    const files = [{ path: 'Trip/a.jpg', file: file('a.jpg') }];

    const saved = await saveFiles([{ path: 'Trip/a.jpg', size: 4 }], () => Promise.resolve(files), {
      download,
    });

    expect(saved).toBe('downloading');
    expect(download).toHaveBeenCalledWith(files[0]?.file, 'a.jpg');
  });

  it('fails when the files are no longer stored', async () => {
    const save = saveFiles([], () => Promise.resolve(null), { download: vi.fn() });
    await expect(save).rejects.toBeInstanceOf(FilesGone);
  });
});
