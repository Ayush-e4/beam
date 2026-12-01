// Draws the app icons in web/public/icons: the wordmark's laser dot and short fading beam on
// an ink tile. Run it after changing the mark or the colours: `node scripts/icons.mjs`.
// Uses only Node's built-in modules, so it needs nothing installed.
import { mkdir, writeFile } from 'node:fs/promises';
import path from 'node:path';
import { crc32, deflateSync } from 'node:zlib';

// From packages/ui/src/tokens.ts (light theme): `ink` behind the mark, `laser` for the mark.
const INK = [0x0c, 0x0d, 0x10];
const LASER = [0xff, 0x4a, 0x1c];
/** The glow ring around the dot, as in web/src/ui/logo.css. */
const RING_ALPHA = 0.14;
/** Samples per pixel side, for smooth edges. */
const SAMPLES = 4;

// The mark in logo.css units: an 11-unit dot with a 4-unit ring, then a 22 × 2 tail.
const DOT_RADIUS = 5.5;
const RING_RADIUS = DOT_RADIUS + 4;
const TAIL_LENGTH = 22;
const TAIL_HALF_HEIGHT = 1;
/** From the ring's left edge to the tail's end, so the mark can be centred. */
const MARK_WIDTH = RING_RADIUS + DOT_RADIUS + TAIL_LENGTH;

const ICONS = [
    // Shown as they are (browser tabs, desktop launchers): a rounded tile.
    { file: 'icon-192.png', size: 192, markWidth: 0.66, corner: 0.2 },
    { file: 'icon-512.png', size: 512, markWidth: 0.66, corner: 0.2 },
    // Cropped by the system: full bleed, the mark inside the central safe circle.
    { file: 'icon-maskable-512.png', size: 512, markWidth: 0.56, corner: 0 },
    // iOS rounds the corners itself and wants no transparency.
    { file: 'apple-touch-icon.png', size: 180, markWidth: 0.66, corner: 0 },
];

/** How much of each layer covers the point (x, y), in a `size` × `size` icon. */
function layers(x, y, { size, markWidth, corner }) {
    const unit = (size * markWidth) / MARK_WIDTH;
    const cx = size / 2 - (MARK_WIDTH / 2 - RING_RADIUS) * unit;
    const cy = size / 2;
    const distance = Math.hypot(x - cx, y - cy) / unit;
    const tailStart = cx + DOT_RADIUS * unit;
    const along = (x - tailStart) / (TAIL_LENGTH * unit);
    const inTail = along >= 0 && along <= 1 && Math.abs(y - cy) <= TAIL_HALF_HEIGHT * unit;
    return [
        { color: INK, alpha: inTile(x, y, size, corner * size) ? 1 : 0 },
        { color: LASER, alpha: distance <= RING_RADIUS ? RING_ALPHA : 0 },
        { color: LASER, alpha: inTail ? 1 - along : 0 },
        { color: LASER, alpha: distance <= DOT_RADIUS ? 1 : 0 },
    ];
}

function inTile(x, y, size, radius) {
    const dx = Math.max(radius - x, x - (size - radius), 0);
    const dy = Math.max(radius - y, y - (size - radius), 0);
    return Math.hypot(dx, dy) <= radius;
}

/** Composites the layers at (x, y) over transparency, as premultiplied RGBA. */
function sample(x, y, icon) {
    let [r, g, b, a] = [0, 0, 0, 0];
    for (const { color, alpha } of layers(x, y, icon)) {
        r = color[0] * alpha + r * (1 - alpha);
        g = color[1] * alpha + g * (1 - alpha);
        b = color[2] * alpha + b * (1 - alpha);
        a = alpha + a * (1 - alpha);
    }
    return [r, g, b, a];
}

/** The icon's pixels, one PNG scanline per row (a filter byte, then RGBA). */
function pixels(icon) {
    const { size } = icon;
    const rows = Buffer.alloc(size * (1 + size * 4));
    for (let y = 0; y < size; y++) {
        const row = y * (1 + size * 4);
        for (let x = 0; x < size; x++) {
            const sum = [0, 0, 0, 0];
            for (let sy = 0; sy < SAMPLES; sy++) {
                for (let sx = 0; sx < SAMPLES; sx++) {
                    const point = sample(x + (sx + 0.5) / SAMPLES, y + (sy + 0.5) / SAMPLES, icon);
                    point.forEach((value, i) => (sum[i] += value / SAMPLES ** 2));
                }
            }
            const alpha = sum[3];
            const at = row + 1 + x * 4;
            for (let i = 0; i < 3; i++) {
                rows[at + i] = alpha > 0 ? Math.round(sum[i] / alpha) : 0;
            }
            rows[at + 3] = Math.round(alpha * 255);
        }
    }
    return rows;
}

function chunk(type, data) {
    const length = Buffer.alloc(4);
    length.writeUInt32BE(data.length);
    const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
    const crc = Buffer.alloc(4);
    crc.writeUInt32BE(crc32(body));
    return Buffer.concat([length, body, crc]);
}

function png(icon) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(icon.size, 0);
    header.writeUInt32BE(icon.size, 4);
    header.set([8, 6, 0, 0, 0], 8); // 8-bit RGBA, no interlace
    return Buffer.concat([
        Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
        chunk('IHDR', header),
        chunk('IDAT', deflateSync(pixels(icon), { level: 9 })),
        chunk('IEND', Buffer.alloc(0)),
    ]);
}

const out = path.join(import.meta.dirname, '..', 'public', 'icons');
await mkdir(out, { recursive: true });
for (const icon of ICONS) {
    await writeFile(path.join(out, icon.file), png(icon));
    console.log(`Wrote ${icon.file}`);
}
