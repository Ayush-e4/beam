/**
 * Saving received files where the person can see them. Chromium browsers ask where (a file,
 * or a folder for several); other browsers download them. The place is picked first, while
 * the click that asked still counts, and the files are fetched after.
 */
import type { TransferFile } from './model';

/** A file to save, at a path relative to where it is saved. */
export interface FileToSave {
  path: string;
  file: File;
}

interface Writable {
  write(data: Blob): Promise<void>;
  close(): Promise<void>;
}
interface FileHandle {
  createWritable(): Promise<Writable>;
}
interface FolderHandle {
  getDirectoryHandle(name: string, options: { create: boolean }): Promise<FolderHandle>;
  getFileHandle(name: string, options: { create: boolean }): Promise<FileHandle>;
}

/** What saving needs from the page; tests pass their own. */
export interface SaveTarget {
  showSaveFilePicker?: (options: { suggestedName: string }) => Promise<FileHandle>;
  showDirectoryPicker?: (options: { mode: 'readwrite' }) => Promise<FolderHandle>;
  download: (file: File, name: string) => void;
}

/** The page's own pickers, and downloads through a link. */
export function pageTarget(): SaveTarget {
  const page = window as unknown as SaveTarget;
  return {
    ...(page.showSaveFilePicker
      ? { showSaveFilePicker: page.showSaveFilePicker.bind(window) }
      : {}),
    ...(page.showDirectoryPicker
      ? { showDirectoryPicker: page.showDirectoryPicker.bind(window) }
      : {}),
    download: (file, name) => {
      const url = URL.createObjectURL(file);
      const link = document.createElement('a');
      link.href = url;
      link.download = name;
      link.click();
      // The download has started once the click is handled; the URL can go after that.
      setTimeout(() => {
        URL.revokeObjectURL(url);
      }, 60_000);
    },
  };
}

/** Thrown when the files are no longer in this browser's storage. */
export class FilesGone extends Error {
  constructor() {
    super('The received files are no longer here');
    this.name = 'FilesGone';
  }
}

/**
 * How saving went: written where the person picked, handed to the browser's downloads (which
 * keep reading the files after this returns), or nothing because the picker was closed.
 */
export type Saved = 'written' | 'downloading' | 'dismissed';

/** Saves the files listed in `files`, fetched by `fetchFiles`. */
export async function saveFiles(
  files: readonly TransferFile[],
  fetchFiles: () => Promise<FileToSave[] | null>,
  target: SaveTarget = pageTarget(),
): Promise<Saved> {
  const [only] = files;
  try {
    if (files.length === 1 && only && target.showSaveFilePicker) {
      const handle = await target.showSaveFilePicker({ suggestedName: baseName(only.path) });
      const [found] = await fetched(fetchFiles);
      if (found) {
        await write(handle, found.file);
      }
      return 'written';
    }
    if (target.showDirectoryPicker) {
      const folder = await target.showDirectoryPicker({ mode: 'readwrite' });
      for (const found of await fetched(fetchFiles)) {
        await write(await fileIn(folder, found.path), found.file);
      }
      return 'written';
    }
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      return 'dismissed'; // the person closed the picker
    }
    throw error;
  }
  for (const found of await fetched(fetchFiles)) {
    target.download(found.file, baseName(found.path));
  }
  return 'downloading';
}

async function fetched(fetchFiles: () => Promise<FileToSave[] | null>): Promise<FileToSave[]> {
  const files = await fetchFiles();
  if (!files) {
    throw new FilesGone();
  }
  return files;
}

async function write(handle: FileHandle, file: File): Promise<void> {
  const writable = await handle.createWritable();
  await writable.write(file);
  await writable.close();
}

/** The handle for `path` under `folder`, making the folders on the way. */
async function fileIn(folder: FolderHandle, path: string): Promise<FileHandle> {
  const parts = path.split('/').filter((part) => part !== '' && part !== '.' && part !== '..');
  const name = parts.pop() ?? 'file';
  let here = folder;
  for (const part of parts) {
    here = await here.getDirectoryHandle(part, { create: true });
  }
  return here.getFileHandle(name, { create: true });
}

function baseName(path: string): string {
  return path.split('/').pop() ?? path;
}
