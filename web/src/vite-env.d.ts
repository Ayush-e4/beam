/// <reference types="vite/client" />

interface ImportMetaEnv {
  /** The signaling service, such as `wss://signal.example.com`. */
  readonly VITE_SIGNAL_URL?: string;
}
