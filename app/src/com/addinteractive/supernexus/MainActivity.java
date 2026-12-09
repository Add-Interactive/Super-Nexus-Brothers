package com.addinteractive.supernexus;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;

/** Super Nexus Brothers — a pixel-art platformer that is also a real HOME launcher.
 *  All art is original: rendered pixel-art backgrounds/sprites plus code-drawn detail
 *  (16-bit platformer homage, no third-party assets).
 *
 *  v0.8: the activity is now a FrameLayout (GameView + a widget container).
 *  It hosts ONE real Android widget as a billboard on the world map. Every
 *  widget step is guarded: any failure leaves the billboard absent and the
 *  game exactly as it was. The activity also bridges the small system doors
 *  GameView needs (calendar permission, notification settings, torch,
 *  settings intents) — all fail-soft.
 *
 *  v0.95: the activity also hosts a single reusable EditText overlay — the
 *  same bridge pattern as the widget host — used for All Apps SEARCH (live
 *  text callbacks) and the WEATHER CITY prompt (delivered on IME Done). And
 *  a PACKAGE_ADDED / PACKAGE_REMOVED receiver keeps the game's app cache
 *  live. Every bridge call is guarded; a failure just leaves the feature
 *  inert, never the game broken. */
public class MainActivity extends Activity {
    private GameView game;
    private FrameLayout root;
    private FrameLayout widgetBox;
    private AppWidgetHost widgetHost;
    private AppWidgetManager widgetMgr;
    private int widgetId = -1;
    private boolean torchOn = false;
    private static final int HOST_ID = 1024;
    private static final int REQ_PICK = 7701, REQ_BIND = 7702, REQ_CONFIG = 7703, REQ_CAL = 441;

