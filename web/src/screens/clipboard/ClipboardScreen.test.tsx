import { act, fireEvent, render, screen } from '@testing-library/react';

import type { ClipEntry } from '../../beam/model';

import { ClipboardScreen, type ClipboardScreenProps } from './ClipboardScreen';

const now = new Date(2026, 10, 29, 10, 50).getTime();

const code: ClipEntry = {
  id: 'code',
  from: 'phone',
  kind: 'code',
  text: 'Your code is 482913',
  code: '482913',
  sensitive: true,
  at: now - 30_000,
  onClipboard: true,
};
const link: ClipEntry = {
  id: 'link',
  from: 'phone',
  kind: 'link',
  text: 'https://example.com/booking',
  sensitive: false,
  at: now - 5 * 60_000,
  onClipboard: true,
};
const sent: ClipEntry = {
  id: 'sent',
  from: 'browser',
  kind: 'text',
  text: 'Meet at 7',
  sensitive: false,
  at: now - 6 * 60_000,
  onClipboard: true,
};
const password: ClipEntry = { ...sent, id: 'pw', from: 'phone', text: 'hunter2', sensitive: true };

function renderScreen(props: Partial<ClipboardScreenProps> = {}) {
  const handlers = {
    onSendText: vi.fn(() => Promise.resolve()),
    onSendImage: vi.fn(() => Promise.resolve()),
  };
  render(
    <ClipboardScreen
      clips={[code, link, sent]}
      phoneName="Galaxy S21 FE"
      canSend
      clock={() => now}
      {...handlers}
      {...props}
    />,
  );
  return handlers;
}

describe('ClipboardScreen', () => {
  it('shows the newest item from the phone large, and the rest below', () => {
    renderScreen();

    expect(screen.getByLabelText('Code 4 8 2 9 1 3')).toHaveTextContent('482913');
    expect(screen.getByRole('heading', { name: 'Just arrived · One-time code' })).toBeVisible();
    const earlier = screen.getByRole('region', { name: 'Earlier' });
    expect(earlier).toHaveTextContent('example.com/booking');
    expect(earlier).toHaveTextContent('Meet at 7');
    expect(earlier).toHaveTextContent('Text · sent to Galaxy S21 FE');
  });

  it('keeps sensitive items out of the list and masks them until asked', () => {
    renderScreen({ clips: [password, link] });

    expect(screen.queryByText('hunter2')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Show' }));
    expect(screen.getByText('hunter2')).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Earlier' })).not.toHaveTextContent('hunter2');
  });

  it('copies the code and says so', async () => {
    const writeText = vi.fn(() => Promise.resolve());
    Object.defineProperty(navigator, 'clipboard', { value: { writeText }, configurable: true });
    renderScreen();

    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Copy again' }));
      await Promise.resolve();
    });

    expect(writeText).toHaveBeenCalledWith('482913');
    expect(screen.getByRole('button', { name: 'Copied' })).toBeInTheDocument();
  });

  it('sends what was typed and clears the box', async () => {
    const { onSendText } = renderScreen();
    const box = screen.getByRole('textbox', { name: 'Send to Galaxy S21 FE' });

    fireEvent.change(box, { target: { value: 'Hello phone' } });
    await act(async () => {
      fireEvent.click(screen.getByRole('button', { name: 'Beam it' }));
      await Promise.resolve();
    });

    expect(onSendText).toHaveBeenCalledWith('Hello phone');
    expect(box).toHaveValue('');
    expect(screen.getByText('On Galaxy S21 FE’s clipboard.')).toBeInTheDocument();
  });

  it('keeps the text and explains when sending fails', async () => {
    const { onSendText } = renderScreen();
    onSendText.mockImplementationOnce(() => Promise.reject(new Error('gone')));
    const box = screen.getByRole('textbox', { name: 'Send to Galaxy S21 FE' });

    fireEvent.change(box, { target: { value: 'Hello' } });
    await act(async () => {
      fireEvent.keyDown(box, { key: 'Enter', ctrlKey: true });
      await Promise.resolve();
    });

    expect(box).toHaveValue('Hello');
    expect(screen.getByText(/Couldn’t send/)).toBeInTheDocument();
  });

  it('says why it cannot send while the phone is away', () => {
    renderScreen({ canSend: false });

    expect(screen.getByRole('button', { name: 'Beam it' })).toBeDisabled();
    expect(screen.getByText('Galaxy S21 FE isn’t linked. Open Beam on it to send.')).toBeVisible();
  });

  it('explains what will happen before anything is copied', () => {
    renderScreen({ clips: [] });

    expect(screen.getByRole('heading', { name: 'Nothing copied yet' })).toBeVisible();
  });
});
