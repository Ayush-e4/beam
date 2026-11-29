/**
 * Pairing a new phone, in the worker: show a code, wait in its signaling room for the phone's
 * offer, connect, swap names, then wait for the user to check the verification code.
 */
import { connectToPhone, type Session } from './connect';
import { toHex } from './hex';
import { BeamConnection, BeamHandshake, Invite, type Identity } from './pkg/beam_web.js';
import { pairingProblem } from './problems';
import type { EngineEvent, TrustedPhone } from './protocol';
import { roomMessages, roomUrl } from './room';
import type { Storage } from './storage';

/** ChaCha20-Poly1305: faster than AES-GCM in WebAssembly (measured 2026-11-26). */
export const CIPHER = 'chacha-poly';

/** A code works while its room is open: 10 minutes (`signal/src/room-rules.ts`). */
const CODE_LIFETIME_MS = 10 * 60 * 1000;

export interface PairingDeps {
  identity: Identity;
  storage: Storage;
  browserName: string;
  signalUrl: string;
  post: (event: EngineEvent) => void;
  /** The user trusted the phone: the connection is now theirs to keep. */
  onPaired: (phone: TrustedPhone, connection: BeamConnection, session: Session) => void;
}

export class Pairing {
  private attempt: AbortController | null = null;
  private answer: ((name: string | null) => void) | null = null;

  constructor(private readonly deps: PairingDeps) {}

  /** Starts over with a fresh code; any earlier attempt stops. */
  async newCode(): Promise<void> {
    this.attempt?.abort();
    const attempt = new AbortController();
    this.attempt = attempt;
    try {
      await this.run(attempt.signal);
    } catch (error) {
      if (!attempt.signal.aborted) {
        console.warn('Pairing stopped', error);
        this.deps.post({
          type: 'pairing',
          update: { kind: 'failed', problem: pairingProblem(error) },
        });
      }
    }
  }

  /** The codes match: trust the phone under this name. */
  confirm(name: string): void {
    this.answer?.(name);
  }

  /** The codes differ: drop the phone. */
  reject(): void {
    this.answer?.(null);
  }

  private async run(signal: AbortSignal): Promise<void> {
    const { identity, post } = this.deps;
    const invite = new Invite(identity, CIPHER);
    const qr = invite.qr();
    const issuedAt = Date.now();
    post({
      type: 'pairing',
      update: {
        kind: 'waiting',
        qr: { size: qr.size, modules: qr.modules },
        invite: invite.text(),
        room: toHex(invite.room),
        issuedAt,
        expiresAt: issuedAt + CODE_LIFETIME_MS,
      },
    });
    qr.free();

    const offer = await this.waitForOffer(invite, signal);
    post({ type: 'pairing', update: { kind: 'connecting' } });
    const session = await connectToPhone(offer, signal);
    try {
      const handshake = BeamHandshake.pairing(identity, invite);
      const { readable, writable } = session.stream;
      const connection = await BeamConnection.establish(handshake, readable, writable);
      const phone = await connection.introduce(this.deps.browserName, identity.discoveryKey);
      post({
        type: 'pairing',
        update: { kind: 'confirm', code: connection.verificationCode, phoneName: phone.name },
      });
      const name = await this.waitForAnswer(signal);
      if (name === null) {
        session.transport.close();
        post({ type: 'pairing', update: { kind: 'failed', problem: 'rejected' } });
        return;
      }
      const trusted: TrustedPhone = {
        key: toHex(phone.publicKey),
        deviceId: phone.deviceId,
        name,
        pairedAt: Date.now(),
      };
      await this.deps.storage.savePhone(trusted);
      post({ type: 'pairing', update: { kind: 'paired', phone: trusted } });
      this.deps.onPaired(trusted, connection, session);
    } catch (error) {
      session.transport.close();
      throw error;
    }
  }

  /** The first message in the code's room that opens with this invite. */
  private async waitForOffer(invite: Invite, signal: AbortSignal) {
    const url = roomUrl(this.deps.signalUrl, toHex(invite.room));
    for await (const sealed of roomMessages(url, signal)) {
      try {
        const offer = invite.openOffer(sealed);
        return { addresses: offer.addresses, certificateHash: offer.certificateHash };
      } catch (error) {
        console.warn('Ignored a message that was not for this code', error);
      }
    }
    throw new Error('Pairing was stopped');
  }

  private waitForAnswer(signal: AbortSignal): Promise<string | null> {
    return new Promise((resolve) => {
      this.answer = (name) => {
        this.answer = null;
        resolve(name);
      };
      signal.addEventListener('abort', () => {
        resolve(null);
      });
    });
  }
}
