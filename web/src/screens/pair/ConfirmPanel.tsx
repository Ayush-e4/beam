import { useId, useState } from 'react';

import { Button } from '../../ui/Button';
import { ComputerIcon, PhoneIcon } from '../../ui/icons';

import { groupCode, nameProblem } from './confirmRules';

import '../../ui/field.css';
import './confirm.css';

interface ConfirmFormProps {
  phoneName: string;
  onConfirm: (phoneName: string) => void;
  onReject: () => void;
}

/** Names the new phone, then trusts it; or drops it when the codes differ. */
export function ConfirmForm({ phoneName, onConfirm, onReject }: ConfirmFormProps) {
  const [name, setName] = useState(phoneName);
  const [tried, setTried] = useState(false);
  const id = useId();
  const problem = nameProblem(name);
  const showProblem = tried && problem !== null;

  return (
    <form
      className="confirm"
      noValidate
      onSubmit={(event) => {
        event.preventDefault();
        setTried(true);
        if (problem === null) {
          onConfirm(name.trim());
        }
      }}
    >
      <div className="field">
        <label className="field__label" htmlFor={`${id}-name`}>
          Name this phone
        </label>
        <input
          id={`${id}-name`}
          className="field__input"
          value={name}
          onChange={(event) => {
            setName(event.target.value);
          }}
          autoComplete="off"
          spellCheck={false}
          aria-invalid={showProblem}
          aria-describedby={`${id}-hint`}
        />
        <p id={`${id}-hint`} className={showProblem ? 'field__error' : 'field__hint'}>
          {showProblem ? problem : 'Only this browser uses the name.'}
        </p>
      </div>
      <div className="confirm__actions">
        <Button type="submit" variant="laser">
          Open the beam
        </Button>
        <Button onClick={onReject}>Codes don’t match</Button>
      </div>
    </form>
  );
}

/** The verification code, with the beam already up between the two devices. */
export function ConfirmPanel({ code }: { code: string }) {
  // The engine may space the code already ("042 917"); read and group the digits alone.
  const digits = code.replace(/\D/g, '');

  return (
    <section className="qr-panel confirm-panel" aria-labelledby="confirm-panel-title">
      <div className="qr-panel__top">
        <h2 id="confirm-panel-title" className="label">
          Verification code
        </h2>
        <span className="label label--laser">
          <span className="qr-panel__dot motion" aria-hidden="true" />
          Linked
        </span>
      </div>

      <div className="confirm-panel__stage" aria-hidden="true">
        <span className="confirm-panel__node">
          <PhoneIcon />
        </span>
        <span className="confirm-panel__beam">
          <span className="confirm-panel__pulse motion" />
        </span>
        <span className="confirm-panel__check">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="none" strokeWidth="2.4">
            <path d="M5 12.5l4.5 4.5L19 7.5" stroke="currentColor" strokeLinecap="round" />
          </svg>
        </span>
        <span className="confirm-panel__beam">
          <span className="confirm-panel__pulse motion" />
        </span>
        <span className="confirm-panel__node">
          <ComputerIcon />
        </span>
      </div>

      <p
        className="confirm-panel__code mono"
        aria-label={`Verification code: ${digits.split('').join(' ')}`}
      >
        {groupCode(digits)}
      </p>
      <p className="confirm-panel__hint">The same six digits are on your phone.</p>
    </section>
  );
}
