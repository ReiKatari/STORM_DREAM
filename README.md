<p align="center"><img src="logo.png" width="220" alt="STORM DREAM Logo" /></p>
<h1 align="center">STORM DREAM</h1>
<img src="https://img.shields.io/badge/Platform-Dreamcast%20%7C%20VMU%20%7C%20NAOMI%20%7C%20Atomiswave-00E5FF?style=flat-square" alt="Platform Dreamcast VMU NAOMI Atomiswave" />
<img src="https://img.shields.io/badge/Core-Flycast%20%7C%20Sanyo%20LC86K%20%7C%20Hikaru-7C3AED?style=flat-square" alt="Core Flycast Sanyo LC86K Hikaru" />
<img src="https://img.shields.io/badge/Android-Kotlin%20%7C%20Jetpack%20Compose%20%7C%20ARM64-3DDC84?style=flat-square" alt="Android Kotlin Jetpack Compose ARM64" />
<img src="https://img.shields.io/badge/Desktop-.NET%2010%20%7C%20Avalonia%20UI%20%7C%20SkiaSharp-8B5CF6?style=flat-square" alt="Desktop .NET 10 Avalonia UI SkiaSharp" />
<img src="https://img.shields.io/badge/Graphics-Vulkan%20%7C%20GLES%203.0%20%7C%20AMD%20FSR%203.1-F97316?style=flat-square" alt="Graphics Vulkan GLES 3.0 AMD FSR 3.1" />
<img src="https://img.shields.io/badge/License-GPL--2.0-22C55E?style=flat-square" alt="License GPL-2.0" />

> Флагманский кроссплатформенный эмулятор Sega Dreamcast, VMU, Naomi, Naomi 2, Atomiswave, Hikaru и System SP для Android и Windows x64 на базе STORM CORE (Flycast) с AMD FSR 3.1, 70 3D-скинами, живым экраном VMU LCD и 4 режимами мультиплеера.

