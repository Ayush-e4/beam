import type { LinkState, PairingState } from '../beam/model';
import { PairScreen } from '../screens/pair/PairScreen';
import { ScreenHeader } from '../screens/ScreenHeader';
import { Shell } from '../shell/Shell';

import { routeHref, useRoute, type Route } from './route';

/** What the user can ask the engine to do from the screens. */
export interface AppActions {
  newCode: () => void;
  confirmPhone: (phoneName: string) => void;
  rejectPhone: () => void;
}

export interface AppProps {
  link: LinkState;
  pairing: PairingState;
  /** This browser's name, such as "Chrome on Mac". */
  thisDevice: string;
  actions: AppActions;
  clock?: () => number;
}

/**
 * Without a paired phone the whole app is the pairing screen. Once a phone is trusted, the
 * shell holds every screen and pairing another phone opens from its app bar.
 */
export function App({ link, pairing, thisDevice, actions, clock }: AppProps) {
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
      <Screen route={route} />
    </Shell>
  );
}

function Screen({ route }: { route: Exclude<Route, 'pair'> }) {
  switch (route) {
    case 'clipboard':
      return <ScreenHeader title="Clipboard">Copy on one device, paste on the other.</ScreenHeader>;
    case 'files':
      return <ScreenHeader title="Files">Original quality, no size limit.</ScreenHeader>;
    case 'settings':
      return <ScreenHeader title="Settings" />;
  }
}
