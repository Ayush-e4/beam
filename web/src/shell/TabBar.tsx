import { routeHref, type Route } from '../app/route';
import { ClipboardIcon, FilesIcon, SettingsIcon } from '../ui/icons';

import './tabbar.css';

const TABS: { route: Route; label: string; icon: typeof ClipboardIcon }[] = [
  { route: 'clipboard', label: 'Clipboard', icon: ClipboardIcon },
  { route: 'files', label: 'Files', icon: FilesIcon },
  { route: 'settings', label: 'Settings', icon: SettingsIcon },
];

/**
 * The navigation on narrow screens. The beam runs along the top edge of the bar and lights up
 * above the open screen, the same idea as the sidebar's splitter.
 */
export function TabBar({ active, live }: { active: Route; live: boolean }) {
  return (
    <nav className={live ? 'tabbar tabbar--live' : 'tabbar'} aria-label="Screens">
      {TABS.map(({ route, label, icon: TabIcon }) => (
        <a
          key={route}
          className="tabbar__tab"
          href={routeHref(route)}
          aria-current={route === active ? 'page' : undefined}
        >
          <TabIcon size={22} />
          <span>{label}</span>
        </a>
      ))}
    </nav>
  );
}
