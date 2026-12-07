package com.addinteractive.supernexus;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;

/** Super Nexus Brothers — a pixel-art platformer that is also a real HOME launcher.
 *  All art is original: rendered pixel-art backgrounds/sprites plus code-drawn detail
 *  (16-bit platformer homage, no third-party assets). */
public class MainActivity extends Activity {
    private GameView game;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game = new GameView(this);
        game.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        setContentView(game);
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
            i.setClassName(pkg, cls);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            startActivity(i);
        } catch (Exception ignored) {}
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
}
