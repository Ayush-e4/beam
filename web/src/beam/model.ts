/** A device on the other end of the beam. */
export interface Device {
  /** The device ID from its public key, shown shortened in Settings. */
  id: string;
  /** The name the user gave it, such as "Galaxy S21 FE". */
  name: string;
}

/** How the link to the phone stands. The beamline draws one look per kind (docs/design.md). */
export type LinkState =
  /** No phone paired yet. */
  | { kind: 'off' }
  /** A trusted phone is known but not here yet. */
  | { kind: 'searching'; phone: Device }
  /** Linked and idle. */
  | { kind: 'linked'; phone: Device }
  /** Files are moving. */
  | { kind: 'inFlight'; phone: Device; bytesPerSecond: number }
  /** The phone offered files and waits for a yes. */
  | { kind: 'held'; phone: Device }
  /** The link dropped and Beam is trying again. */
  | { kind: 'lost'; phone: Device };

export type LinkKind = LinkState['kind'];

/** A QR code as a square of modules, row by row; 1 is dark. */
export interface QrCode {
  size: number;
  modules: Uint8Array;
}

/** Why pairing could not go on. Each one has its own message and way out. */
export type PairingProblem =
  'expired' | 'offline' | 'unreachable' | 'rejected' | 'unsupported' | 'engine';

/** Where pairing with a new phone stands. */
export type PairingState =
  /** The engine is loading and making a code. */
  | { kind: 'starting' }
  /** The code is on screen, waiting for the phone to scan it. */
  | {
      kind: 'waiting';
      qr: QrCode;
      issuedAt: number;
      expiresAt: number;
      /** The code's text and signaling room, kept on the drawn code for end-to-end tests. */
      invite?: string;
      room?: string;
    }
  /** The phone scanned the code; the beam is opening. */
  | { kind: 'connecting' }
  /**
   * The beam is open. Both screens show the same verification code; the user checks it and
   * names the phone before it is trusted.
   */
  | { kind: 'confirm'; code: string; phoneName: string }
  /** Pairing stopped. */
  | { kind: 'failed'; problem: PairingProblem };

/** What a clipboard item holds, as the engine labels it. */
export type ClipKind = 'text' | 'link' | 'code' | 'image';

/** One item on the shared clipboard, in either direction. */
export interface ClipEntry {
  id: string;
  /** Who copied it: the phone, or this browser (sent to the phone). */
  from: 'phone' | 'browser';
  kind: ClipKind;
  /** The text, for every kind but images. */
  text?: string;
  /** The one-time code in the text, ready to paste. */
  code?: string;
  /** An image, as an object URL with its type (`image/png`) and size in bytes. */
  image?: { url: string; mime: string; bytes: number };
  /** Passwords and codes: masked, and never kept in history. */
  sensitive: boolean;
  /** When it was copied, in milliseconds since the epoch. */
  at: number;
  /** Items from the phone: whether Beam put it on this computer's clipboard (browsers can refuse). */
  onClipboard: boolean;
}

/** One file in a transfer, by its path relative to what was picked. */
export interface TransferFile {
  path: string;
  size: number;
}

/** Where a transfer stands. */
export type TransferStatus =
  /** Bytes are moving. */
  | 'moving'
  /** Received into this browser's storage; waiting to be saved somewhere the user can see. */
  | 'landed'
  /** Received and saved, or sent and delivered. */
  | 'done'
  /** The other side said no. */
  | 'declined'
  /** Stopped by either side. */
  | 'cancelled'
  /** Something went wrong; `problem` says what. */
  | 'failed';

/** Files moving, or moved, between the phone and this browser. */
export interface Transfer {
  id: string;
  /** `in`: from the phone to this browser. `out`: from this browser to the phone. */
  direction: 'in' | 'out';
  files: TransferFile[];
  totalBytes: number;
  doneBytes: number;
  /** The recent speed, in bytes per second. */
  bytesPerSecond: number;
  status: TransferStatus;
  /** For failed transfers: what went wrong and what to do, in one sentence. */
  problem?: string;
  /** When it started, or when it ended once it has. */
  at: number;
}

/** Files the phone wants to send, waiting for a yes or no. */
export interface IncomingOffer {
  id: string;
  files: TransferFile[];
  totalBytes: number;
}
