# Changelog

All notable changes, engine fixes, and features in **`cyemac1995/borderlands2-mobile-fork` (`BL2_Mobile`)** compared to upstream **`biigdrong/borderlands2-mobile` (`main`)**.

---

## [0.7.0-en_fork] - 2026-12-28

### Added

#### Live Immediate Runtime Settings & JNI Bridges
* **Live FPS Cap & ZeroFG Mode Switching (`DmActivity.java`, `Tl2Gear.java`, `jni_android.c`, `vulkan_present.cpp`):**
  * Added `nativeSetLiveFpsZeroFg` → `dm_android_vk_set_zerofg` so changing **Frame Rate Limit** (`30`, `40`, `60`) or **Frame Generation (ZeroFG)** updates `g_live_fps`, `DM_PRESENT_MAX_HZ`, `DM_FPS`, `DM_ZEROFG`, and `zfg::live_mode` immediately and triggers `swap_dirty = true` to recreate the swapchain on the very next frame without restarting.
* **Live Present Mode & Input Latency Switching (`DmActivity.java`, `Tl2Gear.java`, `jni_android.c`, `vulkan_present.cpp`):**
  * Added `nativeSetPresentMode` → `dm_android_vk_set_present_mode` so changing **ZeroFG Input Latency** (`0: Ultra-Low Latency MAILBOX`, `1: Balanced MAILBOX`, `2: Smooth Pacing FIFO`) immediately updates `DM_VK_PRESENT` and triggers `swap_dirty = true`.
* **Live Vulkan Pipeline Cache Limit (`DmActivity.java`, `Tl2Gear.java`, `jni_android.c`, `xbg_game.cpp`):**
  * Added `nativeSetPipeLimit` → `xbg_game_set_pipe_limit` to adjust `pipeline_object_limit` (`8,192` up to `131,072`, default `131,072`) live under mutex lock unless overridden by `DM_GFX_PIPE_LIMIT` in `dm/env`.
* **Live CPU Core Placement & Anomaly Logger Toggles (`DmActivity.java`, `FrontMenu.java`, `jni_android.c`):**
  * Added pause-menu row **CPU cores** (`nativeCpuCores` → `dm_cpu_place_set_mode`) to switch live between `Auto` (balanced), `Big` (pins threads to prime/performance cores), and `All` (unpinned), unless locked by `DM_CPU_CORES` in `dm/env`.
  * Added pause-menu row **Performance bug detection** (`nativeSetAnomalyLog`) to toggle `logs/anomaly.log` recording atomically at runtime.
* **Live HUD & Touch Control Reloading (`DoomPadView.java`):**
  * Extended `reloadSettings()` so changes to HUD telemetry metrics, HUD alignment, **1-Tap Auto-ADS Fire**, **Hands-Free Sprint Lock**, **Hide Idle Left Stick**, opacity, and scale apply immediately upon closing the dialog.

#### ZeroFG Temporal Frame Generation (`ZeroFGLabs/ZeroFG`)
* **Vulkan 1.3 & ZeroFG Integration (`CMakeLists.txt`, `vulkan_present.cpp`):**
  * Linked `ZeroFGLabs/ZeroFG` (`main`) via CMake `FetchContent` with `ZEROFG_PREBUILT_SHADERS=ON` and defined `DM_ZEROFG=1`.
  * Upgraded `VkApplicationInfo.apiVersion` to `1.3` when `DM_ZEROFG` is enabled, queried and enabled `VK_KHR_synchronization2` and `VK_KHR_timeline_semaphore` device extensions/features, and allocated device-local history/output image slots (`hist`, `hist`, `out_slot`) supporting `R8G8B8A8_UNORM` and `B8G8R8A8_UNORM`.
* **Display-Aware ZeroFG Compatibility Filtering (`Tl2Gear.java`):**
  * Added `is120HzDisplay()` (`Display.getRefreshRate() >= 90.0f`) and `updateZeroFgCompatibility()` to automatically grey out incompatible frame generation multipliers when changing FPS caps:
    * `0`: Off (Native rendering)
    * `1`: **2x: 30 → 60 FPS** (`60 Hz / 120 Hz`)
    * `2`: **2x: 60 → 120 FPS** (`120 Hz` displays only)
    * `3`: **1.5x: 40 → 60 FPS** (`60 Hz / 120 Hz`)
    * `4`: **2x: 40 → 80 FPS** (`120 Hz` displays only)

#### On-Device Live Shader Translation & Auto-`.xgspack`
* **NativeAOT Shader Translator (`Program.cs`, `dmsh_xlate.csproj`, `xbg_game.cpp`):**
  * Built `dmsh_xlate` as a self-contained `.NET 10` NativeAOT ARM64 shared library (`linux-bionic-arm64`, `libdmsh_xlate.so`) exporting `dm_xlate_shader` and `dm_xlate_free`.
  * Implemented runtime Maxwell-to-SPIR-V translation (`live_xlate_bundle()`) inside `load_shader_key()`, supporting BL2 dual vertex shader A/B merging (`VertexAb`), `0..1` Z-depth remapping, unsupported SPIR-V capability/extension trimming, `StorageImageRead/WriteWithoutFormat` (`55`/`56`) injection, and atomic `.xgs` disk caching.
