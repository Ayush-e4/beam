import { contrastRatio } from './contrast';
import { colors, type ColorName, type ThemeName } from './tokens';

const themes: ThemeName[] = ['light', 'dark'];

/** Text must reach 4.5:1 (WCAG AA). */
const textPairs: [ColorName, ColorName][] = [
  ...(['ink', 'text2', 'muted', 'label', 'laserText', 'danger'] as const).flatMap(
    (text): [ColorName, ColorName][] => [
      [text, 'paper'],
      [text, 'ground'],
      [text, 'sunken'],
    ],
  ),
  ['laserText', 'laserTint'],
  ['danger', 'dangerTint'],
  ['onLaser', 'laser'],
  ['onInk', 'ink'],
];

/** Graphics and outlines that carry meaning must reach 3:1 (WCAG 1.4.11). */
const graphicPairs: [ColorName, ColorName][] = [
  ['laser', 'paper'],
  ['laser', 'ground'],
  ['control', 'paper'],
  ['control', 'ground'],
  ['focus', 'paper'],
  ['focus', 'ground'],
];

describe('contrastRatio', () => {
  it('matches the WCAG reference values', () => {
    expect(contrastRatio('#000000', '#ffffff')).toBeCloseTo(21, 5);
    expect(contrastRatio('#777777', '#ffffff')).toBeCloseTo(4.48, 2);
    expect(contrastRatio('#ffffff', '#ffffff')).toBe(1);
  });

  it('rejects colours it cannot read', () => {
    expect(() => contrastRatio('red', '#ffffff')).toThrow(/#rrggbb/);
  });
});

describe.each(themes)('%s theme', (theme) => {
  const palette = colors[theme];

  it.each(textPairs)('%s text on %s is readable', (text, background) => {
    expect(contrastRatio(palette[text], palette[background])).toBeGreaterThanOrEqual(4.5);
  });

  it.each(graphicPairs)('%s on %s is visible', (graphic, background) => {
    expect(contrastRatio(palette[graphic], palette[background])).toBeGreaterThanOrEqual(3);
  });
});
