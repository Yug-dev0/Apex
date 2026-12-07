# Settings, data, backups, and recovery

## Settings

Settings is organized into six sections:

- **General:** language, launch at login, keep running in background, theme (light, dark, or system), and updates.
- **Account & cloud:** Telegram account (sign out), cloud usage, and recovery kit (verify or generate a new one).
- **Devices:** device list, showing "this device", rename, remove, and add device.
- **Backup:** folders, pause, pause on battery, and bandwidth limit.
- **Smart search:** text recognition and search by meaning toggles.
- **Advanced:** storage mode (local or Telegram), data location, performance, part size, pairing relay, export diagnostics, and reset values.

In Advanced settings, each field indicates whether it requires restarting the worker, services, or application. **Save changes** validates the full draft; **Save & restart** applies the minimal change and commits the new revision. If health checks fail, Apex automatically rolls back to the last valid revision.

Secrets never return to the renderer or API in plaintext. The Telegram session, cloud keys, and device identity are stored encrypted under `secure/` inside the data directory, wrapped by a device key protected by `safeStorage` and the OS secure store. Exporting settings and copying diagnostics excludes secrets.

Related user guides: [Add a device](../user/en/add-a-device.md), [Recovery kit](../user/en/recovery-kit.md), [Automatic backup](../user/en/automatic-backup.md), and [Trash and storage](../user/en/trash-and-storage.md).

## Locations and logs

Exact paths vary by OS and user. Use **Settings → Advanced → Open logs** instead of guessing paths. The main log is `desktop.jsonl` inside Electron's logs directory; it rotates above roughly 5 MiB and keeps one previous generation. Launch tokens, passwords, and known secrets are redacted.

Installed binaries and resources are read-only. The SQLite database, cache, encrypted store, and configuration live under user/data directories. Apex never writes configuration inside `resources` or `app.asar`.

## Backups

**With Telegram**, your library already has an encrypted copy in your Telegram account and on your other devices. What protects access is the [recovery kit](../user/en/recovery-kit.md): store it outside your devices. There is no need to copy the data directory.

- To use Apex on another computer, [add it with a code](../user/en/add-a-device.md). **Do not copy the data directory from one machine to another** to clone it: it contains that device's identity and session, and two devices sharing the same identity will confuse sync.
- To recover everything on a new computer without another device available, use your Telegram account and recovery kit.

**In local mode** (without Telegram), the data directory is the only copy:

1. Quit Apex (**Quit** from the tray/menu bar) and wait for its processes to exit so the API and worker release SQLite.
2. Copy the entire data directory to a protected destination.
3. Verify size, timestamp, and readability of the backup before upgrading or moving data.

To restore a local backup, install the same or a compatible newer version, quit Apex, restore the full directory, and select it as the data location. Never partially merge two active databases.

## Updating, reinstalling, and uninstalling

Apex checks for updates on startup and every 6 hours, downloads and verifies them in the background, and installs only when you click **Restart to update** (on Linux, Apex opens the verified installer). Updating replaces the application bundle while preserving user data and the data directory.

Uninstalling intentionally preserves data to avoid accidental loss. It also does not close that computer's Telegram session: if you stop using it, [remove it from another device](../user/en/add-a-device.md#remove-a-device) to close its session and rotate keys. To delete local data, check the location in Settings first, quit Apex, and remove only that explicit path. Deleting local data does not delete your Telegram cloud.

Downloaded models and cache can take disk space; clearing them does not delete your library.

## Recovery

If startup fails, the recovery window shows a safe diagnostic. Try these steps in order:

1. Reopen Apex once and check free disk space and permissions on the data directory.
2. Check the end of `desktop.jsonl`; share only the redacted error/code, never files from `secure/`, `.env`, or the data directory.
3. Revert the last change from Settings if the screen is still available. Three rapid crashes stop the loop and place Apex in recovery mode.
4. Reinstall the same version to repair binaries. Reinstalling should not require deleting data.
5. With Telegram, if the data directory was corrupted, you can start fresh: choose **I already use Apex on another device** and add this device with a code or your recovery kit, then remove the old device entry from Settings › Devices.
6. In local mode, restore the full backup of the data directory.

Do not edit `bootstrap.json`, `secrets.json`, `secure/`, or SQLite while Apex is open.

## Telegram on desktop

Apex connects directly to your Telegram account from the local processes; it needs no bots, local Telegram Bot API server, or extra services. See [Setting up Telegram in Apex](../telegram-setup.md).
