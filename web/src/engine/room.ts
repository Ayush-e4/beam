/**
 * Waiting in a signaling room (`signal/`): the phone posts its sealed offer there, and the
 * room hands every binary message to whoever waits. Text frames are the room's own notices.
 */

/** The room closed after its 10 minutes (`signal/src/room-rules.ts`). */
export const ROOM_EXPIRED = 4002;

/** The room closed the socket, with the code it gave. */
export class RoomClosed extends Error {
  constructor(readonly code: number) {
    super(`The signaling room closed (${String(code)})`);
    this.name = 'RoomClosed';
  }
}

/** The signaling service couldn't be reached at all. */
export class RoomUnreachable extends Error {
  constructor() {
    super('The signaling service could not be reached');
    this.name = 'RoomUnreachable';
  }
}

/** Opens a WebSocket; tests pass a fake. */
export type SocketFactory = (url: string) => WebSocket;

const openSocket: SocketFactory = (url) => new WebSocket(url);

/** The room's address on the signaling service, from its id. */
export function roomUrl(signalUrl: string, roomHex: string): string {
  return `${signalUrl.replace(/\/$/, '')}/rooms/${roomHex}`;
}

/**
 * Every binary message posted in the room, as it arrives, until the caller stops (or `signal`
 * aborts). Throws `RoomClosed` when the room closes the socket, `RoomUnreachable` if it never
 * opened.
 */
export async function* roomMessages(
  url: string,
  signal: AbortSignal,
  makeSocket: SocketFactory = openSocket,
): AsyncGenerator<Uint8Array> {
  let socket: WebSocket;
  try {
    socket = makeSocket(url);
  } catch (error) {
    console.warn('The signaling address is not usable', error);
    throw new RoomUnreachable();
  }
  socket.binaryType = 'arraybuffer';
  const queue: Uint8Array[] = [];
  // Set from the socket's events, so held in an object the loop below re-reads.
  const status: { ended: Error | null; opened: boolean } = { ended: null, opened: false };
  let wake: (() => void) | null = null;
  const notify = () => {
    wake?.();
    wake = null;
  };

  socket.addEventListener('open', () => {
    status.opened = true;
  });
  socket.addEventListener('message', (event: MessageEvent) => {
    if (event.data instanceof ArrayBuffer) {
      queue.push(new Uint8Array(event.data));
      notify();
    }
  });
  socket.addEventListener('close', (event: CloseEvent) => {
    status.ended = status.opened ? new RoomClosed(event.code) : new RoomUnreachable();
    notify();
  });
  const onAbort = () => {
    notify();
  };
  signal.addEventListener('abort', onAbort);

  try {
    for (;;) {
      const next = queue.shift();
      if (next) {
        yield next;
        continue;
      }
      if (signal.aborted) {
        return;
      }
      if (status.ended) {
        throw status.ended;
      }
      await new Promise<void>((resolve) => {
        wake = resolve;
      });
    }
  } finally {
    signal.removeEventListener('abort', onAbort);
    socket.close();
  }
}
