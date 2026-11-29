import type { IncomingOffer, Transfer, TransferFile } from '../beam/model';

const minutes = (count: number) => Date.now() - count * 60_000;

const photos: TransferFile[] = Array.from({ length: 24 }, (_, index) => ({
  path: `Trip photos/IMG_${String(2210 + index)}.jpg`,
  size: 54_000_000,
}));

/** Sample transfers for the preview, newest first. */
export const SAMPLE_TRANSFERS: Transfer[] = [
  {
    id: 't4',
    direction: 'in',
    files: photos,
    totalBytes: 1_296_000_000,
    doneBytes: 936_000_000,
    bytesPerSecond: 86_400_000,
    status: 'moving',
    at: minutes(0),
  },
  {
    id: 't3',
    direction: 'out',
    files: [{ path: 'slides.pdf', size: 88_000_000 }],
    totalBytes: 88_000_000,
    doneBytes: 40_000_000,
    bytesPerSecond: 12_000_000,
    status: 'moving',
    at: minutes(0),
  },
  {
    id: 't2',
    direction: 'in',
    files: [{ path: 'IMG_2231.jpg', size: 4_200_000 }],
    totalBytes: 4_200_000,
    doneBytes: 4_200_000,
    bytesPerSecond: 0,
    status: 'landed',
    at: minutes(6),
  },
  {
    id: 't1',
    direction: 'out',
    files: [{ path: 'report.pdf', size: 2_100_000 }],
    totalBytes: 2_100_000,
    doneBytes: 2_100_000,
    bytesPerSecond: 0,
    status: 'done',
    at: minutes(11),
  },
  {
    id: 't0',
    direction: 'in',
    files: [{ path: 'video.mp4', size: 900_000_000 }],
    totalBytes: 900_000_000,
    doneBytes: 312_000_000,
    bytesPerSecond: 0,
    status: 'failed',
    problem: 'The link dropped at 35%. Send it again from the phone to resume.',
    at: minutes(48),
  },
];

export const SAMPLE_OFFER: IncomingOffer = {
  id: 'o1',
  files: [
    ...photos,
    { path: 'boarding-pass.pdf', size: 220_000 },
    { path: 'notes.txt', size: 3_000 },
  ],
  totalBytes: 1_296_223_000,
};
