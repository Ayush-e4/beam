import { formatBytes, formatDuration } from './format';
import type { Transfer, TransferFile } from './model';

/**
 * What to call a set of files: the file's name, the folder they share ("Trip photos"), or
 * "24 files".
 */
export function filesTitle(files: readonly TransferFile[]): string {
  const [first] = files;
  if (!first) {
    return 'No files';
  }
  if (files.length === 1) {
    return baseName(first.path);
  }
  const folder = first.path.split('/')[0];
  const shared =
    folder !== undefined &&
    first.path.includes('/') &&
    files.every((file) => file.path.startsWith(`${folder}/`));
  return shared ? folder : `${String(files.length)} files`;
}

/** The last part of a path: "Trip photos/IMG_2231.jpg" → "IMG_2231.jpg". */
export function baseName(path: string): string {
  return path.split('/').pop() ?? path;
}

/** How far along a transfer is, 0–100, rounded down so it shows 100 only when done. */
export function percentDone({ doneBytes, totalBytes }: Transfer): number {
  if (totalBytes <= 0) {
    return 100;
  }
  return Math.min(100, Math.floor((doneBytes / totalBytes) * 100));
}

/** Time left at the current speed, or null while there is no speed to go by. */
export function timeLeft({ doneBytes, totalBytes, bytesPerSecond }: Transfer): string | null {
  if (bytesPerSecond <= 0) {
    return null;
  }
  return formatDuration((totalBytes - doneBytes) / bytesPerSecond);
}

/** The line under a finished transfer: "Received · 4.2 MB · waiting to be saved". */
export function transferSummary(transfer: Transfer, phoneName: string): string {
  const size = formatBytes(transfer.totalBytes);
  const incoming = transfer.direction === 'in';
  switch (transfer.status) {
    case 'moving':
      return `${incoming ? 'Receiving' : 'Sending'} · ${size}`;
    case 'landed':
      return `Received · ${size} · waiting to be saved`;
    case 'done':
      return incoming ? `Received · ${size} · saved` : `Sent · ${size} · delivered to ${phoneName}`;
    case 'declined':
      return `Not sent · ${phoneName} said no`;
    case 'cancelled':
      return `Cancelled · ${formatBytes(transfer.doneBytes)} of ${size}`;
    case 'failed':
      return transfer.problem ?? 'Stopped by an error';
  }
}

/** One line of an offer: a file, or a folder with everything under it. */
export interface OfferItem {
  name: string;
  /** "Folder · 24 files", "PDF", "File". */
  kind: string;
  size: number;
}

/** Groups offered files by their top folder, the way the person picked them on the phone. */
export function offerItems(files: readonly TransferFile[]): OfferItem[] {
  const groups = new Map<string, { size: number; count: number; folder: boolean }>();
  for (const file of files) {
    const [top = file.path, ...rest] = file.path.split('/');
    const group = groups.get(top) ?? { size: 0, count: 0, folder: rest.length > 0 };
    group.size += file.size;
    group.count += 1;
    groups.set(top, group);
  }
  return Array.from(groups, ([name, group]) => ({
    name,
    kind: group.folder ? `Folder · ${plural(group.count, 'file')}` : fileKind(name),
    size: group.size,
  }));
}

/** "1 file", "24 files". */
export function plural(count: number, noun: string): string {
  return `${String(count)} ${noun}${count === 1 ? '' : 's'}`;
}

function fileKind(name: string): string {
  const dot = name.lastIndexOf('.');
  return dot > 0 && dot < name.length - 1 ? name.slice(dot + 1).toUpperCase() : 'File';
}
