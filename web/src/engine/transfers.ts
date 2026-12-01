/** The page's list of transfers, rebuilt from the worker's updates. */
import type { LinkState, Transfer } from '../beam/model';

import type { TransferUpdate } from './protocol';

/**
 * Applies `update` to `transfers` (newest first). A moving transfer's `at` is when it started
 * and its speed the average since then; once it ends, `at` is when it ended (the update's own
 * `at` for one brought back after a reload, otherwise `now`).
 */
export function applyTransfer(
  transfers: readonly Transfer[],
  update: TransferUpdate,
  now: number,
): Transfer[] {
  const before = transfers.find((transfer) => transfer.id === update.id);
  const started = before?.status === 'moving' ? before.at : now;
  const moving = update.status === 'moving';
  const seconds = (now - started) / 1000;
  const transfer: Transfer = {
    ...update,
    bytesPerSecond: moving && seconds > 0 ? update.doneBytes / seconds : 0,
    at: moving ? started : (update.at ?? now),
  };
  if (!before) {
    return [transfer, ...transfers];
  }
  return transfers.map((existing) => (existing.id === update.id ? transfer : existing));
}

/**
 * The link as the beamline draws it: while linked, an offer holds the beam and moving files
 * show as in flight at their combined speed.
 */
export function shownLink(
  link: LinkState,
  transfers: readonly Transfer[],
  offerWaiting: boolean,
): LinkState {
  if (link.kind !== 'linked') {
    return link;
  }
  if (offerWaiting) {
    return { kind: 'held', phone: link.phone };
  }
  const moving = transfers.filter((transfer) => transfer.status === 'moving');
  if (moving.length === 0) {
    return link;
  }
  const bytesPerSecond = moving.reduce((sum, transfer) => sum + transfer.bytesPerSecond, 0);
  return { kind: 'inFlight', phone: link.phone, bytesPerSecond };
}
