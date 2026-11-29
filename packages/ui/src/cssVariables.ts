import { colors, durations, easings, fonts, radii, type ThemeName } from './tokens';

/** Converts a camelCase token name to a kebab-case CSS custom property suffix. */
function toKebab(name: string): string {
  return name.replace(/[A-Z]/g, (letter) => `-${letter.toLowerCase()}`);
}

function addGroup(
  variables: Record<string, string>,
  prefix: string,
  group: Readonly<Record<string, string>>,
): void {
  for (const [name, value] of Object.entries(group)) {
    variables[`--beam-${prefix}-${toKebab(name)}`] = value;
  }
}

/**
 * Builds the CSS custom properties for a theme, e.g. `--beam-color-laser-text`,
 * `--beam-font-mono`, `--beam-radius-lg` and `--beam-duration-fast` (`120ms`).
 */
export function cssVariables(theme: ThemeName): Record<string, string> {
  const variables: Record<string, string> = {};

  addGroup(variables, 'color', colors[theme]);
  addGroup(variables, 'font', fonts);
  addGroup(variables, 'radius', radii);
  addGroup(
    variables,
    'duration',
    Object.fromEntries(Object.entries(durations).map(([name, ms]) => [name, `${String(ms)}ms`])),
  );
  addGroup(variables, 'easing', easings);

  return variables;
}

/** Renders the variables of a theme as the body of a CSS rule: `--name: value;` per line. */
export function cssDeclarations(theme: ThemeName): string {
  return Object.entries(cssVariables(theme))
    .map(([name, value]) => `${name}: ${value};`)
    .join('\n');
}
