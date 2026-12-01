// The web app's engine worker, cut down to what the end-to-end tests drive: it pairs with the
// peer over WebTransport, then receives (or declines) what the peer offers, or sends it the
// picked files the page passes on, or does both on further streams of the same session. The page sends
// `{ op, ...args }` and gets one reply per message; `{ ready: true }` comes first.
import init, * as beam from '/beam_web.js';

await init();
let identity;
let invite;

// Opens the phone's sealed offer (hex), connects where it says, pairs and swaps names.
async function connect(sealed) {
  const offer = invite.openOffer(new Uint8Array(sealed.match(/../g).map((b) => parseInt(b, 16))));
  const transport = new WebTransport(`https://${offer.addresses[0]}/beam`, {
    serverCertificateHashes: [{ algorithm: 'sha-256', value: offer.certificateHash }],
  });
  await transport.ready;
  const stream = await transport.createBidirectionalStream();
  const handshake = beam.BeamHandshake.pairing(identity, invite);
  const connection = await beam.BeamConnection.establish(handshake, stream.readable, stream.writable);
  const phone = await connection.introduce('Test browser', identity.discoveryKey);
  return { transport, connection, phone: phone.name };
}

async function sha256(file) {
  const digest = new Uint8Array(await crypto.subtle.digest('SHA-256', await file.arrayBuffer()));
  return Array.from(digest, (byte) => byte.toString(16).padStart(2, '0')).join('');
}

// Lists `received`'s files with their hashes, then removes them from OPFS.
async function listed(received) {
  const files = [];
  for (const { path, file } of await received.files()) {
    files.push({ path, name: file.name, size: file.size, sha256: await sha256(file) });
  }
  await received.remove();
  return files;
}

// Runs Noise IK for the paired phone on another stream of the session.
function known(stream, phoneKey) {
  const handshake = beam.BeamHandshake.knownDevice(identity, 'chacha-poly', phoneKey);
  return beam.BeamConnection.establish(handshake, stream.readable, stream.writable);
}

// The next stream the phone opens in `transport`'s session.
async function streamFromPhone(transport) {
  const reader = transport.incomingBidirectionalStreams.getReader();
  try {
    const { value, done } = await reader.read();
    if (done) throw new Error('the session closed before the phone opened a stream');
    return value;
  } finally {
    reader.releaseLock();
  }
}

const ops = {
  invite() {
    identity ??= beam.Identity.generate();
    invite = new beam.Invite(identity, 'chacha-poly');
    return { invite: invite.text() };
  },

  async receive({ sealed, decline }) {
    const { transport, connection, phone } = await connect(sealed);
    try {
      const offer = await connection.readOffer();
      const offered = offer.files.map(({ path, size }) => ({ path, size }));
      const code = connection.verificationCode;
      if (decline) {
        await connection.decline(offer);
        return { code, phone, offered, declined: true };
      }
      const progress = [];
      const started = performance.now();
      const root = await navigator.storage.getDirectory();
      const received = await connection.receive(offer, root, (done, total) =>
        progress.push({ done, total }),
      );
      const ms = performance.now() - started;
      const files = await listed(received);
      return { code, phone, offered, files, ms, progress };
    } finally {
      transport.close();
    }
  },

  async send({ sealed, files }) {
    const { transport, connection, phone } = await connect(sealed);
    try {
      const progress = [];
      const started = performance.now();
      const outcome = await connection.sendFiles(files, (done, total) =>
        progress.push({ done, total }),
      );
      const ms = performance.now() - started;
      return { code: connection.verificationCode, phone, outcome, ms, progress };
    } finally {
      transport.close();
    }
  },

  // Keeps the first stream open, sends `files` on a stream it opens, receives on one the phone
  // opens, then checks the first stream still echoes `frameType`.
  async streams({ sealed, files, frameType }) {
    const { transport, connection } = await connect(sealed);
    try {
      const phoneKey = connection.peerKey;
      const sending = await known(await transport.createBidirectionalStream(), phoneKey);
      const outcome = await sending.sendFiles(files);
      const receiving = await known(await streamFromPhone(transport), phoneKey);
      const offer = await receiving.readOffer();
      const root = await navigator.storage.getDirectory();
      const received = await listed(await receiving.receive(offer, root));
      const ping = new TextEncoder().encode('still here');
      await connection.send(frameType, ping);
      const echoed = await connection.recv();
      await connection.close();
      const stillOpen = new TextDecoder().decode(echoed?.payload) === 'still here';
      return { outcome, received, stillOpen };
    } finally {
      transport.close();
    }
  },

  // Links the clipboard, then over further streams: sends `first` (the phone accepts), sends
  // `second` (it declines) and receives what the phone sends. Sends a clipboard item last, to
  // show the link kept working, and stops it. The session stays open for the phone to see
  // the link end.
  async linkedFiles({ sealed, first, second }) {
    const { transport, connection } = await connect(sealed);
    const phoneKey = connection.peerKey;
    const link = connection.link();
    const send = async (files) => {
      const stream = await known(await transport.createBidirectionalStream(), phoneKey);
      return stream.sendFiles(files);
    };
    const accepted = await send(first);
    const declined = await send(second);
    const receiving = await known(await streamFromPhone(transport), phoneKey);
    const offer = await receiving.readOffer();
    const root = await navigator.storage.getDirectory();
    const received = await listed(await receiving.receive(offer, root));
    await link.sendText('still linked', false);
    link.stop();
    return { accepted, declined, received };
  },
};

self.onmessage = async ({ data }) => {
  try {
    self.postMessage(await ops[data.op](data));
  } catch (error) {
    self.postMessage({ failed: `${error.name}/${error.category ?? '-'}: ${error.message}` });
  }
};
self.postMessage({ ready: true });
