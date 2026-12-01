#!/usr/bin/env bash
# The real files test between a phone and the web app in Chromium on this Mac, over the Wi-Fi
# they share: installs android/core's instrumented tests on the phone, builds the web app with
# the engine for the signaling service run here under Wrangler (the phone reaches it through
# `adb reverse`), and runs web/e2e/phone-files.e2e.mjs, which drives both sides.
#
# Needs what tools/phone-browser-test.sh needs: one phone on adb with its screen on and
# unlocked, on the same Wi-Fi as the Mac; the browser engine's toolchain; `npm ci` at the repo
# root; and JAVA_HOME/ANDROID_HOME for Gradle. PORT picks the signaling port (default 8787).
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
adb=${ADB:-${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb}
port=${PORT:-8787}
out=$(mktemp -d)
. "$root/tools/lib/signal-dev.sh"
trap '"$adb" reverse --remove "tcp:$port" >/dev/null 2>&1; stop_signal_dev; rm -rf "$out"' EXIT

(cd "$root/android" && ./gradlew -q :core:installDebugAndroidTest -Pbeam.rustAbis=arm64-v8a)
"$root/tools/build-web-engine.sh"

start_signal_dev "$root" "$port"
"$adb" reverse "tcp:$port" "tcp:$port" >/dev/null
(cd "$root/web" && VITE_SIGNAL_URL="$signal_dev_url" npx vite build --outDir "$out" --emptyOutDir --logLevel warn)

node "$root/web/e2e/phone-files.e2e.mjs" "$out" "$adb" "$signal_dev_url"
