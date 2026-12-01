/** Registers the service worker (src/pwa/sw.ts, built to `sw.js`) in production builds. */

export interface RegisterOptions {
  /** Only production builds have a service worker; the dev server serves sources. */
  production: boolean;
  navigator: Partial<Pick<Navigator, 'serviceWorker'>>;
  /** Where the built worker is served. */
  url: string;
}

const DEFAULTS: RegisterOptions = {
  production: import.meta.env.PROD,
  navigator,
  url: `${import.meta.env.BASE_URL}sw.js`,
};

/**
 * Registers the service worker where the browser supports one. Beam works the same without
 * it, so a failure is only logged. Returns whether registration was started.
 */
export function registerServiceWorker(options: RegisterOptions = DEFAULTS): boolean {
  const { serviceWorker } = options.navigator;
  if (!options.production || !serviceWorker) {
    return false;
  }
  serviceWorker.register(options.url).catch((error: unknown) => {
    console.warn('The service worker could not be registered', error);
  });
  return true;
}
