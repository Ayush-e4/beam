import type { TrustedPhone } from './protocol';
import { applyEvent, INITIAL } from './store';

const phone: TrustedPhone = { key: 'ab', deviceId: '7f3a', name: 'Galaxy S21 FE', pairedAt: 1 };
const qr = { size: 1, modules: Uint8Array.from([1]) };

describe('applyEvent', () => {
  it('starts unpaired, or searching for the last phone', () => {
    expect(applyEvent(INITIAL, { type: 'started', phones: [] })).toMatchObject({
      ready: true,
      link: { kind: 'off' },
    });
    expect(applyEvent(INITIAL, { type: 'started', phones: [phone] }).link).toEqual({
      kind: 'searching',
      phone: { id: '7f3a', name: 'Galaxy S21 FE' },
    });
  });

  it('follows pairing to a trusted, linked phone', () => {
    let state = applyEvent(INITIAL, { type: 'started', phones: [] });
    state = applyEvent(state, {
      type: 'pairing',
      update: {
        kind: 'waiting',
        qr,
        invite: 'BEAM1:x',
        room: 'ab',
        issuedAt: 0,
        expiresAt: 600_000,
      },
    });
    expect(state.pairing).toMatchObject({ kind: 'waiting', invite: 'BEAM1:x' });

    state = applyEvent(state, { type: 'pairing', update: { kind: 'paired', phone } });
    expect(state.phones).toEqual([phone]);
    expect(state.pairing).toEqual({ kind: 'starting' });
    expect(state.link).toMatchObject({ kind: 'linked' });
  });

  it('shows why the engine cannot run', () => {
    expect(applyEvent(INITIAL, { type: 'unavailable', problem: 'unsupported' }).pairing).toEqual({
      kind: 'failed',
      problem: 'unsupported',
    });
  });

  it('tracks the link', () => {
    const state = applyEvent(INITIAL, { type: 'link', update: { kind: 'lost', phone } });
    expect(state.link).toEqual({ kind: 'lost', phone: { id: '7f3a', name: 'Galaxy S21 FE' } });
  });
});
