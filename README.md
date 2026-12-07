<p align="center">
  <img src="docs/assets/readme-banner.png" alt="Apex — Everything in its place. Encrypted, in your own Telegram." width="100%" />
</p>

<h1 align="center">Apex</h1>

<p align="center">
  <strong>Private, end-to-end encrypted personal cloud — backed by your own Telegram or local storage.</strong>
</p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-AGPL--3.0--only-blue.svg" alt="License: AGPL-3.0-only" /></a>
  <a href="docs/dev/releasing.md#versions-and-tags"><img src="https://img.shields.io/badge/versioning-SemVer%202.0.0-informational.svg" alt="SemVer 2.0.0" /></a>
  <a href="CHANGELOG.md"><img src="https://img.shields.io/badge/changelog-Keep%20a%20Changelog-orange.svg" alt="Keep a Changelog" /></a>
  <img src="https://img.shields.io/badge/backend-Python%203.12%2B%20%7C%20FastAPI-3776AB.svg" alt="Python 3.12+ FastAPI" />
  <img src="https://img.shields.io/badge/clients-Desktop%20%7C%20Web%20%7C%20Android%20%7C%20CLI-111827.svg" alt="Desktop Web Android CLI" />
</p>

<p align="center">
  <a href="https://apexcloud.app"><strong>Website</strong></a> ·
  <a href="docs/user/en/README.md">User Guides</a> ·
  <a href="docs/user/en/privacy-and-security.md">Privacy &amp; Security</a> ·
  <a href="docs/dev/architecture.md">Architecture</a> ·
  <a href="#quick-start">Quick Start</a> ·
  <a href="docs/user/en/verify-downloads.md">Verify Downloads</a>
</p>

---

**Apex** encrypts your photos, videos, and files on your own computer or Android phone **before** they ever leave your device, organizes them in a clean Drive and Photos experience across all your devices, and pairs new devices with a single verification code. Choose **local-only storage** on disk or **Telegram storage** using three private channels in your own Telegram account.

> **Transparency & important caveats:** Telegram sees only content-free transport metadata (that you use Apex, encrypted payload sizes, timestamps, and sessions). Telegram does not contractually guarantee unlimited storage, and losing every paired device **and** your offline recovery kit permanently locks access to your cloud. Apex uses the Telegram API and is not affiliated with Telegram.

---

## Multi-Platform Suite

<p align="center">
  <img src="docs/assets/platform-showcase.png" alt="Apex unified vault across Desktop, Web, Android, and CLI" width="100%" />
</p>

| Surface | Highlights | Docs |
| --- | --- | --- |
| **Desktop** (`Electron`) | Native Windows, macOS, and Linux app bundling the React UI and loopback Python sidecars—no Docker, Python, or Node required for end users. Includes system tray status, deep links (`apex://`), PDF recovery kit export, and Ed25519-verified updates. | [Install & First Run](docs/desktop/install-first-run.md) · [Settings & Recovery](docs/desktop/settings-recovery.md) |
| **Web UI** (`React 19 + Vite`) | Responsive virtualized Photos timeline, Drive folder tree, drag-and-drop uploads, jobs monitor, device management, and smart-search controls. | [Brand & Design System](orchestration/design-system/brand.md) |
| **Android** (`Kotlin + Compose`) | Native Material 3 app (Android 10+) embedding the exact same `apex` Python core via Chaquopy, WorkManager camera-roll backup, offline folder/file pins, direct share sheet, and signed APKs (`arm64` + universal). | [Android User Guide](docs/user/en/android.md) · [Android Dev Guide](docs/dev/android.md) |
| **CLI** (`apex`) | Fast loopback HTTP client for terminal workflows, background daemon supervision (`systemd` / `launchd`), and structured JSON output for automation and scripts. | [CLI User Guide](docs/user/en/cli.md) · [CLI Dev Guide](docs/dev/cli.md) |

---

## Zero-Knowledge Storage & Privacy

<p align="center">
  <img src="docs/assets/privacy-comparison.png" alt="What you see on your devices vs. what Telegram sees" width="100%" />
</p>

