import { fileURLToPath } from 'node:url';

import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

const entry = (file: string) => fileURLToPath(new URL(file, import.meta.url));

export default defineConfig({
  plugins: [react()],
  define: {
    // Each build gets its own service worker caches; the worker deletes older ones.
    __BEAM_BUILD__: JSON.stringify(Date.now().toString(36)),
  },
  build: {
    target: 'es2023',
    sourcemap: true,
    rolldownOptions: {
      // The service worker is built beside the page, at a fixed URL (/sw.js) so it covers
      // the whole site and keeps the same registration across builds.
      input: { main: entry('./index.html'), sw: entry('./src/pwa/sw.ts') },
      output: {
        entryFileNames: (chunk) => (chunk.name === 'sw' ? 'sw.js' : 'assets/[name]-[hash].js'),
      },
    },
  },
  // The engine worker imports the WebAssembly engine as an ES module.
  worker: { format: 'es' },
  test: {
    environment: 'jsdom',
    globals: true,
    setupFiles: ['./src/test/setup.ts'],
    css: true,
  },
});
