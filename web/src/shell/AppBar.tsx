import { routeHref, type Route } from '../app/route';
import { ButtonLink } from '../ui/Button';
import { PlusIcon, SettingsIcon } from '../ui/icons';
import { Logo } from '../ui/Logo';

import './appbar.css';

export function AppBar({ route }: { route: Route }) {
  return (
    <header className="appbar">
      <a className="appbar__home" href={routeHref('clipboard')} aria-label="Beam, go to Clipboard">
        <Logo />
      </a>
      <div className="appbar__actions">
        <ButtonLink href={routeHref('pair')} icon={<PlusIcon size={16} />}>
          <span className="appbar__pair-text">Pair a phone</span>
        </ButtonLink>
        <ButtonLink
          className="appbar__settings"
          href={routeHref('settings')}
          icon={<SettingsIcon size={18} />}
          iconOnly
          aria-current={route === 'settings' ? 'page' : undefined}
        >
          Settings
        </ButtonLink>
      </div>
    </header>
  );
}
