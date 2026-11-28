<p align="center">
  <img src="docs/ipcam-banner.svg" alt="IP Cam Viewer" width="900" />
</p>

# IP Cam Viewer

Android-приложение для просмотра **IP-камер** — сетка, ONVIF, PTZ, встроенный WireGuard, плеер VLC.

[![Release](https://img.shields.io/github/v/release/K2-IT-ru/IpCamViewer?label=Release)](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green)](#требования)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**[Скачать APK](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)** · [English](README.en.md)

---

## Скриншоты

<p align="center">
  <img src="docs/screenshots/01-grid.svg" width="180" alt="Сетка камер" />
  <img src="docs/screenshots/02-fullscreen-ptz.svg" width="180" alt="Полный экран PTZ" />
  <img src="docs/screenshots/03-wireguard.svg" width="180" alt="WireGuard" />
  <img src="docs/screenshots/04-onvif.svg" width="180" alt="ONVIF" />
</p>

| Сетка | Полный экран + PTZ | WireGuard | ONVIF |
|:-----:|:------------------:|:---------:|:-----:|
| Главный экран | Управление | Конфиг / подключение | Поиск в сети |

> Макеты интерфейса. Реальные скриншоты с телефона можно положить в `docs/screenshots/` (PNG/JPG) вместо SVG.

---

## Установка

1. Откройте последний **[Release](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)**.
2. Скачайте `IpCamViewer-v*.apk`.
3. Установите на телефон (при необходимости разрешите «неизвестные источники»).

**Нужно:** Android 8.0+ (API 26).

---

## Возможности

- **Сетка** — 1×1 … 4×4 потока на одном экране; режим «3 по вертикали»
- **ONVIF** — поиск камер в локальной сети
- **RTSP** — ручное добавление любого URL (в т.ч. Techage / XMeye)
- **VLC** — H.264 / H.265, RTSP по TCP
- **ExoPlayer** — запасной плеер на камеру
- **Полный экран** — тап по плитке, поворот экрана
- **PTZ** — pan / tilt / zoom (ONVIF ContinuousMove)
- **WireGuard** — VPN внутри приложения
- **Список** — камеры сохраняются локально
- **Темы** — тёмная, системная, terminal

---

## Как пользоваться

| Действие | Что сделать |
|----------|-------------|
| Добавить камеру | **+** → Techage / RTSP URL |
| Найти камеры | **🔍** → ONVIF → логин / пароль |
| Полный экран | Тап по плитке камеры |
| VPN | **🔑** → вставить или открыть конфиг → Подключить |
| PTZ | В полном экране — стрелки / zoom (удерживать) |
| Режим сетки | Иконка сетки / «3 по вертикали» |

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

- Push в `main` → **Build APK** (артефакт, 3 дня)
- Тег `v1.0.0` или **Actions → Release APK** → **Release** с APK
- **Actions → Cleanup Artifacts** — принудительная очистка артефактов и кэша

---

## Стек

Kotlin · Jetpack Compose · Material 3 · LibVLC · Media3 · ONVIF · WireGuard · AGP 9.4 · compileSdk 37

---

## Замечания

- Лучше **реальный телефон** (multicast и RTSP на эмуляторе часто плохие).
- Debug APK с отладочной подписью — для себя нормально, в Play Store так нельзя.
- Не все камеры поддерживают ONVIF PTZ.
- Для Techage/XMeye предпочтительны стабильные RTSP URL (`stream=0` / `stream=1`).

---

## Создатели

- **K2-IT-ru** — автор и поддержка
- **Grok (xAI)** — помощь с кодом, архитектурой и документацией

---

## Лицензия

[MIT](LICENSE) © 2026 K2-IT-ru  
Сторонние библиотеки — по своим лицензиям (LibVLC LGPL, WireGuard Apache 2.0 и т.д.).
