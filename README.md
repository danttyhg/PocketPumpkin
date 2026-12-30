<img width="512" height="512" alt="26678" src="https://github.com/user-attachments/assets/50df60fd-f4be-428c-8989-2445ad50fd17" />
# Pocket Pumpkin

Run a lightweight [PumpkinMC](https://github.com/Pumpkin-MC/Pumpkin) Minecraft server (Java & Bedrock) straight from your Android phone—zero external libraries, dark slate UI, multi-server profiles, and built-in `playit.gg` remote tunneling.

> **Current version:** `v1.1.1` (`versionCode 12`)

## Features

### Remote play & tunneling (`playit.gg`)

* **Automatic `playit.gg` agent claiming** (`PlayitClaim.java`): Tap **Connect playit.gg automatically** in *Join from anywhere* to approve your phone once in the browser—no manual Secret Key copy-pasting.
* **Bundled `playitd` (`v2.1.1`)**: Runs alongside your server for Java (`25565` TCP) and Bedrock (`19132` UDP) tunnels with automatic reconnect.
* **Pure-Java QR Join Card**: Share a one-tap Bedrock join link or toggle to Java.

### Server management

* **Multi-server profiles**: Keep separate worlds, configs, backups, and plugins per profile while sharing a single `pumpkin` binary.
* **Live Console on Home**: Search logs, filter pills (`All`, `Warn/Error`, `Chat`, `playit`, `Backup`), color-coded output, and quick command chips.
* **Visual MOTD Builder**: Live Minecraft `§` color & style preview.
* **Offline Player History Log**: Per-profile last seen times, join counts, and a *Clear history* action.
* **`.wasm` Plugin Catalog Browser**: Browse and install plugins with SHA-256 verification.
* **Safe `pumpkin.toml` Editor**: Automatic `.bak` backups before saving with one-tap restore.
* **Backups & full migration**: Scheduled `_auto` backups, zip-slip-safe import/export, and full multi-profile backup export (excludes the `pumpkin` binary and `playit.gg` secret key).
* **PumpkinMC version pinning & rollback**: Pin a release tag or stay on `latest`, with one-tap rollback via `pumpkin.prev`.

### Android integration & protection

* **2×1 Home Screen Widget & Quick Settings tile**: One-tap Start / Stop without opening the app.
* **Optional Auto-Start on Reboot**: OFF by default, with a crash-loop guard and OEM tip.
* **Guard protection** (`Guard.java`): Configurable heat limit, low-battery cutoff, and idle auto-stop.
* **Files app integration** (`FilesProvider`): Every server profile shows up as its own folder in Android's Files app.
* **Storage breakdown & Support Report**: Per-profile disk usage, one-tap log cleanup, and a redacted diagnostic report.
* **In-app updater & Changelog**: Checks `danttyhg/PocketPumpkin` GitHub Releases automatically, merges live release notes with built-in history, and shows a one-time *What's new* dialog after updates.

## Requirements & Setup

* **Android 8.0+ (API 26+)** (`targetSdk 28` intentionally so Android allows executing the downloaded server binary and bundled `playitd` helper).
* **Battery optimization:** Set Pocket Pumpkin to **Unrestricted** in Android battery settings so the server and tunnel aren't paused while running in the background.
* **Remote play:** Use **Connect playit.gg automatically** in *Join from anywhere*, then add a Java (`25565` TCP) and/or Bedrock (UDP) tunnel on the [playit.gg dashboard](https://www.google.com/search?q=https%3A%2F%2Fplayit.gg%2Faccount%2Ftunnels) and enter the public address in the app.

## Building

1. Fork or clone this repository (`project/` contains `app/`, `build.gradle`, and `settings.gradle`).
2. Run the **GitHub Actions** workflow (`.github/workflows/build.yml`)—it automatically fetches/caches `playitd` and builds/signs the APK with Java 17 and Android SDK 34.
3. Download the signed APK artifact and **install it over your existing app** (never uninstall first, so your Minecraft worlds stay intact).

## License & Attribution

* **Pocket Pumpkin:** Licensed under the terms in [LICENSE](https://github.com/danttyhg/PocketPumpkin?tab=MIT-1-ov-file)).
* **[PumpkinMC](https://github.com/Pumpkin-MC/Pumpkin):** Licensed under **GPL-3.0** (Plugin API dual-licensed under MIT / Apache-2.0). Not bundled or modified—downloaded separately at runtime as an external server binary.
* **[playit-agent (`playitd`)](https://github.com/playit-cloud/playit-agent):** Licensed under **BSD-2-Clause**. Bundled as `libplayitd.so` to provide `playit.gg` remote tunneling; copyright and license terms belong to the playit-cloud contributors.
