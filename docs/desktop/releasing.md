# Desktop release

> **Current process:** releases are built and published locally with `scripts/release/apex-release`
> ([docs/dev/releasing.md](../dev/releasing.md)). GitHub Actions has no billing: the workflows referenced below
> were switched to manual mode (`workflow_dispatch`) and left unused; `desktop-version-bump.yml` and `bump-version.mjs`
> were removed (versions are bumped with `apex-release version bump`). The target matrix, macOS/Windows code
> signing, build configuration, and updater manifest signing described below still apply and are reused by the local
> process.

## Branch and version workflow

Apex uses GitHub Flow: `main` is the only permanent branch; every change starts in a short-lived `feature/<topic>` or `fix/<topic>` branch, goes through a pull request, and merges only when required checks are green. There are no `beta`/`stable` branches or prerelease channels. Releases use stable SemVer `MAJOR.MINOR.PATCH` and immutable `vMAJOR.MINOR.PATCH` tags:

- `patch`: compatible fix or hardening without incompatible functional changes.
- `minor`: new compatible functionality.
- `major`: incompatible contract or migration requiring explicit intervention.

While Apex remains on `0.y.z`, an incompatible change may advance `minor`, but must document migration and recovery. Small, frequent releases are preferred; a published tag is never reused or moved.

(Historical, unused while Actions is disabled.) From Actions, **Desktop version bump PR** was run on `main` selecting `patch`, `minor`, or `major`. The workflow syncs the Electron host and Python sidecar versions, opens `release/vX.Y.Z`, and dispatches the required native validation on that commit. The dispatch is explicit because GitHub does not trigger workflows from a pull request created with `GITHUB_TOKEN`; per-branch concurrency prevents duplicate work on retries. A retry reuses the branch only if it contains the exact expected version files with identical metadata and reuses its open PR. If the branch differs or contains extra files, it fails without forcing or overwriting history.

After the PR passes review and the native matrix and merges into `main`:

```sh
git fetch origin main
git tag -s vX.Y.Z origin/main -m "Apex vX.Y.Z"
git push origin vX.Y.Z
```

GPG tag signing provides human traceability; it does not replace code signing. The pipeline also verifies that the tag matches `package.json#version` exactly and that its commit belongs to `origin/main`. Each workflow serializes its runs to prevent duplicate bumps or two simultaneous production publications.

## Supported matrix

PyInstaller sidecars are built on their native OS; architectures are not cross-compiled.

| Target | Runner | Published makers |
| --- | --- | --- |
| Windows x64 | `windows-2025` | Squirrel `Setup.exe`, `.nupkg`, `RELEASES` |
| macOS 13+ x64 | `macos-15-intel` | `.dmg`, `.zip` |
| macOS 13+ arm64 | `macos-15` | `.dmg`, `.zip` |
| Ubuntu 22.04 x64 | `ubuntu-22.04` | `.deb`, `.zip` |

Each row uses Node 24 and Python 3.12, installs locked dependencies, runs backend/web/desktop tests, builds the renderer and sidecar, runs Forge `make`, opens the native package twice, and verifies makers, absence of `.env`, and absence of dev URLs. It then copies makers and SBOM to a flat staging area, rejects name collisions, and generates `SHA256SUMS` with the final downloadable basenames. The publish job flattens all four matrices again and also rejects global collisions before creating the GitHub Release.

`desktop-native.yml` runs on PR/main without secrets and publishes artifacts marked `unsigned` for 14 days. They do not represent distribution support and must not be renamed as a release.

## Signed release

A `v*` tag triggers `desktop-release.yml`. Before installing or building, the gate requires the tag to be `v` followed by `apps/desktop/package.json#version` exactly; for example, version `0.1.0` only accepts `v0.1.0`. It also resolves the real commit of an annotated tag and requires it to be an ancestor of `origin/main`. The gate blocks the entire release if any required credential is missing; there is no silent fallback to unsigned production artifacts.

Required secrets:

