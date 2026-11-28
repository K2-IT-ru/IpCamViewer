<p align="center">
  <img src="docs/ipcam-banner.svg" alt="IP Cam Viewer" width="900" />
</p>

# IP Cam Viewer

Android app for viewing **IP cameras** — grid layout, ONVIF discovery, PTZ, built-in WireGuard, VLC player.

[![Release](https://img.shields.io/github/v/release/K2-IT-ru/IpCamViewer?label=Release)](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green)](#requirements)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**[Download APK](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)** · [Русский](README.md)

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/01-grid.svg" width="180" alt="Camera grid" />
  <img src="docs/screenshots/02-fullscreen-ptz.svg" width="180" alt="Fullscreen PTZ" />
  <img src="docs/screenshots/03-wireguard.svg" width="180" alt="WireGuard" />
  <img src="docs/screenshots/04-onvif.svg" width="180" alt="ONVIF discovery" />
</p>

| Grid | Fullscreen + PTZ | WireGuard | ONVIF |
|:----:|:----------------:|:---------:|:-----:|
| Home multi-cam view | Controls overlay | Config / connect | LAN scan |

> UI mockups. You can replace files in `docs/screenshots/` with real device screenshots (PNG/JPG).

---

## Install

1. Open the latest **[Release](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)**.
2. Download `IpCamViewer-v*.apk`.
3. Install on the phone (allow “unknown sources” if asked).

**Requires:** Android 8.0+ (API 26).

---

## Features

- **Grid** — 1×1 … 4×4 streams; vertical 3-camera layout
- **ONVIF** — discover cameras on the LAN
- **RTSP** — add any stream URL (incl. Techage / XMeye)
- **VLC** — H.264 / H.265, RTSP over TCP
- **ExoPlayer** — optional per camera
- **Fullscreen** — tap a tile; rotation supported
- **PTZ** — pan / tilt / zoom (ONVIF ContinuousMove)
- **WireGuard** — VPN inside the app
- **Saved list** — cameras stored locally
- **Themes** — dark, system, terminal

---

## How to use

| Action | What to do |
|--------|------------|
| Add camera | **+** → Techage / RTSP URL |
| Find cameras | **🔍** → ONVIF → login / password |
| Fullscreen | Tap a camera tile |
| VPN | **🔑** → paste or open config → Connect |
| PTZ | In fullscreen, hold arrows / zoom |
| Layout mode | Grid icon / “3 vertical” |

---

## WireGuard

No separate VPN app needed.

1. Open the key icon on the home screen.
2. Paste a config or open a file.
3. Tap **Connect** and allow the system VPN permission.

Use `AllowedIPs` for the camera subnet (or `0.0.0.0/0`).

Keys are **not** generated in this app — use a ready config from your VPN admin.

---

## Build from source

**Android Studio**

```text
File → Open → project folder → Sync → Run
```

**CLI**

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

**CI**

- Push to `main` → **Build APK** (artifact, 3 days)
- Tag `v1.0.0` or **Actions → Release APK** → GitHub **Release** with APK
- **Actions → Cleanup Artifacts** — purge artifacts and caches

---

## Stack

Kotlin · Jetpack Compose · Material 3 · LibVLC · Media3 · ONVIF · WireGuard · AGP 9.4 · compileSdk 37

---

## Notes

- Prefer a **real device** (multicast / RTSP are weak on emulators).
- Debug APK uses a debug signature — fine for personal use, not for Play Store.
- Not every camera supports ONVIF PTZ.
- For Techage/XMeye prefer stable RTSP URLs (`stream=0` / `stream=1`).

---

## Credits

- **K2-IT-ru** — author & maintainer
- **Grok (xAI)** — AI assistance with code, architecture and documentation

---

## License

[MIT](LICENSE) © 2026 K2-IT-ru  
Third-party libs keep their own licenses (LibVLC LGPL, WireGuard Apache 2.0, …).
