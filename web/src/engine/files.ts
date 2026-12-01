/**
 * Files with the linked phone, in the worker. Each transfer runs on a stream of its own in
 * the session the link already has (protocol.md, More streams in a browser's session): this
 * browser opens one to send, the phone opens one to offer files. Every stream starts with
 * Noise IK for the phone's key.
 */
import type { TransferFile } from '../beam/model';

import { category } from './problems';
import {
  BeamConnection,
  BeamHandshake,
  type BeamOffer,
  type Identity,
  type ReceivedTransfer,
} from './pkg/beam_web.js';
import { CIPHER } from './pairing';
import type { EngineEvent, ReceivedFile, TransferUpdate } from './protocol';

type Post = (event: EngineEvent) => void;

/** Received files wait in this browser's storage until saved, even after the link ends. */
const landed = new Map<string, ReceivedTransfer>();

/** What went wrong with a transfer, in one sentence the files screen shows. */
export function transferProblem(error: unknown, phoneName: string): string {
  const kind = category(error);
  if (kind === 'network') {
    return `The link to ${phoneName} dropped. Send again when it is back to continue.`;
  }
  if (kind === 'storage') {
    return 'The files couldn’t be read or stored. Check there is space and pick them again.';
  }
  if (kind === 'cancelled') {
    return `${phoneName} stopped the transfer.`;
  }
  return 'Something went wrong. Try again.';
}

/** Why the phone turned files down, other than the person saying no. */
const REFUSALS: Record<string, string> = {
  'no-space': 'There isn’t enough space on the phone.',
  busy: 'The phone is busy with other files. Try again in a moment.',
};
const REFUSED = 'The phone couldn’t take the files. Try again.';

function listed(files: File[]): TransferFile[] {
  return files.map((file) => ({ path: file.webkitRelativePath || file.name, size: file.size }));
}

/** An offer waiting for the person's answer. */
interface Waiting {
  id: string;
  files: TransferFile[];
  totalBytes: number;
  answer: (accept: boolean) => void;
}

/**
 * `stream`'s halves behind pipes that `signal` cuts: aborting resets the stream, which ends the
 * transfer on it at both ends. The engine holds the halves it is given, so it can't be
 * stopped from outside otherwise.
 */
function abortable(stream: WebTransportBidirectionalStream, signal: AbortSignal) {
  const inbound = new TransformStream<Uint8Array, Uint8Array>();
  const outbound = new TransformStream<Uint8Array, Uint8Array>();
  const ignore = () => undefined; // the transfer itself reports the failure
  stream.readable.pipeTo(inbound.writable, { signal }).catch(ignore);
  const toPhone = stream.writable as WritableStream<Uint8Array>;
  outbound.readable.pipeTo(toPhone, { signal }).catch(ignore);
  return { readable: inbound.readable, writable: outbound.writable };
}

export class LinkFiles {
  private waiting: Waiting | null = null;
  private stopped = false;
  /** Transfers in progress, by ID, to cancel them. */
  private readonly running = new Map<string, AbortController>();
  /** Transfers the person cancelled, which end as cancelled instead of failed. */
  private readonly cancelled = new Set<string>();

  constructor(
    private readonly transport: WebTransport,
    private readonly identity: Identity,
    private readonly phoneKey: Uint8Array,
    private readonly phoneName: string,
    private readonly post: Post,
  ) {}

  /** Sends `files` to the phone as transfer `id`, reporting as it goes. */
  async send(id: string, files: File[]): Promise<void> {
    const update: TransferUpdate = {
      id,
      direction: 'out',
      files: listed(files),
      totalBytes: files.reduce((sum, file) => sum + file.size, 0),
      doneBytes: 0,
      status: 'moving',
    };
    this.post({ type: 'transfer', transfer: update });
    try {
      const stream = await this.transport.createBidirectionalStream();
      const connection = await this.open(abortable(stream, this.track(id)));
      const outcome = await connection.sendFiles(files, (done: number, total: number) => {
        this.post({
          type: 'transfer',
          transfer: { ...update, doneBytes: done, totalBytes: total },
        });
      });
      connection.free();
      const refusal = REFUSALS[outcome];
      const ended: TransferUpdate =
        outcome === 'delivered'
          ? { ...update, doneBytes: update.totalBytes, status: 'done' }
          : outcome === 'declined'
            ? { ...update, status: 'declined' }
            : { ...update, status: 'failed', problem: refusal ?? REFUSED };
      this.post({ type: 'transfer', transfer: ended });
    } catch (error) {
      this.failed(update, error);
    } finally {
      this.running.delete(id);
    }
  }

  /** Stops transfer `id`, if it is still running. */
  cancel(id: string): void {
    const running = this.running.get(id);
    if (running) {
      this.cancelled.add(id);
      running.abort();
    }
  }

