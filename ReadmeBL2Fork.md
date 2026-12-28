
# Borderlands 2 Mobile (`0.7.0-en_fork`)

An enhanced, English-localized Android fork of [`biigdrong/borderlands2-mobile`](https://github.com) — a native Nintendo Switch-to-Android static recompilation of *Borderlands 2 GOTY*.

This fork brings **live immediate runtime settings**, **ZeroFG temporal frame generation**, **on-device NativeAOT Maxwell-to-SPIR-V shader translation**, **smart async pipeline compilation (`DM_GFX_ASYNC_PIPELINES=2`)**, **multi-mount RomFS indexing with overlay awareness**, **1:1 direct camera touch controls with FOV-scaled ADS**, **Android 17 / HyperOS custom Turnip driver support**, and a **full English UI**.

> **Legal Notice:** This repository contains no copyrighted game assets, keys, ROMs, or prebuilt game binaries. You must provide your own legally obtained *Borderlands 2* game files (`romfs`).

---

## Tested Hardware
* **Primary Test Device:** Xiaomi 15 (Snapdragon 8 Elite / Adreno 830)
* **Compatibility:** Snapdragon devices with Adreno GPUs (Android 10–17 / HyperOS). Custom Mesa Turnip drivers are supported via `adrenotools`.

---

## Key Features & Improvements Over Upstream

* **Live Immediate Settings (No Restart Required):** Frame rate limits (`30 / 40 / 60`), ZeroFG frame generation modes, Vulkan present mode / input latency settings, Vulkan pipeline cache limits, CPU core placement, anomaly logging, and HUD telemetry all apply **live in-game**.
* **ZeroFG Temporal Frame Generation (`ZeroFGLabs/ZeroFG`):** Vulkan 1.3 interpolator supporting `1.5x` and `2x` frame generation (`30→60`, `40→60`, `40→80`, `60→120 FPS`) with zero-wait swapchain overlap slots, sub-frame VSync pacing, and automatic 60 Hz / 120 Hz display filtering.
* **Live On-Device Shader Translation & Auto-`.xgspack`:** Embedded `.NET 10` NativeAOT `libdmsh_xlate.so` translates missing Maxwell shaders to SPIR-V on the fly and automatically packs/merges `.xgs` bundles into `shaders.xgspack` on startup.
* **Async Pipeline Mode 2 & Stutter Elimination:** Keeps UI quads and blended HUD draws synchronous while offloading 3D pipelines to background threads (`DM_GFX_ASYNC_PIPELINES=2`), expands pipeline cache limits up to `131,072`, and caps `warmup.list` at `512 KB`.
* **Multi-Mount RomFS Indexing & Overlay Support:** Indexes both base RomFS and DLC mounts in memory to bypass slow Android FUSE storage lookups, while yielding automatically to `DM_ROMFS_OVERLAY` (`patch-cn` / `.ini` tweaks).
* **1:1 Direct Touch Camera & Mobile FPS Controls:** Direct `WillowPlayerController` pitch/yaw aiming with zero-overhead read-only FOV sensitivity scaling, **1-Tap Auto-ADS Fire**, **Hands-Free Sprint Lock**, and **Hide Idle Left Stick**.
* **Android 17 / HyperOS Driver Support:** Integrated [`libadrenotoolsCy`](https://github.com) with linker namespace diagnostics and direct ICD fallback (`DM_VK_DRIVER_DIRECT=1`).
* **Full English UI & Anomaly Black-Box Logger:** Complete English translation across all menus, graphics settings, and cheat commands, plus a `4 MB`-capped `logs/anomaly.log` diagnostic recorder.

*(For a complete file-by-file technical breakdown of all engine, Vulkan, filesystem, and UI changes, see [CHANGELOG.md](CHANGELOG.md).)*

---

## Installation & Folder Setup

1. Install **`BL2-port.apk`** on your Android device.
2. Grant **All Files Access** (`MANAGE_EXTERNAL_STORAGE`) when prompted on first launch.
3. Place your game files inside your phone's `Download` folder using this structure:
   ```text
   Internal Storage/
   └── Download/
       └── Borderlands2Mobile/
           ├── romfs/          <-- Your extracted Borderlands 2 game files
           └── dm/
               ├── out/        <-- Patched game binaries (*.patched.bin & tables)
               ├── shaders/    <-- Vulkan .xgs / shaders.xgspack bundles
               ├── drivers/    <-- (Optional) Adrenotools driver .zip packages
               └── env         <-- Auto-seeded on first launch


Player User Guide: Settings & Controls

Tap the Gear icon (⚙) on screen to open the Pause Menu and configure Settings or Controls.

1. Frame Rate Limit & ZeroFG Frame Generation (Applies Immediately)

Open Settings → Frame Rate Limit and Frame Generation (ZeroFG):

FPS Cap	ZeroFG Mode	Output FPS	Required Display	Best Used For
30 / 40 / 60
	Off	Native 30 / 40 / 60	60 Hz or 120 Hz	Lowest input lag and lowest battery drain
30
	2x: 30 → 60 FPS	60 FPS	60 Hz or 120 Hz	Best balance of smooth visuals, cool thermals, and battery life
40
	1.5x: 40 → 60 FPS	60 FPS	60 Hz or 120 Hz	Smoother response than 30 FPS on 60 Hz screens
40
	2x: 40 → 80 FPS	80 FPS	120 Hz	High-refresh smoothness when native 60 FPS cannot hold steady
60
	2x: 60 → 120 FPS	120 FPS	120 Hz	Maximum fluidity on flagship Snapdragon devices

Incompatible ZeroFG modes are greyed out automatically based on your chosen FPS cap and screen refresh rate.

2. ZeroFG Input Latency Slider (Applies Immediately)

Open Settings → ZeroFG Input Latency:
• 0: Ultra-Low Latency (MAILBOX + 1-slot) — Uses Vulkan MAILBOX presentation during 3D gameplay for the fastest touch-to-photon response.
• 1: Balanced (MAILBOX + 2-slot) — Uses MAILBOX presentation with extra buffering to absorb minor frame spikes.
• 2: Smooth Pacing (FIFO — Default) — Uses strict FIFO VSync pacing for tear-free frame delivery. (Boot screens and 2D menus always use FIFO automatically for stability.)

3. Pipeline Cache Limit (Applies Immediately)

Open Settings → Pipeline Cache Limit:
• 8,192 (4 GB RAM) / 16,384 (6 GB RAM) — Keeps memory usage low on budget devices.
• 32,768 (8 GB RAM) / 65,536 (8–12 GB RAM) — Recommended for mid-to-high RAM devices.
• 131,072 (12 GB+ RAM — Default) — Eliminates shader cache evictions during heavy combat (e.g., Badass Loaders and particle-heavy fights), using ~150–280 MB of RAM.

4. Touch Controls & Camera Settings

Open Pause Menu → Controls (and Settings → Touch Camera Smoothing):
• 1-Tap Auto-ADS Fire: Holding the ZR fire button automatically aims down sights (ZL) and delays the first shot by 145 ms when zooming in from hip-fire so shots land accurately.
• 1:1 Direct Touch Aiming: Swiping the right side of the screen rotates the camera 1:1 with automatic FOV sensitivity scaling across iron sights, red dots, and sniper scopes.
• Touch Camera Smoothing (0%–50%): 0% (default) gives raw, zero-lag 1:1 input; 10%–15% filters out minor thumb jitter.
• Hands-Free Sprint Lock: Push the left movement stick upward onto the pop-up SPRINT icon and lift your thumb to lock auto-sprint (LOCKED). Touching the stick or tapping the sprint badge cancels it.
• Hide Idle Left Stick: Keeps the left side of the screen clear until your thumb touches the movement zone.
• Layout Editor (Edit control positions): Drag buttons on the snap grid, pinch with a second finger to resize, toggle Grouped / Separate for ABXY/D-Pad, or bind multi-button Combos.

5. Top HUD Telemetry Bar & Pause Menu Toggles (Applies Immediately)

• HUD Telemetry Bar (Settings → FPS Counter): Align to Top Left, Top Middle, or Top Right, and toggle Real FPS vs. Fake / FG FPS, Frame Time (ms), GPU (G0.00), CPU (C0.00), Battery Watts (W), Battery %, and Temperature (°C).
• CPU Cores (Pause Menu → CPU cores): Switch live between Auto (balanced), Big (pins threads to prime/performance cores for maximum FPS), and All (unpinned).
• Performance Bug Detection (Pause Menu → Performance bug detection): Records only errors, frame spikes, thermal throttling, and driver issues to Download/Borderlands2Mobile/logs/anomaly.log (4 MB cap) without full debug logging overhead.

Verified Default dm/env Configuration

On first launch, the APK automatically extracts its verified assets/dm/env file to Download/Borderlands2Mobile/dm/env. You can copy or restore this exact configuration anytime:
ini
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
Gamitin ang code nang may pag-iingat.

Variable-by-Variable Reference


Variable	Verified Value	Description
DM_SF_SERVE
	hid	Serves Switch hid controller/input service directly via the host layer
DM_ROMFS_OVERLAY
	/sdcard/Download/Borderlands2Mobile/patch-cn	Directory for localization patches and custom .ini graphics overlays
DM_AOC_OWNED
	1	Reports all add-on content / DLC packages as owned and mounted
DM_BL2_WIDE_PRESENT
	0	Disables forced wide-present stretch; aspect ratio is controlled via the UI Aspect Ratio setting (DM_BL2_WIDE)
DM_GYRO
	0	Disables gyroscope aiming by default in favor of 1:1 touch camera aiming
DM_NB_PIPE
	1	Enables non-blocking pipeline state memoization (nb_pipe)
DM_GFX_DRAW_FAST
	1	Enables fast-path draw call submission
DM_GFX_ASYNC_PIPELINES
	2	Smart async pipeline mode: compiles 3D pipelines in the background while keeping UI quads synchronous
DM_GFX_UBO_DYNAMIC
	1	Uses dynamic uniform buffer offsets to reduce descriptor set updates
DM_GFX_DYN_STATE
	2	Uses extended Vulkan dynamic states to minimize redundant pipeline permutations
DM_GFX_SAMPLES_TS
	0	Disables timestamp/sample-passed occlusion query overhead
DM_GFX_MID_CHUNK_US
	2000	Sets mid-frame command submission chunk interval to 2,000 µs (2 ms)
DM_LOG
	0	Disables verbose boot.log / logcat spam (logs/anomaly.log still captures errors/spikes)
DM_TOUCH_LOG
	0	Disables continuous touch.log disk writes during camera swipes
DM_GFX_CLEAR_FOLD
	1	Folds redundant render-pass clear operations into load ops
DM_GFX_NOLOAD
	1	Uses VK_ATTACHMENT_LOAD_OP_DONT_CARE where safe to save tile-memory bandwidth on Adreno GPUs
DM_ADPF_POWER_EFF
	1	Enables Android Dynamic Performance Framework (ADPF) power-efficiency hints
DM_ADPF_BOOST
	0	Disables aggressive ADPF CPU boost spikes to prevent thermal throttling
DM_GFX_PRESENT_THREAD
	1	Runs Vulkan swapchain acquisition and presentation on a dedicated thread
DM_NVN_ACQ_NOW
	0	Defers swapchain image acquisition until presentation to avoid blocking the translation thread
DM_ADPF_TARGET_MS
	16.67	Reports a 16.67 ms (60 FPS) target frame budget to Android's ADPF hint session

Note on UI Priority: On startup, the launcher automatically strips legacy hardcoded keys (DM_PRESENT_MAX_HZ, DM_ZEROFG, DM_GFX_SLOTS, DM_SWIPE_SMOOTH) from dm/env so the in-app live sliders control them. If you manually add DM_CPU_CORES, DM_GFX_PIPE_LIMIT, or DM_ANOMALY_LOG to dm/env, those manual overrides take priority over the UI toggles.


