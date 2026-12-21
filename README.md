<p align="center">
  <img src="logo.png" width="220" alt="STORM DREAM Logo" />
</p>

<h1 align="center">STORM DREAM</h1>

<p align="center">
  <strong>Флагманский кроссплатформенный эмулятор Sega Dreamcast, VMU, Naomi, Naomi 2, Atomiswave, Hikaru и System SP для Android и Windows x64 (единое оптимизированное ядро STORM CORE на базе Flycast + STORM COMPILER + Vulkan / OpenGL ES + AMD FSR 3.1 + 70 аутентичных 3D-скинов + 4 режима мультиплеера + RetroAchievements + интерфейс Watermelon / AuroraFluid)</strong><br />
  Версия <code>1.3.9</code> | Платформы: <code>Android (arm64-v8a)</code> и <code>Windows x64</code>
</p>

<p align="center">
  <a href="https://github.com/ReiKatari/STORM_DREAM">GitHub Repository</a> -
  <a href="https://github.com/ReiKatari/STORM_DREAM/releases/tag/1.3.9">Релиз STORM DREAM 1.3.9</a> -
  <a href="https://stormgamesworld.ru/programs?repo=STORM_DREAM">Страница на STORM GAMES WORLD</a> -
  <a href="PRIVACY_POLICY.md">Политика конфиденциальности (Privacy Policy)</a> -
  <a href="THIRD_PARTY_LICENSES.md">Лицензии и компоненты (Third-Party Licenses)</a>
</p>

---

## О проекте

**STORM DREAM** - это современный 100% бесплатный эмулятор с открытым исходным кодом (без рекламы, без платных подписок и без телеметрии) для **Sega Dreamcast**, **Sega VMU**, **Sega Naomi**, **Sega Naomi 2**, **Sammy Atomiswave**, **Sega Hikaru** и **Sega System SP** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Проект выполнен в фирменном визуальном стиле экосистемы **STORM** (единая дизайн-система **Watermelon** на Android и **AuroraFluid** на Windows), открывается мгновенно в полноэкранном режиме без системных панелей и работает на нативном ядре **STORM CORE** (интеграция **Flycast**, автономного ядра **Sanyo LC86K VMU** и моста **Hikaru**) с ускорителем **STORM COMPILER**, поддержкой **Vulkan / OpenGL ES 3.0**, **6-уровневого апскейлинга AMD FSR 3.1**, **шейдеров RetroArch (`librashader`)**, **70 аутентичных 3D-корпусов (по 10 на платформу)**, **живого экрана VMU LCD PiP**, **7 калибровочных ТВ-таблиц**, **двухступенчатой стереопанорамы DSP** и полной 12-язычной локализации.

---

## Что нового в версии 1.3.8

- **Единый канонический интерфейс и ноль сокращений (E309, E310):** устранены сокращения (`Выключено` вместо сокращений) и лишние слова в локалях Android и Windows, добавлена тёмная тема модальных диалогов.
- **Ноль горизонтальных скроллов и наложений (E311, E312):** горизонтальные ленты чипов и кнопок заменены на `FlowRow`, убран горизонтальный скролл в компактных настройках Windows, добавлен детерминированный тест геометрии `OverlayGeometryBoundsTest`.
- **Оптимизация STORM COMPILER и STORM CORE (E313-E315):** выравнивание `alignas(64)` и устранение атомарной конкуренции `FastMemCache`, флаги `/Gy /OPT:REF /OPT:ICF` и `--gc-sections`, кэширование `std::exp` в стереопанораме Dual-Stage, тест паритета `StormCompilerParityTest`.

## Что нового в версии 1.3.7

- **Безопасный диалог доступа к хранилищу на Android 13+ (E301):** запуск разрешения всех файлов переведён из синхронного старта в отложенный диалог на 12 языках с сохранением `.commit()` и `FLAG_ACTIVITY_NO_HISTORY`.
- **Аутентичные калибровочные ТВ-таблицы и живой фон (E302, E307):** обновлены таблицы UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK и RCA Indian Head, добавлен живой фон и полноэкранный просмотр на Windows.
- **Защита сканирования библиотеки, каталог SGW и DSP (E304, E305, E308):** сохранение `md5`, `crc`, `fileSizeBytes` и `chdSha1` с приоритетом `/dl/<releaseId>`, двухступенчатая стереопанорама Dual-Stage (`0..12`, якорь баса 140 Гц, декоррелятор >220 Гц, мягкий лимитер 0.85).

---

## Поддерживаемые платформы, форматы и BIOS

