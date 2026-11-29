import { useRef, type ReactNode } from 'react';

import type { Route } from '../app/route';
import type { LinkState } from '../beam/model';

import { AppBar } from './AppBar';
import { Beamline } from './Beamline';
import { Splitter } from './Splitter';
import { TabBar } from './TabBar';
import './shell.css';

interface ShellProps {
  route: Route;
  link: LinkState;
  thisDevice: string;
  badges?: Partial<Record<Route, string>>;
  children: ReactNode;
}

/** The frame of a paired browser: app bar, beamline, navigation and the open screen. */
export function Shell({ route, link, thisDevice, badges = {}, children }: ShellProps) {
  const main = useRef<HTMLElement>(null);
  const live = link.kind === 'linked' || link.kind === 'inFlight' || link.kind === 'held';

  return (
    <div className="shell">
      <button
        type="button"
        className="shell__skip"
        onClick={() => {
          main.current?.focus();
        }}
      >
        Skip to content
      </button>
      <AppBar route={route} />
      <Beamline link={link} thisDevice={thisDevice} />
      <div className="shell__body">
        <Splitter active={route} live={live} badges={badges} />
        <main ref={main} className="shell__main" tabIndex={-1}>
          <div key={route} className="shell__screen motion">
            {children}
          </div>
        </main>
      </div>
      <TabBar active={route} live={live} />
    </div>
  );
}
