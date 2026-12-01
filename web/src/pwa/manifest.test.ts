import { colors } from '@beam/ui';

import indexHtml from '../../index.html?raw';
import manifestText from '../../public/manifest.webmanifest?raw';

interface Manifest {
  name: string;
  short_name: string;
  display: string;
  background_color: string;
  theme_color: string;
  icons: { src: string; sizes: string; purpose: string }[];
}

const manifest = JSON.parse(manifestText) as Manifest;
const page = new DOMParser().parseFromString(indexHtml, 'text/html');

describe('web app manifest', () => {
  it('installs as Beam, in its own window', () => {
    expect(manifest).toMatchObject({ name: 'Beam', short_name: 'Beam', display: 'standalone' });
  });

  it('takes its colours from the theme the app shows', () => {
    expect(manifest.background_color).toBe(colors.light.paper);
    expect(manifest.theme_color).toBe(colors.light.paper);
    const themeColor = page.querySelector('meta[name="theme-color"]');
    expect(themeColor?.getAttribute('content')).toBe(colors.light.paper);
  });

  it('has the icons install needs', () => {
    const icons = manifest.icons.map(({ sizes, purpose }) => `${sizes} ${purpose}`);
    expect(icons).toEqual(['192x192 any', '512x512 any', '512x512 maskable']);
  });

  it('is linked from the page with the Apple touch icon', () => {
    expect(page.querySelector('link[rel="manifest"]')?.getAttribute('href')).toBe(
      '/manifest.webmanifest',
    );
    expect(page.querySelector('link[rel="apple-touch-icon"]')).not.toBeNull();
  });
});
