/**
 * The service worker, built to `/sw.js`. It keeps the page and its hashed build files (the
 * scripts, styles, fonts and the engine's WebAssembly) so Beam opens fast and, once visited,
 * still opens offline. The page is fetched from the network first, so a new build shows up on
 * the next load; build files have the hash of their contents in their names, so a cached copy
 * is always right.
 */
import { assetsIn, cacheNames, routeFor, staleCaches } from './routing';

interface ExtendableEvent extends Event {
  waitUntil(work: Promise<unknown>): void;
}

interface FetchEvent extends ExtendableEvent {
  readonly request: Request;
  respondWith(response: Promise<Response>): void;
}

/** The parts of the service worker's global scope used here. */
interface ServiceWorkerScope {
  readonly registration: { readonly scope: string };
  addEventListener(type: 'install' | 'activate', listener: (event: ExtendableEvent) => void): void;
  addEventListener(type: 'fetch', listener: (event: FetchEvent) => void): void;
}

const worker = self as unknown as ServiceWorkerScope;
const scope = worker.registration.scope;
const names = cacheNames(__BEAM_BUILD__);

/** Caches the page and the build files it links to. */
async function install(): Promise<void> {
  const shell = await fetch(scope, { cache: 'no-cache' });
  if (!shell.ok) {
    throw new Error(`The page could not be cached: HTTP ${String(shell.status)}`);
  }
  const html = await shell.clone().text();
  await (await caches.open(names.shell)).put(scope, shell);
  await (await caches.open(names.assets)).addAll(assetsIn(html, scope));
}

/** Deletes what earlier builds cached. */
async function activate(): Promise<void> {
  const stale = staleCaches(await caches.keys(), names);
  await Promise.all(stale.map((name) => caches.delete(name)));
}

/** The page from the network, keeping a copy; the kept copy when the network fails. */
async function shell(request: Request): Promise<Response> {
  const cache = await caches.open(names.shell);
  try {
    const response = await fetch(request);
    if (response.ok) {
      await cache.put(scope, response.clone());
    }
    return response;
  } catch (error) {
    const kept = await cache.match(scope);
    if (kept) {
      return kept;
    }
    throw error;
  }
}

/** A build file from the cache, or from the network the first time. */
async function asset(request: Request): Promise<Response> {
  const cache = await caches.open(names.assets);
  const kept = await cache.match(request);
  if (kept) {
    return kept;
  }
  const response = await fetch(request);
  if (response.status === 200) {
    await cache.put(request, response.clone());
  }
  return response;
}

worker.addEventListener('install', (event) => {
  event.waitUntil(install());
});

worker.addEventListener('activate', (event) => {
  event.waitUntil(activate());
});

worker.addEventListener('fetch', (event) => {
  const { request } = event;
  const seen = {
    method: request.method,
    url: request.url,
    mode: request.mode,
    ranged: request.headers.has('range'),
  };
  switch (routeFor(seen, scope)) {
    case 'shell':
      event.respondWith(shell(request));
      return;
    case 'asset':
      event.respondWith(asset(request));
      return;
    case 'pass':
      return;
  }
});
