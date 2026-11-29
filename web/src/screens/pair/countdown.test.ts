import { formatCountdown } from './countdown';

describe('formatCountdown', () => {
  it.each([
    [581_000, '9:41'],
    [60_000, '1:00'],
    [400, '0:01'],
    [-5_000, '0:00'],
  ])('shows %d ms as %s', (milliseconds, shown) => {
    expect(formatCountdown(milliseconds)).toBe(shown);
  });
});
