package com.xiaoboluo.d2r;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

public class FrontMenu {
    // Any on-screen pad can be wired to the pause menu and the layout editor: DoomPadView (DOOM / XC2 / XC3) and D3PadView (Diablo III).
    public interface Pad {
        void reloadSettings();
        void releaseAll();
        void startEdit(Runnable done);
        void endEdit(boolean save);
        void resetLayout();
        boolean editing();
        String prefsName();
        String[] sliderKeys();
        int[] sliderDefaults();
        String[] presets();
        View view();
    }
    public interface Owner { FrontMenu frontMenu(); }

    public interface Quit { void quit(); }
    public interface OnSave { void onSave(boolean needRestart); }
    // Custom Vulkan driver manager (adrenotools: DriverManager.java, Vulkan-1.1.3-Driver-Support.md). Null = game built without driver support.
    public interface Driver { void open(Runnable onDismiss); String summary(); }
    private final Activity act;
    private final Pad pad;
    private final Quit quit;
    private final OnSave onSave;
    private final Driver driver;
    private final float dp;
    private AlertDialog dlg;
    private Runnable onOpen;

    public FrontMenu(Activity a, Pad pad, Quit q) { this(a, pad, q, null, null); }
    public FrontMenu(Activity a, Pad pad, Quit q, OnSave s) { this(a, pad, q, s, null); }
    public FrontMenu(Activity a, Pad pad, Quit q, OnSave s, Driver d) { act = a; this.pad = pad; quit = q; onSave = s; driver = d; dp = a.getResources().getDisplayMetrics().density; }
    // Called right before the pause menu shows (e.g. Xenoblade 3: pause the game while the menu is up).
    public void setOnOpen(Runnable r) { onOpen = r; }

    public void open() {
        if (dlg != null && dlg.isShowing()) return;
        if (onOpen != null) onOpen.run();
        pad.releaseAll();

        final SharedPreferences gfx = act.getSharedPreferences("doom_graphics", Context.MODE_PRIVATE);
        final SharedPreferences ctl = act.getSharedPreferences(pad.prefsName(), Context.MODE_PRIVATE);
        final String[] keys = pad.sliderKeys(); final int[] defs = pad.sliderDefaults(); final String[] presets = pad.presets();
        final boolean hasPresets = presets != null && presets.length >= 2;

        final boolean was720 = gfx.getBoolean("handheld_720p", true);
        final int wasAspect = gfx.getInt("aspect", 2);
        final int wasLang = gfx.getInt("bl2_lang", 0);
        final int wasLimit = gfx.getInt("fps_limit", 60);
        final boolean wasNoLimit = gfx.getBoolean("no_fps_limit", false);
        final boolean wasVib = gfx.getBoolean("vibration", false);
        final boolean wasLan = gfx.getBoolean("lan", true);
        final int wasZeroFg = gfx.getInt("zerofg_mode", 0);
        final int[] wasSliders = new int[keys.length];
        for (int i = 0; i < keys.length; i++) wasSliders[i] = ctl.getInt(keys[i], defs[i]);
        final int wasHudFps = ctl.getInt("hud_fps_mode", 2);
        final boolean wasHudMs = ctl.getBoolean("hud_ms", true);
        final boolean wasHudGpu = ctl.getBoolean("hud_gpu", true);
        final boolean wasHudCpu = ctl.getBoolean("hud_cpu", true);
        final boolean wasHudWatt = ctl.getBoolean("hud_watt", true);
        final boolean wasHudPct = ctl.getBoolean("hud_pct", true);
        final boolean wasHudTemp = ctl.getBoolean("hud_temp", true);
        final int wasHudPos = ctl.getInt("hud_pos", 1);
        final float wasLook = ctl.getFloat("look", 1.0f);
        final float wasDz = ctl.getFloat("move_dz", 0f);
        final boolean wasShown = ctl.getBoolean("shown", true);
        final boolean wasLookOn = ctl.getBoolean("look_on", true);
        final boolean wasAutoAdsFire = ctl.getBoolean("auto_ads_fire", true);
        final boolean wasAutoSprintLock = ctl.getBoolean("auto_sprint_lock", true);
        final int wasGearMode = ctl.getInt("gear_mode", DoomPadView.GEAR_NORMAL);
        final int wasGearAlpha = ctl.getInt("gear_alpha", DoomPadView.GEAR_ALPHA_DEFAULT);
        final int wasWheel = ctl.getInt("wheel_key", 0);
        final int wasMap = ctl.getInt("map_key", 0);
        final boolean hasFloat = pad instanceof DoomPadView && ((DoomPadView) pad).floatingOffered();
        final boolean defFloat = hasFloat && ((DoomPadView) pad).floatingDefault();
        final boolean wasFloat = ctl.getBoolean("float_stick", defFloat);
        final int wasFloatZone = ctl.getInt("float_zone", DoomPadView.FLOAT_ZONE_DEFAULT);
        final String wasPreset = hasPresets ? ctl.getString("preset", presets[0]) : null;
        final String defSkin = pad instanceof DoomPadView ? ((DoomPadView) pad).defaultSkin() : PadSkin.CLASSIC;
        final String wasSkin = ctl.getString("skin", defSkin);
        final boolean wasSplit = ctl.getBoolean("split", false);
        final boolean wasHideStick = ctl.getBoolean("hide_left_stick", DmActivity.BL2);
        final boolean wasAutoHide = ctl.getBoolean("pad_autohide", false);
        final int wasAutoHideSec = ctl.getInt("pad_autohide_s", 5);
        final boolean wasTick = ctl.getBoolean("tick", false);
        final int wasLayoutMode = ctl.getInt("layout_mode", 1);
        final boolean wasSkillIcons = ctl.getBoolean("skill_icons", false);
        final float wasDepthScale = ctl.getFloat("depth_scale", 0.72f);
        final boolean wasMenuDpad = ctl.getBoolean("menu_dpad", false);

        LinearLayout root = new LinearLayout(act);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p(20), p(16), p(20), p(12));

