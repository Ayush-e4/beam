/**
 * The service worker's decisions, kept apart from the worker so they can be tested: which
 * requests it answers and how, which caches it keeps, and what it caches up front.
 */

/**
 * How the service worker answers a request:
 * - `shell`: the page itself; from the network, or the cached copy when offline;
 * - `asset`: a hashed build file under `assets/`, which never changes; from the cache first;
 * - `pass`: not answered at all, so the browser fetches it as if there were no worker.
 */
export type Route = 'shell' | 'asset' | 'pass';

/** What the routing looks at in a request. */
export interface SeenRequest {
  method: string;
  url: string;
  mode: string;
  /** Whether it asks for part of the body, which the cache can't answer. */
  ranged: boolean;
}

/** Where the cached copies live, per build so a new build starts clean. */
export interface CacheNames {
  shell: string;
  assets: string;
}

const PREFIX = 'beam-';

export function cacheNames(build: string): CacheNames {
  return { shell: `${PREFIX}shell-${build}`, assets: `${PREFIX}assets-${build}` };
}

/** The caches an earlier build left behind, to delete once this one takes over. */
export function staleCaches(existing: readonly string[], current: CacheNames): string[] {
  const keep = new Set([current.shell, current.assets]);
  return existing.filter((name) => name.startsWith(PREFIX) && !keep.has(name));
}

/**
 * How to answer `request` on a site served at `scope`. Only same-origin GETs inside the scope
 * are answered; everything else (posts, other sites, the signaling WebSocket, WebTransport)
 * passes through untouched.
 */
export function routeFor(request: SeenRequest, scope: string): Route {
  if (request.method !== 'GET' || request.ranged) {
    return 'pass';
  }
  const url = new URL(request.url);
  const base = new URL(scope);
  const web = url.protocol === 'https:' || url.protocol === 'http:';
  if (!web || url.origin !== base.origin || !url.pathname.startsWith(base.pathname)) {
    return 'pass';
  }
  const path = url.pathname.slice(base.pathname.length);
  if (path.startsWith('assets/')) {
    return 'asset';
  }
  if (request.mode === 'navigate' && (path === '' || path === 'index.html')) {
    return 'shell';
  }
  return 'pass';
}

/** The hashed build files the page links to, to cache with it so it opens offline. */
export function assetsIn(html: string, scope: string): string[] {
  const found = new Set<string>();
  for (const [, link = ''] of html.matchAll(/\b(?:src|href)="([^"]+)"/g)) {
    const url = new URL(link, scope).href;
    if (routeFor({ method: 'GET', url, mode: 'no-cors', ranged: false }, scope) === 'asset') {
      found.add(url);
    }
  }
  return [...found];
}