* **Automatic Startup `.xgspack` Packing & Merging (`xbg_game.cpp`):**
  * Added loose `.xgs` scanning in `xpack::open_once()` to build `shaders.xgspack` automatically once ≥ 64 loose shaders exist, merge newly translated `.xgs` files into existing archives, rebuild damaged packs from loose files, and delete merged loose `.xgs` copies.

#### Mobile FPS Touch Controls & 1:1 Direct Camera Aiming
* **Standalone 1:1 Direct Camera Rotation (`hle_bl2_probe.c`, `hle_hid.c`, `Tl2Gear.java`):**
  * Implemented `dm_touch_look_add()` in `hle_hid.c` and `bl2_apply_direct_touch_look()` in `hle_bl2_probe.c` to write sub-pixel touch deltas directly to `WillowPlayerController` pitch (`+0xa4`), yaw (`+0xa8`), and mirrored rotation offsets (`+0xb0..+0x600`) without analog stick deadzones or acceleration curves.
  * Decoupled `bl2_rot_init_standalone()` from `WillowCheatManager` so 1:1 touch camera works independently of cheat files.
  * Added a `0%–50%` **Touch Camera Smoothing** slider (`DM_SWIPE_SMOOTH`, default `0%`).
* **Zero-Overhead Read-Only FOV & ADS Sensitivity Scaling (`hle_bl2_probe.c`):**
  * Added `bl2_find_prop_inherited()`, `bl2_poll_equipped_weapon()`, and `bl2_read_live_fov()` to read `WillowWeapon.ZoomedFOV`, `PlayerCamera.CameraCache.POV.FOV`, and `PlayerController.FOVAngle` directly from memory (zero `ProcessEvent` overhead) and scale ADS sensitivity linearly (`live_fov / base_fov`).
* **BL2 Touch Layout & Automations (`DoomPadView.java`, `FrontMenu.java`):**
  * Added dedicated BL2 default control placement (top-left D-Pad, top-right `ZL`/`+`/`-`, right-side `X/Y/A/B` diamond, enlarged `ZR` fire/look button, and bottom-right `R3`/`L`/`R` row).
  * Added **1-Tap Auto-ADS Fire** (holds `ZL` automatically when pressing `ZR`, with a `145 ms` fire delay when zooming in from hip-fire).
  * Added **Hands-Free Sprint Lock** (pushing the left stick onto the pop-up `SPRINT` badge and releasing locks `sprintLocked`, pulsing `L3` whenever moving from a standstill).
  * Added **Hide Idle Left Stick** toggle.

#### Top HUD Telemetry Bar, Diagnostics & CI/CD
* **Customizable Top HUD Telemetry Pill (`DoomPadView.java`, `GearPages.java`):**
  * Replaced the minimal FPS counter with a `10dp` rounded dark pill (`50%` opacity backdrop) configurable for **Top Left**, **Top Middle**, or **Top Right** alignment with independent toggles for **Real FPS** vs. **Fake / FG FPS**, **Frame Time (`ms`)**, **GPU Load (`G0.00`)**, **CPU Load (`C0.00`)**, **Battery Watts (`W`)**, **Battery `%`**, and **Temperature (`°C`)**.
* **Abnormal-Only Black-Box Logger (`jni_android.c`):**
  * Added `anom_record_and_check()` writing to `Download/Borderlands2Mobile/logs/anomaly.log` (rotated to `anomaly.prev.log`, capped at `4 MB` per session) even when `DM_LOG=0`, classifying fatal errors, frame spikes, FPS drops (`< 60%` / `< 75%` target), `xgspack`/NVN/shader errors, RSS memory growth (`> 6.5 GB` or `+1.8 GB`), thermal throttling, and HyperOS CPU clock caps (`p6 max < 1500 MHz`).
* **Default `dm/env` Asset & CI/CD Workflows (`assets/dm/env`, `.github/workflows/build_app.yml`, `.github/workflows/Final.yml`):**
  * Packaged tuned default `assets/dm/env` seeded automatically on first launch (`seedDefaultEnv()`), alongside `stripEnvKeys()` to clean up legacy hardcoded keys (`DM_PRESENT_MAX_HZ`, `DM_ZEROFG`, `DM_GFX_SLOTS`, `DM_SWIPE_SMOOTH`).
  * Added GitHub Actions workflows for automated `.NET 10` NativeAOT `libdmsh_xlate.so` builds, NDK 29 `libadrenotools` builds, persistent keystore restoration, `all_code.txt` artifact bundling, `BL2-port.apk` releases, and submodule syncing.

---

### Changed & Fixed

