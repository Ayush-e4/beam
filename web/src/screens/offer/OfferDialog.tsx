import { useEffect, useId, useRef } from 'react';

import { formatBytes } from '../../beam/format';
import type { IncomingOffer } from '../../beam/model';
import { offerItems, plural } from '../../beam/transfers';
import { Button } from '../../ui/Button';
import { ArrowRightIcon, ComputerIcon, PhoneIcon } from '../../ui/icons';

import './offer.css';

interface OfferDialogProps {
  offer: IncomingOffer;
  phoneName: string;
  onAccept: () => void;
  onDecline: () => void;
}

/** Items listed before "and N more". */
const SHOWN = 6;

/**
 * The phone wants to send files: the beam is held at a gate until the user says yes or no.
 * A modal dialog, so the answer comes first; Escape doesn't dismiss it, because the phone is
 * waiting for an answer.
 */
export function OfferDialog({ offer, phoneName, onAccept, onDecline }: OfferDialogProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const id = useId();
  const items = offerItems(offer.files);
  const shown = items.slice(0, SHOWN);
  const hidden = items.length - shown.length;

  useEffect(() => {
    const element = dialog.current;
    if (element && !element.open) {
      element.showModal();
    }
    return () => {
      element?.close();
    };
  }, []);

  return (
    <dialog
      ref={dialog}
      className="offer"
      aria-labelledby={`${id}-title`}
      aria-describedby={`${id}-size`}
      onCancel={(event) => {
        event.preventDefault();
      }}
    >
      <div className="offer__beam" aria-hidden="true">
        <span className="offer__node">
          <PhoneIcon size={18} />
        </span>
        <span className="offer__incoming motion" />
        <span className="offer__gate" />
        <span className="offer__held label label--laser">Held</span>
        <span className="offer__waiting" />
        <span className="offer__node">
          <ComputerIcon size={18} />
        </span>
      </div>

      <div className="offer__body">
        <span className="label label--laser">Incoming · waiting for you</span>
        <h2 id={`${id}-title`} className="offer__title">
          {phoneName} wants to send {plural(items.length, 'item')}
        </h2>
        <p id={`${id}-size`} className="offer__size">
          {formatBytes(offer.totalBytes)} in all. Nothing arrives until you say yes.
        </p>

        <ul className="offer__items" aria-label="Items">
          {shown.map((item) => (
            <li key={item.name}>
              <span className="offer__item">
                <span className="offer__name">{item.name}</span>
                <span className="offer__kind">{item.kind}</span>
              </span>
              <span className="offer__bytes mono">{formatBytes(item.size)}</span>
            </li>
          ))}
          {hidden > 0 && <li className="offer__more">and {plural(hidden, 'more item')}</li>}
        </ul>

        <p className="offer__where">
          They land in this browser first. Save them wherever you like once they arrive.
        </p>

        <div className="offer__actions">
          <Button onClick={onDecline}>Decline</Button>
          <Button variant="laser" onClick={onAccept} autoFocus>
            Receive {plural(items.length, 'item')}
            <ArrowRightIcon size={18} />
          </Button>
        </div>
      </div>
    </dialog>
  );
}
