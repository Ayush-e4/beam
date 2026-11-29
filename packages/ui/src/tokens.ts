/**
 * Beamline design tokens, shared by the web app and the marketing site. Components read them
 * through CSS custom properties (see `cssVariables`), so themes switch without re-rendering.
 *
 * The palette is monochrome with one accent, the laser. Laser fills carry ink text; laser text
 * on paper uses `laserText`, which keeps WCAG AA contrast. See docs/design.md.
 */

export type ThemeName = 'light' | 'dark';

export type ColorName =
  /** Page background behind every panel. */
  | 'ground'
  /** Cards, dialogs and the app bar. */
  | 'paper'
  /** Recessed areas inside a card: wells, tracks, the empty part of a gauge. */
  | 'sunken'
  /** Dividers and card outlines. */
  | 'hairline'
  /** Outlines of ghost buttons, which their label already identifies. */
  | 'border'
  /** Outlines that identify a control on their own: text fields, an off switch (3:1). */
  | 'control'
  /** Dashed outlines for things that are not there yet: a phone being searched for. */
  | 'borderStrong'
  /** Headlines, body text and primary buttons. */
  | 'ink'
  /** Text and icons on an ink fill. */
  | 'onInk'
  /** Secondary text. */
  | 'text2'
  /** Hints and captions. */
  | 'muted'
  /** Uppercase mono labels. */
  | 'label'
  /** The beam itself and laser-filled buttons. */
  | 'laser'
  /** Text and icons on a laser fill. */
  | 'onLaser'
  /** Laser-coloured text on paper or on `laserTint`. */
  | 'laserText'
  /** Tinted backgrounds behind laser text: badges, the selected nav item. */
  | 'laserTint'
  /** The bright head of a pulse travelling along the beam. */
  | 'bead'
  /** Errors and destructive actions. */
  | 'danger'
  /** Tinted backgrounds behind danger text. */
  | 'dangerTint'
  /** Keyboard focus rings. */
  | 'focus';

export type ColorTokens = Readonly<Record<ColorName, string>>;

export const colors: Readonly<Record<ThemeName, ColorTokens>> = {
  light: {
    ground: '#f4f5f7',
    paper: '#ffffff',
    sunken: '#f7f8fa',
    hairline: '#e4e6ea',
    border: '#d5d8de',
    control: '#868c98',
    borderStrong: '#aeb3bd',
    ink: '#0c0d10',
    onInk: '#ffffff',
    text2: '#3c4150',
    muted: '#5c6270',
    label: '#636a78',
    laser: '#ff4a1c',
    onLaser: '#0c0d10',
    laserText: '#c2360b',
    laserTint: '#fff1eb',
    bead: '#e02f00',
    danger: '#b42318',
    dangerTint: '#fef3f2',
    focus: '#0c0d10',
  },
  dark: {
    ground: '#0b0c0f',
    paper: '#14161a',
    sunken: '#101215',
    hairline: '#23262d',
    border: '#2e323a',
    control: '#6e7480',
    borderStrong: '#4a505b',
    ink: '#f2f3f5',
    onInk: '#0c0d10',
    text2: '#c5c9d1',
    muted: '#9aa0ab',
    label: '#8d93a0',
    laser: '#ff5a2e',
    onLaser: '#0c0d10',
    laserText: '#ff7a52',
    laserTint: '#2a1610',
    bead: '#ff8a66',
    danger: '#f97066',
    dangerTint: '#2b1312',
    focus: '#f2f3f5',
  },
};

export const fonts = {
  /** Interface text. */
  ui: "'Instrument Sans', system-ui, -apple-system, 'Segoe UI', sans-serif",
  /** Readouts (speeds, codes, sizes) and uppercase labels. */
  mono: "'Martian Mono', ui-monospace, 'SF Mono', Menlo, monospace",
} as const;

export const radii = {
  sm: '10px',
  md: '12px',
  lg: '18px',
  xl: '28px',
  full: '9999px',
} as const;

/** Durations in milliseconds. Every animation stops when the user asks for reduced motion. */
export const durations = {
  /** Hover and press feedback. */
  fast: 120,
  /** Panels and dialogs entering or leaving. */
  normal: 240,
  /** State changes of the beam: locking on, going dark. */
  slow: 400,
  /** One pulse travelling the length of the beam. */
  pulse: 1600,
} as const;

export const easings = {
  /** Things entering or settling. */
  out: 'cubic-bezier(0.2, 0, 0, 1)',
  /** Things moving from one place to another. */
  inOut: 'cubic-bezier(0.4, 0, 0.2, 1)',
} as const;

/** The smallest size of anything that can be clicked or tapped, in pixels. */
export const minHitTarget = 44;
