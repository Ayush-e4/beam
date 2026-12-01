import type { PairingProblem } from '../beam/model';

import { PhoneUnreachable } from './connect';
import { ROOM_EXPIRED, RoomClosed, RoomUnreachable } from './room';

/** The engine's errors carry a category (core/beam-web/src/errors.rs). */
export function category(error: unknown): string | undefined {
  if (error instanceof Error && 'category' in error && typeof error.category === 'string') {
    return error.category;
  }
  return undefined;
}

/** Which message the pairing screen shows for an error. */
export function pairingProblem(error: unknown): PairingProblem {
  if (error instanceof RoomClosed) {
    return error.code === ROOM_EXPIRED ? 'expired' : 'offline';
  }
  if (error instanceof RoomUnreachable) {
    return 'offline';
  }
  if (error instanceof PhoneUnreachable) {
    return 'unreachable';
  }
  const kind = category(error);
  if (kind === 'network') {
    return 'unreachable';
  }
  if (kind === 'crypto' || kind === 'cancelled') {
    return 'rejected';
  }
  return 'engine';
}
