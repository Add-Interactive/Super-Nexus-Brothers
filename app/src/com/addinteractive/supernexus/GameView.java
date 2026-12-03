package com.addinteractive.supernexus;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.view.MotionEvent;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Super Nexus Brothers v0.1 — one Canvas view, three screens (LOAD / MAP / LEVEL),
 * all art original and drawn in code as chunky pixels. Real installed apps are the
 * collectible icons standing on platforms; gear-turtles patrol and react to touch.
 */
public class GameView extends View {
    // ---------- screens ----------
    static final int S_LOAD = 0, S_MAP = 1, S_LEVEL = 2;
    int screen = S_LOAD;
    float loadT = 0f;
    static final float LOAD_LEN = 2.2f;
    static final String[] TIPS = {
        "TIP: TAP A TURTLE. IT HIDES IN ITS SHELL!",
        "TIP: TAP THE GROUND AND THE EXPLORER WALKS THERE.",
        "TIP: SWIPE UP OR DOUBLE-TAP TO JUMP.",
        "TIP: BUMP THE NEXUS BLOCKS FOR COINS.",
        "TIP: REACH THE STAR FLAG TO CLEAR A LEVEL.",
        "TIP: ICONS ON PLATFORMS ARE YOUR REAL APPS. TAP TO OPEN!"
    };

    // ---------- level definitions (20 levels, 5 zones x 4) ----------
    static class LevelDef {
        String name, zone; int seed, npc, skyA, skyB, hill, grass, dirtA, dirtB;
        float speed;
        LevelDef(String n, String z, int s, int npc, float sp, int sa, int sb, int h, int g, int da, int db) {
            name = n; zone = z; seed = s; this.npc = npc; speed = sp;
            skyA = sa; skyB = sb; hill = h; grass = g; dirtA = da; dirtB = db;
        }
    }
    static final LevelDef[] LEVELS = {
        // Zone 1 — Pixel Plains (day greens)
        new LevelDef("First Steps Field",   "PIXEL PLAINS",     101, 3, 0.85f, 0xFF3E7CD6, 0xFF9BD4FF, 0xFF3E9E4F, 0xFF46C93C, 0xFF9C6644, 0xFF7E4F30),
        new LevelDef("Breezy Brick Hills",  "PIXEL PLAINS",     137, 3, 0.95f, 0xFF3E7CD6, 0xFFAEE0FF, 0xFF37914A, 0xFF4CD344, 0xFFA56B47, 0xFF86552F),
        new LevelDef("Turtle Trot Trail",   "PIXEL PLAINS",     173, 4, 1.05f, 0xFF3570C8, 0xFF9BD4FF, 0xFF2F8442, 0xFF3FBF35, 0xFF96603F, 0xFF7A4C2C),
        new LevelDef("Plains Gatehouse",    "PIXEL PLAINS",     209, 4, 1.10f, 0xFF2E63B8, 0xFF8FCBFF, 0xFF287539, 0xFF37AC2E, 0xFF8A5A3A, 0xFF714628),
        // Zone 2 — Circuit Caverns (dark teal underground)
        new LevelDef("Glowcap Grotto",      "CIRCUIT CAVERNS",  307, 4, 1.00f, 0xFF0B2038, 0xFF14456B, 0xFF0E5A50, 0xFF1FA08C, 0xFF4A3B52, 0xFF382C40),
        new LevelDef("Copper Wire Deep",    "CIRCUIT CAVERNS",  343, 4, 1.10f, 0xFF0A1B30, 0xFF123C60, 0xFF0C4F47, 0xFF1B9480, 0xFF443450, 0xFF33273E),
        new LevelDef("Battery Basement",    "CIRCUIT CAVERNS",  379, 5, 1.15f, 0xFF081628, 0xFF103456, 0xFF0A463E, 0xFF178873, 0xFF3E3048, 0xFF2E2438),
        new LevelDef("Crystal Capacitor",   "CIRCUIT CAVERNS",  401, 5, 1.20f, 0xFF071222, 0xFF0E2C4C, 0xFF083A34, 0xFF127A68, 0xFF382C44, 0xFF2A2034),
        // Zone 3 — Sky Circuit (sunset sky)
        new LevelDef("Cloudstep Climb",     "SKY CIRCUIT",      503, 4, 1.10f, 0xFF5B6EE0, 0xFFFFB37A, 0xFF7A86D9, 0xFF8FE388, 0xFFB07A4E, 0xFF96603E),
        new LevelDef("Balloon Byte Bridge", "SKY CIRCUIT",      541, 5, 1.15f, 0xFF5266D4, 0xFFFFA668, 0xFF6E7CD0, 0xFF84D678, 0xFFA56E46, 0xFF8A5836),
        new LevelDef("Storm Coil Spires",   "SKY CIRCUIT",      577, 5, 1.25f, 0xFF4758C4, 0xFFFF9A5C, 0xFF626FC2, 0xFF78C868, 0xFF9C6642, 0xFF7E5032),
        new LevelDef("Aurora Airship Deck", "SKY CIRCUIT",      613, 5, 1.30f, 0xFF3E4AB4, 0xFFFF8E52, 0xFF565FB2, 0xFF6CBA58, 0xFF92603E, 0xFF764A2E),
        // Zone 4 — Gearworks Depths (brass / ember)
        new LevelDef("Brass Boiler Run",    "GEARWORKS DEPTHS", 701, 5, 1.20f, 0xFF2A1408, 0xFF6E3410, 0xFF59331A, 0xFFC9862E, 0xFF5A4232, 0xFF463326),
        new LevelDef("Piston Pit",          "GEARWORKS DEPTHS", 739, 5, 1.30f, 0xFF241006, 0xFF62300E, 0xFF4E2C16, 0xFFBC7A28, 0xFF523C2C, 0xFF3E2E22),
        new LevelDef("Clockwork Catacombs", "GEARWORKS DEPTHS", 773, 6, 1.35f, 0xFF1E0E05, 0xFF562A0C, 0xFF452612, 0xFFAE6E24, 0xFF4A3626, 0xFF38281C),
        new LevelDef("The Great Flywheel",  "GEARWORKS DEPTHS", 809, 6, 1.40f, 0xFF180B04, 0xFF4A240A, 0xFF3C200E, 0xFFA06220, 0xFF42301F, 0xFF322417),
        // Zone 5 — Star Nexus Castle (night starfield)
        new LevelDef("Starlight Ramparts",  "STAR NEXUS CASTLE",907, 5, 1.30f, 0xFF0A1030, 0xFF27336E, 0xFF1E2A55, 0xFF5A6EC9, 0xFF3A3450, 0xFF2C2840),
        new LevelDef("Comet Courtyard",     "STAR NEXUS CASTLE",941, 6, 1.35f, 0xFF080E2A, 0xFF232E64, 0xFF1A2450, 0xFF5264BC, 0xFF342F4A, 0xFF28243A),
        new LevelDef("Nexus Throne Steps",  "STAR NEXUS CASTLE",977, 6, 1.45f, 0xFF060A24, 0xFF1F2A5A, 0xFF162046, 0xFF4A5AB0, 0xFF2E2A44, 0xFF242034),
        new LevelDef("Final Star Gate",     "STAR NEXUS CASTLE",1013,6, 1.55f, 0xFF04081C, 0xFF1B2550, 0xFF121C3E, 0xFF4252A2, 0xFF28243C, 0xFF201C30),
    };

