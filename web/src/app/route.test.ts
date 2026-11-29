import { act, renderHook } from '@testing-library/react';

import { parseRoute, routeHref, useRoute } from './route';

describe('parseRoute', () => {
  it.each([
    ['#/files', 'files'],
    ['#settings', 'settings'],
    ['', 'clipboard'],
    ['#/nowhere', 'clipboard'],
  ])('reads %s as %s', (hash, route) => {
    expect(parseRoute(hash)).toBe(route);
  });

  it('reads back every link it makes', () => {
    expect(parseRoute(routeHref('settings'))).toBe('settings');
  });
});

describe('useRoute', () => {
  afterEach(() => {
    window.location.hash = '';
  });

  it('follows the hash', () => {
    const { result } = renderHook(() => useRoute());
    expect(result.current).toBe('clipboard');

    act(() => {
      window.location.hash = '#/files';
      window.dispatchEvent(new HashChangeEvent('hashchange'));
    });

    expect(result.current).toBe('files');
  });
});
