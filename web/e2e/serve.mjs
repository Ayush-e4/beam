// Serves the built web app (web/dist) on 127.0.0.1 for the end-to-end tests, with the right
// types for the engine's WebAssembly and module workers. A local address is a secure context,
// so WebTransport works without a certificate.
import { readFile } from 'node:fs/promises';
import { createServer } from 'node:http';
import path from 'node:path';

const TYPES = {
    '.html': 'text/html',
    '.js': 'text/javascript',
    '.css': 'text/css',
    '.wasm': 'application/wasm',
    '.woff2': 'font/woff2',
    '.woff': 'font/woff',
    '.svg': 'image/svg+xml',
    '.map': 'application/json',
};

export async function serve(dist) {
    const server = createServer(async (request, response) => {
        const name = decodeURIComponent(new URL(request.url ?? '/', 'http://x').pathname);
        const file = path.join(dist, name === '/' ? 'index.html' : path.normalize(name));
        if (!file.startsWith(dist)) {
            response.writeHead(403).end();
            return;
        }
        try {
            const body = await readFile(file);
            const type = TYPES[path.extname(file)] ?? 'application/octet-stream';
            response.writeHead(200, { 'content-type': type }).end(body);
        } catch {
            response.writeHead(404).end();
        }
    });
    await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
    const { port } = server.address();
    return { url: `http://127.0.0.1:${port}/`, close: () => server.close() };
}