    // ---------- shared state ----------
    final MainActivity host;
    final SharedPreferences prefs;
    final Paint p = new Paint();
    final Paint tp = new Paint();
    float W, H, C;            // view size + pixel cell size (cells across = 54)
    static final int COLS = 54;
    int rows;
    long lastNs = 0;
    float time = 0f;          // global anim clock (seconds)
    int coins, unlocked;      // persisted
    int battery = -1;
    float battClock = 0f;
    String toast = null; float toastT = 0f;

    // ---------- apps ----------
    static class AppEntry { String pkg, cls, label; Bitmap icon; }
    final List<AppEntry> apps = new ArrayList<>();
    boolean appsLoaded = false;

    // ---------- world map ----------
    final RectF btnHome = new RectF(), btnAppsMap = new RectF();
    final float[] nodeX = new float[20], nodeY = new float[20];

    // ---------- level runtime ----------
    int curLevel = 0;
    static class Plat { float x, y, w; }   // y = top surface, cell coords
    final List<Plat> plats = new ArrayList<>();
    static class Block { float x, y; float bump = 0f; boolean used = false; }
    final List<Block> blocks = new ArrayList<>();
    static class IconSpot { AppEntry app; float x, y; Plat plat; } // x,y = bottom-center on surface
    final List<IconSpot> spots = new ArrayList<>();
    static class Turtle {
        float x, dir = 1, speed, minX, maxX, surfY; int state = 0; // 0 walk 1 shell 2 slide 3 startled(walk fast, timed via stateT)
        float stateT = 0f, legPh = 0f; String bubble = null; float bubbleT = 0f;
    }
    final List<Turtle> turtles = new ArrayList<>();
    static class Particle { float x, y, vx, vy, life, max, size; int color; }
    final List<Particle> parts = new ArrayList<>();
    // hero
    float hx = 6, hy = 0, hvy = 0; boolean hOnGround = true, hFace = true;
    Float hTarget = null; float hLegPh = 0f;
    float groundY;            // top of ground, cell coords
    float flagX;
    boolean levelDone = false; float doneT = 0f;
    final RectF btnMap = new RectF(), btnAppsLvl = new RectF();
    // clouds / stars per level
    final List<float[]> clouds = new ArrayList<>(); // x,y,w,speed
    final List<float[]> stars = new ArrayList<>();

    // ---------- apps overlay ----------
    boolean appsOpen = false;
    float appScroll = 0f, appScrollVel = 0f;

    // ---------- touch ----------
    float downX, downY; long downT; float lastTapT = -9f; boolean dragged;

    public GameView(Context c) {
        super(c);
        host = (MainActivity) c;
        prefs = c.getSharedPreferences("supernexus", Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 0);
        unlocked = prefs.getInt("unlocked", 1);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setAntiAlias(false);
        p.setAntiAlias(false);
        loadApps();
    }

    void onHostResume() { battClock = 9f; }

    // ================= APPS =================
    void loadApps() {
        try {
            PackageManager pm = host.getPackageManager();
            Intent q = new Intent(Intent.ACTION_MAIN);
            q.addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> list = pm.queryIntentActivities(q, 0);
            Collections.sort(list, new Comparator<ResolveInfo>() {
                public int compare(ResolveInfo a, ResolveInfo b) {
                    return String.valueOf(a.loadLabel(pm)).compareToIgnoreCase(String.valueOf(b.loadLabel(pm)));
                }
            });
            for (ResolveInfo ri : list) {
                if (ri.activityInfo == null || ri.activityInfo.packageName.equals(host.getPackageName())) continue;
                AppEntry e = new AppEntry();
                e.pkg = ri.activityInfo.packageName;
                e.cls = ri.activityInfo.name;
                e.label = String.valueOf(ri.loadLabel(pm));
                try {
                    Drawable d = ri.loadIcon(pm);
                    Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    Canvas cv = new Canvas(b);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(cv);
                    e.icon = b;
                } catch (Exception ex) { e.icon = null; }
                apps.add(e);
            }
        } catch (Exception ignored) {}
        appsLoaded = true;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = w; H = h;
        C = W / (float) COLS;
        rows = Math.max(40, (int) (H / C));
        groundY = rows - 7;
        layoutMap();
        if (screen == S_LEVEL) buildLevel(curLevel);
    }

    void layoutMap() {
        float top = H * 0.16f, bandH = H * 0.135f;
        for (int i = 0; i < 20; i++) {
            int zone = i / 4, idx = i % 4;
            float fx = (zone % 2 == 0) ? idx / 3f : 1f - idx / 3f;
            nodeX[i] = W * 0.12f + fx * W * 0.76f;
            nodeY[i] = top + zone * bandH + ((idx % 2 == 0) ? bandH * 0.28f : bandH * 0.66f);
        }
    }

    // ================= LEVEL BUILD =================
    void buildLevel(int idx) {
        curLevel = idx;
        LevelDef d = LEVELS[idx];
        Random r = new Random(d.seed);
        plats.clear(); blocks.clear(); spots.clear(); turtles.clear(); parts.clear(); clouds.clear(); stars.clear();
        // floating platforms: 4 tiers
        float[] tierY = { groundY - 6, groundY - 12, groundY - 18, groundY - 24 };
        for (int t = 0; t < tierY.length; t++) {
            if (tierY[t] < 10) continue;
            int n = 1 + r.nextInt(2);
            for (int k = 0; k < n; k++) {
                Plat pl = new Plat();
                pl.w = 8 + r.nextInt(8);
                pl.x = 2 + r.nextInt(Math.max(4, COLS - 4 - (int) pl.w));
                pl.y = tierY[t];
                plats.add(pl);
            }
        }
        // collectible icons: real apps, offset per level so each level shows a different set
        if (!apps.isEmpty()) {
            int start = (idx * 7) % apps.size();
            List<Plat> surfaces = new ArrayList<>(plats);
            // ground spots too
            int count = Math.min(apps.size(), surfaces.size() + 4);
            for (int i = 0; i < count; i++) {
                IconSpot s = new IconSpot();
                s.app = apps.get((start + i) % apps.size());
                if (i < surfaces.size()) {
                    s.plat = surfaces.get(i);
                    s.x = s.plat.x + s.plat.w / 2f;
                    s.y = s.plat.y;
                } else {
                    s.plat = null;
                    s.x = 8 + (i - surfaces.size()) * 11 + r.nextInt(3);
                    s.y = groundY;
                }
                spots.add(s);
            }
        }
        // Nexus blocks: 3 per level (2 over ground, 1 over a platform)
        for (int i = 0; i < 3; i++) {
            Block b = new Block();
            if (i == 2 && !plats.isEmpty()) {
                Plat pl = plats.get(r.nextInt(plats.size()));
                b.x = pl.x + pl.w / 2f - 1.5f; b.y = pl.y - 5;
            } else {
                b.x = 10 + i * 15 + r.nextInt(4); b.y = groundY - 5;
            }
            blocks.add(b);
        }
        // gear-turtles
        for (int i = 0; i < d.npc; i++) {
            Turtle t = new Turtle();
            if (i % 2 == 0 || plats.isEmpty()) {
                t.surfY = groundY;
                t.minX = 3 + r.nextInt(10);
                t.maxX = t.minX + 14 + r.nextInt(16);
                if (t.maxX > COLS - 8) t.maxX = COLS - 8;
            } else {
                Plat pl = plats.get(r.nextInt(plats.size()));
                t.surfY = pl.y; t.minX = pl.x; t.maxX = pl.x + pl.w - 4.5f;
                if (t.maxX <= t.minX) { t.minX = pl.x; t.maxX = pl.x + 2; }
            }
            t.x = t.minX + r.nextFloat() * Math.max(1f, t.maxX - t.minX);
            t.dir = r.nextBoolean() ? 1 : -1;
            t.speed = (2.2f + r.nextFloat() * 1.4f) * d.speed;
            turtles.add(t);
        }
        // clouds + stars
        for (int i = 0; i < 6; i++) clouds.add(new float[]{ r.nextFloat() * COLS, 6 + r.nextFloat() * 8, 6 + r.nextFloat() * 6, 0.25f + r.nextFloat() * 0.4f });
        for (int i = 0; i < 60; i++) stars.add(new float[]{ r.nextFloat() * COLS, r.nextFloat() * rows * 0.6f, r.nextFloat() });
        hx = 5; hy = groundY; hvy = 0; hTarget = null; hOnGround = true; hFace = true;
        flagX = COLS - 5.5f;
        levelDone = false; doneT = 0f;
    }

