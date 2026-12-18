# STORM DREAM

Version: **1.3.4**

Cross-platform Sega Dreamcast, VMU, Naomi, Naomi 2, Atomiswave, Hikaru, and System SP emulator for **Windows (x64)** and **Android (ARM64)** powered by `STORM CORE` and `STORM COMPILER`.

- GitHub: https://github.com/ReiKatari/STORM_DREAM
- STORM GAMES WORLD Catalog: https://stormgamesworld.ru/programs?repo=STORM_DREAM

## Supported Platforms

| Platform | Extensions | Notes |
| --- | --- | --- |
| Sega Dreamcast | `.cdi`, `.chd`, `.gdi`, `.cue`, `.m3u` | Multi-disc M3U swap, VGA/SCART/Composite, Live VMU LCD |
| Sega VMU | `.vms`, `.bin`, `.vmu`, `.dci` | Standalone Sanyo LC86K 48x32 handheld minigame core |
| Sega Naomi | `.zip`, `.7z`, `.lst`, `.chd` | NAOMI arcade hardware, JVS Coin/Test/Service |
| Sega Naomi 2 | `.zip`, `.7z`, `.chd` | Dual-SH4 NAOMI 2 arcade hardware |
| Sammy Atomiswave | `.zip`, `.7z`, `.lst` | Atomiswave arcade hardware (`awbios.zip`) |
| Sega Hikaru | `.zip`, `.7z` | Custom Hikaru bridge & `hikaru.zip` BIOS + JVS dispatch |
| Sega System SP | `.zip`, `.7z`, `.chd` | System SP / Aurora arcade board (`segasp.zip`) |

## Key Features

- **Native C++ Core**: `storm_dream_core` integrating `flycast_libretro`, standalone `storm_vmu_core` (LC86K), and `storm_hikaru_bridge`.
- **Display & Upscaling**: Vulkan and OpenGL ES 3.0 / OpenGL backends, 6-tier AMD FSR 3.1 (default Quality 80%), widescreen hack, per-pixel alpha sorting, and RetroArch shaders.
- **Controls & Skins**: Dreamcast controller (Analog, D-Pad, A/B/X/Y, L/R + Live VMU LCD PiP), standalone 48x32 VMU handheld layout, 6-button NAOMI/Atomiswave/Hikaru/System SP arcade deck + Coin/Test/Service, and 70 3D console skins (10 per platform).
- **Online & Ecosystem**: 4-mode Netplay, RetroAchievements (Softcore/Hardcore), STORM GAMES WORLD catalog integration, and 12-language UI.

## BIOS Placement

Bundled BIOS archives reside in `assets/bios/` (Android and Windows):
- `dc/dc_boot.bin`, `dc/dc_flash.bin` (Sega Dreamcast)
- `dc/naomi.zip`, `dc/naomi2.zip`, `dc/awbios.zip`, `dc/hikaru.zip`, `dc/segasp.zip` (Arcade)
- `vmu_bios.bin` / `svmu.zip` (Sega VMU)
