import { render, screen } from '@testing-library/react';

import { Beamline } from './Beamline';

const phone = { id: '7f3a9c21', name: 'Galaxy S21 FE' };

describe('Beamline', () => {
  it('names both ends and the state of the link', () => {
    render(<Beamline link={{ kind: 'linked', phone }} thisDevice="Chrome on Mac" />);
    const beamline = screen.getByRole('region', { name: 'Beamline' });

    expect(beamline).toHaveTextContent('Galaxy S21 FE');
    expect(beamline).toHaveTextContent('Linked · same Wi-Fi');
    expect(beamline).toHaveTextContent('Chrome on Mac');
  });

  it('announces changes to screen readers', () => {
    const { rerender } = render(<Beamline link={{ kind: 'linked', phone }} thisDevice="Chrome" />);
    rerender(<Beamline link={{ kind: 'lost', phone }} thisDevice="Chrome" />);

    expect(screen.getByRole('status')).toHaveTextContent('Lost the link to Galaxy S21 FE.');
  });

  it('shows the speed while files move', () => {
    render(
      <Beamline link={{ kind: 'inFlight', phone, bytesPerSecond: 86e6 }} thisDevice="Chrome" />,
    );

    expect(screen.getByRole('region', { name: 'Beamline' })).toHaveTextContent('86MB/s');
  });

  it('draws one look per state', () => {
    const { container, rerender } = render(<Beamline link={{ kind: 'off' }} thisDevice="Chrome" />);
    expect(container.querySelector('.beam')).toBeNull();

    rerender(<Beamline link={{ kind: 'searching', phone }} thisDevice="Chrome" />);
    expect(container.querySelector('.beam__dashes')).not.toBeNull();

    rerender(<Beamline link={{ kind: 'held', phone }} thisDevice="Chrome" />);
    expect(container.querySelector('.beam__gate')).not.toBeNull();
  });
});