    // ================= UPDATE =================
    @Override protected void onDraw(Canvas cv) {
        long now = System.nanoTime();
        float dt = lastNs == 0 ? 0.016f : Math.min(0.05f, (now - lastNs) / 1e9f);
        lastNs = now;
        time += dt;
        battClock -= dt;
        if (battClock <= 0) { battClock = 5f; readBattery(); }
        if (toastT > 0) toastT -= dt;

        if (screen == S_LOAD) {
            loadT += dt;
            drawLoad(cv);
            if (loadT >= LOAD_LEN) screen = S_MAP;
        } else if (screen == S_MAP) {
            drawMap(cv);
        } else {
            updateLevel(dt);
            drawLevel(cv);
        }
        if (appsOpen) drawApps(cv);
        if (toast != null && toastT > 0) drawToast(cv);
        invalidate();
    }

    void readBattery() {
        try {
            Intent bi = host.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (bi != null) {
                int lvl = bi.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int sc = bi.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                if (lvl >= 0) battery = Math.round(100f * lvl / sc);
            }
        } catch (Exception ignored) {}
    }

    void updateLevel(float dt) {
        LevelDef d = LEVELS[curLevel];
        for (float[] cl : clouds) { cl[0] += cl[3] * dt; if (cl[0] > COLS + 8) cl[0] = -10; }
        // hero physics
        if (hTarget != null) {
            float dx = hTarget - hx;
            if (Math.abs(dx) < 0.3f) { hTarget = null; }
            else {
                hFace = dx > 0;
                hx += Math.signum(dx) * Math.min(Math.abs(dx), 15f * dt);
                hLegPh += dt * 11f;
                if ((int) (time * 8) % 3 == 0) spawnDust(hx, hy);
            }
        }
        if (hx < 1.5f) hx = 1.5f;
        if (hx > COLS - 2.5f) hx = COLS - 2.5f;
        hvy += 62f * dt;
        hy += hvy * dt;
        // land on ground / platforms (feet)
        float floor = groundY;
        for (Plat pl : plats) {
            if (hx > pl.x - 1 && hx < pl.x + pl.w + 1 && hy <= pl.y + 0.01f && hy > pl.y - 3.5f) floor = Math.min(floor, pl.y);
        }
        // proper: choose highest surface at/below feet that we are falling onto
        floor = groundY;
        float best = Float.MAX_VALUE;
        for (Plat pl : plats) {
            if (hx > pl.x - 1 && hx < pl.x + pl.w + 1 && pl.y >= hy - hvy * dt - 0.6f && pl.y < best) best = pl.y;
        }
        if (best != Float.MAX_VALUE) floor = best;
        if (hy >= floor) {
            if (!hOnGround && hvy > 18) for (int i = 0; i < 5; i++) spawnDust(hx + (i - 2) * 0.5f, floor);
            hy = floor; hvy = 0; hOnGround = true;
        } else if (hy < floor - 0.05f) hOnGround = false;
        // head bump on blocks while jumping
        if (hvy < 0) {
            for (Block b : blocks) {
                float headY = hy - 4.6f;
                if (hx > b.x - 1.4f && hx < b.x + 4.4f && headY <= b.y + 3.2f && headY > b.y - 1.5f) {
                    bumpBlock(b);
                    hvy = 4f;
                }
            }
        }
        for (Block b : blocks) if (b.bump > 0) b.bump = Math.max(0, b.bump - dt * 3.2f);
        // turtles
        for (Turtle t : turtles) {
            if (t.bubbleT > 0) t.bubbleT -= dt;
            if (t.state == 1) { // in shell, counting down
                t.stateT -= dt;
                if (t.stateT <= 0) { t.state = 0; t.bubble = "!"; t.bubbleT = 0.7f; }
            } else if (t.state == 2) { // shell slide
                t.x += t.dir * 26f * dt;
                if ((int) (time * 10) % 2 == 0) spawnDust(t.x + 2, t.surfY);
                if (t.x < 1 || t.x > COLS - 5) { t.dir *= -1; t.x = Math.max(1, Math.min(COLS - 5, t.x)); }
                t.stateT -= dt;
                if (t.stateT <= 0) { t.state = 1; t.stateT = 0.8f; }
            } else {
                float sp = t.speed * (t.state == 3 ? 2.6f : 1f);
                t.x += t.dir * sp * dt;
                t.legPh += dt * sp * 2.4f;
                if (t.x <= t.minX) { t.x = t.minX; t.dir = 1; }
                if (t.x >= t.maxX) { t.x = t.maxX; t.dir = -1; }
                if (t.state == 3) { t.stateT -= dt; if (t.stateT <= 0) t.state = 0; }
            }
        }
        // particles
        for (int i = parts.size() - 1; i >= 0; i--) {
            Particle pt = parts.get(i);
            pt.life -= dt;
            pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.vy += 26f * dt;
            if (pt.life <= 0) parts.remove(i);
        }
        // goal flag
        if (!levelDone && hy >= groundY - 0.1f && hx >= flagX - 1.2f) {
            levelDone = true; doneT = 0f;
            addCoins(10);
            int nl = curLevel + 2;
            if (nl > unlocked && nl <= 20) {
                unlocked = nl;
                prefs.edit().putInt("unlocked", unlocked).apply();
            }
            for (int i = 0; i < 26; i++) spawnSpark(flagX, groundY - 6 - (i % 5), 0xFFFFD23F);
            showToast("LEVEL CLEAR! +10 COINS");
        }
        if (levelDone) {
            doneT += dt;
            if (doneT > 1.8f) { screen = S_MAP; levelDone = false; }
        }
        if (appsOpen) { // overlay scroll inertia
            appScroll += appScrollVel; appScrollVel *= 0.90f;
            if (appScroll < 0) appScroll = 0;
        }
    }

    void heroJump() {
        if (hOnGround) { hvy = -27f; hOnGround = false; for (int i = 0; i < 4; i++) spawnDust(hx + (i - 1.5f) * 0.5f, hy); }
    }

    void bumpBlock(Block b) {
        if (b.bump > 0) return;
        b.bump = 1f;
        if (!b.used) {
            b.used = true;
            addCoins(1);
            spawnCoinPop(b.x + 1.5f, b.y - 1f);
        } else {
            spawnSpark(b.x + 1.5f, b.y - 0.5f, 0xFFFFD23F);
        }
    }

