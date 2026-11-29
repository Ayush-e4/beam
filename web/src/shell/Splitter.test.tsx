import { render, screen } from '@testing-library/react';

import { Splitter } from './Splitter';

describe('Splitter', () => {
  it('marks the open screen', () => {
    render(<Splitter active="files" live />);

    expect(screen.getByRole('link', { name: 'Files' })).toHaveAttribute('aria-current', 'page');
    expect(screen.getByRole('link', { name: 'Clipboard' })).not.toHaveAttribute('aria-current');
  });

  it('lists features that are coming later without linking them', () => {
    render(<Splitter active="clipboard" live />);

    expect(screen.queryByRole('link', { name: /Folder sync/ })).not.toBeInTheDocument();
    expect(screen.getAllByText(/coming later/)).toHaveLength(3);
  });

  it('shows a readout next to a feature', () => {
    render(<Splitter active="clipboard" live badges={{ files: '72%' }} />);

    expect(screen.getByRole('link', { name: 'Files 72%' })).toBeInTheDocument();
  });
});
