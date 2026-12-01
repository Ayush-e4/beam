/**
 * The page's side of the engine: starts the worker, keeps the snapshot the screens render, and
 * turns the screens' actions into commands. It also does what only a page can: put what the
 * phone copied on this computer's clipboard.
 */
import type { AppActions } from '../app/App';
import type { ClipEntry } from '../beam/model';
import type { SaveTarget } from '../beam/saveFiles';
import { writeClip } from '../beam/writeClip';

import { FileActions } from './clientFiles';
import type { Command, EngineEvent, PhoneClip } from './protocol';
import { applyEvent, INITIAL, type AppSnapshot } from './store';

/** The worker, as the client uses it; tests pass a fake. */
export interface EngineWorker {
  send(command: Command): void;
  listen(handler: (event: EngineEvent) => void): void;
}

export interface ClientOptions {
  browserName: string;
  signalUrl: string;
  worker: EngineWorker;
  clipboard?: Clipboard;
  now?: () => number;
  /** Whether the page is on screen; expired codes renew only then. */
  visible?: () => boolean;
  /** Opens a screen, such as `#/clipboard` once pairing is done. */
  navigate?: (hash: string) => void;
  /** Where received files are saved; the page's pickers and downloads by default. */
  saveTarget?: SaveTarget;
  /** Runs `work` after `ms` (`setTimeout` by default). */
  later?: (work: () => void, ms: number) => void;
}

/** Sensitive items leave the screen after a minute (they never enter the history). */
const SENSITIVE_FOR_MS = 60_000;
/** The history keeps this many items; older ones are dropped. */
const KEEP_CLIPS = 50;

export class EngineClient {
  private snapshot: AppSnapshot = INITIAL;
  private readonly listeners = new Set<() => void>();
  private readonly pending = new Map<number, (delivered: boolean) => void>();
  private nextId = 1;
  private wantsCode = false;
  private readonly files: FileActions;
  readonly actions: AppActions;

  constructor(private readonly options: ClientOptions) {
    options.worker.listen((event) => {
      this.onEvent(event);
    });
    this.files = new FileActions({
      worker: options.worker,
      snapshot: () => this.snapshot,
      update: (next) => {
        this.update(next);
      },
      now: () => this.now(),
      ...(options.saveTarget ? { saveTarget: options.saveTarget } : {}),
      ...(options.later ? { later: options.later } : {}),
    });
    options.worker.send({
      type: 'start',
      browserName: options.browserName,
      signalUrl: options.signalUrl,
    });
    this.actions = {
      newCode: () => {
        this.newCode();
      },
      ensureCode: () => {
        this.ensureCode();
      },
      confirmPhone: (name) => {
        options.worker.send({ type: 'confirmPhone', name });
      },
      rejectPhone: () => {
        options.worker.send({ type: 'rejectPhone' });
      },
      sendText: (text) => this.sendText(text),
      sendImage: (image) => this.sendImage(image),
      sendFiles: this.files.sendFiles,
      cancelTransfer: this.files.cancelTransfer,
      saveTransfer: this.files.saveTransfer,
      dismissTransfer: this.files.dismissTransfer,
      acceptOffer: this.files.acceptOffer,
      declineOffer: this.files.declineOffer,
    };
  }

  readonly subscribe = (listener: () => void): (() => void) => {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  };

  readonly getSnapshot = (): AppSnapshot => this.snapshot;

  /** The page came back on screen: renew a code that expired while it was hidden. */
  pageShown(): void {
    const { pairing } = this.snapshot;
    if (pairing.kind === 'failed' && pairing.problem === 'expired') {
      this.newCode();
    }
  }

  private now(): number {
    return (this.options.now ?? Date.now)();
  }

  private update(next: AppSnapshot): void {
    this.snapshot = next;
    for (const listener of this.listeners) {
      listener();
    }
  }

  private newCode(): void {
    this.update({ ...this.snapshot, pairing: { kind: 'starting' } });
    this.options.worker.send({ type: 'newCode' });
  }

  /** Makes a code if the pairing screen has none: once the engine is ready. */
  private ensureCode(): void {
    if (!this.snapshot.ready) {
      this.wantsCode = true;
    } else if (this.snapshot.pairing.kind === 'starting') {
      this.newCode();
    }
  }

