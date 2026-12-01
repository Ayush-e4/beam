#!/usr/bin/env bash
# End-to-end test of the web app itself: builds the engine into it (tools/build-web-engine.sh)
# and the phone app's engine as a native peer, runs the signaling service under Wrangler, builds
# the app against it, and pairs the two in headless Chromium (web/e2e/pairing.e2e.mjs), then
# moves files both ways through the app's Files screen (web/e2e/files.e2e.mjs).
#
# Needs what tools/web-engine-test.sh needs: the wasm32 target, a matching wasm-bindgen-cli, a
# clang that targets wasm, `npm ci` at the repo root and Chromium (see docs/testing.md).
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
target=${CARGO_TARGET_DIR:-$root/core/target}

(cd "$root/core" && cargo build --locked -p beam-ffi --example browser_pairing_peer \
  --example browser_files_peer)
"$root/tools/build-web-engine.sh"

. "$root/tools/lib/signal-dev.sh"
trap stop_signal_dev EXIT
start_signal_dev "$root" "${PORT:-8787}"

out=$(mktemp -d)
(cd "$root/web" && VITE_SIGNAL_URL="$signal_dev_url" npx vite build --outDir "$out" --emptyOutDir --logLevel warn)
node "$root/web/e2e/pairing.e2e.mjs" "$out" "$target/debug/examples/browser_pairing_peer" "$signal_dev_url"
node "$root/web/e2e/files.e2e.mjs" "$out" "$target/debug/examples/browser_files_peer" "$signal_dev_url"
rm -rf "$out"
