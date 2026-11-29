import { cssDeclarations } from '@beam/ui';

const STYLE_ID = 'beam-tokens';

/**
 * The theme's CSS: light tokens on `:root`, dark tokens when `<html data-theme="dark">`.
 * The app stays light until the dark theme has been reviewed and Settings can switch it.
 */
export function themeCss(): string {
  return [
    `:root {\ncolor-scheme: light;\n${cssDeclarations('light')}\n}`,
    `:root[data-theme='dark'] {\ncolor-scheme: dark;\n${cssDeclarations('dark')}\n}`,
  ].join('\n');
}

/** Adds the token stylesheet to the document once; later calls do nothing. */
export function installTheme(doc: Document = document): void {
  if (doc.getElementById(STYLE_ID)) {
    return;
  }
  const style = doc.createElement('style');
  style.id = STYLE_ID;
  style.textContent = themeCss();
  doc.head.append(style);
}
