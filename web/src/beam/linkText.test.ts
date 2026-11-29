import { formatSpeed, linkAnnouncement, linkStatus } from './linkText';
import type { LinkState } from './model';

const phone = { id: 'a1b2c3d4', name: 'Galaxy S21 FE' };

describe('linkStatus', () => {
  it.each<[LinkState, string]>([
    [{ kind: 'off' }, 'Not paired'],
    [{ kind: 'searching', phone }, 'Searching'],
    [{ kind: 'linked', phone }, 'Linked · same Wi-Fi'],
    [{ kind: 'inFlight', phone, bytesPerSecond: 86e6 }, 'Sending · same Wi-Fi'],
    [{ kind: 'held', phone }, 'Waiting for you'],
    [{ kind: 'lost', phone }, 'Reconnecting'],
  ])('describes %o', (link, status) => {
    expect(linkStatus(link)).toBe(status);
  });
});

describe('linkAnnouncement', () => {
  it('names the phone', () => {
    expect(linkAnnouncement({ kind: 'lost', phone })).toBe(
      'Lost the link to Galaxy S21 FE. Trying again.',
    );
  });
});

describe('formatSpeed', () => {
  it.each([
    [86_400_000, '86 MB/s'],
    [4_250_000, '4.3 MB/s'],
    [0, '0.0 MB/s'],
  ])('shows %d bytes per second as %s', (bytes, shown) => {
    expect(formatSpeed(bytes)).toBe(shown);
  });
});
