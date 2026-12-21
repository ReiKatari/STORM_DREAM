# STORM DREAM 1.3.7

## 1.3.9

### Русский (ru)
- **Единая папка в памяти устройства `/storage/emulated/0/STORM DREAM/` (E317, 317 правил):** при наличии разрешения доступа к файлам создаются все стандартные подпапки (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) с безопасным односторонним копированием существующих данных из кэша приложения и полным откатом к Scoped Storage при отказе.
- Асинхронная инициализация выполняется в `Dispatchers.IO` при запуске и возврате на главный экран без блокировки UI; извлечение нативных `.so`-драйверов Vulkan остаётся в `filesDir/vulkan_drivers`.

### English (en)
- **Unified internal storage folder `/storage/emulated/0/STORM DREAM/` (E317, 317 rules):** creates all standard subfolders (`bios`, `saves`, `states`, `cheats`, `covers`, `screenshots`, `shaders`, `bezels`, `roms`, `logs`, `settings`, `drivers`, `cache`) when storage permission is granted, safely copies existing data one-way, and falls back to Scoped Storage when denied.
- Runs asynchronously on `Dispatchers.IO` on startup and resume with zero UI blocking; Vulkan `.so` driver extraction stays inside `filesDir/vulkan_drivers`.

### Español (es)
- **STORM DREAM 1.3.9:** Carpeta unificada `/storage/emulated/0/STORM DREAM/` (E317, 317 reglas) con subcarpetas estandar, migracion segura unidireccional y respaldo Scoped Storage.

### Français (fr)
- **STORM DREAM 1.3.9 :** Dossier unifie `/storage/emulated/0/STORM DREAM/` (E317, 317 regles) avec sous-dossiers standard, copie sure a sens unique et repli Scoped Storage.

### Deutsch (de)
- **STORM DREAM 1.3.9:** Einheitlicher Ordner `/storage/emulated/0/STORM DREAM/` (E317, 317 Regeln) mit Standard-Unterordnern, sicherer Einweg-Migration und Scoped-Storage-Fallback.

### Italiano (it)
- **STORM DREAM 1.3.9:** Cartella unificata `/storage/emulated/0/STORM DREAM/` (E317, 317 regole) con sottocartelle standard, copia sicura unidirezionale e fallback Scoped Storage.

### Português (pt)
- **STORM DREAM 1.3.9:** Pasta unificada `/storage/emulated/0/STORM DREAM/` (E317, 317 regras) com subpastas padrao, copia segura unidirecional e fallback Scoped Storage.

### Bahasa Indonesia (id)
- **STORM DREAM 1.3.9:** Folder terpadu `/storage/emulated/0/STORM DREAM/` (E317, 317 aturan) dengan subfolder standar, migrasi satu arah aman, dan fallback Scoped Storage.

### 日本語 (ja)
- **STORM DREAM 1.3.9:** 統一ストレージフォルダ `/storage/emulated/0/STORM DREAM/`（E317、317ルール）に対応し、標準サブフォルダ作成・安全な片方向コピー・Scoped Storageフォールバックを実装しました。

### 한국어 (ko)
- **STORM DREAM 1.3.9:** 통합 저장소 폴더 `/storage/emulated/0/STORM DREAM/`(E317, 317개 규칙)를 지원하여 표준 하위 폴더 생성, 안전한 단방향 복사, Scoped Storage 폴백을 제공합니다.

### 中文 (zh)
- **STORM DREAM 1.3.9：** 新增统一内部存储目录 `/storage/emulated/0/STORM DREAM/`（E317，317 条规则），自动创建标准子目录、安全单向复制现有数据，并在无权限时回退 Scoped Storage。

### हिन्दी (hi)
- **STORM DREAM 1.3.9:** एकीकृत संग्रहण फ़ोल्डर `/storage/emulated/0/STORM DREAM/` (E317, 317 नियम), सभी मानक उपफ़ोल्डर, सुरक्षित एक-तरफ़ा कॉपी और Scoped Storage फ़ॉलबैक जोड़ा गया।

## 1.3.8

### Русский (ru)
- Единый канонический интерфейс и ноль сокращений (E309, E310): устранены сокращения (`Выкл` -> `Выключено`) и лишние слова в локалях Android и Windows, добавлена темная тема модальных диалогов.
- Ноль горизонтальных скроллов и наложений (E311, E312): заменены горизонтальные ленты чипов/кнопок на `FlowRow`, убран горизонтальный скролл в компактных настройках Windows, добавлен детерминированный тест геометрии `OverlayGeometryBoundsTest`.
- Оптимизация STORM COMPILER и STORM CORE (E313-E315): выравнивание `alignas(64)` и устранение атомарной конкуренции `FastMemCache`, флаги `/Gy /OPT:REF /OPT:ICF` и `--gc-sections`, кэширование `std::exp` в Dual-Stage Stereo Panorama, тест паритета `StormCompilerParityTest`.

