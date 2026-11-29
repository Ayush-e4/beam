import { fireEvent, render, screen } from '@testing-library/react';

import { OfferDialog } from './OfferDialog';

const offer = {
  id: 'o',
  files: [
    { path: 'Trip photos/1.jpg', size: 600_000_000 },
    { path: 'Trip photos/2.jpg', size: 700_000_000 },
    { path: 'boarding-pass.pdf', size: 220_000 },
  ],
  totalBytes: 1_300_220_000,
};

describe('OfferDialog', () => {
  it('lists what the phone wants to send and waits for an answer', () => {
    const onAccept = vi.fn();
    const onDecline = vi.fn();
    render(
      <OfferDialog
        offer={offer}
        phoneName="Galaxy S21 FE"
        onAccept={onAccept}
        onDecline={onDecline}
      />,
    );

    const dialog = screen.getByRole('dialog', { name: 'Galaxy S21 FE wants to send 2 items' });
    expect(dialog).toHaveAccessibleDescription('1.3 GB in all. Nothing arrives until you say yes.');
    expect(screen.getByRole('list', { name: 'Items' })).toHaveTextContent('Folder · 2 files');

    fireEvent.click(screen.getByRole('button', { name: 'Receive 2 items' }));
    expect(onAccept).toHaveBeenCalledOnce();
    fireEvent.click(screen.getByRole('button', { name: 'Decline' }));
    expect(onDecline).toHaveBeenCalledOnce();
  });

  it('is not dismissed by Escape, since the phone is waiting', () => {
    render(
      <OfferDialog
        offer={offer}
        phoneName="Galaxy S21 FE"
        onAccept={vi.fn()}
        onDecline={vi.fn()}
      />,
    );
    const dialog = screen.getByRole('dialog');

    const cancel = new Event('cancel', { cancelable: true });
    dialog.dispatchEvent(cancel);

    expect(cancel.defaultPrevented).toBe(true);
  });
});
