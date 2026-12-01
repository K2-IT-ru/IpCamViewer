<p align="center">
  <img src="docs/ipcam-banner.svg" alt="IP Cam Viewer" width="900" />
</p>

# IP Cam Viewer

Android app for viewing **IP cameras** — grid layout, ONVIF discovery, PTZ, built-in WireGuard, VLC player.

The goal of the app is independence from third-party solutions such as iCSee and XMeye. It is primarily aimed at Techage IP cameras.

[![Release](https://img.shields.io/github/v/release/K2-IT-ru/IpCamViewer?label=Release)](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green)](#install)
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
- **Fullscreen** — tap a tile; rotation supported; sound off by default
- **PTZ** — pan / tilt / zoom (ONVIF ContinuousMove)
- **WireGuard** — VPN inside the app, optional auto-start
- **Saved list** — cameras stored locally
- **Themes** — dark, system

---

## How to use

| Action | What to do |
|--------|------------|
| Add camera | **+** → Techage / RTSP URL |
| Find cameras | **🔍** → ONVIF → login / password |
| Fullscreen | Tap a camera tile |
| Sound | Fullscreen — speaker icon |
| VPN | **🔑** → config → Connect; “Start with app” |
| PTZ | In fullscreen, hold arrows / zoom |
| Layout mode | Grid icon / “3 vertical” |

---

## WireGuard

No separate VPN app needed.

1. Open the key icon on the home screen.
2. Paste a config or open a file.
3. Tap **Connect** and allow the system VPN permission.
4. Optionally enable **Start with app** — VPN connects on next launch (after the first manual permission).

Use `AllowedIPs` for the camera subnet (or `0.0.0.0/0`).

Keys are **not** generated in this app — use a ready config from your VPN admin.

---

## Credits

- **K2-IT-ru** — author & maintainer
- **Grok (xAI)** — AI assistance with code, architecture and documentation

---

## License

[MIT](LICENSE) © 2026 K2-IT-ru  
Third-party libs keep their own licenses (LibVLC LGPL, WireGuard Apache 2.0, …).
