import type { ClipEntry } from '../../beam/model';

import { clipDetails, clipPreview, imageFileName, kindLabel, safeHref, shortUrl } from './clipText';

const base: ClipEntry = {
  id: '1',
  from: 'phone',
  kind: 'text',
  text: 'Meet at\n the north entrance',
  sensitive: false,
  at: 0,
  onClipboard: true,
};

describe('clip text', () => {
  it('describes an item for the list', () => {
    expect(clipPreview(base)).toBe('Meet at the north entrance');
    expect(clipDetails(base, 'Galaxy S21 FE')).toBe('Text · from Galaxy S21 FE');
    expect(
      clipDetails(
        {
          ...base,
          from: 'browser',
          kind: 'image',
          image: { url: 'blob:x', mime: 'image/png', bytes: 300_000 },
        },
        'Galaxy S21 FE',
      ),
    ).toBe('Image · 300 KB · sent to Galaxy S21 FE');
  });

  it('notices a code inside ordinary text', () => {
    expect(kindLabel({ ...base, code: '482913' })).toBe('Text with a code');
    expect(kindLabel({ ...base, kind: 'code', code: '482913' })).toBe('One-time code');
  });

  it('shows links without their scheme', () => {
    expect(clipPreview({ ...base, kind: 'link', text: 'https://example.com/a' })).toBe(
      'example.com/a',
    );
  });

  it('shortens links for display', () => {
    expect(shortUrl('https://example.com/booking/7Q2K/')).toBe('example.com/booking/7Q2K');
  });

  it('only opens web links', () => {
    expect(safeHref('https://example.com/a')).toBe('https://example.com/a');
    expect(safeHref('javascript:alert(1)')).toBeNull();
    expect(safeHref('not a link')).toBeNull();
  });
});

describe('imageFileName', () => {
  it('names a saved image after when it was copied', () => {
    const at = new Date(2026, 10, 29, 10, 46).getTime();
    expect(
      imageFileName({
        ...base,
        kind: 'image',
        at,
        image: { url: 'blob:x', mime: 'image/jpeg', bytes: 1 },
      }),
    ).toBe('Beam image 2026-11-29 10.46.jpg');
  });
});