| Платформа | Расширения | BIOS и особенности |
| --- | --- | --- |
| **Sega Dreamcast** | `.cdi`, `.chd`, `.gdi`, `.cue`, `.m3u` | `dc/dc_boot.bin`, `dc/dc_flash.bin`; мультидиск M3U, VGA/SCART/Composite, живой экран VMU LCD |
| **Sega VMU** | `.vms`, `.bin`, `.vmu`, `.dci` | `vmu_bios.bin` / `svmu.zip`; автономное ядро Sanyo LC86K (`48x32`) для мини-игр |
| **Sega Naomi** | `.zip`, `.7z`, `.lst`, `.chd` | `dc/naomi.zip`; аркадное железо NAOMI, кнопки JVS Coin / Test / Service |
| **Sega Naomi 2** | `.zip`, `.7z`, `.chd` | `dc/naomi2.zip`; двухпроцессорная SH4 аркадная платформа NAOMI 2 |
| **Sammy Atomiswave** | `.zip`, `.7z`, `.lst` | `dc/awbios.zip`; аркадное железо Atomiswave |
| **Sega Hikaru** | `.zip`, `.7z` | `dc/hikaru.zip`; выделенный мост `storm_hikaru_bridge` и диспетчеризация JVS |
| **Sega System SP** | `.zip`, `.7z`, `.chd` | `dc/segasp.zip`; аркадная плата System SP / Aurora |

Файлы BIOS размещаются в каталоге `assets/bios/` на Android и Windows.

---

## Ключевые особенности и архитектура

### 1. Нативное ядро `storm_dream_core`
- **Единый стек эмуляции**: интеграция **Flycast** (`flycast_libretro`, GPLv2), автономного ядра **Sanyo LC86K VMU** (`storm_vmu_core`), моста **Hikaru** (`storm_hikaru_bridge`) и декодера образов **libchdr** (BSD-3-Clause).
- **Графика и апскейлинг**: рендереры Vulkan и OpenGL ES 3.0 / OpenGL, **6-уровневый AMD FSR 3.1** (по умолчанию Quality 80%), widescreen hack, попиксельная сортировка прозрачности и шейдеры RetroArch (`librashader`).
- **Аудио и оптимизация**: двухступенчатая стереопанорама Dual-Stage с кэшированием `std::exp`, **Google Oboe** (Android), выравнивание `alignas(64)`, W^X JIT и релизные оптимизации `-O3` / `/O2 /Gy /OPT:REF /OPT:ICF`.

### 2. Управление, 70 3D-скинов и онлайн-экосистема
- **Полный набор контроллеров**: геймпад Dreamcast (аналоговый стик, крестовина, A/B/X/Y, L/R + VMU LCD PiP), портативная раскладка VMU (`48x32`), 6-кнопочная аркадная панель NAOMI / Atomiswave / Hikaru / System SP + Coin / Test / Service.
- **70 аутентичных 3D-скинов** (по 10 для каждой из 7 платформ), **4 режима мультиплеера**, **RetroAchievements** (Softcore / Hardcore), каталог **STORM GAMES WORLD** и 100% перевод на 12 языков (`ru`, `en`, `de`, `fr`, `es`, `it`, `pt`, `ja`, `zh`, `ko`, `hi`, `id`).

---

## Релиз 1.3.9

| Файл релиза | Назначение | Ключевые возможности |
| --- | --- | --- |
| `STORM_DREAM_1.3.9.apk` | Подписанная сборка для Android 8.0+ (`arm64-v8a`) | Ядро `storm_dream_core` (Flycast + VMU + Hikaru), AMD FSR 3.1, 70 3D-скинов, 4 режима мультиплеера, RetroAchievements, Block 24 (316 правил EQ8 Ultra) и 12 языков |
| `STORM_DREAM_1.3.9_Windows.zip` | Портативная сборка для Windows 10/11 (x64) | Автономный `STORM DREAM.exe` + `storm_dream_core.dll`, полные настройки видео/шейдеров/Dual-Stage DSP, ТВ-калибровка и живой фон, каталог **STORM GAMES WORLD** |
| `STORM_DREAM_1.3.9_Setup.exe` | Установщик для Windows 10/11 (x64) | Эталонный `STORM INSTALLER` (12 языков, 9 тем, 13 акцентов, Standard/Portable, Drag-and-Drop, подпись `STORM TEAM`) и чистое удаление |

---

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)
1. Запустите **STORM DREAM** и добавьте папки с образами в **«Настройки -> Библиотека, обложки и бейджи -> Папки с ROM»** или загрузите игру через каталог **STORM GAMES WORLD**.
2. Включите нужный режим вывода (**Vulkan** / **OpenGL ES**), уровень **AMD FSR 3.1**, 3D-скин и параметры VMU LCD в настройках или в меню паузы.
3. Для аркадных платформ (Naomi, Naomi 2, Atomiswave, Hikaru, System SP) назначьте клавиши **Coin / Test / Service** в настройках управления.

