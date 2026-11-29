#!/usr/bin/env bash
# Builds the WebAssembly engine (core/beam-web) for the web app into web/src/engine/pkg, where
# the engine worker imports it. Run it before `npm run dev`, `typecheck` or `build` in web/,
# and again after changing the engine.
#
# Needs the wasm32-unknown-unknown target (rust-toolchain.toml), wasm-bindgen-cli at the same
# version as the wasm-bindgen crate in core/Cargo.lock, and a clang that targets wasm
# (CC_wasm32_unknown_unknown / AR_wasm32_unknown_unknown; Apple's clang doesn't, the Android
# NDK's does). See docs/testing.md.
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
target=${CARGO_TARGET_DIR:-$root/core/target}
out="$root/web/src/engine/pkg"
cd "$root/core"

# wasm-bindgen refuses a module built by a different version of its crate.
wanted=$(grep -A1 '^name = "wasm-bindgen"$' Cargo.lock | sed -n 's/^version = "\(.*\)"$/\1/p')
have=$(wasm-bindgen --version | awk '{print $2}')
if [ "$wanted" != "$have" ]; then
  echo "wasm-bindgen-cli is $have but core/Cargo.lock has $wanted:" >&2
  echo "  cargo install --locked wasm-bindgen-cli --version $wanted" >&2
  exit 1
fi

cargo build --locked -p beam-web --target wasm32-unknown-unknown --release
rm -rf "$out"
wasm-bindgen --target web --out-dir "$out" "$target/wasm32-unknown-unknown/release/beam_web.wasm"
echo "Built the engine into ${out#"$root"/}"
