/**
 * The messages between the page and the engine worker. The worker owns the engine, the keys
 * and every connection; the page owns the screen and the clipboard (workers can't reach it).
 */
import type {
  IncomingOffer,
  PairingProblem,
  QrCode,
  TransferFile,
  TransferStatus,
} from '../beam/model';

/** A phone this browser trusts, as stored in IndexedDB. */
export interface TrustedPhone {
  /** Its public key, in hex: what the browser checks on every connection. */
  key: string;
  /** Its device ID, shown in Settings. */
  deviceId: string;
  /** The name the user gave it when pairing. */
  name: string;
  pairedAt: number;
}

/** A clipboard item from the phone, as the engine hands it over. */
export interface PhoneClip {
  kind: 'text' | 'link' | 'code' | 'image';
  text?: string;
  code?: string;
  image?: { mime: string; bytes: Uint8Array<ArrayBuffer> };
  sensitive: boolean;
}

/** What the page asks the worker to do. */
export type Command =
  | { type: 'start'; browserName: string; signalUrl: string }
  | { type: 'newCode' }
  | { type: 'confirmPhone'; name: string }
  | { type: 'rejectPhone' }
  | { type: 'sendText'; id: number; text: string }
  | { type: 'sendImage'; id: number; mime: string; bytes: Uint8Array }
  | { type: 'sendFiles'; id: string; files: File[] }
  /** Stops transfer `id` in either direction. */
  | { type: 'cancelTransfer'; id: string }
  /** Says yes or no to the phone's offer `id`. */
  | { type: 'answerOffer'; id: string; accept: boolean }
  /** Hands over transfer `id`'s received files, to save them. */
  | { type: 'readTransfer'; id: string }
  /** Transfer `id` is saved: it no longer comes back after a reload. Its files stay for now. */
  | { type: 'releaseTransfer'; id: string }
  /** Transfer `id` is saved or dismissed: its files leave this browser's storage. */
  | { type: 'forgetTransfer'; id: string };

/** A transfer as the worker reports it; the page adds the timing. */
export interface TransferUpdate {
  id: string;
  direction: 'in' | 'out';
  files: TransferFile[];
  totalBytes: number;
  doneBytes: number;
  status: TransferStatus;
  problem?: string;
  /** When it ended, for one brought back after a reload; the page dates the others. */
  at?: number;
}

/** A received file, ready to save. */
export interface ReceivedFile {
  /** Where it goes, relative to the folder it is saved in. */
  path: string;
  file: File;
}

/** Where pairing stands, from the worker's side. */
export type PairingUpdate =
  | {
      kind: 'waiting';
      qr: QrCode;
      /** The code's text and its signaling room (hex); the end-to-end test reads them. */
      invite: string;
      room: string;
      issuedAt: number;
      expiresAt: number;
    }
  | { kind: 'connecting' }
  | { kind: 'confirm'; code: string; phoneName: string }
  | { kind: 'paired'; phone: TrustedPhone }
  | { kind: 'failed'; problem: PairingProblem };

/** Where the link to a trusted phone stands. */
export type LinkUpdate =
  | { kind: 'searching'; phone: TrustedPhone }
  | { kind: 'linked'; phone: TrustedPhone }
  | { kind: 'lost'; phone: TrustedPhone };

/** What the worker tells the page. */
export type EngineEvent =
  | { type: 'started'; phones: TrustedPhone[] }
  /** The engine can't run here: no WebTransport, no storage, or it failed to load. */
  | { type: 'unavailable'; problem: 'unsupported' | 'engine' }
  | { type: 'pairing'; update: PairingUpdate }
  | { type: 'link'; update: LinkUpdate }
  | { type: 'clip'; clip: PhoneClip }
  /** A send finished; `delivered` is false when it failed. */
  | { type: 'sent'; id: number; delivered: boolean }
  /** A transfer started, moved on or ended. */
  | { type: 'transfer'; transfer: TransferUpdate }
  /** The phone offers files (or, with null, the offer is no longer waiting). */
  | { type: 'offer'; offer: IncomingOffer | null }
  /** The files `readTransfer` asked for; null if they are gone. */
  | { type: 'received'; id: string; files: ReceivedFile[] | null };
