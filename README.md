# IP Cam Viewer

**Android app for viewing IP cameras** with a multi-camera grid, ONVIF discovery, PTZ, built-in WireGuard, and VLC playback.

[![Build APK](https://img.shields.io/badge/GitHub%20Actions-Build%20APK-blue)](#build)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-green)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-purple)](#stack)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Languages:** English · [Русский](README.ru.md)

---

## Features

| Feature | Description |
|--------|-------------|
| **Camera grid** | 1×1, 2×2, 3×3, 4×4 — multiple streams on one screen |
| **ONVIF Discovery** | Auto-find cameras on the local network (WS-Discovery) |
| **RTSP** | Manually add any RTSP URL |
| **VLC (LibVLC)** | Primary player — H.264/H.265, RTSP over TCP, low latency |
| **ExoPlayer** | Fallback engine (selectable per camera) |
| **Fullscreen** | Tap a camera + device rotation (sensor) |
| **PTZ** | Pan / Tilt / Zoom for ONVIF cameras (ContinuousMove) |
| **WireGuard** | Built-in VPN — no separate VPN app required |
| **Persistence** | Camera list stored in DataStore |

---

## Typical usage

- Home screen — camera grid and quick actions  
- ONVIF search → login/password → RTSP URI  
- Fullscreen with PTZ panel  
- WireGuard: paste or open config → connect  

---

## Requirements

- **Android 8.0+** (API 26)
- For ONVIF and LAN cameras — phone and cameras on the same network (or reachable via WireGuard)
- JDK 17+ to build from source

---

## Stack

| Component | Version / tech |
|-----------|----------------|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Player | LibVLC 3.6.5, Media3 ExoPlayer |
| ONVIF | `com.seanproctor:onvifcamera` |
| VPN | `com.wireguard.android:tunnel` |
| Build | AGP 9.4.1, Gradle 9.6, Compose BOM 2026.09 |
| min / target SDK | 26 / 37 |

---

## Quick start

### Install APK

1. Download the APK from the latest [**Release**](https://github.com/K2-IT-ru/IpCamViewer/releases/latest) (`IpCamViewer-v*.apk`),  
   or build locally (see below).
2. Install on the phone (allow installs from unknown sources if needed).

### Usage

1. **+** — add a camera manually (`rtsp://ip:554/...`).
2. **🔍** — ONVIF discovery → select camera → username/password.
3. Tap a tile — fullscreen.
4. **🔑** — WireGuard: paste config or open a file → Connect.
5. For ONVIF with PTZ in fullscreen — hold arrows / zoom.

---

## Build

### Android Studio

```text
File → Open → project folder → Sync → Run
```

### Command line

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### GitHub Actions

On push to `main` / `master`, or manually (**Actions → Build APK → Run workflow**), a debug APK is built and uploaded as an artifact.

To publish a **Release** with an attached APK, push a tag `v*` (e.g. `v1.0.0`) or run **Actions → Release APK**.

Workflow files: [build-apk.yml](.github/workflows/build-apk.yml), [release.yml](.github/workflows/release.yml)

---

## Project layout

```text
app/src/main/java/com/example/ipcamviewer/
├── MainActivity.kt
├── data/
│   ├── Camera.kt              # camera model
│   ├── CameraRepository.kt    # DataStore
│   ├── OnvifDiscovery.kt      # discovery + RTSP URI
│   ├── PtzController.kt       # ONVIF PTZ (SOAP)
│   └── WireGuardManager.kt    # built-in WG tunnel
├── ui/
│   ├── CameraGridScreen.kt
│   ├── DiscoveryScreen.kt
│   ├── FullScreenCameraScreen.kt
│   ├── WireGuardScreen.kt
│   └── components/            # VLC, ExoPlayer, PTZ UI
└── viewmodel/
    └── MainViewModel.kt
```

---

## WireGuard

No separate VPN client is required.

1. Key icon on the home screen.  
2. Paste the config text or open a file.  
3. Connect → system VPN permission prompt.  
4. Cameras are reachable by IP through the tunnel.

Set `AllowedIPs` to the camera subnet or `0.0.0.0/0`.

---

## PTZ

Works for cameras with ONVIF PTZ (Profile S and similar):

- arrows — pan/tilt (hold);  
- **+ / −** — zoom;  
- Stop — stop motion.

Uses ContinuousMove and WS-Security PasswordDigest. Not all models support PTZ.

---

## Notes

- Prefer a **real device**: emulators often struggle with multicast (ONVIF) and RTSP.  
- VLC: `--rtsp-tcp`, ~300 ms caching.  
- If ONVIF does not return a stream URI, a template RTSP URL is used and can be edited.  
- Debug APK is signed with a debug key; Play Store release needs a proper signing config.

---

## License

[MIT](LICENSE) © 2026 K2-IT-ru.

Third-party libraries keep their own licenses (LibVLC — LGPL, WireGuard tunnel — Apache 2.0, etc.).

---

## Roadmap

- [ ] Persist WireGuard config across launches  
- [ ] QR import  
- [ ] RTSP clip recording  
- [ ] Widget / quick launch for a camera  
- [ ] Release build with signing secrets in Actions  

---

Built for convenient home and remote IP camera viewing over WireGuard — without a pile of separate apps.
