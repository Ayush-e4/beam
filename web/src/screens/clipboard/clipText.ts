import type { ClipEntry, ClipKind } from '../../beam/model';
import { formatBytes } from '../../beam/format';

const KIND: Record<ClipKind, string> = {
  text: 'Text',
  link: 'Link',
  code: 'One-time code',
  image: 'Image',
};

/** "Link", "One-time code" and so on. */
export function kindLabel(entry: ClipEntry): string {
  return entry.code && entry.kind !== 'code' ? 'Text with a code' : KIND[entry.kind];
}

/** The line under an item in the list: "Image · 300 KB · from Galaxy S21 FE". */
export function clipDetails(entry: ClipEntry, phoneName: string): string {
  const parts = [kindLabel(entry)];
  if (entry.image) {
    parts.push(formatBytes(entry.image.bytes));
  }
  parts.push(entry.from === 'phone' ? `from ${phoneName}` : `sent to ${phoneName}`);
  return parts.join(' · ');
}

/** The one line that stands for an item in the list. */
export function clipPreview(entry: ClipEntry): string {
  if (entry.image) {
    return 'Image';
  }
  const text = (entry.text ?? '').replace(/\s+/g, ' ').trim();
  if (text === '') {
    return 'Empty text';
  }
  return entry.kind === 'link' ? shortUrl(text) : text;
}

/** A link's address without the scheme, for display: "example.com/booking/7Q2K". */
export function shortUrl(text: string): string {
  return text.replace(/^https?:\/\//, '').replace(/\/$/, '');
}

/** Only web links open from the list; anything else could run code in this page. */
export function safeHref(text: string): string | null {
  try {
    const url = new URL(text.trim());
    return url.protocol === 'https:' || url.protocol === 'http:' ? url.href : null;
  } catch {
    return null;
  }
}

/** A file name for saving an image: "Beam image 2026-11-29 10.46.png". */
export function imageFileName(entry: ClipEntry): string {
  const at = new Date(entry.at);
  const pad = (value: number) => String(value).padStart(2, '0');
  const day = `${String(at.getFullYear())}-${pad(at.getMonth() + 1)}-${pad(at.getDate())}`;
  const time = `${pad(at.getHours())}.${pad(at.getMinutes())}`;
  const extension = entry.image?.mime.split('/')[1]?.replace('jpeg', 'jpg') ?? 'png';
  return `Beam image ${day} ${time}.${extension}`;
}
