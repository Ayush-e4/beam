/**
 * The clipboard link with a trusted phone, in the worker: every item the phone copies goes to
 * the page, and what the page sends goes to the phone.
 */
import type { BeamLink, Clip } from './pkg/beam_web.js';
import type { EngineEvent, PhoneClip } from './protocol';

const KINDS = ['text', 'link', 'code', 'image'] as const;

function toPhoneClip(clip: Clip): PhoneClip {
  const kind = KINDS.find((known) => known === clip.kind) ?? 'text';
  const { text, code, mime, bytes } = clip;
  return {
    kind,
    sensitive: clip.sensitive,
    ...(text === undefined ? {} : { text }),
    ...(code === undefined ? {} : { code }),
    // A copy the worker can hand to the page: the engine's bytes may sit on its own memory.
    ...(mime !== undefined && bytes !== undefined
      ? { image: { mime, bytes: new Uint8Array(bytes) } }
      : {}),
  };
}

export class ClipLink {
  constructor(
    private readonly link: BeamLink,
    private readonly post: (event: EngineEvent) => void,
  ) {}

  /** Hands each item the phone copies to the page, until the link ends. */
  async run(): Promise<void> {
    for (;;) {
      const clip = await this.link.nextClip();
      if (!clip) {
        return;
      }
      this.post({ type: 'clip', clip: toPhoneClip(clip) });
      clip.free();
    }
  }

  /** Sends text to the phone. Text the phone itself sent counts as delivered: it is there. */
  async sendText(id: number, text: string): Promise<void> {
    await this.deliver(id, () => this.link.sendText(text, false));
  }

  async sendImage(id: number, mime: string, bytes: Uint8Array): Promise<void> {
    await this.deliver(id, () => this.link.sendImage(mime, bytes, false));
  }

  stop(): void {
    this.link.stop();
  }

  private async deliver(id: number, send: () => Promise<boolean>): Promise<void> {
    try {
      await send();
      this.post({ type: 'sent', id, delivered: true });
    } catch (error) {
      console.warn('Sending to the phone failed', error);
      this.post({ type: 'sent', id, delivered: false });
    }
  }
}
