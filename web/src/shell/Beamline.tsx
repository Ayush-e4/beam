import type { ReactNode } from 'react';

import { linkAnnouncement, linkStatus, speedParts } from '../beam/linkText';
import type { LinkKind, LinkState } from '../beam/model';
import { ComputerIcon, PhoneIcon } from '../ui/icons';

import './beamline.css';
import './beam-node.css';

interface BeamlineProps {
  link: LinkState;
  /** This browser's name, such as "Chrome on Mac". */
  thisDevice: string;
}

/** Kinds where the beam is up and the devices see each other. */
const LIVE: readonly LinkKind[] = ['linked', 'inFlight', 'held'];

/**
 * The connection itself, across the top of every screen: the phone on the left, this browser on
 * the right, and the beam between them drawn in the look of the link's state.
 */
export function Beamline({ link, thisDevice }: BeamlineProps) {
  const live = LIVE.includes(link.kind);
  const phoneName = link.kind === 'off' ? 'No phone' : link.phone.name;

  return (
    <section className={`beamline beamline--${link.kind}`} aria-label="Beamline">
      <div className="beamline__ruler" aria-hidden="true" />
      <Beam kind={link.kind} />
      {link.kind === 'inFlight' && <Gauge bytesPerSecond={link.bytesPerSecond} />}

      <Node side="phone" live={live} ghost={link.kind === 'off' || link.kind === 'searching'}>
        <PhoneIcon />
      </Node>
      <Node side="computer" live={live} ghost={false}>
        <ComputerIcon />
      </Node>
      <span className="beamline__trunk" aria-hidden="true" />

      <div className="beamline__who beamline__who--phone">
        <span className="beamline__name">{phoneName}</span>
        <span className={live || link.kind === 'searching' ? 'label label--laser' : 'label'}>
          {linkStatus(link)}
        </span>
      </div>
      <span className="beamline__caption label">End-to-end encrypted · device to device</span>
      <div className="beamline__who beamline__who--computer">
        <span className="beamline__name">This browser</span>
        <span className="label">{thisDevice}</span>
      </div>

      <p className="visually-hidden" role="status">
        {linkAnnouncement(link)}
      </p>
    </section>
  );
}

function Beam({ kind }: { kind: LinkKind }) {
  switch (kind) {
    case 'off':
      return null;
    case 'searching':
      return (
        <div className="beam" aria-hidden="true">
          <span className="beam__dashes motion" />
        </div>
      );
    case 'lost':
      return (
        <div className="beam" aria-hidden="true">
          <span className="beam__line beam__line--left" />
          <span className="beam__line beam__line--right" />
        </div>
      );
    case 'held':
      return (
        <div className="beam" aria-hidden="true">
          <span className="beam__glow beam__glow--half" />
          <span className="beam__line beam__line--to-gate" />
          <span className="beam__gate" />
          <span className="beam__line beam__line--after-gate" />
        </div>
      );
    case 'linked':
    case 'inFlight': {
      const pulses = kind === 'inFlight' ? [0, 1, 2] : [0];
      return (
        <div className="beam" aria-hidden="true">
          <span className="beam__glow" />
          <span className="beam__line" />
          {pulses.map((pulse) => (
            <span key={pulse} className="beam__track motion" data-pulse={pulse}>
              <span className="beam__pulse" />
            </span>
          ))}
        </div>
      );
    }
  }
}

function Gauge({ bytesPerSecond }: { bytesPerSecond: number }) {
  const { value, unit } = speedParts(bytesPerSecond);
  return (
    <div className="beamline__gauge">
      <span className="beamline__speed mono">{value}</span>
      <span className="label">{unit}</span>
    </div>
  );
}

interface NodeProps {
  side: 'phone' | 'computer';
  live: boolean;
  /** Draws the device as a dashed outline: it is not here. */
  ghost: boolean;
  children: ReactNode;
}

function Node({ side, live, ghost, children }: NodeProps) {
  const classes = ['node', `node--${side}`, ghost ? 'node--ghost' : '', live ? 'node--live' : ''];
  return (
    <span className={classes.filter(Boolean).join(' ')} aria-hidden="true">
      {live && <span className="node__ping motion" />}
      <span className="node__body">{children}</span>
      <span className="node__port" />
    </span>
  );
}
