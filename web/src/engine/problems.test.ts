import { PhoneUnreachable } from './connect';
import { pairingProblem } from './problems';
import { ROOM_EXPIRED, RoomClosed, RoomUnreachable } from './room';

function engineError(category: string): Error {
  return Object.assign(new Error('engine'), { name: 'BeamError', category });
}

describe('pairingProblem', () => {
  it.each<[unknown, string]>([
    [new RoomClosed(ROOM_EXPIRED), 'expired'],
    [new RoomClosed(1006), 'offline'],
    [new RoomUnreachable(), 'offline'],
    [new PhoneUnreachable(2), 'unreachable'],
    [engineError('network'), 'unreachable'],
    [engineError('crypto'), 'rejected'],
    [engineError('storage'), 'engine'],
    [new Error('something else'), 'engine'],
  ])('maps %s to %s', (error, problem) => {
    expect(pairingProblem(error)).toBe(problem);
  });
});
