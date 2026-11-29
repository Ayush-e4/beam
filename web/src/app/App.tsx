import type { ClipEntry, Device, LinkState, PairingState } from '../beam/model';
import { ClipboardScreen } from '../screens/clipboard/ClipboardScreen';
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
}

export interface AppProps {
  link: LinkState;
  pairing: PairingState;
  /** The shared clipboard, newest first. */
  clips: ClipEntry[];
  /** This browser's name, such as "Chrome on Mac". */
  thisDevice: string;
  actions: AppActions;
  clock?: () => number;
}

/**
 * Without a paired phone the whole app is the pairing screen. Once a phone is trusted, the
 * shell holds every screen and pairing another phone opens from its app bar.
 */
export function App({ link, pairing, clips, thisDevice, actions, clock }: AppProps) {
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

  return (
    <Shell route={route} link={link} thisDevice={thisDevice}>
      <Screen
        route={route}
        phone={link.phone}
        linked={link.kind === 'linked' || link.kind === 'inFlight' || link.kind === 'held'}
        clips={clips}
        actions={actions}
        {...(clock === undefined ? {} : { clock })}
      />
    </Shell>
  );
}

interface ScreenProps {
  route: Exclude<Route, 'pair'>;
  phone: Device;
  /** Whether the phone is here right now. */
  linked: boolean;
  clips: ClipEntry[];
  actions: AppActions;
  clock?: () => number;
}

function Screen({ route, phone, linked, clips, actions, clock }: ScreenProps) {
  switch (route) {
    case 'clipboard':
      return (
        <ClipboardScreen
          clips={clips}
          phoneName={phone.name}
          canSend={linked}
          onSendText={actions.sendText}
          onSendImage={actions.sendImage}
          {...(clock === undefined ? {} : { clock })}
        />
      );
    case 'files':
      return <ScreenHeader title="Files">Original quality, no size limit.</ScreenHeader>;
    case 'settings':
      return <ScreenHeader title="Settings" />;
  }
}
