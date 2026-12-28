> Borderlands 2 Mobile — Game Extraction & Shader Conversion Guide

Important: You must extract your game files and pre-translate the base shader pack on PC first. While 0.7.0-en_fork includes libdmsh_xlate.so for on-the-fly translation of occasional missing shaders (such as untranslated DLC shaders or rare effects), it translates shaders one-by-one when drawn—deleting shaders.xgspack without pre-built shaders will not batch-convert the game and will cause heavy stutter.

1. Tools Used in This Pipeline


Dumping & Extraction Tools (External)
```ini
• nxdumptool — Switch homebrew to dump your base game, update, and DLCs to .nsp or .xci.
• Lockpick_RCM — Switch payload to dump your prod.keys.
• hactool or nstool — PC command-line tools to decrypt and extract exefs and romfs from your .nsp / .xci dumps using prod.keys.
```
Repository Tools (Included in This Repo)
Script / Tool	Purpose
```ini
**dm/tools/patch_nso.py**
	-Statically patches Switch main and sdk ExeFS binaries into Android *.patched.bin, *.fixups.tsv, and *.gates.tsv files (DM_TARGET=android).
**tools/bl2_oodle_job.py**
	-Builds (build) and unpacks (rebuild) Oodle-compressed .xxx UE3 packages using the game's own decoder.
**tools/bl2_shader_jobs.py**
	-Scans decoded .xxx packages and GlobalShaderCache-Switch.bin to collect Maxwell shader jobs (shaders-jobs).
**dm/gfx/tools/dmsh_vk_xc2.py**
	-atch-translates collected shader jobs into Vulkan <key>.xgs bundles using dmsh_xlate + spirv-opt / spirv-val.
**tools/setup_bl2.ps1**
	-PowerShell helper that runs patch_nso.py and dmsh_vk_xc2.py together into one output directory.
**dm/gfx/tools/dmsh_xlate/**
	-.NET 10 Ryujinx-based Maxwell-to-SPIR-V shader translator (also bundled in 0.7.0-en_fork as libdmsh_xlate.so to catch any remaining missing shaders at runtime).
```

2. PC Prerequisites
```ini
• Your own Switch dump: Base game .nsp/.xci, update .nsp, optional DLC .nsps, and prod.keys
• Python 3.10+ with capstone and lz4:powershell
pip install capstone lz4
• .NET 10 SDK (required to build dmsh_xlate)
• SPIRV-Tools (spirv-opt & spirv-val) — included in your Android NDK under ndk/<version>/shader-tools/windows-x86_64/
```
3. Step-by-Step PC Setup (NSP → Phone Folder)


Step 1: Extract exefs and romfs from Your .nsp Dump

Use hactool or nstool with your prod.keys to unpack your base game + update .nsp (and any DLC .nsps):
```ini
• C:\dump\exefs\ → must contain main and sdk
• C:\dump\romfs\ → must contain WillowGame\CookedSwitch\... and GlobalShaderCache-Switch.bin
• C:\dump\aoc\<index>\ → (optional) extracted DLC RomFS folders
```
Step 2: Patch the Switch Binaries (dm/out/)

Run tools/setup_bl2.ps1 -SkipShaders first to generate dm/out/ (main.patched.bin, sdk.patched.bin, *.fixups.tsv, *.gates.tsv):
powershell
```ini
$env:DM_PYTHON = 'C:\path\to\python.exe'
powershell -File tools\setup_bl2.ps1 -Exefs C:\dump\exefs -OutDir C:\phone-dm -SkipShaders
```

Step 3: Decode Oodle-Compressed .xxx Packages

Borderlands 2 stores its Unreal Engine 3 packages with Oodle compression, which must be unpacked once using the game's own decoder:

1. Build the Oodle job list on PC:
```ini
python tools/bl2_oodle_job.py build work/bl2/oodle/job C:/dump/romfs/WillowGame/CookedSwitch/*.xxx
```
(Include decoded aoc .xxx packages here too if you want DLC shaders pre-translated.)

2. Run the decoder once on the phone:

Copy work/bl2/oodle/job to your phone, add DM_OODLE_JOB=/sdcard/Download/Borderlands2Mobile/job to dm/env, and launch the app once. The game will decode the packages into job.out and exit automatically. (Remove DM_OODLE_JOB from dm/env afterward.)

3. Rebuild the decoded packages on PC:
```ini
python tools/bl2_oodle_job.py rebuild work/bl2/oodle/job.out work/bl2/oodle/job.json work/bl2/decoded
Gamitin ang code nang may pag-iingat.
```
Step 4: Build dmsh_xlate & Translate All Shaders (dm/shaders/)

1. Build the C# Maxwell-to-SPIR-V translator:
```ini
dotnet build dm/gfx/tools/dmsh_xlate/dmsh_xlate.csproj -c Release
# Output: dm/gfx/tools/dmsh_xlate/bin/Release/net10.0/dmsh_xlate.exe
```
2. Collect all shader jobs from the decoded packages + GlobalShaderCache-Switch.bin:
```ini
python tools/bl2_shader_jobs.py work/bl2/decoded C:/dump/romfs/GlobalShaderCache-Switch.bin work/bl2/shaders-jobs
```
4. Translate all jobs into <key>.xgs bundles:powershell
```ini
$env:XLATE     = "dm/gfx/tools/dmsh_xlate/bin/Release/net10.0/dmsh_xlate.exe"
$env:SPIRV_OPT = "C:\path\to\ndk\shader-tools\windows-x86_64\spirv-opt.exe"
$env:SPIRV_VAL = "C:\path\to\ndk\shader-tools\windows-x86_64\spirv-val.exe"
$env:J         = "8"
python dm/gfx/tools/dmsh_vk_xc2.py work/bl2/shaders-jobs work/bl2/shaders-xgs
```

Step 5: Copy Everything to Your Phone

Copy your prepared folders into Internal Storage/Download/Borderlands2Mobile/:

• Auto-Packing & Live Fallback (0.7.0-en_fork): On your first launch with *.xgs files in dm/shaders/, the app automatically packs them into a single indexed shaders.xgspack archive and removes the loose files. If any individual shader (such as an un-translated DLC effect) is missing during play, libdmsh_xlate.so will translate that missing shader live and merge it into shaders.xgspack on the next launch.
If you want, I can update your main README.md and CHANGELOG.md with this exact clarification so users know libdmsh_xlate.so is a fallback for missing shaders rather than a replacement for the PC shader pack.
