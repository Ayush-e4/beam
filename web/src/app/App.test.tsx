import { render, screen } from '@testing-library/react';

import { App, type AppActions } from './App';

const actions: AppActions = {
  newCode: vi.fn(),
  ensureCode: vi.fn(),
  confirmPhone: vi.fn(),
  rejectPhone: vi.fn(),
  sendText: vi.fn(() => Promise.resolve()),
  sendImage: vi.fn(() => Promise.resolve()),
  sendFiles: vi.fn(() => Promise.resolve()),
  cancelTransfer: vi.fn(),
  saveTransfer: vi.fn(() => Promise.resolve()),
  dismissTransfer: vi.fn(),
  acceptOffer: vi.fn(),
  declineOffer: vi.fn(),
};
const phone = { id: '7f3a9c21', name: 'Galaxy S21 FE' };

describe('App', () => {
  afterEach(() => {
    window.location.hash = '';
  });

  it('opens on pairing while no phone is paired', () => {
    window.location.hash = '#/files';
    render(
      <App
        link={{ kind: 'off' }}
        pairing={{ kind: 'starting' }}
        clips={[]}
        transfers={[]}
        offer={null}
        filesReady
        thisDevice="Chrome on Mac"
        actions={actions}
      />,
    );

    expect(screen.getByRole('heading', { level: 1, name: 'Lock on.' })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Back' })).not.toBeInTheDocument();
  });

  it('shows the shell once a phone is paired', () => {
    render(
      <App
        link={{ kind: 'linked', phone }}
        pairing={{ kind: 'starting' }}
        clips={[]}
        transfers={[]}
        offer={null}
        filesReady
        thisDevice="Chrome on Mac"
        actions={actions}
      />,
    );

    expect(screen.getByRole('heading', { level: 1, name: 'Clipboard' })).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Beamline' })).toHaveTextContent('Galaxy S21 FE');
  });

  it('pairs another phone with a way back', () => {
    window.location.hash = '#/pair';
    render(
      <App
        link={{ kind: 'linked', phone }}
        pairing={{ kind: 'starting' }}
        clips={[]}
        transfers={[]}
        offer={null}
        filesReady
        thisDevice="Chrome on Mac"
        actions={actions}
      />,
    );

    expect(screen.getByRole('link', { name: 'Back' })).toHaveAttribute('href', '#/clipboard');
  });

  it('asks before receiving files the phone offers', () => {
    render(
      <App
        link={{ kind: 'held', phone }}
        pairing={{ kind: 'starting' }}
        clips={[]}
        transfers={[]}
        offer={{ id: 'o', files: [{ path: 'a.pdf', size: 220 }], totalBytes: 220 }}
        filesReady
        thisDevice="Chrome on Mac"
        actions={actions}
      />,
    );

    expect(
      screen.getByRole('dialog', { name: 'Galaxy S21 FE wants to send 1 item' }),
    ).toBeInTheDocument();
  });
});