### English (en)
- Canonical UI & zero abbreviations (E309, E310): cleaned RU clutter/abbreviations across Android and Windows locales and applied dark modal dialog theming.
- Zero horizontal scrolls & overlap safety (E311, E312): converted horizontal chip/action strips to `FlowRow`, disabled horizontal scrollbars in Windows compact settings, and added `OverlayGeometryBoundsTest`.
- STORM COMPILER & STORM CORE optimization (E313-E315): added `alignas(64)` and non-atomic `FastMemCache` hot counters, `/Gy /OPT:REF /OPT:ICF` and `--gc-sections`, cached `std::exp` coefficients in Dual-Stage Stereo Panorama, and added `StormCompilerParityTest`.

### Deutsch (de) / Français (fr) / Español (es) / Italiano (it) / Português (pt) / 日本語 (ja) / 中文 (zh) / 한국어 (ko) / हिन्दी (hi) / Bahasa Indonesia (id)
- Block 24 (E309-E316, 316 rules): unified 12-locale UI without abbreviations, FlowRow layouts replacing horizontal scroll strips, verified zero-overlap geometry, and deep STORM COMPILER / STORM CORE optimizations.

## Русский (RU)
- **Безопасный диалог доступа к хранилищу на Android 13+ (E301):** запуск разрешения всех файлов переведён из синхронного старта в отложенный диалог на 12 языках с надёжным сохранением флага `.commit()` и флагом `FLAG_ACTIVITY_NO_HISTORY`, системный полноэкранный режим отложен после первого кадра.
- **Аутентичные калибровочные ТВ-таблицы и живой фон (E302, E307):** обновлены таблицы UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK и RCA Indian Head без выдуманных надписей, добавлена прозрачность поверхностей (0.52 тёмная / 0.38 светлая) и полная поддержка живого фона и полноэкранного просмотра на Windows.
- **Защита экрана пустой библиотеки и точный подбор версий SGW (E304, E305):** во время сканирования и при настроенных папках больше не показывается экран первичной настройки, объединённый каталог SGW сохраняет `md5`, `crc`, `fileSizeBytes` и `chdSha1` с приоритетом `/dl/<releaseId>`, очисткой устаревших `.part` и проверкой размера файла.
- **Двухступенчатая стереопанорама DSP (E308):** обновлено ядро `StormAudioStereoPanorama.hpp` (якорь баса 140 Гц, псевдостерео-декоррелятор >220 Гц и мягкий лимитер 0.85) и добавлен идентичный алгоритм и ползунок `0..12` (`Выключено` - 0) на Windows.

## English (EN)
- **Safe Android 13+ Storage Access Dialog (E301):** moved all-files permission prompt out of synchronous startup into a post-frame dismissible 12-locale dialog with `.commit()` persistence and `FLAG_ACTIVITY_NO_HISTORY`, and deferred immersive fullscreen until after the first frame.
- **Authentic TV Calibration Test Cards & Live Background (E302, E307):** updated UEIT-0167, TIT-0249 bis, Philips PM5544, EBU, Telefunken FuBK, and RCA Indian Head with zero invented branding, removed double shrouds (0.52 dark / 0.38 light), and added live TV background + fullscreen viewer on Windows.
- **Empty Library Scan Guard & Accurate SGW Version Matching (E304, E305):** guarded onboarding strictly behind `!isScanning && !hasConfiguredFolders`, preserved `md5`, `crc`, `fileSizeBytes`, and `chdSha1` across merged SGW feeds with `/dl/<releaseId>` download priority, stale `.part` invalidation, and size verification.
- **Dual-Stage Stereo Panorama DSP (E308):** upgraded `StormAudioStereoPanorama.hpp` (140 Hz mono-bass anchor, >220 Hz mono-compatible pseudo-stereo decorrelator, and 0.85 soft-knee limiter) and added matching Windows DSP plus a `0..12` slider.

## Español (ES)
- **STORM DREAM 1.3.7:** Dialogo seguro de almacenamiento en Android 13+ (E301), tablas de calibracion de TV autenticas y fondo en vivo en Android y Windows (E302, E307), proteccion de escaneo de biblioteca y hashes SGW con prioridad `/dl/<releaseId>` (E304, E305), y panorama estereo DSP de doble etapa (E308).

