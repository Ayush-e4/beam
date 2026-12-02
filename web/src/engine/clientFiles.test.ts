import { EngineClient, type EngineWorker } from './client';
import { DOWNLOAD_GRACE_MS } from './clientFiles';
import type { Command, EngineEvent, TransferUpdate, TrustedPhone } from './protocol';

const phone: TrustedPhone = { key: 'ab', deviceId: '7f3a', name: 'Galaxy S21 FE', pairedAt: 1 };

function setUp() {
  const sent: Command[] = [];
  let emit: (event: EngineEvent) => void = () => undefined;
  const worker: EngineWorker = {
    send: (command) => sent.push(command),
    listen: (handler) => {
      emit = handler;
    },
  };
  const download = vi.fn();
  const scheduled: { work: () => void; ms: number }[] = [];
  const client = new EngineClient({
    browserName: 'Chrome on Mac',
    signalUrl: 'ws://signal',
    worker,
    now: () => 1000,
    saveTarget: { download },
    later: (work, ms) => scheduled.push({ work, ms }),
  });
  emit({ type: 'started', phones: [phone] });
  const link = () => {
    emit({ type: 'link', update: { kind: 'linked', phone } });
  };
  return { client, sent, emit, link, download, scheduled };
}

const landed: TransferUpdate = {
  id: 'in-1',
  direction: 'in',
  files: [{ path: 'photo.jpg', size: 4 }],
  totalBytes: 4,
  doneBytes: 4,
  status: 'landed',
};

describe('EngineClient files', () => {
  it('refuses to send while the phone is away', async () => {
    const { client, sent } = setUp();
    await expect(client.actions.sendFiles([new File(['x'], 'a.txt')])).rejects.toThrow();
    expect(sent.some((command) => command.type === 'sendFiles')).toBe(false);
  });

  it('hands picked files to the worker once linked', async () => {
    const { client, sent, link } = setUp();
    link();
    const picked = [new File(['x'], 'a.txt')];

    await client.actions.sendFiles(picked);

    expect(sent.at(-1)).toMatchObject({ type: 'sendFiles', files: picked });
  });

  it('lists transfers as the worker reports them', () => {
    const { client, emit } = setUp();
    emit({ type: 'transfer', transfer: landed });
    expect(client.getSnapshot().transfers).toMatchObject([{ id: 'in-1', status: 'landed' }]);
  });

  it('answers the waiting offer and stops showing it', () => {
    const { client, sent, emit, link } = setUp();
    link();
    const offer = { id: 'in-2', files: landed.files, totalBytes: 4 };
    emit({ type: 'offer', offer });
    expect(client.getSnapshot().offer).toEqual(offer);

    client.actions.acceptOffer();

    expect(sent.at(-1)).toEqual({ type: 'answerOffer', id: 'in-2', accept: true });
    expect(client.getSnapshot().offer).toBeNull();
  });

  it('drops a waiting offer when the link is lost', () => {
    const { client, emit, link } = setUp();
    link();
    emit({ type: 'offer', offer: { id: 'in-2', files: [], totalBytes: 0 } });
    emit({ type: 'link', update: { kind: 'lost', phone } });
    expect(client.getSnapshot().offer).toBeNull();
  });

  it('downloads received files, and lets them go from storage once downloads are done', async () => {
    const { client, sent, emit, download, scheduled } = setUp();
    emit({ type: 'transfer', transfer: landed });
    const photo = new File(['data'], 'photo.jpg');

    const saving = client.actions.saveTransfer('in-1');
    await vi.waitFor(() => {
      expect(sent.at(-1)).toEqual({ type: 'readTransfer', id: 'in-1' });
    });
    emit({ type: 'received', id: 'in-1', files: [{ path: 'photo.jpg', file: photo }] });
    await saving;

    expect(download).toHaveBeenCalledWith(photo, 'photo.jpg');
    expect(client.getSnapshot().transfers[0]?.status).toBe('done');
    // Still downloading: kept for now, but no longer brought back after a reload.
    expect(sent.at(-1)).toEqual({ type: 'releaseTransfer', id: 'in-1' });
    expect(sent.some((command) => command.type === 'forgetTransfer')).toBe(false);
    expect(scheduled).toHaveLength(1);
    expect(scheduled[0]?.ms).toBe(DOWNLOAD_GRACE_MS);

    scheduled[0]?.work();

    expect(sent.at(-1)).toEqual({ type: 'forgetTransfer', id: 'in-1' });
  });

  it('dismisses received files: they leave storage and the list', () => {
    const { client, sent, emit } = setUp();
    emit({ type: 'transfer', transfer: landed });

    client.actions.dismissTransfer('in-1');

    expect(sent.at(-1)).toEqual({ type: 'forgetTransfer', id: 'in-1' });
    expect(client.getSnapshot().transfers).toEqual([]);
  });

  it('asks the worker to cancel a transfer', () => {
    const { client, sent } = setUp();
    client.actions.cancelTransfer('out-1');
    expect(sent.at(-1)).toEqual({ type: 'cancelTransfer', id: 'out-1' });
  });
});
