import type {
  ClipEntry,
  Device,
  IncomingOffer,
  LinkState,
  PairingState,
  Transfer,
} from '../beam/model';
import { percentDone } from '../beam/transfers';
import { ClipboardScreen } from '../screens/clipboard/ClipboardScreen';
import { FilesScreen } from '../screens/files/FilesScreen';
import { OfferDialog } from '../screens/offer/OfferDialog';
import { PairScreen } from '../screens/pair/PairScreen';
import { ScreenHeader } from '../screens/ScreenHeader';
import { Shell } from '../shell/Shell';

import { routeHref, useRoute, type Route } from './route';

/** What the user can ask the engine to do from the screens. */
export interface AppActions {
  newCode: () => void;
  confirmPhone: (phoneName: string) => void;
  rejectPhone: () => void;
  sendText: (text: string) => Promise<void>;
  sendImage: (image: File) => Promise<void>;
  sendFiles: (files: File[]) => Promise<void>;
  cancelTransfer: (id: string) => void;
  saveTransfer: (id: string) => Promise<void>;
  acceptOffer: () => void;
  declineOffer: () => void;
}

export interface AppProps {
  link: LinkState;
  pairing: PairingState;
  /** The shared clipboard, newest first. */
  clips: ClipEntry[];
  /** Transfers in either direction, newest first. */
  transfers: Transfer[];
  /** Files the phone wants to send, waiting for an answer. */
  offer: IncomingOffer | null;
  /** This browser's name, such as "Chrome on Mac". */
  thisDevice: string;
  actions: AppActions;
  clock?: () => number;
}

/**
 * Without a paired phone the whole app is the pairing screen. Once a phone is trusted, the
 * shell holds every screen and pairing another phone opens from its app bar.
 */
export function App(props: AppProps) {
  const { link, pairing, thisDevice, actions, clock } = props;
  const route = useRoute();

  if (link.kind === 'off' || route === 'pair') {
    return (
      <PairScreen
        state={pairing}
        onNewCode={actions.newCode}
        onConfirm={actions.confirmPhone}
        onReject={actions.rejectPhone}
        {...(link.kind === 'off' ? {} : { backHref: routeHref('clipboard') })}
        {...(clock === undefined ? {} : { clock })}
      />
    );
  }

  const linked = link.kind === 'linked' || link.kind === 'inFlight' || link.kind === 'held';
  const moving = props.transfers.find((transfer) => transfer.status === 'moving');

  return (
    <Shell
      route={route}
      link={link}
      thisDevice={thisDevice}
      badges={moving ? { files: `${String(percentDone(moving))}%` } : {}}
    >
      <Screen route={route} phone={link.phone} linked={linked} {...props} />
      {props.offer && (
        <OfferDialog
          key={props.offer.id}
          offer={props.offer}
          phoneName={link.phone.name}
          onAccept={actions.acceptOffer}
          onDecline={actions.declineOffer}
        />
      )}
    </Shell>
  );
}

type ScreenProps = AppProps & {
  route: Exclude<Route, 'pair'>;
  phone: Device;
  /** Whether the phone is here right now. */
  linked: boolean;
};

function Screen({ route, phone, linked, clips, transfers, actions, clock }: ScreenProps) {
  const clockProp = clock === undefined ? {} : { clock };
  switch (route) {
    case 'clipboard':
      return (
        <ClipboardScreen
          clips={clips}
          phoneName={phone.name}
          canSend={linked}
          onSendText={actions.sendText}
          onSendImage={actions.sendImage}
          {...clockProp}
        />
      );
    case 'files':
      return (
        <FilesScreen
          transfers={transfers}
          phoneName={phone.name}
          canSend={linked}
          onSendFiles={actions.sendFiles}
          onCancel={actions.cancelTransfer}
          onSave={actions.saveTransfer}
          {...clockProp}
        />
      );
    case 'settings':
      return <ScreenHeader title="Settings" />;
  }
}
