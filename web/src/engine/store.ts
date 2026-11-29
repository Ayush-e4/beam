/** The page's picture of the engine: what the screens show, rebuilt from the worker's events. */
import type {
  ClipEntry,
  Device,
  IncomingOffer,
  LinkState,
  PairingState,
  Transfer,
} from '../beam/model';

import type { EngineEvent, LinkUpdate, PairingUpdate, TrustedPhone } from './protocol';

export interface AppSnapshot {
  /** The engine has loaded and read what this browser stored. */
  ready: boolean;
  phones: TrustedPhone[];
  link: LinkState;
  pairing: PairingState;
  clips: ClipEntry[];
  transfers: Transfer[];
  offer: IncomingOffer | null;
}

export const INITIAL: AppSnapshot = {
  ready: false,
  phones: [],
  link: { kind: 'off' },
  pairing: { kind: 'starting' },
  clips: [],
  transfers: [],
  offer: null,
};

export function device(phone: TrustedPhone): Device {
  return { id: phone.deviceId, name: phone.name };
}

function linkState(update: LinkUpdate): LinkState {
  return { kind: update.kind, phone: device(update.phone) };
}

function pairingState(update: Exclude<PairingUpdate, { kind: 'paired' }>): PairingState {
  if (update.kind !== 'waiting') {
    return update;
  }
  const { qr, invite, room, issuedAt, expiresAt } = update;
  return { kind: 'waiting', qr, invite, room, issuedAt, expiresAt };
}

/** Applies one event from the worker. Clips and sends are side effects the client handles. */
export function applyEvent(state: AppSnapshot, event: EngineEvent): AppSnapshot {
  switch (event.type) {
    case 'started': {
      const [latest] = event.phones;
      return {
        ...state,
        ready: true,
        phones: event.phones,
        link: latest ? { kind: 'searching', phone: device(latest) } : { kind: 'off' },
      };
    }
    case 'unavailable':
      return {
        ...state,
        pairing: { kind: 'failed', problem: event.problem },
        link: { kind: 'off' },
      };
    case 'pairing': {
      const { update } = event;
      if (update.kind === 'paired') {
        const others = state.phones.filter((phone) => phone.key !== update.phone.key);
        return {
          ...state,
          phones: [update.phone, ...others],
          pairing: { kind: 'starting' },
          link: { kind: 'linked', phone: device(update.phone) },
        };
      }
      return { ...state, pairing: pairingState(update) };
    }
    case 'link':
      return { ...state, link: linkState(event.update) };
    case 'clip':
    case 'sent':
      return state;
  }
}
