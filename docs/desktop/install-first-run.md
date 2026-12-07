# Install Apex Desktop and complete first run

Apex Desktop includes the UI, API, and background worker. It does not require Docker, Python, Node, or a `.env` file. You can use it with your Telegram account (encrypted cloud across multiple devices) or only on this computer.

Step-by-step user guide: [Getting started](../user/en/getting-started.md).

## Before installing

Download only a production release and the `SHA256SUMS-<platform>` file (or the signed top-level `SHA256SUMS`: [Verify your downloads](../user/en/verify-downloads.md) explains how to verify the signature as well). Each line uses the flat filename of the downloaded asset so it can be verified in one directory without recreating internal CI paths. Validation artifacts containing `unsigned` in their name are not for end users.

Verify the hash from your downloads folder:

```sh
# macOS or Linux
grep '  <exact-installer-filename>$' SHA256SUMS-<platform> | shasum -a 256 -c -
```

If you downloaded every file listed for that target, you can also run `shasum -a 256 -c SHA256SUMS-<platform>` and require every line to report `OK`.

On Windows, use PowerShell and compare the output with the installer's line:

```powershell
Get-FileHash '.\Apex-<version>-Setup.exe' -Algorithm SHA256
```

## Windows x64

Run the Squirrel `Setup.exe`. Windows should show a valid publisher in the digital signature. Apex installs per user, can be opened from the Start menu, and adds **Apex** to Explorer's **Send to** menu. Uninstalling removes binaries but does not automatically delete the data directory.

## macOS 13+ Intel and Apple silicon

Choose the `.dmg` matching your processor, drag Apex to Applications, and open it. Production releases pass Gatekeeper without workarounds: they are signed with Developer ID and notarized. Do not install a DMG for another architecture expecting native support.

## Ubuntu 22.04 x64

Install the `.deb` via the graphical package manager or with:

```sh
sudo apt install ./apex_*.deb
```

The `.zip` archive is a portable distribution without desktop integration (no `apex://` links or "Open with"). It may work on other Linux distributions, but only Ubuntu 22.04 x64 is declared supported when the native smoke test is green.

Apex protects each device key with the desktop secure store (Secret Service/libsecret on GNOME or KWallet). If none is available or it is unlocked/unavailable, Apex falls back to storing that key in a `0600` file inside its data directory and notifies you. For the best protection, configure or unlock your keyring before first run and protect your session with a password.

## First run

1. **Welcome:** Choose **Get started**, **I already use Apex on another device**, or **Use on this computer only** (no Telegram or sync).
2. **Connect Telegram:** Scan the QR code from Telegram on your phone (Settings › Devices › Link Desktop Device) or use your phone number. Apex uses its own Telegram application identity; no bots, manual channels, or keys are required.
3. **Creating your cloud:** Apex creates its private channels and keys in a few seconds.
4. **Choose what to back up:** Pick suggested folders or **Add folder…**; backup runs in the background.
5. **Save your recovery kit:** Save PDF, print, or copy; confirm by typing the last group.
6. **Done.**

Apex migrates the local database, starts the API and worker on ephemeral loopback ports, and opens the UI only once ready. Text recognition is enabled automatically on machines with at least 4 cores and 8 GB of RAM; smart search is an opt-in download in Settings. Data directory location is configured in Settings › Advanced.

## Background mode, sign-in, and deep links

- Closing the window leaves Apex running in the system tray or menu bar (showing a notice the first time). **Quit** in the menu stops local processes cleanly before exiting.
- After first run, Apex opens at login. Both preferences live in Settings › General.
- Launching a second instance focuses the existing window; files passed to it (Send to, Open with) are uploaded to Apex.
- Apex registers the `apex://` URL scheme. Links like `apex://join?v=1&c=<code>` open directly to the screen for adding this computer.

Your choices persist across updates and reinstalls because they live in your user data directory, not inside the app bundle.

## Migrating an existing `.env`

In **Settings → Advanced → Import `.env`**, select the file, review recognized, unknown, or locked values, and confirm once. Secrets are shown only as present/absent and never appear in the preview. Old bot-mode Telegram values (`TELEGRAM_BOT_TOKEN`, channel IDs, webhook secret, `APEX_ENCRYPTION_KEY`) are ignored. After a successful import, Apex stops reading the file. Keep the original outside synced folders until verification, then remove it safely if no longer needed.

Docker/headless deployments still use environment variables with higher precedence. In that mode the UI shows those values as locked and secrets remain environment-only.
