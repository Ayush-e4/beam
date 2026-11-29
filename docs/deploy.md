# Deploying

## Signaling service

The signaling Worker (`signal/`) runs on Cloudflare at
`wss://beam-signal.frisbee.workers.dev`, on the free Workers plan. Phones and browsers meet
there to pair and to find each other again; it only passes sealed messages it can't read
(`docs/security.md`).

- **Who uses it:** release builds of the Android app (`deployedSignalUrl` in
  `android/core/build.gradle.kts`) and production builds of the web app (`web/src/main.tsx`).
  Debug builds and `npm run dev` use a local Worker (`wrangler dev` in `signal/`) unless told
  otherwise: `-Pbeam.signalUrl=wss://…` for Android, `VITE_SIGNAL_URL` for the web app.
- **Logs:** Cloudflare keeps the Worker's own error lines for a few days. Per-request logs are
  off (`invocation_logs: false` in `signal/wrangler.jsonc`), so it doesn't record which rooms
  devices join.
- **Limits:** the free plan allows 100,000 Durable Object requests a day. Each pairing or
  meeting uses a few; rooms use WebSocket hibernation, so idle ones cost nothing.

### Deploy by hand

From `signal/`, logged in to the Cloudflare account (`npx wrangler login`):

```sh
npx wrangler deploy
```

### Deploy from GitHub

The **Deploy signaling** workflow (Actions tab → Run workflow) lints, typechecks and tests
the Worker, then deploys it. It needs two repository secrets:

- `CLOUDFLARE_API_TOKEN`: a Cloudflare API token from the "Edit Cloudflare Workers" template.
- `CLOUDFLARE_ACCOUNT_ID`: the account ID shown by `npx wrangler whoami`.

### Check it

The live room tests run against any address:

```sh
BEAM_SIGNAL_URL=wss://beam-signal.frisbee.workers.dev cargo test -p beam-core --test signal_room_live -- --ignored
```

The real phone test runs through it too:
`node core/beam-web/e2e/phone-clipboard.e2e.mjs <beam-web-pkg> <adb> wss://beam-signal.frisbee.workers.dev`
(with `android/core`'s instrumented tests installed on the phone).

### Moving it

If the address changes (a custom domain once the product name is settled), update both
places above. Apps built for the old address stop finding each other until they are
updated, so keep the old Worker running until they are.