  /** Takes the phone's offers until the session closes or `stop` is called. */
  async listen(): Promise<void> {
    const incoming = this.transport
      .incomingBidirectionalStreams as ReadableStream<WebTransportBidirectionalStream>;
    const reader = incoming.getReader();
    try {
      for (;;) {
        const { value: stream, done } = await reader.read();
        if (done || this.stopped) {
          return;
        }
        void this.offered(stream);
      }
    } catch (error) {
      if (!this.stopped) {
        console.warn('The phone can no longer offer files on this link', error);
      }
    } finally {
      reader.releaseLock();
    }
  }

  /** Answers the waiting offer `id`; false if it is no longer waiting. */
  answer(id: string, accept: boolean): boolean {
    const waiting = this.waiting;
    if (waiting?.id !== id) {
      return false;
    }
    this.waiting = null;
    waiting.answer(accept);
    return true;
  }

  /** The link ended: a waiting offer is withdrawn. */
  stop(): void {
    this.stopped = true;
    if (this.waiting) {
      this.waiting.answer(false);
      this.waiting = null;
    }
  }

  private async open(halves: {
    readable: ReadableStream<Uint8Array>;
    writable: WritableStream<Uint8Array>;
  }): Promise<BeamConnection> {
    const handshake = BeamHandshake.knownDevice(this.identity, CIPHER, this.phoneKey);
    return BeamConnection.establish(handshake, halves.readable, halves.writable);
  }

  /** A signal that cancels transfer `id`. */
  private track(id: string): AbortSignal {
    const control = new AbortController();
    this.running.set(id, control);
    return control.signal;
  }

  /** Reports how `update` ended after `error`: cancelled, if the person asked for that. */
  private failed(update: TransferUpdate, error: unknown): void {
    if (this.cancelled.delete(update.id)) {
      this.post({ type: 'transfer', transfer: { ...update, status: 'cancelled' } });
      return;
    }
    console.warn('A transfer failed', error);
    const problem = transferProblem(error, this.phoneName);
    this.post({ type: 'transfer', transfer: { ...update, status: 'failed', problem } });
  }

  /** One offer the phone made on `stream`: asks the person, then receives or declines. */
  private async offered(stream: WebTransportBidirectionalStream): Promise<void> {
    const control = new AbortController();
    let connection: BeamConnection;
    let offer: BeamOffer;
    try {
      connection = await this.open(abortable(stream, control.signal));
      offer = await connection.readOffer();
    } catch (error) {
      console.warn('Ignored a stream that brought no offer', error);
      return;
    }
    const id = `in-${offer.transferId}`;
    const files = offer.files.map(({ path, size }) => ({ path, size }));
    const totalBytes = offer.totalBytes;
    if (this.waiting || this.stopped) {
      await connection.decline(offer).catch(() => undefined); // the phone can ask again later
      return;
    }
    const accept = await new Promise<boolean>((answer) => {
      this.waiting = { id, files, totalBytes, answer };
      this.post({ type: 'offer', offer: { id, files, totalBytes } });
    });
    this.post({ type: 'offer', offer: null });
    if (!accept) {
      await connection.decline(offer).catch((error: unknown) => {
        console.warn('The phone left before hearing no', error);
      });
      return;
    }
    this.running.set(id, control);
    try {
      await this.receive(connection, offer, { id, direction: 'in', files, totalBytes });
    } finally {
      this.running.delete(id);
    }
  }

  private async receive(
    connection: BeamConnection,
    offer: BeamOffer,
    start: Omit<TransferUpdate, 'doneBytes' | 'status'>,
  ): Promise<void> {
    const update: TransferUpdate = { ...start, doneBytes: 0, status: 'moving' };
    this.post({ type: 'transfer', transfer: update });
    try {
      const root = await navigator.storage.getDirectory();
      const received = await connection.receive(offer, root, (done: number, total: number) => {
        this.post({
          type: 'transfer',
          transfer: { ...update, doneBytes: done, totalBytes: total },
        });
      });
      landed.set(update.id, received);
      const done = { ...update, doneBytes: update.totalBytes, status: 'landed' } as const;
      this.post({ type: 'transfer', transfer: done });
    } catch (error) {
      this.failed(update, error);
    }
  }
}

/** The received files of transfer `id`, or null if they are no longer here. */
export async function receivedFiles(id: string): Promise<ReceivedFile[] | null> {
  const received = landed.get(id);
  if (!received) {
    return null;
  }
  return (await received.files()).map(({ path, file }) => ({ path, file }));
}

/** Removes transfer `id`'s received files from this browser's storage. */
export async function forgetReceived(id: string): Promise<void> {
  const received = landed.get(id);
  landed.delete(id);
  await received?.remove();
}
