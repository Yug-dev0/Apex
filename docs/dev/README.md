# Developer documentation

Everything a maintainer needs to build, configure and ship the Telegram-first Apex: the desktop app, the Android app, the pairing relay and the public site.

| Guide | What it covers |
|---|---|
| [Architecture overview](architecture.md) | Processes, packages, data flow and where the binding contracts live. |
| [Telegram API credentials](telegram-credentials.md) | Registering Apex’s `api_id`/`api_hash` and storing them as CI secrets. |
| [Pairing relay](relay.md) | Deploying `apps/relay` to Cloudflare and setting `APEX_RELAY_URL`. |
| [Public site](site.md) | Building and deploying `apps/site` to Cloudflare Pages and setting `APEX_PUBLIC_SITE_URL`. |
| [Android](android.md) | Building and testing `apps/android` (JDK 17, Python 3.13, emulator e2e with the remote fake cloud), signing fingerprint, local release. |
| [Multi-device development](multi-device.md) | Running two local Apex instances against the fake Telegram cloud. |
| [Launch checklist](launch-checklist.md) | Owner actions before the first public release: credentials, relay, signing key, legal review. |
| [Android release](android-release.md) | Local signed APK builds, the Android update-manifest entry, the dry run and the in-app updater. |
| [CLI](cli.md) | The `apex` command: profiles, daemon, desktop discovery, packaging and tests. |
| [Releasing](releasing.md) | Versions and tags, the changelog, the local release tool, signing, SBOMs, Windows/macOS builds, publishing. |
| [Smart search](smart-search.md) | The pinned embedding model and llama.cpp build, how `llama-server` is built, packaged and found, the model mirror (`apex-release models`) and how to bump either pin. |

Related:

- [Desktop release and signing](../desktop/releasing.md) (Spanish).
- [User guides](../user/README.md) and [legal documents](../legal/README.md).
- [Repository README](../../README.md) for setup commands.

## Build-time configuration at a glance

| Variable | Kind | Used by | Where to set it |
|---|---|---|---|
| `APEX_TELEGRAM_API_ID` | secret | API and worker (Telethon) | [release environment](releasing.md#release-environment); local env for dev |
| `APEX_TELEGRAM_API_HASH` | secret | API and worker (Telethon) | release environment; local env for dev |
| `APEX_RELAY_URL` | public | Pairing (host and guest) | release environment; local env for dev |
| `APEX_PUBLIC_SITE_URL` | public | Pairing dialog web link (`/join#…`) | release environment; local env for dev |
| `APEX_UPDATE_PUBLIC_KEY` | public | Desktop and Android updaters (Ed25519 manifest signatures) | release environment |
| `APEX_UPDATE_SIGNING_KEY_FILE` | secret (path) | `apex-release` and `release.sh` (sign update manifests) | release environment |
| `APEX_RELEASE_SIGNING_KEY` | secret (path) | `apex-release` (signs `SHA256SUMS`) | release environment |
| `APEX_SKIP_LLAMA_SERVER` | dev only | Desktop and CLI packaging (`1` = package without `llama-server`) | local env for dev; `apex-release build --release` refuses it ([smart search](smart-search.md#packaging-without-llama-server-development)) |

Desktop builds write these into `resources/build-config.json` at package time and pass them to the sidecars as environment variables; absent values are omitted. Without Telegram credentials, sign-in reports `telegram_not_available`; without a relay URL, pairing uses the Telegram Sync-channel fallback; without a site URL, the pairing dialog shows no web link.
