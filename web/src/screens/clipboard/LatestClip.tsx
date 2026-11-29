import { useState } from 'react';

import { codeGroups, formatWhen } from '../../beam/format';
import type { ClipEntry } from '../../beam/model';
import { Button } from '../../ui/Button';
import { ArrivedIcon } from '../../ui/icons';

import { kindLabel, safeHref, shortUrl } from './clipText';
import { copyLabel, type CopyStatus } from './useCopy';
import './latest.css';

interface LatestClipProps {
  entry: ClipEntry;
  phoneName: string;
  now: number;
  copyStatus: CopyStatus | null;
  onCopy: (entry: ClipEntry) => void;
}

/** The newest item from the phone, big enough to read across the room. */
export function LatestClip({ entry, phoneName, now, copyStatus, onCopy }: LatestClipProps) {
  const [revealed, setRevealed] = useState(false);
  const masked = entry.sensitive && !entry.code && !revealed;

  return (
    <article className="latest card" aria-labelledby="latest-title">
      <span key={entry.id} className="latest__sweep motion" aria-hidden="true" />
      <div className="latest__top">
        <span className="latest__icon">
          <ArrivedIcon size={14} />
        </span>
        <h2 id="latest-title" className="label label--laser">
          Just arrived · {kindLabel(entry)}
        </h2>
        {entry.sensitive && <span className="latest__pill">Sensitive</span>}
        <span className="latest__spacer" />
        <span className="label">
          {phoneName} · {formatWhen(entry.at, now)}
        </span>
      </div>

      <Body entry={entry} masked={masked} />

      <div className="latest__bottom">
        <span className="latest__note">
          <span className={entry.onClipboard ? 'latest__dot is-on' : 'latest__dot'} />
          {note(entry)}
        </span>
        <div className="latest__actions">
          {entry.sensitive && !entry.code && (
            <Button
              aria-pressed={revealed}
              onClick={() => {
                setRevealed(!revealed);
              }}
            >
              {revealed ? 'Hide' : 'Show'}
            </Button>
          )}
          <Button
            variant="primary"
            onClick={() => {
              onCopy(entry);
            }}
          >
            {copyLabel(copyStatus, entry.id, entry.onClipboard ? 'Copy again' : 'Copy')}
          </Button>
        </div>
      </div>
    </article>
  );
}

function Body({ entry, masked }: { entry: ClipEntry; masked: boolean }) {
  if (entry.image) {
    return <img className="latest__image" src={entry.image.url} alt="Image from your phone" />;
  }
  if (entry.code) {
    return (
      <p className="latest__code mono" aria-label={`Code ${entry.code.split('').join(' ')}`}>
        {codeGroups(entry.code).map((group, index) => (
          <span key={index}>{group}</span>
        ))}
      </p>
    );
  }
  if (masked) {
    return (
      <p className="latest__masked mono" aria-label="Hidden. Use Show to see it.">
        ••••••••••••
      </p>
    );
  }
  const text = entry.text ?? '';
  const href = entry.kind === 'link' ? safeHref(text) : null;
  if (href) {
    return (
      <a className="latest__link" href={href} target="_blank" rel="noopener noreferrer">
        {shortUrl(text)}
      </a>
    );
  }
  return <p className="latest__text">{text}</p>;
}

function note(entry: ClipEntry): string {
  if (!entry.onClipboard) {
    return 'Your browser held it back. Copy puts it on the clipboard.';
  }
  return entry.sensitive
    ? 'On this computer’s clipboard. Not kept in the list.'
    : 'On this computer’s clipboard, ready to paste.';
}