  private onEvent(event: EngineEvent): void {
    this.update(applyEvent(this.snapshot, event, this.now()));
    switch (event.type) {
      case 'started':
        if (this.wantsCode || event.phones.length === 0) {
          this.newCode();
        }
        return;
      case 'pairing':
        if (event.update.kind === 'paired') {
          this.options.navigate?.('#/clipboard');
        } else if (
          event.update.kind === 'failed' &&
          event.update.problem === 'expired' &&
          (this.options.visible?.() ?? true)
        ) {
          this.newCode();
        }
        return;
      case 'clip':
        void this.receiveClip(event.clip);
        return;
      case 'sent':
        this.pending.get(event.id)?.(event.delivered);
        this.pending.delete(event.id);
        return;
      case 'received':
        this.files.received(event.id, event.files);
        return;
      case 'unavailable':
      case 'link':
      case 'transfer':
      case 'offer':
        return;
    }
  }

  private setClips(clips: ClipEntry[]): void {
    for (const dropped of clips.slice(KEEP_CLIPS)) {
      if (dropped.image) {
        URL.revokeObjectURL(dropped.image.url);
      }
    }
    this.update({ ...this.snapshot, clips: clips.slice(0, KEEP_CLIPS) });
  }

  private patchClip(id: string, patch: Partial<ClipEntry>): void {
    this.update({
      ...this.snapshot,
      clips: this.snapshot.clips.map((clip) => (clip.id === id ? { ...clip, ...patch } : clip)),
    });
  }

  private dropClip(id: string): void {
    const clip = this.snapshot.clips.find((entry) => entry.id === id);
    if (clip?.image) {
      URL.revokeObjectURL(clip.image.url);
    }
    this.update({
      ...this.snapshot,
      clips: this.snapshot.clips.filter((entry) => entry.id !== id),
    });
  }

  private async receiveClip(clip: PhoneClip): Promise<void> {
    const { image, ...rest } = clip;
    const entry: ClipEntry = {
      ...rest,
      id: `phone-${String(this.nextId++)}`,
      from: 'phone',
      at: this.now(),
      onClipboard: false,
      ...(image
        ? {
            image: {
              url: URL.createObjectURL(new Blob([image.bytes], { type: image.mime })),
              mime: image.mime,
              bytes: image.bytes.byteLength,
            },
          }
        : {}),
    };
    this.setClips([entry, ...this.snapshot.clips]);
    if (entry.sensitive) {
      setTimeout(() => {
        this.dropClip(entry.id);
      }, SENSITIVE_FOR_MS);
    }
    try {
      await writeClip(entry, this.options.clipboard ?? navigator.clipboard);
      this.patchClip(entry.id, { onClipboard: true });
    } catch (error) {
      // Browsers only allow it while the page has focus; the Copy button covers the rest.
      console.warn('Could not put the item on the clipboard', error);
    }
  }

  private deliver(command: Command & { id: number }): Promise<void> {
    return new Promise((resolve, reject) => {
      this.pending.set(command.id, (delivered) => {
        if (delivered) {
          resolve();
        } else {
          reject(new Error('The phone did not get it'));
        }
      });
      this.options.worker.send(command);
    });
  }

  private async sendText(text: string): Promise<void> {
    const id = this.nextId++;
    await this.deliver({ type: 'sendText', id, text });
    const entry: ClipEntry = {
      id: `browser-${String(id)}`,
      from: 'browser',
      kind: /^https?:\/\/\S+$/.test(text.trim()) ? 'link' : 'text',
      text,
      sensitive: false,
      at: this.now(),
      onClipboard: true,
    };
    this.setClips([entry, ...this.snapshot.clips]);
  }

  private async sendImage(file: File): Promise<void> {
    const id = this.nextId++;
    const bytes = new Uint8Array(await file.arrayBuffer());
    await this.deliver({ type: 'sendImage', id, mime: file.type, bytes });
    const entry: ClipEntry = {
      id: `browser-${String(id)}`,
      from: 'browser',
      kind: 'image',
      image: { url: URL.createObjectURL(file), mime: file.type, bytes: file.size },
      sensitive: false,
      at: this.now(),
      onClipboard: true,
    };
    this.setClips([entry, ...this.snapshot.clips]);
  }
}

/** Starts the real engine worker. */
export function startEngineWorker(): EngineWorker {
  const worker = new Worker(new URL('./worker.ts', import.meta.url), {
    type: 'module',
    name: 'beam-engine',
  });
  return {
    send: (command) => {
      worker.postMessage(command);
    },
    listen: (handler) => {
      worker.onmessage = (message: MessageEvent<EngineEvent>) => {
        handler(message.data);
      };
    },
  };
}
