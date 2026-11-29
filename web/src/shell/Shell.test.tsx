import { fireEvent, render, screen } from '@testing-library/react';

import { Shell } from './Shell';

describe('Shell', () => {
  it('lets keyboard users skip to the screen', () => {
    render(
      <Shell route="clipboard" link={{ kind: 'off' }} thisDevice="Chrome">
        <p>Screen</p>
      </Shell>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Skip to content' }));

    expect(screen.getByRole('main')).toHaveFocus();
  });

  it('marks the open screen in both navigations', () => {
    render(
      <Shell route="files" link={{ kind: 'off' }} thisDevice="Chrome">
        <p>Screen</p>
      </Shell>,
    );

    // The tab bar only shows on narrow screens, so it is hidden at the test's window width.
    const current = screen.getAllByRole('link', { current: 'page', hidden: true });
    expect(current.map((link) => link.getAttribute('href'))).toEqual(['#/files', '#/files']);
  });
});
