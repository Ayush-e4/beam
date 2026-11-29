import type {
  ClipEntry,
  Device,
  IncomingOffer,
  LinkState,
  PairingState,
  QrCode,
  Transfer,
} from '../beam/model';

import { SAMPLE_CLIPS } from './clipSamples';
import { SAMPLE_OFFER } from './fileSamples';

/** Sample data for the preview only; never shipped (the preview is dev-only). */
export const SAMPLE_PHONE: Device = { id: '7f3a9c21e5b8', name: 'Galaxy S21 FE' };

/** A code-shaped pattern with the three finder squares. It is not a real, scannable code. */
export function sampleQr(size = 29): QrCode {
  const modules = new Uint8Array(size * size);
  let seed = 20261129;
  const random = () => {
    seed = (seed * 1103515245 + 12345) % 2147483648;
    return seed / 2147483648;
  };
  for (let index = 0; index < modules.length; index += 1) {
    modules[index] = random() < 0.48 ? 1 : 0;
  }
  const finder = (left: number, top: number) => {
    for (let y = -1; y <= 7; y += 1) {
      for (let x = -1; x <= 7; x += 1) {
        const column = left + x;
        const row = top + y;
        if (column < 0 || row < 0 || column >= size || row >= size) {
          continue;
        }
        const ring = Math.max(Math.abs(x - 3), Math.abs(y - 3));
        modules[row * size + column] = ring === 3 || ring <= 1 ? 1 : 0;
      }
    }
  };
  finder(0, 0);
  finder(size - 7, 0);
  finder(0, size - 7);
  return { size, modules };
}

export interface Scenario {
  name: string;
  link: LinkState;
  pairing: PairingState;
  clips?: ClipEntry[];
  transfers?: Transfer[];
  offer?: IncomingOffer;
}

const waiting = (): PairingState => {
  const issuedAt = Date.now() - 19_000;
  return { kind: 'waiting', qr: sampleQr(), issuedAt, expiresAt: issuedAt + 600_000 };
};

export const SCENARIOS: Scenario[] = [
  { name: 'Pairing: starting', link: { kind: 'off' }, pairing: { kind: 'starting' } },
  { name: 'Pairing: waiting', link: { kind: 'off' }, pairing: waiting() },
  { name: 'Pairing: phone found', link: { kind: 'off' }, pairing: { kind: 'connecting' } },
  {
    name: 'Pairing: check the code',
    link: { kind: 'off' },
    pairing: { kind: 'confirm', code: '042917', phoneName: 'Galaxy S21 FE' },
  },
  ...(['expired', 'offline', 'unreachable', 'rejected', 'unsupported', 'engine'] as const).map(
    (problem): Scenario => ({
      name: `Pairing failed: ${problem}`,
      link: { kind: 'off' },
      pairing: { kind: 'failed', problem },
    }),
  ),
  {
    name: 'Beam: linked',
    link: { kind: 'linked', phone: SAMPLE_PHONE },
    pairing: waiting(),
    clips: SAMPLE_CLIPS,
  },
  {
    name: 'Files: nothing yet',
    link: { kind: 'linked', phone: SAMPLE_PHONE },
    pairing: waiting(),
    transfers: [],
  },
  {
    name: 'Files: phone offers files',
    link: { kind: 'held', phone: SAMPLE_PHONE },
    pairing: waiting(),
    offer: SAMPLE_OFFER,
  },
  {
    name: 'Clipboard: empty',
    link: { kind: 'linked', phone: SAMPLE_PHONE },
    pairing: waiting(),
    clips: [],
  },
  {
    name: 'Clipboard: text held back',
    link: { kind: 'linked', phone: SAMPLE_PHONE },
    pairing: waiting(),
    clips: SAMPLE_CLIPS.slice(4),
  },
  {
    name: 'Beam: in flight',
    link: { kind: 'inFlight', phone: SAMPLE_PHONE, bytesPerSecond: 86_400_000 },
    pairing: waiting(),
  },
  { name: 'Beam: searching', link: { kind: 'searching', phone: SAMPLE_PHONE }, pairing: waiting() },
  { name: 'Beam: held', link: { kind: 'held', phone: SAMPLE_PHONE }, pairing: waiting() },
  { name: 'Beam: lost', link: { kind: 'lost', phone: SAMPLE_PHONE }, pairing: waiting() },
];
