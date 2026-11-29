import { fromHex, toHex } from './hex';

describe('hex', () => {
  it('round-trips bytes', () => {
    const bytes = Uint8Array.from([0, 15, 160, 255]);
    expect(toHex(bytes)).toBe('000fa0ff');
    expect(fromHex('000fa0ff')).toEqual(bytes);
  });

  it('refuses what is not hex', () => {
    expect(() => fromHex('abc')).toThrow(/hex/);
    expect(() => fromHex('zz')).toThrow(/hex/);
  });
});
