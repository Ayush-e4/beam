/**
 * The engine worker: loads the WebAssembly engine, keeps this browser's identity, pairs new
 * phones, and keeps the link to the trusted one. Runs off the main thread so transfers never
 * block the screen. The page talks to it with `Command`s and hears `EngineEvent`s.
 */
import type { Session } from './connect';
import { LinkFiles, reviveLanded } from './files';
import { fromHex } from './hex';
import { openKeptStore } from './keptStore';
import { ClipLink } from './link';
import { meetPhone } from './meeting';
import { Pairing } from './pairing';
import init, { Identity, type BeamConnection } from './pkg/beam_web.js';
import type { Command, EngineEvent, TrustedPhone } from './protocol';
import { ReceivedShelf } from './receivedShelf';
import { Storage } from './storage';

interface WorkerScope {
  postMessage(event: EngineEvent): void;
  onmessage: ((message: MessageEvent<Command>) => void) | null;
}

const scope = self as unknown as WorkerScope;
const post = (event: EngineEvent) => {
  scope.postMessage(event);
};

interface Running {
  pairing: Pairing;
  identity: Identity;
  signalUrl: string;
}

let running: Running | null = null;
let link: ClipLink | null = null;
let files: LinkFiles | null = null;
let following: AbortController | null = null;
/** Received files waiting to be saved, kept in IndexedDB so they come back after a reload. */
const shelf = new ReceivedShelf(openKeptStore(), reviveLanded);

/** Keeps the link with `phone`: uses `first` if given, then meets the phone again whenever it drops. */
async function follow(
  phone: TrustedPhone,
  first: { connection: BeamConnection; session: Session } | null,
): Promise<void> {
  const engine = running;
  if (!engine) {
    return;
  }
  following?.abort();
  link?.stop();
  const control = new AbortController();
  following = control;
  // A call, so each check reads the signal afresh after the awaits in between.
  const stopped = () => control.signal.aborted;
  let met = first;
  while (!stopped()) {
    if (!met) {
      post({ type: 'link', update: { kind: 'searching', phone } });
      met = await meetPhone(engine.identity, phone, engine.signalUrl, control.signal);
      if (!met) {
        return;
      }
    }
    link = new ClipLink(met.connection.link(), post);
    const transport = met.session.transport;
    files = new LinkFiles(transport, engine.identity, fromHex(phone.key), phone.name, post, shelf);
    void files.listen();
    post({ type: 'link', update: { kind: 'linked', phone } });
    try {
      await link.run();
    } catch (error) {
      console.warn('The link with the phone ended', error);
    }
    files.stop();
    files = null;
    transport.close();
    link = null;
    met = null;
    if (!stopped()) {
      post({ type: 'link', update: { kind: 'lost', phone } });
    }
  }
}

async function start(browserName: string, signalUrl: string): Promise<void> {
  if (!('WebTransport' in self)) {
    post({ type: 'unavailable', problem: 'unsupported' });
    return;
  }
  try {
    await init();
    const storage = await Storage.open();
    const saved = await storage.privateKey();
    const identity = saved ? Identity.fromPrivateKey(saved) : Identity.generate();
    if (!saved) {
      await storage.savePrivateKey(identity.privateKey());
    }
    const pairing = new Pairing({
      identity,
      storage,
      browserName,
      signalUrl,
      post,
      onPaired: (phone, connection, session) => {
        void follow(phone, { connection, session });
      },
    });
    running = { pairing, identity, signalUrl };
    const phones = await storage.phones();
    post({ type: 'started', phones });
    void shelf.restore(post);
    const [latest] = phones;
    if (latest) {
      void follow(latest, null);
    }
  } catch (error) {
    console.error('The engine could not start', error);
    post({ type: 'unavailable', problem: 'engine' });
  }
}

function handle(command: Command): void {
  if (command.type === 'start') {
    void start(command.browserName, command.signalUrl);
    return;
  }
  if (!running) {
    console.warn(`Ignored "${command.type}": the engine has not started`);
    return;
  }
  switch (command.type) {
    case 'newCode':
      void running.pairing.newCode();
      return;
    case 'confirmPhone':
      running.pairing.confirm(command.name);
      return;
    case 'rejectPhone':
      running.pairing.reject();
      return;
    case 'sendText':
      if (link) {
        void link.sendText(command.id, command.text);
      } else {
        post({ type: 'sent', id: command.id, delivered: false });
      }
      return;
    case 'sendImage':
      if (link) {
        void link.sendImage(command.id, command.mime, command.bytes);
      } else {
        post({ type: 'sent', id: command.id, delivered: false });
      }
      return;
    case 'sendFiles':
      sendFiles(command.id, command.files);
      return;
    case 'cancelTransfer':
      files?.cancel(command.id);
      return;
    case 'answerOffer':
      files?.answer(command.id, command.accept);
      return;
    case 'readTransfer':
      void shelf.files(command.id).then(
        (found) => {
          post({ type: 'received', id: command.id, files: found });
        },
        (error: unknown) => {
          console.warn('The received files could not be read', error);
          post({ type: 'received', id: command.id, files: null });
        },
      );
      return;
    case 'releaseTransfer':
      shelf.release(command.id);
      return;
    case 'forgetTransfer':
      shelf.forget(command.id).catch((error: unknown) => {
        console.warn('Saved files stay in this browser’s storage', error);
      });
      return;
  }
}

/** Sends `picked` as transfer `id`, or reports at once that the phone isn't linked. */
function sendFiles(id: string, picked: File[]): void {
  if (files) {
    void files.send(id, picked);
    return;
  }
  const listedFiles = picked.map((file) => ({ path: file.name, size: file.size }));
  const totalBytes = picked.reduce((sum, file) => sum + file.size, 0);
  post({
    type: 'transfer',
    transfer: {
      id,
      direction: 'out',
      files: listedFiles,
      totalBytes,
      doneBytes: 0,
      status: 'failed',
      problem: 'The phone isn’t linked. Send again once it is.',
    },
  });
}

scope.onmessage = ({ data }) => {
  handle(data);
};
