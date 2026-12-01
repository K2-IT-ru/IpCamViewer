<p align="center">
  <img src="docs/ipcam-banner.svg" alt="IP Cam Viewer" width="900" />
</p>

# IP Cam Viewer

Android-приложение для просмотра **IP-камер** — сетка, ONVIF, PTZ, встроенный WireGuard, плеер VLC.

Цель приложения — обеспечить независимость от сторонних решений вроде iCSee и XMeye. В первую очередь оно ориентировано на работу с IP-камерами Techage.

[![Release](https://img.shields.io/github/v/release/K2-IT-ru/IpCamViewer?label=Release)](https://github.com/K2-IT-ru/IpCamViewer/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B-green)](#установка)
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
- **Полный экран** — тап по плитке, поворот экрана; звук по умолчанию выключен
- **PTZ** — pan / tilt / zoom (ONVIF ContinuousMove)
- **WireGuard** — VPN внутри приложения, опция запуска с приложением
- **Список** — камеры сохраняются локально
- **Темы** — тёмная, системная

---

## Как пользоваться

| Действие | Что сделать |
|----------|-------------|
| Добавить камеру | **+** → Techage / RTSP URL |
| Найти камеры | **🔍** → ONVIF → логин / пароль |
| Полный экран | Тап по плитке камеры |
| Звук | В полном экране — иконка динамика |
| VPN | **🔑** → конфиг → Подключить; «Запускать с приложением» |
| PTZ | В полном экране — стрелки / zoom (удерживать) |
| Режим сетки | Иконка сетки / «3 по вертикали» |

---

## WireGuard

Отдельное VPN-приложение не нужно.

1. Иконка ключа на главном экране.
2. Вставьте конфиг или откройте файл.
3. **Подключить** → разрешите VPN в системе.
4. По желанию включите **«Запускать с приложением»** — VPN поднимется при следующем старте (после первого ручного разрешения).

В `AllowedIPs` укажите подсеть камер или `0.0.0.0/0`.

Ключи в приложении **не** генерируются — нужен готовый конфиг от администратора VPN.

---

## Создатели

- **K2-IT-ru** — автор и поддержка
- **Grok (xAI)** — помощь с кодом, архитектурой и документацией

---

## Лицензия

[MIT](LICENSE) © 2026 K2-IT-ru  
Сторонние библиотеки — по своим лицензиям (LibVLC LGPL, WireGuard Apache 2.0 и т.д.).