    void addCoins(int n) {
        coins += n;
        prefs.edit().putInt("coins", coins).apply();
    }

    void showToast(String s) { toast = s; toastT = 2.4f; }

    void spawnDust(float x, float y) {
        Particle pt = new Particle();
        pt.x = x; pt.y = y - 0.2f; pt.vx = (float) (Math.random() - 0.5) * 2f; pt.vy = -1.5f - (float) Math.random() * 2f;
        pt.life = pt.max = 0.45f; pt.size = 0.5f; pt.color = 0xCCFFFFFF;
        parts.add(pt);
    }
    void spawnSpark(float x, float y, int color) {
        Particle pt = new Particle();
        pt.x = x; pt.y = y; pt.vx = (float) (Math.random() - 0.5) * 9f; pt.vy = -3f - (float) Math.random() * 7f;
        pt.life = pt.max = 0.8f; pt.size = 0.55f; pt.color = color;
        parts.add(pt);
    }
    void spawnCoinPop(float x, float y) {
        Particle pt = new Particle();
        pt.x = x; pt.y = y; pt.vx = 0; pt.vy = -13f;
        pt.life = pt.max = 0.7f; pt.size = 1.15f; pt.color = 0xFFFFD23F;
        parts.add(pt);
    }

    // ================= TOUCH =================
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(x - downX) > C * 0.8f || Math.abs(y - downY) > C * 0.8f) dragged = true;
                if (appsOpen && screen != S_LOAD) {
                    appScroll -= (y - downY) * 0.0f; // placeholder (delta handled below via last)
                }
                if (appsOpen) {
                    // simple drag scroll using movement since down is jumpy; use incremental via downY update
                    appScroll -= (y - downY) * 0.02f * C * 0 + (downY - y) * -0f;
                }
                // incremental scroll:
                if (appsOpen) { appScroll += (downY - y); downY = y; }
                return true;
            case MotionEvent.ACTION_UP:
                float dx = x - downX, dy = y - downY;
                long dur = System.currentTimeMillis() - downT;
                handleUp(x, y, dx, dy, dur);
                return true;
        }
        return true;
    }

    void handleUp(float x, float y, float dx, float dy, long dur) {
        if (screen == S_LOAD) { screen = S_MAP; return; }
        if (appsOpen) {
            if (!dragged) tapAppsOverlay(x, y);
            return;
        }
        if (screen == S_MAP) { tapMap(x, y); return; }
        // LEVEL
        float cx = x / C, cy = y / C;
        if (btnMap.contains(x, y)) { screen = S_MAP; return; }
        if (btnAppsLvl.contains(x, y)) { appsOpen = true; appScroll = 0; return; }
        // swipe gestures
        if (dy < -C * 2.2f && dur < 500) { heroJump(); return; }
        Turtle hitT = turtleAt(cx, cy);
        if (dy > C * 2.2f && dur < 500) { // swipe down
            if (hitT != null) { stompTurtle(hitT); return; }
        }
        // double tap = jump
        float nowS = System.currentTimeMillis() / 1000f;
        if (nowS - lastTapT < 0.32f) { lastTapT = -9f; heroJump(); return; }
        lastTapT = nowS;
        if (dragged) return;
        // turtles first
        if (hitT != null) { tapTurtle(hitT); return; }
        // startle nearby turtles on ground tap
        // blocks
        for (Block b : blocks) {
            if (cx >= b.x - 0.5f && cx <= b.x + 3.5f && cy >= b.y - 0.5f && cy <= b.y + 3.5f) { bumpBlock(b); return; }
        }
        // app icons
        for (IconSpot s : spots) {
            float bob = (float) Math.sin(time * 2.2f + s.x) * 0.35f;
            float ix = s.x, iy = s.y + bob;
            if (Math.abs(cx - ix) <= 2.6f && cy <= iy && cy >= iy - 5.6f) {
                addCoins(1);
                spawnSpark(ix, iy - 3, 0xFF7CFC98);
                host.launchApp(s.app.pkg, s.app.cls);
                return;
            }
        }
        // flag tap = walk there
        // ground tap: hero walks, turtles startle
        hTarget = cx;
        for (int i = 0; i < 3; i++) spawnDust(cx, cy > groundY - 6 ? groundY : cy);
        for (Turtle t : turtles) {
            if (t.state == 0 && Math.abs((t.x + 2) - cx) < 7 && Math.abs(t.surfY - groundY) < 1) {
                t.state = 3; t.stateT = 1.1f; t.dir = (t.x + 2 < cx) ? -1 : 1;
                t.bubble = "!"; t.bubbleT = 0.8f;
            }
        }
    }

    Turtle turtleAt(float cx, float cy) {
        for (Turtle t : turtles) {
            if (cx >= t.x - 0.6f && cx <= t.x + 5.2f && cy <= t.surfY + 0.6f && cy >= t.surfY - 4.6f) return t;
        }
        return null;
    }

    void tapTurtle(Turtle t) {
        if (t.state == 0 || t.state == 3) {
            t.state = 1; t.stateT = 3f;
            t.bubble = "HEY!"; t.bubbleT = 1.1f;
            spawnDust(t.x + 2, t.surfY);
        } else if (t.state == 1) {
            t.state = 2; t.stateT = 1.6f; t.dir = hFace ? 1 : -1;
            t.bubble = "WHOA!"; t.bubbleT = 0.9f;
        }
    }

    void stompTurtle(Turtle t) {
        if (t.state == 0 || t.state == 3) {
            t.state = 1; t.stateT = 3f; t.bubble = "!"; t.bubbleT = 0.9f;
        } else if (t.state == 1) {
            t.state = 2; t.stateT = 1.6f; t.bubble = "GO!"; t.bubbleT = 0.8f;
        } else if (t.state == 2) {
            t.state = 1; t.stateT = 2f;
        }
        heroJump();
    }

    void tapMap(float x, float y) {
        if (btnHome.contains(x, y)) { host.requestHomeRole(); showToast("PICK SUPER NEXUS AS HOME"); return; }
        if (btnAppsMap.contains(x, y)) { appsOpen = true; appScroll = 0; return; }
        for (int i = 0; i < 20; i++) {
            float ddx = x - nodeX[i], ddy = y - nodeY[i];
            if (ddx * ddx + ddy * ddy <= (C * 2.6f) * (C * 2.6f)) {
                if (i < unlocked) { buildLevel(i); screen = S_LEVEL; }
                else showToast("LEVEL LOCKED - CLEAR " + LEVELS[i - 1].name.toUpperCase(Locale.US) + " FIRST");
                return;
            }
        }
    }

    void tapAppsOverlay(float x, float y) {
        // close button
        if (x > W - C * 5 && y < C * 5) { appsOpen = false; return; }
        float cellW = W / 4f, cellH = C * 6.6f;
        float gy = C * 7f - appScroll;
        for (int i = 0; i < apps.size(); i++) {
            float ax = (i % 4) * cellW, ay = gy + (i / 4) * cellH;
            if (x >= ax && x < ax + cellW && y >= ay && y < ay + cellH) {
                AppEntry a = apps.get(i);
                appsOpen = false;
                host.launchApp(a.pkg, a.cls);
                return;
            }
        }
    }

    /** Back: close overlay, or level -> map. Returns true if consumed. */
    boolean onBack() {
        if (appsOpen) { appsOpen = false; return true; }
        if (screen == S_LEVEL) { screen = S_MAP; return true; }
        return false;
    }

    // ================= DRAW HELPERS =================
    void rect(Canvas cv, float x, float y, float w, float h, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawRect(x * C, y * C, (x + w) * C, (y + h) * C, p);
    }
    void rectPx(Canvas cv, float x, float y, float w, float h, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawRect(x, y, x + w, y + h, p);
    }
    void text(Canvas cv, String s, float xCells, float yCells, float sizeCells, int color, Paint.Align align) {
        tp.setColor(color); tp.setTextSize(sizeCells * C); tp.setTextAlign(align);
        cv.drawText(s, xCells * C, yCells * C, tp);
    }
    void textPx(Canvas cv, String s, float x, float y, float sizePx, int color, Paint.Align align) {
        tp.setColor(color); tp.setTextSize(sizePx); tp.setTextAlign(align);
        cv.drawText(s, x, y, tp);
    }
    /** Chunky pixel title: same text stamped with offsets for a blocky shadow. */
    void bigTitle(Canvas cv, String s, float cxCells, float yCells, float sizeCells, int color, int shadow) {
        text(cv, s, cxCells + 0.22f, yCells + 0.22f, sizeCells, shadow, Paint.Align.CENTER);
        text(cv, s, cxCells, yCells, sizeCells, color, Paint.Align.CENTER);
    }
    /** Draw a string-map sprite. Chars map via palette fn below. u = pixel unit in px. */
    void drawMapSprite(Canvas cv, String[] map, float xPx, float yPx, float u, boolean flip, java.util.Map<Character, Integer> pal) {
        for (int r = 0; r < map.length; r++) {
            String row = map[r];
            for (int cix = 0; cix < row.length(); cix++) {
                char ch = row.charAt(cix);
                if (ch == '.' || ch == ' ') continue;
                Integer col = pal.get(ch);
                if (col == null) continue;
                int cc = flip ? (row.length() - 1 - cix) : cix;
                rectPx(cv, xPx + cc * u, yPx + r * u, u + 0.5f, u + 0.5f, col);
            }
        }
    }
    void pixelButton(Canvas cv, RectF out, float x, float y, float w, float h, String label, int bg, int fg) {
        out.set(x, y, x + w, y + h);
        rectPx(cv, x + 3, y + 3, w, h, 0xFF101018);
        rectPx(cv, x, y, w, h, bg);
        rectPx(cv, x, y, w, 4, 0x55FFFFFF);
        rectPx(cv, x, y + h - 4, w, 4, 0x33000000);
        textPx(cv, label, x + w / 2f, y + h / 2f + h * 0.18f, h * 0.42f, fg, Paint.Align.CENTER);
    }
    void drawToast(Canvas cv) {
        float w = W * 0.86f, h = C * 3.4f, x = (W - w) / 2f, y = H * 0.10f;
        rectPx(cv, x, y, w, h, 0xE6101018);
        rectPx(cv, x, y, w, 4, 0xFFFFD23F);
        textPx(cv, toast, W / 2f, y + h * 0.62f, C * 1.25f, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    // ================= LOAD SCREEN =================
    void drawLoad(Canvas cv) {
        // night sky + stars + ground strip
        rect(cv, 0, 0, COLS, rows, 0xFF0B1030);
        Random r = new Random(42);
        for (int i = 0; i < 70; i++) {
            float sx = r.nextFloat() * COLS, sy = r.nextFloat() * rows * 0.7f;
            rect(cv, sx, sy, 0.5f, 0.5f, (i % 3 == 0) ? 0xFFFFD23F : 0xFFBFD8FF);
        }
        rect(cv, 0, rows - 6, COLS, 6, 0xFF7E4F30);
        rect(cv, 0, rows - 6, COLS, 1, 0xFF46C93C);
        bigTitle(cv, "SUPER", COLS / 2f, rows * 0.20f, 4.6f, 0xFFFFD23F, 0xFF8A4B00);
        bigTitle(cv, "NEXUS", COLS / 2f, rows * 0.20f + 5.4f, 4.6f, 0xFF2EC4B6, 0xFF0B4F47);
        bigTitle(cv, "BROTHERS", COLS / 2f, rows * 0.20f + 10.8f, 4.6f, 0xFFFF9F1C, 0xFF7A3400);
        text(cv, "A PIXEL WORLD THAT IS YOUR PHONE", COLS / 2f, rows * 0.20f + 15.6f, 1.35f, 0xFFDFF3FF, Paint.Align.CENTER);
        // hero + turtle mascots
        drawHero(cv, COLS * 0.30f, rows - 6, true, 0);
        drawTurtle(cv, COLS * 0.62f, rows - 6, -1, 0, time);
        // loading bar
        float bw = COLS * 0.72f, bx = (COLS - bw) / 2f, by = rows * 0.66f;
        rect(cv, bx - 0.5f, by - 0.5f, bw + 1, 3.4f, 0xFFFFFFFF);
        rect(cv, bx, by, bw, 2.4f, 0xFF101018);
        float prog = Math.min(1f, loadT / LOAD_LEN);
        rect(cv, bx, by, bw * prog, 2.4f, 0xFF46C93C);
        text(cv, "LOADING WORLD...", COLS / 2f, by + 6.4f, 1.5f, 0xFFFFFFFF, Paint.Align.CENTER);
        String tip = TIPS[(int) (loadT / 0.75f) % TIPS.length];
        text(cv, tip, COLS / 2f, by + 9.6f, 1.05f, 0xFFFFD23F, Paint.Align.CENTER);
        if ((time * 2) % 2 < 1) text(cv, "TAP TO SKIP", COLS / 2f, rows - 1.2f, 1.1f, 0xFF9FB6D8, Paint.Align.CENTER);
    }

    // ================= WORLD MAP =================
    void drawMap(Canvas cv) {
        rect(cv, 0, 0, COLS, rows, 0xFF79A6E8);
        // sky gradient bands
        for (int i = 0; i < 8; i++) rect(cv, 0, i * rows / 8f, COLS, rows / 8f + 1, Color.rgb(90 + i * 8, 140 + i * 10, 220 - i * 6));
        // distant hills
        rect(cv, 0, rows * 0.78f, COLS, rows * 0.22f, 0xFF3E9E4F);
        rect(cv, 0, rows * 0.86f, COLS, rows * 0.14f, 0xFF2F7D3C);
        // blocky clouds
        Random cr = new Random(7);
        for (int i = 0; i < 5; i++) {
            float cxp = ((cr.nextFloat() * COLS + time * 0.5f) % (COLS + 12)) - 6, cyp = 3 + cr.nextFloat() * 5;
            rect(cv, cxp, cyp, 7, 1.6f, 0xF2FFFFFF); rect(cv, cxp + 1.5f, cyp - 1, 4, 1, 0xF2FFFFFF);
        }
        bigTitle(cv, "WORLD MAP", COLS / 2f, 4.6f, 3.4f, 0xFFFFD23F, 0xFF8A4B00);
        text(cv, "20 LEVELS - 5 ZONES - CLEAR ONE TO UNLOCK THE NEXT", COLS / 2f, 7.6f, 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
        text(cv, "COINS: " + coins, COLS / 2f, 9.8f, 1.3f, 0xFFFFD23F, Paint.Align.CENTER);
        // zone labels + path
        String[] zoneNames = {"ZONE 1 - PIXEL PLAINS", "ZONE 2 - CIRCUIT CAVERNS", "ZONE 3 - SKY CIRCUIT", "ZONE 4 - GEARWORKS DEPTHS", "ZONE 5 - STAR NEXUS CASTLE"};
        for (int z = 0; z < 5; z++) {
            float zy = (nodeY[z * 4] - C * 2.6f) / C;
            text(cv, zoneNames[z], 2, zy, 1.15f, 0xE6FFFFFF, Paint.Align.LEFT);
        }
        // path segments
        p.setColor(0xFFFFE9A8); p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 19; i++) {
            float x1 = nodeX[i], y1 = nodeY[i], x2 = nodeX[i + 1], y2 = nodeY[i + 1];
            int steps = 14;
            for (int s = 0; s <= steps; s++) {
                float fx = x1 + (x2 - x1) * s / steps, fy = y1 + (y2 - y1) * s / steps;
                rectPx(cv, fx - C * 0.32f, fy - C * 0.32f, C * 0.64f, C * 0.64f, (i + 1 < unlocked) ? 0xFFFFD23F : 0x99FFE9A8);
            }
        }
        // nodes
        for (int i = 0; i < 20; i++) {
            boolean open = i < unlocked;
            boolean done = i < unlocked - 1 || (unlocked == 20 && i == 19);
            float rad = C * (open ? 2.05f : 1.8f);
            if (open && i == unlocked - 1) rad *= 1f + 0.10f * (float) Math.sin(time * 4);
            rectPx(cv, nodeX[i] - rad + 3, nodeY[i] - rad + 4, rad * 2, rad * 2, 0x66000000);
            int bg = !open ? 0xFF5A6272 : (done ? 0xFF2FA84F : 0xFFFF9F1C);
            rectPx(cv, nodeX[i] - rad, nodeY[i] - rad, rad * 2, rad * 2, bg);
            rectPx(cv, nodeX[i] - rad, nodeY[i] - rad, rad * 2, 4, 0x55FFFFFF);
            if (open) {
                textPx(cv, String.valueOf(i + 1), nodeX[i], nodeY[i] + rad * 0.36f, rad * 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
            } else {
                // pixel lock
                float s = rad * 0.55f;
                rectPx(cv, nodeX[i] - s, nodeY[i] - s * 0.2f, s * 2, s * 1.3f, 0xFFD8DEE8);
                rectPx(cv, nodeX[i] - s * 0.6f, nodeY[i] - s * 1.05f, s * 1.2f, s * 0.9f, 0x00000000);
                p.setColor(0xFFD8DEE8); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
                cv.drawRect(nodeX[i] - s * 0.6f, nodeY[i] - s * 1.05f, nodeX[i] + s * 0.6f, nodeY[i] - s * 0.1f, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (open) textPx(cv, LEVELS[i].name, nodeX[i], nodeY[i] + rad + C * 1.5f, C * 0.95f, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        // hero stands at current node
        int cur = Math.min(unlocked - 1, 19);
        drawHero(cv, nodeX[cur] / C - 3.6f, nodeY[cur] / C + 2.1f, true, 0);
        // buttons
        pixelButton(cv, btnHome, W * 0.05f, H - C * 5.2f, W * 0.43f, C * 3.6f, "SET AS HOME", 0xFF2EC4B6, 0xFF062A28);
        pixelButton(cv, btnAppsMap, W * 0.52f, H - C * 5.2f, W * 0.43f, C * 3.6f, "ALL APPS", 0xFFFF9F1C, 0xFF331D00);
    }

    // ================= SPRITES =================
    static final String[] HERO_TOP = {
        ".TTTTTTT..",
        "TTTTTTTTTT",
        ".HHHHHHHH.",
        ".SSSSSSSS.",
        ".SESSSSES.",
        ".SSSSSSSS.",
        "..SSSSSS..",
        "KOOOOOOOO.",
        "KOOOOOOOO.",
        ".OJJJJJJO.",
        "..JJJJJJ..",
    };
    static final String[] HERO_LEGS_IDLE = {"..JJ..JJ..", "..JJ..JJ..", "..BB..BB.."};
    static final String[] HERO_LEGS_A    = {".JJ....JJ.", ".JJ....JJ.", "BBB....BBB"};
    static final String[] HERO_LEGS_B    = {"...JJJJ...", "....JJ....", "...BB.BB.."};
    static java.util.Map<Character, Integer> heroPal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('T', 0xFF2EC4B6); m.put('H', 0xFF5A3A22); m.put('S', 0xFFFFC79A);
        m.put('E', 0xFF20242E); m.put('O', 0xFFFF7A1C); m.put('J', 0xFF0E7C72);
        m.put('B', 0xFF6B4226); m.put('K', 0xFFFFD23F);
        return m;
    }
    /** Hero: original Nexus explorer — teal cap, orange shirt, teal jumpsuit, gold backpack. */
    void drawHero(Canvas cv, float cxCells, float feetCells, boolean faceRight, int frame) {
        float u = C * 0.34f;
        float wCells = 10 * u / C, hCells = 14 * u / C;
        float xPx = (cxCells - wCells / 2f) * C, yPx = (feetCells - hCells) * C;
        // soft shadow
        p.setColor(0x38000000); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF((cxCells - 1.7f) * C, (feetCells - 0.35f) * C, (cxCells + 1.7f) * C, (feetCells + 0.25f) * C), p);
        java.util.Map<Character, Integer> pal = heroPal();
        drawMapSprite(cv, HERO_TOP, xPx, yPx, u, !faceRight, pal);
        String[] legs = frame == 1 ? HERO_LEGS_A : frame == 2 ? HERO_LEGS_B : HERO_LEGS_IDLE;
        drawMapSprite(cv, legs, xPx, yPx + 11 * u, u, !faceRight, pal);
    }

    static final String[] TURTLE_WALK = {
        "....CCCC....",
        "..CCCCCCCC..",
        ".CCCCCCCCCC.",
        "CCCCYYCCCCHH",
        "CCCCCCCCCCEH",
        ".CCCCCCCCCC.",
        "..CCCCCCCC..",
    };
    static final String[] TURTLE_SHELL = {
        "....CCCC....",
        "..CCCCCCCC..",
        ".CCCCCCCCCC.",
        "CCCCYYCCCCC.",
        "CCCCCCCCCCC.",
        ".CCCCCCCCCC.",
        "..CCCCCCCC..",
    };
    static java.util.Map<Character, Integer> turtlePal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('C', 0xFF1FA08C); m.put('Y', 0xFFFFD23F); m.put('H', 0xFF7ED491);
        m.put('E', 0xFF20242E); m.put('L', 0xFF14705F);
        return m;
    }
    /** Gear-turtle: teal shell with a gold gear hub. state 0/3 walk, 1 shell, 2 slide. */
    void drawTurtle(Canvas cv, float xCells, float surfY, float dir, int state, float legPh) {
        float u = C * 0.37f;
        float hCells = 8 * u / C;
        float xPx = xCells * C, yPx = (surfY - hCells) * C;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF(xPx, (surfY - 0.3f) * C, xPx + 12 * u, (surfY + 0.25f) * C), p);
        boolean flip = dir < 0;
        if (state == 1 || state == 2) {
            float bounce = state == 2 ? Math.abs((float) Math.sin(time * 18)) * 0.25f : 0f;
            drawMapSprite(cv, TURTLE_SHELL, xPx, yPx - bounce * C, u, flip, turtlePal());
            // spinning gear hub glint
            rectPx(cv, xPx + 5 * u, yPx + 2.6f * u - bounce * C, u, u, 0xFFFFFFFF);
        } else {
            drawMapSprite(cv, TURTLE_WALK, xPx, yPx, u, flip, turtlePal());
            String[] legs = ((int) legPh % 2 == 0)
                    ? new String[]{"LL..LL..LL.."} : new String[]{"..LL..LL..LL"};
            drawMapSprite(cv, legs, xPx, yPx + 7 * u, u, flip, turtlePal());
            // rotating gear spokes on the shell hub
            float gx = xPx + 5.5f * u, gy = yPx + 3.5f * u;
            p.setColor(0xFFB8860B); p.setStyle(Paint.Style.FILL);
            float a = time * 3f + xCells;
            for (int k = 0; k < 4; k++) {
                float dx = (float) Math.cos(a + k * Math.PI / 2) * u * 1.15f;
                float dy = (float) Math.sin(a + k * Math.PI / 2) * u * 1.15f;
                rectPx(cv, gx + dx - u * 0.3f, gy + dy - u * 0.3f, u * 0.6f, u * 0.6f, 0xFFB8860B);
            }
        }
    }

    // ================= LEVEL DRAW =================
    void drawLevel(Canvas cv) {
        LevelDef d = LEVELS[curLevel];
        // sky bands (gradient)
        int bands = 14;
        for (int i = 0; i < bands; i++) {
            float f = i / (float) bands;
            int col = Color.rgb(
                    (int) (Color.red(d.skyA) + (Color.red(d.skyB) - Color.red(d.skyA)) * f),
                    (int) (Color.green(d.skyA) + (Color.green(d.skyB) - Color.green(d.skyA)) * f),
                    (int) (Color.blue(d.skyA) + (Color.blue(d.skyB) - Color.blue(d.skyA)) * f));
            rect(cv, 0, i * rows / bands, COLS, rows / bands + 1.2f, col);
        }
        boolean dark = curLevel >= 4;
        if (dark) for (float[] s : stars) {
            float tw = 0.35f + 0.3f * (float) Math.sin(time * 2 + s[2] * 9);
            rect(cv, s[0], s[1], tw, tw, 0xFFDCE9FF);
        } else {
            // pixel sun
            float sx = COLS - 10, sy = 7;
            rect(cv, sx, sy, 5, 5, 0xFFFFD23F); rect(cv, sx + 0.7f, sy + 0.7f, 3.6f, 3.6f, 0xFFFFE97A);
        }
        // hills (stepped pixel mounds)
        Random hr = new Random(d.seed);
        for (int i = 0; i < 4; i++) {
            float hx0 = hr.nextFloat() * COLS - 6, hw = 12 + hr.nextFloat() * 10, hh = 4 + hr.nextFloat() * 4;
            for (int sIdx = 0; sIdx < 4; sIdx++) {
                float inset = sIdx * hw * 0.14f, top = groundY - hh + sIdx * hh * 0.25f;
                rect(cv, hx0 + inset, top, hw - inset * 2, groundY - top, d.hill);
            }
        }
        // clouds
        for (float[] cl : clouds) {
            rect(cv, cl[0], cl[1], cl[2], 1.5f, 0xEFFFFFFF);
            rect(cv, cl[0] + cl[2] * 0.25f, cl[1] - 0.9f, cl[2] * 0.5f, 0.9f, 0xEFFFFFFF);
        }
        // platforms
        for (Plat pl : plats) drawPlatform(cv, pl, d);
        // ground
        rect(cv, 0, groundY, COLS, 1, d.grass);
        rect(cv, 0, groundY + 1, COLS, 0.5f, Color.rgb(Color.red(d.grass) / 2, Color.green(d.grass) / 2, Color.blue(d.grass) / 2));
        for (int gx = 0; gx < COLS; gx += 2) {
            for (float gy = groundY + 1.5f; gy < rows; gy += 1.6f) {
                int col = ((gx / 2 + (int) (gy * 2)) % 2 == 0) ? d.dirtA : d.dirtB;
                rect(cv, gx, gy, 2, 1.6f, col);
            }
        }
        // goal flag
        drawFlag(cv);
        // Nexus blocks
        for (Block b : blocks) drawBlock(cv, b);
        // collectible app icons
        for (IconSpot s : spots) drawIconSpot(cv, s);
        // turtles + bubbles
        for (Turtle t : turtles) {
            drawTurtle(cv, t.x, t.surfY, t.dir, t.state, t.legPh);
            if (t.bubble != null && t.bubbleT > 0) {
                float bx = (t.x + 2.2f) * C, by = (t.surfY - 6.4f) * C;
                float tw = tp.measureText(t.bubble);
                tp.setTextSize(C * 1.15f);
                tw = tp.measureText(t.bubble);
                rectPx(cv, bx - tw / 2 - C * 0.5f, by - C * 1.5f, tw + C, C * 1.9f, 0xFFFFFFFF);
                rectPx(cv, bx - C * 0.3f, by + C * 0.4f, C * 0.6f, C * 0.5f, 0xFFFFFFFF);
                textPx(cv, t.bubble, bx, by + C * 0.05f, C * 1.15f, 0xFF20242E, Paint.Align.CENTER);
            }
        }
        // hero
        int frame = !hOnGround ? 2 : (hTarget != null ? ((int) hLegPh % 2 == 0 ? 1 : 2) : ((int) (time * 1.6f) % 2 == 0 ? 0 : 2));
        drawHero(cv, hx, hy, hFace, frame);
        // particles
        for (Particle pt : parts) {
            int a = Math.max(0, Math.min(255, (int) (255 * pt.life / pt.max)));
            int col = Color.argb(a, Color.red(pt.color), Color.green(pt.color), Color.blue(pt.color));
            rect(cv, pt.x - pt.size / 2, pt.y - pt.size / 2, pt.size, pt.size, col);
        }
        drawHUD(cv);
        pixelButton(cv, btnMap, W * 0.03f, C * 5.4f, W * 0.24f, C * 3f, "MAP", 0xFF2EC4B6, 0xFF062A28);
        pixelButton(cv, btnAppsLvl, W * 0.73f, C * 5.4f, W * 0.24f, C * 3f, "APPS", 0xFFFF9F1C, 0xFF331D00);
        if (levelDone) bigTitle(cv, "COURSE CLEAR!", COLS / 2f, rows * 0.36f, 3.2f, 0xFFFFD23F, 0xFF8A4B00);
    }

    void drawPlatform(Canvas cv, Plat pl, LevelDef d) {
        rect(cv, pl.x, pl.y, pl.w, 0.9f, d.grass);
        rect(cv, pl.x, pl.y + 0.9f, pl.w, 1.7f, d.dirtA);
        rect(cv, pl.x, pl.y + 2.6f, pl.w, 0.4f, d.dirtB);
        for (float bx = pl.x + 1.2f; bx < pl.x + pl.w - 1; bx += 2.4f)
            rect(cv, bx, pl.y + 1.5f, 0.5f, 0.5f, d.dirtB);
        rect(cv, pl.x, pl.y, 0.35f, 3f, 0x33000000);
        rect(cv, pl.x + pl.w - 0.35f, pl.y, 0.35f, 3f, 0x33000000);
    }

    void drawBlock(Canvas cv, Block b) {
        float y = b.y - b.bump * 0.9f;
        rect(cv, b.x, y, 3, 3, b.used ? 0xFF8A6A3A : 0xFFE8A020);
        rect(cv, b.x + 0.25f, y + 0.25f, 2.5f, 2.5f, b.used ? 0xFF75572F : 0xFFF7B733);
        rect(cv, b.x + 0.25f, y + 0.25f, 0.45f, 0.45f, 0xFF7A4A12);
        rect(cv, b.x + 2.3f, y + 0.25f, 0.45f, 0.45f, 0xFF7A4A12);
        rect(cv, b.x + 0.25f, y + 2.3f, 0.45f, 0.45f, 0xFF7A4A12);
        rect(cv, b.x + 2.3f, y + 2.3f, 0.45f, 0.45f, 0xFF7A4A12);
        if (!b.used) text(cv, "N", b.x + 1.5f, y + 2.25f, 1.7f, 0xFF7A3400, Paint.Align.CENTER);
    }

    void drawFlag(Canvas cv) {
        rect(cv, flagX, groundY - 11, 0.45f, 11, 0xFFD8DEE8);
        rect(cv, flagX - 0.8f, groundY - 11.6f, 2f, 1.2f, 0xFFFFD23F);
        // waving teal banner
        float wv = (float) Math.sin(time * 5) * 0.3f;
        rect(cv, flagX + 0.45f, groundY - 11, 3.6f, 1.1f, 0xFF2EC4B6);
        rect(cv, flagX + 0.45f, groundY - 9.9f, 3.2f + wv, 1.1f, 0xFF2EC4B6);
        rect(cv, flagX + 0.45f, groundY - 8.8f, 2.6f, 1f, 0xFF2EC4B6);
        rect(cv, flagX + 1.1f, groundY - 10.3f, 0.8f, 0.8f, 0xFFFFD23F);
        rect(cv, flagX - 1.4f, groundY - 1.1f, 3.2f, 1.1f, 0xFF5A6272);
    }

    void drawIconSpot(Canvas cv, IconSpot s) {
        float bob = (float) Math.sin(time * 2.2f + s.x * 1.7f) * 0.35f;
        float size = 4.3f;
        float ix = s.x - size / 2f, iy = s.y + bob - size - 0.55f;
        // glow pedestal
        p.setColor(0x55FFD23F); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF((s.x - 2.5f) * C, (s.y - 0.5f) * C, (s.x + 2.5f) * C, (s.y + 0.3f) * C), p);
        if (s.app.icon != null) {
            cv.drawBitmap(s.app.icon, null, new RectF(ix * C, iy * C, (ix + size) * C, (iy + size) * C), null);
        } else {
            rect(cv, ix, iy, size, size, 0xFF2EC4B6);
        }
        // sparkles
        float tw = (time * 1.4f + s.x) % 1.4f;
        if (tw < 0.7f) {
            float sxp = ix - 0.7f, syp = iy + tw * 2f;
            rect(cv, sxp, syp, 0.28f, 1f, 0xFFFFFFFF); rect(cv, sxp - 0.36f, syp + 0.36f, 1f, 0.28f, 0xFFFFFFFF);
        }
        String lbl = s.app.label.length() > 11 ? s.app.label.substring(0, 11) : s.app.label;
        tp.setTextSize(C * 0.92f);
        float lw = tp.measureText(lbl);
        rectPx(cv, (s.x * C) - lw / 2 - 4, (iy + size + 0.25f) * C, lw + 8, C * 1.15f, 0x99000000);
        text(cv, lbl, s.x, iy + size + 1.25f, 0.92f, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    // ================= HUD =================
    void drawHUD(Canvas cv) {
        rect(cv, 0, 0, COLS, 4.7f, 0xD9101018);
        rect(cv, 0, 4.7f, COLS, 0.3f, 0xFFFFD23F);
        int zone = curLevel / 4 + 1, lvl = curLevel % 4 + 1;
        text(cv, "WORLD " + zone + "-" + lvl, 1.2f, 2f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        text(cv, LEVELS[curLevel].name.toUpperCase(Locale.US), 1.2f, 4.05f, 1.05f, 0xFF9FD8FF, Paint.Align.LEFT);
        // coins
        rect(cv, COLS * 0.40f, 1.05f, 0.95f, 0.95f, 0xFFFFD23F);
        rect(cv, COLS * 0.40f + 0.18f, 1.23f, 0.59f, 0.59f, 0xFFFFE97A);
        text(cv, "x " + coins, COLS * 0.40f + 1.25f, 2f, 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        // score = battery
        text(cv, "SCORE", COLS * 0.60f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, battery < 0 ? "--%" : battery + "%", COLS * 0.60f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        // time = real clock
        String clk = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        text(cv, "TIME", COLS * 0.76f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, clk, COLS * 0.76f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        // hearts (lives)
        for (int i = 0; i < 3; i++) drawHeart(cv, COLS - 4.6f + i * 1.55f, 2.6f);
    }
    void drawHeart(Canvas cv, float x, float y) {
        int col = 0xFFE63946;
        rect(cv, x, y - 1f, 0.55f, 0.55f, col); rect(cv, x + 0.65f, y - 1f, 0.55f, 0.55f, col);
        rect(cv, x - 0.1f, y - 0.45f, 1.4f, 0.55f, col);
        rect(cv, x + 0.1f, y + 0.1f, 1f, 0.5f, col);
        rect(cv, x + 0.35f, y + 0.6f, 0.5f, 0.45f, col);
    }

    // ================= APPS OVERLAY =================
    void drawApps(Canvas cv) {
        rect(cv, 0, 0, COLS, rows, 0xF20B1030);
        bigTitle(cv, "ALL APPS", COLS / 2f, 3.6f, 2.6f, 0xFF2EC4B6, 0xFF0B4F47);
        text(cv, "TAP AN ICON TO OPEN IT", COLS / 2f, 5.6f, 1.05f, 0xFF9FB6D8, Paint.Align.CENTER);
        // close X
        rectPx(cv, W - C * 4.4f, C * 0.8f, C * 3.4f, C * 3.4f, 0xFFE63946);
        textPx(cv, "X", W - C * 2.7f, C * 0.8f + C * 2.45f, C * 2f, 0xFFFFFFFF, Paint.Align.CENTER);
        float cellW = W / 4f, cellH = C * 6.6f, top = C * 7f;
        float contentH = ((apps.size() + 3) / 4) * cellH;
        float maxScroll = Math.max(0, contentH - (H - top - C * 2));
        if (appScroll > maxScroll) appScroll = maxScroll;
        if (appScroll < 0) appScroll = 0;
        cv.save();
        cv.clipRect(0, top, W, H);
        for (int i = 0; i < apps.size(); i++) {
            AppEntry a = apps.get(i);
            float ax = (i % 4) * cellW, ay = top + (i / 4) * cellH - appScroll;
            if (ay + cellH < top || ay > H) continue;
            float isz = cellW * 0.52f;
            if (a.icon != null) cv.drawBitmap(a.icon, null, new RectF(ax + (cellW - isz) / 2, ay + 4, ax + (cellW + isz) / 2, ay + 4 + isz), null);
            String lbl = a.label.length() > 12 ? a.label.substring(0, 12) : a.label;
            textPx(cv, lbl, ax + cellW / 2, ay + 8 + isz + C * 1.1f, C * 0.95f, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        cv.restore();
    }
}
