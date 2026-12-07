package com.addinteractive.supernexus;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Super Nexus Brothers v0.4 — one Canvas view, four screens (LOAD / MAP / LEVEL / EDIT).
 * v0.4: SIDE-SCROLLER conversion. Seeded levels are 5 screens wide (270 cells) with a
 * smooth follow camera (background parallaxes at 0.35x, hills at 0.6x), ground broken
 * into segments by PITS (narrow ones jumpable, wide ones get a crossing aid: platform
 * chain, moving-platform ferry, spring pad, or staircase + bridge), pit-fall = lose a
 * heart and respawn at the last safe ground spot, and a HUD progress bar. The screen
 * splits into a GAME VIEWPORT on top and a dedicated SNES-style CONTROLLER DECK below
 * (D-pad cross, purple A/B/X/Y diamond, SELECT = apps, START = map) — controls no
 * longer float over the game; the builder tray likewise lives in its own bottom space.
 * Builder/custom levels stay single-screen (worldW = COLS, camera locked at 0).
 * v0.3's builder, 7 enemy kinds, hurt system and multi-touch pad tracking are unchanged.
 * All art is original.
 */
public class GameView extends View {
    // ---------- screens ----------
    static final int S_LOAD = 0, S_MAP = 1, S_LEVEL = 2, S_EDIT = 3;
    int screen = S_LOAD;
    float loadT = 0f;
    static final float LOAD_LEN = 2.2f;
    static final String[] TIPS = {
        "TIP: USE THE PAD - HOLD A DIRECTION TO RUN!",
        "TIP: HOLD JUMP FOR A HIGHER JUMP.",
        "TIP: STOMP TURTLES - BUT NOT THE SPIKY ONE!",
        "TIP: BUMP THE NEXUS BLOCKS FOR COINS.",
        "TIP: REACH THE STAR FLAG TO CLEAR A LEVEL.",
        "TIP: BUILD YOUR OWN LEVELS FROM THE WORLD MAP!"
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
        new LevelDef("First Steps Field",   "PIXEL PLAINS",     101, 3, 0.85f, 0xFF3E7CD6, 0xFF9BD4FF, 0xFF3E9E4F, 0xFF46C93C, 0xFF9C6644, 0xFF7E4F30),
        new LevelDef("Breezy Brick Hills",  "PIXEL PLAINS",     137, 3, 0.95f, 0xFF3E7CD6, 0xFFAEE0FF, 0xFF37914A, 0xFF4CD344, 0xFFA56B47, 0xFF86552F),
        new LevelDef("Turtle Trot Trail",   "PIXEL PLAINS",     173, 4, 1.05f, 0xFF3570C8, 0xFF9BD4FF, 0xFF2F8442, 0xFF3FBF35, 0xFF96603F, 0xFF7A4C2C),
        new LevelDef("Plains Gatehouse",    "PIXEL PLAINS",     209, 4, 1.10f, 0xFF2E63B8, 0xFF8FCBFF, 0xFF287539, 0xFF37AC2E, 0xFF8A5A3A, 0xFF714628),
        new LevelDef("Glowcap Grotto",      "CIRCUIT CAVERNS",  307, 4, 1.00f, 0xFF0B2038, 0xFF14456B, 0xFF0E5A50, 0xFF1FA08C, 0xFF4A3B52, 0xFF382C40),
        new LevelDef("Copper Wire Deep",    "CIRCUIT CAVERNS",  343, 4, 1.10f, 0xFF0A1B30, 0xFF123C60, 0xFF0C4F47, 0xFF1B9480, 0xFF443450, 0xFF33273E),
        new LevelDef("Battery Basement",    "CIRCUIT CAVERNS",  379, 5, 1.15f, 0xFF081628, 0xFF103456, 0xFF0A463E, 0xFF178873, 0xFF3E3048, 0xFF2E2438),
        new LevelDef("Crystal Capacitor",   "CIRCUIT CAVERNS",  401, 5, 1.20f, 0xFF071222, 0xFF0E2C4C, 0xFF083A34, 0xFF127A68, 0xFF382C44, 0xFF2A2034),
        new LevelDef("Cloudstep Climb",     "SKY CIRCUIT",      503, 4, 1.10f, 0xFF5B6EE0, 0xFFFFB37A, 0xFF7A86D9, 0xFF8FE388, 0xFFB07A4E, 0xFF96603E),
        new LevelDef("Balloon Byte Bridge", "SKY CIRCUIT",      541, 5, 1.15f, 0xFF5266D4, 0xFFFFA668, 0xFF6E7CD0, 0xFF84D678, 0xFFA56E46, 0xFF8A5836),
        new LevelDef("Storm Coil Spires",   "SKY CIRCUIT",      577, 5, 1.25f, 0xFF4758C4, 0xFFFF9A5C, 0xFF626FC2, 0xFF78C868, 0xFF9C6642, 0xFF7E5032),
        new LevelDef("Aurora Airship Deck", "SKY CIRCUIT",      613, 5, 1.30f, 0xFF3E4AB4, 0xFFFF8E52, 0xFF565FB2, 0xFF6CBA58, 0xFF92603E, 0xFF764A2E),
        new LevelDef("Brass Boiler Run",    "GEARWORKS DEPTHS", 701, 5, 1.20f, 0xFF2A1408, 0xFF6E3410, 0xFF59331A, 0xFFC9862E, 0xFF5A4232, 0xFF463326),
        new LevelDef("Piston Pit",          "GEARWORKS DEPTHS", 739, 5, 1.30f, 0xFF241006, 0xFF62300E, 0xFF4E2C16, 0xFFBC7A28, 0xFF523C2C, 0xFF3E2E22),
        new LevelDef("Clockwork Catacombs", "GEARWORKS DEPTHS", 773, 6, 1.35f, 0xFF1E0E05, 0xFF562A0C, 0xFF452612, 0xFFAE6E24, 0xFF4A3626, 0xFF38281C),
        new LevelDef("The Great Flywheel",  "GEARWORKS DEPTHS", 809, 6, 1.40f, 0xFF180B04, 0xFF4A240A, 0xFF3C200E, 0xFFA06220, 0xFF42301F, 0xFF322417),
        new LevelDef("Starlight Ramparts",  "STAR NEXUS CASTLE",907, 5, 1.30f, 0xFF0A1030, 0xFF27336E, 0xFF1E2A55, 0xFF5A6EC9, 0xFF3A3450, 0xFF2C2840),
        new LevelDef("Comet Courtyard",     "STAR NEXUS CASTLE",941, 6, 1.35f, 0xFF080E2A, 0xFF232E64, 0xFF1A2450, 0xFF5264BC, 0xFF342F4A, 0xFF28243A),
        new LevelDef("Nexus Throne Steps",  "STAR NEXUS CASTLE",977, 6, 1.45f, 0xFF060A24, 0xFF1F2A5A, 0xFF162046, 0xFF4A5AB0, 0xFF2E2A44, 0xFF242034),
        new LevelDef("Final Star Gate",     "STAR NEXUS CASTLE",1013,6, 1.55f, 0xFF04081C, 0xFF1B2550, 0xFF121C3E, 0xFF4252A2, 0xFF28243C, 0xFF201C30),
    };

    // platform styles: 0 classic, 1 brick, 2 metal plate, 3 cloud, 4 wood, 5 crystal-stone, 6 bridge, 7 island
    static final int[][] STYLE_POOLS = {
        {1, 4, 0, 1}, {5, 2, 5, 0}, {3, 2, 3, 4}, {2, 4, 2, 1}, {5, 1, 5, 2},
    };
    static final String[] STYLE_NAMES = {"CLASSIC", "BRICK", "METAL", "CLOUD", "WOOD", "CRYSTAL", "BRIDGE", "ISLAND"};

    // ================= LEVEL OBJECT MODEL (builder + persistence) =================
    // Object types stored in custom level JSON.
    static final int O_PLAT = 0, O_STAIRS = 1, O_SLOPE = 2, O_NEXUS = 3, O_SOLID = 4,
            O_SPRING = 5, O_MOVING = 6, O_CONVEYOR = 7, O_SPIKES = 8, O_VENT = 9,
            O_SAW = 10, O_LAVA = 11, O_ENEMY = 12, O_DECOR = 13, O_APP = 14,
            O_FLAG = 15, O_START = 16, O_COIN = 17;
    // Enemy kinds (O_ENEMY variant).
    static final int EK_WALKER = 0, EK_SPEEDER = 1, EK_HOPPER = 2, EK_WINGED = 3,
            EK_CHARGER = 4, EK_SPIKY = 5, EK_BOT = 6;
    static final String[] EK_NAMES = {"WALKER", "SPEEDER", "HOPPER", "WINGED", "CHARGER", "SPIKY", "GEAR-BOT"};

    /** One placed object. Coordinate semantics per type:
     *  PLAT/MOVING/CONVEYOR: x=left, y=TOP surface, w=width cells.
     *  STAIRS/SLOPE: x=left, y=BASE surface (steps rise 3 above y), w=6 fixed-ish.
     *  NEXUS/SOLID: x,y = top-left of the 3x3 block.
     *  SPRING/SPIKES/VENT/SAW/LAVA/DECOR/APP/FLAG/START/ENEMY: y = surface stood on
     *  (SAW: surface under its track; WINGED: y = flight centre line).
     *  COIN: x,y = centre. variant: style / behavior / enemy kind / decor type.
     *  rng: enemy patrol half-range in cells (0 = derive from surface). */
    static class LObj {
        int type, variant, w = 8;
        float x, y, rng = 0f;
        boolean flip = false;
        String pkg = null, cls = null;
        LObj() {}
        LObj(int t, float x, float y) { type = t; this.x = x; this.y = y; }
        LObj copy() {
            LObj o = new LObj(type, x, y);
            o.variant = variant; o.w = w; o.rng = rng; o.flip = flip; o.pkg = pkg; o.cls = cls;
            return o;
        }
    }

    // ---------- library ----------
    static final int CAT_LAND = 0, CAT_BLOCKS = 1, CAT_HAZ = 2, CAT_ENEMY = 3, CAT_DECOR = 4, CAT_APPS = 5, CAT_SPECIAL = 6;
    static final String[] CAT_NAMES = {"LAND", "BLOCKS", "HAZARDS", "ENEMIES", "DECOR", "APPS", "SPECIAL"};
    static class LibItem { int cat, type, variant, w; String name; }
    static final List<LibItem> LIB = new ArrayList<>();
    static LibItem li(int cat, int type, int variant, int w, String name) {
        LibItem i = new LibItem(); i.cat = cat; i.type = type; i.variant = variant; i.w = w; i.name = name; return i;
    }
    static {
        for (int s = 0; s < 6; s++) LIB.add(li(CAT_LAND, O_PLAT, s, 9, STYLE_NAMES[s] + " PLAT"));
        LIB.add(li(CAT_LAND, O_PLAT, 7, 8, "ISLAND"));
        LIB.add(li(CAT_LAND, O_STAIRS, 0, 6, "STAIRS"));
        LIB.add(li(CAT_LAND, O_PLAT, 6, 9, "BRIDGE"));
        LIB.add(li(CAT_LAND, O_SLOPE, 0, 8, "SLOPE"));
        LIB.add(li(CAT_BLOCKS, O_NEXUS, 0, 3, "NEXUS BLOCK"));
        LIB.add(li(CAT_BLOCKS, O_SOLID, 0, 3, "SOLID BLOCK"));
        LIB.add(li(CAT_BLOCKS, O_SPRING, 0, 3, "SPRING PAD"));
        LIB.add(li(CAT_BLOCKS, O_MOVING, 0, 8, "MOVER SIDE"));
        LIB.add(li(CAT_BLOCKS, O_MOVING, 1, 8, "MOVER UP/DN"));
        LIB.add(li(CAT_BLOCKS, O_CONVEYOR, 0, 8, "BELT RIGHT"));
        LIB.add(li(CAT_BLOCKS, O_CONVEYOR, 1, 8, "BELT LEFT"));
        LIB.add(li(CAT_HAZ, O_SPIKES, 0, 2, "SPIKES"));
        LIB.add(li(CAT_HAZ, O_VENT, 0, 2, "FIRE VENT"));
        LIB.add(li(CAT_HAZ, O_SAW, 0, 3, "SAW SHORT"));
        LIB.add(li(CAT_HAZ, O_SAW, 1, 3, "SAW LONG"));
        LIB.add(li(CAT_HAZ, O_LAVA, 0, 4, "LAVA PIT"));
        for (int k = 0; k < 7; k++) LIB.add(li(CAT_ENEMY, O_ENEMY, k, 4, EK_NAMES[k]));
        LIB.add(li(CAT_DECOR, O_DECOR, 0, 2, "DECOR A"));
        LIB.add(li(CAT_DECOR, O_DECOR, 1, 2, "DECOR B"));
        LIB.add(li(CAT_DECOR, O_DECOR, 2, 2, "DECOR C"));
        LIB.add(li(CAT_DECOR, O_DECOR, 3, 2, "DECOR D"));
        LIB.add(li(CAT_SPECIAL, O_FLAG, 0, 3, "STAR FLAG"));
        LIB.add(li(CAT_SPECIAL, O_START, 0, 3, "HERO START"));
        LIB.add(li(CAT_SPECIAL, O_COIN, 0, 1, "COIN"));
    }
    List<LibItem> libFor(int cat) {
        List<LibItem> out = new ArrayList<>();
        for (LibItem i : LIB) if (i.cat == cat) out.add(i);
        return out;
    }

    // ---------- shared state ----------
    final MainActivity host;
    final SharedPreferences prefs;
    final Paint p = new Paint();
    final Paint tp = new Paint();
    float W, H, C;            // view size + pixel cell size (cells across = 54)
    static final int COLS = 54;
    int rows;                 // rows inside the GAME VIEWPORT (play + editor)
    int rowsFull;             // rows across the full screen (load / map screens)
    float viewH, deckH;       // v0.4: game viewport height + control-deck height (px)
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
    AppEntry appByPkg(String pkg) {
        for (AppEntry a : apps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    // ---------- world map ----------
    final RectF btnHome = new RectF(), btnAppsMap = new RectF(), btnBuild = new RectF();
    final float[] nodeX = new float[20], nodeY = new float[20];
    final Set<Integer> customSet = new HashSet<>();   // levels with a saved custom layout

    // ---------- level runtime ----------
    int curLevel = 0;
    boolean testMode = false;      // playing from the builder: no unlock changes
    static class Plat {
        float x, y, w; int style; boolean chain; boolean ghost = false;
        int dyn = 0;               // 0 static, 1 moverH, 2 moverV, 3 conveyor
        float baseX, baseY, phase = 0f, prevDx = 0f, prevDy = 0f, convDir = 1f;
    }
    static class Prop { float x, y; int type; float ph; }
    static class Block { float x, y; float bump = 0f; boolean used = false; }
    static class Solid { float x, y; }
    static class Spring { float x, y; float anim = 0f; }   // y = surface it sits on; top = y-1
    static class Haz { int kind; float x, y; int w; float phase = 0f; } // kind 0 spikes 1 vent 2 saw 3 lava; saw x = track left
    static class CoinP { float x, y; boolean got = false; }
    static class IconSpot { AppEntry app; float x, y; }
    /** Enemy runtime. kind = EK_*. state: 0 active, 1 shell, 2 shell-slide, 3 bot-pause(spikes out),
     *  4 downed (bot/winged-beaten timer), 5 gone. subT: charger dash/rest timer. */
    static class Enemy {
        int kind; float x, surfY, dir = 1, speed, minX, maxX;
        int state = 0; float stateT = 0f, subT = 0f, legPh = 0f, phase = 0f;
        float hopY, hopVy = 0f; boolean hopAir = false;
        String bubble = null; float bubbleT = 0f;
        float feetY(float t) { return kind == EK_HOPPER ? hopY : kind == EK_WINGED ? surfY + (float) Math.sin(t * 2.1f + phase) * 1.1f : surfY; }
    }
    final List<Plat> plats = new ArrayList<>();
    final List<Block> blocks = new ArrayList<>();
    final List<Solid> solids = new ArrayList<>();
    final List<Spring> springs = new ArrayList<>();
    final List<Haz> hazards = new ArrayList<>();
    final List<CoinP> coinPs = new ArrayList<>();
    final List<IconSpot> spots = new ArrayList<>();
    final List<Enemy> enemies = new ArrayList<>();
    final List<Prop> props = new ArrayList<>();
    final List<LObj> structs = new ArrayList<>();   // stairs/slopes kept for drawing
    static class Particle { float x, y, vx, vy, life, max, size; int color; }
    final List<Particle> parts = new ArrayList<>();
    final List<Particle> amb = new ArrayList<>();
    final List<float[]> clouds = new ArrayList<>();
    final List<float[]> stars = new ArrayList<>();
    float ambClock = 0f;

    // hero (v0.3: velocity-based gamepad physics)
    float hx = 6, hy = 0, hvy = 0, hvx = 0, prevHy = 0;
    boolean hOnGround = true, hFace = true;
    Plat standPlat = null;
    float coyoteT = 0f, jumpBufT = 0f; boolean jumpHeld = false, jumpCutDone = true;
    float jumpAge = 9f;   // v0.4.1: seconds since the current jump fired (cut guard)
    int hearts = 3; float invT = 0f, spawnFxT = 0f;
    float startX = 5, startY = 0;
    float groundY;
    // ---------- v0.4 side-scroller state ----------
    float worldW = COLS;                       // level width in cells (270 seeded, COLS custom)
    final List<float[]> groundSegs = new ArrayList<>();  // solid ground runs [x0,x1] at groundY
    final List<float[]> lavaPits = new ArrayList<>();    // pits with a lava floor (visual)
    List<float[]> wideSegs = null, wideLava = null;      // filled by genWide for buildForPlay
    float camX = 0f;                           // camera left edge, in cells
    float lastSafeX = 5, lastSafeY = 0, safeClock = 0f;  // pit-fall respawn point
    float flagX, flagY;
    boolean levelDone = false; float doneT = 0f;
    final RectF btnMap = new RectF(), btnAppsLvl = new RectF();

    // ---------- SNES controller deck (multi-touch, play mode only) ----------
    // Hit areas = the drawn buttons. A (padJump) and the D-pad UP arm both jump;
    // B (padB) and the D-pad DOWN arm both fast-fall. SELECT = apps, START = map.
    final RectF padLeft = new RectF(), padRight = new RectF(), padDown = new RectF(), padJump = new RectF();
    final RectF padUp = new RectF(), padB = new RectF();
    int ptrLeft = -1, ptrRight = -1, ptrDown = -1, ptrJump = -1, ptrUp = -1, ptrB = -1;
    boolean padL = false, padR = false, padD = false, padJ = false, padU = false, padBDown = false;
    float dpadCx, dpadCy, dpadArm, dpadThick;      // D-pad cross geometry (px)
    float btnCx, btnCy, btnR, btnSpread;           // action-button diamond geometry (px)
    float btnAX, btnAY, btnBX, btnBY, btnXX, btnXY, btnYX, btnYY;
    void layoutPad() {
        float cy = viewH + deckH * 0.52f;
        // D-pad cross on the left of the deck (arm length clamped so the cross
        // never runs off the left edge on narrow screens)
        dpadCx = W * 0.185f; dpadCy = cy;
        dpadArm = Math.min(deckH * 0.335f, W * 0.17f);   // centre -> tip of one arm
        dpadThick = deckH * 0.21f;                 // arm thickness
        float t = dpadThick / 2f, a = dpadArm;
        padLeft.set(dpadCx - a, dpadCy - t, dpadCx - t, dpadCy + t);
        padRight.set(dpadCx + t, dpadCy - t, dpadCx + a, dpadCy + t);
        padUp.set(dpadCx - t, dpadCy - a, dpadCx + t, dpadCy - t);
        padDown.set(dpadCx - t, dpadCy + t, dpadCx + t, dpadCy + a);
        // action diamond on the right: X top, Y left, A right, B bottom (SNES layout).
        // Radius/spread are width-clamped so A always fits inside the screen.
        btnCx = W * 0.80f; btnCy = cy;
        btnR = Math.min(deckH * 0.15f, W * 0.062f); btnSpread = btnR * 1.55f;
        btnAX = btnCx + btnSpread; btnAY = btnCy;
        btnBX = btnCx; btnBY = btnCy + btnSpread;
        btnXX = btnCx; btnXY = btnCy - btnSpread;
        btnYX = btnCx - btnSpread; btnYY = btnCy;
        padJump.set(btnAX - btnR, btnAY - btnR, btnAX + btnR, btnAY + btnR);   // A = JUMP
        padB.set(btnBX - btnR, btnBY - btnR, btnBX + btnR, btnBY + btnR);      // B = FAST-FALL
        // v0.4.1: hit targets are deliberately MORE generous than the drawn
        // art. The centres/radius above are the single source of truth for
        // both draw and touch (verified: drawActionBtn uses btnAX/btnAY/btnR);
        // these insets only grow the touch targets — A/B +20% of radius,
        // D-pad arms +15% of arm thickness.
        padJump.inset(-btnR * 0.20f, -btnR * 0.20f);
        padB.inset(-btnR * 0.20f, -btnR * 0.20f);
        float dg = dpadThick * 0.15f;
        padLeft.inset(-dg, -dg); padRight.inset(-dg, -dg);
        padUp.inset(-dg, -dg); padDown.inset(-dg, -dg);
        // centre pills: SELECT = ALL APPS (left), START = MAP (right)
        float pw = C * 5.2f, ph = C * 1.25f, py = viewH + deckH * 0.40f;
        btnAppsLvl.set(W / 2f - pw - C * 0.55f, py, W / 2f - C * 0.55f, py + ph);
        btnMap.set(W / 2f + C * 0.55f, py, W / 2f + C * 0.55f + pw, py + ph);
    }
    void clearPad() {
        ptrLeft = ptrRight = ptrDown = ptrJump = ptrUp = ptrB = -1;
        padL = padR = padD = padJ = padU = padBDown = false; jumpHeld = false;
    }

    // ---------- editor state ----------
    int editLevel = 0;
    final List<LObj> edObjs = new ArrayList<>();
    final List<List<LObj>> undoStack = new ArrayList<>();
    int edSel = -1;                       // selected object index in edObjs
    boolean edDirty = false;
    int edCat = CAT_LAND;
    float trayScroll = 0f, trayAnim = 1f; boolean trayOpen = true;
    // drag state
    int dragMode = 0;                     // 0 none, 1 from tray, 2 moving placed object, 3 app from tray
    LibItem dragLib = null; AppEntry dragApp = null; int dragObjIdx = -1;
    float dragPx = 0, dragPy = 0, dragOffX = 0, dragOffY = 0; boolean dragMoved = false;
    LibItem armedLib = null; AppEntry armedApp = null;   // tap-to-place arming
    String modal = null;                  // "exit" | "reset" | null
    final RectF mBtn1 = new RectF(), mBtn2 = new RectF(), mBtn3 = new RectF();
    final RectF edBtnSave = new RectF(), edBtnTest = new RectF(), edBtnReset = new RectF(),
            edBtnExit = new RectF(), edBtnUndo = new RectF(), edBtnPrev = new RectF(), edBtnNext = new RectF();
    final RectF tbDel = new RectF(), tbFlip = new RectF(), tbVar = new RectF(), tbDup = new RectF(),
            tbWm = new RectF(), tbWp = new RectF();
    float appTrayScroll = 0f;

    // ---------- rendered art (v0.2) ----------
    Bitmap[] bgZone = new Bitmap[5];
    Bitmap bgMapBmp;
    Bitmap heroIdle, heroWalk1, heroWalk2, heroJump, turtleBmp, shellBmp;
    Bitmap castBolt, castNova, castGearbeard, castVex;
    final Paint bmpPaint = new Paint();
    final Rect bmpSrc = new Rect();
    final RectF bmpDst = new RectF();
    static final String[] CAST_NAMES = {"PAX", "BOLT", "CAPTAIN NOVA", "GEARBEARD", "VEX"};
    static final String[] CAST_LINES = {
        "PAX: CURIOUS, BRAVE, FIRST TO TAP A MYSTERY BLOCK.",
        "BOLT: BEEPS WHEN TREASURE IS NEAR. IT IS ALWAYS NEAR.",
        "CAPTAIN NOVA: NAPS BETWEEN GALAXIES. LANDS ON HER FEET IN ALL OF THEM.",
        "GEARBEARD: OLDEST TURTLE IN THE DEPTHS. UNDEFEATED AT SHELL CHESS.",
        "VEX: FAST, SMUG, ALWAYS AHEAD - UNTIL THE FLAG."
    };

    // ---------- apps overlay ----------
    boolean appsOpen = false;
    float appScroll = 0f, appScrollVel = 0f;

    // ---------- touch (legacy single-pointer bookkeeping for taps) ----------
    float downX, downY; long downT; boolean dragged;

    public GameView(Context c) {
        super(c);
        host = (MainActivity) c;
        prefs = c.getSharedPreferences("supernexus", Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 0);
        unlocked = prefs.getInt("unlocked", 1);
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setAntiAlias(false);
        p.setAntiAlias(false);
        bmpPaint.setFilterBitmap(true);
        bmpPaint.setAntiAlias(false);
        loadArt();
        loadApps();
        refreshCustomSet();
    }

    Bitmap decode(int id) {
        try { return BitmapFactory.decodeResource(host.getResources(), id); }
        catch (Exception e) { return null; }
    }
    void loadArt() {
        bgZone[0] = decode(R.drawable.bg_zone1);
        bgZone[1] = decode(R.drawable.bg_zone2);
        bgZone[2] = decode(R.drawable.bg_zone3);
        bgZone[3] = decode(R.drawable.bg_zone4);
        bgZone[4] = decode(R.drawable.bg_zone5);
        bgMapBmp = decode(R.drawable.bg_map);
        heroIdle = decode(R.drawable.hero_idle);
        heroWalk1 = decode(R.drawable.hero_walk1);
        heroWalk2 = decode(R.drawable.hero_walk2);
        heroJump = decode(R.drawable.hero_jump);
        turtleBmp = decode(R.drawable.turtle_walk);
        shellBmp = decode(R.drawable.turtle_shell);
        castBolt = decode(R.drawable.cast_bolt);
        castNova = decode(R.drawable.cast_nova);
        castGearbeard = decode(R.drawable.cast_gearbeard);
        castVex = decode(R.drawable.cast_vex);
    }

    /** Draw a bitmap anchored by its bottom-center at (cxCells, feetCells), height hCells, optional flip. */
    void drawBmp(Canvas cv, Bitmap b, float cxCells, float feetCells, float hCells, boolean flip) {
        if (b == null) return;
        float hPx = hCells * C;
        float wPx = hPx * b.getWidth() / (float) b.getHeight();
        float cxPx = cxCells * C, feetPx = feetCells * C;
        bmpSrc.set(0, 0, b.getWidth(), b.getHeight());
        if (flip) {
            // v0.4.1: NEVER flip via an inverted dst rect (left > right) — some
            // Canvas implementations draw nothing for an inverted/empty rect,
            // which made the hero vanish whenever he faced left. Flip with a
            // canvas transform instead (translate + scale(-1,1)).
            cv.save();
            cv.translate(cxPx, 0);
            cv.scale(-1f, 1f);
            bmpDst.set(-wPx / 2f, feetPx - hPx, wPx / 2f, feetPx);
            cv.drawBitmap(b, bmpSrc, bmpDst, bmpPaint);
            cv.restore();
        } else {
            bmpDst.set(cxPx - wPx / 2f, feetPx - hPx, cxPx + wPx / 2f, feetPx);
            cv.drawBitmap(b, bmpSrc, bmpDst, bmpPaint);
        }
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
        // v0.4 layout split: game viewport on top (~76%), control deck below.
        // The cell grid (rows / groundY) is computed from the VIEWPORT height so
        // play mode and the builder share identical geometry.
        deckH = H * 0.24f;
        viewH = H - deckH;
        rows = Math.max(40, (int) (viewH / C));
        rowsFull = Math.max(40, (int) (H / C));
        groundY = rows - 7;
        layoutMap();
        layoutPad();
        if (screen == S_LEVEL) buildLevel(curLevel);
        else if (screen == S_EDIT) buildRuntime(edObjs, editLevel);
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

    // ================= PERSISTENCE (custom levels) =================
    File customDir() {
        File d = new File(host.getFilesDir(), "custom_levels");
        if (!d.exists()) d.mkdirs();
        return d;
    }
    File customFile(int idx) { return new File(customDir(), "level_" + (idx + 1) + ".json"); }
    void refreshCustomSet() {
        customSet.clear();
        for (int i = 0; i < 20; i++) if (customFile(i).exists()) customSet.add(i);
    }
    boolean saveCustom(int idx, List<LObj> objs) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", 1);
            JSONArray arr = new JSONArray();
            for (LObj o : objs) {
                JSONObject j = new JSONObject();
                j.put("type", o.type); j.put("variant", o.variant);
                j.put("x", Math.round(o.x * 10) / 10.0); j.put("y", Math.round(o.y * 10) / 10.0);
                j.put("w", o.w); j.put("flip", o.flip); j.put("rng", Math.round(o.rng * 10) / 10.0);
                if (o.pkg != null) { j.put("pkg", o.pkg); j.put("cls", o.cls == null ? "" : o.cls); }
                arr.put(j);
            }
            root.put("objects", arr);
            FileOutputStream fos = new FileOutputStream(customFile(idx));
            fos.write(root.toString().getBytes("UTF-8"));
            fos.close();
            customSet.add(idx);
            return true;
        } catch (Exception e) { return false; }
    }
    /** Load a custom layout; null on any problem (caller falls back to seeded). Defensive by design. */
    List<LObj> loadCustom(int idx) { return parseCustom(idx, true); }

    /** Parse a custom layout file. clamp=true applies the play/editor safety
     *  clamps; clamp=false returns the raw stored values (migration checks). */
    List<LObj> parseCustom(int idx, boolean clamp) {
        try {
            File f = customFile(idx);
            if (!f.exists()) return null;
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return null;
            JSONObject root = new JSONObject(new String(buf, 0, n, "UTF-8"));
            if (root.optInt("v", 0) != 1) return null;
            JSONArray arr = root.getJSONArray("objects");
            List<LObj> out = new ArrayList<>();
            boolean hasFlag = false;
            for (int i = 0; i < arr.length() && i < 400; i++) {
                JSONObject j = arr.getJSONObject(i);
                LObj o = new LObj();
                o.type = j.getInt("type");
                if (o.type < 0 || o.type > O_COIN) continue;
                o.variant = j.optInt("variant", 0);
                o.x = (float) j.getDouble("x"); o.y = (float) j.getDouble("y");
                o.w = Math.max(1, Math.min(14, j.optInt("w", 8)));
                o.flip = j.optBoolean("flip", false);
                o.rng = (float) j.optDouble("rng", 0);
                if (j.has("pkg")) { o.pkg = j.getString("pkg"); o.cls = j.optString("cls", ""); }
                if (clamp) {
                    o.x = Math.max(-2, Math.min(COLS + 2, o.x));
                    o.y = Math.max(2, Math.min(rows + 2, o.y));
                }
                if (o.type == O_FLAG) hasFlag = true;
                out.add(o);
            }
            return hasFlag ? out : null;   // a layout without a flag is not playable
        } catch (Exception e) { return null; }
    }
    void deleteCustom(int idx) {
        try { customFile(idx).delete(); } catch (Exception ignored) {}
        customSet.remove(idx);
    }

    /** v0.4.1: is this layout object-for-object the SEEDED layout for idx?
     *  genSeeded's output depends on the groundY in effect when it runs (the
     *  platform-tier count and every ground-anchored y), so regenerate the
     *  seeded layout with groundY temporarily set to the layout's own
     *  START/FLAG anchor y. That reproduces the layout the builder originally
     *  loaded even for files saved under v0.3's full-screen geometry (taller
     *  rows -> larger groundY). App objects compare by pkg/cls, fed by the
     *  same installed-app list genSeeded uses. Tolerance 0.6 cells (the JSON
     *  store rounds to 0.1). */
    boolean isSeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        float anchor = Float.NaN;
        for (LObj o : objs) if (o.type == O_START) { anchor = o.y; break; }
        if (Float.isNaN(anchor)) for (LObj o : objs) if (o.type == O_FLAG) { anchor = o.y; break; }
        if (Float.isNaN(anchor)) return false;
        float savedGY = groundY;
        groundY = anchor;
        List<LObj> seeded = genSeeded(idx);
        groundY = savedGY;
        if (seeded.size() != objs.size()) return false;
        boolean[] used = new boolean[seeded.size()];
        for (LObj o : objs) {
            boolean found = false;
            for (int i = 0; i < seeded.size(); i++) {
                if (used[i]) continue;
                LObj s = seeded.get(i);
                if (s.type != o.type || s.variant != o.variant || s.w != o.w || s.flip != o.flip) continue;
                if (Math.abs(s.x - o.x) > 0.6f || Math.abs(s.y - o.y) > 0.6f || Math.abs(s.rng - o.rng) > 0.6f) continue;
                if ((s.pkg == null) != (o.pkg == null)) continue;
                if (s.pkg != null && !s.pkg.equals(o.pkg)) continue;
                if (s.cls != null && o.cls != null && !s.cls.equals(o.cls)) continue;
                used[i] = true; found = true; break;
            }
            if (!found) return false;
        }
        return true;
    }

