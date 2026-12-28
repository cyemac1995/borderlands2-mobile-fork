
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





