/**
 * Cutting a transfer's stream when the person cancels it, as a fallback: the transfer gets
 * the cancel signal itself and tells the phone first.
 */

/** How long a cancelled transfer may take to tell the phone before its stream is cut. */
const STOP_GRACE_MS = 2_000;

/** A signal that aborts `STOP_GRACE_MS` after `signal` does. */
export function afterGrace(signal: AbortSignal): AbortSignal {
  const later = new AbortController();
  const cut = () => {
    setTimeout(() => {
      later.abort();
    }, STOP_GRACE_MS);
  };
  if (signal.aborted) {
    cut();
  } else {
    signal.addEventListener('abort', cut, { once: true });
  }
  return later.signal;
}

/**
 * `stream`'s halves behind pipes that `signal` cuts: aborting resets the stream, which ends the
 * transfer on it at both ends. Transfers get the cancel signal itself, so they tell the phone
 * first; the pipes get it `STOP_GRACE_MS` later ({@link afterGrace}), in case they can't.
 */
export function abortable(stream: WebTransportBidirectionalStream, signal: AbortSignal) {
  const inbound = new TransformStream<Uint8Array, Uint8Array>();
  const outbound = new TransformStream<Uint8Array, Uint8Array>();
  const ignore = () => undefined; // the transfer itself reports the failure
  stream.readable.pipeTo(inbound.writable, { signal }).catch(ignore);
  const toPhone = stream.writable as WritableStream<Uint8Array>;
  outbound.readable.pipeTo(toPhone, { signal }).catch(ignore);
  return { readable: inbound.readable, writable: outbound.writable };
}