    /** v0.4.1 migration: load the custom layout for play/editor, but a stored
     *  layout that is just the seeded layout (SAVE pressed in the builder with
     *  no real edits, or a v0.3-era copy of the default) is DELETED and
     *  reported as null, so the caller falls back to the current seeded level
     *  (the wide 5-screen one in play). A genuinely edited layout is returned
     *  untouched. Comparison runs on the RAW stored values, before clamps. */
    List<LObj> loadCustomOrSeeded(int idx) {
        List<LObj> custom = loadCustom(idx);
        if (custom == null) return null;
        List<LObj> raw = parseCustom(idx, false);
        if (raw != null && isSeededEquivalent(idx, raw)) {
            Log.i("SNB", "v0.4.1 migration: level " + (idx + 1)
                    + " custom file matches the seeded layout - deleting stale file, seeded level will be used");
            deleteCustom(idx);
            return null;
        }
        return custom;
    }

    // ================= LEVEL BUILD =================
    /** The v0.2 seeded generator, expressed as an object list (the builder's default). */
    List<LObj> genSeeded(int idx) {
        LevelDef d = LEVELS[idx];
        Random r = new Random(d.seed);
        List<LObj> out = new ArrayList<>();
        int zone = idx / 4;
        int[] stylePool = STYLE_POOLS[zone];
        float tierGap = 5.1f;
        float chainCx = 6 + r.nextFloat() * 10;
        List<LObj> chain = new ArrayList<>();
        List<LObj> allPlats = new ArrayList<>();
        for (float ty = groundY - tierGap; ty >= 9.5f; ty -= tierGap) {
            LObj cp = new LObj(O_PLAT, 0, ty);
            cp.w = 10 + r.nextInt(5);
            chainCx += (r.nextFloat() * 2f - 1f) * 9f;
            cp.x = Math.max(2, Math.min(COLS - 2 - cp.w, chainCx - cp.w / 2f));
            cp.variant = stylePool[r.nextInt(stylePool.length)];
            out.add(cp); chain.add(cp); allPlats.add(cp);
            chainCx = cp.x + cp.w / 2f;
            if (r.nextFloat() < 0.6f) {
                LObj ex = new LObj(O_PLAT, 0, ty);
                ex.w = 7 + r.nextInt(7);
                ex.x = 2 + r.nextFloat() * Math.max(4, COLS - 4 - ex.w);
                ex.variant = stylePool[r.nextInt(stylePool.length)];
                if (ex.x + ex.w < cp.x - 2 || ex.x > cp.x + cp.w + 2) { out.add(ex); allPlats.add(ex); }
            }
        }
        for (LObj pl : allPlats) {
            if (r.nextFloat() < 0.55f) {
                LObj pr = new LObj(O_DECOR, r.nextBoolean() ? pl.x + 0.9f : pl.x + pl.w - 1.9f, pl.y);
                pr.variant = r.nextInt(4); pr.w = 2;
                out.add(pr);
            }
        }
        for (int i = 0; i < 10; i++) {
            LObj pr = new LObj(O_DECOR, 2.5f + r.nextFloat() * (COLS - 12), groundY);
            pr.variant = r.nextInt(4); pr.w = 2;
            out.add(pr);
        }
        if (!apps.isEmpty()) {
            int start = (idx * 7) % apps.size();
            List<LObj> surfaces = new ArrayList<>();
            for (int i = 0; i < chain.size(); i += 2) surfaces.add(chain.get(i));
            for (LObj pl : allPlats) if (!chain.contains(pl)) surfaces.add(pl);
            int groundSpots = 4;
            int count = Math.min(apps.size(), Math.min(26, surfaces.size() + groundSpots));
            for (int i = 0; i < count; i++) {
                AppEntry a = apps.get((start + i) % apps.size());
                LObj s = new LObj(O_APP, 0, 0);
                s.pkg = a.pkg; s.cls = a.cls;
                if (i < surfaces.size()) { LObj pl = surfaces.get(i); s.x = pl.x + pl.w / 2f; s.y = pl.y; }
                else { int gi = i - surfaces.size(); s.x = 6 + gi * (COLS - 14) / (float) Math.max(1, groundSpots - 1) + r.nextInt(2); s.y = groundY; }
                out.add(s);
            }
        }
        for (int i = 0; i < 4; i++) {
            LObj b = new LObj(O_NEXUS, 0, 0);
            if (i >= 2 && !allPlats.isEmpty()) {
                LObj pl = allPlats.get(r.nextInt(allPlats.size()));
                b.x = pl.x + pl.w / 2f - 1.5f; b.y = pl.y - 5;
            } else { b.x = 8 + i * 16 + r.nextInt(4); b.y = groundY - 5; }
            out.add(b);
        }
        for (int i = 0; i < d.npc; i++) {
            LObj t = new LObj(O_ENEMY, 0, 0);
            t.variant = EK_WALKER;
            if (i % 2 == 0 || allPlats.isEmpty()) {
                t.y = groundY;
                float minX = 3 + r.nextInt(10);
                float maxX = minX + 14 + r.nextInt(16);
                if (maxX > COLS - 8) maxX = COLS - 8;
                t.x = (minX + maxX) / 2f - 2.2f;
                t.rng = (maxX - minX) / 2f;
            } else {
                LObj pl = allPlats.get(r.nextInt(allPlats.size()));
                t.y = pl.y; t.x = pl.x + 1; t.rng = 0;
            }
            out.add(t);
        }
        LObj st = new LObj(O_START, 5, groundY); out.add(st);
        LObj fl = new LObj(O_FLAG, COLS - 5.5f, groundY); out.add(fl);
        return out;
    }

    // ================= v0.4 WIDE (5-SCREEN) SEEDED GENERATOR =================
    /** Ground layout for a wide level: solid start run, ground runs of 22-42 cells
     *  split by pits of 4-11 cells, solid finish run with the flag. Uses its OWN
     *  Random (seed*31+7) in a fixed call order so the layout can be mirrored and
     *  verified off-device. Fills groundSegsOut / pitsOut / lavaOut / aidsOut. */
    void genLayout(int idx, List<float[]> segsOut, List<float[]> pitsOut, List<float[]> lavaOut, List<LObj> aidsOut) {
        float WW = COLS * 5f;
        Random lr = new Random(LEVELS[idx].seed * 31L + 7);
        segsOut.add(new float[]{0, 14});
        float x = 14;
        while (x < WW - 16) {
            int runLen = 22 + lr.nextInt(21);
            if (x + runLen >= WW - 16) { segsOut.add(new float[]{x, WW}); x = WW; break; }
            segsOut.add(new float[]{x, x + runLen});
            x += runLen;
            int pitW = 4 + lr.nextInt(8);
            if (x + pitW > WW - 16) pitW = (int) (WW - 16 - x);
            if (pitW < 3) {   // no room for a real pit: extend the last run to the finish
                float[] last = segsOut.get(segsOut.size() - 1);
                last[1] = WW; x = WW; break;
            }
            float ps = x, pe = x + pitW;
            pitsOut.add(new float[]{ps, pe});
            if (lr.nextBoolean()) lavaOut.add(new float[]{ps, pe});
            if (pitW > 7) {   // wide pit: guaranteed crossing aid (narrow pits are plain jumps)
                int aid = lr.nextInt(4);
                if (aid == 0) {           // floating platform chain over the pit
                    if (pitW <= 9) {
                        LObj pl = new LObj(O_PLAT, ps + 1, groundY - 4.2f); pl.w = pitW - 2; pl.variant = 6; aidsOut.add(pl);
                    } else {
                        LObj a = new LObj(O_PLAT, ps + 0.5f, groundY - 4.2f); a.w = 4; a.variant = 6; aidsOut.add(a);
                        LObj b = new LObj(O_PLAT, pe - 4.5f, groundY - 4.2f); b.w = 4; b.variant = 6; aidsOut.add(b);
                    }
                } else if (aid == 1) {    // moving-platform ferry
                    LObj mv = new LObj(O_MOVING, ps + pitW / 2f - 3, groundY - 3.2f); mv.w = 6; mv.variant = 0; aidsOut.add(mv);
                } else if (aid == 2) {    // spring pad on the near edge
                    aidsOut.add(new LObj(O_SPRING, ps - 3.4f, groundY));
                } else {                  // staircase up + bridge over
                    LObj st = new LObj(O_STAIRS, ps - 6, groundY); st.w = 6; aidsOut.add(st);
                    LObj br = new LObj(O_PLAT, ps - 2, groundY - 3.4f); br.w = pitW + 4; br.variant = 6; aidsOut.add(br);
                }
            }
            x = pe;
        }
        if (x < WW) segsOut.add(new float[]{x, WW});
    }

    /** The v0.4 seeded level: 270 cells wide, content spread along a guaranteed
     *  route over the ground runs and their crossing aids. Also fills wideSegs /
     *  wideLava for buildForPlay. */
    List<LObj> genWide(int idx) {
        LevelDef d = LEVELS[idx];
        Random r = new Random(d.seed);
        List<LObj> out = new ArrayList<>();
        int zone = idx / 4;
        int[] stylePool = STYLE_POOLS[zone];
        float WW = COLS * 5f;
        List<float[]> segs = new ArrayList<>(), pits = new ArrayList<>(), lava = new ArrayList<>();
        List<LObj> aids = new ArrayList<>();
        genLayout(idx, segs, pits, lava, aids);
        wideSegs = segs; wideLava = lava;
        out.addAll(aids);
        // route platforms: one or two tiers above most ground runs
        List<LObj> routePlats = new ArrayList<>();
        for (float[] sg : segs) {
            float runLen = sg[1] - sg[0];
            if (runLen >= 15 && r.nextFloat() < 0.85f) {
                LObj pl = new LObj(O_PLAT, 0, groundY - 5.1f);
                pl.w = 8 + r.nextInt(6);
                pl.x = sg[0] + 2 + r.nextFloat() * Math.max(1, runLen - pl.w - 4);
                pl.variant = stylePool[r.nextInt(stylePool.length)];
                out.add(pl); routePlats.add(pl);
                if (r.nextFloat() < 0.5f) {
                    LObj p2 = new LObj(O_PLAT, 0, groundY - 10.2f);
                    p2.w = 7 + r.nextInt(5);
                    p2.x = Math.max(sg[0] + 1, Math.min(sg[1] - p2.w - 1, pl.x + (r.nextFloat() * 8 - 4)));
                    p2.variant = stylePool[r.nextInt(stylePool.length)];
                    out.add(p2); routePlats.add(p2);
                }
            }
            if (r.nextFloat() < 0.45f) {   // decor on the run
                int n = 1 + r.nextInt(2);
                for (int i = 0; i < n; i++) {
                    LObj pr = new LObj(O_DECOR, sg[0] + 2 + r.nextFloat() * Math.max(2, runLen - 5), groundY);
                    pr.variant = r.nextInt(4); pr.w = 2; out.add(pr);
                }
            }
            if (runLen >= 26 && r.nextFloat() < 0.4f) {   // spikes to hop over (clear of both edges)
                LObj hz = new LObj(O_SPIKES, sg[0] + 6 + r.nextInt((int) runLen - 14), groundY);
                hz.w = 2; out.add(hz);
            }
            if (zone >= 1 && runLen >= 24 && r.nextFloat() < 0.28f) {   // fire vent on later zones
                LObj hz = new LObj(O_VENT, sg[0] + 5 + r.nextInt((int) runLen - 12), groundY);
                hz.w = 2; out.add(hz);
            }
        }
        for (LObj pl : routePlats) {
            if (r.nextFloat() < 0.4f) {
                LObj pr = new LObj(O_DECOR, r.nextBoolean() ? pl.x + 0.9f : pl.x + pl.w - 1.9f, pl.y);
                pr.variant = r.nextInt(4); pr.w = 2; out.add(pr);
            }
            if (r.nextFloat() < 0.55f) {   // coin line on the platform
                for (int ci = 0; ci < 3; ci++) out.add(new LObj(O_COIN, pl.x + pl.w / 2f - 2 + ci * 2, pl.y - 1.4f));
            }
        }
        for (float[] pt : pits) {   // coin arc over every pit
            for (int ci = 0; ci < 3; ci++) out.add(new LObj(O_COIN, (pt[0] + pt[1]) / 2f - 2 + ci * 2, groundY - 3.6f));
        }
        // app icons along the route (cap 26, as before)
        if (!apps.isEmpty()) {
            int start = (idx * 7) % apps.size();
            List<LObj> surfaces = new ArrayList<>();
            for (LObj pl : routePlats) {   // store CENTRE x in the surface marker
                LObj m = new LObj(O_PLAT, pl.x + pl.w / 2f, pl.y); surfaces.add(m);
            }
            for (float[] sg : segs) if (sg[1] - sg[0] >= 15) {
                LObj g = new LObj(O_PLAT, (sg[0] + sg[1]) / 2f, groundY); surfaces.add(g);
            }
            surfaces.sort((a, b) -> Float.compare(a.x, b.x));
            int count = Math.min(apps.size(), Math.min(26, surfaces.size()));
            for (int i = 0; i < count; i++) {
                AppEntry a = apps.get((start + i) % apps.size());
                LObj s = new LObj(O_APP, surfaces.get(i).x, surfaces.get(i).y);
                s.pkg = a.pkg; s.cls = a.cls;
                out.add(s);
            }
        }
        // Nexus blocks spread along the length
        for (int i = 0; i < 10; i++) {
            LObj b = new LObj(O_NEXUS, 0, 0);
            if (i % 2 == 1 && !routePlats.isEmpty()) {
                LObj pl = routePlats.get(r.nextInt(routePlats.size()));
                b.x = pl.x + pl.w / 2f - 1.5f; b.y = pl.y - 5;
            } else {
                float[] sg = segs.get(1 + r.nextInt(Math.max(1, segs.size() - 2)));
                b.x = sg[0] + 4 + r.nextFloat() * Math.max(2, sg[1] - sg[0] - 9); b.y = groundY - 5;
            }
            out.add(b);
        }
        // enemies: patrols clamped to their ground run / platform, winged over pits
        for (float[] sg : segs) {
            float runLen = sg[1] - sg[0];
            if (runLen < 15) continue;
            int n = runLen >= 30 ? 2 : 1;
            for (int i = 0; i < n; i++) {
                LObj t = new LObj(O_ENEMY, 0, groundY);
                float frac = n == 1 ? 0.3f + r.nextFloat() * 0.4f : 0.22f + i * 0.45f + r.nextFloat() * 0.12f;
                t.x = sg[0] + runLen * frac;
                t.rng = Math.min((runLen - 8) / 2f, 13);
                int roll = r.nextInt(10);
                t.variant = EK_WALKER;
                if (zone >= 2 && roll == 8) t.variant = EK_SPEEDER;
                else if (zone >= 2 && roll == 9) t.variant = EK_CHARGER;
                if (zone >= 3 && roll == 7) t.variant = EK_SPIKY;
                if (zone >= 3 && roll == 6) t.variant = EK_BOT;
                out.add(t);
            }
        }
        for (LObj pl : routePlats) {
            if (r.nextFloat() < 0.3f) {
                LObj t = new LObj(O_ENEMY, pl.x + 1, pl.y);
                t.variant = r.nextFloat() < 0.3f ? EK_HOPPER : EK_WALKER;
                out.add(t);
            }
        }
        for (float[] pt : pits) {
            if (pt[1] - pt[0] >= 6 && r.nextFloat() < 0.45f) {
                LObj t = new LObj(O_ENEMY, (pt[0] + pt[1]) / 2f - 2.2f, groundY - 6.5f);
                t.variant = EK_WINGED;
                t.rng = (pt[1] - pt[0]) / 2f + 3;
                out.add(t);
            }
        }
        LObj st = new LObj(O_START, 5, groundY); out.add(st);
        LObj fl = new LObj(O_FLAG, WW - 5.5f, groundY); out.add(fl);
        return out;
    }

