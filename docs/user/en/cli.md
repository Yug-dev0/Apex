# Apex in the terminal

`apex` is Apex without windows: a program you use by typing commands in a terminal. It is good for two things:

- **Letting an AI assistant organize your files for you.** Assistants such as Claude Code or Codex know how to use a terminal. Tell one “put these 40 photos and 3 PDFs where they belong in my Apex” and it does it with `apex`.
- **Running Apex on a computer without a screen**, such as a Debian or Ubuntu server or a Raspberry Pi, that receives and keeps files all day.

It is the same library you see in the app: whatever you change with `apex` reaches all your devices within seconds, because your cloud lives in your Telegram.

## Install

You don’t need Python or anything else: the program brings everything it needs.

**Linux and macOS.** Open a terminal and paste:

```sh
curl -fsSL https://raw.githubusercontent.com/Yug-dev0/Apex/main/scripts/install/install.sh | sh
```

It installs for your user only (in `~/.local/share/apex-cli`) and never asks for an administrator password. Before installing, it checks that the download is the genuine one (its SHA-256 fingerprint); if it doesn’t match, nothing is installed. If it ends by asking you to add `~/.local/bin` to your `PATH`, copy the line it shows and open a new terminal.

**Debian, Ubuntu and Raspberry Pi OS (`.deb` package).** If you prefer a system package, download `apex-cli_<version>_amd64.deb` (or `_arm64.deb` for a Raspberry Pi and other ARM computers) from the [releases page](https://github.com/Yug-dev0/Apex/releases) and install it:

```sh
sudo apt install ./apex-cli_0.1.0_amd64.deb
```

**Windows.** Open PowerShell and paste:

```powershell
irm https://raw.githubusercontent.com/Yug-dev0/Apex/main/scripts/install/install.ps1 | iex
```

Close PowerShell and open it again so it finds `apex`.

To check that it works:

```sh
apex --version
```

## Getting started: `apex setup`

This is the only thing you have to do. Type:

```sh
apex setup
```

and follow what it asks. You can stop at any time and type it again: it picks up where you left off.

1. **Connect your Telegram.** A QR code is drawn in the terminal. On your phone open Telegram › **Settings** › **Devices** › **Link Desktop Device** and scan it. If your account has two-step verification, it asks for your Telegram password. Can’t scan? Use your number: `apex setup --phone +447700900000`.
2. **If this is your first time using Apex**, it creates your cloud and shows your [recovery kit](recovery-kit.md) **only once**. Write it down and keep it safe: with your Telegram and that code you get everything back even if you lose your computers.
3. **If you already use Apex on another computer**, it offers to join this computer to your cloud with a code (see the next section).

When it is done, `apex status` tells you on one screen whether everything is fine.

> If the Apex app is open on this same computer, `apex` uses it directly: it is the same library and you don’t need `apex setup`. If no app is open, `apex` starts its own Apex in the background the first time it needs it.

## Join this computer to your Apex: `apex join`

If you already have Apex on another computer, you can add this one with a code, just like when you [add a device](add-a-device.md):

1. **On the computer that already uses Apex**, go to Settings › Devices › **Add device**. You will see a code like `K7Q2-MXR9-T4WA`.
2. **On this computer**, type the code:

   ```sh
   apex join K7Q2-MXR9-T4WA
   ```

   Pasting the whole link instead of the code works too.
3. The terminal shows **four emojis** and “Confirm on your other device”.
4. **On the other computer** you are asked whether to add this computer, with four emojis. Check that they are **the same and in the same order** and press **Add**. If they don’t match, press **Not me**.

The terminal tells you how your library is downloading. The code expires after 10 minutes and works once.

Don’t have the other computer at hand? Type `apex setup` and, when it asks how to join this computer, choose your [recovery kit](recovery-kit.md).

It also works the other way round, from the terminal to another device: `apex pair` creates a code (with its QR) for another device to join.

## Everyday commands

Apex folders are written with slashes, starting from the top: `/Documents/Invoices/2024`.

| I want to… | I type |
|---|---|
| See what’s in a folder | `apex ls /Documents` |
| See the folder tree | `apex tree` |
| Create a folder (and any missing ones along the way) | `apex mkdir -p /Documents/Invoices/2024` |
| Upload files or a whole folder | `apex upload ~/Downloads/photos --to /Photos/Trip` |
| Move something | `apex mv /invoice.pdf /Documents/Invoices` |
| Rename | `apex rename /Photos/IMG_001.jpg beach.jpg` |
| Search (also the text in photos and PDFs) | `apex find "rental contract"` |
| Download | `apex download /Documents/Invoices -r --to ~/Invoices` |
| Move something to the trash | `apex rm /draft.pdf` |
| Get it back from the trash | `apex trash`, then `apex trash restore …` |
| Check that everything is uploaded | `apex status` or `apex activity` |
| See your devices | `apex devices` |
| Help for any command | `apex --help`, `apex upload --help` |

Good to know:

- **Uploading the same thing twice never duplicates it.** Apex recognizes files you already have and skips them. If an upload is interrupted, run it again and only what is missing is uploaded.
- **Deleting is not final.** `apex rm` moves things to the [trash](trash-and-storage.md), where you can get them back for 30 days.
- Files are encrypted on your computer before they go to your Telegram; the upload to Telegram continues in the background after the command finishes.

## Asking an AI assistant to organize your files

Open your assistant (Claude Code, Codex or another one that can use the terminal) on the computer where you installed `apex` and ask in your own words. For example:

> I have loose photos and PDFs in `~/Downloads`. Use the `apex` command (read `apex guide` first) to upload them to my Apex and put them in the right folders. Use the folders I already have before creating new ones. Don’t delete anything permanently and, when you’re done, tell me what you put where.

What the assistant will do:

1. Read `apex guide`, a guide written for assistants that explains how to use Apex carefully.
2. Look at how your library is organized (`apex tree`).
3. Create only the folders that are missing, with names similar to the ones you already use.
4. Upload the files to their place and check the result.
5. Tell you what it did.

For your peace of mind:

- The assistant works with **your** Apex, on **your** computer. Apex does not send your files to any AI service; what the assistant reads depends on the assistant you use and what you let it see.
- Anything the assistant moves to the trash can be recovered. Commands that delete forever (emptying the trash, removing a device) require explicit confirmation.
- If you want to review before anything is uploaded, ask it to do a dry run first: `apex upload … --dry-run` shows what it would do without uploading anything.

## Keeping it running on a server

On a server you want Apex to keep running after you log out.

**Linux (systemd):**

```sh
apex daemon install-service
```

It shows the two remaining commands to turn it on; usually:

```sh
systemctl --user enable --now apex.service
sudo loginctl enable-linger "$USER"   # keeps it running without an open session
```

**macOS:** `apex daemon install-service` makes it start on its own when you log in.

**Windows:** nothing to do; `apex` starts Apex whenever it needs it.

To stop or start it by hand: `apex daemon stop` and `apex daemon start`. `apex daemon status` tells you whether it is running.

> On a computer without a screen, the key that protects your Telegram session on that computer is kept in a file in your user folder that only you can read. Protect that computer as you would your phone: anyone who logs in as you can use your Apex. If you lose it or sell it, [remove it from another device](add-a-device.md#remove-a-device).

## If something isn’t working

- `apex status`: a one-screen summary and, if something is missing, which command to type.
- `apex doctor`: checks the Telegram connection, disk space and version.
- `apex daemon logs`: what has been happening in the background.
- More help in [Troubleshooting](troubleshooting.md).

## Uninstall

- Linux and macOS (installed with the script): `apex daemon stop`, then delete `~/.local/share/apex-cli/app` and `~/.local/bin/apex`.
- `.deb` package: `sudo apt remove apex-cli`.
- Windows: `apex daemon stop`, then delete the `app` folder in `%LOCALAPPDATA%\Apex CLI`.

This removes only the program. This computer’s library stays in `apex`’s data folder (`~/.local/share/apex-cli/profiles` on Linux; `~/Library/Application Support/Apex CLI` on macOS; `%LOCALAPPDATA%\Apex CLI` on Windows). Before deleting it, remove this computer from another device so it no longer has access to your cloud.
