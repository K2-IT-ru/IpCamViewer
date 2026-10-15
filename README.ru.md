# IP Cam Viewer

**Android-приложение для просмотра IP-камер** с сеткой на одном экране, поиском ONVIF, PTZ, встроенным WireGuard и плеером VLC.

[![Build APK](https://img.shields.io/badge/GitHub%20Actions-Build%20APK-blue)](#сборка)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-green)](#требования)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-purple)](#стек)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Языки:** [English](README.md) · Русский

---

## Возможности

| Функция | Описание |
|--------|----------|
| **Сетка камер** | 1×1, 2×2, 3×3, 4×4 — несколько потоков на одном экране |
| **ONVIF Discovery** | Автопоиск камер в локальной сети (WS-Discovery) |
| **RTSP** | Ручное добавление любого RTSP URL |
| **VLC (LibVLC)** | Основной плеер — H.264/H.265, RTSP over TCP, низкая задержка |
| **ExoPlayer** | Запасной движок (можно выбрать на камеру) |
| **Полный экран** | Тап по камере + поворот экрана (sensor) |
| **PTZ** | Pan / Tilt / Zoom для ONVIF-камер (ContinuousMove) |
| **WireGuard** | Встроенный VPN — без отдельного VPN-приложения |
| **Сохранение** | Список камер в DataStore |

---

## Скриншоты сценариев

- Главный экран — сетка камер и быстрые действия  
- Поиск ONVIF → логин/пароль → RTSP URI  
- Полный экран с PTZ-панелью  
- WireGuard: вставка конфига и подключение  

---

## Требования

- **Android 8.0+** (API 26)
- Для ONVIF и локальных камер — телефон и камеры в одной сети (или доступ через WireGuard)
- JDK 17+ для сборки

---

## Стек

| Компонент | Версия / технология |
|-----------|---------------------|
| Язык | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Плеер | LibVLC 3.6.5, Media3 ExoPlayer |
| ONVIF | `com.seanproctor:onvifcamera` |
| VPN | `com.wireguard.android:tunnel` |
| Сборка | AGP 9.4.1, Gradle 9.6, Compose BOM 2026.09 |
| min / target SDK | 26 / 37 |

---

## Быстрый старт

### Установка APK

1. Скачайте APK из последнего [**Release**](https://github.com/K2-IT-ru/IpCamViewer/releases/latest) (`IpCamViewer-v*.apk`)  
   или соберите локально (см. ниже).
2. Установите на телефон (разрешите установку из неизвестных источников при необходимости).

### Использование

1. **+** — добавить камеру вручную (`rtsp://ip:554/...`).
2. **🔍** — поиск ONVIF → выбрать камеру → логин/пароль.
3. Тап по плитке — полный экран.
4. **🔑** — WireGuard: вставить конфиг или открыть файл → «Подключить».
5. Для ONVIF с PTZ в полноэкранном режиме — стрелки и zoom (удерживать).

---

## Сборка

### Android Studio

```text
File → Open → папка проекта → Sync → Run
```

### Терминал

```bash
echo "sdk.dir=$HOME/Android/Sdk" > local.properties
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

### GitHub Actions

При push в `main` / `master` или вручную (**Actions → Build APK → Run workflow**) собирается debug APK и загружается как артефакт.

Чтобы опубликовать **Release** с APK, запушьте тег `v*` (например `v1.0.0`) или запустите **Actions → Release APK**.

Workflow: [build-apk.yml](.github/workflows/build-apk.yml), [release.yml](.github/workflows/release.yml)

---

## Структура проекта

```text
app/src/main/java/com/example/ipcamviewer/
├── MainActivity.kt
├── data/
│   ├── Camera.kt              # модель камеры
│   ├── CameraRepository.kt    # DataStore
│   ├── OnvifDiscovery.kt      # поиск и RTSP URI
│   ├── PtzController.kt       # ONVIF PTZ (SOAP)
│   └── WireGuardManager.kt    # встроенный WG-туннель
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

Отдельный VPN-клиент не нужен.

1. Иконка ключа на главном экране.  
2. Вставьте содержимое конфига или откройте файл.  
3. «Подключить» → системный запрос разрешения VPN.  
4. Камеры доступны по IP в туннеле.

В `AllowedIPs` укажите подсеть камер или `0.0.0.0/0`.

---

## PTZ

Работает для камер с ONVIF PTZ (Profile S и аналоги):

- стрелки — pan/tilt (удерживать);  
- **+ / −** — zoom;  
- Stop — остановка.

Используется ContinuousMove и WS-Security PasswordDigest. Не все модели поддерживают PTZ.

---

## Замечания

- Рекомендуется **реальный телефон**: эмулятор часто плохо работает с multicast (ONVIF) и RTSP.  
- VLC: `--rtsp-tcp`, caching ~300 ms.  
- Если ONVIF не отдал URI — добавляется шаблонный RTSP URL, его можно править.  
- Debug APK подписан отладочным ключом; для публикации в Store нужна release-подпись.

---

## Лицензия

[MIT](LICENSE) © 2026 K2-IT-ru.

Сторонние библиотеки — по своим лицензиям (LibVLC — LGPL, WireGuard tunnel — Apache 2.0 и т.д.).

---

## Roadmap (идеи)

- [ ] Сохранение WireGuard-конфига между запусками  
- [ ] Импорт QR  
- [ ] Запись фрагментов RTSP  
- [ ] Виджет или быстрый запуск нужной камеры  
- [ ] Release-сборка с signing secrets в Actions  

---

Сделано для удобного просмотра IP-камер дома и удалённо через WireGuard — без зоопарка отдельных приложений.
