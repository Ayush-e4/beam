import { formatWhen } from '../../beam/format';
import type { Transfer } from '../../beam/model';
import { filesTitle, transferSummary } from '../../beam/transfers';
import { Button } from '../../ui/Button';
import { AlertIcon, ArrivedIcon, SentIcon } from '../../ui/icons';

import './landed.css';

interface LandedProps {
  transfers: Transfer[];
  phoneName: string;
  now: number;
  /** Ids of transfers being saved right now. */
  saving: ReadonlySet<string>;
  onSave: (id: string) => void;
  onDismiss: (id: string) => void;
}

/** Finished transfers, newest first. Received files wait here until they are saved. */
export function Landed({ transfers, phoneName, now, saving, onSave, onDismiss }: LandedProps) {
  return (
    <section className="landed card" aria-labelledby="landed-title">
      <h2 id="landed-title" className="label landed__title">
        Landed
      </h2>
      <ul className="landed__list">
        {transfers.map((transfer) => {
          const failed = transfer.status === 'failed' || transfer.status === 'cancelled';
          return (
            <li key={transfer.id} className="landed__row">
              <span className={iconClass(transfer)}>{icon(transfer)}</span>
              <span className="landed__what">
                <span className="landed__name">{filesTitle(transfer.files)}</span>
                <span className={failed ? 'landed__details is-problem' : 'landed__details'}>
                  {transferSummary(transfer, phoneName)}
                </span>
              </span>
              <span className="landed__time mono">{formatWhen(transfer.at, now)}</span>
              {transfer.status === 'landed' && (
                <span className="landed__actions">
                  <Button
                    disabled={saving.has(transfer.id)}
                    onClick={() => {
                      onDismiss(transfer.id);
                    }}
                  >
                    Dismiss
                    <span className="visually-hidden"> {filesTitle(transfer.files)}</span>
                  </Button>
                  <Button
                    variant="primary"
                    disabled={saving.has(transfer.id)}
                    onClick={() => {
                      onSave(transfer.id);
                    }}
                  >
                    {saving.has(transfer.id) ? 'Saving…' : 'Save'}
                    <span className="visually-hidden"> {filesTitle(transfer.files)}</span>
                  </Button>
                </span>
              )}
            </li>
          );
        })}
      </ul>
    </section>
  );
}

function icon(transfer: Transfer) {
  if (transfer.status === 'failed') {
    return <AlertIcon size={15} aria-hidden={false} role="img" aria-label="Failed" />;
  }
  return transfer.direction === 'in' ? (
    <ArrivedIcon size={15} aria-hidden={false} role="img" aria-label="Received" />
  ) : (
    <SentIcon size={15} aria-hidden={false} role="img" aria-label="Sent" />
  );
}

function iconClass(transfer: Transfer): string {
  if (transfer.status === 'failed') {
    return 'landed__icon is-problem';
  }
  return transfer.direction === 'in' ? 'landed__icon is-in' : 'landed__icon';
}
