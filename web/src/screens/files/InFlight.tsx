import { speedParts } from '../../beam/linkText';
import { formatBytes } from '../../beam/format';
import type { Transfer } from '../../beam/model';
import { filesTitle, percentDone, timeLeft } from '../../beam/transfers';
import { Button } from '../../ui/Button';
import { ArrivedIcon, SentIcon } from '../../ui/icons';

import './inflight.css';

interface InFlightProps {
  transfer: Transfer;
  phoneName: string;
  onCancel: (id: string) => void;
}

/** The transfer under way, with the big percentage and a progress beam with a glowing head. */
export function InFlight({ transfer, phoneName, onCancel }: InFlightProps) {
  const percent = percentDone(transfer);
  const title = filesTitle(transfer.files);
  const incoming = transfer.direction === 'in';
  const speed = speedParts(transfer.bytesPerSecond);
  const left = timeLeft(transfer);

  return (
    <article className="inflight card" aria-labelledby="inflight-title">
      <div className="inflight__top">
        <span className="inflight__icon">
          {incoming ? <ArrivedIcon size={14} /> : <SentIcon size={14} />}
        </span>
        <h2 id="inflight-title" className="label label--laser">
          In flight · {title}
        </h2>
        <span className="inflight__spacer" />
        <span className="label">
          {incoming ? `${phoneName} to this browser` : `This browser to ${phoneName}`}
        </span>
      </div>

      <div className="inflight__numbers">
        <p className="inflight__percent mono" aria-hidden="true">
          {percent}
          <span>%</span>
        </p>
        <dl className="inflight__facts">
          <div>
            <dt className="label">{incoming ? 'Received' : 'Sent'}</dt>
            <dd className="mono">
              {formatBytes(transfer.doneBytes)} of {formatBytes(transfer.totalBytes)}
            </dd>
          </div>
          <div>
            <dt className="label">Speed</dt>
            <dd className="mono">
              {speed.value} {speed.unit}
            </dd>
          </div>
          <div>
            <dt className="label">Time left</dt>
            <dd className="mono">{left ?? 'Working it out'}</dd>
          </div>
        </dl>
      </div>

      <div
        className="inflight__track"
        role="progressbar"
        aria-label={title}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={percent}
      >
        <span className="inflight__fill" style={{ width: `${String(percent)}%` }}>
          <span className="inflight__glint motion" />
          <span className="inflight__head" />
        </span>
      </div>

      <div className="inflight__bottom">
        <span className="inflight__count">
          {transfer.files.length === 1 ? '1 file' : `${String(transfer.files.length)} files`}
        </span>
        <Button
          onClick={() => {
            onCancel(transfer.id);
          }}
        >
          Cancel
        </Button>
      </div>
    </article>
  );
}

/** Another transfer under way, as one compact row. */
export function InFlightRow({ transfer, phoneName, onCancel }: InFlightProps) {
  const percent = percentDone(transfer);
  const title = filesTitle(transfer.files);
  const incoming = transfer.direction === 'in';

  return (
    <li className="inflight-row card">
      <span className={incoming ? 'inflight__icon' : 'inflight__icon is-out'}>
        {incoming ? <ArrivedIcon size={14} /> : <SentIcon size={14} />}
      </span>
      <div className="inflight-row__body">
        <div className="inflight-row__line">
          <span className="inflight-row__name">{title}</span>
          <span className="mono inflight-row__amount">
            {formatBytes(transfer.doneBytes)} of {formatBytes(transfer.totalBytes)} · {percent}%
          </span>
        </div>
        <div
          className="inflight-row__track"
          role="progressbar"
          aria-label={title}
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={percent}
        >
          <span style={{ width: `${String(percent)}%` }} />
        </div>
        <span className="inflight-row__direction">
          {incoming ? `Receiving from ${phoneName}` : `Sending to ${phoneName}`}
        </span>
      </div>
      <Button
        onClick={() => {
          onCancel(transfer.id);
        }}
      >
        Cancel<span className="visually-hidden"> {title}</span>
      </Button>
    </li>
  );
}