- `APPLE_CERTIFICATE_BASE64`: PKCS#12 Developer ID Application in base64.
- `APPLE_CERTIFICATE_PASSWORD`.
- `APPLE_SIGNING_IDENTITY`.
- `APPLE_ID`, `APPLE_APP_SPECIFIC_PASSWORD`, `APPLE_TEAM_ID` for `notarytool`.
- `WINDOWS_CERTIFICATE_BASE64`: code-signing PFX in base64.
- `WINDOWS_CERTIFICATE_PASSWORD`.
- `APEX_UPDATE_SIGNING_KEY`: Ed25519 private key signing updater manifests. Mandatory whenever `APEX_UPDATE_PUBLIC_KEY` exists (see [Updater manifest signing](#updater-manifest-signing)); without either, the release proceeds with a warning and unsigned manifests.

Certificates are decoded only in the runner's ephemeral temp directory and never uploaded as artifacts. macOS checks `codesign`, Gatekeeper, and stapled ticket; Windows requires Authenticode status `Valid`. Publishing receives write permissions only after all rows finish, attaches GitHub provenance, and first creates a draft from the existing tag. Retries reuse only that draft, re-upload assets, and compare remote inventory and SHA-256 before publishing; an already published release is only accepted if it matches identically and is never silently mutated.

Currently there are no developer certificates or accounts in the repository. Until they are configured as GitHub Actions secrets, production tags remain intentionally blocked. Do not claim a local/PR build is signed or notarized.

### Apex build configuration

In addition to signing, each packaged build carries the configuration connecting Apex to Telegram, the relay, and the site. Packaging writes it to `resources/build-config.json` from the environment and omits missing values; it is never printed to logs.

| Name | Type in GitHub Actions | Without it |
| --- | --- | --- |
| `APEX_TELEGRAM_API_ID` | secret | Telegram sign-in returns `telegram_not_available`. |
| `APEX_TELEGRAM_API_HASH` | secret | Same as above. |
| `APEX_RELAY_URL` | variable | Pairing uses the Telegram Sync channel. |
| `APEX_PUBLIC_SITE_URL` | variable | The pairing dialog does not offer a web link. |
| `APEX_UPDATE_PUBLIC_KEY` | variable | The build does not verify updater manifest signatures (GitHub hashes only) and logs once. Written as `updatePublicKey`. |

How to obtain each value: [Telegram credentials](../dev/telegram-credentials.md), [relay](../dev/relay.md), [public site](../dev/site.md), and [updater key](#updater-manifest-signing). A production release must include all five.

### After publishing

1. Verify on the release page that the installers, `SHA256SUMS-*`, and updater manifests are present.
2. If you want the site buttons to download this version's files directly, copy their names into `apps/site/site.config.json` and redeploy the site ([instructions](../dev/site.md#download-links)). Without that step, buttons open the latest release page, which always works.

## Controlled updater manifests

Only after all four matrices sign, test, and gather their assets does the release publish one manifest per target:

- `apex-update-win32-x64.json`
- `apex-update-darwin-x64.json`
- `apex-update-darwin-arm64.json`
- `apex-update-linux-x64.json`

The renderer never downloads binaries. The main process queries only this metadata and validates `schemaVersion`, stable SemVer, platform/architecture, and HTTPS; any unexpected schema, target, or host fails closed. Each asset declares `kind`, `filename`, exact GitHub Release URL, SHA-256, and size. Windows also includes `.nupkg` SHA-1/size and `RELEASES` content with an absolute URL so that, after downloading and verifying everything, the runtime can serve the Squirrel feed over loopback. Remote checking installs nothing: downloading, verification, user confirmation, and the local feed belong to the controlled runtime.

`publishedAt` uses the tagged commit timestamp so the manifest is deterministic before creating the GitHub Release. `commit` links metadata with the full SHA validated on `main`. The manifest itself is included in `SHA256SUMS-<target>` and the provenance attestation. A manifest is never published pointing to a missing file: publishing happens in a single job after all four matrices complete.

With `APEX_UPDATE_PUBLIC_KEY` configured, each manifest travels with its `apex-update-<target>.json.sig` signature and the runtime verifies it before reading the manifest (see the next section).

There is no silent update or automatic downgrade. A completed download persists with private metadata, survives relaunch, and re-validates path, target, size, and hashes before offering installation; staging keeps only that valid candidate and purges partials/old versions. Idle requests and streams abort with a retryable error. macOS requires a signed application for `autoUpdater`; Windows requires a signed Squirrel chain. If signing, hash, size, local feed, or installation fail, Apex keeps the current version and data, recovers sidecars, and shows manual recovery. Linux delivers a verified installer/archive without promising transactional replacement by the updater.

## Updater manifest signing

Hashes published by GitHub only prove a file did not change within the release; someone controlling the repository or release could publish another manifest with different hashes. On Windows (Squirrel) and Linux there is no other origin check inside the app, so each target manifest is signed with Ed25519 and every build embeds the public key in `resources/build-config.json` (`updatePublicKey`, base64 of the 32-byte key).

- Signature: `apex-update-<target>.json.sig`, JSON `{"schemaVersion":1,"algorithm":"ed25519","signatures":[{"keyId","signature"}]}` over `"apex-update-manifest:v1" || 0x00 || exact manifest bytes`. `keyId` is the first 16 hex chars of SHA-256 of the public key. Supports up to four signatures for key rotation.
- With an embedded public key, a missing `.sig`, invalid signature, signature from another key, or invalid embedded key fails closed (`updates_signature_missing`, `updates_signature_invalid`, `updates_signature_key_invalid`); nothing is downloaded.
- Without an embedded key, hash verification is preserved and the log records a single warning.
- The workflow signs in the `publish` job, which installs no dependencies, right before attestation; the private key never reaches the build runners. `npm --prefix apps/desktop run release:manifest` also signs if `APEX_UPDATE_SIGNING_KEY` is in the environment. The script never prints private material and refuses to sign if `APEX_UPDATE_PUBLIC_KEY` does not match any of the keys.

### Generate the key (once)

On a trusted machine outside the repository:

```sh
npm --prefix apps/desktop run release:sign-manifest -- --generate-key ~/apex-update-signing.pem
# Prints APEX_UPDATE_PUBLIC_KEY=<base64>; the file gets 0600 permissions and is never overwritten.
```

Equivalent with OpenSSL 3:

```sh
openssl genpkey -algorithm ed25519 -out apex-update-signing.pem
openssl pkey -in apex-update-signing.pem -pubout -outform DER | tail -c 32 | base64
```

1. Store the full PEM (PKCS#8) content as the `APEX_UPDATE_SIGNING_KEY` secret on the repository (or release environment) and the public key as the `APEX_UPDATE_PUBLIC_KEY` variable.
2. Keep an encrypted copy of the PEM outside GitHub (password manager or offline storage). Losing it forces rotation with manual reinstallation (see below).
3. Verify locally without exposing it: `APEX_UPDATE_SIGNING_KEY="$(cat ~/apex-update-signing.pem)" npm --prefix apps/desktop run release:sign-manifest -- --public-key` must print the same value as the variable.

The first release with the variable already signs its manifests; older versions without an embedded key accept them via hash. From then on every release must be signed: the gate blocks the tag if the variable exists and the secret is missing.

### Rotation

1. Generate the new key as above.
2. Put both PEMs in `APEX_UPDATE_SIGNING_KEY` one after the other (old and new) and change `APEX_UPDATE_PUBLIC_KEY` to the new public key. Manifests come out with two signatures: old builds validate theirs and the new build embeds the new key.
3. Keep dual signing while builds using the old key are still in circulation (at least several releases or six months). Then remove the old PEM from the secret and destroy its copies.
4. A build that only knows a retired key fails closed with `updates_signature_invalid`; those users must reinstall from the site or release page.

If the private key leaks: publish a dual-signed release embedding a new key as soon as possible, remove the leaked key from the secret in the next release, and notify users. While a build trusts the leaked key, an attacker who also controls releases could serve it a manifest; macOS/Windows code signing remains an additional barrier.

## Local run

On the target system:

```sh
make desktop-release-artifacts
```

This creates `dist/desktop/make`, runs smoke checks, generates `apex-sbom.cdx.json`, and creates `SHA256SUMS`. Without `APEX_MAC_SIGNING=1` or `APEX_WINDOWS_SIGNING=1`, the result is explicitly an unsigned test build.

To validate only version/manifest tooling:

```sh
npm --prefix apps/desktop test -- tests/release-scripts.test.ts tests/packaging.test.ts
```

## Versions and sources consulted

- Electron `43.4.1`, Electron Forge `7.11.2`, PyInstaller `6.22.2`, uv `0.12.5`.
- ONNX Runtime `1.23.2` on macOS Intel (the final release with an x64 wheel) and the current locked release on other targets.
- Official Electron documentation on distribution, signing, notarization, and updates.
- Official Electron Forge documentation on Packager/makers and signing.
- Official GitHub Actions documentation on native runners, least-privilege permissions, full SHAs, and attestations.
- SemVer 2.0.0 for stable `MAJOR.MINOR.PATCH`.
