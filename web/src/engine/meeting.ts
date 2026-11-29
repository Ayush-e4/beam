/**
 * Finding a trusted phone again, in the worker: wait in the room only the two of them can
 * derive, try each offer the phone posts (the room may hand over an older one first), and
 * rejoin when the room expires.
 */
import { connectToPhone, type Session } from './connect';
import { fromHex, toHex } from './hex';
import { BeamConnection, BeamHandshake, type Identity } from './pkg/beam_web.js';
import { CIPHER } from './pairing';
import type { TrustedPhone } from './protocol';
import { ROOM_EXPIRED, RoomClosed, roomMessages, roomUrl } from './room';

export interface Met {
  connection: BeamConnection;
  session: Session;
}

/** Waits after a failure before trying again, doubling up to a minute. */
const FIRST_RETRY_MS = 2000;
const LAST_RETRY_MS = 60_000;

function sleep(ms: number, signal: AbortSignal): Promise<void> {
  return new Promise((resolve) => {
    const timer = setTimeout(resolve, ms);
    signal.addEventListener('abort', () => {
      clearTimeout(timer);
      resolve();
    });
  });
}

/** One wait in the room: the first offer that opens a connection, or an error. */
async function meetOnce(
  identity: Identity,
  phone: TrustedPhone,
  signalUrl: string,
  signal: AbortSignal,
): Promise<Met | null> {
  const phoneKey = fromHex(phone.key);
  const meeting = identity.meet(phoneKey);
  const url = roomUrl(signalUrl, toHex(meeting.room));
  for await (const sealed of roomMessages(url, signal)) {
    let address;
    try {
      const offer = meeting.openOffer(sealed);
      address = { addresses: offer.addresses, certificateHash: offer.certificateHash };
    } catch (error) {
      console.warn('Ignored a message that was not from the phone', error);
      continue;
    }
    try {
      const session = await connectToPhone(address, signal);
      try {
        const handshake = BeamHandshake.knownDevice(identity, CIPHER, phoneKey);
        const { readable, writable } = session.stream;
        const connection = await BeamConnection.establish(handshake, readable, writable);
        return { connection, session };
      } catch (error) {
        session.transport.close();
        throw error;
      }
    } catch (error) {
      console.warn('That offer did not lead to the phone; waiting for the next', error);
    }
  }
  return null;
}

/** Keeps waiting for the phone until it links or `signal` aborts (then null). */
export async function meetPhone(
  identity: Identity,
  phone: TrustedPhone,
  signalUrl: string,
  signal: AbortSignal,
): Promise<Met | null> {
  let retry = FIRST_RETRY_MS;
  while (!signal.aborted) {
    try {
      const met = await meetOnce(identity, phone, signalUrl, signal);
      if (met) {
        return met;
      }
    } catch (error) {
      if (error instanceof RoomClosed && error.code === ROOM_EXPIRED) {
        retry = FIRST_RETRY_MS;
        continue;
      }
      console.warn('Waiting for the phone failed; trying again', error);
      await sleep(retry, signal);
      retry = Math.min(retry * 2, LAST_RETRY_MS);
    }
  }
  return null;
}
