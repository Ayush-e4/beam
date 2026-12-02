import { act, fireEvent, render, screen, within } from '@testing-library/react';

import type { Transfer } from '../../beam/model';

import { FilesScreen, type FilesScreenProps } from './FilesScreen';

const now = new Date(2026, 10, 29, 10, 50).getTime();

const moving: Transfer = {
  id: 'moving',
  direction: 'in',
  files: [
    { path: 'Trip photos/1.jpg', size: 600_000_000 },
    { path: 'Trip photos/2.jpg', size: 700_000_000 },
  ],
  totalBytes: 1_300_000_000,
  doneBytes: 936_000_000,
  bytesPerSecond: 86_000_000,
  status: 'moving',
  at: now,
};
const landed: Transfer = {
  id: 'landed',
  direction: 'in',
  files: [{ path: 'IMG_2231.jpg', size: 4_200_000 }],
  totalBytes: 4_200_000,
  doneBytes: 4_200_000,
  bytesPerSecond: 0,
  status: 'landed',
  at: now - 6 * 60_000,
};

function renderScreen(props: Partial<FilesScreenProps> = {}) {
  const handlers = {
    onSendFiles: vi.fn(() => Promise.resolve()),
    onCancel: vi.fn(),
    onSave: vi.fn(() => Promise.resolve()),
    onDismiss: vi.fn(),
  };
  render(
    <FilesScreen
      transfers={[moving, landed]}
      phoneName="Galaxy S21 FE"
      canSend
      clock={() => now}
      {...handlers}
      {...props}
    />,
  );
  return handlers;
}

describe('FilesScreen', () => {
  it('shows the transfer under way', () => {
    const { onCancel } = renderScreen();
    const card = screen.getByRole('article', { name: 'In flight · Trip photos' });

    expect(within(card).getByRole('progressbar', { name: 'Trip photos' })).toHaveAttribute(
      'aria-valuenow',
      '72',
    );
    expect(card).toHaveTextContent('936 MB of 1.3 GB');
    expect(card).toHaveTextContent('86 MB/s');
    expect(card).toHaveTextContent('4 s');

    fireEvent.click(within(card).getByRole('button', { name: 'Cancel' }));
    expect(onCancel).toHaveBeenCalledWith('moving');
  });

  it('saves files the phone sent', async () => {
    const { onSave } = renderScreen();
    const list = screen.getByRole('region', { name: 'Landed' });

    expect(list).toHaveTextContent('Received · 4.2 MB · waiting to be saved');
    await act(async () => {
      fireEvent.click(within(list).getByRole('button', { name: 'Save IMG_2231.jpg' }));
      await Promise.resolve();
    });

    expect(onSave).toHaveBeenCalledWith('landed');
  });

  it('lets received files go without saving them', () => {
    const { onDismiss, onSave } = renderScreen();
    const list = screen.getByRole('region', { name: 'Landed' });

    fireEvent.click(within(list).getByRole('button', { name: 'Dismiss IMG_2231.jpg' }));

    expect(onDismiss).toHaveBeenCalledWith('landed');
    expect(onSave).not.toHaveBeenCalled();
  });

  it('says so when saving fails', async () => {
    const { onSave } = renderScreen();
    onSave.mockImplementationOnce(() => Promise.reject(new Error('disk full')));

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Save IMG_2231.jpg' }));
      await Promise.resolve();
    });

    expect(screen.getByRole('alert')).toHaveTextContent('Couldn’t save the files.');
  });

  it('sends dropped files', () => {
    const { onSendFiles } = renderScreen();
    const file = new File(['hello'], 'notes.txt', { type: 'text/plain' });

    fireEvent.drop(screen.getByRole('region', { name: 'Drop files to send' }), {
      dataTransfer: { files: [file] },
    });

    expect(onSendFiles).toHaveBeenCalledWith([file]);
  });

  it('says why it cannot send while the phone is away', () => {
    renderScreen({ canSend: false });

    expect(screen.getByRole('button', { name: 'Choose files' })).toBeDisabled();
    expect(
      screen.getByText('Galaxy S21 FE isn’t linked. Open Beam on it to send files.'),
    ).toBeVisible();
  });

  it('explains what will happen before any files move', () => {
    renderScreen({ transfers: [] });

    expect(screen.getByRole('heading', { name: 'No files yet' })).toBeVisible();
  });
});