## Français (FR)
- **STORM DREAM 1.3.7:** Dialogue de stockage securise Android 13+ (E301), mires TV authentiques et arriere-plan actif sur Android et Windows (E302, E307), garde d'analyse de bibliotheque vide et fusion SGW avec priorite `/dl/<releaseId>` (E304, E305), et panorama stereo DSP double etage (E308).

## Deutsch (DE)
- **STORM DREAM 1.3.7:** Sicherer Android-13+-Speicherdialog (E301), authentische TV-Testbilder und Live-Hintergrund auf Android und Windows (E302, E307), Bibliotheks-Scan-Schutz und SGW-Hash-Abgleich mit `/dl/<releaseId>`-Prioritaet (E304, E305) sowie zweistufiges Stereo-Panorama-DSP (E308).

## Italiano (IT)
- **STORM DREAM 1.3.7:** Finestra di archiviazione sicura Android 13+ (E301), monoscopi TV autentici e sfondo animato su Android e Windows (E302, E307), protezione scansione libreria e fusione SGW con priorita `/dl/<releaseId>` (E304, E305) e panorama stereo DSP a doppio stadio (E308).

## Português (PT-BR)
- **STORM DREAM 1.3.7:** Dialogo seguro de armazenamento no Android 13+ (E301), cartoes de calibracao de TV autenticos e fundo ao vivo no Android e Windows (E302, E307), protecao durante a verificacao da biblioteca e fusao SGW com prioridade `/dl/<releaseId>` (E304, E305), e panorama estereo DSP de estagio duplo (E308).

## Bahasa Indonesia (ID)
- **STORM DREAM 1.3.7:** Dialog penyimpanan aman Android 13+ (E301), kartu kalibrasi TV autentik dan latar aktif di Android serta Windows (E302, E307), penjagaan pemindaian pustaka kosong dan penggabungan hash SGW prioritas `/dl/<releaseId>` (E304, E305), serta panorama stereo DSP dua tahap (E308).

## 日本語 (JA)
- **STORM DREAM 1.3.7:** Android 13+の安全なストレージ許可ダイアログ(E301)、純正TVテストカードとAndroid/Windowsライブ背景(E302, E307)、スキャン中の空ライブラリ保護および`/dl/<releaseId>`優先のSGWハッシュ統合(E304, E305)、2段ステレオパノラマDSP(E308)に対応しました。

## 한국어 (KO)
- **STORM DREAM 1.3.7:** Android 13+ 안전 저장소 권한 대화상자(E301), 정통 TV 교정 테스트 카드 및 Android/Windows 라이브 배경(E302, E307), 스캔 중 빈 라이브러리 보호 및 `/dl/<releaseId>` 우선 SGW 해시 병합(E304, E305), 듀얼 스테이지 스테레오 파노라마 DSP(E308)를 적용했습니다.

## 简体中文 (ZH-Hans)
- **STORM DREAM 1.3.7:** 修复 Android 13+ 存储权限安全弹窗(E301)，更新真实电视校准测试卡并支持 Android/Windows 实时背景(E302, E307)，增加扫描期间空库保护并完善 `/dl/<releaseId>` 优先的 SGW 哈希合并与校验(E304, E305)，升级双级立体声全景声场 DSP(E308)。

## हिन्दी (HI)
- **STORM DREAM 1.3.7:** Android 13+ सुरक्षित स्टोरेज अनुमति डायलॉग (E301), प्रामाणिक TV कैलिब्रेशन टेस्ट कार्ड व Android/Windows लाइव बैकग्राउंड (E302, E307), स्कैन के दौरान खाली लाइब्रेरी सुरक्षा तथा `/dl/<releaseId>` प्राथमिकता के साथ SGW हैश मर्ज (E304, E305), और डुअल-स्टेज स्टीरियो पैनोरमा DSP (E308) जोड़ा गया।

# STORM DREAM 1.3.4

## Русский (RU)
- **Компактные иконочные фильтры библиотеки в одну строку:** фильтры Категорий, Платформ и MOD объединены в единую компактную строку из 3 выпадающих списков только с яркими 24dp иконками и стрелкой (при открытии отображаются полные названия и иконки); первым пунктом платформ всегда идет «Платформа: Все», а при каждом запуске приложения активный фильтр гарантированно сбрасывается на «Все игры».
- **Полновысотный горизонтальный экран в стиле RetroArch и эргономичное управление у краев:** без 3D-скина игровой экран в ландшафте занимает ровно 100% высоты сверху донизу с сохранением пропорций, а сенсорные кнопки управления и 2x2 боковые блоки горячих клавиш прижаты ближе к левому и правому краям экрана без каких-либо перекрытий.
- **Улучшения STORM DREAM:** Включен единый ряд иконочных фильтров (Категория + Платформа + MOD), гарантированный старт на «Все игры», полновысотный ландшафт 100% высоты без скина и прижатые к боковым краям кнопки Dreamcast/NAOMI/VMU.

