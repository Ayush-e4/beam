import type { Transfer } from '../beam/model';

import type { TransferUpdate } from './protocol';
import { applyTransfer, shownLink } from './transfers';

const update: TransferUpdate = {
  id: 'out-1',
  direction: 'out',
  files: [{ path: 'a.bin', size: 4000 }],
  totalBytes: 4000,
  doneBytes: 0,
  status: 'moving',
};
const phone = { id: '7f3a', name: 'Galaxy S21 FE' };

describe('applyTransfer', () => {
  it('adds a new transfer first, starting now', () => {
    const older = applyTransfer([], { ...update, id: 'old' }, 500);
    const [first] = applyTransfer(older, update, 1000);
    expect(first).toMatchObject({ id: 'out-1', at: 1000, bytesPerSecond: 0 });
  });

  it('keeps the start time while moving and averages the speed since then', () => {
    const started = applyTransfer([], update, 1000);
    const [moved] = applyTransfer(started, { ...update, doneBytes: 2000 }, 3000);
    expect(moved).toMatchObject({ at: 1000, doneBytes: 2000, bytesPerSecond: 1000 });
  });

  it('dates an ended transfer to when it ended, with no speed', () => {
    const started = applyTransfer([], update, 1000);
    const [ended] = applyTransfer(started, { ...update, status: 'done' }, 5000);
    expect(ended).toMatchObject({ at: 5000, status: 'done', bytesPerSecond: 0 });
  });

  it('keeps when a transfer brought back after a reload landed', () => {
    const [restored] = applyTransfer([], { ...update, status: 'landed', at: 700 }, 5000);
    expect(restored).toMatchObject({ at: 700, status: 'landed' });
  });
});

describe('shownLink', () => {
  const moving = (bytesPerSecond: number): Transfer => ({
    ...update,
    bytesPerSecond,
    at: 1,
  });

  it('holds the beam while an offer waits', () => {
    expect(shownLink({ kind: 'linked', phone }, [], true)).toEqual({ kind: 'held', phone });
  });

  it('shows moving files in flight at their combined speed', () => {
    const shown = shownLink({ kind: 'linked', phone }, [moving(10), moving(5)], false);
    expect(shown).toEqual({ kind: 'inFlight', phone, bytesPerSecond: 15 });
  });

  it('leaves a link that is not linked alone', () => {
    const searching = { kind: 'searching', phone } as const;
    expect(shownLink(searching, [moving(10)], true)).toBe(searching);
  });
});
