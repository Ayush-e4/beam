import { browserName } from './browserName';

const MAC_CHROME =
  'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36';
const WINDOWS_EDGE =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36 Edg/141.0.0.0';
const MAC_SAFARI =
  'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/19.1 Safari/605.1.15';
const LINUX_FIREFOX = 'Mozilla/5.0 (X11; Linux x86_64; rv:146.0) Gecko/20100101 Firefox/146.0';

describe('browserName', () => {
  it.each([
    [MAC_CHROME, 'Chrome on Mac'],
    [WINDOWS_EDGE, 'Edge on Windows'],
    [MAC_SAFARI, 'Safari on Mac'],
    [LINUX_FIREFOX, 'Firefox on Linux'],
  ])('names %s', (userAgent, name) => {
    expect(browserName({ userAgent })).toBe(name);
  });

  it('prefers the platform the browser reports', () => {
    expect(browserName({ userAgent: MAC_CHROME, platform: 'Windows' })).toBe('Chrome on Windows');
  });

  it('still gives a name for a browser it does not know', () => {
    expect(browserName({ userAgent: 'Something/1.0' })).toBe('This browser');
  });
});
