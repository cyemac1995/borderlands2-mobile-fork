# Borderlands 2 (Switch) on Android — English & ZeroFG Fork (`0.7.0-en_fork`)

A native Android port of **Borderlands 2** for Nintendo Switch, built on the DM NVN HLE
framework. The game's own AArch64 code runs directly on the phone's CPU; the host implements
the Switch system services (`nn::` HLE) and replays the NVN graphics API on Vulkan. You bring
the game: this repository contains no game content, no keys and no APKs built from them.

> **This repository is the `0.7.0-en_fork` of [`biigdrong/borderlands2-mobile`](https://github.com/biigdrong/borderlands2-mobile).**
> It adds **full English localization**, **ZeroFG temporal frame generation (`1.5x` / `2x`)**, **on-device NativeAOT live shader translation**, **1:1 direct camera aiming with FOV-scaled ADS**, **live immediate runtime settings**, and **Android 17 / HyperOS custom Turnip driver support**.
>
> The framework, tools and most of the host code are shared with [Divinity: Original Sin 2 Mobile](https://github.com/Desm0nt/divinity-original-sin-2-port)

Status: **playable end to end at a locked 60 FPS (or up to 120 FPS with ZeroFG)**, with a clean picture, low power draw and mobile FPS touch controls built for a phone. Tested on **Xiaomi 15 (Snapdragon 8 Elite / Adreno 830)**. Other Adreno GPUs might work.

---

## Highlights

- **Full English UI & Localization** — every pause menu row, graphics setting, cheat command, touch editor prompt, and startup screen is translated into English across all device languages.
- **ZeroFG Temporal Frame Generation (`ZeroFGLabs/ZeroFG`)** — built-in Vulkan 1.3 interpolator supporting `2x` (`30→60`, `40→80`, `60→120 FPS`) and `1.5x` (`40→60 FPS`) with automatic 60 Hz / 120 Hz display filtering, zero-wait swapchain overlap slots, and dynamic `FIFO` (menus) / `MAILBOX` (gameplay) latency switching.
- **Live Immediate Settings (No Restart Required)** — FPS limits (`30 / 40 / 60`), ZeroFG modes, input latency slider, Vulkan pipeline cache limits (`8,192–131,072`), CPU core placement (`Auto / Big / All`), anomaly logging, and HUD telemetry all apply **live in-game**.
- **On-Device Live Shader Translation & Auto-`.xgspack`** — embedded `.NET 10` NativeAOT `libdmsh_xlate.so` translates missing Maxwell shaders to SPIR-V on the fly (with dual vertex A/B merging and `0..1` clip-space depth fixes) and automatically merges new `.xgs` bundles into `shaders.xgspack` at startup.
- **Stutter-Free Async Compilation & Multi-Mount RomFS Index** — smart async pipeline filtering (`DM_GFX_ASYNC_PIPELINES=2`) keeps UI quads synchronous while compiling 3D pipelines in the background; multi-mount in-memory RomFS indexing (`DM_FS_ROM_INDEX=1`) eliminates Android FUSE storage lag while respecting `DM_ROMFS_OVERLAY` patches.
- **Mobile FPS Touch Controls & 1:1 Direct Camera** — direct `WillowPlayerController` pitch/yaw aiming with zero-overhead read-only FOV sensitivity scaling, **1-Tap Auto-ADS Fire**, **Hands-Free Sprint Lock**, and **Hide Idle Left Stick**.
- **Android 17 / HyperOS Turnip Support & Anomaly Black-Box Logger** — uses [`libadrenotoolsCy`](https://github.com) with direct ICD fallback (`DM_VK_DRIVER_DIRECT=1`) and logs only errors, frame spikes, and thermal/CPU clock throttling to `logs/anomaly.log` (`4 MB` cap).
- **Code only** — no game data, no keys and no game-derived APKs in this repository.

---

## Screenshots

Captured on the phone (Xiaomi 15, SD 8 Elite, Adreno 830) at the screen's native
aspect.

| | |
|---|---|
| ![Borderlands 2 title screen running on Android](docs/images/bl2/titlescreen.jpg) | ![Touch pad over the title screen](docs/images/bl2/mainmenu.jpg) |
| ![First Person](docs/images/bl2/firstperson1.jpg) | ![First Person 2](docs/images/bl2/firstperson2.jpg) |


---

## Before you change anything

> [!WARNING]
> **Do not poke at settings you do not understand, and do not run console commands you do not
> understand.**
>
> - **Settings → Graphics** — the port's own switches (`ScreenPercentage`, present mode, graphics
>   slots) change how the game renders. Random values can give you a black screen, a stretched
>   picture or a slideshow.
> - **Settings → Cheats / `cheat.req`** — developer commands can crash the game or damage a save. Back up
>   `Download/Borderlands2Mobile/saves/` before experimenting, and only run commands you
>   actually understand ([docs/BL2-CHEATS.md](docs/BL2-CHEATS.md)).
> - **If the picture breaks**, tap **Settings → Graphics (Restart required) → Reset to default graphics** first, then undo
>   your last `dm/env` change. A broken picture is almost always a setting, not a broken port.

---

## Start here

| Document | Contents |
| --- | --- |
| [CHANGELOG.md](ChangelogBL2Fork.md) | Complete file-by-file technical changelog of everything added and fixed in `0.7.0-en_fork` |
| [README-BL2.md](README.md) | Build and run: data layout on the phone, `dm/env` switches, APK build, shader bundles |
| [READ-BL2FORK.MD](ReadmeBL2Fork.md) | 
| [docs/BL2-CHEATS.md](docs/BL2-CHEATS.md) | The `cheat.req` console and the AI-teammate hooks |


---

## Installation & Folder Layout

1. Install **`BL2-port.apk`** and allow **All Files Access** when prompted.
2. Place your extracted *Borderlands 2* files in `Download/Borderlands2Mobile/`:
   ```text
   Internal Storage/
   └── Download/
       └── Borderlands2Mobile/
           ├── romfs/          <-- Extracted Borderlands 2 game files
           └── dm/
               ├── out/        <-- Patched game binaries (*.patched.bin & tables)
               ├── shaders/    <-- Vulkan .xgs / shaders.xgspack bundles
               ├── drivers/    <-- (Optional) Adrenotools driver .zip packages
               └── env         <-- Auto-seeded on first launch


Player Guide: Fork Settings & Controls

Tap the Gear icon (⚙) on screen to open the Pause Menu:

• Frame Rate Limit & Frame Generation (ZeroFG) (Settings — applies immediately):

	• 30 FPS + ZeroFG 2x (30 → 60 FPS): Works on 60 Hz & 120 Hz screens; best battery life and thermals.
	• 40 FPS + ZeroFG 1.5x (40 → 60 FPS): Works on 60 Hz & 120 Hz screens; smoother response than 30 FPS.
	• 40 FPS + ZeroFG 2x (40 → 80 FPS): 120 Hz screens only.
	• 60 FPS + ZeroFG 2x (60 → 120 FPS): 120 Hz screens only.
	
• ZeroFG Input Latency (Settings — applies immediately):

	• 0: Ultra-Low Latency (MAILBOX + 1-slot) / 1: Balanced (MAILBOX + 2-slot) — Uses MAILBOX during 3D gameplay to cut input lag while keeping menus in FIFO.
	• 2: Smooth Pacing (FIFO — Default) — Strict VSync pacing for tear-free frame delivery.
	
• Pipeline Cache Limit (Settings — applies immediately):

	• Scales from 8,192 (4 GB RAM) up to 131,072 (12 GB+ RAM — Default) to prevent shader eviction stutters during heavy combat.
	
• Mobile FPS Touch Controls (Pause Menu → Controls):

	• 1-Tap Auto-ADS Fire: Holding ZR automatically engages ZL (ADS) with a 145 ms zoom-in fire delay from hip-fire.
	• 1:1 Direct Touch Aiming & Smoothing (0%–50%): Direct WillowPlayerController rotation with automatic FOV sensitivity scaling across sights and sniper scopes (0% smoothing = raw 1:1).
	• Hands-Free Sprint Lock & Hide Idle Left Stick: Drag up onto the pop-up SPRINT badge above the floating left stick and release to lock auto-sprint (LOCKED).
	
• Top HUD Telemetry Bar & Pause Menu Toggles (Applies immediately):

	• HUD Telemetry (Settings → FPS Counter): Choose Top Left / Middle / Right alignment and toggle Real FPS vs. Fake / FG FPS, Frame Time (ms), GPU (G0.00), CPU (C0.00), Battery Watts (W), Battery %, and Temperature (°C).
	• CPU Cores (Pause Menu → CPU cores): Switch live between Auto, Big (pins threads to performance/prime cores), and All.
	• Performance Bug Detection (Pause Menu → Performance bug detection): Records only errors, frame spikes, thermal throttling, and driver issues to Download/Borderlands2Mobile/logs/anomaly.log (4 MB cap).

## Verified Default `dm/env` Configuration

On first launch, the app automatically seeds `Download/Borderlands2Mobile/dm/env` with this verified configuration. If you edit or replace your `dm/env` file, copy and paste the exact block below:

```ini
DM_SF_SERVE=hid
DM_ROMFS_OVERLAY=/sdcard/Download/Borderlands2Mobile/patch-cn
DM_AOC_OWNED=1
DM_BL2_WIDE_PRESENT=0
DM_GYRO=0
DM_NB_PIPE=1
DM_GFX_DRAW_FAST=1
DM_GFX_ASYNC_PIPELINES=2
DM_GFX_UBO_DYNAMIC=1
DM_GFX_DYN_STATE=2
DM_GFX_SAMPLES_TS=0
DM_GFX_MID_CHUNK_US=2000
DM_LOG=0
DM_TOUCH_LOG=0
DM_GFX_CLEAR_FOLD=1
DM_GFX_NOLOAD=1
DM_ADPF_POWER_EFF=1
DM_ADPF_BOOST=0
DM_GFX_PRESENT_THREAD=1
DM_NVN_ACQ_NOW=0
DM_ADPF_TARGET_MS=16.67

(Note: Legacy keys like DM_PRESENT_MAX_HZ, DM_ZEROFG, DM_GFX_SLOTS, and DM_SWIPE_SMOOTH are automatically stripped from dm/env at startup so the in-app live sliders control them. Manual overrides such as DM_CPU_CORES, DM_GFX_PIPE_LIMIT, or DM_ANOMALY_LOG take priority over UI toggles when present.)
```
## What it is
```ini
• The original game code executing natively on the phone — no emulated CPU, no JIT.
Switch and Android phones share the AArch64 instruction set; an offline rewriter
(dm/tools/patch_nso.py) changes only the instructions that cannot run unchanged on Linux
into calls to the host.

• An HLE host for the Horizon OS services the game uses, and an NVN → Vulkan recorder
tuned for Adreno. The game's shaders are translated to SPIR-V offline on your PC or live on-device via libdmsh_xlate.so.

• A phone port with touch control, widescreen presentation at the screen's own aspect, and
the shared settings of the other DM ports (DOOM, Diablo III, Torchlight II, DOS2).
```
What it is not
```ini
• An emulator, cloud gaming or streaming.

• A source of game content. Dump the game from a Switch you own and convert it on your
PC. Do not commit or share the dump, the generated *.xgs shaders, or APKs built from it.

• Affiliated with Gearbox Software, 2K or Nintendo.
```
##Upstream

This repository (cyemac1995/borderlands2-mobile-fork) is a fork of biigdrong/borderlands2-mobile (https://github.com/biigdrong/borderlands2-mobile), which is built on Desm0nt/divinity-original-sin-2-port with DM_GAME=bl2. Framework-level documentation (install flow, driver packaging, dependency list) still lives in those projects and is mirrored under docs/upstream and README-DOS2.md.

## Credits & Acknowledgements

This fork builds upon the work of several open-source projects and developers:

* **[ZeroFGLabs / ZeroFG](https://github.com/ZeroFGLabs/ZeroFG)** (`Apache-2.0 OR GPL-2.0-or-later`) — Mobile-focused Vulkan temporal frame generation engine integrated into `vulkan_present.cpp` for `1.5x` and `2x` frame interpolation (`30→60`, `40→60`, `40→80`, and `60→120 FPS`).
* **[biigdrong / borderlands2-mobile](https://github.com)** — Upstream *Borderlands 2* Switch-to-Android port, NVN-to-Vulkan translation pipeline, shader patches, and `WillowCheatManager` probe.
* **[Desm0nt / divinity-original-sin-2-port](https://github.com)** (`GPL-3.0-or-later`) — Upstream DM NVN HLE framework, `nn::` Horizon OS service implementations, RomFS indexing, and Android frontend architecture.
* **d2r-mobile** by **jhaizhou** (`MIT`) — Base native AArch64 NSO rewriter, HLE host, and Android application foundation (`com.xiaoboluo.d2r`).
* **[libadrenotools](https://github.com)** by **Billy Laws** (`BSD-2-Clause`) & **[libadrenotoolsCy](https://github.com)** — Custom Adreno Vulkan driver loader and Android 17 / HyperOS namespace hooks.
* **[Ryujinx](https://github.com)** (`MIT`) — `Ryujinx.Graphics.Shader` Maxwell-to-SPIR-V shader compiler powering `libdmsh_xlate.so`.
* **nxnative** & **nx2android** by **seedds** (`MIT`) — Switch SVC/threading HLE, ADPF integration, and on-screen controller layout framework.
* **AMD FidelityFX FSR 1** (`MIT`) — EASU spatial upscaling and RCAS sharpening passes.
* **Mesa Turnip** (`MIT`) — Open-source Adreno Vulkan drivers supported via `adrenotools`.

*Borderlands 2* is a trademark of Gearbox Software and 2K. *Nintendo Switch* and *NVN* are trademarks of Nintendo. This is an unofficial, non-commercial fan project with no affiliation to Gearbox Software, 2K, or Nintendo.