## English (EN)
- **Single-Row Icon-Only Library Filter Dropdowns:** merged Category, Platform, and optional MOD filters into one compact horizontal row showing 24dp colorful icons with a compact chevron (while keeping full icons and labels inside the opened dropdown menus), standardized the first platform item to "Platform: All", and ensured every app launch starts with "All" active.
- **RetroArch-Style Full-Height Landscape Screen & Edge-Hugging Controls:** default no-skin landscape gameplay now fills 100% top-to-bottom height with preserved aspect ratio, while touch controls and 2x2 hotkey wings hug the outer left and right edges with zero overlap and zero out-of-bounds.
- **STORM DREAM Highlights:** Enabled single-row icon-only filters (Category + Platform + MOD), guaranteed launch on All Games, 100% height no-skin landscape viewport, and edge-hugging Dreamcast/NAOMI/VMU controls.

## Español (ES)
- **STORM DREAM 1.3.4:** Filtros de biblioteca compactos en una sola fila solo con iconos, inicio siempre en Todos y Plataforma: Todos primero, pantalla horizontal al 100% de altura al estilo RetroArch y controles junto a los bordes sin solapamientos.

## Français (FR)
- **STORM DREAM 1.3.4:** Filtres de bibliotheque compacts sur une seule ligne avec icones uniquement, demarrage toujours sur Tout et Plateforme: Tout en premier, ecran paysage pleine hauteur style RetroArch et controles colles aux bords sans chevauchement.

## Deutsch (DE)
- **STORM DREAM 1.3.4:** Kompakte Bibliotheksfilter in einer Zeile nur mit Symbolen, Start immer auf Alle mit Plattform: Alle zuerst, Querformat-Bildschirm mit 100% Hoehe im RetroArch-Stil und randnahe Steuerung ohne Ueberlappung.

## Italiano (IT)
- **STORM DREAM 1.3.4:** Filtri libreria compatti su una sola riga con sole icone, avvio sempre su Tutti e Piattaforma: Tutti per primo, schermo orizzontale a tutta altezza in stile RetroArch e controlli vicini ai bordi senza sovrapposizioni.

## Português (PT-BR)
- **STORM DREAM 1.3.4:** Filtros da biblioteca compactos em uma linha apenas com icones, inicializacao sempre em Todos com Plataforma: Todos primeiro, tela paisagem em altura total estilo RetroArch e controles proximos as bordas sem sobreposicao.

## Bahasa Indonesia (ID)
- **STORM DREAM 1.3.4:** Filter pustaka satu baris ringkas khusus ikon, selalu mulai dari Semua dengan Platform: Semua di urutan pertama, layar lanskap tinggi penuh gaya RetroArch, dan kontrol merapat ke tepi tanpa tumpang tindih.

## 日本語 (JA)
- **STORM DREAM 1.3.4:** カテゴリ・機種・MODフィルタを1行のコンパクトなアイコン表示に統合し、起動時は常に「すべて」で開始し機種先頭を「プラットフォーム: すべて」に統一、横画面はスキンなしで高さ100%表示と端寄せ操作に対応しました。

## 한국어 (KO)
- **STORM DREAM 1.3.4:** 카테고리/플랫폼/MOD 필터를 한 줄 아이콘 전용 드롭다운으로 통합하고, 시작 시 항상 전체로 초기화하며, 가로 모드 기본 화면을 100% 전체 높이로 확장하고 조작 버튼을 화면 좌우 가장자리로 밀착 배치했습니다.

## 简体中文 (ZH-Hans)
- **STORM DREAM 1.3.4:** 将分类、平台与 MOD 筛选合并为单行图标下拉栏，启动时始终默认重置为“全部”并统一首项为“平台: 全部”，横屏无皮肤模式占满 100% 高度且触控按键与热键区紧贴左右边缘零重叠。

## हिन्दी (HI)
- **STORM DREAM 1.3.4:** श्रेणी, प्लेटफॉर्म और MOD फिल्टर को एक पंक्ति के आइकन-ओनली ड्रॉपडाउन में जोड़ा गया, ऐप लॉन्च हमेशा सभी पर शुरू होता है, लैंडस्केप स्क्रीन बिना स्किन के 100% ऊंचाई भरती है और कंट्रोल बिना ओवरलैप किनारों के पास रहते हैं।
