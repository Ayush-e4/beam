/**
 * Opening a WebTransport session to the phone. Its offer lists every address it listens on;
 * the browser tries them in turn, pinning the certificate the offer names, and keeps the first
 * that answers.
 */

/** Where the phone accepts a session, from its offer in the signaling room. */
export interface PhoneAddress {
  addresses: string[];
  certificateHash: Uint8Array;
}

/** A session with the phone and the stream the handshake runs on. */
export interface Session {
  transport: WebTransport;
  stream: WebTransportBidirectionalStream;
}

/** None of the phone's addresses answered. */
export class PhoneUnreachable extends Error {
  constructor(tried: number) {
    super(`None of the phone's ${String(tried)} addresses answered`);
    this.name = 'PhoneUnreachable';
  }
}

/** Opens a WebTransport session; tests pass a fake. */
export type TransportFactory = (url: string, options: WebTransportOptions) => WebTransport;

const openTransport: TransportFactory = (url, options) => new WebTransport(url, options);

/** How long one address gets to answer before the next is tried. */
const ADDRESS_TIMEOUT_MS = 5000;

/** Waits for `promise`, but gives up after `ms` or when `signal` aborts; leaves no timer. */
async function within<T>(promise: Promise<T>, ms: number, signal: AbortSignal): Promise<T> {
  let timer: ReturnType<typeof setTimeout> | undefined;
  let onAbort: (() => void) | undefined;
  const stop = new Promise<never>((_, reject) => {
    timer = setTimeout(() => {
      reject(new Error('timed out'));
    }, ms);
    onAbort = () => {
      reject(new Error('aborted'));
    };
    signal.addEventListener('abort', onAbort, { once: true });
  });
  try {
    return await Promise.race([promise, stop]);
  } finally {
    clearTimeout(timer);
    if (onAbort) {
      signal.removeEventListener('abort', onAbort);
    }
  }
}

/** Connects to the first of the phone's addresses that answers. */
export async function connectToPhone(
  phone: PhoneAddress,
  signal: AbortSignal,
  makeTransport: TransportFactory = openTransport,
  timeoutMs = ADDRESS_TIMEOUT_MS,
): Promise<Session> {
  for (const address of phone.addresses) {
    if (signal.aborted) {
      break;
    }
    const transport = makeTransport(`https://${address}/beam`, {
      serverCertificateHashes: [
        { algorithm: 'sha-256', value: new Uint8Array(phone.certificateHash) },
      ],
    });
    try {
      await within(transport.ready, timeoutMs, signal);
      const stream = await transport.createBidirectionalStream();
      return { transport, stream };
    } catch (error) {
      console.warn(`Couldn't reach the phone at ${address}`, error);
      transport.close();
    }
  }
  throw new PhoneUnreachable(phone.addresses.length);
}
