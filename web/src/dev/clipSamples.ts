import type { ClipEntry } from '../beam/model';

const minutes = (count: number) => Date.now() - count * 60_000;

/** A small grey square as an image clip, so the preview needs no files. */
function sampleImage(): string {
  const svg =
    "<svg xmlns='http://www.w3.org/2000/svg' width='320' height='200'>" +
    "<rect width='320' height='200' fill='%23e4e6ea'/>" +
    "<circle cx='160' cy='100' r='36' fill='%23ff4a1c'/></svg>";
  return `data:image/svg+xml,${svg}`;
}

/** Sample clipboard items for the preview, newest first. */
export const SAMPLE_CLIPS: ClipEntry[] = [
  {
    id: 'c5',
    from: 'phone',
    kind: 'code',
    text: 'Your sign-in code is 482913',
    code: '482913',
    sensitive: true,
    at: minutes(1),
    onClipboard: true,
  },
  {
    id: 'c4',
    from: 'phone',
    kind: 'image',
    image: { url: sampleImage(), mime: 'image/png', bytes: 300_000 },
    sensitive: false,
    at: minutes(6),
    onClipboard: true,
  },
  {
    id: 'c3',
    from: 'browser',
    kind: 'text',
    text: 'Meet at the north entrance at 7',
    sensitive: false,
    at: minutes(8),
    onClipboard: true,
  },
  {
    id: 'c2',
    from: 'phone',
    kind: 'link',
    text: 'https://example.com/booking/7Q2K-4410',
    sensitive: false,
    at: minutes(9),
    onClipboard: true,
  },
  {
    id: 'c1',
    from: 'phone',
    kind: 'text',
    text: 'Flat 4B, 18 Elm Road, Pune 411001',
    sensitive: false,
    at: minutes(95),
    onClipboard: false,
  },
];
