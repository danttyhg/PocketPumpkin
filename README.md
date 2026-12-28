# Pocket Pumpkin

A simple Android launcher that lets you host a **PumpkinMC** Minecraft server (Java & Bedrock) directly on your phone—no terminal commands required.

## Features
- **One-tap Start / Stop** server control with a live status pill, sidebar menu, multi-server profiles (**My servers**), and ongoing notification **Stop server** button (plus live player count).
- **Live Analytics:** Real-time phone/server **RAM**, server **CPU%**, **Ping** latency, **Uptime**, **Battery Temperature**, and **Battery % / Charging** status with rolling graphs.
- **Phone Protection & Help:** First-time setup guide, automatic overheat/low-battery shutdown (default 45°C / 15%), plain-language crash advice, join alerts, and in-app update checks via GitHub Releases.
- **Join from Anywhere (`playit.gg`):** Bundled `playitd` (`libplayitd.so`) so Java friends (and experimental Bedrock NetherNet tunnels) can connect over the internet without router port forwarding.
- **Color-coded Console:** Live auto-scrolling log right on Home (`ERROR` / `WARN` / `[playit]` / `[backup]` / commands), search and filter pills, quick-command chips (`list`, `save-all`, `help`, `time set day`, `weather clear`, `say Hello!`), **Copy**, and **Clear**.
- **World & Backups:**
  - Create backups, view sizes, **Restore**, **Export `.zip` to Downloads/Drive**, or **Delete**.
  - **Import world `.zip`** safely (validates the archive and backs up your current world first).
  - Optional **Auto-backup on stop** (off by default) with retention (`Keep last 3 / 5 / 10 / Keep all`), plus optional **Scheduled backups** (`_auto` zips kept separate from manual backups).
  - **Make a new world** (with optional seed) and **Update Pumpkin** button.
  - **Server Icon Picker:** Choose any gallery image—auto-cropped to `64×64` `icon.png`.
- **`.wasm` Plugin Manager:** Install WebAssembly plugins directly into `server/plugins/`, toggle them ON/OFF, or delete them.
- **Player Tools & Settings:** Online player list with tap-to-moderate (`op`, `deop`, `whitelist`, `kick`, `ban`, `pardon`), **View/Simulation distance** sliders (`4–16`), **Bedrock chunk caching**, **Online mode**, PvP, Hardcore, Whitelist, Auto-restart on crash, and Telemetry toggle.
- **Server Files Access:** Exposes each server profile directory through Android's built-in Files app (`DocumentsProvider`).
- **Diagnostics & Migration (v1.0):** Full multi-profile export/import, storage breakdown & log cleanup, PumpkinMC version pinning/rollback, idle auto-stop, quick gamerules dialog, and a redacted **Support Report**.

## Installation & Updating
1. Download the latest APK from **Releases** (or the **Actions** artifact).
2. Install the APK directly on your Android phone (64-bit `arm64-v8a`, Android 8.0+).
   - In your phone's battery settings, set **Pocket Pumpkin** to **Unrestricted** so Android doesn't pause the server in the background.
   - Allow notifications if you want **Join alerts** and overheat/low-battery warnings.
3. **When updating to a newer version:** Install the new APK **over** the existing app. **Do not uninstall**, or Android will delete your saved world and backups.

## Why does Android warn "Built for an older version of Android"?
Pocket Pumpkin intentionally uses `targetSdk 28` (Android 9 rules), the same approach used by terminal apps like Termux. Starting in Android 10, Android blocks apps from executing downloaded binaries stored inside their private data directory. Targeting API 28 allows Pocket Pumpkin to download and update the `pumpkin` binary directly inside the app without requiring a full APK rebuild for every PumpkinMC release.

Because of this, the app is distributed directly as an APK rather than through the Google Play Store.

## Repository Layout
- `project/` — Android app source (`com.pocketpumpkin.app`, Java 17, plain Android SDK views, zero external libraries).
- `.github/workflows/build.yml` — GitHub Actions CI that builds the APK (with `libplayitd.so` caching for `playit-agent v2.1.1`).
- `.agents/` — Always-on Graphify rule and workflow for AI coding assistants (`graphify-out/` is generated locally and gitignored).

## Building from Source
1. Fork or clone this repository.
2. Keep the Android project inside `project/` (or at the repository root as `app/`, `build.gradle`, and `settings.gradle`, without any private keystore).
3. Optional: add these **GitHub Secrets** under **Settings → Secrets and variables → Actions** if you want signed, upgradable releases:
   - `KEYSTORE_BASE64`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS`
   - `KEY_PASSWORD`
4. Run the **Build app** workflow in the **Actions** tab (the compiled `libplayitd.so` binary is cached between runs automatically).

*(If no signing secrets are set, Gradle falls back to its default debug key automatically.)*

## Credits
- **[PumpkinMC](https://github.com/Pumpkin-MC/Pumpkin)** — the Minecraft server binary downloaded and managed by this app.
- **[playit.gg / playit-agent](https://github.com/playit-cloud/playit-agent)** — compiled from source during CI into `libplayitd.so` for remote tunneling.

## Notes
- This project was built with **AI assistance** and is provided **as-is** under the repository license.
- Please check and comply with the licenses of PumpkinMC and `playit-agent` if redistributing compiled binaries.