**Версия:** `1.3.12` | **GitHub:** [STORM_DREAM](https://github.com/ReiKatari/STORM_DREAM) | **Релизы:** [Релиз 1.3.12](https://github.com/ReiKatari/STORM_DREAM/releases/tag/1.3.12) | **STORM GAMES WORLD:** [Страница программы](https://stormgamesworld.ru/programs?repo=STORM_DREAM) | **Конфиденциальность:** [PRIVACY_POLICY.md](PRIVACY_POLICY.md) | **Лицензии:** [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

## О проекте

**STORM DREAM** - это современный 100% бесплатный эмулятор с открытым исходным кодом (без рекламы, подписок и телеметрии) для **Sega Dreamcast**, **Sega VMU**, **Sega Naomi**, **Sega Naomi 2**, **Sammy Atomiswave**, **Sega Hikaru** и **Sega System SP** на **Android 8.0+ (API 26+)** и **Windows 10/11 (x64)**.

Приложение открывается в полноэкранном режиме без системных панелей, объединяет **Flycast**, автономное ядро мини-игр **Sanyo LC86K VMU** и мост **Hikaru** внутри единого нативного ядра **STORM CORE** с ускорителем **STORM COMPILER**, поддерживает **6-уровневый AMD FSR 3.1**, шейдеры RetroArch (`librashader`), **70 аутентичных 3D-скинов**, 4 режима мультиплеера и 12 языков.

## Технологический стек

- **Ядро и компилятор**: C/C++20, Flycast (flycast_libretro), Sanyo LC86K VMU, storm_hikaru_bridge, STORM COMPILER (W^X JIT, AVX2, ARM64 NEON)
- **Android**: Kotlin, Jetpack Compose, Android NDK 28, Google Oboe, Coil
- **Windows x64**: .NET 10, Avalonia UI, SkiaSharp, WinMM Audio, STORM INSTALLER
- **Графика и шейдеры**: Vulkan, OpenGL ES 3.0, AMD FSR 3.1, librashader (.slangp)
- **Онлайн и форматы**: RetroAchievements (rcheevos), 4-Mode Netplay, libchdr (CHD), zlib, 7-Zip SDK, Libretro Thumbnails
- **Сборка и качество**: CMake, Ninja, Gradle, MSVC, 317 правил EQ8 Ultra (E001-E317)

## Поддерживаемые платформы и форматы

| Платформа | Расширения | BIOS и особенности |
| --- | --- | --- |
| **Sega Dreamcast** | `.cdi`, `.chd`, `.gdi`, `.cue`, `.m3u` | `dc/dc_boot.bin`, `dc/dc_flash.bin`; мультидиск M3U, VGA/SCART/Composite, живой VMU LCD |
| **Sega VMU** | `.vms`, `.bin`, `.vmu`, `.dci` | `vmu_bios.bin` / `svmu.zip`; автономное ядро Sanyo LC86K (`48x32`) |
| **Sega Naomi** | `.zip`, `.7z`, `.lst`, `.chd` | `dc/naomi.zip`; аркадные кнопки JVS Coin / Test / Service |
| **Sega Naomi 2** | `.zip`, `.7z`, `.chd` | `dc/naomi2.zip`; двухпроцессорная SH4 аркадная платформа |
| **Sammy Atomiswave** | `.zip`, `.7z`, `.lst` | `dc/awbios.zip`; аркадная платформа Atomiswave |
| **Sega Hikaru** | `.zip`, `.7z` | `dc/hikaru.zip`; мост `storm_hikaru_bridge` и диспетчеризация JVS |
| **Sega System SP** | `.zip`, `.7z`, `.chd` | `dc/segasp.zip`; аркадная плата System SP / Aurora |

| Файл релиза | Платформа | Описание |
| --- | --- | --- |
| `STORM_DREAM_1.3.12.apk` | Android 8.0+ (`arm64-v8a`) | Подписанный APK с ядром Flycast + VMU + Hikaru, `/storage/emulated/0/STORM DREAM/` и 12 языками |
| `STORM_DREAM_1.3.12_Windows.zip` | Windows 10/11 (x64) | Портативная сборка `STORM DREAM.exe` + `storm_dream_core.dll` |
| `STORM_DREAM_1.3.12_Setup.exe` | Windows 10/11 (x64) | Установщик `STORM INSTALLER` с подписью `STORM TEAM` и чистым удалением |

## Ключевые возможности

- **Ядро STORM CORE и STORM COMPILER**: нативный стек `storm_dream_core` (Flycast + Sanyo LC86K VMU + Hikaru bridge), декодер образов **libchdr**, выравнивание `alignas(64)`, отсутствие атомарной конкуренции в `FastMemCache`, W^X JIT и флаги `-O3` / `/O2 /Gy /OPT:REF /OPT:ICF`.
- **Графика, AMD FSR 3.1 и шейдеры**: Vulkan и OpenGL ES 3.0, **6-уровневый AMD FSR 3.1** (по умолчанию Quality 80%), widescreen hack, попиксельная сортировка прозрачности, шейдеры RetroArch `.slangp` (`librashader`) и 7 аутентичных калибровочных ТВ-таблиц с живым фоном.
- **70 аутентичных 3D-скинов и контроллеры**: по 10 3D-корпусов для каждой из 7 платформ, геймпад Dreamcast с живым экраном VMU LCD PiP, портативная раскладка VMU `48x32`, 6-кнопочная аркадная панель с Coin / Test / Service и геометрия кнопок без наложений (`OverlayGeometryBoundsTest`).
- **Быстрое сохранение/загрузка и перемотка**: мгновенные слоты (`F5` / `F8`), автосохранение, перемотка времени назад (Rewind) и строгие ограничения режима RetroAchievements **Hardcore**.
- **Аудио DSP, мультиплеер и RA**: Google Oboe (Android) и WinMM (Windows), двухступенчатая стереопанорама Dual-Stage (якорь баса 140 Гц, псевдостерео >220 Гц, лимитер 0.85, кэш `std::exp`), 4 режима мультиплеера и достижения RetroAchievements (Softcore / Hardcore).
- **Единая папка хранения `/storage/emulated/0/STORM DREAM/` (E317)**: при наличии разрешения доступа к файлам создаются все 13 стандартных подпапок (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) с безопасным односторонним копированием существующих данных и откатом к Scoped Storage; драйверы Vulkan `.so` остаются в `filesDir/vulkan_drivers`.
- **Каталог SGW и 12 языков**: проверка `md5`, `crc`, `fileSizeBytes` и `chdSha1`, приоритет `/dl/<releaseId>`, безопасный диалог разрешений Android 13+, адаптивные `FlowRow`-раскладки и полная локализация на 12 языков (`ru`, `en`, `de`, `fr`, `es`, `it`, `pt`, `ja`, `zh`, `ko`, `hi`, `id`).

## Инструкция по использованию и горячие клавиши

### Быстрый старт (Android и Windows)
1. Поместите нужные BIOS в каталог `bios` (комплектные архивы находятся в `assets/bios/`), запустите **STORM DREAM** и добавьте папки с образами в **«Настройки -> Библиотека, обложки и бейджи -> Папки с ROM»** или загрузите игру через **STORM GAMES WORLD**.
2. Выберите рендерер (**Vulkan** / **OpenGL ES**), уровень **AMD FSR 3.1**, 3D-скин и положение экрана VMU LCD в настройках или в меню паузы.
3. Для аркадных платформ (Naomi, Naomi 2, Atomiswave, Hikaru, System SP) назначьте кнопки **Coin / Test / Service** в настройках управления.

### Горячие клавиши (Windows)
- **Управление**: Стрелки / `WASD` (D-Pad / стик), `Z` / `J` (B), `X` / `K` (A), `C` / `L` (Y), `V` / `I` (X), `A` / `Q` (L), `S` / `E` (R), `Enter` (Start), геймпады **XInput**.
- **`Ctrl+K`** - Быстрый поиск и запуск игры
- **`Esc`** - Открыть / закрыть меню паузы
- **`F5` / `F8`** - Быстрое сохранение / Быстрая загрузка
- **`Space`** - Ускорение эмуляции (Fast-Forward)
- **`F11`** - Полноэкранный режим
- **`F12`** - Сохранить скриншот в PNG (`%APPDATA%\STORM_DREAM\screenshots`)

## Сборка из исходного кода

### Требования
- **Android**: JDK 21, Android SDK Platform 36 (`compileSdk = 36`, `minSdk = 26`), Android NDK `28.0.13004108`, CMake `3.22.1+`, Ninja.
- **Windows x64**: Visual Studio 2022 / Insiders (MSVC), CMake, Ninja, Windows SDK 10.0, .NET 10 SDK (`10.0+`).

### Команды сборки
```bash
git clone https://github.com/ReiKatari/STORM_DREAM.git
cd STORM_DREAM

# 1. Нативное ядро (Windows x64, низконагруженная сборка)
cmake -S core -B core/build_win -G Ninja -DCMAKE_BUILD_TYPE=Release
cmake --build core/build_win --parallel 4
./core/build_win/core_smoke_test.exe

# 2. Клиент Windows x64 (.NET 10 + Avalonia)
dotnet publish windows/src/StormDream.Desktop/StormDream.Desktop.csproj -c Release -r win-x64 --self-contained true -m:2

# 3. Релизная сборка Android APK (низконагруженная сборка)
./gradlew :app:assembleRelease --max-workers=2 -Dorg.gradle.priority=low
```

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

## Лицензия, конфиденциальность и информация о бесплатности

**STORM DREAM** полностью бесплатен и распространяется с открытым исходным кодом (**GPL-2.0**): **0** рекламы, **0** платных версий и подписок, **0** встроенных покупок и **0** телеметрии. Подробные условия и перечень компонентов доступны в файлах [PRIVACY_POLICY.md](PRIVACY_POLICY.md), [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) и на портале [stormgamesworld.ru](https://stormgamesworld.ru/programs?repo=STORM_DREAM).
