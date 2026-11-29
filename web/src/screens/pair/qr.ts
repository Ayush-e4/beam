import type { QrCode } from '../../beam/model';

/**
 * Draws a QR code as one SVG path in module units: each run of dark modules in a row becomes a
 * single rectangle, which keeps the path short and the edges crisp.
 */
export function qrPath({ size, modules }: QrCode): string {
  if (modules.length !== size * size) {
    throw new Error(`A ${String(size)}×${String(size)} code needs ${String(size * size)} modules`);
  }
  const parts: string[] = [];
  for (let y = 0; y < size; y += 1) {
    let x = 0;
    while (x < size) {
      if (modules[y * size + x] !== 1) {
        x += 1;
        continue;
      }
      const start = x;
      while (x < size && modules[y * size + x] === 1) {
        x += 1;
      }
      const run = x - start;
      parts.push(`M${String(start)} ${String(y)}h${String(run)}v1h-${String(run)}z`);
    }
  }
  return parts.join('');
}
