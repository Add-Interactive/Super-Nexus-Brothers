package com.addinteractive.supernexus;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.appwidget.AppWidgetHost;
import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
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
 *  settings intents) — all fail-soft. */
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

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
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
        if (game != null) game.onHostPause();   // v0.7: stop the audio engine with the host
    }

    @Override protected void onDestroy() {
        try { if (widgetHost != null) widgetHost.stopListening(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
