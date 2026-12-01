/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** The signaling service, such as `wss://signal.example.com`. */
  readonly VITE_SIGNAL_URL?: string;
}

/** Names this build's caches in the service worker; set in vite.config.ts. */
declare const __BEAM_BUILD__: string;
