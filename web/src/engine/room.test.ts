import {
  ROOM_EXPIRED,
  RoomClosed,
  roomMessages,
  RoomUnreachable,
  type SocketFactory,
} from './room';

/** A WebSocket the test drives by hand. */
class FakeSocket extends EventTarget {
  binaryType = 'blob';
  closed = false;
  close() {
    this.closed = true;
  }
  open() {
    this.dispatchEvent(new Event('open'));
  }
  receive(data: ArrayBuffer | string) {
    this.dispatchEvent(new MessageEvent('message', { data }));
  }
  end(code: number) {
    this.dispatchEvent(new CloseEvent('close', { code }));
  }
}

function fake() {
  const socket = new FakeSocket();
  const factory: SocketFactory = () => socket as unknown as WebSocket;
  return { socket, factory };
}

describe('roomMessages', () => {
  it('yields binary messages and skips the room’s text notices', async () => {
    const { socket, factory } = fake();
    const messages = roomMessages('ws://room', new AbortController().signal, factory);
    const first = messages.next();
    socket.open();
    socket.receive('{"type":"joined","peers":1}');
    socket.receive(Uint8Array.from([1, 2]).buffer);

    expect((await first).value).toEqual(Uint8Array.from([1, 2]));
    await messages.return(undefined);
    expect(socket.closed).toBe(true);
  });

  it('says when the room expires', async () => {
    const { socket, factory } = fake();
    const messages = roomMessages('ws://room', new AbortController().signal, factory);
    const next = messages.next();
    socket.open();
    socket.end(ROOM_EXPIRED);

    await expect(next).rejects.toEqual(new RoomClosed(ROOM_EXPIRED));
  });

  it('says when the service cannot be reached', async () => {
    const { socket, factory } = fake();
    const next = roomMessages('ws://room', new AbortController().signal, factory).next();
    socket.end(1006);

    await expect(next).rejects.toBeInstanceOf(RoomUnreachable);
  });

  it('stops quietly when asked to', async () => {
    const { socket, factory } = fake();
    const control = new AbortController();
    const next = roomMessages('ws://room', control.signal, factory).next();
    socket.open();
    control.abort();

    expect((await next).done).toBe(true);
    expect(socket.closed).toBe(true);
  });
});
