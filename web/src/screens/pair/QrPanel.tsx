import { useNow } from '../../app/useNow';
import type { PairingState } from '../../beam/model';
import { Button } from '../../ui/Button';
import { AlertIcon, PhoneIcon } from '../../ui/icons';

import { formatCountdown } from './countdown';
import { PROBLEMS } from './problems';
import { qrPath } from './qr';
import './qr-panel.css';
import './qr-footer.css';

type PanelState = Exclude<PairingState, { kind: 'confirm' }>;

interface QrPanelProps {
  state: PanelState;
  onNewCode: () => void;
  clock?: () => number;
}

const STATUS: Record<PanelState['kind'], string> = {
  starting: 'Starting',
  waiting: 'Waiting',
  connecting: 'Locking on',
  failed: 'Stopped',
};

const HEADLINES = {
  starting: 'Making a code…',
  waiting: 'Waiting for your phone',
  connecting: 'Opening the beam…',
} as const;

/** What screen readers hear when pairing moves on. The region stays mounted so it is heard. */
function announcement(state: PanelState): string {
  return state.kind === 'failed' ? PROBLEMS[state.problem].title : HEADLINES[state.kind];
}

/** The right-hand panel of pairing: the code inside the laser's lock brackets. */
export function QrPanel({ state, onNewCode, clock = Date.now }: QrPanelProps) {
  const now = useNow(state.kind === 'waiting', clock);

  return (
    <section className={`qr-panel qr-panel--${state.kind}`} aria-labelledby="qr-panel-title">
      <div className="qr-panel__top">
        <h2 id="qr-panel-title" className="label">
          Pairing code
        </h2>
        <span className={state.kind === 'failed' ? 'label label--danger' : 'label label--laser'}>
          {state.kind !== 'failed' && <span className="qr-panel__dot motion" aria-hidden="true" />}
          {STATUS[state.kind]}
        </span>
      </div>

      <div className="qr-panel__stage">
        <span className="qr-panel__phone" aria-hidden="true">
          <PhoneIcon />
          <span className="label">Your phone</span>
        </span>
        <span className="qr-panel__beam motion" aria-hidden="true" />
        <div className="qr-panel__target">
          <span className="qr-panel__ring motion" aria-hidden="true" />
          <span className="qr-panel__brackets motion" aria-hidden="true">
            <span />
            <span />
            <span />
            <span />
          </span>
          <div className="qr-panel__card">
            <CardContent state={state} onNewCode={onNewCode} />
          </div>
        </div>
      </div>

      <Footer state={state} now={now} onNewCode={onNewCode} />
      <p className="visually-hidden" role="status">
        {announcement(state)}
      </p>
    </section>
  );
}

function CardContent({ state, onNewCode }: { state: PanelState; onNewCode: () => void }) {
  switch (state.kind) {
    case 'starting':
      return <span className="qr-panel__skeleton motion" aria-hidden="true" />;
    case 'waiting': {
      const { size } = state.qr;
      return (
        <>
          <svg
            className="qr-panel__code"
            viewBox={`0 0 ${String(size)} ${String(size)}`}
            shapeRendering="crispEdges"
            role="img"
            aria-label="Pairing code. Scan it with Beam on your phone."
            data-invite={state.invite}
            data-room={state.room}
          >
            <rect width={size} height={size} fill="#ffffff" />
            <path d={qrPath(state.qr)} fill="#0c0d10" />
          </svg>
          <span className="qr-panel__scan motion" aria-hidden="true" />
        </>
      );
    }
    case 'connecting':
      return (
        <span className="qr-panel__found">
          <PhoneIcon size={28} />
          <span className="label label--laser">Phone found</span>
        </span>
      );
    case 'failed': {
      const problem = PROBLEMS[state.problem];
      return (
        <div className="qr-panel__problem">
          <AlertIcon size={22} />
          <h3 className="qr-panel__problem-title">{problem.title}</h3>
          <p className="qr-panel__problem-detail">{problem.detail}</p>
          <Button variant="primary" onClick={onNewCode}>
            {problem.action}
          </Button>
        </div>
      );
    }
  }
}

function Footer({
  state,
  now,
  onNewCode,
}: {
  state: PanelState;
  now: number;
  onNewCode: () => void;
}) {
  if (state.kind === 'failed') {
    return null;
  }
  const headline = HEADLINES[state.kind];

  return (
    <div className="qr-panel__footer">
      <div className="qr-panel__row">
        <p className="qr-panel__headline">{headline}</p>
        {state.kind === 'waiting' && (
          <span className="label">New code in {formatCountdown(state.expiresAt - now)}</span>
        )}
      </div>
      {state.kind === 'waiting' ? (
        <TimeLeft issuedAt={state.issuedAt} expiresAt={state.expiresAt} now={now} />
      ) : (
        <span className="qr-panel__track qr-panel__track--busy motion" aria-hidden="true" />
      )}
      {state.kind === 'waiting' && (
        <div className="qr-panel__row">
          <span className="qr-panel__hint">Same Wi-Fi needed for now.</span>
          <Button onClick={onNewCode}>Show a new code</Button>
        </div>
      )}
    </div>
  );
}

function TimeLeft({
  issuedAt,
  expiresAt,
  now,
}: {
  issuedAt: number;
  expiresAt: number;
  now: number;
}) {
  const lifetime = Math.max(1, expiresAt - issuedAt);
  const left = Math.min(100, Math.max(0, Math.round(((expiresAt - now) / lifetime) * 100)));
  return (
    <div
      className="qr-panel__track"
      role="progressbar"
      aria-label="Time left on this code"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={left}
      aria-valuetext={`${formatCountdown(expiresAt - now)} left`}
    >
      <span className="qr-panel__fill" style={{ width: `${String(left)}%` }} />
    </div>
  );
}