### Горячие клавиши (Windows)
- **Управление**: Стрелки / `WASD` (D-Pad / стик), `Z` / `J` (B), `X` / `K` (A), `C` / `L` (Y), `V` / `I` (X), `A` / `Q` (L), `S` / `E` (R), `Enter` (Start), поддержка геймпадов **XInput**.
- **`Ctrl+K`** - Быстрый поиск и запуск игры
- **`Esc`** - Открыть / закрыть меню паузы
- **`F5` / `F8`** - Быстрое сохранение / Быстрая загрузка
- **`Space`** - Ускорение эмуляции (Fast-Forward)
- **`F11`** - Полноэкранный режим
- **`F12`** - Сохранить скриншот в PNG (`%APPDATA%\STORM_DREAM\screenshots`)

---

## Сборка из исходного кода

### Требования (Android)
- **JDK**: 21
- **Android SDK**: Platform 36 (`compileSdk = 36`, `minSdk = 26`)
- **Android NDK**: `28.0.13004108`
- **CMake**: `3.22.1+` + **Ninja**

### Требования (Windows x64)
- **Visual Studio 2022 / Insiders (MSVC)** + **CMake** + **Ninja** + **Windows SDK 10.0** (для `storm_dream_core.dll`)
- **.NET 10 SDK** (`10.0+`) (для клиента Avalonia UI и установщика)

### Команды сборки
```bash
git clone https://github.com/ReiKatari/STORM_DREAM.git
cd STORM_DREAM

# 1. Нативное ядро (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia)
dotnet publish windows/src/StormDream.Desktop/StormDream.Desktop.csproj -c Release -r win-x64 --self-contained true -m:4

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=3 -Dorg.gradle.priority=low
```
Готовые артефакты релиза сохраняются в папку `releases/`:
- `releases/STORM_DREAM_1.3.9.apk`
- `releases/STORM_DREAM_1.3.9_Windows.zip`
- `releases/STORM_DREAM_1.3.9_Setup.exe`

---

## Благодарности и открытые проекты (Credits)

Проект **STORM DREAM** создан благодаря ценному вкладу тестировщиков и выдающейся работе авторов открытых проектов:

- **[master1274 (4PDA)](https://4pda.to/forum/index.php?showuser=5042804)** - особая благодарность за тестирование, подробные отчёты об ошибках и предложения по улучшению интерфейса и производительности.
- **[Flycast](https://github.com/flyinghead/flycast)** (**flyinghead** и участники проекта) - высокоточное ядро эмуляции Sega Dreamcast, NAOMI, NAOMI 2, Atomiswave и System SP (лицензия GPLv2).
- **Документация Sanyo LC86K** - открытые спецификации системы команд и регистров для автономной эмуляции Sega VMU.
- **[libchdr](https://github.com/rtissera/libchdr)** и **[libretro API](https://github.com/libretro/libretro-common)** - чтение сжатых образов CHD (BSD-3-Clause) и единый интерфейс ядра (MIT).
- **[AMD FidelityFX Super Resolution 3.1 (FSR 3.1)](https://github.com/GPUOpen-Effects/FidelityFX-SDK)** - пространственно-временное масштабирование и повышение резкости (MIT).
- **[librashader](https://github.com/SnowflakePowered/librashader)** (**Ronny Chan / SnowflakePowered**) - кросс-API движок шейдеров RetroArch `.slangp` (MPL-2.0 / GPL-3.0).
- **[RetroAchievements / rcheevos](https://github.com/RetroAchievements/rcheevos)** (**Jamiras** и сообщество RetroAchievements) - официальная C-библиотека достижений, таблиц лидеров, Rich Presence и режима **Hardcore** (MIT).
- **[Google Oboe](https://github.com/google/oboe)** - библиотека низколатентного вывода аудио AAudio / OpenSL ES для Android (Apache-2.0).
- **[WatermelonDS](https://github.com/SapphireRhodonite/WatermelonDS)** (**SapphireRhodonite**) - референс визуальной дизайн-системы, структуры настроек, меню паузы, процедурных 3D-скинов и двойного зеркала обновлений.
- **[Avalonia UI](https://avaloniaui.net/)**, **[SkiaSharp](https://github.com/mono/SkiaSharp)**, **Jetpack Compose**, **Coil**, **zlib / 7-Zip SDK** и **[Libretro Thumbnails](https://github.com/libretro-thumbnails)** - UI-фреймворки, графика, архивы и база обложек игр.

---

## Лицензия, конфиденциальность и раскрытие монетизации

- **Монетизация:** STORM DREAM полностью бесплатен и распространяется с открытым исходным кодом без платных версий, встроенных покупок, подписок, рекламы и телеметрии.
- **Политика конфиденциальности:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) (ноль телеметрии, хранение только локальных файлов и токена RetroAchievements при явном входе).
- **Сторонние лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) (полный перечень лицензий Flycast, libchdr, libretro API, rcheevos, AMD FSR 3.1, librashader, Google Oboe, Avalonia UI, SkiaSharp и библиотек Android).
