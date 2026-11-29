import { EngineClient, type EngineWorker } from './client';
import type { Command, EngineEvent, TrustedPhone } from './protocol';

const phone: TrustedPhone = { key: 'ab', deviceId: '7f3a', name: 'Galaxy S21 FE', pairedAt: 1 };

function setUp(visible = true) {
  const sent: Command[] = [];
  let emit: (event: EngineEvent) => void = () => undefined;
  const worker: EngineWorker = {
    send: (command) => sent.push(command),
    listen: (handler) => {
      emit = handler;
    },
  };
  const writeText = vi.fn(() => Promise.resolve());
  const clipboard = { writeText } as unknown as Clipboard;
  const navigate = vi.fn();
  const client = new EngineClient({
    browserName: 'Chrome on Mac',
    signalUrl: 'ws://signal',
    worker,
    clipboard,
    now: () => 1000,
    visible: () => visible,
    navigate,
  });
  const send = (event: EngineEvent) => {
    emit(event);
  };
  return { client, sent, emit: send, writeText, navigate };
}

describe('EngineClient', () => {
  it('starts the engine and makes a code when no phone is paired', () => {
    const { sent, emit } = setUp();
    expect(sent).toEqual([
      { type: 'start', browserName: 'Chrome on Mac', signalUrl: 'ws://signal' },
    ]);

    emit({ type: 'started', phones: [] });

    expect(sent.at(-1)).toEqual({ type: 'newCode' });
  });

  it('waits for the engine before making a code the pairing screen asked for', () => {
    const { client, sent, emit } = setUp();
    client.actions.ensureCode();
    expect(sent).toHaveLength(1);

    emit({ type: 'started', phones: [phone] });

    expect(sent.at(-1)).toEqual({ type: 'newCode' });
  });

  it('opens the clipboard once the phone is paired', () => {
    const { client, emit, navigate } = setUp();
    emit({ type: 'started', phones: [] });
    emit({ type: 'pairing', update: { kind: 'paired', phone } });

    expect(navigate).toHaveBeenCalledWith('#/clipboard');
    expect(client.getSnapshot().link).toMatchObject({ kind: 'linked' });
  });

  it('renews an expired code while the page is on screen, and later if it was hidden', () => {
    const shown = setUp(true);
    shown.emit({ type: 'pairing', update: { kind: 'failed', problem: 'expired' } });
    expect(shown.sent.at(-1)).toEqual({ type: 'newCode' });

    const hidden = setUp(false);
    hidden.emit({ type: 'pairing', update: { kind: 'failed', problem: 'expired' } });
    expect(hidden.sent.at(-1)).toEqual(expect.objectContaining({ type: 'start' }));
    hidden.client.pageShown();
    expect(hidden.sent.at(-1)).toEqual({ type: 'newCode' });
  });

  it('puts what the phone copied on the clipboard and in the list', async () => {
    const { client, emit, writeText } = setUp();
    emit({
      type: 'clip',
      clip: { kind: 'code', text: 'Code 482913', code: '482913', sensitive: true },
    });
    await vi.waitFor(() => {
      expect(client.getSnapshot().clips[0]?.onClipboard).toBe(true);
    });

    expect(writeText).toHaveBeenCalledWith('482913');
    expect(client.getSnapshot().clips[0]).toMatchObject({ from: 'phone', kind: 'code', at: 1000 });
  });

  it('adds sent text once the phone has it, and reports a failed send', async () => {
    const { client, sent, emit } = setUp();
    const sending = client.actions.sendText('Hello phone');
    const command = sent.at(-1);
    expect(command).toMatchObject({ type: 'sendText', text: 'Hello phone' });
    emit({ type: 'sent', id: (command as { id: number }).id, delivered: true });
    await sending;
    expect(client.getSnapshot().clips[0]).toMatchObject({ from: 'browser', text: 'Hello phone' });

    const failing = client.actions.sendText('Again');
    emit({ type: 'sent', id: (sent.at(-1) as { id: number }).id, delivered: false });
    await expect(failing).rejects.toThrow(/did not get it/);
  });
});