- **Client-Side Encryption Always**: Streaming AEAD file encryption (`AES-256-GCM`) with unique per-file keys, `HKDF` key derivation, and `X25519` device envelopes ensures plaintext filenames, thumbnails, OCR text, and search vectors never leave your devices.
- **QR Pairing Without Trusting Any Server**: Devices exchange keys via `SPAKE2` with emoji short authentication strings (SAS) either directly over your encrypted `Apex · Sync` channel or via an optional stateless Cloudflare Durable Object relay carrying only ciphertext.
- **Offline Recovery Kit**: Every vault issues a printable 36-character recovery kit (exportable as a verified PDF on desktop) for restoring your cloud if all paired devices are lost.
- **On-Device AI (Optional)**: Extract text from scans/photos (`RapidOCR`), index PDF text layers (`pypdfium2`), and run local semantic search using a managed or custom GGUF embedding model via bundled `llama.cpp`—zero cloud AI or telemetry.

Read more: [Privacy & Security](docs/user/en/privacy-and-security.md) · [Privacy Policy](docs/legal/en/privacy.md) · [Terms of Use](docs/legal/en/terms.md) · [Third-Party Notices](docs/legal/en/third-party-notices.md).

---

## Architecture

<p align="center">
  <img src="docs/assets/architecture-overview.png" alt="Apex Modular Monolith and Zero-Knowledge Architecture" width="100%" />
</p>

Apex is a local-first modular monolith: a FastAPI API and background worker share one Python package ([`apps/api/src/apex`](apps/api/src/apex)) enforcing strict dependency direction (`interfaces -> application -> domain`, `adapters -> ports`), paired with a local SQLite replica per device. See [developer docs](docs/dev/README.md) and the [architecture overview](docs/dev/architecture.md).

### Repository layout

| Path | Purpose |
| --- | --- |
| `apps/api` | Shared Python package `apex` powering the FastAPI server, background worker, CLI, crypto, storage, and local AI pipelines. |
| `apps/web` | React 19 + Vite + TypeScript + Tailwind CSS web frontend. |
| `apps/desktop` | Electron host packaging the web UI, Python sidecars, tray integration, deep links, and signed updater logic. |
| `apps/android` | Kotlin + Jetpack Compose Android app embedding `apex` via Chaquopy ([docs](docs/dev/android.md)). |
| `apps/relay` | Optional Cloudflare Worker + SQLite Durable Object for ephemeral device pairing ([docs](docs/dev/relay.md)). |
| `apps/site` | Static marketing website, `/join` deep-link resolver, Android download portal, and `/.well-known/assetlinks.json` ([docs](docs/dev/site.md)). |
| `docs` | User guides, legal documents, desktop runbooks, and developer references. |
| `orchestration` | Architectural, security, product, and execution contracts. |

### Runtime processes

- `api`: FastAPI HTTP server on `127.0.0.1:8000` (ephemeral loopback port inside Desktop/Android).
- `worker`: Persistent SQLite job queue handling thumbnails, PDF text extraction, OCR, embeddings, sync, backup, and Telegram inbox imports (`WORKER_CONCURRENCY=1`).
- `web`: Vite/React app served at `127.0.0.1:5173` during development or bundled into Electron in production.
- `relay` *(hosted, optional)*: Stateless pairing relay carrying ciphertext-only handshake frames.
- `site` *(hosted)*: Pure static site (`apps/site`) with strict CSP and zero runtime dependencies.

---

## Quick Start

### Prerequisites

- **Python `>=3.12`** and **`uv >=0.11,<0.13`** (`uv self update`)
- **Node.js `>=22`** & npm
- **Docker Compose V2** *(optional — for containerized local mode)* and **`ffmpeg`** *(for video/media thumbnails)*

### 1. Initialize & Run with Docker Compose

```sh
cp .env.example .env    # Windows: copy .env.example .env
make setup              # install local deps, create data dirs, run Alembic migrations
make doctor             # validate config, SQLite schema, writable volumes, and tools
make seed               # optional: seed deterministic demo Drive & Photos assets
make up                 # start containers
```

Open the web app at `http://127.0.0.1:5173` (API base: `http://127.0.0.1:8000/api`).

### 2. Run Natively Without Docker

```sh
# Terminal 1 — API
uv run --project apps/api python -m apex.interfaces.http.main

# Terminal 2 — Background Worker
uv run --project apps/api python -m apex.interfaces.worker.main

# Terminal 3 — Web App
npm --prefix apps/web run dev

# Terminal 4 — Static Landing Website (http://127.0.0.1:8788/)
npm --prefix apps/site run preview
```

---

## Storage Backends & Configuration

