import { codeGroups, formatBytes, formatDuration, formatWhen } from './format';

describe('formatBytes', () => {
  it.each([
    [0, '0 B'],
    [999, '999 B'],
    [300_000, '300 KB'],
    [1_300_000_000, '1.3 GB'],
    [45_200_000, '45 MB'],
    [3_000, '3 KB'],
    [4_200_000, '4.2 MB'],
  ])('shows %d bytes as %s', (bytes, shown) => {
    expect(formatBytes(bytes)).toBe(shown);
  });
});

describe('formatWhen', () => {
  const now = new Date(2026, 10, 29, 10, 50).getTime();

  it.each([
    [now - 20_000, 'Just now'],
    [now - 4 * 60_000, '4 min ago'],
    [new Date(2026, 10, 29, 8, 5).getTime(), '08:05'],
    [new Date(2026, 10, 27, 18, 0).getTime(), '27 Nov'],
  ])('shows %d', (at, shown) => {
    expect(formatWhen(at, now, 'en-GB')).toBe(shown);
  });
});

describe('codeGroups', () => {
  it.each([
    ['482913', ['482', '913']],
    ['12345678', ['1234', '5678']],
    ['12345', ['12345']],
  ])('groups %s', (code, groups) => {
    expect(codeGroups(code)).toEqual(groups);
  });
});

describe('formatDuration', () => {
  it.each([
    [0.2, '1 s'],
    [4, '4 s'],
    [130, '2 min'],
    [3900, '1 h 5 min'],
    [7200, '2 h'],
  ])('shows %d seconds as %s', (seconds, shown) => {
    expect(formatDuration(seconds)).toBe(shown);
  });
});