    // ---------- v0.95 text-input bridge + package receiver ----------
    private EditText inputBox;
    private int inputMode = 0;   // 0 hidden, 1 app search (live), 2 weather city (on Done), 3 builder library search (live, v1.8), 4 level name (on Done, v1.9), 5 level-code import (multiline, on Done, v1.9)
    private final BroadcastReceiver pkgRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (game != null) game.refreshApps(true);
        }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);   // v2.3-beta15: the volume rocker drives media volume while the game is up
        installCrashHandler();   // v0.99: record + relaunch + Safe Mode boot (see below)
        // v2.2 (CODE_REVIEW MUST-1): NO unconditional FLAG_KEEP_SCREEN_ON.
        // GameView scopes keep-awake to active level play + AUTO via
        // setKeepScreenOn below; everywhere else (start screen, map,
        // menus, pause) the OS screen timeout rules — this app is the
        // phone's HOME screen, so a stuck-awake display is a battery bug.
        root = new FrameLayout(this);
        game = new GameView(this);
        game.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        root.addView(game, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        widgetBox = new FrameLayout(this);
        widgetBox.setVisibility(View.GONE);
        root.addView(widgetBox);
        setContentView(root);
        initWidgetHost();
        initInputBridge();
        try {   // v0.95: live app installs/uninstalls refresh the game cache
            IntentFilter pf = new IntentFilter();
            pf.addAction(Intent.ACTION_PACKAGE_ADDED);
            pf.addAction(Intent.ACTION_PACKAGE_REMOVED);
            pf.addDataScheme("package");
            registerReceiver(pkgRx, pf);
        } catch (Exception ignored) {}
    }

    // ---------- v2.2 keep-awake scoping (CODE_REVIEW MUST-1) ----------
    /** GameView calls this when its play state changes: keep the display
     *  awake ONLY during active level play and AUTO. Every other surface
     *  clears the flag so the phone can sleep normally. Guarded: a window
     *  failure must never take the game down. */
    void setKeepScreenOn(boolean on) {
        try {
            if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } catch (Exception ignored) {}
    }

    // ---------- v0.99 uncaught-exception handler ----------
    /** Last-resort net for failures the GameView guards can't catch (they
     *  only see the draw/touch paths). Records crash_count + the exception
     *  CLASS NAME + timestamp to prefs — no messages, no stack traces, no
     *  user data — then relaunches MainActivity, whose GameView boots
     *  into Safe Mode off the fresh record. CAPPED: at most 3 relaunches
     *  in any 5-minute window; past that, the system default happens and
     *  the process dies like any other app — a boot loop is the one
     *  outcome worse than a crash. The record write uses commit() (the
     *  process is dying) and is itself wrapped: if prefs fail, the
     *  default handler still runs. */
    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            boolean relaunch = false;
            try {
                SharedPreferences pr = getSharedPreferences("supernexus", MODE_PRIVATE);
                long now = System.currentTimeMillis();
                long winStart = pr.getLong("crash_win_start", 0);
                int winCount = pr.getInt("crash_win_count", 0);
                if (now - winStart > 5 * 60 * 1000L) { winStart = now; winCount = 0; }
                winCount++;
                relaunch = winCount <= 3;
                pr.edit()
                        .putInt("crash_count", pr.getInt("crash_count", 0) + 1)
                        .putString("crash_last_class", e == null ? "?" : e.getClass().getName())
                        .putLong("crash_last_ms", now)
                        .putLong("crash_win_start", winStart)
                        .putInt("crash_win_count", winCount)
                        .commit();
            } catch (Throwable ignored) {}
            if (relaunch) {
                try {
                    Intent i = new Intent(this, MainActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(i);
                } catch (Throwable ignored) {}
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    // ---------- v0.95 text-input bridge ----------
    /** One EditText, created once, parked over a GameView-supplied rect.
     *  Mode 1 (search): every keystroke calls game.onSearchText.
     *  Mode 2 (city): IME Done delivers game.onCityText and hides the box. */
    private void initInputBridge() {
        try {
            inputBox = new EditText(this);
            inputBox.setSingleLine(true);
            inputBox.setTextColor(Color.WHITE);
            inputBox.setHintTextColor(0xFF9FD8FF);
            inputBox.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            inputBox.setBackgroundColor(0xF5101420);
            inputBox.setVisibility(View.GONE);
            inputBox.setImeOptions(EditorInfo.IME_ACTION_DONE);
            inputBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            inputBox.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
                @Override public void afterTextChanged(Editable s) {
                    if (inputMode == 1 && game != null) game.onSearchText(s == null ? "" : s.toString());
                    else if (inputMode == 3 && game != null) game.onLibSearchText(s == null ? "" : s.toString());
                }
            });
            inputBox.setOnEditorActionListener((v, actionId, ev) -> {
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    if (inputMode == 2 && game != null) game.onCityText(inputBox.getText().toString());
                    else if (inputMode == 4 && game != null) game.onLevelNameText(inputBox.getText().toString());
                    else if (inputMode == 5 && game != null) game.onImportCodeText(inputBox.getText().toString());
                    hideInput();
                    return true;
                }
                return false;
            });
            root.addView(inputBox, new FrameLayout.LayoutParams(1, 1));
        } catch (Exception e) {
            inputBox = null;   // search bar stays painted but inert; the menu works unfiltered
            if (game != null) game.searchBridgeOk = false;
        }
    }

    private void parkInput(android.graphics.RectF r) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.max(1, Math.round(r.width())), Math.max(1, Math.round(r.height())));
        lp.leftMargin = Math.round(r.left);
        lp.topMargin = Math.round(r.top);
        inputBox.setLayoutParams(lp);
        inputBox.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, r.height() * 0.42f);
        inputBox.setVisibility(View.VISIBLE);
        inputBox.bringToFront();
        inputBox.requestFocus();
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(inputBox, InputMethodManager.SHOW_IMPLICIT);
        } catch (Exception ignored) {}
    }

    /** GameView: the user tapped the search bar — show the keyboard over it. */
    public void showSearchInput(String current) {
        if (inputBox == null || game == null) { if (game != null) game.searchBridgeOk = false; return; }
        try {
            inputMode = 1;
            inputBox.setHint("SEARCH APPS...");
            String cur = current == null ? "" : current;
            if (!cur.equals(inputBox.getText().toString())) inputBox.setText(cur);
            inputBox.setSelection(inputBox.getText().length());
            parkInput(game.searchBarRect());
        } catch (Exception e) {
            inputMode = 0;
            if (game != null) game.searchBridgeOk = false;
        }
    }

    /** GameView: the user tapped FIND in the builder tray — show the
     *  keyboard over the tray header (v1.8 library search, mode 3). */
    public void showLibSearchInput(String current) {
        if (inputBox == null || game == null) { if (game != null) game.searchBridgeOk = false; return; }
        try {
            inputMode = 3;
            inputBox.setHint("SEARCH THE LIBRARY...");
            String cur = current == null ? "" : current;
            if (!cur.equals(inputBox.getText().toString())) inputBox.setText(cur);
            inputBox.setSelection(inputBox.getText().length());
            parkInput(game.libSearchRect());
        } catch (Exception e) {
            inputMode = 0;
            if (game != null) game.searchBridgeOk = false;
        }
    }

    /** GameView: the SELECT menu closed — take the search keyboard down. */
    public void hideSearchInput() { if (inputMode >= 1) hideInput(); }

    /** GameView (v1.9): the builder's NAME row — a level name, delivered
     *  on IME Done (mode 4), parked over the settings panel's name row. */
    public void showNameInput(String current) {
        if (inputBox == null || game == null) return;
        try {
            inputMode = 4;
            inputBox.setSingleLine(true);
            inputBox.setImeOptions(EditorInfo.IME_ACTION_DONE);
            inputBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            inputBox.setHint("LEVEL NAME, THEN DONE");
            inputBox.setText(current == null ? "" : current);
            inputBox.setSelection(inputBox.getText().length());
            parkInput(game.nameInputRect());
        } catch (Exception e) { inputMode = 0; }
    }

    /** GameView (v1.9): the picker's IMPORT — a multiline paste box for a
     *  level code, delivered whole on IME Done (mode 5). NO_ENTER_ACTION
     *  keeps Done an action instead of a newline in the multiline box. */
    public void showImportInput() {
        if (inputBox == null || game == null) return;
        try {
            inputMode = 5;
            inputBox.setSingleLine(false);
            inputBox.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_ENTER_ACTION);
            inputBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            inputBox.setHint("PASTE THE LEVEL CODE, THEN DONE");
            inputBox.setText("");
            parkInput(game.importInputRect());
        } catch (Exception e) { inputMode = 0; }
    }

    /** GameView (v1.9): offer a level code to the share sheet. */
    public void shareText(String text) {
        try {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(i, "Share level code"));
        } catch (Exception ignored) {}
    }

    /** GameView: Settings WEATHER CITY / the signpost wants a city name. */
    public void showCityPrompt(String current) {
        if (inputBox == null || game == null) return;
        try {
            inputMode = 2;
            inputBox.setHint("TYPE A CITY, THEN DONE");
            inputBox.setText(current == null ? "" : current);
            inputBox.setSelection(inputBox.getText().length());
            parkInput(game.cityPromptRect());
        } catch (Exception e) { inputMode = 0; }
    }

    private void hideInput() {
        inputMode = 0;
        if (inputBox == null) return;
        try {   // v1.9: restore the single-line shape the other modes assume
            inputBox.setSingleLine(true);
            inputBox.setImeOptions(EditorInfo.IME_ACTION_DONE);
            inputBox.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        } catch (Exception ignored) {}
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(inputBox.getWindowToken(), 0);
        } catch (Exception ignored) {}
        inputBox.setVisibility(View.GONE);
    }

    /** Ask Android to make Super Nexus Brothers the HOME app (same RoleManager flow as Gearworks v0.25). */
    public void requestHomeRole() {
        try {
            RoleManager rm = getSystemService(RoleManager.class);
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                if (rm.isRoleHeld(RoleManager.ROLE_HOME)) return; // already home
                startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 9023);
            }
        } catch (Exception ignored) {}
    }

    public void launchApp(String pkg, String cls) {
        try {
            Intent i = new Intent(Intent.ACTION_MAIN);
            i.addCategory(Intent.CATEGORY_LAUNCHER);
            if (cls != null) i.setClassName(pkg, cls); else i.setPackage(pkg);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Exception ignored) {}
    }

    // ---------- v0.8 bridges for GameView ----------

    /** Fire a settings/system intent; the Wi-Fi panel intent falls back to
     *  the classic Wi-Fi settings page where the panel API is unavailable. */
    public void launchIntent(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            try {
                if (Settings.Panel.ACTION_WIFI.equals(i.getAction())) {
                    Intent f = new Intent(Settings.ACTION_WIFI_SETTINGS);
                    f.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(f);
                }
            } catch (Exception ignored) {}
        }
    }

    /** Like launchIntent but reports success, for callers with a fallback
     *  chain (v0.95 HUD clock / battery). */
    public boolean launchIntentChecked(Intent i) {
        try {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public void openNotifSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception ignored) {}
    }

    public void requestCalendar() {
        try {
            if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_CAL);
        } catch (Exception ignored) {}
    }

    /** Flip the camera torch. Returns 1 on, 0 off, -1 unavailable/failed. */
    public int toggleTorch() {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) return -1;
            for (String id : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(id)
                        .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash != null && flash) {
                    torchOn = !torchOn;
                    cm.setTorchMode(id, torchOn);
                    return torchOn ? 1 : 0;
                }
            }
            return -1;
        } catch (Exception e) {
            return -1;
        }
    }

    // ---------- v0.8 widget billboard (AppWidgetHost) ----------

    private SharedPreferences wprefs() { return getSharedPreferences("supernexus", MODE_PRIVATE); }

    public int widgetId() { return widgetId; }

    private void initWidgetHost() {
        try {
            widgetMgr = AppWidgetManager.getInstance(this);
            widgetHost = new AppWidgetHost(this, HOST_ID);
            widgetHost.startListening();
            int saved = wprefs().getInt("widget_id", -1);
            if (saved >= 0) {
                AppWidgetProviderInfo info = widgetMgr.getAppWidgetInfo(saved);
                if (info != null) { widgetId = saved; attachWidget(info); return; }
                wprefs().edit().remove("widget_id").apply();   // provider gone: forget it
            }
            widgetId = -1;
        } catch (Exception e) {
            widgetId = -1;   // billboard simply never appears; game unaffected
        }
    }

    /** Settings row: no widget yet -> system picker. */
    public void pickWidget() {
        try {
            if (widgetHost == null || widgetMgr == null) initWidgetHost();
            if (widgetHost == null) return;
            int id = widgetHost.allocateAppWidgetId();
            Intent pick = new Intent(AppWidgetManager.ACTION_APPWIDGET_PICK);
            pick.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
            startActivityForResult(pick, REQ_PICK);
        } catch (Exception ignored) {}
    }

    public void removeWidget() {
        try {
            if (widgetHost != null && widgetId >= 0) widgetHost.deleteAppWidgetId(widgetId);
        } catch (Exception ignored) {}
        widgetId = -1;
        wprefs().edit().remove("widget_id").apply();
        try { widgetBox.removeAllViews(); widgetBox.setVisibility(View.GONE); } catch (Exception ignored) {}
        if (game != null) game.setWidgetActive(false);
    }

    private void attachWidget(AppWidgetProviderInfo info) {
        try {
            AppWidgetHostView v = widgetHost.createView(this, widgetId, info);
            v.setAppWidget(widgetId, info);
            widgetBox.removeAllViews();
            widgetBox.addView(v, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (game != null) game.setWidgetActive(true);
        } catch (Exception e) {
            widgetId = -1;
            if (game != null) game.setWidgetActive(false);
        }
    }

    /** GameView calls this as the map/overlays change: position the box over
     *  the billboard rect and show it only while the map is unobstructed. */
    public void setWidgetShown(boolean show) {
        try {
            if (widgetId < 0 || widgetBox.getChildCount() == 0) { widgetBox.setVisibility(View.GONE); return; }
            if (!show) { widgetBox.setVisibility(View.GONE); return; }
            android.graphics.RectF r = game.widgetRect();
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Math.round(r.width()), Math.round(r.height()));
            lp.leftMargin = Math.round(r.left);
            lp.topMargin = Math.round(r.top);
            widgetBox.setLayoutParams(lp);
            widgetBox.setVisibility(View.VISIBLE);
            widgetBox.bringToFront();
        } catch (Exception ignored) {}
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        try {
            if (req == REQ_PICK) {
                if (res != RESULT_OK || data == null) return;
                int id = data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
                if (id < 0) return;
                AppWidgetProviderInfo info = widgetMgr.getAppWidgetInfo(id);
                if (info == null) return;
                if (widgetMgr.bindAppWidgetIdIfAllowed(id, info.provider)) {
                    finishWidgetPick(id, info);
                } else {
                    Intent bind = new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
                    bind.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                    bind.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider);
                    startActivityForResult(bind, REQ_BIND);
                    pendingWidgetId = id;
                }
            } else if (req == REQ_BIND) {
                int id = pendingWidgetId; pendingWidgetId = -1;
                if (res != RESULT_OK || id < 0) return;
                AppWidgetProviderInfo info = widgetMgr.getAppWidgetInfo(id);
                if (info != null) finishWidgetPick(id, info);
            } else if (req == REQ_CONFIG) {
                if (res == RESULT_OK && widgetId >= 0) {
                    AppWidgetProviderInfo info = widgetMgr.getAppWidgetInfo(widgetId);
                    if (info != null) attachWidget(info);
                } else if (res != RESULT_OK) {
                    removeWidget();
                }
            }
        } catch (Exception ignored) {}
    }
    private int pendingWidgetId = -1;

    private void finishWidgetPick(int id, AppWidgetProviderInfo info) {
        widgetId = id;
        wprefs().edit().putInt("widget_id", id).apply();
        try {
            if (info.configure != null) {
                Intent cfg = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
                cfg.setComponent(info.configure);
                cfg.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
                startActivityForResult(cfg, REQ_CONFIG);
                return;
            }
        } catch (Exception ignored) {}
        attachWidget(info);
    }

    @Override public void onBackPressed() {
        if (game != null && game.onBack()) return;
        // On the world map, Back does nothing (we may be the HOME app).
    }

    @Override protected void onResume() {
        super.onResume();
        if (game != null) game.onHostResume();
    }

    @Override protected void onPause() {
        super.onPause();
        hideInput();   // v0.95: never leak the keyboard/search box over another app
        if (game != null) game.onHostPause();   // v0.7: stop the audio engine with the host
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(pkgRx); } catch (Exception ignored) {}   // v0.95
        try { if (widgetHost != null) widgetHost.stopListening(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
