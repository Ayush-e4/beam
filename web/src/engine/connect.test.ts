import { connectToPhone, PhoneUnreachable, type TransportFactory } from './connect';

function transportThat(answers: boolean) {
  const stream = { readable: {}, writable: {} } as WebTransportBidirectionalStream;
  return {
    ready: answers ? Promise.resolve(undefined) : Promise.reject(new Error('refused')),
    createBidirectionalStream: () => Promise.resolve(stream),
    close: vi.fn(),
  } as unknown as WebTransport;
}

describe('connectToPhone', () => {
  it('tries each address until one answers, pinning the certificate', async () => {
    const urls: string[] = [];
    const hashes: unknown[] = [];
    const factory: TransportFactory = (url, options) => {
      urls.push(url);
      hashes.push(options.serverCertificateHashes?.[0]?.value);
      return transportThat(url.includes('192.168.1.20'));
    };

    const session = await connectToPhone(
      { addresses: ['10.0.0.9:4000', '192.168.1.20:4000'], certificateHash: Uint8Array.from([7]) },
      new AbortController().signal,
      factory,
    );

    expect(urls).toEqual(['https://10.0.0.9:4000/beam', 'https://192.168.1.20:4000/beam']);
    expect(hashes[0]).toEqual(Uint8Array.from([7]));
    expect(session.stream).toBeDefined();
  });

  it('gives up when no address answers', async () => {
    await expect(
      connectToPhone(
        { addresses: ['10.0.0.9:4000'], certificateHash: new Uint8Array(1) },
        new AbortController().signal,
        () => transportThat(false),
      ),
    ).rejects.toBeInstanceOf(PhoneUnreachable);
  });

  it('moves on from an address that never answers', async () => {
    const silent = {
      ready: new Promise(() => undefined),
      createBidirectionalStream: vi.fn(),
      close: vi.fn(),
    };
    const factory: TransportFactory = (url) =>
      url.includes('slow') ? (silent as unknown as WebTransport) : transportThat(true);

    const session = await connectToPhone(
      { addresses: ['slow:1', 'fast:1'], certificateHash: new Uint8Array(1) },
      new AbortController().signal,
      factory,
      10,
    );

    expect(session).toBeDefined();
    expect(silent.close).toHaveBeenCalled();
  });
});
