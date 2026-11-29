import { qrPath } from './qr';

describe('qrPath', () => {
  it('joins each run of dark modules into one rectangle', () => {
    // 1 1 0
    // 0 0 0
    // 1 0 1
    const modules = Uint8Array.from([1, 1, 0, 0, 0, 0, 1, 0, 1]);

    expect(qrPath({ size: 3, modules })).toBe('M0 0h2v1h-2zM0 2h1v1h-1zM2 2h1v1h-1z');
  });

  it('draws nothing for a light code', () => {
    expect(qrPath({ size: 2, modules: new Uint8Array(4) })).toBe('');
  });

  it('refuses modules that do not fill the square', () => {
    expect(() => qrPath({ size: 3, modules: new Uint8Array(8) })).toThrow(/9 modules/);
  });
});