| `STORAGE_BACKEND` | Behavior | Requirements |
| --- | --- | --- |
| `local` *(default)* | Stores everything locally in `DATA_DIR` on this machine. No sync or pairing. | None. |
| `telegram` | Encrypts and stores blobs and sync logs across three private Telegram channels (`Apex · Files`, `Apex · Sync`, `Apex · Inbox`). | `APEX_TELEGRAM_API_ID` & `APEX_TELEGRAM_API_HASH` ([how to get them](docs/dev/telegram-credentials.md)). Sign in via QR code in the UI. |
| `fake` | Local filesystem simulation of Telegram storage for multi-device testing. Rejected when `ENVIRONMENT=production`. | Optional `APEX_FAKE_TELEGRAM_DIR` (see [multi-device guide](docs/dev/multi-device.md)). |

Key environment variables (`.env.example` ships safe local defaults; never commit credentials or anything in `data/`):

- `STORAGE_BACKEND=local`, `WORKER_CONCURRENCY=1`, `OCR_PROVIDER=disabled`, `EMBEDDINGS_PROVIDER=disabled`
- `APEX_TELEGRAM_API_ID` / `APEX_TELEGRAM_API_HASH` — required for `STORAGE_BACKEND=telegram` (see [Telegram setup](docs/telegram-setup.md))
- `APEX_RELAY_URL` — optional pairing relay (`wss://…`); falls back to Telegram Sync if unset
- `APEX_PUBLIC_SITE_URL` — optional public origin for `/join#…` pairing links
- `APEX_DEVICE_WRAPPING_KEY` — optional headless key protecting local vault keys (otherwise auto-generated at `data/secure/wrapping.key` with `0600` permissions)

---

## Commands, Testing & Releases

```sh
make setup                    # install deps, initialize data/, run Alembic migrations
make doctor                   # check config, migrations, disk, ffmpeg, and environment
make test                     # run backend pytest, web Vitest, and desktop tests
make smoke                    # run backend release smoke journey
make desktop-make             # build native Electron installer/archive for current OS
make desktop-release-artifacts # full desktop build + smoke + SBOM + SHA256SUMS
```

Individual package checks:

```sh
cd apps/api && uv run pytest   # backend unit, CLI, security, media & integration tests
npm --prefix apps/web test     # frontend Vitest suite
npm --prefix apps/site test    # build + relative doc links, CSP, SEO & privacy tests
npm --prefix apps/relay test   # Cloudflare Workers Durable Object tests
```

For full CI verification, run `scripts/local-ci.sh --full` ([local integration](orchestration/execution/local-integration.md)). For packaging desktop releases, Android APKs (`./gradlew :app:assembleDebug` / `apps/android/scripts/release.sh`), standalone CLI binaries (`build_cli.py`), and signed manifests, see [releasing](docs/dev/releasing.md) and [desktop releasing](docs/desktop/releasing.md).

---

## Known Limitations & Version Baseline

- **AI defaults**: OCR and embeddings default to `disabled` in `.env.example`; desktop auto-enables OCR when >= 4 cores and >= 8 GB RAM are available, while semantic search uses an opt-in GGUF model download.
- **Transfer concurrency & rate limits**: Worker concurrency defaults to `1` (`max 4` upload/download streams); Telegram `FLOOD_WAIT` backoff is handled automatically, and automated tests use `fake` storage rather than live Telegram.
- **Not included yet**: Public share links, OS files-on-demand virtual mounts, shared multi-owner family vaults ([product contract](orchestration/product/telegram-first-experience.md)), cloud AI, PostgreSQL, or external vector databases.
- **Stack baseline**: Python `3.12+` & `uv >=0.11,<0.13` · FastAPI · SQLAlchemy 2 · Alembic · Telethon `1.x` · `cryptography` · React `19` · Vite `6` · TypeScript `5` · Tailwind CSS `4` · Electron `43.4.1` · Kotlin / Jetpack Compose · Cloudflare Workers & Pages.

---

## Contributing & Security

- Changes per version: [CHANGELOG](CHANGELOG.md)
- Contributing guidelines & code of conduct: [CONTRIBUTING](CONTRIBUTING.md) · [Code of Conduct](CODE_OF_CONDUCT.md)
- Vulnerability reporting: please report security issues privately per [SECURITY.md](SECURITY.md)
- License: [GNU Affero General Public License v3.0](LICENSE) (`AGPL-3.0-only`)
