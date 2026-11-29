import { fireEvent, render, screen } from '@testing-library/react';

import type { PairingState } from '../../beam/model';

import { PairScreen } from './PairScreen';

const qr = { size: 3, modules: Uint8Array.from([1, 0, 1, 0, 1, 0, 1, 0, 1]) };

function renderPair(state: PairingState) {
  const handlers = { onNewCode: vi.fn(), onConfirm: vi.fn(), onReject: vi.fn() };
  render(<PairScreen state={state} {...handlers} clock={() => 1_000} />);
  return handlers;
}

describe('PairScreen', () => {
  it('shows the code with the time it has left', () => {
    const { onNewCode } = renderPair({
      kind: 'waiting',
      qr,
      issuedAt: 0,
      expiresAt: 600_000,
    });

    expect(screen.getByRole('img', { name: /Pairing code/ })).toBeInTheDocument();
    expect(screen.getByText('New code in 9:59')).toBeInTheDocument();
    expect(screen.getByRole('progressbar', { name: 'Time left on this code' })).toHaveAttribute(
      'aria-valuenow',
      '100',
    );

    fireEvent.click(screen.getByRole('button', { name: 'Show a new code' }));
    expect(onNewCode).toHaveBeenCalledOnce();
  });

  it('says what went wrong and how to go on', () => {
    const { onNewCode } = renderPair({ kind: 'failed', problem: 'unreachable' });

    expect(screen.getByRole('heading', { name: 'Couldn’t reach your phone' })).toBeInTheDocument();
    expect(screen.getByRole('status')).toHaveTextContent('Couldn’t reach your phone');
    fireEvent.click(screen.getByRole('button', { name: 'Try again' }));
    expect(onNewCode).toHaveBeenCalledOnce();
  });

  it('reads a code the engine already spaced', () => {
    renderPair({ kind: 'confirm', code: '924 461', phoneName: 'Phone' });

    expect(screen.getByLabelText('Verification code: 9 2 4 4 6 1')).toHaveTextContent('924 461');
  });

  it('asks to check the verification code before trusting the phone', () => {
    const { onConfirm } = renderPair({
      kind: 'confirm',
      code: '042917',
      phoneName: 'Galaxy S21 FE',
    });

    expect(screen.getByLabelText('Verification code: 0 4 2 9 1 7')).toHaveTextContent('042 917');

    const name = screen.getByRole('textbox', { name: 'Name this phone' });
    fireEvent.change(name, { target: { value: '  Work phone  ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Open the beam' }));

    expect(onConfirm).toHaveBeenCalledWith('Work phone');
  });

  it('will not trust a phone without a name', () => {
    const { onConfirm } = renderPair({ kind: 'confirm', code: '042917', phoneName: '' });

    fireEvent.click(screen.getByRole('button', { name: 'Open the beam' }));

    expect(onConfirm).not.toHaveBeenCalled();
    expect(screen.getByRole('textbox', { name: 'Name this phone' })).toHaveAccessibleDescription(
      'Give the phone a name.',
    );
  });

  it('drops the phone when the codes differ', () => {
    const { onReject } = renderPair({ kind: 'confirm', code: '042917', phoneName: 'Phone' });

    fireEvent.click(screen.getByRole('button', { name: 'Codes don’t match' }));

    expect(onReject).toHaveBeenCalledOnce();
  });
});
