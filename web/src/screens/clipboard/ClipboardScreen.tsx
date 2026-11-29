import { useNow } from '../../app/useNow';
import type { ClipEntry } from '../../beam/model';
import { ClipboardIcon, PhoneIcon } from '../../ui/icons';
import { ScreenHeader } from '../ScreenHeader';

import { ClipHistory } from './ClipHistory';
import { Composer } from './Composer';
import { LatestClip } from './LatestClip';
import { useCopy } from './useCopy';
import './clipboard.css';

export interface ClipboardScreenProps {
  /** Newest first. */
  clips: ClipEntry[];
  phoneName: string;
  canSend: boolean;
  onSendText: (text: string) => Promise<void>;
  onSendImage: (image: File) => Promise<void>;
  clock?: () => number;
}

/** Times like "4 min ago" only need a fresh look every so often. */
const REFRESH_MS = 15_000;

/** What the phone copied lands here; what you type here lands on the phone. */
export function ClipboardScreen({
  clips,
  phoneName,
  canSend,
  onSendText,
  onSendImage,
  clock,
}: ClipboardScreenProps) {
  const now = useNow(true, clock, REFRESH_MS);
  const { status, copy } = useCopy();
  const latest = clips.find((entry) => entry.from === 'phone');
  const earlier = clips.filter((entry) => entry !== latest && !entry.sensitive);
  const onCopy = (entry: ClipEntry) => {
    void copy(entry);
  };

  return (
    <>
      <ScreenHeader title="Clipboard">Copy on one device, paste on the other.</ScreenHeader>
      <div className="clipboard">
        <div className="clipboard__latest">
          {latest ? (
            <LatestClip
              key={latest.id}
              entry={latest}
              phoneName={phoneName}
              now={now}
              copyStatus={status}
              onCopy={onCopy}
            />
          ) : (
            <Empty phoneName={phoneName} />
          )}
        </div>
        <div className="clipboard__compose">
          <Composer
            phoneName={phoneName}
            canSend={canSend}
            onSendText={onSendText}
            onSendImage={onSendImage}
          />
        </div>
        {earlier.length > 0 && (
          <div className="clipboard__history">
            <ClipHistory
              entries={earlier}
              phoneName={phoneName}
              now={now}
              copyStatus={status}
              onCopy={onCopy}
            />
          </div>
        )}
      </div>
      <p className="visually-hidden" role="status">
        {status === null
          ? ''
          : status.result === 'copied'
            ? 'Copied to the clipboard.'
            : 'Couldn’t copy. Your browser blocked it.'}
      </p>
    </>
  );
}

function Empty({ phoneName }: { phoneName: string }) {
  return (
    <section className="clipboard__empty" aria-labelledby="clipboard-empty-title">
      <span className="clipboard__empty-art" aria-hidden="true">
        <span className="clipboard__empty-node">
          <PhoneIcon size={18} />
        </span>
        <span className="clipboard__empty-beam" />
        <span className="clipboard__empty-node">
          <ClipboardIcon size={18} />
        </span>
      </span>
      <h2 id="clipboard-empty-title" className="clipboard__empty-title">
        Nothing copied yet
      </h2>
      <p className="clipboard__empty-text">
        Copy something on {phoneName} and it lands on this computer’s clipboard, ready to paste.
      </p>
    </section>
  );
}
