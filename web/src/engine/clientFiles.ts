/**
 * The page's file actions: sending, answering the phone's offers, cancelling, and saving what
 * arrived. The worker moves the files; the page asks where to save them (only it can show a
 * picker) and writes them there.
 */
import { saveFiles, type SaveTarget } from '../beam/saveFiles';

import type { EngineWorker } from './client';
import type { ReceivedFile } from './protocol';
import type { AppSnapshot } from './store';

export interface FileActionsDeps {
  worker: EngineWorker;
  snapshot: () => AppSnapshot;
  update: (next: AppSnapshot) => void;
  now: () => number;
  /** Where saving goes; the page's pickers and downloads by default. */
  saveTarget?: SaveTarget;
  /** Runs `work` after `ms`; tests pass their own. */
  later?: (work: () => void, ms: number) => void;
}

const LINKED_KINDS = new Set(['linked', 'inFlight', 'held']);

/**
 * Downloads read the files after saving returns and say nothing when done, so downloaded files
 * stay in storage this long (or until the page closes) before they go.
 */
export const DOWNLOAD_GRACE_MS = 10 * 60_000;

export class FileActions {
  private nextId = 1;
  private readonly reading = new Map<string, (files: ReceivedFile[] | null) => void>();

  constructor(private readonly deps: FileActionsDeps) {}

  /** Starts sending `files`; rejects if the phone isn't linked. Progress shows in transfers. */
  readonly sendFiles = (files: File[]): Promise<void> => {
    if (!LINKED_KINDS.has(this.deps.snapshot().link.kind)) {
      return Promise.reject(new Error('The phone isn’t linked'));
    }
    const id = `out-${String(this.deps.now())}-${String(this.nextId++)}`;
    this.deps.worker.send({ type: 'sendFiles', id, files });
    return Promise.resolve();
  };

  readonly cancelTransfer = (id: string): void => {
    this.deps.worker.send({ type: 'cancelTransfer', id });
  };

  readonly acceptOffer = (): void => {
    this.answer(true);
  };

  readonly declineOffer = (): void => {
    this.answer(false);
  };

  /** Saves transfer `id`'s files; once saved, they leave this browser's storage. */
  readonly saveTransfer = async (id: string): Promise<void> => {
    const transfer = this.deps.snapshot().transfers.find((each) => each.id === id);
    if (transfer?.status !== 'landed') {
      return;
    }
    const saved = await saveFiles(
      transfer.files,
      () => this.read(id),
      ...(this.deps.saveTarget ? [this.deps.saveTarget] : []),
    );
    if (saved === 'dismissed') {
      return;
    }
    const forget = () => {
      this.deps.worker.send({ type: 'forgetTransfer', id });
    };
    if (saved === 'downloading') {
      // Saved, so it shouldn't come back after a reload, but the downloads still read it.
      this.deps.worker.send({ type: 'releaseTransfer', id });
      (this.deps.later ?? setTimeout)(forget, DOWNLOAD_GRACE_MS);
    } else {
      forget();
    }
    const snapshot = this.deps.snapshot();
    this.deps.update({
      ...snapshot,
      transfers: snapshot.transfers.map((each) =>
        each.id === id ? { ...each, status: 'done', at: this.deps.now() } : each,
      ),
    });
  };

  /** Lets transfer `id`'s received files go without saving them. */
  readonly dismissTransfer = (id: string): void => {
    this.deps.worker.send({ type: 'forgetTransfer', id });
    const snapshot = this.deps.snapshot();
    this.deps.update({
      ...snapshot,
      transfers: snapshot.transfers.filter((each) => each.id !== id),
    });
  };

  /** The worker handed over the files `readTransfer` asked for. */
  received(id: string, files: ReceivedFile[] | null): void {
    this.reading.get(id)?.(files);
    this.reading.delete(id);
  }

  private read(id: string): Promise<ReceivedFile[] | null> {
    return new Promise((resolve) => {
      this.reading.get(id)?.(null); // an earlier ask for the same files gives way
      this.reading.set(id, resolve);
      this.deps.worker.send({ type: 'readTransfer', id });
    });
  }

  private answer(accept: boolean): void {
    const snapshot = this.deps.snapshot();
    const { offer } = snapshot;
    if (!offer) {
      return;
    }
    this.deps.worker.send({ type: 'answerOffer', id: offer.id, accept });
    this.deps.update({ ...snapshot, offer: null });
  }
}