#### Vulkan Presentation, Swapchain & Frame Pacing Fixes
* **Zero-Wait Swapchain Overlap & Sub-Frame Pacing (`vulkan_present.cpp`):**
  * Eliminated mid-frame CPU fence stalls in 2x ZeroFG modes by submitting the interpolated midpoint frame on swapchain slot 0 without waiting, sleeping for the exact sub-frame interval (`15.8 ms`, `12.2 ms`, `7.8 ms`) on the present thread, and acquiring the real frame on overlap slot 1.
  * Fixed 1.5x (`40 → 60 FPS`) frame cadence judder by alternating between single synthesized `t=0.667` outputs on even frames and `t=0.333` + `8.3 ms` sleep + real frame pairs on odd frames.
  * Disabled `NR_PRESENT` direct swapchain attachment rendering (`nrp::mode = 0`) when ZeroFG is active.
  * Removed redundant `vkQueueWaitIdle(queue)` calls after every non-overlap frame present.
  * Changed default `frame_rate_vote` from `120` to `0` so MIUI/HyperOS does not lock 120 Hz displays to 60 Hz.
* **Automatic Gameplay vs. Menu Present Mode Switching (`vulkan_present.cpp`):**
  * Configured `create_swap()` and `present_body()` to keep boot screens and 2D menus in `FIFO` while dynamically switching to `MAILBOX` during active 3D gameplay (`xbg_recent_draws() >= 350.0`).
* **Exact 40 Hz & 80 Hz NVN Pacing (`hle_nvn.c`):**
  * Removed `static` caching in `present_cap_hz()` so `DM_PRESENT_MAX_HZ` is re-read live, and updated `present_auto_hz()` to return `40.0` and `80.0` (or any rate with `DM_PRESENT_EXACT=1`) directly without integer divisor rounding.

#### Async Pipeline & Cache Eviction Fixes
* **Async Pipeline Mode 2 Filtering (`xbg_game.cpp`):**
  * Added `warm::async_mode` (`DM_GFX_ASYNC_PIPELINES=2`) and per-draw vertex/instance tracking (`OP_DRAW` / `OP_DRAW_IDX`) so single-instance UI quads (`<= 6` vertices without depth test) and blended HUD draws (`format == 0x35`) compile synchronously while 3D world pipelines compile asynchronously—fixing invisible HUD/menu elements on first draw.
  * Capped `async_q` at `1,024` pending jobs and pruned `warm::ready` to `512` entries when reaching `1,024`.
* **Cache Eviction & Warmup Caps (`xbg_game.cpp`, `nb_pipe.h`):**
  * Fixed pipeline eviction from `if (pipeline_objects.size() == pipeline_object_limit)` to `while (pipeline_objects.size() == pipeline_object_limit)` so lowering `pipeline_object_limit` live safely evicts excess entries.
  * Expanded `nb_pipe.h` memo tables (`NBP_IDS = 4,096`, `NBP_DHASH = 8,192`, `NBP_ENTRIES = 131,072`, `NBP_SLOTS = 262,144`) and raised `DM_GFX_PIPE_LIMIT` max to `131,072`.
  * Capped `warmup.list` at `512 KB` in `warm::flush()` to prevent startup stalls from oversized cache logs.

#### Filesystem, Cheat Probe & Driver Compatibility Fixes
* **Multi-Mount RomFS Indexing & Overlay Priority (`hle_fs.c`):**
  * Converted `g_ri` to per-mount `g_ri[MAX_MOUNT]` arrays, enabled `DM_FS_ROM_INDEX=1` by default across all builds, and added `ovi_scan()` / `ovi_has()` so `DM_ROMFS_OVERLAY` files (`patch-cn` / `.ini` tweaks) bypass the RomFS index and never get shadowed.
  * Short-circuited `guest_name()` on `/storage/` and `/sdcard/` paths to skip `getxattr` syscalls, added `access(hp2, F_OK)` before opening `.holes` files in `dm_data_logical_size()`, updated `g_mnt[i].dir` on non-transactional remounts in `mount_ex()`, and cleared `g_ri_ready[i]` on `Unmount`.
* **Cheat Engine Rescan & Queue Fixes (`hle_bl2_probe.c`):**
  * Expanded `find_array()` scan limit from `200,000` to `800,000` entries and locked onto the global `GNames` `TArray` header (`g_gnames_sym`) in `.bss` for instant rescans.
  * Replaced single-line `cheat.req` reads with a 16-entry circular queue (`q_lines`) polled every 8 frames, and gated `touch.log` behind `DM_TOUCH_LOG=1`.
* **Custom Driver Loading & Full English Localization (`vk_driver.c`, `.gitmodules`, `AndroidManifest.xml`, Java/XML/i18n):**
  * Pointed `third_party/libadrenotools` to `cyemac1995/libadrenotoolsCy` (`commit 6ba29ef`), enabled `android:extractNativeLibs="true"`, logged `g_linkernsbypass_diag`, fixed `verify_custom()` mapping checks, and enabled `DM_VK_DRIVER_DIRECT=1` direct ICD fallback for Android 17 / HyperOS 4.
  * Translated all Java UI classes, XML string resources, cheat commands, graphics settings, and i18n tables (`ui_text.tsv`, `dm_i18n_tab.h`, `UiText.ts`) to English and updated default storage paths to `Download/Borderlands2Mobile`.
