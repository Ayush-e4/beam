import type { Route } from '../app/route';

/** A feature that runs over the beam, as listed in the navigation. */
export interface Feature {
  label: string;
  /** The screen, for features that exist; features without one are coming later. */
  route?: Route;
}

/** In product order (docs/product.md): what v1 has, then what comes next. */
export const FEATURES: readonly Feature[] = [
  { label: 'Clipboard', route: 'clipboard' },
  { label: 'Files', route: 'files' },
  { label: 'Folder sync' },
  { label: 'Photo backup' },
  { label: 'Notifications' },
];
