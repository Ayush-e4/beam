import type { PairingState } from '../../beam/model';
import { ButtonLink } from '../../ui/Button';
import { ArrowLeftIcon, LockIcon } from '../../ui/icons';
import { Logo } from '../../ui/Logo';

import { ConfirmForm, ConfirmPanel } from './ConfirmPanel';
import { QrPanel } from './QrPanel';
import './pair.css';

export interface PairScreenProps {
  state: PairingState;
  /** Makes a fresh code, or starts over after a problem. */
  onNewCode: () => void;
  /** Trusts the phone under the given name. */
  onConfirm: (phoneName: string) => void;
  /** Drops the phone when the codes don't match. */
  onReject: () => void;
  /** Where "Back" goes when a phone is already paired. On first run there is no way back. */
  backHref?: string;
  clock?: () => number;
}

/** Full-page pairing: show a code, let the phone scan it, check the verification code. */
export function PairScreen({
  state,
  onNewCode,
  onConfirm,
  onReject,
  backHref,
  clock,
}: PairScreenProps) {
  const confirming = state.kind === 'confirm';

  return (
    <div className="pair">
      <header className="pair__bar">
        <Logo />
        {backHref && (
          <ButtonLink href={backHref} icon={<ArrowLeftIcon size={16} />}>
            Back
          </ButtonLink>
        )}
      </header>

      <main className="pair__main">
        <section className="pair__intro">
          {confirming ? (
            <>
              <div className="pair__heading">
                <span className="label label--laser">Check the code</span>
                <h1 className="pair__title">Locked on.</h1>
                <p className="pair__lead">
                  Your phone shows a code too. If both codes match, name the phone and open the
                  beam.
                </p>
              </div>
              <ConfirmForm
                key={state.code}
                phoneName={state.phoneName}
                onConfirm={onConfirm}
                onReject={onReject}
              />
            </>
          ) : (
            <Intro />
          )}
        </section>

        {confirming ? (
          <ConfirmPanel code={state.code} />
        ) : (
          <QrPanel
            state={state}
            onNewCode={onNewCode}
            {...(clock === undefined ? {} : { clock })}
          />
        )}
      </main>
    </div>
  );
}

function Intro() {
  return (
    <>
      <div className="pair__heading">
        <span className="label label--laser">Pair a phone</span>
        <h1 className="pair__title">Lock on.</h1>
        <p className="pair__lead">
          Scan this code with Beam on your Android phone. A direct, encrypted beam opens between the
          phone and this browser.
        </p>
      </div>

      <ol className="pair__steps">
        <li>
          <span className="pair__step mono">01</span>
          <span>
            Open <strong>Beam</strong> on your phone.
          </span>
        </li>
        <li>
          <span className="pair__step mono">02</span>
          <span>
            Tap <strong>Scan code</strong>.
          </span>
        </li>
        <li>
          <span className="pair__step mono">03</span>
          <span>Point the camera at this screen.</span>
        </li>
      </ol>

      <p className="pair__note">
        <LockIcon size={16} />
        No account. Nothing is stored on a server.
      </p>

      <details className="pair__how">
        <summary>How pairing works</summary>
        <p>
          The code carries this browser’s public key. When your phone scans it, the two devices swap
          keys and open an encrypted connection straight to each other. Beam’s server only helps
          them find each other; it never sees what you send.
        </p>
      </details>
    </>
  );
}