        TextView title = new TextView(act);
        title.setText("Settings");
        title.setTextColor(0xffffffff);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(0, 0, 0, p(10));
        root.addView(title);

        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        LinearLayout body = new LinearLayout(act);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, p(10), p(8));
        scroll.addView(body);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, sp);

        // [BL2] Cheats button at top of menu
        if (DmActivity.BL2) {
            body.addView(wideButton("Cheats...", v -> {
                if (dlg != null) dlg.dismiss();
                Bl2Cheat.open(act);
            }));
        }

        // [BL2] Game language (applied via NX nn::oe::GetDesiredLanguage on next launch; built-in to the game, no separate language pack)
        final RadioGroup langGroup;
        if (DmActivity.BL2) {
            body.addView(section("Game language (text and voice) (applies on next launch)"));
            langGroup = radioGroup(new String[] {"As in the system", "Русский", "English (US)", "English (UK)"}, wasLang, true);
            body.addView(langGroup);
            body.addView(hint("All languages are built into the game (no language pack needed); takes effect on next launch."));
        } else langGroup = null;

        // Resolution (Docked 2000x900 vs Handheld 1600x720) — applies on next launch
        body.addView(section("Game resolution (Switch mode) (applies on next launch)"));
        final RadioGroup resGroup = radioGroup(
                new String[] {"Docked mode: 2000×900", "Handheld mode: 1600×720 (lower GPU load)"},
                was720 ? 1 : 0, false);
        body.addView(resGroup);
        body.addView(hint("The game selects its own render resolution per Switch mode; display hardware scales it to the screen."));

        // Picture shape: 16:9 letterboxed, stretched to full screen, or widescreen (renders at the screen's aspect ratio on next launch)
        final RadioGroup aspectGroup;
        if (DmActivity.BL2) {
            body.addView(section("Picture shape:"));
            aspectGroup = radioGroup(
                    new String[] {"16:9, black bars on sides", "Stretch to fill screen", "Widescreen: wider side FOV (next launch)"},
                    Math.max(0, Math.min(2, wasAspect)), false);
            body.addView(aspectGroup);
            body.addView(hint("Widescreen renders to the screen aspect ratio (e.g., Docked 2000×900, Handheld 1600×720): wider peripheral view with HUD pinned to screen edges. Requires restart; stays 16:9 letterboxed until then."));
        } else aspectGroup = null;

        // Frame rate limit — applies immediately
        body.addView(section("Frame rate limit (applies immediately)"));
        final RadioGroup fpsGroup = radioGroup(new String[] {"30", "60"}, wasLimit <= 30 ? 0 : 1, true);
        body.addView(fpsGroup);
        final CheckBox noLimitBox = checkbox("Unlimited (don't cap at 60 FPS)", wasNoLimit);
        noLimitBox.setVisibility(View.GONE);
        body.addView(hint("30 saves power and reduces heat. The game runs natively at 60 FPS (same as Switch); higher caps are not supported."));

        // [BL2] ZeroFG Vulkan Frame Generation (2x interpolation)
        final RadioGroup zeroFgGroup;
        if (DmActivity.BL2) {
            body.addView(section("Frame Generation (ZeroFG) (applies immediately)"));
            zeroFgGroup = radioGroup(
                    new String[] {"Off (Native rendering)", "2x: 30 → 60 FPS (Recommended, low heat)", "2x: 60 → 120 FPS (Requires 120 Hz)"},
                    Math.max(0, Math.min(2, wasZeroFg)), false);
            body.addView(zeroFgGroup);
            body.addView(hint("Interpolates intermediate frames on a dedicated Vulkan 1.3 queue. 30 → 60 FPS locks base cadence to 30 FPS for smooth 60 FPS output with low heat."));
        } else zeroFgGroup = null;

        // Custom Vulkan driver (adrenotools, e.g. Turnip; DriverManager.java)
        if (driver != null) {
            body.addView(section("Custom Vulkan driver (applies on next launch)"));
            final TextView drvStatus = hint(driver.summary());
            body.addView(drvStatus);
            body.addView(wideButton("Manage drivers...", v -> {
                if (dlg != null) dlg.dismiss();
                driver.open(this::open);
            }));
            body.addView(hint("Place driver packages (adrenotools: meta.json + .so, or .zip) in Download/Borderlands2Mobile/drivers/."));
        }

        // Vibration — applies on next launch (Switch HID handles are given once at startup)
        final CheckBox vibBox = checkbox("Vibration (applies on next launch)", wasVib);
        vibBox.setPadding(0, p(12), 0, p(2));
        body.addView(vibBox);

        // Local multiplayer over Wi-Fi — applies on next launch (the socket is only opened once a multiplayer menu is entered)
        final CheckBox lanBox = checkbox("Local multiplayer over Wi-Fi (applies on next launch)", wasLan);
        lanBox.setPadding(0, p(8), 0, p(2));
        body.addView(lanBox);
        body.addView(hint("Play local co-op between phones on the same Wi-Fi or hotspot. No connection opens until you host or search for a local game."));

        // HUD Telemetry Bar (applies immediately)
        body.addView(section("HUD Telemetry Bar (Top One-Line) (applies immediately)"));
        final RadioGroup hudFpsGroup = radioGroup(
                new String[] {"FPS: Off", "Real FPS (e.g. 30FPS)", "Fake FPS / Frame Gen (e.g. 60FPS (FG))"},
                Math.max(0, Math.min(2, wasHudFps)), false);
        body.addView(hudFpsGroup);

        final CheckBox hudMsBox = checkbox("Show Frame Time (ms)", wasHudMs);
        hudMsBox.setPadding(0, p(4), 0, p(2));
        body.addView(hudMsBox);

        final CheckBox hudGpuBox = checkbox("Show GPU Load (G0.00)", wasHudGpu);
        hudGpuBox.setPadding(0, p(2), 0, p(2));
        body.addView(hudGpuBox);

        final CheckBox hudCpuBox = checkbox("Show CPU Load (C0.00)", wasHudCpu);
        hudCpuBox.setPadding(0, p(2), 0, p(2));
        body.addView(hudCpuBox);

        final CheckBox hudWattBox = checkbox("Show Battery Power (e.g. (2.82W))", wasHudWatt);
        hudWattBox.setPadding(0, p(2), 0, p(2));
        body.addView(hudWattBox);

        final CheckBox hudPctBox = checkbox("Show Battery Percentage (%)", wasHudPct);
        hudPctBox.setPadding(0, p(2), 0, p(2));
        body.addView(hudPctBox);

        final CheckBox hudTempBox = checkbox("Show Battery Temperature (°C)", wasHudTemp);
        hudTempBox.setPadding(0, p(2), 0, p(4));
        body.addView(hudTempBox);

        final RadioGroup hudPosGroup = radioGroup(
                new String[] {"Top Left", "Top Middle", "Top Right"},
                Math.max(0, Math.min(2, wasHudPos)), true);
        body.addView(hudPosGroup);
        body.addView(hint("Displays compact 10dp green telemetry in one line on top of screen with 50% dark background."));

        // [BL2] Touch vs Controller layout mode
        final RadioGroup layoutModeGroup;
        final CheckBox skillIconsBox, hideStickBox;
        final SeekBar depthBar;
        final TextView depthLabel;
        final RadioGroup menuDpadGroup;
        if (DmActivity.BL2) {
            body.addView(section("Control layout (applies immediately)"));
            layoutModeGroup = radioGroup(new String[] {"Touchscreen", "Controller (Joy-Con)"}, wasLayoutMode == 0 ? 0 : 1, false);
            body.addView(layoutModeGroup);
            body.addView(hint("Touchscreen: left stick appears under left thumb; hold on world to move there, double-tap to dodge; skills on right (A main, B, X, Y, R, ZR), L = potion. MENU toggles menu gestures: swipe to navigate, tap = A, hold = hold A, B remains a button."));
            skillIconsBox = checkbox("Show skill icons on buttons (applies immediately)", wasSkillIcons);
            skillIconsBox.setPadding(0, p(6), 0, p(2));
            body.addView(skillIconsBox);
            hideStickBox = checkbox("Show left stick only while touching (like D2R Mobile) (applies immediately)", wasHideStick);
            hideStickBox.setPadding(0, p(4), 0, p(2));
            body.addView(hideStickBox);
            body.addView(hint("Copies skill icons from the game HUD (bottom-left) onto matching letter buttons every second; buttons without a matching HUD icon stay unchanged."));
            int dPct = Math.round(wasDepthScale * 100);
            depthLabel = label(String.format(java.util.Locale.ROOT, "Depth correction: %d%%", dPct));
            depthBar = seek(30, 150, dPct);
            body.addView(depthLabel);
            body.addView(depthBar);
            body.addView(hint("Your character walks from screen center toward your held finger. Depth correction compensates for camera tilt: lower values make taps above/below center move more vertically."));
            body.addView(section("Menu mode swipe acts as (applies immediately)"));
            menuDpadGroup = radioGroup(new String[] {"Left stick", "D-Pad"}, wasMenuDpad ? 1 : 0, true);
            body.addView(menuDpadGroup);
        } else { layoutModeGroup = null; skillIconsBox = null; hideStickBox = null; depthBar = null; depthLabel = null; menuDpadGroup = null; }

        // On-screen controls (applied live as they are moved; Cancel puts them back)
        body.addView(section("On-screen controls"));
        final SeekBar[] bars = new SeekBar[keys.length];
        for (int i = 0; i < keys.length; i++) {
            final int idx = i;
            String name = "opacity".equals(keys[i]) ? "Controls' opacity" : "size".equals(keys[i]) ? "Controls' size" : keys[i];
            int min = "opacity".equals(keys[i]) ? 5 : "size".equals(keys[i]) ? 60 : 0;
            int max = "opacity".equals(keys[i]) ? 100 : "size".equals(keys[i]) ? 160 : 100;
            final TextView lbl = label(name + ": " + wasSliders[i] + "%");
            bars[i] = seek(min, max, wasSliders[i]);
            bars[i].setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int v, boolean u) {
                    lbl.setText(name + ": " + v + "%");
                    ctl.edit().putInt(keys[idx], v).apply();
                    pad.reloadSettings();
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            body.addView(lbl);
            body.addView(bars[i]);
        }

        // Open the layout editor (drags controls over the live game frame; returns here when done)
        body.addView(wideButton("Edit the layout...", v -> {
            if (dlg != null) dlg.dismiss();
            pad.startEdit(this::open);
        }));

        // Layout preset: DOOM's pad vs nx2android's ergonomic Switch layout (Xenoblade 3's default)
        final RadioGroup presetGroup;
        if (hasPresets) {
            body.addView(section("Layout preset"));
            String[] pNames = new String[presets.length];
            int pSel = 0;
            for (int i = 0; i < presets.length; i++) {
                pNames[i] = DoomPadView.PRESET_GAME.equals(presets[i]) ? "DOOM (original)"
                        : DoomPadView.PRESET_SWITCH.equals(presets[i]) ? "Ergonomic Switch" : presets[i];
                if (presets[i].equals(wasPreset)) pSel = i;
            }
            presetGroup = radioGroup(pNames, pSel, false);
            body.addView(presetGroup);
        } else presetGroup = null;

        // Skin: classic outlines or one of nx2android's 26 packs (PadSkin.java, from assets/skins/)
        final PadSkin skinList = new PadSkin(act);
        final String[] skinIds = new String[skinList.packs.size() + 1];
        String[] skinNames = new String[skinIds.length];
        skinIds[0] = PadSkin.CLASSIC; skinNames[0] = "Classic (outlines)";
        int skinSel = 0;
        for (int i = 0; i < skinList.packs.size(); i++) {
            PadSkin.Pack pk = skinList.packs.get(i);
            skinIds[i + 1] = pk.id; skinNames[i + 1] = pk.name;
            if (pk.id.equals(wasSkin)) skinSel = i + 1;
        }
        final RadioGroup skinGroup;
        if (skinIds.length > 1) {
            body.addView(section("Button skin"));
            skinGroup = radioGroup(skinNames, skinSel, false);
            body.addView(skinGroup);
        } else skinGroup = null;

        final CheckBox splitBox = checkbox("Separate ABXY and D-pad buttons", wasSplit);
        splitBox.setPadding(0, p(10), 0, p(2));
        body.addView(splitBox);
        body.addView(hint("Places A, B, X, Y and the four D-pad directions individually in the layout editor instead of as groups."));

        // [BL2] Auto-hide on-screen controls after N seconds of no touch (only the gear stays; any tap brings them back)
        final CheckBox autoHideBox;
        final SeekBar autoHideBar;
        if (DmActivity.BL2) {
            autoHideBox = checkbox("Auto-hide buttons when idle", wasAutoHide);
            autoHideBox.setPadding(0, p(10), 0, p(2));
            body.addView(autoHideBox);
            final TextView ahLbl = label("Hide after: " + wasAutoHideSec + "s");
            autoHideBar = seek(2, 30, wasAutoHideSec);
            autoHideBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int v, boolean u) {
                    ahLbl.setText("Hide after: " + v + "s");
                    ctl.edit().putInt("pad_autohide_s", v).apply();
                    pad.reloadSettings();
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            body.addView(ahLbl);
            body.addView(autoHideBar);
            body.addView(hint("Hides the controls after the set idle time (leaving only the gear); any tap brings them back. With a physical controller, controls always auto-hide after 10s."));
        } else { autoHideBox = null; autoHideBar = null; }

        final CheckBox tickBox = checkbox("Vibrate on button press", wasTick);
        tickBox.setPadding(0, p(10), 0, p(2));
        body.addView(tickBox);
        body.addView(hint("Short haptic click when pressing an on-screen button (follows the system Touch Feedback setting)."));

        // Settings button look (faded keeps it out of the way; a slider sets how visible, full while pressed)
        body.addView(section("Settings button (applies immediately)"));
        final RadioGroup gearGroup = radioGroup(
                new String[] {"Normal", "Faded"},
                wasGearMode == DoomPadView.GEAR_NORMAL ? 0 : 1, true);
        body.addView(gearGroup);
        body.addView(hint("Faded: barely visible, works as before; set how visible with the slider below."));
        final TextView gearAlphaLbl = label("Faded visibility: " + wasGearAlpha + "%");
        final SeekBar gearAlphaBar = seek(1, 100, wasGearAlpha);
        gearAlphaBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                gearAlphaLbl.setText("Faded visibility: " + v + "%");
                ctl.edit().putInt("gear_alpha", v).apply();
                pad.reloadSettings();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(gearAlphaLbl);
        body.addView(gearAlphaBar);

        // Touch look sensitivity (25% .. 300%, default 100%)
        int lookPct = Math.round(wasLook * 100);
        final TextView lookLbl = label("Touch look sensitivity: " + lookPct + "%");
        final SeekBar lookBar = seek(25, 300, lookPct);
        lookBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                lookLbl.setText("Touch look sensitivity: " + v + "%");
                ctl.edit().putFloat("look", v / 100f).apply();
                pad.reloadSettings();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(lookLbl);
        body.addView(lookBar);

        // Move stick dead-zone compensation (0% .. 40%, default 0%: the stick is already linear)
        int dzPct = Math.round(wasDz * 100);
        final TextView dzLbl = label("Move stick dead-zone offset: " + dzPct + "%");
        final SeekBar dzBar = seek(0, 40, dzPct);
        dzBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                dzLbl.setText("Move stick dead-zone offset: " + v + "%");
                ctl.edit().putFloat("move_dz", v / 100f).apply();
                pad.reloadSettings();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        body.addView(dzLbl);
        body.addView(dzBar);

        final CheckBox shownBox = checkbox("Show on-screen controls", wasShown);
        shownBox.setPadding(0, p(10), 0, p(2));
        body.addView(shownBox);

        final CheckBox lookBox = checkbox("Touch look (drag screen to turn camera)", wasLookOn);
        lookBox.setPadding(0, p(6), 0, p(2));
        body.addView(lookBox);

        final CheckBox autoAdsFireBox = checkbox("Auto ADS when pressing Fire (ZR)", wasAutoAdsFire);
        autoAdsFireBox.setPadding(0, p(6), 0, p(2));
        body.addView(autoAdsFireBox);

        final CheckBox autoSprintLockBox = checkbox("Auto Sprint Lock (drag stick up & hold)", wasAutoSprintLock);
        autoSprintLockBox.setPadding(0, p(6), 0, p(2));
        body.addView(autoSprintLockBox);

        // [issue #40] Floating move stick ("as in Diablo III's pad"): only shown for ports that offer it (DOOM 2016)
        final CheckBox floatBox; final SeekBar floatBar;
        if (hasFloat) {
            floatBox = checkbox("Floating move stick (touch anywhere on the left to walk)", wasFloat);
            floatBox.setPadding(0, p(10), 0, p(2));
            body.addView(floatBox);
            final TextView fzLbl = label("Floating stick area: left " + wasFloatZone + "% of screen");
            floatBar = seek(DoomPadView.FLOAT_ZONE_MIN, DoomPadView.FLOAT_ZONE_MAX, wasFloatZone);
            floatBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int v, boolean u) {
                    fzLbl.setText("Floating stick area: left " + v + "% of screen");
                    ctl.edit().putInt("float_zone", v).apply();
                    pad.reloadSettings();
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            body.addView(fzLbl);
            body.addView(floatBar);
            body.addView(hint("A finger touching down on an empty spot inside this area places the move stick under it. Off = fixed stick."));
        } else { floatBox = null; floatBar = null; }

        // Weapon wheel steering: hold a button (R in DOOM) and drag to aim the right stick (GitHub issue #34)
        final int[] wheelKeys = {0, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_F};
        int wSel = 0;
        for (int i = 1; i < wheelKeys.length; i++) if (wheelKeys[i] == wasWheel) wSel = i;
        body.addView(section("Weapon wheel (drag while held steers right stick)"));
        final RadioGroup wheelGroup = radioGroup(new String[] {"Off", "R", "L", "X", "Y"}, wSel, true);
        body.addView(wheelGroup);

        // [issue #40] 3D map mode: tapping this button toggles touch look onto the right stick (DOOM's "-" dossier map); B ends it
        final int[] mapKeys = {0, KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_E};
        int mSel = 0;
        for (int i = 1; i < mapKeys.length; i++) if (mapKeys[i] == wasMap) mSel = i;
        body.addView(section("Map mode (button toggles touch look to right stick)"));
        final RadioGroup mapGroup = radioGroup(new String[] {"Off", "-", "+", "L", "R"}, mSel, true);
        body.addView(mapGroup);
        body.addView(hint("Turn on before rotating a 3D map; B turns it off."));

        // Live preview for the radio buttons and check boxes
        fpsGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            gfx.edit().putInt("fps_limit", idx == 0 ? 30 : 60).apply();
        });
        noLimitBox.setOnCheckedChangeListener((b, c) -> gfx.edit().putBoolean("no_fps_limit", c).apply());
        if (zeroFgGroup != null) zeroFgGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            gfx.edit().putInt("zerofg_mode", idx).apply();
            if (idx == 1) {
                gfx.edit().putInt("fps_limit", 30).apply();
                ((RadioButton) fpsGroup.getChildAt(0)).setChecked(true);
            } else if (idx == 2) {
                gfx.edit().putInt("fps_limit", 60).apply();
                ((RadioButton) fpsGroup.getChildAt(1)).setChecked(true);
            }
        });
        hudFpsGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("hud_fps_mode", idx).putBoolean("fps", idx > 0).apply(); pad.reloadSettings();
        });
        hudMsBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_ms", c).apply(); pad.reloadSettings(); });
        hudGpuBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_gpu", c).apply(); pad.reloadSettings(); });
        hudCpuBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_cpu", c).apply(); pad.reloadSettings(); });
        hudWattBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_watt", c).apply(); pad.reloadSettings(); });
        hudPctBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_pct", c).apply(); pad.reloadSettings(); });
        hudTempBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hud_temp", c).apply(); pad.reloadSettings(); });
        hudPosGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("hud_pos", idx).apply(); pad.reloadSettings();
        });
        if (layoutModeGroup != null) layoutModeGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("layout_mode", idx).apply(); pad.reloadSettings();
        });
        if (skillIconsBox != null) skillIconsBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("skill_icons", c).apply(); pad.reloadSettings(); });
        if (hideStickBox != null) hideStickBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("hide_left_stick", c).apply(); pad.reloadSettings(); });
        if (depthBar != null) depthBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int v, boolean u) {
                depthLabel.setText(String.format(java.util.Locale.ROOT, "Depth correction: %d%%", v));
                ctl.edit().putFloat("depth_scale", v / 100f).apply(); pad.reloadSettings();
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        if (menuDpadGroup != null) menuDpadGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putBoolean("menu_dpad", idx == 1).apply(); pad.reloadSettings();
        });
        gearGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("gear_mode", idx == 0 ? DoomPadView.GEAR_NORMAL : DoomPadView.GEAR_FADED).apply();
            pad.reloadSettings();
        });
        shownBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("shown", c).apply(); pad.reloadSettings(); });
        lookBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("look_on", c).apply(); pad.reloadSettings(); });
        autoAdsFireBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("auto_ads_fire", c).apply(); pad.reloadSettings(); });
        autoSprintLockBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("auto_sprint_lock", c).apply(); pad.reloadSettings(); });
        if (floatBox != null) floatBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("float_stick", c).apply(); pad.reloadSettings(); });
        if (presetGroup != null) presetGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            if (idx >= 0 && idx < presets.length) { ctl.edit().putString("preset", presets[idx]).apply(); pad.reloadSettings(); }
        });
        if (skinGroup != null) skinGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            if (idx >= 0 && idx < skinIds.length) { ctl.edit().putString("skin", skinIds[idx]).apply(); pad.reloadSettings(); }
        });
        splitBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("split", c).apply(); pad.reloadSettings(); });
        if (autoHideBox != null) autoHideBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("pad_autohide", c).apply(); pad.reloadSettings(); });
        tickBox.setOnCheckedChangeListener((b, c) -> { ctl.edit().putBoolean("tick", c).apply(); pad.reloadSettings(); });
        wheelGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("wheel_key", idx >= 0 && idx < wheelKeys.length ? wheelKeys[idx] : 0).apply();
            pad.reloadSettings();
        });
        mapGroup.setOnCheckedChangeListener((g, id) -> {
            int idx = g.indexOfChild(g.findViewById(id));
            ctl.edit().putInt("map_key", idx >= 0 && idx < mapKeys.length ? mapKeys[idx] : 0).apply();
            pad.reloadSettings();
        });

        // Bottom bar: Quit the game on the left, Cancel / Save on the right
        LinearLayout bar = new LinearLayout(act);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(0, p(10), 0, 0);

        Button quitBtn = actionButton("Quit the game", 0xffe06060, false);
        quitBtn.setVisibility(View.GONE);
        bar.addView(quitBtn);
        View spacer = new View(act);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        Button cancelBtn = actionButton("Cancel", 0xffcccccc, false);
        cancelBtn.setOnClickListener(v -> {
            gfx.edit().putInt("fps_limit", wasLimit).putBoolean("no_fps_limit", wasNoLimit).putInt("zerofg_mode", wasZeroFg).apply();
            SharedPreferences.Editor ce = ctl.edit();
            for (int i = 0; i < keys.length; i++) ce.putInt(keys[i], wasSliders[i]);
            ce.putInt("hud_fps_mode", wasHudFps).putBoolean("fps", wasHudFps > 0)
              .putBoolean("hud_ms", wasHudMs).putBoolean("hud_gpu", wasHudGpu).putBoolean("hud_cpu", wasHudCpu)
              .putBoolean("hud_watt", wasHudWatt).putBoolean("hud_pct", wasHudPct).putBoolean("hud_temp", wasHudTemp)
              .putInt("hud_pos", wasHudPos).putFloat("look", wasLook).putFloat("move_dz", wasDz)
              .putBoolean("shown", wasShown).putBoolean("look_on", wasLookOn).putBoolean("auto_ads_fire", wasAutoAdsFire).putBoolean("auto_sprint_lock", wasAutoSprintLock)
              .putInt("gear_mode", wasGearMode).putInt("gear_alpha", wasGearAlpha)
              .putInt("wheel_key", wasWheel).putInt("map_key", wasMap)
              .putBoolean("float_stick", wasFloat).putInt("float_zone", wasFloatZone)
              .putBoolean("split", wasSplit).putBoolean("hide_left_stick", wasHideStick).putBoolean("pad_autohide", wasAutoHide)
              .putInt("pad_autohide_s", wasAutoHideSec).putBoolean("tick", wasTick)
              .putInt("layout_mode", wasLayoutMode).putBoolean("skill_icons", wasSkillIcons)
              .putFloat("depth_scale", wasDepthScale).putBoolean("menu_dpad", wasMenuDpad);
            if (hasPresets) ce.putString("preset", wasPreset);
            ce.putString("skin", wasSkin);
            ce.apply();
            pad.reloadSettings();
            dlg.dismiss();
        });
        bar.addView(cancelBtn);

        Button saveBtn = actionButton("Save", 0xffffffff, true);
        saveBtn.setOnClickListener(v -> {
            boolean want720 = resGroup.indexOfChild(resGroup.findViewById(resGroup.getCheckedRadioButtonId())) == 1;
            int wantAspect = aspectGroup == null ? 0 : aspectGroup.indexOfChild(aspectGroup.findViewById(aspectGroup.getCheckedRadioButtonId()));
            int wantLang = langGroup == null ? 0 : langGroup.indexOfChild(langGroup.findViewById(langGroup.getCheckedRadioButtonId()));
            int wantLimit = fpsGroup.indexOfChild(fpsGroup.findViewById(fpsGroup.getCheckedRadioButtonId())) == 0 ? 30 : 60;
            boolean wantNoLimit = noLimitBox.isChecked();
            boolean wantVib = vibBox.isChecked();
            boolean wantLan = lanBox.isChecked();
            int wantZeroFg = zeroFgGroup == null ? 0 : zeroFgGroup.indexOfChild(zeroFgGroup.findViewById(zeroFgGroup.getCheckedRadioButtonId()));
            if (wantZeroFg == 1) wantLimit = 30;
            else if (wantZeroFg == 2) wantLimit = 60;
            gfx.edit().putBoolean("handheld_720p", want720).putInt("aspect", wantAspect).putInt("bl2_lang", wantLang)
                    .putInt("fps_limit", wantLimit).putBoolean("no_fps_limit", wantNoLimit)
                    .putBoolean("vibration", wantVib).putBoolean("lan", wantLan).putInt("zerofg_mode", wantZeroFg).apply();
            SharedPreferences.Editor ce = ctl.edit();
            for (int i = 0; i < keys.length; i++) ce.putInt(keys[i], bars[i].getProgress());
            int wantHudFps = hudFpsGroup.indexOfChild(hudFpsGroup.findViewById(hudFpsGroup.getCheckedRadioButtonId()));
            int wantHudPos = hudPosGroup.indexOfChild(hudPosGroup.findViewById(hudPosGroup.getCheckedRadioButtonId()));
            ce.putInt("hud_fps_mode", wantHudFps).putBoolean("fps", wantHudFps > 0)
              .putBoolean("hud_ms", hudMsBox.isChecked()).putBoolean("hud_gpu", hudGpuBox.isChecked()).putBoolean("hud_cpu", hudCpuBox.isChecked())
              .putBoolean("hud_watt", hudWattBox.isChecked()).putBoolean("hud_pct", hudPctBox.isChecked()).putBoolean("hud_temp", hudTempBox.isChecked())
              .putInt("hud_pos", wantHudPos).putFloat("look", lookBar.getProgress() / 100f)
              .putFloat("move_dz", dzBar.getProgress() / 100f).putBoolean("shown", shownBox.isChecked())
              .putBoolean("look_on", lookBox.isChecked()).putBoolean("auto_ads_fire", autoAdsFireBox.isChecked()).putBoolean("auto_sprint_lock", autoSprintLockBox.isChecked())
              .putInt("gear_mode", gearGroup.indexOfChild(gearGroup.findViewById(gearGroup.getCheckedRadioButtonId())) == 0
                      ? DoomPadView.GEAR_NORMAL : DoomPadView.GEAR_FADED)
              .putInt("gear_alpha", gearAlphaBar.getProgress());
            int wi = wheelGroup.indexOfChild(wheelGroup.findViewById(wheelGroup.getCheckedRadioButtonId()));
            ce.putInt("wheel_key", wi >= 0 && wi < wheelKeys.length ? wheelKeys[wi] : 0);
            int mi = mapGroup.indexOfChild(mapGroup.findViewById(mapGroup.getCheckedRadioButtonId()));
            ce.putInt("map_key", mi >= 0 && mi < mapKeys.length ? mapKeys[mi] : 0);
            if (hasFloat) ce.putBoolean("float_stick", floatBox.isChecked()).putInt("float_zone", floatBar.getProgress());
            if (presetGroup != null) {
                int pi = presetGroup.indexOfChild(presetGroup.findViewById(presetGroup.getCheckedRadioButtonId()));
                if (pi >= 0 && pi < presets.length) ce.putString("preset", presets[pi]);
            }
            if (skinGroup != null) {
                int si = skinGroup.indexOfChild(skinGroup.findViewById(skinGroup.getCheckedRadioButtonId()));
                if (si >= 0 && si < skinIds.length) ce.putString("skin", skinIds[si]);
            }
            ce.putBoolean("split", splitBox.isChecked()).putBoolean("tick", tickBox.isChecked());
            if (hideStickBox != null) ce.putBoolean("hide_left_stick", hideStickBox.isChecked());
            if (autoHideBox != null) ce.putBoolean("pad_autohide", autoHideBox.isChecked()).putInt("pad_autohide_s", autoHideBar.getProgress());
            if (layoutModeGroup != null) ce.putInt("layout_mode", layoutModeGroup.indexOfChild(layoutModeGroup.findViewById(layoutModeGroup.getCheckedRadioButtonId())));
            if (skillIconsBox != null) ce.putBoolean("skill_icons", skillIconsBox.isChecked());
            if (depthBar != null) ce.putFloat("depth_scale", depthBar.getProgress() / 100f);
            if (menuDpadGroup != null) ce.putBoolean("menu_dpad", menuDpadGroup.indexOfChild(menuDpadGroup.findViewById(menuDpadGroup.getCheckedRadioButtonId())) == 1);
            ce.apply();
            pad.reloadSettings();
            boolean restart = want720 != was720 || wantVib != wasVib || wantLan != wasLan || wantLang != wasLang || ((wantAspect == 2) != (wasAspect == 2));
            dlg.dismiss();
            if (onSave != null) onSave.onSave(restart);
            if (restart) restartNotice();
        });
        bar.addView(saveBtn);
        root.addView(bar);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xf0202833);
        bg.setCornerRadius(p(14));
        bg.setStroke(p(1), 0x40ffffff);

        dlg = new AlertDialog.Builder(act).setView(root).create();
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(bg);
            w.setFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
        dlg.setOnCancelListener(d -> cancelBtn.performClick());
        dlg.show();
        if (w != null) {
            int W = act.getResources().getDisplayMetrics().widthPixels;
            int H = act.getResources().getDisplayMetrics().heightPixels;
            w.setLayout(Math.min((int) (W * 0.62f), p(560)), (int) (H * 0.86f));
            w.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        }
        pad.view().post(() -> { if (dlg != null && dlg.isShowing()) dlg.getWindow().getDecorView().requestFocus(); });
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (dlg != null && dlg.isShowing()) dlg.getWindow().getDecorView().requestFocus();
        }, 120);
    }

    private void confirmQuit() {
        new AlertDialog.Builder(act)
                .setTitle("Quit the game?")
                .setMessage("Make sure you saved in the game first — unsaved progress will be lost.")
                .setPositiveButton("Quit", (d, w) -> { if (dlg != null) dlg.dismiss(); quit.quit(); })
                .setNegativeButton("Keep playing", null)
                .show();
    }

    private void restartNotice() {
        new AlertDialog.Builder(act)
                .setTitle("Saved")
                .setMessage("Resolution, vibration, local co-op, language, and widescreen changes apply the next time you start the game.")
                .setPositiveButton("OK", null)
                .show();
    }

    private int p(int d) { return Math.round(d * dp); }

    private TextView section(String s) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(0xffb8c7d9);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setPadding(0, p(12), 0, p(4));
        return t;
    }

    private TextView label(String s) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(0xffffffff);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        t.setPadding(0, p(8), 0, p(2));
        return t;
    }

    private TextView hint(String s) {
        TextView t = new TextView(act);
        t.setText(s);
        t.setTextColor(0x99ffffff);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        t.setPadding(0, p(2), 0, p(4));
        return t;
    }

    private RadioGroup radioGroup(String[] items, int checked, boolean horizontal) {
        RadioGroup g = new RadioGroup(act);
        g.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        for (int i = 0; i < items.length; i++) {
            RadioButton b = new RadioButton(act);
            b.setId(View.generateViewId());
            b.setText(items[i]);
            b.setTextColor(0xffffffff);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            b.setPadding(p(4), p(2), horizontal ? p(16) : 0, p(2));
            g.addView(b);
            if (i == checked) b.setChecked(true);
        }
        return g;
    }

    private CheckBox checkbox(String s, boolean checked) {
        CheckBox c = new CheckBox(act);
        c.setText(s);
        c.setTextColor(0xffffffff);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        c.setChecked(checked);
        return c;
    }

    private SeekBar seek(int min, int max, int cur) {
        SeekBar s = new SeekBar(act);
        s.setMin(min);
        s.setMax(max);
        s.setProgress(cur);
        s.setPadding(0, p(4), 0, p(4));
        return s;
    }

    private Button wideButton(String s, View.OnClickListener l) {
        Button b = new Button(act);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(0xffffffff);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        GradientDrawable d = new GradientDrawable();
        d.setColor(0x30ffffff);
        d.setCornerRadius(p(8));
        b.setBackground(d);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = p(10);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        return b;
    }

    private Button actionButton(String s, int textColor, boolean primary) {
        Button b = new Button(act);
        b.setText(s);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setTextColor(textColor);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setPadding(p(16), p(8), p(16), p(8));
        b.setBackground(new ColorDrawable(Color.TRANSPARENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (primary) lp.leftMargin = p(8);
        b.setLayoutParams(lp);
        return b;
    }
}