    /** Route sanity check for wide levels (logcat only): start/finish runs solid,
     *  every wide pit carries a crossing aid within jump reach, flag on ground. */
    void verifyRoute(List<float[]> segs, List<LObj> objs) {
        try {
            float WW = COLS * 5f;
            if (segs.isEmpty() || segs.get(0)[0] > 0.1f || segs.get(0)[1] < 14) Log.w("SNB", "v0.4 route: start run not solid");
            float[] last = segs.get(segs.size() - 1);
            if (Math.abs(last[1] - WW) > 0.1f || last[1] - last[0] < 16) Log.w("SNB", "v0.4 route: finish run bad");
            for (int i = 1; i < segs.size(); i++) {
                float ps = segs.get(i - 1)[1], pe = segs.get(i)[0];
                float pw = pe - ps;
                if (pw <= 0.5f) continue;
                if (pw > 11.5f) { Log.w("SNB", "v0.4 route: pit too wide " + pw); continue; }
                if (pw <= 7.5f) continue;   // plain jump
                boolean aid = false;
                for (LObj o : objs) {
                    if ((o.type == O_PLAT || o.type == O_MOVING) && o.x + o.w > ps - 1 && o.x < pe + 1 && o.y > groundY - 6.5f && o.y < groundY) aid = true;
                    if (o.type == O_SPRING && Math.abs(o.x - (ps - 3.4f)) < 2.5f) aid = true;
                    if (o.type == O_STAIRS && o.x + o.w > ps - 1 && o.x < ps + 1) aid = true;
                }
                if (!aid) Log.w("SNB", "v0.4 route: wide pit at " + ps + " w=" + pw + " has NO aid");
            }
        } catch (Exception ignored) {}
    }

    /** Single-screen build (custom / editor): world is COLS wide, ground is one run. */
    void buildRuntime(List<LObj> objs, int idx) {
        buildRuntime(objs, idx, null, COLS, null);
    }

    /** Build all runtime lists from an object list. Used by play, test and the editor mirror. */
    void buildRuntime(List<LObj> objs, int idx, List<float[]> segs, float ww, List<float[]> lava) {
        curLevel = idx;
        LevelDef d = LEVELS[idx];
        Random r = new Random(d.seed);
        plats.clear(); blocks.clear(); solids.clear(); springs.clear(); hazards.clear();
        coinPs.clear(); spots.clear(); enemies.clear(); props.clear(); structs.clear();
        parts.clear(); clouds.clear(); stars.clear(); amb.clear();
        worldW = ww;
        groundSegs.clear();
        if (segs != null) groundSegs.addAll(segs); else groundSegs.add(new float[]{0, ww});
        lavaPits.clear();
        if (lava != null) lavaPits.addAll(lava);
        camX = 0f;
        flagX = worldW - 5.5f; flagY = groundY; startX = 5; startY = groundY;
        for (LObj o : objs) {
            switch (o.type) {
                case O_PLAT: case O_MOVING: case O_CONVEYOR: {
                    Plat pl = new Plat();
                    pl.x = o.x; pl.y = o.y; pl.w = o.w; pl.style = o.type == O_PLAT ? o.variant : 2;
                    if (o.type == O_MOVING) { pl.dyn = o.variant == 1 ? 2 : 1; pl.baseX = o.x; pl.baseY = o.y; pl.phase = (o.x + o.y) * 0.37f; }
                    if (o.type == O_CONVEYOR) { pl.dyn = 3; pl.convDir = o.variant == 1 ? -1f : 1f; }
                    plats.add(pl);
                    break;
                }
                case O_STAIRS: case O_SLOPE: {
                    structs.add(o);
                    int steps = o.type == O_STAIRS ? 3 : 6;
                    for (int i = 0; i < steps; i++) {
                        Plat g = new Plat(); g.ghost = true;
                        float sw = o.w / (float) steps;
                        g.w = sw + 0.1f;
                        g.x = o.flip ? o.x + o.w - sw * (i + 1) : o.x + sw * i;
                        float frac = o.type == O_STAIRS ? (i + 1) / (float) steps : (i + 0.5f) / steps;
                        g.y = o.y - 3f * frac;
                        plats.add(g);
                    }
                    break;
                }
                case O_NEXUS: { Block b = new Block(); b.x = o.x; b.y = o.y; blocks.add(b); break; }
                case O_SOLID: { Solid s = new Solid(); s.x = o.x; s.y = o.y; solids.add(s); break; }
                case O_SPRING: { Spring s = new Spring(); s.x = o.x; s.y = o.y; springs.add(s); break; }
                case O_SPIKES: case O_VENT: case O_LAVA: {
                    Haz hz = new Haz(); hz.kind = o.type == O_SPIKES ? 0 : o.type == O_VENT ? 1 : 3;
                    hz.x = o.x; hz.y = o.y; hz.w = o.w; hz.phase = (o.x * 0.7f) % 2.6f;
                    hazards.add(hz); break;
                }
                case O_SAW: {
                    Haz hz = new Haz(); hz.kind = 2; hz.x = o.x; hz.y = o.y;
                    hz.w = o.variant == 1 ? 12 : 6; hz.phase = o.flip ? 1f : 0f;
                    hazards.add(hz); break;
                }
                case O_ENEMY: enemies.add(makeEnemy(o, idx)); break;
                case O_DECOR: { Prop pr = new Prop(); pr.x = o.x; pr.y = o.y; pr.type = o.variant; pr.ph = o.x * 1.37f; props.add(pr); break; }
                case O_APP: {
                    AppEntry a = o.pkg == null ? null : appByPkg(o.pkg);
                    if (a != null) { IconSpot s = new IconSpot(); s.app = a; s.x = o.x; s.y = o.y; spots.add(s); }
                    break;
                }
                case O_FLAG: flagX = o.x; flagY = o.y; break;
                case O_START: startX = o.x; startY = o.y; break;
                case O_COIN: { CoinP cp = new CoinP(); cp.x = o.x; cp.y = o.y; coinPs.add(cp); break; }
            }
        }
        for (int i = 0; i < 14; i++) clouds.add(new float[]{ r.nextFloat() * worldW, 6 + r.nextFloat() * 8, 6 + r.nextFloat() * 6, 0.25f + r.nextFloat() * 0.4f });
        for (int i = 0; i < 140; i++) stars.add(new float[]{ r.nextFloat() * worldW, r.nextFloat() * rows * 0.6f, r.nextFloat() });
        hx = startX; hy = startY; prevHy = hy; hvy = 0; hvx = 0; hTargetClear();
        lastSafeX = startX; lastSafeY = startY; safeClock = 0f;
        hOnGround = true; hFace = true; standPlat = null;
        coyoteT = 0; jumpBufT = 0; invT = 0; spawnFxT = 0.9f;
        levelDone = false; doneT = 0f;
        clearPad();
    }

    void hTargetClear() { /* tap-to-walk removed in v0.3 */ }

    Enemy makeEnemy(LObj o, int idx) {
        LevelDef d = LEVELS[idx];
        Enemy e = new Enemy();
        e.kind = Math.max(0, Math.min(6, o.variant));
        e.x = o.x; e.surfY = o.y; e.phase = o.x * 0.91f;
        e.dir = o.flip ? -1 : 1;
        float base = 2.2f + ((int) (o.x * 13) % 10) / 10f * 1.2f;
        switch (e.kind) {
            case EK_SPEEDER: e.speed = base * 2.1f * d.speed; break;
            case EK_HOPPER: e.speed = base * 1.15f * d.speed; e.hopY = o.y; break;
            case EK_WINGED: e.speed = base * 1.2f * d.speed; break;
            case EK_CHARGER: e.speed = base * d.speed; break;
            case EK_BOT: e.speed = 2.4f * d.speed; e.stateT = 2.2f; break;
            default: e.speed = base * d.speed;
        }
        if (o.rng > 0.5f) { e.minX = o.x - o.rng; e.maxX = o.x + o.rng; }
        else if (e.kind == EK_WINGED) { e.minX = Math.max(0, o.x - 8); e.maxX = Math.min(worldW - 4.4f, o.x + 8); }
        else if (o.y >= groundY - 0.1f) { e.minX = 1; e.maxX = worldW - 5.4f; }
        else {
            e.minX = Math.max(0, o.x - 3); e.maxX = o.x + 3;
            for (Plat pl : plats) {
                if (pl.ghost || pl.dyn != 0) continue;
                if (Math.abs(pl.y - o.y) < 0.6f && o.x >= pl.x - 1 && o.x <= pl.x + pl.w) { e.minX = pl.x; e.maxX = pl.x + pl.w - 4.4f; break; }
            }
            if (e.maxX < e.minX) e.maxX = e.minX + 2;
        }
        e.x = Math.max(e.minX, Math.min(e.maxX, e.x));
        return e;
    }

