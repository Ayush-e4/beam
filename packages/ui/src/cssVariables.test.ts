import { cssDeclarations, cssVariables } from './cssVariables';
import { colors, fonts } from './tokens';

describe('cssVariables', () => {
  it('maps every token group to custom properties', () => {
    const vars = cssVariables('light');

    expect(vars['--beam-color-ground']).toBe(colors.light.ground);
    expect(vars['--beam-color-laser-text']).toBe(colors.light.laserText);
    expect(vars['--beam-color-text2']).toBe(colors.light.text2);
    expect(vars['--beam-font-mono']).toBe(fonts.mono);
    expect(vars['--beam-radius-full']).toBe('9999px');
    expect(vars['--beam-duration-fast']).toBe('120ms');
    expect(vars['--beam-easing-in-out']).toMatch(/^cubic-bezier/);
  });

  it('uses the requested theme', () => {
    expect(cssVariables('dark')['--beam-color-ground']).toBe(colors.dark.ground);
  });

  it('gives both themes the same set of variables', () => {
    expect(Object.keys(cssVariables('dark'))).toEqual(Object.keys(cssVariables('light')));
  });
});

describe('cssDeclarations', () => {
  it('writes one declaration per variable', () => {
    const lines = cssDeclarations('light').split('\n');

    expect(lines).toHaveLength(Object.keys(cssVariables('light')).length);
    expect(lines).toContain(`--beam-color-laser: ${colors.light.laser};`);
  });
});
