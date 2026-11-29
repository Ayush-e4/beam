import { useId, useState, type ClipboardEvent, type KeyboardEvent, type ReactNode } from 'react';

import { Button } from '../../ui/Button';
import { ArrowRightIcon } from '../../ui/icons';

import './composer.css';

interface ComposerProps {
  phoneName: string;
  /** Whether the phone is linked right now; sending waits for it. */
  canSend: boolean;
  onSendText: (text: string) => Promise<void>;
  onSendImage: (image: File) => Promise<void>;
}

type SendState = 'idle' | 'sending' | 'sent' | 'failed';

const IS_MAC = /Mac|iPhone|iPad/.test(navigator.userAgent);

/** Type or paste something, then beam it onto the phone's clipboard. */
export function Composer({ phoneName, canSend, onSendText, onSendImage }: ComposerProps) {
  const [text, setText] = useState('');
  const [state, setState] = useState<SendState>('idle');
  const id = useId();

  async function send(work: () => Promise<void>, clearAfter: boolean) {
    setState('sending');
    try {
      await work();
      setState('sent');
      if (clearAfter) {
        setText('');
      }
    } catch (error) {
      console.warn('Sending to the phone failed', error);
      setState('failed');
    }
  }

  const blocked = !canSend || state === 'sending';
  const ready = !blocked && text.trim() !== '';

  function sendText() {
    if (ready) {
      void send(() => onSendText(text), true);
    }
  }

  function onKeyDown(event: KeyboardEvent<HTMLTextAreaElement>) {
    if (event.key === 'Enter' && (event.metaKey || event.ctrlKey)) {
      event.preventDefault();
      sendText();
    }
  }

  function onPaste(event: ClipboardEvent<HTMLTextAreaElement>) {
    const image = Array.from(event.clipboardData.files).find((file) =>
      file.type.startsWith('image/'),
    );
    if (image && !blocked) {
      event.preventDefault();
      void send(() => onSendImage(image), false);
    }
  }

  return (
    <form
      className="composer card"
      onSubmit={(event) => {
        event.preventDefault();
        sendText();
      }}
    >
      <label className="label" htmlFor={`${id}-text`}>
        Send to {phoneName}
      </label>
      <textarea
        id={`${id}-text`}
        className="composer__input"
        rows={3}
        placeholder="Type or paste text, a link or an image"
        value={text}
        onChange={(event) => {
          setText(event.target.value);
          if (state !== 'sending') {
            setState('idle');
          }
        }}
        onKeyDown={onKeyDown}
        onPaste={onPaste}
        aria-describedby={`${id}-hint`}
      />
      <p id={`${id}-hint`} className={hintClass(canSend, state)} role="status">
        {hint(canSend, state, phoneName)}
      </p>
      <Button type="submit" variant="laser" className="composer__send" disabled={!ready}>
        {state === 'sending' ? 'Beaming…' : 'Beam it'}
        <ArrowRightIcon size={18} />
      </Button>
    </form>
  );
}

function hint(canSend: boolean, state: SendState, phoneName: string): ReactNode {
  if (!canSend) {
    return `${phoneName} isn’t linked. Open Beam on it to send.`;
  }
  switch (state) {
    case 'sent':
      return `On ${phoneName}’s clipboard.`;
    case 'failed':
      return 'Couldn’t send. Check the phone is still linked, then try again.';
    case 'sending':
      return 'Sending…';
    case 'idle':
      // Touch screens have no shortcut to offer.
      return <span className="composer__shortcut">{IS_MAC ? '⌘' : 'Ctrl'} + Enter sends.</span>;
  }
}

function hintClass(canSend: boolean, state: SendState): string {
  if (state === 'failed') {
    return 'composer__hint is-error';
  }
  return canSend && state === 'sent' ? 'composer__hint is-done' : 'composer__hint';
}
