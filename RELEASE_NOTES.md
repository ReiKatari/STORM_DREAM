# STORM DREAM 1.1.0

## Русский (RU)
- **Vulkan 1.0 и поддержка драйвера MaliSX2 0.7.0:** снижено минимальное требование Vulkan с 1.1 до 1.0 для старых устройств и внедрена полная поддержка драйвера `bmdhacks/malisx2` 0.7.0 (включая GPU Mali 5-го поколения и Android 9+).
- **Гибкая настройка управления и оверлеев:** расширены настройки оверлея (иконки, цветовые акценты, стили стиков и кнопок) и исправлено срабатывание анимации левого стика при нажатии на крестовину.
- **Оптимизация и исправления платформы:** встроено нативное ядро Sega Hikaru (`odin-libretro` ARM64 GLES 3.2), исправлен шаг строк LCD Sega VMU и добавлена синхронизация сохранений VMU <-> Dreamcast, разделены списки `Naomi` и `Naomi 2`, ускорена загрузка GD-ROM.

## English (EN)
- **Vulkan 1.0 & MaliSX2 0.7.0 Driver Support:** lowered minimum Vulkan requirement from 1.1 to 1.0 for older devices and integrated full `bmdhacks/malisx2` 0.7.0 driver support (including 5th-gen Mali GPUs and Android 9+).
- **Flexible Controls & Overlay Customization:** expanded touch overlay customization (icons, accent colors, stick and button styles) and fixed D-Pad presses triggering left stick animation.
- **Platform Optimizations & Fixes:** integrated the native Sega Hikaru core (`odin-libretro` ARM64 GLES 3.2), fixed Sega VMU LCD row stride and added VMU <-> Dreamcast save sync, split `Naomi` and `Naomi 2` game lists, and accelerated GD-ROM loading.

## Español (ES)
- **STORM DREAM 1.1.0:** Soporte completo de Vulkan 1.0 y controlador `bmdhacks/malisx2` 0.7.0, personalizacion flexible de controles y superposiciones, ademas de mejoras de rendimiento y estabilidad de plataforma.

## Français (FR)
- **STORM DREAM 1.1.0:** Prise en charge de Vulkan 1.0 et du pilote `bmdhacks/malisx2` 0.7.0, personnalisation avancee des commandes tactiles, ainsi que des optimisations de performances et correctifs de plateforme.

## Deutsch (DE)
- **STORM DREAM 1.1.0:** Volle Vulkan-1.0-Unterstuetzung und `bmdhacks/malisx2` 0.7.0 Treiberintegration, flexible Overlay- und Steuerungsanpassung sowie Plattform-Optimierungen und Fehlerbehebungen.

## Italiano (IT)
- **STORM DREAM 1.1.0:** Supporto completo Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizzazione avanzata dei controlli e degli overlay, insieme a miglioramenti di prestazioni e stabilita.

## Português (PT-BR)
- **STORM DREAM 1.1.0:** Suporte a Vulkan 1.0 e driver `bmdhacks/malisx2` 0.7.0, personalizacao flexivel de controles e overlays, alem de otimizacoes de desempenho e correcoes de plataforma.

## Bahasa Indonesia (ID)
- **STORM DREAM 1.1.0:** Dukungan penuh Vulkan 1.0 dan driver `bmdhacks/malisx2` 0.7.0, kustomisasi kontrol dan overlay yang fleksibel, serta optimasi performa dan perbaikan platform.

## 日本語 (JA)
- **STORM DREAM 1.1.0:** Vulkan 1.0対応および `bmdhacks/malisx2` 0.7.0 ドライバー統合、柔軟なオーバーレイ・操作カスタマイズ、プラットフォーム最適化と不具合修正を実施しました。

## 한국어 (KO)
- **STORM DREAM 1.1.0:** Vulkan 1.0 지원 및 `bmdhacks/malisx2` 0.7.0 드라이버 통합, 유연한 오버레이 및 컨트롤 사용자 지정, 플랫폼 성능 최적화와 오류 수정을 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM DREAM 1.1.0:** 完整支持 Vulkan 1.0 与 `bmdhacks/malisx2` 0.7.0 驱动，新增灵活的触控覆盖层与按键定制，并进行平台性能优化与问题修复。