    /** Play a level from the map: custom layout if one is saved (single-screen),
     *  else the v0.4 wide seeded level (5 screens, pits + aids). */
    void buildLevel(int idx) {
        testMode = false;
        hearts = 3;
        buildForPlay(idx);
    }
    void buildForPlay(int idx) {
        List<LObj> custom = loadCustomOrSeeded(idx);
        if (custom != null) { buildRuntime(custom, idx); return; }
        List<LObj> wide = genWide(idx);
        verifyRoute(wideSegs, wide);
        buildRuntime(wide, idx, wideSegs, COLS * 5f, wideLava);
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
        } else if (screen == S_LEVEL) {
            updateLevel(dt);
            drawLevel(cv);
        } else if (screen == S_EDIT) {
            updateAmbient(dt, startX, startY);
            drawEditor(cv);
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

    static float ping01(float t) { float f = t - (float) Math.floor(t); return f < 0.5f ? f * 2f : 2f - f * 2f; }

    /** Scene life shared by play and the editor: clouds, ambient particles, movers,
     *  springs, enemy animation. (refHx, refHy) is what chargers react to. */
    void updateAmbient(float dt, float refHx, float refHy) {
        for (float[] cl : clouds) { cl[0] += cl[3] * dt; if (cl[0] > worldW + 8) cl[0] = -10; }
        ambClock -= dt;
        if (ambClock <= 0 && amb.size() < 42) {
            ambClock = 0.22f;
            Particle pt = new Particle();
            int z = curLevel / 4;
            pt.x = (screen == S_LEVEL ? camX : 0) + (float) Math.random() * COLS;
            pt.size = 0.3f + (float) Math.random() * 0.4f;
            if (z == 3) { pt.y = groundY + 2; pt.vy = -4f - (float) Math.random() * 5f; pt.vx = (float) (Math.random() - 0.5) * 1.5f; pt.life = pt.max = 2.2f + (float) Math.random() * 1.6f; pt.color = 0xFFFF8C3A; }
            else if (z == 1) { pt.y = rows - 2; pt.vy = -1.2f - (float) Math.random(); pt.vx = (float) (Math.random() - 0.5); pt.life = pt.max = 4f + (float) Math.random() * 3f; pt.color = 0xFF6FF5E0; }
            else if (z == 4) { pt.y = 6; pt.vy = 0.8f + (float) Math.random(); pt.vx = (float) (Math.random() - 0.5); pt.life = pt.max = 4f + (float) Math.random() * 3f; pt.color = 0xFFDCE9FF; }
            else { pt.y = 6 + (float) Math.random() * Math.max(4, groundY - 12); pt.vy = 0.3f; pt.vx = 0.8f + (float) Math.random(); pt.life = pt.max = 5f + (float) Math.random() * 3f; pt.color = z == 0 ? 0xFFFFF2A8 : 0xFFFFC7E8; }
            amb.add(pt);
        }
        for (int i = amb.size() - 1; i >= 0; i--) {
            Particle pt = amb.get(i);
            pt.life -= dt;
            pt.x += (pt.vx + (float) Math.sin(time * 1.7f + pt.y) * 0.4f) * dt;
            pt.y += pt.vy * dt;
            if (pt.life <= 0 || pt.y < 4 || pt.y > rows + 1) amb.remove(i);
        }
        // moving platforms (position is a pure function of time; delta carries the hero)
        for (Plat pl : plats) {
            if (pl.dyn == 1 || pl.dyn == 2) {
                float off = (ping01(time * 0.14f + pl.phase) - 0.5f) * 12f;
                float nx = pl.dyn == 1 ? pl.baseX + off : pl.baseX;
                float ny = pl.dyn == 2 ? pl.baseY + off : pl.baseY;
                pl.prevDx = nx - pl.x; pl.prevDy = ny - pl.y;
                pl.x = nx; pl.y = ny;
            } else { pl.prevDx = 0; pl.prevDy = 0; }
        }
        for (Spring s : springs) if (s.anim > 0) s.anim = Math.max(0, s.anim - dt * 3f);
        for (Block b : blocks) if (b.bump > 0) b.bump = Math.max(0, b.bump - dt * 3.2f);
        for (Enemy e : enemies) updateEnemy(e, dt, refHx, refHy, false);
        for (int i = parts.size() - 1; i >= 0; i--) {
            Particle pt = parts.get(i);
            pt.life -= dt;
            pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.vy += 26f * dt;
            if (pt.life <= 0) parts.remove(i);
        }
    }

    /** Enemy movement/abilities. heroPresent=false in the editor (no stomping/hurting). */
    void updateEnemy(Enemy e, float dt, float refHx, float refHy, boolean heroPresent) {
        if (e.bubbleT > 0) e.bubbleT -= dt;
        if (e.state == 5) return;
        if (e.state == 1) {           // shell: count down, then pop back out
            e.stateT -= dt;
            if (e.stateT <= 0) { e.state = 0; e.bubble = "!"; e.bubbleT = 0.7f; }
            return;
        }
        if (e.state == 2) {           // shell slide
            e.x += e.dir * 26f * dt;
            if ((int) (time * 10) % 2 == 0) spawnDust(e.x + 2, e.surfY);
            if (e.x < 1 || e.x > worldW - 5) { e.dir *= -1; e.x = Math.max(1, Math.min(worldW - 5, e.x)); }
            e.stateT -= dt;
            if (e.stateT <= 0) { e.state = 1; e.stateT = 0.8f; }
            return;
        }
        if (e.state == 4) {           // downed (bot rebooting / winged beaten)
            e.stateT -= dt;
            if (e.stateT <= 0) e.state = 0;
            return;
        }
        if (e.kind == EK_BOT) {
            if (e.state == 3) {       // paused, spikes out
                e.stateT -= dt;
                if (e.stateT <= 0) { e.state = 0; e.stateT = 2.2f; }
                return;
            }
            e.stateT -= dt;           // walking; timer runs down to the next pause
            if (e.stateT <= 0) { e.state = 3; e.stateT = 1.3f; return; }
        }
        // active movement per kind
        float sp = e.speed;
        if (e.kind == EK_CHARGER) {
            e.subT -= dt;
            float dxH = refHx - (e.x + 2.2f);
            boolean near = Math.abs(dxH) < 11 && Math.abs(refHy - e.surfY) < 3.2f;
            if (e.state == 0 && near && e.subT <= -1.1f) { e.state = 6; e.subT = 0.75f; e.dir = dxH >= 0 ? 1 : -1; e.bubble = "!"; e.bubbleT = 0.5f; }
            if (e.state == 6) {       // dashing (state 6 = charger dash)
                sp = e.speed * 3.6f;
                if (e.subT <= 0) { e.state = 0; e.subT = 0f; }
            } else {
                sp = near ? e.speed * 0.55f : 0f;   // idles until the hero comes close
            }
        }
        if (e.kind == EK_HOPPER) {
            if (!e.hopAir) { e.hopVy = -16.5f; e.hopAir = true; }
            e.hopVy += 62f * dt;
            e.hopY += e.hopVy * dt;
            e.x += e.dir * sp * dt;
            e.legPh += dt * 6f;
            if (e.hopY >= e.surfY) { e.hopY = e.surfY; e.hopAir = false; e.hopVy = 0; }
        } else {
            e.x += e.dir * sp * dt;
            e.legPh += dt * sp * 2.4f;
        }
        if (e.x <= e.minX) { e.x = e.minX; e.dir = 1; }
        if (e.x >= e.maxX) { e.x = e.maxX; e.dir = -1; }
    }

    void updateLevel(float dt) {
        updateAmbient(dt, hx, hy);
        if (invT > 0) invT -= dt;
        if (spawnFxT > 0) spawnFxT -= dt;
        // ----- gamepad-driven run -----
        float want = 0f;
        if (padL) want -= 1f;
        if (padR) want += 1f;
        float MAXV = 16f;
        if (want != 0) {
            hvx += want * 115f * dt;
            hvx = Math.max(-MAXV, Math.min(MAXV, hvx));
            hFace = want > 0;
            hLegPhRun(dt);
        } else {
            float fr = 115f * dt;   // v0.4.1 polish: 130 -> 115, direction changes feel less sticky
            if (Math.abs(hvx) <= fr) hvx = 0; else hvx -= Math.signum(hvx) * fr;
        }
        // ride a moving platform we were standing on
        if (standPlat != null && hOnGround) {
            hx += standPlat.prevDx;
            hy += standPlat.prevDy;
            if (standPlat.dyn == 3) hx += standPlat.convDir * 5.5f * dt;   // conveyor push
        }
        hx += hvx * dt;
        if (hx < 1.5f) { hx = 1.5f; hvx = Math.max(0, hvx); }
        if (hx > worldW - 2.5f) { hx = worldW - 2.5f; hvx = Math.min(0, hvx); }
        if (hOnGround && Math.abs(hvx) > 3 && (int) (time * 9) % 3 == 0) spawnDust(hx - Math.signum(hvx) * 1.2f, hy);
        // ----- jumping: buffering + coyote -----
        jumpAge += dt;
        if (jumpBufT > 0) jumpBufT -= dt;
        if (hOnGround) coyoteT = 0.12f; else if (coyoteT > 0) coyoteT -= dt;   // v0.4.1: coyote 0.10 -> 0.12
        if (jumpBufT > 0 && (hOnGround || coyoteT > 0)) {
            jumpBufT = 0; coyoteT = 0;
            hvy = -27f; hOnGround = false; jumpCutDone = false; jumpAge = 0f;
            for (int i = 0; i < 4; i++) spawnDust(hx + (i - 1.5f) * 0.5f, hy);
        }
        // Variable height — BUT v0.4.1: never cut in the first 0.09s of the
        // jump. A quick tap can deliver ACTION_DOWN+UP between two frames, so
        // jumpHeld is already false on the jump's first frame; cutting then
        // clamped the rise -27 -> -10 in the same frame (~0.8-cell hop) and
        // jumping felt broken. The guard guarantees a real minimum hop.
        if (!jumpHeld && !jumpCutDone && jumpAge > 0.09f && hvy < -10f) { hvy = -10f; jumpCutDone = true; }
        if ((padD || padBDown) && !hOnGround) hvy = Math.max(hvy, 34f);                   // fast-fall / dive (D-pad down or B)
        // ----- gravity + floor (ground only exists over a ground segment in v0.4) -----
        prevHy = hy;
        hvy += (hvy < 0 ? 54f : 74f) * dt;   // v0.4.1 split gravity: gentler rise (54), snappier fall (74)
        if (hvy > 48f) hvy = 48f;            // max fall 46 -> 48
        hy += hvy * dt;
        float floor = overGround(hx) ? groundY : 1e9f; Plat floorPlat = null; Spring floorSpring = null;
        for (Plat pl : plats) {
            if (hx > pl.x - 1 && hx < pl.x + pl.w + 1 && pl.y >= prevHy - 0.6f && pl.y < floor) { floor = pl.y; floorPlat = pl; }
        }
        for (Spring s : springs) {
            float top = s.y - 1f;
            if (hx > s.x - 0.8f && hx < s.x + 3.8f && top >= prevHy - 0.6f && top < floor) { floor = top; floorPlat = null; floorSpring = s; }
        }
        for (Solid s : solids) {
            if (hx > s.x - 1 && hx < s.x + 4 && s.y >= prevHy - 0.6f && s.y < floor) { floor = s.y; floorPlat = null; }
        }
        if (hy >= floor) {
            if (floorSpring != null && hvy > 4) {
                // SPRING: bounce high, no landing
                hvy = -42f; hy = floor; hOnGround = false; floorSpring.anim = 1f;
                for (int i = 0; i < 6; i++) spawnSpark(hx + (i - 2.5f) * 0.6f, floor - 1, 0xFF7CFC98);
            } else {
                if (!hOnGround && hvy > 18) for (int i = 0; i < 5; i++) spawnDust(hx + (i - 2) * 0.5f, floor);
                hy = floor; hvy = 0; hOnGround = true; standPlat = floorPlat;
            }
        } else if (hy < floor - 0.05f) { hOnGround = false; standPlat = null; }
        // ----- head bumps -----
        if (hvy < 0) {
            float headY = hy - 4.6f;
            for (Block b : blocks) {
                if (hx > b.x - 1.4f && hx < b.x + 4.4f && headY <= b.y + 3.2f && headY > b.y - 1.5f) { bumpBlock(b); hvy = 4f; headY = hy - 4.6f; }
            }
            for (Solid s : solids) {
                if (hx > s.x - 1.2f && hx < s.x + 4.2f && headY <= s.y + 3.2f && headY > s.y - 1.2f) { hvy = 3f; }
            }
        }
        // solids side push-out (can't walk through a solid block)
        for (Solid s : solids) {
            if (hy > s.y + 0.4f && hy - 4.4f < s.y + 3f && hx > s.x - 1.3f && hx < s.x + 4.3f) {
                float pushL = hx - (s.x - 1.3f), pushR = (s.x + 4.3f) - hx;
                if (pushL < pushR) { hx = s.x - 1.3f; hvx = Math.min(0, hvx); }
                else { hx = s.x + 4.3f; hvx = Math.max(0, hvx); }
            }
        }
        hx = Math.max(1.5f, Math.min(worldW - 2.5f, hx));
        // ----- v0.4: track the last safe ground spot; falling into a pit costs a heart -----
        if (hOnGround && standPlat == null && overGround(hx)) {
            safeClock += dt;
            if (safeClock >= 0.5f) { lastSafeX = hx; lastSafeY = groundY; safeClock = 0f; }
        } else safeClock = 0f;
        if (hy > rows + 2) { pitFall(); return; }
        // ----- camera follows the hero (snaps instantly after a respawn) -----
        float camTarget = Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        camX += (camTarget - camX) * Math.min(1f, dt * 7f);
        if (worldW <= COLS) camX = 0f;
        // ----- blocks anim, coins, hazards, enemies -----
        for (CoinP cp : coinPs) {
            if (!cp.got && Math.abs(hx - cp.x) < 1.7f && hy > cp.y - 3.4f && hy < cp.y + 1.6f) {
                cp.got = true; addCoins(1); spawnCoinPop(cp.x, cp.y - 1.4f);
            }
        }
        checkHazards();
        checkEnemyContacts();
        // ----- goal flag -----
        if (!levelDone && Math.abs(hx - (flagX + 1f)) < 1.9f && Math.abs(hy - flagY) < 1.4f) {
            levelDone = true; doneT = 0f;
            addCoins(10);
            if (!testMode) {
                int nl = curLevel + 2;
                if (nl > unlocked && nl <= 20) { unlocked = nl; prefs.edit().putInt("unlocked", unlocked).apply(); }
            }
            for (int i = 0; i < 26; i++) spawnSpark(flagX, flagY - 6 - (i % 5), 0xFFFFD23F);
            showToast(testMode ? "TEST CLEAR! +10 COINS" : "LEVEL CLEAR! +10 COINS");
        }
        if (levelDone) {
            doneT += dt;
            if (doneT > 1.8f) {
                levelDone = false;
                if (testMode) { testMode = false; enterEditor(editLevel); }
                else screen = S_MAP;
            }
        }
        if (appsOpen) { appScroll += appScrollVel; appScrollVel *= 0.90f; if (appScroll < 0) appScroll = 0; }
    }

    float hLegPh = 0f;
    void hLegPhRun(float dt) { hLegPh += dt * (4f + Math.abs(hvx) * 0.75f); }

    void pressJump() {
        jumpBufT = 0.15f;   // v0.4.1 polish: buffer 0.12 -> 0.15
        jumpHeld = true;
    }
    void releaseJump() { jumpHeld = false; }

    /** True when cell-x is over a solid ground segment (not a pit). */
    boolean overGround(float x) {
        for (float[] sg : groundSegs) if (x >= sg[0] - 0.4f && x <= sg[1] + 0.4f) return true;
        return false;
    }

    /** Fell into a pit: lose a heart, respawn at the last safe ground spot with
     *  brief invincibility and a camera snap. 0 hearts = full level restart. */
    void pitFall() {
        hearts--;
        for (int i = 0; i < 8; i++) spawnSpark(lastSafeX, lastSafeY - 2.4f, 0xFFE63946);
        if (hearts <= 0) {
            showToast("DOWN THE PIT! TRY AGAIN");
            hearts = 3;
            if (testMode) buildRuntime(edObjs, curLevel);
            else buildForPlay(curLevel);
            return;
        }
        showToast("OUCH! " + hearts + (hearts == 1 ? " HEART" : " HEARTS") + " LEFT");
        hx = lastSafeX; hy = lastSafeY; prevHy = hy;
        hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
        invT = 1.5f; spawnFxT = 0.9f;
        camX = Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        clearPad();
    }

    void heroHurt(float fromX) {
        if (invT > 0 || levelDone) return;
        hearts--;
        invT = 1.2f;
        hvx = hx < fromX ? -11f : 11f;
        hvy = -13f; hOnGround = false;
        for (int i = 0; i < 8; i++) spawnSpark(hx, hy - 2.4f, 0xFFE63946);
        if (hearts <= 0) {
            showToast("OUCH! TRY AGAIN");
            hearts = 3;
            if (testMode) buildRuntime(edObjs, curLevel);
            else buildForPlay(curLevel);
        } else {
            showToast("OUCH! " + hearts + (hearts == 1 ? " HEART" : " HEARTS") + " LEFT");
        }
    }

    void checkHazards() {
        if (invT > 0 || levelDone) return;
        float hL = hx - 1.2f, hR = hx + 1.2f, hT = hy - 4.4f;
        List<Haz> snapshot = new ArrayList<>(hazards);   // heroHurt may rebuild the level mid-check
        for (Haz hz : snapshot) {
            if (hz.kind == 0) {           // spikes
                if (hR > hz.x + 0.2f && hL < hz.x + hz.w - 0.2f && hy > hz.y - 0.95f && hy <= hz.y + 0.4f) { heroHurt(hz.x + hz.w / 2f); return; }
            } else if (hz.kind == 3) {    // lava
                if (hR > hz.x + 0.2f && hL < hz.x + hz.w - 0.2f && hy > hz.y - 0.5f && hT < hz.y + 1.5f) { heroHurt(hz.x + hz.w / 2f); return; }
            } else if (hz.kind == 1) {    // fire vent flame
                if (ventFlaming(hz) && hR > hz.x + 0.15f && hL < hz.x + 1.85f && hy > hz.y - 4.7f && hT < hz.y) { heroHurt(hz.x + 1f); return; }
            } else if (hz.kind == 2) {    // saw
                float sx = sawCenterX(hz), sy = hz.y - 1.45f;
                float dx = hx - sx, dy = (hy - 2.2f) - sy;
                if (dx * dx + dy * dy < 2.7f * 2.7f) { heroHurt(sx); return; }
            }
        }
    }
    boolean ventFlaming(Haz hz) { float c = (time + hz.phase) % 2.6f; return c < 1.1f; }
    boolean ventWarning(Haz hz) { float c = (time + hz.phase) % 2.6f; return c >= 2.15f; }
    float sawCenterX(Haz hz) { return hz.x + 1.5f + ping01(time * 0.22f + hz.phase) * hz.w; }

    void checkEnemyContacts() {
        if (invT > 0 || levelDone) return;
        List<Enemy> snapshot = new ArrayList<>(enemies);   // heroHurt may rebuild the level mid-check
        for (Enemy e : snapshot) {
            if (e.state == 5 || e.state == 4) continue;              // gone / downed: harmless
            float eL = e.x, eR = e.x + 4.4f, eFeet = e.feetY(time), eTop = eFeet - 3.7f;
            if (hx + 1.2f < eL + 0.3f || hx - 1.2f > eR - 0.3f) continue;
            if (hy < eTop - 0.4f || hy - 4.4f > eFeet + 0.3f) continue;
            boolean stomp = hvy > 1f && prevHy <= eTop + 1.1f;
            if (e.state == 1) {                                        // shell: stomp or touch kicks it sliding
                if (stomp) { e.state = 2; e.stateT = 1.6f; e.dir = hFace ? 1 : -1; e.bubble = "GO!"; e.bubbleT = 0.8f; hvy = -12f; }
                else { e.state = 2; e.stateT = 1.6f; e.dir = hx < e.x + 2.2f ? 1 : -1; spawnDust(e.x + 2, e.surfY); }
                continue;
            }
            if (e.state == 2) { heroHurt(e.x + 2.2f); return; }        // sliding shell hurts
            if (e.kind == EK_SPIKY) {
                if (stomp) { hvy = -13f; hvx = hx < e.x + 2.2f ? -8f : 8f; e.bubble = "CLANG!"; e.bubbleT = 0.8f; spawnSpark(hx, eTop, 0xFFFFD23F); }
                else { heroHurt(e.x + 2.2f); return; }
                continue;
            }
            if (e.kind == EK_BOT) {
                if (e.state == 3) {                                    // spikes out: stomp bounces, side hurts
                    if (stomp) { hvy = -13f; e.bubble = "CLANG!"; e.bubbleT = 0.8f; }
                    else { heroHurt(e.x + 2.2f); return; }
                } else if (stomp) {                                    // moving bot: stomp powers it down
                    e.state = 4; e.stateT = 3f; e.bubble = "ZZT..."; e.bubbleT = 1f; hvy = -13f; addCoins(1);
                    for (int i = 0; i < 6; i++) spawnSpark(e.x + 2.2f, eTop, 0xFF7CFC98);
                } else { heroHurt(e.x + 2.2f); return; }
                continue;
            }
            if (e.kind == EK_WINGED) {
                if (stomp) {
                    e.state = 5; hvy = -13f; addCoins(1);
                    for (int i = 0; i < 10; i++) spawnSpark(e.x + 2.2f, eFeet - 2, 0xFFFF9F1C);
                } else { heroHurt(e.x + 2.2f); return; }
                continue;
            }
            // walker / speeder / hopper / charger
            if (stomp) {
                e.state = 1; e.stateT = 3f; e.bubble = "!"; e.bubbleT = 0.9f; hvy = -13f;
                for (int i = 0; i < 4; i++) spawnDust(e.x + 2 + (i - 1.5f), e.surfY);
            } else { heroHurt(e.x + 2.2f); return; }
        }
    }

    void bumpBlock(Block b) {
        if (b.bump > 0) return;
        b.bump = 1f;
        if (!b.used) { b.used = true; addCoins(1); spawnCoinPop(b.x + 1.5f, b.y - 1f); }
        else spawnSpark(b.x + 1.5f, b.y - 0.5f, 0xFFFFD23F);
    }
    void addCoins(int n) { coins += n; prefs.edit().putInt("coins", coins).apply(); }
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
    void burst(float cx, float cy, int color) {
        for (int i = 0; i < 10; i++) spawnSpark(cx, cy, color);
    }

    // ================= TOUCH =================
    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        if (screen == S_LEVEL && !appsOpen) return touchPlay(e, act, idx);
        if (screen == S_EDIT && !appsOpen) return touchEditor(e, act, idx);
        // LOAD / MAP / overlay: single-pointer handling
        float x = e.getX(), y = e.getY();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false;
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(x - downX) > C * 0.8f || Math.abs(y - downY) > C * 0.8f) dragged = true;
                if (appsOpen) { appScroll += (downY - y); downY = y; }
                return true;
            case MotionEvent.ACTION_UP:
                handleUpSimple(x, y);
                return true;
        }
        return true;
    }

    void handleUpSimple(float x, float y) {
        if (screen == S_LOAD) { screen = S_MAP; return; }
        if (appsOpen) { if (!dragged) tapAppsOverlay(x, y); return; }
        if (screen == S_MAP) tapMap(x, y);
    }

    /** Play mode: TRUE multi-touch — each pointer is tracked by ID so holding a
     *  direction and tapping/holding JUMP work at the same time. Non-pad taps keep
     *  the v0.2 interactions (icons, turtles, blocks). */
    boolean touchPlay(MotionEvent e, int act, int idx) {
        switch (act) {
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN: {
                int id = e.getPointerId(idx);
                float x = e.getX(idx), y = e.getY(idx);
                // directions first: the grown arm rects overlap slightly at the
                // cross's inner corners, and a corner tap should run, not jump
                if (padLeft.contains(x, y)) { ptrLeft = id; padL = true; return true; }
                if (padRight.contains(x, y)) { ptrRight = id; padR = true; return true; }
                if (padDown.contains(x, y)) { ptrDown = id; padD = true; return true; }
                if (padJump.contains(x, y)) { ptrJump = id; padJ = true; pressJump(); return true; }
                if (padUp.contains(x, y)) { ptrUp = id; padU = true; pressJump(); return true; }
                if (padB.contains(x, y)) { ptrB = id; padBDown = true; return true; }
                if (id == 0 || downT == 0) { downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false; }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    float x = e.getX(i), y = e.getY(i);
                    // sliding a finger between D-pad arms moves the press with it
                    dpadSlide(id, x, y);
                    if (id == 0 && (Math.abs(x - downX) > C * 0.8f || Math.abs(y - downY) > C * 0.8f)) dragged = true;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_POINTER_UP: case MotionEvent.ACTION_CANCEL: {
                int id = (act == MotionEvent.ACTION_CANCEL) ? -99 : e.getPointerId(idx);
                if (id == ptrJump || id == -99) { ptrJump = -1; padJ = false; if (ptrUp == -1) releaseJump(); }
                if (id == ptrUp || id == -99) { ptrUp = -1; padU = false; if (ptrJump == -1) releaseJump(); }
                if (id == ptrB || id == -99) { ptrB = -1; padBDown = false; }
                if (id == ptrLeft || id == -99) { ptrLeft = -1; padL = false; }
                if (id == ptrRight || id == -99) { ptrRight = -1; padR = false; }
                if (id == ptrDown || id == -99) { ptrDown = -1; padD = false; }
                if (act == MotionEvent.ACTION_UP && !dragged && System.currentTimeMillis() - downT < 400) {
                    float x = e.getX(idx), y = e.getY(idx);
                    boolean onPad = padJump.contains(x, y) || padLeft.contains(x, y) || padRight.contains(x, y)
                            || padDown.contains(x, y) || padUp.contains(x, y) || padB.contains(x, y);
                    // deck pills (btnMap / btnAppsLvl) are NOT pad buttons: tapPlayWorld checks them by px first
                    if (!onPad || btnMap.contains(x, y) || btnAppsLvl.contains(x, y))
                        tapPlayWorld(x / C + camX, y / C, x, y);
                }
                if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) { downT = 0; dragged = false; }
                return true;
            }
        }
        return true;
    }

    /** v0.4.1: a finger resting on any D-pad arm can SLIDE to another arm —
     *  ◀<->▶ switches run direction (as in v0.3), ▼ joins/leaves fast-fall, and
     *  sliding onto the ▲ arm presses JUMP (sliding off it releases the jump,
     *  unless the A button is also held). */
    void dpadSlide(int id, float x, float y) {
        int cur = id == ptrLeft ? 0 : id == ptrRight ? 1 : id == ptrDown ? 2 : id == ptrUp ? 3 : -1;
        if (cur < 0) return;
        RectF[] arms = {padLeft, padRight, padDown, padUp};
        if (arms[cur].contains(x, y)) return;               // still on the same arm
        for (int n = 0; n < 4; n++) {
            if (n == cur || !arms[n].contains(x, y)) continue;
            if (cur == 0) { ptrLeft = -1; padL = false; }
            else if (cur == 1) { ptrRight = -1; padR = false; }
            else if (cur == 2) { ptrDown = -1; padD = false; }
            else { ptrUp = -1; padU = false; if (ptrJump == -1) releaseJump(); }
            if (n == 0) { ptrLeft = id; padL = true; }
            else if (n == 1) { ptrRight = id; padR = true; }
            else if (n == 2) { ptrDown = id; padD = true; }
            else { ptrUp = id; padU = true; pressJump(); }
            return;
        }
    }

    /** Tap interactions that remain in play mode (tap-to-walk is GONE in v0.3). */
    void tapPlayWorld(float cx, float cy, float px, float py) {
        if (btnMap.contains(px, py)) {
            if (testMode) { testMode = false; enterEditor(editLevel); }
            else screen = S_MAP;
            return;
        }
        if (btnAppsLvl.contains(px, py)) { appsOpen = true; appScroll = 0; return; }
        Enemy hitE = enemyAt(cx, cy);
        if (hitE != null) { tapEnemy(hitE); return; }
        for (Block b : blocks) {
            if (cx >= b.x - 0.5f && cx <= b.x + 3.5f && cy >= b.y - 0.5f && cy <= b.y + 3.5f) { bumpBlock(b); return; }
        }
        for (IconSpot s : spots) {
            float bob = (float) Math.sin(time * 2.2f + s.x) * 0.35f;
            if (Math.abs(cx - s.x) <= 2.6f && cy <= s.y + bob && cy >= s.y + bob - 5.6f) {
                addCoins(1);
                spawnSpark(s.x, s.y + bob - 3, 0xFF7CFC98);
                host.launchApp(s.app.pkg, s.app.cls);
                return;
            }
        }
    }

    Enemy enemyAt(float cx, float cy) {
        for (Enemy e : enemies) {
            if (e.state == 5) continue;
            float feet = e.state == 1 || e.state == 2 ? e.surfY : e.feetY(time);
            if (cx >= e.x - 0.6f && cx <= e.x + 5.2f && cy <= feet + 0.6f && cy >= feet - 4.6f) return e;
        }
        return null;
    }

    void tapEnemy(Enemy e) {
        if (e.state == 0 || e.state == 6) {
            if (e.kind == EK_SPIKY) { e.bubble = "OUCH!"; e.bubbleT = 0.9f; return; }
            if (e.kind == EK_BOT) { e.bubble = "CLANK!"; e.bubbleT = 0.9f; return; }
            if (e.kind == EK_WINGED) { e.bubble = "HEY!"; e.bubbleT = 0.9f; return; }
            e.state = 1; e.stateT = 3f; e.bubble = "HEY!"; e.bubbleT = 1.1f;
            spawnDust(e.x + 2, e.surfY);
        } else if (e.state == 1) {
            e.state = 2; e.stateT = 1.6f; e.dir = hFace ? 1 : -1; e.bubble = "WHOA!"; e.bubbleT = 0.9f;
        } else if (e.state == 3) { e.bubble = "CLANK!"; e.bubbleT = 0.8f; }
        else if (e.state == 4) { e.bubble = "ZZT..."; e.bubbleT = 0.8f; }
    }

    void tapMap(float x, float y) {
        if (btnHome.contains(x, y)) { host.requestHomeRole(); showToast("PICK SUPER NEXUS AS HOME"); return; }
        if (btnAppsMap.contains(x, y)) { appsOpen = true; appScroll = 0; return; }
        if (btnBuild.contains(x, y)) { enterEditor(Math.min(Math.max(curLevel, 0), 19)); return; }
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

    /** Back: close overlay / dialog, level -> map (or editor in test), editor -> exit flow. */
    boolean onBack() {
        if (appsOpen) { appsOpen = false; return true; }
        if (screen == S_LEVEL) {
            clearPad();
            if (testMode) { testMode = false; enterEditor(editLevel); }
            else screen = S_MAP;
            return true;
        }
        if (screen == S_EDIT) {
            if (modal != null) { modal = null; return true; }
            tryExitEditor();
            return true;
        }
        return false;
    }

    // ================= EDITOR =================
    void enterEditor(int idx) {
        editLevel = idx;
        List<LObj> custom = loadCustomOrSeeded(idx);
        edObjs.clear();
        for (LObj o : (custom != null ? custom : genSeeded(idx))) edObjs.add(o.copy());
        undoStack.clear();
        edSel = -1; edDirty = false; modal = null;
        dragMode = 0; armedLib = null; armedApp = null;
        trayOpen = true; trayAnim = 1f;
        buildRuntime(edObjs, editLevel);
        screen = S_EDIT;
    }

    void editorRebuild() { buildRuntime(edObjs, editLevel); }

    List<LObj> snapshotObjs() {
        List<LObj> s = new ArrayList<>();
        for (LObj o : edObjs) s.add(o.copy());
        return s;
    }
    void pushUndo() {
        undoStack.add(snapshotObjs());
        while (undoStack.size() > 20) undoStack.remove(0);
    }
    void doUndo() {
        if (undoStack.isEmpty()) { showToast("NOTHING TO UNDO"); return; }
        List<LObj> s = undoStack.remove(undoStack.size() - 1);
        edObjs.clear();
        for (LObj o : s) edObjs.add(o.copy());
        edSel = -1; edDirty = true;
        editorRebuild();
    }
    void markDirty() { edDirty = true; }

    float snap(float v) { return Math.round(v * 2f) / 2f; }

    /** Bounding box of an object in cells: [left, top, width, height]. */
    float[] bboxOf(LObj o) {
        switch (o.type) {
            case O_PLAT: case O_MOVING: case O_CONVEYOR: return new float[]{o.x, o.y, o.w, 3.2f};
            case O_STAIRS: case O_SLOPE: return new float[]{o.x, o.y - 3.2f, o.w, 3.2f};
            case O_NEXUS: case O_SOLID: return new float[]{o.x, o.y, 3, 3};
            case O_SPRING: return new float[]{o.x, o.y - 1.3f, 3, 1.3f};
            case O_SPIKES: return new float[]{o.x, o.y - 1f, o.w, 1f};
            case O_VENT: return new float[]{o.x, o.y - 2.4f, 2, 2.4f};
            case O_SAW: return new float[]{o.x, o.y - 3f, o.w + 3, 3f};
            case O_LAVA: return new float[]{o.x, o.y, o.w, 1.6f};
            case O_ENEMY: return new float[]{o.x, o.y - 4f, 4.4f, 4f};
            case O_DECOR: return new float[]{o.x, o.y - 3.2f, 2, 3.2f};
            case O_APP: return new float[]{o.x - 2.2f, o.y - 5.6f, 4.4f, 5.6f};
            case O_COIN: return new float[]{o.x - 1.1f, o.y - 1.1f, 2.2f, 2.2f};
            case O_FLAG: return new float[]{o.x - 1f, o.y - 11.8f, 5.4f, 11.8f};
            case O_START: return new float[]{o.x - 1.6f, o.y - 5f, 3.2f, 5f};
        }
        return new float[]{o.x, o.y, 2, 2};
    }
    /** Anchor point used when dropping an object so its "feet" land at the finger. */
    float[] anchorOf(LObj o) {
        switch (o.type) {
            case O_PLAT: case O_MOVING: case O_CONVEYOR: return new float[]{o.w / 2f, 0};
            case O_STAIRS: case O_SLOPE: return new float[]{o.w / 2f, 0};
            case O_NEXUS: case O_SOLID: return new float[]{1.5f, 3};
            case O_APP: return new float[]{0, 0};
            case O_COIN: return new float[]{0, 0};
            case O_FLAG: return new float[]{1, 0};
            case O_START: return new float[]{0, 0};
            case O_ENEMY: return new float[]{2.2f, 0};
            default: return new float[]{o.w / 2f, 0};
        }
    }
    int objAt(float cx, float cy) {
        for (int i = edObjs.size() - 1; i >= 0; i--) {
            float[] b = bboxOf(edObjs.get(i));
            if (cx >= b[0] - 0.4f && cx <= b[0] + b[2] + 0.4f && cy >= b[1] - 0.4f && cy <= b[1] + b[3] + 0.4f) return i;
        }
        return -1;
    }
    boolean resizable(LObj o) {
        return o.type == O_PLAT || o.type == O_MOVING || o.type == O_CONVEYOR
                || o.type == O_SPIKES || o.type == O_LAVA || o.type == O_SLOPE;
    }
    int maxW(LObj o) { return o.type == O_SPIKES ? 4 : 14; }
    boolean hasVariant(LObj o) {
        return o.type == O_PLAT || o.type == O_MOVING || o.type == O_CONVEYOR
                || o.type == O_SAW || o.type == O_DECOR || o.type == O_ENEMY;
    }
    void cycleVariant(LObj o) {
        switch (o.type) {
            case O_PLAT: o.variant = (o.variant + 1) % 8; break;
            case O_MOVING: case O_CONVEYOR: o.variant = (o.variant + 1) % 2; break;
            case O_SAW: o.variant = (o.variant + 1) % 2; break;
            case O_DECOR: o.variant = (o.variant + 1) % 4; break;
            case O_ENEMY: o.variant = (o.variant + 1) % 7; break;
        }
    }

    void placeObject(LObj o) {
        if (o.type == O_FLAG || o.type == O_START) {
            for (int i = edObjs.size() - 1; i >= 0; i--) if (edObjs.get(i).type == o.type) edObjs.remove(i);
        }
        if (o.type == O_APP) {
            int n = 0;
            for (LObj q : edObjs) if (q.type == O_APP) n++;
            if (n >= 30) { showToast("MAX 30 APP ICONS PER LEVEL"); return; }
        }
        edObjs.add(o);
        edSel = edObjs.size() - 1;
        markDirty();
        editorRebuild();
        float[] a = anchorOf(o);
        burst(o.x + a[0], o.y - 0.5f, 0xFF2EC4B6);
    }

    void saveEditor() {
        // v0.4.1: never write a custom file for a layout that is still the
        // seeded default (opening / TEST / exiting clean never reaches here,
        // and SAVE with no real edits must not create one either — such a file
        // would shadow the wide seeded level in play). Any stale file goes.
        if (isSeededEquivalent(editLevel, edObjs)) {
            deleteCustom(editLevel);
            edDirty = false;
            showToast("SAME AS DEFAULT - NO CUSTOM SAVED");
            return;
        }
        if (saveCustom(editLevel, edObjs)) { edDirty = false; showToast("LEVEL " + (editLevel + 1) + " SAVED!"); }
        else showToast("SAVE FAILED");
    }
    void tryExitEditor() {
        if (edDirty) modal = "exit";
        else { screen = S_MAP; }
    }
    void testEditor() {
        buildRuntime(snapshotObjs(), editLevel);
        hearts = 3;
        testMode = true;
        screen = S_LEVEL;
        showToast("TEST MODE - CLEARING WON'T UNLOCK");
    }

    // ---- editor geometry (computed in draw, reused by touch) ----
    float trayTop() { return H - trayH() * trayAnim; }
    float trayH() { return Math.max(C * 9.6f, deckH * 0.94f); }   // fills the reserved deck space
    float tabH() { return C * 2.3f; }
    float itemBox() { return C * 5.6f; }

    boolean touchEditor(MotionEvent e, int act, int idx) {
        float x = e.getX(idx), y = e.getY(idx);
        switch (act) {
            case MotionEvent.ACTION_DOWN: {
                downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false; dragMoved = false;
                if (modal != null) return true;
                // top bar
                if (edBtnSave.contains(x, y)) { saveEditor(); return true; }
                if (edBtnTest.contains(x, y)) { testEditor(); return true; }
                if (edBtnUndo.contains(x, y)) { doUndo(); return true; }
                if (edBtnReset.contains(x, y)) { modal = "reset"; return true; }
                if (edBtnExit.contains(x, y)) { tryExitEditor(); return true; }
                if (edBtnPrev.contains(x, y)) { switchEditLevel((editLevel + 19) % 20); return true; }
                if (edBtnNext.contains(x, y)) { switchEditLevel((editLevel + 1) % 20); return true; }
                // selected-object toolbar
                if (edSel >= 0 && edSel < edObjs.size()) {
                    LObj sel = edObjs.get(edSel);
                    if (tbDel.contains(x, y)) { pushUndo(); edObjs.remove(edSel); edSel = -1; markDirty(); editorRebuild(); return true; }
                    if (tbFlip.contains(x, y)) { pushUndo(); sel.flip = !sel.flip; markDirty(); editorRebuild(); return true; }
                    if (tbVar.contains(x, y) && hasVariant(sel)) { pushUndo(); cycleVariant(sel); markDirty(); editorRebuild(); return true; }
                    if (tbDup.contains(x, y)) {
                        pushUndo();
                        LObj c = sel.copy(); c.x = snap(c.x + 3); c.y = snap(c.y);
                        if (c.type == O_FLAG || c.type == O_START) { showToast("ONLY ONE PER LEVEL"); }
                        else { edObjs.add(c); edSel = edObjs.size() - 1; markDirty(); editorRebuild(); }
                        return true;
                    }
                    if (tbWm.contains(x, y) && resizable(sel)) { pushUndo(); sel.w = Math.max(1, sel.w - 1); markDirty(); editorRebuild(); return true; }
                    if (tbWp.contains(x, y) && resizable(sel)) { pushUndo(); sel.w = Math.min(maxW(sel), sel.w + 1); markDirty(); editorRebuild(); return true; }
                }
                // tray: handle toggles, tabs select, items start drags
                float tt = trayTop();
                if (y >= tt - C * 1.1f && y < tt + tabH()) {
                    if (x > W - C * 6) { trayOpen = !trayOpen; return true; }
                }
                if (trayOpen && y >= tt) {
                    if (y < tt + tabH()) {
                        int cat = (int) (x / (W / 7f));
                        if (cat >= 0 && cat < 7) { edCat = cat; trayScroll = 0; appTrayScroll = 0; }
                        return true;
                    }
                    // item strip
                    if (edCat == CAT_APPS) {
                        int i = appIndexAt(x, y);
                        if (i >= 0 && i < apps.size()) {
                            dragMode = 3; dragApp = apps.get(i); dragPx = x; dragPy = y;
                        }
                        return true;
                    }
                    List<LibItem> items = libFor(edCat);
                    int i = trayIndexAt(items, x, y);
                    if (i >= 0) { dragMode = 1; dragLib = items.get(i); dragPx = x; dragPy = y; }
                    return true;
                }
                // canvas: armed placement, or grab an object, or deselect
                float cx = x / C, cy = y / C;
                if (armedLib != null || armedApp != null) {
                    pushUndo();
                    LObj o = makeObjFromArmed(cx, cy);
                    if (o != null) placeObject(o);
                    return true;
                }
                int hit = objAt(cx, cy);
                if (hit >= 0) {
                    edSel = hit;
                    dragMode = 2; dragObjIdx = hit;
                    LObj o = edObjs.get(hit);
                    dragOffX = cx - o.x; dragOffY = cy - o.y;
                    dragPx = x; dragPy = y;
                } else {
                    edSel = -1;
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (Math.abs(x - downX) > C * 0.5f || Math.abs(y - downY) > C * 0.5f) dragged = true;
                if (dragMode == 1 || dragMode == 3) {
                    dragPx = x; dragPy = y;
                    if (y < trayTop() - C) dragMoved = true;
                } else if (dragMode == 2 && dragObjIdx >= 0 && dragObjIdx < edObjs.size()) {
                    if (!dragMoved) { pushUndo(); dragMoved = true; }
                    LObj o = edObjs.get(dragObjIdx);
                    o.x = snap(x / C - dragOffX);
                    o.y = snap(y / C - dragOffY);
                    o.x = Math.max(-2, Math.min(COLS - 1, o.x));
                    o.y = Math.max(3, Math.min(rows, o.y));
                    dragPx = x; dragPy = y;
                    editorRebuild();
                } else if (trayOpen && downY >= trayTop() + tabH() && Math.abs(y - downY) < C * 0.4f) {
                    // horizontal tray scroll
                    if (edCat == CAT_APPS) appTrayScroll = Math.max(0, appTrayScroll - (x - downX) * 0.0f + (downX - x));
                    else trayScroll = Math.max(0, trayScroll + (downX - x));
                    downX = x;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: {
                if (modal != null) { handleModalTap(x, y); return true; }
                if (dragMode == 1 && dragLib != null) {
                    if (dragMoved && y < trayTop() - C * 0.5f) {
                        pushUndo();
                        LObj o = objFromLib(dragLib, x / C, y / C);
                        placeObject(o);
                    } else if (!dragMoved) {
                        if (armedLib == dragLib) { armedLib = null; showToast("DISARMED"); }
                        else { armedLib = dragLib; armedApp = null; showToast(dragLib.name + " ARMED - TAP LEVEL TO PLACE"); }
                    }
                } else if (dragMode == 3 && dragApp != null) {
                    if (dragMoved && y < trayTop() - C * 0.5f) {
                        pushUndo();
                        LObj o = new LObj(O_APP, snap(x / C), snap(y / C));
                        o.pkg = dragApp.pkg; o.cls = dragApp.cls;
                        placeObject(o);
                    } else if (!dragMoved) {
                        if (armedApp == dragApp) { armedApp = null; showToast("DISARMED"); }
                        else { armedApp = dragApp; armedLib = null; showToast(dragApp.label.toUpperCase(Locale.US) + " ARMED - TAP LEVEL TO PLACE"); }
                    }
                } else if (dragMode == 2) {
                    if (dragMoved) markDirty();
                }
                dragMode = 0; dragLib = null; dragApp = null; dragObjIdx = -1;
                return true;
            }
        }
        return true;
    }

    void switchEditLevel(int idx) {
        if (edDirty) { showToast("SAVE OR EXIT FIRST"); return; }
        enterEditor(idx);
    }

    LObj objFromLib(LibItem li, float cx, float cy) {
        LObj o = new LObj(li.type, 0, 0);
        o.variant = li.variant; o.w = li.w;
        float[] a = anchorOf(o);
        o.x = snap(cx - a[0]);
        // for surface-based objects the drop point is the surface; for blocks the drop is the centre
        if (li.type == O_NEXUS || li.type == O_SOLID) o.y = snap(cy - 1.5f);
        else o.y = snap(cy);
        o.x = Math.max(-2, Math.min(COLS - 1, o.x));
        o.y = Math.max(3, Math.min(rows, o.y));
        return o;
    }
    LObj makeObjFromArmed(float cx, float cy) {
        if (armedApp != null) {
            LObj o = new LObj(O_APP, snap(cx), snap(cy));
            o.pkg = armedApp.pkg; o.cls = armedApp.cls;
            return o;
        }
        if (armedLib != null) return objFromLib(armedLib, cx, cy);
        return null;
    }

    int trayIndexAt(List<LibItem> items, float x, float y) {
        float box = itemBox(), gap = C * 0.8f;
        float ix = C * 0.7f - trayScroll;
        for (int i = 0; i < items.size(); i++) {
            if (x >= ix && x <= ix + box && y >= trayTop() + tabH() + C * 0.4f && y <= trayTop() + tabH() + C * 0.4f + box) return i;
            ix += box + gap;
        }
        return -1;
    }
    int appIndexAt(float x, float y) {
        float cellW = W / 5f, top = trayTop() + tabH() + C * 0.3f, cellH = (trayH() - tabH() - C * 0.6f) / 2f;
        int col = (int) ((x + appTrayScroll) / cellW);
        int rowI = (int) ((y - top) / cellH);
        if (rowI < 0 || rowI > 1) return -1;
        // two-row serpentine: index = rowI * bigRow + col — simpler: sequential by column pairs
        return col * 2 + rowI;
    }

    void handleModalTap(float x, float y) {
        if ("exit".equals(modal)) {
            if (mBtn1.contains(x, y)) { saveEditor(); modal = null; screen = S_MAP; }
            else if (mBtn2.contains(x, y)) { modal = null; edDirty = false; screen = S_MAP; }
            else if (mBtn3.contains(x, y)) { modal = null; }
        } else if ("reset".equals(modal)) {
            if (mBtn1.contains(x, y)) {
                modal = null;
                deleteCustom(editLevel);
                List<LObj> seeded = genSeeded(editLevel);
                edObjs.clear();
                for (LObj o : seeded) edObjs.add(o.copy());
                undoStack.clear(); edSel = -1; edDirty = false;
                editorRebuild();
                showToast("LEVEL RESET TO DEFAULT");
            } else if (mBtn3.contains(x, y)) { modal = null; }
        }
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
    void bigTitle(Canvas cv, String s, float cxCells, float yCells, float sizeCells, int color, int shadow) {
        text(cv, s, cxCells + 0.22f, yCells + 0.22f, sizeCells, shadow, Paint.Align.CENTER);
        text(cv, s, cxCells, yCells, sizeCells, color, Paint.Align.CENTER);
    }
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
        int rows = rowsFull;   // load screen stays full-screen (v0.4)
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
        if (heroIdle != null && castBolt != null && castNova != null && castGearbeard != null && castVex != null) {
            float gy = rows - 6;
            float[] castX = {COLS * 0.13f, COLS * 0.315f, COLS * 0.50f, COLS * 0.685f, COLS * 0.87f};
            Bitmap[] castB = {heroIdle, castBolt, castNova, castGearbeard, castVex};
            float[] castH = {10.5f, 8.5f, 10f, 8.2f, 10.5f};
            for (int i = 0; i < 5; i++) {
                float bob = (float) Math.sin(time * 2 + i * 1.3f) * 0.15f;
                drawBmp(cv, castB[i], castX[i], gy - bob, castH[i], false);
                text(cv, CAST_NAMES[i], castX[i], gy + 2.3f, 1.0f, 0xFFFFD23F, Paint.Align.CENTER);
            }
        } else {
            drawHero(cv, COLS * 0.30f, rows - 6, true, 0);
            drawTurtle(cv, COLS * 0.62f, rows - 6, -1, 0, time);
        }
        float bw = COLS * 0.72f, bx = (COLS - bw) / 2f, by = rows * 0.66f;
        rect(cv, bx - 0.5f, by - 0.5f, bw + 1, 3.4f, 0xFFFFFFFF);
        rect(cv, bx, by, bw, 2.4f, 0xFF101018);
        float prog = Math.min(1f, loadT / LOAD_LEN);
        rect(cv, bx, by, bw * prog, 2.4f, 0xFF46C93C);
        text(cv, "LOADING WORLD...", COLS / 2f, by + 6.4f, 1.5f, 0xFFFFFFFF, Paint.Align.CENTER);
        String tip = TIPS[(int) (loadT / 0.75f) % TIPS.length];
        text(cv, tip, COLS / 2f, by + 9.6f, 1.05f, 0xFFFFD23F, Paint.Align.CENTER);
        String castLine = CAST_LINES[(int) (loadT / 0.75f) % CAST_LINES.length];
        text(cv, castLine, COLS / 2f, by + 12.6f, 0.92f, 0xFF9FD8FF, Paint.Align.CENTER);
        if ((time * 2) % 2 < 1) text(cv, "TAP TO SKIP", COLS / 2f, rows - 1.2f, 1.1f, 0xFF9FB6D8, Paint.Align.CENTER);
    }

    // ================= WORLD MAP =================
    void drawMap(Canvas cv) {
        int rows = rowsFull;   // world map stays full-screen (v0.4)
        if (bgMapBmp != null) {
            bmpSrc.set(0, 0, bgMapBmp.getWidth(), bgMapBmp.getHeight());
            bmpDst.set(0, 0, W, H);
            cv.drawBitmap(bgMapBmp, bmpSrc, bmpDst, bmpPaint);
            rect(cv, 0, 0, COLS, rows, 0x2B000000);
        } else {
            rect(cv, 0, 0, COLS, rows, 0xFF79A6E8);
            for (int i = 0; i < 8; i++) rect(cv, 0, i * rows / 8f, COLS, rows / 8f + 1, Color.rgb(90 + i * 8, 140 + i * 10, 220 - i * 6));
            rect(cv, 0, rows * 0.78f, COLS, rows * 0.22f, 0xFF3E9E4F);
            rect(cv, 0, rows * 0.86f, COLS, rows * 0.14f, 0xFF2F7D3C);
            Random cr = new Random(7);
            for (int i = 0; i < 5; i++) {
                float cxp = ((cr.nextFloat() * COLS + time * 0.5f) % (COLS + 12)) - 6, cyp = 3 + cr.nextFloat() * 5;
                rect(cv, cxp, cyp, 7, 1.6f, 0xF2FFFFFF); rect(cv, cxp + 1.5f, cyp - 1, 4, 1, 0xF2FFFFFF);
            }
        }
        bigTitle(cv, "WORLD MAP", COLS / 2f, 4.6f, 3.4f, 0xFFFFD23F, 0xFF8A4B00);
        text(cv, "20 LEVELS - 5 ZONES - CLEAR ONE TO UNLOCK THE NEXT", COLS / 2f, 7.6f, 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
        text(cv, "COINS: " + coins, COLS / 2f, 9.8f, 1.3f, 0xFFFFD23F, Paint.Align.CENTER);
        String[] zoneNames = {"ZONE 1 - PIXEL PLAINS", "ZONE 2 - CIRCUIT CAVERNS", "ZONE 3 - SKY CIRCUIT", "ZONE 4 - GEARWORKS DEPTHS", "ZONE 5 - STAR NEXUS CASTLE"};
        for (int z = 0; z < 5; z++) {
            float zy = (nodeY[z * 4] - C * 2.6f) / C;
            text(cv, zoneNames[z], 2, zy, 1.15f, 0xE6FFFFFF, Paint.Align.LEFT);
        }
        p.setColor(0xFFFFE9A8); p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 19; i++) {
            float x1 = nodeX[i], y1 = nodeY[i], x2 = nodeX[i + 1], y2 = nodeY[i + 1];
            int steps = 14;
            for (int s = 0; s <= steps; s++) {
                float fx = x1 + (x2 - x1) * s / steps, fy = y1 + (y2 - y1) * s / steps;
                rectPx(cv, fx - C * 0.32f, fy - C * 0.32f, C * 0.64f, C * 0.64f, (i + 1 < unlocked) ? 0xFFFFD23F : 0x99FFE9A8);
            }
        }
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
                float s = rad * 0.55f;
                rectPx(cv, nodeX[i] - s, nodeY[i] - s * 0.2f, s * 2, s * 1.3f, 0xFFD8DEE8);
                p.setColor(0xFFD8DEE8); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4);
                cv.drawRect(nodeX[i] - s * 0.6f, nodeY[i] - s * 1.05f, nodeX[i] + s * 0.6f, nodeY[i] - s * 0.1f, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (customSet.contains(i)) {
                // gold "custom build" badge on the node's top-right
                float bs = C * 1.5f;
                rectPx(cv, nodeX[i] + rad - bs * 0.4f, nodeY[i] - rad - bs * 0.6f, bs, bs, 0xFFFFD23F);
                textPx(cv, "B", nodeX[i] + rad - bs * 0.4f + bs / 2f, nodeY[i] - rad - bs * 0.6f + bs * 0.78f, bs * 0.72f, 0xFF5A3400, Paint.Align.CENTER);
            }
            if (open) textPx(cv, LEVELS[i].name, nodeX[i], nodeY[i] + rad + C * 1.5f, C * 0.95f, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        int cur = Math.min(unlocked - 1, 19);
        drawHero(cv, nodeX[cur] / C - 3.6f, nodeY[cur] / C + 2.1f, true, 0);
        pixelButton(cv, btnHome, W * 0.03f, H - C * 5.2f, W * 0.30f, C * 3.6f, "SET AS HOME", 0xFF2EC4B6, 0xFF062A28);
        pixelButton(cv, btnBuild, W * 0.35f, H - C * 5.2f, W * 0.30f, C * 3.6f, "BUILD", 0xFFE63946, 0xFFFFFFFF);
        pixelButton(cv, btnAppsMap, W * 0.67f, H - C * 5.2f, W * 0.30f, C * 3.6f, "ALL APPS", 0xFFFF9F1C, 0xFF331D00);
    }

    // ================= SPRITES =================
    static final String[] HERO_TOP = {
        ".TTTTTTT..", "TTTTTTTTTT", ".HHHHHHHH.", ".SSSSSSSS.", ".SESSSSES.",
        ".SSSSSSSS.", "..SSSSSS..", "KOOOOOOOO.", "KOOOOOOOO.", ".OJJJJJJO.", "..JJJJJJ..",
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
    final Paint outlinePaint = new Paint();
    /** Hero (v0.3 visibility hardening): soft glow + drop shadow + a crisp dark
     *  silhouette outline behind the sprite, hurt-blink that never goes fully
     *  invisible, and a spawn ring. Always drawn LAST in the level (on top).
     *  frame: 0 idle, 1 walk1, 3 walk2, 2 jump. */
    void drawHero(Canvas cv, float cxCells, float feetCells, boolean faceRight, int frame) {
        // glow so he pops against the busy rendered backgrounds
        p.setColor(0x402EC4B6); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF((cxCells - 2.6f) * C, (feetCells - 5.4f) * C, (cxCells + 2.6f) * C, (feetCells + 0.4f) * C), p);
        // drop shadow
        p.setColor(0x4D000000);
        cv.drawOval(new RectF((cxCells - 1.7f) * C, (feetCells - 0.35f) * C, (cxCells + 1.7f) * C, (feetCells + 0.25f) * C), p);
        Bitmap b = frame == 2 ? heroJump : frame == 1 ? heroWalk1 : frame == 3 ? heroWalk2 : heroIdle;
        float bob = frame == 0 ? (float) Math.sin(time * 2.2f) * 0.08f : 0f;
        float fy = feetCells - bob;
        // hurt blink: full alpha <-> ~43% alpha, never invisible
        int alpha = 255;
        if (screen == S_LEVEL && invT > 0) alpha = ((int) (time * 12) % 2 == 0) ? 255 : 110;
        if (b == null) { drawHeroCode(cv, cxCells, fy, faceRight, frame == 3 ? 2 : frame); }
        else {
            // dark outline: silhouette stamped at 4 offsets
            outlinePaint.setFilterBitmap(true);
            outlinePaint.setAntiAlias(false);
            outlinePaint.setColorFilter(new PorterDuffColorFilter(0xFF0A0E18, PorterDuff.Mode.SRC_IN));
            outlinePaint.setAlpha(alpha);
            float o = C * 0.11f;
            float hPx = 4.9f * C, wPx = hPx * b.getWidth() / (float) b.getHeight();
            float cxPx = cxCells * C, feetPx = fy * C;
            bmpSrc.set(0, 0, b.getWidth(), b.getHeight());
            for (int k = 0; k < 4; k++) {
                float ox = k == 0 ? -o : k == 1 ? o : 0, oy = k == 2 ? -o : k == 3 ? o : 0;
                if (!faceRight) {
                    // v0.4.1: same transform flip as drawBmp (no inverted rects)
                    cv.save();
                    cv.translate(cxPx + ox, 0);
                    cv.scale(-1f, 1f);
                    bmpDst.set(-wPx / 2f, feetPx - hPx + oy, wPx / 2f, feetPx + oy);
                    cv.drawBitmap(b, bmpSrc, bmpDst, outlinePaint);
                    cv.restore();
                } else {
                    bmpDst.set(cxPx - wPx / 2f + ox, feetPx - hPx + oy, cxPx + wPx / 2f + ox, feetPx + oy);
                    cv.drawBitmap(b, bmpSrc, bmpDst, outlinePaint);
                }
            }
            bmpPaint.setAlpha(alpha);
            drawBmp(cv, b, cxCells, fy, 4.9f, !faceRight);
            bmpPaint.setAlpha(255);
        }
        // spawn / respawn flash ring so the eye finds him
        if (screen == S_LEVEL && spawnFxT > 0) {
            float f = 1f - spawnFxT / 0.9f;
            p.setColor(0xFF2EC4B6); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.18f * (1f - f)));
            cv.drawCircle(cxCells * C, (feetCells - 2.4f) * C, (1.5f + f * 4.5f) * C, p);
            p.setStyle(Paint.Style.FILL);
        }
    }
    void drawHeroCode(Canvas cv, float cxCells, float feetCells, boolean faceRight, int frame) {
        float u = C * 0.34f;
        float wCells = 10 * u / C, hCells = 14 * u / C;
        float xPx = (cxCells - wCells / 2f) * C, yPx = (feetCells - hCells) * C;
        java.util.Map<Character, Integer> pal = heroPal();
        drawMapSprite(cv, HERO_TOP, xPx, yPx, u, !faceRight, pal);
        String[] legs = frame == 1 ? HERO_LEGS_A : frame == 2 ? HERO_LEGS_B : HERO_LEGS_IDLE;
        drawMapSprite(cv, legs, xPx, yPx + 11 * u, u, !faceRight, pal);
    }

    static final String[] TURTLE_WALK = {
        "....CCCC....", "..CCCCCCCC..", ".CCCCCCCCCC.", "CCCCYYCCCCHH", "CCCCCCCCCCEH", ".CCCCCCCCCC.", "..CCCCCCCC..",
    };
    static final String[] TURTLE_SHELL = {
        "....CCCC....", "..CCCCCCCC..", ".CCCCCCCCCC.", "CCCCYYCCCCC.", "CCCCCCCCCCC.", ".CCCCCCCCCC.", "..CCCCCCCC..",
    };
    static java.util.Map<Character, Integer> turtlePal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('C', 0xFF1FA08C); m.put('Y', 0xFFFFD23F); m.put('H', 0xFF7ED491);
        m.put('E', 0xFF20242E); m.put('L', 0xFF14705F);
        return m;
    }
    /** Gear-turtle sprite family. state 0/3 walk, 1 shell, 2 slide (rolls). */
    void drawTurtle(Canvas cv, float xCells, float surfY, float dir, int state, float legPh) {
        if (turtleBmp == null || shellBmp == null) { drawTurtleCode(cv, xCells, surfY, dir, state, legPh); return; }
        float cx = xCells + 2.2f;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF(xCells * C, (surfY - 0.3f) * C, (xCells + 4.6f) * C, (surfY + 0.25f) * C), p);
        if (state == 1 || state == 2) {
            float bounce = state == 2 ? Math.abs((float) Math.sin(time * 18)) * 0.2f : 0f;
            if (state == 2) {
                float hPx = 3.1f * C, wPx = hPx * shellBmp.getWidth() / (float) shellBmp.getHeight();
                cv.save();
                cv.translate(cx * C, (surfY - 1.55f - bounce) * C);
                cv.rotate((time * 320f * dir) % 360f);
                bmpSrc.set(0, 0, shellBmp.getWidth(), shellBmp.getHeight());
                bmpDst.set(-wPx / 2f, -hPx / 2f, wPx / 2f, hPx / 2f);
                cv.drawBitmap(shellBmp, bmpSrc, bmpDst, bmpPaint);
                cv.restore();
            } else {
                drawBmp(cv, shellBmp, cx, surfY, 3.1f, false);
            }
        } else {
            float bob = (float) Math.sin(legPh * 2f) * 0.06f;
            drawBmp(cv, turtleBmp, cx, surfY - bob, 3.9f, dir > 0);
        }
    }
    void drawTurtleCode(Canvas cv, float xCells, float surfY, float dir, int state, float legPh) {
        float u = C * 0.37f;
        float hCells = 8 * u / C;
        float xPx = xCells * C, yPx = (surfY - hCells) * C;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF(xPx, (surfY - 0.3f) * C, xPx + 12 * u, (surfY + 0.25f) * C), p);
        boolean flip = dir < 0;
        if (state == 1 || state == 2) {
            float bounce = state == 2 ? Math.abs((float) Math.sin(time * 18)) * 0.25f : 0f;
            drawMapSprite(cv, TURTLE_SHELL, xPx, yPx - bounce * C, u, flip, turtlePal());
            rectPx(cv, xPx + 5 * u, yPx + 2.6f * u - bounce * C, u, u, 0xFFFFFFFF);
        } else {
            drawMapSprite(cv, TURTLE_WALK, xPx, yPx, u, flip, turtlePal());
            String[] legs = ((int) legPh % 2 == 0) ? new String[]{"LL..LL..LL.."} : new String[]{"..LL..LL..LL"};
            drawMapSprite(cv, legs, xPx, yPx + 7 * u, u, flip, turtlePal());
            float gx = xPx + 5.5f * u, gy = yPx + 3.5f * u;
            float a = time * 3f + xCells;
            for (int k = 0; k < 4; k++) {
                float dx = (float) Math.cos(a + k * Math.PI / 2) * u * 1.15f;
                float dy = (float) Math.sin(a + k * Math.PI / 2) * u * 1.15f;
                rectPx(cv, gx + dx - u * 0.3f, gy + dy - u * 0.3f, u * 0.6f, u * 0.6f, 0xFFB8860B);
            }
        }
    }

    /** v0.4 draw culling: is a world-space span inside the camera window (+margin)? */
    boolean onCam(float cam, float x, float w) {
        return x + w >= cam - 5 && x <= cam + COLS + 5;
    }

    // ================= LEVEL SCENE (shared by play + editor) =================
    // v0.4 layers: sky (screen space) -> background bitmap at 0.35x parallax ->
    // hills at 0.6x (fallback art only) -> world objects at 1.0x, all clipped by
    // the caller to the game viewport. Editor passes edit=true (camera locked at 0).
    void drawScene(Canvas cv, boolean edit) {
        LevelDef d = LEVELS[curLevel];
        int zone = curLevel / 4;
        float cam = edit ? 0f : camX;
        Bitmap bg = bgZone[zone];
        if (bg != null) {
            float m = W * 0.035f;
            float bw = W + 2 * m;
            float shift = (cam * 0.35f * C) % bw;
            if (shift < 0) shift += bw;
            bmpSrc.set(0, 0, bg.getWidth(), bg.getHeight());
            bmpDst.set(-m - shift, 0, -m - shift + bw, viewH);
            cv.drawBitmap(bg, bmpSrc, bmpDst, bmpPaint);
            bmpDst.set(-m - shift + bw, 0, -m - shift + 2 * bw, viewH);
            cv.drawBitmap(bg, bmpSrc, bmpDst, bmpPaint);
            rect(cv, 0, 0, COLS, rows, 0x14000000);
        } else {
            int bands = 14;
            for (int i = 0; i < bands; i++) {
                float f = i / (float) bands;
                int col = Color.rgb(
                        (int) (Color.red(d.skyA) + (Color.red(d.skyB) - Color.red(d.skyA)) * f),
                        (int) (Color.green(d.skyA) + (Color.green(d.skyB) - Color.green(d.skyA)) * f),
                        (int) (Color.blue(d.skyA) + (Color.blue(d.skyB) - Color.blue(d.skyA)) * f));
                rect(cv, 0, i * rows / bands, COLS, rows / bands + 1.2f, col);
            }
            if (curLevel < 4) {
                rect(cv, COLS - 10, 7, 5, 5, 0xFFFFD23F); rect(cv, COLS - 9.3f, 7.7f, 3.6f, 3.6f, 0xFFFFE97A);
            }
            // mid hills layer at 0.6x parallax
            cv.save();
            cv.translate(-cam * 0.6f * C, 0);
            Random hr = new Random(d.seed);
            for (int i = 0; i < 14; i++) {
                float hx0 = hr.nextFloat() * worldW - 6, hw = 12 + hr.nextFloat() * 10, hh = 4 + hr.nextFloat() * 4;
                if (!onCam(cam * 0.6f, hx0, hw)) continue;
                for (int sIdx = 0; sIdx < 4; sIdx++) {
                    float inset = sIdx * hw * 0.14f, top = groundY - hh + sIdx * hh * 0.25f;
                    rect(cv, hx0 + inset, top, hw - inset * 2, groundY - top, d.hill);
                }
            }
            cv.restore();
        }
        // ---- world layer (1.0x) ----
        cv.save();
        cv.translate(-cam * C, 0);
        if (zone == 1 || zone == 4 || (bg == null && curLevel >= 4)) for (float[] s : stars) {
            if (!onCam(cam, s[0], 1)) continue;
            float tw = 0.3f + 0.28f * (float) Math.sin(time * 2 + s[2] * 9);
            rect(cv, s[0], s[1], tw, tw, 0xFFDCE9FF);
        }
        if (zone == 0 || zone == 2) for (float[] cl : clouds) {
            if (!onCam(cam, cl[0], cl[2])) continue;
            rect(cv, cl[0], cl[1], cl[2], 1.5f, 0x59FFFFFF);
            rect(cv, cl[0] + cl[2] * 0.25f, cl[1] - 0.9f, cl[2] * 0.5f, 0.9f, 0x59FFFFFF);
        }
        // stairs / slopes (behind platforms)
        for (LObj s : structs) {
            if (!onCam(cam, s.x, s.w)) continue;
            if (s.type == O_STAIRS) drawStairs(cv, s, d); else drawSlope(cv, s, d);
        }
        // platforms (+ conveyor arrows / mover rails)
        for (Plat pl : plats) {
            if (pl.ghost) continue;
            if (!onCam(cam, pl.x, pl.w)) continue;
            drawPlatform(cv, pl, d);
            if (pl.dyn == 3) drawConveyorArrows(cv, pl);
            if (pl.dyn == 1 || pl.dyn == 2) drawMoverRail(cv, pl);
        }
        // ground: pit shafts first, then each solid segment
        float prevEnd = 0;
        for (float[] sg : groundSegs) {
            if (sg[0] > prevEnd + 0.1f && onCam(cam, prevEnd, sg[0] - prevEnd)) drawPitShaft(cv, prevEnd, sg[0], d);
            prevEnd = Math.max(prevEnd, sg[1]);
        }
        if (prevEnd < worldW - 0.1f && onCam(cam, prevEnd, worldW - prevEnd)) drawPitShaft(cv, prevEnd, worldW, d);
        for (float[] lp : lavaPits) if (onCam(cam, lp[0], lp[1] - lp[0])) drawPitLava(cv, lp[0], lp[1]);
        for (float[] sg : groundSegs) {
            if (!onCam(cam, sg[0], sg[1] - sg[0])) continue;
            int gx0 = (int) Math.floor(sg[0]), gx1 = (int) Math.ceil(sg[1]);
            rect(cv, sg[0], groundY, sg[1] - sg[0], 1, d.grass);
            rect(cv, sg[0], groundY + 1, sg[1] - sg[0], 0.5f, Color.rgb(Color.red(d.grass) / 2, Color.green(d.grass) / 2, Color.blue(d.grass) / 2));
            for (int gx = gx0; gx < gx1; gx += 2) {
                for (float gy = groundY + 1.5f; gy < rows; gy += 1.6f) {
                    int col = ((gx / 2 + (int) (gy * 2)) % 2 == 0) ? d.dirtA : d.dirtB;
                    rect(cv, gx, gy, 2, 1.6f, col);
                }
            }
            for (int gx = gx0; gx < gx1; gx++) {
                int hsh = (gx * 37 + d.seed * 11) % 9;
                if (hsh == 0) rect(cv, gx + 0.3f, groundY + 2.2f + (gx % 3), 0.7f, 0.45f, d.dirtB);
                else if (hsh == 3) rect(cv, gx + 0.15f, groundY + 4.4f, 1.3f, 0.4f, d.dirtB);
                if (zone == 3) { if (gx % 4 == 0) rect(cv, gx + 0.35f, groundY + 0.3f, 0.3f, 0.3f, 0xFF2A2A33); }
                else if (zone == 1 || zone == 4) { if (hsh == 5) rect(cv, gx + 0.4f, groundY - 0.35f, 0.22f, 0.35f, 0xFF6FF5E0); }
                else if (hsh == 6) { rect(cv, gx + 0.2f, groundY - 0.5f, 0.18f, 0.5f, d.grass); rect(cv, gx + 0.55f, groundY - 0.7f, 0.18f, 0.7f, d.grass); }
            }
            // dark lip on pit edges so the drop reads clearly
            if (sg[0] > 0.2f) rect(cv, sg[0], groundY, 0.45f, 2.2f, 0x55000000);
            if (sg[1] < worldW - 0.2f) rect(cv, sg[1] - 0.45f, groundY, 0.45f, 2.2f, 0x55000000);
        }
        for (Prop pr : props) { if (onCam(cam, pr.x, 2)) drawProp(cv, pr, zone); }
        for (Solid s : solids) { if (onCam(cam, s.x, 3)) drawSolid(cv, s.x, s.y); }
        for (Spring s : springs) { if (onCam(cam, s.x, 3)) drawSpring(cv, s.x, s.y, s.anim); }
        for (Haz hz : hazards) { if (onCam(cam, hz.x, hz.w + 3)) drawHazard(cv, hz, d); }
        for (Block b : blocks) { if (onCam(cam, b.x, 3)) drawBlock(cv, b); }
        for (CoinP cp : coinPs) if (!cp.got && onCam(cam, cp.x, 1)) drawCoinAt(cv, cp.x, cp.y);
        for (IconSpot s : spots) { if (onCam(cam, s.x, 5)) drawIconSpot(cv, s); }
        if (onCam(cam, flagX, 5)) drawFlagAt(cv, flagX, flagY);
        if (edit) drawStartMarker(cv, startX, startY);
        for (Enemy e : enemies) {
            if (!onCam(cam, e.x, 4.4f)) continue;
            drawEnemy(cv, e);
            if (e.bubble != null && e.bubbleT > 0) {
                float bx = (e.x + 2.2f) * C, by = (e.feetY(time) - 6.4f) * C;
                tp.setTextSize(C * 1.15f);
                float tw = tp.measureText(e.bubble);
                rectPx(cv, bx - tw / 2 - C * 0.5f, by - C * 1.5f, tw + C, C * 1.9f, 0xFFFFFFFF);
                rectPx(cv, bx - C * 0.3f, by + C * 0.4f, C * 0.6f, C * 0.5f, 0xFFFFFFFF);
                textPx(cv, e.bubble, bx, by + C * 0.05f, C * 1.15f, 0xFF20242E, Paint.Align.CENTER);
            }
        }
        for (Particle pt : parts) {
            int a = Math.max(0, Math.min(255, (int) (255 * pt.life / pt.max)));
            int col = Color.argb(a, Color.red(pt.color), Color.green(pt.color), Color.blue(pt.color));
            rect(cv, pt.x - pt.size / 2, pt.y - pt.size / 2, pt.size, pt.size, col);
        }
        for (Particle pt : amb) {
            float lf = pt.life / pt.max;
            int a = Math.max(0, Math.min(200, (int) (200 * Math.min(1f, lf * 2))));
            int col = Color.argb(a, Color.red(pt.color), Color.green(pt.color), Color.blue(pt.color));
            rect(cv, pt.x - pt.size / 2, pt.y - pt.size / 2, pt.size, pt.size, col);
        }
        cv.restore();
    }

    /** A pit: dark shaft from the ground line to below the viewport, rocky walls. */
    void drawPitShaft(Canvas cv, float x0, float x1, LevelDef d) {
        rect(cv, x0, groundY, x1 - x0, rows - groundY + 2, 0xFF04060B);
        rect(cv, x0, groundY, 0.5f, rows - groundY, 0xFF0D1420);
        rect(cv, x1 - 0.5f, groundY, 0.5f, rows - groundY, 0xFF0D1420);
        for (float gy = groundY + 2.5f; gy < rows; gy += 2.7f) {
            rect(cv, x0 + 0.6f, gy, 0.5f, 0.4f, 0xFF1A2436);
            rect(cv, x1 - 1.1f, gy + 1.2f, 0.5f, 0.4f, 0xFF1A2436);
        }
    }

    /** Animated lava pool at the bottom of a pit (visual only — the fall is what costs the heart). */
    void drawPitLava(Canvas cv, float x0, float x1) {
        float y = rows - 1.5f, w = x1 - x0;
        rect(cv, x0, y, w, 1.5f, 0xFF8A2A0A);
        float w1 = (float) Math.sin(time * 2.4f + x0) * 0.08f;
        rect(cv, x0, y, w, 0.6f + w1, 0xFFFF5A1C);
        rect(cv, x0, y, w, 0.26f, 0xFFFF9F1C);
        for (float bx = x0 + 0.6f; bx < x1 - 0.4f; bx += 1.9f) {
            float bub = (float) Math.abs(Math.sin(time * 1.8f + bx * 2.3f));
            rect(cv, bx, y - 0.3f * bub, 0.5f, 0.3f * bub + 0.1f, 0xFFFFD23F);
        }
    }

    void drawLevel(Canvas cv) {
        // ---- game viewport (top ~76%): world rendering is clipped to this rect ----
        cv.save();
        cv.clipRect(0, 0, W, viewH);
        drawScene(cv, false);
        // HERO LAST — always on top of platforms, props and enemies (v0.3)
        int frame = !hOnGround ? 2 : (Math.abs(hvx) > 0.6f ? ((int) hLegPh % 2 == 0 ? 1 : 3) : 0);
        cv.save();
        cv.translate(-camX * C, 0);
        drawHero(cv, hx, hy, hFace, frame);
        cv.restore();
        drawEdgeArrow(cv);
        cv.restore();
        // ---- screen space: HUD + the dedicated controller deck below ----
        drawHUD(cv);
        if (testMode) text(cv, "TEST MODE", COLS / 2f, 6.6f, 1.2f, 0xFFFF9F1C, Paint.Align.CENTER);
        drawDeck(cv);
        if (levelDone) bigTitle(cv, "COURSE CLEAR!", COLS / 2f, rows * 0.36f, 3.2f, 0xFFFFD23F, 0xFF8A4B00);
    }

    /** Belt-and-braces: if the hero is ever off the visible viewport, point at him.
     *  (Mostly the pit-fall case now: he drops below the viewport bottom.) */
    void drawEdgeArrow(Canvas cv) {
        float hxPx = (hx - camX) * C, hyPx = hy * C;
        if (hxPx >= 0 && hxPx <= W && hyPx >= 0 && hyPx <= viewH) return;
        float ax = Math.max(C * 1.5f, Math.min(W - C * 1.5f, hxPx));
        float ay = Math.max(C * 6f, Math.min(viewH - C * 2.5f, hyPx));
        float bob = (float) Math.sin(time * 6) * C * 0.3f;
        int col = 0xFFFFD23F;
        if (hyPx < 0) { // above screen: arrow up
            rectPx(cv, ax - C * 0.25f, ay + bob, C * 0.5f, C * 1.4f, col);
            rectPx(cv, ax - C * 0.7f, ay + bob - C * 0.7f, C * 1.4f, C * 0.7f, col);
        } else if (hyPx > viewH) {
            rectPx(cv, ax - C * 0.25f, ay + bob - C * 1.4f, C * 0.5f, C * 1.4f, col);
            rectPx(cv, ax - C * 0.7f, ay + bob, C * 1.4f, C * 0.7f, col);
        } else if (hxPx < 0) {
            rectPx(cv, ax + bob, ay - C * 0.25f, C * 1.4f, C * 0.5f, col);
            rectPx(cv, ax + bob - C * 0.7f, ay - C * 0.7f, C * 0.7f, C * 1.4f, col);
        } else {
            rectPx(cv, ax + bob - C * 1.4f, ay - C * 0.25f, C * 1.4f, C * 0.5f, col);
            rectPx(cv, ax + bob, ay - C * 0.7f, C * 0.7f, C * 1.4f, col);
        }
    }

    // ================= SNES CONTROLLER DECK (v0.4) =================
    void roundRectPx(Canvas cv, float x, float y, float w, float h, float r, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawRoundRect(new RectF(x, y, x + w, y + h), r, r, p);
    }
    void circlePx(Canvas cv, float cx, float cy, float r, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawCircle(cx, cy, r, p);
    }

    /** The dedicated control deck: a classic SNES gamepad in its own panel below
     *  the game viewport. D-pad cross left, purple diamond right, SELECT/START
     *  pills in the centre. Nothing here ever overlaps the game. */
    void drawDeck(Canvas cv) {
        // deck backdrop (dark charcoal) + gold seam under the viewport
        rectPx(cv, 0, viewH, W, deckH, 0xFF1B1B21);
        rectPx(cv, 0, viewH, W, 4, 0xFFFFD23F);
        // controller body: light retro grey, rounded
        float bx = W * 0.025f, by = viewH + deckH * 0.07f, bw = W * 0.95f, bh = deckH * 0.86f;
        roundRectPx(cv, bx + 4, by + 6, bw, bh, C * 1.6f, 0xFF0A0A0E);
        roundRectPx(cv, bx, by, bw, bh, C * 1.6f, 0xFFC7C7CE);
        roundRectPx(cv, bx, by, bw, bh * 0.16f, C * 1.6f, 0xFFDCDCE2);
        textPx(cv, "SUPER NEXUS", W / 2f, by + bh * 0.30f, C * 1.05f, 0xFF6A6A75, Paint.Align.CENTER);
        // ---- D-pad: a real plus-shaped cross ----
        float cx = dpadCx, cy = dpadCy, a = dpadArm, t = dpadThick;
        circlePx(cv, cx, cy, a * 1.06f, 0xFFB4B4BC);   // recess ring
        int crossCol = 0xFF2B2B33, crossHi = 0xFF45454F;
        // shadow, then vertical + horizontal bars
        roundRectPx(cv, cx - t / 2 + 3, cy - a + 4, t, a * 2, t * 0.28f, 0xFF101014);
        roundRectPx(cv, cx - a + 3, cy - t / 2 + 4, a * 2, t, t * 0.28f, 0xFF101014);
        roundRectPx(cv, cx - t / 2, cy - a, t, a * 2, t * 0.28f, crossCol);
        roundRectPx(cv, cx - a, cy - t / 2, a * 2, t, t * 0.28f, crossCol);
        roundRectPx(cv, cx - t / 2, cy - a, t, t * 0.4f, t * 0.28f, crossHi);
        // pressed arms shade darker
        if (padL) roundRectPx(cv, cx - a, cy - t / 2, a - t / 2, t, t * 0.28f, 0xFF15151B);
        if (padR) roundRectPx(cv, cx + t / 2, cy - t / 2, a - t / 2, t, t * 0.28f, 0xFF15151B);
        if (padU) roundRectPx(cv, cx - t / 2, cy - a, t, a - t / 2, t * 0.28f, 0xFF15151B);
        if (padD) roundRectPx(cv, cx - t / 2, cy + t / 2, t, a - t / 2, t * 0.28f, 0xFF15151B);
        circlePx(cv, cx, cy, t * 0.30f, 0xFF3D3D47);
        // arm direction ticks
        int tick = 0xFF8E8E99;
        rectPx(cv, cx - a + t * 0.22f, cy - t * 0.16f, t * 0.34f, t * 0.32f, tick);
        rectPx(cv, cx + a - t * 0.56f, cy - t * 0.16f, t * 0.34f, t * 0.32f, tick);
        rectPx(cv, cx - t * 0.16f, cy - a + t * 0.22f, t * 0.32f, t * 0.34f, tick);
        rectPx(cv, cx - t * 0.16f, cy + a - t * 0.56f, t * 0.32f, t * 0.34f, tick);
        // ---- action diamond: X/Y light lavender, A/B deep purple (US SNES) ----
        drawActionBtn(cv, btnXX, btnXY, btnR, false, 0xFFB9A8E8, 0xFF8F7CC9, "X", false);
        drawActionBtn(cv, btnYX, btnYY, btnR, false, 0xFFB9A8E8, 0xFF8F7CC9, "Y", false);
        drawActionBtn(cv, btnAX, btnAY, btnR, padJ, 0xFF5B3E99, 0xFF3E2A6B, "A", true);
        drawActionBtn(cv, btnBX, btnBY, btnR, padBDown, 0xFF6A4AA8, 0xFF4A3280, "B", true);
        textPx(cv, "JUMP", btnAX, btnAY + btnR + C * 0.95f, C * 0.8f, 0xFF6A6A75, Paint.Align.CENTER);
        textPx(cv, "DIVE", btnBX, btnBY + btnR + C * 0.95f, C * 0.8f, 0xFF6A6A75, Paint.Align.CENTER);
        // ---- centre pills: SELECT = ALL APPS, START = MAP ----
        drawPill(cv, btnAppsLvl, "SELECT");
        drawPill(cv, btnMap, testMode ? "EDIT" : "START");
        textPx(cv, "APPS", btnAppsLvl.centerX(), btnAppsLvl.bottom + C * 1.05f, C * 0.78f, 0xFF6A6A75, Paint.Align.CENTER);
        textPx(cv, testMode ? "EDITOR" : "MAP", btnMap.centerX(), btnMap.bottom + C * 1.05f, C * 0.78f, 0xFF6A6A75, Paint.Align.CENTER);
    }
    void drawActionBtn(Canvas cv, float cx, float cy, float r, boolean pressed, int col, int edge, String label, boolean dark) {
        float sink = pressed ? r * 0.08f : 0f;
        circlePx(cv, cx + 3, cy + 5, r, 0xFF9A9AA3);
        circlePx(cv, cx, cy + sink, r, pressed ? edge : col);
        circlePx(cv, cx, cy + sink, r * 0.78f, pressed ? col : edge);
        circlePx(cv, cx - r * 0.18f, cy - r * 0.22f + sink, r * 0.52f, col);
        textPx(cv, label, cx, cy + r * 0.34f + sink, r * 0.92f, dark ? 0xFFFFFFFF : 0xFF3E2A6B, Paint.Align.CENTER);
    }
    void drawPill(Canvas cv, RectF r, String label) {
        roundRectPx(cv, r.left + 2, r.top + 3, r.width(), r.height(), r.height() / 2f, 0xFF8E8E99);
        roundRectPx(cv, r.left, r.top, r.width(), r.height(), r.height() / 2f, 0xFF5A5A64);
        textPx(cv, label, r.centerX(), r.top - C * 0.35f, C * 0.8f, 0xFF6A6A75, Paint.Align.CENTER);
    }

    // ================= OBJECT DRAWING =================
    void drawPlatform(Canvas cv, Plat pl, LevelDef d) {
        float x = pl.x, y = pl.y, w = pl.w;
        switch (pl.style) {
            case 1:
                rect(cv, x, y, w, 0.8f, 0xFFC96A3A);
                rect(cv, x, y + 0.8f, w, 2.2f, 0xFFA34A28);
                for (float bx = x + 0.6f; bx < x + w - 0.6f; bx += 2.2f) {
                    rect(cv, bx, y + 1.15f, 0.28f, 0.7f, 0xFF7E3A1E);
                    rect(cv, bx + 1.1f, y + 2f, 0.28f, 0.7f, 0xFF7E3A1E);
                }
                rect(cv, x, y + 3f, w, 0.35f, 0xFF6E2F18);
                break;
            case 2:
                rect(cv, x, y, w, 0.7f, 0xFFB9C4CE);
                rect(cv, x, y + 0.7f, w, 1.9f, 0xFF6E7A88);
                rect(cv, x, y + 2.6f, w, 0.4f, 0xFF454F5A);
                for (float bx = x + 0.8f; bx < x + w - 0.5f; bx += 2.6f)
                    rect(cv, bx, y + 1.25f, 0.34f, 0.34f, 0xFF39424C);
                break;
            case 3:
                rect(cv, x, y + 0.5f, w, 1.7f, 0xFFF4F9FF);
                rect(cv, x + 0.8f, y, w * 0.4f, 1.1f, 0xFFFFFFFF);
                rect(cv, x + w * 0.55f, y + 0.1f, w * 0.32f, 1f, 0xFFFFFFFF);
                rect(cv, x + 0.5f, y + 2.2f, w - 1, 0.7f, 0xFFC9D9EE);
                break;
            case 4:
                rect(cv, x, y, w, 0.8f, 0xFFC98A4B);
                rect(cv, x, y + 0.8f, w, 2f, 0xFF9A6530);
                for (float bx = x + 2.2f; bx < x + w - 0.4f; bx += 2.6f)
                    rect(cv, bx, y + 0.85f, 0.26f, 1.9f, 0xFF6E451E);
                rect(cv, x + 0.5f, y + 1.3f, 0.3f, 0.3f, 0xFF5A3A1A);
                rect(cv, x + w - 0.8f, y + 1.3f, 0.3f, 0.3f, 0xFF5A3A1A);
                rect(cv, x, y + 2.8f, w, 0.3f, 0xFF4E3010);
                break;
            case 5:
                rect(cv, x, y, w, 0.8f, d.grass);
                rect(cv, x, y + 0.8f, w, 2.1f, 0xFF3A3F55);
                rect(cv, x, y + 2.9f, w, 0.3f, 0xFF23263A);
                for (float bx = x + 1f; bx < x + w - 0.8f; bx += 3.1f)
                    rect(cv, bx, y + 1.4f, 0.4f, 0.4f, 0xFF6FF5E0);
                break;
            case 6: // bridge: deck + ropes + posts
                rect(cv, x, y, w, 0.55f, 0xFFC98A4B);
                rect(cv, x, y + 0.55f, w, 0.8f, 0xFF9A6530);
                for (float bx = x + 1.6f; bx < x + w - 0.4f; bx += 2.1f)
                    rect(cv, bx, y + 0.1f, 0.22f, 1.1f, 0xFF6E451E);
                for (float bx = x + 0.8f; bx < x + w; bx += Math.max(3f, w / 3f)) {
                    rect(cv, bx, y + 1.35f, 0.4f, 1.8f, 0xFF7A4A22);
                    rect(cv, bx + 0.05f, y - 0.85f, 0.3f, 0.85f, 0xFFD8B25C);
                }
                break;
            case 7: // floating island: grass cap, dirt body tapering down, hanging roots
                rect(cv, x, y, w, 0.85f, d.grass);
                rect(cv, x + 0.3f, y + 0.85f, w - 0.6f, 1.5f, d.dirtA);
                rect(cv, x + 1.1f, y + 2.35f, w - 2.2f, 1.1f, d.dirtB);
                rect(cv, x + w * 0.32f, y + 3.45f, w * 0.36f, 0.9f, d.dirtB);
                rect(cv, x + w * 0.46f, y + 4.35f, w * 0.1f, 0.8f, d.dirtB);
                rect(cv, x + 0.7f, y + 1.2f, 0.5f, 0.5f, d.dirtB);
                rect(cv, x + w - 1.4f, y + 1.5f, 0.5f, 0.5f, d.dirtB);
                break;
            default:
                rect(cv, x, y, w, 0.9f, d.grass);
                rect(cv, x, y + 0.9f, w, 1.7f, d.dirtA);
                rect(cv, x, y + 2.6f, w, 0.4f, d.dirtB);
                for (float bx = x + 1.2f; bx < x + w - 1; bx += 2.4f)
                    rect(cv, bx, y + 1.5f, 0.5f, 0.5f, d.dirtB);
                rect(cv, x, y, 0.35f, 3f, 0x33000000);
                rect(cv, x + w - 0.35f, y, 0.35f, 3f, 0x33000000);
        }
    }
    void drawConveyorArrows(Canvas cv, Plat pl) {
        float dir = pl.convDir;
        int off = (int) (time * 6) % 2;
        for (float bx = pl.x + 0.7f + off * 0.8f; bx < pl.x + pl.w - 0.8f; bx += 2.6f) {
            float ay = pl.y + 1.05f;
            if (dir > 0) {
                rect(cv, bx, ay, 0.85f, 0.3f, 0xFFFFD23F); rect(cv, bx + 0.55f, ay - 0.28f, 0.3f, 0.86f, 0xFFFFD23F);
            } else {
                rect(cv, bx + 0.25f, ay, 0.85f, 0.3f, 0xFFFFD23F); rect(cv, bx, ay - 0.28f, 0.3f, 0.86f, 0xFFFFD23F);
            }
        }
    }
    void drawMoverRail(Canvas cv, Plat pl) {
        // dotted rail showing the mover's path between its extremes
        float x1 = pl.dyn == 1 ? pl.baseX - 6 : pl.x, x2 = pl.dyn == 1 ? pl.baseX + pl.w + 6 : pl.x + pl.w;
        float y1 = pl.dyn == 2 ? pl.baseY - 6 : pl.y + 1.2f, y2 = pl.dyn == 2 ? pl.baseY + 6 : pl.y + 1.2f;
        for (float t = 0; t <= 1.001f; t += 0.06f) {
            float rx = x1 + (x2 - x1) * t, ry = y1 + (y2 - y1) * t;
            rect(cv, rx, ry, 0.4f, 0.4f, 0x66FFFFFF);
        }
    }
    void drawStairs(Canvas cv, LObj s, LevelDef d) {
        for (int i = 0; i < 3; i++) {
            float sw = s.w / 3f;
            float sx = s.flip ? s.x + s.w - sw * (i + 1) : s.x + sw * i;
            float top = s.y - (i + 1);
            rect(cv, sx, top, sw, 0.7f, d.grass);
            rect(cv, sx, top + 0.7f, sw, s.y - top - 0.7f, d.dirtA);
            rect(cv, sx, top + 0.7f, 0.3f, s.y - top - 0.7f, 0x33000000);
        }
    }
    void drawSlope(Canvas cv, LObj s, LevelDef d) {
        // smooth ramp drawn over the stepped collision
        int n = 12;
        for (int i = 0; i < n; i++) {
            float f0 = i / (float) n, f1 = (i + 1) / (float) n;
            float cx = s.x + s.w * f0, cw = s.w / n + 0.1f;
            float top = s.flip ? s.y - 3f * (1f - (f0 + f1) / 2f) : s.y - 3f * ((f0 + f1) / 2f);
            rect(cv, cx, top, cw, 0.7f, d.grass);
            rect(cv, cx, top + 0.7f, cw, s.y - top - 0.7f, d.dirtA);
        }
    }
    void drawSolid(Canvas cv, float x, float y) {
        rect(cv, x, y, 3, 3, 0xFF5A6272);
        rect(cv, x + 0.2f, y + 0.2f, 2.6f, 2.6f, 0xFF79839A);
        rect(cv, x + 0.2f, y + 0.2f, 0.4f, 0.4f, 0xFF39424C);
        rect(cv, x + 2.4f, y + 0.2f, 0.4f, 0.4f, 0xFF39424C);
        rect(cv, x + 0.2f, y + 2.4f, 0.4f, 0.4f, 0xFF39424C);
        rect(cv, x + 2.4f, y + 2.4f, 0.4f, 0.4f, 0xFF39424C);
        rect(cv, x + 1.3f, y + 1.3f, 0.4f, 0.4f, 0xFF39424C);
    }
    void drawSpring(Canvas cv, float x, float y, float anim) {
        float squash = anim > 0 ? (float) Math.sin(anim * Math.PI) * 0.45f : 0f;
        float topY = y - 1f + squash;
        // base + coil + pad
        rect(cv, x + 0.2f, y - 0.35f, 2.6f, 0.35f, 0xFF39424C);
        rect(cv, x + 0.7f, topY + 0.42f, 0.35f, y - topY - 0.75f, 0xFFB9C4CE);
        rect(cv, x + 1.95f, topY + 0.42f, 0.35f, y - topY - 0.75f, 0xFFB9C4CE);
        rect(cv, x + 0.7f, (topY + y) / 2f, 1.6f, 0.28f, 0xFFB9C4CE);
        rect(cv, x, topY, 3, 0.45f, 0xFFE63946);
        rect(cv, x, topY, 3, 0.18f, 0xFFFF8A95);
        float idle = (float) Math.sin(time * 3 + x) * 0.05f;
        rect(cv, x + 1.15f, topY - 0.55f + idle, 0.7f, 0.4f, 0xFFFFD23F);
    }
    void drawHazard(Canvas cv, Haz hz, LevelDef d) {
        if (hz.kind == 0) {           // spikes
            rect(cv, hz.x, hz.y - 0.22f, hz.w, 0.22f, 0xFF39424C);
            for (float sx = hz.x + 0.15f; sx < hz.x + hz.w - 0.3f; sx += 0.85f) {
                rect(cv, sx, hz.y - 0.62f, 0.55f, 0.42f, 0xFFB9C4CE);
                rect(cv, sx + 0.14f, hz.y - 0.95f, 0.27f, 0.35f, 0xFFE8EEF5);
            }
        } else if (hz.kind == 3) {    // lava pit block
            rect(cv, hz.x, hz.y, hz.w, 1.5f, 0xFF8A2A0A);
            float w1 = (float) Math.sin(time * 2.4f + hz.x) * 0.08f;
            rect(cv, hz.x, hz.y, hz.w, 0.55f + w1, 0xFFFF5A1C);
            rect(cv, hz.x, hz.y, hz.w, 0.24f, 0xFFFF9F1C);
            for (float bx = hz.x + 0.5f; bx < hz.x + hz.w - 0.4f; bx += 1.7f) {
                float bub = (float) Math.abs(Math.sin(time * 1.8f + bx * 2.3f));
                rect(cv, bx, hz.y - 0.28f * bub, 0.5f, 0.28f * bub + 0.1f, 0xFFFFD23F);
            }
            rect(cv, hz.x - 0.25f, hz.y - 0.3f, 0.3f, 1.8f, 0xFF5A4632);
            rect(cv, hz.x + hz.w - 0.05f, hz.y - 0.3f, 0.3f, 1.8f, 0xFF5A4632);
        } else if (hz.kind == 1) {    // fire vent
            rect(cv, hz.x + 0.2f, hz.y - 0.8f, 1.6f, 0.8f, 0xFF6E7A88);
            rect(cv, hz.x, hz.y - 1.05f, 2f, 0.3f, 0xFF39424C);
            rect(cv, hz.x + 0.55f, hz.y - 0.55f, 0.9f, 0.3f, 0xFFFF5A1C);
            if (ventWarning(hz)) {
                rect(cv, hz.x + 0.7f, hz.y - 1.7f, 0.6f, 0.5f, 0xCCFF9F1C);   // warning puff
            }
            if (ventFlaming(hz)) {
                float fl = 3.4f + (float) Math.sin(time * 23 + hz.x) * 0.35f;
                rect(cv, hz.x + 0.25f, hz.y - 1f - fl, 1.5f, fl, 0xFFFF5A1C);
                rect(cv, hz.x + 0.55f, hz.y - 1f - fl * 0.72f, 0.9f, fl * 0.72f, 0xFFFF9F1C);
                rect(cv, hz.x + 0.8f, hz.y - 1f - fl * 0.42f, 0.4f, fl * 0.42f, 0xFFFFD23F);
            }
        } else if (hz.kind == 2) {    // saw on a track
            rect(cv, hz.x, hz.y - 0.35f, hz.w + 3, 0.3f, 0xFF8A93A5);
            rect(cv, hz.x + 0.2f, hz.y - 0.9f, 0.35f, 0.6f, 0xFF5A6272);
            rect(cv, hz.x + hz.w + 2.45f, hz.y - 0.9f, 0.35f, 0.6f, 0xFF5A6272);
            float sx = sawCenterX(hz), sy = hz.y - 1.45f;
            p.setColor(0xFFB9C4CE); p.setStyle(Paint.Style.FILL);
            cv.drawCircle(sx * C, sy * C, 1.35f * C, p);
            p.setColor(0xFFE8EEF5);
            float a0 = time * 9f;
            for (int k = 0; k < 8; k++) {
                float a = a0 + k * (float) Math.PI / 4f;
                float tx = sx + (float) Math.cos(a) * 1.45f, ty = sy + (float) Math.sin(a) * 1.45f;
                rect(cv, tx - 0.26f, ty - 0.26f, 0.52f, 0.52f, 0xFFE8EEF5);
            }
            p.setColor(0xFF39424C);
            cv.drawCircle(sx * C, sy * C, 0.42f * C, p);
        }
    }
    void drawCoinAt(Canvas cv, float cx, float cy) {
        float bob = (float) Math.sin(time * 2.6f + cx * 1.3f) * 0.22f;
        float sq = Math.abs((float) Math.sin(time * 3.2f + cx));
        float wdt = 0.45f + sq * 0.75f;
        rect(cv, cx - wdt / 2, cy - 0.75f + bob, wdt, 1.5f, 0xFFFFD23F);
        rect(cv, cx - wdt / 4, cy - 0.5f + bob, wdt / 2, 1f, 0xFFFFE97A);
    }
    void drawFlagAt(Canvas cv, float fx, float fy) {
        rect(cv, fx, fy - 11, 0.45f, 11, 0xFFD8DEE8);
        rect(cv, fx - 0.8f, fy - 11.6f, 2f, 1.2f, 0xFFFFD23F);
        float wv = (float) Math.sin(time * 5) * 0.3f;
        rect(cv, fx + 0.45f, fy - 11, 3.6f, 1.1f, 0xFF2EC4B6);
        rect(cv, fx + 0.45f, fy - 9.9f, 3.2f + wv, 1.1f, 0xFF2EC4B6);
        rect(cv, fx + 0.45f, fy - 8.8f, 2.6f, 1f, 0xFF2EC4B6);
        rect(cv, fx + 1.1f, fy - 10.3f, 0.8f, 0.8f, 0xFFFFD23F);
        rect(cv, fx - 1.4f, fy - 1.1f, 3.2f, 1.1f, 0xFF5A6272);
    }
    void drawStartMarker(Canvas cv, float sx, float sy) {
        float bob = (float) Math.sin(time * 2.4f) * 0.18f;
        rect(cv, sx - 1.6f, sy - 0.3f, 3.2f, 0.3f, 0xFF2EC4B6);
        drawHero(cv, sx, sy - bob, true, 0);
        text(cv, "START", sx, sy - 5.9f, 0.95f, 0xFF2EC4B6, Paint.Align.CENTER);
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
    void drawIconSpot(Canvas cv, IconSpot s) {
        float bob = (float) Math.sin(time * 2.2f + s.x * 1.7f) * 0.35f;
        float size = 4.3f;
        float ix = s.x - size / 2f, iy = s.y + bob - size - 0.55f;
        p.setColor(0x55FFD23F); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF((s.x - 2.5f) * C, (s.y - 0.5f) * C, (s.x + 2.5f) * C, (s.y + 0.3f) * C), p);
        if (s.app.icon != null) {
            cv.drawBitmap(s.app.icon, null, new RectF(ix * C, iy * C, (ix + size) * C, (iy + size) * C), null);
        } else {
            rect(cv, ix, iy, size, size, 0xFF2EC4B6);
        }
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

    /** Small rotating brass gear (decorative), centre/radius in cells. */
    void drawGear(Canvas cv, float cx, float cy, float r, float ang) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB8860B);
        cv.drawCircle(cx * C, cy * C, r * C, p);
        for (int k = 0; k < 6; k++) {
            float a = ang + k * (float) Math.PI / 3f;
            float tx = cx + (float) Math.cos(a) * r * 1.08f, ty = cy + (float) Math.sin(a) * r * 1.08f;
            rect(cv, tx - r * 0.22f, ty - r * 0.22f, r * 0.44f, r * 0.44f, 0xFFB8860B);
        }
        p.setColor(0xFF6E4F06);
        cv.drawCircle(cx * C, cy * C, r * 0.55f * C, p);
        p.setColor(0xFFFFD23F);
        cv.drawCircle(cx * C, cy * C, r * 0.2f * C, p);
    }

    /** Zone-themed decorative prop standing on surface pr.y at pr.x (v0.2 set). */
    void drawProp(Canvas cv, Prop pr, int zone) {
        float x = pr.x, y = pr.y;
        if (zone == 0) {
            if (pr.type == 0) {
                rect(cv, x, y - 1.1f, 2f, 1.1f, 0xFF2F7D3C); rect(cv, x + 0.4f, y - 1.7f, 1.2f, 0.7f, 0xFF3E9E4F);
                rect(cv, x + 0.5f, y - 1.2f, 0.3f, 0.3f, 0xFFE63946);
            } else if (pr.type == 1) {
                rect(cv, x + 0.4f, y - 1f, 0.16f, 1f, 0xFF2F7D3C);
                rect(cv, x + 0.15f, y - 1.5f, 0.65f, 0.65f, 0xFFFF6FA5); rect(cv, x + 0.32f, y - 1.33f, 0.3f, 0.3f, 0xFFFFD23F);
                rect(cv, x + 1.1f, y - 0.7f, 0.5f, 0.5f, 0xFFB388FF);
            } else if (pr.type == 2) {
                rect(cv, x + 0.4f, y - 2.4f, 0.3f, 2.4f, 0xFF7A4A22);
                rect(cv, x - 0.1f, y - 2.6f, 1.7f, 0.8f, 0xFFA9713A); rect(cv, x + 0.1f, y - 2.4f, 0.5f, 0.4f, 0xFFFFD23F);
            } else {
                rect(cv, x, y - 0.8f, 0.2f, 0.8f, 0xFF46C93C); rect(cv, x + 0.45f, y - 1.1f, 0.2f, 1.1f, 0xFF37AC2E); rect(cv, x + 0.9f, y - 0.7f, 0.2f, 0.7f, 0xFF46C93C);
            }
        } else if (zone == 1) {
            if (pr.type == 0) {
                rect(cv, x + 0.3f, y - 1.8f, 0.55f, 1.8f, 0xFF37E0C8); rect(cv, x + 0.95f, y - 1.2f, 0.45f, 1.2f, 0xFF1FA08C);
                rect(cv, x + 0.42f, y - 1.8f, 0.3f, 0.5f, 0xFFBFFFF2);
            } else if (pr.type == 1) {
                rect(cv, x + 0.55f, y - 0.8f, 0.35f, 0.8f, 0xFFD8DEE8);
                rect(cv, x, y - 1.5f, 1.45f, 0.75f, 0xFF2EC4B6); rect(cv, x + 0.3f, y - 1.3f, 0.3f, 0.3f, 0xFFBFFFF2);
            } else if (pr.type == 2) {
                rect(cv, x + 0.3f, y - 1.7f, 0.7f, 1.7f, 0xFFB06A32); rect(cv, x + 0.1f, y - 1.85f, 1.1f, 0.3f, 0xFFD08A4A);
            } else {
                rect(cv, x, y - 0.8f, 1.7f, 0.8f, 0xFF4A4460); rect(cv, x + 0.3f, y - 1.2f, 1f, 0.45f, 0xFF5A5470);
            }
        } else if (zone == 2) {
            if (pr.type == 0) {
                rect(cv, x, y - 0.9f, 2f, 0.9f, 0xEFFFFFFF); rect(cv, x + 0.5f, y - 1.4f, 1.1f, 0.6f, 0xEFFFFFFF);
            } else if (pr.type == 1) {
                for (int i = 0; i < 3; i++) rect(cv, x + 0.2f, y - 0.6f - i * 0.55f, 1.3f, 0.34f, i % 2 == 0 ? 0xFFD08A4A : 0xFFB06A32);
                rect(cv, x + 0.7f, y - 2.4f, 0.3f, 0.4f, 0xFFFFD23F);
            } else if (pr.type == 2) {
                rect(cv, x + 0.2f, y - 3f, 0.22f, 3f, 0xFF8A93A5);
                float wv = (float) Math.sin(time * 4 + pr.ph) * 0.25f;
                rect(cv, x + 0.42f, y - 3f, 1.5f + wv, 0.8f, 0xFFFF9F1C); rect(cv, x + 0.42f, y - 2.2f, 1.2f + wv, 0.6f, 0xFFFF9F1C);
            } else {
                rect(cv, x + 0.3f, y - 0.8f, 1.4f, 0.8f, 0xEFFFFFFF);
                rect(cv, x + 0.8f, y - 1.7f, 0.22f, 0.7f, 0xFFFFD23F); rect(cv, x + 0.59f, y - 1.49f, 0.64f, 0.22f, 0xFFFFD23F);
            }
        } else if (zone == 3) {
            if (pr.type == 0) {
                drawGear(cv, x + 1f, y - 1.05f, 1.05f, time * 0.7f + pr.ph);
                rect(cv, x + 0.85f, y - 0.35f, 0.3f, 0.35f, 0xFF5A4632);
            } else if (pr.type == 1) {
                float bob = (float) Math.sin(time * 2.2f + pr.ph) * 0.18f;
                rect(cv, x + 0.25f, y - 1.2f, 1.1f, 1.2f, 0xFF6E7A88);
                rect(cv, x + 0.55f, y - 2.3f - bob, 0.5f, 1.2f + bob, 0xFFB9C4CE);
                rect(cv, x + 0.4f, y - 2.5f - bob, 0.8f, 0.25f, 0xFFD08A4A);
            } else if (pr.type == 2) {
                rect(cv, x + 0.6f, y - 1.1f, 0.25f, 1.1f, 0xFFB06A32);
                drawGear(cv, x + 0.72f, y - 1.45f, 0.55f, time * 1.4f + pr.ph);
            } else {
                rect(cv, x + 0.15f, y - 1.7f, 1.3f, 1.7f, 0xFF7A4A22);
                rect(cv, x + 0.15f, y - 1.35f, 1.3f, 0.22f, 0xFF4E3010); rect(cv, x + 0.15f, y - 0.5f, 1.3f, 0.22f, 0xFF4E3010);
            }
        } else {
            if (pr.type == 0) {
                rect(cv, x + 0.7f, y - 3.2f, 0.2f, 3.2f, 0xFF8A93A5);
                float wv = (float) Math.sin(time * 3 + pr.ph) * 0.15f;
                rect(cv, x + 0.25f + wv, y - 3.1f, 1.1f, 1.9f, 0xFF7A2E8A); rect(cv, x + 0.55f + wv, y - 2.6f, 0.5f, 0.5f, 0xFFFFD23F);
            } else if (pr.type == 1) {
                rect(cv, x + 0.6f, y - 1.6f, 0.25f, 1.6f, 0xFF7A4A22);
                float fl = 0.55f + 0.18f * (float) Math.sin(time * 11 + pr.ph * 3);
                rect(cv, x + 0.45f, y - 1.6f - fl, 0.55f, fl, 0xFFFF8C3A); rect(cv, x + 0.57f, y - 1.6f - fl * 0.6f, 0.3f, fl * 0.6f, 0xFFFFD23F);
            } else if (pr.type == 2) {
                rect(cv, x + 0.35f, y - 1.9f, 0.6f, 1.9f, 0xFF8FD8FF); rect(cv, x + 0.5f, y - 1.9f, 0.28f, 0.6f, 0xFFEAF7FF);
                rect(cv, x + 1.05f, y - 1.1f, 0.4f, 1.1f, 0xFF5AA8E8);
            } else {
                rect(cv, x + 0.2f, y - 1.8f, 1.2f, 1.8f, 0xFF4A4468); rect(cv, x, y - 2.05f, 1.6f, 0.3f, 0xFF5E5880); rect(cv, x + 0.05f, y - 0.3f, 1.5f, 0.3f, 0xFF3A3654);
            }
        }
    }

    // ================= ENEMY DRAWING =================
    void drawEnemy(Canvas cv, Enemy e) {
        if (e.state == 5) return;
        float feet = e.feetY(time);
        if (e.kind == EK_BOT) { drawBot(cv, e, feet); return; }
        if (e.state == 1 || e.state == 2) { drawTurtle(cv, e.x, e.surfY, e.dir, e.state, e.legPh); return; }
        // turtle-family body
        float drawFeet = e.kind == EK_HOPPER ? e.hopY : feet;
        drawTurtle(cv, e.x, drawFeet, e.dir, 0, e.legPh);
        float cx = e.x + 2.2f, top = drawFeet - 3.9f;
        if (e.kind == EK_SPIKY) {
            // steel spikes on the shell — this one must NOT be stomped
            for (int i = 0; i < 4; i++) {
                float sx = e.x + 0.7f + i * 0.95f;
                rect(cv, sx, top + 0.55f, 0.6f, 0.5f, 0xFFB9C4CE);
                rect(cv, sx + 0.16f, top + 0.1f, 0.28f, 0.48f, 0xFFE8EEF5);
            }
        } else if (e.kind == EK_SPEEDER) {
            // speed streaks
            float bx = e.dir > 0 ? e.x - 1.6f : e.x + 4.6f;
            rect(cv, bx, drawFeet - 2.6f, 1.3f, 0.3f, 0xAAFFFFFF);
            rect(cv, bx + (e.dir > 0 ? -0.5f : 0.5f), drawFeet - 1.7f, 1.7f, 0.3f, 0x77FFFFFF);
        } else if (e.kind == EK_WINGED) {
            float flap = (float) Math.sin(time * 14 + e.phase) * 0.55f;
            rect(cv, e.x - 0.9f, drawFeet - 3.3f - flap, 1.5f, 0.55f, 0xFFF4F9FF);
            rect(cv, e.x + 3.8f, drawFeet - 3.3f - flap, 1.5f, 0.55f, 0xFFF4F9FF);
            rect(cv, e.x + 0.2f, drawFeet - 3.9f - flap * 0.5f, 0.9f, 0.4f, 0xFFC9D9EE);
            rect(cv, e.x + 3.3f, drawFeet - 3.9f - flap * 0.5f, 0.9f, 0.4f, 0xFFC9D9EE);
        } else if (e.kind == EK_CHARGER) {
            // angry brow + dust when dashing
            rect(cv, cx + (e.dir > 0 ? 0.4f : -1.1f), top + 0.9f, 0.7f, 0.28f, 0xFFE63946);
            if (e.state == 6) {
                float bx = e.dir > 0 ? e.x - 1.8f : e.x + 4.6f;
                rect(cv, bx, drawFeet - 1.2f, 1.5f, 0.35f, 0xAAFFFFFF);
                rect(cv, bx, drawFeet - 2.2f, 1.1f, 0.35f, 0x77FFFFFF);
            }
        }
    }
    /** Gear-Bot: code-drawn in the house pixel style. Walks, pauses with spikes out,
     *  powers down when stomped while moving. */
    void drawBot(Canvas cv, Enemy e, float feet) {
        float x = e.x, top = feet - 3.6f;
        boolean down = e.state == 4, spikes = e.state == 3;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        cv.drawOval(new RectF(x * C, (feet - 0.3f) * C, (x + 4.4f) * C, (feet + 0.25f) * C), p);
        int body = down ? 0xFF4A5058 : 0xFF8A93A5;
        int dark = down ? 0xFF33373D : 0xFF5A6272;
        float tilt = down ? 0.5f : 0f;
        // legs (walk cycle)
        if (!down) {
            float lp = (float) Math.sin(e.legPh * 2f) * 0.3f;
            rect(cv, x + 0.9f, feet - 0.8f, 0.7f, 0.8f, dark);
            rect(cv, x + 2.8f - lp * 0.4f, feet - 0.8f, 0.7f, 0.8f, dark);
        }
        // body
        rect(cv, x + 0.5f, top + tilt, 3.4f, 2.8f - tilt, body);
        rect(cv, x + 0.5f, top + tilt, 3.4f, 0.5f, down ? dark : 0xFFB9C4CE);
        // eye visor
        rect(cv, x + 1.1f, top + 0.8f + tilt, 2.2f, 0.7f, 0xFF10141C);
        int eye = down ? 0xFF39424C : spikes ? 0xFFE63946 : 0xFF2EC4B6;
        float ex = x + 2.2f + (down ? 0 : e.dir * 0.45f);
        rect(cv, ex - 0.3f, top + 0.97f + tilt, 0.6f, 0.36f, eye);
        // chest gear (spins while walking)
        drawGear(cv, x + 2.2f, top + 2.15f + tilt, 0.52f, down ? 0.4f : time * 4f);
        // antenna
        rect(cv, x + 2.05f, top - 0.55f + tilt, 0.3f, 0.6f, dark);
        rect(cv, x + 1.9f, top - 0.85f + tilt, 0.6f, 0.35f, down ? 0xFF39424C : 0xFFFFD23F);
        if (spikes) {
            for (int i = 0; i < 3; i++) {
                float sx = x + 0.9f + i * 1.05f;
                rect(cv, sx, top - 0.35f, 0.55f, 0.4f, 0xFFB9C4CE);
                rect(cv, sx + 0.15f, top - 0.72f, 0.25f, 0.4f, 0xFFE8EEF5);
            }
        }
        if (down) text(cv, "Z", x + 4.3f, top - 0.6f + (float) Math.sin(time * 2) * 0.2f, 1.1f, 0xFF9FD8FF, Paint.Align.CENTER);
    }

    // ================= HUD =================
    void drawHUD(Canvas cv) {
        rect(cv, 0, 0, COLS, 4.7f, 0xD9101018);
        rect(cv, 0, 4.7f, COLS, 0.3f, 0xFFFFD23F);
        int zone = curLevel / 4 + 1, lvl = curLevel % 4 + 1;
        text(cv, "WORLD " + zone + "-" + lvl, 1.2f, 2f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        text(cv, LEVELS[curLevel].name.toUpperCase(Locale.US), 1.2f, 4.05f, 1.05f, 0xFF9FD8FF, Paint.Align.LEFT);
        rect(cv, COLS * 0.40f, 1.05f, 0.95f, 0.95f, 0xFFFFD23F);
        rect(cv, COLS * 0.40f + 0.18f, 1.23f, 0.59f, 0.59f, 0xFFFFE97A);
        text(cv, "x " + coins, COLS * 0.40f + 1.25f, 2f, 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        text(cv, "SCORE", COLS * 0.60f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, battery < 0 ? "--%" : battery + "%", COLS * 0.60f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        String clk = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        text(cv, "TIME", COLS * 0.76f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, clk, COLS * 0.76f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        for (int i = 0; i < 3; i++) drawHeart(cv, COLS - 4.6f + i * 1.55f, 2.6f, i < hearts);
        // v0.4 progress bar: hero position through the level, flag at the end
        float pbW = W * 0.92f, pbX = W * 0.04f, pbY = C * 5.35f, pbH = C * 0.55f;
        rectPx(cv, pbX - 2, pbY - 2, pbW + 4, pbH + 4, 0xD9101018);
        rectPx(cv, pbX, pbY, pbW, pbH, 0xFF232A3A);
        float frac = worldW > 0 ? Math.max(0, Math.min(1f, hx / worldW)) : 0;
        rectPx(cv, pbX, pbY, pbW * frac, pbH, 0xFF2EC4B6);
        for (int sIdx = 1; sIdx < 5; sIdx++) rectPx(cv, pbX + pbW * sIdx / 5f - 1, pbY, 2, pbH, 0xFF9FB6D8);
        float dotX = pbX + pbW * frac;
        rectPx(cv, dotX - 3, pbY - 3, 6, pbH + 6, 0xFFFFFFFF);
        rectPx(cv, pbX + pbW - C * 0.55f, pbY - C * 0.85f, C * 0.28f, C * 0.85f, 0xFFD8DEE8);
        rectPx(cv, pbX + pbW - C * 0.27f, pbY - C * 0.85f, C * 0.85f, C * 0.5f, 0xFFFFD23F);
    }
    void drawHeart(Canvas cv, float x, float y, boolean filled) {
        int col = filled ? 0xFFE63946 : 0xFF3A3F4A;
        rect(cv, x, y - 1f, 0.55f, 0.55f, col); rect(cv, x + 0.65f, y - 1f, 0.55f, 0.55f, col);
        rect(cv, x - 0.1f, y - 0.45f, 1.4f, 0.55f, col);
        rect(cv, x + 0.1f, y + 0.1f, 1f, 0.5f, col);
        rect(cv, x + 0.35f, y + 0.6f, 0.5f, 0.45f, col);
        if (filled) rect(cv, x + 0.08f, y - 0.85f, 0.3f, 0.3f, 0xFFFF9AA5);
    }

    // ================= EDITOR DRAWING =================
    /** Draw any single object standalone (tray previews + drag ghost). */
    void drawObjStandalone(Canvas cv, LObj o) {
        LevelDef d = LEVELS[editLevel];
        int zone = editLevel / 4;
        switch (o.type) {
            case O_PLAT: case O_MOVING: case O_CONVEYOR: {
                Plat pl = new Plat(); pl.x = o.x; pl.y = o.y; pl.w = o.w;
                pl.style = o.type == O_PLAT ? o.variant : 2;
                if (o.type == O_CONVEYOR) { pl.dyn = 3; pl.convDir = o.variant == 1 ? -1 : 1; }
                drawPlatform(cv, pl, d);
                if (o.type == O_CONVEYOR) drawConveyorArrows(cv, pl);
                break;
            }
            case O_STAIRS: drawStairs(cv, o, d); break;
            case O_SLOPE: drawSlope(cv, o, d); break;
            case O_NEXUS: { Block b = new Block(); b.x = o.x; b.y = o.y; drawBlock(cv, b); break; }
            case O_SOLID: drawSolid(cv, o.x, o.y); break;
            case O_SPRING: drawSpring(cv, o.x, o.y, 0); break;
            case O_SPIKES: case O_VENT: case O_SAW: case O_LAVA: {
                Haz hz = new Haz();
                hz.kind = o.type == O_SPIKES ? 0 : o.type == O_VENT ? 1 : o.type == O_SAW ? 2 : 3;
                hz.x = o.x; hz.y = o.y; hz.w = o.type == O_SAW ? (o.variant == 1 ? 12 : 6) : o.w;
                drawHazard(cv, hz, d);
                break;
            }
            case O_ENEMY: {
                Enemy e = new Enemy();
                e.kind = Math.max(0, Math.min(6, o.variant));
                e.x = o.x; e.surfY = o.y; e.hopY = o.y; e.dir = 1; e.legPh = time * 6; e.phase = o.x;
                drawEnemy(cv, e);
                break;
            }
            case O_DECOR: { Prop pr = new Prop(); pr.x = o.x; pr.y = o.y; pr.type = o.variant; pr.ph = o.x; drawProp(cv, pr, zone); break; }
            case O_APP: {
                AppEntry a = dragApp != null ? dragApp : armedApp;
                if (a != null) { IconSpot s = new IconSpot(); s.app = a; s.x = o.x; s.y = o.y; drawIconSpot(cv, s); }
                break;
            }
            case O_FLAG: drawFlagAt(cv, o.x, o.y); break;
            case O_START: drawStartMarker(cv, o.x, o.y); break;
            case O_COIN: drawCoinAt(cv, o.x, o.y); break;
        }
    }

    void drawEditor(Canvas cv) {
        trayAnim += ((trayOpen ? 1f : 0f) - trayAnim) * 0.22f;
        // v0.4: the edited level lives in the same viewport rect as play mode;
        // the tray/toolbars get the reserved deck space below, never the level.
        cv.save();
        cv.clipRect(0, 0, W, viewH);
        drawScene(cv, true);
        // half-cell grid overlay
        p.setColor(0x14FFFFFF); p.setStyle(Paint.Style.FILL);
        for (float gx = 0; gx <= COLS; gx += 2) rectPx(cv, gx * C, 0, 1, viewH, 0x14FFFFFF);
        for (float gy = 6; gy <= rows; gy += 2) rectPx(cv, 0, gy * C, W, 1, 0x10FFFFFF);
        // selection + toolbar
        if (edSel >= 0 && edSel < edObjs.size()) {
            LObj sel = edObjs.get(edSel);
            float[] b = bboxOf(sel);
            float pulse = 0.5f + 0.5f * (float) Math.sin(time * 5);
            p.setColor(Color.argb(140 + (int) (100 * pulse), 255, 210, 63));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
            cv.drawRect((b[0] - 0.3f) * C, (b[1] - 0.3f) * C, (b[0] + b[2] + 0.3f) * C, (b[1] + b[3] + 0.3f) * C, p);
            p.setStyle(Paint.Style.FILL);
            drawToolbar(cv, sel, b);
        }
        // drag ghost: snap highlight + the object itself at the snapped position
        if ((dragMode == 1 && dragLib != null && dragMoved) || (dragMode == 3 && dragApp != null && dragMoved)) {
            LObj ghost = dragMode == 3
                    ? new LObj(O_APP, snap(dragPx / C), snap(dragPy / C))
                    : objFromLib(dragLib, dragPx / C, dragPy / C);
            if (dragMode == 3) { ghost.pkg = dragApp.pkg; ghost.cls = dragApp.cls; }
            float[] gb = bboxOf(ghost);
            rect(cv, gb[0], gb[1], gb[2], gb[3], 0x382EC4B6);
            p.setColor(0xFF2EC4B6); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
            cv.drawRect(gb[0] * C, gb[1] * C, (gb[0] + gb[2]) * C, (gb[1] + gb[3]) * C, p);
            p.setStyle(Paint.Style.FILL);
            // lift shadow
            p.setColor(0x38000000);
            cv.drawOval(new RectF(gb[0] * C, (gb[1] + gb[3] - 0.3f) * C, (gb[0] + gb[2]) * C, (gb[1] + gb[3] + 0.3f) * C), p);
            drawObjStandalone(cv, ghost);
        }
        if (armedLib != null || armedApp != null) {
            String nm = armedApp != null ? armedApp.label.toUpperCase(Locale.US) : armedLib.name;
            text(cv, nm + " ARMED - TAP LEVEL TO PLACE, TAP TRAY ITEM TO CANCEL", COLS / 2f, 6.4f, 1.05f, 0xFFFFD23F, Paint.Align.CENTER);
        }
        cv.restore();
        // reserved builder deck space (tray + handle live here, below the level)
        rectPx(cv, 0, viewH, W, H - viewH, 0xFF14181F);
        rectPx(cv, 0, viewH, W, 4, 0xFF2EC4B6);
        drawEditorTopBar(cv);
        drawTray(cv);
        if (modal != null) drawModal(cv);
    }

    void drawToolbar(Canvas cv, LObj sel, float[] b) {
        float bw = C * 4.6f, bh = C * 2.5f, gap = C * 0.55f;
        int n = resizable(sel) ? 6 : 4;
        float total = n * bw + (n - 1) * gap;
        float x0 = Math.max(4, Math.min(W - total - 4, (b[0] + b[2] / 2f) * C - total / 2f));
        float y0 = Math.max(C * 5.2f, (b[1] - 0.6f) * C - bh);
        RectF[] rects = {tbDel, tbFlip, tbVar, tbDup, tbWm, tbWp};
        String[] labels = {"DEL", "FLIP", "VAR", "DUP", "W-", "W+"};
        int[] cols = {0xFFE63946, 0xFF2EC4B6, 0xFFFF9F1C, 0xFF46C93C, 0xFF79839A, 0xFF79839A};
        float pop = 1f;
        for (int i = 0; i < n; i++) {
            if (i == 2 && !hasVariant(sel)) { rects[i].set(0, 0, 0, 0); continue; }
            pixelButton(cv, rects[i], x0 + i * (bw + gap), y0, bw, bh * pop, labels[i], cols[i], 0xFFFFFFFF);
        }
        if (!resizable(sel)) { tbWm.set(0, 0, 0, 0); tbWp.set(0, 0, 0, 0); }
    }

    void drawEditorTopBar(Canvas cv) {
        rect(cv, 0, 0, COLS, 4.7f, 0xE6101018);
        rect(cv, 0, 4.7f, COLS, 0.3f, 0xFF2EC4B6);
        float bh = C * 3.1f, by = C * 0.8f;
        pixelButton(cv, edBtnPrev, C * 0.7f, by, C * 3.4f, bh, "<", 0xFF39424C, 0xFFFFFFFF);
        String title = (editLevel + 1) + " " + LEVELS[editLevel].name.toUpperCase(Locale.US) + (customSet.contains(editLevel) ? " *" : "");
        tp.setTextSize(C * 1.28f);
        textPx(cv, title, C * 4.6f, by + bh * 0.68f, C * 1.28f, 0xFFFFFFFF, Paint.Align.LEFT);
        pixelButton(cv, edBtnNext, C * 4.6f + tp.measureText(title) + C * 0.7f, by, C * 3.4f, bh, ">", 0xFF39424C, 0xFFFFFFFF);
        float bw = C * 6.4f;
        pixelButton(cv, edBtnExit, W - bw - C * 0.6f, by, bw, bh, "EXIT", 0xFF5A6272, 0xFFFFFFFF);
        pixelButton(cv, edBtnReset, W - bw * 2 - C * 1.2f, by, bw, bh, "RESET", 0xFFE63946, 0xFFFFFFFF);
        pixelButton(cv, edBtnTest, W - bw * 3 - C * 1.8f, by, bw, bh, "TEST", 0xFF46C93C, 0xFF062A28);
        pixelButton(cv, edBtnSave, W - bw * 4 - C * 2.4f, by, bw, bh, edDirty ? "SAVE*" : "SAVE", 0xFFFF9F1C, 0xFF331D00);
        pixelButton(cv, edBtnUndo, W - bw * 5 - C * 3.0f, by, bw, bh, "UNDO", 0xFF2EC4B6, 0xFF062A28);
    }

    void drawTray(Canvas cv) {
        float tt = trayTop();
        float th = trayH();
        // collapse handle
        rectPx(cv, 0, tt - C * 1.1f, W, C * 1.1f, 0xD9101018);
        rectPx(cv, W / 2f - C * 2.2f, tt - C * 0.75f, C * 4.4f, C * 0.38f, 0xFF2EC4B6);
        textPx(cv, trayOpen ? "OBJECT LIBRARY - DRAG OUT OR TAP TO ARM" : "LIBRARY", C * 0.8f, tt - C * 0.28f, C * 0.92f, 0xFF9FD8FF, Paint.Align.LEFT);
        textPx(cv, trayOpen ? "HIDE" : "SHOW", W - C * 0.8f, tt - C * 0.28f, C * 0.92f, 0xFF9FD8FF, Paint.Align.RIGHT);
        if (trayAnim < 0.05f) return;
        rectPx(cv, 0, tt, W, th, 0xE6101018);
        rectPx(cv, 0, tt, W, 3, 0xFF2EC4B6);
        // tabs
        float tabW = W / 7f;
        for (int i = 0; i < 7; i++) {
            boolean on = i == edCat;
            rectPx(cv, i * tabW + 2, tt + 3, tabW - 4, tabH() - 5, on ? 0xFF2EC4B6 : 0xFF232A3A);
            textPx(cv, CAT_NAMES[i], i * tabW + tabW / 2f, tt + tabH() * 0.72f, Math.min(C * 1.02f, tabW * 0.16f), on ? 0xFF062A28 : 0xFF9FB6D8, Paint.Align.CENTER);
        }
        float stripY = tt + tabH() + C * 0.4f;
        float box = itemBox();
        if (edCat == CAT_APPS) {
            float cellW = W / 5f, cellH = (th - tabH() - C * 0.6f) / 2f;
            cv.save();
            cv.clipRect(0, stripY, W, tt + th);
            for (int i = 0; i < apps.size(); i++) {
                int colI = i / 2, rowI = i % 2;
                float ax = colI * cellW - appTrayScroll, ay = stripY + rowI * cellH;
                if (ax + cellW < 0 || ax > W) continue;
                AppEntry a = apps.get(i);
                boolean armed = armedApp == a;
                if (armed) rectPx(cv, ax + 3, ay + 3, cellW - 6, cellH - 6, 0x5539E75F);
                float isz = cellH * 0.52f;
                if (a.icon != null) cv.drawBitmap(a.icon, null, new RectF(ax + (cellW - isz) / 2, ay + 3, ax + (cellW + isz) / 2, ay + 3 + isz), null);
                String lbl = a.label.length() > 10 ? a.label.substring(0, 10) : a.label;
                textPx(cv, lbl, ax + cellW / 2, ay + cellH - 4, C * 0.82f, 0xFFFFFFFF, Paint.Align.CENTER);
            }
            cv.restore();
            if (apps.isEmpty()) textPx(cv, "NO APPS FOUND", W / 2f, stripY + cellH, C * 1.1f, 0xFF9FB6D8, Paint.Align.CENTER);
            return;
        }
        List<LibItem> items = libFor(edCat);
        float gap = C * 0.8f;
        float ix = C * 0.7f - trayScroll;
        cv.save();
        cv.clipRect(0, stripY - C * 0.2f, W, tt + th);
        for (int i = 0; i < items.size(); i++) {
            LibItem it = items.get(i);
            if (ix + box >= -4 && ix <= W + 4) {
                boolean armed = armedLib == it;
                rectPx(cv, ix, stripY, box, box, armed ? 0xFF1E5A4C : 0xFF1A2130);
                if (armed) { p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3); cv.drawRect(ix, stripY, ix + box, stripY + box, p); p.setStyle(Paint.Style.FILL); }
                float bob = (float) Math.sin(time * 3 + i * 0.9f) * C * 0.08f;
                drawPreview(cv, it, ix, stripY + bob, box);
                String nm = it.name.length() > 12 ? it.name.substring(0, 12) : it.name;
                textPx(cv, nm, ix + box / 2f, stripY + box + C * 1.05f, C * 0.78f, 0xFFDFF3FF, Paint.Align.CENTER);
            }
            ix += box + gap;
        }
        cv.restore();
        // clamp scroll
        float totalW = items.size() * (box + gap) + C * 1.4f;
        float maxS = Math.max(0, totalW - W);
        if (trayScroll > maxS) trayScroll = maxS;
    }

    /** Live animated mini-preview: the real renderer, scaled into the tray box. */
    void drawPreview(Canvas cv, LibItem it, float bx, float by, float box) {
        LObj temp = new LObj(it.type, 0, 6);
        temp.variant = it.variant; temp.w = it.w;
        if (it.type == O_NEXUS || it.type == O_SOLID) temp.y = 3;
        if (it.type == O_COIN) { temp.x = 1; temp.y = 5; }
        float[] bb = bboxOf(temp);
        float fit = Math.max(bb[2], bb[3]) + 1.2f;
        float s = (box * 0.92f) / (fit * C);
        cv.save();
        cv.clipRect(bx, by, bx + box, by + box);
        cv.translate(bx + box / 2f, by + box / 2f);
        cv.scale(s, s);
        cv.translate(-(bb[0] + bb[2] / 2f) * C, -(bb[1] + bb[3] / 2f) * C);
        drawObjStandalone(cv, temp);
        cv.restore();
    }

    void drawModal(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xA6000000);
        float pw = W * 0.84f, ph = C * 11f, px = (W - pw) / 2f, py = H * 0.34f;
        rectPx(cv, px + 5, py + 6, pw, ph, 0xFF000000);
        rectPx(cv, px, py, pw, ph, 0xFF141C2E);
        rectPx(cv, px, py, pw, 5, 0xFFFFD23F);
        boolean isExit = "exit".equals(modal);
        textPx(cv, isExit ? "UNSAVED CHANGES" : "RESET LEVEL?", W / 2f, py + C * 2.6f, C * 1.7f, 0xFFFFFFFF, Paint.Align.CENTER);
        textPx(cv, isExit ? "SAVE BEFORE LEAVING THE BUILDER?" : "RESTORE THE SEEDED DEFAULT LAYOUT?", W / 2f, py + C * 4.4f, C * 1.0f, 0xFF9FB6D8, Paint.Align.CENTER);
        float bw = pw * 0.28f, bh = C * 3.2f, byy = py + ph - bh - C * 1.1f;
        pixelButton(cv, mBtn1, px + pw * 0.04f, byy, bw, bh, isExit ? "SAVE+EXIT" : "RESET", 0xFFE63946, 0xFFFFFFFF);
        if (isExit) pixelButton(cv, mBtn2, px + pw * 0.36f, byy, bw, bh, "DISCARD", 0xFF5A6272, 0xFFFFFFFF);
        else mBtn2.set(0, 0, 0, 0);
        pixelButton(cv, mBtn3, px + pw * 0.68f, byy, bw, bh, "CANCEL", 0xFF2EC4B6, 0xFF062A28);
    }

    // ================= APPS OVERLAY =================
    void drawApps(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xF20B1030);
        bigTitle(cv, "ALL APPS", COLS / 2f, 3.6f, 2.6f, 0xFF2EC4B6, 0xFF0B4F47);
        text(cv, "TAP AN ICON TO OPEN IT", COLS / 2f, 5.6f, 1.05f, 0xFF9FB6D8, Paint.Align.CENTER);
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
