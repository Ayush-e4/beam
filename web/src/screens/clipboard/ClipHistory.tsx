import { formatWhen } from '../../beam/format';
import type { ClipEntry } from '../../beam/model';
import { Button } from '../../ui/Button';
import { ArrivedIcon, SentIcon } from '../../ui/icons';

import { clipDetails, clipPreview, imageFileName, safeHref } from './clipText';
import { copyLabel, type CopyStatus } from './useCopy';
import './history.css';

interface ClipHistoryProps {
  entries: ClipEntry[];
  phoneName: string;
  now: number;
  copyStatus: CopyStatus | null;
  onCopy: (entry: ClipEntry) => void;
}

/** Everything copied earlier, newest first. Sensitive items never get here. */
export function ClipHistory({ entries, phoneName, now, copyStatus, onCopy }: ClipHistoryProps) {
  return (
    <section className="history card" aria-labelledby="history-title">
      <h2 id="history-title" className="label history__title">
        Earlier
      </h2>
      <ul className="history__list">
        {entries.map((entry) => {
          const href = entry.kind === 'link' && entry.text ? safeHref(entry.text) : null;
          const fromPhone = entry.from === 'phone';
          return (
            <li key={entry.id} className="history__row">
              <span className={fromPhone ? 'history__icon is-in' : 'history__icon'}>
                {fromPhone ? (
                  <ArrivedIcon size={15} aria-hidden={false} role="img" aria-label="From phone" />
                ) : (
                  <SentIcon size={15} aria-hidden={false} role="img" aria-label="To phone" />
                )}
              </span>
              <span className="history__what">
                <span className="history__preview">{clipPreview(entry)}</span>
                <span className="history__details">{clipDetails(entry, phoneName)}</span>
              </span>
              <span className="history__time mono">{formatWhen(entry.at, now)}</span>
              <span className="history__actions">
                {href && (
                  <a
                    className="history__open"
                    href={href}
                    target="_blank"
                    rel="noopener noreferrer"
                  >
                    Open<span className="visually-hidden"> link in a new tab</span>
                  </a>
                )}
                {entry.image && (
                  <a
                    className="history__open"
                    href={entry.image.url}
                    download={imageFileName(entry)}
                  >
                    Save
                  </a>
                )}
                <Button
                  onClick={() => {
                    onCopy(entry);
                  }}
                >
                  {copyLabel(copyStatus, entry.id)}
                </Button>
              </span>
            </li>
          );
        })}
      </ul>
    </section>
  );
}