## हिन्दी (HI)
- **STORM DREAM 1.1.0:** Vulkan 1.0 और `bmdhacks/malisx2` 0.7.0 ड्राइवर समर्थन, लचीला कंट्रोल व ओवरले कस्टमाइजेशन, तथा प्लेटफॉर्म प्रदर्शन अनुकूलन और बग सुधार शामिल किए गए हैं।

---

# STORM DREAM 1.0.1

## English (en)
- Fixed Dreamcast / Arcade BIOS root path resolution (`/dc/dc/` bug) across Android, Windows, and C++ core, bundled complete MAME arcade BIOS sets (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`) plus `vmu_bios.bin` and `dc_nvmem.bin`.
- Upgraded OpenGL / GLES host with `clear_current()`, Android GLES 3.2 -> 3.1 -> 3.0 fallback, deferred `context_reset()` on the emulation thread, clean `libretro` unload between games, and dynamic FBO resolution scaling.
- Fixed 7-platform auto-discovery, arcade multi-ROM `.zip` loading without breaking `.bin` extraction, case-insensitive `.VMS`/`.zip` VMU routing, and added an interactive SH-4/BIOS/JVS telemetry frame renderer in `StormHikaruBridge`.
- Upgraded virtual & physical gamepad overlays for Dreamcast (analog stick + D-Pad, A/B/X/Y, L/R, START, DISC), 6-button Arcade (A/B/C/X/Y/Z, COIN, 1P, TEST, SVC), and VMU (D-Pad, A/B, MODE, SLEEP).
- Added compact `RA` badges, SGW "All" / "Все" default filter tab, bundled `boxart_index/` across Dreamcast, Naomi, Naomi 2, Atomiswave, and MAME, and cleaned up localization strings.

## Русский (ru)
- Исправлена ошибка двойного пути BIOS (`/dc/dc/`) на Android, Windows и в нативном ядре C++; обновлены полные наборы BIOS MAME (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` и `dc_nvmem.bin`.
- Обновлен OpenGL/GLES рендер ядра: добавлен `clear_current()`, fallback GLES 3.2 -> 3.1 -> 3.0, перенос `context_reset()` на поток эмуляции, чистая выгрузка `libretro` при смене игры и динамическое масштабирование FBO.
- Исправлено автосканирование всех 7 папок платформ, запуск аркадных `.zip` без извлечения одиночных `.bin`, маршрутизация `.VMS` и VMU внутри `.zip`, а также добавлен интерактивный вывод телеметрии SH-4/BIOS/JVS в `StormHikaruBridge`.
- Полностью обновлены экранные и физические раскладки геймпада для Dreamcast (стик + крестовина, A/B/X/Y, L/R, START, DISC), 6-кнопочных аркад (A/B/C/X/Y/Z, COIN, 1P, TEST, SVC) и VMU (крестовина, A/B, MODE, SLEEP).
- Добавлен компактный значок `RA`, вкладка фильтра "Все" в каталоге SGW по умолчанию, локальные индексы обложек `boxart_index/` и очищены строки локализации.

## Español (es)
- Corregida la ruta raiz de BIOS (`/dc/dc/`) en Android, Windows y el nucleo C++; incluidos los BIOS completos de MAME (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` y `dc_nvmem.bin`.
- Actualizado el host OpenGL/GLES con `clear_current()`, respaldo GLES 3.2 -> 3.1 -> 3.0, `context_reset()` en el hilo de emulacion y escalado dinamico de FBO.
- Corregido el escaneo de las 7 plataformas, carga de `.zip` arcade multi-ROM, soporte `.VMS`/VMU en `.zip` y puente interactivo SH-4/JVS para Sega Hikaru.
- Controles completos para Dreamcast (stick analogico + cruceta, A/B/X/Y, L/R, START, DISC), Arcade de 6 botones (A/B/C/X/Y/Z, COIN, 1P, TEST, SVC) y VMU.
- Insignia compacta `RA`, filtro predeterminado "All" en SGW, indice de caratulas `boxart_index/` y textos actualizados.

## Français (fr)
- Correction du chemin racine BIOS (`/dc/dc/`) sur Android, Windows et C++, avec jeux BIOS MAME complets (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` et `dc_nvmem.bin`.
- Mise a niveau OpenGL/GLES avec `clear_current()`, repli GLES 3.2 -> 3.1 -> 3.0, `context_reset()` sur le thread d'emulation et mise a l'echelle FBO dynamique.
- Decouverte automatique des 7 plateformes, chargement intact des archives `.zip` arcade, routage `.VMS`/VMU en `.zip` et rendu interactif SH-4/JVS pour Sega Hikaru.
- Manettes completes Dreamcast (stick + croix, A/B/X/Y, L/R, START, DISC), Arcade 6 boutons (A/B/C/X/Y/Z, COIN, 1P, TEST, SVC) et VMU.
- Badge compact `RA`, filtre SGW "All" par defaut, index `boxart_index/` et chaines nettoyees.

## Deutsch (de)
- Doppelpfad-Fehler (`/dc/dc/`) fur BIOS unter Android, Windows und C++ behoben; vollstandige MAME-BIOS-Sets (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` und `dc_nvmem.bin` gebundelt.
- OpenGL/GLES-Host mit `clear_current()`, GLES 3.2 -> 3.1 -> 3.0 Fallback, `context_reset()` im Emulationsthread und dynamischer FBO-Skalierung verbessert.
- Automatische Erkennung aller 7 Plattformen, fehlerfreies Laden von Arcade-Multi-ROM-`.zip`, `.VMS`/`.zip` VMU-Routing und interaktive SH-4/JVS-Vorschau in `StormHikaruBridge`.
- Vollstandige Dreamcast-, 6-Tasten-Arcade- und VMU-Steuerung sowie kompaktes `RA`-Badge, SGW-"All"-Filter und `boxart_index/`.

## Italiano (it)
- Risolto il bug del percorso BIOS (`/dc/dc/`) su Android, Windows e C++; inclusi set BIOS MAME completi (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` e `dc_nvmem.bin`.
- Aggiornato OpenGL/GLES con `clear_current()`, fallback GLES 3.2 -> 3.1 -> 3.0, `context_reset()` sul thread di emulazione e FBO dinamico.
- Scansione automatica di tutte e 7 le piattaforme, caricamento `.zip` arcade multi-ROM, supporto `.VMS`/VMU in `.zip` e telemetria SH-4/JVS in `StormHikaruBridge`.
- Overlay completi Dreamcast, Arcade a 6 pulsanti e VMU, badge compatto `RA`, filtro predefinito SGW "All" e indice copertine `boxart_index/`.

## Português (pt)
- Corrigido erro de caminho BIOS (`/dc/dc/`) no Android, Windows e C++; adicionados pacotes BIOS MAME completos (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` e `dc_nvmem.bin`.
- OpenGL/GLES aprimorado com `clear_current()`, fallback GLES 3.2 -> 3.1 -> 3.0, `context_reset()` na thread de emulacao e FBO dinamico.
- Descoberta das 7 plataformas, carregamento de `.zip` arcade multi-ROM, roteamento `.VMS`/VMU em `.zip` e ponte SH-4/JVS interativa para Sega Hikaru.
- Controles completos para Dreamcast, Arcade 6 botoes e VMU, emblema compacto `RA`, filtro SGW "All" e indice `boxart_index/`.

## Bahasa Indonesia (id)
- Memperbaiki bug jalur BIOS (`/dc/dc/`) di Android, Windows, dan C++; menyertakan set BIOS MAME lengkap (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin`, dan `dc_nvmem.bin`.
- Meningkatkan host OpenGL/GLES dengan `clear_current()`, fallback GLES 3.2 -> 3.1 -> 3.0, `context_reset()` di thread emulasi, dan penskalaan FBO dinamis.
- Deteksi 7 platform, pemuatan `.zip` arkade multi-ROM, perutean `.VMS`/VMU dalam `.zip`, dan jembatan SH-4/JVS interaktif untuk Sega Hikaru.
- Kontrol penuh Dreamcast, Arkade 6-tombol, dan VMU, lencana ringkas `RA`, filter SGW "All", serta indeks sampul `boxart_index/`.

## 日本語 (ja)
- Android、Windows、C++ コアの BIOS パス二重化不具合 (`/dc/dc/`) を修正し、完全な MAME アーケード BIOS (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`)、`vmu_bios.bin`、`dc_nvmem.bin` を同梱しました。
- OpenGL/GLES ホストに `clear_current()`、GLES 3.2 -> 3.1 -> 3.0 フォールバック、エミュレーションスレッドでの `context_reset()` 遅延実行、動的 FBO スケーリングを実装しました。
- 7 プラットフォームの自動検出、アーケード用マルチ ROM `.zip` の直接読み込み、`.VMS`/`.zip` 内 VMU 判定、`StormHikaruBridge` による SH-4/JVS テレメトリ表示を修正しました。
- Dreamcast、6 ボタンアーケード、VMU の各種コントローラ、コンパクトな `RA` バッジ、SGW デフォルト「All」タブ、`boxart_index/` を整備しました。

## 한국어 (ko)
- Android, Windows 및 C++ 코어의 BIOS 경로 중복 버그(`/dc/dc/`)를 수정하고 완전한 MAME 아케이드 BIOS(`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin`, `dc_nvmem.bin`을 포함했습니다.
- OpenGL/GLES 호스트에 `clear_current()`, GLES 3.2 -> 3.1 -> 3.0 폴백, 에뮬레이션 스레드 `context_reset()` 지연 호출 및 동적 FBO 스케일링을 적용했습니다.
- 7개 플랫폼 자동 탐색, 아케이드 멀티 ROM `.zip` 직접 로드, `.VMS`/`.zip` 내부 VMU 라우팅 및 `StormHikaruBridge` SH-4/JVS 텔레메트리 프레임을 추가했습니다.
- Dreamcast, 6버튼 아케이드 및 VMU 패드 레이아웃, 축약 `RA` 배지, SGW 기본 "All" 필터 및 `boxart_index/`를 업데이트했습니다.

## 中文 (zh)
- 修复了 Android、Windows 与 C++ 核心中的 BIOS 路径重复问题 (`/dc/dc/`)，内置完整 MAME 街机 BIOS (`naomi.zip`、`naomi2.zip`、`hikaru.zip`、`segasp.zip`、`awbios.zip`)、`vmu_bios.bin` 与 `dc_nvmem.bin`。
- 升级 OpenGL/GLES 宿主：新增 `clear_current()`、GLES 3.2 -> 3.1 -> 3.0 回退、仿真线程延迟 `context_reset()`、切换游戏干净卸载 `libretro` 以及动态 FBO 分辨率缩放。
- 修复 7 大平台自动扫描、街机多 ROM `.zip` 完整加载、`.VMS` 及 `.zip` 内 VMU 路由，并在 `StormHikaruBridge` 中实现交互式 SH-4/JVS 遥测画面。
- 完善 Dreamcast、6 键街机与 VMU 虚拟/实体手柄布局，启用紧凑 `RA` 徽章、SGW 默认 "All" 筛选以及 `boxart_index/` 封面索引。

## हिन्दी (hi)
- Android, Windows और C++ कोर में BIOS पथ बग (`/dc/dc/`) को ठीक किया गया और पूर्ण MAME आर्केड BIOS (`naomi.zip`, `naomi2.zip`, `hikaru.zip`, `segasp.zip`, `awbios.zip`), `vmu_bios.bin` और `dc_nvmem.bin` जोड़े गए।
- `clear_current()`, GLES 3.2 -> 3.1 -> 3.0 फॉलबैक, एमुलेशन थ्रेड पर `context_reset()` और डायनामिक FBO स्केलिंग के साथ OpenGL/GLES होस्ट अपग्रेड किया गया।
- सभी 7 प्लेटफ़ॉर्म की ऑटो-खोज, मल्टी-ROM आर्केड `.zip` लोडिंग, `.VMS`/`.zip` VMU रूटिंग और `StormHikaruBridge` में इंटरैक्टिव SH-4/JVS टेलीमेट्री फ़्रेम जोड़े गए।
- Dreamcast, 6-बटन आर्केड और VMU गेमपैड ओवरले, कॉम्पैक्ट `RA` बैज, SGW "All" फ़िल्टर और `boxart_index/` अपडेट किए गए।
