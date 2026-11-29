import { useSyncExternalStore } from 'react';

/** The screens of a paired browser. Pairing has its own full-page screen. */
export const ROUTES = ['clipboard', 'files', 'settings', 'pair'] as const;

export type Route = (typeof ROUTES)[number];

const DEFAULT_ROUTE: Route = 'clipboard';

function isRoute(value: string): value is Route {
  return (ROUTES as readonly string[]).includes(value);
}

/**
 * Reads the screen from a location hash such as `#/files`. Hash routes keep the app a static
 * site: any host can serve it without rewrite rules.
 */
export function parseRoute(hash: string): Route {
  const name = hash.replace(/^#\/?/, '');
  return isRoute(name) ? name : DEFAULT_ROUTE;
}

/** The link to a screen. */
export function routeHref(route: Route): string {
  return `#/${route}`;
}

function subscribe(onChange: () => void): () => void {
  window.addEventListener('hashchange', onChange);
  return () => {
    window.removeEventListener('hashchange', onChange);
  };
}

/** The current screen, updated when the hash changes. */
export function useRoute(): Route {
  return useSyncExternalStore(
    subscribe,
    () => parseRoute(window.location.hash),
    () => DEFAULT_ROUTE,
  );
}
