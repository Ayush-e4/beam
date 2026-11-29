import { colors } from '@beam/ui';

import { installTheme, themeCss } from './theme';

describe('themeCss', () => {
  it('puts the light tokens on :root and the dark ones behind data-theme', () => {
    const css = themeCss();

    expect(css).toContain(`--beam-color-laser: ${colors.light.laser};`);
    expect(css).toContain(":root[data-theme='dark']");
    expect(css).toContain(`--beam-color-laser: ${colors.dark.laser};`);
  });
});

describe('installTheme', () => {
  it('adds the token stylesheet once', () => {
    installTheme();
    installTheme();

    expect(document.querySelectorAll('style#beam-tokens')).toHaveLength(1);
  });
});
