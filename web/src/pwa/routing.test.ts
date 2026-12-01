import { assetsIn, cacheNames, routeFor, staleCaches, type SeenRequest } from './routing';

const SCOPE = 'https://beam.example/';

function get(url: string, extra: Partial<SeenRequest> = {}): SeenRequest {
  return { method: 'GET', url, mode: 'no-cors', ranged: false, ...extra };
}

describe('routeFor', () => {
  it('answers navigations to the page from the network first', () => {
    expect(routeFor(get(SCOPE, { mode: 'navigate' }), SCOPE)).toBe('shell');
    expect(routeFor(get(`${SCOPE}?pair=1`, { mode: 'navigate' }), SCOPE)).toBe('shell');
    expect(routeFor(get(`${SCOPE}index.html`, { mode: 'navigate' }), SCOPE)).toBe('shell');
  });

  it('answers hashed build files, the engine’s WebAssembly too, from the cache first', () => {
    expect(routeFor(get(`${SCOPE}assets/index-3f9a.js`), SCOPE)).toBe('asset');
    expect(routeFor(get(`${SCOPE}assets/beam_web_bg-81c2.wasm`), SCOPE)).toBe('asset');
  });

  it('never answers anything but GET', () => {
    for (const method of ['POST', 'PUT', 'DELETE', 'HEAD']) {
      expect(routeFor(get(`${SCOPE}assets/a.js`, { method }), SCOPE)).toBe('pass');
    }
    expect(routeFor(get(SCOPE, { method: 'POST', mode: 'navigate' }), SCOPE)).toBe('pass');
  });

  it('never answers other sites, the signaling socket or WebTransport', () => {
    expect(routeFor(get('https://cdn.example/assets/a.js'), SCOPE)).toBe('pass');
    expect(routeFor(get('wss://beam-signal.frisbee.workers.dev/room'), SCOPE)).toBe('pass');
    expect(routeFor(get('https://beam.example:4433/session'), SCOPE)).toBe('pass');
    expect(routeFor(get('http://beam.example/assets/a.js'), SCOPE)).toBe('pass');
  });

  it('passes ranged requests, which the cache can’t answer', () => {
    expect(routeFor(get(`${SCOPE}assets/a.wasm`, { ranged: true }), SCOPE)).toBe('pass');
  });

  it('passes other files and pages on the site', () => {
    expect(routeFor(get(`${SCOPE}manifest.webmanifest`), SCOPE)).toBe('pass');
    expect(routeFor(get(`${SCOPE}icons/icon-192.png`), SCOPE)).toBe('pass');
    expect(routeFor(get(`${SCOPE}sw.js`), SCOPE)).toBe('pass');
    expect(routeFor(get(`${SCOPE}sw.js`, { mode: 'navigate' }), SCOPE)).toBe('pass');
    expect(routeFor(get(SCOPE), SCOPE)).toBe('pass'); // the page, but not a navigation
  });

  it('stays inside the scope when the site is served under a path', () => {
    const scope = 'https://example.com/beam/';
    expect(routeFor(get(`${scope}assets/a.js`), scope)).toBe('asset');
    expect(routeFor(get(scope, { mode: 'navigate' }), scope)).toBe('shell');
    expect(routeFor(get('https://example.com/assets/a.js'), scope)).toBe('pass');
    expect(routeFor(get('https://example.com/', { mode: 'navigate' }), scope)).toBe('pass');
  });
});

describe('caches', () => {
  it('names caches per build', () => {
    expect(cacheNames('k3x')).toEqual({ shell: 'beam-shell-k3x', assets: 'beam-assets-k3x' });
  });

  it('finds what earlier builds left, and nothing else', () => {
    const existing = ['beam-shell-old', 'beam-assets-old', 'beam-shell-new', 'other-site'];
    expect(staleCaches([...existing, 'beam-assets-new'], cacheNames('new'))).toEqual([
      'beam-shell-old',
      'beam-assets-old',
    ]);
  });
});

describe('assetsIn', () => {
  it('lists the hashed build files the page links to', () => {
    const html = `
      <link rel="manifest" href="/manifest.webmanifest" />
      <link rel="icon" href="/icons/icon-192.png" />
      <script type="module" crossorigin src="/assets/index-3f9a.js"></script>
      <link rel="modulepreload" href="/assets/react-91bc.js">
      <link rel="stylesheet" href="/assets/index-77d0.css">
      <script src="/assets/index-3f9a.js"></script>
      <script src="https://cdn.example/assets/x.js"></script>`;

    expect(assetsIn(html, SCOPE)).toEqual([
      `${SCOPE}assets/index-3f9a.js`,
      `${SCOPE}assets/react-91bc.js`,
      `${SCOPE}assets/index-77d0.css`,
    ]);
  });
});
