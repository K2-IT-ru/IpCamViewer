# IP Cam Viewer

Android-приложение для просмотра **IP-камер** — сетка, ONVIF, PTZ, встроенный WireGuard, плеер VLC.

[![Release](https://img.shields.io/github/v/release/K2-IT-ru/IpCamViewer?label=Release)](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green)](#требования)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**[Скачать APK](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)** · [English](README.md)

---

## Установка

1. Откройте последний **[Release](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)**.
2. Скачайте `IpCamViewer-v*.apk`.
3. Установите на телефон (при необходимости разрешите «неизвестные источники»).

**Нужно:** Android 8.0+ (API 26).

---

## Возможности

- **Сетка** — 1×1 … 4×4 потока на одном экране  
- **ONVIF** — поиск камер в локальной сети  
- **RTSP** — ручное добавление любого URL  
- **VLC** — H.264 / H.265, RTSP по TCP  
- **ExoPlayer** — запасной плеер на камеру  
- **Полный экран** — тап по плитке, поворот экрана  
- **PTZ** — pan / tilt / zoom (ONVIF ContinuousMove)  
- **WireGuard** — VPN внутри приложения  
- **Список** — камеры сохраняются локально  

---

## Как пользоваться

| Действие | Что сделать |
|----------|-------------|
| Добавить камеру | **+** → RTSP URL |
| Найти камеры | **🔍** → ONVIF → логин / пароль |
| Полный экран | Тап по плитке камеры |
| VPN | **🔑** → вставить или открыть конфиг → Подключить |
| PTZ | В полном экране — стрелки / zoom (удерживать) |

---

## WireGuard

Отдельное VPN-приложение не нужно.

1. Иконка ключа на главном экране.  
2. Вставьте конфиг или откройте файл.  
3. **Подключить** → разрешите VPN в системе.  

В `AllowedIPs` укажите подсеть камер или `0.0.0.0/0`.

Ключи в приложении **не** генерируются — нужен готовый конфиг от администратора VPN.

---

## Сборка из исходников

**Android Studio**

```text
File → Open → папка проекта → Sync → Run
```

**Терминал**

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew assembleDebug
# → app/build/outputs/apk/debug/app-debug.apk
```

**CI**

- Push в `main` → **Build APK** (артефакт ~14 дней)  
- Тег `v1.0.0` или **Actions → Release APK** → **Release** с APK  

---

## Стек

| | |
|--|--|
| Kotlin · Jetpack Compose · Material 3 | |
| LibVLC · Media3 ExoPlayer | |
| ONVIF (`onvifcamera`) · WireGuard tunnel | |
| AGP 9.4 · Gradle 9.6 · compileSdk 37 | |

---

## Структура

```text
app/src/main/java/com/example/ipcamviewer/
├── MainActivity.kt
├── data/          # камеры, ONVIF, PTZ, WireGuard
├── ui/            # сетка, поиск, полный экран, WG
└── viewmodel/
```

---

## Замечания

- Лучше **реальный телефон** (multicast и RTSP на эмуляторе часто плохие).
- Debug APK с отладочной подписью — для себя нормально, в Play Store так нельзя.
- Не все камеры поддерживают ONVIF PTZ.

---

## Лицензия

[MIT](LICENSE) © 2026 K2-IT-ru  
Сторонние библиотеки — по своим лицензиям (LibVLC LGPL, WireGuard Apache 2.0 и т.д.).
