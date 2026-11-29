import type { Transfer } from './model';
import { filesTitle, offerItems, percentDone, timeLeft, transferSummary } from './transfers';

const transfer: Transfer = {
  id: 't',
  direction: 'in',
  files: [{ path: 'IMG_2231.jpg', size: 4_200_000 }],
  totalBytes: 4_200_000,
  doneBytes: 0,
  bytesPerSecond: 0,
  status: 'landed',
  at: 0,
};

describe('filesTitle', () => {
  it('names one file, a shared folder, or counts', () => {
    expect(filesTitle([{ path: 'a/b.jpg', size: 1 }])).toBe('b.jpg');
    expect(
      filesTitle([
        { path: 'Trip photos/1.jpg', size: 1 },
        { path: 'Trip photos/2.jpg', size: 1 },
      ]),
    ).toBe('Trip photos');
    expect(
      filesTitle([
        { path: 'a.pdf', size: 1 },
        { path: 'b.pdf', size: 1 },
      ]),
    ).toBe('2 files');
  });
});

describe('progress', () => {
  it('shows 100 only when everything arrived', () => {
    expect(percentDone({ ...transfer, doneBytes: 4_199_999 })).toBe(99);
    expect(percentDone({ ...transfer, doneBytes: 4_200_000 })).toBe(100);
  });

  it('estimates the time left from the speed', () => {
    expect(timeLeft({ ...transfer, doneBytes: 200_000, bytesPerSecond: 1_000_000 })).toBe('4 s');
    expect(timeLeft(transfer)).toBeNull();
  });
});

describe('transferSummary', () => {
  it('says where a finished transfer stands', () => {
    expect(transferSummary(transfer, 'Galaxy S21 FE')).toBe(
      'Received · 4.2 MB · waiting to be saved',
    );
    expect(
      transferSummary({ ...transfer, direction: 'out', status: 'done' }, 'Galaxy S21 FE'),
    ).toBe('Sent · 4.2 MB · delivered to Galaxy S21 FE');
  });
});

describe('offerItems', () => {
  it('groups files under their top folder', () => {
    expect(
      offerItems([
        { path: 'Trip photos/1.jpg', size: 600 },
        { path: 'Trip photos/2.jpg', size: 400 },
        { path: 'boarding-pass.pdf', size: 220 },
        { path: 'README', size: 3 },
      ]),
    ).toEqual([
      { name: 'Trip photos', kind: 'Folder · 2 files', size: 1000 },
      { name: 'boarding-pass.pdf', kind: 'PDF', size: 220 },
      { name: 'README', kind: 'File', size: 3 },
    ]);
  });
});
