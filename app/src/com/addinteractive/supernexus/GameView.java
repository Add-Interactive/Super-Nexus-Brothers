package com.addinteractive.supernexus;

import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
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
import android.os.Build;
import android.provider.Settings;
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
 * Mata Bros v1.0 (was Super Nexus Brothers through v0.99) — one Canvas view, four screens (LOAD / MAP / LEVEL / EDIT).
 * v0.6.1: TEASER ROTATION — the intro cinematic and the map attract mode no
 * longer loop one level: they rotate through all 20 worlds as a teaser
 * (locked levels included, demo rules throughout), opening with the LAST
 * levels first (20, 19, 18, 17, 16) and then shuffled passes with no
 * immediate repeat, switching every ~60s or on a clear / 3 AI fails, with a
 * dip-to-dark cross-fade and a TEASER caption naming the world on show.
 * v0.6: GAME START SCREEN (the old auto-advancing load screen now waits for a
 * START tap; 10s idle on it fades in an in-engine INTRO CINEMATIC behind the
 * start UI — the v0.5 AI auto-playing a seeded level, no persistence — and a
 * prominent APPS button sits next to START). ALL APPS is now an in-game
 * SELECT MENU: the live scene renders dimmed behind a translucent pixel
 * panel, apps are grouped into type sections (GAMES / SOCIAL / MUSIC & VIDEO
 * / PHOTOS / SHOPPING / TOOLS / OTHER, from ApplicationInfo.category with a
 * package-name heuristic fallback) in big spacious cells; opening it from a
 * level PAUSES the level. Plus graphics polish pass 2 (mid-ground parallax
 * silhouettes, lava embers, two-tone platform faces, pulsing icon glow,
 * animated start title, framed HUD with a Pax-head progress marker).
 * v0.5: BUILDER UI OVERHAUL (top menu inside the viewport safe area with big targets,
 * deck-based contextual buttons, a + LIBRARY button that can never be stranded, hint
 * bar, taller tabs) + WIDE BUILDER (the builder now edits the full 270-cell side-scroll
 * layout: O_GROUND runs are editable objects, pits are the gaps between them, editor
 * camera with minimap strip + pan buttons + edge auto-pan; custom JSON v2 stores
 * worldW; v1 files still load as legacy single-screen levels). POWER-UPS (Star Spark,
 * Heart Capsule, Power Berry). MARIO-STYLE TURTLE SHELLS (stomp -> shell, walk-in
 * kick, B picks up / throws, sliding shells defeat enemies, stomp stops a slide) and
 * the stomp-damage fix (impact velocity captured before the floor zeroes it). And
 * AUTO-PLAY: a heuristic AI driver plays through the same pad inputs — builder WATCH,
 * map DEMO rotation, and attract mode after ~25s idle on the map, so the home screen
 * plays itself. One-time v0.5 migration wipes level 1's old saved layout (Jeff's order).
 * v0.5.1: ENEMY GRAVITY + EDGE AWARENESS — every ground enemy and shell falls to
 * the first surface below it (air spawns drop in at level start; over a pit they
 * fall in and are gone), patrol bounds derive live from the surface underfoot,
 * walkers probe ahead and turn at edges instead of walking off, chargers brake
 * their dash at edges, hoppers pick hop lengths that stay on their surface, and
 * a surface that moves out from under an enemy drops it onto whatever is below.
 * v0.4: side-scroller engine (270-cell seeded levels, pits + crossing aids, follow
 * camera, SNES controller deck). All art is original.
 * v0.8: THE HOME SCREEN BUILD — favorite-app DOCK (deck centre + map/start bars,
 * long-press reassigns), NOTIFICATIONS in-world (listener service: unread badges
 * on icon spots + apps menu, MAIL signpost panel on the map), CALENDAR next-event
 * signpost, TIME-OF-DAY WORLD (sky blends dawn/day/dusk/night by the real clock),
 * three UI THEMES (CLASSIC / NEXUS GLOW / PAPER SUNSET) + PAX cap styles, a real
 * Android WIDGET billboard on the map (AppWidgetHost, hosted by MainActivity),
 * and a QUICK TOGGLES panel (Wi-Fi / Bluetooth / torch / DND / brightness /
 * airplane). Every integration is opt-in and fails soft: no permission, no
 * service, no widget — the game just runs as it did in v0.7.
 * v0.95: DAILY DRIVER — APP SEARCH in the SELECT menu (native EditText bridge
 * hosted by MainActivity), LONG-PRESS APP ACTIONS everywhere an app appears
 * (menu / clouds / dock — the dock long-press is now an action sheet, not the
 * bare pick mode), LIVE APP REFRESH (onResume + a PACKAGE_ADDED/REMOVED
 * receiver), tappable HUD clock/battery, a WEATHER signpost (Open-Meteo, a
 * typed city only — no location permission), swipe-up/swipe-down gestures,
 * RINGER RESPECT (sound gates itself when the phone is on silent/vibrate),
 * and a 3-card first-run ONBOARDING. Plus two v0.9 phone-test fixes: the
 * start screen renders EVERY display frame (the battery gate now throttles
 * only the world step, never the draw — that skip was the flicker), and Pax
 * gets a fine 20x28 pixel map on the start screen so he matches the cast's
 * detail instead of the coarse 10x14 code sprite.
 * v0.99: ROCK SOLID — IDLE RENDER DISCIPLINE (the draw loop stops outright
 * while the app is hidden; frozen modals settle to a 1 Hz tick; power-save
 * mode takes the deep-idle self-play tier immediately), an ALLOCATION
 * AUDIT of the hot paths (scratch rects, pooled particles, cached clock —
 * see README), a CRASH GUARD with a zero-state SAFE MODE (clock, date,
 * dock, ALL APPS, RESTART GAME) fed by both the guarded draw/touch entry
 * points and MainActivity's capped uncaught-exception relaunch, PROCESS-
 * DEATH SESSION RESTORE (map / level / editor, < 12h, restored levels
 * start fresh), and a STARTUP pass (art decode + the app-list query moved
 * behind the first frame onto a background thread).
 */
public class GameView extends View {
    // ---------- screens ----------
    static final int S_LOAD = 0, S_MAP = 1, S_LEVEL = 2, S_EDIT = 3;
    static final String BUILD_VERSION = "2.2-beta5";   // v2.2: shown in Settings + HELP > ABOUT (build.sh stamps the same string)
    int screen = S_LOAD;
    float loadT = 0f;   // v0.6: start-screen clock (was the load timer; the start screen no longer auto-advances)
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
            O_FLAG = 15, O_START = 16, O_COIN = 17,
            O_STAR = 18, O_HEART = 19, O_BERRY = 20, O_GROUND = 21,
            O_CLIMB = 22, O_CRACK = 23,
            // v1.2 (GEAR & GATES Phase A): types 24-27 join the format; the
            // custom-JSON parser clamp rises to O_SHARD. Doors/tubes/shards
            // were placeable PROPS in Phase A; v1.3 Phase B makes doors,
            // shards and chests (28) live; v1.6 Phase D makes tubes live
            // too (see TubeR); the gear gate is fully live (see gearRects).
            O_DOOR = 24, O_TUBE = 25, O_GEAR_GATE = 26, O_SHARD = 27,
            O_CHEST = 28;   // v1.3 PHASE B: reward chest (variant: 0 gear / 1 shard / 2 spark / 3 coins; rng = gear idx / shard bit / coin count)
    // v0.9 playable cast (index = prefs "char" / CAST_NAMES order)
    static final int CH_PAX = 0, CH_BOLT = 1, CH_NOVA = 2, CH_GEAR = 3, CH_VEX = 4;
    static final String[] CAST_ABIL = {
        "DOUBLE JUMP - TAP JUMP AGAIN MID-AIR",
        "HOVER JETS - HOLD JUMP WHILE FALLING - FIREPROOF",
        "WALL CLIMB - PRESS INTO WALLS - EXTRA SPEED",
        "SHELL GUARD: DOWN ON GROUND - GROUND POUND: DOWN IN AIR",
        "AIR DASH - PRESS B - DASHES THROUGH ENEMIES",
    };
    // v0.9 gate kinds (generator records these zones for the AI + face cues)
    static final int GK_DOUBLE = 0, GK_HOVER = 1, GK_DASH = 2, GK_CLIMB = 3, GK_POUND = 4;
    static final String[] GK_NAMES = {"DOUBLE JUMP", "HOVER", "DASH", "CLIMB", "POUND"};
    // v0.9 authored level design meta: required char (-1 = any), recommended
    // char (-1 = none), and the one-line design idea (mirrored in README).
    static final int[] LV_REQ = {
        -1, -1, -1, -1, -1,   CH_BOLT, -1, -1, CH_NOVA, -1,
        -1, CH_GEAR, -1, -1, CH_VEX,  -1, CH_PAX, -1, -1, -1,
    };
    static final int[] LV_REC = {
        -1, CH_PAX, CH_GEAR, CH_PAX, CH_BOLT,  -1, CH_VEX, CH_NOVA, -1, CH_BOLT,
        CH_PAX, -1, CH_BOLT, CH_NOVA, -1,  CH_GEAR, -1, CH_VEX, CH_BOLT, -1,
    };
    static final String[] LV_IDEA = {
        "Tutorial meadow: three small pits, first turtles, first power-up, one coin tier.",
        "Brick hills: stairs+bridge and spring aids, first sky route, hopper intro.",
        "Shell arena: a long flat turtle playground - stomp, kick, carry. Guard practice.",
        "Plains gatehouse: mixed aids, first saw, charger patrol, layered tiers.",
        "Glowcap Grotto: cavern intro - fire vents to time, ferry crossings, mover aid.",
        "Copper Wire Deep: LEO'S hover gap - a 26-wide chasm only hover jets cross.",
        "Battery Basement: charger country, conveyor rides, spring chains.",
        "Crystal Capacitor: saw runs under a spring-fed sky route; the sneaky line is up high.",
        "Cloudstep Climb: NOVA'S climb shaft - a 15-high wall, then walk its roof over the pit.",
        "Balloon Byte Bridge: mover ferries and a high sky route over long pits.",
        "Storm Coil Spires: winged flocks, spring chains, double-tier platforms.",
        "Aurora Airship Deck: GEARBEARD'S cracked deck - pound through to the lower route.",
        "Brass Boiler Run: vent fields (Leo walks them), saws, hot conveyor lines.",
        "Piston Pit: vertical movers, stacked tiers, spring shortcuts.",
        "Clockwork Catacombs: VEX'S dash chasm - 19 wide, nothing to land on. Dash it.",
        "The Great Flywheel: gear-bot patrols, conveyor loops, hard mixed pits.",
        "Starlight Ramparts: NANDO'S high ledge - a floating plat at 9 high only a double jump reaches.",
        "Comet Courtyard: gauntlet - every aid type, dense patrols, no free rides.",
        "Nexus Throne Steps: the hardest road - wide pits, saws, chargers, thin tiers.",
        "Final Star Gate: gauntlet run, then KING GEAR's arena - stun him, stomp him, shell him.",
    };
    /** The character a level was designed for: required, else recommended, else Pax. */
    static int designChar(int idx) {
        if (LV_REQ[idx] >= 0) return LV_REQ[idx];
        if (LV_REC[idx] >= 0) return LV_REC[idx];
        return CH_PAX;
    }
    // v0.9 authored ground plans: run lengths and the pit widths BETWEEN them.
    // The generator walks them left to right; the final run always extends to
    // the flag wall (270) so the tables only need to be approximately summed.
    static final int[][] DES_RUNS = {
        {66, 58, 60, 73}, {48, 52, 50, 54, 44}, {80, 55, 60, 50}, {45, 50, 48, 52, 45},
        {50, 52, 48, 55, 40}, {55, 48, 42, 55, 38}, {48, 50, 46, 52, 44}, {44, 48, 44, 50, 46},
        {52, 56, 48, 52, 40}, {46, 50, 46, 50, 44}, {44, 48, 44, 48, 46}, {50, 52, 48, 51, 42},
        {44, 48, 44, 48, 44}, {42, 46, 44, 48, 44}, {46, 50, 44, 50, 42}, {42, 46, 42, 46, 44},
        {48, 52, 46, 50, 40}, {40, 44, 42, 46, 44}, {40, 44, 40, 44, 42}, {38, 42, 40, 116},
    };
    static final int[][] DES_PITS = {
        {4, 5, 4}, {5, 8, 9, 5}, {5, 6, 6}, {6, 8, 9, 7},
        {6, 7, 8, 6}, {7, 12, 26, 6}, {7, 8, 10, 8}, {8, 9, 8, 10},
        {6, 18, 7, 6}, {8, 10, 9, 10}, {9, 10, 11, 9}, {6, 32, 7, 8},
        {8, 10, 9, 11}, {9, 10, 11, 10}, {8, 19, 9, 10}, {10, 11, 10, 11},
        {7, 23, 9, 8}, {10, 11, 12, 11}, {11, 12, 11, 12}, {10, 12, 12},
    };
    // Power-up kinds (runtime): 0 star spark, 1 heart capsule, 2 power berry.
    static final int PW_STAR = 0, PW_HEART = 1, PW_BERRY = 2;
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
    static final int CAT_LAND = 0, CAT_BLOCKS = 1, CAT_HAZ = 2, CAT_ENEMY = 3, CAT_DECOR = 4, CAT_APPS = 5, CAT_SPECIAL = 6,
            CAT_STAMPS = 7;   // v1.9 (Builder 2.0 P2, §3.5): prefab chunks — not LibItems, the tray draws stamp tiles instead
    static final String[] CAT_NAMES = {"LAND", "BLOCKS", "HAZARDS", "ENEMIES", "DECOR", "APPS", "SPECIAL", "STAMPS"};
    static class LibItem { int cat, type, variant, w; String name; }
    static final List<LibItem> LIB = new ArrayList<>();
    static LibItem li(int cat, int type, int variant, int w, String name) {
        LibItem i = new LibItem(); i.cat = cat; i.type = type; i.variant = variant; i.w = w; i.name = name; return i;
    }
    static {
        LIB.add(li(CAT_LAND, O_GROUND, 0, 16, "GROUND RUN"));
        for (int s = 0; s < 6; s++) LIB.add(li(CAT_LAND, O_PLAT, s, 9, STYLE_NAMES[s] + " PLAT"));
        LIB.add(li(CAT_LAND, O_PLAT, 7, 8, "ISLAND"));
        LIB.add(li(CAT_LAND, O_STAIRS, 0, 6, "STAIRS"));
        LIB.add(li(CAT_LAND, O_PLAT, 6, 9, "BRIDGE"));
        LIB.add(li(CAT_LAND, O_SLOPE, 0, 8, "SLOPE"));
        LIB.add(li(CAT_BLOCKS, O_NEXUS, 0, 3, "NEXUS BLOCK"));
        LIB.add(li(CAT_BLOCKS, O_SOLID, 0, 3, "SOLID BLOCK"));
        LIB.add(li(CAT_BLOCKS, O_CLIMB, 12, 3, "CLIMB WALL"));
        LIB.add(li(CAT_LAND, O_CRACK, 0, 8, "CRACKED FLOOR"));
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
        LIB.add(li(CAT_SPECIAL, O_STAR, 0, 3, "STAR SPARK"));
        LIB.add(li(CAT_SPECIAL, O_HEART, 0, 3, "HEART CAP"));
        LIB.add(li(CAT_SPECIAL, O_BERRY, 0, 3, "POWER BERRY"));
        // v1.2 Phase A: the gear gate (BLOCKS; variant = gear index, cycled
        // like any variant) + door/tube/shard props (SPECIAL).
        // v1.3 Phase B: doors are LIVE (variant = room id; select one and
        // tap ROOM to build its room). v1.6 Phase D: tubes are LIVE
        // (variant = pair id 0-3, or world link 8-10).
        LIB.add(li(CAT_BLOCKS, O_GEAR_GATE, 0, 3, "GEAR GATE"));
        LIB.add(li(CAT_SPECIAL, O_DOOR, 0, 3, "DOOR"));
        LIB.add(li(CAT_SPECIAL, O_TUBE, 0, 3, "TUBE"));
        LIB.add(li(CAT_SPECIAL, O_SHARD, 0, 2, "STAR SHARD"));
        LIB.add(li(CAT_SPECIAL, O_CHEST, 0, 3, "CHEST"));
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
    static class AppEntry { String pkg, cls, label; Bitmap icon; int cat = 6; }   // cat = APP_SECTIONS index
    final List<AppEntry> apps = new ArrayList<>();
    // v0.6: All Apps is organized by type into these sections (fixed order,
    // empty sections omitted). Primary signal: ApplicationInfo.category
    // (API 26+); fallback: the package-name heuristic in appCategoryFor().
    static final String[] APP_SECTIONS = {"GAMES", "SOCIAL", "MUSIC & VIDEO", "PHOTOS", "SHOPPING", "TOOLS", "OTHER"};
    static class AppSection { String name; final List<AppEntry> items = new ArrayList<>(); }
    final List<AppSection> appSections = new ArrayList<>();
    boolean appsLoaded = false;
    AppEntry appByPkg(String pkg) {
        for (AppEntry a : apps) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    // ---------- world map ----------
    final RectF btnHome = new RectF(), btnAppsMap = new RectF(), btnBuild = new RectF(), btnDemo = new RectF();

    // ---------- v0.5 AUTO-PLAY (AI driver over the same pad inputs) ----------
    int aiMode = 0;                // 0 off, 1 builder WATCH, 2 map DEMO, 3 ATTRACT, 4 START-SCREEN INTRO, 5 AUTO CAMPAIGN
    static final int AI_INTRO = 4;
    static final int AI_AUTO = 5;
    boolean demoMode = false;      // demo/attract: no unlocks, coins restored on exit
    int aiFails = 0;               // failed attempts this level (pit falls + wipeouts)
    int aiCoinsSave = 0;           // coin snapshot taken when a demo session starts
    float aiThinkT = 0f, aiStuckT = 0f, aiLastX = -999f, aiSampleT = 0f;
    boolean aiHoldFull = false;    // current jump should be a full (held) jump
    // ---------- v2.2-beta5: boss-brain + collecting state (mirrors BrainNew) ----------
    float aiBossStompX = -9999f, aiBossGoalX = -9999f;   // airborne steering targets (-9999 = none)
    Plat aiBossPerch = null;          // the ledge targeted as charge shelter / home perch
    Plat aiDetourPlat = null;         // the ledge AUTO is detouring onto for loot
    Power aiDetourPw = null;          // the power-up that justified the detour (or null)
    float aiDetourT = 0f;             // detour patience (s); expiry abandons the loot
    // ---------- v2.2-beta4 SMARTER AUTO PLAY ----------
    // Perception constants for the rewritten aiDecide (mirrored by
    // BrainNew in hidden_files/ai_sim.py; verify_ai.py asserts them and
    // runs the port through scenario fixtures + a simulated campaign).
    static final float AI_SCAN_ENEMY = 13f;   // enemy lookahead (cells, centre distance)
    static final float AI_SCAN_HAZ = 10f;     // hazard lookahead
    static final float AI_FOE_JUMP_D = 7.4f;  // start the (full, held) jump at this centre
                                              // distance: the rise clears the enemy's top
                                              // band before the boxes overlap, and the fall
                                              // lands ON it. (The v0.5 short hop rose only
                                              // ~3.3 cells into a 3.7-tall enemy = a hit.)
    static final float AI_FOE_JUMP_FAST_D = 8.6f;  // fast closers (speeder / dashing charger)
    static final float AI_FOE_CLOSE_D = 2.6f; // point blank: back up to reopen the jump window
    static final float AI_HOLD_D = 9.0f;      // hold position inside this threat distance
    static final float AI_SAFE_D = 5.6f;      // distance the brain keeps while holding
    float aiLandX = -1f;                      // planned landing x (gap far edge / past a foe); -1 = none
    /** Planning range per hero (the verify_ai budgets): the widest gap
     *  the hero's own kit crosses from flat ground. AI_BUDGET per hero:
     *  Nando 15.5 (double jump), Leo 24 (hover), Vex 20.5 (air dash),
     *  Nova / Gearbeard 13.3 (base — their answers are vertical). */
    float aiBudget() {
        switch (heroChar) {
            case CH_PAX: return 15.5f;
            case CH_BOLT: return 24f;
            case CH_VEX: return 20.5f;
            default: return 13.3f;
        }
    }
    final List<Float> aiDeathPits = new ArrayList<>();   // pit-start x where the AI fell in
    final List<Float> aiHurtSpots = new ArrayList<>();   // x where the AI took a hit
    long lastTouchMs = System.currentTimeMillis();       // attract idle timer

    // ---------- v2.0 AUTO CAMPAIGN (BUILDER2_DESIGN §4) ----------
    // The AI sits down and plays the shipped game 1 -> 20, in order, each
    // level with its designed hero, and reports honestly how far it got.
    // It is the strictest consumer of the aiMode != 0 gates: gear off,
    // earning off, session saving off — and it writes NOTHING to game
    // progress (the one allowed write is auto_best, a statistic about
    // AUTO itself, §4.5). A level it cannot beat in 5 attempts STOPS the
    // campaign — AUTO never skips (§4.3).
    static final long AUTO_CAP_MS = 45L * 60L * 1000L;   // §4.3: 45-minute wall-clock safety cap
    int autoFrom = 1;              // launch point: 0 = start screen, 1 = world map
    int autoAttempt = 1;           // current attempt at the current level (1..5)
    int autoClearedN = 0, autoDeathsN = 0, autoAttemptsN = 0, autoFlawlessN = 0;
    int autoEnd = 0;               // 0 running, 1 cleared all 20, 2 wall, 3 stopped by the player, 4 time cap
    int autoWall = -1;             // level index the campaign stopped at (wall / stop / time)
    int autoSpeed = 1;             // 1x / 2x — 2x is two dt/2 substeps, never dt*2 (§4.4)
    long autoStartMs = 0, autoElapsedMs = 0;
    boolean autoCard = false;      // the results card is up (world frozen behind it)
    final RectF btnAutoStart = new RectF(), btnAutoMap = new RectF(), autoChip = new RectF(),
            btnAutoAgain = new RectF(), btnAutoDone = new RectF();

    // ---------- v0.6 START SCREEN + INTRO CINEMATIC ----------
    // S_LOAD is now a game start screen: it never auto-advances. loadT is the
    // start-screen clock (drives the brief LOADING shimmer, tip rotation and
    // the 10-second idle rule). After 10s without a START tap the INTRO
    // cinematic (aiMode = AI_INTRO: the v0.5 AI running seeded levels under
    // demo rules — no unlocks, coins snapshotted/restored) fades in BEHIND
    // the start UI and loops until START is tapped.
    float startIdleT = 0f;         // seconds on the start screen (not counting apps-menu time)
    boolean startReady = false;
    boolean introActive = false;   // cinematic built + running behind the start UI
    float introFade = 0f;          // 0..1 cinematic fade-in behind the start panel
    final RectF btnStart = new RectF(), btnStartApps = new RectF(), btnIntro = new RectF();

    // ---------- v0.6.1 TEASER ROTATION ----------
    // Shared by the start-screen intro and the map attract mode: the self-
    // playing showcase no longer sits on one level. It opens with the LAST
    // levels first (20, 19, 18, 17, 16 — the finale worlds as the hook),
    // then continues in shuffled passes over all 20 levels, reshuffled each
    // pass with no immediate repeat. LOCKED levels are shown on purpose —
    // this is a teaser; everything runs under demo rules (no unlocks, no
    // coin persistence). A level advances on whichever comes first: ~60s of
    // teaser time, a clear, or 3 AI fails.
    final List<Integer> teaserOrder = new ArrayList<>();
    int teaserPos = 0;             // next slot to take from teaserOrder
    int teaserLast = -1;           // level index most recently handed out
    float teaserT = 0f;            // seconds spent in the current teaser level
    float teaserVeil = 0f;         // 0..1 dip-to-dark cross-fade at a switch

    // ---------- v0.7 RELEASE POLISH (sound / cards / pause+settings / battery / hints / stars / haptics) ----------
    Snd snd;                       // synthesized music + SFX engine (no audio files)
    android.os.Vibrator vib;       // haptics (guarded; null-safe)
    // settings (persisted; defaults per spec)
    int setMusic = 70, setSfx = 80;
    boolean setHaptics = true, setAttract = true, setIntro = true;
    // pause + settings UI state
    boolean paused = false, settingsOpen = false;
    int settingsFrom = 0;          // 0 = level pause, 1 = map, 2 = start screen
    int dragSlider = -1;           // 0 music, 1 sfx while dragging a settings slider
    final RectF btnSettings = new RectF(), btnSettingsClose = new RectF();
    final RectF btnPauseResume = new RectF(), btnPauseRestart = new RectF(),
            btnPauseSettings = new RectF(), btnPauseQuit = new RectF();
    final RectF setSliderMusic = new RectF(), setSliderSfx = new RectF();
    final RectF btnTogHaptics = new RectF(), btnTogAttract = new RectF(), btnTogIntro = new RectF();
    final RectF btnClearOk = new RectF();
    // per-run stats (player entries only)
    float levelTime = 0f; int levelCoins0 = 0, heartsLost = 0;
    boolean lastBuildCustom = false, levelIsCustom = false;
    boolean pendingCard = false;   // set by the map tap so resize rebuilds don't re-arm the card
    boolean cardActive = false; float cardT = 0f;
    boolean clearArmed = false, clearPanel = false, clearBest = false; float clearT = 0f;
    int clearStars = 0;
    // battery manners for self-play (intro / attract / demo)
    float selfPlayT = 0f; long lastTickMs = 0, lastFrameMs = 0; boolean lowFx = false;
    // Level 1 teaching hints
    boolean taught1 = false;
    boolean hintRunDone = false, hintJumpDone = false, hintStompDone = false,
            hintShellDone = false, hintPowerDone = false;
    float hintRunT = 0f, hintPitX = -1f, hintTurtleX = -1f, hintTurtleY = 0f,
            hintPowerX = -1f, hintPowerY = 0f;
    int shellCombo = 0;            // sliding-shell kill chain (rising SFX pitch)

    // ---------- v0.8 HOME SCREEN BUILD ----------
    // THEMES: one palette read by every chrome draw path (deck, menus, HUD,
    // panels). World/level art keeps its zone palettes; only chrome themes.
    static class Theme {
        int panel, panelText, panelDim, edge, edge2, deckBg, deckBody, deckHi,
            deckInk, deckText, accent, accent2, inkOnAccent, pill, btnOk, btnWarn,
            btnX, btnY, btnA, btnB;
    }
    static final Theme[] THEMES = new Theme[3];
    static final String[] THEME_NAMES = {"CLASSIC", "NEXUS GLOW", "PAPER SUNSET"};
    static {
        Theme c = new Theme();   // CLASSIC — the v0.7 look
        c.panel = 0xF5101420; c.panelText = 0xFFFFFFFF; c.panelDim = 0xFF9FD8FF;
        c.edge = 0xFF2EC4B6; c.edge2 = 0xFFFFD23F; c.deckBg = 0xFF1B1B21;
        c.deckBody = 0xFFC7C7CE; c.deckHi = 0xFFDCDCE2; c.deckInk = 0xFF2B2B33;
        c.deckText = 0xFF6A6A75; c.accent = 0xFF2EC4B6; c.accent2 = 0xFFFFD23F;
        c.inkOnAccent = 0xFF062A28; c.pill = 0xFF5A5A64; c.btnOk = 0xFF2FA84F;
        c.btnWarn = 0xFFE63946; c.btnX = 0xFFB9A8E8; c.btnY = 0xFFB9A8E8;
        c.btnA = 0xFF5B3E99; c.btnB = 0xFF6A4AA8;
        THEMES[0] = c;
        Theme g = new Theme();   // NEXUS GLOW — near-black chrome, cyan/magenta neon
        g.panel = 0xF5080A14; g.panelText = 0xFFE8FBFF; g.panelDim = 0xFF7FE9FF;
        g.edge = 0xFF00E5FF; g.edge2 = 0xFFFF2FB3; g.deckBg = 0xFF05050A;
        g.deckBody = 0xFF101018; g.deckHi = 0xFF1B1B28; g.deckInk = 0xFF181824;
        g.deckText = 0xFF7FE9FF; g.accent = 0xFF00E5FF; g.accent2 = 0xFFFF2FB3;
        g.inkOnAccent = 0xFF03222B; g.pill = 0xFF23233A; g.btnOk = 0xFF00C853;
        g.btnWarn = 0xFFFF2FB3; g.btnX = 0xFF00B8D4; g.btnY = 0xFF00B8D4;
        g.btnA = 0xFFD500F9; g.btnB = 0xFF7C4DFF;
        THEMES[1] = g;
        Theme s = new Theme();   // PAPER SUNSET — warm cream panels, orange/brown ink
        s.panel = 0xF5FFF3E0; s.panelText = 0xFF4A2C14; s.panelDim = 0xFF8A5A2B;
        s.edge = 0xFFE07B39; s.edge2 = 0xFFFF9F1C; s.deckBg = 0xFF2A1A10;
        s.deckBody = 0xFFF3E3C2; s.deckHi = 0xFFFFF6E0; s.deckInk = 0xFF5A3A22;
        s.deckText = 0xFF8A5A2B; s.accent = 0xFFE07B39; s.accent2 = 0xFFFF9F1C;
        s.inkOnAccent = 0xFF331D00; s.pill = 0xFFC89B6A; s.btnOk = 0xFF7CB342;
        s.btnWarn = 0xFFD84315; s.btnX = 0xFFF0B26B; s.btnY = 0xFFF0B26B;
        s.btnA = 0xFFE07B39; s.btnB = 0xFFC25E1E;
        THEMES[2] = s;
    }
    int setTheme = 0;              // index into THEMES (persisted set_theme)
    Theme th() { return THEMES[Math.max(0, Math.min(2, setTheme))]; }
    // v0.97: PAX STYLE removed — it only ever tinted the retired code-drawn
    // Pax figure, so on the rendered cast the setting changed nothing. A
    // setting that does nothing is worse than no setting (see README).
    boolean setTimeWorld = true;   // persisted set_timeworld (TIME WORLD toggle)
    // DOCK: 4 favorite apps (pkg/cls per slot; null = "+" placeholder)
    final String[] dockPkg = new String[4], dockCls = new String[4];
    // two rect sets: the deck's (play) and the map/start bar's — separate so
    // one screen's layout never clobbers the other's between draws.
    final RectF[] dockDeckRects = {new RectF(), new RectF(), new RectF(), new RectF()};
    final RectF[] dockBarRects = {new RectF(), new RectF(), new RectF(), new RectF()};
    RectF[] dockSet() { return screen == S_LEVEL ? dockDeckRects : dockBarRects; }
    int dockDownIdx = -1, dockPtr = -1; long dockDownT = 0; boolean dockMoved = false;
    int appsPickSlot = -1;         // >=0: the apps menu is assigning this dock slot
    // NOTIFICATIONS panel
    boolean notifOpen = false; float notifScroll = 0f, notifScrollVel = 0f;
    float notifDownY = 0f; boolean notifDragged = false;
    final RectF btnMail = new RectF(), btnNotifClose = new RectF(), btnNotifEnable = new RectF();
    final List<RectF> notifRowRects = new ArrayList<>();
    final List<NotifListener.Item> notifRowItems = new ArrayList<>();
    // CALENDAR signpost
    final RectF btnCalSign = new RectF();
    String calText = null; boolean calLoaded = false; long calQueryMs = 0;
    // TIME OF DAY (0 night, 1 dawn, 2 day, 3 dusk); cached, rechecked ~30s
    int todPhase = 2; long todCheckMs = 0;
    // QUICK TOGGLES panel
    boolean togglesOpen = false; boolean dragBright = false; boolean torchOn = false;
    final RectF btnTogWifi = new RectF(), btnTogBt = new RectF(), btnTogTorch = new RectF(),
            btnTogDnd = new RectF(), btnTogAir = new RectF(), btnTogClose = new RectF(),
            btnTogBright = new RectF();
    // WIDGET billboard (hosted by MainActivity; GameView only frames it)
    boolean widgetActive = false; boolean widgetShownSent = false;
    // extra settings rows (v0.8)
    final RectF btnTogTimeWorld = new RectF(), btnSetTheme = new RectF(),
            btnSetNotif = new RectF(), btnSetCal = new RectF(), btnSetWidget = new RectF(),
            btnSetToggles = new RectF();
    final android.graphics.Path starPath = new android.graphics.Path();
    final float[] nodeX = new float[20], nodeY = new float[20];
    final Set<Integer> customSet = new HashSet<>();   // levels with a saved custom layout
    // ---------- v0.98 RADIAL APP WHEEL (long-press a map node) ----------
    boolean wheelOpen = false; int wheelLevel = -1;
    List<AppEntry> wheelApps = new ArrayList<>();
    final List<RectF> wheelRects = new ArrayList<>();   // rebuilt by drawWheel, consumed by touchWheel
    boolean wheelGuard = false;   // the still-held opening finger's release must not count as a tap
    int mapLpNode = -1; long mapLpDownMs = 0; boolean mapLpDown = false, mapLpFired = false;

    // ---------- v0.99 ROCK SOLID ----------
    // IDLE RENDER DISCIPLINE: the draw loop runs only while the host is
    // resumed AND the view is attached AND its window is visible.
    // hostVisible is driven by MainActivity (onHostResume / onHostPause);
    // the View lifecycle overrides below are backstops. When a modal
    // surface freezes the scene behind it, the loop settles to a 1 Hz tick
    // once the open animation and the last touch are ~1s behind us (see
    // scheduleNextFrame). The v0.95 rule is untouchable: throttling gates
    // STEPS and RATES, never draws — every frame that runs, draws fully.
    boolean hostVisible = false, viewAttached = false, windowVisible = true;
    int lastOverlaySig = -1; long overlayChangeMs = 0, lastInteractMs = 0, lastDrawMs = 0;
    boolean powerSave = false; long sysCheckMs = 0;
    // CRASH GUARD + SAFE MODE: a caught failure in the draw or touch path
    // (or a fresh uncaught-crash record at boot) lands here. Safe mode is
    // drawn with flat rects + the system font only and needs ZERO game
    // state: clock, date, the 4 dock slots, ALL APPS, RESTART GAME.
    boolean safeMode = false; int safeStrikes = 0; String lastCrashSurface = "";
    final RectF[] safeDockRects = {new RectF(), new RectF(), new RectF(), new RectF()};
    final RectF safeAppsRect = new RectF(), safeRestartRect = new RectF();
    // SESSION RESTORE (process death): a light snapshot in prefs, saved on
    // host pause and every ~5s in a level. Restored levels start FRESH —
    // mid-run coins/hearts are never restored (see README).
    boolean sessionRestored = false, restoreEditorPending = false; long lastSessionSaveMs = 0;
    // v1.7 UPDATE = COLD BOOT: set in the constructor when the running
    // versionCode differs from the stored one (or cannot be read). The
    // session snapshot is dropped and the game boots to the loading
    // screen like a first install; all progress is untouched.
    boolean coldBoot = false;
    // ALLOCATION AUDIT scratch: hot draw/update paths reuse these instead
    // of allocating per frame (see README v0.99 for the before/after).
    final RectF tmpRf = new RectF(), tmpRf2 = new RectF(), rowRf = new RectF();
    final Random scratchRnd = new Random();
    final SimpleDateFormat clockFmt = new SimpleDateFormat("HH:mm", Locale.US);
    final SimpleDateFormat dateFmt = new SimpleDateFormat("EEE, MMM d", Locale.US);
    String clockCache = ""; long clockCacheMin = -1;
    String dateCache = ""; long dateCacheDay = -1;
    final List<Particle> partPool = new ArrayList<>();
    final PorterDuffColorFilter outlineFilter = new PorterDuffColorFilter(0xFF0A0E18, PorterDuff.Mode.SRC_IN);
    final RectF widgetRectScratch = new RectF(), searchRectScratch = new RectF(), cityRectScratch = new RectF();
    boolean deferredInitDone = false;   // v0.99 startup: art + app list land after the first frame
    // v2.2 (CODE_REVIEW MUST-2): degraded-init state. artDegraded is set
    // when the deferred init finishes with any art missing (decode threw,
    // incl. OutOfMemoryError, or the init thread died); it is shown
    // honestly in Settings + HELP > ABOUT ("ART: FULL" vs "ART: REDUCED —
    // LOW MEMORY") and leaves a crash-record entry. artDecodeFailed is
    // written by decode() on the init thread, hence volatile.
    boolean artDegraded = false;
    volatile boolean artDecodeFailed = false;
    String initFailClass = "";
    boolean keepScreenOn = false;   // v2.2 (MUST-1): last state pushed to the window flag
    final RectF btnSetSafeTest = new RectF();   // settings lab row: TRY SAFE MODE

    // ---------- v0.95 DAILY DRIVER ----------
    // APP SEARCH: query lives here; the EditText itself is hosted by
    // MainActivity (showSearchInput bridge). Empty query = sectioned menu.
    String searchQuery = "";
    final List<AppSection> menuSections = new ArrayList<>();   // what layout/draw iterate (sections or one RESULTS)
    final RectF btnSearchBar = new RectF(), btnSearchClear = new RectF();
    boolean searchBridgeOk = true;   // false if the activity bridge ever throws: bar goes inert, menu unaffected
    // LONG-PRESS APP ACTIONS sheet (menu / cloud / dock contexts)
    AppEntry sheetApp = null; int sheetFrom = -1; int sheetDockIdx = -1;   // from: 0 menu, 1 cloud, 2 dock
    boolean sheetPickDock = false;   // ADD TO DOCK with a full dock: sheet becomes the slot picker
    final List<RectF> sheetRowRects = new ArrayList<>();
    final List<Integer> sheetRowActs = new ArrayList<>();
    static final int SA_OPEN = 0, SA_INFO = 1, SA_UNINSTALL = 2, SA_ADD_DOCK = 3, SA_HIDE = 4,
            SA_CHANGE = 5, SA_REMOVE = 6, SA_CANCEL = 7, SA_SLOT0 = 8;   // SA_SLOT0 + slot index
    // long-press tracking (apps menu cells + in-level clouds)
    AppEntry lpApp = null; int lpFrom = -1; long lpDownMs = 0; boolean lpFired = false, lpPointerDown = false;
    int lpPtr = -1;   // pointer id that armed the long-press (its release disarms)
    // HIDDEN APPS (prefs hidden_pkgs, comma-joined)
    final Set<String> hiddenPkgs = new HashSet<>();
    boolean hiddenOpen = false, hiddenFromSettings = false;
    final List<RectF> hiddenRowRects = new ArrayList<>();
    final List<AppEntry> hiddenRowApps = new ArrayList<>();
    final RectF btnHiddenClose = new RectF();
    // WEATHER (Open-Meteo; typed city only, cached in prefs)
    String wxCity = ""; int wxTempF = Integer.MIN_VALUE, wxCode = -1; long wxTimeMs = 0;
    float wxLat = 0f, wxLon = 0f; String wxGeoCity = "", wxName = "";
    volatile boolean wxFetching = false; long wxAttemptMs = 0;
    final RectF btnWxSign = new RectF();
    static final String[] WX_NAMES = {"CLEAR", "CLOUDY", "RAIN", "SNOW", "STORM", "FOG"};
    // RINGER RESPECT
    boolean setRinger = true; boolean ringerMuted = false; long ringerCheckMs = 0;
    // HUD tap targets (clock / battery), set by whichever screen draws them
    final RectF hudClockRect = new RectF(), hudBattRect = new RectF();
    // SWIPE GESTURES (map/start single-pointer + level HUD band)
    boolean swipeFired = false;
    int hudSwipePtr = -1; float hudSwipeX = 0f, hudSwipeY = 0f; boolean hudSwipeDone = false;
    // ONBOARDING (3 cards; first launch + Settings REPLAY INTRO)
    boolean onboardDone = false, onboardActive = false, onboardReplay = false; int onboardCard = 0;
    final RectF btnObPrimary = new RectF(), btnObNext = new RectF(), btnObSkip = new RectF(), btnObClose = new RectF();
    final RectF[] obCastRects = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};
    // FLICKER FIX state: the self-play gate throttles the world step only
    long lastStepMs = 0; float stepDtAcc = 0f, stepDt = 0.016f; boolean stepWorld = true;
    // extra settings rows (v0.95)
    final RectF btnTogRinger = new RectF(), btnSetWeather = new RectF(), btnSetHidden = new RectF(),
            btnSetReplay = new RectF();
    final RectF btnSetAppOrder = new RectF();   // v0.98: APP ORDER row
    long lastAppsRefreshMs = 0;

    // ---------- level runtime ----------
    int curLevel = 0;
    boolean testMode = false;      // playing from the builder: no unlock changes
    static class Plat {
        float x, y, w; int style; boolean chain; boolean ghost = false;
        int dyn = 0;               // 0 static, 1 moverH, 2 moverV, 3 conveyor
        float baseX, baseY, phase = 0f, prevDx = 0f, prevDy = 0f, convDir = 1f;
        boolean bossBridge = false; float mt = -1f;   // v1.1: the Gear Pit sky bridge — own clock so P3 can run it 1.5x without teleporting (BOSS_DESIGN §2)
        boolean cracked = false;   // v0.9: Gearbeard's pound breaks through; others walk over
        boolean broken = false;    // v0.9: pounded through — no floor, no draw
    }
    /** v0.9: an ability-gate zone recorded by the generator: [x0,x1] + kind.
     *  The AI performs the matching ability inside it; a small floating face
     *  of the character who owns the ability marks it in-world. */
    static class Gate { float x0, x1; int kind; }
    /** v0.9 KING GEAR (Level 20 boss), v1.1 THE REAL FINALE (per
     *  assets-src/rendered-boss/BOSS_DESIGN.md). st: 0 walk, 1 telegraph,
     *  2 charge, 3 stunned, 4 hop / Gear Drop, 5 CORE SLAM, 6 EXPOSED,
     *  7 ROAR (intro + phase breaks), 8 DYING, 9 SCRAPE (double charge's
     *  non-stun wall hit), 10 GEAR TOSS wind-up. 9 HP, 3 phases of 3 hits.
     *  The body is ~8 cells wide, top at groundY-7; arena walls are real
     *  solids. Damage language is his CORE: gold = shells only, flared
     *  (st 3 / st 6) = shells + stomps, dark (st 7 / st 8) = nothing.
     *  v1.4 (GEAR_AND_GATES §2.0): the class is CONFIGURED, not forked —
     *  one Boss, five configs (BOSS_CFG). King Gear is the config with
     *  everything on: his phase table (bossPhase + the four tuning
     *  helpers) still keys off cfg 0 exactly as v1.1 shipped, and the
     *  sub-bosses run a single phase at their table row. Sub-only states:
     *  11 OVERCHARGE (Voltclaw's charge-up, §2.2), 12 TAUNT + 13 RISE
     *  (Galehawk's landed taunt and his climb back to the patrol line,
     *  §2.3 — v1.6). */
    class Boss {
        boolean present = false, active = false, dead = false;
        float x = 0f, vy = 0f, dir = 1f, stT = 0f, invulnT = 0f, legPh = 0f, yOff = 0f;
        int st = 0, hp = 9, cycles = 0;
        float arenaX0 = 0f, arenaX1 = 0f, gateX = 0f, wallX = 0f;
        String bubble = null; float bubbleT = 0f;
        // v1.1 fight state
        float hitT = 0f;              // king_hit recoil window (WIRING.md)
        int teleN = 0;                // telegraphs thrown: drives the 1,2,1,2 double-charge count
        int chargesLeft = 0;          // charges remaining in the current attack
        float tossT = 0f;             // Gear Toss timer (walk, P2+); Voltclaw: Shard Toss timer
        int tossN = 0; float tossRelT = 0f;   // gears left to lob in this wind-up + release clock
        int slamPh = 0; float slamTgtX = 0f;  // Core Slam: 0 rise, 1 hang, 2 fall; target left-edge x
        float minionT = 0f;           // P3 Walker-drop timer
        float dieSparkT = 0f;         // DYING spark cadence
        // v1.4 config state (set by bossApplyCfg from BOSS_CFG)
        int cfg = 0, maxHp = 9;
        float bodyW = 8f, bodyH = 7f, drawH = 7.9f;
        float ocT = 14f;              // Voltclaw: seconds of scuttle between overcharges (§2.2)
        float vineT = 6f;             // Brambleback: seconds between vine pairs (§2.1)
        // v1.6 Phase D signature state (§2.3/§2.4)
        int galeCycles = 0;           // Galehawk: dives flown — every 3rd lands the taunt
        float gustT = 0f;             // Galehawk: the 9s gust-scheduler clock
        float windForce = 0f;         // Galehawk: signed gust accel on the hero (0 = calm)
        boolean windWarn = false;     // Galehawk: the 1s streamer warning before a gust
        float mastX = -999f;          // Galehawk: the deck mast's left edge (authored)
        float heatT = 0f, flareT = 0f;   // Forgemaster: heat gauge fill / flare burn time
        boolean flareHit = false;     // Forgemaster: this flare already bit (one hit per flare)
        float top() { return groundY - bodyH; }
        float cx() { return x + bodyW / 2f; }
    }
    final Boss boss = new Boss();
    // v1.4 (GEAR_AND_GATES §2.0): the boss configs. Columns: maxHp,
    // bodyW, bodyH, drawH, walk, charge, telegraph, stun. Row 0 is King
    // Gear — his walk/charge/tele/stun columns hold his PHASE-1 row for
    // the record; his live numbers come from the phase helpers below
    // (unchanged v1.1), never from this table. Sub-boss rows are live.
    static final int BOSS_KG = 0, BOSS_BRAMBLE = 1, BOSS_VOLT = 2, BOSS_GALE = 3, BOSS_FORGE = 4;
    static final float[][] BOSS_CFG = {
        {9f, 8f,   7f,   7.9f, 3.4f, 24f, 0.7f, 3.0f},   // 0 KING GEAR (phase table governs)
        {5f, 5.5f, 5.3f, 5.3f, 3.0f, 20f, 0.8f, 3.2f},   // 1 BRAMBLEBACK (§2.1)
        {6f, 5.5f, 5.3f, 5.3f, 4.4f, 24f, 0.7f, 2.8f},   // 2 VOLTCLAW (§2.2)
        {6f, 5.5f, 5.3f, 5.3f, 5.5f, 24f, 0.8f, 3.0f},   // 3 GALEHAWK (§2.3: patrol 5.5, dive 24, tele 0.8, crash stun 3.0)
        {7f, 5.5f, 5.3f, 5.3f, 3.8f, 26f, 0.65f, 2.6f},   // 4 FORGEMASTER (§2.4)
    };
    static final String[] BOSS_NAME = {"KING GEAR", "BRAMBLEBACK", "VOLTCLAW", "GALEHAWK", "THE FORGEMASTER"};
    static final String[] BOSS_SUB = {"THE CLOCKWORK TYRANT", "THE THORNBACK TORTOISE", "THE CAPACITOR CRAB", "THE TEMPEST ENGINE", "KEEPER OF THE FLYWHEEL"};
    static final String[] BOSS_ROAR = {"GRAAAH!", "GRRRR!", "BZZT!", "SKREEE!", "CLANG!"};
    void bossApplyCfg(int cfg) {
        boss.cfg = cfg;
        boss.maxHp = (int) BOSS_CFG[cfg][0];
        boss.bodyW = BOSS_CFG[cfg][1]; boss.bodyH = BOSS_CFG[cfg][2]; boss.drawH = BOSS_CFG[cfg][3];
    }
    /** v1.1: the phase from HP — 1 RUSTY KING (9-7), 2 OVERDRIVE (6-4),
     *  3 MELTDOWN (3-1). All phase numbers in BOSS_DESIGN §2/§7 key off it.
     *  v1.4: sub-bosses run a single phase (their table row is the tuning). */
    int bossPhase() {
        if (boss.cfg != 0) return 1;
        return boss.hp > 6 ? 1 : boss.hp > 3 ? 2 : 3;
    }
    float bossWalkSpd() { if (boss.cfg != 0) return BOSS_CFG[boss.cfg][4]; int ph = bossPhase(); return ph == 1 ? 3.4f : ph == 2 ? 4.1f : 4.8f; }
    float bossChargeSpd() { if (boss.cfg != 0) return BOSS_CFG[boss.cfg][5]; int ph = bossPhase(); return ph == 1 ? 24f : ph == 2 ? 27f : 30f; }
    float bossTeleT() { if (boss.cfg != 0) return BOSS_CFG[boss.cfg][6]; int ph = bossPhase(); return ph == 1 ? 0.7f : ph == 2 ? 0.6f : 0.55f; }
    float bossStunT() { if (boss.cfg != 0) return BOSS_CFG[boss.cfg][7]; int ph = bossPhase(); return ph == 1 ? 3.0f : ph == 2 ? 2.7f : 2.4f; }
    /** v1.6 (§2.4): the Forgemaster's own phase read — 3/2/2 HP bands
     *  (7 HP: phases at 4 and 2). Drives ONLY his flare clock and his
     *  Gear Toss unlock; his walk/charge/stun stay the config row's,
     *  and bossPhase() still returns 1 for him everywhere else (his
     *  cycle cadence in the stun-end branch is the generic one). */
    int forgePhase() {
        if (boss.cfg != BOSS_FORGE) return bossPhase();
        return boss.hp > 4 ? 1 : boss.hp > 2 ? 2 : 3;
    }
    /** v1.6 (§2.4): the flare cycle length — 12s, 1.0s shorter per phase. */
    float flareCycle() { return 12f - (forgePhase() - 1); }
    /** v1.6 (§2.4): a safe grate's span, written into out — the marked
     *  plates at the arena floor's third-points (gate..wall span). */
    void forgeGrate(int i, float[] out) {
        float f0 = boss.gateX + 3f, f1 = boss.wallX;
        float c = f0 + (f1 - f0) * (i == 0 ? 1f / 3f : 2f / 3f);
        out[0] = c - 2f; out[1] = c + 2f;
    }
    final float[] grateTmpA = new float[2], grateTmpB = new float[2];   // v1.6: shared grate scratch (single-threaded UI loop)
    /** v1.1 (BOSS_DESIGN §8.1): a lobbed gear — gravity arc, shatters on
     *  floor/wall, contact-class damage (guard blocks, dash passes). */
    /** v1.1: a lobbed gear (fireGear) — a slow arc at where the hero WAS;
     *  v1.4: kind 1 is Voltclaw's shard (fireShard), same arc, same class. */
    static class BossShot { float x, y, vx, vy, spin; int kind = 0; }
    /** v1.1 (BOSS_DESIGN §8.2): the Core Slam shockwave — floor-hugging,
     *  hazard-class (Gearbeard's guard does NOT block it), dies at walls. */
    static class Wave { float x; int dir; }
    final List<BossShot> bossShots = new ArrayList<>();
    final List<Wave> bossWaves = new ArrayList<>();
    // v1.1 finale support state (level-runtime scoped)
    boolean bossCheckpoint = false;   // §5: set when the gate slams; death respawns at the gate
    int bossDeaths = 0;               // §5: per-visit death counter driving the learning aids
    float bossHitStopT = 0f;          // §6.2: 0.09s hit-stop (steps gate, draws don't — v0.95 rule)
    float bossDarkFlashT = 0f;        // v1.4: Voltclaw's discharge flash — the dark lifts while > 0
    float bossShakeT = 0f;            // §6.2: stun-slam screen shake
    float bossBannerT = 0f, bossBannerDur = 1f;   // §6.1: one banner timer, three texts
    String bossBannerText = null, bossBannerSub = null;
    void bossBanner(String text, String sub, float dur) {
        bossBannerText = text; bossBannerSub = sub; bossBannerDur = dur; bossBannerT = dur;
    }
    final List<Gate> gates = new ArrayList<>();          // v0.9: this build's gate zones
    final List<float[]> climbRects = new ArrayList<>();  // v0.9: [x0, top, x1, bottom] climb-wall columns
    static class Prop { float x, y; int type; float ph; }
    static class Block { float x, y; float bump = 0f; boolean used = false; }
    static class Solid { float x, y; boolean noClimb = false; }   // v1.1: noClimb = the boss flag wall (Nova rule, BOSS_DESIGN §1.2)
    static class Spring { float x, y; float anim = 0f; }   // y = surface it sits on; top = y-1
    static class Haz { int kind; float x, y; int w; float phase = 0f; int bossHz = 0; } // kind 0 spikes 1 vent 2 saw 3 lava; saw x = track left; bossHz (v1.1): 0 = normal, else the boss phase that wakes it
    static class CoinP { float x, y; boolean got = false; float vx = 0f, vy = 0f; float burstT = 0f; boolean mag = false; }   // v1.1: vx/vy only for the boss-defeat coin fountain (static coins keep 0); v1.2: burstT = the fountain's magnet-exempt window, mag = Magnet Coil is driving this coin
    static class IconSpot {
        AppEntry app; float x, y; float cloudY = 6f;   // v0.9: y = course anchor (legacy); cloudY = sky-band centre the cloud renders at
        // v0.98: parallax home — layer 0 FAR / 1 MID / 2 NEAR; anchorX is the
        // cloud's x in that layer's own space (see layerAnchorFor). Draw and
        // tap both go through cloudScreenX/Y so they can never disagree.
        int layer = 1; float anchorX = 0f;
    }
    // v0.98: the three depth layers of a level scene. FAR = zone art,
    // MID = silhouettes, NEAR = bottom-edge framing silhouettes. Icon
    // clouds and decorative clouds live in the same layers at the same
    // factors, so the whole sky scrolls with real depth.
    static final float[] LAYER_F = {0.22f, 0.5f, 0.85f};
    static final float[] LAYER_SCALE = {0.68f, 0.85f, 1.0f};   // icon cloud size per layer
    static final int[] LAYER_ALPHA = {165, 210, 255};          // far = slightly faded
    static final float[] LAYER_YF = {0.60f, 1.0f, 1.22f};      // cloudY multiplier per layer (far rides higher)
    /** Total travel of a parallax layer across the whole level, in cells. */
    float layerSpan(float f) { return (worldW - COLS) * f + COLS; }
    /** Map a nominal world x onto a layer's own space, evenly: a cloud at
     *  the level's start is at the layer's start, one at the flag is at the
     *  layer's end, and the camera uncovers them in order. */
    float layerAnchorFor(float wx, float f) {
        float t = worldW > 1f ? Math.max(0f, Math.min(1f, wx / worldW)) : 0f;
        return t * layerSpan(f);
    }
    /** A cloud's live SCREEN-space centre x (cells): drift applied to the
     *  anchor first, then the layer transform — the one formula both the
     *  draw pass and the tap test use. */
    float cloudScreenX(IconSpot s, float cam) {
        float drift = (float) Math.sin(time * 0.3f + s.x * 0.7f) * 1f;
        return s.anchorX + drift - cam * LAYER_F[s.layer];
    }
    float cloudScreenY(IconSpot s) {
        float cy = s.cloudY * LAYER_YF[s.layer] + cloudBob(s);
        return Math.max(3.4f, Math.min(rows * 0.40f, cy));
    }
    /** Assign the next parallax layer (FAR/MID/NEAR cycling in placement
     *  order) and bake the layer-space anchor. Called once per spot, in
     *  buildRuntime's object order — seeded levels get their distribution
     *  order, customs their placed order. */
    void assignSpotLayer(IconSpot s) {
        s.layer = spots.size() % 3;
        s.anchorX = layerAnchorFor(s.x, LAYER_F[s.layer]);
    }
    /** Enemy runtime. kind = EK_*. state: 0 active, 1 still shell, 2 shell-slide,
     *  3 bot-pause(spikes out), 4 downed (bot timer), 5 gone, 6 charger dash,
     *  7 carried by the hero, 8 defeated (flipping off screen). subT: charger timer. */
    static class Enemy {
        int kind; float x, surfY, dir = 1, speed, minX, maxX;
        int state = 0; float stateT = 0f, subT = 0f, legPh = 0f, phase = 0f;
        float hopY, hopVy = 0f, hopVx = 0f; boolean hopAir = false;
        // v0.5.1 gravity + edge awareness: vy/airborne drive the fall; sL/sR is
        // the span of the surface currently stood on (re-derived at every
        // landing); ridePlat is that surface when it is a platform (movers
        // carry the enemy). minX/maxX are now only a patrol PREFERENCE — the
        // live bounds are their intersection with [sL, sR-4.4].
        float vy = 0f; boolean airborne = false;
        float sL = 0f, sR = 0f; Plat ridePlat = null;
        float slideV = 26f;                    // v0.5: shell slide speed (kick 26, throw 30)
        float deadDy = 0f, deadVy = 0f;        // v0.5: flip-off defeat animation
        String bubble = null; float bubbleT = 0f;
        float feetY(float t) { return kind == EK_HOPPER ? hopY : kind == EK_WINGED ? surfY + (float) Math.sin(t * 2.1f + phase) * 1.1f : surfY; }
        boolean turtleFamily() { return kind >= EK_WALKER && kind <= EK_WINGED || kind == EK_CHARGER; }
    }
    /** v0.5 power-up runtime. kind = PW_*; x,y = the surface it hovers over. */
    static class Power { int kind; float x, y; boolean got = false; }
    final List<Plat> plats = new ArrayList<>();
    final List<Block> blocks = new ArrayList<>();
    final List<Solid> solids = new ArrayList<>();
    final List<Spring> springs = new ArrayList<>();
    final List<Haz> hazards = new ArrayList<>();
    final List<CoinP> coinPs = new ArrayList<>();
    final List<IconSpot> spots = new ArrayList<>();
    final List<Enemy> enemies = new ArrayList<>();
    final List<Power> powers = new ArrayList<>();
    final List<Prop> props = new ArrayList<>();
    // ---- v1.3 PHASE B: SPACES (GEAR_AND_GATES_DESIGN §3/§4) ----
    /** A live door: course doors (exit=false) open the room of the same
     *  variant; room doors (exit=true) return to the course. */
    static class DoorR { float x, y; int roomId; boolean exit; }
    /** A live Star Shard pickup. zone < 0 = a custom level's shard: it
     *  sparkles and pays coins but never writes prefs (§1.6 honesty). */
    static class ShardR { float x, y; int zone, bit; boolean got; }
    /** A reward chest. reward: 0 gear (param = gear idx), 1 shard
     *  (param = shard bit), 2 Star Spark cache, 3 coin stash (param = coins). */
    static class ChestR { float x, y; int reward, param; boolean opened; }
    final List<DoorR> doors = new ArrayList<>();
    final List<ShardR> shardRs = new ArrayList<>();
    final List<ChestR> chests = new ArrayList<>();
    /** v1.6 (GEAR_AND_GATES §5): a live warp tube. variant 0..3 = an
     *  in-level pair id — the ride swaps the hero to the OTHER tube in
     *  this level with the same variant (pair resolved at build; an
     *  unpaired tube honestly leads nowhere). variant >= 8 = a world
     *  link (link = variant - 8): destLevel is the link's other level,
     *  rideable only once that level is unlocked; discovery (found) is
     *  permanent per end in prefs warp_<link>_<end>. veiled = hidden
     *  behind a breakable crack panel (W0's L3 end) until the panel
     *  breaks. */
    static class TubeR {
        float x, y; int variant; boolean world, found, veiled;
        TubeR pair; int destLevel = -1, link = -1, end = 0;
        TubeR(float x, float y, int v, boolean veil) { this.x = x; this.y = y; variant = v; veiled = veil; }
    }
    final List<TubeR> tubes = new ArrayList<>();
    /** v1.6 (§5.3): the world links — W0 L3<->L11, W1 L6<->L15, W2 L9<->L18. */
    static final int[][] WARP_LINKS = {{2, 10}, {5, 14}, {8, 17}};
    TubeR promptTube = null, pendingTube = null;
    float tubeFade = 0f, tubeCdT = 0f; boolean tubeSwapped = false;   // v1.6: the ride veil + the post-arrival ▲ cooldown
    List<LObj>[] srcRooms = null;      // room sources in room-local coords, set per build
    boolean curCustom = false;         // the current build came from a custom file
    boolean inRoom = false;            // the hero is inside a room strip (§3.2)
    int roomId = -1;
    float roomX0 = 0f;                 // strip x of the current room
    float roomReturnX = 0f, roomReturnY = 0f, roomEntryX = 0f;
    final int[] roomBase = new int[16];   // runtime list sizes recorded at room entry
    boolean roomStashTaken = false, roomSparkTaken = false;   // per-run room reward flags (§3.3)
    float stripEndW = 0f;              // rightmost x of the room strips (sky span)
    DoorR pendingDoor = null;          // the door being faded through
    float doorFade = 0f;               // >0 while a door transition fade runs
    boolean roomDark = false;          // the current room is a darkness volume (§3.4/§8)
    int arenaWave = 0;                 // Enemy Arena room state: 0 idle, 1/2 waves, 3 cleared
    float arenaT = 0f;                 // delay before the next wave lands
    final List<Solid> roomLock = new ArrayList<>();   // arena lock wall solids
    int[] shardMask = new int[5];   // STAR SHARDS per zone, 4-bit (§4.1)
    boolean genSecrets = true;         // false only while reproducing the v1.2 seeded layout (migration)
    boolean genBosses = true;          // v1.4: false only while reproducing the v1.2/v1.3 seeded layouts (migration)
    boolean genBossesD = true;         // v1.6: false only while reproducing the v1.5 seeded layout (Phase D arenas off)
    boolean genTubes = true;           // v1.6: false only while reproducing the v1.5 seeded layout (warp tubes off)
    float courseW = 0f;                // the course's own width — par is pinned to it (§3.2)
    final List<LObj> structs = new ArrayList<>();   // stairs/slopes kept for drawing
    static class Particle { float x, y, vx, vy, life, max, size; int color; }
    final List<Particle> parts = new ArrayList<>();
    final List<Particle> amb = new ArrayList<>();
    final List<float[]> clouds = new ArrayList<>();
    // v0.98: decorative (non-tappable) clouds per parallax layer.
    // Entry: [anchorX (layer space), y (rows), w (cells), driftSpeed, layer].
    final List<float[]> deco = new ArrayList<>();
    final List<float[]> stars = new ArrayList<>();
    float ambClock = 0f;

    // hero (v0.3: velocity-based gamepad physics)
    float hx = 6, hy = 0, hvy = 0, hvx = 0, prevHy = 0;
    boolean hOnGround = true, hFace = true;
    Plat standPlat = null;
    float coyoteT = 0f, jumpBufT = 0f; boolean jumpHeld = false, jumpCutDone = true;
    float jumpAge = 9f;   // v0.4.1: seconds since the current jump fired (cut guard)
    int hearts = 3; float invT = 0f, spawnFxT = 0f;
    // ---------- v0.5 hero power / shell state ----------
    float starT = 0f;              // Star Spark: invincibility + speed, seconds left
    float bigT = 0f;               // Power Berry: big mode, seconds left
    Enemy carrying = null;         // still shell currently held overhead (B to throw)
    float fallVy = 0f, fallPrevFeet = 0f;  // impact capture for the stomp test:
                                           // hvy / prevHy sampled BEFORE the floor
                                           // resolution zeroes hvy on a ground landing
    float startX = 5, startY = 0;
    float groundY;
    // ---------- v0.9 CHARACTER STATE ----------
    int selChar = 0;               // the player's selected cast member (prefs "char")
    int heroChar = 0;              // the character THIS run is played as (teasers use the level's design char)
    boolean djUsed = false;        // PAX: double jump spent this airborne period
    float hoverT = 2.2f;           // BOLT: hover-jet meter (seconds), refills on landing
    static final float HOVER_MAX = 2.2f;
    boolean climbing = false;      // NOVA: currently on a wall
    float climbTop = 0f, climbBot = 0f, climbFaceX = 0f; int climbDir = 0;   // the face being climbed
    boolean pounding = false;      // GEARBEARD: ▼ in air — this fall is a ground pound
    float dashT = 0f, dashDir = 1f, dashCdT = 0f; boolean airDashUsed = false;   // VEX dash
    // ---------- v1.5 ANIMATION STATE (presentation only — physics never reads any of this) ----------
    float runPhase = 0f;         // run-cycle phase in frames, advanced by DISTANCE (WIRING §3)
    int runIdxPrev = -1;         // last run frame index (contact-frame detection)
    float fallT = 0f;            // sustained-fall clock: the fall pose needs vy > 2 for 60ms
    float flipT = 0f;            // NANDO: double-jump flip window (0.28s from the kick)
    float squashT = 0f;          // landing squash clock (0.09s, WIRING §5.1)
    float dashHoldT = 0f;        // VEX: dash pose holds 80ms past the dash (WIRING §3)
    float skidDustT = 0f;        // skid heel-dust emitter clock
    boolean hoverActive = false; // BOLT: the jets actually burned this step
    boolean skidding = false;    // grounded hard reversal (set in updateLevel, read at draw)

    // ================= v1.2 GEAR & GATES — PHASE A: GEAR CORE =================
    /** The eight permanent gear pieces (GEAR_AND_GATES_DESIGN §1.1). All
     *  passive, always on once earned, per-save in prefs "gear_0..7".
     *  Phase A ships the CORE ONLY: state, effect hooks, the inventory
     *  panel, and the gear-gate object. NOTHING in the seeded levels
     *  grants gear yet — sources arrive in Phases B-D (door rooms,
     *  vaults, sub-boss drops). There is NO debug grant and never will
     *  be: Jeff's ruling (2026-12-07) — "Secrets should be earned." */
    static final int G_MAGNET = 0, G_SOLES = 1, G_LANTERN = 2, G_TANK = 3,
            G_AEGIS = 4, G_FEATHER = 5, G_CHARM = 6, G_ANCHOR = 7;
    static final String[] GEAR_NAMES = {
        "MAGNET COIL", "SPRING SOLES", "GLOW LANTERN", "HEART TANK",
        "AEGIS PLATING", "DRIFT FEATHER", "FURNACE CHARM", "SECOND-STAR ANCHOR",
    };
    static final String[] GEAR_FX = {   // the inventory effect cards (§1.1, shortened)
        "LOOSE COINS WITHIN 3.5 CELLS FLY TO YOU.",
        "JUMPS ARE 6% STRONGER. EVERYWHERE, FOREVER.",
        "LIGHT RADIUS 11 IN DARK PLACES. GLINTS SHOW FROM FARTHER.",
        "EVERY RUN STARTS WITH 4 HEARTS.",
        "THE FIRST HAZARD HIT EACH RUN COSTS NO HEART.",
        "FALLS CAP AT GLIDE SPEED. AIR STEERING IS KINDER.",
        "FIRE VENTS CAN'T BURN YOU. ANY HERO.",
        "ONE PIT FALL PER RUN RESPAWNS FREE.",
    };
    static final String[] GEAR_HINT = {   // silhouette hints: the ZONE, never the spot (§1.5)
        "SOMEWHERE IN THE PIXEL PLAINS...",
        "SOMEWHERE IN THE PIXEL PLAINS...",
        "SOMEWHERE IN THE PIXEL PLAINS...",
        "SOMEWHERE IN THE CIRCUIT CAVERNS...",
        "SOMEWHERE IN THE CIRCUIT CAVERNS...",
        "SOMEWHERE IN THE SKY CIRCUIT...",
        "SOMEWHERE IN THE GEARWORKS DEPTHS...",
        "SOMEWHERE IN THE STAR NEXUS CASTLE...",
    };
    static final int[] GEAR_COL = {
        0xFFFFD23F, 0xFF46C93C, 0xFFFFB03A, 0xFFE63946,
        0xFF7FB2E5, 0xFF2EC4B6, 0xFFFF7A1C, 0xFFB388FF,
    };
    final boolean[] gearOwned = new boolean[8];
    boolean aegisArmed = false;    // G4 charge: re-forged at every buildForPlay
    boolean anchorUsed = false;    // G7 charge: spent for this run
    float gearBumpT = 0f;          // "NEEDS: ..." plaque throttle for gear gates
    /** THE ownership API (§1.6): the ONLY way effects read gear. Returns
     *  false in builder TEST/WATCH, DEMO, ATTRACT and INTRO (aiMode != 0)
     *  and in any testMode run — teasers show the game's true difficulty
     *  and customs earn nothing. Display code (the panel) reads gearOwned
     *  directly; every EFFECT goes through here. */
    boolean gearOn(int g) { return gearOwned[g] && aiMode == 0 && !testMode; }
    /** Earn a piece (Phases B-D call this from pickups/drops). Written
     *  with commit(), not apply(): gear is once-per-playthrough data —
     *  a crash after the banner must not un-earn it (§1.6). Phase B's
     *  ONLY caller is openChest() — there is no debug grant, ever. */
    void grantGear(int g) {
        if (gearOwned[g]) return;
        gearOwned[g] = true;
        prefs.edit().putBoolean("gear_" + g, true).commit();
    }
    int gearCount() { int n = 0; for (boolean b : gearOwned) if (b) n++; return n; }
    /** G2 hook: the light radius darkness volumes punch around the
     *  hero (base 5, Lantern 11). Consumed by the L7 Dark Gauntlet room
     *  (Phase B) and the L8 arena (Phase C); glintRange feeds the shard
     *  cue language (§4.3). */
    float lightRadius() { return gearOn(G_LANTERN) ? 11f : 5f; }
    float glintRange() { return gearOn(G_LANTERN) ? 14f : 7f; }
    /** G3 hook: hearts a fresh run starts with (death restarts included).
     *  v1.3: the 10-shard tier (Shard Heart, §4.2) adds +1 on top in real
     *  play, capped at 5 — Tank + tier together top out at the cap. */
    int runStartHearts() {
        int h = gearOn(G_TANK) ? 4 : 3;
        if (aiMode == 0 && !testMode && shardTotal() >= 10) h = Math.min(5, h + 1);
        return h;
    }
    // ---- v1.3 STAR SHARDS (§4): per-zone 4-bit masks in prefs. Bits:
    // 0/1 = the zone's two cloud vaults, 2 = its door room, 3 = its
    // sub-boss arena nook (zones 1-4 land in Phases C/D; zone 5's nook
    // is King Gear's bridge, live in Phase B). ----
    int shardTotal() { int n = 0; for (int z = 0; z < 5; z++) n += Integer.bitCount(shardMask[z]); return n; }
    int zoneShardCount(int z) { return Integer.bitCount(shardMask[z]); }
    /** Tier effects read through this gate so AI/TEST/demo never feel
     *  them (§4.2): 5 = Shard Magnet, 10 = Shard Heart, 15 = Shard
     *  Spark, 20 = Shard Crown. */
    boolean shardTier(int n) { return aiMode == 0 && !testMode && shardTotal() >= n; }
    /** Earn a shard (real play only — callers gate on aiMode/testMode).
     *  commit(), like gear: once-per-playthrough data. Completing a
     *  zone (4/4) pays the one-time 100 coins here, at the transition —
     *  the mask can only fill each bit once, so it can never re-pay. */
    void grantShard(int zone, int bit) {
        if (zone < 0 || zone > 4 || bit < 0 || bit > 3) return;
        if ((shardMask[zone] & (1 << bit)) != 0) return;
        boolean completes = zoneShardCount(zone) == 3;
        shardMask[zone] |= (1 << bit);
        prefs.edit().putInt("shards_" + zone, shardMask[zone]).commit();
        if (completes) { addCoins(100); showToast("ZONE " + (zone + 1) + " SHARDS COMPLETE! +100 COINS"); }
    }
    /** Which shard bits a SEEDED level holds (map tells, §4.3): bit
     *  indices within the level's own zone. Mirrors authorSecrets /
     *  authorRoom exactly — keep the two in step. */
    static int levelShardBits(int idx) {
        switch (idx) {
            case 1: return 0b0101;    // L2: vault A + door room
            case 2: return 0b0010;    // L3: vault B
            case 3: return 0b1000;    // L4: BRAMBLEBACK arena nook (v1.4)
            case 4: return 0b0001;    // L5: vault A
            case 6: return 0b0110;    // L7: vault B + door room
            case 7: return 0b1000;    // L8: VOLTCLAW arena nook (v1.4)
            case 8: return 0b0001;    // L9: vault A
            case 9: return 0b0100;    // L10: door room
            case 10: return 0b0010;   // L11: vault B
            case 11: return 0b1000;   // L12: GALEHAWK arena nook (v1.6)
            case 12: return 0b0001;   // L13: vault A
            case 13: return 0b0100;   // L14: door room
            case 14: return 0b0010;   // L15: vault B
            case 15: return 0b1000;   // L16: FORGEMASTER arena nook (v1.6)
            case 16: return 0b0001;   // L17: vault A
            case 17: return 0b0100;   // L18: door room
            case 18: return 0b0010;   // L19: vault B
            case 19: return 0b1000;   // L20: King Gear bridge nook
            default: return 0;
        }
    }
    // gear-gate runtime rects: [x0, top, x1, bottom, gearIdx] — collision
    // only (floor / head-bump / side push-out, like climbRects but never
    // climbable). Open state is evaluated LIVE via gearGateSolid().
    final List<float[]> gearRects = new ArrayList<>();
    boolean gearGateSolid(float[] r) { return !(aiMode != 0 || testMode || gearOwned[(int) r[4]]); }
    // GEAR inventory panel (pause menu + world map)
    boolean gearOpen = false; int gearSel = -1;
    final RectF btnPauseGear = new RectF(), btnGearMap = new RectF(),
            btnGearClose = new RectF();
    final RectF[] gearCellRects = new RectF[8];
    { for (int i = 0; i < 8; i++) gearCellRects[i] = new RectF(); }
    static final java.util.Map<Character, Integer> GEAR_HEART_PAL_LIT = new java.util.HashMap<>();
    static final java.util.Map<Character, Integer> GEAR_HEART_PAL_DIM = new java.util.HashMap<>();
    static {
        GEAR_HEART_PAL_LIT.put('R', 0xFFE63946); GEAR_HEART_PAL_LIT.put('W', 0xFFF2F5FF);
        GEAR_HEART_PAL_DIM.put('R', 0xFF23232E); GEAR_HEART_PAL_DIM.put('W', 0xFF23232E);
    }
    boolean guardOn() { return heroChar == CH_GEAR && padD && hOnGround; }       // GEARBEARD shell guard
    // cast-select UI (start screen selector + map CAST panel + intro card row)
    final RectF[] startCastRects = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};
    final RectF[] cardCastRects = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};
    final RectF[] castRowRects = {new RectF(), new RectF(), new RectF(), new RectF(), new RectF()};
    final RectF btnCast = new RectF(), btnCastClose = new RectF();
    boolean castOpen = false;
    float aiLastY = 0f;            // v0.9: stuck sampling tracks vertical movement too (climbing)
    boolean aiHoverHold = false, aiPoundArm = false;   // v0.9 AI ability state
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
        // v0.8: the deck centre column now carries the DOCK row at the top;
        // the cross/diamond sit a little lower and slightly smaller.
        float cy = viewH + deckH * 0.58f;
        layoutDockRow(dockDeckRects, W / 2f, viewH + deckH * 0.085f, Math.min(C * 3.1f, deckH * 0.24f));
        // D-pad cross on the left of the deck (arm length clamped so the cross
        // never runs off the left edge on narrow screens)
        dpadCx = W * 0.185f; dpadCy = cy;
        dpadArm = Math.min(deckH * 0.28f, W * 0.17f);   // centre -> tip of one arm
        dpadThick = deckH * 0.21f;                 // arm thickness
        float t = dpadThick / 2f, a = dpadArm;
        padLeft.set(dpadCx - a, dpadCy - t, dpadCx - t, dpadCy + t);
        padRight.set(dpadCx + t, dpadCy - t, dpadCx + a, dpadCy + t);
        padUp.set(dpadCx - t, dpadCy - a, dpadCx + t, dpadCy - t);
        padDown.set(dpadCx - t, dpadCy + t, dpadCx + t, dpadCy + a);
        // action diamond on the right: X top, Y left, A right, B bottom (SNES layout).
        // Radius/spread are width-clamped so A always fits inside the screen.
        btnCx = W * 0.80f; btnCy = cy;
        btnR = Math.min(deckH * 0.135f, W * 0.062f); btnSpread = btnR * 1.55f;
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
        // (v0.8: moved below the dock row, slightly slimmer, still tappable)
        float pw = C * 4.9f, ph = C * 1.2f, py = viewH + deckH * 0.44f;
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
    final List<List<LObj>> redoStack = new ArrayList<>();   // v1.8 (§3.1): mirror of undoStack
    int edSel = -1;                       // selected object index in edObjs
    // v1.8 BUILDER 2.0 P1 (§3.2): multi-select. edSelSet holds the set when
    // >= 2 objects are selected; edSel stays the primary (last-touched).
    // INDEX DISCIPLINE (the §3.2 rule, written on the code): move/flip
    // mutate in place (indices stable); delete / duplicate / paste / undo /
    // redo / load CLEAR or REBUILD the set explicitly per op — see
    // clearEdSel() and the group ops. Nothing else may hold an index
    // across a structural edit.
    final java.util.LinkedHashSet<Integer> edSelSet = new java.util.LinkedHashSet<>();
    // v1.8 (§2.1/§3.4): the PLACE | MARQUEE | FILL tool segmented control.
    static final int ED_PLACE = 0, ED_MARQUEE = 1, ED_FILL = 2;
    int edTool = ED_PLACE;
    // v1.8 (§3.3): in-memory clipboard — deep copies + the selection bbox
    // origin (cell space). Never written to disk; survives slot switches
    // and ROOM mode both ways inside the editor session.
    final List<LObj> edClip = new ArrayList<>();
    float edClipOX = 0f, edClipOY = 0f;
    boolean pasteArmed = false;
    // v1.8 (§3.2/§3.4): marquee + fill drag state (cell coords)
    boolean mqActive = false; float mqX0 = 0f, mqY0 = 0f, mqX1 = 0f, mqY1 = 0f;
    boolean fillActive = false; float fillX0 = 0f, fillY0 = 0f, fillX1 = 0f, fillY1 = 0f;
    // v1.8 (§3.6): zoom — a canvas transform over the editor's world layer
    // ONLY (chrome draws outside it). Session state, never persisted.
    float edZoom = 1f;
    boolean pinchActive = false; float pinchD0 = 1f, pinchZ0 = 1f;
    long lastZoomTapMs = 0;
    // group-drag start positions (for the pinch-cancel restore, §3.6)
    int[] dragIdxs = null; float[] dragStartXs = null, dragStartYs = null;
    // v1.8 (§3.10): library search query (EditText bridge mode 3) + RECENT
    String libQuery = "";
    final RectF edBtnLibSearch = new RectF(), edBtnLibSearchX = new RectF();
    final RectF libSearchRectScratch = new RectF();
    int edTipsCache = -1;                 // prefs ed_tips bitmask (lazy)
    // v1.8 (§3.13): autosave draft scheduling + the pending-draft prompt
    long edDraftDueMs = 0; volatile boolean edDraftWriting = false;   // v2.2 (SHOULD-2): volatile — the writer thread clears it, the UI thread reads it
    List<LObj> edDraftObjs = null; List<LObj>[] edDraftRooms = null; float edDraftWorldW = 0f;
    final RectF edBtnRedo = new RectF();
    final RectF tbCopy = new RectF(), edBtnPaste = new RectF(), edBtnPasteDone = new RectF();
    final RectF edToolPlace = new RectF(), edToolMarquee = new RectF(), edToolFill = new RectF();
    final RectF edBtnZoomIn = new RectF(), edBtnZoomOut = new RectF(), edZoomBox = new RectF();
    final android.graphics.Path edClipPath = new android.graphics.Path();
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
    final RectF tbRoom = new RectF();   // v1.3: the door's ROOM button (§3.5)
    // v1.3 builder ROOM mode (§3.5): editing a door's room swaps the
    // course list for the room's own 54-cell list, and back.
    boolean edRoomMode = false; int edRoomId = 0;
    List<LObj> edCourseStash = null; float edCourseW = 0f;
    List<LObj>[] edRooms = null;
    float appTrayScroll = 0f;
    // ---------- v0.5 editor: wide world + deck chrome ----------
    float edCamX = 0f;                 // editor camera (cells) for wide levels
    float edWorldW = COLS;             // width of the level being edited
    int edPanDir = 0;                  // -1/0/+1 while a PAN button is held
    final RectF edBtnLib = new RectF(), edBtnWatch = new RectF(), edBtnDone = new RectF(),
            edBtnPanL = new RectF(), edBtnPanR = new RectF(), edMini = new RectF(),
            edBtnLibClose = new RectF();
    boolean miniDrag = false;

    // ================= v1.9 BUILDER 2.0 P2 (§3.5/§3.7/§3.8/§3.9/§3.11/§3.12) =================
    final RectF edBtnSettings = new RectF(), edTitleRect = new RectF(), edBtnVerify = new RectF();
    String edTitleText() {
        String nm = edMeta != null && !edMeta.name.isEmpty() ? edMeta.name.toUpperCase(Locale.US)
                : LEVELS[editLevel].name.toUpperCase(Locale.US);
        return (editLevel + 1) + " " + nm + (customSet.contains(editLevel) ? " *" : "");
    }
    // ---- TEST FROM HERE (§3.7): session-only spawn override ----
    boolean edTestHeld = false, edTestLpFired = false; long edTestDownMs = 0;
    boolean spawnPlacing = false, testSpawnSet = false;
    int spawnRoom = -1; float spawnX = 0f, spawnY = 0f;
    // ---- STAMPS (§3.5) ----
    int stampArmed = -1;
    static class StampDef {
        final String name, tip; final List<LObj> objs; final float minDx, spanW, up;
        StampDef(String n, String t, List<LObj> o, float mn, float sw, float up) {
            name = n; tip = t; objs = o; minDx = mn; spanW = sw; this.up = up;
        }
    }
    static LObj so(int type, float dx, float dy, int variant, int w, float rng) {
        LObj o = new LObj(type, dx, dy); o.variant = variant; o.w = w; o.rng = rng; return o;
    }
    static final List<StampDef> STAMPS = buildStamps();
    static List<StampDef> buildStamps() {
        List<StampDef> out = new ArrayList<>();
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_PLAT, 0.5f, -4.2f, 6, 4, 0)); o.add(so(O_PLAT, 5.5f, -4.2f, 6, 4, 0));
          o.add(so(O_COIN, 3, -5.8f, 0, 1, 0)); o.add(so(O_COIN, 5, -5.8f, 0, 1, 0)); o.add(so(O_COIN, 7, -5.8f, 0, 1, 0));
          out.add(new StampDef("PIT AID — CHAIN", "CHAIN SET! HOP THE PLATFORMS — MOVE IT OVER ANY PIT", o, 0, 10, 5.8f)); }
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_MOVING, 2, -3.2f, 0, 6, 0));
          o.add(so(O_COIN, 3, -5, 0, 1, 0)); o.add(so(O_COIN, 5, -5, 0, 1, 0)); o.add(so(O_COIN, 7, -5, 0, 1, 0));
          out.add(new StampDef("PIT AID — FERRY", "FERRY SET! RIDE IT ACROSS — IT SWEEPS 6 CELLS EACH WAY", o, 0, 10, 5)); }
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_STAIRS, 0, 0, 0, 6, 0)); o.add(so(O_PLAT, -2, -3.4f, 6, 12, 0));
          o.add(so(O_COIN, 1, -5.2f, 0, 1, 0)); o.add(so(O_COIN, 3, -5.2f, 0, 1, 0)); o.add(so(O_COIN, 5, -5.2f, 0, 1, 0));
          out.add(new StampDef("STAIR SET", "STAIRS + BRIDGE! CLIMB UP, CROSS OVER", o, -2, 12, 5.2f)); }
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_GROUND, 0, 0, 0, 5, 0)); o.add(so(O_TUBE, 1, 0, 1, 3, 0));
          o.add(so(O_GROUND, 12, 0, 0, 5, 0)); o.add(so(O_TUBE, 13, 0, 1, 3, 0));
          out.add(new StampDef("TUBE PAIR", "TUBE PAIR! SAME VARIANT = PARTNERS — TAP ▲ ON ONE TO RIDE", o, 0, 17, 4)); }
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_SPRING, 0, 0, 0, 3, 0));
          o.add(so(O_PLAT, -1, -11.5f, 1, 8, 0)); o.add(so(O_PLAT, 6, -16.5f, 1, 8, 0)); o.add(so(O_PLAT, 13, -21, 1, 12, 0));
          o.add(so(O_SHARD, 18, -21, 0, 2, 0));
          o.add(so(O_COIN, 1.5f, -6, 0, 1, 0)); o.add(so(O_COIN, 1.5f, -11, 0, 1, 0)); o.add(so(O_COIN, 1.5f, -15.5f, 0, 1, 0));
          out.add(new StampDef("VAULT STARTER", "VAULT SET! BOUNCE THE SPRING, CLIMB THE PLATS, CLAIM THE SHARD", o, -1, 26, 21)); }
        { List<LObj> o = new ArrayList<>();
          o.add(so(O_GROUND, 0, 0, 0, 44, 0));
          o.add(so(O_SOLID, 2, -3, 0, 3, 0)); o.add(so(O_SOLID, 4, -3, 0, 3, 0)); o.add(so(O_SOLID, 4, -6, 0, 3, 0));
          o.add(so(O_PLAT, 7, -6.8f, 1, 7, 0));
          o.add(so(O_SOLID, 40, -3, 0, 3, 0)); o.add(so(O_SOLID, 37, -3, 0, 3, 0)); o.add(so(O_SOLID, 37, -6, 0, 3, 0));
          o.add(so(O_PLAT, 30, -6.8f, 1, 7, 0));
          o.add(so(O_SOLID, 44, -3, 0, 3, 0)); o.add(so(O_SOLID, 44, -6, 0, 3, 0)); o.add(so(O_SOLID, 44, -9, 0, 3, 0));
          out.add(new StampDef("ARENA SHELL", "ARENA SHELL! A FIGHT PIT WITH PERCHES — CUSTOMS GET NO BOSS, SO STOCK IT WITH ENEMIES", o, 0, 47, 9)); }
        { List<LObj> o = new ArrayList<>();
          float[] dys = {-2, -4, -5.5f, -6, -5.5f, -4, -2};
          for (int i = 0; i < 7; i++) o.add(so(O_COIN, i * 2, dys[i], 0, 1, 0));
          out.add(new StampDef("COIN ARC", "COIN ARC! A RAINBOW OF COINS — ARC IT OVER A JUMP", o, 0, 13, 6)); }
        return out;
    }
    int stampIndexAt(float x, float y) {
        float box = itemBox(), gap = C * 0.8f;
        float ix = C * 0.7f - trayScroll;
        for (int i = 0; i < STAMPS.size(); i++) {
            if (x >= ix && x <= ix + box && y >= trayStripY() && y <= trayStripY() + box) return i;
            ix += box + gap;
        }
        return -1;
    }
    /** The stamp origin (its ground-line cell) for a tapped cell, clamped
     *  so the whole chunk lands inside the edited space. */
    float[] stampOrigin(StampDef d, float cx, float cy) {
        float ox = Math.max(-d.minDx, Math.min(edWorldW - d.minDx - d.spanW, snap(cx)));
        float oy = Math.max(d.up + 2, Math.min(rows - 2, snap(cy)));
        return new float[]{ox, oy};
    }
    /** Placement (§3.5): the stamp expands to ordinary objects — one undo
     *  step, the placed group becomes the selection, nothing about the
     *  JSON changes (a stamp is just objects). */
    void placeStamp(int si, float cx, float cy) {
        StampDef d = STAMPS.get(si);
        float[] or = stampOrigin(d, cx, cy);
        pushUndo();
        clearEdSel();
        for (LObj s : d.objs) {
            LObj o = s.copy(); o.x += or[0]; o.y += or[1];
            if (o.type == O_GROUND) o.y = groundY;
            edObjs.add(o);
            edSelSet.add(edObjs.size() - 1);
        }
        edSel = edObjs.size() - 1;
        markDirty(); edTap(); editorRebuild();
        showToast(d.tip);
    }
    void drawStampPreview(Canvas cv, StampDef d, float bx, float by, float box) {
        float minX = 1e9f, minY = 1e9f, maxX = -1e9f, maxY = -1e9f;
        List<float[]> boxes = new ArrayList<>();
        for (LObj s : d.objs) {
            LObj t = s.copy(); t.x = s.x; t.y = s.y + 24;   // lift into positive space for bboxOf
            float[] bb = bboxOf(t);
            boxes.add(bb);
            minX = Math.min(minX, bb[0]); minY = Math.min(minY, bb[1]);
            maxX = Math.max(maxX, bb[0] + bb[2]); maxY = Math.max(maxY, bb[1] + bb[3]);
        }
        float fit = Math.max(maxX - minX, maxY - minY) + 1.2f;
        float sc = (box * 0.92f) / (fit * C);
        cv.save();
        cv.clipRect(bx, by, bx + box, by + box);
        cv.translate(bx + box / 2f, by + box / 2f);
        cv.scale(sc, sc);
        cv.translate(-(minX + maxX) / 2f * C, -(minY + maxY) / 2f * C);
        for (LObj s : d.objs) { LObj t = s.copy(); t.y = s.y + 24; drawObjStandalone(cv, t); }
        cv.restore();
    }
    // ---- TEST FROM HERE (§3.7) ----
    /** The surface a spawn marker drops to: the highest standable top at
     *  or below the tapped cell, within 12 cells (the checker's own
     *  surface extraction, so the editor and VERIFY agree). */
    float spawnSurfaceAt(List<LObj> objs, float cx, float cy) {
        List<float[]> sp = new ArrayList<>(), cl = new ArrayList<>();
        List<VSurf> surfs = verifySurfaces(objs, sp, cl);
        float best = Float.NaN;
        for (VSurf s : surfs) {
            float topY = groundY - s.h;
            if (cx >= s.x0 - 0.5f && cx <= s.x1 + 0.5f && topY >= cy - 0.01f && topY <= cy + 12f)
                if (Float.isNaN(best) || topY < best) best = topY;
        }
        return best;
    }
    void setSpawnMarker(float cx, float cy) {
        float sy = spawnSurfaceAt(edObjs, cx, cy);
        if (Float.isNaN(sy)) { showToast("NO GROUND BELOW — PICK ANOTHER SPOT"); sfx(Snd.BUMP); return; }
        spawnRoom = edRoomMode ? edRoomId : -1;
        spawnX = cx; spawnY = sy;
        testSpawnSet = true; spawnPlacing = false;
        edTap();
        showToast("SPAWN SET — TAP TEST TO PLAY FROM HERE");
    }
    /** Apply the spawn override AFTER a TEST/WATCH build. Session-only:
     *  the level file is never touched (§3.7). */
    boolean applySpawn() {
        if (!testSpawnSet) return true;
        if (spawnRoom >= 0) {
            DoorR target = null;
            for (DoorR d : doors) if (!d.exit && d.roomId == spawnRoom) { target = d; break; }
            if (target == null) return false;
            enterRoom(target);
            hx = roomX0 + spawnX; hy = spawnY;
        } else {
            hx = spawnX; hy = spawnY;
        }
        prevHy = hy; hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
        lastSafeX = hx; lastSafeY = hy;
        camX = inRoom ? roomX0 : Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        return true;
    }
    // ---- SETTINGS (§3.9) ----
    boolean edSettingsOpen = false;
    String settingsHint = "EVERY ROW IS OPTIONAL — DEFAULT KEEPS THE SLOT'S OWN.";
    final RectF setNameRow = new RectF(), setParRow = new RectF(),
            setBtnDup = new RectF(), setBtnDel = new RectF(), setBtnExport = new RectF(), setBtnClose = new RectF();
    boolean parDragging = false;
    public void onLevelNameText(String s) {
        if (!edSettingsOpen) return;
        String clean = s == null ? "" : s.trim();
        if (clean.length() > 24) clean = clean.substring(0, 24);
        edMeta.name = clean;
        markDirty(); edTap();
        settingsHint = clean.isEmpty() ? "NAME CLEARED — THE SLOT'S NAME SHOWS AGAIN."
                : "NAMED! THE MAP, THE CARD AND THE PICKER ALL SAY IT.";
        showToast(clean.isEmpty() ? "NAME CLEARED" : "LEVEL NAMED: " + clean.toUpperCase(Locale.US));
    }
    // ---- PICKER (§3.11) + IMPORT (§3.12) ----
    boolean pickerOpen = false;
    int pickerMode = 0;              // 0 open a level, 1 duplicate target, 2 import target
    int pickerSource = -1;
    int pickerDownIdx = -1; long pickerDownMs = 0; boolean pickerLpFired = false;
    List<LObj>[] pickerCache = null; float[] pickerW = null;
    int pendingDupTarget = -1, pendingImportTarget = -1;
    List<LObj> impObjs = null; List<LObj>[] impRooms = null; Meta impMeta = null; float impWorldW = COLS;
    final RectF pickerBtnImport = new RectF(), pickerBtnClose = new RectF();
    void openPicker(int mode, int source) {
        pickerOpen = true; pickerMode = mode; pickerSource = source;
        pickerDownIdx = -1; pickerLpFired = false;
        pickerCache = null;   // rebuilt lazily by the draw (fresh files, fresh thumbs)
    }
    void ensurePickerCache() {
        if (pickerCache != null) return;
        @SuppressWarnings("unchecked") List<LObj>[] cache = new List[20];
        pickerW = new float[20];
        for (int i = 0; i < 20; i++) {
            List<LObj> c = loadCustomOrSeeded(i);
            if (c != null) { cache[i] = c; pickerW[i] = customWorldW(i); }
            else { cache[i] = wideSeededObjs(i); pickerW[i] = COLS * 5f; }
        }
        pickerCache = cache;
    }
    /** The picker's per-slot minimap: drawMinimap's block language,
     *  parameterised over an arbitrary object list + rect. */
    void drawMiniInto(Canvas cv, List<LObj> objs, float ww, RectF r) {
        rectPx(cv, r.left, r.top, r.width(), r.height(), th().panel);
        p.setColor(th().edge); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
        cv.drawRect(r.left, r.top, r.right, r.bottom, p);
        p.setStyle(Paint.Style.FILL);
        float sx = r.width() / Math.max(1f, ww);
        float gy = r.top + r.height() * 0.62f, gh = r.height() * 0.3f;
        boolean anyGround = false;
        for (LObj o : objs) if (o.type == O_GROUND) { anyGround = true; break; }
        if (!anyGround) rectPx(cv, r.left + 2, gy, r.width() - 4, gh, 0xFF2E7A3A);
        for (LObj o : objs) {
            float mx = r.left + o.x * sx;
            switch (o.type) {
                case O_GROUND: rectPx(cv, mx, gy, Math.max(2.5f, o.w * sx), gh, 0xFF46C93C); break;
                case O_FLAG: rectPx(cv, mx, r.top + 3, 3, r.height() - 6, 0xFFFFD23F); break;
                case O_START: rectPx(cv, mx, r.top + 3, 3, r.height() - 6, 0xFF2EC4B6); break;
                case O_ENEMY: rectPx(cv, mx, gy - 5, 3, 4, 0xFFE63946); break;
                case O_PLAT: case O_MOVING: case O_CONVEYOR: case O_STAIRS:
                    rectPx(cv, mx, r.top + r.height() * (o.y / Math.max(1f, rows)) - 2, Math.max(2.5f, o.w * sx), 3, 0xFF8A93A6); break;
                case O_STAR: case O_HEART: case O_BERRY: rectPx(cv, mx, gy - 8, 3, 3, 0xFFFFD23F); break;
                default: break;
            }
        }
    }
    String pickerSlotName(int i) {
        if (customSet.contains(i)) {
            Meta m = loadMeta(customFile(i));
            if (!m.name.isEmpty()) return m.name.toUpperCase(Locale.US);
        }
        return LEVELS[i].name.toUpperCase(Locale.US);
    }
    void pickerTap(int idx) {
        if (pickerMode == 0) {
            if (idx == editLevel) { pickerOpen = false; edTap(); return; }
            if (edDirty) { showToast("SAVE OR EXIT FIRST — THEN SWITCH"); sfx(Snd.BUMP); return; }
            pickerOpen = false;
            enterEditor(idx);
        } else if (pickerMode == 1) {
            if (idx == pickerSource) { showToast("THAT'S THE SOURCE SLOT — PICK ANOTHER"); sfx(Snd.BUMP); return; }
            if (customSet.contains(idx)) { pendingDupTarget = idx; modal = "overwrite"; }
            else doDuplicate(pickerSource, idx);
        } else if (pickerMode == 2) {
            if (customSet.contains(idx)) { pendingImportTarget = idx; modal = "overwrite"; }
            else doImport(idx);
        }
    }
    /** Duplicate (§3.11): the file copies VERBATIM (objects + rooms +
     *  meta); the target's draft does not survive being overwritten. */
    void doDuplicate(int src, int dst) {
        try {
            FileInputStream fis = new FileInputStream(customFile(src));
            byte[] buf = new byte[(int) customFile(src).length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) throw new Exception("empty");
            FileOutputStream fos = new FileOutputStream(customFile(dst));
            fos.write(buf, 0, n); fos.close();
            deleteDraft(dst);
            refreshCustomSet();
            pickerCache = null;
            pickerMode = 0; pickerSource = -1;
            showToast("LEVEL " + (src + 1) + " COPIED TO SLOT " + (dst + 1));
            edTap();
            if (dst == editLevel) { pickerOpen = false; enterEditor(dst); }
        } catch (Exception e) { showToast("COPY FAILED — NOTHING CHANGED"); }
    }
    /** Import (§3.12): the validated code's level lands in the slot as a
     *  canonical v4 file (the same builder SAVE uses). */
    void doImport(int idx) {
        String json = buildCustomJson(impObjs, impWorldW, impRooms, impMeta);
        if (json == null) { showToast("IMPORT FAILED — NOTHING CHANGED"); return; }
        try {
            FileOutputStream fos = new FileOutputStream(customFile(idx));
            fos.write(json.getBytes("UTF-8")); fos.close();
            deleteDraft(idx);
            refreshCustomSet();
            pickerCache = null;
            impObjs = null; impRooms = null; impMeta = null;
            pickerOpen = false; pickerMode = 0;
            showToast("LEVEL IMPORTED TO SLOT " + (idx + 1) + "!");
            edTap();
            if (idx == editLevel) enterEditor(idx);
        } catch (Exception e) { showToast("IMPORT FAILED — NOTHING CHANGED"); }
    }
    /** Export (§3.12): MB1. + Base64(gzip(the level's own v4 JSON)). */
    void exportCode() {
        try {
            List<LObj> course = edRoomMode ? edCourseStash : edObjs;
            float w = edRoomMode ? edCourseW : edWorldW;
            String json = buildCustomJson(course, w, editorRoomsSnapshot(), edMeta);
            if (json == null) { showToast("EXPORT FAILED"); return; }
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(bos);
            gz.write(json.getBytes("UTF-8")); gz.close();
            String code = "MB1." + android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    host.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("Mata Bros level", code));
            host.shareText(code);
            showToast("CODE COPIED — " + code.length() + " LETTERS. SHARE IT!");
            settingsHint = "CODE COPIED + SHARED. A FRIEND PASTES IT IN THE PICKER'S IMPORT.";
            edTap();
        } catch (Exception e) { showToast("EXPORT FAILED"); }
    }
    /** Import validation (§3.12): every failure names its step in player
     *  language and changes NOTHING. Success parks the parsed level and
     *  asks the picker for a slot. */
    public void onImportCodeText(String raw) {
        String fail = null;
        List<LObj> objs = null; List<LObj>[] rooms = null; Meta meta = null; float ww = COLS;
        try {
            String s = raw == null ? "" : raw.replaceAll("\\s+", "");
            if (!s.startsWith("MB1.")) fail = "THAT'S NOT A LEVEL CODE — REAL ONES START MB1.";
            else {
                byte[] gz = null;
                try { gz = android.util.Base64.decode(s.substring(4), android.util.Base64.DEFAULT); }
                catch (Exception e) { fail = "THE CODE IS DAMAGED — LETTERS MISSING OR CHANGED"; }
                if (fail == null) {
                    String json = null;
                    try {
                        java.io.ByteArrayInputStream bis = new java.io.ByteArrayInputStream(gz);
                        java.util.zip.GZIPInputStream gis = new java.util.zip.GZIPInputStream(bis);
                        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                        byte[] b = new byte[4096]; int n; long inflated = 0;
                        // v2.2 (CODE_REVIEW MUST-3): bounded read — a real
                        // level code inflates to ~8 KB, so anything past
                        // 2 MB is a zip bomb or corruption, never a level.
                        // Fail with the damaged-code message, change nothing.
                        while ((n = gis.read(b)) > 0) {
                            inflated += n;
                            if (inflated > 2L * 1024 * 1024) { fail = "THE CODE IS DAMAGED — IT WON'T UNPACK"; break; }
                            out.write(b, 0, n);
                        }
                        if (fail == null) json = new String(out.toByteArray(), "UTF-8");
                    } catch (Exception e) { fail = "THE CODE IS DAMAGED — IT WON'T UNPACK"; }
                    if (fail == null) {
                        JSONObject root = null;
                        try { root = new JSONObject(json); } catch (Exception e) { fail = "THE CODE ISN'T A LEVEL AT ALL"; }
                        if (fail == null && root != null) {
                            int v = root.optInt("v", 0);
                            if (v < 1 || v > 4) fail = "THIS CODE IS FROM A NEWER BUILDER — UPDATE THE GAME FIRST";
                            else {
                                objs = parseCustomRoot(root, true);
                                if (objs == null) fail = "THE LEVEL INSIDE IS BROKEN — IT NEEDS A STAR FLAG";
                                else {
                                    rooms = loadRoomsJson(root);
                                    meta = loadMetaJson(root);
                                    ww = Math.max(COLS, Math.min(400f, (float) root.optDouble("worldW", COLS)));
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) { fail = "THE CODE IS DAMAGED — IT WON'T UNPACK"; }
        if (fail != null) { showToast(fail); sfx(Snd.BUMP); return; }
        impObjs = objs; impRooms = rooms; impMeta = meta; impWorldW = ww;
        pickerMode = 2; pickerSource = -1;
        showToast("CODE OK! TAP A SLOT TO PUT THE LEVEL IN");
        edTap();
    }
    // ---- VERIFY (§3.8) ----
    boolean verifyOpen = false, verifyAiRun = false;
    String verifyAiLine = null;
    float verifyScroll = 0f; int verifyDownRow = -1; float verifyDownY = 0f; boolean verifyScrolled = false;
    final RectF verifyBtnRun = new RectF(), verifyBtnClose = new RectF();
    int flashObj = -1, flashRoom = -1; long flashUntilMs = 0;
    static class VSurf { float x0, x1, h; int link; boolean crack; }
    static class VFind {
        int kind; String text; int obj = -1, room = -1; float cellX, cellY;
        VFind(int k, String t) { kind = k; text = t; }
    }
    final List<VFind> verifyFindings = new ArrayList<>();
    // rows: 0 = BASE, 1..5 = heroes in cast order (Nando, Leo, Nova, Gearbeard, Vex)
    static final float[][] AI_BUDGETS = {
        {13.3f, 6f}, {15.5f, 10.5f}, {24f, 6f}, {13.3f, 6f}, {13.3f, 6f}, {20.5f, 6f}};
    static final float SPRING_RISE = 16.3f, SPRING_RANGE = 20f;
    static final String[] GEAR_SOURCE = {
        "LEVEL 4 — BEAT BRAMBLEBACK", "LEVEL 2'S DOOR ROOM", "LEVEL 3'S CLOUD VAULT", "LEVEL 7'S DOOR ROOM",
        "LEVEL 8 — BEAT VOLTCLAW", "LEVEL 12 — BEAT GALEHAWK", "LEVEL 16 — BEAT THE FORGEMASTER", "LEVEL 18'S DOOR ROOM"};

    /** Surface extraction (§3.8.1): standable tops in HEIGHT space
     *  (h = cells above groundY), mirroring buildRuntime's conversions —
     *  and hidden_files/verify_beatability.py EXACTLY (the Python port is
     *  the gate this button was wired behind: all 20 seeded levels + the
     *  5 seeded rooms verdict clearable-by-designed-hero there). Springs
     *  and climb columns ride out as side lists. */
    List<VSurf> verifySurfaces(List<LObj> objs, List<float[]> springsOut, List<float[]> climbsOut) {
        List<VSurf> out = new ArrayList<>();
        int linkSeq = 0;
        for (LObj o : objs) {
            float h = groundY - o.y;
            switch (o.type) {
                case O_GROUND: { VSurf s = new VSurf(); s.x0 = o.x; s.x1 = o.x + o.w; s.h = 0; out.add(s); break; }
                case O_PLAT: case O_CONVEYOR: { VSurf s = new VSurf(); s.x0 = o.x; s.x1 = o.x + o.w; s.h = h; out.add(s); break; }
                case O_MOVING: {
                    if (o.variant == 1) {
                        int lk = ++linkSeq;
                        VSurf a = new VSurf(); a.x0 = o.x; a.x1 = o.x + o.w; a.h = h - 6; a.link = lk; out.add(a);
                        VSurf b = new VSurf(); b.x0 = o.x; b.x1 = o.x + o.w; b.h = h + 6; b.link = lk; out.add(b);
                    } else { VSurf s = new VSurf(); s.x0 = o.x - 6; s.x1 = o.x + o.w + 6; s.h = h; out.add(s); }
                    break;
                }
                case O_STAIRS: case O_SLOPE: {
                    int lk = ++linkSeq;
                    VSurf a = new VSurf(); a.x0 = o.x; a.x1 = o.x + o.w; a.h = h; a.link = lk; out.add(a);
                    VSurf b = new VSurf(); b.x0 = o.x; b.x1 = o.x + o.w; b.h = h + 3; b.link = lk; out.add(b);
                    break;
                }
                case O_SOLID: case O_NEXUS: { VSurf s = new VSurf(); s.x0 = o.x; s.x1 = o.x + 3; s.h = h; out.add(s); break; }
                case O_CRACK: { VSurf s = new VSurf(); s.x0 = o.x; s.x1 = o.x + o.w; s.h = h; s.crack = true; out.add(s); break; }
                case O_CLIMB: {
                    float topH = h, botH = h - Math.max(3, o.variant);
                    climbsOut.add(new float[]{o.x, o.x + Math.max(2, o.w), topH, botH});
                    VSurf s = new VSurf(); s.x0 = o.x; s.x1 = o.x + Math.max(2, o.w); s.h = topH; out.add(s);
                    break;
                }
                case O_SPRING: springsOut.add(new float[]{o.x + 1.5f, h}); break;
                default: break;
            }
        }
        return out;
    }
    static float vGap(VSurf a, VSurf b) {
        return Math.max(0f, Math.max(a.x0 - b.x1, b.x0 - a.x1));
    }
    /** The surface an object stands on: span covers px (±0.75), top at or
     *  below the object's base height by at most maxDrop. -1 = floating. */
    static int verifyAnchor(List<VSurf> surfs, float px, float ph, float maxDrop) {
        int best = -1; float bestDrop = 1e9f;
        for (int i = 0; i < surfs.size(); i++) {
            VSurf s = surfs.get(i);
            if (px < s.x0 - 0.75f || px > s.x1 + 0.75f) continue;
            float drop = ph - s.h;
            if (drop < -0.75f || drop > maxDrop) continue;
            if (drop < bestDrop) { bestDrop = drop; best = i; }
        }
        return best;
    }
    /** The BFS (§3.8.1): directed budget edges + link pairs (stairs /
     *  vertical movers) + Nova's climb groups + Gearbeard's crack drops +
     *  spring launches. scale < 1 runs the tight-route probe. Identical
     *  rules to verify_beatability.py, including the two drop rules (a
     *  fully-shadowed surface can't be fallen onto, and a fall is
     *  intercepted by a covering surface at the fall's start height). */
    boolean[] verifyReach(List<VSurf> surfs, List<float[]> springs, List<float[]> climbs,
                          int start, int heroRow, float scale) {
        int n = surfs.size();
        boolean[] seen = new boolean[n];
        if (start < 0 || start >= n) return seen;
        float rng0 = AI_BUDGETS[heroRow][0] * scale, riseMax = AI_BUDGETS[heroRow][1] * scale;
        // climb groups (Nova's row only)
        List<List<Integer>> groups = new ArrayList<>();
        if (heroRow == 3) for (float[] c : climbs) {
            List<Integer> g = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                VSurf s = surfs.get(i);
                if (s.x1 >= c[0] - 1.6f && s.x0 <= c[1] + 1.6f && s.h >= c[3] - 0.6f && s.h <= c[2] + 0.6f) g.add(i);
            }
            if (g.size() > 1) groups.add(g);
        }
        // crack drop targets (Gearbeard's row only)
        java.util.HashMap<Integer, Integer> crackDown = new java.util.HashMap<>();
        if (heroRow == 4) for (int i = 0; i < n; i++) {
            VSurf s = surfs.get(i);
            if (!s.crack) continue;
            int best = -1;
            for (int j = 0; j < n; j++) {
                VSurf t = surfs.get(j);
                if (j == i || t.h >= s.h) continue;
                if (t.x0 < s.x1 && s.x0 < t.x1 && (best < 0 || t.h > surfs.get(best).h)) best = j;
            }
            if (best >= 0) crackDown.put(i, best);
        }
        // springs by footing surface
        java.util.HashMap<Integer, List<float[]>> springFrom = new java.util.HashMap<>();
        for (float[] sp : springs) {
            int ai = verifyAnchor(surfs, sp[0], sp[1], 0.75f);
            if (ai >= 0) {
                List<float[]> l = springFrom.get(ai);
                if (l == null) { l = new ArrayList<>(); springFrom.put(ai, l); }
                l.add(sp);
            }
        }
        java.util.ArrayDeque<Integer> dq = new java.util.ArrayDeque<>();
        seen[start] = true; dq.add(start);
        while (!dq.isEmpty()) {
            int a = dq.poll();
            VSurf A = surfs.get(a);
            for (int j = 0; j < n; j++) {
                if (seen[j]) continue;
                VSurf B = surfs.get(j);
                float rng = rng0;
                if (heroRow == 2 && A.h - B.h >= 2f) rng = 29f * scale;   // Leo off a +2 step
                boolean ok = vGap(A, B) <= rng && B.h - A.h <= riseMax;
                if (ok && B.h < A.h - 0.01f && B.x0 >= A.x0 - 0.5f && B.x1 <= A.x1 + 0.5f) ok = false;   // fully shadowed
                if (ok && B.h < A.h - 0.01f) {
                    for (int ci = 0; ci < n; ci++) {   // landing interception
                        if (ci == a || ci == j) continue;
                        VSurf Cc = surfs.get(ci);
                        if (Cc.h > B.h && Cc.h <= A.h && B.x0 >= Cc.x0 - 0.5f && B.x1 <= Cc.x1 + 0.5f) { ok = false; break; }
                    }
                }
                if (!ok && A.link != 0 && B.link == A.link) ok = true;
                if (ok) { seen[j] = true; dq.add(j); }
            }
            for (List<Integer> g : groups) if (g.contains(a))
                for (int j : g) if (!seen[j]) { seen[j] = true; dq.add(j); }
            Integer cd = crackDown.get(a);
            if (cd != null && !seen[cd]) { seen[cd] = true; dq.add(cd); }
            List<float[]> sps = springFrom.get(a);
            if (sps != null) for (float[] sp : sps) {
                for (int j = 0; j < n; j++) {
                    if (seen[j]) continue;
                    VSurf T = surfs.get(j);
                    float g = Math.max(0f, Math.max(sp[0] - T.x1, T.x0 - sp[0]));
                    if (T.h - sp[1] <= SPRING_RISE && g <= SPRING_RANGE) { seen[j] = true; dq.add(j); }
                }
            }
        }
        return seen;
    }
    VFind vfind(int kind, String text, int obj, int room, float cx, float cy) {
        VFind f = new VFind(kind, text); f.obj = obj; f.room = room; f.cellX = cx; f.cellY = cy; return f;
    }
    /** Run the checker over the editor's CURRENT objects (course + rooms
     *  snapshots — the file is never touched) and open the report. */
    void runVerify() {
        verifyFindings.clear();
        verifyAiLine = null;
        List<LObj> course = edRoomMode ? edCourseStash : edObjs;
        List<LObj>[] rooms = editorRoomsSnapshot();
        int designed = customDesignChar(editLevel);
        List<VFind> errors = new ArrayList<>(), warns = new ArrayList<>(), stranded = new ArrayList<>();
        // ---- course graph ----
        List<float[]> springs = new ArrayList<>(), climbs = new ArrayList<>();
        List<VSurf> surfs = verifySurfaces(course, springs, climbs);
        LObj startO = null, flagO = null;
        for (LObj o : course) {
            if (o.type == O_START && startO == null) startO = o;
            if (o.type == O_FLAG && flagO == null) flagO = o;
        }
        int startSurf = -1, flagSurf = -1;
        if (startO == null) errors.add(vfind(0, "NO HERO START — PLACE ONE FROM THE SPECIAL TAB", -1, -1, 5, groundY));
        else {
            startSurf = verifyAnchor(surfs, startO.x + 1, groundY - startO.y, 1.5f);
            if (startSurf < 0) errors.add(vfind(0, "THE HERO START IS FLOATING — NOTHING UNDER IT", course.indexOf(startO), -1, startO.x, startO.y));
        }
        if (flagO == null) errors.add(vfind(0, "NO STAR FLAG — A LEVEL NEEDS ONE TO FINISH", -1, -1, edWorldW - 5, groundY));
        else {
            flagSurf = verifyAnchor(surfs, flagO.x + 1, groundY - flagO.y, 1.5f);
            if (flagSurf < 0) errors.add(vfind(0, "THE STAR FLAG IS FLOATING — NOTHING UNDER IT", course.indexOf(flagO), -1, flagO.x, flagO.y));
        }
        boolean[][] reach = new boolean[6][];
        if (startSurf >= 0) for (int hr = 0; hr < 6; hr++) reach[hr] = verifyReach(surfs, springs, climbs, startSurf, hr, 1f);
        boolean[] dReach = reach[designed + 1];
        // ---- verdict ----
        VFind verdict;
        if (flagSurf >= 0 && dReach != null && dReach[flagSurf]) {
            verdict = vfind(2, "THE MAP SAYS: CLEARABLE BY " + CAST_NAMES[designed], -1, -1, 0, 0);
            verifyFindings.add(verdict);
            if (reach[0][flagSurf]) verifyFindings.add(vfind(2, "ANYONE CAN FINISH THIS — NO HERO GATE ON THE ROUTE", -1, -1, 0, 0));
            boolean[] tight = verifyReach(surfs, springs, climbs, startSurf, designed + 1, 0.92f);
            if (!tight[flagSurf]) warns.add(vfind(1, "TIGHT ROUTE — THE WINNING LINE NEEDS NEAR-PERFECT JUMPS", -1, -1, flagO.x, flagO.y));
        } else if (flagSurf >= 0 && dReach != null) {
            int other = -1;
            for (int c = 0; c < 5; c++) if (c != designed && reach[c + 1][flagSurf]) { other = c; break; }
            if (other >= 0) verdict = vfind(1, CAST_NAMES[other] + " CAN FINISH THIS. " + CAST_NAMES[designed]
                    + " CAN'T — CHANGE THE HERO OR THE LEVEL", -1, -1, flagO.x, flagO.y);
            else verdict = vfind(0, "NOBODY REACHES THE FLAG — THE MAP SAYS THIS LEVEL CAN'T BE FINISHED YET", -1, -1, flagO.x, flagO.y);
            verifyFindings.add(verdict);
        }
        // ---- warnings ----
        boolean hasClimb = false, hasCrack = false;
        for (LObj o : course) { if (o.type == O_CLIMB) hasClimb = true; if (o.type == O_CRACK) hasCrack = true; }
        if (hasClimb && designed != CH_NOVA) warns.add(vfind(1, "CLIMB WALLS HERE — ONLY NOVA CAN CLIMB THEM", -1, -1, 0, 0));
        if (hasCrack && designed != CH_GEAR) warns.add(vfind(1, "CRACKED FLOORS HERE — ONLY GEARBEARD'S POUND BREAKS THROUGH", -1, -1, 0, 0));
        // gear gates: a gate whose gear no chest in this level grants
        for (LObj o : course) {
            if (o.type != O_GEAR_GATE) continue;
            int g = Math.max(0, Math.min(7, o.variant));
            boolean granted = false;
            for (LObj c : course) if (c.type == O_CHEST && c.variant == 0 && (int) c.rng == g) granted = true;
            if (rooms != null) for (List<LObj> rl : rooms) if (rl != null)
                for (LObj c : rl) if (c.type == O_CHEST && c.variant == 0 && (int) c.rng == g) granted = true;
            if (!granted) warns.add(vfind(1, "THE " + GEAR_NAMES[g] + " GATE HAS NO CHEST HERE — PLAYERS MUST BRING IT FROM " + GEAR_SOURCE[g],
                    course.indexOf(o), -1, o.x, o.y));
        }
        // world tubes in a custom go nowhere (honest warning, once)
        for (LObj o : course) if (o.type == O_TUBE && o.variant >= 8) {
            warns.add(vfind(1, "WORLD TUBES DON'T TRAVEL IN CUSTOM LEVELS — USE A MATCHING PAIR (VARIANT 0–7)", course.indexOf(o), -1, o.x, o.y));
            break;
        }
        // unpaired in-level tubes
        for (int v = 0; v < 8; v++) {
            int cnt = 0; LObj last = null;
            for (LObj o : course) if (o.type == O_TUBE && o.variant == v) { cnt++; last = o; }
            if (rooms != null) for (List<LObj> rl : rooms) if (rl != null)
                for (LObj o : rl) if (o.type == O_TUBE && o.variant == v) { cnt++; last = o; }
            if (cnt % 2 == 1 && last != null && course.contains(last))
                warns.add(vfind(1, "A TUBE HAS NO PARTNER — TUBES TRAVEL IN PAIRS", course.indexOf(last), -1, last.x, last.y));
        }
        if (edWorldW < COLS) warns.add(vfind(1, "THIS LEVEL IS UNDER ONE SCREEN WIDE", -1, -1, 0, 0));
        for (int i = 0; i < course.size(); i++) {
            LObj o = course.get(i);
            if (o.x > edWorldW) warns.add(vfind(1, "AN OBJECT SITS PAST THE LEVEL'S END", i, -1, o.x, o.y));
        }
        // ---- stranded objects (course) ----
        if (dReach != null) verifyStranded(course, surfs, dReach, designed, -1, stranded);
        // ---- rooms ----
        if (rooms != null) for (int r = 0; r < 4; r++) {
            List<LObj> rl = rooms[r];
            if (rl == null || rl.isEmpty()) continue;
            boolean hasDoorBack = false, hasTreasure = false;
            for (LObj o : rl) { if (o.type == O_DOOR) hasDoorBack = true; if (o.type == O_CHEST || o.type == O_SHARD) hasTreasure = true; }
            boolean courseDoor = false;
            for (LObj o : course) if (o.type == O_DOOR && o.variant == r) courseDoor = true;
            if (!courseDoor) warns.add(vfind(1, "ROOM " + (r + 1) + " HAS NO DOOR ON THE COURSE — NOBODY CAN REACH IT", -1, r, 3, groundY));
            if (!hasTreasure) warns.add(vfind(1, "THIS DOOR'S ROOM " + (r + 1) + " IS EMPTY OF TREASURE", -1, r, 27, groundY));
            List<float[]> rsp = new ArrayList<>(), rcl = new ArrayList<>();
            List<VSurf> rsurfs = verifySurfaces(rl, rsp, rcl);
            int entry = verifyAnchor(rsurfs, 14, 0, 3.5f);
            if (entry < 0) entry = verifyAnchor(rsurfs, 14, 0, 60f);
            if (entry >= 0) {
                boolean[] rReach = verifyReach(rsurfs, rsp, rcl, entry, designed + 1, 1f);
                verifyStranded(rl, rsurfs, rReach, designed, r, stranded);
            }
            if (!hasDoorBack) warns.add(vfind(1, "ROOM " + (r + 1) + " HAS NO RETURN DOOR — PLAY ADDS ONE, BUT PLACE YOUR OWN", -1, r, 3, groundY));
        }
        verifyFindings.addAll(errors);
        verifyFindings.addAll(warns);
        verifyFindings.addAll(stranded);
        if (verifyFindings.isEmpty()) verifyFindings.add(vfind(2, "THE MAP SAYS: NOTHING TO REPORT — THE ROUTE IS CLEAN", -1, -1, 0, 0));
        verifyOpen = true; verifyScroll = 0f;
    }
    /** Stranded-object scan for one space (course or room): anchored
     *  things (chests, shards, ground enemies, doors) need their footing
     *  surface in the designed hero's reachable set; coins and power-ups
     *  use the collectable envelope around it. */
    void verifyStranded(List<LObj> objs, List<VSurf> surfs, boolean[] reach, int designed,
                        int roomId, List<VFind> out) {
        float range = AI_BUDGETS[designed + 1][0], rise = AI_BUDGETS[designed + 1][1];
        String where = roomId >= 0 ? " IN ROOM " + (roomId + 1) : "";
        for (int i = 0; i < objs.size(); i++) {
            LObj o = objs.get(i);
            switch (o.type) {
                case O_CHEST: case O_SHARD: {
                    float px = o.type == O_CHEST ? o.x + 1.7f : o.x + 1f;
                    int a = verifyAnchor(surfs, px, groundY - o.y, 3.5f);
                    if (a < 0 || !reach[a]) out.add(vfind(0, "STRANDED " + (o.type == O_CHEST ? "CHEST" : "STAR SHARD") + where + " — NO ROUTE TO IT", i, roomId, o.x, o.y));
                    break;
                }
                case O_ENEMY: {
                    if (o.variant == EK_WINGED) break;   // winged enemies fly — exempt
                    int a = verifyAnchor(surfs, o.x + 2.2f, groundY - o.y, 1.5f);
                    if (a < 0 || !reach[a]) out.add(vfind(0, "STRANDED ENEMY" + where + " — IT PATROLS WHERE NOBODY CAN GO", i, roomId, o.x, o.y));
                    break;
                }
                case O_DOOR: {
                    if (roomId >= 0) break;   // room return doors anchor to the entry by construction
                    int a = verifyAnchor(surfs, o.x + 2.5f, groundY - o.y, 1.5f);
                    if (a < 0 || !reach[a]) out.add(vfind(0, "STRANDED DOOR — THE HERO CAN'T REACH ITS STEP", i, roomId, o.x, o.y));
                    break;
                }
                case O_COIN: case O_STAR: case O_HEART: case O_BERRY: {
                    boolean ok = false;
                    for (int si = 0; si < surfs.size() && !ok; si++) {
                        if (!reach[si]) continue;
                        VSurf s = surfs.get(si);
                        float g = Math.max(0f, Math.max(o.x - s.x1, s.x0 - o.x));
                        float above = s.h - (groundY - o.y);
                        if (g <= range && above >= -2.5f && above <= rise + 2.5f) ok = true;
                    }
                    if (!ok) out.add(vfind(0, "STRANDED " + (o.type == O_COIN ? "COIN" : "POWER-UP") + where + " — OUTSIDE THE HERO'S REACH", i, roomId, o.x, o.y));
                    break;
                }
                case O_APP: {
                    boolean ok = false;
                    for (int si = 0; si < surfs.size() && !ok; si++)
                        if (reach[si] && o.x >= surfs.get(si).x0 - 0.5f && o.x <= surfs.get(si).x1 + 0.5f) ok = true;
                    if (!ok) out.add(vfind(0, "STRANDED APP CLOUD" + where + " — THE COURSE BELOW IT ISN'T REACHABLE", i, roomId, o.x, o.y));
                    break;
                }
                default: break;
            }
        }
    }
    /** A tapped report row: close the panel, pan the editor camera to the
     *  object (entering its room when needed) and flash its outline. */
    void locateFinding(VFind f) {
        verifyOpen = false;
        if (f.obj < 0 && f.room < 0) return;
        if (f.room >= 0 && !edRoomMode) {
            LObj door = null;
            for (LObj o : edObjs) if (o.type == O_DOOR && o.variant == f.room) { door = o; break; }
            if (door != null) enterRoomEdit(door);
        } else if (f.room < 0 && edRoomMode) {
            exitRoomEdit();
        }
        edCamX = clampEdCam(f.cellX - edVisibleCells() / 2f);
        flashObj = f.obj; flashRoom = f.room;
        flashUntilMs = System.currentTimeMillis() + 1500;
        edTap();
    }

    // ---------- v1.9 panels: SETTINGS / PICKER / VERIFY ----------
    // All three are editor overlays in the kit frame; layout fns are the
    // single geometry source for draw + touch (the layoutEditor rule).
    float panelX() { return W * 0.05f; }
    float panelY() { return H * 0.07f; }
    float panelW() { return W * 0.90f; }
    float panelH() { return H * 0.86f; }
    // ---- SETTINGS (§3.9) ----
    final RectF[] setZoneChips = new RectF[6], setMusicChips = new RectF[7], setHeroChips = new RectF[6];
    { for (int i = 0; i < 6; i++) { setZoneChips[i] = new RectF(); setHeroChips[i] = new RectF(); }
      for (int i = 0; i < 7; i++) setMusicChips[i] = new RectF(); }
    final RectF setParAuto = new RectF();
    void layoutSettings() {
        float px = panelX(), py = panelY(), pw = panelW();
        float rowH = C * 3.6f, gap = C * 0.9f;
        float y = py + C * 3.4f;
        setNameRow.set(px + C * 8.6f, y, px + pw - C * 1.2f, y + rowH); y += rowH + gap;
        float cw = (pw - C * 9.8f - 5 * C * 0.4f) / 6f;
        for (int i = 0; i < 6; i++) setZoneChips[i].set(px + C * 8.6f + i * (cw + C * 0.4f), y, px + C * 8.6f + i * (cw + C * 0.4f) + cw, y + rowH);
        y += rowH + gap;
        float mw = (pw - C * 9.8f - 6 * C * 0.4f) / 7f;
        for (int i = 0; i < 7; i++) setMusicChips[i].set(px + C * 8.6f + i * (mw + C * 0.4f), y, px + C * 8.6f + i * (mw + C * 0.4f) + mw, y + rowH);
        y += rowH + gap;
        setParAuto.set(px + C * 8.6f, y, px + C * 8.6f + cw, y + rowH);
        setParRow.set(px + C * 9.8f + cw, y + rowH * 0.18f, px + pw - C * 6.4f, y + rowH * 0.82f);
        y += rowH + gap;
        for (int i = 0; i < 6; i++) setHeroChips[i].set(px + C * 8.6f + i * (cw + C * 0.4f), y, px + C * 8.6f + i * (cw + C * 0.4f) + cw, y + rowH);
        float by = panelY() + panelH() - C * 4.6f;
        float bw3 = (pw - C * 2.4f - 3 * C * 0.5f) / 4f;
        setBtnDup.set(px + C * 1.2f, by, px + C * 1.2f + bw3, by + C * 3.4f);
        setBtnExport.set(px + C * 1.7f + bw3, by, px + C * 1.7f + bw3 * 2, by + C * 3.4f);
        setBtnDel.set(px + C * 2.2f + bw3 * 2, by, px + C * 2.2f + bw3 * 3, by + C * 3.4f);
        setBtnClose.set(px + C * 2.7f + bw3 * 3, by, px + C * 2.7f + bw3 * 4, by + C * 3.4f);
    }
    public android.graphics.RectF nameInputRect() { layoutSettings(); return setNameRow; }
    void drawEdSettings(Canvas cv) {
        layoutSettings();
        rectPx(cv, 0, 0, W, H, 0xA6000000);
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        drawPanelFrame(cv, px, py, pw, ph, "LEVEL SETTINGS");
        String[] labels = {"NAME", "THEME", "MUSIC", "PAR", "HERO"};
        RectF[] rows = {setNameRow, setZoneChips[0], setMusicChips[0], setParAuto, setHeroChips[0]};
        for (int i = 0; i < 5; i++)
            textPx(cv, labels[i], px + C * 1.2f, rows[i].top + C * 2.35f, C * 1.25f, th().panelDim, Paint.Align.LEFT);
        // NAME row: the value box (tap = keyboard, bridge mode 4)
        roundRectPx(cv, setNameRow.left, setNameRow.top, setNameRow.width(), setNameRow.height(), C * 0.4f, th().pill);
        String nm = edMeta.name.isEmpty() ? LEVELS[editLevel].name.toUpperCase(Locale.US) + "  (SLOT'S)" : edMeta.name.toUpperCase(Locale.US);
        textPx(cv, nm, setNameRow.left + C * 0.8f, setNameRow.top + C * 2.35f, C * 1.25f, th().panelText, Paint.Align.LEFT);
        textPx(cv, "TAP TO TYPE", setNameRow.right - C * 0.8f, setNameRow.top + C * 2.35f, C * 0.95f, th().panelDim, Paint.Align.RIGHT);
        // THEME chips: DEFAULT + the five zone palettes
        for (int i = 0; i < 6; i++) {
            RectF r = setZoneChips[i];
            boolean on = edMeta.zone == i - 1;
            if (i == 0) roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.4f, on ? edAccent() : th().pill);
            else {
                LevelDef zd = LEVELS[(i - 1) * 4];
                roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.4f, zd.skyA);
                rectPx(cv, r.left + 3, r.bottom - r.height() * 0.34f, r.width() - 6, r.height() * 0.3f, zd.grass);
            }
            if (on) { p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom, C * 0.4f, C * 0.4f, p); p.setStyle(Paint.Style.FILL); }
            textPx(cv, i == 0 ? "SLOT'S" : "Z" + i, r.centerX(), r.top + r.height() * 0.68f, C * 1.0f, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        // MUSIC chips: AUTO, Z1..Z5, OFF
        String[] mlabels = {"AUTO", "Z1", "Z2", "Z3", "Z4", "Z5", "OFF"};
        for (int i = 0; i < 7; i++) {
            RectF r = setMusicChips[i];
            boolean on = edMeta.music == i - 1;
            roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.4f, on ? edAccent() : th().pill);
            textPx(cv, mlabels[i], r.centerX(), r.top + r.height() * 0.68f, C * 1.0f, on ? 0xFFFFFFFF : th().panelDim, Paint.Align.CENTER);
        }
        // PAR: AUTO chip + drag slider (15..180 by 5s)
        roundRectPx(cv, setParAuto.left, setParAuto.top, setParAuto.width(), setParAuto.height(), C * 0.4f, edMeta.par == 0 ? edAccent() : th().pill);
        textPx(cv, "AUTO", setParAuto.centerX(), setParAuto.top + setParAuto.height() * 0.68f, C * 1.0f, edMeta.par == 0 ? 0xFFFFFFFF : th().panelDim, Paint.Align.CENTER);
        rectPx(cv, setParRow.left, setParRow.centerY() - 2, setParRow.width(), 4, th().edge);
        float frac = edMeta.par == 0 ? 0.35f : (edMeta.par - 15) / 165f;
        float kx = setParRow.left + frac * setParRow.width();
        circlePx(cv, kx, setParRow.centerY(), C * 0.85f, edMeta.par == 0 ? th().pill : edAccent());
        String parTxt = edMeta.par == 0 ? "PAR: SLOT'S (" + Math.round(parTime(edWorldW)) + "s)" : "PAR: " + edMeta.par + "s";
        textPx(cv, parTxt, setParRow.right + C * 0.6f, setParRow.centerY() + C * 0.45f, C * 1.05f, th().panelText, Paint.Align.LEFT);
        // HERO chips: ANY + the cast
        for (int i = 0; i < 6; i++) {
            RectF r = setHeroChips[i];
            boolean on = edMeta.hero == i - 1;
            roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.4f, on ? edAccent() : th().pill);
            if (i == 0) textPx(cv, "ANY", r.centerX(), r.top + r.height() * 0.68f, C * 1.0f, on ? 0xFFFFFFFF : th().panelDim, Paint.Align.CENTER);
            else {
                Bitmap port = castPortrait[i - 1];
                if (port != null) {
                    cv.save();
                    edClipPath.reset();
                    edClipPath.addCircle(r.centerX(), r.centerY(), r.height() * 0.42f, android.graphics.Path.Direction.CW);
                    cv.clipPath(edClipPath);
                    float ph2 = r.height() * 1.1f;
                    tmpRf.set(r.centerX() - r.height() * 0.42f, r.centerY() - r.height() * 0.48f,
                            r.centerX() + r.height() * 0.42f, r.centerY() - r.height() * 0.48f + ph2);
                    cv.drawBitmap(port, null, tmpRf, null);
                    cv.restore();
                } else textPx(cv, CAST_NAMES[i - 1], r.centerX(), r.top + r.height() * 0.68f, C * 0.8f, 0xFFFFFFFF, Paint.Align.CENTER);
            }
            if (on) { p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom, C * 0.4f, C * 0.4f, p); p.setStyle(Paint.Style.FILL); }
        }
        // footer buttons + the mascot's explanation of the last row touched
        pixelButtonAt(cv, setBtnDup, "DUPLICATE", th().btnB, 0xFFFFFFFF);
        pixelButtonAt(cv, setBtnExport, "EXPORT CODE", th().btnOk, 0xFFFFFFFF);
        if (customSet.contains(editLevel)) pixelButtonAt(cv, setBtnDel, "DELETE", th().btnWarn, 0xFFFFFFFF);
        pixelButtonAt(cv, setBtnClose, "CLOSE", th().accent, th().inkOnAccent);
        textPx(cv, settingsHint, px + pw / 2f, setBtnDup.top - C * 1.1f, C * 0.98f, th().accent2, Paint.Align.CENTER);
    }
    boolean settingsTouch(int act, float x, float y) {
        layoutSettings();
        if (act == MotionEvent.ACTION_DOWN) {
            if (setBtnClose.contains(x, y)) { edSettingsOpen = false; try { host.hideSearchInput(); } catch (Exception ignored) {} edTap(); return true; }
            if (setNameRow.contains(x, y)) { host.showNameInput(edMeta.name); settingsHint = "THE NAME SHOWS ON THE MAP, THE CARD AND THE PICKER."; return true; }
            for (int i = 0; i < 6; i++) if (setZoneChips[i].contains(x, y)) {
                edMeta.zone = i - 1; markDirty(); edTap(); editorRebuild();
                settingsHint = i == 0 ? "THEME: THE SLOT'S OWN LOOK." : "THEME: THIS LEVEL DRESSES AS ZONE " + i + " — SKY, HILLS, MUSIC AUTO.";
                return true;
            }
            for (int i = 0; i < 7; i++) if (setMusicChips[i].contains(x, y)) {
                edMeta.music = i - 1; markDirty(); edTap();
                settingsHint = i == 0 ? "MUSIC: AUTO — THE THEME'S OWN TRACK." : i == 6 ? "MUSIC: OFF — QUIET BUILDING, QUIET RUNNING." : "MUSIC: ZONE " + i + "'S TRACK, WHATEVER THE THEME.";
                return true;
            }
            if (setParAuto.contains(x, y)) { edMeta.par = 0; markDirty(); edTap(); settingsHint = "PAR: THE SLOT'S OWN PAR TIME."; return true; }
            if (setParRow.contains(x, y)) { parDragging = true; setParFromX(x); return true; }
            for (int i = 0; i < 6; i++) if (setHeroChips[i].contains(x, y)) {
                edMeta.hero = i - 1; markDirty(); edTap(); editorRebuild();
                settingsHint = i == 0 ? "HERO: ANY — THE MASCOT AND VERIFY USE THE SLOT'S HERO." : "HERO: " + CAST_NAMES[i - 1] + " DESIGNED THIS — THE MASCOT, THE CARD AND VERIFY AGREE.";
                return true;
            }
            if (setBtnDup.contains(x, y)) {
                // duplicating a slot with no file yet first saves the level
                // exactly as it stands (objects + rooms + meta)
                if (!customSet.contains(editLevel)
                        && !saveCustom(editLevel, edRoomMode ? edCourseStash : edObjs, edRoomMode ? edCourseW : edWorldW, editorRoomsSnapshot())) {
                    showToast("COPY FAILED — NOTHING CHANGED"); return true;
                }
                refreshCustomSet();
                edSettingsOpen = false; openPicker(1, editLevel); edTap();
                return true;
            }
            if (setBtnExport.contains(x, y)) { exportCode(); return true; }
            if (customSet.contains(editLevel) && setBtnDel.contains(x, y)) { edSettingsOpen = false; modal = "reset"; edTap(); return true; }
            return true;   // the panel eats every tap
        }
        if (act == MotionEvent.ACTION_MOVE && parDragging) { setParFromX(x); return true; }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (parDragging) { parDragging = false; edTap(); }
            return true;
        }
        return true;
    }
    void setParFromX(float x) {
        float frac = Math.max(0f, Math.min(1f, (x - setParRow.left) / Math.max(1f, setParRow.width())));
        int v = 15 + Math.round(frac * 165f / 5f) * 5;
        if (v != edMeta.par) { edMeta.par = v; markDirty(); }
        settingsHint = "PAR: BEAT " + v + " SECONDS FOR THE THIRD STAR.";
    }
    // ---- PICKER (§3.11) ----
    final RectF[] pickerCells = new RectF[20];
    { for (int i = 0; i < 20; i++) pickerCells[i] = new RectF(); }
    final RectF pickerMiniScratch = new RectF();
    void layoutPicker() {
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        float gx = C * 0.7f, gy = C * 0.7f;
        float cw = (pw - C * 2.4f - 4 * gx) / 5f;
        float ch = (ph - C * 9.6f - 3 * gy) / 4f;
        for (int i = 0; i < 20; i++) {
            int col = i % 5, row = i / 5;
            float x = px + C * 1.2f + col * (cw + gx), y = py + C * 3.6f + row * (ch + gy);
            pickerCells[i].set(x, y, x + cw, y + ch);
        }
        pickerBtnImport.set(px + C * 1.2f, py + ph - C * 4.4f, px + pw * 0.45f, py + ph - C * 1.2f);
        pickerBtnClose.set(px + pw * 0.55f, py + ph - C * 4.4f, px + pw - C * 1.2f, py + ph - C * 1.2f);
    }
    public android.graphics.RectF importInputRect() {
        layoutPicker();
        return new android.graphics.RectF(panelX() + C * 1.2f, panelY() + panelH() - C * 9.2f, panelX() + panelW() - C * 1.2f, panelY() + panelH() - C * 5.2f);
    }
    void drawPicker(Canvas cv) {
        layoutPicker();
        ensurePickerCache();
        rectPx(cv, 0, 0, W, H, 0xA6000000);
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        drawPanelFrame(cv, px, py, pw, ph, pickerMode == 1 ? "DUPLICATE TO…" : pickerMode == 2 ? "IMPORT TO…" : "PICK A LEVEL");
        if (pickerMode == 1) textPx(cv, "COPYING LEVEL " + (pickerSource + 1) + " — TAP A SLOT", px + pw / 2f, py + C * 3.1f, C * 1.0f, th().accent2, Paint.Align.CENTER);
        else if (pickerMode == 2) textPx(cv, "THE CODE CHECKED OUT — TAP A SLOT", px + pw / 2f, py + C * 3.1f, C * 1.0f, th().accent2, Paint.Align.CENTER);
        for (int i = 0; i < 20; i++) {
            RectF r = pickerCells[i];
            boolean cur = i == editLevel && pickerMode == 0;
            pickerMiniScratch.set(r.left + 3, r.top + 3, r.right - 3, r.top + r.height() * 0.58f);
            drawMiniInto(cv, pickerCache[i], pickerW[i], pickerMiniScratch);
            if (cur || (pickerMode == 1 && i == pickerSource)) {
                p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom, C * 0.4f, C * 0.4f, p); p.setStyle(Paint.Style.FILL);
            }
            String nm = (i + 1) + " " + pickerSlotName(i);
            tp.setTextSize(C * 0.92f);
            while (tp.measureText(nm) > r.width() - 6 && nm.length() > 4) nm = nm.substring(0, nm.length() - 1);
            textPx(cv, nm, r.centerX(), r.top + r.height() * 0.80f, C * 0.92f, th().panelText, Paint.Align.CENTER);
            String sub = (customSet.contains(i) ? "CUSTOM  " : "") + (bestStars(i) > 0 ? "★" + bestStars(i) : "");
            if (!sub.isEmpty()) textPx(cv, sub, r.centerX(), r.top + r.height() * 0.97f, C * 0.8f, th().accent2, Paint.Align.CENTER);
        }
        if (pickerMode == 0) pixelButtonAt(cv, pickerBtnImport, "IMPORT CODE", th().btnOk, 0xFFFFFFFF);
        pixelButtonAt(cv, pickerBtnClose, pickerMode == 0 ? "CLOSE" : "CANCEL", th().pill, 0xFFFFFFFF);
    }
    boolean pickerTouch(int act, float x, float y) {
        layoutPicker();
        if (act == MotionEvent.ACTION_DOWN) {
            if (pickerMode == 0 && pickerBtnImport.contains(x, y)) { host.showImportInput(); edTap(); return true; }
            if (pickerBtnClose.contains(x, y)) { pickerOpen = false; pickerMode = 0; pickerSource = -1; edTap(); return true; }
            for (int i = 0; i < 20; i++) if (pickerCells[i].contains(x, y)) {
                pickerDownIdx = i; pickerDownMs = System.currentTimeMillis(); pickerLpFired = false;
                return true;
            }
            return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            int di = pickerDownIdx; pickerDownIdx = -1;
            if (di >= 0 && !pickerLpFired && pickerCells[di].contains(x, y)) pickerTap(di);
            return true;
        }
        return true;
    }
    // ---- VERIFY panel (§3.8) ----
    float verifyRowH() { return C * 2.9f; }
    float verifyListTop() { return panelY() + C * 4.6f + (verifyAiLine != null ? C * 2.6f : 0); }
    float verifyListBot() { return panelY() + panelH() - C * 5.2f; }
    void layoutVerify() {
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        verifyBtnRun.set(px + C * 1.2f, py + ph - C * 4.4f, px + pw * 0.55f, py + ph - C * 1.2f);
        verifyBtnClose.set(px + pw * 0.60f, py + ph - C * 4.4f, px + pw - C * 1.2f, py + ph - C * 1.2f);
    }
    void drawVerify(Canvas cv) {
        layoutVerify();
        rectPx(cv, 0, 0, W, H, 0xA6000000);
        float px = panelX(), py = panelY(), pw = panelW(), ph = panelH();
        drawPanelFrame(cv, px, py, pw, ph, "VERIFY — THE MAP SAYS…");
        textPx(cv, "STATIC CHECK — WATCH IS THE FINAL JUDGE", px + pw / 2f, py + C * 3.9f, C * 0.95f, th().panelDim, Paint.Align.CENTER);
        float ly = verifyListTop();
        if (verifyAiLine != null) {
            roundRectPx(cv, px + C * 1.2f, ly - C * 2.5f, pw - C * 2.4f, C * 2.2f, C * 0.4f, th().pill);
            textPx(cv, verifyAiLine, px + pw / 2f, ly - C * 1.05f, C * 1.0f, th().accent2, Paint.Align.CENTER);
        }
        float lb = verifyListBot();
        cv.save();
        cv.clipRect(px + C * 0.8f, ly, px + pw - C * 0.8f, lb);
        float ry = ly - verifyScroll;
        for (VFind f : verifyFindings) {
            if (ry + verifyRowH() > ly && ry < lb) {
                int col = f.kind == 0 ? 0xFFFF6B6B : f.kind == 1 ? 0xFFFFB84D : 0xFF7BE382;
                String icon = f.kind == 0 ? "✗" : f.kind == 1 ? "⚠" : "✓";
                textPx(cv, icon, px + C * 1.6f, ry + verifyRowH() * 0.66f, C * 1.3f, col, Paint.Align.CENTER);
                String t = f.text;
                tp.setTextSize(C * 0.98f);
                while (tp.measureText(t) > pw - C * 5.2f && t.length() > 8) t = t.substring(0, t.length() - 1);
                textPx(cv, t, px + C * 3.2f, ry + verifyRowH() * 0.66f, C * 0.98f, th().panelText, Paint.Align.LEFT);
                if (f.obj >= 0 || f.room >= 0) textPx(cv, "TAP ▸", px + pw - C * 1.6f, ry + verifyRowH() * 0.66f, C * 0.9f, th().accent2, Paint.Align.RIGHT);
            }
            ry += verifyRowH();
        }
        cv.restore();
        pixelButtonAt(cv, verifyBtnRun, "RUN THE AI", th().btnOk, 0xFFFFFFFF);
        pixelButtonAt(cv, verifyBtnClose, "CLOSE", th().pill, 0xFFFFFFFF);
    }
    boolean verifyTouch(int act, float x, float y) {
        layoutVerify();
        if (act == MotionEvent.ACTION_DOWN) {
            if (verifyBtnClose.contains(x, y)) { verifyOpen = false; edTap(); return true; }
            if (verifyBtnRun.contains(x, y)) {
                verifyOpen = false; verifyAiRun = true; verifyAiLine = null;
                edTap(); startWatch();
                return true;
            }
            verifyDownRow = -1; verifyDownY = y; verifyScrolled = false;
            float ly = verifyListTop();
            if (y >= ly && y <= verifyListBot()) {
                int row = (int) ((y - ly + verifyScroll) / verifyRowH());
                if (row >= 0 && row < verifyFindings.size()) verifyDownRow = row;
            }
            return true;
        }
        if (act == MotionEvent.ACTION_MOVE) {
            float dy = y - verifyDownY;
            if (Math.abs(dy) > C * 0.4f) verifyScrolled = true;
            if (verifyScrolled) {
                verifyScroll = Math.max(0f, Math.min(Math.max(0f, verifyFindings.size() * verifyRowH() - (verifyListBot() - verifyListTop())),
                        verifyScroll - dy));
                verifyDownY = y;
            }
            return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (!verifyScrolled && verifyDownRow >= 0 && verifyDownRow < verifyFindings.size()) {
                VFind f = verifyFindings.get(verifyDownRow);
                if (f.obj >= 0 || f.room >= 0) locateFinding(f);
            }
            verifyDownRow = -1;
            return true;
        }
        return true;
    }

    // ---------- rendered art (v0.2) ----------
    Bitmap[] bgZone = new Bitmap[5];
    Bitmap bgMapBmp;
    Bitmap turtleBmp, shellBmp;
    // v0.96 RENDERED CAST: every hero's rendered animation frames + portrait.
    // heroBmp[char][slot], slot: 0 idle, 1 walk1, 2 walk2, 3 jump (resource
    // order; drawHero's frame param maps 0 idle, 1 walk1, 3 walk2, 2 jump).
    Bitmap[][] heroBmp = new Bitmap[5][4];
    // v1.5 ANIMATION PASS (assets-src/rendered-anim/WIRING.md): the extended
    // sets. animBmp[char][slot]: 0..5 run1..run6, 6 fall, 7 skid, 8 ability A
    // (Nando flip / Leo hover / Nova climb / Gearbeard guard / Vex dash),
    // 9 ability B (Gearbeard pound only). The frames are CANVAS-normalised
    // per sheet, so they are drawn by canvas height, bottom-anchored, and
    // the run cycle's baked-in bob plays with no per-frame offsets.
    Bitmap[][] animBmp = new Bitmap[5][];
    static final int A_RUN = 0, A_FALL = 6, A_SKID = 7, A_AB1 = 8, A_AB2 = 9;
    static final int[][] ANIM_RES = {
        {R.drawable.pax_run1, R.drawable.pax_run2, R.drawable.pax_run3, R.drawable.pax_run4, R.drawable.pax_run5, R.drawable.pax_run6, R.drawable.pax_fall, R.drawable.pax_skid, R.drawable.pax_flip},
        {R.drawable.bolt_run1, R.drawable.bolt_run2, R.drawable.bolt_run3, R.drawable.bolt_run4, R.drawable.bolt_run5, R.drawable.bolt_run6, R.drawable.bolt_fall, R.drawable.bolt_skid, R.drawable.bolt_hover},
        {R.drawable.nova_run1, R.drawable.nova_run2, R.drawable.nova_run3, R.drawable.nova_run4, R.drawable.nova_run5, R.drawable.nova_run6, R.drawable.nova_fall, R.drawable.nova_skid, R.drawable.nova_climb},
        {R.drawable.gearbeard_run1, R.drawable.gearbeard_run2, R.drawable.gearbeard_run3, R.drawable.gearbeard_run4, R.drawable.gearbeard_run5, R.drawable.gearbeard_run6, R.drawable.gearbeard_fall, R.drawable.gearbeard_skid, R.drawable.gearbeard_guard, R.drawable.gearbeard_pound},
        {R.drawable.vex_run1, R.drawable.vex_run2, R.drawable.vex_run3, R.drawable.vex_run4, R.drawable.vex_run5, R.drawable.vex_run6, R.drawable.vex_fall, R.drawable.vex_skid, R.drawable.vex_dash},
    };
    Bitmap[] castPortrait = new Bitmap[5];
    Bitmap[] kingBmp = new Bitmap[9];   // v1.1: rendered KING GEAR (idle, walk1, walk2, telegraph, charge, stunned, hit, defeat, roar)
    // v1.4: rendered sub-bosses (assets-src/rendered-subboss/WIRING.md) —
    // 7 poses each: idle, walk1, walk2, telegraph, attack, stunned, defeat.
    Bitmap[] brambleBmp = new Bitmap[7], voltBmp = new Bitmap[7];
    static final int[] BRAMBLE_RES = {R.drawable.bramble_idle, R.drawable.bramble_walk1, R.drawable.bramble_walk2, R.drawable.bramble_telegraph, R.drawable.bramble_attack, R.drawable.bramble_stunned, R.drawable.bramble_defeat};
    static final int[] VOLT_RES = {R.drawable.volt_idle, R.drawable.volt_walk1, R.drawable.volt_walk2, R.drawable.volt_telegraph, R.drawable.volt_attack, R.drawable.volt_stunned, R.drawable.volt_defeat};
    // v1.6: Phase D's pair ride the same 7-pose map (WIRING §3): Galehawk's
    // walk frames are his fly frames, the Forgemaster's attack is his
    // rolling charge.
    Bitmap[] galeBmp = new Bitmap[7], forgeBmp = new Bitmap[7];
    static final int[] GALE_RES = {R.drawable.gale_idle, R.drawable.gale_walk1, R.drawable.gale_walk2, R.drawable.gale_telegraph, R.drawable.gale_attack, R.drawable.gale_stunned, R.drawable.gale_defeat};
    static final int[] FORGE_RES = {R.drawable.forge_idle, R.drawable.forge_walk1, R.drawable.forge_walk2, R.drawable.forge_telegraph, R.drawable.forge_attack, R.drawable.forge_stunned, R.drawable.forge_defeat};
    // v1.4: per-pose core-glow anchors (fraction of sprite w/h, origin
    // top-left) from rendered-subboss/WIRING.md §4. Voltclaw's STUNNED
    // anchor moves — his shell cracks open on top (0.53, 0.19).
    static final float[][] BRAMBLE_CORE = {{0.60f, 0.16f}, {0.60f, 0.13f}, {0.61f, 0.19f}, {0.60f, 0.16f}, {0.58f, 0.20f}, {0.62f, 0.17f}, {0.57f, 0.12f}};
    static final float[][] VOLT_CORE = {{0.27f, 0.46f}, {0.24f, 0.47f}, {0.26f, 0.42f}, {0.28f, 0.47f}, {0.26f, 0.46f}, {0.53f, 0.19f}, {0.27f, 0.46f}};
    // v1.6: Phase D core anchors (WIRING §4). Galehawk's wind sac rides
    // low and forward; the Forgemaster's furnace heart is the ring hub —
    // (0.50, 0.50) in every pose by construction.
    static final float[][] GALE_CORE = {{0.32f, 0.60f}, {0.15f, 0.77f}, {0.27f, 0.58f}, {0.13f, 0.56f}, {0.14f, 0.75f}, {0.14f, 0.75f}, {0.31f, 0.68f}};
    static final float[][] FORGE_CORE = {{0.50f, 0.50f}, {0.50f, 0.50f}, {0.50f, 0.50f}, {0.50f, 0.50f}, {0.50f, 0.50f}, {0.50f, 0.50f}, {0.50f, 0.50f}};
    // v1.0: the RENDERED clouds (assets-src/rendered-clouds/WIRING.md) —
    // wide is the icon cloud, puff/round/long are the decorative layers,
    // bank is the NEAR bottom framing. Null at draw time = the v0.98
    // rect-cluster fallback in drawCloudAt / drawDecoLayer.
    Bitmap cloudWide, cloudRound, cloudLong, cloudPuff, cloudBank;
    static final int[] CLOUD_RES = {R.drawable.cloud_wide, R.drawable.cloud_round, R.drawable.cloud_long, R.drawable.cloud_puff, R.drawable.cloud_bank};
    void setClouds(Bitmap[] c) {
        if (c == null) return;
        cloudWide = c[0]; cloudRound = c[1]; cloudLong = c[2]; cloudPuff = c[3]; cloudBank = c[4];
    }
    static final PorterDuffColorFilter CLOUD_TINT_FAR = new PorterDuffColorFilter(Color.rgb(184, 209, 255), PorterDuff.Mode.MULTIPLY);   // rgb(0.72, 0.82, 1.00)
    static final PorterDuffColorFilter CLOUD_TINT_MID = new PorterDuffColorFilter(Color.rgb(224, 237, 255), PorterDuff.Mode.MULTIPLY);   // rgb(0.88, 0.93, 1.00)
    static final PorterDuffColorFilter CLOUD_TINT_BANK = new PorterDuffColorFilter(Color.rgb(235, 245, 255), PorterDuff.Mode.MULTIPLY);  // rgb(0.92, 0.96, 1.00)
    // v0.99: resource tables shared by loadArt() (sync fallback) and the
    // deferred background decode, so both paths decode identical art.
    static final int[] BG_RES = {R.drawable.bg_zone1, R.drawable.bg_zone2, R.drawable.bg_zone3, R.drawable.bg_zone4, R.drawable.bg_zone5};
    static final int[][] HERO_RES = {
        {R.drawable.pax_idle, R.drawable.pax_walk1, R.drawable.pax_walk2, R.drawable.pax_jump},
        {R.drawable.bolt_idle, R.drawable.bolt_walk1, R.drawable.bolt_walk2, R.drawable.bolt_jump},
        {R.drawable.nova_idle, R.drawable.nova_walk1, R.drawable.nova_walk2, R.drawable.nova_jump},
        {R.drawable.gearbeard_idle, R.drawable.gearbeard_walk1, R.drawable.gearbeard_walk2, R.drawable.gearbeard_jump},
        {R.drawable.vex_idle, R.drawable.vex_walk1, R.drawable.vex_walk2, R.drawable.vex_jump},
    };
    static final int[] PORT_RES = {R.drawable.cast_pax, R.drawable.cast_bolt, R.drawable.cast_nova, R.drawable.cast_gearbeard, R.drawable.cast_vex};
    static final int[] KING_RES = {R.drawable.king_idle, R.drawable.king_walk1, R.drawable.king_walk2, R.drawable.king_telegraph, R.drawable.king_charge, R.drawable.king_stunned, R.drawable.king_hit, R.drawable.king_defeat, R.drawable.king_roar};   // v1.1
    final android.graphics.Path headClip = new android.graphics.Path();   // v0.96 progress-head clip
    final Paint bmpPaint = new Paint();
    final Rect bmpSrc = new Rect();
    final RectF bmpDst = new RectF();
    static final String[] CAST_NAMES = {"NANDO", "LEO", "CAPTAIN NOVA", "GEARBEARD", "VEX"};
    static final String[] CAST_LINES = {
        "NANDO: CURIOUS, BRAVE, FIRST TO TAP A MYSTERY BLOCK.",
        "LEO: A ROBOT WHO BEEPS WHEN TREASURE IS NEAR. IT IS ALWAYS NEAR.",
        "CAPTAIN NOVA: NAPS BETWEEN GALAXIES. LANDS ON HER FEET IN ALL OF THEM.",
        "GEARBEARD: OLDEST TURTLE IN THE DEPTHS. UNDEFEATED AT SHELL CHESS.",
        "VEX: FAST, SMUG, ALWAYS AHEAD - UNTIL THE FLAG."
    };

    // ---------- apps overlay ----------
    boolean appsOpen = false;
    float appScroll = 0f, appScrollVel = 0f;
    // v0.6 SELECT-menu geometry (px), computed by layoutAppsMenu() on every
    // draw/tap so the hit cells can never drift from the drawn cells.
    float apX, apY, apW, apH, apInnerTop, apInnerBot, apContentH;
    final RectF btnAppsClose = new RectF();
    final List<RectF> appCellRects = new ArrayList<>();     // content-space hit cells
    final List<AppEntry> appCellApps = new ArrayList<>();   // app per hit cell

    // ---------- touch (legacy single-pointer bookkeeping for taps) ----------
    float downX, downY; long downT; boolean dragged;
    float pressX = -9999f, pressY = -9999f; boolean pressActive = false;   // v1.0 menu kit press point

    public GameView(Context c) {
        super(c);
        host = (MainActivity) c;
        prefs = c.getSharedPreferences("supernexus", Context.MODE_PRIVATE);
        coins = prefs.getInt("coins", 0);
        unlocked = prefs.getInt("unlocked", 1);
        // v0.7 settings + audio/haptics engines
        setMusic = prefs.getInt("set_music", 70);
        setSfx = prefs.getInt("set_sfx", 80);
        setHaptics = prefs.getBoolean("set_haptics", true);
        setAttract = prefs.getBoolean("set_attract", true);
        setIntro = prefs.getBoolean("set_intro", true);
        // v0.8 settings
        setTheme = prefs.getInt("set_theme", 0);
        setTimeWorld = prefs.getBoolean("set_timeworld", true);
        taught1 = prefs.getBoolean("taught1", false);
        selChar = Math.max(0, Math.min(4, prefs.getInt("char", 0)));   // v0.9 selected cast member
        heroChar = selChar;
        for (int i = 0; i < 8; i++) gearOwned[i] = prefs.getBoolean("gear_" + i, false);   // v1.2 gear (Phase A)
        for (int z = 0; z < 5; z++) shardMask[z] = prefs.getInt("shards_" + z, 0) & 0xF;   // v1.3 Star Shards (§4.1)
        // v0.95 persisted state
        setRinger = prefs.getBoolean("set_ringer", true);
        onboardDone = prefs.getBoolean("onboard_done", false);
        String hp = prefs.getString("hidden_pkgs", "");
        if (hp != null && !hp.isEmpty()) for (String s : hp.split(",")) if (!s.isEmpty()) hiddenPkgs.add(s);
        wxCity = prefs.getString("weather_city", "");
        wxTempF = prefs.getInt("wx_temp", Integer.MIN_VALUE);
        wxCode = prefs.getInt("wx_code", -1);
        wxTimeMs = prefs.getLong("wx_time", 0);
        wxLat = prefs.getFloat("wx_lat", 0f); wxLon = prefs.getFloat("wx_lon", 0f);
        wxGeoCity = prefs.getString("wx_geo_city", "");
        wxName = prefs.getString("wx_name", "");
        // v0.99 CRASH BOOT: a fresh uncaught-crash record (< 60s old, left
        // by MainActivity's handler before it relaunched us) boots straight
        // into Safe Mode. Wrapped: a prefs hiccup must never take the
        // constructor — and with it the whole home screen — down.
        safeStrikes = prefs.getInt("crash_strikes", 0);
        try {
            long crashMs = prefs.getLong("crash_last_ms", 0);
            if (crashMs > 0 && System.currentTimeMillis() - crashMs < 60000L) {
                safeMode = true;
                lastCrashSurface = "crash";
            }
        } catch (Throwable ignored) {}
        // v1.7 UPDATE = COLD BOOT (Jeff's rule, 2026-12-07): every update
        // boots like a first install — loading screen, then START — with
        // all progress intact. The running versionCode (read live from
        // PackageManager; the build stamps it in aapt2) is compared with
        // the stored one BEFORE any session restore is applied:
        //   different (upgrade OR downgrade)          -> cold boot
        //   no stored value, but an existing save     -> cold boot (an
        //     install that predates this feature)
        //   no stored value and no save               -> first install;
        //     the normal first boot already loads in
        //   same version                              -> untouched: the
        //     resident home keeps its place, restore works as v0.99 made it
        // A cold boot drops ONLY the ephemeral session snapshot (the five
        // session_* keys) — unlocks, stars, coins, gear, shards, settings,
        // customs, dock and hidden apps are never touched. If the version
        // read itself fails, fail SAFE toward the loading screen: a
        // spurious cold boot costs one START tap, a missed one breaks the
        // rule. Safe Mode is not fought: the crash boot above still wins
        // the screen, and a Safe Mode restart never re-runs this check.
        coldBoot = false;
        int curVerCode = -1;
        try {
            curVerCode = host.getPackageManager()
                    .getPackageInfo(host.getPackageName(), 0).versionCode;
        } catch (Throwable ignored) { curVerCode = -1; }
        try {
            int storedVer = prefs.getInt("last_version_code", -1);
            boolean hasSave = onboardDone || prefs.contains("unlocked")
                    || prefs.contains("coins") || prefs.contains("char");
            if (curVerCode < 0) coldBoot = true;
            else if (storedVer < 0) coldBoot = hasSave;
            else coldBoot = storedVer != curVerCode;
            if (coldBoot) {
                prefs.edit().remove("session_ms").remove("session_screen")
                        .remove("session_level").remove("session_char")
                        .remove("session_mapscroll").apply();
            }
            if (curVerCode >= 0 && storedVer != curVerCode)
                prefs.edit().putInt("last_version_code", curVerCode).apply();
        } catch (Throwable ignored) { coldBoot = true; }
        // v0.99 SESSION RESTORE: a < 12h-old snapshot of a map / level /
        // editor session comes back after process death. Safe Mode wins
        // over restore, and onboarding (first run) wins over both — a new
        // user always meets the game properly. Consumed on use so a second
        // cold start never loop-restores.
        if (!safeMode && onboardDone && !coldBoot) {
            try {
                long sMs = prefs.getLong("session_ms", 0);
                int sScreen = prefs.getInt("session_screen", S_LOAD);
                if (sMs > 0 && System.currentTimeMillis() - sMs < 12L * 60 * 60 * 1000
                        && (sScreen == S_MAP || sScreen == S_LEVEL || sScreen == S_EDIT)) {
                    int sLevel = Math.max(0, Math.min(19, prefs.getInt("session_level", 0)));
                    int sChar = Math.max(0, Math.min(4, prefs.getInt("session_char", selChar)));
                    selChar = sChar; heroChar = sChar;
                    curLevel = sLevel;
                    if (sScreen == S_EDIT) { restoreEditorPending = true; screen = S_MAP; }
                    else screen = sScreen;
                    sessionRestored = true;
                    showToast("WELCOME BACK");
                }
                if (sMs > 0) prefs.edit().remove("session_ms").remove("session_screen")
                        .remove("session_level").remove("session_char").remove("session_mapscroll").apply();
            } catch (Throwable ignored) {}
        }
        snd = new Snd();
        try { vib = (android.os.Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE); }
        catch (Exception ignored) { vib = null; }
        tp.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tp.setAntiAlias(false);
        p.setAntiAlias(false);
        bmpPaint.setFilterBitmap(true);
        bmpPaint.setAntiAlias(false);
        // v0.99 STARTUP: art decode + the installed-apps query used to run
        // synchronously HERE, ahead of the first frame — the two heaviest
        // costs in the cold start. Both move to a background thread; every
        // draw path already tolerates missing art (gradient sky, block
        // placeholders) and an empty app cache, so frame one paints at
        // once and the real content swaps in when it lands.
        startDeferredInit();
        loadDock();
        refreshCustomSet();
        // v0.5 ONE-TIME migration (Jeff's order, 2026-12-07): level 1's old
        // saved layout is wiped unconditionally so level 1 starts fresh on
        // the wide side-scroll map. No other level's file is touched.
        if (!prefs.getBoolean("wipe_level1_v05_done", false)) {
            deleteCustom(0);
            prefs.edit().putBoolean("wipe_level1_v05_done", true).apply();
            Log.i("SNB", "v0.5 migration: level 1 saved layout wiped (one-time, Jeff's order)");
        }
        // v0.9 ONE-TIME migration: the seeded layouts were redesigned from
        // scratch (authored designs replace the procedural scatter). A saved
        // custom file that is object-for-object the OLD (v0.8) seeded layout
        // is an unedited copy, not a real build — delete it so the new
        // design shows. Genuinely edited customs are untouched.
        if (!prefs.getBoolean("designs_v09_done", false)) {
            for (int i = 0; i < 20; i++) {
                List<LObj> raw = parseCustom(i, false);
                if (raw != null && customVersion(i) >= 2 && isLegacyWideSeededEquivalent(i, raw)) {
                    deleteCustom(i);
                    Log.i("SNB", "v0.9 migration: level " + (i + 1) + " unedited v0.8 seeded copy deleted; new design will show");
                }
            }
            prefs.edit().putBoolean("designs_v09_done", true).apply();
        }
    }

    Bitmap decode(int id) {
        // v2.2 (CODE_REVIEW MUST-2): catch Throwable, not just Exception —
        // an OutOfMemoryError is an Error, and on a low-RAM phone it is
        // exactly what a 111 MB decode can throw. A failed bitmap becomes
        // a placeholder (every draw path already null-checks) and flags
        // the degraded-init state instead of killing the init thread.
        try { return BitmapFactory.decodeResource(host.getResources(), id); }
        catch (Throwable t) { artDecodeFailed = true; return null; }
    }

    /** v2.2 (MUST-2): a degraded init leaves a crash-record entry — count
     *  + exception class name only, the crash handler's privacy rule.
     *  Deliberately NOT crash_last_ms: that key arms the 60-second
     *  Safe-Mode boot, and reduced art is not a crash loop. */
    void recordInitDegradation() {
        try {
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("crash_count", prefs.getInt("crash_count", 0) + 1);
            ed.putString("crash_last_class", initFailClass.isEmpty() ? "ArtIncomplete" : initFailClass);
            ed.putLong("init_degraded_ms", System.currentTimeMillis());
            ed.apply();
        } catch (Throwable ignored) {}
    }
    void loadArt() {
        for (int i = 0; i < 5; i++) bgZone[i] = decode(BG_RES[i]);
        bgMapBmp = decode(R.drawable.bg_map);
        // v0.96: the full rendered cast (assets-src/rendered-cast/WIRING.md)
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 4; j++) heroBmp[i][j] = decode(HERO_RES[i][j]);
            castPortrait[i] = decode(PORT_RES[i]);
        }
        for (int i = 0; i < 5; i++) {   // v1.5 extended animation sets
            animBmp[i] = new Bitmap[ANIM_RES[i].length];
            for (int j = 0; j < ANIM_RES[i].length; j++) animBmp[i][j] = decode(ANIM_RES[i][j]);
        }
        turtleBmp = decode(R.drawable.turtle_walk);
        shellBmp = decode(R.drawable.turtle_shell);
        Bitmap[] cl = new Bitmap[5];   // v1.0 rendered clouds
        for (int i = 0; i < 5; i++) cl[i] = decode(CLOUD_RES[i]);
        setClouds(cl);
        for (int i = 0; i < 9; i++) kingBmp[i] = decode(KING_RES[i]);   // v1.1 rendered boss
        for (int i = 0; i < 7; i++) { brambleBmp[i] = decode(BRAMBLE_RES[i]); voltBmp[i] = decode(VOLT_RES[i]); }   // v1.4 sub-bosses
        for (int i = 0; i < 7; i++) { galeBmp[i] = decode(GALE_RES[i]); forgeBmp[i] = decode(FORGE_RES[i]); }   // v1.6 sub-bosses II
    }

    /** v0.99: background half of the cold start. Decodes every bitmap and
     *  runs the installed-apps query OFF the main thread, then posts one
     *  swap-in runnable. If the thread itself can't start, fall back to
     *  the old synchronous path — a slow start beats a broken one. */
    void startDeferredInit() {
        try {
            new Thread(() -> {
                final Bitmap[] bg = new Bitmap[5];
                final Bitmap[][] heroes = new Bitmap[5][4];
                final Bitmap[] ports = new Bitmap[5];
                final Bitmap[][] anims = new Bitmap[5][];   // v1.5 extended animation sets ride the same thread
                final Bitmap[] clouds = new Bitmap[5];   // v1.0 rendered clouds ride the same thread
                final Bitmap[] kings = new Bitmap[9];   // v1.1 rendered boss rides the same thread
                final Bitmap[] brambles = new Bitmap[7], volts = new Bitmap[7];   // v1.4 sub-bosses ride the same thread
                final Bitmap[] gales = new Bitmap[7], forges = new Bitmap[7];   // v1.6 sub-bosses II ride the same thread
                Bitmap map = null, turtle = null, shell = null;
                List<AppEntry> freshApps = null;
                // v2.2 (CODE_REVIEW MUST-2): the whole body is guarded.
                // ANY failure — an Error from a decode that escaped its
                // own catch, a Throwable out of queryApps() — is recorded
                // and the swap-in STILL posts below with whatever art
                // made it, so the game can never sit half-initialised
                // with deferredInitDone stuck false.
                try {
                    for (int i = 0; i < 5; i++) bg[i] = decode(BG_RES[i]);
                    map = decode(R.drawable.bg_map);
                    for (int i = 0; i < 5; i++)
                        for (int j = 0; j < 4; j++) heroes[i][j] = decode(HERO_RES[i][j]);
                    for (int i = 0; i < 5; i++) ports[i] = decode(PORT_RES[i]);
                    for (int i = 0; i < 5; i++) {
                        anims[i] = new Bitmap[ANIM_RES[i].length];
                        for (int j = 0; j < ANIM_RES[i].length; j++) anims[i][j] = decode(ANIM_RES[i][j]);
                    }
                    turtle = decode(R.drawable.turtle_walk);
                    shell = decode(R.drawable.turtle_shell);
                    for (int i = 0; i < 5; i++) clouds[i] = decode(CLOUD_RES[i]);
                    for (int i = 0; i < 9; i++) kings[i] = decode(KING_RES[i]);
                    for (int i = 0; i < 7; i++) { brambles[i] = decode(BRAMBLE_RES[i]); volts[i] = decode(VOLT_RES[i]); }
                    for (int i = 0; i < 7; i++) { gales[i] = decode(GALE_RES[i]); forges[i] = decode(FORGE_RES[i]); }
                    freshApps = queryApps();
                } catch (Throwable t) {
                    initFailClass = t == null ? "?" : t.getClass().getName();
                }
                // Degraded = the thread died, a decode failed, or any
                // bitmap simply came back null. Placeholders cover the
                // gaps; the state is surfaced in Settings + About.
                boolean missing = artDecodeFailed || !initFailClass.isEmpty();
                if (!missing) {
                    for (int i = 0; i < 5 && !missing; i++) {
                        if (bg[i] == null || ports[i] == null || clouds[i] == null) missing = true;
                        for (int j = 0; j < 4 && !missing; j++) if (heroes[i][j] == null) missing = true;
                    }
                    for (int i = 0; i < 9 && !missing; i++) if (kings[i] == null) missing = true;
                    if (map == null || turtle == null || shell == null) missing = true;
                }
                artDegraded = missing;
                final Bitmap fMap = map, fTurtle = turtle, fShell = shell;
                final List<AppEntry> fApps = freshApps;
                post(() -> applyDeferredInit(bg, fMap, heroes, ports, anims, fTurtle, fShell, clouds, kings, brambles, volts, gales, forges, fApps));
            }, "snb-init").start();
        } catch (Throwable t) {
            deferredInitDone = true;
            try { loadArt(); } catch (Throwable ignored) {}
            try { loadApps(); } catch (Throwable ignored) {}
            artDegraded = artDecodeFailed;
            if (artDegraded) { initFailClass = t == null ? "?" : t.getClass().getName(); recordInitDegradation(); }
        }
    }

    /** v0.99: the swap-in (UI thread). Mirrors refreshApps' post-swap
     *  repair: hidden list pruned, dock slots healed (on a true first run
     *  the constructor's loadDock found an empty app list, so unresolved
     *  slots get their system defaults now), sections rebuilt. */
    void applyDeferredInit(Bitmap[] bg, Bitmap map, Bitmap[][] heroes, Bitmap[] ports, Bitmap[][] anims,
                           Bitmap turtle, Bitmap shell, Bitmap[] clouds, Bitmap[] kings,
                           Bitmap[] brambles, Bitmap[] volts, Bitmap[] gales, Bitmap[] forges, List<AppEntry> freshApps) {
        if (deferredInitDone) return;
        deferredInitDone = true;
        try {
            for (int i = 0; i < 5; i++) {
                bgZone[i] = bg[i];
                for (int j = 0; j < 4; j++) heroBmp[i][j] = heroes[i][j];
                castPortrait[i] = ports[i];
                animBmp[i] = anims[i];   // v1.5
            }
            bgMapBmp = map; turtleBmp = turtle; shellBmp = shell;
            setClouds(clouds);   // v1.0
            for (int i = 0; i < 9; i++) kingBmp[i] = kings[i];   // v1.1
            for (int i = 0; i < 7; i++) { brambleBmp[i] = brambles[i]; voltBmp[i] = volts[i]; }   // v1.4
            for (int i = 0; i < 7; i++) { galeBmp[i] = gales[i]; forgeBmp[i] = forges[i]; }   // v1.6
        } catch (Throwable ignored) {}
        try {
            if (freshApps != null) { apps.clear(); apps.addAll(freshApps); }
            else loadApps();   // v2.2 (MUST-2): the init thread's app query died — fall back to the synchronous load rather than an app-less launcher
            boolean pruned = hiddenPkgs.retainAll(new HashSet<>(pkgSet()));
            if (pruned) saveHidden();
            boolean dockChanged = false;
            for (int i = 0; i < 4; i++)
                if (dockPkg[i] != null && appByPkg(dockPkg[i]) == null) { dockPkg[i] = null; dockCls[i] = null; dockChanged = true; }
            boolean dockEmpty = dockPkg[0] == null && dockPkg[1] == null && dockPkg[2] == null && dockPkg[3] == null;
            if (dockChanged || dockEmpty) { resolveDefaultDock(dockChanged); saveDock(); }
            buildAppSections();
            appsLoaded = true;
            lastAppsRefreshMs = System.currentTimeMillis();
            refreshUsageStats();
        } catch (Throwable ignored) {}
        if (artDegraded) recordInitDegradation();   // v2.2 (MUST-2): the degraded state leaves a paper trail
        invalidate();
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

    void onHostResume() {
        hostVisible = true;   // v0.99: the draw loop may run again
        battClock = 9f;
        refreshUsageStats();         // v0.98: the usage grant may have changed in Settings (v0.99: no-ops until deferred init lands)
        refreshApps(false);          // v0.95: pick up installs/uninstalls (throttled; v0.99: gated on deferred init)
        ringerCheckMs = 0;           // v0.95: re-read the ringer the moment we return
        ringerTick();
        if (snd != null) {
            snd.setMusicVol(ringerMuted ? 0f : setMusic / 100f);
            snd.setSfxVol(setSfx / 100f);
            snd.start();
        }
        invalidate();   // v0.99: restart the loop if it stopped while hidden
    }

    /** v0.7: host pause — the audio engine must not leak threads/tracks.
     *  v0.99: also stop the draw loop (scheduleNextFrame refuses to
     *  reschedule while hidden) and snapshot the session for restore. */
    void onHostPause() {
        hostVisible = false;
        // v2.0 (§4.6/§4.7): app pause is an AUTO exit path — the campaign
        // ends (coins restored inside endAuto, results card waiting on
        // return) and AUTO writes NO session: the pre-AUTO snapshot stays
        // on disk, so a dead app restores the map/start, never a campaign.
        if (aiMode == AI_AUTO) endAuto(3);
        if (screen == S_EDIT && edDirty) writeDraftNow();   // v1.8 (§3.13): autosave on pause — an edit survives the app dying
        if (!autoCard) saveSession();
        if (snd != null) snd.stop();
    }

    // v0.99 lifecycle backstops: even if a host callback is ever missed,
    // attachment + window visibility alone can stop the loop.
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        viewAttached = true;
        if (hostVisible) invalidate();
    }
    @Override protected void onDetachedFromWindow() {
        viewAttached = false;
        super.onDetachedFromWindow();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        windowVisible = visibility == VISIBLE;
        if (windowVisible && hostVisible) invalidate();
    }

    /** v0.99 SESSION SNAPSHOT: screen + level + hero + timestamp, apply()
     *  only (never commit() on a hot path). Self-play states (teasers,
     *  demos, the intro movie) and Safe Mode are NOT sessions — they save
     *  as "nothing to restore". The map is a single fixed screen, so its
     *  scroll offset is saved as 0 (there is no map scroll state). */
    void saveSession() {
        if (safeMode) return;
        try {
            int sScreen = (aiMode != 0 || introActive) ? S_LOAD : screen;
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("session_screen", sScreen);
            ed.putInt("session_level", sScreen == S_EDIT ? editLevel : curLevel);
            ed.putInt("session_char", selChar);
            ed.putInt("session_mapscroll", 0);
            ed.putLong("session_ms", System.currentTimeMillis());
            ed.apply();
        } catch (Throwable ignored) {}
    }

    // ================= v0.7 HELPERS =================
    /** Pick the music for the current screen and keep its gain current.
     *  Levels/editor play their zone theme at full setting gain; map and
     *  start screen play the calm Zone 1 theme at 55% gain. */
    void musicTick() {
        if (snd == null || !snd.running()) return;
        if (ringerMuted) { snd.setMusicVol(0f); return; }   // v0.95: ringer respect — the loop stays loaded but silent
        int zone; float g;
        if (screen == S_LEVEL) {
            // v1.9 (§3.9): a custom's music meta — a zone track, AUTO (the
            // theme's own track), or OFF (silence; the loop stays loaded)
            if (levelIsCustom && runMeta != null && runMeta.music == 5) { snd.setMusicVol(0f); return; }
            zone = levelIsCustom && runMeta != null && runMeta.music >= 0 ? runMeta.music
                    : runZone >= 0 ? runZone : curLevel / 4;
            g = 1f;
        }
        else if (screen == S_EDIT) {
            if (edMeta != null && edMeta.music == 5) { snd.setMusicVol(0f); return; }
            zone = edMeta != null && edMeta.music >= 0 ? edMeta.music
                    : edMeta != null && edMeta.zone >= 0 ? edMeta.zone : editLevel / 4;
            g = 1f;
        }
        else { zone = 0; g = 0.55f; }
        snd.setMusicVol(setMusic / 100f * g);
        snd.playMusic(zone);
    }

    void sfx(int id) { if (snd != null && !ringerMuted) snd.play(id); }   // v0.95: SFX mute with the ringer too

    /** Gameplay haptics — NEVER in self-play modes (aiMode != 0): the phone
     *  sits idle as a home-screen background and must not buzz on a table. */
    void buzz(long ms) {
        if (!setHaptics || aiMode != 0 || vib == null) return;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26)
                vib.vibrate(android.os.VibrationEffect.createOneShot(ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
            else vib.vibrate(ms);
        } catch (Exception ignored) {}
    }
    void buzzWave(long[] pat, int[] amp) {
        if (!setHaptics || aiMode != 0 || vib == null) return;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26)
                vib.vibrate(android.os.VibrationEffect.createWaveform(pat, amp, -1));
            else vib.vibrate(pat, -1);
        } catch (Exception ignored) {}
    }
    /** Menu-confirm tick (10ms) — user-initiated only, so aiMode doesn't gate it. */
    void buzzMenu() {
        if (!setHaptics || vib == null) return;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 26)
                vib.vibrate(android.os.VibrationEffect.createOneShot(10, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
            else vib.vibrate(10);
        } catch (Exception ignored) {}
    }

    void saveSettings() {
        prefs.edit().putInt("set_music", setMusic).putInt("set_sfx", setSfx)
                .putBoolean("set_haptics", setHaptics).putBoolean("set_attract", setAttract)
                .putBoolean("set_intro", setIntro)
                .putInt("set_theme", setTheme)
                .putBoolean("set_timeworld", setTimeWorld)
                .putBoolean("set_ringer", setRinger).apply();
        if (snd != null) snd.setSfxVol(setSfx / 100f);
    }

    // ================= v0.8 DOCK =================
    /** Load the 4 dock slots: saved choice first, else resolve the system
     *  defaults (dialer / SMS / camera / browser) once and persist them. */
    void loadDock() {
        boolean anySaved = false;
        for (int i = 0; i < 4; i++) {
            dockPkg[i] = prefs.getString("dock_" + i + "_pkg", null);
            dockCls[i] = prefs.getString("dock_" + i + "_cls", null);
            if (dockPkg[i] != null) anySaved = true;
        }
        if (anySaved) return;
        resolveDefaultDock(false);
        saveDock();
    }
    /** v0.95 (extracted from v0.8 loadDock): fill EMPTY dock slots from the
     *  system defaults (dialer / SMS / camera / browser, then known-package
     *  guesses). onlyEmpty=false fills all four (first run); true respects
     *  the user's existing picks (post-refresh repair). */
    void resolveDefaultDock(boolean onlyEmpty) {
        String[] pkgs = new String[4];
        try {   // dialer
            android.telecom.TelecomManager tm = (android.telecom.TelecomManager) host.getSystemService(Context.TELECOM_SERVICE);
            if (tm != null) pkgs[0] = tm.getDefaultDialerPackage();
        } catch (Exception ignored) {}
        try { pkgs[1] = android.provider.Telephony.Sms.getDefaultSmsPackage(host); } catch (Exception ignored) {}
        try {   // camera: whoever answers the capture intent
            Intent ci = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            ResolveInfo ri = host.getPackageManager().resolveActivity(ci, 0);
            if (ri != null && ri.activityInfo != null) pkgs[2] = ri.activityInfo.packageName;
        } catch (Exception ignored) {}
        try {   // browser: whoever answers a web link
            Intent bi = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://example.com"));
            ResolveInfo ri = host.getPackageManager().resolveActivity(bi, 0);
            if (ri != null && ri.activityInfo != null) pkgs[3] = ri.activityInfo.packageName;
        } catch (Exception ignored) {}
        String[] guesses = {"com.google.android.dialer", "com.google.android.apps.messaging",
                "com.google.android.GoogleCamera", "com.android.chrome"};
        String[] samsung = {"com.samsung.android.dialer", "com.samsung.android.messaging",
                "com.sec.android.app.camera", "com.sec.android.app.sbrowser"};
        for (int i = 0; i < 4; i++) {
            if (onlyEmpty && dockPkg[i] != null) continue;
            String want = pkgs[i];
            AppEntry e = want != null ? appByPkg(want) : null;
            if (e == null) e = appByPkg(guesses[i]);
            if (e == null) e = appByPkg(samsung[i]);
            if (e != null) { dockPkg[i] = e.pkg; dockCls[i] = e.cls; }
        }
    }
    void saveDock() {
        SharedPreferences.Editor ed = prefs.edit();
        for (int i = 0; i < 4; i++) {
            ed.putString("dock_" + i + "_pkg", dockPkg[i]);
            ed.putString("dock_" + i + "_cls", dockCls[i]);
        }
        ed.apply();
    }
    AppEntry dockApp(int i) { return dockPkg[i] != null ? appByPkg(dockPkg[i]) : null; }
    /** Lay out the 4 dock slots centred on cx at row y with square size s. */
    void layoutDockRow(RectF[] into, float cx, float y, float s) {
        float gap = C * 0.7f, total = 4 * s + 3 * gap, x = cx - total / 2f;
        for (int i = 0; i < 4; i++) into[i].set(x + i * (s + gap), y, x + i * (s + gap) + s, y + s);
    }
    int dockAt(float x, float y) {
        RectF[] set = dockSet();
        for (int i = 0; i < 4; i++) if (set[i].contains(x, y)) return i;
        return -1;
    }
    void launchDock(int i) {
        if (dockPkg[i] == null) { openAppsForPick(i); return; }   // "+" slot opens the picker
        sfx(Snd.TAP); buzzMenu();
        host.launchApp(dockPkg[i], dockCls[i]);
    }
    void openAppsForPick(int slot) {
        appsPickSlot = slot;
        appsOpen = true; appScroll = 0; appScrollVel = 0;
        sfx(Snd.TAP); buzzMenu();
    }
    /** Draw the dock row at the given rects. barCol < 0 = no backing bar. */
    void drawDockRow(Canvas cv, RectF[] rects, int barCol) {
        RectF r0 = rects[0], r3 = rects[3];
        if (barCol >= 0) {
            roundRectPx(cv, r0.left - C * 0.8f, r0.top - C * 0.55f,
                    (r3.right - r0.left) + C * 1.6f, r0.height() + C * 1.1f, C * 0.9f, 0xB8101420);
            roundRectPx(cv, r0.left - C * 0.8f, r0.top - C * 0.55f,
                    (r3.right - r0.left) + C * 1.6f, 3, C * 0.4f, th().accent);
        }
        for (int i = 0; i < 4; i++) {
            RectF r = rects[i];
            boolean held = dockDownIdx == i && rects == dockSet();
            roundRectPx(cv, r.left + 2, r.top + 3, r.width(), r.height(), C * 0.7f, 0xFF0A0A0E);
            roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.7f, held ? th().accent : th().deckBody);
            AppEntry a = dockApp(i);
            if (a != null && a.icon != null) {
                float pad = r.width() * 0.13f;
                cv.drawBitmap(a.icon, null, new RectF(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad), null);
            } else if (a != null) {
                String l1 = a.label.length() > 4 ? a.label.substring(0, 4) : a.label;
                textPx(cv, l1, r.centerX(), r.centerY() + C * 0.4f, C * 1.0f, th().deckText, Paint.Align.CENTER);
            } else {
                textPx(cv, "+", r.centerX(), r.centerY() + C * 1.1f, C * 2.2f, th().deckText, Paint.Align.CENTER);
            }
            int nb = notifCountFor(dockPkg[i]);
            if (nb > 0) drawBadge(cv, r.right - C * 0.15f, r.top + C * 0.15f, nb);
        }
    }
    /** Red pixel badge with a count (shared: dock, apps menu, icon spots). */
    void drawBadge(Canvas cv, float cx, float cy, int n) {
        float r = C * 0.78f;
        circlePx(cv, cx, cy, r + 2, 0xFFFFFFFF);
        circlePx(cv, cx, cy, r, 0xFFE63946);
        textPx(cv, n > 99 ? "99" : String.valueOf(n), cx, cy + C * 0.42f, C * 0.95f, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    // ================= v0.8 NOTIFICATIONS =================
    boolean notifEnabled() {
        try {
            String flat = android.provider.Settings.Secure.getString(
                    host.getContentResolver(), "enabled_notification_listeners");
            return flat != null && flat.contains(host.getPackageName());
        } catch (Exception e) { return false; }
    }
    int notifCountFor(String pkg) {
        if (pkg == null) return 0;
        try {
            if (NotifListener.connected) {
                synchronized (NotifListener.latest) {
                    Integer c = NotifListener.counts.get(pkg);
                    return c != null ? c : 0;
                }
            }
            // service hasn't connected in this process: fall back to the
            // persisted counts snapshot the service wrote earlier.
            String flat = prefs.getString("notif_counts", "");
            if (flat != null && !flat.isEmpty()) {
                for (String part : flat.split(";")) {
                    int eq = part.lastIndexOf('=');
                    if (eq > 0 && part.substring(0, eq).equals(pkg))
                        return Integer.parseInt(part.substring(eq + 1));
                }
            }
        } catch (Exception ignored) {}
        return 0;
    }
    int notifTotal() {
        int t = 0;
        try {
            if (NotifListener.connected) {
                synchronized (NotifListener.latest) {
                    for (int v : NotifListener.counts.values()) t += v;
                }
            } else {
                String flat = prefs.getString("notif_counts", "");
                if (flat != null && !flat.isEmpty())
                    for (String part : flat.split(";")) {
                        int eq = part.lastIndexOf('=');
                        if (eq > 0) try { t += Integer.parseInt(part.substring(eq + 1)); } catch (Exception ignored) {}
                    }
            }
        } catch (Exception ignored) {}
        return t;
    }
    static String relTime(long when) {
        long m = Math.max(0, (System.currentTimeMillis() - when) / 60000);
        if (m < 1) return "NOW";
        if (m < 60) return m + "M AGO";
        long h = m / 60;
        if (h < 24) return h + "H AGO";
        return (h / 24) + "D AGO";
    }

    // ================= v0.8 CALENDAR =================
    boolean calGranted() {
        try { return host.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED; }
        catch (Exception e) { return false; }
    }
    /** Next event within 7 days, formatted for the signpost. Cached 60s.
     *  Returns null when there is nothing to show (no permission -> the
     *  caller shows the TAP TO ENABLE text; provider errors hide it). */
    String calNext() {
        long now = System.currentTimeMillis();
        if (calLoaded && now - calQueryMs < 60000) return calText;
        calLoaded = true; calQueryMs = now;
        calText = null;
        if (!calGranted()) return null;
        try {
            android.content.ContentResolver cr = host.getContentResolver();
            android.database.Cursor cur = android.provider.CalendarContract.Instances.query(
                    cr, new String[]{"title", "begin"},
                    now, now + 7L * 24 * 3600 * 1000);
            if (cur != null) {
                try {
                    if (cur.moveToFirst()) {
                        String title = cur.getString(0);
                        long begin = cur.getLong(1);
                        java.util.Calendar cb = java.util.Calendar.getInstance();
                        cb.setTimeInMillis(begin);
                        java.util.Calendar cn = java.util.Calendar.getInstance();
                        String day;
                        java.util.Calendar ct = (java.util.Calendar) cn.clone();
                        ct.add(java.util.Calendar.DAY_OF_YEAR, 1);
                        if (cb.get(java.util.Calendar.YEAR) == cn.get(java.util.Calendar.YEAR)
                                && cb.get(java.util.Calendar.DAY_OF_YEAR) == cn.get(java.util.Calendar.DAY_OF_YEAR)) day = "TODAY";
                        else if (cb.get(java.util.Calendar.YEAR) == ct.get(java.util.Calendar.YEAR)
                                && cb.get(java.util.Calendar.DAY_OF_YEAR) == ct.get(java.util.Calendar.DAY_OF_YEAR)) day = "TOMORROW";
                        else day = new SimpleDateFormat("EEE", Locale.US).format(new Date(begin)).toUpperCase(Locale.US);
                        String tm = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(begin));
                        if (title == null || title.isEmpty()) title = "EVENT";
                        if (title.length() > 16) title = title.substring(0, 16);
                        calText = title.toUpperCase(Locale.US) + " - " + day + " " + tm;
                    }
                } finally { cur.close(); }
            }
        } catch (Exception ignored) { calText = null; }
        return calText;
    }

    // ================= v0.95 RINGER RESPECT =================
    /** When the toggle is ON and the phone's ringer is SILENT or VIBRATE,
     *  the game silences itself (music + SFX) and comes back on its own
     *  when the ringer returns to NORMAL. Checked on resume and re-polled
     *  ~every 5s from the frame loop (one cheap getRingerMode call). */
    void ringerTick() {
        long now = System.currentTimeMillis();
        if (now - ringerCheckMs < 5000) return;
        ringerCheckMs = now;
        boolean muted = false;
        if (setRinger) {
            try {
                android.media.AudioManager am = (android.media.AudioManager) host.getSystemService(Context.AUDIO_SERVICE);
                if (am != null) {
                    int mode = am.getRingerMode();
                    muted = mode == android.media.AudioManager.RINGER_MODE_SILENT
                            || mode == android.media.AudioManager.RINGER_MODE_VIBRATE;
                }
            } catch (Exception ignored) { muted = false; }
        }
        if (muted != ringerMuted) {
            ringerMuted = muted;
            if (snd != null && !muted) snd.setMusicVol(setMusic / 100f);   // restore; musicTick keeps it current
            if (snd != null && muted) snd.setMusicVol(0f);
        }
    }

    // ================= v0.95 HUD ACTIONS =================
    void openClockApp() {
        sfx(Snd.TAP); buzzMenu();
        try {
            if (host.launchIntentChecked(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))) return;
        } catch (Exception ignored) {}
        String[] pkgs = {"com.google.android.deskclock", "com.android.deskclock",
                "com.sec.android.app.clockpackage", "com.oneplus.deskclock", "com.coloros.alarmclock"};
        for (String pk : pkgs) {
            AppEntry a = appByPkg(pk);
            if (a != null) { host.launchApp(a.pkg, a.cls); return; }
        }
        showToast("NO CLOCK APP FOUND");
    }
    void openBatterySettings() {
        sfx(Snd.TAP); buzzMenu();
        try {
            if (host.launchIntentChecked(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY))) return;
        } catch (Exception ignored) {}
        host.launchIntent(new Intent(Settings.ACTION_SETTINGS));
    }
    /** The clock + battery strip for the flat screens (start / map): drawn
     *  top-left, and it sets the shared HUD tap rects. Suppressed under the
     *  start screen's teaser caption (same corner). */
    void drawHudStrip(Canvas cv) {
        String clk = clockText();   // v0.99 audit: cached per minute (was a new SimpleDateFormat + Date every frame)
        hudClockRect.set(0, 0, C * 7.6f, C * 2.9f);
        hudBattRect.set(0, C * 2.9f, C * 7.6f, C * 5.8f);
        rectPx(cv, 0, 0, C * 7.6f, C * 5.8f, 0x66101420);
        textPx(cv, clk, C * 0.8f, C * 2.15f, C * 1.6f, 0xFFFFFFFF, Paint.Align.LEFT);
        textPx(cv, battery < 0 ? "--%" : battery + "%", C * 0.8f, C * 5.0f, C * 1.6f, 0xFFFFD23F, Paint.Align.LEFT);
        rectPx(cv, C * 5.6f, C * 3.55f, C * 1.5f, C * 1.7f, 0xFF39404E);
        if (battery >= 0) rectPx(cv, C * 5.68f, C * 3.63f, C * 1.34f * battery / 100f, C * 1.54f, battery > 20 ? 0xFF46C93C : 0xFFE63946);
    }

    // ================= v0.95 WEATHER (Open-Meteo, typed city, no GPS) =================
    /** WMO weather code -> pixel condition index (WX_NAMES). */
    static int wxCond(int code) {
        switch (code) {
            case 0: return 0;                       // CLEAR
            case 1: case 2: case 3: return 1;       // CLOUDY
            case 45: case 48: return 5;            // FOG
            case 71: case 73: case 75: case 77: case 85: case 86: return 3;   // SNOW
            case 95: case 96: case 99: return 4;   // STORM
            default: return 2;                      // drizzle / rain / showers
        }
    }
    /** The signpost line. Never blocks: stale cache beats an empty board. */
    String wxText() {
        if (wxCity == null || wxCity.isEmpty()) return "SET CITY IN SETTINGS";
        String nm = wxName != null && !wxName.isEmpty() ? wxName : wxCity;
        if (nm.length() > 12) nm = nm.substring(0, 12);
        if (wxTempF == Integer.MIN_VALUE || wxCode < 0) return nm.toUpperCase(Locale.US) + " - NO DATA YET";
        return nm.toUpperCase(Locale.US) + " " + wxTempF + "°F - " + WX_NAMES[wxCond(wxCode)];
    }
    /** Kick a background fetch when the cached reading is >30 min old (or
     *  missing). Attempts are throttled (60s) so a dead network doesn't
     *  spawn a thread per frame; failures keep the last good reading. */
    void wxTick() {
        if (wxCity == null || wxCity.isEmpty() || wxFetching) return;
        long now = System.currentTimeMillis();
        boolean stale = wxTimeMs == 0 || now - wxTimeMs > 30 * 60 * 1000L;
        if (!stale) return;
        if (now - wxAttemptMs < 60000) return;
        wxAttemptMs = now;
        wxFetching = true;
        final String city = wxCity;
        Thread t = new Thread(() -> {
            try {
                float lat = wxLat, lon = wxLon;
                String dispName = wxName;
                if (!city.equalsIgnoreCase(wxGeoCity)) {   // resolve + cache the place first
                    String url = "https://geocoding-api.open-meteo.com/v1/search?name="
                            + java.net.URLEncoder.encode(city, "UTF-8")
                            + "&count=1&language=en&format=json";
                    JSONObject root = new JSONObject(httpGet(url));
                    org.json.JSONArray res = root.optJSONArray("results");
                    if (res == null || res.length() == 0) return;   // unknown city: keep cache, stay quiet
                    JSONObject r0 = res.getJSONObject(0);
                    lat = (float) r0.getDouble("latitude");
                    lon = (float) r0.getDouble("longitude");
                    dispName = r0.optString("name", city);
                    wxLat = lat; wxLon = lon; wxGeoCity = city; wxName = dispName;
                    prefs.edit().putFloat("wx_lat", lat).putFloat("wx_lon", lon)
                            .putString("wx_geo_city", city).putString("wx_name", dispName).apply();
                }
                String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                        + "&current=temperature_2m,weather_code&temperature_unit=fahrenheit";
                JSONObject root = new JSONObject(httpGet(url));
                JSONObject cur = root.getJSONObject("current");
                wxTempF = (int) Math.round(cur.getDouble("temperature_2m"));
                wxCode = cur.getInt("weather_code");
                wxTimeMs = System.currentTimeMillis();
                prefs.edit().putInt("wx_temp", wxTempF).putInt("wx_code", wxCode)
                        .putLong("wx_time", wxTimeMs).apply();
            } catch (Exception ignored) {
                // no network / bad JSON / timeout: the signpost keeps the cache
            } finally { wxFetching = false; }
        }, "snb-weather");
        t.setDaemon(true);
        t.start();
    }
    static String httpGet(String url) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(5000); c.setReadTimeout(5000);
        c.setRequestProperty("User-Agent", "SuperNexusBrothers/0.95");
        java.io.InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[4096]; int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close(); c.disconnect();
        return bos.toString("UTF-8");
    }
    /** Tiny pixel weather glyph at (x, y) px, ~2.6 cells square. */
    void drawWxIcon(Canvas cv, float x, float y, int cond) {
        float u = C * 0.52f;
        switch (cond) {
            case 0:   // CLEAR: sun disc + rays
                circlePx(cv, x + u * 2.2f, y + u * 2.2f, u * 1.5f, 0xFFFFD23F);
                circlePx(cv, x + u * 2.2f, y + u * 2.2f, u * 1.05f, 0xFFFFE97A);
                break;
            case 3:   // SNOW: cloud + flakes
                drawWxCloud(cv, x, y, u, 0xFFE8F2FF);
                textPx(cv, "*", x + u * 1.1f, y + u * 4.6f, u * 1.7f, 0xFFFFFFFF, Paint.Align.CENTER);
                textPx(cv, "*", x + u * 3.1f, y + u * 4.6f, u * 1.7f, 0xFFFFFFFF, Paint.Align.CENTER);
                break;
            case 4:   // STORM: dark cloud + bolt
                drawWxCloud(cv, x, y, u, 0xFF8A93A8);
                rectPx(cv, x + u * 1.9f, y + u * 3.1f, u * 0.9f, u * 1.5f, 0xFFFFD23F);
                rectPx(cv, x + u * 1.4f, y + u * 4.2f, u * 0.9f, u * 1.3f, 0xFFFFD23F);
                break;
            case 5:   // FOG: cloud + haze lines
                drawWxCloud(cv, x, y, u, 0xFFC9D4E0);
                rectPx(cv, x + u * 0.5f, y + u * 3.6f, u * 4f, u * 0.5f, 0xFFC9D4E0);
                rectPx(cv, x + u * 1.1f, y + u * 4.6f, u * 3f, u * 0.5f, 0xFFC9D4E0);
                break;
            case 2:   // RAIN: cloud + drops
                drawWxCloud(cv, x, y, u, 0xFFBFD8FF);
                rectPx(cv, x + u * 1.0f, y + u * 3.3f, u * 0.5f, u * 1.2f, 0xFF6FB7FF);
                rectPx(cv, x + u * 2.4f, y + u * 3.3f, u * 0.5f, u * 1.2f, 0xFF6FB7FF);
                rectPx(cv, x + u * 3.8f, y + u * 3.3f, u * 0.5f, u * 1.2f, 0xFF6FB7FF);
                break;
            default:  // CLOUDY
                drawWxCloud(cv, x, y, u, 0xFFF2F6FF);
                break;
        }
    }
    void drawWxCloud(Canvas cv, float x, float y, float u, int col) {
        rectPx(cv, x + u * 0.5f, y + u * 1.4f, u * 4.2f, u * 1.7f, col);
        rectPx(cv, x + u * 1.5f, y + u * 0.5f, u * 2.4f, u * 1.4f, col);
        rectPx(cv, x + u * 0.5f, y + u * 1.4f, u * 4.2f, u * 0.5f, 0x55FFFFFF);
    }

    // ================= v0.8 TIME OF DAY =================
    void todTick() {
        long now = System.currentTimeMillis();
        if (now - todCheckMs < 30000) return;
        todCheckMs = now;
        if (!setTimeWorld) { todPhase = 2; return; }
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        todPhase = (h >= 21 || h < 5) ? 0 : (h < 8) ? 1 : (h < 17) ? 2 : 3;
    }
    /** Translucent phase tint (alpha) for flat screens (map / start). */
    int todTint() {
        switch (todPhase) { case 0: return 0x46060E33; case 1: return 0x38FF9A5C; case 3: return 0x40B84A8C; default: return 0; }
    }
    /** Sky blend overlay + sun/moon for level scenes (screen space, called
     *  right after the background layer, before silhouettes/world). */
    void drawTodSky(Canvas cv, LevelDef d) {
        if (todPhase == 2) {   // DAY: a high sun, nothing else changes
            float sx = W * 0.80f, sy = viewH * 0.13f, r = C * 1.5f;
            circlePx(cv, sx, sy, r * 1.35f, 0x55FFE97A);
            circlePx(cv, sx, sy, r, 0xFFFFD23F);
            circlePx(cv, sx - r * 0.2f, sy - r * 0.2f, r * 0.55f, 0xFFFFE97A);
            return;
        }
        int top, bot;
        switch (todPhase) {
            case 0: top = 0xFF060A24; bot = 0xFF101A3E; break;    // NIGHT
            case 1: top = 0xFF35507E; bot = 0xFFF8BA8A; break;    // DAWN (v2.2-beta2: softer horizon)
            default: top = 0xFF3B2A6E; bot = 0xFFEE9E6E; break;   // DUSK (v2.2-beta2: less saturated)
        }
        // v2.2-beta2 TINT FIX: the old blend laid two FLAT translucent
        // bands over the whole background — the lower one a saturated
        // orange at alpha 120 — and since the zone art is a full painted
        // scene, that read as a yellow filter over EVERYTHING at dawn/
        // dusk (Jeff's 17:43 phone report). Time-of-day is SKY LIGHT
        // now: a vertical gradient, strongest at the top of the sky,
        // fading to nothing at the ground line, so terrain, hero and
        // enemies keep their true colours. Dawn/dusk also run at ~half
        // the old alpha; night keeps its old strength at the sky.
        int maxA = todPhase == 0 ? 140 : 72;
        float horizon = Math.min(rows, Math.max(4f, groundY));
        int bands = 16;
        for (int i = 0; i < bands; i++) {
            float f0 = i / (float) bands, f1 = (i + 1) / (float) bands;
            float fm = (f0 + f1) * 0.5f;
            int a = (int) (maxA * (1f - fm) * (1f - fm));
            if (a <= 0) continue;
            int col = Color.argb(a,
                    (int) (Color.red(top) + (Color.red(bot) - Color.red(top)) * fm),
                    (int) (Color.green(top) + (Color.green(bot) - Color.green(top)) * fm),
                    (int) (Color.blue(top) + (Color.blue(bot) - Color.blue(top)) * fm));
            rect(cv, 0, horizon * f0, COLS, horizon * (f1 - f0) + 0.06f, col);
        }
        if (todPhase == 0 || todPhase == 3) {   // stars (night + early dusk)
            Random sr = new Random(99);
            int nStars = todPhase == 0 ? 46 : 20;
            for (int i = 0; i < nStars; i++) {
                float sx = sr.nextFloat() * COLS, sy = sr.nextFloat() * rows * 0.55f;
                float tw = 0.30f + 0.26f * (0.5f + 0.5f * (float) Math.sin(time * 2.2f + i * 1.9f));
                rect(cv, sx, sy, tw, tw, 0xFFDCE9FF);
            }
        }
        if (todPhase == 0) {   // moon disc with a bite
            float mx = W * 0.76f, my = viewH * 0.15f, r = C * 1.45f;
            circlePx(cv, mx, my, r * 1.3f, 0x33DCE9FF);
            circlePx(cv, mx, my, r, 0xFFF2F5DC);
            circlePx(cv, mx + r * 0.45f, my - r * 0.3f, r * 0.8f, top);
            circlePx(cv, mx - r * 0.35f, my + r * 0.25f, r * 0.16f, 0xFFD8DCC2);
        } else {               // low sun (dawn east / dusk west)
            float sx = todPhase == 1 ? W * 0.74f : W * 0.22f, sy = viewH * 0.46f, r = C * 1.7f;
            circlePx(cv, sx, sy, r * 1.5f, 0x55FF9A5C);
            circlePx(cv, sx, sy, r, todPhase == 1 ? 0xFFFFC46B : 0xFFFF8E52);
            circlePx(cv, sx - r * 0.2f, sy - r * 0.25f, r * 0.5f, 0xFFFFE0A3);
        }
    }

    /** Par time for star awards: a length-derived cruise — the whole world
     *  width at ~10.5 cells/sec (top run speed is 16, so par asks for a
     *  brisk, mostly-flowing run, not a perfect one). */
    static float parTime(float worldW) { return worldW / 10.5f; }

    int totalStars() {
        int t = 0;
        for (int i = 0; i < 20; i++) t += prefs.getInt("stars_" + i, 0);
        return t;
    }
    int bestStars(int idx) { return prefs.getInt("stars_" + idx, 0); }

    /** A 5-point star polygon centred at (cx, cy) px, radius r px. */
    void drawStarShape(Canvas cv, float cx, float cy, float r, int color) {
        starPath.reset();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            float rr = (i % 2 == 0) ? r : r * 0.45f;
            float px = cx + (float) Math.cos(a) * rr, py = cy + (float) Math.sin(a) * rr;
            if (i == 0) starPath.moveTo(px, py); else starPath.lineTo(px, py);
        }
        starPath.close();
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawPath(starPath, p);
    }

    // ================= APPS =================
    void loadApps() {
        List<AppEntry> fresh = queryApps();
        if (fresh != null) { apps.clear(); apps.addAll(fresh); }
        buildAppSections();
        appsLoaded = true;
        lastAppsRefreshMs = System.currentTimeMillis();
        refreshUsageStats();   // v0.98: usage order for the level distribution
    }

    /** v0.95: the installed-apps query, separated from the cache so a live
     *  refresh can swap the list atomically. Returns null on any failure —
     *  callers keep the old cache (a home screen never goes app-less). */
    List<AppEntry> queryApps() {
        try {
            List<AppEntry> out = new ArrayList<>();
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
                int apiCat = ApplicationInfo.CATEGORY_UNDEFINED;
                try {
                    if (Build.VERSION.SDK_INT >= 26)
                        apiCat = pm.getApplicationInfo(e.pkg, 0).category;
                } catch (Exception ignored) {}
                e.cat = appCategoryFor(e.pkg, apiCat);
                try {
                    Drawable d = ri.loadIcon(pm);
                    Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    Canvas cv = new Canvas(b);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(cv);
                    e.icon = b;
                } catch (Exception ex) { e.icon = null; }
                out.add(e);
            }
            return out;
        } catch (Exception ignored) { return null; }
    }

    /** v0.95 LIVE REFRESH: called on every host resume (throttled) and by
     *  MainActivity's PACKAGE_ADDED / PACKAGE_REMOVED receiver (forced).
     *  Swaps the app cache, prunes the hidden list, repairs dock slots whose
     *  app vanished (system default or "+"), rebuilds menu sections. Any
     *  failure keeps the old cache — the launcher never blinks.
     *  v2.2 (CODE_REVIEW SHOULD-3): the query itself now runs on the
     *  snb-apps thread and the swap is posted back, mirroring the
     *  deferred-init pattern — on a 200-app phone the old main-thread
     *  query hitched exactly when the user came home. Throttle and
     *  in-flight semantics are unchanged (a call while a query is out is
     *  dropped; its swap lands fresher data anyway). If the thread cannot
     *  start, the old synchronous path runs as the fallback. */
    volatile boolean appsRefreshInFlight = false;
    void refreshApps(boolean force) {
        if (!deferredInitDone) return;   // v0.99: the deferred swap-in owns the first app list
        long now = System.currentTimeMillis();
        if (!force && now - lastAppsRefreshMs < 1500) return;
        if (appsRefreshInFlight) return;
        lastAppsRefreshMs = now;
        appsRefreshInFlight = true;
        try {
            new Thread(() -> {
                final List<AppEntry> fresh = queryApps();
                post(() -> { appsRefreshInFlight = false; applyAppsRefresh(fresh); });
            }, "snb-apps").start();
        } catch (Throwable t) {
            appsRefreshInFlight = false;
            applyAppsRefresh(queryApps());
        }
    }
    /** The swap half of refreshApps — always on the UI thread. */
    void applyAppsRefresh(List<AppEntry> fresh) {
        if (fresh == null) return;
        apps.clear(); apps.addAll(fresh);
        boolean pruned = hiddenPkgs.retainAll(new HashSet<>(pkgSet()));
        if (pruned) saveHidden();
        boolean dockChanged = false;
        for (int i = 0; i < 4; i++) {
            if (dockPkg[i] != null && appByPkg(dockPkg[i]) == null) { dockPkg[i] = null; dockCls[i] = null; dockChanged = true; }
        }
        if (dockChanged) { resolveDefaultDock(true); saveDock(); }
        buildAppSections();
        refreshUsageStats();   // v0.98: the distribution recomputes with the cache
    }
    Set<String> pkgSet() {
        Set<String> s = new HashSet<>();
        for (AppEntry a : apps) s.add(a.pkg);
        return s;
    }

    // ---------- v0.95 HIDDEN APPS ----------
    boolean isHidden(String pkg) { return pkg != null && hiddenPkgs.contains(pkg); }
    void saveHidden() {
        StringBuilder sb = new StringBuilder();
        for (String s : hiddenPkgs) { if (sb.length() > 0) sb.append(','); sb.append(s); }
        prefs.edit().putString("hidden_pkgs", sb.toString()).apply();
    }
    void hideApp(String pkg) {
        if (pkg == null) return;
        if (pkg.equals(host.getPackageName())) { showToast("YOU CAN'T HIDE THE GAME ITSELF!"); return; }
        hiddenPkgs.add(pkg); saveHidden(); buildAppSections();
        showToast("APP HIDDEN - UNDO IN SETTINGS");
    }
    void unhideApp(String pkg) {
        if (hiddenPkgs.remove(pkg)) { saveHidden(); buildAppSections(); showToast("APP BACK IN THE LIST"); }
    }
    /** Apps a level may turn into clouds: everything except hidden ones. */
    List<AppEntry> cloudApps() {
        List<AppEntry> out = new ArrayList<>();
        for (AppEntry a : apps) if (!isHidden(a.pkg)) out.add(a);
        return out;
    }

    // ---------- v0.98 USAGE ORDER + LEVEL DISTRIBUTION ----------
    // pkg -> [totalForegroundMs, lastTimeUsedMs] over the last ~30 days.
    // Empty when the usage-access grant is missing or stats come back
    // blank — in both cases ordering honestly falls back to A-Z.
    final java.util.Map<String, long[]> usageMap = new java.util.HashMap<>();
    boolean usageChecked = false;

    /** Has the user granted usage access? (AppOps check — the standard,
     *  no-throw probe for OPSTR_GET_USAGE_STATS.) */
    boolean usageAccessGranted() {
        try {
            AppOpsManager ao = (AppOpsManager) host.getSystemService(Context.APP_OPS_SERVICE);
            if (ao == null) return false;
            int mode = ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), host.getPackageName());
            return mode == AppOpsManager.MODE_ALLOWED;
        } catch (Exception ignored) { return false; }
    }

    /** Pull the last ~30 days of usage aggregates into usageMap. Cheap
     *  enough on resume; any failure leaves the previous map (or empty). */
    void refreshUsageStats() {
        if (!deferredInitDone) return;   // v0.99: usage stats land with the deferred init, not before frame one
        usageChecked = true;
        if (!usageAccessGranted()) { usageMap.clear(); return; }
        try {
            UsageStatsManager usm = (UsageStatsManager) host.getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return;
            long end = System.currentTimeMillis();
            long begin = end - 30L * 24 * 60 * 60 * 1000;
            java.util.Map<String, UsageStats> agg = usm.queryAndAggregateUsageStats(begin, end);
            if (agg == null || agg.isEmpty()) return;
            usageMap.clear();
            for (java.util.Map.Entry<String, UsageStats> e : agg.entrySet()) {
                UsageStats u = e.getValue();
                if (u == null) continue;
                usageMap.put(e.getKey(), new long[]{ u.getTotalTimeInForeground(), u.getLastTimeUsed() });
            }
        } catch (Exception ignored) { /* stats are a nicety — A-Z still works */ }
    }

    /** The cloud pool in play order: by real usage when we have it
     *  (most-foreground first; ties by most-recent, then label), else the
     *  A-Z order queryApps already returns. Hidden apps never appear. */
    List<AppEntry> orderedCloudApps() {
        List<AppEntry> out = cloudApps();
        if (usageMap.isEmpty()) return out;
        Collections.sort(out, new Comparator<AppEntry>() {
            public int compare(AppEntry a, AppEntry b) {
                long[] ua = usageMap.get(a.pkg), ub = usageMap.get(b.pkg);
                long ta = ua == null ? 0 : ua[0], tb = ub == null ? 0 : ub[0];
                if (ta != tb) return ta > tb ? -1 : 1;
                long la = ua == null ? 0 : ua[1], lb = ub == null ? 0 : ub[1];
                if (la != lb) return la > lb ? -1 : 1;
                int lc = String.valueOf(a.label).compareToIgnoreCase(String.valueOf(b.label));
                if (lc != 0) return lc;
                return a.pkg.compareTo(b.pkg);   // v2.2-beta3: final tiebreak — the order is a total order, identical every session
            }
        });
        return out;
    }

    /** v0.98 DISTRIBUTION: Level 1 carries the 10 most-used apps; every
     *  other app spreads as evenly as possible over Levels 2-20 (the
     *  earliest of those levels absorb the remainder, one extra each).
     *  With 10 or fewer apps total, everything lives in Level 1. This is
     *  the single source the seeded generator AND the map's radial wheel
     *  both read, so the wheel always shows what the level holds. */
    List<AppEntry> appsForLevel(int idx) {
        List<AppEntry> pool = orderedCloudApps();
        List<AppEntry> out = new ArrayList<>();
        int n = pool.size();
        if (n == 0) return out;
        if (n <= 10) { if (idx == 0) out.addAll(pool); return out; }
        if (idx == 0) { out.addAll(pool.subList(0, 10)); return out; }
        int m = n - 10, base = m / 19, rem = m % 19;
        int cnt = base + (idx <= rem ? 1 : 0);
        int start = 10 + (idx - 1) * base + Math.min(idx - 1, rem);
        for (int i = 0; i < cnt && start + i < n; i++) out.add(pool.get(start + i));
        return out;
    }

    /** v0.95: what the SELECT menu shows — the type sections normally, or a
     *  single flat RESULTS section while a search query is active. */
    void rebuildMenuSections() {
        menuSections.clear();
        if (searchQuery == null || searchQuery.trim().isEmpty()) { menuSections.addAll(appSections); return; }
        String q = searchQuery.trim().toLowerCase(Locale.US);
        AppSection sec = new AppSection();
        sec.name = "RESULTS";
        for (AppEntry a : apps) if (!isHidden(a.pkg) && a.label != null
                && a.label.toLowerCase(Locale.US).contains(q)) sec.items.add(a);
        menuSections.add(sec);
    }
    /** Bridge callback from MainActivity's EditText (UI thread). */
    public void onSearchText(String s) {
        searchQuery = s == null ? "" : s;
        rebuildMenuSections();
        appScroll = 0; appScrollVel = 0;
    }
    /** v1.8 (§3.10): bridge callback for the BUILDER library search
     *  (MainActivity input mode 3 — live text over the tray header). */
    public void onLibSearchText(String s) {
        libQuery = s == null ? "" : s.trim();
        trayScroll = 0;
    }
    /** Where MainActivity parks its EditText while library-search typing:
     *  the tray's tab row (the search header draws under it). */
    RectF libSearchRect() { layoutEditor(); libSearchRectScratch.set(0, edContentY, W, edContentY + tabH()); return libSearchRectScratch; }
    /** Bridge callback from MainActivity's city prompt (IME Done). */
    public void onCityText(String s) {
        String city = s == null ? "" : s.trim();
        if (city.isEmpty()) { showToast("TYPE A CITY FOR WEATHER"); return; }
        wxCity = city;
        prefs.edit().putString("weather_city", city).apply();
        wxTimeMs = 0; wxAttemptMs = 0;   // stale cache: refetch on the next map frame
        showToast("WEATHER CITY: " + city.toUpperCase(Locale.US));
        sfx(Snd.TAP); buzzMenu();
    }

    /** v0.6 app typing: ApplicationInfo.category first (API 26+), then a
     *  package-substring heuristic for the apps everyone actually has, then
     *  OTHER. Returns an APP_SECTIONS index. */
    int appCategoryFor(String pkg, int apiCat) {
        if (apiCat != ApplicationInfo.CATEGORY_UNDEFINED) {
            switch (apiCat) {
                case ApplicationInfo.CATEGORY_GAME: return 0;                    // GAMES
                case ApplicationInfo.CATEGORY_SOCIAL: return 1;                  // SOCIAL
                case ApplicationInfo.CATEGORY_AUDIO:
                case ApplicationInfo.CATEGORY_VIDEO: return 2;                   // MUSIC & VIDEO
                case ApplicationInfo.CATEGORY_IMAGE: return 3;                   // PHOTOS
                case ApplicationInfo.CATEGORY_MAPS:
                case ApplicationInfo.CATEGORY_PRODUCTIVITY: return 5;            // TOOLS
                default: return 6;                                               // NEWS / ACCESSIBILITY / undefined-ish -> OTHER
            }
        }
        String s = pkg.toLowerCase(Locale.US);
        if (containsAny(s, "whatsapp", "facebook", "instagram", "messenger", "telegram", "signal.",
                "discord", "snapchat", "twitter", "threads", "tiktok", "reddit", "pinterest", "linkedin", "mastodon", "orca")) return 1;
        if (containsAny(s, "youtube", "spotify", "netflix", "hulu", "disneyplus", "hbomax", "hbo.max", "primevideo",
                "twitch", "pandora", "tidal", "deezer", "soundcloud", "applemusic", "music", "vlc", "mxplayer",
                "plex", "tubi", "peacock", "paramount", "video")) return 2;
        if (containsAny(s, "photos", "gallery", "camera", "picsart", "lightroom", "snapseed", "vsco", "photo")) return 3;
        if (containsAny(s, "amazon", "ebay", "walmart", "target", "etsy", "shop", "aliexpress", "temu",
                "shein", "bestbuy", "offerup", "mercari", "poshmark", "store")) return 4;
        if (containsAny(s, "game", "clash", "candy", "puzzle", "quest", "craft")) return 0;
        if (containsAny(s, "chrome", "firefox", "browser", "gmail", "outlook", "mail", "maps", "weather",
                "calculator", "clock", "calendar", "notes", "drive", "docs", "files", "filemanager", "settings")) return 5;
        return 6;
    }
    boolean containsAny(String s, String... needles) {
        for (String n : needles) if (s.contains(n)) return true;
        return false;
    }
    /** Group the (already alphabetical) app list into APP_SECTIONS order.
     *  v0.95: hidden apps are excluded here, which removes them from the
     *  menu and from search in one move. */
    void buildAppSections() {
        appSections.clear();
        for (int c = 0; c < APP_SECTIONS.length; c++) {
            AppSection sec = new AppSection();
            sec.name = APP_SECTIONS[c];
            for (AppEntry a : apps) if (a.cat == c && !isHidden(a.pkg)) sec.items.add(a);
            if (!sec.items.isEmpty()) appSections.add(sec);
        }
        rebuildMenuSections();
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
        else if (screen == S_EDIT) buildCustomRuntime(edObjs, editLevel, edWorldW);
        // v0.99: a restored editor session enters here, once real
        // dimensions exist (the constructor ran before first layout).
        if (restoreEditorPending) { restoreEditorPending = false; enterEditor(curLevel); }
    }

    // ---------- v0.8 WIDGET BILLBOARD hooks (MainActivity hosts the view) ----------
    /** Billboard rect on the map (px): under the header, ~55% wide, ~14% tall. */
    RectF widgetRect() { widgetRectScratch.set(W * 0.225f, H * 0.135f, W * 0.775f, H * 0.29f); return widgetRectScratch; }   // v0.99 audit: scratch (host reads it immediately)
    /** v0.95: where MainActivity parks its EditText while app-search typing
     *  is live — exactly the bar drawApps paints. */
    RectF searchBarRect() { layoutAppsMenu(); searchRectScratch.set(btnSearchBar); return searchRectScratch; }   // v0.99 audit: scratch copy
    /** v0.95: where MainActivity parks its EditText for the weather-city prompt. */
    RectF cityPromptRect() { cityRectScratch.set(W * 0.08f, H * 0.30f, W * 0.92f, H * 0.30f + C * 4.4f); return cityRectScratch; }   // v0.99 audit: scratch
    /** Called by the host after a widget is attached/removed. The map's node
     *  bands shift down to make room when a widget is present. */
    public void setWidgetActive(boolean on) {
        if (widgetActive == on) return;
        widgetActive = on;
        layoutMap();
    }
    void syncWidget() {
        boolean want = widgetActive && screen == S_MAP && !appsOpen && !settingsOpen
                && !notifOpen && !togglesOpen && !hiddenOpen && sheetApp == null && !onboardActive;
        if (want != widgetShownSent) { widgetShownSent = want; host.setWidgetShown(want); }
    }

    void layoutMap() {
        // v0.8: with a widget billboard hosted, the level bands start lower
        float top = widgetActive ? H * 0.315f : H * 0.16f;
        float bandH = widgetActive ? H * 0.115f : H * 0.135f;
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
    // ---------- v1.9 level meta (Builder 2.0 P2, §3.9 + Appendix A) ----------
    /** The v4 "meta" block: a custom level's own name / zone theme /
     *  music / par / designed hero. EVERY field defaults to "inherit the
     *  slot" (name "", zone -1, music -1, par 0 = the slot's parTime,
     *  hero -1, req false), so a v1-v3 file — which has no meta at all —
     *  loads with exactly today's behaviour. music: -1 AUTO (the theme's
     *  track), 0..4 a zone track, 5 OFF. */
    static class Meta {
        String name = "";
        int zone = -1, music = -1, par = 0, hero = -1;
        boolean req = false;
        Meta copy() {
            Meta m = new Meta();
            m.name = name; m.zone = zone; m.music = music; m.par = par; m.hero = hero; m.req = req;
            return m;
        }
    }
    Meta edMeta = new Meta();          // the level in the editor (SAVE/draft carry it)
    Meta edDraftMeta = null;           // a resumed draft's meta (checkDraftResume)
    Meta runMeta = null;               // the meta of the run being built (play/test/watch/editor mirror)
    float runParOverride = 0f;         // derived per build in buildRuntime
    int runZone = -1;                  // derived per build in buildRuntime
    LevelDef runDef = null;            // synthetic themed LevelDef when runZone >= 0
    static boolean metaIsDefault(Meta m) {
        return m == null || (m.name.isEmpty() && m.zone < 0 && m.music < 0 && m.par == 0 && m.hero < 0 && !m.req);
    }
    static boolean metaEquals(Meta a, Meta b) {
        if (a == null) a = new Meta();
        if (b == null) b = new Meta();
        return a.name.equals(b.name) && a.zone == b.zone && a.music == b.music && a.par == b.par && a.hero == b.hero && a.req == b.req;
    }
    /** Parse a meta block (absent block / absent keys = the defaults). */
    static Meta loadMetaJson(JSONObject root) {
        Meta m = new Meta();
        try {
            JSONObject j = root.optJSONObject("meta");
            if (j == null) return m;
            m.name = j.optString("name", "");
            if (m.name.length() > 24) m.name = m.name.substring(0, 24);
            m.zone = Math.max(-1, Math.min(4, j.optInt("zone", -1)));
            m.music = Math.max(-1, Math.min(5, j.optInt("music", -1)));
            int par = j.optInt("par", 0);
            m.par = par == 0 ? 0 : Math.max(15, Math.min(180, par));
            m.hero = Math.max(-1, Math.min(4, j.optInt("hero", -1)));
            m.req = j.optBoolean("req", false);
        } catch (Exception ignored) {}
        return m;
    }
    Meta loadMeta(File f) {
        try {
            if (f == null || !f.exists()) return new Meta();
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return new Meta();
            return loadMetaJson(new JSONObject(new String(buf, 0, n, "UTF-8")));
        } catch (Exception e) { return new Meta(); }
    }
    /** The designed hero of the level in the editor: the meta hero when
     *  the author set one, else the slot's (§3.9 — drives the mascot
     *  portrait, the settings panel and the VERIFY checker). */
    int customDesignChar(int idx) {
        return edMeta != null && edMeta.hero >= 0 ? edMeta.hero : designChar(idx);
    }
    /** The par a run is judged against: the meta par when set, else the
     *  slot's parTime for the course width (the v1.3 pin is preserved
     *  verbatim inside the fallback). */
    float effParTime() {
        return runParOverride > 0 ? runParOverride : parTime(courseW > 0 ? courseW : worldW);
    }

    File customFile(int idx) { return new File(customDir(), "level_" + (idx + 1) + ".json"); }
    void refreshCustomSet() {
        customSet.clear();
        for (int i = 0; i < 20; i++) if (customFile(i).exists()) customSet.add(i);
    }
    boolean saveCustom(int idx, List<LObj> objs) { return saveCustom(idx, objs, COLS); }
    /** v0.5: custom JSON v2 — stores the world width so wide (270-cell) builder
     *  levels round-trip. v1 files (no worldW field) load as legacy COLS-wide. */
    boolean saveCustom(int idx, List<LObj> objs, float worldWCells) { return saveCustom(idx, objs, worldWCells, null); }
    /** v1.3: custom JSON v3 (§3.5) — a top-level "rooms" array of
     *  {id, objects} in ROOM-LOCAL coordinates (x 0..54), written only
     *  when at least one room is non-empty; otherwise the file stays v2.
     *  An old build reading a v3 file rejects the version and falls back
     *  to the seeded level — defensive by design, never a crash. */
    boolean saveCustom(int idx, List<LObj> objs, float worldWCells, List<LObj>[] rooms) {
        // v1.9 (§3.9): the editor's own level saves with edMeta; any other
        // save keeps the meta already in that slot's file.
        String json = buildCustomJson(objs, worldWCells, rooms,
                idx == editLevel ? edMeta : loadMeta(customFile(idx)));
        if (json == null) return false;
        try {
            FileOutputStream fos = new FileOutputStream(customFile(idx));
            fos.write(json.getBytes("UTF-8"));
            fos.close();
            customSet.add(idx);
            return true;
        } catch (Exception e) { return false; }
    }
    /** v1.8: the custom-level JSON as a string — ONE builder shared by the
     *  live file (saveCustom) and the autosave draft (§3.13), so a draft is
     *  byte-for-byte what a SAVE would write.
     *  v1.9 (Builder 2.0 P2, Appendix A): the builder now ALWAYS writes v4
     *  — the v3 body plus the "meta" object, written explicitly even when
     *  every field is default. v1-v3 files still load unchanged (a missing
     *  meta IS the all-default meta). The documented cost: a v1.8 build
     *  opening a v4 file rejects the version and falls back to the seeded
     *  level — the same defensive contract v3 set. */
    String buildCustomJson(List<LObj> objs, float worldWCells, List<LObj>[] rooms) {
        return buildCustomJson(objs, worldWCells, rooms, null);
    }
    String buildCustomJson(List<LObj> objs, float worldWCells, List<LObj>[] rooms, Meta meta) {
        try {
            boolean hasRooms = false;
            if (rooms != null) for (List<LObj> rl : rooms) if (rl != null && !rl.isEmpty()) { hasRooms = true; break; }
            JSONObject root = new JSONObject();
            root.put("v", 4);
            Meta m = meta != null ? meta : new Meta();
            JSONObject mj = new JSONObject();
            mj.put("name", m.name); mj.put("zone", m.zone); mj.put("music", m.music);
            mj.put("par", m.par); mj.put("hero", m.hero); mj.put("req", m.req);
            root.put("meta", mj);
            root.put("worldW", Math.round(worldWCells));
            JSONArray arr = new JSONArray();
            for (LObj o : objs) arr.put(objJson(o));
            root.put("objects", arr);
            if (hasRooms) {
                JSONArray rarr = new JSONArray();
                for (int k = 0; k < rooms.length; k++) {
                    if (rooms[k] == null || rooms[k].isEmpty()) continue;
                    JSONObject rj = new JSONObject();
                    rj.put("id", k);
                    JSONArray ro = new JSONArray();
                    for (LObj o : rooms[k]) ro.put(objJson(o));
                    rj.put("objects", ro);
                    rarr.put(rj);
                }
                root.put("rooms", rarr);
            }
            return root.toString();
        } catch (Exception e) { return null; }
    }
    JSONObject objJson(LObj o) throws Exception {
        JSONObject j = new JSONObject();
        j.put("type", o.type); j.put("variant", o.variant);
        j.put("x", Math.round(o.x * 10) / 10.0); j.put("y", Math.round(o.y * 10) / 10.0);
        j.put("w", o.w); j.put("flip", o.flip); j.put("rng", Math.round(o.rng * 10) / 10.0);
        if (o.pkg != null) { j.put("pkg", o.pkg); j.put("cls", o.cls == null ? "" : o.cls); }
        return j;
    }
    /** v1.3: does this level's custom file carry a non-empty rooms array? */
    boolean customHasRooms(int idx) {
        try {
            File f = customFile(idx);
            if (!f.exists()) return false;
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return false;
            JSONObject root = new JSONObject(new String(buf, 0, n, "UTF-8"));
            return root.has("rooms") && root.getJSONArray("rooms").length() > 0;
        } catch (Exception e) { return false; }
    }
    /** v1.3: parse a custom file's rooms (room-local coords, §3.5).
     *  Returns four lists (empty where the file has no such room). */
    List<LObj>[] loadCustomRooms(int idx) { return loadRoomsFile(customFile(idx)); }
    List<LObj>[] loadRoomsFile(File f) {
        try {
            if (!f.exists()) return emptyRooms();
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return emptyRooms();
            return loadRoomsJson(new JSONObject(new String(buf, 0, n, "UTF-8")));
        } catch (Exception e) { return emptyRooms(); }
    }
    @SuppressWarnings("unchecked") List<LObj>[] emptyRooms() {
        List<LObj>[] out = new List[4];
        for (int i = 0; i < 4; i++) out[i] = new ArrayList<>();
        return out;
    }
    /** v1.9: the rooms parse, shared by the file loader and code import. */
    List<LObj>[] loadRoomsJson(JSONObject root) {
        @SuppressWarnings("unchecked") List<LObj>[] out = new List[4];
        for (int i = 0; i < 4; i++) out[i] = new ArrayList<>();
        try {
            if (!root.has("rooms")) return out;
            JSONArray rarr = root.getJSONArray("rooms");
            for (int k = 0; k < rarr.length(); k++) {
                JSONObject rj = rarr.getJSONObject(k);
                int id = rj.optInt("id", -1);
                if (id < 0 || id > 3) continue;
                JSONArray arr = rj.getJSONArray("objects");
                for (int i = 0; i < arr.length() && i < 300; i++) {
                    JSONObject j = arr.getJSONObject(i);
                    LObj o = new LObj();
                    o.type = j.getInt("type");
                    if (o.type < 0 || o.type > O_CHEST) continue;
                    o.variant = j.optInt("variant", 0);
                    o.x = Math.max(-2, Math.min(56, (float) j.getDouble("x")));
                    o.y = Math.max(2, Math.min(rows + 2, (float) j.getDouble("y")));
                    int wMax = o.type == O_GROUND ? 160 : 14;
                    o.w = Math.max(1, Math.min(wMax, j.optInt("w", 8)));
                    o.flip = j.optBoolean("flip", false);
                    o.rng = (float) j.optDouble("rng", 0);
                    if (j.has("pkg")) { o.pkg = j.getString("pkg"); o.cls = j.optString("cls", ""); }
                    out[id].add(o);
                }
            }
        } catch (Exception e) { /* rooms are optional: an unreadable array means no rooms */ }
        return out;
    }
    /** Load a custom layout; null on any problem (caller falls back to seeded). Defensive by design. */
    List<LObj> loadCustom(int idx) { return parseCustom(idx, true); }

    /** Parse a custom layout file. clamp=true applies the play/editor safety
     *  clamps; clamp=false returns the raw stored values (migration checks). */
    List<LObj> parseCustom(int idx, boolean clamp) { return parseCustomFile(customFile(idx), clamp); }
    List<LObj> parseCustomFile(File f, boolean clamp) {
        try {
            if (!f.exists()) return null;
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return null;
            return parseCustomRoot(new JSONObject(new String(buf, 0, n, "UTF-8")), clamp);
        } catch (Exception e) { return null; }
    }
    /** v1.9: the object-list parse, shared by the file loader and code
     *  import (§3.12) — an imported code is validated by exactly the code
     *  that validates a file. v1.9 accepts v4 (the meta version). */
    List<LObj> parseCustomRoot(JSONObject root, boolean clamp) {
        try {
            int ver = root.optInt("v", 0);
            if (ver != 1 && ver != 2 && ver != 3 && ver != 4) return null;   // v0.5: v1 (legacy) + v2 (wide); v1.3: v3 adds rooms (§3.5); v1.9: v4 adds meta (§3.9)
            float fileW = (float) root.optDouble("worldW", COLS);
            JSONArray arr = root.getJSONArray("objects");
            List<LObj> out = new ArrayList<>();
            boolean hasFlag = false;
            for (int i = 0; i < arr.length() && i < 600; i++) {
                JSONObject j = arr.getJSONObject(i);
                LObj o = new LObj();
                o.type = j.getInt("type");
                if (o.type < 0 || o.type > O_CHEST) continue;   // v1.2: clamp raised (types 24-27 join the format); v1.3: 28 (chest)
                o.variant = j.optInt("variant", 0);
                o.x = (float) j.getDouble("x"); o.y = (float) j.getDouble("y");
                int wMax = o.type == O_GROUND ? 160 : 14;   // ground runs are long
                o.w = Math.max(1, Math.min(wMax, j.optInt("w", 8)));
                o.flip = j.optBoolean("flip", false);
                o.rng = (float) j.optDouble("rng", 0);
                if (j.has("pkg")) { o.pkg = j.getString("pkg"); o.cls = j.optString("cls", ""); }
                if (clamp) {
                    o.x = Math.max(-2, Math.min(fileW + 2, o.x));
                    o.y = Math.max(2, Math.min(rows + 2, o.y));
                }
                if (o.type == O_FLAG) hasFlag = true;
                out.add(o);
            }
            return hasFlag ? out : null;   // a layout without a flag is not playable
        } catch (Exception e) { return null; }
    }

    /** World width stored in a custom file (COLS for legacy v1 files / no file). */
    float customWorldW(int idx) { return fileWorldW(customFile(idx)); }
    float fileWorldW(File f) {
        try {
            if (!f.exists()) return COLS;
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return COLS;
            JSONObject root = new JSONObject(new String(buf, 0, n, "UTF-8"));
            return (float) root.optDouble("worldW", COLS);
        } catch (Exception e) { return COLS; }
    }
    void deleteCustom(int idx) {
        try { customFile(idx).delete(); } catch (Exception ignored) {}
        customSet.remove(idx);
    }

    // ---------- v1.8 autosave drafts (§3.13) ----------
    // A draft is the SAME JSON a SAVE would write, in a SEPARATE file:
    // level_<n>.draft beside level_<n>.json. Drafts never affect play —
    // only SAVE promotes work into the live file. Writes are tmp-file +
    // rename on a background thread, so a crash mid-write can corrupt
    // neither the draft nor (ever) the live file.
    File draftFile(int idx) { return new File(customDir(), "level_" + (idx + 1) + ".draft"); }
    void deleteDraft(int idx) { try { draftFile(idx).delete(); } catch (Exception ignored) {} }
    /** The editor's rooms with the ACTIVE room's live list folded in
     *  (mid-room-edit, edObjs IS the room; edRooms[edRoomId] is stale). */
    @SuppressWarnings("unchecked")
    List<LObj>[] editorRoomsSnapshot() {
        if (edRooms == null) return null;
        if (!edRoomMode) return edRooms;
        List<LObj>[] out = new List[4];
        for (int i = 0; i < 4; i++) out[i] = edRooms[i];
        out[edRoomId] = new ArrayList<>(edObjs);
        return out;
    }
    String editorDraftJson() {
        List<LObj> course = edRoomMode ? edCourseStash : edObjs;
        float w = edRoomMode ? edCourseW : edWorldW;
        if (course == null) return null;
        return buildCustomJson(course, w, editorRoomsSnapshot(), edMeta);   // v1.9: drafts carry meta too (§3.9)
    }
    void writeDraftNow() {
        String json = editorDraftJson();
        if (json == null) return;
        try {
            File tmp = new File(customDir(), "level_" + (editLevel + 1) + ".draft.now.tmp");   // v2.2 (SHOULD-2): the sync writer gets its OWN tmp name
            FileOutputStream fos = new FileOutputStream(tmp);
            fos.write(json.getBytes("UTF-8"));
            fos.close();
            if (!tmp.renameTo(draftFile(editLevel))) { tmp.delete(); }
        } catch (Exception ignored) {}
    }
    void writeDraftAsync() {
        if (edDraftWriting) return;
        final String json = editorDraftJson();
        if (json == null) return;
        final int idx = editLevel;
        edDraftWriting = true;
        new Thread(() -> {
            try {
                File tmp = new File(customDir(), "level_" + (idx + 1) + ".draft.bg.tmp");   // v2.2 (SHOULD-2): …and the async writer gets a different one — two live writers can no longer interleave one tmp file
                FileOutputStream fos = new FileOutputStream(tmp);
                fos.write(json.getBytes("UTF-8"));
                fos.close();
                if (!tmp.renameTo(draftFile(idx))) tmp.delete();
            } catch (Exception ignored) {}
            edDraftWriting = false;
        }).start();
    }
    boolean roomsEqual(List<LObj>[] a, List<LObj>[] b) {
        if (a == null || b == null) return a == b;
        for (int i = 0; i < 4; i++) {
            List<LObj> x = a[i], y = b[i];
            if (x == null || y == null) { if (x != y) return false; continue; }
            if (x.size() != y.size()) return false;
            if (!x.isEmpty() && !objsMatch(x, y)) return false;
        }
        return true;
    }
    /** Entering the editor: if a draft exists and differs from the saved
     *  file, the mascot asks (the "draft" modal). A draft that MATCHES the
     *  saved state is not a draft at all — it is deleted quietly. */
    void checkDraftResume(int idx) {
        File df = draftFile(idx);
        if (!df.exists()) return;
        List<LObj> dObjs = parseCustomFile(df, true);
        if (dObjs == null) { deleteDraft(idx); return; }
        List<LObj>[] dRooms = loadRoomsFile(df);
        float dW = fileWorldW(df);
        Meta dMeta = loadMeta(df);   // v1.9: a meta-only draft still differs (§3.9)
        boolean differs = !objsMatch(edObjs, dObjs) || Math.abs(dW - edWorldW) > 0.6f || !roomsEqual(edRooms, dRooms)
                || !metaEquals(edMeta, dMeta);
        if (!differs) { deleteDraft(idx); return; }
        edDraftObjs = dObjs; edDraftRooms = dRooms; edDraftWorldW = dW; edDraftMeta = dMeta;
        modal = "draft";
    }
    void applyDraftResume() {
        if (edDraftObjs == null) return;
        edObjs.clear();
        for (LObj o : edDraftObjs) edObjs.add(o.copy());
        edRooms = edDraftRooms;
        edWorldW = edDraftWorldW;
        if (edDraftMeta != null) { edMeta = edDraftMeta; edDraftMeta = null; }   // v1.9: the draft's meta resumes too
        edDraftObjs = null; edDraftRooms = null;
        edRoomMode = false; edCourseStash = null;
        clearUndoRedo(); clearEdSel();
        edCamX = 0f;
        edDirty = true;   // still dirty: the draft is not a save
        edDraftDueMs = System.currentTimeMillis() + 1500;
        editorRebuild();
        showToast("DRAFT RESUMED — SAVE WHEN IT'S READY");
    }

    /** v0.4.1: is this layout object-for-object the SEEDED layout for idx?
     *  genSeeded's output depends on the groundY in effect when it runs (the
     *  platform-tier count and every ground-anchored y), so regenerate the
     *  seeded layout with groundY temporarily set to the layout's own
     *  START/FLAG anchor y. That reproduces the layout the builder originally
     *  loaded even for files saved under v0.3's full-screen geometry (taller
     *  rows -> larger groundY). App objects are excluded from the comparison
     *  (v2.2-beta3: they are the live usage distribution, not layout — see
     *  stripAppObjs). Tolerance 0.6 cells (the JSON store rounds to 0.1). */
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
        return objsMatch(seeded, objs);
    }

    /** v2.2-beta3: app clouds are NOT layout. Which apps sit in a
     *  level's sky is the live usage distribution (appsForLevel)
     *  snapshotted at generation/save time — it moves with the
     *  usage-access grant, with installs and uninstalls, with use.
     *  Equivalence (below) is therefore judged on the authored objects
     *  only; see objsMatch. */
    static List<LObj> stripAppObjs(List<LObj> in) {
        List<LObj> out = new ArrayList<>();
        if (in != null) for (LObj o : in) if (o.type != O_APP) out.add(o);
        return out;
    }

    /** The multiset matcher shared by all the equivalence checks: equal
     *  sizes, type/variant/w/flip exact, x/y/rng within 0.6, pkg exact,
     *  cls when both set — over the AUTHORED objects only. O_APP entries
     *  are stripped from both sides first (v2.2-beta3): if their
     *  pkg/position counted as layout identity, a builder-saved seeded
     *  copy could never retire once the usage distribution moved, and
     *  its frozen alphabetical clouds would rule the level forever.
     *  A genuine custom differs in authored objects and never matches. */
    boolean objsMatch(List<LObj> seededIn, List<LObj> objsIn) {
        List<LObj> seeded = stripAppObjs(seededIn), objs = stripAppObjs(objsIn);
        if (seeded == null || objs == null || seeded.size() != objs.size()) return false;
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

    /** v0.5: is this layout the WIDE seeded layout (genWide + ground runs)?
     *  Used for v2 files and by the editor's save guard on wide levels. The
     *  wide generator is groundY-anchored at the CURRENT groundY, and v2 files
     *  are only ever written by the v0.5 editor at that same geometry, so no
     *  anchor regeneration is needed here (unlike the v1 check above). */
    boolean isWideSeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        return objsMatch(wideSeededObjs(idx), objs);
    }

    /** v0.9: the OLD (v0.4-v0.8) wide seeded layout as editable objects —
     *  used only by the one-time designs migration in the constructor. */
    List<LObj> legacyWideSeededObjs(int idx) {
        List<LObj> out = genWideLegacy(idx);
        List<LObj> grounds = new ArrayList<>();
        if (wideSegs != null) for (float[] sg : wideSegs) {
            LObj g = new LObj(O_GROUND, sg[0], groundY);
            g.w = Math.max(1, Math.round(sg[1] - sg[0]));
            grounds.add(g);
        }
        if (wideLava != null) for (float[] lp : wideLava) {
            LObj lv = new LObj(O_LAVA, lp[0], groundY);
            lv.w = Math.max(1, Math.round(lp[1] - lp[0]));
            grounds.add(lv);
        }
        out.addAll(0, grounds);
        return out;
    }
    boolean isLegacyWideSeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        return objsMatch(legacyWideSeededObjs(idx), objs);
    }

    /** v1.3: the v1.2 wide seeded layout (genWide with the Phase B
     *  secrets switched off) as editable objects — used only by the
     *  Phase B migration in loadCustomOrSeeded. */
    List<LObj> v12SeededObjs(int idx) {
        genSecrets = false; genBosses = false; genBossesD = false; genTubes = false;
        List<LObj> out = wideSeededObjs(idx);
        genSecrets = true; genBosses = true; genBossesD = true; genTubes = true;
        return out;
    }
    boolean isV12SeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        return objsMatch(v12SeededObjs(idx), objs);
    }

    /** v1.4: the v1.3 wide seeded layout (Phase B secrets on, the Phase C
     *  sub-boss arenas off) as editable objects — used only by the Phase C
     *  migration in loadCustomOrSeeded. */
    List<LObj> v13SeededObjs(int idx) {
        genBosses = false; genBossesD = false; genTubes = false;
        List<LObj> out = wideSeededObjs(idx);
        genBosses = true; genBossesD = true; genTubes = true;
        return out;
    }
    boolean isV13SeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        return objsMatch(v13SeededObjs(idx), objs);
    }

    /** v1.6: the v1.5 wide seeded layout (Phase C arenas on, Phase D
     *  arenas + warp tubes off) as editable objects — used only by the
     *  Phase D migration in loadCustomOrSeeded. */
    List<LObj> v15SeededObjs(int idx) {
        genBossesD = false; genTubes = false;
        List<LObj> out = wideSeededObjs(idx);
        genBossesD = true; genTubes = true;
        return out;
    }
    boolean isV15SeededEquivalent(int idx, List<LObj> objs) {
        if (objs == null) return false;
        return objsMatch(v15SeededObjs(idx), objs);
    }

    /** Stored JSON version of a custom file (0 = no file / unreadable). */
    int customVersion(int idx) {
        try {
            File f = customFile(idx);
            if (!f.exists()) return 0;
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = fis.read(buf); fis.close();
            if (n <= 0) return 0;
            return new JSONObject(new String(buf, 0, n, "UTF-8")).optInt("v", 0);
        } catch (Exception e) { return 0; }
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
        if (raw == null) return custom;
        // v2 files compare against the WIDE seeded layout; v1 files against
        // the legacy single-screen seeded layout (anchor-regenerated check).
        // v1.3: a file carrying rooms is NEVER a seeded copy.
        // v1.9 (§3.14): a file with non-default META is never a seeded copy
        // either — the author's name/theme/par/hero live only in that file.
        boolean metaDefault = metaIsDefault(loadMeta(customFile(idx)));
        boolean seededCopy = !customHasRooms(idx) && metaDefault && (customVersion(idx) >= 2
                ? isWideSeededEquivalent(idx, raw)
                : isSeededEquivalent(idx, raw));
        if (seededCopy) {
            Log.i("SNB", "migration: level " + (idx + 1)
                    + " custom file matches the seeded layout - deleting stale file, seeded level will be used");
            deleteCustom(idx);
            return null;
        }
        // v1.3 Phase B migration: a v2-era file that is just the v1.2
        // seeded layout (an unedited builder save from before doors and
        // vaults existed) is retired the same way, so the Phase B layout
        // takes over. Genuinely edited files never match and survive.
        if (customVersion(idx) >= 2 && !customHasRooms(idx) && metaDefault && isV12SeededEquivalent(idx, raw)) {
            Log.i("SNB", "migration: level " + (idx + 1)
                    + " custom file matches the v1.2 seeded layout - deleting stale file, Phase B layout will be used");
            deleteCustom(idx);
            return null;
        }
        // v1.4 Phase C migration: a v1.3-era file that is just the v1.3
        // seeded layout (an unedited builder save from before the
        // sub-boss arenas existed) is retired the same way, so
        // BRAMBLEBACK and VOLTCLAW move into L4/L8. Only levels whose
        // layout actually changed can match; files with rooms are never
        // seeded copies.
        if (customVersion(idx) >= 2 && !customHasRooms(idx) && metaDefault && isV13SeededEquivalent(idx, raw)) {
            Log.i("SNB", "migration: level " + (idx + 1)
                    + " custom file matches the v1.3 seeded layout - deleting stale file, Phase C layout will be used");
            deleteCustom(idx);
            return null;
        }
        // v1.6 Phase D migration: a v1.5-era file that is just the v1.5
        // seeded layout (an unedited builder save from before the Phase D
        // arenas and warp tubes existed) is retired the same way, so
        // GALEHAWK and THE FORGEMASTER move into L12/L16 and the tubes
        // appear. Only levels whose layout actually changed can match;
        // files with rooms are never seeded copies.
        if (customVersion(idx) >= 2 && !customHasRooms(idx) && metaDefault && isV15SeededEquivalent(idx, raw)) {
            Log.i("SNB", "migration: level " + (idx + 1)
                    + " custom file matches the v1.5 seeded layout - deleting stale file, Phase D layout will be used");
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
        List<AppEntry> poolA = cloudApps();   // v0.95: hidden apps never become clouds
        if (!poolA.isEmpty()) {
            int start = (idx * 7) % poolA.size();
            List<LObj> surfaces = new ArrayList<>();
            for (int i = 0; i < chain.size(); i += 2) surfaces.add(chain.get(i));
            for (LObj pl : allPlats) if (!chain.contains(pl)) surfaces.add(pl);
            int groundSpots = 4;
            int count = Math.min(poolA.size(), Math.min(26, surfaces.size() + groundSpots));
            for (int i = 0; i < count; i++) {
                AppEntry a = poolA.get((start + i) % poolA.size());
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
     *  wideLava for buildForPlay.
     *  v0.9: RENAMED genWideLegacy — kept ONLY so the one-time v0.9 migration
     *  can recognise (and delete) unedited v0.8 seeded copies in players'
     *  custom files. New designs come from genWide() below. */
    List<LObj> genWideLegacy(int idx) {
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
        List<AppEntry> poolA = cloudApps();   // v0.95: hidden apps never become clouds
        if (!poolA.isEmpty()) {
            int start = (idx * 7) % poolA.size();
            List<LObj> surfaces = new ArrayList<>();
            for (LObj pl : routePlats) {   // store CENTRE x in the surface marker
                LObj m = new LObj(O_PLAT, pl.x + pl.w / 2f, pl.y); surfaces.add(m);
            }
            for (float[] sg : segs) if (sg[1] - sg[0] >= 15) {
                LObj g = new LObj(O_PLAT, (sg[0] + sg[1]) / 2f, groundY); surfaces.add(g);
            }
            surfaces.sort((a, b) -> Float.compare(a.x, b.x));
            int count = Math.min(poolA.size(), Math.min(26, surfaces.size()));
            for (int i = 0; i < count; i++) {
                AppEntry a = poolA.get((start + i) % poolA.size());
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
        // v0.5 power-ups along the route: 4-5 per level, exactly ONE heart;
        // star/berry alternate around it. Placed on a route platform when one
        // is near the target x, else on the ground run under it.
        {
            int nPw = 4 + (idx % 2);
            int[] kinds = {O_STAR, O_BERRY, O_HEART, O_BERRY, O_STAR};
            for (int i = 0; i < nPw; i++) {
                float tx = WW * (0.16f + 0.68f * (nPw == 1 ? 0 : i / (float) (nPw - 1)));
                float px = tx, py = groundY;
                float best = 1e9f;
                for (LObj pl : routePlats) {
                    float cxp = pl.x + pl.w / 2f;
                    if (Math.abs(cxp - tx) < best) { best = Math.abs(cxp - tx); px = cxp; py = pl.y; }
                }
                if (best > 9f) {   // no platform near: use the ground run under tx
                    py = groundY; px = tx;
                    for (float[] sg : segs) if (tx >= sg[0] + 2 && tx <= sg[1] - 2) { px = tx; break; }
                    if (!overSeg(segs, px)) {   // tx fell in a pit: nudge to the next run start
                        for (float[] sg : segs) if (sg[0] > tx) { px = sg[0] + 3; break; }
                    }
                }
                LObj pw = new LObj(kinds[i], px, py);
                pw.w = 3;
                out.add(pw);
            }
        }
        LObj st = new LObj(O_START, 5, groundY); out.add(st);
        LObj fl = new LObj(O_FLAG, WW - 5.5f, groundY); out.add(fl);
        return out;
    }

    // ================= v0.9 AUTHORED LEVEL DESIGNS =================
    // Reach math the designs are built on (hero physics, measured from the
    // code): single jump rises 6.75 cells and carries ~14.8 cells at full
    // run (16 cells/s); a spring bounce rises 16.3 and carries ~23.
    //   PAX double jump: second jump at 85% power with a speed trade
    //     (hvx x 0.55) -> ~11.6 cells HIGH, ~17 cells long. A height tool.
    //   BOLT hover: fall capped at 6 cells/s for 2.2s -> ~26 cells flat,
    //     ~31 off a +2 launch step.
    //   VEX dash: 7 cells at 28 cells/s with gravity suspended -> ~21.8
    //     total crossing with the jump.
    //   NOVA climb: any height on a climb surface; run speed x1.12 (~16.6 jump).
    //   GEARBEARD pound: breaks CRACKED FLOOR panels; guard blocks enemy contact.
    // Gate sizes from those numbers: hover pit 26 (dash 22.8 off the step,
    // double ~17, base ~15.8 all fall short), dash pit 19 (double ~17 and
    // base ~14.8 fall short; Bolt's hover CAN cross it — noted cheese),
    // climb wall 15 (double jump 11.6 falls short), double-jump ledge plat
    // at 9.5 high (single 6.75 falls short, no climb surfaces nearby),
    // pound pit 32 with the crack over its first 16 (base jump off the
    // crack's end faces an 18-cell gap: 14.8 falls short — you MUST pound).
    List<Gate> pendingGates = new ArrayList<>();
    boolean pendingGatesFresh = false;   // set by genWide; consumed by the next buildRuntime
    boolean pendingBoss = false;
    int pbCfg = 0;
    float pbMastX = -999f;   // v1.6: Galehawk's deck mast (§2.3), set alongside dBossArena on L12   // v1.4: which BOSS_CFG row the pending arena builds
    float pbGateX = 0f, pbWallX = 0f, pbHomeX = 0f, pbArenaX0 = 0f, pbArenaX1 = 0f;

    /** v1.4 (§2.0): mark a level as boss-bearing with its config. The
     *  sub-boss cases call this with their arena numbers; King Gear's case
     *  19 still writes the pb* fields directly (his geometry is the full
     *  Gear Pit, not the scaled pattern). */
    void dBossArena(int cfg, float gate, float ax0, float ax1, float home, float wall) {
        pendingBoss = true; pbCfg = cfg;
        pbGateX = gate; pbArenaX0 = ax0; pbArenaX1 = ax1; pbHomeX = home; pbWallX = wall;
    }
    // generation scratch (single-threaded UI generation only)
    List<LObj> dOut; List<float[]> dSegs, dPits; List<LObj> dPlats; Random dR; int dZone;
    float segX0(int i) { return dSegs.get(i)[0]; }
    float segX1(int i) { return dSegs.get(i)[1]; }
    float pitX0(int i) { return dPits.get(i)[0]; }
    float pitX1(int i) { return dPits.get(i)[1]; }
    int dStyle() { return STYLE_POOLS[dZone][dR.nextInt(STYLE_POOLS[dZone].length)]; }
    LObj dAdd(LObj o) { dOut.add(o); return o; }
    void dPlat(float x, float dy, int w, int style) {   // dy = surface height ABOVE groundY
        LObj pl = new LObj(O_PLAT, x, groundY - dy); pl.w = w; pl.variant = style; dAdd(pl); dPlats.add(pl);
    }
    void dPlatAbs(float x, float y, int w, int style) {
        LObj pl = new LObj(O_PLAT, x, y); pl.w = w; pl.variant = style; dAdd(pl); dPlats.add(pl);
    }
    void dTier(int seg, float frac, float dy, int w) {
        float sx = segX0(seg) + frac * Math.max(4, (segX1(seg) - segX0(seg)) - w);
        dPlat(sx, dy, w, dStyle());
    }
    void dCoins(float cx, float dy, int n) {
        for (int i = 0; i < n; i++) dAdd(new LObj(O_COIN, cx + (i - (n - 1) / 2f) * 2f, groundY - dy));
    }
    void dCoinsAbs(float cx, float y, int n) {
        for (int i = 0; i < n; i++) dAdd(new LObj(O_COIN, cx + (i - (n - 1) / 2f) * 2f, y));
    }
    void dEnemy(float x, float surfY, int kind, float rng) {
        LObj t = new LObj(O_ENEMY, x, surfY); t.variant = kind; t.rng = rng; dAdd(t);
    }
    void dEnemySeg(int seg, float frac, int kind) {
        float x = segX0(seg) + frac * Math.max(6, segX1(seg) - segX0(seg) - 8);
        float rng = Math.min((segX1(seg) - segX0(seg) - 8) / 2f, 13);
        dEnemy(x, groundY, kind, rng);
    }
    void dHaz(int type, float x, float surfY, int w) {
        LObj hz = new LObj(type, x, surfY); hz.w = w; dAdd(hz);
    }
    void dSpring(float x, float surfY) { dAdd(new LObj(O_SPRING, x, surfY)); }
    void dBlock(float x, float surfY) { LObj b = new LObj(O_NEXUS, x, surfY - 5f); b.w = 3; dAdd(b); }
    void dSolid(float x, float topY) { LObj s = new LObj(O_SOLID, x, topY); s.w = 3; dAdd(s); }
    void dStack(float x, int n) { for (int i = 0; i < n; i++) dSolid(x, groundY - 3f * (i + 1)); }
    void dMover(float x, float dy, int w, int variant) {
        LObj mv = new LObj(O_MOVING, x, groundY - dy); mv.w = w; mv.variant = variant; dAdd(mv);
    }
    void dConveyor(int seg, float frac, float dy, int w, int variant) {
        LObj cv = new LObj(O_CONVEYOR, segX0(seg) + frac * Math.max(4, segX1(seg) - segX0(seg) - w), groundY - dy);
        cv.w = w; cv.variant = variant; dAdd(cv);
    }
    void dGate(int kind, float x0, float x1) {
        Gate g = new Gate(); g.kind = kind; g.x0 = x0; g.x1 = x1; pendingGates.add(g);
    }
    void dFerry(int pit) {   // moving-platform ferry over a pit
        float ps = pitX0(pit), pw = pitX1(pit) - ps;
        LObj mv = new LObj(O_MOVING, ps + pw / 2f - 3, groundY - 3.2f); mv.w = 6; mv.variant = 0; dAdd(mv);
    }
    void dChain(int pit) {   // floating platform chain over a pit
        float ps = pitX0(pit), pe = pitX1(pit), pw = pe - ps;
        if (pw <= 9) { LObj pl = new LObj(O_PLAT, ps + 1, groundY - 4.2f); pl.w = (int) pw - 2; pl.variant = 6; dAdd(pl); dPlats.add(pl); }
        else {
            LObj a = new LObj(O_PLAT, ps + 0.5f, groundY - 4.2f); a.w = 4; a.variant = 6; dAdd(a); dPlats.add(a);
            LObj b = new LObj(O_PLAT, pe - 4.5f, groundY - 4.2f); b.w = 4; b.variant = 6; dAdd(b); dPlats.add(b);
        }
    }
    void dBridge(int pit) {   // staircase up + bridge over
        float ps = pitX0(pit), pw = pitX1(pit) - ps;
        LObj st = new LObj(O_STAIRS, ps - 6, groundY); st.w = 6; dAdd(st);
        LObj br = new LObj(O_PLAT, ps - 2, groundY - 3.4f); br.w = (int) pw + 4; br.variant = 6; dAdd(br); dPlats.add(br);
    }
    void dSpringAid(int pit) { dSpring(pitX0(pit) - 3.4f, groundY); }
    /** A spring-fed SKY ROUTE: base plat + spring -> two high plats with
     *  coins, using the window's vertical space (tops ~15.5 above ground). */
    void dSkyRoute(int seg, float off) {
        float bx = segX0(seg) + off;
        dPlat(bx, 5.5f, 8, dStyle());
        dSpring(bx + 2.5f, groundY - 5.5f);
        dPlat(bx + 8, 15.5f, 10, dStyle());
        dPlat(bx + 20, 15.5f, 9, dStyle());
        dCoins(bx + 13, 16.9f, 3);
        dCoins(bx + 24.5f, 16.9f, 3);
    }
    boolean aidNear(float x0, float x1) {
        for (LObj o : dOut) {
            if (o.type != O_PLAT && o.type != O_MOVING && o.type != O_SPRING && o.type != O_STAIRS && o.type != O_CRACK && o.type != O_CLIMB) continue;
            if (o.x + Math.max(o.w, 3) > x0 - 2 && o.x < x1 + 2) return true;
        }
        return false;
    }

    /** v0.9: the AUTHORED wide level. Ground comes from DES_RUNS/DES_PITS;
     *  every feature below is placed on purpose (see LV_IDEA + README's
     *  design table). Also fills wideSegs / wideLava / pendingGates. */
    List<LObj> genWide(int idx) {
        LevelDef d = LEVELS[idx];
        dR = new Random(d.seed);
        dZone = idx / 4;
        dOut = new ArrayList<>(); dPlats = new ArrayList<>();
        dSegs = new ArrayList<>(); dPits = new ArrayList<>();
        pendingGates = new ArrayList<>();
        pendingGatesFresh = true;
        pendingBoss = false; pbCfg = 0; pbMastX = -999f;
        float WW = COLS * 5f;
        // ---- ground plan ----
        int[] runs = DES_RUNS[idx], pits = DES_PITS[idx];
        float x = 0;
        for (int i = 0; i < runs.length; i++) {
            float x1 = (i == runs.length - 1) ? WW : Math.min(WW, x + runs[i]);
            dSegs.add(new float[]{x, x1});
            if (i == runs.length - 1 || x1 >= WW) break;
            float pw = pits[Math.min(i, pits.length - 1)];
            dPits.add(new float[]{x1, x1 + pw});
            x = x1 + pw;
            if (x >= WW - 14) { float[] last = dSegs.get(dSegs.size() - 1); last[1] = WW; break; }
        }
        wideSegs = dSegs;
        wideLava = new ArrayList<>();
        for (int i = 0; i < dPits.size(); i++) {
            float pw = dPits.get(i)[1] - dPits.get(i)[0];
            if (dZone >= 1 && pw >= 8 && i % 2 == 0) wideLava.add(dPits.get(i));
        }
        // ---- authored features per level ----
        authorLevel(idx);
        if (genSecrets) authorSecrets(idx);   // v1.3 Phase B (§3.4/§4.1); flag off = the v1.2 layout (migration)
        // ---- auto-aids: any remaining 8-12 wide pit gets a deterministic aid ----
        for (int i = 0; i < dPits.size(); i++) {
            float pw = dPits.get(i)[1] - dPits.get(i)[0];
            if (pw <= 7.5f || pw > 12.5f) continue;
            boolean gated = false;
            for (Gate g : pendingGates) if (g.x1 > dPits.get(i)[0] - 2 && g.x0 < dPits.get(i)[1] + 2) gated = true;
            if (gated || aidNear(dPits.get(i)[0], dPits.get(i)[1])) continue;
            int aid = (idx * 3 + i) % 4;
            if (aid == 0) dChain(i); else if (aid == 1) dFerry(i);
            else if (aid == 2) dSpringAid(i); else dBridge(i);
        }
        // ---- coin lines on authored route plats (deterministic 55%) ----
        for (LObj pl : dPlats) {
            if (pl.y < groundY - 1f && dR.nextFloat() < 0.55f)
                for (int ci = 0; ci < 3; ci++) dAdd(new LObj(O_COIN, pl.x + pl.w / 2f - 2 + ci * 2, pl.y - 1.4f));
        }
        // ---- coin arcs over pits ----
        for (float[] pt : dPits)
            for (int ci = 0; ci < 3; ci++) dAdd(new LObj(O_COIN, (pt[0] + pt[1]) / 2f - 2 + ci * 2, groundY - 3.6f));
        // ---- power-ups: 4-5 per level, exactly ONE heart (v0.5 rule) ----
        {
            int nPw = 4 + (idx % 2);
            int[] kinds = {O_STAR, O_BERRY, O_HEART, O_BERRY, O_STAR};
            for (int i = 0; i < nPw; i++) {
                float tx = WW * (0.16f + 0.68f * (nPw == 1 ? 0 : i / (float) (nPw - 1)));
                float px = tx, py = groundY; float best = 1e9f;
                for (LObj pl : dPlats) {
                    float cxp = pl.x + pl.w / 2f;
                    if (Math.abs(cxp - tx) < best) { best = Math.abs(cxp - tx); px = cxp; py = pl.y; }
                }
                if (best > 9f) {
                    py = groundY; px = tx;
                    if (!overSeg(dSegs, px)) for (float[] sg : dSegs) if (sg[0] > tx) { px = sg[0] + 3; break; }
                }
                LObj pw = new LObj(kinds[i], px, py); pw.w = 3; dAdd(pw);
            }
        }
        // ---- Nexus blocks: two per segment at bump height ----
        for (int s = 0; s < dSegs.size(); s++) {
            dBlock(segX0(s) + 5 + dR.nextFloat() * Math.max(2, segX1(s) - segX0(s) - 12), groundY);
            if (segX1(s) - segX0(s) > 34) dBlock(segX0(s) + (segX1(s) - segX0(s)) * 0.62f, groundY);
        }
        // ---- decor on the runs ----
        for (float[] sg : dSegs) {
            int n = 1 + dR.nextInt(2);
            for (int i = 0; i < n; i++) {
                LObj pr = new LObj(O_DECOR, sg[0] + 2 + dR.nextFloat() * Math.max(2, sg[1] - sg[0] - 5), groundY);
                pr.variant = dR.nextInt(4); pr.w = 2; dAdd(pr);
            }
        }
        // ---- app icons: THE SKY. v0.98: this level's slice of the usage
        // distribution (appsForLevel — Level 1 = top 10, the rest spread
        // evenly over Levels 2-20), kept in usage order left-to-right and
        // spread along the length; the runtime renders them as layered
        // parallax clouds (see buildRuntime / drawIconLayer).
        List<AppEntry> mine = appsForLevel(idx);
        if (!mine.isEmpty()) {
            int count = mine.size();
            for (int i = 0; i < count; i++) {
                AppEntry a = mine.get(i);
                LObj s = new LObj(O_APP, 16 + (WW - 32) * (count == 1 ? 0.5f : i / (float) (count - 1)), groundY);
                s.pkg = a.pkg; s.cls = a.cls;
                dAdd(s);
            }
        }
        dAdd(new LObj(O_START, 5, groundY));
        dAdd(new LObj(O_FLAG, WW - 5.5f, groundY));
        return dOut;
    }

    /** v1.3 PHASE B authoring (§3.4/§4.1): the course-side secrets —
     *  the five seeded doors (x=12, on every level's opening flat) and
     *  the ten cloud vaults. Runs inside genWide right after
     *  authorLevel, so vault plats join the coin-line pass. The
     *  genSecrets flag exists ONLY so the v1.3 migration can reproduce
     *  the v1.2 seeded layout byte-for-byte and retire stale customs. */
    void authorSecrets(int idx) {
        switch (idx) {   // seeded doors, room 0 (§3.4 placement table)
            case 1: case 6: case 9: case 13: case 17: {
                LObj dr = new LObj(O_DOOR, 12, groundY); dr.variant = 0; dAdd(dr);
                break;
            }
        }
        switch (idx) {   // cloud vaults: sx = entry spring x (harness-verified on one ground run)
            case 1: dVault(70, 0); break;                    // L2  — Zone 1 vault A
            case 2: dVault(30, 1); break;                    // L3  — Zone 1 vault B (+ the Lantern chest)
            case 4: dVault(64, 0); break;                    // L5  — Zone 2 vault A
            case 6: dVault(120, 1); break;                   // L7  — Zone 2 vault B
            case 8: dVault(150, 0); break;                   // L9  — Zone 3 vault A (past the climb gate)
            case 10: dVault(60, 1); break;                   // L11 — Zone 3 vault B
            case 12: dVault(58, 0); break;                   // L13 — Zone 4 vault A
            case 14: dVault(130, 1); break;                  // L15 — Zone 4 vault B (past the dash gate)
            case 16: dVault(140, 0); break;                  // L17 — Zone 5 vault A (past the double-jump gate)
            case 18: dVault(56, 1); break;                   // L19 — Zone 5 vault B
        }
        if (idx == 2) {   // §1.1: the Glow Lantern lives in the L3 cloud vault's chest
            LObj ch = new LObj(O_CHEST, 44.5f, groundY - 21f); ch.variant = 0; ch.rng = G_LANTERN; dAdd(ch);
        }
        if (idx == 19) {   // Zone 5's nook shard: on King Gear's sky bridge (§4.1)
            LObj sh = new LObj(O_SHARD, 239, groundY - 13f); sh.rng = 3; dAdd(sh);
        }
        if (genBosses && (idx == 3 || idx == 7)) {   // v1.4 (§4.1): the sub-boss
            // arena nooks — zone bit 3, riding each arena's right perch
            // (a0+70..a0+77 at -6.8, authored in cases 3/7). Gated on
            // genBosses so the v1.3 layout reproduction stays exact.
            float a0 = segX0(3);
            LObj sh = new LObj(O_SHARD, a0 + 73, groundY - 6.8f); sh.rng = 3; dAdd(sh);
        }
        if (genBossesD && (idx == 11 || idx == 15)) {   // v1.6 (§4.1): zones 3-4
            // nooks — bit 3 on each Phase D arena's right perch (L12:
            // a0+30..a0+37, L16: a0+28..a0+35, both at -6.8).
            float a0 = segX0(3);
            LObj sh = new LObj(O_SHARD, a0 + (idx == 11 ? 33 : 31), groundY - 6.8f); sh.rng = 3; dAdd(sh);
        }
        if (genTubes) authorTubes(idx);   // v1.6 (§5): the seeded warp tubes
    }
    /** v1.6 (§5): the seeded warp tubes. In-level pairs (variant = pair
     *  id) in L5/L11/L19; the three world links (variant = 8 + link):
     *  W0 L3<->L11, W1 L6<->L15, W2 L9<->L18. Every end stands on >=3
     *  cells of footing, no end sits past a finale segment or inside an
     *  arena, and the gate-side rule (a tube never crosses a hero gate
     *  within its own level) is harness-asserted in verify_gen. W2's far
     *  end is the one exception the design's own table makes: it stands
     *  inside L18's door room (authorRoom case 17). */
    void authorTubes(int idx) {
        switch (idx) {
            case 2: {   // W0 end A (L3): under the shell arena's back tier,
                // veiled by a cracked floor panel — pound it off (§5.3)
                dPlatAbs(64, groundY - 5.1f, 12, dStyle());
                LObj cr = new LObj(O_CRACK, 63, groundY); cr.w = 8; dAdd(cr);
                LObj tb = new LObj(O_TUBE, 68, groundY); tb.variant = 8; tb.rng = 1; dAdd(tb);
                break;
            }
            case 4:   // L5 pair: skips the ferry pit (both ends on seg ground, same side of every gate — L5 has none)
                dTube(150, groundY, 0); dTube(178, groundY, 0); break;
            case 5:   // W1 end A (L6): the far landing past the hover gate
                dTube(196, groundY, 9); break;
            case 8:   // W2 end A (L9): atop the climb shaft's roof plat
                dTube(104, groundY - 15f, 10); break;
            case 10:   // L11 pair (skips the spring-aid pit) + W0 end B in the cloud vault
                dTube(36, groundY, 0); dTube(58, groundY, 0); dTube(82, groundY - 21f, 8); break;
            case 14:   // W1 end B (L15): the far landing past the dash gate
                dTube(130, groundY, 9); break;
            case 18:   // L19 pair: skips the mid-tier gauntlet
                dTube(30, groundY, 0); dTube(196, groundY, 0); break;
        }
    }
    void dTube(float x, float y, int variant) { LObj t = new LObj(O_TUBE, x, y); t.variant = variant; dAdd(t); }
    /** One cloud vault (§4.1): a spring-fed climb — spring -> dy 11.5 ->
     *  dy 16.5 -> the vault plat at dy 21 with the shard. Every step is
     *  plain-jumpable (the any-hero TIGHT line); the designed hero and
     *  gear only make it easier, never possible. Three coins arc up the
     *  spring line as the entry cue (§4.3). */
    void dVault(float sx, int bit) {
        dSpring(sx, groundY);
        dAdd(new LObj(O_COIN, sx + 1.5f, groundY - 6f));
        dAdd(new LObj(O_COIN, sx + 1.5f, groundY - 11f));
        dAdd(new LObj(O_COIN, sx + 1.5f, groundY - 15.5f));
        dPlat(sx - 1, 11.5f, 8, dStyle());
        dPlat(sx + 6, 16.5f, 8, dStyle());
        dPlat(sx + 13, 21f, 12, dStyle());
        LObj sh = new LObj(O_SHARD, sx + 18, groundY - 21f); sh.rng = bit; dAdd(sh);
    }

    // ---- v1.3 room authoring (§3.4): room-local coords, x 0..54 ----
    List<LObj> rOut;
    LObj rAdd(LObj o) { rOut.add(o); return o; }
    void rPlat(float x, float dy, int w, int style) { LObj p = new LObj(O_PLAT, x, groundY - dy); p.w = w; p.variant = style; rAdd(p); }
    void rGround(float x, int w) { LObj g = new LObj(O_GROUND, x, groundY); g.w = w; rAdd(g); }
    void rSolid(float x, float topY) { LObj s = new LObj(O_SOLID, x, topY); s.w = 3; rAdd(s); }
    void rCoins(float cx, float dy, int n) { for (int i = 0; i < n; i++) rAdd(new LObj(O_COIN, cx + (i - (n - 1) / 2f) * 2f, groundY - dy)); }
    void rEnemy(float x, int kind, float rng) { LObj e = new LObj(O_ENEMY, x, groundY); e.variant = kind; e.rng = rng; rAdd(e); }
    void rEnemyOn(float x, float surfY, int kind, float rng) { LObj e = new LObj(O_ENEMY, x, surfY); e.variant = kind; e.rng = rng; rAdd(e); }
    void rHaz(int type, float x, int w) { LObj h = new LObj(type, x, groundY); h.w = w; rAdd(h); }
    void rChest(float x, float surfY, int reward, int param) { LObj c = new LObj(O_CHEST, x, surfY); c.variant = reward; c.rng = param; rAdd(c); }
    /** The shared room shell: floor, ceiling, side walls, return door. */
    void rShell(int roomId) {
        rGround(0, 54);
        LObj ceil = new LObj(O_PLAT, 0, groundY - 24); ceil.w = 54; ceil.variant = 2; rAdd(ceil);
        for (int i = 0; i < 8; i++) { rSolid(0, groundY - 3f * (i + 1)); rSolid(51, groundY - 3f * (i + 1)); }
        LObj dr = new LObj(O_DOOR, 3, groundY); dr.variant = roomId; rAdd(dr);
    }
    /** The five seeded rooms (§3.4). Returns null for levels/rooms with
     *  no seeded room. Rewards: Spring Soles (L2), Heart Tank (L7),
     *  Second-Star Anchor (L18, arena-spawned), shards + stashes. */
    List<LObj> authorRoom(int idx, int roomId) {
        if (roomId != 0) return null;
        rOut = new ArrayList<>();
        switch (idx) {
            case 1: {   // L2 — CLIMB VAULT: a plat staircase over a spike bed
                rShell(0);
                rHaz(O_SPIKES, 20, 16);
                rPlat(16, 5f, 7, 1); rPlat(24, 10f, 7, 1); rPlat(31, 15f, 7, 1); rPlat(38, 19.5f, 10, 1);
                LObj sh = new LObj(O_SHARD, 27, groundY - 10f); sh.rng = 2; rAdd(sh);
                rChest(41, groundY - 19.5f, 0, G_SOLES);
                LObj sp = new LObj(O_SPRING, 44, groundY); rAdd(sp);
                rEnemy(47, EK_WALKER, 2f);
                rCoins(20, 6.5f, 3); rCoins(35, 16.5f, 3); rCoins(43, 21f, 3);
                break;
            }
            case 6: {   // L7 — DARK GAUNTLET: vents light the way (darkness volume, §3.4)
                rShell(0);
                rHaz(O_VENT, 16, 2); rHaz(O_VENT, 30, 2); rHaz(O_VENT, 42, 2);
                rHaz(O_SPIKES, 22, 6); rHaz(O_SPIKES, 36, 5);
                LObj sw = new LObj(O_SAW, 24, groundY - 4.5f); sw.variant = 0; rAdd(sw);
                rPlat(20, 5.5f, 6, 2); rPlat(34, 5.5f, 6, 2);
                LObj sh = new LObj(O_SHARD, 37, groundY - 5.5f); sh.rng = 2; rAdd(sh);
                rEnemy(26, EK_WALKER, 3f);
                rChest(47, groundY, 0, G_TANK);
                rCoins(23, 7f, 3); rCoins(45, 2.5f, 3);
                break;
            }
            case 9: {   // L10 — SHELL PUZZLE: two turtles, a zigzag climb, shells for the Spiky
                rShell(0);
                rEnemy(20, EK_WALKER, 5f); rEnemy(34, EK_WALKER, 5f);
                rPlat(24, 5f, 8, 6); rPlat(36, 10f, 8, 6); rPlat(24, 15f, 8, 6);
                rEnemyOn(39, groundY - 10f, EK_SPIKY, 1.5f);
                LObj sp = new LObj(O_SPRING, 46, groundY); rAdd(sp);
                rChest(27, groundY - 15f, 1, 2);
                rChest(47, groundY, 3, 30);
                rCoins(28, 6.5f, 3); rCoins(28, 16.5f, 3);
                break;
            }
            case 13: {   // L14 — ENEMY ARENA: bare room; waves + chests are runtime (updateRooms)
                rShell(0);
                rPlat(20, 6f, 8, 2); rPlat(34, 6f, 8, 2);
                rCoins(27, 8f, 3);
                break;
            }
            case 17: {   // L18 — ENEMY ARENA (3 waves): the Anchor's room
                rShell(0);
                rPlat(18, 6f, 7, 2); rPlat(30, 9f, 7, 2); rPlat(40, 6f, 7, 2);
                rCoins(33, 11f, 3);
                if (genTubes) {   // v1.6 (§5.3): W2's far end stands in this
                    // room's prize corner — the design table's own exception
                    // to its no-rooms guardrail (see authorTubes)
                    LObj tb = new LObj(O_TUBE, 46, groundY); tb.variant = 10; rAdd(tb);
                }
                break;
            }
            default: return null;
        }
        List<LObj> r = rOut; rOut = null;
        return r;
    }

    void dClimb(float x, int h) {
        LObj c = new LObj(O_CLIMB, x, groundY - h); c.w = 3; c.variant = h; dAdd(c);
    }

    /** The authored feature script for each level. Segment/pit indices refer
     *  to DES_RUNS/DES_PITS order. Every route is verified off-device by
     *  hidden_files/verify_ai.py against the movement budgets. */
    void authorLevel(int idx) {
        switch (idx) {
            case 0:   // L1 First Steps Field — tutorial
                dTier(0, 0.45f, 5.1f, 10);
                dTier(1, 0.3f, 5.1f, 9);
                dTier(2, 0.5f, 5.1f, 10);
                dEnemySeg(0, 0.62f, EK_WALKER);
                dEnemySeg(2, 0.4f, EK_WALKER);
                dEnemySeg(3, 0.5f, EK_WALKER);
                break;
            case 1:   // L2 Breezy Brick Hills
                dBridge(1);
                dSpringAid(2);
                dSkyRoute(2, 6);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(3, 0.35f, 5.1f, 10);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.5f, EK_HOPPER);
                dEnemySeg(3, 0.6f, EK_WALKER);
                dEnemySeg(4, 0.4f, EK_WALKER);
                break;
            case 2:   // L3 Turtle Trot Trail — shell arena on the long first run
                dEnemySeg(0, 0.3f, EK_WALKER);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(0, 0.8f, EK_WALKER);
                dTier(0, 0.42f, 5.1f, 10);
                dTier(1, 0.4f, 5.1f, 9);
                dTier(2, 0.45f, 5.1f, 10);
                dEnemySeg(1, 0.5f, EK_WALKER);
                dEnemySeg(2, 0.45f, EK_SPEEDER);
                dEnemySeg(3, 0.5f, EK_WALKER);
                break;
            case 3:   // L4 Plains Gatehouse — v1.4: BRAMBLEBACK's arena takes the final stretch (§2.1)
                dSkyRoute(0, 5);
                dChain(2);
                dTier(1, 0.4f, 5.1f, 9);
                dTier(3, 0.4f, 5.1f, 10);
                dHaz(O_SAW, segX0(2) + 18, groundY, 2);
                dEnemySeg(0, 0.7f, EK_WALKER);
                dEnemySeg(1, 0.5f, EK_WALKER);
                dEnemySeg(2, 0.3f, EK_HOPPER);
                dEnemySeg(3, 0.55f, EK_CHARGER);
                if (genBosses) {
                    // the scaled Gear Pit (§2.0): gate a0+46, a 24-cell
                    // lane, perch pair at crown + 1.5 (tops at -6.8),
                    // sealed flag wall, corridor spring behind it.
                    float a0 = segX0(3);
                    dBossArena(BOSS_BRAMBLE, a0 + 46, a0 + 52, a0 + 76, a0 + 70, a0 + 90);
                    // the arena crosses the final pit (218..225): a floor
                    // plate at ground level makes the floor continuous —
                    // and suppresses the auto-aid pass there (aidNear).
                    dPlatAbs(a0 + 51, groundY, 10, dStyle());
                    dSolid(a0 + 48, groundY - 3); dSolid(a0 + 50, groundY - 3); dSolid(a0 + 50, groundY - 6);
                    dPlatAbs(a0 + 53, groundY - 6.8f, 7, dStyle());
                    dSolid(a0 + 86, groundY - 3); dSolid(a0 + 83, groundY - 3); dSolid(a0 + 83, groundY - 6);
                    dPlatAbs(a0 + 70, groundY - 6.8f, 7, dStyle());
                    dStack(pbWallX, 3);
                    dCoinsAbs(a0 + 56.5f, groundY - 8.8f, 3);
                    dCoinsAbs(a0 + 73.5f, groundY - 8.8f, 3);
                } else {
                    dEnemySeg(4, 0.45f, EK_WALKER);   // the v1.3 layout (migration reproduction)
                }
                break;
            case 4:   // L5 Glowcap Grotto
                dHaz(O_VENT, segX0(1) + 14, groundY, 2);
                dHaz(O_VENT, segX0(1) + 30, groundY, 2);
                dFerry(2);
                dTier(0, 0.4f, 5.1f, 10);
                dTier(2, 0.35f, 5.1f, 9);
                dMover(segX0(2) + 30, 10.2f, 7, 1);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.75f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_HOPPER);
                dEnemySeg(3, 0.5f, EK_BOT);
                dEnemySeg(4, 0.4f, EK_WALKER);
                break;
            case 5:   // L6 Copper Wire Deep — BOLT hover gate (pit 2, 26 wide)
                dFerry(1);   // the practice crossing: a ferry, so the idea lands before the gate
                dHaz(O_VENT, segX0(1) + 12, groundY, 2);
                dHaz(O_VENT, segX0(1) + 26, groundY, 2);
                dPlat(segX1(2) - 5, 2f, 5, dStyle());          // +2 launch step at the gate's edge
                dGate(GK_HOVER, pitX0(2) - 4, pitX1(2) + 2);
                dCoins((pitX0(2) + pitX1(2)) / 2f, 6.5f, 5);   // the hover line of coins
                dTier(0, 0.4f, 5.1f, 10);
                dTier(3, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.3f, EK_WALKER);
                dEnemySeg(3, 0.5f, EK_BOT);
                dEnemySeg(3, 0.8f, EK_WALKER);
                dEnemySeg(4, 0.4f, EK_WALKER);
                break;
            case 6:   // L7 Battery Basement
                dChain(2);
                dConveyor(2, 0.15f, 5.1f, 12, 0);
                dSpring(segX1(0) - 8, groundY);
                dPlat(segX1(0) - 16, 10.2f, 8, dStyle());
                dTier(1, 0.4f, 5.1f, 9);
                dTier(3, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.5f, EK_WALKER);
                dEnemySeg(1, 0.5f, EK_CHARGER);
                dEnemySeg(2, 0.6f, EK_WALKER);
                dEnemySeg(3, 0.45f, EK_SPEEDER);
                dEnemySeg(4, 0.45f, EK_WALKER);
                break;
            case 7:   // L8 Crystal Capacitor — v1.4: VOLTCLAW's darkness arena (§2.2)
                dSkyRoute(2, 5);
                dHaz(O_SAW, segX0(1) + 16, groundY, 2);
                dHaz(O_SAW, segX0(3) + 20, groundY, 2);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(1, 0.55f, 10.2f, 8);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.35f, EK_HOPPER);
                dEnemySeg(2, 0.5f, EK_WALKER);
                dEnemySeg(3, 0.55f, EK_SPIKY);
                if (genBosses) {
                    // the scaled Gear Pit (§2.0), crystal-flavoured: the
                    // pillars are draw-time dressing in drawBoss; the dark
                    // itself lives in drawBossDarkness.
                    float a0 = segX0(3);
                    dBossArena(BOSS_VOLT, a0 + 46, a0 + 52, a0 + 76, a0 + 70, a0 + 90);
                    // floor plate over the final pit (211..221), as L4.
                    dPlatAbs(a0 + 49, groundY, 12, dStyle());
                    dSolid(a0 + 48, groundY - 3); dSolid(a0 + 50, groundY - 3); dSolid(a0 + 50, groundY - 6);
                    dPlatAbs(a0 + 53, groundY - 6.8f, 7, dStyle());
                    dSolid(a0 + 86, groundY - 3); dSolid(a0 + 83, groundY - 3); dSolid(a0 + 83, groundY - 6);
                    dPlatAbs(a0 + 70, groundY - 6.8f, 7, dStyle());
                    dStack(pbWallX, 3);
                    dCoinsAbs(a0 + 56.5f, groundY - 8.8f, 3);
                    dCoinsAbs(a0 + 73.5f, groundY - 8.8f, 3);
                } else {
                    dTier(4, 0.4f, 5.1f, 10);        // the v1.3 layout (migration reproduction)
                    dEnemySeg(4, 0.5f, EK_BOT);
                }
                break;
            case 8:   // L9 Cloudstep Climb — NOVA climb gate (wall on seg 1, roof over pit 1)
                dClimb(segX0(0) + 30, 8);                       // practice wall (coins on top)
                dCoins(segX0(0) + 31.5f, 9.6f, 3);
                dClimb(segX0(1) + 42, 15);                      // THE WALL: 15 high, jump is 6.75, double is 11.6
                dPlatAbs(segX0(1) + 42, groundY - 15f, 32, dStyle());   // its roof, over the 18-pit to seg 2
                dGate(GK_CLIMB, segX0(1) + 40, pitX1(1) + 2);
                dTier(0, 0.55f, 5.1f, 9);
                dTier(2, 0.4f, 5.1f, 10);
                dTier(3, 0.4f, 5.1f, 9);
                dEnemySeg(0, 0.7f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_HOPPER);
                dEnemySeg(3, 0.5f, EK_WALKER);
                dEnemySeg(4, 0.4f, EK_WALKER);
                break;
            case 9:   // L10 Balloon Byte Bridge
                dFerry(1);
                dFerry(3);
                dSkyRoute(2, 5);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(4, 0.4f, 5.1f, 10);
                dEnemy((pitX0(2) + pitX1(2)) / 2f - 2.2f, groundY - 6.5f, EK_WINGED, 6);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.5f, EK_HOPPER);
                dEnemySeg(3, 0.5f, EK_WALKER);
                dEnemySeg(4, 0.5f, EK_SPEEDER);
                break;
            case 10:   // L11 Storm Coil Spires
                dSpringAid(0);
                dTier(1, 0.25f, 5.1f, 8);
                dTier(1, 0.6f, 10.2f, 8);
                dTier(3, 0.3f, 5.1f, 9);
                dTier(3, 0.65f, 10.2f, 8);
                dEnemy((pitX0(1) + pitX1(1)) / 2f - 2.2f, groundY - 6.5f, EK_WINGED, 7);
                dEnemy((pitX0(3) + pitX1(3)) / 2f - 2.2f, groundY - 6.5f, EK_WINGED, 6);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.45f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_CHARGER);
                dEnemySeg(3, 0.5f, EK_HOPPER);
                dEnemySeg(4, 0.45f, EK_WALKER);
                break;
            case 11:   // L12 Aurora Airship Deck — GEARBEARD pound gate (pit 1, 32 wide)
                {
                    LObj crack = new LObj(O_CRACK, pitX0(1), groundY); crack.w = 16; dAdd(crack);
                    dPlatAbs(pitX0(1), groundY + 3.5f, 15, dStyle());        // the lower route, UNDER the crack only
                    dSpring(pitX0(1) + 12.5f, groundY + 3.5f);               // bounce out the far side
                    dCoinsAbs(pitX0(1) + 7, groundY + 2f, 3);
                    dGate(GK_POUND, pitX0(1) - 2, pitX1(1) + 2);
                }
                dTier(0, 0.4f, 5.1f, 10);
                dTier(2, 0.4f, 5.1f, 9);
                dHaz(O_VENT, segX0(2) + 22, groundY, 2);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(2, 0.6f, EK_WALKER);
                if (genBossesD) {
                    // v1.6 (§2.3): GALEHAWK's airship-deck arena takes seg 3
                    // (the Poundworks Gate hero gate stays in seg 2; seg 4's
                    // walker stays). The mast stands mid-lane: his dives
                    // are baited across it, and the crash is the punish
                    // window. travel = gate..wall = 44 (lane 24, §2.0).
                    float a0 = segX0(3);
                    dBossArena(BOSS_GALE, a0 + 4, a0 + 10, a0 + 34, a0 + 28, a0 + 48);
                    pbMastX = a0 + 23;
                    dSolid(a0 + 23, groundY - 3); dSolid(a0 + 23, groundY - 6);   // THE MAST (3 wide, 6 high)
                    dSolid(a0 + 8, groundY - 3); dSolid(a0 + 10, groundY - 3); dSolid(a0 + 10, groundY - 6);
                    dSolid(a0 + 46, groundY - 3); dSolid(a0 + 43, groundY - 3); dSolid(a0 + 43, groundY - 6);
                    dPlatAbs(a0 + 13, groundY - 6.8f, 7, dStyle());
                    dPlatAbs(a0 + 30, groundY - 6.8f, 7, dStyle());
                    dStack(pbWallX, 3);
                    dSpring(a0 + 61, groundY);   // the corridor's return spring, past the final pit
                    dCoinsAbs(a0 + 16.5f, groundY - 8.8f, 3); dCoinsAbs(a0 + 33.5f, groundY - 8.8f, 3);
                } else {
                    dEnemySeg(3, 0.5f, EK_BOT);   // the v1.5 layout (migration reproduction only)
                }
                dEnemySeg(4, 0.35f, EK_WALKER);
                break;
            case 12:   // L13 Brass Boiler Run
                dHaz(O_VENT, segX0(1) + 10, groundY, 2);
                dHaz(O_VENT, segX0(1) + 22, groundY, 2);
                dHaz(O_VENT, segX0(1) + 34, groundY, 2);
                dHaz(O_SAW, segX0(2) + 18, groundY, 2);
                dConveyor(3, 0.2f, 5.1f, 12, 0);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(4, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.8f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_BOT);
                dEnemySeg(3, 0.55f, EK_CHARGER);
                dEnemySeg(4, 0.5f, EK_WALKER);
                break;
            case 13:   // L14 Piston Pit
                dMover(segX0(1) + 12, 8f, 7, 1);
                dMover(segX0(3) + 20, 8f, 7, 1);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(2, 0.3f, 5.1f, 10);
                dTier(2, 0.62f, 10.2f, 8);
                dSpring(segX1(2) - 10, groundY);
                dPlat(segX1(2) - 20, 15.5f, 9, dStyle());
                dCoins(segX1(2) - 15.5f, 16.9f, 3);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(1, 0.5f, EK_HOPPER);
                dEnemySeg(2, 0.45f, EK_WALKER);
                dEnemySeg(3, 0.5f, EK_BOT);
                dEnemySeg(4, 0.5f, EK_SPEEDER);
                break;
            case 14:   // L15 Clockwork Catacombs — VEX dash gate (pit 1, 19 wide)
                dGate(GK_DASH, pitX0(1) - 2, pitX1(1) + 2);
                dEnemy((pitX0(1) + pitX1(1)) / 2f - 2.2f, groundY - 6.5f, EK_WINGED, 5);
                dCoins((pitX0(1) + pitX1(1)) / 2f, 3f, 4);
                dTier(0, 0.4f, 5.1f, 10);
                dTier(3, 0.4f, 5.1f, 9);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_CHARGER);
                dEnemySeg(3, 0.55f, EK_SPIKY);
                dEnemySeg(4, 0.45f, EK_BOT);
                break;
            case 15:   // L16 The Great Flywheel
                dConveyor(1, 0.2f, 5.1f, 12, 0);
                if (!genBossesD) dSkyRoute(3, 5);   // v1.6: the sky route yields to the arena (migration keeps it)
                dHaz(O_SAW, segX0(2) + 16, groundY, 2);
                dTier(0, 0.4f, 5.1f, 9);
                dTier(4, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.55f, EK_BOT);
                dEnemySeg(1, 0.5f, EK_WALKER);
                dEnemySeg(2, 0.55f, EK_BOT);
                if (genBossesD) {
                    // v1.6 (§2.4): THE FORGEMASTER's foundry arena takes
                    // seg 3. The flare's safe grates are computed from the
                    // gate..wall span at runtime (forgeGrate) — the perch
                    // plats and the two grates are the only floor that
                    // never burns. Arena span gate..wall = 39 (seg 3 is
                    // shorter here; the lane is the same 24, §2.0).
                    float a0 = segX0(3);
                    dBossArena(BOSS_FORGE, a0 + 4, a0 + 10, a0 + 34, a0 + 28, a0 + 43);
                    dSolid(a0 + 6, groundY - 3); dSolid(a0 + 8, groundY - 3); dSolid(a0 + 8, groundY - 6);
                    dSolid(a0 + 37, groundY - 3); dSolid(a0 + 40, groundY - 3); dSolid(a0 + 37, groundY - 6);
                    dPlatAbs(a0 + 11, groundY - 6.8f, 7, dStyle());
                    dPlatAbs(a0 + 28, groundY - 6.8f, 7, dStyle());
                    dStack(pbWallX, 3);
                    dSpring(a0 + 59, groundY);   // the corridor's return spring, past the final pit
                    dCoinsAbs(a0 + 14.5f, groundY - 8.8f, 3); dCoinsAbs(a0 + 31.5f, groundY - 8.8f, 3);
                } else {
                    dEnemySeg(3, 0.4f, EK_CHARGER);   // the v1.5 layout (migration reproduction only)
                }
                dEnemySeg(4, 0.5f, EK_WALKER);
                break;
            case 16:   // L17 Starlight Ramparts — PAX double-jump gate (pit 1, 23 wide, plat at 9 high)
                dPlat(pitX0(1) + 3, 9f, 14, dStyle());
                dGate(GK_DOUBLE, pitX0(1) - 2, pitX1(1) + 2);
                dTier(0, 0.4f, 5.1f, 10);
                dTier(2, 0.45f, 5.1f, 9);
                dTier(3, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.55f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_HOPPER);
                dEnemySeg(3, 0.55f, EK_WALKER);
                dEnemySeg(4, 0.45f, EK_BOT);
                break;
            case 17:   // L18 Comet Courtyard — gauntlet, every aid type on purpose
                dFerry(0);
                dChain(1);
                dBridge(2);
                dSpringAid(3);
                dHaz(O_SAW, segX0(2) + 14, groundY, 2);
                dHaz(O_VENT, segX0(3) + 20, groundY, 2);
                dTier(1, 0.4f, 5.1f, 9);
                dTier(4, 0.4f, 5.1f, 10);
                dEnemySeg(0, 0.6f, EK_CHARGER);
                dEnemySeg(1, 0.5f, EK_WALKER);
                dEnemySeg(2, 0.55f, EK_SPIKY);
                dEnemySeg(3, 0.5f, EK_BOT);
                dEnemySeg(4, 0.5f, EK_SPEEDER);
                break;
            case 18:   // L19 Nexus Throne Steps — the hardest road
                dTier(0, 0.4f, 5.1f, 7);
                dTier(1, 0.35f, 5.1f, 7);
                dTier(2, 0.45f, 10.2f, 7);
                dTier(3, 0.4f, 5.1f, 7);
                dTier(4, 0.4f, 5.1f, 8);
                dHaz(O_SAW, segX0(2) + 12, groundY, 2);
                dHaz(O_SAW, segX0(4) + 24, groundY, 1);
                dEnemySeg(0, 0.55f, EK_CHARGER);
                dEnemySeg(1, 0.5f, EK_WALKER);
                dEnemySeg(2, 0.5f, EK_SPIKY);
                dEnemySeg(3, 0.55f, EK_CHARGER);
                dEnemySeg(4, 0.5f, EK_BOT);
                break;
            case 19:   // L20 Final Star Gate — gauntlet, then KING GEAR
                dChain(0);
                dFerry(1);
                dBridge(2);
                dSkyRoute(1, 5);
                dTier(0, 0.45f, 5.1f, 9);
                dTier(2, 0.4f, 5.1f, 9);
                dEnemySeg(0, 0.6f, EK_CHARGER);
                dEnemySeg(1, 0.5f, EK_SPIKY);
                dEnemySeg(2, 0.55f, EK_BOT);
                {
                    // v1.1 THE GEAR PIT (BOSS_DESIGN §1): a symmetric arena —
                    // perches at both walls, a sky bridge, a centre spring in
                    // the charge lane, a cracked deck hiding the reserve
                    // shell, and a gear-sealed flag behind the wall.
                    float a0 = segX0(3);
                    pendingBoss = true;
                    pbGateX = a0 + 54; pbArenaX0 = a0 + 60; pbArenaX1 = a0 + 94;
                    pbHomeX = a0 + 88; pbWallX = a0 + 104;
                    // left perch (gate end): steps 3 -> 6 -> plat at -8.5 (his crown is -7: safe)
                    dSolid(a0 + 56, groundY - 3);
                    dSolid(a0 + 58, groundY - 3);
                    dSolid(a0 + 58, groundY - 6);
                    dPlatAbs(a0 + 61, groundY - 8.5f, 8, dStyle());
                    // right perch (flag end): the mirror image
                    dSolid(a0 + 100, groundY - 3);
                    dSolid(a0 + 97, groundY - 3);
                    dSolid(a0 + 97, groundY - 6);
                    dPlatAbs(a0 + 86, groundY - 8.5f, 8, dStyle());
                    // the sky bridge: a horizontal mover at -13 over the centre
                    // (engine path is base +-6; P3 runs it 1.5x via bossBridge)
                    dMover(a0 + 77, 13f, 6, 0);
                    // centre spring: the vertical escape, right in the charge lane
                    dSpring(a0 + 79, groundY);
                    // cracked mid-deck (Gearbeard's pound opens the nook under it)
                    LObj crack = new LObj(O_CRACK, a0 + 74, groundY - 6); crack.w = 8; dAdd(crack);
                    // anti-soft-lock return spring in the flag corridor (§1.2)
                    dSpring(pbWallX + 2.5f, groundY);
                    dStack(pbWallX, 3);                           // the flag wall — crumbles when he falls
                    // coin dressing: an arc per perch, a line along the bridge path; none on the fight floor
                    dCoinsAbs(a0 + 64.5f, groundY - 10.5f, 3);
                    dCoinsAbs(a0 + 89.5f, groundY - 10.5f, 3);
                    dCoinsAbs(a0 + 77f, groundY - 15f, 3);
                    dCoins(a0 + 30, 5.1f, 4);
                }
                break;
        }
    }

    boolean overSeg(List<float[]> segs, float x) {
        for (float[] sg : segs) if (x >= sg[0] && x <= sg[1]) return true;
        return false;
    }

    /** v0.5: the wide seeded layout AS EDITABLE OBJECTS — genWide's list plus
     *  one O_GROUND per ground run and one ground-level O_LAVA per lava pit.
     *  This is what the builder opens for a level with no genuine custom, and
     *  what RESET restores on wide levels. (Side effect: refreshes wideSegs /
     *  wideLava via genWide, exactly like buildForPlay.) */
    List<LObj> wideSeededObjs(int idx) {
        List<LObj> out = genWide(idx);
        List<LObj> grounds = new ArrayList<>();
        if (wideSegs != null) for (float[] sg : wideSegs) {
            LObj g = new LObj(O_GROUND, sg[0], groundY);
            g.w = Math.max(1, Math.round(sg[1] - sg[0]));
            grounds.add(g);
        }
        if (wideLava != null) for (float[] lp : wideLava) {
            LObj lv = new LObj(O_LAVA, lp[0], groundY);
            lv.w = Math.max(1, Math.round(lp[1] - lp[0]));
            grounds.add(lv);
        }
        out.addAll(0, grounds);
        return out;
    }

    /** v0.9 route sanity (logcat only) for the authored designs: start/finish
     *  runs solid; every pit is either a plain jump (<=7.5), covered by a
     *  recorded ability gate, or carries a crossing aid (platform / mover /
     *  spring / stairs / crack / climb roof / high plat). The full budget
     *  proof lives in hidden_files/verify_ai.py. */
    void verifyRoute(List<float[]> segs, List<LObj> objs) {
        try {
            float WW = COLS * 5f;
            if (segs.isEmpty() || segs.get(0)[0] > 0.1f || segs.get(0)[1] < 14) Log.w("SNB", "v0.9 route: start run not solid");
            float[] last = segs.get(segs.size() - 1);
            if (Math.abs(last[1] - WW) > 0.1f || last[1] - last[0] < 16) Log.w("SNB", "v0.9 route: finish run bad");
            for (int i = 1; i < segs.size(); i++) {
                float ps = segs.get(i - 1)[1], pe = segs.get(i)[0];
                float pw = pe - ps;
                if (pw <= 7.5f) continue;   // plain jump (or no pit at all)
                boolean ok = false;
                for (Gate g : pendingGates) if (g.x1 > ps - 2 && g.x0 < pe + 2) ok = true;   // ability gate covers it
                if (!ok) for (LObj o : objs) {
                    if ((o.type == O_PLAT || o.type == O_MOVING) && o.x + o.w > ps - 1 && o.x < pe + 1 && o.y > groundY - 17f && o.y < groundY + 4f) ok = true;
                    if (o.type == O_SPRING && o.x > ps - 8 && o.x < pe + 2) ok = true;
                    if (o.type == O_STAIRS && o.x + o.w > ps - 1 && o.x < ps + 1) ok = true;
                    if (o.type == O_CRACK && o.x + o.w > ps - 1 && o.x < pe) ok = true;
                    if (o.type == O_CLIMB && o.x + 3 > ps - 20 && o.x < pe) ok = true;
                }
                if (!ok) Log.w("SNB", "v0.9 route: pit at " + ps + " w=" + pw + " has NO aid and NO gate");
            }
        } catch (Exception ignored) {}
    }

    /** Single-screen build (custom / editor): world is COLS wide, ground is one run. */
    void buildRuntime(List<LObj> objs, int idx) {
        buildRuntime(objs, idx, null, COLS, null);
    }

    /** v0.5: build a CUSTOM level (play / TEST / WATCH / editor mirror). Ground
     *  segments come from the level's O_GROUND objects (sorted by x); pit lava
     *  from ground-level O_LAVA spans. A custom with NO O_GROUND objects is a
     *  legacy single-screen file: full-width ground at COLS, exactly as v0.4. */
    void buildCustomRuntime(List<LObj> objs, int idx, float ww) {
        curCustom = true;   // v1.3: customs earn no shards/gear (§1.6) — chests/shards degrade
        List<float[]> segs = new ArrayList<>();
        List<float[]> lava = new ArrayList<>();
        for (LObj o : objs) {
            if (o.type == O_GROUND) segs.add(new float[]{o.x, o.x + o.w});
            else if (o.type == O_LAVA && o.y >= groundY - 0.6f) lava.add(new float[]{o.x, o.x + o.w});
        }
        if (segs.isEmpty()) { buildRuntime(objs, idx); return; }
        segs.sort((a, b) -> Float.compare(a[0], b[0]));
        buildRuntime(objs, idx, segs, ww, lava);
    }

    /** Build all runtime lists from an object list. Used by play, test and the editor mirror. */
    void buildRuntime(List<LObj> objs, int idx, List<float[]> segs, float ww, List<float[]> lava) {
        curLevel = idx;
        // v1.9 (§3.9): a custom's meta theme/par apply to THIS run. The
        // synthetic def keeps the slot's name/seed/npc/speed (the level's
        // identity and difficulty) and borrows the theme zone's palette +
        // zone name from the same slot position in that zone.
        if (curCustom && runMeta != null) { runParOverride = runMeta.par; runZone = runMeta.zone; }
        else { runParOverride = 0; runZone = -1; }
        runDef = null;
        if (runZone >= 0) {
            LevelDef src = LEVELS[runZone * 4 + (idx % 4)], base = LEVELS[idx];
            runDef = new LevelDef(base.name, src.zone, base.seed, base.npc, base.speed,
                    src.skyA, src.skyB, src.hill, src.grass, src.dirtA, src.dirtB);
        }
        LevelDef d = LEVELS[idx];
        Random r = new Random(d.seed);
        plats.clear(); blocks.clear(); solids.clear(); springs.clear(); hazards.clear();
        coinPs.clear(); spots.clear(); enemies.clear(); props.clear(); structs.clear();
        for (Particle pt : parts) recycleParticle(pt);   // v0.99 audit: pooled particles survive a level rebuild
        for (Particle pt : amb) recycleParticle(pt);
        parts.clear(); clouds.clear(); deco.clear(); stars.clear(); amb.clear(); powers.clear();
        climbRects.clear(); gates.clear(); gearRects.clear();   // v1.2: gearRects with the other collision rects
        doors.clear(); shardRs.clear(); chests.clear(); tubes.clear();   // v1.3 Phase B runtime (v1.6: tubes ride the same reset)
        inRoom = false; roomId = -1; roomDark = false; arenaWave = 0; arenaT = 0f;
        roomLock.clear(); pendingDoor = null; doorFade = 0f;
        roomStashTaken = false; roomSparkTaken = false;
        // v1.1: the finale's runtime state resets with every build — the
        // checkpoint is an in-attempt mercy (§5), never a saved game.
        bossShots.clear(); bossWaves.clear();
        bossCheckpoint = false; bossBannerT = 0f; bossHitStopT = 0f; bossShakeT = 0f; bossDarkFlashT = 0f;
        // v0.9: gates + the boss arrive via genWide's pending state, consumed
        // exactly once — a custom build that follows never inherits them.
        if (pendingGatesFresh) {
            gates.addAll(pendingGates);
            boss.present = pendingBoss;
            if (pendingBoss) {
                boss.active = false; boss.dead = false; boss.st = 0; boss.stT = 0f;
                bossApplyCfg(pbCfg);   // v1.4: body/HP/draw size come from the config table
                boss.hp = boss.maxHp;
                boss.x = pbHomeX; boss.gateX = pbGateX; boss.wallX = pbWallX;
                boss.arenaX0 = pbArenaX0; boss.arenaX1 = pbArenaX1;
                boss.dir = -1; boss.yOff = 0f; boss.vy = 0f; boss.invulnT = 0f; boss.hitT = 0f;
                boss.cycles = 0; boss.teleN = 0; boss.chargesLeft = 0;
                boss.tossT = 1.5f; boss.tossN = 0; boss.minionT = 0f; boss.bubble = null; boss.bubbleT = 0f;
                boss.ocT = 14f; boss.vineT = 6f;   // v1.4: sub-boss signature clocks (§2.1/§2.2)
                boss.mastX = pbMastX;   // v1.6: Galehawk's deck mast (§2.3)
                boss.galeCycles = 0; boss.gustT = 0f; boss.windForce = 0f; boss.windWarn = false;
                boss.heatT = 0f; boss.flareT = 0f; boss.flareHit = false;   // v1.6: the Forgemaster's flare clock (§2.4)
                if (boss.cfg == BOSS_VOLT) boss.tossT = 2f;   // first Shard Toss lands early
                if (boss.cfg == 0) {
                float a0 = boss.gateX - 54f;   // segX0(3): the arena authoring origin
                // §1.1 shell supply: one still shell staged on the right perch,
                // one sheltered in the reserve nook under the cracked deck.
                Enemy perchShell = makeEnemy(bossShellObj(a0 + 89.5f, groundY - 8.5f), idx);
                perchShell.state = 1; perchShell.stateT = 12f; enemies.add(perchShell);
                Enemy nookShell = makeEnemy(bossShellObj(a0 + 78f, groundY), idx);
                nookShell.state = 1; nookShell.stateT = 12f; enemies.add(nookShell);
                // §3 phase-gated arena hazards (they wake with their phase):
                // two air saws (P2+) whose tracks guard the vertical escapes,
                // two floor vents (P3) offset half a cycle from each other.
                Haz sawA = new Haz(); sawA.kind = 2; sawA.x = a0 + 68; sawA.y = groundY - 4f; sawA.w = 8; sawA.phase = 0f; sawA.bossHz = 2; hazards.add(sawA);
                Haz sawB = new Haz(); sawB.kind = 2; sawB.x = a0 + 82; sawB.y = groundY - 4f; sawB.w = 8; sawB.phase = 0.5f; sawB.bossHz = 2; hazards.add(sawB);
                Haz ventA = new Haz(); ventA.kind = 1; ventA.x = a0 + 70; ventA.y = groundY; ventA.w = 2; ventA.phase = 0f; ventA.bossHz = 3; hazards.add(ventA);
                Haz ventB = new Haz(); ventB.kind = 1; ventB.x = a0 + 88; ventB.y = groundY; ventB.w = 2; ventB.phase = 1.3f; ventB.bossHz = 3; hazards.add(ventB);
                } else {
                    // v1.4 (§2.0): the sub-boss shell economy — pre-staged
                    // still shells on the perches (Voltclaw: both, his
                    // backfire rule eats them; Brambleback: the right one,
                    // his Seed Hop renews the supply mid-fight).
                    Enemy perchR = makeEnemy(bossShellObj(boss.arenaX1 - 2.5f, groundY - 6.8f), idx);
                    perchR.state = 1; perchR.stateT = 12f; enemies.add(perchR);
                    if (boss.cfg == BOSS_VOLT) {
                        Enemy perchL = makeEnemy(bossShellObj(boss.arenaX0 + 4.5f, groundY - 6.8f), idx);
                        perchL.state = 1; perchL.stateT = 12f; enemies.add(perchL);
                    }
                    if (boss.cfg == BOSS_GALE) {   // v1.6 (§2.3): the deck turtle — the renewable shell supply walks the lane
                        Enemy deckTurtle = makeEnemy(bossShellObj(boss.arenaX0 + 6f, groundY), idx);
                        deckTurtle.state = 0; enemies.add(deckTurtle);
                    }
                }
            }
            pendingGatesFresh = false; pendingBoss = false;
        } else boss.present = false;
        carrying = null; starT = 0f; bigT = 0f; fallVy = 0f; fallPrevFeet = startY;
        djUsed = false; hoverT = HOVER_MAX; climbing = false; pounding = false;
        dashT = 0f; dashCdT = 0f; airDashUsed = false;
        runPhase = 0f; runIdxPrev = -1; fallT = 0f; flipT = 0f; squashT = 0f; dashHoldT = 0f; hoverActive = false; skidding = false;   // v1.5
        worldW = ww;
        courseW = ww;   // v1.3: par is pinned to the course width (§3.2)
        stripEndW = ww;   // v1.3: room strips extend the drawn sky when present
        if (srcRooms != null) for (List<LObj> rl : srcRooms)
            if (rl != null && !rl.isEmpty()) { stripEndW = ww + 8f + 3 * 62f + 54f; break; }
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
                    // v1.1: the one mover inside the Gear Pit is the sky bridge (P3 speeds it up)
                    if (o.type == O_MOVING && boss.present && o.x > boss.gateX && o.x < boss.wallX) pl.bossBridge = true;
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
                case O_SOLID: { Solid s = new Solid(); s.x = o.x; s.y = o.y;
                    // v1.1: the flag wall is NEVER climbable (the gate wall is — §1.2)
                    if (boss.present && Math.abs(o.x - boss.wallX) < 0.6f) s.noClimb = true;
                    solids.add(s); break; }
                case O_CLIMB: {   // v0.9: climb-wall column [x, x+w] from top y down h=variant cells
                    climbRects.add(new float[]{o.x, o.y, o.x + Math.max(2, o.w), o.y + Math.max(3, o.variant)});
                    break;
                }
                case O_CRACK: {   // v0.9: cracked floor panel — a platform with a secret
                    Plat pl = new Plat();
                    pl.x = o.x; pl.y = o.y; pl.w = o.w; pl.style = 1; pl.cracked = true;
                    plats.add(pl);
                    break;
                }
                case O_SPRING: { Spring s = new Spring(); s.x = o.x; s.y = o.y; springs.add(s); break; }
                case O_SPIKES: case O_VENT: case O_LAVA: {
                    // v0.5: a ground-level LAVA object in a wide build is a PIT
                    // lava marker (its span is already in lavaPits) — not a
                    // surface hazard block. Legacy/surface lava stays a hazard.
                    if (o.type == O_LAVA && lava != null && o.y >= groundY - 0.6f) break;
                    Haz hz = new Haz(); hz.kind = o.type == O_SPIKES ? 0 : o.type == O_VENT ? 1 : 3;
                    hz.x = o.x; hz.y = o.y; hz.w = o.w; hz.phase = (o.x * 0.7f) % 2.6f;
                    hazards.add(hz); break;
                }
                case O_STAR: case O_HEART: case O_BERRY: {
                    Power pw = new Power();
                    pw.kind = o.type - O_STAR; pw.x = o.x; pw.y = o.y;
                    powers.add(pw); break;
                }
                case O_GROUND: break;   // ground runs arrive via the segs parameter
                case O_SAW: {
                    Haz hz = new Haz(); hz.kind = 2; hz.x = o.x; hz.y = o.y;
                    hz.w = o.variant == 1 ? 12 : 6; hz.phase = o.flip ? 1f : 0f;
                    hazards.add(hz); break;
                }
                case O_ENEMY: enemies.add(makeEnemy(o, idx)); break;
                case O_DECOR: { Prop pr = new Prop(); pr.x = o.x; pr.y = o.y; pr.type = o.variant; pr.ph = o.x * 1.37f; props.add(pr); break; }
                case O_APP: {
                    AppEntry a = o.pkg == null ? null : appByPkg(o.pkg);
                    if (a != null && isHidden(a.pkg)) a = null;   // v0.95: hidden apps lose their clouds, even in old customs
                    if (a != null) {
                        IconSpot s = new IconSpot(); s.app = a; s.x = o.x; s.y = o.y;
                        s.cloudY = cloudYFor(o.x);   // v0.9: icons live in the sky now
                        assignSpotLayer(s);          // v0.98: FAR/MID/NEAR in placement order
                        spots.add(s);
                    }
                    break;
                }
                case O_GEAR_GATE: {   // v1.2 (§1.3): a w-wide, 5-high barrier from its y base; variant = gear index
                    int gi = Math.max(0, Math.min(7, o.variant));
                    gearRects.add(new float[]{o.x, o.y - 5f, o.x + Math.max(1, o.w), o.y, gi});
                    break;
                }
                case O_DOOR: {   // v1.3 Phase B: a LIVE door (§3.1)
                    DoorR dr = new DoorR(); dr.x = o.x; dr.y = o.y;
                    dr.roomId = Math.max(0, Math.min(3, o.variant)); dr.exit = false;
                    doors.add(dr); break;
                }
                case O_TUBE: {   // v1.6 (§5): tubes are LIVE — a runtime TubeR
                    tubes.add(makeTubeR(o.x, o.y, o.variant, o.rng > 0.5f)); break;
                }
                case O_SHARD: addShardR(o.x, o.y, (int) o.rng, idx); break;   // v1.3 (§4)
                case O_CHEST: addChestR(o.x, o.y, o.variant, (int) o.rng); break;   // v1.3 (§3.3)
                case O_FLAG: flagX = o.x; flagY = o.y; break;
                case O_START: startX = o.x; startY = o.y; break;
                case O_COIN: { CoinP cp = new CoinP(); cp.x = o.x; cp.y = o.y; coinPs.add(cp); break; }
            }
        }
        pairTubes();   // v1.6 (§5): resolve in-level pair partners now that every tube exists
        for (int i = 0; i < 14; i++) clouds.add(new float[]{ r.nextFloat() * worldW, 6 + r.nextFloat() * 8, 6 + r.nextFloat() * 6, 0.25f + r.nextFloat() * 0.4f });
        // v0.98: decorative clouds seeded per level + layer, spread over
        // each layer's whole travel so every stretch of sky has all three
        // depths in it. Stable across rebuilds (own Random, fixed order).
        for (int li = 0; li < 3; li++) {
            Random dr = new Random(d.seed * 131L + li * 17L + 5);
            int n = li == 0 ? 16 : li == 1 ? 12 : 7;
            float span = layerSpan(LAYER_F[li]);
            for (int i = 0; i < n; i++) {
                float ax = (i + 0.15f + dr.nextFloat() * 0.7f) / n * (span + 12f) - 6f;
                float yy = li == 0 ? 2.5f + dr.nextFloat() * rows * 0.16f
                        : li == 1 ? 3.5f + dr.nextFloat() * rows * 0.20f
                        : 5f + dr.nextFloat() * rows * 0.22f;
                float ww2 = (li == 0 ? 5f : li == 1 ? 7f : 10f) + dr.nextFloat() * 5f;
                deco.add(new float[]{ ax, yy, ww2, 0.20f + dr.nextFloat() * 0.35f, li });
            }
        }
        for (int i = 0; i < 140; i++) stars.add(new float[]{ r.nextFloat() * worldW, r.nextFloat() * rows * 0.6f, r.nextFloat() });
        hx = startX; hy = startY; prevHy = hy; hvy = 0; hvx = 0; hTargetClear();
        lastSafeX = startX; lastSafeY = startY; safeClock = 0f;
        hOnGround = true; hFace = true; standPlat = null;
        coyoteT = 0; jumpBufT = 0; invT = 0; spawnFxT = 0.9f;
        levelDone = false; doneT = 0f;
        clearPad();
    }

    void hTargetClear() { /* tap-to-walk removed in v0.3 */ }

    // ================= v1.3 PHASE B: SPACES (§3/§4) =================
    int roomBaseDoors = 0, roomBaseShards = 0, roomBaseChests = 0, roomBaseTubes = 0;
    DoorR promptDoor = null; ChestR promptChest = null;   // refreshed per frame; drives the ▲ prompts

    /** The room sources for a seeded level: authorRoom fills room 0 for
     *  the five door levels (§3.4); every other slot stays empty. */
    List<LObj>[] seededRooms(int idx) {
        @SuppressWarnings("unchecked") List<LObj>[] r = new List[4];
        for (int i = 0; i < 4; i++) r[i] = new ArrayList<>();
        List<LObj> room = authorRoom(idx, 0);
        if (room != null) r[0] = room;
        return r;
    }
    boolean roomDone(int idx, int roomId) { return prefs.getBoolean("room_done_" + idx + "_" + roomId, false); }
    void markRoomDone(int idx, int roomId) { if (idx >= 0 && roomId >= 0) prefs.edit().putBoolean("room_done_" + idx + "_" + roomId, true).apply(); }

    void addShardR(float x, float y, int bit, int idx) {
        ShardR s = new ShardR(); s.x = x; s.y = y;
        s.bit = Math.max(0, Math.min(3, bit));
        s.zone = curCustom ? -1 : idx / 4;
        if (s.zone >= 0 && (shardMask[s.zone] & (1 << s.bit)) != 0) return;   // earned shards never respawn
        shardRs.add(s);
    }
    /** v1.6 (§5): build a live tube. World variants resolve their link,
     *  destination and THIS end's discovery flag here (discovery is a
     *  permanent pref per end). In customs, world variants have no link
     *  table entry to ride — they behave as unpaired (honest nowhere). */
    TubeR makeTubeR(float x, float y, int variant, boolean veiled) {
        TubeR t = new TubeR(x, y, variant, veiled);
        if (variant >= 8 && !curCustom && curLevel >= 0) {
            int link = variant - 8;
            if (link < WARP_LINKS.length && (curLevel == WARP_LINKS[link][0] || curLevel == WARP_LINKS[link][1])) {
                t.world = true; t.link = link;
                t.end = curLevel == WARP_LINKS[link][0] ? 0 : 1;
                t.destLevel = WARP_LINKS[link][1 - t.end];
                t.found = prefs.getBoolean("warp_" + link + "_" + t.end, false);
            }
        }
        return t;
    }
    /** v1.6 (§5): pair every in-level tube with the nearest OTHER tube of
     *  the same variant in this level (re-run on room entry so customs
     *  can pair across a room boundary too). World tubes never pair. */
    void pairTubes() {
        for (TubeR t : tubes) {
            if (t.world) continue;
            TubeR best = null; float bd = 1e9f;
            for (TubeR o : tubes) {
                if (o == t || o.world || o.variant != t.variant) continue;
                float d = Math.abs(o.x - t.x);
                if (d < bd) { bd = d; best = o; }
            }
            t.pair = best;
        }
    }
    void addChestR(float x, float y, int variant, int param) {
        ChestR c = new ChestR(); c.x = x; c.y = y;
        c.reward = Math.max(0, Math.min(3, variant)); c.param = param;
        if (c.reward == 0 && param >= 0 && param < 8 && gearOwned[param]) c.opened = true;   // earned gear rests open
        if (c.reward == 1 && !curCustom && curLevel >= 0 && param >= 0 && param < 4
                && (shardMask[curLevel / 4] & (1 << param)) != 0) c.opened = true;   // found shard rests open
        if (c.reward == 2 && roomSparkTaken) c.opened = true;
        if (c.reward == 3 && roomStashTaken) c.opened = true;
        chests.add(c);
    }

    /** The ▲-claim scan (§3.1): grounded + hero centre within 1.6 cells
     *  of a door's / chest's centre. Doors and chests are inert for the
     *  AI — teasers walk past them like they aren't there. */
    void refreshPrompts() {
        promptDoor = null; promptChest = null; promptTube = null;
        if (!hOnGround || aiMode != 0 || doorFade > 0f || tubeFade > 0f) return;
        float hcx = hx + 1.3f;
        for (DoorR d : doors) if (Math.abs(hcx - (d.x + 2.5f)) <= 1.61f && Math.abs(hy - d.y) < 2.6f) { promptDoor = d; break; }
        for (ChestR c : chests) if (!c.opened && Math.abs(hcx - (c.x + 1.7f)) <= 1.61f && Math.abs(hy - c.y) < 2.6f) { promptChest = c; break; }
        if (tubeCdT <= 0f) for (TubeR t : tubes)   // v1.6 (§5): veiled tubes make no claim until their panel breaks
            if (!t.veiled && Math.abs(hcx - (t.x + 1.5f)) <= 1.61f && Math.abs(hy - t.y) < 2.6f) { promptTube = t; break; }
    }
    /** Consulted by BOTH ▲ paths (tap + d-pad slide) before pressJump:
     *  a claim consumes the press; anything else falls through to the
     *  jump, so the claim can never trap movement. A button never claims. */
    boolean tryClaimUp() {
        refreshPrompts();
        // the nearest centre wins among chest / door / tube (v1.6: three-way)
        float hcx = hx + 1.3f;
        int best = -1; float bd = 1e9f;   // 0 chest, 1 door, 2 tube
        if (promptChest != null) { float dd = Math.abs(hcx - (promptChest.x + 1.7f)); if (dd < bd) { bd = dd; best = 0; } }
        if (promptDoor != null) { float dd = Math.abs(hcx - (promptDoor.x + 2.5f)); if (dd < bd) { bd = dd; best = 1; } }
        if (promptTube != null) { float dd = Math.abs(hcx - (promptTube.x + 1.5f)); if (dd < bd) { bd = dd; best = 2; } }
        if (best == 0) { openChest(promptChest); return true; }
        if (best == 1) { pendingDoor = promptDoor; doorFade = 0.45f; sfx(Snd.TAP); return true; }
        if (best == 2) return claimTube(promptTube);
        return false;
    }
    /** v1.6 (§5): the tube claim. Sealed world links and unpaired tubes
     *  still CONSUME the ▲ (the plaque explains why); a real ride starts
     *  the veil — the swap happens at its midpoint (tubeSwap). */
    boolean claimTube(TubeR t) {
        if (t.world && t.destLevel + 1 > unlocked) { showToast("SEALED — CLEAR MORE LEVELS"); sfx(Snd.BUMP); return true; }
        if (!t.world && t.pair == null) { showToast("THIS TUBE LEADS NOWHERE (YET)"); sfx(Snd.BUMP); return true; }
        pendingTube = t; tubeFade = 0.8f; tubeSwapped = false;
        sfx(Snd.WHOOSH);
        return true;
    }
    /** v1.6 (§5): the ride itself, at the veil's peak. In-level: rise out
     *  at the partner tube, camera re-clamped, a 1s ▲ cooldown so a held
     *  button can't ping-pong. World: the destination level is entered
     *  FRESH (§5.3) and the hero emerges at the link's far end. */
    void tubeSwap() {
        TubeR t = pendingTube; if (t == null) return;
        tubeCdT = 1.0f;
        if (!t.world) {
            TubeR d = t.pair; if (d == null) return;
            dropCarriedShell(hx, hy);
            hx = d.x + 0.2f; hy = d.y; prevHy = hy; hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
            lastSafeX = hx; lastSafeY = hy;
            camX = inRoom ? roomX0 : Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
            sfx(Snd.WHOOSH);
            return;
        }
        int dest = t.destLevel, link = t.link;
        bossDeaths = 0; levelTime = 0f; levelCoins0 = coins; heartsLost = 0;   // a fresh visit (§5.3)
        clearPanel = false; clearArmed = false; pendingCard = false;
        buildLevel(dest);
        if (dest == 17)   // W2's far end stands inside L18's door room (§5.3)
            for (DoorR d : doors) if (!d.exit) { enterRoom(d); break; }
        for (TubeR dt2 : tubes) if (dt2.world && dt2.link == link) {
            hx = dt2.x + 0.2f; hy = dt2.y; prevHy = hy; hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
            break;
        }
        lastSafeX = hx; lastSafeY = hy;
        camX = inRoom ? roomX0 : Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        sfx(Snd.WHOOSH);
        showToast("WARP! " + LEVELS[dest].name.toUpperCase(Locale.US));
    }
    void doorTransition() {
        DoorR d = pendingDoor; pendingDoor = null;
        if (d == null) return;
        if (d.exit) exitRoom(); else enterRoom(d);
    }

    void recordRoomBase() {
        roomBase[0] = plats.size(); roomBase[1] = blocks.size(); roomBase[2] = solids.size();
        roomBase[3] = springs.size(); roomBase[4] = hazards.size(); roomBase[5] = coinPs.size();
        roomBase[6] = spots.size(); roomBase[7] = enemies.size(); roomBase[8] = props.size();
        roomBase[9] = structs.size(); roomBase[10] = climbRects.size(); roomBase[11] = gates.size();
        roomBase[12] = gearRects.size(); roomBase[13] = powers.size(); roomBase[14] = groundSegs.size();
        roomBase[15] = lavaPits.size();
        roomBaseDoors = doors.size(); roomBaseShards = shardRs.size(); roomBaseChests = chests.size(); roomBaseTubes = tubes.size();
    }
    static void trunc(List<?> l, int n) { while (l.size() > n) l.remove(l.size() - 1); }
    void truncateRoomLists() {
        trunc(plats, roomBase[0]); trunc(blocks, roomBase[1]); trunc(solids, roomBase[2]);
        trunc(springs, roomBase[3]); trunc(hazards, roomBase[4]); trunc(coinPs, roomBase[5]);
        trunc(spots, roomBase[6]); trunc(enemies, roomBase[7]); trunc(props, roomBase[8]);
        trunc(structs, roomBase[9]); trunc(climbRects, roomBase[10]); trunc(gates, roomBase[11]);
        trunc(gearRects, roomBase[12]); trunc(powers, roomBase[13]); trunc(groundSegs, roomBase[14]);
        trunc(lavaPits, roomBase[15]);
        trunc(doors, roomBaseDoors); trunc(shardRs, roomBaseShards); trunc(chests, roomBaseChests); trunc(tubes, roomBaseTubes);
    }

    /** Enter a room (§3.2): its objects are instantiated BEYOND the flag
     *  at roomX0 and appended to the runtime lists; the course lists are
     *  untouched below the recorded sizes, so exit restores the course
     *  exactly — a ticking shell keeps its state. */
    void enterRoom(DoorR d) {
        roomId = d.roomId; inRoom = true;
        roomX0 = worldW + 8f + roomId * 62f;
        roomReturnX = hx; roomReturnY = hy;
        recordRoomBase();
        List<LObj> room = (srcRooms != null && roomId >= 0 && roomId < 4) ? srcRooms[roomId] : null;
        boolean hasExit = false;
        if (room != null) for (LObj o : room) { if (o.type == O_DOOR) hasExit = true; convertRoomObj(o, roomX0); }
        pairTubes();   // v1.6: room tubes join the pairing pass
        if (!hasExit) {   // a custom room with no return door gets one: never a soft-lock
            DoorR ed = new DoorR(); ed.x = roomX0 + 3f; ed.y = groundY; ed.roomId = roomId; ed.exit = true; doors.add(ed);
        }
        carrying = null;   // a carried shell is left behind at the door
        hx = roomX0 + 12.5f; hy = groundY; prevHy = hy; hvy = 0f; hvx = 0f;   // spawn clear of the door (and of the arena lock wall)
        hOnGround = true; standPlat = null;
        lastSafeX = hx; lastSafeY = hy; safeClock = 0f; roomEntryX = hx;
        camX = roomX0;
        roomDark = !curCustom && curLevel == 6 && roomId == 0;   // the L7 Dark Gauntlet (§3.4)
        arenaWave = 0; arenaT = 0f; roomLock.clear();
        if (!curCustom && (curLevel == 13 || curLevel == 17) && roomId == 0 && !roomDone(curLevel, 0)) { arenaWave = 1; arenaT = 1.0f; }
        sfx(Snd.TAP);
    }
    void exitRoom() {
        truncateRoomLists();
        inRoom = false; roomId = -1; roomDark = false; arenaWave = 0; arenaT = 0f; roomLock.clear();
        carrying = null;
        hx = roomReturnX; hy = roomReturnY; prevHy = hy; hvy = 0f; hvx = 0f;
        hOnGround = true; standPlat = null;
        camX = Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        sfx(Snd.TAP);
    }

    LObj offCopy(LObj o, float dx) { LObj c = o.copy(); c.x += dx; return c; }
    /** Convert one room-local object into runtime lists at strip offset
     *  off — mirrors buildRuntime's conversions for every type a room
     *  may hold. FLAG/START/APP have no meaning inside a room. */
    void convertRoomObj(LObj o, float off) {
        switch (o.type) {
            case O_PLAT: case O_MOVING: case O_CONVEYOR: {
                Plat pl = new Plat();
                pl.x = off + o.x; pl.y = o.y; pl.w = o.w; pl.style = o.type == O_PLAT ? o.variant : 2;
                if (o.type == O_MOVING) { pl.dyn = o.variant == 1 ? 2 : 1; pl.baseX = pl.x; pl.baseY = o.y; pl.phase = (pl.x + o.y) * 0.37f; }
                if (o.type == O_CONVEYOR) { pl.dyn = 3; pl.convDir = o.variant == 1 ? -1f : 1f; }
                plats.add(pl); break;
            }
            case O_STAIRS: case O_SLOPE: {
                LObj c = offCopy(o, off); structs.add(c);
                int steps = o.type == O_STAIRS ? 3 : 6;
                for (int i = 0; i < steps; i++) {
                    Plat g = new Plat(); g.ghost = true;
                    float sw = o.w / (float) steps;
                    g.w = sw + 0.1f;
                    g.x = o.flip ? off + o.x + o.w - sw * (i + 1) : off + o.x + sw * i;
                    float frac = o.type == O_STAIRS ? (i + 1) / (float) steps : (i + 0.5f) / steps;
                    g.y = o.y - 3f * frac;
                    plats.add(g);
                }
                break;
            }
            case O_NEXUS: { Block b = new Block(); b.x = off + o.x; b.y = o.y; blocks.add(b); break; }
            case O_SOLID: { Solid s = new Solid(); s.x = off + o.x; s.y = o.y; solids.add(s); break; }
            case O_CLIMB: climbRects.add(new float[]{off + o.x, o.y, off + o.x + Math.max(2, o.w), o.y + Math.max(3, o.variant)}); break;
            case O_CRACK: { Plat pl = new Plat(); pl.x = off + o.x; pl.y = o.y; pl.w = o.w; pl.style = 1; pl.cracked = true; plats.add(pl); break; }
            case O_SPRING: { Spring s = new Spring(); s.x = off + o.x; s.y = o.y; springs.add(s); break; }
            case O_SPIKES: case O_VENT: {
                Haz hz = new Haz(); hz.kind = o.type == O_SPIKES ? 0 : 1;
                hz.x = off + o.x; hz.y = o.y; hz.w = o.w; hz.phase = (hz.x * 0.7f) % 2.6f;
                hazards.add(hz); break;
            }
            case O_LAVA: {
                if (o.y >= groundY - 0.6f) lavaPits.add(new float[]{off + o.x, off + o.x + o.w});
                else { Haz hz = new Haz(); hz.kind = 3; hz.x = off + o.x; hz.y = o.y; hz.w = o.w; hz.phase = (hz.x * 0.7f) % 2.6f; hazards.add(hz); }
                break;
            }
            case O_SAW: {
                Haz hz = new Haz(); hz.kind = 2; hz.x = off + o.x; hz.y = o.y;
                hz.w = o.variant == 1 ? 12 : 6; hz.phase = o.flip ? 1f : 0f;
                hazards.add(hz); break;
            }
            case O_STAR: case O_HEART: case O_BERRY: {
                Power pw = new Power(); pw.kind = o.type - O_STAR; pw.x = off + o.x; pw.y = o.y; powers.add(pw); break;
            }
            case O_ENEMY: enemies.add(makeEnemy(offCopy(o, off), curLevel)); break;
            case O_DECOR: { Prop pr = new Prop(); pr.x = off + o.x; pr.y = o.y; pr.type = o.variant; pr.ph = pr.x * 1.37f; props.add(pr); break; }
            case O_GEAR_GATE: {
                int gi = Math.max(0, Math.min(7, o.variant));
                gearRects.add(new float[]{off + o.x, o.y - 5f, off + o.x + Math.max(1, o.w), o.y, gi});
                break;
            }
            case O_DOOR: { DoorR dr = new DoorR(); dr.x = off + o.x; dr.y = o.y; dr.roomId = roomId; dr.exit = true; doors.add(dr); break; }
            case O_TUBE: { tubes.add(makeTubeR(off + o.x, o.y, o.variant, false)); break; }   // v1.6 (§5): room tubes are live too (W2's far end)
            case O_SHARD: addShardR(off + o.x, o.y, (int) o.rng, curLevel); break;
            case O_CHEST: addChestR(off + o.x, o.y, o.variant, (int) o.rng); break;
            case O_COIN: { CoinP cp = new CoinP(); cp.x = off + o.x; cp.y = o.y; coinPs.add(cp); break; }
            case O_GROUND: groundSegs.add(new float[]{off + o.x, off + o.x + o.w}); break;
            default: break;   // FLAG / START / APP: meaningless in a room
        }
    }

    /** Open a chest (§3.3): bump from below or ▲-claim beside it. Gear
     *  and shard rewards are one-visit (prefs-backed); coin stashes and
     *  Spark caches re-fill per run; TEST/AI/customs earn nothing
     *  persistent — the chest still opens, honestly labelled. */
    void openChest(ChestR c) {
        if (c.opened) return;
        c.opened = true;
        sfx(Snd.POWER); buzz(50);
        for (int i = 0; i < 10; i++) spawnSpark(c.x + 1.7f, c.y - 2f, 0xFFFFD23F);
        boolean real = aiMode == 0 && !testMode;
        if (c.reward == 0) {   // gear
            int g = Math.max(0, Math.min(7, c.param));
            if (real && !curCustom && !gearOwned[g]) { grantGear(g); showToast(GEAR_NAMES[g] + " EARNED!"); if (inRoom) markRoomDone(curLevel, roomId); }
            else if (real && !curCustom) showToast("ALREADY EARNED - CHEST EMPTY");
            else if (real) { addCoins(15); showToast("+15 COINS (CUSTOM CHESTS PAY COINS)"); }
            else showToast("A GEAR CHEST! (TEST EARNS NOTHING)");
        } else if (c.reward == 1) {   // shard
            int bit = Math.max(0, Math.min(3, c.param));
            if (real && !curCustom && (shardMask[curLevel / 4] & (1 << bit)) == 0) {
                grantShard(curLevel / 4, bit);
                showToast("STAR SHARD! " + shardTotal() + "/20");
                if (inRoom) markRoomDone(curLevel, roomId);
            } else if (real && !curCustom) showToast("SHARD ALREADY FOUND");
            else if (real) { addCoins(10); showToast("+10 COINS (CUSTOM CHESTS PAY COINS)"); }
            else showToast("A SHARD CHEST! (TEST EARNS NOTHING)");
        } else if (c.reward == 2) {   // Star Spark cache
            if (!roomSparkTaken) {
                roomSparkTaken = true;
                Power pw = new Power(); pw.kind = PW_STAR; pw.x = c.x + 1.7f; pw.y = c.y; powers.add(pw);
            }
        } else {   // coin stash
            if (real && !roomStashTaken) { roomStashTaken = true; int n = Math.max(1, c.param); addCoins(n); showToast("COIN STASH! +" + n); }
            else if (real) showToast("CHEST EMPTY");
        }
    }

    void collectShard(ShardR s) {
        s.got = true;
        sfx(Snd.POWER); buzz(60);
        for (int i = 0; i < 10; i++) spawnSpark(s.x + 1f, s.y - 2f, 0xFFFFD23F);
        if (aiMode == 0 && !testMode && s.zone >= 0) {
            grantShard(s.zone, s.bit);
            showToast("STAR SHARD! " + shardTotal() + "/20");
            if (inRoom) markRoomDone(curLevel, roomId);
        } else if (aiMode == 0 && !testMode) {   // a custom's shard: sparkle + coins, never prefs (§1.6)
            addCoins(5);
        }
    }

    /** Per-frame Phase B world updates, called from updateLevel: shard
     *  pickups, chest bumps, the Enemy Arena wave machine, prompts. */
    void updateRooms(float dt) {
        if (aiMode == 0) {
            for (ShardR s : shardRs) {
                if (s.got) continue;
                if (Math.abs((hx + 1.3f) - (s.x + 1f)) < 2.3f && hy > s.y - 6.4f && hy - 4.4f < s.y - 0.2f) collectShard(s);
            }
            if (hvy < -2f) for (ChestR c : chests) {   // bumped from below
                if (c.opened) continue;
                float headY = hy - 4.4f;
                if (hx + 2.6f > c.x && hx < c.x + 3.4f && headY < c.y + 0.4f && headY > c.y - 1.8f) openChest(c);
            }
        }
        if (inRoom && arenaWave >= 1 && arenaWave <= 3) {
            if (arenaT > 0f) { arenaT -= dt; if (arenaT <= 0f) spawnArenaWave(arenaWave); }
            else if (arenaAlive() == 0) {
                if (arenaWave < arenaWaves()) { arenaWave++; arenaT = 1.1f; showToast("WAVE " + arenaWave + "!"); }
                else { arenaWave = 9; clearArena(); }
            }
        }
        refreshPrompts();
    }
    int arenaWaves() { return curLevel == 17 ? 3 : 2; }   // §3.4: L14 = 2 waves, L18 = 3
    int arenaAlive() {
        int n = 0;
        for (Enemy e : enemies) if (e.state == 0 && e.x >= roomX0 && e.x < roomX0 + 54f) n++;
        return n;
    }
    void spawnRoomEnemy(int kind, float x) {
        LObj o = new LObj(); o.type = O_ENEMY; o.variant = kind; o.x = x; o.y = groundY; o.rng = 5f;
        enemies.add(makeEnemy(o, curLevel));
    }
    void spawnArenaWave(int n) {
        if (n == 1) {
            // the door locks behind the hero (§3.4): a full-height wall
            for (int i = 0; i < 8; i++) {
                Solid s = new Solid(); s.x = roomX0 + 8.2f; s.y = groundY - 3f - 3f * i;
                solids.add(s); roomLock.add(s);
            }
            spawnRoomEnemy(EK_WALKER, roomX0 + 30f); spawnRoomEnemy(EK_WALKER, roomX0 + 44f);
            showToast("WAVE 1!");
        } else if (n == 2) {
            spawnRoomEnemy(EK_WALKER, roomX0 + 26f); spawnRoomEnemy(EK_SPIKY, roomX0 + 38f); spawnRoomEnemy(EK_CHARGER, roomX0 + 47f);
            if (curLevel == 17) spawnRoomEnemy(EK_WALKER, roomX0 + 33f);
        } else {
            spawnRoomEnemy(EK_WALKER, roomX0 + 26f); spawnRoomEnemy(EK_BOT, roomX0 + 38f); spawnRoomEnemy(EK_CHARGER, roomX0 + 47f);
        }
        sfx(Snd.BUMP);
    }
    void clearArena() {
        solids.removeAll(roomLock); roomLock.clear();
        sfx(Snd.FANFARE); showToast("ARENA CLEAR!");
        if (curLevel == 13) { addChestR(roomX0 + 38f, groundY, 1, 2); addChestR(roomX0 + 45f, groundY, 2, 0); }
        else if (curLevel == 17) { addChestR(roomX0 + 40f, groundY, 0, G_ANCHOR); }
    }

    /** v0.9: the sky band for icon clouds — top ~16-28% of the game viewport,
     *  deterministic per x so a cloud never jumps between rebuilds. */
    float cloudYFor(float x) {
        double h = Math.sin(x * 12.9898) * 43758.5453;
        h = h - Math.floor(h);
        return rows * 0.16f + (float) h * rows * 0.12f;
    }
    /** A cloud's live centre x: slow drift +-1 cell around its anchor. */
    float cloudX(IconSpot s) { return s.x + (float) Math.sin(time * 0.3f + s.x * 0.7f) * 1f; }
    float cloudBob(IconSpot s) { return (float) Math.sin(time * 1.3f + s.x * 1.7f) * 0.3f; }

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
        // v0.5.1: everything except a flying Winged starts AIRBORNE and settles
        // onto the first surface below it in the opening frames — an enemy the
        // builder placed in mid-air drops in, one placed over a pit falls in
        // and is removed. The patrol-preference bounds stay as set above; the
        // live bounds come from the surface it lands on (enemyLand).
        e.airborne = e.kind != EK_WINGED;
        e.vy = 0f;
        e.sL = e.minX; e.sR = e.maxX + 4.4f; e.ridePlat = null;
        return e;
    }

    /** Play a level from the map: custom layout if one is saved (single-screen),
     *  else the v0.4 wide seeded level (5 screens, pits + aids). */
    void buildLevel(int idx) {
        testMode = false;
        hearts = runStartHearts();   // v1.2 G3 Heart Tank: 4 with the Tank, else 3
        buildForPlay(idx);
        // v0.7: per-run stats + the intro card arm ONLY on a genuine map-tap
        // entry (pendingCard). The onSizeChanged rebuild also calls
        // buildLevel and must not re-arm the card or wipe a run in progress.
        levelIsCustom = lastBuildCustom;
        if (pendingCard) {
            pendingCard = false;
            bossDeaths = 0;   // v1.1 §5: the checkpoint death counter is per VISIT — genuine entries only
            levelTime = 0f; levelCoins0 = coins; heartsLost = 0;
            clearPanel = false; clearArmed = false; clearStars = 0; clearBest = false;
            setupHints(idx);
            cardActive = true; cardT = 1.6f;
        }
    }

    // ================= v0.7 LEVEL 1 TEACHING HINTS =================
    /** Anchors are read off the built level: the first pit, the first
     *  turtle-family enemy, the first power-up. Only Level 1, only until
     *  the player clears it once (persisted "taught1"). */
    void setupHints(int idx) {
        hintRunDone = hintJumpDone = hintStompDone = hintShellDone = hintPowerDone = false;
        hintRunT = 0f; hintPitX = -1f; hintTurtleX = -1f; hintPowerX = -1f;
        if (idx != 0 || taught1) return;
        java.util.List<float[]> segs = new java.util.ArrayList<>(groundSegs);
        java.util.Collections.sort(segs, (a, b) -> Float.compare(a[0], b[0]));
        for (int i = 0; i + 1 < segs.size(); i++) {
            if (segs.get(i + 1)[0] > segs.get(i)[1] + 0.5f) { hintPitX = segs.get(i)[1]; break; }
        }
        for (Enemy e : enemies) {
            if (e.turtleFamily()) { hintTurtleX = e.x + 2.2f; hintTurtleY = e.feetY(time); break; }
        }
        if (!powers.isEmpty()) { hintPowerX = powers.get(0).x; hintPowerY = powers.get(0).y; }
    }

    void updateHints(float dt) {
        if (curLevel != 0 || taught1) return;
        if (!hintRunDone && hOnGround && Math.abs(hvx) > 8f) {
            hintRunT += dt;
            if (hintRunT >= 1f) hintRunDone = true;
        }
    }

    /** A floating hint plaque centred at cell (cx, topY): gold rim, dark plate, white text. */
    void plaque(Canvas cv, float cx, float topY, String txt) {
        tp.setTextSize(C * 1.05f);
        float tw = tp.measureText(txt);
        float wPx = tw + C * 1.6f, hPx = C * 2.3f;
        float xPx = cx * C - wPx / 2f, yPx = topY * C;
        roundRectPx(cv, xPx - 3, yPx - 3, wPx + 6, hPx + 6, C * 0.5f, 0xFFFFD23F);
        roundRectPx(cv, xPx, yPx, wPx, hPx, C * 0.5f, 0xD9101420);
        textPx(cv, txt, cx * C, yPx + C * 1.62f, C * 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    void drawHints(Canvas cv) {
        if (aiMode != 0 || testMode || curLevel != 0 || taught1) return;
        float bob = (float) Math.sin(time * 3f) * 0.3f;
        cv.save();
        cv.translate(-camX * C, 0);
        if (!hintRunDone) plaque(cv, 9f, groundY - 9.5f + bob, "HOLD > TO RUN");
        if (!hintJumpDone && hintPitX > 0) plaque(cv, hintPitX - 3f, groundY - 10f + bob, "A = JUMP THE GAP");
        if (!hintStompDone && hintTurtleX > 0) {
            plaque(cv, hintTurtleX, hintTurtleY - 9.5f + bob, "STOMP!");
            float ax = hintTurtleX, ay = hintTurtleY - 7.4f + bob;
            rect(cv, ax - 0.22f, ay, 0.44f, 1.1f, 0xFFFFD23F);
            rect(cv, ax - 0.62f, ay + 1.1f, 1.24f, 0.62f, 0xFFFFD23F);
        }
        if (hintStompDone && !hintShellDone) {
            for (Enemy e : enemies) {
                if (e.state == 1) { plaque(cv, e.x + 2.2f, e.surfY - 8.5f + bob, "WALK IN = KICK - B = CARRY"); break; }
            }
        }
        if (!hintPowerDone && hintPowerX > 0) plaque(cv, hintPowerX, hintPowerY - 7f + bob, "TRY IT!");
        cv.restore();
    }
    void buildForPlay(int idx) {
        // v1.2: per-run gear charges reset with every run build — the
        // Aegis re-forges, the Anchor re-charges (§1.1 G4/G7).
        aegisArmed = gearOwned[G_AEGIS]; anchorUsed = false;
        List<LObj> custom = loadCustomOrSeeded(idx);
        // v1.9 (§3.9): the run's meta — the designed-hero fallback for
        // customs (DEMO hero, card recommendation) reads it below.
        runMeta = custom != null ? loadMeta(customFile(idx)) : null;
        // v0.9: DEMO runs (aiMode 2) use the level's designed character; real
        // play and retries use the player's selected character.
        heroChar = aiMode == 2 ? (runMeta != null && runMeta.hero >= 0 ? runMeta.hero : designChar(idx)) : selChar;
        lastBuildCustom = custom != null;   // v0.7: customs earn no stars
        if (custom != null) { srcRooms = loadCustomRooms(idx); buildCustomRuntime(custom, idx, customWorldW(idx)); return; }
        srcRooms = seededRooms(idx); curCustom = false;   // v1.3: room sources for this build (§3.2)
        List<LObj> wide = genWide(idx);
        verifyRoute(wideSegs, wide);
        buildRuntime(wide, idx, wideSegs, COLS * 5f, wideLava);
    }

    // ================= UPDATE =================
    /** v0.99: onDraw is now a thin GUARDED wrapper. Safe Mode draws on its
     *  own minimal path; the game frame runs inside a Throwable catch —
     *  any failure records a strike and lands in Safe Mode instead of
     *  taking the home screen down. Scheduling lives in scheduleNextFrame:
     *  the loop runs only while visible, and settles to a 1 Hz tick behind
     *  frozen modals. */
    /** v2.2 (CODE_REVIEW MUST-1): keep-awake is scoped to ACTIVE LEVEL
     *  PLAY and AUTO only. The answer is recomputed from live state every
     *  frame and the window flag is touched only when it changes, so the
     *  flag can never be left set on the start screen, the map, the
     *  editor, pause, or any menu — as a HOME app, the phone must be
     *  allowed to time out and sleep there. modalFrozen() already covers
     *  pause/settings/apps/gear/help/onboarding and the AUTO results
     *  card; the intro card and the clear panel are level menus too. */
    void syncKeepScreenOn() {
        boolean want = !safeMode && screen == S_LEVEL && !modalFrozen() && !clearPanel && !cardActive;
        if (want == keepScreenOn) return;
        keepScreenOn = want;
        host.setKeepScreenOn(want);
    }

    @Override protected void onDraw(Canvas cv) {
        long t0 = System.currentTimeMillis();
        try { syncKeepScreenOn(); } catch (Throwable ignored) {}
        if (safeMode) {
            try { drawSafeMode(cv); }
            catch (Throwable t) { try { cv.drawColor(0xFF101018); } catch (Throwable ignored) {} }
            scheduleNextFrame(t0);
            return;
        }
        try { drawFrame(cv); }
        catch (Throwable t) { onGameCrash(t); }
        scheduleNextFrame(t0);
    }

    /** v0.99: decide the next frame. NOT VISIBLE (host paused, detached,
     *  or window hidden) = no next frame at all — onHostResume / attach /
     *  window-visible restarts the loop with an invalidate(). A frozen
     *  modal keeps full rate while it is opening (~1.2s), while the user
     *  is touching it, or while a scroll/slider is live; after that it
     *  ticks at 1 Hz so clocks and badges stay honest. Everything else
     *  runs at display rate. This gates RATES only — a frame that runs
     *  always draws completely (the v0.95 flicker rule). */
    void scheduleNextFrame(long nowMs) {
        if (!hostVisible || !viewAttached || !windowVisible) return;
        if (safeMode) { postInvalidateDelayed(1000); return; }
        if (modalFrozen()) {
            boolean interacting = dragSlider >= 0
                    || Math.abs(appScrollVel) > 0.5f || Math.abs(notifScrollVel) > 0.5f || Math.abs(helpScrollVel) > 0.5f
                    || nowMs - lastInteractMs < 1000
                    || nowMs - overlayChangeMs < 1200;
            if (interacting) invalidate();
            else postInvalidateDelayed(1000);
        } else invalidate();
    }

    /** The surfaces that freeze the scene behind them (v0.99 spec list:
     *  pause, settings, app sheet, toggles, wheel, notifications, CAST
     *  panel — plus the apps menu, hidden panel and onboarding cards,
     *  which are the same kind of surface. The intro card and the clear
     *  panel are NOT here: both run on frame timers (card countdown,
     *  star pop-in) and keep full rate.) */
    boolean modalFrozen() {
        return paused || settingsOpen || sheetApp != null || togglesOpen || wheelOpen
                || notifOpen || castOpen || hiddenOpen || onboardActive || appsOpen || gearOpen || autoCard || helpOpen;   // v1.2: the GEAR panel freezes too (v2.0: + AUTO results card) (v2.1: + HELP hub)
    }

    int overlaySig() {
        int s = screen;
        if (appsOpen) s |= 1 << 3;
        if (settingsOpen) s |= 1 << 4;
        if (paused) s |= 1 << 5;
        if (togglesOpen) s |= 1 << 6;
        if (notifOpen) s |= 1 << 7;
        if (sheetApp != null) s |= 1 << 8;
        if (hiddenOpen) s |= 1 << 9;
        if (wheelOpen) s |= 1 << 10;
        if (castOpen) s |= 1 << 11;
        if (onboardActive) s |= 1 << 12;
        if (gearOpen) s |= 1 << 13;              // v1.2
        if (helpOpen) { s |= 1 << 22; s |= (helpSection + 2) << 23; if (helpTell) s |= 1 << 27; }   // v2.1: HELP hub state repaints
        if (autoCard) s |= 1 << 21;              // v2.0: the AUTO results card is a frozen modal too
        s |= (gearSel + 1) << 14;                // v1.2: a selection change repaints at full rate once
        return s;
    }

    /** v0.99: power-save awareness, polled on the ringer's ~5s cadence.
     *  When the system is in power-save mode, self-play steps at the
     *  deep-idle tier from the first second instead of after 600s. */
    void powerTick() {
        long now = System.currentTimeMillis();
        if (now - sysCheckMs < 5000) return;
        sysCheckMs = now;
        try {
            android.os.PowerManager pm = (android.os.PowerManager) host.getSystemService(Context.POWER_SERVICE);
            powerSave = pm != null && pm.isPowerSaveMode();
        } catch (Throwable ignored) { powerSave = false; }
    }

    /** The clock string, cached per minute (v0.99 audit: this used to
     *  allocate a SimpleDateFormat + Date on every frame, twice). */
    String clockText() {
        long min = System.currentTimeMillis() / 60000L;
        if (min != clockCacheMin) {
            clockCacheMin = min;
            try { clockCache = clockFmt.format(new Date()); }
            catch (Throwable t) { clockCache = "--:--"; }
        }
        return clockCache;
    }

    /** The date line for Safe Mode, cached per day. */
    String dateText() {
        long day = System.currentTimeMillis() / 86400000L;
        if (day != dateCacheDay) {
            dateCacheDay = day;
            try { dateCache = dateFmt.format(new Date()); }
            catch (Throwable t) { dateCache = ""; }
        }
        return dateCache;
    }

    void drawFrame(Canvas cv) {
        // v0.7 BATTERY MANNERS: self-play modes (start-screen intro, map
        // attract, demo) step their WORLD (AI + physics) at ~30fps, and
        // after ~10 minutes of CONTINUOUS self-play ease to ~15fps with
        // halved particles (lowFx). Any touch / player mode resets the
        // clock (selfPlayT zeroes below whenever we are not self-playing).
        //
        // v0.95 FLICKER FIX (Jeff's phone test of v0.9): the v0.7 gate used
        // to skip the ENTIRE frame — invalidate() + return before drawing —
        // so while the start-screen teaser ran, half (later three quarters)
        // of the display's frames were never drawn at all, and the
        // compositor alternated presented frames with stale/cleared
        // buffers: the visible start-screen flicker. The gate now throttles
        // ONLY the world step (stepWorld/stepDt below); EVERY display frame
        // runs the full draw path — one consistent pipeline, backgrounds
        // always painted, fades applied as overlay alpha on top of a
        // complete frame. No draw path for any screen can emit a blank or
        // intermediate frame.
        long nowMs0 = System.currentTimeMillis();
        float frameDt = lastNs == 0 ? 0.016f : Math.min(0.05f, (System.nanoTime() - lastNs) / 1e9f);
        {
            boolean selfPlay = (screen == S_LOAD && introActive) || (screen == S_LEVEL && aiMode != 0);
            if (selfPlay) selfPlayT += Math.min(0.1f, Math.max(0f, (nowMs0 - lastTickMs) / 1000f));
            else selfPlayT = 0f;
            lastTickMs = nowMs0;
            lowFx = selfPlay && selfPlayT > 600f;
            stepWorld = true;
            if (selfPlay) {
                long capMs = (lowFx || powerSave) ? 66 : 33;   // v0.99: power-save mode takes the deep-idle tier immediately
                if (nowMs0 - lastStepMs < capMs) stepWorld = false;
                else { lastStepMs = nowMs0; stepDtAcc += frameDt; stepDt = Math.min(stepDtAcc, 0.05f); stepDtAcc = 0f; }
            }
            if (!stepWorld) stepDtAcc += frameDt;   // bank the elapsed time for the next step
        }
        musicTick();
        todTick();   // v0.8: time-of-day phase (cached ~30s)
        ringerTick();   // v0.95: ringer-respect gate (cached ~5s)
        powerTick();   // v0.99: power-save poll (cached ~5s)
        long now = System.nanoTime();
        float dt = frameDt;
        lastNs = now;
        time += dt;
        battClock -= dt;
        if (battClock <= 0) { battClock = 5f; readBattery(); }
        // v0.99: the toast counts down in REAL elapsed time — behind a
        // throttled (1 Hz) frozen modal the frame dt is clamped, and a
        // toast must still expire on schedule. In normal 60fps flow the
        // real dt equals the frame dt, so behaviour is unchanged.
        {
            float realDt = lastDrawMs == 0 ? dt : Math.min(2.5f, Math.max(0f, (nowMs0 - lastDrawMs) / 1000f));
            lastDrawMs = nowMs0;
            if (toastT > 0) toastT -= realDt;
        }
        // v0.99: overlay bookkeeping for the frozen-modal throttle, and
        // the ~5s in-level session snapshot (cheap apply(), never commit).
        {
            int sig = overlaySig();
            if (sig != lastOverlaySig) { lastOverlaySig = sig; overlayChangeMs = nowMs0; }
            if (screen == S_LEVEL && aiMode == 0 && !autoCard && nowMs0 - lastSessionSaveMs > 5000) {   // v2.0 (§4.6): no session writes while the AUTO results card is up either
                lastSessionSaveMs = nowMs0;
                saveSession();
            }
        }
        // v0.95 LONG-PRESS: a finger simply HELD on an app (menu cell or
        // in-level cloud) for 500ms opens its action sheet — no scroll, no
        // drag. Fires here, in the frame loop, because a held finger
        // produces no further touch events to piggyback on.
        if (lpPointerDown && !lpFired && lpApp != null && sheetApp == null && !onboardActive
                && !dragged && System.currentTimeMillis() - lpDownMs >= 500) {
            lpFired = true;
            openAppSheet(lpApp, lpFrom, -1);
        }
        // v0.98: a finger HELD on a map node for ~450ms opens its radial
        // app wheel (same frame-loop pattern as the app long-press above).
        if (mapLpDown && !mapLpFired && !dragged && screen == S_MAP && !wheelOpen
                && System.currentTimeMillis() - mapLpDownMs >= 450) {
            mapLpFired = true;
            openWheel(mapLpNode);
        }

        if (screen == S_LOAD) {
            updateStart(dt);
            drawStart(cv);
        } else if (screen == S_MAP) {
            drawMap(cv);
            // v0.5 ATTRACT: ~25s idle on the map and the game starts playing
            // itself — the home-screen-background behaviour. Any touch ends it.
            if (aiMode == 0 && !appsOpen && !settingsOpen && !notifOpen && !togglesOpen && !wheelOpen && setAttract && System.currentTimeMillis() - lastTouchMs > 25000) {
                startDemo(teaserBegin(), 3);   // v0.6.1: attract joins the teaser rotation (finale first)
            }
        } else if (screen == S_LEVEL) {
            // v0.6: opening All Apps from a level PAUSES the level behind the
            // menu (it still renders, dimmed under the SELECT panel).
            // v0.7: the intro card, pause menu, settings and the clear panel
            // freeze play the same way (the level timer lives in updateLevel,
            // so it pauses in menus too, as specced).
            boolean frozen = appsOpen || paused || settingsOpen || cardActive || clearPanel || togglesOpen
                    || sheetApp != null || hiddenOpen || autoCard;   // v0.95: the new menus freeze play too (v2.0: + the AUTO results card)
            if (!frozen) {
                // v0.95: player runs step every frame; self-play steps only
                // on gate frames (but still DRAWS every frame — see header).
                if (aiMode == 0) updateLevel(dt);
                else if (stepWorld) {
                    // v2.0 (§4.4): AUTO at 2x runs two physics substeps of
                    // dt/2 — never dt*2, which would tunnel at the fall cap.
                    if (aiMode == AI_AUTO && autoSpeed == 2) { updateLevel(stepDt / 2f); updateLevel(stepDt / 2f); }
                    else updateLevel(stepDt);
                }
            }
            if (cardActive) { cardT -= dt; if (cardT <= 0 && !cardBlocked()) cardActive = false; }   // v0.9: a blocked card waits for the right hero
            if (clearPanel) clearT += dt;
            // v0.6.1: attract switches teaser levels every ~60s too (a clear or
            // 3 fails inside updateLevel may already have advanced it).
            if (aiMode == 3 && !appsOpen) {
                if (teaserVeil > 0) teaserVeil = Math.max(0f, teaserVeil - dt / 0.8f);
                if (stepWorld) teaserT += stepDt;
                if (teaserT >= 60f) advanceDemo();
            }
            drawLevel(cv);
        } else if (screen == S_EDIT) {
            updateAmbient(dt, startX, startY);
            drawEditor(cv);
        }
        if (appsOpen) {
            // menu scroll momentum lives here now (updateLevel no longer runs
            // it while the menu is up); drawApps clamps to the real max.
            appScroll += appScrollVel;
            appScrollVel *= 0.90f;
            if (appScroll < 0) appScroll = 0;
            drawApps(cv);
        }
        if (settingsOpen) drawSettings(cv);
        if (notifOpen) {   // v0.8: notifications panel (scroll momentum like the apps menu)
            notifScroll += notifScrollVel;
            notifScrollVel *= 0.90f;
            if (notifScroll < 0) notifScroll = 0;
            drawNotifPanel(cv);
        }
        if (togglesOpen) drawToggles(cv);   // v0.8 quick toggles on top of everything
        if (sheetApp != null) drawAppSheet(cv);   // v0.95: app-actions sheet above its opener
        if (hiddenOpen) drawHiddenPanel(cv);      // v0.95: hidden-apps manager
        if (helpOpen) {   // v2.1: HELP hub (scroll momentum like the notifications panel)
            helpScroll += helpScrollVel;
            helpScrollVel *= 0.90f;
            if (helpScroll < 0) helpScroll = 0;
            drawHelp(cv);
        }
        if (onboardActive) drawOnboarding(cv);    // v0.95: first-run cards, topmost
        syncWidget();   // v0.8: keep the hosted widget's visibility in step
        if (toast != null && toastT > 0 && screen != S_LOAD) drawToast(cv);   // v0.6: no toasts over the start screen / intro
        // v0.99: NO invalidate() here — the onDraw wrapper schedules the
        // next frame (visibility + frozen-modal rules live there now).
    }

    // ================= v0.99 SAFE MODE =================
    // Deliberately the dumbest code in the app: one dedicated Paint, flat
    // rects, drawText. It shares NOTHING with the game's draw helpers, so
    // whatever killed the game cannot kill this screen.
    final Paint safePaint = new Paint();

    /** Which surface a failure is blamed on, derived from live state at
     *  catch time. "apps" matters: if the apps-menu path crashed, Safe
     *  Mode's ALL APPS button will not reopen that path. */
    String crashSurface() {
        if (onboardActive) return "onboard";
        if (sheetApp != null) return "sheet";
        if (hiddenOpen) return "hidden";
        if (togglesOpen) return "toggles";
        if (notifOpen) return "notif";
        if (settingsOpen) return "settings";
        if (appsOpen) return "apps";
        if (wheelOpen) return "wheel";
        if (gearOpen) return "gear";
        if (helpOpen) return "help";   // v2.1
        if (castOpen) return "cast";
        if (screen == S_LEVEL) return (paused || clearPanel || cardActive) ? "levelmenu" : "level";
        if (screen == S_EDIT) return "editor";
        if (screen == S_MAP) return "map";
        return "start";
    }

    /** A caught failure in the draw or touch path: record the strike
     *  (nothing sensitive — a count, a class name, a timestamp) and land
     *  in Safe Mode for the rest of the session. Every step guarded: the
     *  guard itself must never throw. */
    void onGameCrash(Throwable t) {
        String surface = "game";
        try { surface = crashSurface(); } catch (Throwable ignored) {}
        try {
            safeStrikes++;
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("crash_strikes", safeStrikes);
            ed.putInt("crash_count", prefs.getInt("crash_count", 0) + 1);
            try { ed.putString("crash_last_class", t == null ? "?" : t.getClass().getName()); } catch (Throwable ignored) {}
            ed.putLong("crash_last_ms", System.currentTimeMillis());
            ed.apply();
        } catch (Throwable ignored) {}
        enterSafeMode(surface);
    }

    /** Close every overlay, stop self-play, hide the hosted widget, and
     *  flip to the safe screen. Reachable with zero game state. Also the
     *  target of the Settings lab row (surface "lab"). */
    void enterSafeMode(String surface) {
        lastCrashSurface = surface == null ? "" : surface;
        safeMode = true;
        try {
            appsOpen = false; settingsOpen = false; paused = false; togglesOpen = false;
            notifOpen = false; hiddenOpen = false; wheelOpen = false; castOpen = false; gearOpen = false; helpOpen = false;
            onboardActive = false; sheetApp = null; clearPanel = false; cardActive = false;
            aiMode = 0; introActive = false; dragSlider = -1;
            try { host.hideSearchInput(); } catch (Throwable ignored) {}
            try { host.setWidgetShown(false); widgetShownSent = false; } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        invalidate();
    }

    void drawSafeMode(Canvas cv) {
        Paint sp = safePaint;
        sp.setAntiAlias(true);
        sp.setTypeface(Typeface.DEFAULT_BOLD);
        cv.drawColor(0xFF101018);
        float cx = W / 2f;
        sp.setTextAlign(Paint.Align.CENTER);
        sp.setColor(0xFFFFFFFF);
        sp.setTextSize(H * 0.105f);
        cv.drawText(clockText(), cx, H * 0.20f, sp);
        sp.setColor(0xFF9FD8FF);
        sp.setTextSize(H * 0.034f);
        cv.drawText(dateText(), cx, H * 0.265f, sp);
        sp.setColor(0xFFFF9F9F);
        sp.setTextSize(H * 0.026f);
        cv.drawText("Safe mode - the game hit a problem.", cx, H * 0.325f, sp);
        // the four dock slots, big and tappable
        float slot = Math.min(W * 0.20f, H * 0.15f);
        float gap = W * 0.04f;
        float x0 = (W - (slot * 4 + gap * 3)) / 2f, y0 = H * 0.39f;
        String[] roleNames = {"PHONE", "MESSAGES", "CAMERA", "BROWSER"};
        for (int i = 0; i < 4; i++) {
            float x = x0 + i * (slot + gap);
            safeDockRects[i].set(x, y0, x + slot, y0 + slot);
            sp.setColor(0xFF232A3A); sp.setStyle(Paint.Style.FILL);
            cv.drawRect(safeDockRects[i], sp);
            AppEntry a = safeDockApp(i);
            if (a != null && a.icon != null) {
                tmpRf.set(x + slot * 0.20f, y0 + slot * 0.10f, x + slot * 0.80f, y0 + slot * 0.70f);
                cv.drawBitmap(a.icon, null, tmpRf, null);
            }
            sp.setColor(0xFFFFFFFF);
            sp.setTextSize(H * 0.023f);
            String lbl = a != null && a.label != null ? a.label : roleNames[i];
            if (lbl.length() > 9) lbl = lbl.substring(0, 9);
            cv.drawText(lbl, x + slot / 2f, y0 + slot * 0.92f, sp);
        }
        // buttons
        float bw = W * 0.74f, bh = H * 0.075f, bx = (W - bw) / 2f, by = H * 0.64f;
        safeAppsRect.set(bx, by, bx + bw, by + bh);
        drawSafeButton(cv, safeAppsRect, 0xFF2FA84F, "ALL APPS");
        safeRestartRect.set(bx, by + bh + H * 0.028f, bx + bw, by + bh * 2 + H * 0.028f);
        drawSafeButton(cv, safeRestartRect, 0xFF2EC4B6, "RESTART GAME");
        sp.setTextAlign(Paint.Align.LEFT);
    }

    void drawSafeButton(Canvas cv, RectF r, int col, String label) {
        Paint sp = safePaint;
        sp.setColor(col); sp.setStyle(Paint.Style.FILL);
        cv.drawRect(r, sp);
        sp.setColor(0xFFFFFFFF); sp.setTextAlign(Paint.Align.CENTER);
        sp.setTextSize(r.height() * 0.40f);
        cv.drawText(label, r.centerX(), r.centerY() + r.height() * 0.14f, sp);
    }

    AppEntry safeDockApp(int i) {
        try { return dockApp(i); } catch (Throwable t) { return null; }
    }

    /** Safe-mode dock launch: the resolved dock entry if there is one,
     *  else the system role default (dialer / messaging / camera / web). */
    void safeDockLaunch(int i) {
        try {
            if (dockPkg[i] != null) { host.launchApp(dockPkg[i], dockCls[i]); return; }
        } catch (Throwable ignored) {}
        try {
            switch (i) {
                case 0: host.launchIntent(new Intent(Intent.ACTION_DIAL)); break;
                case 1: { Intent m = new Intent(Intent.ACTION_MAIN); m.addCategory(Intent.CATEGORY_APP_MESSAGING); host.launchIntent(m); break; }
                case 2: host.launchIntent(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)); break;
                default: host.launchIntent(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://example.com"))); break;
            }
        } catch (Throwable ignored) {}
    }

    /** ALL APPS in Safe Mode: reopen the game's menu ONLY when the strike
     *  did not come from the menu path and strikes are low. Otherwise try
     *  the system home/drawer intent — and if that resolves to us (or to
     *  nothing), stay put: a dead button beats a crash loop. */
    void safeAppsTap() {
        boolean menuTrusted = !"apps".equals(lastCrashSurface) && safeStrikes < 3;
        if (menuTrusted) {
            safeMode = false;
            screen = S_LOAD; loadT = 0f; startReady = true; introActive = false; aiMode = 0;
            appsOpen = true; appScroll = 0; appScrollVel = 0;
            invalidate();
            return;
        }
        try {
            Intent di = new Intent(Intent.ACTION_MAIN);
            di.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo ri = host.getPackageManager().resolveActivity(di, 0);
            if (ri != null && ri.activityInfo != null
                    && !host.getPackageName().equals(ri.activityInfo.packageName)) {
                host.launchIntent(di);
            }
        } catch (Throwable ignored) {}
    }

    /** RESTART GAME: clear Safe Mode + the strike/crash records and go
     *  back to the start screen, fresh. */
    void safeRestart() {
        safeMode = false;
        safeStrikes = 0;
        try { prefs.edit().putInt("crash_strikes", 0).putLong("crash_last_ms", 0).apply(); }
        catch (Throwable ignored) {}
        screen = S_LOAD; loadT = 0f; startReady = false; introActive = false; aiMode = 0;
        appsOpen = false; paused = false;
        invalidate();
    }

    void touchSafeMode(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_UP) return;
        float x = e.getX(), y = e.getY();
        for (int i = 0; i < 4; i++)
            if (safeDockRects[i].contains(x, y)) { safeDockLaunch(i); return; }
        if (safeAppsRect.contains(x, y)) { safeAppsTap(); return; }
        if (safeRestartRect.contains(x, y)) { safeRestart(); return; }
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
        // v0.98: decorative layer clouds drift slowly in their own space
        for (float[] dc : deco) {
            dc[0] += dc[3] * dt;
            float span = layerSpan(LAYER_F[(int) dc[4]]) + 16f;
            if (dc[0] > span - 4f) dc[0] -= span;
        }
        ambClock -= dt;
        if (ambClock <= 0 && amb.size() < 42) {
            ambClock = 0.22f;
            Particle pt = obtainParticle();   // v0.99 audit: pooled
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
            if (pt.life <= 0 || pt.y < 4 || pt.y > rows + 1) { amb.remove(i); recycleParticle(pt); }
        }
        // moving platforms (position is a pure function of time; delta carries the hero)
        for (Plat pl : plats) {
            if (pl.dyn == 1 || pl.dyn == 2) {
                // v1.1: the Gear Pit bridge runs on its own accumulated clock —
                // 1x normally, 1.5x in Meltdown (BOSS_DESIGN §2). The clock is
                // continuous, so the speed change never teleports the plat.
                float mt = time;
                if (pl.bossBridge) {
                    if (pl.mt < 0) pl.mt = time;
                    pl.mt += dt * ((boss.present && boss.active && !boss.dead && bossPhase() >= 3) ? 1.5f : 1f);
                    mt = pl.mt;
                }
                float off = (ping01(mt * 0.14f + pl.phase) - 0.5f) * 12f;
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
            if (pt.life <= 0) { parts.remove(i); recycleParticle(pt); }
        }
    }

    /** Enemy movement/abilities. heroPresent=false in the editor (no stomping/hurting). */
    void updateEnemy(Enemy e, float dt, float refHx, float refHy, boolean heroPresent) {
        if (e.bubbleT > 0) e.bubbleT -= dt;
        if (e.state == 5) return;
        if (e.state == 7) return;     // carried overhead by the hero: frozen
        if (e.state == 8) {           // defeated: flips up and falls off screen
            e.deadVy += 95f * dt;
            e.deadDy += e.deadVy * dt;
            if (e.deadDy > rows + 6) e.state = 5;
            return;
        }
        if (e.state == 1) {           // still shell: obeys gravity (v0.5.1), wake timer (~12s), then pops out
            if (!enemyGravity(e, dt)) return;
            e.stateT -= dt;
            if (e.stateT <= 0) {
                e.state = 0; e.bubble = "!"; e.bubbleT = 0.7f;
                if (e.kind == EK_WINGED) { e.airborne = false; e.vy = 0f; }   // takes off again from where the shell landed
            }
            return;
        }
        if (e.state == 2) {           // shell slide: NO edge avoidance (v0.5.1) — it rolls
            e.x += e.dir * e.slideV * dt;   // off edges, falls, and lands on a lower
            if ((int) (time * 10) % 2 == 0) spawnDust(e.x + 2, e.surfY);   // surface if there is one
            // bounce off solid blocks
            for (Solid s : solids) {
                if (e.surfY > s.y - 1.2f && e.surfY < s.y + 3.6f && e.x + 4.4f > s.x && e.x < s.x + 3f) {
                    e.dir = e.x + 2.2f < s.x + 1.5f ? -1 : 1;
                    e.x = e.dir < 0 ? s.x - 4.5f : s.x + 3.1f;
                    spawnDust(e.x + 2, e.surfY);
                }
            }
            // bounce off the level walls
            if (e.x < 1 || e.x > worldW - 5) { e.dir *= -1; e.x = Math.max(1, Math.min(worldW - 5, e.x)); }
            // v0.5.1 vertical: grounded while a floor holds; airborne it keeps
            // its slide speed and falls (lip 1.6 lets it catch the far lip of a
            // narrow pit); gone only when it falls below the world (hero's rule)
            float cx = e.x + 2.2f;
            if (e.airborne) {
                float prevFeet = e.surfY;
                e.vy = Math.min(40f, e.vy + 62f * dt);
                e.surfY += e.vy * dt;
                float f = enemyFloorAt(cx, prevFeet, 1.6f);
                if (f < 1e8f && e.surfY >= f) { e.surfY = f; enemyLand(e); }
                else if (e.surfY > rows + 2) {
                    e.state = 5;
                    for (int i = 0; i < 5; i++) spawnSpark(cx, rows, 0xFF6FF5E0);
                }
            } else {
                float f = enemyFloorAt(cx, e.surfY, 0.6f);
                if (f > 1e8f || f > e.surfY + 1.2f) { e.airborne = true; e.vy = 0f; }
                else if (f != e.surfY || efPlat != e.ridePlat) { e.surfY = f; enemyLand(e); }
            }
            return;
        }
        if (e.state == 4) {           // downed (bot rebooting / winged beaten): gravity still applies
            if (!enemyGravity(e, dt)) return;
            e.stateT -= dt;
            if (e.stateT <= 0) e.state = 0;
            return;
        }
        if (e.kind == EK_WINGED && e.state == 0) {
            // Winged flies: no gravity, no edges — patrol preference bounds only.
            e.x += e.dir * e.speed * dt;
            e.legPh += dt * e.speed * 2.4f;
            if (e.x <= e.minX) { e.x = e.minX; e.dir = 1; }
            if (e.x >= e.maxX) { e.x = e.maxX; e.dir = -1; }
            return;
        }
        if (e.kind == EK_BOT && e.state == 3) {       // paused, spikes out: stands, but gravity still applies
            if (!enemyGravity(e, dt)) return;
            e.stateT -= dt;
            if (e.stateT <= 0) { e.state = 0; e.stateT = 2.2f; }
            return;
        }
        if (e.kind == EK_HOPPER) { hopperUpdate(e, dt); return; }
        // ----- v0.5.1: settle underfoot before any walking -----
        if (!enemyGravity(e, dt)) return;
        if (e.airborne) return;          // falling straight down this frame; patrol resumes on landing
        if (e.kind == EK_BOT) {
            e.stateT -= dt;              // walking; timer runs down to the next pause
            if (e.stateT <= 0) { e.state = 3; e.stateT = 1.3f; return; }
        }
        // active movement per kind
        float sp = e.speed;
        boolean dashing = false;
        if (e.kind == EK_CHARGER) {
            e.subT -= dt;
            float dxH = refHx - (e.x + 2.2f);
            boolean near = Math.abs(dxH) < 11 && Math.abs(refHy - e.surfY) < 3.2f;
            if (e.state == 0 && near && e.subT <= -1.1f) { e.state = 6; e.subT = 0.75f; e.dir = dxH >= 0 ? 1 : -1; e.bubble = "!"; e.bubbleT = 0.5f; }
            if (e.state == 6) {       // dashing (state 6 = charger dash)
                sp = e.speed * 3.6f;
                dashing = true;
                if (e.subT <= 0) { e.state = 0; e.subT = 0f; dashing = false; }
            } else {
                sp = near ? e.speed * 0.55f : 0f;   // idles until the hero comes close
            }
        }
        // ----- v0.5.1 live patrol bounds: preference ∩ the surface underfoot -----
        float effMin = Math.max(e.minX, e.sL), effMax = Math.min(e.maxX, e.sR - 4.4f);
        if (effMax < effMin) { effMin = e.sL; effMax = Math.max(e.sL, e.sR - 4.4f); }
        // ----- v0.5.1 edge probe: never voluntarily step where the floor drops -----
        float probeX = e.x + (e.dir > 0 ? 4.4f + 0.35f : -0.35f);
        float pf = enemyFloorAt(probeX, e.surfY, 0.6f);
        boolean edgeAhead = pf > 1e8f || pf > e.surfY + 2.6f;
        float nx = e.x + e.dir * sp * dt;
        boolean boundAhead = e.dir > 0 ? nx >= effMax : nx <= effMin;
        if (dashing && edgeAhead) {
            // chargers BRAKE at the edge: dash dies here, they turn and cool down
            e.state = 0; e.subT = 0.9f; e.dir *= -1;
            return;
        }
        if (edgeAhead || boundAhead) {
            if (boundAhead && !edgeAhead) e.x = e.dir > 0 ? effMax : effMin;
            e.dir *= -1;
            return;
        }
        e.x = nx;
        e.legPh += dt * sp * 2.4f;
    }

    /** v0.5.1 Hopper: hops under real gravity (hopY is its feet mid-hop) and
     *  CHOOSES each hop — the predicted landing must stay inside the live
     *  patrol bounds with a floor that does not drop away; if the hop ahead
     *  would land off the surface or in a pit it turns first, and if both
     *  ways are bad it hops straight up. A floor that vanishes under a
     *  grounded hopper starts a straight fall (hopVx = 0). */
    void hopperUpdate(Enemy e, float dt) {
        float cx = e.x + 2.2f;
        if (!e.hopAir) {
            float f = enemyFloorAt(cx, e.surfY, 0.6f);
            if (f > 1e8f || f > e.surfY + 1.2f) {   // floor vanished / dropped: fall straight
                e.hopAir = true; e.hopVy = 0f; e.hopVx = 0f; e.hopY = e.surfY; e.airborne = true;
            } else {
                if (f != e.surfY || efPlat != e.ridePlat) { e.surfY = f; enemyLand(e); e.hopY = f; }
                // choose the hop
                float effMin = Math.max(e.minX, e.sL), effMax = Math.min(e.maxX, e.sR - 4.4f);
                if (effMax < effMin) { effMin = e.sL; effMax = Math.max(e.sL, e.sR - 4.4f); }
                float hopDist = e.speed * (2f * 16.5f / 62f);   // airtime of a -16.5 hop at g=62
                e.hopVx = e.dir * e.speed;
                for (int tries = 0; tries < 2; tries++) {
                    float landX = e.x + e.dir * hopDist;
                    float lf = enemyFloorAt(landX + 2.2f, e.surfY, 0.6f);
                    boolean bad = lf > 1e8f || lf > e.surfY + 2.6f || landX < effMin - 0.01f || landX > effMax + 0.01f;
                    if (!bad) break;
                    if (tries == 0) { e.dir *= -1; e.hopVx = e.dir * e.speed; }
                    else e.hopVx = 0f;   // both ways bad: hop in place
                }
                e.hopVy = -16.5f; e.hopAir = true; e.airborne = true;
            }
        }
        if (e.hopAir) {
            float prevFeet = e.hopY;
            e.hopVy = Math.min(40f, e.hopVy + 62f * dt);
            e.hopY += e.hopVy * dt;
            e.x += e.hopVx * dt;
            e.legPh += dt * 6f;
            float f = enemyFloorAt(e.x + 2.2f, prevFeet, 0.6f);
            if (f < 1e8f && e.hopY >= f) {
                e.hopY = f; e.surfY = f; e.hopAir = false; e.hopVy = 0f; e.hopVx = 0f;
                enemyLand(e);
            } else if (e.hopY > rows + 2) {
                e.state = 5;
                for (int i = 0; i < 5; i++) spawnSpark(e.x + 2.2f, rows, 0xFF6FF5E0);
            }
        }
    }

    // ---------- v0.5.1 enemy floor / gravity ----------
    float efL = 0f, efR = 0f; Plat efPlat = null;   // scratch set by enemyFloorAt

    /** The floor under point cx for an enemy whose feet were at prevFeet:
     *  the highest surface (smallest y) whose top is not more than `lip`
     *  above prevFeet — the hero's own rule (ground segments, platforms
     *  incl. movers/conveyors/stair steps, solids; springs are hero-only).
     *  Sets efL/efR (the surface's span) and efPlat. 1e9 when nothing is there. */
    float enemyFloorAt(float cx, float prevFeet, float lip) {
        float floor = 1e9f; efL = 0f; efR = 0f; efPlat = null;
        if (overGround(cx)) {
            floor = groundY;
            for (float[] sg : groundSegs) if (cx >= sg[0] - 0.4f && cx <= sg[1] + 0.4f) { efL = sg[0]; efR = sg[1]; break; }
        }
        for (Plat pl : plats) {
            if (pl.broken) continue;   // v0.9: pounded-through cracks hold nobody
            if (cx > pl.x - 1 && cx < pl.x + pl.w + 1 && pl.y >= prevFeet - lip && pl.y < floor) {
                floor = pl.y; efL = pl.x; efR = pl.x + pl.w; efPlat = pl;
            }
        }
        for (float[] r : climbRects) {   // v0.9: enemies can stand on climb-wall tops too
            if (cx > r[0] - 1 && cx < r[2] + 1 && r[1] >= prevFeet - lip && r[1] < floor) {
                floor = r[1]; efL = r[0]; efR = r[2]; efPlat = null;
            }
        }
        for (Solid s : solids) {
            if (cx > s.x - 1 && cx < s.x + 4 && s.y >= prevFeet - lip && s.y < floor) {
                floor = s.y; efL = s.x; efR = s.x + 3; efPlat = null;
            }
        }
        return floor;
    }

    /** Adopt the surface enemyFloorAt just found: patrol span + mover to ride. */
    void enemyLand(Enemy e) {
        e.airborne = false; e.vy = 0f;
        e.sL = efL; e.sR = efR; e.ridePlat = efPlat;
        if (e.kind == EK_HOPPER) e.hopY = e.surfY;
    }

    /** One frame of vertical physics for a ground enemy / still shell:
     *  ride a moving platform, fall under gravity (cap 40) when airborne,
     *  land and re-derive patrol bounds on the new surface, and become
     *  airborne when the floor underfoot vanishes or drops away. Returns
     *  false when the enemy fell out of the world (state set to 5, poof). */
    boolean enemyGravity(Enemy e, float dt) {
        float cx = e.x + 2.2f;
        if (!e.airborne && e.ridePlat != null && (e.ridePlat.dyn == 1 || e.ridePlat.dyn == 2)) {
            e.x += e.ridePlat.prevDx; e.surfY += e.ridePlat.prevDy;   // carried, like the hero
            cx = e.x + 2.2f;
        }
        if (e.airborne) {
            float prevFeet = e.surfY;
            e.vy = Math.min(40f, e.vy + 62f * dt);
            e.surfY += e.vy * dt;
            float f = enemyFloorAt(cx, prevFeet, 0.6f);
            if (f < 1e8f && e.surfY >= f) { e.surfY = f; enemyLand(e); }
            else if (e.surfY > rows + 2) {
                e.state = 5;
                for (int i = 0; i < 5; i++) spawnSpark(cx, rows, 0xFF6FF5E0);
                return false;
            }
        } else {
            float f = enemyFloorAt(cx, e.surfY, 0.6f);
            if (f > 1e8f || f > e.surfY + 1.2f) { e.airborne = true; e.vy = 0f; }   // floor vanished / dropped away
            else if (f != e.surfY || efPlat != e.ridePlat || efL != e.sL || efR != e.sR) { e.surfY = f; enemyLand(e); }
        }
        return true;
    }

    void updateLevel(float dt) {
        // v1.3: a door transition freezes the world for the 0.45s fade —
        // the swap happens at full black (drawLevel draws the veil).
        if (doorFade > 0f) { doorFade -= dt; if (doorFade <= 0f) doorTransition(); return; }
        // v1.6: a tube ride freezes the world for the 0.8s veil — the swap
        // happens at its midpoint (the peak), so the hero sinks in here
        // and rises out THERE.
        if (tubeFade > 0f) {
            tubeFade -= dt;
            if (!tubeSwapped && tubeFade <= 0.4f) { tubeSwap(); tubeSwapped = true; }
            if (tubeFade <= 0f) pendingTube = null;
            return;
        }
        if (tubeCdT > 0f) tubeCdT -= dt;   // v1.6: the post-arrival ▲ cooldown
        // v1.6 (§5.2): warp discovery — stand at a world tube's mouth and
        // that END is found forever (a pref per end); the map draws the
        // link from either found end.
        if (aiMode == 0 && !testMode) for (TubeR t : tubes) {
            if (!t.world || t.found) continue;
            if (Math.abs(hx + 1.3f - (t.x + 1.5f)) < 2f && Math.abs(hy - t.y) < 3f) {
                t.found = true;
                prefs.edit().putBoolean("warp_" + t.link + "_" + t.end, true).apply();
                showToast("WARP LINK FOUND!");
                sfx(Snd.POWER);
            }
        }
        // v1.1 hit-stop (BOSS_DESIGN §6.2): a boss hit freezes the WORLD for
        // 0.09s. The gate sits on steps only — every frame still draws in
        // full (the v0.95 rule), so this reads as weight, never flicker.
        if (bossHitStopT > 0f) { bossHitStopT -= dt; return; }
        if (aiMode != 0) aiThink(dt);          // v0.5: the AI drives the same pad inputs
        if (bossShakeT > 0f) bossShakeT -= dt;
        if (bossBannerT > 0f) bossBannerT -= dt;
        if (bossDarkFlashT > 0f) bossDarkFlashT -= dt;   // v1.4: the discharge flash decays
        // v0.7: the run timer + Level 1 hint progress (player runs only;
        // updateLevel is skipped while menus/card/panel are up, so the
        // timer pauses in menus exactly as specced)
        if (aiMode == 0 && !testMode && !levelDone) { levelTime += dt; updateHints(dt); }
        // shell kill-chain pitch resets once no shell is sliding
        if (shellCombo != 0) {
            boolean sliding = false;
            for (Enemy e : enemies) if (e.state == 2) { sliding = true; break; }
            if (!sliding) shellCombo = 0;
        }
        updateAmbient(dt, hx, hy);
        if (invT > 0) invT -= dt;
        if (gearBumpT > 0) gearBumpT -= dt;   // v1.2: gear-gate plaque throttle
        if (spawnFxT > 0) spawnFxT -= dt;
        // v1.5 animation clocks (presentation only — physics never reads them)
        if (flipT > 0) flipT -= dt;
        if (squashT > 0) squashT -= dt;
        if (dashHoldT > 0) dashHoldT -= dt;
        hoverActive = false;   // re-earned below if the jets burn this step
        if (!hOnGround && hvy > 2f) fallT += dt; else fallT = 0f;   // fall pose: vy > 2 sustained 60ms (WIRING §3)
        // ----- v0.5 power-up timers -----
        if (starT > 0) {
            starT -= dt;
            // v0.6 polish: the spark trail cycles a rainbow instead of plain gold
            final int[] rainbow = {0xFFFF5252, 0xFFFF9F1C, 0xFFFFD23F, 0xFF46C93C, 0xFF2EC4B6, 0xFF7A5AE0};
            if ((int) (time * 9) % 3 == 0) spawnSpark(hx + (float) (Math.random() - 0.5) * 3f, hy - (float) Math.random() * 4.5f, rainbow[(int) (time * 9) % rainbow.length]);
            if (starT <= 0 && carrying == null) showToast("STAR SPARK GONE");
        }
        if (bigT > 0) bigT -= dt;
        // ----- gamepad-driven run -----
        float want = 0f;
        if (padL) want -= 1f;
        if (padR) want += 1f;
        float MAXV = starT > 0 ? 18.5f : 16f;   // Star Spark: slight speed boost
        if (heroChar == CH_NOVA) MAXV *= 1.12f;   // v0.9: Captain Nova is quicker
        // v1.2 G5 DRIFT FEATHER: while falling, the air-speed cap rises to
        // the Star Spark value (18.5) — air steering is kinder mid-glide.
        // Grounded feel is untouched (this branch is airborne-falling only).
        if (gearOn(G_FEATHER) && !hOnGround && hvy > 0f) MAXV = Math.max(MAXV, 18.5f);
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
        // v0.9 VEX DASH: while the dash timer runs, velocity is the dash
        if (dashT > 0) {
            dashT -= dt;
            hvx = dashDir * 30f;
            if (dashT <= 0) { dashHoldT = 0.08f; if (hOnGround) dashCdT = 0.6f; }   // v1.5: the pose holds 80ms past the dash (WIRING §3); ground-dash cooldown unchanged
        }
        // v1.6 §2.3 WIND: Galehawk's gusts push the HERO (never shells or
        // enemies) at 9 cells/s^2, past the run cap — riding a gust is a
        // tool (16 + 9 = 25). Gearbeard's guard anchors him outright; the
        // mast's lee shelters a grounded hero. (The design's calm
        // under-deck lane is the lee here — the deck is one flat lane.)
        if (boss.present && boss.cfg == BOSS_GALE && boss.active && !boss.dead && boss.windForce != 0f && !inRoom && dashT <= 0) {
            boolean sheltered = guardOn();
            if (!sheltered && hOnGround && boss.mastX > -100f) {
                float lee0 = boss.windForce > 0 ? boss.mastX + 3f : boss.mastX - 4.5f;
                float lee1 = boss.windForce > 0 ? boss.mastX + 7.5f : boss.mastX;
                if (hx + 1.3f >= lee0 && hx + 1.3f <= lee1) sheltered = true;
            }
            if (!sheltered && hy <= groundY + 0.5f) {
                hvx += boss.windForce * dt;
                hvx = Math.max(-25f, Math.min(25f, hvx));
            }
        }
        hx += hvx * dt;
        if (hx < 1.5f) { hx = 1.5f; hvx = Math.max(0, hvx); }
        if (inRoom) {   // v1.3: inside a room the strip walls are the bounds (§3.2)
            if (hx < roomX0 + 0.5f) { hx = roomX0 + 0.5f; hvx = Math.max(0, hvx); }
            if (hx > roomX0 + 51.5f) { hx = roomX0 + 51.5f; hvx = Math.min(0, hvx); }
        } else if (hx > worldW - 2.5f) { hx = worldW - 2.5f; hvx = Math.min(0, hvx); }
        // v1.5 ANIMATION (WIRING §3/§5): the run cycle is tied to DISTANCE —
        // one 6-frame cycle per 3.6 cells travelled, the effective frame
        // duration clamped to [1/24s, 1/6s] so feet match the ground at
        // every speed. Contact frames (run1/run5) strike dust exactly on
        // the footfall; a hard reversal is the SKID state, with heel dust.
        // Presentation only: nothing above or below reads any of this.
        skidding = hOnGround && want != 0 && Math.abs(hvx) > 4f
                && Math.signum(want) != Math.signum(hvx);
        if (skidding) {
            skidDustT -= dt;
            if (skidDustT <= 0) { skidDustT = 0.06f; spawnDust(hx - Math.signum(hvx) * 1.4f, hy); }
        } else if (hOnGround && Math.abs(hvx) > 0.6f) {
            float adv = Math.abs(hvx) * dt * 6f / 3.6f;
            adv = Math.max(dt * 6f, Math.min(dt * 24f, adv));   // frame-duration clamp
            runPhase += adv;
            int ri = ((int) runPhase) % 6;
            if (ri != runIdxPrev) {
                if ((ri == 0 || ri == 4) && Math.abs(hvx) > 3f) {   // run1 / run5: the footstrikes
                    if (heroChar == CH_BOLT) spawnSpark(hx, hy - 0.1f, 0xFFFF9F1C);   // metal feet: a spark, not dust
                    else {
                        spawnDust(hx - Math.signum(hvx) * 0.8f, hy);
                        if (heroChar == CH_GEAR) spawnDust(hx + Math.signum(hvx) * 0.6f, hy);   // the elder lands heavier: a second puff
                    }
                }
                runIdxPrev = ri;
            }
        } else runIdxPrev = -1;
        // ----- jumping: buffering + coyote -----
        jumpAge += dt;
        if (jumpBufT > 0) jumpBufT -= dt;
        if (dashCdT > 0) dashCdT -= dt;   // v0.9 Vex dash cooldown
        if (hOnGround) {   // v0.9: touching ground refills every ability
            coyoteT = 0.12f; djUsed = false; airDashUsed = false; hoverT = HOVER_MAX;
        } else if (coyoteT > 0) coyoteT -= dt;   // v0.4.1: coyote 0.10 -> 0.12
        if (jumpBufT > 0 && (hOnGround || coyoteT > 0)) {
            jumpBufT = 0; coyoteT = 0;
            hvy = gearOn(G_SOLES) ? -28.6f : -27f;   // v1.2 G1 SPRING SOLES: +6% jump velocity, one number in one place
            hOnGround = false; jumpCutDone = false; jumpAge = 0f;
            sfx(Snd.JUMP); hintJumpDone = true;   // v0.7
            for (int i = 0; i < 4; i++) spawnDust(hx + (i - 1.5f) * 0.5f, hy);
        } else if (jumpBufT > 0 && heroChar == CH_PAX && !djUsed && !hOnGround && !climbing) {
            // v0.9 PAX DOUBLE JUMP: 85% power, but the flutter-kick trades
            // horizontal speed for height (hvx x 0.55) — a height tool:
            // ~11.6 cells high, ~17 cells long (single jump: 6.75 / ~14.8).
            jumpBufT = 0; djUsed = true;
            flipT = 0.28f;   // v1.5: Nando's tuck shows from the kick to the apex (WIRING §3)
            hvy = -23f; hvx *= 0.55f; jumpCutDone = false; jumpAge = 0f;
            sfx(Snd.JUMP); buzz(25);
            for (int i = 0; i < 6; i++) spawnSpark(hx + (i - 2.5f) * 0.6f, hy - 0.4f, 0xFF7FE9FF);
        }
        // Variable height — BUT v0.4.1: never cut in the first 0.09s of the
        // jump. A quick tap can deliver ACTION_DOWN+UP between two frames, so
        // jumpHeld is already false on the jump's first frame; cutting then
        // clamped the rise -27 -> -10 in the same frame (~0.8-cell hop) and
        // jumping felt broken. The guard guarantees a real minimum hop.
        if (!jumpHeld && !jumpCutDone && jumpAge > 0.09f && hvy < -10f) { hvy = -10f; jumpCutDone = true; }
        // v0.9 GEARBEARD: ▼ in the air turns the fall into a GROUND POUND
        if (heroChar == CH_GEAR && padD && !hOnGround && !climbing) pounding = true;
        if (pounding && !hOnGround) hvy = Math.max(hvy, 44f);
        else if ((padD || padBDown) && !hOnGround) hvy = Math.max(hvy, 34f);                   // fast-fall / dive (D-pad down or B)
        // v0.9 NOVA: wall-climb state (enter / wall-jump / climb move)
        updateClimbState(want);
        prevHy = hy;
        if (climbing && jumpBufT > 0) {   // wall jump away from the face
            jumpBufT = 0; climbing = false;
            hvy = -24f; hvx = -climbDir * 13f; hFace = climbDir < 0;
            jumpCutDone = false; jumpAge = 0f;
            sfx(Snd.JUMP);
        }
        if (climbing) {
            hvy = 0;
            hx = climbFaceX - climbDir * 1.35f; hvx = 0;   // pinned to the face
            if (want == -climbDir) { climbing = false; hvx = -climbDir * 4f; }   // press away: step off
            else {
                hy += (padD ? 9f : -7f) * dt;   // ▼ slides down; anything else climbs
                if (hy <= climbTop + 1.1f) {   // mount the top
                    hy = climbTop; hx += climbDir * 2.2f; climbing = false; hOnGround = true;
                } else if (hy >= climbBot) { hy = climbBot; climbing = false; }
            }
        } else if (dashT > 0) {
            hvy = 0;   // the dash holds its line: gravity suspended
        } else {
            hvy += (hvy < 0 ? 54f : 74f) * dt;   // v0.4.1 split gravity: gentler rise (54), snappier fall (74)
            // v1.2 G5 DRIFT FEATHER: falls cap at glide speed 30 (from 48).
            // The pound/dive above set hvy directly BEFORE this clamp and
            // pounding skips the cap — a ground pound stays a pound.
            float fallCap = (gearOn(G_FEATHER) && !pounding) ? 30f : 48f;
            if (hvy > fallCap) hvy = fallCap;    // max fall 46 -> 48
        }
        hy += hvy * dt;
        // v0.9 BOLT HOVER JETS: while falling with JUMP held, the fall caps
        // at 6 cells/s until the meter (2.2s, refilled on landing) runs out
        if (heroChar == CH_BOLT && !hOnGround && !climbing && jumpHeld && hvy > 6f && hoverT > 0f) {
            hy = prevHy + 6f * dt;
            hvy = 6f;
            hoverActive = true;   // v1.5: the hover sprite (flames included) draws this step
            hoverT -= dt;
            if ((int) (time * 14) % 2 == 0) spawnSpark(hx + (Math.random() < 0.5 ? -0.9f : 0.9f), hy + 0.3f, 0xFFFF9F1C);
        }
        // v0.5 stomp-fix capture: the impact velocity + previous feet position,
        // sampled BEFORE the floor resolution below can zero hvy on landing.
        fallVy = hvy; fallPrevFeet = prevHy;
        float floor = overGround(hx) ? groundY : 1e9f; Plat floorPlat = null; Spring floorSpring = null;
        for (Plat pl : plats) {
            if (pl.broken) continue;   // v0.9: a pounded-through crack is gone
            if (hx > pl.x - 1 && hx < pl.x + pl.w + 1 && pl.y >= prevHy - 0.6f && pl.y < floor) { floor = pl.y; floorPlat = pl; }
        }
        for (float[] r : climbRects) {   // v0.9: climb-wall tops are floors too
            if (hx > r[0] - 1 && hx < r[2] + 1 && r[1] >= prevHy - 0.6f && r[1] < floor) { floor = r[1]; floorPlat = null; }
        }
        for (float[] r : gearRects) {   // v1.2: a closed gear gate's top is a floor too
            if (!gearGateSolid(r)) continue;
            if (hx > r[0] - 1 && hx < r[2] + 1 && r[1] >= prevHy - 0.6f && r[1] < floor) { floor = r[1]; floorPlat = null; }
        }
        for (Spring s : springs) {
            float top = s.y - 1f;
            if (hx > s.x - 0.8f && hx < s.x + 3.8f && top >= prevHy - 0.6f && top < floor) { floor = top; floorPlat = null; floorSpring = s; }
        }
        for (Solid s : solids) {
            if (hx > s.x - 1 && hx < s.x + 4 && s.y >= prevHy - 0.6f && s.y < floor) { floor = s.y; floorPlat = null; }
        }
        if (hy >= floor) {
            if (floorPlat != null && floorPlat.cracked && pounding && !floorPlat.broken) {
                // v0.9 POUND-THROUGH: the cracked panel gives way — no landing
                floorPlat.broken = true;
                pounding = false;
                hOnGround = false; standPlat = null; hvy = 6f;
                sfx(Snd.BUMP); buzz(70);
                for (int i = 0; i < 10; i++) spawnSpark(hx + (i - 4.5f) * 0.7f, floor, 0xFFA56B47);
                showToast("CRACKED THROUGH!");
                // v1.6 (§5.3): a veiled warp tube under the panel is revealed
                for (TubeR t : tubes) if (t.veiled && t.x + 3f > floorPlat.x && t.x < floorPlat.x + floorPlat.w) {
                    t.veiled = false;
                    showToast("A WARP TUBE!");
                    sfx(Snd.POWER);
                }
            } else if (floorSpring != null && hvy > 4) {
                // SPRING: bounce high, no landing
                hvy = -42f; hy = floor; hOnGround = false; floorSpring.anim = 1f;
                sfx(Snd.SPRING);   // v0.7 boing
                for (int i = 0; i < 6; i++) spawnSpark(hx + (i - 2.5f) * 0.6f, floor - 1, 0xFF7CFC98);
            } else {
                if (!hOnGround && hvy > 18) for (int i = 0; i < 5; i++) spawnDust(hx + (i - 2) * 0.5f, floor);
                if (!hOnGround && fallVy > 8f) squashT = 0.09f;   // v1.5: landing squash (WIRING §5.1) — fallVy is the pre-resolution impact speed
                if (pounding) {   // v0.9: a pound that lands on honest ground
                    pounding = false;
                    sfx(Snd.BUMP); buzz(50);
                    for (int i = 0; i < 8; i++) spawnDust(hx + (i - 3.5f) * 0.6f, floor);
                }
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
            for (float[] r : climbRects) {   // v0.9: climb-wall undersides bump too
                if (hx > r[0] - 1.2f && hx < r[2] + 1.2f && headY <= r[3] && headY > r[3] - 1.5f) { hvy = 3f; }
            }
            for (float[] r : gearRects) {   // v1.2: gate undersides bump too
                if (!gearGateSolid(r)) continue;
                if (hx > r[0] - 1.2f && hx < r[2] + 1.2f && headY <= r[3] && headY > r[3] - 1.5f) { hvy = 3f; }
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
        // v0.9: climb-wall columns push out the same way (skipped while
        // climbing — the climber is pinned to the face on purpose)
        if (!climbing) for (float[] r : climbRects) {
            if (hy > r[1] + 0.4f && hy - 4.4f < r[3] && hx > r[0] - 1.3f && hx < r[2] + 1.3f) {
                float pushL = hx - (r[0] - 1.3f), pushR = (r[2] + 1.3f) - hx;
                if (pushL < pushR) { hx = r[0] - 1.3f; hvx = Math.min(0, hvx); }
                else { hx = r[2] + 1.3f; hvx = Math.max(0, hvx); }
            }
        }
        // v1.2: gear gates push out the same way; bumping a CLOSED gate
        // names its price (§1.3) — throttled so it reads as a plaque, not
        // spam. Open gates (owned / TEST / AI) never collide at all.
        if (!climbing) for (float[] r : gearRects) {
            if (!gearGateSolid(r)) continue;
            if (hy > r[1] + 0.4f && hy - 4.4f < r[3] && hx > r[0] - 1.3f && hx < r[2] + 1.3f) {
                float pushL = hx - (r[0] - 1.3f), pushR = (r[2] + 1.3f) - hx;
                if (pushL < pushR) { hx = r[0] - 1.3f; hvx = Math.min(0, hvx); }
                else { hx = r[2] + 1.3f; hvx = Math.max(0, hvx); }
                if (gearBumpT <= 0f) {
                    showToast("NEEDS: " + GEAR_NAMES[(int) r[4]]);
                    sfx(Snd.BUMP); gearBumpT = 1.2f;
                }
            }
        }
        hx = inRoom ? Math.max(roomX0 + 0.5f, Math.min(roomX0 + 51.5f, hx))
                : Math.max(1.5f, Math.min(worldW - 2.5f, hx));   // v1.3: room strip bounds (§3.2)
        // ----- v0.4: track the last safe ground spot; falling into a pit costs a heart -----
        if (hOnGround && standPlat == null && overGround(hx)) {
            safeClock += dt;
            if (safeClock >= 0.5f) { lastSafeX = hx; lastSafeY = groundY; safeClock = 0f; }
        } else safeClock = 0f;
        if (hy > rows + 2) { pitFall(); return; }
        // ----- camera follows the hero (snaps instantly after a respawn) -----
        // v1.3: in a room the camera pins to the strip (a room is exactly
        // one screen wide, §3.2); on the course it follows as before.
        float camTarget = inRoom ? roomX0 : Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        // v1.1 (BOSS_DESIGN §1.2): while the fight is live the camera is
        // clamped to the pit — gate entrance at the left edge to the flag at
        // the right — so no phase of the fight ever scrolls away.
        if (!inRoom && boss.present && boss.active && !boss.dead && hx > boss.gateX - 6f)
            camTarget = Math.max(boss.gateX - 4f, Math.min(boss.wallX + 6f - COLS, camTarget));
        camX += (camTarget - camX) * Math.min(1f, dt * 7f);
        if (worldW <= COLS && !inRoom) camX = 0f;
        // ----- v0.5: sliding shells defeat the enemies they roll through -----
        shellVsEnemies();
        // ----- blocks anim, coins, hazards, enemies -----
        for (CoinP cp : coinPs) {
            if (cp.got) continue;
            if (cp.burstT > 0f) cp.burstT -= dt;   // v1.2: the fountain's magnet-exempt window
            // v1.2 G0 MAGNET COIL: a loose coin within 3.5 cells of the
            // hero's centre accelerates toward it (40 cells/s^2, capped at
            // 18 cells/s), flying straight — no gravity while magnet-driven.
            // Fountain coins are exempt for their first 0.35s (burstT).
            // v1.3: the 5-shard tier (Shard Magnet, §4.2) is the weaker
            // 2.0-cell version of the same pull; the Coil overrides it.
            boolean homing = false;
            float magR = gearOn(G_MAGNET) ? 3.5f : shardTier(5) ? 2.0f : 0f;
            if (magR > 0f && cp.burstT <= 0f) {
                float dx = hx - cp.x, dy = (hy - 2.2f) - cp.y;
                float d2 = dx * dx + dy * dy;
                if (d2 < magR * magR && d2 > 0.0001f) {
                    float dd = (float) Math.sqrt(d2);
                    cp.vx += dx / dd * 40f * dt; cp.vy += dy / dd * 40f * dt;
                    float sp = (float) Math.sqrt(cp.vx * cp.vx + cp.vy * cp.vy);
                    if (sp > 18f) { cp.vx *= 18f / sp; cp.vy *= 18f / sp; }
                    homing = true; cp.mag = true;
                }
            }
            if (homing) { cp.x += cp.vx * dt; cp.y += cp.vy * dt; }
            else if (cp.mag) { cp.mag = false; cp.vx = 0f; cp.vy = 0f; }   // released outside the radius: settles as a static coin
            // v1.1: the defeat fountain's coins fly, then land and sit as
            // normal pickups. Static coins (vx == vy == 0) are untouched.
            else if (cp.vx != 0f || cp.vy != 0f) {
                cp.x += cp.vx * dt; cp.vy += 62f * dt; cp.y += cp.vy * dt;
                if (cp.y >= groundY - 1.4f) { cp.y = groundY - 1.4f; cp.vx = 0f; cp.vy = 0f; }
            }
            if (Math.abs(hx - cp.x) < 1.7f && hy > cp.y - 3.4f && hy < cp.y + 1.6f) {
                cp.got = true; addCoins(1); spawnCoinPop(cp.x, cp.y - 1.4f); sfx(Snd.COIN);
            }
        }
        // ----- v0.5 power-up pickups -----
        for (Power pw : powers) {
            if (pw.got || Math.abs(hx - pw.x) > 1.9f || hy < pw.y - 4.6f || hy > pw.y + 1.6f) continue;
            pw.got = true;
            hintPowerDone = true;   // v0.7: any pickup retires the TRY IT hint
            if (pw.kind == PW_STAR) {
                starT = shardTier(15) ? 12f : 8f;   // v1.3: Shard Spark tier (§4.2)
                sfx(Snd.POWER); buzz(60);
                showToast("STAR SPARK! INVINCIBLE!");
                for (int i = 0; i < 10; i++) spawnSpark(pw.x, pw.y - 1.6f, 0xFFFFD23F);
            } else if (pw.kind == PW_HEART) {
                sfx(Snd.HEART); buzz(60);   // v0.7: 1-up style jingle + pulse
                if (hearts < 5) { hearts++; showToast("+1 HEART!"); }
                else { addCoins(5); showToast("HEART FULL - +5 COINS"); }
                for (int i = 0; i < 8; i++) spawnSpark(pw.x, pw.y - 1.6f, 0xFFE63946);
            } else {
                bigT = 20f;
                sfx(Snd.POWER); buzz(60);
                showToast("POWER BERRY! BIG NANDO!");
                for (int i = 0; i < 10; i++) spawnSpark(pw.x, pw.y - 1.6f, 0xFFFF7A1C);
            }
        }
        updateRooms(dt);   // v1.3: shard pickups, chest bumps, arena waves, ▲ prompts
        checkHazards();
        checkFlare();   // v1.6 (§2.4): the Forgemaster's floor flare
        checkEnemyContacts();
        // ----- v0.9 KING GEAR (Level 20, seeded layout only) -----
        if (boss.present && !boss.dead) { bossTriggerCheck(); updateBoss(dt); checkBossContact(); }
        updateBossShots(dt);
        updateWaves(dt);
        // ----- goal flag (v1.1: gear-sealed while the king lives; v1.3:
        // rooms are beyond the flag — a room visit can never clear) -----
        if (!levelDone && !inRoom && Math.abs(hx - (flagX + 1f)) < 1.9f && Math.abs(hy - flagY) < 1.4f
                && (!boss.present || boss.dead)) {
            levelDone = true; doneT = 0f;
            addCoins(10);
            if (shardTier(20)) addCoins(25);   // v1.3: Shard Crown clear bonus (§4.2)
            sfx(Snd.FANFARE);   // v0.7
            buzzWave(new long[]{0, 50, 80, 50, 80, 90}, new int[]{0, 180, 0, 180, 0, 220});   // 3-pulse celebration
            if (aiMode == 0 && !testMode) {
                // v0.7 STAR RATING: 1 for the clear, +1 for a near-clean run
                // (<= 1 heart lost, pit falls included), +1 for beating par.
                clearStars = 1 + (heartsLost <= 1 ? 1 : 0) + (levelTime <= effParTime() ? 1 : 0);   // v1.3: par pinned to the course (§3.2); v1.9: effParTime keeps that pin inside its fallback, the meta par (§3.9) overrides
                clearBest = false;
                if (!levelIsCustom) {
                    if (clearStars > bestStars(curLevel)) {
                        prefs.edit().putInt("stars_" + curLevel, clearStars).apply();
                        clearBest = true;
                    }
                }
                if (curLevel == 0 && !taught1) {
                    taught1 = true;
                    prefs.edit().putBoolean("taught1", true).apply();
                }
                clearArmed = true;   // panel follows the sparkle beat (see below)
            }
            if (!testMode) {
                int nl = curLevel + 2;
                if (nl > unlocked && nl <= 20) { unlocked = nl; prefs.edit().putInt("unlocked", unlocked).apply(); }
            }
            for (int i = 0; i < 26; i++) spawnSpark(flagX, flagY - 6 - (i % 5), 0xFFFFD23F);
            showToast(aiMode == 1 ? "AUTO CLEAR!" : testMode ? "TEST CLEAR! +10 COINS" : "LEVEL CLEAR! +10 COINS");
        }
        if (levelDone) {
            doneT += dt;
            if (clearArmed && doneT >= 1.0f) { clearPanel = true; clearArmed = false; clearT = 0f; }
            else if (!clearPanel && doneT > 1.8f) {
                levelDone = false;
                if (autoCard) { /* v2.0: the campaign already ended over this clear (time cap) — the results card owns the screen */ }
                else if (aiMode == AI_INTRO) advanceIntro();                  // v0.6.1 teaser: clear advances the rotation
                else if (aiMode == AI_AUTO) autoLevelClear();           // v2.0 (§4.3): campaign clear — tally, next level in order
                else if (aiMode == 2 || aiMode == 3) advanceDemo();      // demo/attract: rotate on
                else if (aiMode == 1) { aiMode = 0; testMode = false; if (verifyAiRun) verifyAiLine = "THE AI CLEARED IT IN " + (aiFails + 1) + (aiFails == 0 ? " TRY" : " TRIES"); enterEditor(editLevel); }  // watch: back to builder (v1.9: VERIFY's RUN THE AI reports its tries)
                else if (testMode) { testMode = false; enterEditor(editLevel); }
                else screen = S_MAP;
            }
        }
        // (v0.6: apps-menu scroll momentum moved to onDraw — it is the single
        // owner now that opening the menu pauses the level.)
    }

    float hLegPh = 0f;
    void hLegPhRun(float dt) { hLegPh += dt * (4f + Math.abs(hvx) * 0.75f); }

    void pressJump() {
        jumpBufT = 0.15f;   // v0.4.1 polish: buffer 0.12 -> 0.15
        jumpHeld = true;
    }
    void releaseJump() { jumpHeld = false; }

    // ================= v0.9 ABILITIES =================
    /** A climbable face the hero is pressed against, or null. Faces: climb-wall
     *  columns, solid blocks, Nexus blocks. Returns {top, bottom, faceX}. */
    float[] climbFaceAt(int dir) {
        float sideX = hx + dir * 1.35f;
        for (float[] r : climbRects) {
            float fx = dir > 0 ? r[0] : r[2];
            if (Math.abs(sideX - fx) < 0.65f && hy > r[1] + 0.4f && hy - 4.6f < r[3]) return new float[]{r[1], r[3], fx};
        }
        for (Solid s : solids) {
            if (s.noClimb) continue;   // v1.1: the gear-sealed flag wall has no handholds
            float fx = dir > 0 ? s.x : s.x + 3f;
            if (Math.abs(sideX - fx) < 0.65f && hy > s.y + 0.4f && hy - 4.6f < s.y + 3f) return new float[]{s.y, s.y + 3f, fx};
        }
        for (Block b : blocks) {
            float fx = dir > 0 ? b.x : b.x + 3f;
            if (Math.abs(sideX - fx) < 0.65f && hy > b.y + 0.4f && hy - 4.6f < b.y + 3f) return new float[]{b.y, b.y + 3f, fx};
        }
        return null;
    }
    /** NOVA climb entry: pressing toward a face (grounded or airborne) grabs it. */
    void updateClimbState(float want) {
        if (heroChar != CH_NOVA) { climbing = false; return; }
        if (climbing) return;   // exit conditions live in the climb move itself
        if (want == 0 || dashT > 0) return;
        int dir = want > 0 ? 1 : -1;
        float[] f = climbFaceAt(dir);
        if (f != null) {
            climbing = true; climbDir = dir;
            climbTop = f[0]; climbBot = f[1]; climbFaceX = f[2];
            hOnGround = false; hvy = 0; standPlat = null;
        }
    }
    /** VEX dash: 0.25s at 30 cells/s in the facing (or held) direction,
     *  gravity suspended, enemies passed through. One air dash per jump;
     *  ground dashes cool down for 0.6s. */
    void startDash() {
        if (dashT > 0 || dashCdT > 0) return;
        if (!hOnGround && airDashUsed) return;
        dashT = 0.25f;
        dashDir = (padL && !padR) ? -1 : (padR && !padL) ? 1 : (hFace ? 1 : -1);
        if (!hOnGround) airDashUsed = true;
        climbing = false;
        hFace = dashDir > 0;
        sfx(Snd.TAP); buzz(30);
        for (int i = 0; i < 5; i++) spawnSpark(hx, hy - 2.2f, 0xFF7FE9FF);
    }
    /** The B button, one shared implementation for touch and the AI:
     *  a shell in reach claims the press (pick up / throw); for Vex the
     *  press is the AIR DASH; for everyone else B is the dive/fast-fall. */
    boolean pressB() {
        if (tryShellB()) return true;
        if (heroChar == CH_VEX) { startDash(); return true; }
        padBDown = true;
        return false;
    }
    /** Enemy CONTACT damage with Gearbeard's SHELL GUARD applied: holding
     *  ▼ on the ground blocks it outright (hazards and pits still hurt —
     *  they call heroHurt directly). */
    void contactHurt(float fromX, Enemy e) {
        if (guardOn()) {
            sfx(Snd.BUMP); buzz(30);
            if (e != null) { e.bubble = "CLANG!"; e.bubbleT = 0.7f; }
            for (int i = 0; i < 4; i++) spawnSpark(hx, hy - 2.2f, 0xFFFFD23F);
            invT = Math.max(invT, 0.35f);
            return;
        }
        heroHurt(fromX);
    }

    /** True when cell-x is over a solid ground segment (not a pit). */
    boolean overGround(float x) {
        for (float[] sg : groundSegs) if (x >= sg[0] - 0.4f && x <= sg[1] + 0.4f) return true;
        return false;
    }

    /** Fell into a pit: lose a heart, respawn at the last safe ground spot with
     *  brief invincibility and a camera snap. 0 hearts = full level restart. */
    /** v1.3: camera snap that respects the room strip (§3.2). */
    float snapCamX() { return inRoom ? roomX0 : Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f)); }

    void pitFall() {
        // v1.2 G7 SECOND-STAR ANCHOR: one free pit rescue per run — the
        // fall never costs a heart and never touches the star bookkeeping.
        // NEVER inside a boss arena: bossCheckpoint is set at the gate
        // slam and cleared by every buildRuntime, so it marks the arena.
        if (gearOn(G_ANCHOR) && !anchorUsed && !bossCheckpoint) {
            anchorUsed = true;
            sfx(Snd.POWER); buzz(120);
            dropCarriedShell(lastSafeX, lastSafeY);
            for (int i = 0; i < 10; i++) spawnSpark(lastSafeX, lastSafeY - 2.4f, 0xFFB388FF);
            showToast("SECOND-STAR ANCHOR!");
            hx = lastSafeX; hy = lastSafeY; prevHy = hy;
            hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
            invT = 1.5f; spawnFxT = 0.9f;
            camX = snapCamX();
            clearPad();
            return;
        }
        hearts--;
        heartsLost++;   // v0.7: pit falls count against the clean-run star
        if (aiMode == AI_AUTO) autoDeathsN++;   // v2.0 (§4.5): the campaign counts every heart lost
        sfx(Snd.PIT);
        buzz(150);      // v0.7: long falling pulse (suppressed in self-play by buzz())
        dropCarriedShell(lastSafeX, lastSafeY);
        if (aiMode != 0) {   // v0.5 AI learning: remember this pit, count the fail
            aiFails++;
            for (float[] sg : groundSegs) {
                if (lastSafeX >= sg[0] - 0.5f && lastSafeX <= sg[1] + 0.5f) { aiDeathPits.add(sg[1]); break; }
            }
        }
        for (int i = 0; i < 8; i++) spawnSpark(lastSafeX, lastSafeY - 2.4f, 0xFFE63946);
        if (hearts <= 0) {
            showToast("DOWN THE PIT! TRY AGAIN");
            hearts = runStartHearts();   // v1.2 G3 (gearOn keeps AI/test at 3)
            if (aiMode == AI_AUTO) { autoAttemptFail(); return; }                        // v2.0 (§4.3): a wipeout burns the attempt
            if (aiMode == AI_INTRO) advanceIntro();                                      // v0.6.1 teaser: wipeout advances the rotation
            else if (testMode && aiMode < 2) buildCustomRuntime(edObjs, curLevel, edWorldW);   // editor TEST/WATCH
            else if (bossCheckpointRespawn()) { /* v1.1 §5: back to the gate, boss reset */ }
            else buildForPlay(curLevel);
            return;
        }
        showToast("OUCH! " + hearts + (hearts == 1 ? " HEART" : " HEARTS") + " LEFT");
        hx = lastSafeX; hy = lastSafeY; prevHy = hy;
        hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
        invT = 1.5f; spawnFxT = 0.9f;
        camX = snapCamX();
        clearPad();
    }

    /** v1.1 (BOSS_DESIGN §5): death after the gate slams restarts AT THE
     *  GATE — hearts already refilled by the caller, the boss reset to
     *  dormant (his HP never persists), run state untouched. The learning
     *  aids wait OUTSIDE the gate: a Heart Capsule from the 2nd death, a
     *  Power Berry too from the 3rd; both stop once he dies (the checkpoint
     *  clears with the rebuild that follows his fall... and with any build).
     *  AI / teaser / editor runs never take this branch. */
    boolean bossCheckpointRespawn() {
        if (!bossCheckpoint || aiMode != 0 || testMode) return false;
        bossDeaths++;
        buildForPlay(curLevel);
        hx = boss.gateX - 4f; hy = groundY; prevHy = hy;
        hvx = 0; hvy = 0; hOnGround = true; standPlat = null;
        lastSafeX = hx; lastSafeY = groundY;
        invT = 1.5f; spawnFxT = 0.9f;
        camX = Math.max(0, Math.min(Math.max(0, worldW - COLS), hx - COLS * 0.40f));
        clearPad();
        // v1.4 (§2.0): sub-boss kindness is one step stingier than the
        // finale's — the Heart Capsule lands on the THIRD death and no
        // Power Berry ever spawns. King Gear keeps his v1.1 ladder.
        int capAt = boss.cfg == 0 ? 2 : 3;
        if (bossDeaths >= capAt) {
            Power pw = new Power(); pw.kind = PW_HEART; pw.x = boss.gateX - 6f; pw.y = groundY - 1.2f; powers.add(pw);
        }
        if (boss.cfg == 0 && bossDeaths >= 3) {
            Power pw = new Power(); pw.kind = PW_BERRY; pw.x = boss.gateX - 9f; pw.y = groundY - 1.2f; powers.add(pw);
        }
        showToast("BACK TO THE GATE!");
        return true;
    }

    /** v1.2: hazard-class marker — set ONLY by heroHurtHaz for the
     *  duration of its call, so the Aegis check inside heroHurt can tell
     *  a hazard hit (absorbable) from contact damage (never absorbed).
     *  Single-threaded UI loop: no race. */
    boolean hurtHazClass = false;
    void heroHurtHaz(float fromX) { hurtHazClass = true; heroHurt(fromX); hurtHazClass = false; }
    void heroHurt(float fromX) {
        if (invT > 0 || levelDone) return;
        if (starT > 0) return;                       // Star Spark: untouchable
        dropCarriedShell(hx, hy);                    // damage drops a carried shell
        if (bigT > 0) {                              // Power Berry: shrink, no heart lost
            bigT = 0f;
            sfx(Snd.HURT); buzz(80);                 // v0.7 (a shrink is not a lost heart: no heartsLost++)
            invT = 1.2f;
            hvx = hx < fromX ? -8f : 8f;
            hvy = -11f; hOnGround = false;
            showToast("SHRUNK! BERRY GONE");
            for (int i = 0; i < 8; i++) spawnSpark(hx, hy - 2.4f, 0xFFFF7A1C);
            return;
        }
        // v1.2 G4 AEGIS PLATING: the first HAZARD-class hit of the run is
        // absorbed — no heart lost, no star damage (heartsLost untouched).
        // Contact damage NEVER routes through this branch: contactHurt
        // calls heroHurt with hurtHazClass == false. bigT shrink above
        // still wins first (berry before plate).
        if (hurtHazClass && gearOn(G_AEGIS) && aegisArmed) {
            aegisArmed = false;
            sfx(Snd.BUMP); buzz(90);
            invT = 1.2f;
            hvx = hx < fromX ? -11f : 11f;
            hvy = -13f; hOnGround = false;
            showToast("AEGIS PLATING!");
            for (int i = 0; i < 8; i++) spawnSpark(hx, hy - 2.4f, 0xFF7FB2E5);
            return;
        }
        hearts--;
        heartsLost++;   // v0.7 star bookkeeping
        if (aiMode == AI_AUTO) autoDeathsN++;   // v2.0 (§4.5): the campaign counts every heart lost
        sfx(Snd.HURT);
        buzzWave(new long[]{0, 60, 50, 60}, new int[]{0, 220, 0, 220});   // v0.7: double-pulse hurt
        if (aiMode != 0) aiHurtSpots.add(hx);        // v0.5 AI learning: remember the spot
        invT = 1.2f;
        hvx = hx < fromX ? -11f : 11f;
        hvy = -13f; hOnGround = false;
        for (int i = 0; i < 8; i++) spawnSpark(hx, hy - 2.4f, 0xFFE63946);
        if (hearts <= 0) {
            if (aiMode != 0) aiFails++;
            if (aiMode == AI_AUTO) { autoAttemptFail(); return; }   // v2.0 (§4.3): a wipeout burns the attempt
            showToast("OUCH! TRY AGAIN");
            hearts = runStartHearts();   // v1.2 G3 (gearOn keeps AI/test at 3)
            if (aiMode == AI_INTRO) advanceIntro();
            else if (testMode && aiMode < 2) buildCustomRuntime(edObjs, curLevel, edWorldW);
            else if (bossCheckpointRespawn()) { /* v1.1 §5: back to the gate, boss reset */ }
            else buildForPlay(curLevel);
        } else {
            showToast("OUCH! " + hearts + (hearts == 1 ? " HEART" : " HEARTS") + " LEFT");
        }
    }

    // ================= v0.5 AUTO-PLAY (AI DRIVER) =================
    /** The AI plays through the SAME inputs as the player: it sets padL/padR/
     *  padD and calls pressJump()/releaseJump(), so physics are identical and
     *  there is no cheating (no teleporting, no flying — the only "respawns"
     *  are the game's own pit-fall / hurt rules). It is a HEURISTIC controller
     *  re-evaluated ~10x/sec from live world state: run toward the flag, jump
     *  gaps with speed-based timing, board ferries, hop springs, climb stairs,
     *  stomp or leap enemies, and learn from its own failures within the run
     *  (recorded pit falls -> jump earlier; recorded hurt spots -> leap over
     *  instead of stomping). */
    void aiThink(float dt) {
        // v2.0 (§4.3): AUTO keeps its own books — the 45-minute cap ends
        // the campaign, and >= 8s without progress (the aiStuckT sampling
        // below) burns an attempt. The 3-fail rotation under this is for
        // WATCH / DEMO / INTRO only and must never fire for AUTO.
        if (aiMode == AI_AUTO) {
            if (System.currentTimeMillis() - autoStartMs >= AUTO_CAP_MS) {
                // a clear already in its celebration when the cap lands
                // still counts — the flag was touched first (§4.3)
                if (levelDone) autoLevelClear(); else endAuto(4);
                return;
            }
            if (aiStuckT >= 8f) { autoAttemptFail(); return; }
        }
        // fail limit: 3 failed attempts ends a WATCH, rotates a DEMO onward
        if (aiFails >= 3 && aiMode != AI_AUTO) {
            if (aiMode == 1) {
                aiMode = 0; testMode = false;
                if (verifyAiRun) verifyAiLine = "THE AI COULDN'T FINISH IT — IT GAVE UP AFTER 3 TRIES";
                showToast("AUTO STUCK - WATCH ENDED");
                enterEditor(editLevel);
            } else if (aiMode == AI_INTRO) {
                advanceIntro();           // v0.6.1 teaser: 3 fails advance the rotation
            } else {
                showToast("DEMO - MOVING ON");
                advanceDemo();
            }
            return;
        }
        aiThinkT -= dt;
        // stuck sampling runs every frame so the timers stay honest
        aiSampleT += dt;
        if (aiSampleT >= 0.5f) {
            aiSampleT = 0f;
            if (hOnGround && Math.abs(hx - aiLastX) < 0.4f && Math.abs(hy - aiLastY) < 0.4f) aiStuckT += 0.5f;
            else aiStuckT = 0f;
            aiLastX = hx; aiLastY = hy;
        }
        if (aiThinkT > 0) return;
        aiThinkT = 0.1f;
        aiDecide();
    }

    float[] segAt(float x) {
        for (float[] sg : groundSegs) if (x >= sg[0] - 0.3f && x <= sg[1] + 0.3f) return sg;
        return null;
    }
    float nextSegStart(float afterX) {
        float best = worldW;
        for (float[] sg : groundSegs) if (sg[0] > afterX + 0.3f && sg[0] < best) best = sg[0];
        return best;
    }
    boolean aiDiedAtPit(float pitStart) {
        for (float ps : aiDeathPits) if (Math.abs(ps - pitStart) < 1.5f) return true;
        return false;
    }
    boolean aiHurtNear(float x) {
        for (float hs : aiHurtSpots) if (Math.abs(hs - x) < 4.5f) return true;
        return false;
    }
    Plat platOverGap(float g0, float g1) {
        for (Plat pl : plats) {
            if (pl.ghost) continue;
            if (pl.x + pl.w > g0 - 0.5f && pl.x < g1 + 0.5f && pl.y > groundY - 6.8f && pl.y < groundY - 0.4f) return pl;
        }
        return null;
    }
    boolean landingClear(float x0, float x1) {
        if (!overGround((x0 + x1) / 2f)) return false;
        for (Enemy e : enemies) {
            if (e.state == 0 || e.state == 6) {
                float ef = e.feetY(time);
                if (ef > groundY - 2.5f && e.x + 4.4f > x0 && e.x < x1) return false;
            }
        }
        for (Haz hz : hazards) if (hz.kind == 0 && hz.x + hz.w > x0 && hz.x < x1 && hz.y > groundY - 1.5f) return false;
        return true;
    }
    /** v2.2-beta4: a mover (ferry / riser) overlapping the gap, including
     *  authored ferries that float BELOW the ground line (groundY + 3.5),
     *  outside platOverGap's window. */
    Plat aiFerryOverGap(float g0, float g1) {
        for (Plat pl : plats) {
            if ((pl.dyn == 1 || pl.dyn == 2) && pl.x + pl.w > g0 - 1f && pl.x < g1 + 1f && pl.y > groundY - 7f) return pl;
        }
        return null;
    }
    /** v2.2-beta4: the spring sitting on the hero's below-ground deck
     *  (the pound gate's lower route), ahead of the hero — or null. The
     *  deck routine in aiDecide brakes to a stop and hops onto it. */
    Spring aiDeckSpring() {
        if (standPlat == null || hy <= groundY + 0.6f) return null;
        for (Spring s : springs) {
            if (Math.abs(s.y - hy) < 0.6f && (s.x + 1.5f) - (hx + 1.3f) > 0f) return s;
        }
        return null;
    }

    /** The gate zone the hero is approaching or inside (ahead = lookahead). */
    Gate gateNear(float ahead) {
        for (Gate g : gates) if (hx > g.x0 - ahead && hx < g.x1) return g;
        return null;
    }
    // ================= v2.2-beta5 BOSS BRAIN =================
    // AUTO fights each boss by its own state machine — damage windows,
    // telegraphs and arena hazards read from the boss itself; the bosses
    // are NOT retuned. When no window is open the job is survival +
    // positioning (be where the next window finds him ready, shell in
    // hand for King Gear); when one opens, commit. The core language is
    // the engine's own: GOLD (closed) takes shells only, FLARED (st 3 /
    // st 6 / the slam hang) takes shells + stomps, DARK (st 7 / st 8)
    // takes nothing. The beta4 driver jump-spammed on the arena perch
    // over a stunned Brambleback — the perch surface sits above the
    // boss's contact band, so it landed zero hits and wiped; this brain
    // is footing-aware: above the band it walks off the edge and DROPS,
    // and from the floor it takes the LONG DIVE (a jump only stomps if
    // the x-overlap begins on the fall). Mirrored by BrainNew's
    // decide_boss in hidden_files/ai_sim.py; verify_ai.py proves the
    // port on full fights + scripted fixtures.
    boolean aiBossVineThreat(float x) {
        for (Haz hz : hazards)
            if (hz.kind == 4 && time - hz.phase < 3.2f && hz.x - 0.8f < x && x < hz.x + 2.8f) return true;
        return false;
    }
    Enemy aiBossFloorShell() {
        for (Enemy e : enemies) if (e.state == 1 && Math.abs(e.surfY - groundY) < 2f) return e;
        return null;
    }
    /** The walk-in kick as a direction: stage on the far side of the
     *  shell from the boss, then walk through it toward him. */
    int aiBossShellPlay(Enemy shell) {
        float bcx = boss.cx();
        float scx = shell.x + 2.2f;
        float standX = bcx < scx ? scx - 5.4f : scx + 5.4f;
        float d = standX - hx;
        if (Math.abs(d) > 1.3f) return d > 0 ? 1 : -1;
        return bcx > scx ? 1 : -1;
    }
    final boolean[] aiMoveTmp = new boolean[4];   // goR, goL, jump, full
    /** Steering to (tx, ty), written into aiMoveTmp: hops a solid that
     *  blocks the way (a full hop when the goal is well above), and
     *  jumps when the goal is overhead within reach. */
    void aiBossMoveToward(float tx, float ty) {
        boolean goR = false, goL = false, jump = false, full = true;
        float hcx = hx + 1.3f;
        float d = tx - hcx;
        if (Math.abs(d) > 1.2f) { goR = d > 0; goL = d < 0; }
        float front = hx + 1.2f;
        for (Solid sd : solids) {
            boolean blocked = (goR && sd.x - front > 0.2f && sd.x - front < 4.2f)
                    || (goL && (hx - 1.2f) - (sd.x + 3f) > 0.2f && (hx - 1.2f) - (sd.x + 3f) < 4.2f);
            if (blocked && hy > sd.y - 0.4f && hy - 4.4f < sd.y + 3f) {
                jump = true;
                full = ty < hy - 3.5f;
                break;
            }
        }
        if (ty < hy - 1.0f && Math.abs(d) < 3.0f) { jump = true; full = true; }
        aiMoveTmp[0] = goR; aiMoveTmp[1] = goL; aiMoveTmp[2] = jump; aiMoveTmp[3] = full;
    }
    /** The ready spot: ~9.5 cells from the boss on the side with room,
     *  clamped inside the arena; Brambleback's spot also steps off any
     *  live vine crack. */
    float aiBossReadyX() {
        float bcx = boss.cx();
        float roomL = bcx - boss.gateX, roomR = boss.wallX - bcx;
        float dist = boss.cfg == BOSS_KG ? 10f : 9.5f;
        float x = roomL >= roomR ? bcx - dist : bcx + dist;
        x = Math.max(boss.gateX + 3.5f, Math.min(boss.wallX - 5f, x));
        if (boss.cfg == BOSS_BRAMBLE && aiBossVineThreat(x)) {
            float[] cands = {x + 3.5f, x - 3.5f, x + 7f, x - 7f};
            for (float cand : cands) {
                if (cand > boss.gateX + 2f && cand < boss.wallX - 3f && !aiBossVineThreat(cand)) { x = cand; break; }
            }
        }
        return x;
    }
    /** v2.2-beta5 COLLECTING: is a loot ledge safe to visit? A ledge is
     *  worth a detour only if AUTO can get up, cross, and drop back
     *  without meeting anything it cannot handle: a static plat within
     *  a full jump's rise, solid ground under its middle AND past its
     *  far edge for the drop back, no enemy patrolling it, no spikes on
     *  it, no saw sweeping it. */
    boolean aiDetourSafe(Plat pl) {
        if (pl.dyn != 0 || pl.ghost || pl.cracked) return false;
        if (pl.y < hy - 6.6f) return false;        // beyond a full jump's rise
        if (pl.y > hy - 1.2f) return false;        // not a ledge above the route
        if (!overGround(pl.x + pl.w / 2f)) return false;
        if (!overGround(pl.x + pl.w + 1.0f)) return false;
        for (Enemy e : enemies) {
            if (e.state == 1 || e.state == 5 || e.state == 7 || e.state == 8) continue;   // a still shell is harmless
            float ef = e.feetY(time);
            if (Math.abs(ef - pl.y) < 1.6f && e.minX < pl.x + pl.w && e.maxX + 4.4f > pl.x) return false;
        }
        for (Haz hz : hazards) {
            if (hz.kind == 0 && Math.abs(hz.y - pl.y) <= 1.6f && hz.x + hz.w > pl.x && hz.x < pl.x + pl.w) return false;
            if (hz.kind == 2) {
                float scx = sawCenterX(hz);
                if (Math.abs((hz.y - 1.45f) - (pl.y - 2.2f)) < 3.0f && scx > pl.x - 3f && scx < pl.x + pl.w + 3f) return false;
            }
        }
        return true;
    }

    void aiBossDrive() {
        boolean goR = false, goL = false, jump = false, full = true, guard = false;
        boolean wait = false;          // deliberate wait: zeroes the stall clock
        float bcx = boss.cx();
        float hcx = hx + 1.3f;
        boolean coreOpen = boss.st == 3 || boss.st == 6 || (boss.st == 5 && boss.slamPh == 1);
        boolean aboveBand = hy < boss.top() + boss.yOff - 0.9f;   // over his contact band
        // ---------- airborne: steer the fall onto the open core / target ----------
        if (!hOnGround) {
            float tgt = -9999f;
            if (boss.invulnT > 0.4f) {
                // just hit him: clear out before he wakes — AWAY FROM
                // THE NEAREST WALL, over his body (bounce height is in
                // the safe band). Steering toward the gate stack gets
                // the bounce ejected OUT of the arena by its push-out.
                float goIn = (bcx - boss.arenaX0) <= (boss.arenaX1 - bcx) ? 1f : -1f;
                tgt = hcx + 8f * goIn;
                // the landing must clear his SPAN's contact fringe,
                // not just a fixed offset from wherever the stomp fell
                if (goIn > 0) tgt = Math.max(tgt, boss.x + boss.bodyW + 4.5f);
                else tgt = Math.min(tgt, boss.x - 4.5f);
                if (heroChar == CH_PAX && !djUsed && hvy > -3f) {
                    pressJump(); aiHoldFull = true;   // Nando's second jump rides the bounce clear
                }
            } else if (coreOpen) tgt = bcx;
            else if (aiBossStompX > -999f) tgt = aiBossStompX;
            else if (hvy > 0f) {
                // a foe directly in the fall path: land ON it, not beside it
                for (Enemy e : enemies) {
                    float ef = e.feetY(time);
                    if ((e.state == 0 || e.state == 6) && ef - hy > 0f && ef - hy < 7.5f
                            && Math.abs((e.x + 2.2f) - hcx) < 4.5f) { tgt = e.x + 2.2f; break; }
                }
                if (tgt <= -9999f) tgt = aiBossGoalX;
            } else if (aiBossGoalX > -999f) tgt = aiBossGoalX;
            if (hvy > 0f) {
                // a foe whose band is BESIDE the fall (its feet above
                // the hero's, e.g. the perch walker while he falls past
                // its ledge) can never be stomped from below — steer
                // the fall clear of it instead of drifting into it
                for (Enemy e : enemies) {
                    if (e.state == 0 || e.state == 6) {
                        float fd = (e.x + 2.2f) - hcx;
                        float ef = e.feetY(time);
                        if (ef - hy > -7f && ef - hy < -0.8f && Math.abs(fd) < 4f) {
                            tgt = hcx - (fd > 0 ? 6f : -6f); break;
                        }
                    }
                }
            }
            if (tgt > -999f) {
                float d = tgt - hcx;
                if (Math.abs(d) > 1.2f) { goR = d > 0; goL = d < 0; }
            }
            padL = goL; padR = goR && !goL; padD = false;
            if (aiHoldFull && hvy > 3f) releaseJump();
            return;
        }
        aiBossStompX = -9999f; aiBossGoalX = -9999f;
        if (boss.st != 1 && boss.st != 2) aiBossPerch = null;
        // ---------- survival: shockwaves (slam landings, the discharge) ----------
        for (Wave w : bossWaves) {
            float d = (hx + 1f) - w.x;
            float sgn = d == 0f ? 0f : (d > 0 ? 1f : -1f);
            if ((sgn == w.dir && Math.abs(d) < 3.2f) || Math.abs(d) < 1.2f) { jump = true; break; }
        }
        // ---------- survival: tossed gears / shards ----------
        boolean gearGuard = false;
        if (!jump) for (BossShot sh : bossShots) {
            float sx = sh.x, sy = sh.y, svy = sh.vy, svx = sh.vx, tLand = -1f, lx = sx;
            for (float t = 0.05f; t < 1.2f; t += 0.05f) {   // step the arc to the floor
                svy += 62f * 0.05f; sx += svx * 0.05f; sy += svy * 0.05f;
                if (sy >= groundY) { tLand = t; lx = sx; break; }
            }
            if (tLand > 0f && tLand <= 0.35f && Math.abs(lx - (hx + 1f)) < 3f) {
                if (heroChar == CH_GEAR && boss.st == 2) gearGuard = true;   // a jump would land in the charge lane: GUARD it
                else if (heroChar == CH_BOLT) { jump = true; full = false; }   // hover out of the spot
                else { float d = (hx + 1f) - lx; goR = d > 0; goL = d < 0; jump = Math.abs(d) < 1.2f; }
                break;
            }
        }
        if (gearGuard) { padL = false; padR = false; padD = true; return; }
        boolean moveSet = jump || goR || goL;
        // ---------- survival: the Forgemaster's flare — grates / perches only ----------
        if (!moveSet && boss.cfg == BOSS_FORGE && heroChar != CH_BOLT
                && (boss.flareT > 0f || boss.heatT > flareCycle() - 2f)) {
            forgeGrate(0, grateTmpA); forgeGrate(1, grateTmpB);
            boolean onGrate = (hcx >= grateTmpA[0] && hcx <= grateTmpA[1]) || (hcx >= grateTmpB[0] && hcx <= grateTmpB[1]);
            boolean onPerch = standPlat != null && standPlat.y < groundY - 1f;
            if (onGrate || onPerch) {
                goR = false; goL = false; wait = true; moveSet = true;
            } else {
                float cA = (grateTmpA[0] + grateTmpA[1]) / 2f, cB = (grateTmpB[0] + grateTmpB[1]) / 2f;
                float tx = Math.abs(cA - hcx) < Math.abs(cB - hcx) ? cA : cB;
                aiBossMoveToward(tx, groundY);
                goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                moveSet = true;
            }
        }
        // ---------- survival: his hop (Seed Hop / Gear Drop) rises INTO the hero ----------
        if (!moveSet && boss.st == 4) {
            // the hop is vertical — he lands where he stood — but his
            // body rises ~5.5 cells: a hero on the perch beside him can
            // be clipped at the apex. Clear his column.
            if (Math.abs(bcx - hcx) < boss.bodyW / 2f + 3.5f) {
                goR = hcx > bcx; goL = !goR; moveSet = true;
            }
        }
        // ---------- arena company: a patrolling foe on (or over) the hero ----------
        // Course enemies share the arenas (a walker patrols the right
        // perch in the Brambleback/Voltclaw arenas) — a brain that
        // ignores them gets walked into repeatedly, including mid-climb
        // to the shelter perch. Stomp what can be stomped, leap what
        // can't, never linger under a foe patrolling overhead. Hoisted
        // above the charge/telegraph blocks (a foe at the hero's height
        // is an immediate threat), but it yields to a close charge:
        // that evade is the bigger emergency.
        if (!moveSet && !(boss.st == 2 && boss.cfg != BOSS_GALE && Math.abs(bcx - hcx) < 11f && !aboveBand)
                && !(boss.cfg == BOSS_GALE && (boss.st == 1 || boss.st == 2))) {
            for (Enemy e : enemies) {
                if (e.state == 2) {
                    // a loose sliding shell ricocheting in the arena:
                    // hop its line or step off it — its side contact
                    // hurts. (During an open-core window it is either
                    // free damage or a later problem: never pre-empts.)
                    float d2 = (e.x + 2.2f) - hcx;
                    if (!coreOpen && Math.abs(e.surfY - hy) < 3.2f && Math.abs(d2) < 6f) {
                        if (Math.abs(d2) < 2.6f) { goR = hcx > e.x + 2.2f; goL = !goR; }
                        else {
                            aiBossGoalX = e.x + 11f;
                            goR = d2 > 0; goL = d2 < 0; jump = true; full = true;
                        }
                        moveSet = true; break;
                    }
                    continue;
                }
                if (e.state != 0 && e.state != 6) continue;
                float ef = e.feetY(time);
                float d = (e.x + 2.2f) - hcx;
                boolean risky = e.kind == EK_SPIKY || e.state == 6;
                if (Math.abs(ef - hy) <= 3.2f && Math.abs(d) < 6f) {
                    if (risky) {
                        if (Math.abs(d) < 2.6f) { goR = hcx > e.x + 2.2f; goL = !goR; }
                        else {
                            aiBossGoalX = e.x + 11f;
                            goR = d > 0; goL = d < 0; jump = true; full = true;
                        }
                    } else {
                        aiBossStompX = e.x + 2.2f;
                        if (Math.abs(d) > 2.2f) { goR = d > 0; goL = d < 0; }
                        if (Math.abs(d) < 5.5f) { jump = true; full = true; }
                    }
                    moveSet = true; break;
                }
                if (!risky && hy - 7.6f <= ef && ef < hy - 3.2f && Math.abs(d) < 8f
                        && ((coreOpen && (d > 0) == (bcx > hcx))
                            || (aiBossPerch != null && Math.abs(ef - aiBossPerch.y) < 1.6f))) {
                    // a foe patrolling the perch that shields the boss
                    // (or the perch targeted as charge shelter): clear
                    // it first — but ONLY from near its own level: a
                    // floor jump's feet never reach its stomp band
                    // (apex groundY-6.75 vs band top feetY-1.7), so
                    // jumping at it from the floor is a trap, not a stomp
                    if (hy < ef + 1.5f) {
                        aiBossStompX = e.x + 2.2f;
                        if (Math.abs(d) > 2.2f) { goR = d > 0; goL = d < 0; }
                        if (Math.abs(d) < 5.5f) { jump = true; full = true; }
                        moveSet = true; break;
                    }
                }
                if (hy - ef >= 0f && hy - ef <= 5f && Math.abs(d) < 5f && e.minX < hcx && hcx < e.maxX + 4.4f) {
                    goR = hcx > e.x + 2.2f; goL = !goR;   // step out from under it
                    moveSet = true; break;
                }
            }
        }
        // ---------- Galehawk telegraph / dive: predict the mast crossing ----------
        // His dive descends 30/s at 24/s across: yOff gains 1.25 per cell
        // of travel. Crossing the mast above -6.2 CRASHES him (the stomp
        // window); crossing below it is a flyover that decks just past
        // the mast — the mast +/- 4 bait stands exactly in that kill
        // lane. Crash coming: hold the far side. Anything else: run
        // UNDER him toward the mast while he is still high (safe while
        // yOff < -4.7).
        if (!moveSet && boss.cfg == BOSS_GALE && (boss.st == 1 || boss.st == 2) && hy > groundY - 1f) {
            float mastCx = boss.mastX + 1.5f;
            float heading = hcx > bcx ? 1f : -1f;
            boolean mastAhead = (mastCx - bcx) * heading > 0f;
            boolean crash = mastAhead && (boss.yOff + 1.25f * Math.abs(mastCx - bcx)) > -6.2f;
            if (crash) {
                if ((hcx - mastCx) * heading > 0f) {
                    wait = true; moveSet = true;   // already far side: hold the bait
                } else {
                    aiBossMoveToward(mastCx + 4f * heading, groundY);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                    moveSet = true;
                }
            } else {
                if (Math.abs(hcx - mastCx) > 2f) {
                    aiBossMoveToward(mastCx, groundY);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                    moveSet = true;
                } else {
                    wait = true; moveSet = true;
                }
            }
        }
        // ---------- survival: charges and dives ----------
        if (!moveSet && boss.st == 2) {
            if (boss.cfg == BOSS_GALE) {
                wait = true; moveSet = true;   // handled above; hold otherwise
            } else if (aboveBand) {
                wait = true; moveSet = true;   // on a perch: he passes underneath
            } else {
                if (aiBossPerch != null && (hy < groundY - 0.5f
                        || Math.abs((aiBossPerch.x + aiBossPerch.w / 2f) - hcx) < 10f)) {
                    // the climb was the telegraph play: finish it — the
                    // charge passes under the perch
                    float pc = aiBossPerch.x + aiBossPerch.w / 2f;
                    aiBossGoalX = pc;
                    aiBossMoveToward(pc, aiBossPerch.y);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                } else {
                    // RUN for the wall pocket. He can only chase as far
                    // as his wall clamp (arenaX0/arenaX1), where he
                    // stuns; the telegraph's head start means he dies on
                    // the wall before the gap closes. A floor hop gains
                    // nothing — air speed equals run speed in this
                    // engine, and landing mid-lane on a closed boss is
                    // a hit.
                    goR = hcx > bcx; goL = !goR;
                    if (heroChar == CH_VEX && (hx < boss.arenaX0 + 7f || hx > boss.arenaX1 + 1f)) pressB();   // cornered: dash THROUGH him
                }
                moveSet = true;
            }
        }
        // ---------- telegraphs: shelter first, then RUN ----------
        if (!moveSet && (boss.st == 1 || boss.st == 9) && boss.cfg != BOSS_GALE) {
            if (!aboveBand) {
                float gap = Math.abs(bcx - hcx);
                if (boss.st == 1) {
                    // a perch over his band is the only SURE shelter —
                    // King Gear's floor pockets are sealed by the wall
                    // staircases, so against him the floor has no safe
                    // strip at all. Steps climb via moveToward's solid
                    // hops; a perch with no steps (or the bridge mover)
                    // is reached by the arena spring where one exists.
                    Plat perch = null;
                    for (Plat pl : plats) {
                        if (pl.ghost || pl.cracked || pl.y > groundY - 6.5f) continue;
                        float pc = pl.x + pl.w / 2f;
                        if (Math.abs(pc - hcx) < 14f && (perch == null
                                || Math.abs(pc - hcx) < Math.abs(perch.x + perch.w / 2f - hcx))) perch = pl;
                    }
                    if (perch != null) {
                        aiBossPerch = perch;
                        float pc = perch.x + perch.w / 2f;
                        aiBossGoalX = pc;
                        boolean stepped = perch.dyn == 0 && aiBossStepped(perch);
                        float spr = -9999f;
                        for (Spring sp : springs) if (Math.abs(sp.y - groundY) < 0.6f) { spr = sp.x + 1.5f; break; }
                        if (!stepped && spr > -999f) {
                            if (Math.abs(spr - hcx) < 2.5f) { jump = true; full = false; }   // hop onto the spring: it does the lifting
                            else {
                                aiBossMoveToward(spr, groundY);
                                goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                            }
                        } else {
                            aiBossMoveToward(pc, perch.y);
                            goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                        }
                    } else {
                        // no perch in reach: run for the pocket — 0.8s of
                        // telegraph running opens the gap past anything
                        // the charge can close before his wall clamp
                        goR = hcx > bcx; goL = !goR;
                    }
                    moveSet = true;
                } else if (gap < 8f) {
                    goR = hcx > bcx; goL = !goR; moveSet = true;   // scrape pause: reopen the gap
                } else if (gap > 15f) {
                    goR = bcx > hcx; goL = !goR; moveSet = true;   // scrape pause: close for the stun
                }
            }
        }
        // ---------- King Gear's Core Slam: a perch if one is close, else off-centre ----------
        if (!moveSet && boss.st == 5 && boss.cfg == BOSS_KG) {
            float mid = (boss.arenaX0 + boss.arenaX1) / 2f;
            Plat perch = null;
            for (Plat pl : plats) {
                if (pl.ghost || pl.cracked || pl.y > groundY - 7f) continue;
                float pc = pl.x + pl.w / 2f;
                if (Math.abs(pc - hcx) < 11f && (perch == null
                        || Math.abs(pc - hcx) < Math.abs(perch.x + perch.w / 2f - hcx))) perch = pl;
            }
            if (perch != null) {
                aiBossGoalX = perch.x + perch.w / 2f;
                aiBossMoveToward(aiBossGoalX, perch.y);
                goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
            } else {
                float want = hcx >= mid ? mid + 10f : mid - 10f;
                aiBossMoveToward(want, groundY);
                goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
            }
            moveSet = true;
        }
        // ---------- survival: never end a tick on a Brambleback crack ----------
        // (Below the telegraph/charge blocks on purpose: the pocket run
        // outranks crack avoidance — crossing a crack at full speed is a
        // small risk, standing on one is the real danger, and the run
        // never stands.)
        if (!moveSet && boss.cfg == BOSS_BRAMBLE && aiBossVineThreat(hcx)) {
            float best = -9999f;
            for (int k = -12; k <= 12; k++) {
                float cand = hcx + k * 0.5f;
                if (cand < boss.gateX + 2f || cand > boss.wallX - 3f) continue;
                if (!aiBossVineThreat(cand) && (best < -999f || Math.abs(cand - hcx) < Math.abs(best - hcx))) best = cand;
            }
            if (best > -999f && Math.abs(best - hcx) > 0.3f) {
                goR = best > hcx; goL = best < hcx; moveSet = true;
            }
        }
        // ---------- just hit him: he wakes angry — be elsewhere ----------
        if (!moveSet && boss.invulnT > 0f && Math.abs(bcx - hcx) < 7.5f) {
            goR = hcx > bcx; goL = !goR; moveSet = true;
        }
        // ---------- ATTACK: the core is open — stomp it (P2+ King Gear: shell it) ----------
        if (!moveSet && coreOpen) {
            Enemy shell = aiBossFloorShell();
            if (shell != null && boss.cfg == BOSS_KG && bossPhase() >= 2
                    && Math.abs(shell.x - boss.x) < 13f) {
                int dir = aiBossShellPlay(shell);
                goR = dir > 0; goL = dir < 0;
            } else if (aboveBand && standPlat != null) {
                // on a perch over his band: the stomp is a DROP — walk
                // off the edge whose fall lands on him (not "toward his
                // centre": from the right perch that walks off the wrong
                // edge). Jumping in place up here lands back on the
                // perch.
                Plat pl = standPlat;
                float dropL = pl.x - 1.3f, dropR = pl.x + pl.w + 1.3f;
                boolean onL = dropL > boss.x - 0.9f && dropL < boss.x + boss.bodyW + 0.9f;
                boolean onR = dropR > boss.x - 0.9f && dropR < boss.x + boss.bodyW + 0.9f;
                if (boss.stT <= 0.35f) {
                    // the window closes before the drop lands: stay put
                } else if (onL && (!onR || Math.abs(dropL - hx) < Math.abs(dropR - hx))) goL = true;
                else if (onR) goR = true;
                else {
                    float d = bcx - hcx;
                    if (Math.abs(d) > 0.9f) { goR = d > 0; goL = d < 0; }
                }
            } else if (hy < groundY - 1f) {
                // elevated footing (the arena steps): walk off toward
                // him and DROP the last step onto the core — a jump from
                // here arcs back onto the perch that shields him (the
                // perch surface sits above his contact band, so the fall
                // lands on the perch, never on him)
                float d = bcx - hcx;
                if (Math.abs(d) > 0.9f) { goR = d > 0; goL = d < 0; }
            } else {
                // the LONG DIVE: a floor jump only stomps if the
                // x-overlap begins on the FALL (fallPrevFeet within
                // top+1.7, fallVy > 0) — jump from ~10-12.5 out and the
                // arc's fall crosses his top inside the span. Closer,
                // the RISE enters his span first and the engine scores
                // it a side-contact hit; the old tight arc and the
                // point-blank hop both died that way.
                float d = bcx - hx;
                float ad = Math.abs(d);
                if (ad > 12.5f) { goR = d > 0; goL = d < 0; }
                else if (ad >= 9.8f) {
                    if (boss.stT > 0.9f) { jump = true; full = true; }
                    else { goR = d < 0; goL = d > 0; }   // too late to land it: step off
                } else { goR = d < 0; goL = d > 0; }   // too close to dive: back out, survive the wake
            }
            moveSet = true;
        }
        // ---------- ATTACK: Voltclaw's OVERCHARGE — end it with a shell (backfire) ----------
        if (!moveSet && boss.cfg == BOSS_VOLT && boss.st == 11) {
            if (carrying != null) {
                if (Math.abs(bcx - hcx) < 14f) {
                    if ((bcx > hcx) == hFace) pressB();   // throw: backfire stun
                    else { goR = bcx > hcx; goL = !goR; }
                } else {
                    aiBossMoveToward(bcx, groundY);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                }
            } else {
                Enemy shell = aiBossFloorShell();
                if (shell != null) {
                    int dir = aiBossShellPlay(shell);
                    goR = dir > 0; goL = dir < 0;
                } else if (Math.abs(bcx - hcx) < 8f) {
                    goR = hcx > bcx; goL = !goR;   // keep clear of the discharge
                } else wait = true;
            }
            moveSet = true;
        }
        // ---------- ATTACK: Galehawk's TAUNT is GOLD — shells only, never a stomp ----------
        if (!moveSet && boss.cfg == BOSS_GALE && boss.st == 12) {
            Enemy shell = aiBossFloorShell();
            if (shell != null) {
                int dir = aiBossShellPlay(shell);
                goR = dir > 0; goL = dir < 0;
            } else {
                Enemy turtle = null;
                for (Enemy e : enemies) if (e.state == 0 && Math.abs(e.surfY - groundY) < 2f) { turtle = e; break; }
                if (turtle != null && Math.abs((turtle.x + 2.2f) - hcx) < 8f) {
                    aiBossStompX = turtle.x + 2.2f;
                    float d = (turtle.x + 2.2f) - hcx;
                    if (Math.abs(d) > 2.2f) { goR = d > 0; goL = d < 0; }
                    if (Math.abs(d) < 5.5f) { jump = true; full = true; }
                } else if (Math.abs(bcx - hcx) < 7f) {
                    goR = hcx > bcx; goL = !goR;
                } else wait = true;
            }
            moveSet = true;
        }
        // ---------- ATTACK: shells and minions while he walks ----------
        if (!moveSet && (boss.st == 0 || boss.st == 10) && !(boss.cfg == BOSS_GALE && boss.yOff < -6.5f)) {
            Enemy minion = null;
            for (Enemy e : enemies) {
                if (e.kind == EK_WALKER && e.state == 0 && Math.abs(e.surfY - groundY) < 2f
                        && ((e.x - hx) > 0) == ((bcx - hx) > 0)
                        && Math.abs(e.x - hx) < Math.abs(bcx - hx)) { minion = e; break; }
            }
            Enemy shell = aiBossFloorShell();
            if (shell != null && carrying == null) {
                int dir = aiBossShellPlay(shell);
                goR = dir > 0; goL = dir < 0; moveSet = true;
            } else if (minion != null && Math.abs((minion.x + 2.2f) - hcx) < 10f) {
                aiBossStompX = minion.x + 2.2f;
                float d = (minion.x + 2.2f) - hcx;
                if (Math.abs(d) > 2.2f) { goR = d > 0; goL = d < 0; }
                if (Math.abs(d) < 5.5f) { jump = true; full = true; }
                moveSet = true;
            }
        }
        // ---------- POSITIONING: be where the next window finds him ready ----------
        if (!moveSet) {
            if (boss.cfg == BOSS_GALE && (boss.st == 0 || boss.st == 1 || boss.st == 13)) {
                float mastCx = boss.mastX + 1.5f;
                float standX = bcx < mastCx ? mastCx + 4f : mastCx - 4f;
                aiBossMoveToward(standX, groundY);
                goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                if (Math.abs(standX - hcx) <= 1.2f) wait = true;
            } else if (boss.cfg == BOSS_GALE && boss.st == 2) {
                wait = true;   // mid-dive and no evade fired: hold the bait
            } else if (boss.cfg == BOSS_VOLT && boss.st == 0 && carrying == null
                    && aiBossFloorShell() == null) {
                // fetch a perch shell and HOLD it: the next OVERCHARGE
                // ends in a backfire, and a walk-state throw hurts him too
                Enemy shell = null;
                for (Enemy e : enemies) {
                    if (e.state == 1 && e.surfY < groundY - 1f) {
                        if (shell == null || Math.abs(e.x - hx) < Math.abs(shell.x - hx)) shell = e;
                    }
                }
                if (shell != null) {
                    float scx = shell.x + 2.2f;
                    if (Math.abs(scx - hcx) < 4.2f && Math.abs(shell.surfY - hy) < 3.4f) {
                        pressB();   // pick it up
                    } else {
                        aiBossGoalX = scx;
                        aiBossMoveToward(scx, shell.surfY);
                        goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                    }
                } else {
                    aiBossMoveToward(aiBossReadyX(), groundY);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                }
            } else if (boss.cfg == BOSS_VOLT && carrying != null && boss.st == 0 && boss.ocT <= 6f) {
                wait = true;   // the overcharge is coming: hold the shell for it
            } else if (boss.cfg != BOSS_GALE && carrying != null && boss.st == 0
                    && Math.abs(bcx - hcx) < 13f && (bcx > hcx) == hFace) {
                pressB();   // a carried shell thrown at his walk hurts him
                wait = true;
            } else {
                // HOME PERCH (ground bosses): the ledge over his band is
                // the arena's safe address — charges, vines, flares and
                // walk contact all play out on the floor below, and he
                // always charges TOWARD the hero, so his stun lands at
                // the wall under the perch, in drop range. Camp it.
                Plat perch = null;
                if (boss.cfg != BOSS_GALE) {
                    for (Plat pl : plats) {
                        if (pl.dyn != 0 || pl.ghost || pl.cracked || pl.y > groundY - 6.5f) continue;
                        float pc = pl.x + pl.w / 2f;
                        if (perch == null || Math.abs(pc - hcx) < Math.abs(perch.x + perch.w / 2f - hcx)) perch = pl;
                    }
                }
                if (perch != null) {
                    aiBossPerch = perch;
                    if (standPlat == perch) {
                        // home: hold the ledge, he comes to us — and if
                        // the perch's own shell sits here, pick it up:
                        // a thrown shell chips him in any state
                        if (carrying == null) {
                            for (Enemy e : enemies) {
                                if (e.state == 1 && Math.abs(e.surfY - perch.y) < 0.6f
                                        && e.x > perch.x - 1f && e.x < perch.x + perch.w) { pressB(); break; }
                            }
                        }
                        wait = true;
                    } else {
                        aiBossMoveToward(perch.x + perch.w / 2f, perch.y);
                        goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                    }
                } else {
                    aiBossMoveToward(aiBossReadyX(), groundY);
                    goR = aiMoveTmp[0]; goL = aiMoveTmp[1]; jump = aiMoveTmp[2]; full = aiMoveTmp[3];
                }
            }
        }
        // ---------- gusts: Gearbeard anchors; the rest lean in ----------
        if (boss.cfg == BOSS_GALE && boss.windForce != 0f && !coreOpen) {
            if (heroChar == CH_GEAR) { goR = false; goL = false; guard = true; jump = false; }
            else if (((bcx - hx) > 0) == (boss.windForce > 0)) {
                goR = boss.windForce > 0; goL = !goR;
            }
        }
        // ---------- King Gear P3 floor vents: never end a tick on one ----------
        if (boss.cfg == BOSS_KG && bossPhase() >= 3 && !jump) {
            for (Haz hz : hazards) {
                if (hz.kind == 1 && hz.bossHz == 3 && ventWarning(hz)
                        && hx > hz.x - 2.5f && hx < hz.x + 3.5f) {
                    goR = hx < (boss.arenaX0 + boss.arenaX1) / 2f; goL = !goR; break;
                }
            }
        }
        if (wait) aiStuckT = 0f;    // a deliberate wait is not a stall
        padL = goL; padR = goR && !goL; padD = guard;
        if (jump) { pressJump(); aiHoldFull = full; }
    }
    /** Telegraph shelter test: does the perch have arena steps within
     *  reach of either edge (climbable via aiBossMoveToward's solid
     *  hops), or must the arena spring lift him to it? */
    boolean aiBossStepped(Plat perch) {
        for (Solid sd : solids) {
            if (sd.y > groundY - 6.5f && sd.y < groundY - 2f
                    && (Math.abs(sd.x + 1.5f - perch.x) < 8f || Math.abs(sd.x + 1.5f - (perch.x + perch.w)) < 8f)) return true;
        }
        return false;
    }
    /** v2.2-beta4 SMARTER AUTO PLAY: a perception + behaviour layer over
     *  the same driver. aiDecide scans ahead of the hero (gaps, enemies,
     *  hazards, aids), then PLAYS the level: stomps or leaps enemies —
     *  never walks into one — times vents and saws, rides ferries and
     *  springs across pits too wide to jump, walks onto decks, holds at
     *  edges it honestly cannot cross, and spends each hero's own answer
     *  (hover / dash / double jump / climb / pound) where the level asks
     *  for it. Every wait is a deliberate wait: it zeroes the stall
     *  clock, so patience never burns an AUTO attempt. Physics, enemy
     *  behaviour, level data and BOSS_CFG are NOT touched — only the
     *  brain got smarter. Mirrored by BrainNew in
     *  hidden_files/ai_sim.py; verify_ai.py proves the port on scenario
     *  fixtures + a simulated campaign against the old brain.
     *  v2.2-beta5: aiBossDrive is now a real per-boss fighter (see BOSS
     *  BRAIN above) and aiDecide COLLECTS as it goes — safe-ledge coin
     *  clusters and power-ups via the detour layer, Nexus blocks bumped
     *  on the route — under the same AUTO rules (loot is in-run only). */
    void aiDecide() {
        if (boss.present && boss.active && !boss.dead) { aiBossDrive(); return; }
        boolean goR = true, goL = false, jump = false, full = true, hold = false;
        float front = hx + 1.2f, heroCx = hx + 1.3f;
        if (hOnGround) {
            aiHoldFull = false;
            aiLandX = -1f;
            // ----- gate setups (the designed character performs its ability) -----
            Gate gNow = gateNear(30f);
            if (gNow == null || gNow.kind != GK_HOVER) aiHoverHold = false;
            if (standPlat == null || !standPlat.cracked) aiPoundArm = false;
            if (gNow != null) {
                if (gNow.kind == GK_HOVER && heroChar == CH_BOLT) aiHoverHold = true;   // keep JUMP held: the jets stay lit
                if (gNow.kind == GK_POUND && heroChar == CH_GEAR && standPlat != null && standPlat.cracked && !aiPoundArm) {
                    // Pound through onto the lower DECK, left of its exit
                    // spring — never directly onto the spring: padD stays
                    // latched at frame rate while the brain thinks at
                    // 10 Hz, so a spring bounce under a live pound gets
                    // slammed back down before any think tick can clear
                    // it. Landing on the deck clears the latch (the gate
                    // reset above), then the deck routine bounces him
                    // out. The arming window [spring-8.5, spring-4.5] is
                    // where he STANDS; the hop's drift carries the drop
                    // ~2.5 cells right. No spring below: pound at once.
                    boolean ready = true;
                    for (Spring s : springs) {
                        if (s.y > groundY + 1f && s.x >= standPlat.x - 1f && s.x <= standPlat.x + standPlat.w) {
                            if (hx > s.x - 4.5f) { ready = false; goL = true; goR = false; }   // overshot: walk back
                            else if (hx < s.x - 8.5f) ready = false;                            // not there yet
                            break;
                        }
                    }
                    if (ready) { jump = true; full = false; aiPoundArm = true; }   // hop, then ▼ — the pound
                }
            }
            // ---------- PERCEPTION: scan the window ahead ----------
            float[] seg = segAt(hx);
            float gapStart = -1f, gapEnd = -1f, gapDist = 1e9f;
            Plat aid = null, deck = null; Spring spr = null;
            if (seg != null && standPlat == null) {
                gapStart = seg[1]; gapEnd = nextSegStart(gapStart);
                if (gapEnd <= gapStart + 0.5f) { gapStart = -1f; gapEnd = -1f; }
                else {
                    gapDist = gapStart - hx;
                    aid = platOverGap(gapStart, gapEnd);
                    if (aid == null) aid = aiFerryOverGap(gapStart, gapEnd);   // ferries ride below the line
                    for (Plat pl : plats) {
                        // a ground-level deck over the gap start (the pound
                        // gate's crack): platOverGap only sees plats ABOVE
                        // the ground line, so decks need their own scan
                        if (Math.abs(pl.y - groundY) <= 0.6f && pl.x <= gapStart + 0.5f && pl.x + pl.w > gapStart + 1f) { deck = pl; break; }
                    }
                    for (Spring s : springs) if (Math.abs(s.y - groundY) < 0.6f && s.x > gapStart - 7f && s.x < gapStart + 1f) spr = s;
                }
            }
            Enemy foe = null; float foeD = 1e9f;
            for (Enemy e : enemies) {
                if (e.state != 0 && e.state != 6) continue;
                if (Math.abs(e.feetY(time) - hy) > 3.2f) continue;
                float d = (e.x + 2.2f) - heroCx;
                if (d > 0f && d < foeD) { foe = e; foeD = d; }
            }
            Enemy shellNear = null;
            for (Enemy e : enemies) {
                if (e.state == 1 && Math.abs(e.surfY - hy) < 3.4f && Math.abs((e.x + 2.2f) - hx) < 4.2f) { shellNear = e; break; }
            }
            Haz spikes = null, vent = null, saw = null;
            for (Haz hz : hazards) {
                if (hz.kind == 0 && Math.abs(hz.y - hy) <= 1.6f && hz.x + hz.w - front > 0f && hz.x + hz.w - front < AI_SCAN_HAZ + hz.w) {
                    if (spikes == null || hz.x < spikes.x) spikes = hz;
                } else if (hz.kind == 1 && heroChar != CH_BOLT && (hz.x + 1.0f) - heroCx > 0f && (hz.x + 1.0f) - heroCx < 8.5f) {
                    if (vent == null || hz.x < vent.x) vent = hz;
                } else if (hz.kind == 2 && Math.abs((hz.y - 1.45f) - (hy - 2.2f)) < 3.4f) {
                    float scx = sawCenterX(hz);
                    if (Math.abs(scx - heroCx) < 7.5f && (saw == null || Math.abs(scx - heroCx) < Math.abs(sawCenterX(saw) - heroCx))) saw = hz;
                }
            }
            // ---------- SHELLS: pick up, then throw down the corridor ----------
            if (carrying != null) {
                if (foe != null && foeD < 12f) pressB();   // throw: the shell clears the corridor
            } else if (shellNear != null && foe != null && foeD < AI_SCAN_ENEMY) {
                pressB();       // pick it up; the throw comes on later ticks
            }
            // ---------- PLATFORM OVER A PIT / STAIR HOPS (v0.5 rules kept) ----------
            // (beta4: mover decks BELOW the ground line count too — authored
            // ferries ride at groundY + 3.5 and the v0.5 hy window never saw them)
            if (standPlat != null && !standPlat.ghost && !overGround(hx)
                    && (hy < groundY - 0.6f || standPlat.dyn == 1 || standPlat.dyn == 2)) {
                Plat pl = standPlat;
                if (pl.dyn == 1 || pl.dyn == 2) {
                    float gEnd = nextSegStart(pl.x);
                    // jump off at the far side — or, on a wide pit the ferry
                    // (a ±6 sweep) can never reach across, at its right
                    // extreme, where a full jump covers the rest
                    if (pl.x + pl.w >= gEnd - 0.6f || (pl.dyn == 1 && pl.x >= pl.baseX + 5f)) { jump = true; full = true; }
                    else { goR = hx < pl.x + pl.w / 2f - 0.5f; goL = hx > pl.x + pl.w / 2f + 1.5f; }
                } else if (pl.x + pl.w - hx < 3.6f) { jump = true; full = true; }   // chain plat: hop off the end
            }
            // ---- on stairs (ghost steps): hop up each step ----
            if (standPlat != null && standPlat.ghost && hy > groundY - 3.3f && hy < groundY - 0.2f) {
                jump = true; full = false;
            }
            // ---------- the below-ground deck routine (aiDeckSpring) ----------
            // A spring on this deck only fires when FALLEN onto, and a
            // full-speed hop sails clean over it (the arc is 8-10 cells;
            // the deck gives him ~5). So: walk to the braking zone, STOP,
            // then hop from a near-standstill so the arc drops onto the
            // pad. Too close already: back up into the zone first.
            Spring dSpr = aiDeckSpring();
            if (dSpr != null && !jump) {
                float d = (dSpr.x + 1.5f) - heroCx;
                if (d > 6.5f) { /* keep walking right */ }
                else if (d >= 4.0f) {
                    if (Math.abs(hvx) > 3f) { goR = false; goL = false; }   // brake to a stop
                    else { jump = true; full = false; aiLandX = dSpr.x + 1.5f; }
                } else { goL = true; goR = false; }   // too close: back up
            }
            // ---------- ENEMIES: stomp, leap, or wait out — never walk in ----------
            // Every enemy jump is FULL and held: the rise clears the
            // enemy's top band before the boxes overlap, then the
            // airborne steering lands the fall ON it (stomp) or PAST it
            // (untouchable kinds). The v0.5 brain's short hop rose into
            // the enemy's side — that was the walk-into-enemies bug.
            if (foe != null && foeD < AI_SCAN_ENEMY && !jump) {
                float ec = foe.x + 2.2f;
                boolean risky = foe.kind == EK_SPIKY || (foe.kind == EK_BOT && foe.state == 3) || foe.state == 6 || aiHurtNear(ec);
                boolean approaching = (ec - heroCx) * foe.dir < 0f;
                // the leap must land PAST the foe with ground under the
                // whole overshoot: probe the landing window AND a far
                // point (a foe patrolling at a pit edge fails the far
                // probe — leaping there drops him in the pit; he waits)
                boolean beyond = landingClear(foe.x + 5.2f, foe.x + 11.5f) && overGround(foe.x + 13f);
                boolean fast = foe.kind == EK_SPEEDER || foe.state == 6;
                float jumpD = fast ? AI_FOE_JUMP_FAST_D : AI_FOE_JUMP_D;
                if (foeD <= AI_FOE_CLOSE_D && approaching) {
                    goL = true; goR = false;   // point blank: reopen the jump window
                } else if (risky) {
                    if (beyond && foeD > 3.0f && foeD <= jumpD) {
                        jump = true; full = true; aiLandX = foe.x + 9f;   // leap clean over
                    } else if (foeD <= AI_HOLD_D && (approaching || foeD <= 4.2f)) {
                        hold = true; goR = false;                          // wait the patrol out (deliberate wait)
                        if (foeD < AI_SAFE_D) goL = true;
                    }
                } else if (foeD <= jumpD) {
                    jump = true; full = true;
                    aiLandX = (fast && beyond) ? foe.x + 9f : ec;          // stomp target (speeders: fly over)
                }
            }
            // ---------- HAZARDS: time them or route around ----------
            if (!jump && !hold) {
                if (spikes != null) {
                    float dSp = spikes.x - front;
                    if (dSp < 4.6f) {
                        if (landingClear(spikes.x + spikes.w + 0.5f, spikes.x + spikes.w + 6.5f)) {
                            if (dSp <= 3.4f) { jump = true; full = spikes.w > 3; aiLandX = spikes.x + spikes.w + 3f; }
                        } else if (dSp < 3.4f) { hold = true; goR = false; }
                    }
                }
                if (vent != null && !jump) {
                    float vd = (vent.x + 1.0f) - heroCx;
                    float cyc = (time + vent.phase) % 2.6f;
                    boolean unsafe = cyc < 1.1f || cyc >= 1.95f;   // flaming, or too late to clear before it flames
                    if (unsafe && vd <= 7.5f) {
                        hold = true; goR = false;                  // wait for the off-window (deliberate wait)
                        if (vd < 3.4f) goL = true;
                    }
                }
                if (saw != null && !jump && !hold) {
                    float scx = sawCenterX(saw), sd = scx - heroCx;
                    if (sd > 0.5f && sd < 6.5f) {
                        if (landingClear(scx + 3f, scx + 9f)) {
                            if (sd <= 4.6f) { jump = true; full = true; aiLandX = scx + 6f; }
                        } else if (sd <= 5.0f) { hold = true; goR = false; }
                    }
                }
            }
            // ---------- GAPS: jump at the edge, ride the aid, never walk off ----------
            if (gapStart >= 0f && standPlat == null && !hold) {
                float gapW = gapEnd - gapStart;
                float trig = aiDiedAtPit(gapStart) ? 4.4f : (Math.abs(hvx) > 12f ? 2.6f : 2.1f);
                if (spr != null && gapDist > 3.4f && aid == null && gapW > 12.5f) {
                    // SPRING PROTOCOL (pits too wide to fly): hop so the
                    // arc DESCENDS onto the pad — takeoff with the pad's
                    // centre 6.8-10.5 ahead (a cut hop falls back to pad
                    // height ~10 cells out). Narrower pits ignore the pad
                    // and take the plain jump below: the v0.5 window (hop
                    // at < 5.5) rose OVER the pad and dropped him in.
                    if (spr.x + 1.5f - hx > 6.8f && spr.x + 1.5f - hx < 10.5f) { jump = true; full = false; }
                } else if (aid != null && (aid.dyn == 1 || aid.dyn == 2) && gapW > 12.5f) {
                    // FERRY PROTOCOL (pits too wide to fly): board only
                    // when the ferry sits at the near edge, else wait
                    // (deliberate wait). Above-line ferries are hopped
                    // aboard; authored ferries ride BELOW the line
                    // (groundY + 3.5) — he steps off and drops on deck.
                    if (gapDist < 7f) {
                        if (aid.y > groundY) {
                            // below-line ferry: board only when its deck
                            // covers the drop zone past the edge (he falls
                            // ~4.5 cells travelling) — boarding at the
                            // left extreme drops him on the lip at full
                            // speed and he slides off before centring.
                            if (aid.x + aid.w >= gapStart + 5.5f && aid.x <= gapStart + 1.5f) {
                                // in the window: walk on, drop on
                            } else if (gapDist < 4.2f) { goR = false; hold = true; }
                        } else if (aid.x <= gapStart + 2.5f) {
                            if (gapDist <= 2.6f) { jump = true; full = true; aiLandX = gapEnd + 1f; }   // hop aboard
                        } else if (gapDist < 4.2f) { goR = false; hold = true; }      // wait for the ferry
                    }
                } else if (deck != null) {
                    // a ground-level deck covers the gap start (the pound
                    // gate's crack): WALK onto it — jumping here carries
                    // him across the deck and strands the pound past its
                    // far edge
                } else if (!jump) {
                    Gate g6 = gateNear(6f);
                    boolean gated = g6 != null && gapStart >= g6.x0 - 2f && gapStart <= g6.x1 + 2f;
                    boolean tooWide = gapW > aiBudget() + 1f && aid == null && !gated;
                    if (gapDist <= trig && gapDist > -0.5f) {
                        jump = true; full = true; aiLandX = gapEnd + 1f;   // jump at the last safe cell
                    } else if (tooWide && gapDist < 5.0f && gapDist > -0.5f) {
                        hold = true; goR = false;   // no honest way across: stop at the edge, never walk off
                    }
                }
            }
            // ---- solid blocks / stairs bases in the way ----
            if (!jump && !hold) {
                for (Solid s : solids) {
                    if (s.x - front > 0.2f && s.x - front < 4.2f && hy > s.y - 0.4f && hy - 4.4f < s.y + 3f) { jump = true; full = false; break; }
                }
                if (!jump) for (LObj s : structs) {
                    if (s.type == O_STAIRS && !s.flip && s.x - front > 0.2f && s.x - front < 4.2f && Math.abs(s.y - hy) < 1.2f) { jump = true; full = false; break; }
                }
            }
            // ---------- COLLECTING (v2.2-beta5): loot on safe ledges, Nexus blocks ----------
            // Only when nothing above claimed the tick (survival first,
            // greed second): AUTO gathers what a player would — coin
            // lines and power-ups on ledges it can reach and leave
            // safely — and leaves anything guarded or over a pit.
            // Ground coins are collected by walking the route (physics
            // does it). Collected loot is in-run only: AUTO's coin
            // snapshot/restore rules are unchanged.
            if (!jump && !hold) {
                if (aiDetourPlat != null && !plats.contains(aiDetourPlat)) { aiDetourPlat = null; aiDetourPw = null; }   // stale ledge from another level
                if (aiDetourPlat != null) {
                    aiDetourT -= 0.1f;
                    Plat pl = aiDetourPlat;
                    if (aiDetourT <= 0f || (aiDetourPw != null && aiDetourPw.got)) {
                        aiDetourPlat = null; aiDetourPw = null;
                    } else if (standPlat == pl) {
                        goR = true; goL = false;   // cross the ledge; pickups collect by touch
                        if (hx > pl.x + pl.w - 0.5f) { aiDetourPlat = null; aiDetourPw = null; }   // far edge: drop back to the route
                    } else if (standPlat == null && Math.abs(hy - groundY) < 0.6f) {
                        float tgt = pl.x + Math.min(2f, pl.w / 2f);
                        float d = tgt - heroCx;
                        if (Math.abs(d) > 1.0f) { goR = d > 0; goL = d < 0; }
                        if (Math.abs(d) <= 2.2f) { jump = true; full = true; }
                    } else {
                        aiDetourPlat = null; aiDetourPw = null;   // knocked off course: abandon
                    }
                }
                if (aiDetourPlat == null && !jump) {
                    // a Nexus block overhead on the route: a short hop bumps it
                    for (Block bl : blocks) {
                        if (!bl.used && heroCx > bl.x - 0.2f && heroCx < bl.x + 3.2f
                                && Math.abs(bl.y - (hy - 5f)) < 1.6f) { jump = true; full = false; break; }
                    }
                }
                if (aiDetourPlat == null && !jump && (foe == null || foeD >= 10f)) {
                    // acquire: a power-up on a safe ledge first (a Heart
                    // Capsule at low hearts earns a wider search), then
                    // a coin cluster (2+ coins riding one ledge)
                    Plat bestPlat = null; Power bestPw = null; float bestD = 1e9f;
                    for (Power pw : powers) {
                        if (pw.got || pw.y >= groundY - 0.6f) continue;
                        float d = pw.x - heroCx;
                        float rng = (pw.kind == PW_HEART && hearts < 3) ? 22f : 15f;
                        if (d < -2f || d > rng) continue;
                        Plat pl = null;
                        for (Plat p2 : plats) {
                            if (Math.abs(p2.y - pw.y) < 0.8f && pw.x > p2.x - 1f && pw.x < p2.x + p2.w + 1f) { pl = p2; break; }
                        }
                        if (pl != null && aiDetourSafe(pl) && d < bestD) { bestD = d; bestPlat = pl; bestPw = pw; }
                    }
                    if (bestPlat == null) {
                        for (Plat pl : plats) {
                            if (pl.dyn != 0 || pl.ghost || pl.cracked) continue;
                            int n = 0;
                            for (CoinP c : coinPs) {
                                if (!c.got && Math.abs(c.y - (pl.y - 1.4f)) < 0.9f && c.x > pl.x - 1f && c.x < pl.x + pl.w + 1f) n++;
                            }
                            if (n < 2) continue;
                            float d = (pl.x + pl.w / 2f) - heroCx;
                            if (d > -2f && d < 15f && aiDetourSafe(pl)) { bestPlat = pl; bestPw = null; break; }
                        }
                    }
                    if (bestPlat != null) { aiDetourPlat = bestPlat; aiDetourPw = bestPw; aiDetourT = 6f; }
                }
            }
            // ---------- RECOVERY: real tries before the attempt may burn ----------
            // hop in place to re-scan, back up for a run-up, then charge
            // with a full jump — instead of standing still until the
            // no-progress clock gives up on the level.
            if (!hold && !jump) {
                if (aiStuckT > 5.5f) {
                    goR = true; goL = false;
                    jump = true; full = true;
                    if (gapStart >= 0f && gapDist < 7.0f) aiLandX = gapEnd + 1f;
                } else if (aiStuckT > 3.2f) { goL = true; goR = false; }
                else if (aiStuckT > 1.6f) { jump = true; full = false; }
            }
            if (hold) aiStuckT = 0f;   // a deliberate wait is not a stall
        } else {
            // ---- airborne: steer to the landing, spend the hero's answer ----
            goR = true;
            // the pound ends the moment the crack gives: aiPoundArm must
            // NOT stay latched through the fall, or ▼ re-engages the
            // pound on the exit spring's bounce and slams him back in
            if (aiPoundArm) {
                for (Plat pl : plats) if (pl.cracked && pl.broken) { aiPoundArm = false; break; }
            }
            Gate gAir = gateNear(30f);
            boolean overPit = !overGround(hx) && standPlat == null;
            if (gAir != null && gAir.kind == GK_DASH && heroChar == CH_VEX && !airDashUsed && hvy > 1f) pressB();   // dash across the chasm
            else if (heroChar == CH_VEX && overPit && !airDashUsed && hvy > 1f && aiLandX > 0f && hx < aiLandX - 6f) pressB();   // falling short of a wide landing: the dash is Vex's answer, over any pit
            if (gAir != null && gAir.kind == GK_DOUBLE && heroChar == CH_PAX && !djUsed && hvy > -3f) {
                pressJump(); aiHoldFull = true;   // the second jump, right at the apex
            } else if (heroChar == CH_PAX && overPit && !djUsed && hvy > -2f && aiLandX > 0f && hx < aiLandX - 4.5f) {
                pressJump(); aiHoldFull = true;   // falling short of the planned landing: the double jump is Nando's answer
            }
            if ((aiHoverHold || (heroChar == CH_BOLT && overPit)) && heroChar == CH_BOLT) {
                jumpHeld = true;   // jets lit over any pit, not only at the gate (release logic skipped)
            } else if (aiHoldFull) {
                if (hvy > 3f) releaseJump();          // past the apex: let it fall
            } else if (jumpHeld) {
                releaseJump();                        // short hops cut early
            }
            // Nova: fall toward a climbable face and let the grab happen
            if (heroChar == CH_NOVA && !climbing) {
                float[] f = climbFaceAt(1);
                if (f != null && hy > f[0] + 1.0f) { goR = true; goL = false; }
            }
            // steer onto an enemy below (the stomp landing); on a leap
            // (aiLandX well past the enemy) keep flying — never steer back
            if (aiDetourPlat != null && hvy > 0f && hy > aiDetourPlat.y - 0.5f) {
                // v2.2-beta5: a loot detour in flight — aim for the ledge's middle
                float d = (aiDetourPlat.x + aiDetourPlat.w / 2f) - (hx + 1.3f);
                if (Math.abs(d) > 0.9f) { goR = d > 0; goL = d < 0; }
            } else if (hvy > 0f) {
                boolean leaping = aiLandX > 0f && aiLandX - (hx + 1.3f) > 3.5f;
                float tgt = -1f;
                if (!leaping) {
                    for (Enemy e : enemies) {
                        if (e.state != 0 && e.state != 6) continue;
                        float ef = e.feetY(time);
                        if (hy < ef && ef <= hy + 6.5f && Math.abs((e.x + 2.2f) - (hx + 1.3f)) < 4.5f) { tgt = e.x + 2.2f; break; }
                    }
                }
                if (tgt > 0f) {
                    float d = tgt - (hx + 1.3f);
                    if (Math.abs(d) > 0.9f) { goR = d > 0; goL = d < 0; }
                } else if (aiLandX > 0f && hx > aiLandX + 2.5f) { goR = false; goL = false; }   // past the target: fall straight
            }
            // overshoot guard: a narrow target platform is already under us
            if (standPlat == null && hvy > 6f) {
                for (Plat pl : plats) {
                    if (pl.ghost || pl.dyn != 0) continue;
                    if (hy < pl.y && pl.y - hy < 4f && hx > pl.x + pl.w - 0.5f && hx < pl.x + pl.w + 3f) { goL = true; goR = false; }
                }
            }
        }
        padL = goL; padR = goR && !goL;
        padD = aiPoundArm && heroChar == CH_GEAR && !hOnGround;   // v0.9: ▼ mid-air = Gearbeard's pound
        if (jump) { pressJump(); aiHoldFull = full; }
    }

    /** Start the builder WATCH: auto-play the editor's current objects. */
    void startWatch() {
        if (edRoomMode) exitRoomEdit();   // v1.3: WATCH runs the whole level too
        srcRooms = edRooms;
        heroChar = selChar;   // v0.9: WATCH plays the builder's selected character
        runMeta = edMeta;                 // v1.9 (§3.9)
        buildCustomRuntime(snapshotObjs(), editLevel, edWorldW);
        if (testSpawnSet) applySpawn();   // v1.9 (§3.7/§3.8): WATCH and VERIFY's RUN THE AI respect the marker
        hearts = 3;
        testMode = true;
        aiMode = 1; aiFails = 0; aiStuckT = 0f; aiLastX = hx;
        aiDeathPits.clear(); aiHurtSpots.clear();
        screen = S_LEVEL;
        showToast("AUTO-PLAY: WATCHING YOUR LEVEL");
    }

    /** Start a DEMO/ATTRACT session at a level (coins snapshotted, restored at the end).
     *  v0.6.1: ATTRACT (mode 3) joins the TEASER rotation and builds the seeded
     *  layout directly (never a saved custom); the DEMO button keeps its
     *  progression behaviour via buildForPlay. */
    void startDemo(int idx, int mode) {
        aiCoinsSave = coins;
        aiMode = mode;
        demoMode = true;
        aiFails = 0; aiStuckT = 0f;
        aiDeathPits.clear(); aiHurtSpots.clear();
        if (mode == 3) buildSeededRun(idx); else buildForPlay(idx);
        hearts = 3;
        testMode = true;         // no unlocks during a demo
        aiLastX = hx;
        screen = S_LEVEL;
        showToast(mode == 3 ? "ATTRACT MODE - TOUCH TO PLAY" : "DEMO - TOUCH TO PLAY");
    }

    /** Demo rotation: restore the coin snapshot, reset per-level learning, next level.
     *  v0.6.1: ATTRACT advances through the teaser rotation (finale first, then
     *  shuffled); the DEMO button still walks levels in progression order. */
    void advanceDemo() {
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        int nx = aiMode == 3 ? teaserNext() : (curLevel + 1) % 20;
        aiFails = 0; aiStuckT = 0f;
        aiDeathPits.clear(); aiHurtSpots.clear();
        if (aiMode == 3) { buildSeededRun(nx); teaserVeil = 1f; }
        else buildForPlay(nx);
        hearts = 3;
        testMode = true; demoMode = true;
        aiLastX = hx;
        screen = S_LEVEL;
        showToast("DEMO - LEVEL " + (nx + 1) + " " + LEVELS[nx].name.toUpperCase(Locale.US));
    }

    // ================= v2.0 AUTO CAMPAIGN (§4) =================
    /** Start the AUTO campaign (§4.2): entered ONLY from the start screen
     *  or the map. Seeded layouts only (buildSeededRun — a custom file is
     *  never even loaded), levels 1 -> 20 in order, unlocks ignored, each
     *  level run by its designed hero (buildSeededRun sets heroChar from
     *  designChar; the player's char pref is never written). testMode +
     *  demoMode are set from the first frame (§4.6). */
    void startAuto(int from) {
        autoFrom = from;
        if (introActive) stopIntro();   // §4.2: from the start screen, AUTO replaces the cinematic cleanly
        aiCoinsSave = coins;
        aiMode = AI_AUTO; demoMode = true; testMode = true;
        autoAttempt = 1; autoClearedN = 0; autoDeathsN = 0; autoAttemptsN = 0; autoFlawlessN = 0;
        autoEnd = 0; autoWall = -1; autoSpeed = 1; autoCard = false;
        autoStartMs = System.currentTimeMillis(); autoElapsedMs = 0;
        autoRunLevel(0);
        screen = S_LEVEL;
        showToast("AUTO CAMPAIGN - LEVEL 1 OF 20");
    }

    /** Build (or rebuild) a campaign level: the coin snapshot is restored
     *  — value AND prefs — on this path too (§4.6: level advance is an
     *  exit path), the AI's within-level learning is cleared (the
     *  advanceDemo pattern), and the attempt is counted. */
    void autoRunLevel(int idx) {
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        autoAttemptsN++;
        aiFails = 0; aiStuckT = 0f; aiThinkT = 0f; aiSampleT = 0f;
        aiDeathPits.clear(); aiHurtSpots.clear();
        buildSeededRun(idx);
        hearts = 3; testMode = true; demoMode = true;
        aiLastX = hx;
    }

    /** A wipeout or an 8-second stall burns the attempt (§4.3). Five
     *  burned attempts STOP the campaign on this level — never a skip:
     *  skipping would falsify the answer to "can it get through ALL the
     *  levels?" */
    void autoAttemptFail() {
        if (autoAttempt >= 5) { autoWall = curLevel; endAuto(2); return; }
        autoAttempt++;
        showToast("AUTO - ATTEMPT " + autoAttempt + " OF 5");
        autoRunLevel(curLevel);
    }

    /** A campaign clear: tally it (flawless = attempt 1) and move on in
     *  order. Clearing Level 20 — King Gear included, via aiBossDrive —
     *  finishes the campaign. */
    void autoLevelClear() {
        autoClearedN++;
        if (autoAttempt == 1) autoFlawlessN++;
        if (curLevel >= 19) { autoWall = 19; endAuto(1); return; }
        autoAttempt = 1;
        showToast("AUTO CLEARED LEVEL " + (curLevel + 1) + "!");
        autoRunLevel(curLevel + 1);
    }

    /** EVERY campaign exit funnels through here (§4.4/§4.6): clear, wall,
     *  player stop, time cap, app pause. Coins restored (value + prefs),
     *  pad cleared, results card up over the frozen level. The only pref
     *  written beyond the coin restore is auto_best (§4.5) — a statistic
     *  about AUTO itself, read by no progression system.
     *  NOTE: testMode/demoMode stay LATCHED while the card is up — this
     *  call can land mid-updateLevel (the time cap fires inside aiThink),
     *  and the star/unlock gates later in that same call key on testMode.
     *  dismissAutoCard clears them; a player run clears them itself in
     *  buildLevel, so they can never leak into real play. */
    void endAuto(int kind) {
        autoEnd = kind;
        autoElapsedMs = System.currentTimeMillis() - autoStartMs;
        if (kind != 1 && autoWall < 0) autoWall = curLevel;
        aiMode = 0;
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        if (autoClearedN > prefs.getInt("auto_best", 0))
            prefs.edit().putInt("auto_best", autoClearedN).apply();
        clearPad();
        autoCard = true;
    }

    /** Leave the results card: AGAIN starts a fresh campaign, DONE goes
     *  back to the launch point. The coin snapshot is restored one last
     *  time here (§4.6) — even a flag touch in the same frame as endAuto
     *  cannot leak coins past the card — and the demo/test latches that
     *  endAuto deliberately kept are released. */
    void dismissAutoCard(boolean again) {
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        autoCard = false;
        testMode = false; demoMode = false;
        if (again) { startAuto(autoFrom); return; }
        if (autoFrom == 0) { screen = S_LOAD; loadT = 0f; startReady = true; introActive = false; aiMode = 0; }
        else screen = S_MAP;
    }

    String autoTimeText(long ms) {
        long s = ms / 1000L;
        return (s / 60) + ":" + (s % 60 < 10 ? "0" : "") + (s % 60);
    }

    /** The results card's two buttons (§4.5): AGAIN restarts the campaign
     *  from Level 1 (there is no resume — a stopped campaign is over);
     *  DONE returns to wherever AUTO was launched from. */
    void tapAutoCard(float x, float y) {
        if (btnAutoAgain.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); dismissAutoCard(true); return; }
        if (btnAutoDone.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); dismissAutoCard(false); return; }
    }

    /** v2.0 (§4.2/§4.5): the little gold tag over an AUTO button — "1→20"
     *  until AUTO has a best run, then "BEST n/20" (AUTO's own statistic,
     *  the one pref it is allowed to write). */
    void autoTag(Canvas cv, RectF b) {
        int best = prefs.getInt("auto_best", 0);
        String tag = best > 0 ? "BEST " + best + "/20" : "1→20";
        float tw = C * (tag.length() * 0.72f + 1.4f), th2 = C * 1.5f;
        float tx = b.centerX() - tw / 2f, ty = b.top - th2 - C * 0.3f;
        rectPx(cv, tx, ty, tw, th2, 0xFFFFD23F);
        textPx(cv, tag, b.centerX(), ty + th2 * 0.72f, C * 1.02f, 0xFF5A3400, Paint.Align.CENTER);
    }

    /** v2.0 (§4.5): the campaign ribbon — level + name + hero, the five
     *  attempt pips (spent ones dim), elapsed time, the standing stop
     *  line, and the speed chip at the right end (its pixel rect is the
     *  hit-test exception in touchEventImpl). Boss banners draw over the
     *  ribbon briefly, as they do over everything; the boss HP bar steps
     *  below it while AUTO runs (drawBossBar). */
    void drawAutoHud(Canvas cv) {
        rect(cv, 0.3f, 4.95f, COLS - 0.6f, 3.15f, 0xD8101420);
        rect(cv, 0.3f, 4.95f, COLS - 0.6f, 0.28f, 0xFF2EC4B6);
        drawCharFigure(cv, heroChar, 2.5f, 7.95f, 2.7f, true);
        text(cv, "AUTO " + (curLevel + 1) + "/20 - " + LEVELS[curLevel].name.toUpperCase(Locale.US)
                + " - " + CAST_NAMES[heroChar], 4.6f, 6.35f, 1.15f, 0xFFFFFFFF, Paint.Align.LEFT);
        for (int i = 0; i < 5; i++)
            rect(cv, 4.6f + i * 1.15f, 6.85f, 0.85f, 0.85f, i < autoAttempt - 1 ? 0xFF4A5468 : 0xFFFFD23F);
        text(cv, "ATTEMPT " + autoAttempt + "/5    TIME " + autoTimeText(System.currentTimeMillis() - autoStartMs)
                + "    TOUCH ANYWHERE TO STOP", 10.6f, 7.62f, 0.92f, 0xFF9FD8FF, Paint.Align.LEFT);
        autoChip.set((COLS - 5.6f) * C, 5.25f * C, (COLS - 0.9f) * C, 7.8f * C);
        rect(cv, COLS - 5.6f, 5.25f, 4.7f, 2.55f, autoSpeed == 2 ? 0xFFFFD23F : 0xFF2EC4B6);
        text(cv, autoSpeed + "x", COLS - 3.25f, 7.3f, 1.5f, 0xFF10131A, Paint.Align.CENTER);
    }

    /** v2.0 (§4.5): the results card — kit-framed, mascot-delivered, and
     *  always carrying the integrity line. A wall is reported as an
     *  AI-skill finding ("THIS ONE NEEDS A HUMAN"), never blamed on the
     *  level: the seeded levels are budget-proven clearable (§5). */
    void drawAutoCard(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB3000000);
        float px = W * 0.06f, pw = W * 0.88f, py = H * 0.12f, ph = C * 35f;
        drawPanelFrame(cv, px, py, pw, ph, "AUTO CAMPAIGN");
        drawCharFigure(cv, heroChar, (px + C * 5.4f) / C, (py + C * 11.4f) / C, 5.6f, true);
        String head = autoEnd == 1 ? "AUTO CLEARED ALL 20!"
                : autoEnd == 2 ? "AUTO STOPPED AT LEVEL " + (autoWall + 1)
                : autoEnd == 4 ? "TIME - AUTO RESTS"
                : "STOPPED BY YOU AT LEVEL " + (autoWall + 1);
        textPx(cv, head, px + C * 9.4f, py + C * 8.2f, C * 1.85f, 0xFFFFD23F, Paint.Align.LEFT);
        float ly = py + C * 14.6f;
        textPx(cv, "LEVELS CLEARED " + autoClearedN + "/20", W / 2f, ly, C * 1.45f, th().panelText, Paint.Align.CENTER);
        ly += C * 2.5f;
        textPx(cv, "ATTEMPTS " + autoAttemptsN + "    DEATHS " + autoDeathsN + "    FLAWLESS " + autoFlawlessN,
                W / 2f, ly, C * 1.3f, th().panelText, Paint.Align.CENTER);
        ly += C * 2.5f;
        textPx(cv, "TOTAL TIME " + autoTimeText(autoElapsedMs), W / 2f, ly, C * 1.3f, th().panelText, Paint.Align.CENTER);
        ly += C * 2.9f;
        if (autoEnd == 2) {
            textPx(cv, "LEVEL " + (autoWall + 1) + " - " + LEVELS[autoWall].name.toUpperCase(Locale.US) + ": 5 ATTEMPTS.",
                    W / 2f, ly, C * 1.25f, 0xFFFF9F1C, Paint.Align.CENTER);
            ly += C * 2.2f;
            textPx(cv, "THIS ONE NEEDS A HUMAN.", W / 2f, ly, C * 1.45f, 0xFFFF9F1C, Paint.Align.CENTER);
            ly += C * 2.7f;
        }
        int best = prefs.getInt("auto_best", 0);
        if (best > 0) {
            textPx(cv, "AUTO BEST: " + best + "/20", W / 2f, ly, C * 1.15f, th().panelDim, Paint.Align.CENTER);
            ly += C * 2.2f;
        }
        textPx(cv, "AUTO RAN UNGEARED - NO DOORS, CHESTS OR WARPS.", W / 2f, ly, C * 1.05f, th().panelDim, Paint.Align.CENTER);
        ly += C * 2.1f;
        textPx(cv, "AUTO SAVES NOTHING - YOUR PROGRESS IS UNTOUCHED.", W / 2f, ly, C * 1.15f, 0xFF2EC4B6, Paint.Align.CENTER);
        pixelButton(cv, btnAutoAgain, px + C * 1.2f, py + ph - C * 5.4f, pw * 0.42f, C * 3.8f, "AGAIN", 0xFF2EC4B6, 0xFF06231F);
        pixelButton(cv, btnAutoDone, px + pw - C * 1.2f - pw * 0.42f, py + ph - C * 5.4f, pw * 0.42f, C * 3.8f, "DONE", th().accent2, th().inkOnAccent);
    }

    /** Any touch (or Back) ends an auto-play session immediately. */
    void exitAi() {
        if (aiMode == AI_INTRO) return;   // v0.6: the start-screen intro ends via stopIntro() (START tap)
        if (aiMode == AI_AUTO) { endAuto(3); return; }   // v2.0 (§4.4): stopping is not failure — the results card tells the story
        if (aiMode == 1) {
            aiMode = 0; testMode = false;
            enterEditor(editLevel);
            showToast("WATCH STOPPED");
        } else if (aiMode >= 2) {
            aiMode = 0; demoMode = false; testMode = false;
            coins = aiCoinsSave;
            prefs.edit().putInt("coins", coins).apply();
            clearPad();
            screen = S_MAP;
            showToast("DEMO OVER - YOUR TURN!");
        }
    }

    void checkHazards() {
        if (invT > 0 || levelDone) return;
        float hL = hx - 1.2f, hR = hx + 1.2f, hT = hy - 4.4f;
        List<Haz> snapshot = new ArrayList<>(hazards);   // heroHurt may rebuild the level mid-check
        for (Haz hz : snapshot) {
            if (!bossHzLive(hz)) continue;   // v1.1: phase-gated arena hazards can't hurt before their phase
            if (hz.kind == 0) {           // spikes
                if (hR > hz.x + 0.2f && hL < hz.x + hz.w - 0.2f && hy > hz.y - 0.95f && hy <= hz.y + 0.4f) { heroHurtHaz(hz.x + hz.w / 2f); return; }
            } else if (hz.kind == 3) {    // lava
                if (hR > hz.x + 0.2f && hL < hz.x + hz.w - 0.2f && hy > hz.y - 0.5f && hT < hz.y + 1.5f) { heroHurtHaz(hz.x + hz.w / 2f); return; }
            } else if (hz.kind == 1) {    // fire vent flame (v0.9: Leo's metal body ignores vents; v1.2 G6 FURNACE CHARM: any hero)
                if (heroChar != CH_BOLT && !gearOn(G_CHARM) && ventFlaming(hz) && hR > hz.x + 0.15f && hL < hz.x + 1.85f && hy > hz.y - 4.7f && hT < hz.y) { heroHurtHaz(hz.x + 1f); return; }
            } else if (hz.kind == 2) {    // saw
                float sx = sawCenterX(hz), sy = hz.y - 1.45f;
                float dx = hx - sx, dy = (hy - 2.2f) - sy;
                if (dx * dx + dy * dy < 2.7f * 2.7f) { heroHurtHaz(sx); return; }
            } else if (hz.kind == 4) {    // v1.4 vine column (§2.1): live only in
                                          // its hold window — the warning sprout is harmless
                float age = time - hz.phase;
                if (age >= 0.8f && age <= 3.0f && hR > hz.x + 0.2f && hL < hz.x + hz.w - 0.2f
                        && hy > hz.y - 3.5f && hy <= hz.y + 0.4f) { heroHurtHaz(hz.x + hz.w / 2f); return; }
            }
        }
    }
    /** v1.1 (BOSS_DESIGN §3): a bossHz hazard is LIVE only while the fight
     *  runs at or past its phase — and never during the ROAR or the DYING
     *  beat (the roar is a breather; incoming hazards only warn). */
    /** v1.6 (§2.4): while the Forgemaster's FLARE burns, the arena floor
     *  is flame — hazard-class (Aegis may absorb the one hit; the guard
     *  never blocks hazard flame) — except the two marked grates, the
     *  perches/plats, and the air itself. Leo and Furnace-Charm owners
     *  are vent-family immune, exactly as at a fire vent (§2.5). One hit
     *  per flare. */
    void checkFlare() {
        if (!boss.present || boss.cfg != BOSS_FORGE || !boss.active || boss.dead) return;
        if (boss.flareT <= 0f || boss.flareHit || invT > 0 || levelDone) return;
        if (boss.st == 7 || boss.st == 8) return;
        if (heroChar == CH_BOLT || gearOn(G_CHARM)) return;   // vent family
        if (!hOnGround) return;                               // airborne at the whistle: safe
        if (standPlat != null && standPlat.y < groundY - 1f) return;   // on a perch/plat above the floor
        if (hx + 2.6f < boss.gateX || hx > boss.wallX) return;   // outside the arena floor
        float hcx = hx + 1.3f;
        forgeGrate(0, grateTmpA); forgeGrate(1, grateTmpB);
        if (hcx >= grateTmpA[0] && hcx <= grateTmpA[1]) return;
        if (hcx >= grateTmpB[0] && hcx <= grateTmpB[1]) return;
        boss.flareHit = true;
        heroHurtHaz(boss.cx());
    }
    boolean bossHzLive(Haz hz) {
        if (hz.bossHz == 0) return true;
        return boss.present && boss.active && !boss.dead && boss.st != 7 && boss.st != 8
                && bossPhase() >= hz.bossHz;
    }
    boolean ventFlaming(Haz hz) { float c = (time + hz.phase) % 2.6f; return c < 1.1f; }
    boolean ventWarning(Haz hz) { float c = (time + hz.phase) % 2.6f; return c >= 2.15f; }
    float sawCenterX(Haz hz) { return hz.x + 1.5f + ping01(time * 0.22f + hz.phase) * hz.w; }

    /** v0.5 contact rules. THE STOMP-DAMAGE FIX: the old test read hvy AFTER
     *  the floor resolution in updateLevel had already zeroed it on a ground
     *  landing (and prevHy could tunnel past a 1.1-cell tolerance at high fall
     *  speeds / long frames), so clean top landings hurt. The stomp test now
     *  uses fallVy / fallPrevFeet — the impact velocity and the feet position
     *  at the START of the impact frame, captured before the floor runs — and
     *  asks: was he falling, and were his feet at/above the enemy's upper
     *  third when the frame began? Generous on purpose: a clean top landing
     *  NEVER hurts, for every stompable kind. */
    void checkEnemyContacts() {
        if (levelDone) return;
        if (dashT > 0) return;   // v0.9: Vex's dash passes through enemies unharmed
        if (invT > 0 && starT <= 0) return;
        List<Enemy> snapshot = new ArrayList<>(enemies);   // heroHurt may rebuild the level mid-check
        for (Enemy e : snapshot) {
            if (e.state == 5 || e.state == 4 || e.state == 7 || e.state == 8) continue;   // gone/downed/carried/flipping
            float eL = e.x, eR = e.x + 4.4f, eFeet = e.feetY(time), eTop = eFeet - 3.7f;
            if (hx + 1.2f < eL + 0.3f || hx - 1.2f > eR - 0.3f) continue;
            if (hy < eTop - 0.9f || hy - 4.4f > eFeet + 0.3f) continue;
            boolean stomp = fallVy > 0.5f && fallPrevFeet <= eTop + 1.7f;
            // ----- Star Spark: touch defeats (still shells get kicked instead) -----
            if (starT > 0) {
                if (e.state == 1) kickShell(e, hx < e.x + 2.2f ? 1 : -1);
                else { defeatEnemy(e); sfx(Snd.KILL0); buzz(30); }
                continue;
            }
            if (e.state == 1) {                                        // still shell: stomp or walk-in KICKS it
                if (stomp) { kickShell(e, hFace ? 1 : -1); e.bubble = "GO!"; e.bubbleT = 0.8f; hvy = -12f; }
                else kickShell(e, hx < e.x + 2.2f ? 1 : -1);
                continue;
            }
            if (e.state == 2) {                                        // sliding shell
                if (stomp) {           // stomp STOPS it dead — never hurts from the top
                    e.state = 1; e.stateT = 12f; hvy = -12f;
                    sfx(Snd.STOMP); buzz(30); hintStompDone = true;   // v0.7
                    e.bubble = "STOP!"; e.bubbleT = 0.7f;
                    spawnDust(e.x + 2, e.surfY);
                } else { contactHurt(e.x + 2.2f, e); return; }               // side contact hurts (classic)
                continue;
            }
            if (e.kind == EK_SPIKY) {
                if (stomp) { hvy = -13f; hvx = hx < e.x + 2.2f ? -8f : 8f; e.bubble = "CLANG!"; e.bubbleT = 0.8f; spawnSpark(hx, eTop, 0xFFFFD23F); sfx(Snd.BUMP); }
                else { contactHurt(e.x + 2.2f, e); return; }
                continue;
            }
            if (e.kind == EK_BOT) {
                if (e.state == 3) {                                    // paused, spikes out
                    if (stomp && bigT > 0) { defeatEnemy(e); hvy = -13f; sfx(Snd.STOMP); buzz(30); hintStompDone = true; }        // BIG stomp crushes it anyway
                    else if (stomp) { hvy = -13f; e.bubble = "CLANG!"; e.bubbleT = 0.8f; sfx(Snd.BUMP); }
                    else { contactHurt(e.x + 2.2f, e); return; }
                } else if (stomp) {                                    // moving bot: stomp powers it down
                    e.state = 4; e.stateT = 3f; e.bubble = "ZZT..."; e.bubbleT = 1f; hvy = -13f; addCoins(1);
                    sfx(Snd.STOMP); buzz(30); hintStompDone = true;   // v0.7
                    for (int i = 0; i < 6; i++) spawnSpark(e.x + 2.2f, eTop, 0xFF7CFC98);
                } else { contactHurt(e.x + 2.2f, e); return; }
                continue;
            }
            // turtle family (walker / speeder / hopper / winged / charger):
            // a stomp flips it into its shell and it STAYS there — no flying.
            if (stomp) {
                if (e.kind == EK_WINGED) e.surfY = eFeet;              // shelled where it flew
                e.state = 1; e.stateT = 12f; e.bubble = "!"; e.bubbleT = 0.9f; hvy = -13f;
                sfx(Snd.STOMP); buzz(30); hintStompDone = true;       // v0.7
                for (int i = 0; i < 4; i++) spawnDust(e.x + 2 + (i - 1.5f), e.surfY);
            } else { contactHurt(e.x + 2.2f, e); return; }
        }
    }

    /** Send a still shell sliding (kick speed 26). */
    void kickShell(Enemy e, float dir) {
        e.state = 2; e.slideV = 26f; e.dir = dir;
        sfx(Snd.KICK); buzz(40);   // v0.7
        spawnDust(e.x + 2, e.surfY);
    }

    /** v0.5: B button shell handling. Carrying -> THROW (slide at 30 in the
     *  facing direction). Next to a still shell -> PICK UP (carried overhead).
     *  Returns true when the press was consumed by a shell action. */
    boolean tryShellB() {
        if (carrying != null) {
            Enemy e = carrying; carrying = null;
            e.state = 2; e.slideV = 30f; e.dir = hFace ? 1 : -1;
            e.surfY = hy;
            e.x = hFace ? hx + 1.2f : hx - 5.6f;
            e.bubble = "THROW!"; e.bubbleT = 0.7f;
            spawnDust(e.x + 2, e.surfY);
            sfx(Snd.KICK); buzz(40); hintShellDone = true;   // v0.7
            return true;
        }
        for (Enemy e : enemies) {
            if (e.state != 1) continue;
            if (Math.abs((e.x + 2.2f) - hx) < 4.4f && Math.abs(e.surfY - hy) < 3.4f) {
                e.state = 7; carrying = e;
                e.bubble = "GOT IT!"; e.bubbleT = 0.7f;
                sfx(Snd.TAP); buzz(40); hintShellDone = true;   // v0.7
                return true;
            }
        }
        return false;
    }

    /** v0.5: defeat an enemy — it flips over and falls off the screen, +1 coin.
     *  Used by sliding shells, the Star Spark, and big stomps on a paused Gear-Bot. */
    void defeatEnemy(Enemy e) {
        if (e.state == 5 || e.state == 8) return;
        if (carrying == e) carrying = null;
        e.state = 8; e.deadVy = -23f; e.deadDy = 0f;
        addCoins(1);
        spawnCoinPop(e.x + 2.2f, e.feetY(time) - 4.2f);
        for (int i = 0; i < 6; i++) spawnSpark(e.x + 2.2f, e.feetY(time) - 2f, 0xFFFF9F1C);
    }

    /** v0.5: a SLIDING shell rolls through other enemies: active ones are
     *  defeated (flip off, +1 coin each), still shells get kicked onward. */
    void shellVsEnemies() {
        for (Enemy s : enemies) {
            if (s.state != 2) continue;
            for (Enemy o : enemies) {
                if (o == s || o.state == 5 || o.state == 7 || o.state == 8) continue;
                if (Math.abs((o.x + 2.2f) - (s.x + 2.2f)) > 4.3f) continue;
                if (Math.abs(o.feetY(time) - s.surfY) > 3.2f) continue;
                if (o.state == 1) {   // chain-kick a still shell
                    o.state = 2; o.slideV = 26f; o.dir = s.dir;
                    spawnDust(o.x + 2, o.surfY);
                } else {
                    shellCombo = Math.min(shellCombo + 1, 6);          // v0.7: pitch climbs per chain kill
                    sfx(Snd.KILL0 + Math.min(shellCombo - 1, 5));
                    buzz(30);
                    defeatEnemy(o);
                }
            }
        }
        // v0.9/v1.1: a sliding shell hurts KING GEAR in ANY state except the
        // roar / the death beat (his core language, BOSS_DESIGN §3). The
        // surface test now accepts the perch lanes too (surfY down to
        // groundY-10), not just the floor — a shell kicked along a perch
        // into his crown still counts. The bridge lane (-13) stays out.
        if (boss.present && boss.active && !boss.dead && boss.invulnT <= 0
                && boss.st != 7 && boss.st != 8
                && !(boss.cfg == BOSS_GALE && boss.yOff < -6.5f)) {   // v1.6 §2.3: airborne, floor shells pass UNDER the hawk — only the taunt, the crash and the low swoop are shellable
            for (Enemy s : enemies) {
                if (s.state != 2) continue;
                if (Math.abs((s.x + 2.2f) - boss.cx()) > boss.bodyW / 2f + 2.4f) continue;
                if (s.surfY < groundY - 10f || s.surfY > groundY + 3.5f) continue;
                s.state = 1; s.stateT = 12f;   // the shell stops dead against him
                if (boss.cfg == BOSS_VOLT && boss.st == 11) voltBackfire();   // v1.4 §2.2: shelling the overcharge backfires — a stun, not a hit
                else bossHit(true);
                break;
            }
        }
    }

    // ================= v1.1 KING GEAR — THE REAL FINALE =================
    // Mechanics/arena/tuning per assets-src/rendered-boss/BOSS_DESIGN.md;
    // sprite wiring per WIRING.md in the same folder.
    LObj bossShellObj(float x, float y) {
        LObj o = new LObj(O_ENEMY, x, y);
        o.variant = EK_WALKER;
        return o;
    }
    /** Crossing the trigger slams a 9-high gate of solids down behind the
     *  hero, registers Nova's climb column on it (§1.2 — at slam time, so
     *  the invisible wall can't be climbed before it exists), sets the
     *  checkpoint (§5) and wakes the boss with his ROAR intro. The flag
     *  wall (authored solids at wallX) only crumbles when he falls, and is
     *  deliberately never climb-registered. */
    void bossTriggerCheck() {
        if (boss.active || boss.dead) return;
        if (hx > boss.gateX + 3) {
            boss.active = true;
            bossCheckpoint = true;   // §5: from here, death respawns at the gate
            for (int i = 0; i < 3; i++) {
                Solid s = new Solid(); s.x = boss.gateX; s.y = groundY - 3f * (i + 1); solids.add(s);
            }
            climbRects.add(new float[]{boss.gateX, groundY - 9f, boss.gateX + 1f, groundY});
            boss.st = 7;   // ROAR
            if (bossDeaths == 0) {
                boss.stT = 1.0f;
                boss.bubble = BOSS_ROAR[boss.cfg]; boss.bubbleT = 1.0f;
                bossBanner(BOSS_NAME[boss.cfg], BOSS_SUB[boss.cfg], 2.4f);
                sfx(Snd.FANFARE);
            } else {   // §5: the short re-intro — no fanfare, straight back in
                boss.stT = 0.7f;
                boss.bubble = "YOU AGAIN?"; boss.bubbleT = 0.9f;
                bossBanner(BOSS_NAME[boss.cfg], null, 1.2f);
                sfx(Snd.BUMP);
            }
            buzz(120);
        }
    }
    void bossStun() {
        boss.st = 3; boss.stT = bossStunT();
        boss.bubble = "STUNNED!"; boss.bubbleT = 1.2f;
        bossShakeT = 0.15f;   // §6.2: the stun slam shakes — the scrape never does
        sfx(Snd.BUMP); buzz(80);
        for (int i = 0; i < 8; i++) spawnSpark(boss.cx(), boss.top(), 0xFFFFD23F);
        if (boss.cfg == BOSS_BRAMBLE) wiltVines();   // v1.4 §2.1: the stun wilts every live vine — the arena resets
    }
    /** A charge reaches a wall: with charges left it's the SCRAPE (sparks,
     *  a bark, a 0.4s pause — NO stun, NO shake); on the last charge it's
     *  the stun that opens his core. */
    void bossWallHit() {
        boss.chargesLeft--;
        if (boss.chargesLeft > 0) {
            boss.st = 9; boss.stT = 0.4f;
            boss.bubble = "GRAH!"; boss.bubbleT = 0.4f;
            sfx(Snd.BUMP); buzz(40);
            float sx = boss.dir < 0 ? boss.x : boss.x + 8.8f;
            for (int i = 0; i < 6; i++) spawnSpark(sx, groundY - 3f, 0xFFFFD23F);
        } else bossStun();
    }
    void updateBoss(float dt) {
        if (!boss.active || boss.dead) return;
        if (boss.invulnT > 0) boss.invulnT -= dt;
        if (boss.hitT > 0) boss.hitT -= dt;
        if (boss.bubbleT > 0) boss.bubbleT -= dt;
        int ph = bossPhase();
        // v1.4 §2.1: Brambleback's vines grow on a 6s clock while he
        // fights — never during the stun (the stun WILTS them), the roar
        // or the death beat. Spent vines age out in the same pass.
        if (boss.cfg == BOSS_BRAMBLE && boss.st != 3 && boss.st != 7 && boss.st != 8) {
            boss.vineT -= dt;
            if (boss.vineT <= 0) { boss.vineT = 6f; spawnVines(); }
        }
        for (int i = hazards.size() - 1; i >= 0; i--) {
            Haz hz = hazards.get(i);
            if (hz.kind == 4 && time - hz.phase > 3.0f) hazards.remove(i);
        }
        // v1.6 §2.3: Galehawk's gust scheduler — a 9s cycle: 1s of
        // streamer warning at 4s, a 3s gust at 5s, then calm. Direction
        // alternates per gust, counted off the cycle index (first L).
        if (boss.cfg == BOSS_GALE && boss.st != 7 && boss.st != 8) {
            float prevCyc = boss.gustT % 9f;
            boss.gustT += dt;
            float cyc = boss.gustT % 9f;
            int gustIdx = (int) (boss.gustT / 9f);
            boss.windWarn = cyc >= 4f && cyc < 5f;
            boss.windForce = cyc >= 5f && cyc < 8f ? (gustIdx % 2 == 0 ? -9f : 9f) : 0f;
            if (boss.windWarn && prevCyc < 4f) sfx(Snd.POWER);   // the streamers snap — the warning IS the sound
        }
        // v1.6 §2.4: the Forgemaster's heat gauge — fills over the phase
        // cycle (12/11/10s), then the FLARE burns the floor for 1.6s.
        if (boss.cfg == BOSS_FORGE && boss.st != 7 && boss.st != 8) {
            if (boss.flareT > 0) boss.flareT -= dt;
            else {
                boss.heatT += dt;
                if (boss.heatT >= flareCycle()) {
                    boss.heatT = 0f; boss.flareT = 1.6f; boss.flareHit = false;
                    boss.bubble = "FLARE!"; boss.bubbleT = 0.8f;
                    sfx(Snd.POWER); buzz(70);
                }
            }
        }
        // §3 Meltdown minion: a Walker drops in at phase start (see bossHit)
        // and every 22s after — never while he's stunned or exposed.
        if (ph == 3 && boss.st != 3 && boss.st != 6 && boss.st != 7 && boss.st != 8) {
            boss.minionT -= dt;
            if (boss.minionT <= 0) { spawnMinion(); boss.minionT = 22f; }
        }
        boss.stT -= dt;
        switch (boss.st) {
            case 7:   // ROAR (intro + phase breaks): invulnerable, contact off
                if (boss.stT <= 0) { boss.st = 0; boss.stT = 1.2f; }
                break;
            case 8:   // DYING: the 1.6s defeat beat — core sparks, then the wall crumbles
                boss.dieSparkT -= dt;
                if (boss.dieSparkT <= 0) {
                    boss.dieSparkT = 0.2f;
                    spawnSpark(boss.cx() + (float) (Math.random() - 0.5) * 7f,
                            boss.top() + 2.2f + (float) (Math.random() - 0.5) * 3f, 0xFFFFD23F);
                }
                if (boss.stT <= 0) bossDie();
                break;
            case 0:   // walk toward the hero (phase speeds per §2)
                if (boss.cfg == BOSS_GALE) { galePatrol(dt); break; }   // v1.6 §2.3: the hawk never walks — he patrols
                if (boss.cfg == BOSS_FORGE && forgePhase() >= 2) {   // v1.6 §2.4: Gear Toss from phase 2, every 2.8s while walking
                    boss.tossT -= dt;
                    if (boss.tossT <= 0) { boss.st = 10; boss.tossN = 1; boss.tossRelT = 0f; boss.stT = 0.5f; break; }
                }
                boss.dir = hx < boss.cx() ? -1 : 1;
                boss.x += boss.dir * bossWalkSpd() * dt;
                boss.x = Math.max(boss.arenaX0, Math.min(boss.arenaX1, boss.x));
                boss.legPh += dt * 8;
                if (ph >= 2) {   // Gear Toss: the timer runs only while walking
                    boss.tossT -= dt;
                    if (boss.tossT <= 0) {
                        boss.st = 10; boss.tossN = ph == 3 ? 2 : 1; boss.tossRelT = 0f;
                        boss.stT = ph == 3 ? 0.75f : 0.5f;
                        break;
                    }
                }
                if (boss.cfg == BOSS_VOLT) {   // v1.4 §2.2: the crab's two clocks
                    boss.tossT -= dt;
                    if (boss.tossT <= 0) {   // Shard Toss: the raised claw flings a crystal
                        boss.st = 10; boss.tossN = 1; boss.tossRelT = 0f; boss.stT = 0.5f;
                        break;
                    }
                    boss.ocT -= dt;
                    if (boss.ocT <= 0) {   // OVERCHARGE: he stops and swells for 4.0s
                        boss.st = 11; boss.stT = 4.0f;
                        boss.bubble = "CHARGING!"; boss.bubbleT = 1.2f;
                        sfx(Snd.POWER); buzz(60);
                        break;
                    }
                }
                if (boss.stT <= 0 && Math.abs(hx - boss.cx()) < 17) {
                    boss.teleN++;
                    boss.st = 1; boss.stT = bossTeleT();
                    int planned = (ph >= 2 && boss.teleN % 2 == 0) ? 2 : 1;
                    boss.bubble = planned == 2 ? "!!" : "!";   // the double charge is CALLED (§3)
                    boss.bubbleT = bossTeleT();
                }
                break;
            case 10:  // GEAR TOSS wind-up: gears leave at 0.3s, the P3 second at +0.25s
                if (boss.cfg == BOSS_VOLT) {   // v1.4: the Shard Toss rides the same
                                               // wind-up state — one crystal, out at 0.3s
                    boss.tossRelT += dt;
                    if (boss.tossN > 0 && boss.tossRelT >= 0.3f) { fireShard(); boss.tossN--; }
                    if (boss.stT <= 0) { boss.st = 0; boss.stT = 1.0f; boss.tossT = 3.0f; }
                    break;
                }
                boss.tossRelT += dt;
                // v1.5 DRIVE-BY FIX (latent v1.1 bug, flagged in v1.4's
                // README): the FIRST gear leaves at 0.3s in both phases and
                // only P3's second gear waits for 0.55s (0.3 + 0.25 apart,
                // per BOSS_DESIGN §3.6). The old test keyed 0.3s on
                // tossN == 2, so a P2 wind-up (tossN 1, stT 0.5s) expired
                // before its 0.55s threshold and P2 tosses never fired.
                if (boss.tossN > 0 && boss.tossRelT >= (ph == 3 && boss.tossN == 1 ? 0.55f : 0.3f)) { fireGear(); boss.tossN--; }
                if (boss.stT <= 0) { boss.st = 0; boss.stT = 1.0f; boss.tossT = ph == 2 ? 2.6f : 2.1f; if (boss.cfg == BOSS_FORGE) boss.tossT = 2.8f; }   // v1.6 §2.4: the Forgemaster's own toss cadence
                break;
            case 11:  // v1.4 VOLTCLAW OVERCHARGE (§2.2): 4.0s of swelling —
                      // a shell now BACKFIRES him into a stun (shellVsEnemies);
                      // completing the charge DISCHARGES: shockwaves both
                      // ways and the dark lifts for a second.
                if (boss.stT <= 0) {
                    spawnWaves();
                    bossDarkFlashT = 1.0f;
                    bossShakeT = 0.2f;
                    boss.bubble = "DISCHARGE!"; boss.bubbleT = 1.0f;
                    sfx(Snd.BUMP); buzz(90);
                    boss.st = 0; boss.stT = 1.2f; boss.ocT = 14f;
                }
                break;
            case 1:   // telegraph (he shakes — jump on a perch or bait the wall)
                if (boss.stT <= 0) {
                    boss.st = 2; boss.dir = hx < boss.cx() ? -1 : 1;
                    boss.chargesLeft = (ph >= 2 && boss.teleN % 2 == 0) ? 2 : 1;
                }
                break;
            case 2:   // CHARGE — a wall ends it: scrape (charges left) or stun
                if (boss.cfg == BOSS_GALE) { galeDive(dt); break; }   // v1.6 §2.3: the hawk's charge is the swoop
                boss.x += boss.dir * bossChargeSpd() * dt;
                boss.legPh += dt * 20;
                if ((int) (time * 10) % 2 == 0) spawnDust(boss.cx(), groundY);
                if (boss.dir < 0 && boss.x <= boss.arenaX0) { boss.x = boss.arenaX0; bossWallHit(); }
                else if (boss.dir > 0 && boss.x >= boss.arenaX1) { boss.x = boss.arenaX1; bossWallHit(); }
                break;
            case 9:   // SCRAPE pause: he rebounds straight back into the charge
                if (boss.stT <= 0) { boss.dir = -boss.dir; boss.st = 2; }
                break;
            case 3:   // stunned: the core is FLARED — stomp him or shell him
                if (boss.stT <= 0) {
                    boss.cycles++;   // a cycle ends when a stun ends (§3)
                    if (boss.cfg == BOSS_BRAMBLE) {   // v1.4 §2.1: every 2nd cycle is the Seed Hop
                        if (boss.cycles % 2 == 0) { boss.st = 4; boss.vy = -26f; }
                        else { boss.st = 0; boss.stT = 1.4f; }
                    } else if (boss.cfg == BOSS_VOLT) {   // v1.4 §2.2: no hop — back to the scuttle
                        boss.st = 0; boss.stT = 1.2f;
                    } else if (boss.cfg == BOSS_GALE) {   // v1.6 §2.3: the crash ends — climb back to the patrol line
                        boss.st = 13;
                    } else if (ph == 3 && boss.cycles % 3 == 0) {   // every 3rd Meltdown cycle: CORE SLAM
                        boss.st = 5; boss.slamPh = 0; boss.vy = -34f;
                        boss.slamTgtX = (boss.arenaX0 + boss.arenaX1) * 0.5f - 4f;
                    } else if (ph == 1 && boss.cycles % 2 != 0) { boss.st = 0; boss.stT = 1.4f; }
                    else { boss.st = 4; boss.vy = -26f; }   // Gear Drop hop
                }
                break;
            case 5:   // CORE SLAM: rise toward centre, hang with the core
                      // FLARED (stompable), then slam — shockwave + EXPOSED
                if (boss.slamPh == 0) {
                    boss.vy = Math.min(-8f, boss.vy + 62f * dt);
                    boss.yOff += boss.vy * dt;
                    float dx = boss.slamTgtX - boss.x;
                    boss.x += Math.max(-10f * dt, Math.min(10f * dt, dx));
                    if (boss.vy >= -8.5f) { boss.slamPh = 1; boss.stT = 0.3f; }
                } else if (boss.slamPh == 1) {
                    if (boss.stT <= 0) { boss.slamPh = 2; boss.vy = 42f; }
                } else {
                    boss.yOff += boss.vy * dt;
                    if (boss.yOff >= 0) {
                        boss.yOff = 0; boss.st = 6; boss.stT = 2.2f;   // EXPOSED
                        spawnWaves();
                        bossShakeT = 0.25f;
                        sfx(Snd.BUMP); buzz(90);
                        boss.bubble = "CORE OPEN!"; boss.bubbleT = 1.0f;
                    }
                }
                break;
            case 6:   // EXPOSED: the slam's reward — stomp or shell the flared core
                if (boss.stT <= 0) { boss.st = 0; boss.stT = 1.2f; }
                break;
            case 4:   // hop — Gear Drop: on landing he drops two fresh shells (ammo);
                      // v1.4: Brambleback's hop is the SEED HOP (minion + vines, §2.1)
                boss.vy = Math.min(40f, boss.vy + 62f * dt);
                boss.yOff += boss.vy * dt;
                if (boss.yOff >= 0) {
                    boss.yOff = 0;
                    if (boss.cfg == BOSS_BRAMBLE) seedHopLand(); else bossDropShells();
                    boss.st = 0; boss.stT = 1.4f;
                }
                break;
            case 12:  // v1.6 GALEHAWK TAUNT (§2.3): he lands GOLD and grounded
                      // for 2.6s — shells hurt him, stomps bounce off the shell
                if (boss.yOff < 0f) { boss.yOff = Math.min(0f, boss.yOff + 26f * dt); boss.stT = 2.6f; }
                if (boss.stT <= 0 && boss.yOff >= 0f) boss.st = 13;
                break;
            case 13:  // v1.6 GALEHAWK RISE: climb back to the patrol baseline, then patrol
                boss.yOff -= 16f * dt;
                if (boss.yOff <= -11f) { boss.yOff = -11f; boss.st = 0; boss.stT = 0.9f; }
                break;
        }
    }
    /** v1.6 (§2.3): Galehawk's patrol — a sine flight across the arena
     *  top (baseline groundY-11, amplitude 1.5, config walk speed 5.5),
     *  bouncing at the lane ends. The telegraph trigger is the shared
     *  proximity rule, gated to the low half of the bob so a dive always
     *  starts readable; every 3rd completed dive cycle lands the TAUNT
     *  instead (the shell window the design guarantees). */
    void galePatrol(float dt) {
        boss.yOff = -11f + (float) Math.sin(time * 1.6f) * 1.5f;
        boss.x += boss.dir * bossWalkSpd() * dt;
        if (boss.x <= boss.arenaX0) { boss.x = boss.arenaX0; boss.dir = 1; }
        if (boss.x >= boss.arenaX1) { boss.x = boss.arenaX1; boss.dir = -1; }
        boss.legPh += dt * 10;
        if (boss.galeCycles >= 3) {
            boss.galeCycles = 0;
            boss.st = 12; boss.stT = 2.6f;
            boss.bubble = "TAUNT!"; boss.bubbleT = 1.0f;
            return;
        }
        if (boss.stT <= 0 && boss.yOff <= -9.5f && Math.abs(hx - boss.cx()) < 17) {
            boss.teleN++;
            boss.st = 1; boss.stT = bossTeleT();
            boss.bubble = "!"; boss.bubbleT = bossTeleT();
            sfx(Snd.POWER);
        }
    }
    /** v1.6 (§2.3): the DIVE — a swoop at dive speed 24, descending to
     *  deck level at 30/s. If the swoop's line crosses the deck mast LOW
     *  (body centre below 6.2 cells of clearance), he CLIPS it: the crash
     *  is the FLARED stun. Reaching a lane end completes the dive. */
    void galeDive(float dt) {
        float prevCx = boss.cx();
        boss.x += boss.dir * bossChargeSpd() * dt;
        boss.yOff = Math.min(0f, boss.yOff + 30f * dt);
        boss.legPh += dt * 20;
        float mastCx = boss.mastX + 1.5f;
        if (boss.mastX > -100f && boss.yOff > -6.2f && prevCx != boss.cx()
                && (prevCx - mastCx) * (boss.cx() - mastCx) <= 0f) {
            boss.yOff = 0f;
            bossStun();   // st 3, the config crash stun (3.0s) — shake + sparks ride along
            boss.bubble = "CRASHED!"; boss.bubbleT = 1.2f;
            boss.galeCycles++;
            return;
        }
        if ((boss.dir < 0 && boss.x <= boss.arenaX0) || (boss.dir > 0 && boss.x >= boss.arenaX1)) {
            boss.x = Math.max(boss.arenaX0, Math.min(boss.arenaX1, boss.x));
            boss.galeCycles++;
            boss.st = 13;   // the dive completes: climb back to the patrol line
        }
    }
    /** §3 Gear Toss: lobbed at the hero's position AT RELEASE — a fixed
     *  0.85s flight, so the landing spot is readable and dodgeable. */
    void fireGear() {
        BossShot s = new BossShot();
        s.x = boss.cx() + boss.dir * 2.5f; s.y = boss.top() + 1.0f;
        float tx = hx, ty = hy - 2.2f, T = 0.85f;
        s.vx = (tx - s.x) / T;
        s.vy = (ty - s.y) / T - 0.5f * 62f * T;
        bossShots.add(s);
        sfx(Snd.BUMP);
    }
    /** v1.4 §2.2 Shard Toss: Voltclaw's crystal — the Gear Toss arc with a
     *  shard's face: same fixed 0.85s flight at where the hero WAS, same
     *  contact class. One every ~3s while he scuttles. */
    void fireShard() {
        BossShot s = new BossShot();
        s.kind = 1;
        s.x = boss.cx() + boss.dir * 2.5f; s.y = boss.top() + 1.0f;
        float tx = hx, ty = hy - 2.2f, T = 0.85f;
        s.vx = (tx - s.x) / T;
        s.vy = (ty - s.y) / T - 0.5f * 62f * T;
        bossShots.add(s);
        sfx(Snd.BUMP);
    }
    /** v1.4 §2.1: two vine sprouts push up from floor cracks on the hero's
     *  half of the arena — the two cracks nearest him. A vine is a Haz
     *  kind 4 whose phase stores its spawn time: 0.8s of harmless warning
     *  sprout, then a 3.5-high thorn column until 3.0s, then it wilts. */
    void spawnVines() {
        float[] cracks = {boss.arenaX0 + 3f, boss.arenaX0 + 9f, boss.arenaX0 + 15f, boss.arenaX0 + 21f};
        float hcx = hx + 1f;
        int first = -1, second = -1;
        for (int i = 0; i < cracks.length; i++) {
            if (vineLiveAt(cracks[i])) continue;
            if (first < 0 || Math.abs(cracks[i] + 1f - hcx) < Math.abs(cracks[first] + 1f - hcx)) { second = first; first = i; }
            else if (second < 0 || Math.abs(cracks[i] + 1f - hcx) < Math.abs(cracks[second] + 1f - hcx)) second = i;
        }
        if (first >= 0) addVine(cracks[first]);
        if (second >= 0) addVine(cracks[second]);
    }
    boolean vineLiveAt(float x) {
        for (Haz hz : hazards) if (hz.kind == 4 && Math.abs(hz.x - x) < 0.5f) return true;
        return false;
    }
    void addVine(float x) {
        Haz hz = new Haz(); hz.kind = 4; hz.x = x; hz.y = groundY; hz.w = 2; hz.phase = time;
        hazards.add(hz);
        sfx(Snd.SPRING);
    }
    /** v1.4 §2.1: the stun (and the death) wilts every live vine at once —
     *  the arena resets around the opening. */
    void wiltVines() {
        for (int i = hazards.size() - 1; i >= 0; i--)
            if (hazards.get(i).kind == 4) hazards.remove(i);
    }
    /** v1.4 §2.1 Seed Hop landing: one Walker minion on the far side of
     *  him (the renewable shell supply — stomp it, shell him) plus a
     *  fresh vine pair sprouting with it. Max one live arena minion. */
    void seedHopLand() {
        boolean minionLive = false;
        for (Enemy e : enemies)
            if (e.kind == EK_WALKER && e.state != 5 && e.x > boss.gateX && e.x < boss.wallX) minionLive = true;
        if (!minionLive) {
            float mx = hx < boss.cx() ? boss.x + boss.bodyW + 3f : boss.x - 8f;
            mx = Math.max(boss.arenaX0 + 1f, Math.min(boss.arenaX1 + boss.bodyW - 5f, mx));
            Enemy e = makeEnemy(bossShellObj(mx, groundY), curLevel);
            e.state = 0;
            enemies.add(e);
        }
        spawnVines();
        boss.vineT = 6f;
        sfx(Snd.BUMP);
    }
    /** v1.4 §2.2: a shell into the overcharge BACKFIRES — no damage, but
     *  the core blows open: a 3.2s FLARED stun (the cycle's opening), and
     *  the charge clock restarts. */
    void voltBackfire() {
        boss.st = 3; boss.stT = 3.2f;
        boss.bubble = "BACKFIRE!"; boss.bubbleT = 1.2f;
        boss.ocT = 14f;
        bossShakeT = 0.15f;
        sfx(Snd.BUMP); buzz(90);
        for (int i = 0; i < 10; i++) spawnSpark(boss.cx(), boss.top() + 1f, 0xFF7FF3FF);
    }
    void updateBossShots(float dt) {
        for (int i = bossShots.size() - 1; i >= 0; i--) {
            BossShot s = bossShots.get(i);
            s.vy += 62f * dt; s.x += s.vx * dt; s.y += s.vy * dt; s.spin += dt * 9f;
            boolean dead = s.y >= groundY || s.x < boss.gateX || s.x > boss.wallX + 3f;
            if (!dead && dashT <= 0 && invT <= 0) {   // contact-class: dash passes through (§4)
                float dx = (hx + 1f) - s.x, dy = (hy - 2.2f) - s.y;
                if (dx * dx + dy * dy < 5.3f) { contactHurt(s.x, null); dead = true; }
            }
            if (dead) {
                for (int k = 0; k < 4; k++) spawnSpark(s.x, Math.min(s.y, groundY - 0.5f), 0xFFFFD23F);
                bossShots.remove(i);
            }
        }
    }
    /** §3 shockwave: floor-hugging, hazard-class — Gearbeard's guard does
     *  NOT block it; only height does (a plat, a perch, a jump). */
    void spawnWaves() {
        Wave l = new Wave(); l.x = boss.x + 0.5f; l.dir = -1; bossWaves.add(l);
        Wave r = new Wave(); r.x = boss.x + boss.bodyW - 0.5f; r.dir = 1; bossWaves.add(r);
    }
    void updateWaves(float dt) {
        for (int i = bossWaves.size() - 1; i >= 0; i--) {
            Wave w = bossWaves.get(i);
            w.x += w.dir * 14f * dt;
            if (w.x < boss.gateX + 1f || w.x > boss.wallX - 0.5f) { bossWaves.remove(i); continue; }
            if (invT <= 0 && hy > groundY - 1.2f && Math.abs((hx + 1f) - w.x) < 1.7f) {
                heroHurtHaz(w.x);   // v1.2: hazard-class (Aegis-absorbable) — the shockwave is arena furniture, not contact
                bossWaves.remove(i);
            }
        }
    }
    /** §3 Meltdown minion: max one live arena Walker. It drops at the
     *  arena's left floor (gateX+16), clear of the cracked deck, so it
     *  patrols the fight floor — never the deck. */
    void spawnMinion() {
        for (Enemy e : enemies)
            if (e.kind == EK_WALKER && e.state != 5 && e.state != 7 && e.state != 8
                    && e.x > boss.gateX && e.x < boss.wallX) return;
        Enemy e = makeEnemy(bossShellObj(boss.gateX + 16f, groundY - 12f), curLevel);
        e.state = 0;
        enemies.add(e);
        sfx(Snd.BUMP);
    }
    void bossDropShells() {
        // §3 shell economy: at 4+ live shells in the arena the drop pays out
        // coins instead — the floor can never drown in ammo.
        int live = 0;
        for (Enemy e : enemies)
            if ((e.state == 1 || e.state == 2) && e.x > boss.gateX && e.x < boss.wallX + 8) live++;
        if (live >= 4) {
            for (int i = 0; i < 2; i++) {
                CoinP cp = new CoinP();
                cp.x = Math.max(boss.arenaX0 + 1, Math.min(boss.arenaX1, boss.x + (i == 0 ? -5 : 13)));
                cp.y = groundY - 2f;
                coinPs.add(cp);
            }
            sfx(Snd.BUMP);
            return;
        }
        for (int i = 0; i < 2; i++) {
            float sx = i == 0 ? Math.max(boss.arenaX0 + 1, boss.x - 7) : Math.min(boss.wallX - 5, boss.x + 11);
            Enemy e = makeEnemy(bossShellObj(sx, groundY), curLevel);
            e.state = 1; e.stateT = 12f;   // arrives as a still shell, ready to kick
            enemies.add(e);
        }
        sfx(Snd.BUMP);
    }
    /** A hit on the boss. Callers enforce the core language (§3): a sliding
     *  shell any time the core isn't dark, a stomp only while it's FLARED.
     *  King Gear: 9 HP, hits at 6 and 3 break into the ROAR phase change;
     *  v1.4: the sub-bosses take their config HP with no phase breaks. The
     *  last hit starts the DYING beat. Every hit: hit-stop + recoil. */
    void bossHit(boolean byShell) {
        if (boss.invulnT > 0 || boss.dead || boss.st == 7 || boss.st == 8) return;
        boss.hp--;
        boss.invulnT = 1.0f;
        boss.hitT = 0.35f;
        bossHitStopT = 0.09f;
        if (!byShell) { hvy = -16f; hOnGround = false; }
        sfx(Snd.STOMP); buzz(60);
        for (int i = 0; i < 10; i++) spawnSpark(boss.cx(), boss.top() + 2.2f, 0xFFFF9F1C);
        if (boss.hp <= 0) { startDying(); return; }
        if (boss.cfg == 0 && (boss.hp == 6 || boss.hp == 3)) {   // phase break (§2) — King Gear only (v1.4: the sub-bosses have no phases to break into)
            boss.st = 7; boss.stT = 1.0f; boss.yOff = 0f; boss.vy = 0f;
            boolean meltdown = boss.hp == 3;
            boss.bubble = meltdown ? "MELTDOWN!" : "OVERDRIVE!"; boss.bubbleT = 1.0f;
            bossBanner(meltdown ? "MELTDOWN!" : "OVERDRIVE!", null, 1.4f);
            sfx(Snd.BUMP); buzz(100);
            if (meltdown) { spawnMinion(); boss.minionT = 22f; }
            return;
        }
        boss.st = 0; boss.stT = 1.2f; boss.yOff = 0f;
        boss.bubble = BOSS_ROAR[boss.cfg]; boss.bubbleT = 0.9f;
    }
    /** §6.3: the defeat beat — 1.6s of king_defeat with the core sparking
     *  (contact off, hero invulnerable), THEN the wall crumbles. */
    void startDying() {
        boss.st = 8; boss.stT = 1.6f; boss.dieSparkT = 0f; boss.yOff = 0f;
        bossBanner(BOSS_NAME[boss.cfg] + " DOWN!", null, 2.0f);
        sfx(Snd.FANFARE);
        buzzWave(new long[]{0, 60, 70, 60, 70, 120}, new int[]{0, 200, 0, 200, 0, 240});
    }
    void bossDie() {
        boss.dead = true; boss.active = false;
        bossShots.clear(); bossWaves.clear();
        for (int i = 0; i < 30; i++)
            spawnSpark(boss.cx() + (float) (Math.random() - 0.5) * 9, boss.top() + (float) Math.random() * 6, 0xFFFFD23F);
        for (int i = solids.size() - 1; i >= 0; i--)
            if (Math.abs(solids.get(i).x - boss.wallX) < 0.6f) solids.remove(i);   // the flag wall crumbles
        // §6.3: eight REAL coins arc out of the wreck — they land as pickups
        // (v1.4: the sub-bosses pay five; the king keeps his eight)
        for (int i = 0, nCoins = boss.cfg == 0 ? 8 : 5; i < nCoins; i++) {
            CoinP cp = new CoinP();
            cp.x = boss.cx() - 1f; cp.y = boss.top() + 3f;
            cp.vx = (i - 3.5f) * 3.2f; cp.vy = -14f - (i % 3) * 3f;
            cp.burstT = 0.35f;   // v1.2 (§1.1 G0): the celebration arc reads before the Magnet Coil may vacuum
            coinPs.add(cp);
        }
        wiltVines();   // v1.4: no thorn outlives its tortoise
        if (boss.cfg != 0) {   // v1.4 (§2.0): the DROP — a gear chest on the
            // arena floor where he fell, opened through the same earned
            // path as every chest (openChest); it rests open if owned.
            ChestR c = new ChestR();
            c.x = Math.max(boss.arenaX0, Math.min(boss.arenaX1 + boss.bodyW - 3.4f, boss.cx() - 1.7f));
            c.y = groundY; c.reward = 0;
            c.param = boss.cfg == BOSS_BRAMBLE ? G_MAGNET : boss.cfg == BOSS_VOLT ? G_AEGIS
                    : boss.cfg == BOSS_GALE ? G_FEATHER : G_CHARM;   // v1.6: Phase D's drops (§2.3/§2.4)
            c.opened = gearOwned[c.param];
            chests.add(c);
        }
        showToast(BOSS_NAME[boss.cfg] + " IS DOWN! THE GATE IS OPEN!");
    }
    void checkBossContact() {
        if (!boss.active || boss.dead || levelDone) return;
        if (boss.st == 7 || boss.st == 8) return;   // §2/§6.3: roaring or dying — contact is OFF both ways
        if (boss.st == 5 && boss.slamPh != 1) return;   // mid-leap (rise/fall): only the HANG is interactive
        float bTop = boss.top() + boss.yOff, bFeet = groundY + boss.yOff;
        if (hx + 1.2f < boss.x + 0.3f || hx - 1.2f > boss.x + boss.bodyW - 0.3f) return;
        if (hy < bTop - 0.9f || hy - 4.4f > bFeet + 0.3f) return;
        boolean stomp = fallVy > 0.5f && fallPrevFeet <= bTop + 1.7f;
        if (dashT > 0) return;                        // §4: Vex's dash is passage only — never damage, never stagger
        if (starT > 0) return;                        // untouchable — but a star alone doesn't hurt HIM
        // the core language (§3): FLARED (stunned / exposed / the slam hang)
        // takes stomps; GOLD takes none — landing on him then just hurts.
        boolean coreOpen = boss.st == 3 || boss.st == 6 || (boss.st == 5 && boss.slamPh == 1);
        if (stomp) {
            if (coreOpen && boss.invulnT <= 0) bossHit(false);
            else if (coreOpen) { hvy = -12f; }        // core open but still sparking: bounce off
            else contactHurt(boss.cx(), null);        // landing on an ACTIVE King Gear hurts
            return;
        }
        if (guardOn()) {
            // §4: Gearbeard's guard negates the DAMAGE — but the king's body
            // is a moving wall: it shoves him out to the nearer edge.
            if (hx + 1f < boss.cx()) hx = boss.x - 2.05f; else hx = boss.x + boss.bodyW + 0.05f;
            contactHurt(boss.cx(), null);             // CLANG, no damage (contactHurt's guard branch)
            return;
        }
        if (invT > 0) return;
        contactHurt(boss.cx(), null);                 // side contact hurts
    }
    /** v1.1: KING GEAR drawn from the rendered sprite set (WIRING.md) —
     *  7.9 cells tall, bottom-centre on the boss pivot, flipped by transform
     *  when he faces right. Pose map: dormant/walk/telegraph/charge/stunned/
     *  exposed/hit/roar/defeat; the hop reuses king_walk2 (open flag in the
     *  spec, resolved that way). The core glow is drawn in CODE over the
     *  sprite — it's state, not art (BOSS_DESIGN §3). Crown pips are gone:
     *  HP lives in the screen-space gear bar (drawBossBar). */
    /** v1.4: the sprite pivot — King Gear's art centres at x+4.4 (his
     *  7.9-tall frame's own centre); the sub-bosses centre on the body. */
    float bossPivotX() { return boss.cfg == 0 ? boss.x + 4.4f : boss.cx(); }
    /** The pose index into the CURRENT boss's sprite set. King Gear's map
     *  is the v1.1 one verbatim (his set has 9 frames incl. hit + roar);
     *  the sub-bosses share the 7-frame map of rendered-subboss/WIRING.md
     *  §3 — no hit pose (the hitT jitter over the state pose IS the
     *  recoil), no roar pose (idle is the entry portrait), the hop rides
     *  walk2, Voltclaw's ram rides the walk cycle and his Shard Toss the
     *  attack frame. */
    int bossPose() {
        if (boss.cfg == 0) {
            if (!boss.active) return 0;
            if (boss.st == 8) return 7;
            if (boss.hitT > 0) return 6;
            switch (boss.st) {
                case 1: return 3;
                case 2: return 4;
                case 3: case 6: return 5;
                case 4: return 2;
                case 5: return boss.slamPh == 1 ? 3 : 4;
                case 7: return 8;
                case 9: return 6;
                case 10: return 8;
                default: return ((int) boss.legPh % 2 == 0) ? 1 : 2;
            }
        }
        if (!boss.active) return 0;                       // idle portrait
        if (boss.st == 8) return 6;                       // defeat
        switch (boss.st) {
            case 1: return 3;                             // telegraph
            case 2: return boss.cfg == BOSS_BRAMBLE || boss.cfg == BOSS_GALE || boss.cfg == BOSS_FORGE ? 4 : (((int) boss.legPh % 2 == 0) ? 1 : 2);   // charge lunge / dive / roll — Voltclaw's ram IS the walk cycle
            case 3: case 6: return 5;                     // stunned
            case 4: return 2;                             // hop: walk2 (WIRING substitution)
            case 7: return 0;                             // intro: the idle portrait
            case 10: return boss.cfg == BOSS_VOLT ? 4 : 3;   // Shard Toss release frame
            case 11: return 3;                            // overcharge wind-up = telegraph (the core glow swells it)
            case 12: return 0;                            // v1.6: Galehawk's landed taunt = idle (WIRING §3)
            default: return ((int) boss.legPh % 2 == 0) ? 1 : 2;   // walk cycle (for Galehawk: the fly frames)
        }
    }
    void drawBoss(Canvas cv) {
        float feet = groundY + boss.yOff;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        float shFeet = boss.cfg == BOSS_GALE ? groundY : feet;   // v1.6: the hawk's shadow stays ON THE DECK — it IS the dive telegraph (§2.3)
        float shX = boss.cfg == BOSS_GALE ? boss.cx() - (boss.bodyW + 0.8f) / 2f : boss.x;
        tmpRf.set(shX * C, (shFeet - 0.3f) * C, (shX + boss.bodyW + 0.8f) * C, (shFeet + 0.25f) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
        if (boss.cfg == BOSS_VOLT) drawVoltPillars(cv);   // v1.4: his crystal pillars flank the lane (dressing, never solid)
        if (boss.cfg == BOSS_FORGE) drawForgeArena(cv);   // v1.6: the safe grates + the flare (§2.4)
        if (boss.cfg == BOSS_GALE) drawGaleStreamers(cv);   // v1.6: the mast streamers ARE the gust telegraph (§2.3)
        int pose = bossPose();
        Bitmap kb = boss.cfg == 0 ? kingBmp[pose] : boss.cfg == BOSS_BRAMBLE ? brambleBmp[pose]
                : boss.cfg == BOSS_VOLT ? voltBmp[pose] : boss.cfg == BOSS_GALE ? galeBmp[pose] : forgeBmp[pose];
        cv.save();
        if (boss.st == 1) cv.translate((float) Math.sin(time * 40) * C * 0.09f, 0);   // telegraph shake
        if (boss.invulnT > 0 && boss.st != 7 && boss.st != 8 && (int) (time * 14) % 2 == 0) cv.translate(C * 0.12f, 0);   // post-hit jitter (never during roar/dying)
        if (kb != null) {
            drawBmp(cv, kb, bossPivotX(), feet, boss.drawH, boss.dir > 0);
        } else if (boss.cfg == 0) {
            // decode-failure fallback: the v0.9 code Gear-Bot at 2x + code crown
            cv.translate((boss.x + 4.4f) * C, feet * C);
            cv.scale(2f, 2f);
            Enemy view = new Enemy();
            view.kind = EK_BOT; view.x = -2.2f; view.dir = boss.dir; view.legPh = boss.legPh;
            view.state = boss.st == 3 ? 4 : 0;
            drawBot(cv, view, 0);
            cv.restore();
            cv.save();
            float cxp = (boss.x + 4.4f) * C, topY = (feet - 7.9f) * C;
            rectPx(cv, cxp - C * 1.5f, topY + C * 0.5f, C * 3f, C * 0.55f, 0xFFFFD23F);
            for (int i = 0; i < 3; i++) rectPx(cv, cxp - C * 1.5f + i * C * 1.05f, topY, C * 0.6f, C * 0.55f, 0xFFFFD23F);
            rectPx(cv, cxp - C * 0.3f, topY + C * 0.58f, C * 0.6f, C * 0.4f, 0xFFE63946);
        } else {
            // v1.4 decode-failure fallback for a sub-boss: the code bot,
            // scaled to the sub-boss frame, no crown.
            cv.translate(bossPivotX() * C, feet * C);
            float sc = boss.drawH / 3.95f;
            cv.scale(sc, sc);
            Enemy view = new Enemy();
            view.kind = EK_BOT; view.x = -2.2f; view.dir = boss.dir; view.legPh = boss.legPh;
            view.state = boss.st == 3 ? 4 : 0;
            drawBot(cv, view, 0);
        }
        cv.restore();
        // the toss wind-up tell: a gear spins up over his claw (§3) —
        // v1.4: Voltclaw's tell is the crystal itself
        if (boss.st == 10) {
            if (boss.cfg == BOSS_VOLT) drawShardShot(cv, boss.cx() + boss.dir * 2.5f, boss.top() + 0.6f, boss.tossRelT * 9f);
            else drawBossGear(cv, boss.cx() + boss.dir * 2.5f, boss.top() + 0.6f, 1.1f, boss.tossRelT * 9f);
        }
        for (BossShot s : bossShots) {
            if (s.kind == 1) drawShardShot(cv, s.x, s.y, s.spin);
            else drawBossGear(cv, s.x, s.y, 1.1f, s.spin);
        }
        for (Wave w : bossWaves) drawWave(cv, w);
        drawBossCore(cv, feet);
        if (!boss.active)   // dormant until the hero trips the gate
            text(cv, "Z", boss.x + boss.bodyW + 1.6f, feet - boss.drawH - 1.5f + (float) Math.sin(time * 2) * 0.2f, 1.2f, 0xFF9FD8FF, Paint.Align.CENTER);
        if (boss.bubble != null && boss.bubbleT > 0) {
            tp.setTextSize(C * 1.15f);
            float tw = tp.measureText(boss.bubble);
            float bx = bossPivotX() * C, by = (feet - boss.drawH - 2.7f) * C;
            rectPx(cv, bx - tw / 2 - C * 0.5f, by - C * 1.5f, tw + C, C * 1.9f, 0xFFFFFFFF);
            textPx(cv, boss.bubble, bx, by + C * 0.05f, C * 1.15f, 0xFF20242E, Paint.Align.CENTER);
        }
    }
    /** v1.4: Voltclaw's crystal pillars — non-solid arena dressing at the
     *  lane's ends (he rams them to stun, §2.2 flavour): amethyst spires
     *  with cyan tips, drawn behind the boss. */
    void drawVoltPillars(Canvas cv) {
        float[] bases = {boss.arenaX0 - 2.6f, boss.arenaX1 + boss.bodyW + 0.1f};
        for (float bx : bases) {
            rect(cv, bx + 0.7f, groundY - 7.2f, 1.1f, 7.2f, 0xFF7A4FD0);
            rect(cv, bx + 0.7f, groundY - 7.2f, 1.1f, 1.1f, 0xFF7FF3FF);
            rect(cv, bx, groundY - 4.4f, 0.8f, 4.4f, 0xFF9B6FE8);
            rect(cv, bx, groundY - 4.4f, 0.8f, 0.8f, 0xFF7FF3FF);
            rect(cv, bx + 1.7f, groundY - 3.1f, 0.7f, 3.1f, 0xFF5E3AA8);
            rect(cv, bx + 1.7f, groundY - 3.1f, 0.7f, 0.7f, 0xFF7FF3FF);
        }
    }
    /** v1.6 (§2.3): the mast streamers — three cream ribbons at the mast
     *  top. Calm: they hang still (not drawn). Warning: they tremble
     *  horizontal in the COMING gust's direction. Gust: they stream full
     *  length. The direction formula matches the scheduler's (cycle
     *  index parity), so the tell never lies. */
    void drawGaleStreamers(Canvas cv) {
        if (!boss.active || boss.dead || boss.mastX < -100f) return;
        if (!boss.windWarn && boss.windForce == 0f) return;
        int gustIdx = (int) (boss.gustT / 9f);
        float dir = gustIdx % 2 == 0 ? -1f : 1f;
        boolean gusting = boss.windForce != 0f;
        float mx = boss.mastX + 1.5f, top = groundY - 6.2f;
        for (int i = 0; i < 3; i++) {
            float ry = top + i * 0.55f;
            float len = gusting ? 2.6f : 1.5f + (float) Math.sin(time * 22f + i) * 0.35f;
            float wave = (float) Math.sin(time * (gusting ? 14f : 22f) + i * 1.3f) * 0.16f;
            rect(cv, dir > 0 ? mx : mx - len, ry + wave, len, 0.3f, 0xFFF3E5C0);
        }
    }
    /** v1.6 (§2.4): the Forgemaster's arena dressing — the two marked
     *  safe grates (always drawn, brass-rimmed), the warning puffs while
     *  the gauge's last 2s pulse, and the FLARE itself: flame jets across
     *  the whole arena floor except the grate spans. */
    void drawForgeArena(Canvas cv) {
        for (int i = 0; i < 2; i++) {
            forgeGrate(i, i == 0 ? grateTmpA : grateTmpB);
            float[] g = i == 0 ? grateTmpA : grateTmpB;
            rect(cv, g[0], groundY - 0.55f, g[1] - g[0], 0.55f, 0xFF3A3F4A);
            rect(cv, g[0], groundY - 0.55f, g[1] - g[0], 0.16f, 0xFFB08D2E);
            rect(cv, g[0] + 0.5f, groundY - 0.4f, 0.3f, 0.3f, 0xFF12141C);
            rect(cv, g[1] - 0.8f, groundY - 0.4f, 0.3f, 0.3f, 0xFF12141C);
        }
        if (!boss.active || boss.dead) return;
        float f0 = boss.gateX + 3f, f1 = boss.wallX;
        if (boss.flareT > 0f) {
            for (float fx = f0 + 0.4f; fx < f1 - 0.6f; fx += 1.8f) {
                float cxm = fx + 0.6f;
                if (cxm >= grateTmpA[0] && cxm <= grateTmpA[1]) continue;
                if (cxm >= grateTmpB[0] && cxm <= grateTmpB[1]) continue;
                float fh = 3.6f + (float) Math.sin(time * 31f + fx * 2.1f) * 0.7f;
                rect(cv, fx, groundY - fh, 1.2f, fh, 0xFFFF7A1C);
                rect(cv, fx + 0.3f, groundY - fh * 0.55f, 0.6f, fh * 0.55f, 0xFFFFD23F);
            }
        } else if (boss.heatT > flareCycle() - 2f) {   // the whistle's warning: puffs at the floor seams
            for (float fx = f0 + 1.5f; fx < f1 - 1f; fx += 4.5f) {
                float ph = ((time * 2.2f + fx * 0.37f) % 1f);
                float pr = (0.34f + ph * 0.3f) * C;
                p.setStyle(Paint.Style.FILL); p.setColor(0xFF9AA3B2);
                cv.drawCircle(fx * C, (groundY - 0.6f - ph * 1.5f) * C, pr, p);
            }
        }
    }
    /** v1.4: Voltclaw's shard projectile — a spinning cyan crystal
     *  diamond with a bright heart. Positions in cell space. */
    void drawShardShot(Canvas cv, float cxC, float cyC, float ang) {
        float cx = cxC * C, cy = cyC * C, r = 1.05f * C;
        cv.save();
        cv.translate(cx, cy);
        cv.rotate((float) Math.toDegrees(ang));
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF2EC4B6);
        tmpRf.set(-r * 0.62f, -r * 0.62f, r * 0.62f, r * 0.62f);
        cv.save(); cv.rotate(45); cv.drawRect(tmpRf, p); cv.restore();
        p.setColor(0xFF7FF3FF);
        tmpRf.set(-r * 0.3f, -r * 0.3f, r * 0.3f, r * 0.3f);
        cv.save(); cv.rotate(45); cv.drawRect(tmpRf, p); cv.restore();
        cv.restore();
    }
    /** The data-driven core (BOSS_DESIGN §3), drawn over the sprite's chest
     *  plate at (cx, feet-4.8): GOLD pulsing = shells only; FLARED bright +
     *  white ring + spin ticks = shells AND stomps; DARK grey = nothing.
     *  v1.4: for the sub-bosses the glow rides the sprite's baked organ —
     *  the per-pose anchor fractions of rendered-subboss/WIRING.md §4,
     *  mirrored when he faces right — and Voltclaw's OVERCHARGE swells
     *  the glow as the 4.0s wind-up runs down. */
    void drawBossCore(Canvas cv, float feet) {
        float cxp, cyp, rScale = 1f;
        if (boss.cfg == 0) {
            cxp = boss.cx() * C; cyp = (feet - 4.8f) * C;
        } else {
            int pose = bossPose();
            Bitmap b = boss.cfg == BOSS_BRAMBLE ? brambleBmp[pose] : boss.cfg == BOSS_VOLT ? voltBmp[pose]
                    : boss.cfg == BOSS_GALE ? galeBmp[pose] : forgeBmp[pose];
            float[] anch = (boss.cfg == BOSS_BRAMBLE ? BRAMBLE_CORE : boss.cfg == BOSS_VOLT ? VOLT_CORE
                    : boss.cfg == BOSS_GALE ? GALE_CORE : FORGE_CORE)[pose];
            float fx = boss.dir > 0 ? 1f - anch[0] : anch[0];   // sprites face left; the flip mirrors the anchor
            float sprW = boss.drawH * (b != null ? b.getWidth() / (float) b.getHeight() : 1.4f);
            cxp = (bossPivotX() + (fx - 0.5f) * sprW) * C;
            cyp = (feet - boss.drawH + anch[1] * boss.drawH) * C;
            rScale = boss.drawH / 7.9f;
            if (boss.cfg == BOSS_VOLT && boss.st == 11)
                rScale *= 1f + 0.7f * (1f - Math.max(0f, boss.stT) / 4f);   // the overcharge swell
        }
        int mode;   // 0 gold, 1 flared, 2 dark
        if (!boss.active || boss.st == 7 || boss.st == 8) mode = 2;
        else if (boss.st == 3 || boss.st == 6 || (boss.st == 5 && boss.slamPh == 1)) mode = 1;
        else mode = 0;
        p.setStyle(Paint.Style.FILL);
        if (mode == 1) {
            float r = C * 1.3f * rScale * (1f + 0.08f * (float) Math.sin(time * 10));
            p.setColor(0xA0FFECB3); cv.drawCircle(cxp, cyp, r, p);
            p.setColor(0xFFFFF3D6); cv.drawCircle(cxp, cyp, r * 0.55f, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(C * 0.14f); p.setColor(0xFFFFFFFF);
            cv.drawCircle(cxp, cyp, r * 1.12f, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF);
            for (int i = 0; i < 6; i++) {
                double a = time * 3.2f + i * Math.PI / 3;
                cv.drawCircle(cxp + (float) Math.cos(a) * r * 1.12f, cyp + (float) Math.sin(a) * r * 1.12f, C * 0.16f, p);
            }
        } else if (mode == 0) {
            float r = C * 0.9f * rScale * (1f + 0.1f * (float) Math.sin(time * 6));
            p.setColor(0x78FFC93F); cv.drawCircle(cxp, cyp, r, p);
            p.setColor(0xFFFFD23F); cv.drawCircle(cxp, cyp, r * 0.5f, p);
        } else {
            p.setColor(0x96505050); cv.drawCircle(cxp, cyp, C * 0.7f * rScale, p);
            p.setColor(0xFF333333); cv.drawCircle(cxp, cyp, C * 0.32f * rScale, p);
        }
    }
    /** A small brass gear in code (the tossed projectiles + the wind-up
     *  tell): toothed disc, dark hub. Positions in cell space. */
    void drawBossGear(Canvas cv, float cxC, float cyC, float rC, float ang) {
        float cx = cxC * C, cy = cyC * C, r = rC * C;
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFB08D2E);
        for (int i = 0; i < 8; i++) {
            double a = ang + i * Math.PI / 4;
            float tx = cx + (float) Math.cos(a) * r * 0.95f, ty = cy + (float) Math.sin(a) * r * 0.95f;
            tmpRf.set(tx - r * 0.28f, ty - r * 0.28f, tx + r * 0.28f, ty + r * 0.28f);
            cv.drawRect(tmpRf, p);
        }
        cv.drawCircle(cx, cy, r * 0.78f, p);
        p.setColor(0xFF6E5620);
        cv.drawCircle(cx, cy, r * 0.34f, p);
    }
    /** The slam shockwave: a glowing floor crest, 1.2 cells high (§3). */
    void drawWave(Canvas cv, Wave w) {
        float x0 = (w.x - 1.1f) * C, x1 = (w.x + 1.1f) * C;
        float y1 = groundY * C, y0 = (groundY - 1.2f) * C;
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFF9F1C);
        tmpRf.set(x0, y0 + C * 0.35f, x1, y1); cv.drawRect(tmpRf, p);
        p.setColor(0xFFFFD23F);
        tmpRf.set(x0 + C * 0.25f, y0, x1 - C * 0.25f, y0 + C * 0.4f); cv.drawRect(tmpRf, p);
    }

    /** Drop a carried shell at the hero's feet (damage / pit fall). */
    void dropCarriedShell(float atX, float atY) {
        if (carrying == null) return;
        carrying.state = 1; carrying.stateT = 12f;
        carrying.x = atX - 2.2f; carrying.surfY = atY;
        carrying.airborne = true; carrying.vy = 0f;   // v0.5.1: settles (or falls) under gravity
        carrying = null;
    }

    void bumpBlock(Block b) {
        if (b.bump > 0) return;
        b.bump = 1f;
        if (!b.used) { b.used = true; addCoins(1); spawnCoinPop(b.x + 1.5f, b.y - 1f); sfx(Snd.COIN); }
        else { spawnSpark(b.x + 1.5f, b.y - 0.5f, 0xFFFFD23F); sfx(Snd.BUMP); }
    }
    void addCoins(int n) { coins += n; prefs.edit().putInt("coins", coins).apply(); }
    void showToast(String s) { toast = s; toastT = 2.4f; }
    /** v0.99 audit: particles are pooled — spawn used to allocate a new
     *  Particle per dust puff / spark / coin pop, and the ambient system
     *  one per mote. Dead particles return to the pool on removal. */
    Particle obtainParticle() {
        int n = partPool.size();
        return n > 0 ? partPool.remove(n - 1) : new Particle();
    }
    void recycleParticle(Particle pt) { if (partPool.size() < 300) partPool.add(pt); }

    void spawnDust(float x, float y) {
        if (lowFx && Math.random() < 0.5) return;   // v0.7 battery tier 2: half the particles
        Particle pt = obtainParticle();
        pt.x = x; pt.y = y - 0.2f; pt.vx = (float) (Math.random() - 0.5) * 2f; pt.vy = -1.5f - (float) Math.random() * 2f;
        pt.life = pt.max = 0.45f; pt.size = 0.5f; pt.color = 0xCCFFFFFF;
        parts.add(pt);
    }
    void spawnSpark(float x, float y, int color) {
        if (lowFx && Math.random() < 0.5) return;   // v0.7 battery tier 2: half the particles
        Particle pt = obtainParticle();
        pt.x = x; pt.y = y; pt.vx = (float) (Math.random() - 0.5) * 9f; pt.vy = -3f - (float) Math.random() * 7f;
        pt.life = pt.max = 0.8f; pt.size = 0.55f; pt.color = color;
        parts.add(pt);
    }
    void spawnCoinPop(float x, float y) {
        if (lowFx && Math.random() < 0.5) return;   // v0.7 battery tier 2: half the particles
        Particle pt = obtainParticle();
        pt.x = x; pt.y = y; pt.vx = 0; pt.vy = -13f;
        pt.life = pt.max = 0.7f; pt.size = 1.15f; pt.color = 0xFFFFD23F;
        parts.add(pt);
    }
    void burst(float cx, float cy, int color) {
        for (int i = 0; i < 10; i++) spawnSpark(cx, cy, color);
    }

    // ================= TOUCH =================
    /** v0.99: touch entry is guarded like the draw entry — a failure
     *  records a strike and lands in Safe Mode; Safe Mode has its own
     *  minimal touch path. */
    @Override public boolean onTouchEvent(MotionEvent e) {
        lastInteractMs = System.currentTimeMillis();
        if (safeMode) {
            try { touchSafeMode(e); } catch (Throwable ignored) {}
            return true;
        }
        try { return touchEventImpl(e); }
        catch (Throwable t) { onGameCrash(t); return true; }
    }

    boolean touchEventImpl(MotionEvent e) {
        int act = e.getActionMasked();
        // v1.0 menu kit: track the live press point so kit buttons can
        // render their pressed state (face dropped + darkened) while held.
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            pressActive = true; pressX = e.getX(); pressY = e.getY();
        } else if (act == MotionEvent.ACTION_MOVE) {
            if (pressActive) { pressX = e.getX(); pressY = e.getY(); }
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            pressActive = false;
        }
        int idx = e.getActionIndex();
        lastTouchMs = System.currentTimeMillis();          // attract idle timer
        if (autoCard && screen == S_LEVEL) {   // v2.0: the AUTO results card owns the stream
            if (act == MotionEvent.ACTION_UP) tapAutoCard(e.getX(), e.getY());
            return true;
        }
        if (aiMode == AI_AUTO && screen == S_LEVEL && act == MotionEvent.ACTION_DOWN
                && autoChip.contains(e.getX(), e.getY())) {
            autoSpeed = autoSpeed == 1 ? 2 : 1;   // v2.0 (§4.4): the speed chip is the ONE touch that doesn't stop the campaign (hit-tested before the stop-anywhere rule)
            sfx(Snd.TAP);
            return true;
        }
        if (aiMode != 0 && screen == S_LEVEL && act == MotionEvent.ACTION_DOWN) {
            exitAi();                                       // any touch ends auto-play
            return true;
        }
        if (onboardActive) { touchOnboarding(e, act); return true; }   // v0.95: first-run cards own the stream
        if (togglesOpen) { touchToggles(e, act); return true; }   // v0.8 quick toggles own the stream
        if (sheetApp != null) { touchAppSheet(e, act); return true; }   // v0.95: app-actions sheet owns the stream
        if (hiddenOpen) { touchHidden(e, act); return true; }       // v0.95: hidden-apps panel owns the stream
        if (wheelOpen) { touchWheel(e, act); return true; }        // v0.98: radial app wheel owns the stream
        if (castOpen) { if (act == MotionEvent.ACTION_UP) tapMap(e.getX(), e.getY()); return true; }   // v0.9 cast panel owns the stream
        if (gearOpen) { if (act == MotionEvent.ACTION_UP) tapGearPanel(e.getX(), e.getY()); return true; }   // v1.2: the GEAR panel owns the stream (pause + map)
        if (helpOpen) { touchHelp(e, act); return true; }   // v2.1: the HELP hub owns the stream (start + map + pause)
        if (notifOpen) { touchNotif(e, act); return true; }       // v0.8 notifications panel owns the stream
        if (settingsOpen) { touchSettings(e, act); return true; }   // v0.7: sliders/toggles own the stream
        if (screen == S_LEVEL && (paused || clearPanel || cardActive)) {
            if (act == MotionEvent.ACTION_UP) tapOverlayLevel(e.getX(), e.getY());
            return true;
        }
        if (screen == S_LEVEL && !appsOpen) return touchPlay(e, act, idx);
        if (screen == S_EDIT && !appsOpen) return touchEditor(e, act, idx);
        // LOAD / MAP / overlay: single-pointer handling
        float x = e.getX(), y = e.getY();
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false;
                swipeFired = false;   // v0.95 gesture state
                if (appsOpen) {   // v0.95: arm the long-press tracker on the cell under the finger
                    lpPointerDown = true; lpFired = false; lpDownMs = System.currentTimeMillis(); lpFrom = 0;
                    lpApp = appCellAt(x, y);
                }
                if (!appsOpen && (screen == S_MAP || (screen == S_LOAD && startReady))) {   // v0.8 dock press tracking
                    int dk = dockAt(x, y);
                    if (dk >= 0) { dockDownIdx = dk; dockPtr = 0; dockDownT = System.currentTimeMillis(); dockMoved = false; }
                }
                if (!appsOpen && screen == S_MAP && dockDownIdx < 0) {   // v0.98: arm the node long-press (wheel)
                    int nd = mapNodeAt(x, y);
                    mapLpDown = nd >= 0; mapLpNode = nd; mapLpFired = false;
                    mapLpDownMs = System.currentTimeMillis();
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(x - downX) > C * 0.8f || Math.abs(y - downY) > C * 0.8f) dragged = true;
                if (dockDownIdx >= 0 && dragged) dockMoved = true;
                // v0.95 SWIPE GESTURES (map / start, no overlay): up = All
                // Apps, down = Quick Toggles. A swipe that starts on the
                // dock still counts — dockMoved already suppresses its tap.
                if (!appsOpen && !swipeFired && (screen == S_MAP || (screen == S_LOAD && startReady))) {
                    float gdx = x - downX, gdy = y - downY;
                    if (Math.abs(gdy) > C * 2.5f && Math.abs(gdy) > Math.abs(gdx) * 1.6f) {
                        swipeFired = true;
                        if (dockDownIdx >= 0) dockMoved = true;
                        sfx(Snd.TAP); buzzMenu();
                        if (gdy < 0) { appsOpen = true; appScroll = 0; appScrollVel = 0; }
                        else togglesOpen = true;
                    }
                }
                if (appsOpen) { float dy = downY - y; appScroll += dy; appScrollVel = Math.max(-C * 2.2f, Math.min(C * 2.2f, dy)); downY = y; }
                return true;
            case MotionEvent.ACTION_UP:
                lpPointerDown = false; if (!lpFired) lpApp = null;   // v0.95: disarm long-press
                if (mapLpFired) { mapLpFired = false; mapLpDown = false; return true; }   // v0.98: the wheel's long-press eats this release — no level card
                mapLpDown = false;
                if (dockDownIdx >= 0) {   // v0.8: the UP belongs to the dock
                    int dk = dockDownIdx; dockDownIdx = -1; dockPtr = -1;
                    if (!dockMoved) {
                        // v0.95: a long-press on a FILLED slot opens its
                        // action sheet (v0.8 opened the pick mode directly);
                        // a "+" slot still goes straight to the picker.
                        if (System.currentTimeMillis() - dockDownT >= 500) {
                            if (dockPkg[dk] != null && dockApp(dk) != null) openAppSheet(dockApp(dk), 2, dk);
                            else openAppsForPick(dk);
                        }
                        else launchDock(dk);
                    }
                    return true;
                }
                if (swipeFired) { swipeFired = false; return true; }   // v0.95: the gesture consumed this touch
                handleUpSimple(x, y);
                return true;
            case MotionEvent.ACTION_CANCEL:
                lpPointerDown = false; lpApp = null; dockDownIdx = -1; dockPtr = -1;
                mapLpDown = false; mapLpFired = false;   // v0.98
                return true;
        }
        return true;
    }

    void handleUpSimple(float x, float y) {
        if (appsOpen) { if (!dragged) tapAppsOverlay(x, y); return; }
        if (screen == S_LOAD) { tapStart(x, y); return; }   // v0.6: START gates entry — no more tap-anywhere skip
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
                // v0.8 DOCK first: a press on a dock slot is a launch (tap) or
                // a reassign (long-press) — never a pad input.
                int dk = dockAt(x, y);
                if (dk >= 0) {
                    dockDownIdx = dk; dockPtr = id; dockDownT = System.currentTimeMillis(); dockMoved = false;
                    return true;
                }
                // v0.95 HUD band (top ~12% of the viewport): the clock and
                // battery are tappable, and vertical swipes starting here are
                // the level's gesture zone — the deck and course never are.
                if (y < viewH * 0.12f) {
                    if (hudClockRect.contains(x, y)) { openClockApp(); hudSwipePtr = id; hudSwipeDone = true; downT = 0; return true; }
                    if (hudBattRect.contains(x, y)) { openBatterySettings(); hudSwipePtr = id; hudSwipeDone = true; downT = 0; return true; }
                    hudSwipePtr = id; hudSwipeX = x; hudSwipeY = y; hudSwipeDone = false;
                }
                // directions first: the grown arm rects overlap slightly at the
                // cross's inner corners, and a corner tap should run, not jump
                if (padLeft.contains(x, y)) { ptrLeft = id; padL = true; return true; }
                if (padRight.contains(x, y)) { ptrRight = id; padR = true; return true; }
                if (padDown.contains(x, y)) { ptrDown = id; padD = true; return true; }
                if (padJump.contains(x, y)) { ptrJump = id; padJ = true; pressJump(); return true; }
                if (padUp.contains(x, y)) { ptrUp = id; padU = true; if (!tryClaimUp()) pressJump(); return true; }   // v1.3: ▲ claims a door/chest first (§3.1)
                if (padB.contains(x, y)) {
                    // v0.5: B picks up / throws a shell when one is in reach;
                    // v0.9: for Vex the press is the AIR DASH; otherwise dive.
                    pressB();
                    ptrB = id; return true;
                }
                // v0.95: arm the long-press tracker if this press lands on an icon cloud
                // v0.98: spotAt takes SCREEN cells now (per-layer transforms inside)
                IconSpot hs = spotAt(x / C, y / C);
                if (hs != null) {
                    lpApp = hs.app; lpFrom = 1; lpPointerDown = true; lpFired = false; lpPtr = id;
                    lpDownMs = System.currentTimeMillis();
                }
                if (id == 0 || downT == 0) { downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false; }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    float x = e.getX(i), y = e.getY(i);
                    // v0.95: HUD-band swipe (up = All Apps, down = Quick Toggles)
                    if (id == hudSwipePtr && !hudSwipeDone) {
                        float gdy = y - hudSwipeY, gdx = x - hudSwipeX;
                        if (Math.abs(gdy) > C * 2.5f && Math.abs(gdy) > Math.abs(gdx) * 1.6f) {
                            hudSwipeDone = true; dragged = true;   // the gesture eats the tap too
                            sfx(Snd.TAP); buzzMenu();
                            if (gdy < 0) { appsOpen = true; appScroll = 0; appScrollVel = 0; }
                            else togglesOpen = true;
                        }
                    }
                    // sliding a finger between D-pad arms moves the press with it
                    dpadSlide(id, x, y);
                    if (id == dockPtr && dockDownIdx >= 0
                            && (Math.abs(x - dockSet()[dockDownIdx].centerX()) > C * 1.4f
                            || Math.abs(y - dockSet()[dockDownIdx].centerY()) > C * 1.4f)) dockMoved = true;
                    if (id == 0 && (Math.abs(x - downX) > C * 0.8f || Math.abs(y - downY) > C * 0.8f)) dragged = true;
                }
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_POINTER_UP: case MotionEvent.ACTION_CANCEL: {
                int id = (act == MotionEvent.ACTION_CANCEL) ? -99 : e.getPointerId(idx);
                if (id == hudSwipePtr || id == -99) hudSwipePtr = -1;   // v0.95
                if (id == lpPtr || id == -99) { lpPointerDown = false; if (!lpFired) lpApp = null; }   // v0.95: disarm long-press
                if (id == dockPtr || id == -99) {   // v0.8 dock release
                    if (dockDownIdx >= 0 && act != MotionEvent.ACTION_CANCEL && !dockMoved) {
                        // v0.95: long-press on a filled slot = action sheet (was: pick mode)
                        if (System.currentTimeMillis() - dockDownT >= 450) {
                            if (dockPkg[dockDownIdx] != null && dockApp(dockDownIdx) != null) openAppSheet(dockApp(dockDownIdx), 2, dockDownIdx);
                            else openAppsForPick(dockDownIdx);
                        }
                        else launchDock(dockDownIdx);
                    }
                    dockDownIdx = -1; dockPtr = -1;
                    if (act == MotionEvent.ACTION_POINTER_UP) return true;
                }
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
            else { ptrUp = id; padU = true; if (!tryClaimUp()) pressJump(); }   // v1.3: sliding onto ▲ claims too (§3.1)
            return;
        }
    }

    /** Tap interactions that remain in play mode (tap-to-walk is GONE in v0.3). */
    void tapPlayWorld(float cx, float cy, float px, float py) {
        if (btnMap.contains(px, py)) {
            if (testMode) { testMode = false; enterEditor(editLevel); }
            else if (aiMode == 0) openPause();   // v0.7: the START pill is PAUSE in player runs now
            return;
        }
        if (btnAppsLvl.contains(px, py)) { appsOpen = true; appScroll = 0; return; }
        Enemy hitE = enemyAt(cx, cy);
        if (hitE != null) { tapEnemy(hitE); return; }
        for (Block b : blocks) {
            if (cx >= b.x - 0.5f && cx <= b.x + 3.5f && cy >= b.y - 0.5f && cy <= b.y + 3.5f) { bumpBlock(b); return; }
        }
        IconSpot hs = spotAt(px / C, py / C);   // v0.98: screen-space, per-layer (was world-space pre-parallax)
        if (hs != null) {
            float ccx = cloudScreenX(hs, camX), ccy = cloudScreenY(hs);
            addCoins(1);
            spawnSpark(ccx + camX, ccy - 1, 0xFF7CFC98);   // spark lives in world space: un-project
            host.launchApp(hs.app.pkg, hs.app.cls);
            return;
        }
    }

    /** v0.98: the icon cloud (if any) under a SCREEN-space point (cells) —
     *  one hit test shared by taps and the long-press tracker. Each cloud
     *  is tested at its own layer transform via cloudScreenX/Y, i.e. the
     *  exact centre drawIconLayer painted, with the hitbox scaled by the
     *  layer like the art is. A cloud can only be tapped where it is drawn. */
    IconSpot spotAt(float sx, float sy) {
        for (IconSpot s : spots) {
            float ccx = cloudScreenX(s, camX), ccy = cloudScreenY(s);
            float sc = LAYER_SCALE[s.layer];
            // v1.0: retuned to the RENDERED cloud's drawn rect + the label
            // strip below it (rendered-clouds/WIRING.md) — the old test
            // reached 3.6*sc above centre, taller than the new art.
            if (Math.abs(sx - ccx) <= 3.9f * sc + 0.4f && sy >= ccy - 2.3f * sc && sy <= ccy + 3.1f * sc) return s;
        }
        return null;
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
            e.state = 1; e.stateT = 12f; e.bubble = "HEY!"; e.bubbleT = 1.1f;
            spawnDust(e.x + 2, e.surfY);
        } else if (e.state == 1) {
            kickShell(e, hFace ? 1 : -1); e.bubble = "WHOA!"; e.bubbleT = 0.9f;
        } else if (e.state == 3) { e.bubble = "CLANK!"; e.bubbleT = 0.8f; }
        else if (e.state == 4) { e.bubble = "ZZT..."; e.bubbleT = 0.8f; }
    }


    // ================= v0.7 PAUSE / SETTINGS / CARD / CLEAR PANELS =================
    // All panels follow the apps-menu pattern: one geometry source per panel,
    // set during draw (pixelButton assigns its rect), consumed by taps.
    final RectF setPanel = new RectF();

    void openPause() {
        paused = true;
        clearPad();
        sfx(Snd.PAUSE);
        buzzMenu();
    }

    void restartLevel() {
        paused = false;
        hearts = runStartHearts();   // v1.2 G3
        buildForPlay(curLevel);
        levelIsCustom = lastBuildCustom;
        levelTime = 0f; levelCoins0 = coins; heartsLost = 0;
        clearPanel = false; clearArmed = false;
        setupHints(curLevel);
    }

    final RectF btnPauseToggles = new RectF();   // v0.8
    void drawPause(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xA6000000);
        float bw = W * 0.56f, bh = C * 3.9f, bx = (W - bw) / 2f, by = viewH * 0.24f;
        // v1.0 kit: the once-floating buttons now sit in a framed panel
        // with the PAUSED ribbon; button rects are exactly where they were.
        drawPanelFrame(cv, bx - C * 3.4f, by - C * 2.6f, bw + C * 6.8f, C * 41.5f, "PAUSED");   // v1.2: frame grew for the GEAR row (v2.1: grew again for HELP)
        kitCursor(cv, bx - C * 1.9f, by + bh / 2f);
        pixelButton(cv, btnPauseResume, bx, by, bw, bh, "RESUME", th().btnOk, 0xFFFFFFFF);
        pixelButton(cv, btnPauseRestart, bx, by + C * 5.0f, bw, bh, "RESTART LEVEL", th().accent2, th().inkOnAccent);
        pixelButton(cv, btnPauseSettings, bx, by + C * 10.0f, bw, bh, "SETTINGS", th().accent, th().inkOnAccent);
        pixelButton(cv, btnPauseToggles, bx, by + C * 15.0f, bw, bh, "QUICK TOGGLES", th().pill, 0xFFFFFFFF);
        pixelButton(cv, btnPauseQuit, bx, by + C * 20.0f, bw, bh, "QUIT TO MAP", th().btnWarn, 0xFFFFFFFF);
        pixelButton(cv, btnPauseGear, bx, by + C * 25.0f, bw, bh, "GEAR  " + gearCount() + "/8", 0xFFFFD23F, 0xFF20180A);   // v1.2
        pixelButton(cv, btnPauseHelp, bx, by + C * 30.0f, bw, bh, "HELP & HINTS", 0xFFFF9F1C, 0xFF20180A);   // v2.1
        if (ringerMuted)   // v0.95: say WHY it's quiet while the ringer gate is on
            textPx(cv, "MUTED - PHONE ON SILENT", W / 2f, by + C * 35.8f, C * 1.15f, th().panelDim, Paint.Align.CENTER);
    }

    /** Level intro card: WORLD x-y, level + zone names, Pax and his hearts,
     *  over the dimmed level. ~1.6s or a tap. */
    /** v0.9: the card can't start while a REQUIRED character isn't picked. */
    boolean cardBlocked() {
        return !levelIsCustom && curLevel >= 0 && curLevel < 20
                && LV_REQ[curLevel] >= 0 && selChar != LV_REQ[curLevel];
    }
    void selectChar(int i) {
        if (i == selChar) return;
        selChar = i;
        prefs.edit().putInt("char", i).apply();
        sfx(Snd.TAP); buzzMenu();
    }
    void drawCard(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB3000000);
        float px = W * 0.07f, pw = W * 0.86f, py = viewH * 0.20f, ph = viewH * 0.47f;
        // v1.0 kit frame; the WORLD x-y line moves up into the ribbon.
        drawPanelFrame(cv, px, py, pw, ph, "WORLD " + (curLevel / 4 + 1) + "-" + (curLevel % 4 + 1));
        textPx(cv, LEVELS[curLevel].name.toUpperCase(java.util.Locale.US), W / 2f, py + C * 7.0f, C * 1.65f, th().panelText, Paint.Align.CENTER);
        textPx(cv, LEVELS[curLevel].zone, W / 2f, py + C * 9.2f, C * 1.25f, th().accent, Paint.Align.CENTER);
        float hu = C * 0.52f;
        for (int i = 0; i < hearts; i++)
            drawMapSprite(cv, HEART_MAP, W / 2f + (i - (hearts - 1) / 2f) * C * 5.4f - 9 * hu / 2f, py + C * 10.8f, hu, false, heartPal());
        // v0.9: who this level wants — and a mini cast row to fix it right here
        int req = levelIsCustom ? -1 : LV_REQ[curLevel], rec = levelIsCustom ? (runMeta != null ? runMeta.hero : -1) : LV_REC[curLevel];   // v1.9 (§3.9): a custom's designed hero is its card recommendation
        if (req >= 0)
            textPx(cv, "NEEDS: " + CAST_NAMES[req] + " — " + CAST_ABIL[req], W / 2f, py + C * 13.4f, C * 1.3f, cardBlocked() ? 0xFFFF6B6B : 0xFFFFD23F, Paint.Align.CENTER);
        else if (rec >= 0)
            textPx(cv, "RECOMMENDED: " + CAST_NAMES[rec] + " — " + CAST_ABIL[rec], W / 2f, py + C * 13.4f, C * 1.3f, 0xFF9FD8FF, Paint.Align.CENTER);
        else
            textPx(cv, "ANY HERO WORKS HERE", W / 2f, py + C * 13.4f, C * 1.3f, 0xFF9FD8FF, Paint.Align.CENTER);
        float rowBase = py + ph - C * 6.4f;
        for (int i = 0; i < 5; i++) {
            float cx = W / 2f + (i - 2) * C * 6.6f;
            cardCastRects[i].set(cx - C * 3f, rowBase - C * 4.6f, cx + C * 3f, rowBase + C * 1.6f);
            if (i == selChar || i == req) {
                p.setColor(i == selChar ? 0xFFFFD23F : 0xFFFF9F1C); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(cardCastRects[i], C * 0.5f, C * 0.5f, p);   // v0.99: no copy alloc; radius cell-scaled (was raw 10px) p.setStyle(Paint.Style.FILL);
            }
            drawCharFigure(cv, i, cx / C, rowBase / C, 4.2f, true);
            textPx(cv, CAST_NAMES[i], cx, rowBase + C * 1.35f, C * 0.95f, i == selChar ? 0xFFFFD23F : 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (cardBlocked())
            textPx(cv, "PICK " + CAST_NAMES[req] + " TO START!", W / 2f, py + ph - C * 0.7f, C * 1.1f, 0xFFFF6B6B, Paint.Align.CENTER);
        else if ((int) (time * 2) % 2 == 0) {
            textPx(cv, "TAP TO START", W / 2f, py + ph - C * 0.7f, C * 1.1f, 0xFF9FD8FF, Paint.Align.CENTER);
            float sbob = (float) Math.sin(time * 4.2f) * C * 0.16f;   // v1.0 kit cursor stars flank the primary action
            drawStarShape(cv, W / 2f - C * 5.4f, py + ph - C * 1.05f + sbob, C * 0.55f, th().accent2);
            drawStarShape(cv, W / 2f + C * 5.4f, py + ph - C * 1.05f + sbob, C * 0.55f, th().accent2);
        }
    }

    static String fmtTime(float t) {
        int m = (int) (t / 60f);
        float sec = t - m * 60f;
        int s10 = Math.round(sec * 10f);   // v0.99 audit: manual tenths — no String.format (formatter machinery per call)
        return m + ":" + (s10 < 100 ? "0" : "") + (s10 / 10) + "." + (s10 % 10);
    }

    /** LEVEL CLEAR panel: time, coins earned this level, hearts left, and
     *  the star rating animating in (custom builds earn no stars). */
    void drawClear(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB3000000);
        float px = W * 0.07f, pw = W * 0.86f, py = viewH * 0.15f, ph = viewH * 0.60f;
        // v1.0 kit frame; the title moves up into the ribbon.
        drawPanelFrame(cv, px, py, pw, ph, "LEVEL CLEAR!");
        float lx = px + pw * 0.18f, rx = px + pw * 0.82f;
        textPx(cv, "TIME", lx, py + C * 8.6f, C * 1.5f, th().panelDim, Paint.Align.LEFT);
        textPx(cv, fmtTime(levelTime), rx, py + C * 8.6f, C * 1.5f, th().panelText, Paint.Align.RIGHT);
        textPx(cv, "COINS", lx, py + C * 11.2f, C * 1.5f, th().panelDim, Paint.Align.LEFT);
        textPx(cv, "+" + (coins - levelCoins0), rx, py + C * 11.2f, C * 1.5f, th().accent2, Paint.Align.RIGHT);
        textPx(cv, "HEARTS LEFT", lx, py + C * 13.8f, C * 1.5f, th().panelDim, Paint.Align.LEFT);
        textPx(cv, String.valueOf(hearts), rx, py + C * 13.8f, C * 1.5f, 0xFFE63946, Paint.Align.RIGHT);
        if (levelIsCustom) {
            textPx(cv, "CUSTOM BUILD - NO STARS", W / 2f, py + C * 17.6f, C * 1.3f, th().panelDim, Paint.Align.CENTER);
        } else {
            for (int k = 0; k < 3; k++) {
                float cx = W / 2f + (k - 1) * C * 4.8f, cy = py + C * 17.4f;
                boolean earned = k < clearStars;
                boolean shown = clearT > 0.25f + k * 0.35f;
                float r = C * 1.55f;
                if (earned && shown) {
                    float pop = Math.max(0f, 1f - (clearT - 0.25f - k * 0.35f) * 3f);
                    r *= 1f + 0.35f * pop;
                }
                drawStarShape(cv, cx, cy, r, (earned && shown) ? 0xFFFFD23F : 0xFF3A4152);
            }
            if (clearBest && clearT > 1.4f)
                textPx(cv, "NEW BEST!", W / 2f, py + C * 20.6f, C * 1.35f, 0xFFFFD23F, Paint.Align.CENTER);
        }
        kitCursor(cv, W / 2f - W * 0.28f - C * 2.7f, py + ph - C * 3.55f);   // v1.0 kit cursor on the primary action
        pixelButton(cv, btnClearOk, W / 2f - W * 0.28f, py + ph - C * 5.6f, W * 0.56f, C * 4.1f, "CONTINUE", th().btnOk, 0xFFFFFFFF);
    }

    /** Settings panel: music/SFX sliders + haptics/attract/intro toggles.
     *  Reachable from the pause menu, the map and the start screen. */
    void drawSettings(Canvas cv) {
        float pw = W * 0.88f, px = (W - pw) / 2f, ph = C * 89.5f, py = (H - ph) / 2f;   // v0.98: panel grew for the APP ORDER row + CLOSE clearance (v0.97: 73.8); v0.99: grew again for the SAFE MODE TEST lab row; v2.2: +5 for the version/art footer line
        setPanel.set(px, py, px + pw, py + ph);
        rectPx(cv, 0, 0, W, H, 0xB8000000);
        // v1.0 kit frame; the title moves up into the ribbon.
        drawPanelFrame(cv, px, py, pw, ph, "SETTINGS");
        drawSliderRow(cv, px, pw, py + C * 7.2f, "MUSIC", setMusic, setSliderMusic);
        drawSliderRow(cv, px, pw, py + C * 11.8f, "SFX", setSfx, setSliderSfx);
        drawToggleRow(cv, px, pw, py + C * 16.4f, "HAPTICS", setHaptics, btnTogHaptics);
        drawToggleRow(cv, px, pw, py + C * 20.6f, "ATTRACT MODE", setAttract, btnTogAttract);
        drawToggleRow(cv, px, pw, py + C * 24.8f, "INTRO MOVIE", setIntro, btnTogIntro);
        drawToggleRow(cv, px, pw, py + C * 29.0f, "RINGER RESPECT", setRinger, btnTogRinger);   // v0.95
        drawToggleRow(cv, px, pw, py + C * 33.2f, "TIME WORLD", setTimeWorld, btnTogTimeWorld);
        drawActionRow(cv, px, pw, py + C * 37.4f, "THEME", THEME_NAMES[setTheme], btnSetTheme);
        // v0.97: PAX STYLE row removed (see field note) — rows below closed up one slot.
        drawActionRow(cv, px, pw, py + C * 41.6f, "NOTIFICATIONS", notifEnabled() ? "ON" : "OFF", btnSetNotif);
        drawActionRow(cv, px, pw, py + C * 45.8f, "CALENDAR", calGranted() ? "ON" : "OFF", btnSetCal);
        String wxVal = wxCity == null || wxCity.isEmpty() ? "SET" : wxCity.toUpperCase(Locale.US);
        if (wxVal.length() > 10) wxVal = wxVal.substring(0, 10);
        drawActionRow(cv, px, pw, py + C * 50.0f, "WEATHER CITY", wxVal, btnSetWeather);   // v0.95
        drawActionRow(cv, px, pw, py + C * 54.2f, "HIDDEN APPS", hiddenPkgs.isEmpty() ? "NONE" : hiddenPkgs.size() + " HIDDEN", btnSetHidden);   // v0.95
        drawActionRow(cv, px, pw, py + C * 58.4f, "MAP WIDGET", host.widgetId() >= 0 ? "REMOVE" : "PICK", btnSetWidget);
        drawActionRow(cv, px, pw, py + C * 62.6f, "QUICK TOGGLES", "OPEN", btnSetToggles);
        drawActionRow(cv, px, pw, py + C * 66.8f, "REPLAY INTRO", "SHOW", btnSetReplay);   // v0.95
        drawAppOrderRow(cv, px, pw, py + C * 71.0f);   // v0.98
        drawActionRow(cv, px, pw, py + C * 75.2f, "SAFE MODE TEST", "TRY", btnSetSafeTest);   // v0.99 lab: enter Safe Mode on purpose (session only, no crash recorded)
        // v2.2: the build identifies itself at the foot of Settings —
        // version for bug reports, art state so a degraded init (MUST-2)
        // is never silent.
        textPx(cv, "MATA BROS " + BUILD_VERSION + "  •  ART: " + (artDegraded ? "REDUCED — LOW MEMORY" : "FULL"),
                W / 2f, py + C * 81.6f, C * 1.12f, th().panelDim, Paint.Align.CENTER);
        pixelButton(cv, btnSettingsClose, W / 2f - W * 0.28f, py + ph - C * 5.4f, W * 0.56f, C * 4.1f, "CLOSE", th().btnOk, 0xFFFFFFFF);
    }

    void drawSliderRow(Canvas cv, float px, float pw, float ry, String label, int val, RectF track) {
        drawRowChip(cv, px + C * 1.1f, ry - C * 0.75f, 0);   // v1.0 kit row chip
        drawRowStitch(cv, px + C * 1.1f, px + pw - C * 1.1f, ry + C * 2.9f);
        textPx(cv, label, px + C * 4.3f, ry + C * 0.5f, C * 1.45f, th().panelDim, Paint.Align.LEFT);
        textPx(cv, val + "%", px + pw - C * 1.6f, ry + C * 0.5f, C * 1.45f, th().panelText, Paint.Align.RIGHT);
        float tx = px + pw * 0.30f, tw = pw * 0.52f, ty = ry - C * 0.55f, thgt = C * 1.1f;
        track.set(tx, ty, tx + tw, ty + thgt);
        roundRectPx(cv, tx, ty, tw, thgt, thgt / 2f, setTheme == 2 ? 0xFFC4A582 : 0xFF2A3040);
        float fw = tw * val / 100f;
        if (fw > 2) roundRectPx(cv, tx, ty, fw, thgt, thgt / 2f, th().accent2);
        circlePx(cv, tx + fw, ty + thgt / 2f, C * 1.05f, 0xFFFFFFFF);
        circlePx(cv, tx + fw, ty + thgt / 2f, C * 0.62f, th().accent);
    }

    void drawToggleRow(Canvas cv, float px, float pw, float ry, String label, boolean on, RectF btn) {
        drawRowChip(cv, px + C * 1.1f, ry - C * 0.35f, 1);   // v1.0 kit row chip
        drawRowStitch(cv, px + C * 1.1f, px + pw - C * 1.1f, ry + C * 2.95f);
        textPx(cv, label, px + C * 4.3f, ry + C * 0.9f, C * 1.45f, th().panelDim, Paint.Align.LEFT);
        pixelButton(cv, btn, px + pw * 0.66f, ry - C * 0.9f, pw * 0.28f, C * 3.2f, on ? "ON" : "OFF",
                on ? th().btnOk : (setTheme == 2 ? 0xFFB08A5F : 0xFF5A6272), 0xFFFFFFFF);
    }

    /** v0.98: APP ORDER row — the value text is long, so it gets a wider
     *  button and a smaller font than the standard action rows. Granted
     *  state is probed live every draw.
     *  v2.2-beta3: NO SILENT ALPHABETICAL FALLBACK. Without the grant the
     *  levels are A-Z and the row says exactly why — "NEEDS USAGE
     *  ACCESS" on a warning-red face — and its tap goes straight to the
     *  system's Usage Access screen. On return, onHostResume refreshes
     *  the stats and the distribution re-orders itself; nothing else
     *  needs touching. */
    void drawAppOrderRow(Canvas cv, float px, float pw, float ry) {
        drawRowChip(cv, px + C * 1.1f, ry - C * 0.35f, 3);   // v1.0 kit row chip (star = special)
        drawRowStitch(cv, px + C * 1.1f, px + pw - C * 1.1f, ry + C * 2.95f);
        textPx(cv, "APP ORDER", px + C * 4.3f, ry + C * 0.9f, C * 1.45f, th().panelDim, Paint.Align.LEFT);
        boolean granted = usageAccessGranted();
        String value = granted ? "BY USAGE" : "NEEDS USAGE ACCESS";
        float bx = px + pw * 0.34f, bw = pw * 0.62f, by = ry - C * 0.9f, bh = C * 3.2f;
        btnSetAppOrder.set(bx, by, bx + bw, by + bh);
        // v1.0: drawn with the kit button's bevel (border + inset face +
        // sheen + pressed state), keeping this row's custom wide geometry.
        boolean pressed = pressActive && btnSetAppOrder.contains(pressX, pressY);
        float aoSh = Math.max(2f, C * 0.15f);   // v0.99 size audit: shadow/strip were raw 3px/4px
        float dy = pressed ? aoSh : 0f;
        int faceBase = granted ? th().accent : 0xFFC0453E;   // v2.2-beta3: warning red while the grant is missing
        int face = pressed ? darken(faceBase, 0.74f) : faceBase;
        if (!pressed) rectPx(cv, bx + aoSh, by + aoSh, bw, bh, 0xFF101018);
        rectPx(cv, bx, by + dy, bw, bh, th().edge);
        float bw2 = Math.max(2f, C * 0.13f);
        rectPx(cv, bx + bw2, by + dy + bw2, bw - bw2 * 2, bh - bw2 * 2, face);
        rectPx(cv, bx + bw2, by + dy + bw2, bw - bw2 * 2, Math.max(2f, C * 0.2f), 0x55FFFFFF);
        textPx(cv, value, bx + bw / 2f, by + dy + bh / 2f + bh * 0.16f, C * 1.02f, granted ? th().inkOnAccent : 0xFFFFFFFF, Paint.Align.CENTER);
    }

    /** v0.8: label + wide value button (theme name, ON/OFF, PICK/REMOVE...). */
    void drawActionRow(Canvas cv, float px, float pw, float ry, String label, String value, RectF btn) {
        drawRowChip(cv, px + C * 1.1f, ry - C * 0.35f, 2);   // v1.0 kit row chip
        drawRowStitch(cv, px + C * 1.1f, px + pw - C * 1.1f, ry + C * 2.95f);
        textPx(cv, label, px + C * 4.3f, ry + C * 0.9f, C * 1.45f, th().panelDim, Paint.Align.LEFT);
        pixelButton(cv, btn, px + pw * 0.50f, ry - C * 0.9f, pw * 0.44f, C * 3.2f, value, th().accent, th().inkOnAccent);
    }

    boolean inSliderBand(RectF r, float x, float y) {
        return x >= r.left - C && x <= r.right + C && y >= r.top - C * 1.3f && y <= r.bottom + C * 1.3f;
    }

    void setSliderVal(int which, float x) {
        RectF r = which == 0 ? setSliderMusic : setSliderSfx;
        float f = (x - r.left) / Math.max(1f, r.width());
        int v = Math.round(Math.max(0f, Math.min(1f, f)) * 100);
        if (which == 0) { setMusic = v; if (snd != null) snd.setMusicVol(v / 100f); }
        else { setSfx = v; if (snd != null) snd.setSfxVol(v / 100f); }
    }

    /** Settings owns the touch stream while open (sliders drag). */
    boolean touchSettings(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) {
            if (btnSettingsClose.contains(x, y)) { settingsOpen = false; dragSlider = -1; saveSettings(); sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnTogHaptics.contains(x, y)) { setHaptics = !setHaptics; saveSettings(); sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnTogAttract.contains(x, y)) { setAttract = !setAttract; saveSettings(); sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnTogIntro.contains(x, y)) { setIntro = !setIntro; saveSettings(); sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnTogRinger.contains(x, y)) { setRinger = !setRinger; ringerCheckMs = 0; ringerTick(); saveSettings(); sfx(Snd.TAP); buzzMenu(); showToast(setRinger ? "RINGER RESPECT ON" : "RINGER RESPECT OFF"); return true; }   // v0.95
            if (btnSetWeather.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.showCityPrompt(wxCity == null ? "" : wxCity); return true; }   // v0.95
            if (btnSetHidden.contains(x, y)) { settingsOpen = false; hiddenOpen = true; hiddenFromSettings = true; sfx(Snd.TAP); buzzMenu(); return true; }   // v0.95
            if (btnSetReplay.contains(x, y)) {   // v0.95: back to the start screen, cards up
                settingsOpen = false; saveSettings(); paused = false;
                screen = S_LOAD; startOnboarding(true);
                return true;
            }
            if (btnTogTimeWorld.contains(x, y)) { setTimeWorld = !setTimeWorld; todCheckMs = 0; saveSettings(); sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnSetTheme.contains(x, y)) { setTheme = (setTheme + 1) % THEMES.length; saveSettings(); sfx(Snd.TAP); buzzMenu(); showToast("THEME: " + THEME_NAMES[setTheme]); return true; }
            if (btnSetNotif.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.openNotifSettings(); return true; }
            if (btnSetCal.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); if (!calGranted()) host.requestCalendar(); else showToast("CALENDAR IS ON"); return true; }
            if (btnSetWidget.contains(x, y)) {
                sfx(Snd.TAP); buzzMenu();
                if (host.widgetId() >= 0) { host.removeWidget(); showToast("WIDGET REMOVED"); }
                else host.pickWidget();
                return true;
            }
            if (btnSetToggles.contains(x, y)) { settingsOpen = false; togglesOpen = true; sfx(Snd.TAP); buzzMenu(); return true; }
            if (btnSetAppOrder.contains(x, y)) {   // v0.98
                sfx(Snd.TAP); buzzMenu();
                if (usageAccessGranted()) { refreshUsageStats(); showToast("APPS ORDERED BY USAGE"); }
                else host.launchIntent(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                return true;
            }
            if (btnSetSafeTest.contains(x, y)) {   // v0.99 lab trigger: Safe Mode, on purpose, for verification
                settingsOpen = false; saveSettings();
                enterSafeMode("lab");
                return true;
            }
            if (inSliderBand(setSliderMusic, x, y)) { dragSlider = 0; setSliderVal(0, x); return true; }
            if (inSliderBand(setSliderSfx, x, y)) { dragSlider = 1; setSliderVal(1, x); return true; }
            return true;
        }
        if (act == MotionEvent.ACTION_MOVE) {
            if (dragSlider >= 0) setSliderVal(dragSlider, e.getX());
            return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (dragSlider >= 0) { dragSlider = -1; saveSettings(); }
            return true;
        }
        return true;
    }

    // ---------- v0.8 NOTIFICATIONS PANEL ----------
    /** The game-menu panel behind the MAIL signpost. Notification text lives
     *  ONLY here — the user's own panel, opened by their tap. */
    void drawNotifPanel(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xC2000000);
        float px = W * 0.05f, pw = W * 0.90f, py = H * 0.07f, ph = H * 0.80f;
        // v1.0 kit frame + ribbon; the close X becomes a kit button (same rect).
        drawPanelFrame(cv, px, py, pw, ph, "NOTIFICATIONS");
        pixelButton(cv, btnNotifClose, px + pw - C * 5.6f, py + C * 1.0f, C * 4.4f, C * 3.6f, "X", th().btnWarn, 0xFFFFFFFF);
        float listTop = py + C * 5.6f, listBot = py + ph - C * 1.6f;
        notifRowRects.clear(); notifRowItems.clear();
        if (!notifEnabled()) {
            textPx(cv, "NOTIFICATIONS ARE OFF", W / 2f, py + C * 10.5f, C * 1.5f, th().panelText, Paint.Align.CENTER);
            textPx(cv, "TURN THEM ON TO SEE MAIL IN THE GAME", W / 2f, py + C * 13.0f, C * 1.05f, th().panelDim, Paint.Align.CENTER);
            // v1.0: kit button (same rect the old hand-drawn button used)
            pixelButton(cv, btnNotifEnable, W / 2f - W * 0.30f, py + C * 15.5f, W * 0.60f, C * 3.9f, "ENABLE NOTIFICATIONS", th().accent, th().inkOnAccent);
            return;
        }
        java.util.List<NotifListener.Item> items = new java.util.ArrayList<>(NotifListener.latest);
        if (items.isEmpty()) {
            textPx(cv, "NO NOTIFICATIONS", W / 2f, py + C * 11f, C * 1.5f, th().panelText, Paint.Align.CENTER);
            textPx(cv, "YOU ARE ALL CAUGHT UP", W / 2f, py + C * 13.5f, C * 1.05f, th().panelDim, Paint.Align.CENTER);
            return;
        }
        float rowH = C * 5.6f;
        float totalH = items.size() * rowH;
        if (notifScroll > totalH - (listBot - listTop)) notifScroll = Math.max(0, totalH - (listBot - listTop));
        cv.save();
        cv.clipRect(px, listTop, px + pw, listBot);
        for (int i = 0; i < items.size(); i++) {
            NotifListener.Item it = items.get(i);
            float ry = listTop + i * rowH - notifScroll;
            if (ry + rowH < listTop || ry > listBot) continue;
            RectF rr = new RectF(px + C * 1.2f, ry, px + pw - C * 1.2f, ry + rowH - C * 0.7f);
            notifRowRects.add(rr); notifRowItems.add(it);
            rectPx(cv, rr.left, rr.top, rr.width(), rr.height(), setTheme == 2 ? 0xFFF3DFC0 : 0xFF1B2436);
            rectPx(cv, rr.left, rr.top, 5, rr.height(), th().accent);
            rectPx(cv, rr.left, rr.top, rr.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);   // v1.0 kit bevel sheen on list rows
            rectPx(cv, rr.left, rr.bottom - Math.max(2f, C * 0.18f), rr.width(), Math.max(2f, C * 0.18f), 0x22000000);
            AppEntry a = appByPkg(it.pkg);
            float isz = C * 3.2f;
            if (a != null && a.icon != null) { tmpRf.set(rr.left + C * 0.9f, rr.top + C * 0.8f, rr.left + C * 0.9f + isz, rr.top + C * 0.8f + isz); cv.drawBitmap(a.icon, null, tmpRf, null); }   // v0.99 audit: scratch dst
            String head = (it.label != null ? it.label : it.pkg).toUpperCase(Locale.US);
            textPx(cv, head, rr.left + C * 4.8f, rr.top + C * 1.9f, C * 1.2f, th().accent2, Paint.Align.LEFT);
            textPx(cv, relTime(it.when), rr.right - C * 0.8f, rr.top + C * 1.9f, C * 1.05f, th().panelDim, Paint.Align.RIGHT);
            String body = (it.title != null && !it.title.isEmpty()) ? it.title
                    : (it.text != null ? it.text : "");
            if (it.title != null && !it.title.isEmpty() && it.text != null && !it.text.isEmpty())
                body = it.title + " - " + it.text;
            tp.setTextSize(C * 1.05f);
            while (tp.measureText(body) > rr.width() - C * 5.6f && body.length() > 4)
                body = body.substring(0, body.length() - 1);
            textPx(cv, body, rr.left + C * 4.8f, rr.top + C * 3.9f, C * 1.05f, th().panelText, Paint.Align.LEFT);
        }
        cv.restore();
    }
    boolean touchNotif(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) { notifDownY = y; notifDragged = false; return true; }
        if (act == MotionEvent.ACTION_MOVE) {
            float dy = notifDownY - y;
            if (Math.abs(notifDownY - y) > 2) notifDragged = true;
            notifScroll += dy; notifScrollVel = Math.max(-C * 2.2f, Math.min(C * 2.2f, dy));
            notifDownY = y;
            if (notifScroll < 0) notifScroll = 0;
            return true;
        }
        if (act == MotionEvent.ACTION_UP) {
            if (!notifDragged) {
                if (btnNotifClose.contains(x, y)) { notifOpen = false; sfx(Snd.TAP); buzzMenu(); return true; }
                if (!notifEnabled() && btnNotifEnable.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.openNotifSettings(); return true; }
                for (int i = 0; i < notifRowRects.size(); i++) {
                    if (notifRowRects.get(i).contains(x, y)) {
                        NotifListener.Item it = notifRowItems.get(i);
                        notifOpen = false;
                        AppEntry a = appByPkg(it.pkg);
                        host.launchApp(it.pkg, a != null ? a.cls : null);
                        return true;
                    }
                }
            }
            return true;
        }
        return true;
    }

    // ---------- v0.95 APP ACTIONS SHEET ----------
    /** One sheet for every place an app appears: the SELECT menu (from 0),
     *  an icon cloud (1), a dock slot (2). Rows are rebuilt per context;
     *  ADD TO DOCK with a full dock swaps the sheet into slot-picker mode. */
    void openAppSheet(AppEntry a, int from, int dockIdx) {
        if (a == null) return;
        sheetApp = a; sheetFrom = from; sheetDockIdx = dockIdx; sheetPickDock = false;
        sheetSawDown = false;
        lpPointerDown = false; lpApp = null;
        sfx(Snd.TAP); buzzMenu();
    }
    void closeAppSheet() { sheetApp = null; sheetFrom = -1; sheetDockIdx = -1; sheetPickDock = false; }
    boolean sheetSawDown = false;
    /** Build the (label, action) rows for the current sheet state. */
    void sheetRows(List<String> labels, List<Integer> acts) {
        labels.clear(); acts.clear();
        if (sheetPickDock) {
            for (int i = 0; i < 4; i++) {
                AppEntry occ = dockApp(i);
                labels.add("SLOT " + (i + 1) + ": " + (occ != null ? occ.label.toUpperCase(Locale.US) : "EMPTY"));
                acts.add(SA_SLOT0 + i);
            }
            labels.add("CANCEL"); acts.add(SA_CANCEL);
            return;
        }
        labels.add("OPEN"); acts.add(SA_OPEN);
        if (sheetFrom == 2) { labels.add("CHANGE APP"); acts.add(SA_CHANGE); }
        labels.add("APP INFO"); acts.add(SA_INFO);
        if (sheetFrom != 2) {
            labels.add("UNINSTALL"); acts.add(SA_UNINSTALL);
            labels.add("ADD TO DOCK"); acts.add(SA_ADD_DOCK);
            labels.add("HIDE APP"); acts.add(SA_HIDE);
        } else {
            labels.add("REMOVE FROM DOCK"); acts.add(SA_REMOVE);
        }
        labels.add("CANCEL"); acts.add(SA_CANCEL);
    }
    void drawAppSheet(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB8000000);
        List<String> labels = new ArrayList<>(); List<Integer> acts = new ArrayList<>();
        sheetRows(labels, acts);
        float pw = W * 0.80f, px = (W - pw) / 2f;
        float rowH = C * 4.6f, headH = C * 6.4f;
        float ph = headH + labels.size() * rowH + C * 1.2f;
        float py = (H - ph) / 2f;
        // v1.0 kit frame (no ribbon — the sheet header carries the app name)
        drawPanelFrame(cv, px, py, pw, ph, null);
        float isz = C * 3.6f;
        if (sheetApp.icon != null) { tmpRf.set(px + C * 1.4f, py + C * 1.3f, px + C * 1.4f + isz, py + C * 1.3f + isz); cv.drawBitmap(sheetApp.icon, null, tmpRf, null); }   // v0.99 audit: scratch dst
        String title = sheetPickDock ? "DOCK IS FULL - PICK A SLOT"
                : sheetApp.label.toUpperCase(Locale.US);
        tp.setTextSize(C * 1.5f);
        while (tp.measureText(title) > pw - C * 6.5f && title.length() > 4) title = title.substring(0, title.length() - 1);
        textPx(cv, title, px + C * 5.8f, py + C * 3.3f, C * 1.5f, th().accent2, Paint.Align.LEFT);
        if (!sheetPickDock)
            textPx(cv, sheetFrom == 2 ? "DOCK SLOT " + (sheetDockIdx + 1) : "APP ACTIONS",
                    px + C * 5.8f, py + C * 5.5f, C * 1.0f, th().panelDim, Paint.Align.LEFT);
        sheetRowRects.clear(); sheetRowActs.clear();
        for (int i = 0; i < labels.size(); i++) {
            float ry = py + headH + i * rowH;
            RectF r = new RectF(px + C * 1.1f, ry, px + pw - C * 1.1f, ry + rowH - C * 0.8f);
            sheetRowRects.add(r); sheetRowActs.add(acts.get(i));
            boolean danger = acts.get(i) == SA_UNINSTALL || acts.get(i) == SA_REMOVE;
            boolean rowPressed = pressActive && r.contains(pressX, pressY);   // v1.0 kit press feedback on sheet rows
            int rowFill = setTheme == 2 ? 0xFFF3DFC0 : 0xFF1B2436;
            if (rowPressed) rowFill = darken(rowFill, 0.72f);
            if (!rowPressed) rectPx(cv, r.left + 3, r.top + 3, r.width(), r.height(), 0xFF101018);
            rectPx(cv, r.left, r.top + (rowPressed ? 3 : 0), r.width(), r.height(), rowFill);
            rectPx(cv, r.left, r.top + (rowPressed ? 3 : 0), 5, r.height(), danger ? th().btnWarn : th().accent);
            rectPx(cv, r.left, r.top + (rowPressed ? 3 : 0), r.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);   // kit bevel sheen
            textPx(cv, labels.get(i), r.left + C * 1.5f, r.top + (rowPressed ? 3 : 0) + C * 2.6f, C * 1.35f, th().panelText, Paint.Align.LEFT);
        }
    }
    boolean touchAppSheet(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) { sheetSawDown = true; return true; }
        if (act == MotionEvent.ACTION_UP) {
            // the finger that HELD the app open releases into this handler:
            // ignore that first UP — only a fresh tap (DOWN seen here) acts.
            if (!sheetSawDown) return true;
            sheetSawDown = false;
            for (int i = 0; i < sheetRowRects.size(); i++)
                if (sheetRowRects.get(i).contains(x, y)) { sheetDo(sheetRowActs.get(i)); return true; }
            closeAppSheet();   // tap outside = cancel
            return true;
        }
        return true;
    }
    void sheetDo(int act) {
        AppEntry a = sheetApp;
        if (a == null) { closeAppSheet(); return; }
        if (act >= SA_SLOT0 && act <= SA_SLOT0 + 3) {   // slot-picker choice
            int slot = act - SA_SLOT0;
            dockPkg[slot] = a.pkg; dockCls[slot] = a.cls; saveDock();
            closeAppSheet();
            sfx(Snd.TAP); buzzMenu();
            showToast(a.label.toUpperCase(Locale.US) + " IS IN THE DOCK");
            return;
        }
        switch (act) {
            case SA_OPEN: {
                boolean fromMenu = sheetFrom == 0;
                closeAppSheet();
                if (fromMenu) closeAppsMenu();
                host.launchApp(a.pkg, a.cls);
                break;
            }
            case SA_INFO:
                closeAppSheet(); sfx(Snd.TAP); buzzMenu();
                host.launchIntent(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:" + a.pkg)));
                break;
            case SA_UNINSTALL:
                closeAppSheet(); sfx(Snd.TAP); buzzMenu();
                host.launchIntent(new Intent(Intent.ACTION_DELETE, android.net.Uri.parse("package:" + a.pkg)));
                break;
            case SA_ADD_DOCK: {
                for (int i = 0; i < 4; i++) {
                    if (dockPkg[i] == null) {
                        dockPkg[i] = a.pkg; dockCls[i] = a.cls; saveDock();
                        closeAppSheet();
                        sfx(Snd.TAP); buzzMenu();
                        showToast(a.label.toUpperCase(Locale.US) + " IS IN THE DOCK");
                        return;
                    }
                }
                sheetPickDock = true;   // full: the sheet becomes the slot picker
                sfx(Snd.TAP); buzzMenu();
                break;
            }
            case SA_HIDE:
                closeAppSheet();
                hideApp(a.pkg);
                sfx(Snd.TAP); buzzMenu();
                break;
            case SA_CHANGE: {
                int slot = sheetDockIdx;
                closeAppSheet();
                openAppsForPick(slot);
                break;
            }
            case SA_REMOVE: {
                int slot = sheetDockIdx;
                if (slot >= 0 && slot < 4) { dockPkg[slot] = null; dockCls[slot] = null; saveDock(); }
                closeAppSheet();
                sfx(Snd.TAP); buzzMenu();
                showToast("DOCK SLOT CLEARED");
                break;
            }
            default:   // SA_CANCEL and anything else
                closeAppSheet();
                sfx(Snd.TAP); buzzMenu();
                break;
        }
    }

    // ---------- v0.95 HIDDEN APPS PANEL ----------
    void drawHiddenPanel(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xC2000000);
        float px = W * 0.05f, pw = W * 0.90f, py = H * 0.10f;
        List<AppEntry> hid = new ArrayList<>();
        for (AppEntry a : apps) if (isHidden(a.pkg)) hid.add(a);
        float rowH = C * 5.6f;
        float ph = C * 8.6f + Math.max(1, Math.min(9, hid.size())) * rowH + C * 1.6f;
        // v1.0 kit frame + ribbon; the close X becomes a kit button (same rect).
        drawPanelFrame(cv, px, py, pw, ph, "HIDDEN APPS");
        pixelButton(cv, btnHiddenClose, px + pw - C * 5.6f, py + C * 1.0f, C * 4.4f, C * 3.6f, "X", th().btnWarn, 0xFFFFFFFF);
        textPx(cv, "TAP AN APP TO BRING IT BACK", px + C * 2.2f, py + C * 6.6f, C * 1.05f, th().panelDim, Paint.Align.LEFT);
        hiddenRowRects.clear(); hiddenRowApps.clear();
        if (hid.isEmpty()) {
            textPx(cv, "NOTHING HIDDEN", W / 2f, py + C * 11f, C * 1.4f, th().panelText, Paint.Align.CENTER);
            return;
        }
        for (int i = 0; i < Math.min(9, hid.size()); i++) {
            AppEntry a = hid.get(i);
            float ry = py + C * 8.6f + i * rowH;
            RectF rr = new RectF(px + C * 1.2f, ry, px + pw - C * 1.2f, ry + rowH - C * 0.7f);
            hiddenRowRects.add(rr); hiddenRowApps.add(a);
            rectPx(cv, rr.left, rr.top, rr.width(), rr.height(), setTheme == 2 ? 0xFFF3DFC0 : 0xFF1B2436);
            rectPx(cv, rr.left, rr.top, 5, rr.height(), th().accent);
            rectPx(cv, rr.left, rr.top, rr.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);   // v1.0 kit bevel sheen on list rows
            rectPx(cv, rr.left, rr.bottom - Math.max(2f, C * 0.18f), rr.width(), Math.max(2f, C * 0.18f), 0x22000000);
            float isz = C * 3.2f;
            if (a.icon != null) { tmpRf.set(rr.left + C * 0.9f, rr.top + C * 0.8f, rr.left + C * 0.9f + isz, rr.top + C * 0.8f + isz); cv.drawBitmap(a.icon, null, tmpRf, null); }   // v0.99 audit: scratch dst
            textPx(cv, a.label.toUpperCase(Locale.US), rr.left + C * 4.8f, rr.top + C * 2.9f, C * 1.25f, th().panelText, Paint.Align.LEFT);
            textPx(cv, "UNHIDE", rr.right - C * 1.2f, rr.top + C * 2.9f, C * 1.15f, th().accent2, Paint.Align.RIGHT);
        }
        if (hid.size() > 9)
            textPx(cv, "AND " + (hid.size() - 9) + " MORE - UNHIDE SOME TO SEE THEM", W / 2f, py + ph - C * 0.4f, C * 0.95f, th().panelDim, Paint.Align.CENTER);
    }
    boolean touchHidden(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act != MotionEvent.ACTION_UP) return true;
        if (btnHiddenClose.contains(x, y)) { closeHiddenPanel(); sfx(Snd.TAP); buzzMenu(); return true; }
        for (int i = 0; i < hiddenRowRects.size(); i++) {
            if (hiddenRowRects.get(i).contains(x, y)) {
                unhideApp(hiddenRowApps.get(i).pkg);
                sfx(Snd.TAP); buzzMenu();
                return true;
            }
        }
        return true;
    }
    void closeHiddenPanel() {
        hiddenOpen = false;
        if (hiddenFromSettings) { hiddenFromSettings = false; settingsOpen = true; }
    }

    // ---------- v0.95 ONBOARDING (3 cards) ----------
    void startOnboarding(boolean replay) {
        if (introActive) stopIntro();
        onboardActive = true; onboardReplay = replay; onboardCard = 0; startIdleT = 0f;
    }
    void finishOnboarding() {
        onboardActive = false;
        if (!onboardReplay && !onboardDone) {
            onboardDone = true;
            prefs.edit().putBoolean("onboard_done", true).apply();
        }
        onboardReplay = false;
        startIdleT = 0f; lastTouchMs = System.currentTimeMillis();
        sfx(Snd.TAP); buzzMenu();
    }
    void drawOnboarding(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xC8000000);
        float px = W * 0.06f, pw = W * 0.88f, py = H * 0.16f, ph = C * 46f;
        String title = onboardCard == 0 ? "MAKE IT YOUR HOME" : onboardCard == 1 ? "YOUR APPS SEND YOU MAIL" : "MEET THE CREW";
        // v1.0 kit frame; the card title moves up into the ribbon, and the
        // close X gets the kit close-chip (same hit rect as before).
        drawPanelFrame(cv, px, py, pw, ph, title);
        btnObClose.set(px + pw - C * 5.2f, py + C * 0.9f, px + pw - C * 1.0f, py + C * 5.1f);
        pixelButton(cv, btnObClose, btnObClose.left, btnObClose.top, btnObClose.width(), btnObClose.height(), "X", th().btnWarn, 0xFFFFFFFF);
        textPx(cv, "CARD " + (onboardCard + 1) + " OF 3", px + C * 2f, py + C * 3.4f, C * 1.05f, th().panelDim, Paint.Align.LEFT);
        float ty = py + C * 9.2f;   // v1.0: tightened — the title lives in the ribbon now
        if (onboardCard == 0) {
            obLine(cv, ty, "MATA BROS IS A HOME SCREEN,"); ty += C * 2.9f;
            obLine(cv, ty, "NOT JUST A GAME. YOUR APPS, MAIL"); ty += C * 2.9f;
            obLine(cv, ty, "AND YOUR DAY LIVE IN THE WORLD."); ty += C * 2.9f;
            obLine(cv, ty, "SWITCH BACK ANY TIME - HELP >"); ty += C * 2.9f;   // v2.2 (MUST-4): the way out is named on card one
            obLine(cv, ty, "GAME SYSTEMS SHOWS HOW."); ty += C * 2.9f;
        } else if (onboardCard == 1) {
            obLine(cv, ty, "TURN ON NOTIFICATIONS AND UNREAD"); ty += C * 2.9f;
            obLine(cv, ty, "BADGES APPEAR ON THE APP CLOUDS,"); ty += C * 2.9f;
            obLine(cv, ty, "THE DOCK AND THE MAIL SIGNPOST."); ty += C * 2.9f;
            obLine(cv, ty, "TEXT LIVES ONLY IN THE MAIL PANEL,"); ty += C * 2.9f;   // v2.2 (MUST-6): the disclosure, on the card that asks
            obLine(cv, ty, "ON THIS PHONE. ONLY COUNTS ARE"); ty += C * 2.9f;
            obLine(cv, ty, "KEPT - NOTHING IS SENT ANYWHERE."); ty += C * 2.9f;
        } else {
            obLine(cv, ty, "TAP A HERO TO PICK THEM - EVERY"); ty += C * 2.9f;
            obLine(cv, ty, "LEVEL WAS BUILT FOR SOMEONE."); ty += C * 3.4f;
            for (int i = 0; i < 5; i++) {
                float cx = W / 2f + (i - 2) * C * 7.4f;
                obCastRects[i].set(cx - C * 3.4f, ty, cx + C * 3.4f, ty + C * 8.6f);
                if (i == selChar) {
                    p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                    cv.drawRoundRect(obCastRects[i], C * 0.5f, C * 0.5f, p);   // v0.99: no copy alloc; radius cell-scaled (was raw 10px) p.setStyle(Paint.Style.FILL);
                }
                drawCharFigure(cv, i, cx / C, (ty + C * 6.4f) / C, 5.4f, true);
                textPx(cv, CAST_NAMES[i], cx, ty + C * 8.3f, C * 0.92f, i == selChar ? 0xFFFFD23F : th().panelText, Paint.Align.CENTER);
            }
            ty += C * 10.2f;
            textPx(cv, CAST_NAMES[selChar] + " - " + CAST_ABIL[selChar], W / 2f, ty, C * 1.02f, 0xFFFFD23F, Paint.Align.CENTER);
            ty += C * 2.6f;
        }
        float by = py + ph - C * 11.6f;
        String primary = onboardCard == 0 ? "SET AS HOME" : onboardCard == 1 ? "ENABLE NOTIFICATIONS" : "LET'S GO";
        kitCursor(cv, W / 2f - W * 0.30f - C * 2.7f, by + C * 2.15f);   // v1.0 kit cursor on the primary action
        pixelButton(cv, btnObPrimary, W / 2f - W * 0.30f, by, W * 0.60f, C * 4.3f, primary, th().btnOk, 0xFFFFFFFF);
        if (onboardCard < 2) pixelButton(cv, btnObNext, W / 2f - W * 0.30f, by + C * 5.4f, W * 0.60f, C * 3.6f, "NEXT", th().accent, th().inkOnAccent);
        else btnObNext.set(0, 0, 0, 0);
        btnObSkip.set(px + C * 1.2f, py + ph - C * 4.4f, px + C * 9f, py + ph - C * 0.8f);
        textPx(cv, "SKIP", btnObSkip.left + C * 0.4f, btnObSkip.top + C * 2.5f, C * 1.25f, th().panelDim, Paint.Align.LEFT);
        for (int i = 0; i < 3; i++)
            circlePx(cv, W / 2f + (i - 1) * C * 2.2f, py + ph - C * 2.2f, C * 0.55f, i == onboardCard ? th().accent2 : 0xFF5A6272);
    }
    void obLine(Canvas cv, float y, String s) {
        textPx(cv, s, W / 2f, y, C * 1.28f, th().panelText, Paint.Align.CENTER);
    }
    boolean touchOnboarding(MotionEvent e, int act) {
        if (act != MotionEvent.ACTION_UP) return true;
        float x = e.getX(), y = e.getY();
        if (btnObClose.contains(x, y) || btnObSkip.contains(x, y)) { finishOnboarding(); return true; }
        if (onboardCard == 2) {
            for (int i = 0; i < 5; i++)
                if (obCastRects[i].contains(x, y)) { selectChar(i); return true; }
        }
        if (btnObPrimary.contains(x, y)) {
            if (onboardCard == 0) { host.requestHomeRole(); showToast("PICK MATA BROS AS HOME"); sfx(Snd.TAP); buzzMenu(); }
            else if (onboardCard == 1) { host.openNotifSettings(); sfx(Snd.TAP); buzzMenu(); }
            else finishOnboarding();
            return true;
        }
        if (onboardCard < 2 && btnObNext.contains(x, y)) { onboardCard++; sfx(Snd.TAP); buzzMenu(); return true; }
        return true;
    }

    // ---------- v0.8 QUICK TOGGLES ----------
    /** Big themed rows for the system toggles a launcher should reach fast.
     *  Most open their system settings page (Android does not let a launcher
     *  flip Wi-Fi/Bluetooth directly); TORCH flips for real; BRIGHTNESS has
     *  an in-panel slider when write-settings is granted. */
    void drawToggles(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xC2000000);
        float px = W * 0.06f, pw = W * 0.88f, py = H * 0.10f, ph = C * 47.6f;
        // v1.0 kit frame; the title moves up into the ribbon.
        drawPanelFrame(cv, px, py, pw, ph, "QUICK TOGGLES");
        float y = py + C * 6.4f;
        drawTogglePanelRow(cv, "WIFI", "SETTINGS", y, btnTogWifi); y += C * 5.6f;
        drawTogglePanelRow(cv, "BLUETOOTH", "SETTINGS", y, btnTogBt); y += C * 5.6f;
        drawTogglePanelRow(cv, "TORCH", torchOn ? "ON" : "OFF", y, btnTogTorch); y += C * 5.6f;
        drawTogglePanelRow(cv, "DO NOT DISTURB", "SETTINGS", y, btnTogDnd); y += C * 5.6f;
        textPx(cv, "BRIGHTNESS", px + C * 2.2f, y + C * 0.5f, C * 1.4f, th().panelText, Paint.Align.LEFT);
        int cur = -1;
        try { cur = Settings.System.getInt(getContext().getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, -1); } catch (Exception ignored) {}
        String bv = cur < 0 ? "--" : Math.round(cur / 255f * 100) + "%";
        textPx(cv, bv, px + pw - C * 2.2f, y + C * 0.5f, C * 1.4f, th().accent2, Paint.Align.RIGHT);
        float sx = px + C * 2.2f, sw = pw - C * 4.4f;
        btnTogBright.set(sx, y + C * 1.1f, sx + sw, y + C * 3.0f);
        rectPx(cv, sx, y + C * 1.1f, sw, C * 1.9f, setTheme == 2 ? 0xFFC4A582 : 0xFF39404E);
        if (cur >= 0) {
            rectPx(cv, sx, y + C * 1.1f, sw * (cur / 255f), C * 1.9f, th().accent);
            float kx = sx + sw * (cur / 255f);
            rectPx(cv, kx - C * 0.55f, y + C * 0.65f, C * 1.1f, C * 2.8f, th().accent2);
        }
        y += C * 5.6f;
        drawTogglePanelRow(cv, "AIRPLANE MODE", "SETTINGS", y, btnTogAir); y += C * 5.6f;
        pixelButton(cv, btnTogClose, px + pw * 0.22f, py + ph - C * 5.3f, pw * 0.56f, C * 3.9f, "CLOSE", th().btnOk, 0xFFFFFFFF);
    }
    void drawTogglePanelRow(Canvas cv, String label, String state, float y, RectF out) {
        float px = W * 0.06f, pw = W * 0.88f;
        out.set(px + C * 1.2f, y, px + pw - C * 1.2f, y + C * 4.3f);
        boolean rowPressed = pressActive && out.contains(pressX, pressY);   // v1.0 kit press feedback
        int rowFill = setTheme == 2 ? 0xFFF3DFC0 : 0xFF1B2436;
        if (rowPressed) rowFill = darken(rowFill, 0.72f);
        float dy = rowPressed ? Math.max(2f, C * 0.15f) : 0f;
        if (!rowPressed) rectPx(cv, out.left + 3, out.top + 3, out.width(), out.height(), 0xFF101018);
        rectPx(cv, out.left, out.top + dy, out.width(), out.height(), rowFill);
        rectPx(cv, out.left, out.top + dy, 5, out.height(), th().accent);
        rectPx(cv, out.left, out.top + dy, out.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);   // kit bevel sheen
        textPx(cv, label, out.left + C * 1.6f, out.top + dy + C * 2.8f, C * 1.5f, th().panelText, Paint.Align.LEFT);
        textPx(cv, state, out.right - C * 1.6f, out.top + dy + C * 2.8f, C * 1.35f, th().accent2, Paint.Align.RIGHT);
    }
    boolean touchToggles(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) {
            if (btnTogBright.contains(x, y) && Settings.System.canWrite(getContext())) {
                dragBright = true; setBrightnessFromX(x);
            }
            return true;
        }
        if (act == MotionEvent.ACTION_MOVE) { if (dragBright) setBrightnessFromX(x); return true; }
        if (act == MotionEvent.ACTION_UP) {
            if (dragBright) { dragBright = false; return true; }
            if (btnTogClose.contains(x, y)) { togglesOpen = false; sfx(Snd.TAP); buzzMenu(); }
            else if (btnTogWifi.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.launchIntent(new Intent(Settings.Panel.ACTION_WIFI)); }
            else if (btnTogBt.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.launchIntent(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }
            else if (btnTogTorch.contains(x, y)) {
                int r = host.toggleTorch();
                if (r >= 0) { torchOn = r == 1; sfx(Snd.TAP); buzzMenu(); }
                else showToast("TORCH NOT AVAILABLE");
            }
            else if (btnTogDnd.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.launchIntent(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
            else if (btnTogAir.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); host.launchIntent(new Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)); }
            else if (btnTogBright.contains(x, y) && !Settings.System.canWrite(getContext())) {
                sfx(Snd.TAP); buzzMenu();
                try {
                    host.launchIntent(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            android.net.Uri.parse("package:" + getContext().getPackageName())));
                } catch (Exception ex) { showToast("OPEN SETTINGS TO ALLOW BRIGHTNESS"); }
            }
            return true;
        }
        return true;
    }
    void setBrightnessFromX(float x) {
        float frac = (x - btnTogBright.left) / btnTogBright.width();
        frac = Math.max(0.02f, Math.min(1f, frac));
        try {
            ContentResolver cr = getContext().getContentResolver();
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, Math.round(frac * 255f));
        } catch (Exception ignored) {}
    }

    /** Taps while a level overlay (card / clear panel / pause) owns the screen. */
    void tapOverlayLevel(float x, float y) {
        if (clearPanel) {
            clearPanel = false; levelDone = false;
            sfx(Snd.TAP); buzzMenu();
            screen = S_MAP;
            return;
        }
        if (cardActive) {
            // v0.9: the mini cast row selects; a required mismatch keeps the card up
            for (int i = 0; i < 5; i++) {
                if (cardCastRects[i].contains(x, y)) {
                    selectChar(i);
                    heroChar = selChar;
                    if (!cardBlocked()) cardActive = false;
                    return;
                }
            }
            if (!cardBlocked()) cardActive = false;
            else { showToast("THIS LEVEL NEEDS " + CAST_NAMES[LV_REQ[curLevel]] + "!"); sfx(Snd.BUMP); }
            return;
        }
        if (paused) {
            if (btnPauseResume.contains(x, y)) { paused = false; sfx(Snd.PAUSE); buzzMenu(); }
            else if (btnPauseRestart.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); restartLevel(); }
            else if (btnPauseSettings.contains(x, y)) { settingsOpen = true; settingsFrom = 0; sfx(Snd.TAP); buzzMenu(); }
            else if (btnPauseToggles.contains(x, y)) { togglesOpen = true; sfx(Snd.TAP); buzzMenu(); }   // v0.8
            else if (btnPauseGear.contains(x, y)) { gearOpen = true; gearSel = -1; sfx(Snd.TAP); buzzMenu(); }   // v1.2: pause stays up behind the panel
            else if (btnPauseHelp.contains(x, y)) { openHelp(); }   // v2.1: pause stays up behind the hub
            else if (btnPauseQuit.contains(x, y)) { paused = false; sfx(Snd.TAP); buzzMenu(); screen = S_MAP; }
        }
    }

    /** The map node under a point (same radius tapMap uses), or -1. */
    int mapNodeAt(float x, float y) {
        for (int i = 0; i < 20; i++) {
            float ddx = x - nodeX[i], ddy = y - nodeY[i];
            if (ddx * ddx + ddy * ddy <= (C * 2.6f) * (C * 2.6f)) return i;
        }
        return -1;
    }

    /** v0.98: open the radial app wheel for a level — its apps per the
     *  usage distribution (appsForLevel, the generator's own source). */
    void openWheel(int idx) {
        if (idx < 0 || idx >= 20) return;
        List<AppEntry> mine = appsForLevel(idx);
        if (mine.isEmpty()) { showToast("NO APPS ON THIS LEVEL"); return; }
        wheelLevel = idx; wheelApps = mine; wheelOpen = true; wheelGuard = true;
        sfx(Snd.TAP); buzzMenu();
    }
    void closeWheel() { wheelOpen = false; wheelLevel = -1; wheelApps = new ArrayList<>(); }

    /** v0.98: the wheel — the level's apps in a circle, level number/name
     *  at the centre. Geometry is rebuilt here every draw (hit rects are
     *  deliberately larger than the drawn icons) and consumed by
     *  touchWheel, the same draw/tap pairing as every panel.
     *  v1.5 BIG CENTRE WHEEL (Jeff, 2026-12-07): the ring no longer opens
     *  around the level's node — it opens CENTRED ON THE SCREEN, sized off
     *  the smaller screen dimension, with large tappable icons. The node
     *  only names it now. Tap an icon to launch; tap anywhere outside the
     *  ring and touchWheel just closes it.
     *  v2.2-beta3 BIG ICONS (Jeff, 2026-12-07): the ring was the right
     *  size but the icons on it were still small — they now draw at 2x
     *  (3.8 cells against the 1.9 baseline), tap targets matching. */
    void drawWheel(Canvas cv) {
        if (!wheelOpen || wheelLevel < 0) return;
        float cx = W / 2f, cy = H / 2f;
        int n = wheelApps.size();
        float rad = Math.min(W, H) * 0.34f;
        // v2.2-beta3 fit rule: the drawn tile is 1.24x the icon and
        // adjacent centres sit a chord apart (2*rad*sin(pi/n)), so the
        // largest icon whose tiles never overlap is chord/1.24. Take
        // that, capped at the full 3.8, floored at the old 1.9 baseline
        // (only past ~44 apps does the floor win and tiles start to
        // kiss). n < 3 cannot crowd and keeps the full 3.8.
        float iconC = 3.8f;
        if (n >= 3) {
            float chordC = 2f * rad * (float) Math.sin(Math.PI / n) / C;
            iconC = Math.max(1.9f, Math.min(3.8f, chordC / 1.24f));
        }
        boolean showLbl = iconC >= 2.6f;   // v2.2-beta3: name labels drop only on truly crowded wheels, where they would collide
        // v2.2-beta3: the tap target IS the tile (half-size isz*0.62),
        // capped at half the centre spacing so neighbours never overlap.
        float hitH = C * iconC * 0.62f;
        if (n >= 3) hitH = Math.min(hitH, rad * (float) Math.sin(Math.PI / n));
        float disc = rad + C * 2.9f;
        // backing disc so the ring reads over the busy map
        p.setColor(0xD90B1020); p.setStyle(Paint.Style.FILL);
        cv.drawCircle(cx, cy, disc, p);
        // v1.0 kit: the wheel's frame joins the system — a double ring in
        // the theme's edge colours (outer gold rim + inner accent line).
        p.setColor(th().edge2); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.16f));
        cv.drawCircle(cx, cy, disc, p);
        p.setColor(th().edge); p.setStrokeWidth(Math.max(1.5f, C * 0.1f));
        cv.drawCircle(cx, cy, rad + C * 1.55f, p);
        p.setStyle(Paint.Style.FILL);
        // v0.99 audit: the wheel's rects are reused across frames, not rebuilt
        for (int i = 0; i < n; i++) {
            double a = -Math.PI / 2 + i * (Math.PI * 2 / n);
            float ix = cx + (float) Math.cos(a) * rad, iy = cy + (float) Math.sin(a) * rad;
            float isz = C * iconC;
            if (i < wheelRects.size()) wheelRects.get(i).set(ix - hitH, iy - hitH, ix + hitH, iy + hitH);   // v2.2-beta3: target matches the 2x tile
            else wheelRects.add(new RectF(ix - hitH, iy - hitH, ix + hitH, iy + hitH));
            AppEntry ap = wheelApps.get(i);
            roundRectPx(cv, ix - isz * 0.62f, iy - isz * 0.62f, isz * 1.24f, isz * 1.24f, C * 0.35f, 0xFF1B2436);
            p.setColor(th().edge); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, C * 0.09f));   // v1.0 kit ring on each wheel cell
            tmpRf.set(ix - isz * 0.62f, iy - isz * 0.62f, ix + isz * 0.62f, iy + isz * 0.62f); cv.drawRoundRect(tmpRf, C * 0.35f, C * 0.35f, p);
            p.setStyle(Paint.Style.FILL);
            if (ap.icon != null) { tmpRf.set(ix - isz / 2f, iy - isz / 2f, ix + isz / 2f, iy + isz / 2f); cv.drawBitmap(ap.icon, null, tmpRf, null); }
            else roundRectPx(cv, ix - isz / 2f, iy - isz / 2f, isz, isz, C * 0.3f, th().accent);
            int nb = notifCountFor(ap.pkg);
            if (nb > 0) drawBadge(cv, ix + isz * 0.45f, iy - isz * 0.62f, nb);
            if (showLbl) {
                String lbl = ap.label == null ? "" : ap.label;
                if (lbl.length() > 8) lbl = lbl.substring(0, 8);
                textPx(cv, lbl, ix, iy + isz * 0.62f + C * 0.78f, C * 0.62f, 0xFFFFFFFF, Paint.Align.CENTER);
            }
        }
        while (wheelRects.size() > n) wheelRects.remove(wheelRects.size() - 1);   // v0.99: touch iterates wheelRects — never leave stale entries past n
        // centre: which level this is, and how much it holds
        textPx(cv, "LEVEL " + (wheelLevel + 1), cx, cy - C * 1.15f, C * 1.45f, th().accent2, Paint.Align.CENTER);
        String nm = LEVELS[wheelLevel].name.toUpperCase(Locale.US);
        if (nm.length() > 16) nm = nm.substring(0, 16);
        textPx(cv, nm, cx, cy + C * 0.15f, C * 0.85f, 0xFFFFFFFF, Paint.Align.CENTER);   // the wheel disc is always dark, in every theme
        textPx(cv, n + (n == 1 ? " APP" : " APPS"), cx, cy + C * 1.25f, C * 0.8f, 0xFF9FD8FF, Paint.Align.CENTER);
        if (wheelLevel >= unlocked)
            textPx(cv, "LEVEL LOCKED", cx, cy + C * 2.2f, C * 0.66f, 0xFFFF9F9F, Paint.Align.CENTER);
    }

    /** v0.98 wheel touches: the release of the finger that OPENED the
     *  wheel is swallowed (wheelGuard); after that, a tap on an icon
     *  launches it, a tap anywhere else just closes. */
    boolean touchWheel(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (wheelGuard) { wheelGuard = false; return true; }   // the opener's own release
            if (act == MotionEvent.ACTION_UP) {
                for (int i = 0; i < wheelRects.size(); i++) {
                    if (wheelRects.get(i).contains(x, y)) {
                        AppEntry a = wheelApps.get(i);
                        closeWheel();
                        sfx(Snd.TAP); buzzMenu();
                        host.launchApp(a.pkg, a.cls);
                        return true;
                    }
                }
            }
            closeWheel();
            return true;
        }
        return true;   // DOWN/MOVE are the wheel's too — the map never sees them
    }

    void tapMap(float x, float y) {
        if (castOpen) {   // v0.9: the cast panel owns map taps while open
            if (btnCastClose.contains(x, y)) { castOpen = false; sfx(Snd.TAP); buzzMenu(); return; }
            for (int i = 0; i < 5; i++)
                if (castRowRects[i].contains(x, y)) { selectChar(i); castOpen = false; return; }
            return;
        }
        if (btnCast.contains(x, y)) { castOpen = true; sfx(Snd.TAP); buzzMenu(); return; }   // v0.9
        if (btnGearMap.contains(x, y)) { gearOpen = true; gearSel = -1; sfx(Snd.TAP); buzzMenu(); return; }   // v1.2
        if (btnMapHelp.contains(x, y)) { openHelp(); return; }   // v2.1: HELP hub from the map
        if (hudClockRect.contains(x, y)) { openClockApp(); return; }   // v0.95 HUD actions
        if (hudBattRect.contains(x, y)) { openBatterySettings(); return; }
        if (btnSettings.contains(x, y)) { settingsOpen = true; settingsFrom = 1; sfx(Snd.TAP); buzzMenu(); return; }   // v0.7
        if (btnWxSign.contains(x, y)) {   // v0.95 weather signpost
            sfx(Snd.TAP); buzzMenu();
            if (wxCity == null || wxCity.isEmpty()) host.showCityPrompt("");
            else { wxTimeMs = 0; wxAttemptMs = 0; wxTick(); showToast(wxText()); }
            return;
        }
        if (btnMail.contains(x, y)) { notifOpen = true; notifScroll = 0; notifScrollVel = 0; sfx(Snd.TAP); buzzMenu(); return; }   // v0.8
        if (btnCalSign.contains(x, y)) {   // v0.8 calendar signpost
            sfx(Snd.TAP); buzzMenu();
            if (!calGranted()) { host.requestCalendar(); showToast("ALLOW CALENDAR TO SHOW YOUR NEXT EVENT"); }
            else { calLoaded = false; String nx = calNext(); showToast(nx != null ? "NEXT: " + nx : "NOTHING IN THE NEXT 7 DAYS"); }
            return;
        }
        if (btnHome.contains(x, y)) { host.requestHomeRole(); showToast("PICK MATA BROS AS HOME"); return; }
        if (btnAppsMap.contains(x, y)) { appsOpen = true; appScroll = 0; return; }
        if (btnBuild.contains(x, y)) { enterEditor(Math.min(Math.max(curLevel, 0), 19)); return; }
        if (btnDemo.contains(x, y)) { startDemo(Math.min(Math.max(unlocked - 1, 0), 19), 2); return; }
        if (btnAutoMap.contains(x, y)) { sfx(Snd.TAP); buzzMenu(); startAuto(1); return; }   // v2.0 (§4.2)
        for (int i = 0; i < 20; i++) {
            float ddx = x - nodeX[i], ddy = y - nodeY[i];
            if (ddx * ddx + ddy * ddy <= (C * 2.6f) * (C * 2.6f)) {
                if (i < unlocked) { pendingCard = true; buildLevel(i); screen = S_LEVEL; }   // v0.7: arm the intro card
                else showToast("LEVEL LOCKED - CLEAR " + LEVELS[i - 1].name.toUpperCase(Locale.US) + " FIRST");
                return;
            }
        }
    }

    /** v0.6 SELECT-menu layout: panel geometry + content-space hit cells.
     *  Called by BOTH drawApps and tapAppsOverlay so taps always match art.
     *  Content space: y=0 at the first section header; screen y of a content
     *  point is apInnerTop + contentY - appScroll. 3 spacious columns. */
    void layoutAppsMenu() {
        apW = W * 0.92f; apX = (W - apW) / 2f;
        apY = C * 1.1f; apH = H - C * 2.2f;
        // v0.95: the search bar lives between the banner subtitle and the
        // content; the native EditText overlays btnSearchBar when open.
        btnSearchBar.set(apX + C * 1.1f, apY + C * 5.9f, apX + apW - C * 1.1f, apY + C * 9.1f);
        btnSearchClear.set(btnSearchBar.right - C * 3.6f, btnSearchBar.top, btnSearchBar.right, btnSearchBar.bottom);
        apInnerTop = apY + C * 9.9f;                 // below the search bar (v0.95; was 5.6 in v0.6)
        apInnerBot = apY + apH - C * 0.7f;
        btnAppsClose.set(apX + apW - C * 4.3f, apY + C * 0.75f, apX + apW - C * 0.9f, apY + C * 4.15f);
        appCellApps.clear();
        int cellN = 0;   // v0.99 audit: layout runs per frame while the menu is open — reuse the RectF pool instead of allocating one per cell per frame
        float colW = apW / 3f, cellH = C * 7.6f, headH = C * 2.7f;
        float cy = 0f;
        for (AppSection sec : menuSections) {   // v0.95: sections, or the single RESULTS section while searching
            cy += headH;
            for (int i = 0; i < sec.items.size(); i++) {
                float cx = apX + (i % 3) * colW, cyy = cy + (i / 3) * cellH;
                if (cellN < appCellRects.size()) appCellRects.get(cellN).set(cx, cyy, cx + colW, cyy + cellH);
                else appCellRects.add(new RectF(cx, cyy, cx + colW, cyy + cellH));
                cellN++;
                appCellApps.add(sec.items.get(i));
            }
            cy += ((sec.items.size() + 2) / 3) * cellH + C * 0.8f;
        }
        while (appCellRects.size() > cellN) appCellRects.remove(appCellRects.size() - 1);
        apContentH = cy;
        float maxScroll = Math.max(0, apContentH - (apInnerBot - apInnerTop));
        if (appScroll > maxScroll) appScroll = maxScroll;
        if (appScroll < 0) appScroll = 0;
    }

    /** v0.95: the app whose menu cell sits under a screen point (or null). */
    AppEntry appCellAt(float x, float y) {
        layoutAppsMenu();
        if (x < apX || x > apX + apW || y < apInnerTop || y > apInnerBot) return null;
        float contentY = y - apInnerTop + appScroll;
        for (int i = 0; i < appCellRects.size(); i++)
            if (appCellRects.get(i).contains(x, contentY)) return appCellApps.get(i);
        return null;
    }

    void tapAppsOverlay(float x, float y) {
        layoutAppsMenu();
        if (btnAppsClose.contains(x, y)) { closeAppsMenu(); return; }
        // v0.95: the search bar (tap = type; the X clears the query)
        if (!searchQuery.isEmpty() && btnSearchClear.contains(x, y)) {
            host.hideSearchInput();
            onSearchText("");
            sfx(Snd.TAP); buzzMenu();
            return;
        }
        if (btnSearchBar.contains(x, y)) {
            if (searchBridgeOk) { host.showSearchInput(searchQuery); sfx(Snd.TAP); buzzMenu(); }
            return;
        }
        if (x < apX || x > apX + apW || y < apInnerTop || y > apInnerBot) return;
        float contentY = y - apInnerTop + appScroll;
        for (int i = 0; i < appCellRects.size(); i++) {
            if (appCellRects.get(i).contains(x, contentY)) {
                AppEntry a = appCellApps.get(i);
                int pick = appsPickSlot;   // capture before closeAppsMenu clears it
                closeAppsMenu();
                if (pick >= 0) {   // v0.8: assign the dock slot instead of launching
                    dockPkg[pick] = a.pkg; dockCls[pick] = a.cls;
                    saveDock();
                    sfx(Snd.TAP); buzzMenu();
                    showToast(a.label.toUpperCase(Locale.US) + " IS IN THE DOCK");
                } else {
                    host.launchApp(a.pkg, a.cls);
                }
                return;
            }
        }
    }

    /** v0.95: one exit door for the SELECT menu — always takes the search
     *  keyboard down with it. */
    void closeAppsMenu() {
        appsOpen = false;
        appsPickSlot = -1;
        try { host.hideSearchInput(); } catch (Exception ignored) {}
    }

    /** Back: close overlay / dialog, level -> map (or editor in test), editor -> exit flow. */
    boolean onBack() {
        if (onboardActive) { finishOnboarding(); return true; }   // v0.95: Back skips the whole card sequence
        if (sheetApp != null) { closeAppSheet(); return true; }   // v0.95
        if (hiddenOpen) { closeHiddenPanel(); return true; }      // v0.95
        if (togglesOpen) { togglesOpen = false; return true; }   // v0.8
        if (wheelOpen) { closeWheel(); return true; }            // v0.98
        if (castOpen) { castOpen = false; return true; }         // v0.9
        if (gearOpen) { gearOpen = false; return true; }         // v1.2
        if (helpOpen) {   // v2.1: Back walks the hub out one layer at a time
            if (helpLevel >= 0 || helpBoss >= 0) { helpBack(); return true; }
            if (helpSection >= 0) { helpBack(); return true; }
            helpOpen = false; return true;
        }
        if (notifOpen) { notifOpen = false; return true; }       // v0.8
        if (settingsOpen) { settingsOpen = false; dragSlider = -1; saveSettings(); return true; }   // v0.7
        if (appsOpen) { closeAppsMenu(); return true; }   // v0.8: Back also cancels a dock pick (v0.95: and drops the search keyboard)
        if (autoCard) { dismissAutoCard(false); return true; }   // v2.0: Back leaves the AUTO results card like DONE
        if (aiMode != 0 && screen == S_LEVEL) { exitAi(); return true; }   // v0.5: Back ends auto-play too
        if (screen == S_LEVEL) {
            if (clearPanel) { clearPanel = false; levelDone = false; screen = S_MAP; return true; }   // v0.7
            if (paused) { paused = false; return true; }                                               // v0.7: Back resumes
            if (cardActive) { if (!cardBlocked()) cardActive = false; return true; }                    // v0.7: Back skips the card (v0.9: not while blocked)
            clearPad();
            if (testMode) { testMode = false; enterEditor(editLevel); }
            else openPause();                                                                              // v0.7: Back pauses a player run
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
    /** v0.5: the builder edits the FULL wide layout. No genuine custom ->
     *  the wide seeded layout as objects (incl. O_GROUND runs). A v1 legacy
     *  custom opens as its single-screen self (edWorldW = COLS). */
    void enterEditor(int idx) {
        editLevel = idx;
        List<LObj> custom = loadCustomOrSeeded(idx);
        edObjs.clear();
        if (custom != null) {
            for (LObj o : custom) edObjs.add(o.copy());
            edWorldW = customWorldW(idx);
        } else {
            for (LObj o : wideSeededObjs(idx)) edObjs.add(o.copy());
            edWorldW = COLS * 5f;
        }
        // v1.3: the level's rooms come along (§3.5) — the file's v3 rooms
        // for a custom, the seeded rooms for a default layout.
        edRoomMode = false; edRoomId = 0; edCourseStash = null;
        edRooms = custom != null ? loadCustomRooms(idx) : seededRooms(idx);
        // v1.9 (§3.9): the level's meta rides along (defaults when the file
        // is seeded or meta-less). P2 surfaces all start closed; a spawn
        // marker never survives a level switch.
        edMeta = custom != null ? loadMeta(customFile(idx)) : new Meta();
        edSettingsOpen = false; pickerOpen = false; verifyOpen = false;
        spawnPlacing = false; testSpawnSet = false; stampArmed = -1;
        clearUndoRedo();
        clearEdSel(); edDirty = false; modal = null;
        dragMode = 0; armedLib = null; armedApp = null;
        edTool = ED_PLACE; pasteArmed = false; mqActive = false; fillActive = false; pinchActive = false;
        trayOpen = false; trayAnim = 0f;
        edCamX = 0f; edPanDir = 0; miniDrag = false;
        editorRebuild();
        screen = S_EDIT;
        checkDraftResume(idx);   // v1.8 (§3.13): an unsaved draft asks, via the mascot modal
        // v1.9 (§3.8): returning from a VERIFY "RUN THE AI" — the static
        // report reopens with the AI's honest result line appended.
        if (verifyAiRun) {
            verifyAiRun = false;
            String line = verifyAiLine != null ? verifyAiLine : "THE AI RUN WAS STOPPED EARLY";
            verifyAiLine = null;
            runVerify();
            verifyAiLine = line;
        }
    }

    void editorRebuild() { runMeta = edMeta; buildCustomRuntime(edObjs, editLevel, edWorldW); }
    float clampEdCam(float v) { return Math.max(0, Math.min(Math.max(0, edWorldW - edVisibleCells()), v)); }

    List<LObj> snapshotObjs() {
        List<LObj> s = new ArrayList<>();
        for (LObj o : edObjs) s.add(o.copy());
        return s;
    }
    void pushUndo() {
        undoStack.add(snapshotObjs());
        while (undoStack.size() > 20) undoStack.remove(0);
        redoStack.clear();   // v1.8 (§3.1): any fresh edit kills the redo future
    }
    void doUndo() {
        if (undoStack.isEmpty()) { showToast("NOTHING TO UNDO"); return; }
        redoStack.add(snapshotObjs());   // v1.8 (§3.1): current state becomes redoable
        while (redoStack.size() > 20) redoStack.remove(0);
        List<LObj> s = undoStack.remove(undoStack.size() - 1);
        edObjs.clear();
        for (LObj o : s) edObjs.add(o.copy());
        clearEdSel();   // v1.8 (§3.2): undo is a structural op — selection clears
        edDirty = true;
        sfx(Snd.TAP); buzzMenu();
        editorRebuild();
    }
    /** v1.8 (§3.1): the mirror of doUndo — exact because undo is whole-list
     *  snapshots; no inverse operations exist to get wrong. */
    void doRedo() {
        if (redoStack.isEmpty()) { showToast("NOTHING TO REDO"); return; }
        undoStack.add(snapshotObjs());
        while (undoStack.size() > 20) undoStack.remove(0);
        List<LObj> s = redoStack.remove(redoStack.size() - 1);
        edObjs.clear();
        for (LObj o : s) edObjs.add(o.copy());
        clearEdSel();   // v1.8 (§3.2): redo is a structural op — selection clears
        edDirty = true;
        sfx(Snd.TAP); buzzMenu();
        editorRebuild();
    }
    /** v1.8 (§3.2): the ONLY way selection state is torn down. Every
     *  structural op (delete / duplicate / paste / undo / redo / load /
     *  room swap) routes through here or rebuilds the set explicitly. */
    void clearEdSel() { edSel = -1; edSelSet.clear(); }
    void clearUndoRedo() { undoStack.clear(); redoStack.clear(); }
    void markDirty() {
        edDirty = true;
        edDraftDueMs = System.currentTimeMillis() + 1500;   // v1.8 (§3.13): autosave debounce
    }

    // ---------- v1.8 editor helpers ----------
    /** Zone accent (§2.3): ONE colour per zone, from the zone's palette
     *  family (Plains green, Caverns violet, Sky cyan, Depths orange,
     *  Castle gold). th() owns surfaces + text; the zone owns accents. */
    static final int[] ZONE_ACCENT = {0xFF46C93C, 0xFF9B6BE8, 0xFF38B6E8, 0xFFFF8A3C, 0xFFFFD23F};
    int edAccent() { return ZONE_ACCENT[Math.max(0, Math.min(4, edMeta != null && edMeta.zone >= 0 ? edMeta.zone : editLevel / 4))]; }   // v1.9 (§2.3/§3.9): the meta theme owns the accent when set
    /** Editor haptics (§2.5): punctuation, not narration — honours the
     *  set_haptics pref via buzzMenu's gate; durations ride buzz(). */
    void edBuzz(long ms) { buzz(ms); }
    void edTap() { sfx(Snd.TAP); buzzMenu(); }
    // coach tips (§2.4): shown once each, then the short form forever
    static final int TIP_PLACE = 1, TIP_SELECT = 2, TIP_MARQUEE = 4, TIP_FILL = 8, TIP_ZOOM = 16;
    int edTips() { if (edTipsCache < 0) edTipsCache = prefs.getInt("ed_tips", 0); return edTipsCache; }
    boolean tipSeen(int bit) { return (edTips() & bit) != 0; }
    void setTip(int bit) {
        if (!tipSeen(bit)) { edTipsCache = edTips() | bit; prefs.edit().putInt("ed_tips", edTipsCache).apply(); }
    }
    // RECENT row (§3.10): LIB indices, most recent first, prefs ed_recent
    final List<Integer> edRecent = new ArrayList<>();
    boolean edRecentLoaded = false;
    List<Integer> recentList() {
        if (!edRecentLoaded) {
            edRecentLoaded = true;
            try {
                String s = prefs.getString("ed_recent", "");
                if (s != null && !s.isEmpty()) for (String part : s.split(",")) {
                    int v = Integer.parseInt(part.trim());
                    if (v >= 0 && v < LIB.size() && !edRecent.contains(v)) edRecent.add(v);
                }
            } catch (Exception ignored) {}
        }
        return edRecent;
    }
    void pushRecent(LibItem li) {
        int idx = LIB.indexOf(li);
        if (idx < 0) return;
        List<Integer> r = recentList();
        r.remove((Integer) idx);
        r.add(0, idx);
        while (r.size() > 8) r.remove(r.size() - 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < r.size(); i++) { if (i > 0) sb.append(','); sb.append(r.get(i)); }
        prefs.edit().putString("ed_recent", sb.toString()).apply();
    }
    /** The tray strip's item list: search results (all tabs, APPS excluded)
     *  while a query lives, else the current tab's items. */
    List<LibItem> trayItems() {
        if (!libQuery.isEmpty()) {
            String q = libQuery.toLowerCase(Locale.US);
            List<LibItem> out = new ArrayList<>();
            for (LibItem i : LIB) if (i.cat != CAT_APPS && i.name.toLowerCase(Locale.US).contains(q)) out.add(i);
            return out;
        }
        return libFor(edCat);
    }
    boolean recentRowVisible() { return trayOpen && libQuery.isEmpty() && edCat != CAT_APPS && !recentList().isEmpty(); }
    float recentRowH() { return recentRowVisible() ? C * 3.9f : 0f; }
    float recentBox() { return C * 3.1f; }
    float recentX0() { return C * 5.6f; }
    float trayStripY() { return trayTop() + tabH() + C * 0.4f + recentRowH(); }
    // zoom (§3.6): the transform is translate(focus)·scale(z)·translate(-focus)
    // about the viewport centre; these invert it for touch.
    float edVisibleCells() { return COLS / edZoom; }
    float edCellX(float px) { float fx = W / 2f; return (fx + (px - fx) / edZoom) / C + edCamX; }
    float edCellY(float py) { float fy = viewH / 2f; return (fy + (py - fy) / edZoom) / C; }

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
            case O_APP: return new float[]{o.x - 4.2f, cloudYFor(o.x) - 2.4f, 8.4f, 5.2f};   // v0.9: the cloud is the target
            case O_COIN: return new float[]{o.x - 1.1f, o.y - 1.1f, 2.2f, 2.2f};
            case O_FLAG: return new float[]{o.x - 1f, o.y - 11.8f, 5.4f, 11.8f};
            case O_START: return new float[]{o.x - 1.6f, o.y - 5f, 3.2f, 5f};
            case O_STAR: case O_HEART: case O_BERRY: return new float[]{o.x - 1.6f, o.y - 3.6f, 3.2f, 3.6f};
            case O_GROUND: return new float[]{o.x, o.y - 1.4f, o.w, 2.8f};
            case O_CLIMB: return new float[]{o.x, o.y, o.w, o.variant};
            case O_CRACK: return new float[]{o.x, o.y - 1.2f, o.w, 1.2f};
            case O_GEAR_GATE: return new float[]{o.x, o.y - 5f, o.w, 5f};   // v1.2: fixed 5-high from its base
            case O_DOOR: return new float[]{o.x - 0.35f, o.y - 11.6f, 5.7f, 11.6f};   // v1.3: the real door's bounds
            case O_TUBE: return new float[]{o.x - 0.25f, o.y - 4f, 3.5f, 4f};   // v1.2 prop
            case O_SHARD: return new float[]{o.x - 0.6f, o.y - 3.4f, 3.2f, 3.4f};   // v1.2 prop
            case O_CHEST: return new float[]{o.x, o.y - 2.3f, 3.4f, 2.3f};   // v1.3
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
            case O_STAR: case O_HEART: case O_BERRY: return new float[]{0, 0};
            case O_GROUND: return new float[]{o.w / 2f, 0};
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
                || o.type == O_SPIKES || o.type == O_LAVA || o.type == O_SLOPE || o.type == O_GROUND
                || o.type == O_CRACK   // v0.9
                || o.type == O_GEAR_GATE;   // v1.2: width 1..6 (authoring law §1.3)
    }
    int maxW(LObj o) { return o.type == O_SPIKES ? 4 : o.type == O_GROUND ? 120 : o.type == O_GEAR_GATE ? 6 : 14; }
    boolean hasVariant(LObj o) {
        return o.type == O_PLAT || o.type == O_MOVING || o.type == O_CONVEYOR
                || o.type == O_SAW || o.type == O_DECOR || o.type == O_ENEMY
                || o.type == O_CLIMB   // v0.9: variant = wall height
                || o.type == O_GEAR_GATE   // v1.2: variant = gear index
                || o.type == O_DOOR   // v1.3: variant = room id
                || o.type == O_CHEST   // v1.3: variant = reward kind
                || o.type == O_TUBE;   // v1.6: variant = pair id / world link
    }
    void cycleVariant(LObj o) {
        switch (o.type) {
            case O_PLAT: o.variant = (o.variant + 1) % 8; break;
            case O_MOVING: case O_CONVEYOR: o.variant = (o.variant + 1) % 2; break;
            case O_SAW: o.variant = (o.variant + 1) % 2; break;
            case O_DECOR: o.variant = (o.variant + 1) % 4; break;
            case O_ENEMY: o.variant = (o.variant + 1) % 7; break;
            case O_CLIMB: o.variant = o.variant >= 21 ? 6 : o.variant + 3; break;   // v0.9 heights 6..21
            case O_GEAR_GATE: o.variant = (o.variant + 1) % 8; break;   // v1.2: cycles the gear index
            case O_DOOR: o.variant = (o.variant + 1) % 4; break;   // v1.3: cycles the room id
            case O_CHEST: o.variant = (o.variant + 1) % 4; break;   // v1.3: cycles the reward kind
            case O_TUBE:   // v1.6 (§5): cycles pair 1-4, then world link 1-3 (variant 8-10)
                o.variant = o.variant < 3 ? o.variant + 1 : o.variant == 3 ? 8 : o.variant < 10 ? o.variant + 1 : 0;
                break;
        }
    }

    /** v1.8: the raw structural add — singleton rule + app cap + list add
     *  + rebuild, with NO toasts / SFX / recents. placeObject (library
     *  placements) and paste/fill route through here. Returns false when
     *  the app cap refused the object. Selection is rebuilt by callers. */
    boolean addObjRaw(LObj o) {
        if (o.type == O_FLAG || o.type == O_START) {
            for (int i = edObjs.size() - 1; i >= 0; i--) if (edObjs.get(i).type == o.type) edObjs.remove(i);
        }
        if (o.type == O_APP) {
            int n = 0;
            for (LObj q : edObjs) if (q.type == O_APP) n++;
            if (n >= 30) return false;
        }
        edObjs.add(o);
        editorRebuild();
        return true;
    }

    void placeObject(LObj o) {
        if (!addObjRaw(o)) { showToast("MAX 30 APP ICONS PER LEVEL"); return; }
        clearEdSel();
        edSel = edObjs.size() - 1;
        markDirty();
        // v1.8 (§2.5/§3.10/§2.4): placement punctuation — blip + 10ms buzz,
        // the RECENT row learns the item, the first-placement tip is spent.
        sfx(Snd.TAP); edBuzz(10);
        setTip(TIP_PLACE);
        if (lastPlacedLib != null && lastPlacedLib.type == o.type && lastPlacedLib.variant == o.variant) pushRecent(lastPlacedLib);
        // v1.3: doors are live — select one and tap ROOM to build its room.
        // Tubes stay props until Phase D (§5) and say so.
        if (o.type == O_DOOR) showToast("DOOR " + (o.variant + 1) + " — SELECT IT, TAP ROOM TO BUILD ITS ROOM");
        else if (o.type == O_TUBE) showToast("TUBE — VARIANT: PAIR 1-4, THEN WORLD 1-3 (WORLD RIDES ONLY IN SEEDED LEVELS)");
        else if (o.type == O_CHEST) showToast("CHEST — TAP VARIANT FOR THE REWARD KIND");
        else if (o.type == O_GEAR_GATE) showToast("GATE: " + GEAR_NAMES[Math.max(0, Math.min(7, o.variant))] + " — TAP VARIANT TO CHANGE");
        float[] a = anchorOf(o);
        burst(o.x + a[0], o.y - 0.5f, edAccent());
    }
    LibItem lastPlacedLib = null;   // v1.8: set by the tray paths before placeObject

    // ---------- v1.8 group ops (§3.2) + clipboard (§3.3) ----------
    /** COPY: deep copies (LObj.copy()) of the selection + its bbox origin. */
    void copySelection() {
        edClip.clear();
        List<Integer> idxs = new ArrayList<>();
        if (edSelSet.size() >= 2) idxs.addAll(edSelSet);
        else if (edSel >= 0 && edSel < edObjs.size()) idxs.add(edSel);
        if (idxs.isEmpty()) return;
        java.util.Collections.sort(idxs);
        float ox = Float.MAX_VALUE, oy = Float.MAX_VALUE;
        for (int i : idxs) {
            LObj o = edObjs.get(i);
            edClip.add(o.copy());   // §3.3: the clipboard holds COPIES, never live objects
            float[] b = bboxOf(o);
            ox = Math.min(ox, b[0]); oy = Math.min(oy, b[1]);
        }
        edClipOX = ox; edClipOY = oy;
        edTap();
        showToast("COPIED ×" + edClip.size() + " — PASTE FROM THE BROWSE ROW");
    }
    /** PASTE commit at cell (cx, cy): the clipboard bbox origin lands on
     *  the tap. One undo step; the pasted objects become the selection
     *  (the set is REBUILT with their new indices, §3.2). In ROOM mode the
     *  group is clamped into the room's 54 cells; members that still fall
     *  outside are dropped with a mascot warning. */
    void doPaste(float cx, float cy) {
        if (edClip.isEmpty()) return;
        float dx = snap(cx) - edClipOX, dy = snap(cy) - edClipOY;
        if (edRoomMode) {
            float maxR = 0f;
            for (LObj o : edClip) { float[] b = bboxOf(o); maxR = Math.max(maxR, b[0] + b[2]); }
            if (edClipOX + dx < 0) dx = -edClipOX;
            if (maxR + dx > 54f) dx = 54f - maxR;
        }
        pushUndo();
        clearEdSel();
        int dropped = 0;
        List<Integer> pasted = new ArrayList<>();
        for (LObj src : edClip) {
            LObj o = src.copy();   // paste stamps COPIES of the clipboard, so repeat pastes stay clean
            o.x += dx; o.y += dy;
            if (o.type == O_GROUND) o.y = groundY;
            if (edRoomMode && (o.x < -2 || o.x > 55)) { dropped++; continue; }
            o.x = Math.max(-2, Math.min(edWorldW - 1, o.x));
            o.y = Math.max(3, Math.min(rows, o.y));
            if (addObjRaw(o)) pasted.add(edObjs.size() - 1);
        }
        if (pasted.size() >= 2) { edSelSet.addAll(pasted); edSel = pasted.get(pasted.size() - 1); }
        else if (pasted.size() == 1) edSel = pasted.get(0);
        markDirty();
        sfx(Snd.POWER); edBuzz(10);
        if (dropped > 0) showToast(dropped + " OBJECT(S) DIDN'T FIT THE ROOM — LEFT OUT");
        editorRebuild();
    }
    void groupDelete() {
        if (edSelSet.size() < 2) return;
        pushUndo();
        List<Integer> idxs = new ArrayList<>(edSelSet);
        idxs.sort((a, b) -> b - a);   // descending: earlier indices stay valid while removing
        for (int i : idxs) if (i >= 0 && i < edObjs.size()) edObjs.remove((int) i);
        clearEdSel();   // §3.2: delete CLEARS the set
        markDirty();
        sfx(Snd.TAP); edBuzz(15);
        editorRebuild();
    }
    void groupDup() {
        if (edSelSet.size() < 2) return;
        pushUndo();
        List<Integer> idxs = new ArrayList<>(edSelSet);
        java.util.Collections.sort(idxs);
        List<Integer> clones = new ArrayList<>();
        boolean singletonBlocked = false;
        for (int i : idxs) {
            LObj c = edObjs.get(i).copy();
            if (c.type == O_FLAG || c.type == O_START) { singletonBlocked = true; continue; }
            c.x = snap(c.x + 2); c.y = snap(c.y);   // §3.2: clones at +2 cells x
            c.x = Math.max(-2, Math.min(edWorldW - 1, c.x));
            if (addObjRaw(c)) clones.add(edObjs.size() - 1);
        }
        clearEdSel();   // §3.2: duplicate REBUILDS the set with the clones
        if (clones.size() >= 2) { edSelSet.addAll(clones); edSel = clones.get(clones.size() - 1); }
        else if (clones.size() == 1) edSel = clones.get(0);
        if (singletonBlocked) showToast("ONLY ONE FLAG / START PER LEVEL");
        markDirty();
        edTap();
        editorRebuild();
    }
    void groupFlip() {
        if (edSelSet.size() < 2) return;
        pushUndo();
        float cxSum = 0f; int n = 0;
        for (int i : edSelSet) { float[] b = bboxOf(edObjs.get(i)); cxSum += b[0] + b[2] / 2f; n++; }
        float centroid = n > 0 ? cxSum / n : 0f;
        for (int i : edSelSet) {   // in-place mutation: indices stay stable (§3.2)
            LObj o = edObjs.get(i);
            float[] b = bboxOf(o);
            float newLeft = 2f * centroid - (b[0] + b[2]);
            o.x += (newLeft - b[0]);
            o.x = snap(o.x);
            o.flip = !o.flip;
            if (o.type == O_GROUND) o.y = groundY;
        }
        markDirty();
        edTap();
        editorRebuild();
    }

    // ---------- v1.8 fill / line construction (§3.4) ----------
    /** What a FILL drag with the armed item would commit, as ordinary
     *  objects. Shared by the drag preview and the commit so the preview
     *  never lies. (x0,y0)->(x1,y1) are cell coords (unsnapped). */
    List<LObj> buildFillObjs(LibItem li, float x0, float y0, float x1, float y1) {
        List<LObj> out = new ArrayList<>();
        float dx = Math.abs(x1 - x0), dy = Math.abs(y1 - y0);
        float left = Math.min(x0, x1), top = Math.min(y0, y1);
        if (dx >= 2f && dy >= 2f) {
            // 2-D drag
            if (li.type == O_GROUND || li.type == O_SPIKES || li.type == O_LAVA) {
                LObj o = new LObj(li.type, snap(left), li.type == O_GROUND ? groundY : snap(Math.max(y0, y1)));
                o.variant = li.variant; o.w = Math.max(1, Math.min(maxW(o), Math.round(dx)));
                out.add(o);
                return out;
            }
            if (li.type == O_PLAT) {
                // NICE (§3.4): plat-grid fill — plats tile the rect, rows a
                // plat-thickness apart, capped at 60 objects.
                int cols = Math.max(1, (int) Math.ceil(dx / li.w));
                int rowsN = Math.max(1, (int) Math.ceil(dy / 3.2f));
                for (int r = 0; r < rowsN && out.size() < 60; r++)
                    for (int cix = 0; cix < cols && out.size() < 60; cix++) {
                        LObj o = new LObj(O_PLAT, snap(left + cix * li.w), snap(top + r * 3.2f));
                        o.variant = li.variant; o.w = li.w;
                        out.add(o);
                    }
                if (out.size() >= 60) fillCapped = true;
                return out;
            }
            return out;   // other types: the caller falls back to single placement
        }
        if (dy > dx) {
            // mostly-vertical drag
            if (li.type == O_PLAT) {
                int n = Math.min(14, Math.max(1, Math.round(dy)));
                if (n >= 14) fillCapped = true;
                for (int i = 0; i < n; i++) {
                    LObj o = new LObj(O_PLAT, snap(x0), snap(top + i * 1.0f));
                    o.variant = li.variant; o.w = 4;
                    out.add(o);
                }
                return out;
            }
            if (li.type == O_CLIMB) {
                int h = Math.max(6, Math.min(21, Math.round(dy)));
                LObj o = new LObj(O_CLIMB, snap(x0), snap(Math.max(y0, y1)) - h);
                o.variant = h; o.w = li.w;
                out.add(o);
                return out;
            }
            return out;
        }
        // mostly-horizontal drag: one w-sized object at the drag's row
        if (li.type == O_PLAT || li.type == O_GROUND || li.type == O_CONVEYOR || li.type == O_SPIKES || li.type == O_LAVA) {
            LObj o = objFromLib(li, left + dx / 2f, y0);
            o.x = snap(left);
            if (dx >= 1.5f) o.w = Math.max(1, Math.min(maxW(o), Math.round(dx)));
            if (o.type == O_GROUND) o.y = groundY;
            out.add(o);
            return out;
        }
        return out;   // other types place one at a time (caller falls back)
    }
    boolean fillCapped = false;
    /** Commit a FILL drag as ONE undo step. */
    void commitFill(float x0, float y0, float x1, float y1) {
        if (armedLib == null) return;
        fillCapped = false;
        List<LObj> objs = buildFillObjs(armedLib, x0, y0, x1, y1);
        if (objs.isEmpty()) {
            // §3.4 fallback: this type places one at a time
            showToast("THAT ONE PLACES ONE AT A TIME");
            pushUndo();
            LObj o = objFromLib(armedLib, x1, y1);
            lastPlacedLib = armedLib;
            placeObject(o);
            return;
        }
        pushUndo();
        clearEdSel();
        int placed = 0;
        for (LObj o : objs) {
            o.x = Math.max(-2, Math.min(edWorldW - 1, o.x));
            o.y = Math.max(3, Math.min(rows, o.y));
            if (addObjRaw(o)) placed++;
        }
        if (placed == 1) edSel = edObjs.size() - 1;
        markDirty();
        sfx(Snd.TAP); edBuzz(10);
        setTip(TIP_FILL);
        pushRecent(armedLib);
        if (fillCapped) showToast("THAT'S THE LIMIT FOR ONE DRAG");
        editorRebuild();
    }

    /** v1.3 ROOM mode (§3.5): swap the course list for the door's room
     *  (54 cells, room-local coords). A fresh room is seeded with a floor
     *  and its return door so it can never be a soft-lock. */
    void enterRoomEdit(LObj door) {
        int id = Math.max(0, Math.min(3, door.variant));
        edRoomMode = true; edRoomId = id;
        edCourseStash = new ArrayList<>(edObjs); edCourseW = edWorldW;   // edObjs is final: swap contents, not the reference
        edObjs.clear(); edObjs.addAll(edRooms[id]);
        if (edObjs.isEmpty()) { LObj g = new LObj(O_GROUND, 0, groundY); g.w = 54; edObjs.add(g); }
        boolean hasDoor = false;
        for (LObj o : edObjs) if (o.type == O_DOOR) { hasDoor = true; break; }
        if (!hasDoor) { LObj dr = new LObj(O_DOOR, 3, groundY); dr.variant = id; edObjs.add(dr); }
        edWorldW = 54f; clearEdSel(); edCamX = 0f;
        clearUndoRedo();
        markDirty();
        editorRebuild();
        showToast("ROOM " + (id + 1) + " — BUILD IT, THEN TAP EXIT ROOM");
    }
    void exitRoomEdit() {
        if (!edRoomMode) return;
        edRooms[edRoomId].clear(); edRooms[edRoomId].addAll(edObjs);   // write the room back before restoring the course
        edObjs.clear(); edObjs.addAll(edCourseStash);
        edWorldW = edCourseW;
        edRoomMode = false; clearEdSel(); edCamX = clampEdCam(edCamX);
        clearUndoRedo();
        markDirty();
        editorRebuild();
        showToast("BACK TO THE COURSE");
    }
    boolean editorHasRooms() {
        if (edRooms == null) return false;
        for (List<LObj> rl : edRooms) if (rl != null && !rl.isEmpty()) return true;
        return false;
    }

    void saveEditor() {
        if (edRoomMode) exitRoomEdit();   // v1.3: saving always writes the whole level (course + rooms)
        // v0.4.1/v0.5: never write a custom file for a layout that is still
        // the seeded default (wide check on wide levels, legacy anchor check
        // on legacy ones). Any stale file goes.
        // v1.3: a level carrying rooms is never a seeded copy.
        // v1.9 (§3.14): non-default meta keeps the file too — a settings-only
        // edit is a real save, not "same as default".
        boolean seededCopy = !editorHasRooms() && metaIsDefault(edMeta) && (edWorldW > COLS
                ? isWideSeededEquivalent(editLevel, edObjs)
                : isSeededEquivalent(editLevel, edObjs));
        if (seededCopy) {
            deleteCustom(editLevel);
            deleteDraft(editLevel);   // v1.8 (§3.13): SAVE promotes — the draft dies either way
            edDirty = false;
            showToast("SAME AS DEFAULT - NO CUSTOM SAVED");
            return;
        }
        if (saveCustom(editLevel, edObjs, edWorldW, edRooms)) { edDirty = false; deleteDraft(editLevel); showToast("LEVEL " + (editLevel + 1) + " SAVED!"); }
        else showToast("SAVE FAILED");
    }
    void tryExitEditor() {
        try { host.hideSearchInput(); } catch (Exception ignored) {}   // v1.8: never leak the library-search keyboard
        if (edDirty) modal = "exit";
        else { screen = S_MAP; }
    }
    void testEditor() {
        if (edRoomMode) exitRoomEdit();   // v1.3: TEST always runs the whole level
        srcRooms = edRooms;               // v1.3: the editor's rooms are what TEST walks into
        heroChar = selChar;   // v0.9: TEST plays the selected character
        runMeta = edMeta;                 // v1.9 (§3.9): TEST runs the level's meta too
        buildCustomRuntime(snapshotObjs(), editLevel, edWorldW);
        hearts = 3;
        if (testSpawnSet && !applySpawn()) showToast("SPAWN SPOT GONE — STARTING AT THE HERO START");   // v1.9 (§3.7)
        testMode = true;
        screen = S_LEVEL;
        showToast(testSpawnSet ? "TEST FROM HERE - CLEARING WON'T UNLOCK" : "TEST MODE - CLEARING WON'T UNLOCK");
    }

    // ---- v0.5 editor geometry: ONE layout pass shared by draw + touch ----
    float edContentY = 0f;      // px: top of the deck content area (tabs / buttons)
    float edItemBox = 0f;       // px: tray item box size, fitted to the deck
    void layoutEditor() {
        // top band INSIDE the viewport, below a safety margin, buttons >= C*3.2
        float ty = C * 1.85f, bh = C * 3.2f;
        edBtnPrev.set(C * 0.7f, ty, C * 0.7f + C * 3.4f, ty + bh);
        String title = edTitleText();
        tp.setTextSize(C * 1.28f);
        float tw = tp.measureText(title);
        float nx = C * 4.6f + tw + C * 0.7f;
        edBtnNext.set(nx, ty, nx + C * 3.4f, ty + bh);
        // v1.9 (§3.9/§3.11): the title band is the PICKER's door; ⚙ SETTINGS
        // joins the right cluster (UNDO/REDO/RESET narrow slightly to fit).
        edTitleRect.set(edBtnPrev.left, ty, edBtnNext.right, ty + bh);
        edBtnSettings.set(W - C * 24.5f, ty, W - C * 20.3f, ty + bh);
        edBtnUndo.set(W - C * 19.9f, ty, W - C * 14.5f, ty + bh);
        edBtnRedo.set(W - C * 14.1f, ty, W - C * 8.7f, ty + bh);   // v1.8 (§3.1)
        edBtnReset.set(W - C * 8.3f, ty, W - C * 0.7f, ty + bh);
        // deck: pan buttons + minimap row
        float py = viewH + C * 0.55f, ph = C * 2.6f;
        edBtnPanL.set(C * 0.6f, py, C * 0.6f + C * 4.4f, py + ph);
        edBtnPanR.set(W - C * 5.0f, py, W - C * 0.6f, py + ph);
        edMini.set(C * 5.6f, py, W - C * 5.6f, py + ph);
        // v1.8 (§2.1): the PLACE | MARQUEE | FILL segmented control sits
        // under the mascot bubble; PASTE's DONE parks at its right end.
        float toolY = viewH + C * 5.05f, toolH = C * 2.7f, segW = C * 8.6f;
        edToolPlace.set(C * 0.6f, toolY, C * 0.6f + segW, toolY + toolH);
        edToolMarquee.set(C * 1.0f + segW, toolY, C * 1.0f + segW * 2, toolY + toolH);
        edToolFill.set(C * 1.4f + segW * 2, toolY, C * 1.4f + segW * 3, toolY + toolH);
        if (pasteArmed || stampArmed >= 0) { edBtnPasteDone.set(W - C * 9.9f, toolY, W - C * 0.6f, toolY + toolH); edBtnVerify.set(0, 0, 0, 0); }
        else { edBtnPasteDone.set(0, 0, 0, 0); edBtnVerify.set(W - C * 9.9f, toolY, W - C * 0.6f, toolY + toolH); }   // v1.9 (§2.1/§3.8): VERIFY parks at the tool row's right end; DONE takes its place while paste/stamp is armed
        // v1.8 (§3.6): zoom cluster, floating at the viewport's bottom-right
        float zy = viewH - C * 4.3f, zb = C * 3.2f;
        edBtnZoomOut.set(W - C * 10.4f, zy, W - C * 7.2f, zy + zb);
        edZoomBox.set(W - C * 7.0f, zy, W - C * 3.8f, zy + zb);
        edBtnZoomIn.set(W - C * 3.6f, zy, W - C * 0.4f, zy + zb);
        edContentY = viewH + C * 7.95f;
        float r1 = edContentY + C * 0.3f, r2 = r1 + C * 4.4f, bhh = C * 3.6f;
        if (!trayOpen && edSelSet.size() >= 2) {
            // v1.8 (§2.2): MULTI state — group ops on r1, main row on r2
            RectF[] tb = new RectF[]{tbDel, tbDup, tbFlip, tbCopy, edBtnDone};
            float bwM = (W - C * 1.2f - 4 * C * 0.45f) / 5f;
            for (int i = 0; i < 5; i++) tb[i].set(C * 0.6f + i * (bwM + C * 0.45f), r1, C * 0.6f + i * (bwM + C * 0.45f) + bwM, r1 + bhh);
            tbVar.set(0, 0, 0, 0); tbWm.set(0, 0, 0, 0); tbWp.set(0, 0, 0, 0); tbRoom.set(0, 0, 0, 0);
            edBtnPaste.set(0, 0, 0, 0);
            edBtnLib.set(C * 0.6f, r2, W * 0.45f, r2 + bhh);
            edBtnTest.set(W * 0.45f + C * 0.5f, r2, W * 0.72f, r2 + bhh);
            edBtnWatch.set(W * 0.72f + C * 0.5f, r2, W - C * 0.6f, r2 + bhh);
        } else if (!trayOpen && edSel >= 0 && edSel < edObjs.size()) {
            // selection actions row (8 big buttons; 9 with a door selected
            // or in ROOM mode — the ROOM/EXIT button joins, §3.5; COPY is
            // the v1.8 §3.3 addition, same row, still one tap)
            LObj selO = edObjs.get(edSel);
            boolean showRoom = edRoomMode || selO.type == O_DOOR;
            int nb = showRoom ? 9 : 8;
            float bwA = (W - C * 1.2f - (nb - 1) * C * 0.45f) / nb;
            RectF[] tb = showRoom ? new RectF[]{tbDel, tbFlip, tbVar, tbDup, tbCopy, tbRoom, tbWm, tbWp, edBtnDone}
                    : new RectF[]{tbDel, tbFlip, tbVar, tbDup, tbCopy, tbWm, tbWp, edBtnDone};
            for (int i = 0; i < nb; i++) tb[i].set(C * 0.6f + i * (bwA + C * 0.45f), r1, C * 0.6f + i * (bwA + C * 0.45f) + bwA, r1 + bhh);
            if (!showRoom) tbRoom.set(0, 0, 0, 0);
            if (!hasVariant(selO)) tbVar.set(0, 0, 0, 0);
            if (!resizable(selO)) { tbWm.set(0, 0, 0, 0); tbWp.set(0, 0, 0, 0); }
            edBtnPaste.set(0, 0, 0, 0);
            edBtnLib.set(C * 0.6f, r2, W * 0.45f, r2 + bhh);
            edBtnTest.set(W * 0.45f + C * 0.5f, r2, W * 0.72f, r2 + bhh);
            edBtnWatch.set(W * 0.72f + C * 0.5f, r2, W - C * 0.6f, r2 + bhh);
        } else if (!trayOpen && edRoomMode) {
            // v1.3: in ROOM mode with nothing selected, EXIT ROOM owns r1
            tbRoom.set(C * 0.6f, r1, W * 0.45f, r1 + bhh);
            edBtnLib.set(0, 0, 0, 0); edBtnTest.set(0, 0, 0, 0); edBtnWatch.set(0, 0, 0, 0);
            edBtnPaste.set(0, 0, 0, 0);
            edBtnSave.set(C * 0.6f, r2, W / 2f - C * 0.3f, r2 + bhh);
            edBtnExit.set(W / 2f + C * 0.3f, r2, W - C * 0.6f, r2 + bhh);
        } else if (!trayOpen) {
            tbRoom.set(0, 0, 0, 0);
            if (!edClip.isEmpty()) {
                // v1.8 (§3.3): PASTE joins the BROWSE row while the clipboard lives
                float avail = W - C * 1.2f - 3 * C * 0.5f;
                float w0 = avail * 0.34f, wN = avail * 0.22f;
                edBtnLib.set(C * 0.6f, r1, C * 0.6f + w0, r1 + bhh);
                edBtnTest.set(C * 0.6f + w0 + C * 0.5f, r1, C * 0.6f + w0 + C * 0.5f + wN, r1 + bhh);
                edBtnWatch.set(C * 0.6f + w0 + wN + C * 1.0f, r1, C * 0.6f + w0 + wN * 2 + C * 1.0f, r1 + bhh);
                edBtnPaste.set(W - C * 0.6f - wN, r1, W - C * 0.6f, r1 + bhh);
            } else {
                edBtnPaste.set(0, 0, 0, 0);
                edBtnLib.set(C * 0.6f, r1, W * 0.45f, r1 + bhh);
                edBtnTest.set(W * 0.45f + C * 0.5f, r1, W * 0.72f, r1 + bhh);
                edBtnWatch.set(W * 0.72f + C * 0.5f, r1, W - C * 0.6f, r1 + bhh);
            }
            edBtnSave.set(C * 0.6f, r2, W / 2f - C * 0.3f, r2 + bhh);
            edBtnExit.set(W / 2f + C * 0.3f, r2, W - C * 0.6f, r2 + bhh);
        }
        // tray: CLOSE lives in the tray header (tabs row), always reachable;
        // v1.8 (§3.10): the FIND chip parks beside it, the ✕ chip takes
        // FIND's place while a query lives.
        edBtnLibClose.set(W - C * 9.3f, edContentY, W - C * 0.6f, edContentY + C * 3.2f);
        edBtnLibSearch.set(W - C * 14.9f, edContentY, W - C * 9.7f, edContentY + C * 3.2f);
        edBtnLibSearchX.set(W - C * 14.9f, edContentY, W - C * 9.7f, edContentY + C * 3.2f);
        float stripH = H - C * 0.5f - (edContentY + tabH() + C * 0.4f);
        edItemBox = Math.max(C * 3.4f, Math.min(C * 5.6f, stripH - C * 1.5f));
    }
    float trayTop() { return edContentY; }
    float tabH() { return C * 3.2f; }
    float itemBox() { return edItemBox > 0 ? edItemBox : C * 5.6f; }
    float miniToCam(float px) {
        float frac = (px - edMini.left) / Math.max(1f, edMini.width());
        return clampEdCam(frac * edWorldW - edVisibleCells() / 2f);
    }
    /** v1.8 (§2.4): the mascot's line — contextual, selection-aware, with
     *  a first-time coach form for each new trick (shown once, then the
     *  short form; the bits live in prefs ed_tips). */
    String edHint() {
        if (spawnPlacing) return "TAP THE LEVEL WHERE THE HERO SHOULD START — THE FILE WON'T CHANGE";
        if (stampArmed >= 0) return STAMPS.get(stampArmed).name + " ARMED — TAP THE LEVEL TO PLACE IT, DONE TO STOP";
        if (pasteArmed) return "TAP THE LEVEL TO PASTE ×" + edClip.size() + " — TAP PLACE OR DONE TO STOP";
        if (edSelSet.size() >= 2) return "×" + edSelSet.size() + " SELECTED — DRAG ONE TO MOVE THEM ALL";
        if (armedApp != null) return armedApp.label.toUpperCase(Locale.US) + " ARMED - TAP THE LEVEL TO PLACE IT";
        if (armedLib != null) {
            if (edTool == ED_FILL && !tipSeen(TIP_FILL)) return armedLib.name + " ARMED — NOW DRAG ON THE LEVEL: ACROSS DRAWS A RUN, UP BUILDS A TOWER";
            return armedLib.name + " ARMED - TAP THE LEVEL TO PLACE IT";
        }
        if (edSel >= 0 && edSel < edObjs.size()) {
            if (!tipSeen(TIP_SELECT)) return "SELECTED! DRAG IT TO MOVE — OR MARQUEE A WHOLE SET AND COPY THEM AROUND";
            return "DRAG TO MOVE IT - EDIT WITH THE BUTTONS BELOW";
        }
        if (trayOpen) {
            if (!tipSeen(TIP_PLACE)) return "TAP AN ITEM TO ARM IT, THEN TAP THE LEVEL — OR DRAG IT STRAIGHT OUT";
            if (!libQuery.isEmpty()) return "SEARCHING EVERY TAB — TAP ✕ TO GO BACK";
            return "TAP AN ITEM TO ARM IT, THEN TAP THE LEVEL - OR DRAG IT OUT";
        }
        if (edTool == ED_MARQUEE) {
            if (!tipSeen(TIP_MARQUEE)) return "MARQUEE: DRAG A BOX AROUND OBJECTS — THEN MOVE, COPY OR FLIP THEM TOGETHER";
            return "DRAG A BOX TO SELECT A SET — TAP ONE TO TOGGLE IT";
        }
        if (edTool == ED_FILL) return "FILL: ARM AN ITEM IN THE LIBRARY, THEN DRAG TO DRAW IT";
        if (!tipSeen(TIP_ZOOM)) return "TAP AN OBJECT TO SELECT IT — PINCH OR USE − + TO ZOOM";
        return "TAP AN OBJECT TO SELECT IT - OPEN THE LIBRARY TO ADD MORE";
    }

    /** v0.5 editor touch: layoutEditor() is the single source of geometry.
     *  Top band, pan buttons, minimap, deck buttons, tray — then the canvas
     *  in WORLD coordinates (screen + edCamX). */
    boolean touchEditor(MotionEvent e, int act, int idx) {
        float x = e.getX(idx), y = e.getY(idx);
        layoutEditor();
        switch (act) {
            case MotionEvent.ACTION_DOWN: {
                downX = x; downY = y; downT = System.currentTimeMillis(); dragged = false; dragMoved = false;
                if (modal != null) return true;
                // v1.9: the P2 panels own the touch stream while open
                if (edSettingsOpen) return settingsTouch(act, x, y);
                if (pickerOpen) return pickerTouch(act, x, y);
                if (verifyOpen) return verifyTouch(act, x, y);
                // top band (inside the viewport)
                if (edBtnUndo.contains(x, y)) { doUndo(); return true; }
                if (edBtnRedo.contains(x, y)) { doRedo(); return true; }
                if (edBtnReset.contains(x, y)) { modal = "reset"; edTap(); return true; }
                if (edBtnPrev.contains(x, y)) { edTap(); switchEditLevel((editLevel + 19) % 20); return true; }
                if (edBtnNext.contains(x, y)) { edTap(); switchEditLevel((editLevel + 1) % 20); return true; }
                if (edBtnSettings.contains(x, y)) { edSettingsOpen = true; settingsHint = "EVERY ROW IS OPTIONAL — DEFAULT KEEPS THE SLOT'S OWN."; edTap(); return true; }   // v1.9 (§3.9)
                if (edTitleRect.contains(x, y)) { openPicker(0, -1); edTap(); return true; }   // v1.9 (§3.11): the title is the picker's door
                // v1.8 (§3.6): zoom cluster (viewport bottom-right)
                if (edBtnZoomIn.contains(x, y)) { stepZoom(1); return true; }
                if (edBtnZoomOut.contains(x, y)) { stepZoom(-1); return true; }
                if (edZoomBox.contains(x, y)) {
                    long nowMs = System.currentTimeMillis();
                    if (nowMs - lastZoomTapMs < 350) { edZoom = 1f; edCamX = clampEdCam(edCamX); edTap(); }   // double-tap resets (§3.6)
                    lastZoomTapMs = nowMs;
                    return true;
                }
                // v1.8 (§2.1): the tool segmented control + paste DONE
                if (edToolPlace.contains(x, y)) { edTool = ED_PLACE; pasteArmed = false; edTap(); return true; }
                if (edToolMarquee.contains(x, y)) { edTool = ED_MARQUEE; pasteArmed = false; edTap(); return true; }
                if (edToolFill.contains(x, y)) { edTool = ED_FILL; pasteArmed = false; edTap(); return true; }
                if ((pasteArmed || stampArmed >= 0) && edBtnPasteDone.contains(x, y)) { pasteArmed = false; stampArmed = -1; edTap(); return true; }
                if (edBtnVerify.contains(x, y)) { runVerify(); edTap(); return true; }   // v1.9 (§3.8)
                // deck: hold-to-pan buttons + minimap scrub
                if (edBtnPanL.contains(x, y)) { edPanDir = -1; return true; }
                if (edBtnPanR.contains(x, y)) { edPanDir = 1; return true; }
                if (edMini.contains(x, y)) { miniDrag = true; edCamX = miniToCam(x); return true; }
                // tray (open): CLOSE first, then FIND/✕, tabs, RECENT, items
                if (trayOpen) {
                    if (edBtnLibClose.contains(x, y)) { trayOpen = false; try { host.hideSearchInput(); } catch (Exception ignored) {} edTap(); return true; }
                    float tt = trayTop();
                    // v1.8 (§3.10): FIND opens the keyboard; while a query
                    // lives the same chip is ✕ and clears it.
                    if (!libQuery.isEmpty() && edBtnLibSearchX.contains(x, y)) {
                        libQuery = ""; trayScroll = 0;
                        try { host.hideSearchInput(); } catch (Exception ignored) {}
                        edTap(); return true;
                    }
                    if (libQuery.isEmpty() && edBtnLibSearch.contains(x, y)) {
                        if (searchBridgeOk) { host.showLibSearchInput(libQuery); edTap(); }
                        return true;
                    }
                    if (y >= tt && y < tt + tabH()) {
                        if (libQuery.isEmpty()) {
                            float tabW = (edBtnLibSearch.left - C * 0.4f) / CAT_NAMES.length;
                            int cat = (int) (x / tabW);
                            if (cat >= 0 && cat < CAT_NAMES.length) { edCat = cat; trayScroll = 0; appTrayScroll = 0; edTap(); }
                        }
                        return true;
                    }
                    // v1.8 (§3.10): the RECENT strip — the last items you placed
                    if (recentRowVisible() && y >= tt + tabH() + C * 0.4f && y < trayStripY()) {
                        List<Integer> rec = recentList();
                        float rb = recentBox();
                        for (int i = 0; i < rec.size(); i++) {
                            float rx = recentX0() + i * (rb + C * 0.5f);
                            if (x >= rx && x <= rx + rb) { dragMode = 1; dragLib = LIB.get(rec.get(i)); dragPx = x; dragPy = y; return true; }
                        }
                        return true;
                    }
                    if (y >= tt + tabH()) {
                        if (edCat == CAT_APPS && libQuery.isEmpty()) {
                            int i = appIndexAt(x, y);
                            if (i >= 0 && i < apps.size()) { dragMode = 3; dragApp = apps.get(i); dragPx = x; dragPy = y; }
                            return true;
                        }
                        if (edCat == CAT_STAMPS && libQuery.isEmpty()) {   // v1.9 (§3.5): one tap arms the stamp
                            int si = stampIndexAt(x, y);
                            if (si >= 0) {
                                stampArmed = si; trayOpen = false; edTap();
                                showToast(STAMPS.get(si).name + " ARMED — TAP THE LEVEL TO PLACE IT, DONE TO STOP");
                            }
                            return true;
                        }
                        List<LibItem> items = trayItems();
                        int i = trayIndexAt(items, x, y);
                        if (i >= 0) { dragMode = 1; dragLib = items.get(i); dragPx = x; dragPy = y; }
                        return true;
                    }
                    return true;   // taps in the deck while the tray is open do nothing else
                }
                // deck: MULTI actions (v1.8 §3.2 — the set owns the row)
                if (edSelSet.size() >= 2) {
                    if (tbDel.contains(x, y)) { groupDelete(); return true; }
                    if (tbDup.contains(x, y)) { groupDup(); return true; }
                    if (tbFlip.contains(x, y)) { groupFlip(); return true; }
                    if (tbCopy.contains(x, y)) { copySelection(); return true; }
                    if (edBtnDone.contains(x, y)) { clearEdSel(); edTap(); return true; }
                }
                // deck: selection actions
                if (edSel >= 0 && edSel < edObjs.size()) {
                    LObj sel = edObjs.get(edSel);
                    if (tbDel.contains(x, y)) { pushUndo(); edObjs.remove(edSel); clearEdSel(); markDirty(); sfx(Snd.TAP); edBuzz(15); editorRebuild(); return true; }
                    if (tbFlip.contains(x, y)) { pushUndo(); sel.flip = !sel.flip; if (sel.type == O_GROUND) sel.y = groundY; markDirty(); edTap(); editorRebuild(); return true; }
                    if (tbVar.contains(x, y) && hasVariant(sel)) { pushUndo(); cycleVariant(sel); markDirty(); edTap(); editorRebuild(); return true; }
                    if (tbCopy.contains(x, y)) { copySelection(); return true; }
                    if (tbDup.contains(x, y)) {
                        pushUndo();
                        LObj c = sel.copy(); c.x = snap(c.x + 3); c.y = snap(c.y);
                        if (c.type == O_FLAG || c.type == O_START) { showToast("ONLY ONE PER LEVEL"); }
                        else { edObjs.add(c); clearEdSel(); edSel = edObjs.size() - 1; markDirty(); edTap(); editorRebuild(); }
                        return true;
                    }
                    if (tbRoom.width() > 0 && tbRoom.contains(x, y)) {   // v1.3: ROOM / EXIT (§3.5)
                        if (edRoomMode) exitRoomEdit();
                        else if (sel.type == O_DOOR) enterRoomEdit(sel);
                        return true;
                    }
                    if (tbWm.contains(x, y) && resizable(sel)) { pushUndo(); sel.w = Math.max(1, sel.w - 1); markDirty(); edTap(); editorRebuild(); return true; }
                    if (tbWp.contains(x, y) && resizable(sel)) { pushUndo(); sel.w = Math.min(maxW(sel), sel.w + 1); markDirty(); edTap(); editorRebuild(); return true; }
                    if (edBtnDone.contains(x, y)) { clearEdSel(); edTap(); return true; }
                }
                // deck: main buttons (always visible when the tray is closed)
                if (edRoomMode && edSelSet.size() < 2 && (edSel < 0 || edSel >= edObjs.size()) && tbRoom.contains(x, y)) { exitRoomEdit(); return true; }   // v1.3
                if (edBtnLib.contains(x, y)) { trayOpen = true; edTap(); return true; }
                if (edBtnTest.contains(x, y)) { edTestHeld = true; edTestLpFired = false; edTestDownMs = System.currentTimeMillis(); return true; }   // v1.9 (§3.7): tap fires on release; a 600ms hold arms TEST FROM HERE (frame-checked in drawEditor)
                if (edBtnWatch.contains(x, y)) { edTap(); startWatch(); return true; }
                if (edSelSet.size() < 2 && edBtnPaste.width() > 0 && edBtnPaste.contains(x, y)) {
                    pasteArmed = true; edTap();
                    showToast("PASTE ARMED — TAP THE LEVEL TO STAMP ×" + edClip.size());
                    return true;
                }
                if (edSel < 0 || edSel >= edObjs.size()) {
                    if (edBtnSave.contains(x, y)) { edTap(); saveEditor(); return true; }
                    if (edBtnExit.contains(x, y)) { edTap(); tryExitEditor(); return true; }
                }
                // canvas: paste / marquee / fill / armed placement / grab /
                // deselect — in editor cell coords (zoom-inverted, §3.6)
                if (y < viewH) {
                    float cx = edCellX(x), cy = edCellY(y);
                    if (pasteArmed) { doPaste(cx, cy); return true; }
                    if (spawnPlacing) { setSpawnMarker(cx, cy); return true; }   // v1.9 (§3.7)
                    if (stampArmed >= 0) { placeStamp(stampArmed, cx, cy); return true; }   // v1.9 (§3.5)
                    if (edTool == ED_MARQUEE) {
                        mqActive = true; mqX0 = mqX1 = cx; mqY0 = mqY1 = cy;
                        return true;
                    }
                    if (edTool == ED_FILL) {
                        if (armedLib != null) { fillActive = true; fillX0 = fillX1 = cx; fillY0 = fillY1 = cy; }
                        else if (armedApp != null) {
                            pushUndo();
                            LObj o = makeObjFromArmed(cx, cy);
                            if (o != null) { lastPlacedLib = null; placeObject(o); }
                        } else showToast("ARM AN ITEM IN THE LIBRARY FIRST");
                        return true;
                    }
                    if (armedLib != null || armedApp != null) {
                        pushUndo();
                        LObj o = makeObjFromArmed(cx, cy);
                        if (o != null) { lastPlacedLib = armedLib; placeObject(o); }
                        return true;
                    }
                    int hit = objAt(cx, cy);
                    if (hit >= 0) {
                        boolean groupGrab = edSelSet.size() >= 2 && edSelSet.contains(hit);
                        if (!groupGrab) { clearEdSel(); setTip(TIP_SELECT); }
                        edSel = hit;
                        dragMode = 2; dragObjIdx = hit;
                        captureDragStarts();
                        LObj o = edObjs.get(hit);
                        dragOffX = cx - o.x; dragOffY = cy - o.y;
                        dragPx = x; dragPy = y;
                    } else {
                        clearEdSel();
                    }
                }
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (edSettingsOpen) return settingsTouch(act, x, y);   // v1.9 panels
                if (pickerOpen) return pickerTouch(act, x, y);
                if (verifyOpen) return verifyTouch(act, x, y);
                if (edTestHeld && !edBtnTest.contains(x, y)) edTestHeld = false;   // v1.9: sliding off TEST cancels the hold
                // v1.8 (§3.6): an active pinch owns the move stream
                if (pinchActive) {
                    if (e.getPointerCount() == 2) {
                        float d = pointerDist(e);
                        if (d > 0 && pinchD0 > 0) {
                            edZoom = Math.max(0.6f, Math.min(2.2f, pinchZ0 * d / pinchD0));
                            edCamX = clampEdCam(edCamX);
                        }
                    }
                    return true;
                }
                if (Math.abs(x - downX) > C * 0.5f || Math.abs(y - downY) > C * 0.5f) dragged = true;
                if (miniDrag) { edCamX = miniToCam(x); return true; }
                if (mqActive) { mqX1 = edCellX(x); mqY1 = edCellY(y); return true; }
                if (fillActive) { fillX1 = edCellX(x); fillY1 = edCellY(y); return true; }
                if (dragMode == 1 || dragMode == 3) {
                    dragPx = x; dragPy = y;
                    if (y < viewH) dragMoved = true;
                    // edge auto-pan while dragging an item out
                    if (x < C * 2.2f) edCamX = clampEdCam(edCamX - 0.9f);
                    else if (x > W - C * 2.2f) edCamX = clampEdCam(edCamX + 0.9f);
                } else if (dragMode == 2 && dragObjIdx >= 0 && dragObjIdx < edObjs.size()) {
                    if (!dragMoved) { pushUndo(); dragMoved = true; }
                    // edge auto-pan while dragging an object
                    if (x < C * 2.2f) edCamX = clampEdCam(edCamX - 0.9f);
                    else if (x > W - C * 2.2f) edCamX = clampEdCam(edCamX + 0.9f);
                    LObj o = edObjs.get(dragObjIdx);
                    float txp = Math.max(-2, Math.min(edWorldW - 1, snap(edCellX(x) - dragOffX)));
                    float typ = o.type == O_GROUND ? groundY : Math.max(3, Math.min(rows, snap(edCellY(y) - dragOffY)));
                    float ddx = txp - o.x, ddy = typ - o.y;
                    // v1.8 (§3.2): group move — every member takes the same
                    // snapped delta; relative offsets are kept exactly.
                    if (edSelSet.size() >= 2 && edSelSet.contains(dragObjIdx)) {
                        for (int mi : edSelSet) {
                            if (mi == dragObjIdx || mi < 0 || mi >= edObjs.size()) continue;
                            LObj m = edObjs.get(mi);
                            m.x = Math.max(-2, Math.min(edWorldW - 1, snap(m.x + ddx)));
                            m.y = m.type == O_GROUND ? groundY : Math.max(3, Math.min(rows, snap(m.y + ddy)));
                        }
                    }
                    o.x = txp; o.y = typ;
                    dragPx = x; dragPy = y;
                    editorRebuild();
                } else if (trayOpen && downY >= trayTop() + tabH() && Math.abs(y - downY) < C * 0.4f) {
                    // horizontal tray scroll
                    if (edCat == CAT_APPS) appTrayScroll = Math.max(0, appTrayScroll + (downX - x));
                    else trayScroll = Math.max(0, trayScroll + (downX - x));
                    downX = x;
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                // v1.8 (§3.6): a second finger on the canvas cancels any
                // drag in flight — a moved object returns to its drag-start
                // position — and the gesture becomes a pinch. Pinch never
                // places, never selects.
                if (e.getPointerCount() == 2 && modal == null && y < viewH) {
                    if (dragMode == 2) restoreDragStarts();
                    dragMode = 0; dragLib = null; dragApp = null; dragObjIdx = -1;
                    mqActive = false; fillActive = false;
                    pinchActive = true;
                    pinchD0 = pointerDist(e); pinchZ0 = edZoom;
                    setTip(TIP_ZOOM);
                }
                return true;
            }
            case MotionEvent.ACTION_POINTER_UP: {
                if (pinchActive) { pinchActive = false; edCamX = clampEdCam(edCamX); }
                return true;
            }
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: {
                edPanDir = 0; miniDrag = false; pinchActive = false;
                if (modal != null) { handleModalTap(x, y); return true; }
                if (edSettingsOpen) return settingsTouch(act, x, y);   // v1.9 panels
                if (pickerOpen) return pickerTouch(act, x, y);
                if (verifyOpen) return verifyTouch(act, x, y);
                if (edTestHeld) {   // v1.9 (§3.7): a quick release is the plain TEST tap; a fired long-press already armed/cleared
                    edTestHeld = false;
                    if (!edTestLpFired && act == MotionEvent.ACTION_UP && edBtnTest.contains(x, y)) { edTap(); testEditor(); return true; }
                    return true;
                }
                // v1.8 (§3.2): marquee finish — a drag boxes a set, a tap toggles one
                if (mqActive) {
                    mqActive = false;
                    if (!dragged) {
                        int hit = objAt(mqX0, mqY0);
                        if (hit >= 0) toggleSel(hit);
                    } else {
                        selectInBox(Math.min(mqX0, mqX1), Math.min(mqY0, mqY1), Math.max(mqX0, mqX1), Math.max(mqY0, mqY1));
                    }
                    return true;
                }
                // v1.8 (§3.4): fill finish — one drag, one undo step
                if (fillActive) {
                    fillActive = false;
                    commitFill(fillX0, fillY0, fillX1, fillY1);
                    return true;
                }
                if (dragMode == 1 && dragLib != null) {
                    if (dragMoved && y < viewH - C * 0.3f) {
                        pushUndo();
                        LObj o = objFromLib(dragLib, edCellX(x), edCellY(y));
                        lastPlacedLib = dragLib;
                        placeObject(o);
                    } else if (!dragMoved) {
                        if (armedLib == dragLib) { armedLib = null; showToast("DISARMED"); }
                        else { armedLib = dragLib; armedApp = null; showToast(dragLib.name + " ARMED - TAP LEVEL TO PLACE"); }
                    }
                } else if (dragMode == 3 && dragApp != null) {
                    if (dragMoved && y < viewH - C * 0.3f) {
                        pushUndo();
                        LObj o = new LObj(O_APP, snap(edCellX(x)), snap(edCellY(y)));
                        o.pkg = dragApp.pkg; o.cls = dragApp.cls;
                        lastPlacedLib = null;
                        placeObject(o);
                    } else if (!dragMoved) {
                        if (armedApp == dragApp) { armedApp = null; showToast("DISARMED"); }
                        else { armedApp = dragApp; armedLib = null; showToast(dragApp.label.toUpperCase(Locale.US) + " ARMED - TAP LEVEL TO PLACE"); }
                    }
                } else if (dragMode == 2) {
                    if (dragMoved) markDirty();
                }
                dragMode = 0; dragLib = null; dragApp = null; dragObjIdx = -1; dragIdxs = null;
                return true;
            }
        }
        return true;
    }

    // ---------- v1.8 touch helpers (zoom + selection) ----------
    float pointerDist(MotionEvent e) {
        try {
            float dx = e.getX(0) - e.getX(1), dy = e.getY(0) - e.getY(1);
            return (float) Math.sqrt(dx * dx + dy * dy);
        } catch (Exception ex) { return 0f; }
    }
    /** The zoom steps (§3.6): 0.7 / 1.0 / 1.4 / 2.0 (pinch roams between). */
    void stepZoom(int dir) {
        float[] steps = {0.7f, 1.0f, 1.4f, 2.0f};
        int best = 0; float bd = Float.MAX_VALUE;
        for (int i = 0; i < steps.length; i++) { float d = Math.abs(steps[i] - edZoom); if (d < bd) { bd = d; best = i; } }
        int ni = Math.max(0, Math.min(steps.length - 1, best + dir));
        edZoom = steps[ni];
        edCamX = clampEdCam(edCamX);
        setTip(TIP_ZOOM);
        edTap();
    }
    /** Capture the drag-start positions of the grabbed object (+ the whole
     *  set on a group grab) so a pinch can cancel the drag exactly (§3.6). */
    void captureDragStarts() {
        List<Integer> idxs = new ArrayList<>();
        if (edSelSet.size() >= 2 && edSelSet.contains(dragObjIdx)) idxs.addAll(edSelSet);
        else if (dragObjIdx >= 0) idxs.add(dragObjIdx);
        dragIdxs = new int[idxs.size()];
        dragStartXs = new float[idxs.size()];
        dragStartYs = new float[idxs.size()];
        for (int i = 0; i < idxs.size(); i++) {
            dragIdxs[i] = idxs.get(i);
            LObj o = edObjs.get(idxs.get(i));
            dragStartXs[i] = o.x; dragStartYs[i] = o.y;
        }
    }
    void restoreDragStarts() {
        if (dragIdxs == null) return;
        for (int i = 0; i < dragIdxs.length; i++) {
            int ix = dragIdxs[i];
            if (ix >= 0 && ix < edObjs.size()) { edObjs.get(ix).x = dragStartXs[i]; edObjs.get(ix).y = dragStartYs[i]; }
        }
        dragIdxs = null;
        editorRebuild();
    }
    /** Marquee tap (§3.2): toggle one object in/out of the set. The set is
     *  REBUILT from the current primary + the toggled index each time. */
    void toggleSel(int hit) {
        java.util.LinkedHashSet<Integer> next = new java.util.LinkedHashSet<>();
        if (edSelSet.size() >= 2) next.addAll(edSelSet);
        else if (edSel >= 0 && edSel < edObjs.size()) next.add(edSel);
        if (next.contains(hit) && next.size() > 1) next.remove(hit);
        else if (next.contains(hit)) next.clear();
        else next.add(hit);
        clearEdSel();
        if (next.size() >= 2) { edSelSet.addAll(next); edSel = hit; setTip(TIP_MARQUEE); }
        else if (next.size() == 1) edSel = next.iterator().next();
        edTap();
    }
    /** Marquee box (§3.2): every object whose bbox CENTRE falls in the box. */
    void selectInBox(float lx, float ty2, float rx, float by2) {
        List<Integer> hits = new ArrayList<>();
        for (int i = 0; i < edObjs.size(); i++) {
            float[] b = bboxOf(edObjs.get(i));
            float cxm = b[0] + b[2] / 2f, cym = b[1] + b[3] / 2f;
            if (cxm >= lx && cxm <= rx && cym >= ty2 && cym <= by2) hits.add(i);
        }
        clearEdSel();   // §3.2: a fresh box REBUILDS the set
        if (hits.size() >= 2) { edSelSet.addAll(hits); edSel = hits.get(hits.size() - 1); setTip(TIP_MARQUEE); }
        else if (hits.size() == 1) { edSel = hits.get(0); setTip(TIP_SELECT); }
        if (!hits.isEmpty()) edTap();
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
        else if (li.type == O_GROUND) o.y = groundY;   // ground runs always sit on the ground line
        else if (li.type == O_CLIMB) o.y = snap(cy) - o.variant;   // v0.9: the drop point is the wall's FOOT
        else o.y = snap(cy);
        o.x = Math.max(-2, Math.min(edWorldW - 1, o.x));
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
            if (x >= ix && x <= ix + box && y >= trayStripY() && y <= trayStripY() + box) return i;
            ix += box + gap;
        }
        return -1;
    }
    int appIndexAt(float x, float y) {
        float cellW = W / 5f, top = trayTop() + tabH() + C * 0.4f, cellH = (H - top - C * 0.4f) / 2f;
        int col = (int) ((x + appTrayScroll) / cellW);
        int rowI = (int) ((y - top) / cellH);
        if (rowI < 0 || rowI > 1) return -1;
        // two-row serpentine: index = rowI * bigRow + col — simpler: sequential by column pairs
        return col * 2 + rowI;
    }

    void handleModalTap(float x, float y) {
        if ("draft".equals(modal)) {   // v1.8 (§3.13)
            if (mBtn1.contains(x, y)) { modal = null; applyDraftResume(); }
            else if (mBtn2.contains(x, y)) { modal = null; edDraftObjs = null; edDraftRooms = null; edDraftMeta = null; deleteDraft(editLevel); showToast("DRAFT THROWN AWAY"); }
            return;
        }
        if ("overwrite".equals(modal)) {   // v1.9 (§3.11/§3.12): duplicate / import onto a customized slot
            if (mBtn1.contains(x, y)) {
                modal = null;
                if (pendingDupTarget >= 0) { int t = pendingDupTarget; pendingDupTarget = -1; doDuplicate(pickerSource, t); }
                else if (pendingImportTarget >= 0) { int t = pendingImportTarget; pendingImportTarget = -1; doImport(t); }
            } else if (mBtn3.contains(x, y)) { modal = null; pendingDupTarget = -1; pendingImportTarget = -1; }
            return;
        }
        if ("exit".equals(modal)) {
            if (mBtn1.contains(x, y)) { saveEditor(); modal = null; screen = S_MAP; }
            else if (mBtn2.contains(x, y)) { modal = null; edDirty = false; deleteDraft(editLevel); screen = S_MAP; }   // v1.8: an explicit DISCARD buries the draft too
            else if (mBtn3.contains(x, y)) { modal = null; }
        } else if ("reset".equals(modal)) {
            if (mBtn1.contains(x, y)) {
                modal = null;
                deleteCustom(editLevel);
                deleteDraft(editLevel);   // v1.8 (§3.13): RESET deletes both files
                // v0.5: reset restores the WIDE seeded layout (grounds included)
                List<LObj> seeded = wideSeededObjs(editLevel);
                edObjs.clear();
                for (LObj o : seeded) edObjs.add(o.copy());
                edWorldW = COLS * 5f; edCamX = 0f;
                edRoomMode = false; edCourseStash = null; edRooms = seededRooms(editLevel);   // v1.3: rooms reset too
                edMeta = new Meta();   // v1.9: DELETE/RESET buries the meta with the file (§3.9)
                clearUndoRedo(); clearEdSel(); edDirty = false;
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
    // ================= v1.0 MENU KIT =================
    // ONE visual system for every menu/panel in the game (pause, settings,
    // toggles, sheets, panels, cards, onboarding, the wheel, the modal):
    // drawPanelFrame (double themed border + corner bolts + inner shadow
    // + title ribbon), the kit pixelButton (bevel + accent border + live
    // pressed state), row chips + stitch dividers in the list rows, and a
    // bobbing star cursor on each surface's primary action. All colours
    // come from the Theme palette — the kit adds no chrome colours of its
    // own. Safe Mode is deliberately NOT kitted (it stays dead-simple).
    static int darken(int col, float f) {
        return Color.argb(Color.alpha(col),
                (int) (Color.red(col) * f), (int) (Color.green(col) * f), (int) (Color.blue(col) * f));
    }

    /** The shared panel frame. (x, y, w, h) is the panel's fill rect —
     *  the same rect the old roundRect stacks were centred on, so no
     *  panel's geometry or hit areas move. title != null draws the
     *  ribbon: a banner straddling the top edge, accent fill, gold rim,
     *  folded tails, the title in bigTitle lettering. */
    void drawPanelFrame(Canvas cv, float x, float y, float w, float h, String title) {
        float r = C * 1.15f;
        roundRectPx(cv, x + C * 0.22f, y + C * 0.3f, w, h, r, 0xFF07080E);            // drop shadow
        roundRectPx(cv, x - C * 0.30f, y - C * 0.30f, w + C * 0.6f, h + C * 0.6f, r, th().edge2);   // outer rim
        roundRectPx(cv, x - C * 0.15f, y - C * 0.15f, w + C * 0.3f, h + C * 0.3f, r, th().edge);    // accent line
        roundRectPx(cv, x, y, w, h, r, th().panel);
        rectPx(cv, x + C * 0.5f, y + C * 0.28f, w - C * 1.0f, C * 0.85f, 0x1F000000);   // inner shadow band (top)
        rectPx(cv, x + C * 0.5f, y + h - C * 1.13f, w - C * 1.0f, C * 0.85f, 0x14FFFFFF); // inner light band (bottom)
        // corner bolts
        float bi = C * 0.95f;
        kitBolt(cv, x + bi, y + bi); kitBolt(cv, x + w - bi, y + bi);
        kitBolt(cv, x + bi, y + h - bi); kitBolt(cv, x + w - bi, y + h - bi);
        if (title != null) {
            tp.setTextSize(C * 1.95f);
            float tw = tp.measureText(title);
            float rw = tw + C * 3.6f, rh = C * 3.35f;
            float rx = x + w / 2f - rw / 2f, ry = y - rh / 2f;
            int fold = darken(th().accent, 0.55f);
            rectPx(cv, rx - C * 0.62f, ry + C * 0.72f, C * 1.0f, rh - C * 1.05f, fold);   // ribbon tails
            rectPx(cv, rx + rw - C * 0.38f, ry + C * 0.72f, C * 1.0f, rh - C * 1.05f, fold);
            roundRectPx(cv, rx - C * 0.13f, ry - C * 0.13f, rw + C * 0.26f, rh + C * 0.26f, C * 0.55f, th().edge2);
            roundRectPx(cv, rx, ry, rw, rh, C * 0.5f, th().accent);
            rectPx(cv, rx + C * 0.3f, ry + C * 0.22f, rw - C * 0.6f, C * 0.3f, 0x3DFFFFFF);
            textPx(cv, title, rx + rw / 2f + C * 0.09f, ry + rh / 2f + C * 0.72f, C * 1.95f, darken(th().inkOnAccent, 0.45f), Paint.Align.CENTER);
            textPx(cv, title, rx + rw / 2f, ry + rh / 2f + C * 0.63f, C * 1.95f, th().inkOnAccent, Paint.Align.CENTER);
        }
    }
    void kitBolt(Canvas cv, float cx, float cy) {
        circlePx(cv, cx, cy, C * 0.34f, th().edge2);
        circlePx(cv, cx, cy, C * 0.15f, 0xFF101018);
    }

    /** The primary-action cursor: a bobbing gold star + chevron pointing
     *  at the action. (cxPx, cyPx) is the star's centre. */
    void kitCursor(Canvas cv, float cxPx, float cyPx) {
        float bob = (float) Math.sin(time * 4.2f) * C * 0.16f;
        drawStarShape(cv, cxPx, cyPx + bob, C * 0.62f, th().accent2);
        float r = C * 0.62f, hx = cxPx + C * 1.15f, hy = cyPx + bob;
        starPath.reset();
        starPath.moveTo(hx - r * 0.55f, hy - r * 0.95f);
        starPath.lineTo(hx + r * 0.75f, hy);
        starPath.lineTo(hx - r * 0.55f, hy + r * 0.95f);
        starPath.lineTo(hx - r * 0.55f, hy + r * 0.38f);
        starPath.lineTo(hx + r * 0.05f, hy);
        starPath.lineTo(hx - r * 0.55f, hy - r * 0.38f);
        starPath.close();
        p.setColor(th().accent2); p.setStyle(Paint.Style.FILL);
        cv.drawPath(starPath, p);
    }

    /** Settings/list-row glyph chip: a small themed square at the row's
     *  left with a drawn mini-icon — 0 slider bars, 1 toggle pill,
     *  2 chevron (action), 3 star (special). (x, y) = chip top-left px. */
    void drawRowChip(Canvas cv, float x, float y, int kind) {
        float s = C * 2.5f;
        roundRectPx(cv, x, y, s, s, C * 0.55f, th().deckInk);
        p.setColor(th().edge); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, C * 0.1f));
        tmpRf.set(x, y, x + s, y + s); cv.drawRoundRect(tmpRf, C * 0.55f, C * 0.55f, p);
        p.setStyle(Paint.Style.FILL);
        float cx = x + s / 2f, cy = y + s / 2f;
        if (kind == 0) {          // slider: two bars + knobs
            rectPx(cv, x + s * 0.18f, cy - s * 0.24f, s * 0.64f, s * 0.13f, th().accent2);
            circlePx(cv, x + s * 0.62f, cy - s * 0.175f, s * 0.15f, 0xFFFFFFFF);
            rectPx(cv, x + s * 0.18f, cy + s * 0.11f, s * 0.64f, s * 0.13f, th().accent);
            circlePx(cv, x + s * 0.38f, cy + s * 0.175f, s * 0.15f, 0xFFFFFFFF);
        } else if (kind == 1) {   // toggle: pill + knob
            roundRectPx(cv, x + s * 0.16f, cy - s * 0.17f, s * 0.68f, s * 0.34f, s * 0.17f, th().accent);
            circlePx(cv, x + s * 0.66f, cy, s * 0.12f, 0xFFFFFFFF);
        } else if (kind == 2) {   // action: chevron
            textPx(cv, ">", cx, cy + s * 0.31f, s * 0.98f, th().accent2, Paint.Align.CENTER);
        } else {                  // special: star
            drawStarShape(cv, cx, cy, s * 0.34f, th().accent2);
        }
    }

    /** Dashed stitch divider under a list row (settings rhythm). */
    void drawRowStitch(Canvas cv, float x0, float x1, float y) {
        int col = withAlpha(th().panelDim, 70);
        for (float sx = x0; sx + C * 0.55f <= x1; sx += C * 1.1f)
            rectPx(cv, sx, y, C * 0.55f, Math.max(2f, C * 0.11f), col);
    }

    /** v1.0: pixelButton IS the kit button now — themed accent border,
     *  beveled face (light top/left, dark bottom), and a live pressed
     *  state: while the press point is inside, the face drops 2px and
     *  darkens and the drop shadow collapses. The out rect (the hit
     *  area) is unchanged. */
    void pixelButton(Canvas cv, RectF out, float x, float y, float w, float h, String label, int bg, int fg) {
        out.set(x, y, x + w, y + h);
        // v0.99 size audit: shadow offset + sheen strips were raw pixels
        // (3px / 4px) — now cell-scaled so buttons read the same on any
        // screen density (identical at the reference C≈20).
        boolean pressed = pressActive && out.contains(pressX, pressY);
        float sh = Math.max(2f, C * 0.15f), strip = Math.max(2f, C * 0.2f);
        float dy = pressed ? sh : 0f;
        int face = pressed ? darken(bg, 0.74f) : bg;
        if (!pressed) rectPx(cv, x + sh, y + sh, w, h, 0xFF101018);
        rectPx(cv, x, y + dy, w, h, th().edge);                       // accent border
        float bw2 = Math.max(2f, C * 0.13f);
        rectPx(cv, x + bw2, y + dy + bw2, w - bw2 * 2, h - bw2 * 2, face);
        rectPx(cv, x + bw2, y + dy + bw2, w - bw2 * 2, strip, 0x55FFFFFF);          // bevel: light top
        rectPx(cv, x + bw2, y + dy + bw2, strip, h - bw2 * 2, 0x2EFFFFFF);          // bevel: light left
        rectPx(cv, x + bw2, y + dy + h - bw2 - strip, w - bw2 * 2, strip, 0x33000000); // bevel: dark bottom
        textPx(cv, label, x + w / 2f, y + dy + h / 2f + h * 0.18f, h * 0.42f, fg, Paint.Align.CENTER);
    }
    void drawToast(Canvas cv) {
        float w = W * 0.86f, h = C * 3.4f, x = (W - w) / 2f, y = H * 0.10f;
        rectPx(cv, x, y, w, h, 0xE6101018);
        rectPx(cv, x, y, w, 4, 0xFFFFD23F);
        textPx(cv, toast, W / 2f, y + h * 0.62f, C * 1.25f, 0xFFFFFFFF, Paint.Align.CENTER);
    }

    // ================= START SCREEN + INTRO (v0.6) =================
    /** Start-screen update: shimmer timing, the 10-second idle rule, and the
     *  cinematic itself (a real level instance under demo rules, updated with
     *  the normal level update — AI, physics, camera and all). The cinematic
     *  keeps playing behind the All Apps menu if it is opened from here. */
    void updateStart(float dt) {
        loadT += dt;
        if (!startReady && loadT >= 0.9f) {
            startReady = true;
            // v0.95: the very first launch lands on the onboarding cards,
            // right after the shimmer — the teaser waits until they're done.
            if (!onboardDone && !onboardActive) startOnboarding(false);
        }
        if (onboardActive) return;   // cards own the screen; idle/intro timers stay parked
        if (!appsOpen && !settingsOpen && !helpOpen) {
            startIdleT += dt;
            if (!introActive && startIdleT >= 10f && setIntro) startIntro();   // v0.7: INTRO setting gates the cinematic (v2.1: HELP open parks it too)
        }
        if (introActive) {
            introFade = Math.min(1f, introFade + dt * 0.45f);   // ~2.2s fade-in behind the UI
            if (teaserVeil > 0) teaserVeil = Math.max(0f, teaserVeil - dt / 0.8f);   // switch cross-fade
            // v0.95: the cinematic's WORLD steps on the battery gate; the
            // screen itself is drawn every frame regardless (flicker fix).
            if (stepWorld) {
                teaserT += stepDt;
                updateLevel(stepDt);   // may itself advance the rotation (clear / fails), resetting teaserT
                if (teaserT >= 60f) advanceIntro();   // v0.6.1: ~60s per teaser level, whichever first
            }
        }
    }

    /** Build a SEEDED wide level directly from genWide (never a saved custom),
     *  for the teaser showcases. Shared by the intro and the map attract. */
    void buildSeededRun(int idx) {
        runMeta = null;   // v1.9: teasers are always the seeded layout — no meta
        heroChar = designChar(idx);   // v0.9: teasers run the designed character
        List<LObj> wide = genWide(idx);
        verifyRoute(wideSegs, wide);
        buildRuntime(wide, idx, wideSegs, COLS * 5f, wideLava);
        hearts = 3;
        aiLastX = hx;
    }

    /** v0.6.1: start a fresh teaser rotation (finale first, then shuffled
     *  passes) and return the first level to show. */
    int teaserBegin() {
        teaserOrder.clear();
        teaserPos = 0;
        teaserLast = -1;
        teaserT = 0f;
        int[] opening = {19, 18, 17, 16, 15};   // Levels 20, 19, 18, 17, 16
        for (int i : opening) teaserOrder.add(i);
        teaserShufflePass();
        return teaserNext();
    }

    /** Append one shuffled pass over all 20 levels to the rotation. The
     *  pass never starts with the level queued just before it (so the first
     *  shuffled pass cannot start with Level 16 again, and later passes
     *  never repeat the level just shown). */
    void teaserShufflePass() {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < 20; i++) all.add(i);
        Collections.shuffle(all, new Random(System.nanoTime()));
        int avoid = teaserOrder.isEmpty() ? -1 : teaserOrder.get(teaserOrder.size() - 1);
        if (all.get(0) == avoid) { int t = all.get(0); all.set(0, all.get(1)); all.set(1, t); }
        teaserOrder.addAll(all);
    }

    /** Next level in the teaser rotation; resets the 60s switch timer. */
    int teaserNext() {
        if (teaserPos >= teaserOrder.size()) teaserShufflePass();
        int idx = teaserOrder.get(teaserPos++);
        teaserLast = idx;
        teaserT = 0f;
        return idx;
    }

    /** Build the intro run for a level: seeded layout straight from genWide
     *  so a saved custom never leaks into the showcase (any level, locked or
     *  not — this is a teaser). Learning lists survive (the AI keeps notes). */
    void buildIntroRun(int idx) {
        buildSeededRun(idx);
    }

    /** v0.6.1: advance the intro to the NEXT teaser level (clear / 3 fails /
     *  60s timer): restore the coin snapshot, reset per-level learning, and
     *  dip the fade so the switch doesn't hard-cut. */
    void advanceIntro() {
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        aiFails = 0; aiStuckT = 0f;
        aiDeathPits.clear(); aiHurtSpots.clear();
        buildIntroRun(teaserNext());
        teaserVeil = 1f;
    }

    /** Start the intro cinematic under demo rules: no unlocks (testMode),
     *  coins snapshotted and restored by stopIntro(). v0.6.1: the run opens
     *  on the teaser rotation, finale levels first. */
    void startIntro() {
        aiCoinsSave = coins;
        aiMode = AI_INTRO; demoMode = true; testMode = true;
        aiFails = 0; aiStuckT = 0f;
        aiDeathPits.clear(); aiHurtSpots.clear();
        buildIntroRun(teaserBegin());
        introActive = true;
    }

    /** End the intro (START tapped): restore the coin snapshot, AI off. */
    void stopIntro() {
        aiMode = 0; demoMode = false; testMode = false;
        introActive = false; introFade = 0f;
        coins = aiCoinsSave;
        prefs.edit().putInt("coins", coins).apply();
        clearPad();
    }

    void tapStart(float x, float y) {
        if (!startReady) return;   // still in the brief LOADING shimmer
        if (!introActive && hudClockRect.contains(x, y)) { openClockApp(); return; }   // v0.95 HUD actions (strip isn't drawn under the teaser caption)
        if (!introActive && hudBattRect.contains(x, y)) { openBatterySettings(); return; }
        if (!introActive)   // v0.9: the cast row is the character selector (drawn in static mode)
            for (int i = 0; i < 5; i++)
                if (startCastRects[i].contains(x, y)) { selectChar(i); return; }
        if (btnSettings.contains(x, y)) { settingsOpen = true; settingsFrom = 2; sfx(Snd.TAP); buzzMenu(); return; }   // v0.7
        if (btnStart.contains(x, y)) {
            sfx(Snd.TAP); buzzMenu();
            if (introActive) stopIntro();
            lastTouchMs = System.currentTimeMillis();   // map attract timer starts fresh
            screen = S_MAP;
            return;
        }
        if (btnStartApps.contains(x, y)) { appsOpen = true; appScroll = 0; appScrollVel = 0; return; }
        if (btnAutoStart.contains(x, y)) {
            // v2.0 (§4.2): if the intro cinematic is running, the first tap
            // ends it (the standing any-touch rule) — the second starts AUTO.
            if (introActive) { stopIntro(); return; }
            sfx(Snd.TAP); buzzMenu();
            startAuto(0);
            return;
        }
        if (btnStartHelp.contains(x, y)) { openHelp(); return; }   // v2.1: HELP hub from the start screen
        if (btnIntro.contains(x, y)) { if (!introActive) startIntro(); }
    }

    /** v0.97: the start screen's deck band — the same controller space the
     *  SNES deck occupies in levels (themed backdrop + controller body).
     *  Every start-screen control now lives in this band so the stage above
     *  viewH carries only the title and the cast selector (Jeff's rule:
     *  the demo plays unobstructed). */
    void drawStartDeckBand(Canvas cv) {
        rectPx(cv, 0, viewH, W, H - viewH, th().deckBg);
        rectPx(cv, 0, viewH, W, Math.max(2f, C * 0.2f), th().accent2);   // v0.99 size audit: seam was raw 4px
        float bx = W * 0.025f, by = viewH + deckH * 0.05f, bw = W * 0.95f, bh = deckH * 0.90f;
        roundRectPx(cv, bx + C * 0.2f, by + C * 0.3f, bw, bh, C * 1.6f, 0xFF0A0A0E);   // v0.99 size audit: shadow offset was raw 4px/6px
        roundRectPx(cv, bx, by, bw, bh, C * 1.6f, th().deckBody);
        roundRectPx(cv, bx, by, bw, bh * 0.16f, C * 1.6f, th().deckHi);
        if (setTheme == 1) {   // NEXUS GLOW: neon edge, same as the play deck
            p.setColor(th().accent); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, C * 0.12f));   // v0.99 size audit: was raw 2.5px
            tmpRf.set(bx, by, bx + bw, by + bh); cv.drawRoundRect(tmpRf, C * 1.6f, C * 1.6f, p);   // v0.99 audit: scratch rect
            p.setStyle(Paint.Style.FILL);
        }
    }

    void drawStart(Canvas cv) {
        int rows = rowsFull;   // start screen stays full-screen (v0.4)
        // v0.97: the cast row stands at the stage's bottom edge, just above
        // the deck band — portraits, names, ability line and hint all stay
        // above viewH, out of the controller space.
        float castGy = viewH / C - 6.2f;
        if (introActive) {
            // ---- the intro cinematic, rendered by the normal level renderer
            // into the game viewport; the deck band fills the space below.
            cv.save();
            cv.clipRect(0, 0, W, viewH);
            drawScene(cv, false);
            drawPlayHero(cv);
            cv.restore();
            drawStartDeckBand(cv);
            // veil: heavy at first frame, thinning as the fade completes, so
            // the movie "comes up" behind the start UI instead of popping in.
            int veil = (int) (0x9E - 0x62 * introFade);
            rectPx(cv, 0, 0, W, H, Color.argb(veil, 4, 6, 16));
            // v0.6.1: dip-to-dark at a teaser level switch, so it cross-fades
            // instead of hard-cutting (teaserVeil decays over ~0.8s).
            if (teaserVeil > 0) rectPx(cv, 0, 0, W, H, Color.argb((int) (0xC8 * teaserVeil), 4, 6, 16));
        } else {
            rect(cv, 0, 0, COLS, rows, 0xFF0B1030);
            int todT = todTint();   // v0.8: start screen follows the clock too
            if (todT != 0) rect(cv, 0, 0, COLS, rows, todT);
            // v0.6 polish: twinkling stars (deterministic spots, breathing size)
            Random r = scratchRnd; r.setSeed(42);   // v0.99 audit: was a new Random every frame
            for (int i = 0; i < 70; i++) {
                float sx = r.nextFloat() * COLS, sy = r.nextFloat() * rows * 0.7f;
                float tw = 0.32f + 0.30f * (0.5f + 0.5f * (float) Math.sin(time * 2.6f + i * 1.7f));
                rect(cv, sx, sy, tw, tw, (i % 3 == 0) ? 0xFFFFD23F : 0xFFBFD8FF);
            }
            // v0.6 polish: slow drifting cloud puffs behind the title
            for (int i = 0; i < 4; i++) {
                float cxp = ((i * 17.3f + time * 0.55f) % (COLS + 16f)) - 8f, cyp = 2.2f + (i % 3) * 2.4f;
                rect(cv, cxp, cyp, 8, 1.5f, 0x1FFFFFFF);
                rect(cv, cxp + 2f, cyp - 0.9f, 4.5f, 0.9f, 0x1FFFFFFF);
            }
            // v0.97: the ground strip the cast stands on now ends at the
            // deck seam (was the screen's bottom 6 rows, inside the band).
            rect(cv, 0, castGy, COLS, viewH / C - castGy, 0xFF7E4F30);
            rect(cv, 0, castGy, COLS, 1, 0xFF46C93C);
            drawStartDeckBand(cv);
        }
        if (!introActive) drawHudStrip(cv);   // v0.95: tappable clock + battery on the flat screens too
        // ---- title: gentle bob + a shine sweep across the lettering ----
        float bobT = (float) Math.sin(time * 1.7f) * 0.28f;
        float ty = rows * 0.20f + bobT;
        // v1.0 REBRAND: the game is MATA BROS now (named for Jeff's nephews
        // Nando and Leo) — two title lines instead of the old three.
        bigTitle(cv, "MATA", COLS / 2f, ty, 4.6f, 0xFFFFD23F, 0xFF8A4B00);
        bigTitle(cv, "BROS", COLS / 2f, ty + 5.4f, 4.6f, 0xFFFF9F1C, 0xFF7A3400);
        float sweep = ((time * 15f) % (COLS + 40f)) - 20f;
        if (sweep > -8f && sweep < COLS + 8f) {
            cv.save();
            cv.clipRect(0, (rows * 0.20f - 2f) * C, W, (rows * 0.20f + 11.6f) * C);
            rect(cv, sweep - 1.6f, rows * 0.20f - 2f, 1.2f, 13.5f, 0x14FFFFFF);
            rect(cv, sweep - 0.4f, rows * 0.20f - 2f, 1.6f, 13.5f, 0x2EFFFFFF);
            rect(cv, sweep + 1.2f, rows * 0.20f - 2f, 1.2f, 13.5f, 0x14FFFFFF);
            cv.restore();
        }
        text(cv, "A PIXEL WORLD THAT IS YOUR PHONE", COLS / 2f, rows * 0.20f + 11.9f + bobT, 1.35f, 0xFFDFF3FF, Paint.Align.CENTER);
        // v2.2: the beta tag rides under the title block — testers should
        // never have to guess which kind of build they are holding.
        text(cv, "★ FRIENDS & FAMILY BETA ★", COLS / 2f, rows * 0.20f + 14.8f + bobT, 1.05f, 0xFFFFD23F, Paint.Align.CENTER);
        // ---- cast row = the v0.9 CHARACTER SELECTOR (static art mode only;
        // the cinematic owns the stage otherwise) ----
        if (!introActive) {
            if (castPortrait[0] != null && castPortrait[1] != null && castPortrait[2] != null && castPortrait[3] != null && castPortrait[4] != null) {
                float gy = castGy;   // v0.97: feet at the stage's bottom edge, above the deck band
                float[] castX = {COLS * 0.13f, COLS * 0.315f, COLS * 0.50f, COLS * 0.685f, COLS * 0.87f};
                // v0.96 RENDERED CAST: all five are front-facing PORTRAITS at
                // ONE uniform height (10.0 cells) — every portrait is a
                // height-256 render from the same production standard, Pax
                // included (cast_pax is his new portrait). This closes the
                // named defect: no code figure, no mismatched sizes on the
                // load screen. (v0.97: the row moved up to the stage's
                // bottom edge so the deck band below stays pure controls.)
                final float castH = 10.0f;
                for (int i = 0; i < 5; i++) {
                    float bob = (float) Math.sin(time * 2 + i * 1.3f) * 0.15f;
                    startCastRects[i].set((castX[i] - 4.6f) * C, (gy - castH - 1.2f) * C, (castX[i] + 4.6f) * C, (gy + 3.4f) * C);
                    if (i == selChar) {   // the picked hero: gold ring + marker
                        p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.2f));
                        cv.drawRoundRect(startCastRects[i], C * 0.7f, C * 0.7f, p);   // v0.99: no copy alloc; stroke/radius cell-scaled (were raw 4px/14px) p.setStyle(Paint.Style.FILL);
                        text(cv, "▼", castX[i], gy - castH - 1.6f, 1.4f, 0xFFFFD23F, Paint.Align.CENTER);
                    }
                    drawBmp(cv, castPortrait[i], castX[i], gy - bob, castH, false);
                    text(cv, CAST_NAMES[i], castX[i], gy + 2.3f, 1.0f, i == selChar ? 0xFFFFD23F : 0xFFBFE9FF, Paint.Align.CENTER);
                }
                text(cv, CAST_NAMES[selChar] + " — " + CAST_ABIL[selChar], COLS / 2f, gy + 4.2f, 1.2f, 0xFFFFD23F, Paint.Align.CENTER);
                text(cv, "TAP A HERO TO CHOOSE YOUR PLAYER", COLS / 2f, gy + 5.7f, 0.95f, 0xFF9FD8FF, Paint.Align.CENTER);
            } else {
                drawHero(cv, COLS * 0.30f, castGy, true, 0);
                drawTurtle(cv, COLS * 0.62f, castGy, -1, 0, time);
            }
        }
        // ---- v0.97: ALL start-screen controls live in the DECK BAND ----
        // START / APPS / INTRO / SETTINGS, the dock bar, the tip line and
        // the LOADING shimmer moved down into the controller space; the old
        // mid-stage translucent panel is gone, so the teaser cinematic and
        // the static stage are never covered by chrome.
        if (!startReady) {
            // brief LOADING shimmer (assets/apps load synchronously at boot;
            // this is a ~0.9s beat so the screen lands like a game boot) —
            // drawn in the band, where the buttons are about to appear.
            float bw = W * 0.62f, bx = (W - bw) / 2f, by = viewH + deckH * 0.32f;
            rectPx(cv, bx - 3, by - 3, bw + 6, C * 2.2f + 6, 0xFFFFFFFF);
            rectPx(cv, bx, by, bw, C * 2.2f, 0xFF101018);
            rectPx(cv, bx, by, bw * Math.min(1f, loadT / 0.9f), C * 2.2f, 0xFF46C93C);
            int shimmer = 200 + (int) (55 * Math.sin(time * 7f));
            textPx(cv, "LOADING...", W / 2f, by + C * 4.8f, C * 1.5f,
                    Color.argb(255, shimmer, shimmer, shimmer), Paint.Align.CENTER);
            btnStart.set(0, 0, 0, 0); btnStartApps.set(0, 0, 0, 0); btnIntro.set(0, 0, 0, 0); btnSettings.set(0, 0, 0, 0); btnAutoStart.set(0, 0, 0, 0); btnStartHelp.set(0, 0, 0, 0);
        } else {
            float pulse = 1f + 0.018f * (float) Math.sin(time * 3.2f);
            float sw = W * 0.56f * pulse, sh = C * 4.2f;
            float startY = viewH + deckH * 0.11f;
            // v1.0 kit: the deck-band button cluster (START/APPS/INTRO/
            // SETTINGS + the dock row) gets the panel-frame treatment —
            // a translucent kit plate behind the cluster. Buttons and
            // their rects are exactly where they were.
            {
                float row2bY = startY + sh + deckH * 0.045f;
                float dockBot = row2bY + C * 3.3f + deckH * 0.04f + Math.min(C * 3.0f, deckH * 0.20f);
                float fx = W * 0.06f - C * 1.3f, fy = startY - C * 1.5f;
                float fw = W * 0.88f + C * 2.6f, fh = dockBot + C * 1.1f - fy;
                roundRectPx(cv, fx + C * 0.22f, fy + C * 0.3f, fw, fh, C * 1.15f, 0xFF07080E);
                roundRectPx(cv, fx - C * 0.30f, fy - C * 0.30f, fw + C * 0.6f, fh + C * 0.6f, C * 1.15f, th().edge2);
                roundRectPx(cv, fx - C * 0.15f, fy - C * 0.15f, fw + C * 0.3f, fh + C * 0.3f, C * 1.15f, th().edge);
                roundRectPx(cv, fx, fy, fw, fh, C * 1.15f, withAlpha(darken(th().panel, 0.82f), 218));
                kitBolt(cv, fx + C * 0.95f, fy + C * 0.95f); kitBolt(cv, fx + fw - C * 0.95f, fy + C * 0.95f);
                kitBolt(cv, fx + C * 0.95f, fy + fh - C * 0.95f); kitBolt(cv, fx + fw - C * 0.95f, fy + fh - C * 0.95f);
            }
            kitCursor(cv, (W - sw) / 2f - C * 3.4f, startY + sh / 2f);   // v1.0 kit cursor on START
            pixelButton(cv, btnStart, (W - sw) / 2f, startY, sw, sh, "START", th().accent2, th().inkOnAccent);
            float row2Y = startY + sh + deckH * 0.045f, row2H = C * 3.3f;
            // v2.1: the row is five buttons now — HELP joins APPS / INTRO / AUTO / SETTINGS.
            pixelButton(cv, btnStartApps, W * 0.06f, row2Y, W * 0.165f, row2H, "APPS", th().accent, th().inkOnAccent);
            pixelButton(cv, btnIntro, W * 0.24f, row2Y, W * 0.165f, row2H, introActive ? "INTRO ON" : "INTRO", 0xFF7A5AE0, 0xFFFFFFFF);
            pixelButton(cv, btnAutoStart, W * 0.42f, row2Y, W * 0.165f, row2H, "AUTO", 0xFF2EC4B6, 0xFF06231F);   // v2.0 (§4.2): the campaign, beside APPS / INTRO
            autoTag(cv, btnAutoStart);
            pixelButton(cv, btnStartHelp, W * 0.60f, row2Y, W * 0.165f, row2H, "HELP", 0xFFFFD23F, 0xFF20180A);   // v2.1: the HELP hub
            pixelButton(cv, btnSettings, W * 0.78f, row2Y, W * 0.16f, row2H, "SETTINGS", th().deckInk, 0xFFFFFFFF);   // v0.97: gear moved into the band too
            // v0.8 dock bar, now under the buttons inside the band
            float dockS = Math.min(C * 3.0f, deckH * 0.20f);
            float dockY = row2Y + row2H + deckH * 0.04f;
            layoutDockRow(dockBarRects, W / 2f, dockY, dockS);
            drawDockRow(cv, dockBarRects, 1);
            float lineY = dockY + dockS + C * 1.55f;
            if (introActive) {
                textPx(cv, "INTRO PLAYING - TAP START TO PLAY", W / 2f, lineY, C * 1.0f, 0xFF9FD8FF, Paint.Align.CENTER);
            } else {
                String tip = TIPS[(int) (loadT / 2.2f) % TIPS.length];
                textPx(cv, tip, W / 2f, lineY, C * 1.02f, 0xFFFFD23F, Paint.Align.CENTER);
            }
        }
        if (introActive) {
            // v0.6.1 TEASER caption: name the world on show (top-left corner,
            // over the sky — the one deliberate overlay, it's the hint) —
            // locked worlds included.
            String tcap = "TEASER - WORLD " + (curLevel / 4 + 1) + "-" + (curLevel % 4 + 1)
                    + " - " + LEVELS[curLevel].name.toUpperCase(Locale.US)
                    + " - " + CAST_NAMES[designChar(curLevel)];   // v0.9: the teaser names its hero — that's the hint
            tp.setTextSize(C * 1.02f);
            rectPx(cv, C * 0.5f, C * 0.55f, tp.measureText(tcap) + C * 1.0f, C * 1.9f, 0xB0101420);
            textPx(cv, tcap, C * 1.0f, C * 1.85f, C * 1.02f, 0xFF9FD8FF, Paint.Align.LEFT);
        }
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
        int todT = todTint();   // v0.8: the map sky follows the real clock too
        if (todT != 0) rectPx(cv, 0, 0, W, H, todT);
        drawHudStrip(cv);   // v0.95: tappable clock + battery, top-left
        if (widgetActive) {   // v0.8: pixel frame for the hosted widget billboard
            RectF wr = widgetRect();
            roundRectPx(cv, wr.left - 6, wr.top - 6, wr.width() + 12, wr.height() + 12, C * 0.8f, th().edge2);
            roundRectPx(cv, wr.left - 3, wr.top - 3, wr.width() + 6, wr.height() + 6, C * 0.7f, th().edge);
        }
        bigTitle(cv, "WORLD MAP", COLS / 2f, 4.6f, 3.4f, 0xFFFFD23F, 0xFF8A4B00);
        text(cv, "20 LEVELS - 5 ZONES - CLEAR ONE TO UNLOCK THE NEXT", COLS / 2f, 7.6f, 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
        text(cv, "COINS: " + coins + "    STARS: " + totalStars() + "/60    GEAR: " + gearCount() + "/8    SHARDS: " + shardTotal() + "/20", COLS / 2f, 9.8f, 1.3f, 0xFFFFD23F, Paint.Align.CENTER);   // v0.7 (+ v1.2 gear total, v1.3 shards)
        String[] zoneNames = {"ZONE 1 - PIXEL PLAINS", "ZONE 2 - CIRCUIT CAVERNS", "ZONE 3 - SKY CIRCUIT", "ZONE 4 - GEARWORKS DEPTHS", "ZONE 5 - STAR NEXUS CASTLE"};
        for (int z = 0; z < 5; z++) {
            float zy = (nodeY[z * 4] - C * 2.6f) / C;
            text(cv, zoneNames[z], 2, zy, 1.15f, 0xE6FFFFFF, Paint.Align.LEFT);
            // v1.3 (§4.2): a completed zone's name wears the gold shard
            if (zoneShardCount(z) == 4)
                drawStarShape(cv, (2 + tp.measureText(zoneNames[z]) / C + 1.1f) * C, (zy - 0.35f) * C, C * 0.62f, 0xFFFFD23F);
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
            // v0.7: best star rating under the node
            int bst = bestStars(i);
            for (int k = 0; k < bst; k++)
                drawStarShape(cv, nodeX[i] + (k - 1) * C * 1.15f, nodeY[i] + rad + C * 2.9f, C * 0.52f, 0xFFFFD23F);
            // v1.3 (§4.3): the shard tell — a slate shard beside the name
            // while this level still hides one, gold once all are found.
            int sb = levelShardBits(i);
            if (sb != 0) {
                boolean allFound = (sb & ~shardMask[i / 4]) == 0;
                drawStarShape(cv, nodeX[i] - rad - C * 1.15f, nodeY[i] + rad + C * 1.35f, C * 0.55f, allFound ? 0xFFFFD23F : 0xFF4A5468);
            }
            // v1.6 (§5.2): a found warp link draws a small tube on BOTH its
            // nodes — discovery at either end reveals the whole link.
            for (int li = 0; li < WARP_LINKS.length; li++) {
                if (WARP_LINKS[li][0] != i && WARP_LINKS[li][1] != i) continue;
                if (!prefs.getBoolean("warp_" + li + "_0", false) && !prefs.getBoolean("warp_" + li + "_1", false)) continue;
                float tx = nodeX[i] + rad + C * 0.55f, ty = nodeY[i] + rad + C * 1.35f;
                rectPx(cv, tx - C * 0.5f, ty - C * 0.75f, C * 1.0f, C * 1.1f, 0xFF37B24D);
                rectPx(cv, tx - C * 0.72f, ty - C * 1.05f, C * 1.44f, C * 0.34f, 0xFFFFD23F);
            }
        }
        int cur = Math.min(unlocked - 1, 19);
        drawCharFigure(cv, selChar, nodeX[cur] / C - 3.6f, nodeY[cur] / C + 2.1f, 5.2f, true);   // v0.9: the marker is your chosen hero
        drawSignposts(cv);
        // v0.8: the favorite DOCK bar sits above the map's button row
        layoutDockRow(dockBarRects, W / 2f, H - C * 10.6f, C * 3.3f);
        drawDockRow(cv, dockBarRects, 1);
        pixelButton(cv, btnHome, W * 0.01f, H - C * 5.2f, W * 0.20f, C * 3.6f, "SET AS HOME", th().accent, th().inkOnAccent);
        pixelButton(cv, btnBuild, W * 0.225f, H - C * 5.2f, W * 0.17f, C * 3.6f, "BUILD", th().btnWarn, 0xFFFFFFFF);
        pixelButton(cv, btnDemo, W * 0.41f, H - C * 5.2f, W * 0.17f, C * 3.6f, "DEMO", 0xFF7A5AE0, 0xFFFFFFFF);
        pixelButton(cv, btnAutoMap, W * 0.595f, H - C * 5.2f, W * 0.17f, C * 3.6f, "AUTO", 0xFF2EC4B6, 0xFF06231F);   // v2.0 (§4.2): beside DEMO, distinct colour + tag so it never reads as DEMO
        autoTag(cv, btnAutoMap);
        pixelButton(cv, btnAppsMap, W * 0.78f, H - C * 5.2f, W * 0.20f, C * 3.6f, "ALL APPS", th().accent2, th().inkOnAccent);
        pixelButton(cv, btnSettings, W * 0.771f, C * 0.7f, W * 0.207f, C * 3.0f, "SETTINGS", th().deckInk, 0xFFFFFFFF);   // v0.7 gear
        pixelButton(cv, btnCast, W * 0.629f, C * 0.7f, W * 0.135f, C * 3.0f, "CAST", 0xFF7A5AE0, 0xFFFFFFFF);   // v0.9
        pixelButton(cv, btnGearMap, W * 0.487f, C * 0.7f, W * 0.135f, C * 3.0f, "GEAR", 0xFFFFD23F, 0xFF20180A);   // v1.2
        pixelButton(cv, btnMapHelp, W * 0.345f, C * 0.7f, W * 0.135f, C * 3.0f, "HELP", 0xFFFF9F1C, 0xFF20180A);   // v2.1: the HELP hub joins the top row
        if (castOpen) drawCastPanel(cv);
        if (gearOpen) drawGearPanel(cv);   // v1.2
        if (wheelOpen) drawWheel(cv);   // v0.98: topmost on the map
    }

    /** v0.9: the map's character-select panel — same info as the start
     *  screen: figure, name, one-line ability. Tap a row to choose. */
    void drawCastPanel(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB3000000);
        float px = W * 0.06f, pw = W * 0.88f, py = H * 0.16f, ph = C * 40f;
        // v1.0 kit frame; the title moves up into the ribbon, the close X
        // becomes a kit button (same rect).
        drawPanelFrame(cv, px, py, pw, ph, "CHOOSE YOUR HERO");
        pixelButton(cv, btnCastClose, px + pw - C * 5f, py + C * 0.8f, C * 4.2f, C * 3.6f, "X", th().btnWarn, 0xFFFFFFFF);
        for (int i = 0; i < 5; i++) {
            float ry = py + C * 5.6f + i * C * 6.6f;
            castRowRects[i].set(px + C * 0.8f, ry, px + pw - C * 0.8f, ry + C * 6f);
            // v1.0: list-row rhythm — a faint row backing + stitch divider
            rectPx(cv, castRowRects[i].left, castRowRects[i].top, castRowRects[i].width(), castRowRects[i].height(), withAlpha(th().panelDim, 26));
            if (i < 4) drawRowStitch(cv, castRowRects[i].left + C * 0.6f, castRowRects[i].right - C * 0.6f, castRowRects[i].bottom + C * 0.28f);
            if (i == selChar) {
                p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(castRowRects[i], C * 0.5f, C * 0.5f, p);   // v0.99: no copy alloc; radius cell-scaled (was raw 10px) p.setStyle(Paint.Style.FILL);
            }
            drawCharFigure(cv, i, (px + C * 4.6f) / C, (ry + C * 5.2f) / C, 4.6f, true);
            textPx(cv, CAST_NAMES[i], px + C * 8.6f, ry + C * 2.6f, C * 1.6f, i == selChar ? 0xFFFFD23F : th().panelText, Paint.Align.LEFT);
            textPx(cv, CAST_ABIL[i], px + C * 8.6f, ry + C * 4.6f, C * 1.05f, th().panelDim, Paint.Align.LEFT);
        }
        textPx(cv, "SOME LEVELS NEED A SPECIFIC HERO —", W / 2f, py + ph - C * 2.6f, C * 1.05f, th().panelDim, Paint.Align.CENTER);
        textPx(cv, "THE TEASER MOVIES SHOW YOU WHO", W / 2f, py + ph - C * 1.2f, C * 1.05f, th().panelDim, Paint.Align.CENTER);
    }

    /** v1.2 GEAR PANEL (§1.5): the collection, in the v1.0 kit. Owned
     *  pieces in colour with name + effect card (tap a cell); unowned as
     *  silhouettes with the ZONE hint — never the level, never the spot.
     *  No shop, no equip screen: the panel says so. On a fresh save all
     *  eight are silhouettes; v1.3 Phase B adds the shard tracker row
     *  under the grid (sources live: rooms, vaults, arenas; the four
     *  sub-boss pieces land in Phases C/D). */
    void drawGearPanel(Canvas cv) {
        rectPx(cv, 0, 0, W, H, 0xB3000000);
        float px = W * 0.06f, pw = W * 0.88f, py = H * 0.14f, ph = C * 40f;
        drawPanelFrame(cv, px, py, pw, ph, "GEAR");
        pixelButton(cv, btnGearClose, px + pw - C * 5f, py + C * 0.8f, C * 4.2f, C * 3.6f, "X", th().btnWarn, 0xFFFFFFFF);
        textPx(cv, "ALWAYS ON — NO EQUIPPING", px + pw / 2f, py + C * 5.4f, C * 1.25f, th().panelText, Paint.Align.CENTER);
        float gx0 = px + C * 0.8f, gw = (pw - C * 1.6f) / 4f, gh = C * 11.4f;
        for (int i = 0; i < 8; i++) {
            float cx = gx0 + (i % 4) * gw, cy = py + C * 6.6f + (i / 4) * (gh + C * 0.7f);
            gearCellRects[i].set(cx, cy, cx + gw - C * 0.5f, cy + gh);
            RectF r = gearCellRects[i];
            rectPx(cv, r.left, r.top, r.width(), r.height(), withAlpha(th().panelDim, 26));
            if (i == gearSel) {
                p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
                cv.drawRoundRect(r, C * 0.5f, C * 0.5f, p); p.setStyle(Paint.Style.FILL);
            }
            boolean owned = gearOwned[i];
            int col = owned ? GEAR_COL[i] : 0xFF23232E;
            drawGearGlyph(cv, i, r.centerX(), r.top + C * 3.1f, C * 3.6f, col, owned);
            if (owned) {
                textPx(cv, GEAR_NAMES[i], r.centerX(), r.top + C * 6.6f, C * 1.02f, GEAR_COL[i], Paint.Align.CENTER);
                textPx(cv, "EARNED", r.centerX(), r.top + C * 8.6f, C * 0.95f, th().panelDim, Paint.Align.CENTER);
            } else {
                textPx(cv, "???", r.centerX(), r.top + C * 6.6f, C * 1.3f, 0xFF4A4A58, Paint.Align.CENTER);
                String zone = GEAR_HINT[i].replace("SOMEWHERE IN THE ", "").replace("...", "");
                textPx(cv, zone, r.centerX(), r.top + C * 8.6f, C * 0.82f, 0xFF4A4A58, Paint.Align.CENTER);
            }
        }
        // v1.3 (§4.2): the shard tracker — per-zone shards + the next tier
        float sy = py + C * 31.3f;
        textPx(cv, "STAR SHARDS: " + shardTotal() + "/20", W / 2f, sy, C * 1.15f, 0xFFFFD23F, Paint.Align.CENTER);
        float gw2 = C * 0.92f, zoneW = 4 * gw2 + C * 1.5f, totW = 5 * (4 * gw2) + 4 * C * 1.5f;
        float sx0 = px + (pw - totW) / 2f;
        for (int z = 0; z < 5; z++)
            for (int b = 0; b < 4; b++)
                drawStarShape(cv, sx0 + z * zoneW + b * gw2 + gw2 / 2f, sy + C * 1.55f, C * 0.42f,
                        (shardMask[z] & (1 << b)) != 0 ? 0xFFFFD23F : 0xFF3A3F4A);
        String tier = shardTotal() >= 20 ? "TIER: SHARD CROWN - +25 CLEAR BONUS"
                : shardTotal() >= 15 ? "TIER: SHARD SPARK - NEXT AT 20"
                : shardTotal() >= 10 ? "TIER: SHARD HEART - NEXT AT 15"
                : shardTotal() >= 5 ? "TIER: SHARD MAGNET - NEXT AT 10"
                : "NEXT TIER AT 5: SHARD MAGNET";
        textPx(cv, tier, W / 2f, sy + C * 3.1f, C * 0.95f, th().panelDim, Paint.Align.CENTER);
        float dy = py + ph - C * 4.6f;
        if (gearSel >= 0 && gearOwned[gearSel]) {
            textPx(cv, GEAR_NAMES[gearSel], W / 2f, dy, C * 1.3f, GEAR_COL[gearSel], Paint.Align.CENTER);
            textPx(cv, GEAR_FX[gearSel], W / 2f, dy + C * 1.9f, C * 1.0f, th().panelText, Paint.Align.CENTER);
        } else if (gearSel >= 0) {
            textPx(cv, "NOT EARNED YET", W / 2f, dy, C * 1.3f, 0xFF4A4A58, Paint.Align.CENTER);
            textPx(cv, GEAR_HINT[gearSel], W / 2f, dy + C * 1.9f, C * 1.0f, th().panelDim, Paint.Align.CENTER);
        } else {
            textPx(cv, "EARNED: " + gearCount() + "/8 — GEAR IS EARNED, NEVER BOUGHT", W / 2f, dy, C * 1.15f, th().panelText, Paint.Align.CENTER);
            textPx(cv, "TAP A PIECE FOR ITS STORY", W / 2f, dy + C * 1.9f, C * 1.0f, th().panelDim, Paint.Align.CENTER);
        }
    }

    /** The eight kit glyphs (original pixel shapes, drawn in the piece's
     *  colour — or silhouette ink when unowned). */
    void drawGearGlyph(Canvas cv, int g, float cx, float cy, float s, int col, boolean lit) {
        float x0 = cx - s / 2f, y0 = cy - s / 2f;
        int hi = lit ? 0xFFF2F5FF : col;
        switch (g) {
            case G_MAGNET:   // horseshoe magnet, pale tips
                rectPx(cv, x0, y0, s * 0.30f, s * 0.78f, col);
                rectPx(cv, x0 + s * 0.70f, y0, s * 0.30f, s * 0.78f, col);
                rectPx(cv, x0, y0, s, s * 0.30f, col);
                rectPx(cv, x0, y0 + s * 0.78f, s * 0.30f, s * 0.22f, hi);
                rectPx(cv, x0 + s * 0.70f, y0 + s * 0.78f, s * 0.30f, s * 0.22f, hi);
                break;
            case G_SOLES:   // spring coil over a sole
                for (int i = 0; i < 5; i++)
                    rectPx(cv, x0 + i * s * 0.19f, y0 + (i % 2 == 0 ? 0f : s * 0.34f), s * 0.24f, s * 0.20f, col);
                rectPx(cv, x0, y0 + s * 0.72f, s, s * 0.16f, col);
                rectPx(cv, x0 + s * 0.62f, y0 + s * 0.88f, s * 0.38f, s * 0.12f, hi);
                break;
            case G_LANTERN:   // lantern: cap, glass, warm core, base
                rectPx(cv, cx - s * 0.16f, y0, s * 0.32f, s * 0.14f, col);
                rectPx(cv, x0 + s * 0.14f, y0 + s * 0.20f, s * 0.72f, s * 0.12f, col);
                rectPx(cv, x0 + s * 0.14f, y0 + s * 0.32f, s * 0.12f, s * 0.42f, col);
                rectPx(cv, x0 + s * 0.74f, y0 + s * 0.32f, s * 0.12f, s * 0.42f, col);
                circlePx(cv, cx, cy + s * 0.03f, s * 0.17f, lit ? 0xFFFFD23F : col);
                rectPx(cv, x0 + s * 0.14f, y0 + s * 0.78f, s * 0.72f, s * 0.14f, col);
                break;
            case G_TANK: {   // heart (the shared power-up heart map, static palettes — no per-frame alloc)
                float hu = s / 9f;
                drawMapSprite(cv, HEART_MAP, cx - 4.5f * hu, cy - 4f * hu, hu, false, lit ? GEAR_HEART_PAL_LIT : GEAR_HEART_PAL_DIM);
                break;
            }
            case G_AEGIS:   // shield: brow, taper, point
                rectPx(cv, x0 + s * 0.08f, y0, s * 0.84f, s * 0.30f, col);
                rectPx(cv, x0 + s * 0.08f, y0 + s * 0.30f, s * 0.84f, s * 0.30f, col);
                rectPx(cv, x0 + s * 0.24f, y0 + s * 0.60f, s * 0.52f, s * 0.22f, col);
                rectPx(cv, cx - s * 0.11f, y0 + s * 0.82f, s * 0.22f, s * 0.18f, col);
                rectPx(cv, cx - s * 0.09f, y0 + s * 0.14f, s * 0.18f, s * 0.34f, hi);
                break;
            case G_FEATHER:   // quill on the diagonal, barbs stepping down
                for (int i = 0; i < 5; i++)
                    rectPx(cv, x0 + i * s * 0.17f, y0 + i * s * 0.15f, s * 0.30f, s * 0.15f, col);
                rectPx(cv, x0 + s * 0.06f, y0 + s * 0.80f, s * 0.80f, s * 0.09f, hi);
                break;
            case G_CHARM:   // flame charm: outer flame, inner core
                rectPx(cv, cx - s * 0.10f, y0, s * 0.20f, s * 0.22f, col);
                rectPx(cv, cx - s * 0.24f, y0 + s * 0.20f, s * 0.48f, s * 0.30f, col);
                rectPx(cv, cx - s * 0.36f, y0 + s * 0.48f, s * 0.72f, s * 0.30f, col);
                rectPx(cv, cx - s * 0.24f, y0 + s * 0.76f, s * 0.48f, s * 0.24f, col);
                if (lit) circlePx(cv, cx, cy + s * 0.16f, s * 0.13f, 0xFFFFD23F);
                break;
            case G_ANCHOR:   // the second star itself
                drawStarShape(cv, cx, cy, s * 0.52f, col);
                if (lit) drawStarShape(cv, cx, cy, s * 0.26f, 0xFFF6E8FF);
                break;
            default: break;
        }
    }

    void tapGearPanel(float x, float y) {
        if (btnGearClose.contains(x, y)) { gearOpen = false; sfx(Snd.TAP); buzzMenu(); return; }
        for (int i = 0; i < 8; i++)
            if (gearCellRects[i].contains(x, y)) { gearSel = i; sfx(Snd.TAP); buzzMenu(); return; }
    }

    // ================= v2.1 HELP HUB =================
    /** One in-game help system, reachable from the START deck band, the
     *  MAP top row and the PAUSE menu: ABOUT, CONTROLS, HEROES, the GEAR
     *  PATH, two-tier LEVEL HINTS for all 20 levels, BOSS cards and GAME
     *  SYSTEMS — "all in one place" (Jeff, 2026-12-07). Every fact in the
     *  copy below is grounded in the shipped game (README, the design
     *  docs, BOSS_CFG, LV_REQ/LV_REC, GEAR_SOURCE, levelShardBits and the
     *  harness tables) and is cross-checked by verify_help.py.
     *  READ-ONLY: the hub writes no prefs and no game state — its only
     *  state is view state (section/card/scroll), and the TELL ME tier
     *  is per-card session state that resets whenever the hub closes or
     *  the card changes. Not present in Safe Mode (deliberately). */
    boolean helpOpen = false;
    int helpSection = -1;      // -1 = the index; else 0..6 (HELP_SEC order)
    int helpLevel = -1;        // HINTS: the open level card, else -1 (list)
    int helpBoss = -1;         // BOSSES: the open boss card (BOSS_* index), else -1 (list)
    boolean helpTell = false;  // the open hint card's TELL ME tier is revealed
    float helpScroll = 0f, helpScrollVel = 0f, helpDownY = 0f;
    boolean helpDragged = false;
    final RectF btnHelpClose = new RectF(), btnHelpBack = new RectF(), btnHelpAct = new RectF(),
            btnStartHelp = new RectF(), btnMapHelp = new RectF(), btnPauseHelp = new RectF();
    final RectF[] helpRowRects = new RectF[24];
    final int[] helpRowIdx = new int[24];
    void ensureHelpRects() { if (helpRowRects[0] == null) for (int i = 0; i < 24; i++) helpRowRects[i] = new RectF(); }

    static final String[] HELP_SEC = {"ABOUT THE GAME", "CONTROLS", "THE HEROES", "THE GEAR PATH", "LEVEL HINTS", "THE BOSSES", "GAME SYSTEMS"};
    static final String[] HELP_SEC_SUB = {
        "WHAT THIS IS, WHO IS IN IT, WHO MADE IT",
        "EVERY BUTTON, ONE LIST",
        "ABILITIES, GATES, AND HOW TO PLAY EACH HERO",
        "ALL 8 PIECES, IN THE ORDER YOU EARN THEM",
        "A NUDGE FOR EVERY LEVEL - SPOILERS ON REQUEST",
        "READ THE CORE. THEN PUNISH IT",
        "STARS, SHELLS, THE BUILDER, AUTO, UPDATES",
    };
    static final String[] HELP_SAY = {
        "THE WHOLE STORY, SHORT.",
        "EVERY BUTTON, ONE LIST.",
        "FIVE HEROES. FIVE GATES.",
        "EARNED, NEVER BOUGHT.",
        "PICK A LEVEL. GENTLE FIRST.",
        "READ THE CORE.",
        "THE FINE PRINT, IN BIG PRINT.",
    };
    // Body copy encoding: first char is the style — H header, B body,
    // G gold body, D dim body — then ':'. Wrapped at build time.
    static final String[] HELP_ABOUT = {
        "H:WHAT IS MATA BROS?",
        "B:A 16-bit platformer that is also your phone's home screen. Your real apps float inside the levels as collectible clouds - tap one to open it. Clear levels, hunt secrets, earn gear, beat the bosses: the game and the launcher are the same world.",
        "B:Nando the explorer and his brother Leo the robot cross five zones of the Nexus to reach the Final Star Gate, where King Gear, the Clockwork Tyrant, is winding the whole world too tight.",
        "H:THE CAST",
        "B:NANDO - the Nexus Explorer. Curious, brave, first to tap a mystery block. Double jump.",
        "B:LEO - a cheerful little robot sidekick. Beeps when treasure is near. It is always near. Hover jets, and fire can't hurt him.",
        "B:CAPTAIN NOVA - star-captain cat. Naps between galaxies; lands on her feet in all of them.",
        "B:GEARBEARD - the oldest gear-turtle in the Depths. Grumpy, wise, and undefeated at shell chess.",
        "B:VEX - Nando's rival. Fast, smug, and somehow always ahead - until the flag.",
        "H:CREDITS",
        "G:By Add Interactive Studio — created by Jeffrey Hunt — for the boys.",
        "B:Mata Bros is modelled on Jeffrey's nephews, Nando and Leo.",
        "D:Every sprite, song and sound in this game is original. The music and effects are synthesized in code - there are no audio files.",
    };
    static final String[] HELP_CONTROLS = {
        "H:THE PAD",
        "B:D-PAD LEFT / RIGHT - hold to run. Smooth acceleration; release and friction stops you.",
        "B:A - JUMP. Tap for a hop, hold for the full jump. Jumps forgive: a moment of coyote time after an edge, and a press just before landing still counts.",
        "B:DOWN on the pad - in the air, a fast-fall dive. On the ground, it is Gearbeard's shell guard. The pad's UP arm jumps too.",
        "B:B - shells first: next to a still shell, B picks it up; B again throws it. Otherwise B is your hero's move - Vex's air dash. (Nova climbs by pressing INTO a wall, Leo hovers by HOLDING A while falling, Nando double-jumps by pressing A again mid-air.)",
        "B:SELECT - opens ALL APPS. START - in a level it is PAUSE; the start screen's START button begins the game.",
        "H:DOORS, TUBES, AND THE WORLD",
        "B:DOORS + WARP TUBES - stand in front of one, on the ground, and press UP on the pad. An UP ENTER plaque shows when you are in range. A always jumps, so a door can never trap you.",
        "B:MAP - long-press a level node and its apps open in a big ring in the centre of the screen. Tap an app to launch it; tap anywhere outside the ring to close it. The long-press never starts the level.",
        "B:SWIPES - on the map and start screens, swipe up for ALL APPS and down for QUICK TOGGLES. In a level, swipes only count when they start in the very top HUD band.",
        "B:TAP an app cloud in a level to open that app (+1 coin). Tap a Nexus block to bump it, or jump up under it.",
        "H:MENUS",
        "B:Everything in the menus is taps. Panels scroll by dragging. The phone's Back button closes the top panel first - in a level, Back pauses.",
    };
    static final String[] HELP_HEROES = {
        "H:NANDO - DOUBLE JUMP",
        "B:Press A again mid-air for a second jump at 85% power. It is a height tool: it slows your sideways speed, so jump straight up, then drift.",
        "G:REQUIRED: Level 17, Starlight Ramparts - a floating plat 9 high over a 23-wide pit. Only the double jump reaches it.",
        "H:LEO - HOVER JETS",
        "B:Hold A while falling: the jets cap your fall for up to 2.2 seconds, and the meter refills when you land. Leo's metal body cannot be burned by fire vents - spikes and lava still hurt.",
        "G:REQUIRED: Level 6, Copper Wire Deep - the 26-wide hover gap. No other hero's numbers reach across it.",
        "H:CAPTAIN NOVA - WALL CLIMB",
        "B:Press into solids, blocks and CLIMB WALL columns to climb at 7 cells a second; DOWN slides, A while climbing is a wall jump away. She also runs 12% faster than the boys.",
        "G:REQUIRED: Level 9, Cloudstep Climb - a 15-high climb shaft, then a walk along its roof over the pit.",
        "H:GEARBEARD - SHELL GUARD + GROUND POUND",
        "B:Hold DOWN on the ground to guard: ALL enemy-contact damage is blocked - but never hazards, pits, shockwaves, or a boss's shove. DOWN in the air is the ground pound: 44 cells a second down, it breaks CRACKED FLOOR panels and lands as a stomp.",
        "G:REQUIRED: Level 12, Aurora Airship Deck - pound through the cracked deck to the lower route.",
        "H:VEX - AIR DASH",
        "B:Press B: 0.25 seconds at 30 cells a second, gravity off, straight through enemies unharmed. One dash per jump, with a short cooldown on landing. If a shell is in reach, B serves the shell instead.",
        "G:REQUIRED: Level 15, Clockwork Catacombs - the 19-wide dash chasm, with nothing to land on.",
    };
    static final String[] HELP_GEAR = {
        "H:THE PATH, IN EARNING ORDER",
        "D:Eight pieces. All passive, all always on once earned, no equipping, no shop, no shortcut. This is the order the game hands them to you - and the chain they make.",
        "G:1. SPRING SOLES - LEVEL 2'S DOOR ROOM",
        "B:Jumps are 6% stronger, everywhere, forever. The door near Level 2's start opens the Climb Vault: a plat staircase over a spike bed, the chest at the top. A shard rides the mid-tier on the way up.",
        "G:2. GLOW LANTERN - LEVEL 3'S CLOUD VAULT",
        "B:Light radius 11 in dark places (base is 5), and secret glints show from twice as far. The vault chest holds it, up the spring line marked by three arcing coins. Earn this BEFORE Level 8 - it is the light Voltclaw's dark arena fears.",
        "G:3. MAGNET COIL - LEVEL 4, BEAT BRAMBLEBACK",
        "B:Loose coins within 3.5 cells fly to you. The first sub-boss drop, and the plains are kinder forever after.",
        "G:4. HEART TANK - LEVEL 7'S DOOR ROOM",
        "B:Every run starts with 4 hearts. The Dark Gauntlet room earns it: vents light the way through the dark - the Lantern doubles your light if you brought it.",
        "G:5. AEGIS PLATING - LEVEL 8, BEAT VOLTCLAW",
        "B:The first hazard hit of each run costs no heart. Contact damage is never absorbed - it is a hazard shield, not armour against touch.",
        "G:6. DRIFT FEATHER - LEVEL 12, BEAT GALEHAWK",
        "B:Falls cap at glide speed and air steering is kinder. Honest limit: it will NOT cross Leo's hover gap or any hero gate - gates still need their hero.",
        "G:7. FURNACE CHARM - LEVEL 16, BEAT THE FORGEMASTER",
        "B:Fire vents can't burn you, any hero. This is the piece King Gear respects: his phase-3 floor vents simply stop mattering.",
        "G:8. SECOND-STAR ANCHOR - LEVEL 18'S DOOR ROOM",
        "B:One pit fall per run respawns free. Clear the room's 3-wave enemy arena to earn it. It never works inside a boss arena - boss pits are honest.",
        "H:STAR SHARDS",
        "B:Four hide in every zone: two in cloud vaults (follow a shard's glint and the arc of three coins - a vault spring waits below), one behind the zone's door room, and one in the sub-boss arena's high nook. Zone 5's nook rides King Gear's sky bridge.",
        "B:Tiers pay out as your total grows: 5 = SHARD MAGNET (coins drift to you from 2 cells), 10 = SHARD HEART (+1 starting heart, max 5), 15 = SHARD SPARK (Star Sparks last 12 seconds), 20 = SHARD CROWN (+25 coins on every level clear). Finishing a zone's set of four pays 100 coins on the spot.",
        "H:WARP TUBES",
        "B:Three world links, permanent once discovered, drawn on the map: Level 3 to Level 11 (one end hides under a cracked panel in Level 3 - pound it open; the other floats in Level 11's cloud vault), Level 6 to Level 15 (both ends land past their hero gates), and Level 9 to Level 18 (the Level 9 end sits atop the climb shaft's roof; the far end steps into Level 18's door room).",
        "B:A tube to a level you have not unlocked reads SEALED - CLEAR MORE LEVELS. In-level tube pairs in Levels 5, 11 and 19 skip a local hazard. No tube ever crosses a hero gate inside its own level - tubes save walking, never thinking.",
    };
    static final String[] HELP_SYSTEMS = {
        "H:STARS AND PAR",
        "B:Clear a level for 1 star. Lose at most 1 heart on the way for +1. Beat the level's par time for +1. Par is a brisk, flowing run - not a perfect one. Your best rating per level persists and shows under its map node. Custom-built levels earn no stars.",
        "H:HEARTS AND HURT",
        "B:You start with 3 hearts (4 with the Heart Tank; the 10-shard tier can add one more, up to 5). Hazards and enemy sides cost one heart, with knockback and a blink of mercy invincibility. A pit fall costs one and respawns you at the last safe ground. At zero hearts the level restarts - coins are kept.",
        "H:SHELLS 101",
        "B:Stomp a turtle and it leaves a STILL shell. Walk into a still shell to kick it sliding; press B next to one to pick it up, B again to throw. A sliding shell defeats everything it touches - even Spiky and a paused Gear-Bot - bounces off walls, and hurts YOU from the side: stomp it to stop it dead. A still shell wakes after about 12 seconds, wobbling for the last 2 as a warning.",
        "H:POWER-UPS",
        "B:STAR SPARK - 8 seconds invincible and faster (12 seconds once you hold 15 shards); enemies you touch flip away. HEART CAPSULE - +1 heart, or +5 coins when your hearts are full. POWER BERRY - grow about 30% for 20 seconds: one-stomp defeats, and the first hit shrinks you instead of costing a heart.",
        "H:THE BUILDER",
        "B:The red BUILD button on the map opens the full level editor: every object, stamps, doors with rooms behind them, TEST FROM HERE playtesting, and MB1. level codes to share what you make. Press VERIFY and the game studies your level the way its own AI sees it - THE MAP SAYS whether it can be beaten, and lists what is stranded. Work-in-progress autosaves to a draft, so a dead battery never eats your build.",
        "H:AUTO CAMPAIGN",
        "B:AUTO, on the start screen or the map, plays the whole campaign itself: 20 levels in order, each with its designed hero, all five bosses fought for real. Two rules, printed on its results card: AUTO SAVES NOTHING - your progress is untouched - and AUTO NEVER SKIPS: if a level burns all 5 attempts, the run stops there and the card says THIS ONE NEEDS A HUMAN.",
        "B:HOW AUTO PLAYS (v2.2-beta5): it watches the level ahead and plays it properly - it jumps pits at the edge, stomps the enemies it can land on, leaps the ones it must never touch (Spiky, a paused Gear-Bot) or waits for their patrol to pass, times fire vents and saws to their off-beat, and rides ferries and spring pads across pits too wide to jump. Each hero uses their own trick: Leo hovers, Vex air-dashes, Nando double-jumps, Nova climbs, Gearbeard pounds through cracked floors. It also COLLECTS as it goes: coin lines and power-ups on ledges it can reach and leave safely, and a bump for every Nexus block on the route - but no coin is worth a life, so loot guarded by an enemy or hanging over a pit is left behind. And it FIGHTS THE BOSSES by their own mechanics: it camps the arena perch and drops on Brambleback only when he wilts, throws a shell into Voltclaw's overcharge to short him out, baits Galehawk into the mast, stays on the brass grates while the Forgemaster burns, and against King Gear it lives by the core - gold takes shells only, flared takes stomps, dark takes nothing, and nobody stands on the floor when the Core Slam falls. If a pit is honestly too wide and there is no ride, AUTO stops at the edge instead of walking off - and waiting patiently never costs it an attempt.",
        "H:UPDATES COLD-BOOT",
        "B:Every update is a cold boot: a new version always opens on the loading screen and waits for your START tap. Only the 'where was I standing' snapshot is discarded - levels, stars, coins, gear and shards are never touched. On the same version there is no load screen: your home stays exactly where you left it.",
        "H:IT IS ALSO YOUR HOME SCREEN",
        "B:SET AS HOME on the map makes Mata Bros your launcher. The favourite dock, the MAIL signpost (your notifications), the calendar and weather boards, quick toggles and the widget billboard all live inside the world. Notification text only ever appears inside the MAIL panel - never on the start screen.",
        "B:NOTIFICATION HONESTY: the game reads your notification text only to show it in the MAIL panel, on this phone. The latest 15 live in memory only; all the game keeps is a count per app, stored on the device. Nothing about your notifications is ever sent anywhere.",
        "H:LEAVING MATA BROS",
        "B:You can stop being the home screen at any time: open the phone's Settings, then Apps, then Default apps, then Home app, and choose another launcher. Nothing breaks - your levels, stars, coins, gear, shards and custom builds all stay saved for when you come back.",
        "B:Uninstalling is clean too: Android removes the game and its saved data, and nothing else on your phone is touched. You never need to uninstall just to get your old home screen back - switching the default Home app is enough.",
    };
    static final String HELP_BOSS_INTRO =
        "Every boss wears a glowing core, and the core speaks one language. GOLD: shells only - stomping a gold core hurts YOU. FLARED, bright and open: shells AND stomps - that is the window. DARK: nothing hurts it, do not waste the attempt. Boss arenas checkpoint at the gate: die, and you restart at the arena door with full hearts while the boss resets. Sub-boss arenas are stingier than King Gear: a Heart Capsule appears only after your third death, and never a Power Berry.";
    static final String[] HELP_BOSS_LEVEL = {   // by BOSS_* index: 0 KG, 1 BRAMBLE, 2 VOLT, 3 GALE, 4 FORGE
        "LEVEL 20 - FINAL STAR GATE - 9 HP, THREE PHASES",
        "LEVEL 4 - PLAINS GATEHOUSE - 5 HP",
        "LEVEL 8 - CRYSTAL CAPACITOR - 6 HP",
        "LEVEL 12 - AURORA AIRSHIP DECK - 6 HP",
        "LEVEL 16 - THE GREAT FLYWHEEL - 7 HP",
    };
    static final String[] HELP_BOSS_SIG = {
        "Everything, escalating. Phase 1, RUSTY KING: charges and shells. Phase 2, OVERDRIVE: the double charge, gear tosses and air saws join. Phase 3, MELTDOWN: floor vents, a minion, and the Core Slam - he hangs flared in the air, slams down, shockwaves roll both ways, and his core sits exposed.",
        "Growing vines. Cracks split the arena floor, sprout a warning, then a thorn column three and a half cells high stands for three seconds. Where you stand is a decision, all fight long.",
        "Darkness and overcharge. The arena is lit only around you - and around him. On a timer he swells with charge for four seconds; what you do during those four seconds decides the fight.",
        "Wind. Gusts blow across the deck on a rhythm, streamers warning a second before each one. Everyone slides - except a guarding Gearbeard, and anyone standing in the mast's lee.",
        "The flare cycle. A heat gauge fills under his health bar; when it pulses red, the whole floor flames for a moment - except the two brass grates, the perches, and the air. The cycle shortens as he weakens: 12 seconds, then 11, then 10.",
    };
    static final String[] HELP_BOSS_WATCH = {
        "The telegraphs. One mark means one charge. Two marks mean the DOUBLE CHARGE - and the first wall is only a scrape: sparks, no stun. Do not spend your shell on the scrape.",
        "His charge, and the floor. A crack under your feet is a vine deciding to exist - move, or be somewhere the thorns are not.",
        "The swelling core, and his shard tosses, which arc at where you were standing when he threw. Keep moving; keep a shell in reach.",
        "His dive. His shadow on the deck is the tell - it shows exactly where the dive lands. Watch the shadow, not the bird.",
        "The heat gauge more than the boss. When it pulses red you have a breath to be on a grate, a perch, or in the air. His gear tosses start in phase 2, on their own rhythm.",
    };
    static final String[] HELP_BOSS_PUNISH = {
        "Stuns and the EXPOSED window after each Core Slam, played by the core language: shell the gold, stomp the flared, wait out the dark. The cracked deck mid-arena hides a reserve shell - a ground pound opens it.",
        "Bait the charge into a wall. Stunned, his heart-flower blooms wide and FLARED - and every vine in the arena wilts with him. Every second stun, he seed-hops a Walker loose: free shell practice.",
        "Shell him MID-CHARGE: the backfire stuns him FLARED for a long window, and earning it costs no damage at all. Let the charge finish instead and he discharges shockwaves along the floor - jump them, and take the smaller openings.",
        "Bait the dive ACROSS THE MAST: if the dive clips it, he crashes to the deck, FLARED and stunned. Every third cycle he lands to taunt with a GOLD core - shells only, but he is standing still for them.",
        "His stuns, by the core language - and fight the clock, not just the boss: plan your shell trips around the flare timer, and let the grates carry the dangerous seconds.",
    };
    static final String[] HELP_BOSS_DROP = {
        "THE FLAG ITSELF - AND ZONE 5'S NOOK SHARD RIDES HIS SKY BRIDGE",
        "DROPS THE MAGNET COIL - NOOK SHARD ON THE ARENA'S RIGHT PERCH",
        "DROPS THE AEGIS PLATING - NOOK SHARD ON THE ARENA'S RIGHT PERCH",
        "DROPS THE DRIFT FEATHER - NOOK SHARD ON THE ARENA'S RIGHT PERCH",
        "DROPS THE FURNACE CHARM - NOOK SHARD ON THE ARENA'S RIGHT PERCH",
    };
    static final int[] HELP_BOSS_ORDER = {1, 2, 3, 4, 0};   // list order: the four sub-bosses, then the king
    /** The boss a finale level hosts, as a BOSS_* index, or -1. */
    static int helpFinaleBoss(int idx) {
        switch (idx) {
            case 3: return BOSS_BRAMBLE;
            case 7: return BOSS_VOLT;
            case 11: return BOSS_GALE;
            case 15: return BOSS_FORGE;
            case 19: return BOSS_KG;
            default: return -1;
        }
    }
    // ---- LEVEL HINTS: the gentle tier (a nudge, no outright spoilers) ----
    static final String[] HELP_HINT = {
        "A gentle meadow. Floating plaques teach as you go - running, jumping, stomping, shells - and each one retires the moment you have done the thing.",
        "Brick hills with spring aids and a first sky route. And something in this level opens. Look for a door near the start.",
        "A long, flat turtle playground - the shell-arts classroom. Practice here. And look up now and then: this level's sky pays.",
        "The gatehouse at the end of the plains is occupied. Mind the floor in there - and bring shells.",
        "The first cavern. Time the fire vents, ride the ferries - or bring the one hero the vents cannot burn.",
        "A chasm at the heart of this level laughs at jumping. Exactly one hero crosses it - and something useful waits on the far side.",
        "Charger country: conveyor rides, spring chains, and flat ground that belongs to chargers. Somewhere dark in this level there is a door, and behind it, a bigger heart.",
        "The sneaky line is up high. And the keeper of this place fights in the dark - bring light if you have found any.",
        "A wall the height of the sky, with a pit behind it. One hero treats walls as floors.",
        "Ferries over long pits and a high sky route above them. This level's secret is indoors.",
        "Winged flocks and spring chains. Two tubes hide in this level - one skips a pit, the other leaves the zone entirely.",
        "The deck is cracked, the wind is rude, and something nests at the end of this level. Anchor yourself.",
        "Vent fields and hot conveyor lines. Metal feet recommended.",
        "Vertical movers, stacked tiers, spring shortcuts - and a door whose room fights back in waves.",
        "A chasm with nothing underneath it. Here, speed is the bridge.",
        "Gear-bot patrols and conveyor loops - and at the end, a floor that keeps time with a furnace.",
        "A ledge floats nine cells high over a wide pit. It was built for exactly one pair of legs.",
        "The gauntlet: every aid type, dense patrols, no free rides. The best room in the game is hidden in this one.",
        "The hardest road: wide pits, saws, chargers, thin tiers. One hidden tube skips the worst stretch of it.",
        "A gauntlet run, then the Tyrant. Everything you have earned was for this. His arena plays by its own checkpoint rules - learn them from the boss card.",
    };
    // ---- LEVEL HINTS: the TELL ME tier (walkthrough-grade) ----
    static final String[] HELP_TELL = {
        "Three small pits, your first turtles and your first power-up, one coin tier up high. No door, no vault and no shard hide in Level 1 - it is the classroom. Clear it once and the teaching plaques retire for good.",
        "The door stands near the start of the level. Stand in front of it and press UP: the CLIMB VAULT room - a platform staircase over a spike bed. The chest at the top holds the SPRING SOLES (+6% jump, forever), and a shard rides the room's mid-tier.\nThe level's own cloud vault hides a second shard: find the spring under the arc of three coins and climb. Springs and the bridge aid cross the wide pits on the main road.",
        "Stomp, kick, carry: this flat arena is shell practice, and Gearbeard's guard makes it safe practice. The cloud vault above hides a shard AND the chest with the GLOW LANTERN - take it before Level 8.\nUnder the shell arena's back tier, a cracked floor panel hides warp tube W0. Pound it open as Gearbeard: the tube leads to Level 11, once Level 11 is unlocked.",
        "Mixed aids, the game's first saw, and a charger patrol on the tiers. Past the final pit, the arena gate slams: BRAMBLEBACK, 5 HP. Thorn vines sprout from floor cracks on a timer and wilt while he is stunned. Bait his charge into a wall and punish the flared bloom.\nHe drops the MAGNET COIL. The arena's right perch holds Zone 1's nook shard. Dying inside the arena restarts you at its door, full hearts, boss reset.",
        "Leo is vent-proof, so the vent fields are a stroll for him and a timing game for everyone else. Ferries and a mover aid span the pits. A warp-tube pair planted here skips the ferry pit entirely.\nThe cloud vault (this zone's first) hides a shard up the three-coin arc.",
        "The 26-wide hover gap needs LEO's hover jets - it is the one gate in the game the map itself calls single-hero: double jumps reach about 17, dashes about 22, the gap is 26.\nPast the gate, the far landing holds warp tube W1, the link to Level 15 - sealed until Level 15 is unlocked. No shard hides in Level 6; the zone's shards are in 5, 7 and 8.",
        "Chargers own the flats - shell one mid-dash for style and safety. Conveyor rides and spring chains do the vertical work.\nThe door room is the DARK GAUNTLET: it is genuinely dark, vents light the way, and the Glow Lantern doubles your light circle. The far chest holds the HEART TANK - every run starts at 4 hearts from then on. A shard waits inside the room, and the cloud vault above the level hides another.",
        "Saw runs patrol the low road; a spring-fed sky route runs above them and is the sneaky line. At the end, the arena is DARK: VOLTCLAW, 6 HP. Shell him while his core swells with charge and the backfire stuns him; let the charge finish and you jump discharge shockwaves instead.\nHe drops the AEGIS PLATING. The nook shard sits on the arena's right perch. Bring the Glow Lantern from Level 3's vault - it is the difference between a duel and a fumble.",
        "NOVA's climb shaft is 15 cells high: press into the wall and climb, then walk the roof across the 18-wide pit. A double jump tops out near 11.6 high - the gate is doing its job.\nA warp tube (W2) sits on the shaft's roof platform; it lands inside Level 18's door room and stays sealed until Level 18 unlocks. The cloud vault hides a shard.",
        "Mover ferries cross the long pits; the high sky route is slower but safer and richer.\nThe door room is a SHELL PUZZLE - think before you kick, because the room's chests pay a shard and a 30-coin stash, and the puzzle is the price.",
        "Winged flocks, spring chains and double-tier platforms. An in-level tube pair skips the spring-aid pit.\nHigh in the cloud vault floats the far end of tube W0 from Level 3, next to the vault's shard - ride it home, or just take the shard and walk.",
        "GEARBEARD pounds the cracked deck through to the lower route, then springs back out. At the end: GALEHAWK, 6 HP, in a wind that shoves everyone except a guarding Gearbeard. Bait his dive across the deck mast - clipping it crashes him, flared and stunned.\nHe drops the DRIFT FEATHER. The nook shard sits on the arena's right perch.",
        "Leo walks the vent fields unburned; everyone else times the bursts. Saws patrol the hot conveyor lines - ride with the belt's direction in mind.\nThe cloud vault hides a shard up the coin arc.",
        "Vertical movers and stacked tiers, with spring shortcuts that skip whole climbs.\nThe door room is an ENEMY ARENA, two waves: clear them and its chests spawn - a shard and a Star Spark. Until you take the chest, the arena re-arms on every run.",
        "VEX's dash chasm is 19 wide with nothing to land on: press B with no shell in reach and fly it. Leo's hover can also cross - the intro card still asks for Vex, and the dash is the honest line.\nThe far landing past the gate holds tube W1, the link back to Level 6. The cloud vault hides a shard.",
        "Gear-bot patrols (stomp them only while they move), conveyor loops, hard mixed pits. At the end: THE FORGEMASTER, 7 HP. Watch the heat gauge under his health bar - when it pulses red, be standing on a brass grate, a perch, or in the air.\nHe drops the FURNACE CHARM. The nook shard sits on the arena's right perch.",
        "NANDO's gate: the landing plat floats 9 high across a 23-wide pit. The dash covers about 22.3 and stays level - only the double jump's arc gets up there.\nThe cloud vault hides a shard, and like every vault, plain springs and jumps reach it: vaults never ask for a specific hero.",
        "Every aid type, dense patrols, no free rides - then the best room in the game. The door opens an ENEMY ARENA of three waves; clearing it pays the SECOND-STAR ANCHOR (one free pit rescue per run) plus a shard.\nTube W2 from Level 9 lands inside this room, if you have found it.",
        "Wide pits, saws, chargers and thin tiers - the hardest road in the game. An in-level tube pair skips the mid-tier gauntlet.\nThe cloud vault hides Zone 5's last vault shard. Leo's hover earns its keep on the wide pits.",
        "The gauntlet first, then the gate slams on KING GEAR: 9 HP, three phases. One telegraph mark means one charge; two marks mean the double charge, and only the SECOND wall stuns - the first is a scrape. Shell the gold core, stomp the flared one, wait out the dark. In Meltdown, jump the Core Slam's shockwaves and punish the EXPOSED core.\nThe cracked deck mid-arena hides a reserve shell - pound it open. Zone 5's nook shard rides his sky bridge. Die in the arena and you restart at its door: a Heart Capsule appears after your second death, a Power Berry after your third. Your Furnace Charm answers his phase-3 vents; the Anchor is banned in his arena - the fight is honest.",
    };

    // ---- HELP HUB logic: wrapped-line text views + kit row lists ----
    static class HLine { String t; float sz; int col; float dy; HLine(String t, float sz, int col, float dy) { this.t = t; this.sz = sz; this.col = col; this.dy = dy; } }
    final ArrayList<HLine> helpLines = new ArrayList<>();
    int helpBuiltKey = Integer.MIN_VALUE;
    float helpLinesH = 0f;
    int helpKey() { return (helpSection + 2) * 100000 + (helpLevel + 2) * 1000 + (helpBoss + 2) * 10 + (helpTell ? 1 : 0) + (artDegraded ? 5000000 : 0); }   // v2.2: the ABOUT build lines depend on the art state
    void helpPara(char kind, String text) {
        float sz; int col; float gap;
        switch (kind) {
            case 'H': sz = C * 1.30f; col = 0xFFFFD23F; gap = C * 0.55f; break;
            case 'G': sz = C * 1.08f; col = 0xFFFFD23F; gap = C * 0.30f; break;
            case 'D': sz = C * 0.96f; col = th().panelDim; gap = C * 0.30f; break;
            default:  sz = C * 1.08f; col = th().panelText; gap = C * 0.30f; break;
        }
        if (kind == 'H' && !helpLines.isEmpty()) helpLines.add(new HLine("", sz, col, C * 0.85f));
        tp.setTextSize(sz);
        float maxW = W * 0.90f - C * 3.4f;
        String cur = "";
        for (String w : text.split(" ")) {
            String tryS = cur.isEmpty() ? w : cur + " " + w;
            if (!cur.isEmpty() && tp.measureText(tryS) > maxW) { helpLines.add(new HLine(cur, sz, col, sz * 1.42f)); cur = w; }
            else cur = tryS;
        }
        if (!cur.isEmpty()) helpLines.add(new HLine(cur, sz, col, sz * 1.42f));
        if (!helpLines.isEmpty()) { HLine l = helpLines.get(helpLines.size() - 1); l.dy += gap + sz * 0.30f; }
    }
    void helpParas(String[] arr) { for (String s : arr) helpPara(s.charAt(0), s.substring(2)); }
    void helpBuild() {
        int key = helpKey();
        if (key == helpBuiltKey) return;
        helpBuiltKey = key;
        helpLines.clear(); helpLinesH = 0f;
        if (helpSection == 0) {
            helpParas(HELP_ABOUT);
            // v2.2: the build identifies itself — version + the honest
            // art state from the deferred init (MUST-2).
            helpPara('H', "THIS BUILD");
            helpPara('G', "VERSION " + BUILD_VERSION.toUpperCase(Locale.US) + " - FRIENDS & FAMILY BETA, FOR DEBUG TESTING");
            helpPara('D', artDegraded ? "ART: REDUCED - LOW MEMORY. SOME ART COULD NOT LOAD ON THIS PHONE; PLACEHOLDERS STAND IN AND THE GAME PLAYS THE SAME." : "ART: FULL - EVERY SPRITE LOADED.");
        }
        else if (helpSection == 1) helpParas(HELP_CONTROLS);
        else if (helpSection == 2) helpParas(HELP_HEROES);
        else if (helpSection == 3) helpParas(HELP_GEAR);
        else if (helpSection == 6) helpParas(HELP_SYSTEMS);
        else if (helpSection == 5 && helpBoss < 0) helpPara('B', HELP_BOSS_INTRO);
        else if (helpSection == 5) {
            int b = helpBoss;
            helpPara('H', BOSS_NAME[b] + " - " + BOSS_SUB[b]);
            helpPara('D', HELP_BOSS_LEVEL[b]);
            helpPara('H', "THE SIGNATURE");
            helpPara('B', HELP_BOSS_SIG[b]);
            helpPara('H', "WATCH FOR");
            helpPara('B', HELP_BOSS_WATCH[b]);
            helpPara('H', "PUNISH IT");
            helpPara('B', HELP_BOSS_PUNISH[b]);
            helpPara('H', "WHAT IT DROPS");
            helpPara('G', HELP_BOSS_DROP[b]);
        } else if (helpSection == 4 && helpLevel >= 0) {
            int i = helpLevel;
            helpPara('H', "WORLD " + (i / 4 + 1) + "-" + (i % 4 + 1) + " - " + LEVELS[i].name.toUpperCase(Locale.US));
            helpPara('D', LEVELS[i].zone + " - DESIGNED FOR " + CAST_NAMES[designChar(i)]
                    + (LV_REQ[i] >= 0 ? " - NEEDS " + CAST_NAMES[LV_REQ[i]] : ""));
            helpPara('H', "THE NUDGE");
            helpPara('B', HELP_HINT[i]);
            if (helpTell) {
                helpPara('H', "THE WHOLE STORY");
                for (String para : HELP_TELL[i].split("\n")) helpPara('B', para);
                if (helpFinaleBoss(i) >= 0)
                    helpPara('D', "This level's boss has its own card - the BOSS button below jumps straight to it.");
            } else {
                helpPara('D', "That is the gentle version. The full walkthrough - gates, doors, vaults, shards, boss plan - waits behind TELL ME. Secrets stay earned.");
            }
        }
        float h = 0f; for (HLine l : helpLines) h += l.dy;
        helpLinesH = h;
    }
    String helpSay() {
        if (helpSection < 0) return CAST_NAMES[selChar] + " HERE - WHAT DO YOU NEED?";
        if (helpSection == 4 && helpLevel >= 0) return "WORLD " + (helpLevel / 4 + 1) + "-" + (helpLevel % 4 + 1) + " - " + LEVELS[helpLevel].name.toUpperCase(Locale.US);
        if (helpSection == 5 && helpBoss >= 0) return BOSS_NAME[helpBoss] + " - " + BOSS_SUB[helpBoss];
        return HELP_SAY[helpSection];
    }
    String helpSub() {
        if (helpSection < 0) return "EVERYTHING IN ONE PLACE";
        if (helpSection == 4 && helpLevel >= 0)
            return LEVELS[helpLevel].zone + " - DESIGNED FOR " + CAST_NAMES[designChar(helpLevel)]
                    + (LV_REQ[helpLevel] >= 0 ? " - NEEDS " + CAST_NAMES[LV_REQ[helpLevel]] : "");
        if (helpSection == 5 && helpBoss >= 0) return HELP_BOSS_LEVEL[helpBoss];
        return HELP_SEC_SUB[helpSection];
    }
    void openHelp() {
        helpOpen = true; helpSection = -1; helpLevel = -1; helpBoss = -1;
        helpTell = false; helpScroll = 0f; helpScrollVel = 0f;
        sfx(Snd.TAP); buzzMenu();
    }
    void closeHelp() {
        helpOpen = false; helpSection = -1; helpLevel = -1; helpBoss = -1; helpTell = false;
        sfx(Snd.TAP); buzzMenu();
    }
    void helpBack() {
        if (helpLevel >= 0) { helpLevel = -1; helpTell = false; }
        else if (helpBoss >= 0) { helpBoss = -1; }
        else helpSection = -1;
        helpScroll = 0f; helpScrollVel = 0f;
        sfx(Snd.TAP); buzzMenu();
    }
    void helpAction() {
        if (!helpTell) { helpTell = true; helpScroll = 0f; helpScrollVel = 0f; }
        else {
            int b = helpFinaleBoss(helpLevel);
            if (b < 0) return;
            helpSection = 5; helpBoss = b; helpLevel = -1; helpTell = false;
            helpScroll = 0f; helpScrollVel = 0f;
        }
        sfx(Snd.TAP); buzzMenu();
    }
    void drawHelp(Canvas cv) {
        ensureHelpRects();
        helpBuild();
        rectPx(cv, 0, 0, W, H, 0xC2000000);
        float px = W * 0.05f, pw = W * 0.90f, py = H * 0.055f, ph = H * 0.87f;
        drawPanelFrame(cv, px, py, pw, ph, helpSection < 0 ? "HELP & ABOUT" : HELP_SEC[helpSection]);
        pixelButton(cv, btnHelpClose, px + pw - C * 5.6f, py + C * 1.0f, C * 4.4f, C * 3.6f, "X", th().btnWarn, 0xFFFFFFFF);
        // mascot band: the current hero's portrait + the word
        float bandBot = py + C * 6.8f;
        if (castPortrait[selChar] != null) drawBmp(cv, castPortrait[selChar], (px + C * 3.8f) / C, bandBot / C - 0.3f, 5.0f, false);
        else drawCharFigure(cv, selChar, (px + C * 3.8f) / C, bandBot / C - 0.3f, 5.0f, true);
        String say = helpSay();
        tp.setTextSize(C * 1.18f);
        while (tp.measureText(say) > pw - C * 12.5f && say.length() > 4) say = say.substring(0, say.length() - 1);
        textPx(cv, say, px + C * 7.0f, py + C * 3.7f, C * 1.18f, th().panelText, Paint.Align.LEFT);
        String sub = helpSub();
        tp.setTextSize(C * 0.95f);
        while (tp.measureText(sub) > pw - C * 12.5f && sub.length() > 4) sub = sub.substring(0, sub.length() - 1);
        textPx(cv, sub, px + C * 7.0f, py + C * 5.5f, C * 0.95f, th().panelDim, Paint.Align.LEFT);
        float listTop = bandBot + C * 0.4f;
        float listBot = py + ph - (helpSection >= 0 ? C * 6.4f : C * 1.2f);
        cv.save();
        cv.clipRect(px, listTop, px + pw, listBot);
        if (helpSection < 0) drawHelpRows(cv, px, pw, listTop, listBot, 0);
        else if (helpSection == 4 && helpLevel < 0) drawHelpRows(cv, px, pw, listTop, listBot, 1);
        else if (helpSection == 5 && helpBoss < 0) {
            drawHelpLines(cv, px, pw, listTop, listBot, 0f);
            drawHelpRows(cv, px, pw, listTop, listBot, 2);
        } else drawHelpLines(cv, px, pw, listTop, listBot, 0f);
        cv.restore();
        if (helpSection >= 0) {
            float by = py + ph - C * 5.5f;
            boolean card = helpSection == 4 && helpLevel >= 0;
            float backW = card ? pw * 0.30f : pw - C * 1.6f;
            pixelButton(cv, btnHelpBack, px + C * 0.8f, by, backW, C * 4.0f, "< BACK", th().pill, 0xFFFFFFFF);
            btnHelpAct.set(0, 0, 0, 0);
            if (card && !helpTell)
                pixelButton(cv, btnHelpAct, px + C * 1.6f + backW, by, px + pw - C * 0.8f - (px + C * 1.6f + backW), C * 4.0f, "TELL ME - FULL HINT", 0xFFFFD23F, 0xFF20180A);
            else if (card && helpFinaleBoss(helpLevel) >= 0)
                pixelButton(cv, btnHelpAct, px + C * 1.6f + backW, by, px + pw - C * 0.8f - (px + C * 1.6f + backW), C * 4.0f, "BOSS CARD >", 0xFFFF9F1C, 0xFF20180A);
        }
    }
    /** The wrapped-text views, scrolled. yOff shifts content below intro
     *  text (the BOSSES list). Returns nothing; clamps helpScroll. */
    void drawHelpLines(Canvas cv, float px, float pw, float listTop, float listBot, float yOff) {
        float totalH = helpLinesH + yOff;
        if (helpScroll > totalH - (listBot - listTop)) helpScroll = Math.max(0, totalH - (listBot - listTop));
        float y = listTop + yOff - helpScroll;
        for (HLine l : helpLines) {
            if (l.t.length() > 0 && y + l.dy > listTop && y < listBot)
                textPx(cv, l.t, px + C * 1.7f, y + l.sz * 1.05f, l.sz, l.col, Paint.Align.LEFT);
            y += l.dy;
        }
    }
    /** Row lists: kind 0 = section index, 1 = the 20 levels, 2 = the 5
     *  bosses (drawn below the BOSSES intro text). Rects are recorded
     *  for touchHelp; off-screen rows get empty rects. */
    void drawHelpRows(Canvas cv, float px, float pw, float listTop, float listBot, int kind) {
        float rowH = kind == 1 ? C * 5.2f : C * 6.4f, gap = C * 0.55f;
        int n = kind == 0 ? 7 : kind == 1 ? 20 : 5;
        float yOff = kind == 2 ? helpLinesH + C * 1.2f : 0f;
        float totalH = yOff + n * (rowH + gap);
        if (helpScroll > totalH - (listBot - listTop)) helpScroll = Math.max(0, totalH - (listBot - listTop));
        for (int i = 0; i < 24; i++) { helpRowRects[i].set(0, 0, 0, 0); helpRowIdx[i] = -1; }
        for (int i = 0; i < n; i++) {
            float ry = listTop + yOff + i * (rowH + gap) - helpScroll;
            if (ry + rowH < listTop || ry > listBot) continue;
            RectF r = helpRowRects[i];
            r.set(px + C * 1.2f, ry, px + pw - C * 1.2f, ry + rowH);
            helpRowIdx[i] = kind == 2 ? HELP_BOSS_ORDER[i] : i;
            rectPx(cv, r.left, r.top, r.width(), r.height(), withAlpha(th().panelDim, 26));
            rectPx(cv, r.left, r.top, r.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);
            if (kind == 0) {
                textPx(cv, HELP_SEC[i], r.left + C * 1.4f, r.top + C * 2.9f, C * 1.35f, th().panelText, Paint.Align.LEFT);
                textPx(cv, HELP_SEC_SUB[i], r.left + C * 1.4f, r.top + C * 5.1f, C * 0.92f, th().panelDim, Paint.Align.LEFT);
                textPx(cv, ">", r.right - C * 1.6f, r.top + C * 3.6f, C * 1.6f, th().accent, Paint.Align.CENTER);
            } else if (kind == 1) {
                rectPx(cv, r.left + C * 0.7f, r.top + C * 0.9f, C * 5.6f, C * 3.4f, i < unlocked ? 0xFF2FA84F : 0xFF5A6272);
                textPx(cv, (i / 4 + 1) + "-" + (i % 4 + 1), r.left + C * 3.5f, r.top + C * 3.3f, C * 1.25f, 0xFFFFFFFF, Paint.Align.CENTER);
                textPx(cv, LEVELS[i].name.toUpperCase(Locale.US), r.left + C * 7.2f, r.top + C * 2.5f, C * 1.12f, th().panelText, Paint.Align.LEFT);
                String meta = CAST_NAMES[designChar(i)] + (LV_REQ[i] >= 0 ? " - NEEDS " + CAST_NAMES[LV_REQ[i]] : "")
                        + (helpFinaleBoss(i) >= 0 ? " - BOSS" : "");
                textPx(cv, meta, r.left + C * 7.2f, r.top + C * 4.3f, C * 0.88f, th().panelDim, Paint.Align.LEFT);
            } else {
                int b = HELP_BOSS_ORDER[i];
                textPx(cv, BOSS_NAME[b], r.left + C * 1.4f, r.top + C * 2.9f, C * 1.35f, th().panelText, Paint.Align.LEFT);
                textPx(cv, BOSS_SUB[b] + " - " + HELP_BOSS_LEVEL[b], r.left + C * 1.4f, r.top + C * 5.1f, C * 0.92f, th().panelDim, Paint.Align.LEFT);
                textPx(cv, ">", r.right - C * 1.6f, r.top + C * 3.6f, C * 1.6f, th().accent, Paint.Align.CENTER);
            }
        }
    }
    boolean touchHelp(MotionEvent e, int act) {
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) { helpDownY = y; helpDragged = false; return true; }
        if (act == MotionEvent.ACTION_MOVE) {
            float dy = helpDownY - y;
            if (Math.abs(dy) > 2) helpDragged = true;
            helpScroll += dy; helpScrollVel = Math.max(-C * 2.2f, Math.min(C * 2.2f, dy));
            helpDownY = y;
            if (helpScroll < 0) helpScroll = 0;
            return true;
        }
        if (act == MotionEvent.ACTION_UP) {
            if (!helpDragged) {
                if (btnHelpClose.contains(x, y)) { closeHelp(); return true; }
                if (helpSection >= 0 && btnHelpBack.contains(x, y)) { helpBack(); return true; }
                if (btnHelpAct.width() > 0 && btnHelpAct.contains(x, y)) { helpAction(); return true; }
                int kind = helpSection < 0 ? 0 : helpSection == 4 && helpLevel < 0 ? 1 : helpSection == 5 && helpBoss < 0 ? 2 : -1;
                if (kind >= 0) {
                    ensureHelpRects();
                    for (int i = 0; i < 24; i++) {
                        if (helpRowIdx[i] < 0 || !helpRowRects[i].contains(x, y)) continue;
                        int v = helpRowIdx[i];
                        if (kind == 0) { helpSection = v; }
                        else if (kind == 1) { helpLevel = v; helpTell = false; }
                        else { helpBoss = v; }
                        helpScroll = 0f; helpScrollVel = 0f;
                        sfx(Snd.TAP); buzzMenu();
                        return true;
                    }
                }
            }
            return true;
        }
        return true;
    }

    /** v0.8 signposts: MAIL (unread count -> notifications panel) and NEXT
     *  (the next calendar event -> permission / toast). Wooden boards on
     *  posts along the bottom of the map, above the dock bar.
     *  v0.95 adds the WEATHER board on its own row above them. */
    void drawSignposts(Canvas cv) {
        wxTick();   // v0.95: refresh in the background when the cache is stale (throttled inside)
        float y = H - C * 15.0f, h = C * 3.6f;
        // ---- WEATHER board (v0.95, centred on the row above) ----
        float wy = H - C * 19.9f;
        btnWxSign.set(W * 0.20f, wy, W * 0.80f, wy + h);
        drawSignBoard(cv, btnWxSign, 0xFF1D6E5A);
        textPx(cv, "WEATHER", btnWxSign.left + C * 1.2f, wy + C * 2.3f, C * 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        if (wxCode >= 0) drawWxIcon(cv, btnWxSign.left + C * 6.6f, wy + C * 0.55f, wxCond(wxCode));
        String wt = wxText();
        tp.setTextSize(C * 1.1f);
        while (tp.measureText(wt) > btnWxSign.width() - C * 10.4f && wt.length() > 4)
            wt = wt.substring(0, wt.length() - 1);
        textPx(cv, wt, btnWxSign.left + C * 9.6f, wy + C * 2.3f, C * 1.1f, 0xFFFFFFFF, Paint.Align.LEFT);
        // ---- MAIL board (left) ----
        btnMail.set(W * 0.02f, y, W * 0.49f, y + h);
        drawSignBoard(cv, btnMail, 0xFF14456B);
        textPx(cv, "MAIL", btnMail.left + C * 1.2f, y + C * 2.3f, C * 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        int tot = notifTotal();
        String mt = !notifEnabled() ? "TAP TO SET UP" : (tot == 0 ? "ALL READ" : tot + " UNREAD");
        textPx(cv, mt, btnMail.left + C * 4.6f, y + C * 2.3f, C * 1.25f, 0xFFFFFFFF, Paint.Align.LEFT);
        if (tot > 0) drawBadge(cv, btnMail.right - C * 0.9f, y + C * 0.7f, tot);
        // ---- NEXT EVENT board (right) ----
        btnCalSign.set(W * 0.51f, y, W * 0.98f, y + h);
        drawSignBoard(cv, btnCalSign, 0xFF5B3E99);
        textPx(cv, "NEXT", btnCalSign.left + C * 1.2f, y + C * 2.3f, C * 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        String ct = !calGranted() ? "TAP TO ENABLE" : calNext();
        if (ct == null) ct = calGranted() ? "NOTHING SOON" : "TAP TO ENABLE";
        tp.setTextSize(C * 1.1f);
        while (tp.measureText(ct) > btnCalSign.width() - C * 5.2f && ct.length() > 4)
            ct = ct.substring(0, ct.length() - 1);
        textPx(cv, ct, btnCalSign.left + C * 4.6f, y + C * 2.3f, C * 1.1f, 0xFFFFFFFF, Paint.Align.LEFT);
    }
    void drawSignBoard(Canvas cv, RectF r, int boardCol) {
        // posts
        rectPx(cv, r.left + r.width() * 0.18f, r.bottom - 2, C * 0.5f, C * 1.1f, 0xFF6B4226);
        rectPx(cv, r.right - r.width() * 0.18f - C * 0.5f, r.bottom - 2, C * 0.5f, C * 1.1f, 0xFF6B4226);
        // board with a lighter top edge + themed trim
        rectPx(cv, r.left + 3, r.top + 3, r.width(), r.height(), 0xFF101018);
        rectPx(cv, r.left, r.top, r.width(), r.height(), boardCol);
        rectPx(cv, r.left, r.top, r.width(), 4, 0x55FFFFFF);
        rectPx(cv, r.left, r.top, 5, r.height(), th().accent2);
    }

    // ================= SPRITES =================
    // v0.97 CLEANUP: the v0.9 code-drawn hero string maps (HERO_TOP /
    // BOLT_TOP / NOVA_TOP / GEAR_TOP / VEX_TOP + legs), charPal, heroPal,
    // drawCharSprite, drawCharHero and drawHeroCode are ALL DELETED — the
    // rendered cast (heroBmp / castPortrait) is the only hero art now, and
    // the decode-failure fallback is a plain placeholder block in the
    // hero's colour (drawHeroPlaceholder). Turtle/enemy maps further down
    // are unrelated and still live.
    /** Per-hero placeholder colours (decode-failure fallback only). */
    static final int[] CHAR_PLACE = {0xFF2EC4B6, 0xFF9AA7B8, 0xFFFF9F43, 0xFF1FA08C, 0xFF3A2B52};
    /** Decode-failure fallback: a solid rounded block in the hero's colour
     *  with a darker base band — deliberately NOT a character likeness, so
     *  a missing bitmap can never masquerade as the old code-drawn art. */
    void drawHeroPlaceholder(Canvas cv, int ch, float cxCells, float feetCells, float hCells) {
        int col = (ch >= 0 && ch < 5) ? CHAR_PLACE[ch] : 0xFF888888;
        float wCells = hCells * 0.72f;
        roundRectPx(cv, (cxCells - wCells / 2f) * C, (feetCells - hCells) * C, wCells * C, hCells * C, C * 0.45f, col);
        roundRectPx(cv, (cxCells - wCells / 2f) * C, (feetCells - hCells * 0.20f) * C, wCells * C, hCells * 0.20f * C, C * 0.3f, 0x59000000);
    }
    /** Small standing figure of any cast member (map marker, cards, gate
     *  cues, onboarding). Draws the character's RENDERED idle frame at the
     *  caller's height — Pax goes through the exact same path as the other
     *  four (index 0), which is the structural fix for "Pax looks
     *  different". Decode failure falls back to the placeholder block. */
    void drawCharFigure(Canvas cv, int ch, float cxCells, float feetCells, float hCells, boolean faceRight) {
        Bitmap b = (ch >= 0 && ch < 5) ? heroBmp[ch][0] : null;
        if (b != null) { drawBmp(cv, b, cxCells, feetCells, hCells, !faceRight); return; }
        drawHeroPlaceholder(cv, ch, cxCells, feetCells, hCells);
    }
    final Paint outlinePaint = new Paint();
    static float clampTilt(float deg, float max) { return Math.max(-max, Math.min(max, deg)); }
    /** v1.5: landing-squash strength 0..1 (decays with squashT). */
    float squashK() { return squashT > 0 ? Math.min(1f, squashT / 0.09f) : 0f; }
    /** Hero, legacy frame API (v0.3 visibility hardening): soft glow + drop
     *  shadow + a crisp dark silhouette outline behind the sprite, hurt-blink
     *  that never goes fully invisible, and a spawn ring. Always drawn LAST
     *  in the level (on top). frame: 0 idle, 1 walk1, 3 walk2, 2 jump.
     *  v1.5: this is now a thin delegate over drawHeroPose — static surfaces
     *  (start-screen figure, editor start marker) keep the shipped frames;
     *  in-play drawing goes through drawPlayHero's pose selection. */
    void drawHero(Canvas cv, float cxCells, float feetCells, boolean faceRight, int frame) {
        // v0.96: the selected hero's RENDERED frame. Table slot order is
        // resource order (0 idle, 1 walk1, 2 walk2, 3 jump); the frame
        // param keeps its historic mapping (0 idle, 1 walk1, 3 walk2, 2 jump).
        int slot = frame == 2 ? 3 : frame == 3 ? 2 : frame;
        Bitmap b = heroBmp[heroChar][slot];
        float bob = frame == 0 ? (float) Math.sin(time * 2.2f) * 0.08f : 0f;
        drawHeroPose(cv, cxCells, feetCells - bob, faceRight, b, 4.9f, 0f, 0f, 0f, false);
    }
    /** v1.5: the pose renderer behind drawHero. Adds the animation pass's
     *  three draw-time degrees of freedom, all canvas transforms around the
     *  feet anchor on the existing path (no new allocations): hCells (the
     *  CANVAS height the bitmap scales to — Gearbeard's guard is 3.4, not
     *  4.9), feetDrop (extra cells the canvas bottom sits BELOW the feet
     *  point — Leo's hover, whose flame tips are the bitmap's bottom),
     *  tiltDeg (run lean / air tilt, run + jump/fall poses only), squashK
     *  (landing squash strength), jetsInSprite (Leo's hover art carries
     *  its own flames, so the code jet rects stand down; the meter stays). */
    void drawHeroPose(Canvas cv, float cxCells, float feetCells, boolean faceRight, Bitmap b,
                      float hCells, float feetDrop, float tiltDeg, float squashK, boolean jetsInSprite) {
        // glow so he pops against the busy rendered backgrounds
        p.setColor(0x402EC4B6); p.setStyle(Paint.Style.FILL);
        tmpRf.set((cxCells - 2.6f) * C, (feetCells - 5.4f) * C, (cxCells + 2.6f) * C, (feetCells + 0.4f) * C);   // v0.99 audit: scratch rect (was new RectF x3 per frame)
        cv.drawOval(tmpRf, p);
        // drop shadow
        p.setColor(0x4D000000);
        tmpRf.set((cxCells - 1.7f) * C, (feetCells - 0.35f) * C, (cxCells + 1.7f) * C, (feetCells + 0.25f) * C);
        cv.drawOval(tmpRf, p);
        float fy = feetCells + feetDrop;
        // hurt blink: full alpha <-> ~43% alpha, never invisible
        int alpha = 255;
        if (screen == S_LEVEL && invT > 0) alpha = ((int) (time * 12) % 2 == 0) ? 255 : 110;
        if (b == null) {   // decode-failure fallback ONLY (never the normal path): plain colour block, no character art
            drawHeroPlaceholder(cv, heroChar, cxCells, fy, hCells);
        }
        else {
            // v1.5: lean + landing squash are ONE canvas transform around
            // the feet anchor, wrapped around the existing outline + sprite
            // draws (their own flip transforms nest inside it untouched).
            boolean xf = tiltDeg != 0f || squashK > 0f;
            float cxPx0 = cxCells * C, feetPx0 = feetCells * C;
            if (xf) {
                cv.save();
                cv.translate(cxPx0, feetPx0);
                cv.rotate(tiltDeg);
                if (squashK > 0f) cv.scale(1f + 0.06f * squashK, 1f - 0.12f * squashK);   // WIRING §5.1: Y x0.88, X x1.06 at full strength
                cv.translate(-cxPx0, -feetPx0);
            }
            // dark outline: silhouette stamped at 4 offsets
            outlinePaint.setFilterBitmap(true);
            outlinePaint.setAntiAlias(false);
            outlinePaint.setColorFilter(outlineFilter);   // v0.99 audit: hoisted (was a new PorterDuffColorFilter every frame)
            outlinePaint.setAlpha(alpha);
            float o = C * 0.11f;
            float hPx = hCells * C, wPx = hPx * b.getWidth() / (float) b.getHeight();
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
            drawBmp(cv, b, cxCells, fy, hCells, !faceRight);
            bmpPaint.setAlpha(255);
            if (xf) cv.restore();
        }
        // spawn / respawn flash ring so the eye finds him
        if (screen == S_LEVEL && spawnFxT > 0) {
            float f = 1f - spawnFxT / 0.9f;
            p.setColor(0xFF2EC4B6); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.18f * (1f - f)));
            cv.drawCircle(cxCells * C, (feetCells - 2.4f) * C, (1.5f + f * 4.5f) * C, p);
            p.setStyle(Paint.Style.FILL);
        }
        // v0.96: ability tells, carried over from the old drawCharHero and
        // drawn AFTER the rendered sprite (Vex's dash streaks + the Star
        // Spark aura still live in drawPlayHero, around this call):
        // Bolt's hover jets + meter, Gearbeard's guard shell arc, Nova's
        // climb spark.
        if (screen == S_LEVEL) {
            if (heroChar == CH_BOLT && !hOnGround && jumpHeld && hoverT > 0 && hvy > 0) {
                // v1.5: while the hover SPRITE is up its flames are baked in —
                // the code jet rects stand down (the meter below stays).
                if (!jetsInSprite) for (int i = 0; i < 2; i++) {
                    float fx = cxCells + (i == 0 ? -0.9f : 0.9f);
                    rect(cv, fx - 0.16f, feetCells + 0.1f, 0.32f, 0.8f + (float) Math.random() * 0.5f, 0xFFFF9F1C);
                }
                rect(cv, cxCells - 1.6f, feetCells - 5.6f, 3.2f, 0.42f, 0xFF39424C);
                rect(cv, cxCells - 1.6f, feetCells - 5.6f, 3.2f * Math.max(0f, hoverT / HOVER_MAX), 0.42f, 0xFF37E0C8);
            }
            if (heroChar == CH_GEAR && guardOn()) {
                p.setColor(0xFF1FA08C); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.22f));
                tmpRf.set((cxCells - 2.5f) * C, (feetCells - 5.2f) * C, (cxCells + 2.5f) * C, (feetCells + 0.3f) * C);
                cv.drawArc(tmpRf, 0, 360, false, p);
                p.setStyle(Paint.Style.FILL);
            }
            if (heroChar == CH_NOVA && climbing) {
                rect(cv, cxCells + (hFace ? 1.9f : -2.2f), feetCells - 5.4f, 0.3f, 0.9f, 0xFFFFD23F);
            }
        }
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
        tmpRf.set(xCells * C, (surfY - 0.3f) * C, (xCells + 4.6f) * C, (surfY + 0.25f) * C);   // v0.99 audit: scratch rect
        cv.drawOval(tmpRf, p);
        if (state == 1 || state == 2) {
            float bounce = state == 2 ? Math.abs((float) Math.sin(time * 18)) * 0.2f : 0f;
            if (state == 2) {
                float hPx = 3.1f * C, wPx = hPx * shellBmp.getWidth() / (float) shellBmp.getHeight();
                float rot = (time * 320f * dir) % 360f;
                cv.save();
                cv.translate(cx * C, (surfY - 1.55f - bounce) * C);
                cv.rotate(rot);
                bmpSrc.set(0, 0, shellBmp.getWidth(), shellBmp.getHeight());
                bmpDst.set(-wPx / 2f, -hPx / 2f, wPx / 2f, hPx / 2f);
                cv.drawBitmap(shellBmp, bmpSrc, bmpDst, bmpPaint);
                cv.restore();
                // v0.6 polish: a glint rides the rim of the spinning shell
                double ra = Math.toRadians(rot);
                float gx = cx + (float) Math.cos(ra) * 1.35f, gy = surfY - 1.55f - bounce + (float) Math.sin(ra) * 1.35f;
                rect(cv, gx - 0.09f, gy - 0.42f, 0.18f, 0.84f, 0xFFFFFFFF);
                rect(cv, gx - 0.42f, gy - 0.09f, 0.84f, 0.18f, 0xFFFFFFFF);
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
        // v0.6 polish: walkers bob with their stride (bitmap path already does)
        float bobPx = state == 0 ? (float) Math.sin(legPh * 2f) * 0.06f * C : 0f;
        float xPx = xCells * C, yPx = (surfY - hCells) * C - bobPx;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        tmpRf.set(xPx, (surfY - 0.3f) * C, xPx + 12 * u, (surfY + 0.25f) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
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
    /** v1.3: zone trim colours for doors (one per zone). */
    static final int[] ZONE_TRIM = {0xFF46C93C, 0xFF37E0C8, 0xFF7FB2E5, 0xFFFF9F1C, 0xFFFFD23F};
    /** v1.3 (§3.1): a real door — frame, zone-trim lintel, paneled leaf,
     *  gold knob, stone step. Room (exit) doors wear blue-grey so the way
     *  home never reads as a way in. World coords, canvas pre-translated. */
    void drawDoorShape(Canvas cv, float x, float y, int zone, boolean exit) {
        rect(cv, x - 0.35f, y - 11.6f, 5.7f, 11.6f, 0xFF2E2013);
        rect(cv, x - 0.35f, y - 11.6f, 5.7f, 0.85f, ZONE_TRIM[Math.max(0, Math.min(4, zone))]);
        rect(cv, x + 0.35f, y - 10.75f, 4.3f, 10.75f, exit ? 0xFF4E6E8C : 0xFF8A5A2B);
        rect(cv, x + 0.9f, y - 10.05f, 3.2f, 4.1f, exit ? 0xFF3E5A76 : 0xFF74491F);
        rect(cv, x + 0.9f, y - 5.15f, 3.2f, 4.1f, exit ? 0xFF3E5A76 : 0xFF74491F);
        circlePx(cv, (x + 3.85f) * C, (y - 5.3f) * C, C * 0.42f, 0xFFFFD23F);
        rect(cv, x - 0.35f, y - 0.5f, 5.7f, 0.5f, 0xFF5A6272);
    }
    /** v1.6 (§5.1): a warp tube — a 3-wide, 4-high pipe with a flared rim
     *  and a dark mouth, tinted per zone (Plains green, Caverns copper,
     *  Sky white-gold, Depths iron, Castle star-silver). A FOUND world
     *  link wears a gold rim + a glint at the mouth; a veiled tube (W0's
     *  L3 end, behind its crack panel) draws dim until revealed. */
    void drawTubeShape(Canvas cv, TubeR t, int zone) {
        int body, rim, hi;
        switch (Math.max(0, Math.min(4, zone))) {
            case 1: body = 0xFFB87333; rim = 0xFF8F5A24; hi = 0xFFE0A868; break;
            case 2: body = 0xFFE8E4D8; rim = 0xFFB08D2E; hi = 0xFFFFFFFF; break;
            case 3: body = 0xFF5A6272; rim = 0xFF3E454F; hi = 0xFF8A93A3; break;
            case 4: body = 0xFFC0C8E0; rim = 0xFF8E99B8; hi = 0xFFE8EEFF; break;
            default: body = 0xFF37B24D; rim = 0xFF2F9E44; hi = 0xFF69DB7C; break;
        }
        if (t.veiled) { body = 0xFF4A4F57; rim = 0xFF33373E; hi = 0xFF5A6068; }
        if (t.world && t.found) rim = 0xFFFFD23F;   // §5.2: a found link wears gold
        rect(cv, t.x + 0.25f, t.y - 3.1f, 2.5f, 3.1f, body);
        rect(cv, t.x + 0.25f, t.y - 3.1f, 0.55f, 3.1f, hi);
        rect(cv, t.x - 0.25f, t.y - 4f, 3.5f, 0.95f, rim);
        rect(cv, t.x - 0.25f, t.y - 4f, 3.5f, 0.3f, hi);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF0A0C12);
        tmpRf.set((t.x + 0.05f) * C, (t.y - 3.85f) * C, (t.x + 2.95f) * C, (t.y - 3.15f) * C);
        cv.drawOval(tmpRf, p);
        if (t.world && t.found && (int) (time * 2) % 3 == 0)
            circlePx(cv, (t.x + 1.5f) * C, (t.y - 4.6f) * C, C * 0.3f, 0xFFFFD23F);
    }
    /** v1.3 (§3.3): a reward chest — banded lid in the reward's colour;
     *  opened chests rest with the lid tipped back. */
    void drawChestShape(Canvas cv, ChestR c) {
        int band = c.reward == 0 ? GEAR_COL[Math.max(0, Math.min(7, c.param))]
                : c.reward == 1 ? 0xFFFFD23F : c.reward == 2 ? 0xFFFFF3D6 : 0xFFB0B7C3;
        if (c.opened) {
            rect(cv, c.x, c.y - 1.5f, 3.4f, 1.5f, 0xFF6E4520);
            rect(cv, c.x - 0.3f, c.y - 2.7f, 3.4f, 1.15f, 0xFF8A5A2B);
            rect(cv, c.x - 0.3f, c.y - 2.7f, 3.4f, 0.35f, band);
        } else {
            rect(cv, c.x, c.y - 2.3f, 3.4f, 2.3f, 0xFF8A5A2B);
            rect(cv, c.x, c.y - 2.3f, 3.4f, 0.8f, 0xFFA56B47);
            rect(cv, c.x + 1.45f, c.y - 2.3f, 0.5f, 2.3f, band);
            rect(cv, c.x + 1.28f, c.y - 1.55f, 0.84f, 0.84f, 0xFFFFD23F);
        }
    }
    /** v1.3 (§4): a Star Shard pickup — gold star with a pale heart, and
     *  the GLINT cue (§4.3): a sparkle pulse every ~2.5s that carries
     *  glintRange() cells (7, or 14 with the Lantern) so a shard calls
     *  from off-screen before it can be seen. */
    void drawShardPickup(Canvas cv, ShardR s, boolean edit) {
        float bob = (float) Math.sin(time * 2.2f + s.x * 1.3f) * 0.25f;
        float cxp = (s.x + 1f) * C, cyp = (s.y - 2f + bob) * C;
        drawStarShape(cv, cxp, cyp, C * 1.05f, 0xFFFFD23F);
        drawStarShape(cv, cxp, cyp, C * 0.5f, 0xFFFFF3D6);
        if (!edit && aiMode == 0) {
            float ph = (time * 0.4f + s.x * 0.37f) % 1f;
            if (ph < 0.22f && Math.abs((hx + 1.3f) - (s.x + 1f)) < glintRange()) {
                float gs = C * (0.7f + ph * 2.2f);
                rectPx(cv, cxp - gs * 0.09f, cyp - gs, gs * 0.18f, gs * 2f, 0xFFFFF3D6);
                rectPx(cv, cxp - gs, cyp - gs * 0.09f, gs * 2f, gs * 0.18f, 0xFFFFF3D6);
            }
        }
    }

    void drawScene(Canvas cv, boolean edit) {        LevelDef d = runDef != null ? runDef : LEVELS[curLevel];   // v1.9 (§3.9): a meta theme swaps the palette + backdrop
        int zone = runZone >= 0 ? runZone : curLevel / 4;
        float cam = edit ? edCamX : camX;   // v0.5: the editor has its own camera for wide levels
        // v1.1: stun-slam screen shake (§6.2) — ±0.15 cells, decaying with
        // bossShakeT. World steps are NOT gated (draws never skip, v0.95).
        if (!edit && bossShakeT > 0f)
            cam += (float) (Math.random() - 0.5) * 0.3f * Math.min(1f, bossShakeT / 0.15f);
        Bitmap bg = bgZone[zone];
        if (bg != null) {
            float m = W * 0.035f;
            float bw = W + 2 * m;
            float shift = (cam * LAYER_F[0] * C) % bw;   // v0.98: the zone art IS the FAR layer (0.22x)
            if (shift < 0) shift += bw;
            // v0.97 SEAM FIX (Jeff, World 3-2): the two tiles used to be
            // placed at fractional x, so the rasteriser could leave a 1px
            // gap / half-pixel step where they meet. Snap the first tile to
            // a whole pixel and overlap the second tile by 1px; the bottom
            // edge tucks 1px under the deck for the same reason. (The zone
            // images themselves are now wrap-blended at the edges — see
            // README v0.97 — so the content also lines up across the join.)
            float tx = Math.round(-m - shift);
            bmpSrc.set(0, 0, bg.getWidth(), bg.getHeight());
            bmpDst.set(tx, 0, tx + bw, viewH + 1);
            cv.drawBitmap(bg, bmpSrc, bmpDst, bmpPaint);
            bmpDst.set(tx + bw - 1, 0, tx + 2 * bw - 1, viewH + 1);
            cv.drawBitmap(bg, bmpSrc, bmpDst, bmpPaint);
            rect(cv, 0, 0, COLS, rows, 0x14000000);
            // v0.98 THREE-LAYER WORLD: FAR deco + icon clouds ride with the
            // zone art, MID silhouettes at 0.5x carry their own clouds, and
            // the NEAR framing silhouettes at 0.85x close the depth stack.
            // In the editor the icon clouds stay in the world pass below
            // (nominal positions, WYSIWYG) — deco layers still draw.
            drawDecoLayer(cv, 0, cam);
            if (!edit) drawIconLayer(cv, 0, cam);
            drawMidSilhouettes(cv, d, zone, cam);   // v0.6 polish, v0.98: MID layer at 0.5x
            drawDecoLayer(cv, 1, cam);
            if (!edit) drawIconLayer(cv, 1, cam);
            drawNearSilhouettes(cv, d, zone, cam);  // v0.98: NEAR layer at 0.85x
            drawCloudBank(cv, cam, zone == 2);      // v1.0: rendered bank framing (full in Sky Circuit, mist elsewhere)
            drawDecoLayer(cv, 2, cam);
            if (!edit) drawIconLayer(cv, 2, cam);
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
            Random hr = scratchRnd; hr.setSeed(d.seed);   // v0.99 audit: was a new Random every frame
            for (int i = 0; i < 14; i++) {
                float hx0 = hr.nextFloat() * worldW - 6, hw = 12 + hr.nextFloat() * 10, hh = 4 + hr.nextFloat() * 4;
                if (!onCam(cam * 0.6f, hx0, hw)) continue;
                for (int sIdx = 0; sIdx < 4; sIdx++) {
                    float inset = sIdx * hw * 0.14f, top = groundY - hh + sIdx * hh * 0.25f;
                    rect(cv, hx0 + inset, top, hw - inset * 2, groundY - top, d.hill);
                }
            }
            cv.restore();
            // v0.98: no zone art (decode fallback) — the layered clouds
            // still apply over the gradient sky.
            drawDecoLayer(cv, 0, cam);
            if (!edit) drawIconLayer(cv, 0, cam);
            drawDecoLayer(cv, 1, cam);
            if (!edit) drawIconLayer(cv, 1, cam);
            drawDecoLayer(cv, 2, cam);
            if (!edit) drawIconLayer(cv, 2, cam);
        }
        if (!edit) drawTodSky(cv, d);   // v0.8: time-of-day blend + sun/moon (editor excluded)
        // ---- world layer (1.0x) ----
        cv.save();
        cv.translate(-cam * C, 0);
        if (zone == 1 || zone == 4 || (bg == null && curLevel >= 4)) for (float[] s : stars) {
            if (!onCam(cam, s[0], 1)) continue;
            float tw = 0.3f + 0.28f * (float) Math.sin(time * 2 + s[2] * 9);
            rect(cv, s[0], s[1], tw, tw, 0xFFDCE9FF);
        }
        // v0.98: the old 1.0x ambient puffs are GONE from the world pass —
        // decorative clouds now live in the three parallax layers (drawn
        // above, behind the course). The `clouds` list itself survives
        // only as build state; nothing draws it at course depth anymore.
        // stairs / slopes (behind platforms)
        for (LObj s : structs) {
            if (!onCam(cam, s.x, s.w)) continue;
            if (s.type == O_STAIRS) drawStairs(cv, s, d); else drawSlope(cv, s, d);
        }
        // platforms (+ conveyor arrows / mover rails)
        for (Plat pl : plats) {
            if (pl.ghost || pl.broken) continue;
            if (!onCam(cam, pl.x, pl.w)) continue;
            drawPlatform(cv, pl, d);
            if (pl.cracked) drawCracks(cv, pl);
            if (pl.dyn == 3) drawConveyorArrows(cv, pl);
            if (pl.dyn == 1 || pl.dyn == 2) drawMoverRail(cv, pl);
        }
        // v0.9: climb-wall columns (vines + handholds read at a glance)
        for (float[] r : climbRects) {
            if (!onCam(cam, r[0], r[2] - r[0])) continue;
            drawClimbWall(cv, r[0], r[1], r[2], r[3]);
        }
        // v1.2: gear gates — a toothed barrier in the piece's colour;
        // open gates (owned / TEST / WATCH / AI) draw ghosted + tagged.
        for (float[] r : gearRects) {
            if (!onCam(cam, r[0], r[2] - r[0])) continue;
            drawGearGateShape(cv, r[0], r[1], r[2], r[3], (int) r[4], !gearGateSolid(r));
        }
        // v0.9: gate face cues — the owning character's face floats at each gate
        for (Gate g : gates) {
            int ch = g.kind == GK_DOUBLE ? CH_PAX : g.kind == GK_HOVER ? CH_BOLT
                    : g.kind == GK_DASH ? CH_VEX : g.kind == GK_CLIMB ? CH_NOVA : CH_GEAR;
            float gx = (g.x0 + g.x1) / 2f;
            if (!onCam(cam, gx, 5)) continue;
            float bob = (float) Math.sin(time * 2.4f + gx) * 0.3f;
            p.setColor(0xB0101420); p.setStyle(Paint.Style.FILL);
            tmpRf.set((gx - 2.6f) * C, (groundY - 13.6f + bob) * C, (gx + 2.6f) * C, (groundY - 8.4f + bob) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
            drawCharFigure(cv, ch, gx, groundY - 8.8f + bob, 4.4f, true);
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
                // v0.5 trim: zone 1 gets circuit traces on the surface, zone 4 star flecks
                if (zone == 1 && hsh == 2) { rect(cv, gx + 0.15f, groundY - 0.14f, 0.7f, 0.14f, 0xFF37E0C8); rect(cv, gx + 0.78f, groundY - 0.3f, 0.14f, 0.3f, 0xFF37E0C8); }
                if (zone == 4 && hsh == 7) { rect(cv, gx + 0.42f, groundY - 0.3f, 0.16f, 0.16f, 0xFFDCE9FF); }
            }
            // dark lip on pit edges so the drop reads clearly
            if (sg[0] > 0.2f) rect(cv, sg[0], groundY, 0.45f, 2.2f, 0x55000000);
            if (sg[1] < worldW - 0.2f) rect(cv, sg[1] - 0.45f, groundY, 0.45f, 2.2f, 0x55000000);
        }
        for (Prop pr : props) { if (onCam(cam, pr.x, 2)) drawProp(cv, pr, zone); }
        // v1.3 Phase B: live doors, chests, shard pickups (§3/§4)
        for (DoorR dr : doors) { if (onCam(cam, dr.x, 6)) drawDoorShape(cv, dr.x, dr.y, zone, dr.exit); }
        for (TubeR tr : tubes) { if (onCam(cam, tr.x, 6)) drawTubeShape(cv, tr, zone); }   // v1.6 (§5)
        for (ChestR ch : chests) { if (onCam(cam, ch.x, 4)) drawChestShape(cv, ch); }
        for (ShardR sh : shardRs) { if (!sh.got && onCam(cam, sh.x, 3)) drawShardPickup(cv, sh, edit); }
        for (Solid s : solids) { if (onCam(cam, s.x, 3)) drawSolid(cv, s.x, s.y); }
        for (Spring s : springs) { if (onCam(cam, s.x, 3)) drawSpring(cv, s.x, s.y, s.anim); }
        for (Haz hz : hazards) { if (onCam(cam, hz.x, hz.w + 3)) drawHazard(cv, hz, d); }
        for (Block b : blocks) { if (onCam(cam, b.x, 3)) drawBlock(cv, b); }
        for (CoinP cp : coinPs) if (!cp.got && onCam(cam, cp.x, 1)) drawCoinAt(cv, cp.x, cp.y);
        for (Power pw : powers) if (!pw.got && onCam(cam, pw.x, 3)) drawPower(cv, pw);
        // v0.98: in play, icon clouds draw in their parallax layers (above).
        // The editor keeps them here at nominal world positions (WYSIWYG).
        if (edit) for (IconSpot s : spots) { if (onCam(cam, s.x - 4, 9)) drawIconSpot(cv, s); }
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
        if (boss.present && !boss.dead && onCam(cam, boss.x, 10)) drawBoss(cv);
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

    /** v0.6 polish: mid-ground silhouette layer at 0.55x parallax, between
     *  the background art and the world — per-zone shapes (plains hills,
     *  cavern crystals, sky islands, gearworks towers, castle ramparts) in a
     *  darkened zone colour. Seeded per level, culled like everything else. */
    void drawMidSilhouettes(Canvas cv, LevelDef d, int zone, float cam) {
        int sil = Color.rgb(Color.red(d.hill) / 3, Color.green(d.hill) / 3, Color.blue(d.hill) / 3 + 10);
        cv.save();
        cv.translate(-cam * LAYER_F[1] * C, 0);   // v0.98: MID factor is 0.5x (was 0.55)
        Random sr = new Random(d.seed * 7 + 77);
        for (int i = 0; i < 22; i++) {
            float sx = sr.nextFloat() * (worldW + 30) - 15;
            float sw = 7 + sr.nextFloat() * 9, sh = 4 + sr.nextFloat() * 6;
            if (!onCam(cam * LAYER_F[1], sx, sw)) continue;
            float base = groundY;
            switch (zone) {
                case 1:   // CIRCUIT CAVERNS: crystal spikes
                    rect(cv, sx, base - sh * 0.45f, sw, sh * 0.45f, sil);
                    rect(cv, sx + sw * 0.18f, base - sh * 0.75f, sw * 0.64f, sh * 0.32f, sil);
                    rect(cv, sx + sw * 0.36f, base - sh, sw * 0.28f, sh * 0.27f, sil);
                    break;
                case 2:   // SKY CIRCUIT: floating islands above the ground line
                    float iy = base - sh - 6.5f;
                    rect(cv, sx, iy, sw, 1.1f, sil);
                    rect(cv, sx + sw * 0.14f, iy + 1.1f, sw * 0.72f, 0.9f, sil);
                    rect(cv, sx + sw * 0.38f, iy + 2f, sw * 0.24f, 0.8f, sil);
                    break;
                case 3:   // GEARWORKS DEPTHS: factory towers + a slow gear
                    rect(cv, sx, base - sh, sw * 0.55f, sh, sil);
                    rect(cv, sx + sw * 0.6f, base - sh * 0.62f, sw * 0.4f, sh * 0.62f, sil);
                    rect(cv, sx + sw * 0.1f, base - sh - 0.9f, sw * 0.35f, 0.9f, sil);
                    p.setColor(sil); p.setStyle(Paint.Style.FILL);
                    cv.drawCircle((sx + sw * 0.82f) * C, (base - sh * 0.8f) * C, C * 1.05f, p);
                    break;
                case 4:   // STAR NEXUS CASTLE: ramparts with battlements
                    rect(cv, sx, base - sh, sw, sh, sil);
                    for (float bx = sx + 0.4f; bx < sx + sw - 0.6f; bx += 1.9f)
                        rect(cv, bx, base - sh - 0.8f, 1f, 0.8f, sil);
                    break;
                default:  // PIXEL PLAINS: rolling hill humps
                    rect(cv, sx, base - sh * 0.4f, sw, sh * 0.4f, sil);
                    rect(cv, sx + sw * 0.16f, base - sh * 0.66f, sw * 0.68f, sh * 0.28f, sil);
                    rect(cv, sx + sw * 0.34f, base - sh * 0.86f, sw * 0.32f, sh * 0.22f, sil);
                    break;
            }
        }
        cv.restore();
    }

    /** v0.98: NEAR silhouette layer at 0.85x — low zone-themed shapes along
     *  the bottom edge, in FRONT of the mid layer but BEHIND the course.
     *  Tops stay at or just above the ground line (never more than ~12% of
     *  the viewport tall) so pits and platforms always read clean over it. */
    void drawNearSilhouettes(Canvas cv, LevelDef d, int zone, float cam) {
        int sil = Color.rgb(Color.red(d.hill) / 5, Color.green(d.hill) / 5, Color.blue(d.hill) / 5 + 6);
        float base = rows + 1.5f;   // sunk below the viewport bottom
        cv.save();
        cv.translate(-cam * LAYER_F[2] * C, 0);
        Random sr = new Random(d.seed * 7 + 99);
        for (int i = 0; i < 26; i++) {
            float sx = sr.nextFloat() * (worldW + 30) - 15;
            float sw = 8 + sr.nextFloat() * 10, sh = 2.5f + sr.nextFloat() * 4.5f;
            if (!onCam(cam * LAYER_F[2], sx, sw)) continue;
            float top = groundY + 1.2f - sh;   // crest pokes just above the course's ground line
            switch (zone) {
                case 1:   // CIRCUIT CAVERNS: crystal bases
                    rect(cv, sx, top + sh * 0.4f, sw, base - top - sh * 0.4f, sil);
                    rect(cv, sx + sw * 0.22f, top, sw * 0.56f, sh * 0.45f, sil);
                    break;
                case 2:   // SKY CIRCUIT: cloud banks hugging the bottom
                    rect(cv, sx, top + sh * 0.35f, sw, base - top - sh * 0.35f, sil);
                    rect(cv, sx + sw * 0.15f, top, sw * 0.4f, sh * 0.4f, sil);
                    rect(cv, sx + sw * 0.55f, top + sh * 0.12f, sw * 0.3f, sh * 0.3f, sil);
                    break;
                case 3:   // GEARWORKS DEPTHS: half-sunk gears
                    rect(cv, sx, top + sh * 0.55f, sw, base - top - sh * 0.55f, sil);
                    p.setColor(sil); p.setStyle(Paint.Style.FILL);
                    cv.drawCircle((sx + sw * 0.5f) * C, (top + sh * 0.75f) * C, C * sh * 0.42f, p);
                    break;
                case 4:   // STAR NEXUS CASTLE: a low outer wall
                    rect(cv, sx, top + sh * 0.25f, sw, base - top - sh * 0.25f, sil);
                    for (float bx = sx + 0.3f; bx < sx + sw - 0.5f; bx += 1.8f)
                        rect(cv, bx, top, 0.95f, sh * 0.28f, sil);
                    break;
                default:  // PIXEL PLAINS: rolling crest line
                    rect(cv, sx, top + sh * 0.45f, sw, base - top - sh * 0.45f, sil);
                    rect(cv, sx + sw * 0.18f, top + sh * 0.18f, sw * 0.64f, sh * 0.3f, sil);
                    rect(cv, sx + sw * 0.36f, top, sw * 0.28f, sh * 0.2f, sil);
                    break;
            }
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
        // v0.6 polish: a bright shimmer band drifts across the surface
        float shim = x0 + ((time * 2.2f + x0 * 0.7f) % Math.max(2.5f, w + 3f)) - 1.5f;
        if (shim > x0 && shim < x1 - 0.5f) rect(cv, shim, y + 0.02f, 0.55f, 0.22f, 0xFFFFE97A);
        for (float bx = x0 + 0.6f; bx < x1 - 0.4f; bx += 1.9f) {
            float bub = (float) Math.abs(Math.sin(time * 1.8f + bx * 2.3f));
            rect(cv, bx, y - 0.3f * bub, 0.5f, 0.3f * bub + 0.1f, 0xFFFFD23F);
            // v0.6 polish: embers rise out of the pool and fade (deterministic, no state)
            float rise = (time * 1.5f + bx * 1.31f) % 3.4f;
            float ea = 1f - rise / 3.4f;
            int ec = Color.argb((int) (200 * ea), 255, (int) (120 + 100 * ea), 40);
            rect(cv, bx + 0.55f, y - 0.4f - rise, 0.24f, 0.24f, ec);
        }
    }

    /** Hero in world space (camera applied): sprite + carried shell + star
     *  aura. Shared by drawLevel and the v0.6 start-screen intro cinematic.
     *  HERO LAST — always on top of platforms, props and enemies (v0.3). */
    void drawPlayHero(Canvas cv) {
        int frame = !hOnGround ? 2 : (Math.abs(hvx) > 0.6f ? ((int) hLegPh % 2 == 0 ? 1 : 3) : 0);
        // v1.5 POSE SELECTION (rendered-anim/WIRING.md §3): ability poses
        // outrank fall, fall outranks the jump frame, skid outranks the run
        // cycle. A null pose (anim set missing / pose not applicable) falls
        // back to the shipped-frame path below, unchanged.
        Bitmap[] an = (heroChar >= 0 && heroChar < 5) ? animBmp[heroChar] : null;
        Bitmap pose = null; float poseH = 4.9f, poseDrop = 0f, tilt = 0f;
        boolean jetsInSprite = false;
        if (an != null) {
            if (heroChar == CH_GEAR && guardOn() && an[A_AB1] != null) { pose = an[A_AB1]; poseH = 3.4f; }   // the tuck is ~0.69x standing height (WIRING §4)
            else if (heroChar == CH_GEAR && pounding && !hOnGround && an.length > A_AB2 && an[A_AB2] != null) pose = an[A_AB2];
            else if (heroChar == CH_VEX && (dashT > 0 || dashHoldT > 0) && an[A_AB1] != null) pose = an[A_AB1];
            else if (heroChar == CH_NOVA && climbing && an[A_AB1] != null) pose = an[A_AB1];
            else if (heroChar == CH_BOLT && hoverActive && an[A_AB1] != null) { pose = an[A_AB1]; poseDrop = 0.85f; jetsInSprite = true; }   // flames baked in; canvas bottom sits 0.85 BELOW the feet so Leo doesn't pop up (WIRING §4)
            else if (heroChar == CH_PAX && flipT > 0 && !hOnGround && an[A_AB1] != null) pose = an[A_AB1];
            else if (!hOnGround && fallT >= 0.06f && an[A_FALL] != null) { pose = an[A_FALL]; tilt = clampTilt(hvx * 0.4f, 5f); }   // WIRING §5.6 air tilt
            else if (!hOnGround && heroBmp[heroChar][3] != null) { pose = heroBmp[heroChar][3]; tilt = clampTilt(hvx * 0.4f, 5f); }   // rising: the shipped jump frame, tilted
            else if (skidding && an[A_SKID] != null) pose = an[A_SKID];
            else if (hOnGround && Math.abs(hvx) > 0.6f && an[A_RUN + ((int) runPhase) % 6] != null) { pose = an[A_RUN + ((int) runPhase) % 6]; tilt = clampTilt(hvx * 0.55f, 7f); }   // WIRING §5.3 run lean
        }
        cv.save();
        cv.translate(-camX * C, 0);
        if (bigT > 0) {   // v0.5 Power Berry: Pax drawn ~30% bigger, feet planted
            cv.translate(hx * C, hy * C);
            cv.scale(1.3f, 1.3f);
            cv.translate(-hx * C, -hy * C);
        }
        // v1.2 G2 GLOW LANTERN (cosmetic half of the hook): at night, dawn
        // and dusk the lantern throws a warm pool of light around the
        // hero. The mechanical half — lightRadius()/glintRange() — waits
        // for Phase B/C darkness volumes to consume it.
        if (gearOn(G_LANTERN) && todPhase != 2) {
            circlePx(cv, hx * C, (hy - 2.2f) * C, C * 3.4f, 0x2BFFB03A);
            circlePx(cv, hx * C, (hy - 2.2f) * C, C * 2.2f, 0x3DFFC46B);
        }
        if (pose != null) drawHeroPose(cv, hx, hy, hFace, pose, poseH, poseDrop, tilt, squashK(), jetsInSprite);   // v1.5
        else drawHero(cv, hx, hy, hFace, frame);   // v0.96 fallback: ALL heroes render through drawHero (rendered cast)
        // v0.5: a carried shell rides overhead, above the cap
        if (carrying != null) drawTurtle(cv, hx - 2.2f, hy - 4.55f, 1, 1, 0f);
        // v0.9: dash streaks trail Vex mid-dash
        if (dashT > 0) {
            for (int i = 1; i <= 3; i++) {
                float sx = hx - dashDir * i * 1.5f;
                rect(cv, sx - 0.8f, hy - 3.6f, 1.6f, 0.35f, 0xAA7FE9FF);
                rect(cv, sx - 0.6f, hy - 2.2f, 1.2f, 0.3f, 0x77FF2FB3);
            }
        }
        // v0.5: Star Spark aura ring
        if (starT > 0) {
            p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(2f, C * 0.16f));
            cv.drawCircle(hx * C, (hy - 2.4f) * C, (3.1f + (float) Math.sin(time * 7) * 0.25f) * C, p);
            p.setStyle(Paint.Style.FILL);
        }
        cv.restore();
    }

    /** v1.3 (§3.1/§3.3): the claim prompts — a bobbing plaque over a hot
     *  door ("▲ ENTER" / "▲ LEAVE") or chest ("▲ OPEN"). World space. */
    void drawPrompts(Canvas cv) {
        if (aiMode != 0 || doorFade > 0f || tubeFade > 0f) return;
        if (promptDoor == null && promptChest == null && promptTube == null) return;
        float bob = (float) Math.sin(time * 3f) * 0.3f;
        cv.save();
        cv.translate(-camX * C, 0);
        if (promptDoor != null) plaque(cv, promptDoor.x + 2.5f, promptDoor.y - 13.9f + bob, promptDoor.exit ? "▲ LEAVE" : "▲ ENTER");
        if (promptChest != null) plaque(cv, promptChest.x + 1.7f, promptChest.y - 5.4f + bob, "▲ OPEN");
        if (promptTube != null) plaque(cv, promptTube.x + 1.5f, promptTube.y - 6.6f + bob,
                promptTube.world && promptTube.destLevel + 1 > unlocked ? "SEALED — CLEAR MORE LEVELS" : "▲ RIDE");
        cv.restore();
    }
    // v1.3 darkness (§8): ONE radial-gradient helper, punched into a
    // layer with DST_OUT — hero hole at lightRadius(), vent flames and
    // unopened rewards glow small. The gradient is a unit shader whose
    // local matrix is re-aimed per hole (no per-frame allocation).
    Paint darkFill, darkCut; android.graphics.Matrix darkMtx;
    void ensureDarkPaints() {
        if (darkCut != null) return;
        darkFill = new Paint();
        darkCut = new Paint();
        darkCut.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT));
        darkCut.setShader(new android.graphics.RadialGradient(0, 0, 1f,
                new int[]{0xFFFFFFFF, 0xFF9A9A9A, 0x00000000}, new float[]{0f, 0.7f, 1f},
                android.graphics.Shader.TileMode.CLAMP));
        darkMtx = new android.graphics.Matrix();
    }
    void drawDarkness(Canvas cv) {
        ensureDarkPaints();
        int save = cv.saveLayer(0, 0, W, viewH, null);
        darkFill.setColor(0xE8030408);
        cv.drawRect(0, 0, W, viewH, darkFill);
        punchLight(cv, (hx + 1.3f - camX) * C, (hy - 2.2f) * C, lightRadius() * C);
        for (Haz hz : hazards) {
            if (hz.kind != 1 || hz.x < roomX0 || hz.x > roomX0 + 54f || !ventFlaming(hz)) continue;
            punchLight(cv, (hz.x + 1f - camX) * C, (hz.y - 2f) * C, C * 3.4f);
        }
        for (ChestR c : chests) if (!c.opened && c.x >= roomX0 && c.x < roomX0 + 54f)
            punchLight(cv, (c.x + 1.7f - camX) * C, (c.y - 1.2f) * C, C * 2.2f);
        for (ShardR s : shardRs) if (!s.got && s.x >= roomX0 && s.x < roomX0 + 54f)
            punchLight(cv, (s.x + 1f - camX) * C, (s.y - 2f) * C, C * 2.2f);
        cv.restoreToCount(save);
    }
    void punchLight(Canvas cv, float cx, float cy, float r) {
        darkMtx.setScale(r, r);
        darkMtx.postTranslate(cx, cy);
        darkCut.getShader().setLocalMatrix(darkMtx);
        cv.drawCircle(cx, cy, r, darkCut);
    }
    /** v1.4 (§2.2/§8): Voltclaw's arena is a darkness volume — live from
     *  the approach (the gate is 10 cells out) until he falls, except
     *  while the discharge flash lifts it. */
    boolean bossDarkLive() {
        return boss.present && boss.cfg == BOSS_VOLT && !boss.dead && bossDarkFlashT <= 0f
                && (boss.active || hx > boss.gateX - 10f);
    }
    /** The same DST_OUT helper as the Dark Gauntlet, with a second hole
     *  around the boss himself: he is his own lamp. The Lantern (L3's
     *  vault) widens the hero's hole via lightRadius() — the cross-level
     *  payoff. The staged perch shells get NO holes: in the dark they are
     *  found by feel and by the glints, which is the fight's texture. */
    void drawBossDarkness(Canvas cv) {
        ensureDarkPaints();
        int save = cv.saveLayer(0, 0, W, viewH, null);
        darkFill.setColor(0xE8030408);
        cv.drawRect(0, 0, W, viewH, darkFill);
        punchLight(cv, (hx + 1.3f - camX) * C, (hy - 2.2f) * C, lightRadius() * C);
        punchLight(cv, (boss.cx() - camX) * C, (boss.top() + boss.bodyH * 0.45f) * C, 6.0f * C);
        for (BossShot s : bossShots)   // a tossed shard glows on its arc
            punchLight(cv, (s.x - camX) * C, s.y * C, C * 2.2f);
        for (ChestR c : chests) if (!c.opened && c.x >= boss.gateX && c.x < boss.wallX + 8f)
            punchLight(cv, (c.x + 1.7f - camX) * C, (c.y - 1.2f) * C, C * 2.2f);
        for (ShardR s : shardRs) if (!s.got && s.x >= boss.gateX && s.x < boss.wallX + 8f)
            punchLight(cv, (s.x + 1f - camX) * C, (s.y - 2f) * C, C * 2.2f);
        cv.restoreToCount(save);
    }

    void drawLevel(Canvas cv) {
        // ---- game viewport (top ~76%): world rendering is clipped to this rect ----
        cv.save();
        cv.clipRect(0, 0, W, viewH);
        drawScene(cv, false);
        drawPlayHero(cv);
        drawHints(cv);          // v0.7: Level 1 teaching plaques (world space, under the clip)
        if (inRoom && roomDark) drawDarkness(cv);   // v1.3: the Dark Gauntlet's light (§3.4/§8)
        if (bossDarkLive()) drawBossDarkness(cv);   // v1.4: Voltclaw's dark (§2.2)
        drawPrompts(cv);        // v1.3: "▲ ENTER" / "▲ OPEN" over hot doors + chests (§3.1/§3.3)
        drawEdgeArrow(cv);
        cv.restore();
        // ---- screen space: HUD + the dedicated controller deck below ----
        drawHUD(cv);
        if (doorFade > 0f) {   // v1.3: door transition veil — black at the swap midpoint
            float a = 1f - Math.abs(doorFade - 0.225f) / 0.225f;
            rectPx(cv, 0, 0, W, viewH, Color.argb((int) (255 * Math.max(0f, Math.min(1f, a))), 2, 2, 6));
        }
        if (tubeFade > 0f) {   // v1.6: tube ride veil — black at the swap midpoint (0.4s)
            float a = 1f - Math.abs(tubeFade - 0.4f) / 0.4f;
            rectPx(cv, 0, 0, W, viewH, Color.argb((int) (255 * Math.max(0f, Math.min(1f, a))), 2, 2, 6));
        }
        // ---- screen space: HUD + the dedicated controller deck below ----
        drawHUD(cv);
        drawBossBar(cv);      // v1.1: the 9-segment gear HP bar (§6.1)
        drawBossBanner(cv);   // v1.1: intro / phase / defeat banners (§6.1)
        if (aiMode == 3 && teaserVeil > 0)   // v0.6.1: teaser switch cross-fade (attract)
            rectPx(cv, 0, 0, W, viewH, Color.argb((int) (0xC8 * teaserVeil), 4, 6, 16));
        if (aiMode == 1) text(cv, "AUTO-PLAY WATCH - TOUCH TO STOP", COLS / 2f, 6.6f, 1.2f, 0xFF2EC4B6, Paint.Align.CENTER);
        else if (aiMode == 3) text(cv, "TEASER - WORLD " + (curLevel / 4 + 1) + "-" + (curLevel % 4 + 1) + " - " + LEVELS[curLevel].name.toUpperCase(Locale.US) + " - " + CAST_NAMES[designChar(curLevel)] + " - TOUCH TO PLAY", COLS / 2f, 6.6f, 1.0f, 0xFF2EC4B6, Paint.Align.CENTER);
        else if (aiMode == AI_AUTO) drawAutoHud(cv);   // v2.0 (§4.5): the campaign ribbon replaces the caption
        else if (aiMode >= 2) text(cv, "DEMO - TOUCH TO PLAY", COLS / 2f, 6.6f, 1.2f, 0xFF2EC4B6, Paint.Align.CENTER);
        else if (testMode) text(cv, "TEST MODE", COLS / 2f, 6.6f, 1.2f, 0xFFFF9F1C, Paint.Align.CENTER);
        drawDeck(cv);
        if (levelDone) bigTitle(cv, "COURSE CLEAR!", COLS / 2f, rows * 0.36f, 3.2f, 0xFFFFD23F, 0xFF8A4B00);
        // v0.7 overlays (drawn last, screen space)
        if (cardActive) drawCard(cv);
        if (clearPanel) drawClear(cv);
        if (paused) drawPause(cv);
        if (gearOpen) drawGearPanel(cv);   // v1.2: over the pause menu when opened from it
        if (autoCard) drawAutoCard(cv);    // v2.0: the AUTO results card, topmost in the level
    }

    /** v1.1 (BOSS_DESIGN §6.1): the boss HP bar — nine gear-tooth segments
     *  top-centre with a crown at the left end. Segments take the phase
     *  colour (gold / orange / red); spent segments go dark. Replaces both
     *  the old crown pips and the per-hit toast. While a banner is up the
     *  bar steps down a row so the two never collide. */
    void drawBossBar(Canvas cv) {
        if (!boss.present || !boss.active || boss.dead) return;
        float y = bossBannerT > 0 ? 8.55f : aiMode == AI_AUTO ? 8.85f : aiMode != 0 ? 7.35f : 5.95f;   // aiMode: step under the TEASER/AUTO caption (v2.0: AUTO's ribbon is taller — step under it)
        int ph = bossPhase();
        // v1.4: the bar scales to the boss's HP (§2.0); the king keeps his
        // phase colours, the subs wear their own (thicket green / capacitor teal)
        int segCol = boss.cfg == BOSS_BRAMBLE ? 0xFF46C93C : boss.cfg == BOSS_VOLT ? 0xFF2EC4B6
                : boss.cfg == BOSS_GALE ? 0xFF8FD8FF : boss.cfg == BOSS_FORGE ? 0xFFFF7A2E   // v1.6: sky blue / furnace orange
                : ph == 1 ? 0xFFFFD23F : ph == 2 ? 0xFFFF9F1C : 0xFFFF5A4C;
        int segN = boss.maxHp;
        float segW = 1.55f, gap = 0.28f, total = segN * segW + (segN - 1) * gap;
        float x0 = COLS / 2f - total / 2f;
        float cxp = x0 - 2.15f;   // the crown at the bar's left end
        rect(cv, cxp, y + 0.45f, 1.7f, 0.45f, 0xFFFFD23F);
        rect(cv, cxp, y + 0.1f, 0.45f, 0.4f, 0xFFFFD23F);
        rect(cv, cxp + 0.62f, y - 0.15f, 0.45f, 0.65f, 0xFFFFD23F);
        rect(cv, cxp + 1.25f, y + 0.1f, 0.45f, 0.4f, 0xFFFFD23F);
        for (int i = 0; i < segN; i++) {
            float sx = x0 + i * (segW + gap);
            int col = i < boss.hp ? segCol : 0xFF3A3F4A;
            rect(cv, sx, y + 0.3f, segW, 0.85f, col);
            rect(cv, sx + segW / 2f - 0.22f, y, 0.44f, 0.32f, col);   // the gear tooth
            if (i < boss.hp) rect(cv, sx + 0.18f, y + 0.42f, segW - 0.36f, 0.22f, 0xFFFFF3D6);
        }
        if (boss.cfg == BOSS_FORGE) {   // v1.6 (§2.4): the heat gauge under the HP
            // segments — fills with the flare clock, pulses red in the last
            // 2s, burns full red while the flare is live
            float frac = boss.flareT > 0f ? 1f : Math.min(1f, boss.heatT / flareCycle());
            int gc = boss.flareT > 0f ? 0xFFFF3B2E : boss.heatT > flareCycle() - 2f && (int) (time * 6) % 2 == 0 ? 0xFFFF3B2E : 0xFFFF9F1C;
            rect(cv, x0, y + 1.45f, total, 0.34f, 0xFF3A3F4A);
            rect(cv, x0, y + 1.45f, total * frac, 0.34f, gc);
        }
    }
    /** v1.1 (BOSS_DESIGN §6.1): one banner system, three texts — the intro
     *  ("KING GEAR / THE CLOCKWORK TYRANT"), the phase roars ("OVERDRIVE!" /
     *  "MELTDOWN!") and the defeat ("KING GEAR DOWN!"). A dark band with
     *  gold rails and a crown glyph slides in under the HUD. */
    void drawBossBanner(Canvas cv) {
        if (bossBannerT <= 0 || bossBannerText == null) return;
        float slide = Math.min(1f, (bossBannerDur - bossBannerT) / 0.25f);
        float top = 5.75f - 0.9f * (1f - slide);
        rect(cv, 8f, top, COLS - 16f, 2.55f, 0xD81A1206);
        rect(cv, 8f, top, COLS - 16f, 0.28f, 0xFFFFD23F);
        rect(cv, 8f, top + 2.27f, COLS - 16f, 0.28f, 0xFFFFD23F);
        float cxp = 10.3f;   // crown glyph at the band's left
        rect(cv, cxp, top + 1.15f, 1.7f, 0.45f, 0xFFFFD23F);
        rect(cv, cxp, top + 0.8f, 0.45f, 0.4f, 0xFFFFD23F);
        rect(cv, cxp + 0.62f, top + 0.55f, 0.45f, 0.65f, 0xFFFFD23F);
        rect(cv, cxp + 1.25f, top + 0.8f, 0.45f, 0.4f, 0xFFFFD23F);
        text(cv, bossBannerText, COLS / 2f, top + 1.55f, 1.9f, 0xFFFFD23F, Paint.Align.CENTER);
        if (bossBannerSub != null)
            text(cv, bossBannerSub, COLS / 2f, top + 2.2f, 0.95f, 0xFFFFE9B0, Paint.Align.CENTER);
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
        tmpRf.set(x, y, x + w, y + h);   // v0.99 audit: was a new RectF per call, dozens per frame
        cv.drawRoundRect(tmpRf, r, r, p);
    }
    void circlePx(Canvas cv, float cx, float cy, float r, int color) {
        p.setColor(color); p.setStyle(Paint.Style.FILL);
        cv.drawCircle(cx, cy, r, p);
    }

    /** The dedicated control deck: a classic SNES gamepad in its own panel below
     *  the game viewport. D-pad cross left, purple diamond right, SELECT/START
     *  pills in the centre. Nothing here ever overlaps the game. */
    void drawDeck(Canvas cv) {
        // deck backdrop + seam under the viewport (v0.8: themed)
        rectPx(cv, 0, viewH, W, deckH, th().deckBg);
        rectPx(cv, 0, viewH, W, Math.max(2f, C * 0.2f), th().accent2);   // v0.99 size audit: seam was raw 4px
        // controller body: rounded, themed (light grey / near-black / cream)
        float bx = W * 0.025f, by = viewH + deckH * 0.07f, bw = W * 0.95f, bh = deckH * 0.86f;
        roundRectPx(cv, bx + C * 0.2f, by + C * 0.3f, bw, bh, C * 1.6f, 0xFF0A0A0E);   // v0.99 size audit: shadow offset was raw 4px/6px
        roundRectPx(cv, bx, by, bw, bh, C * 1.6f, th().deckBody);
        roundRectPx(cv, bx, by, bw, bh * 0.16f, C * 1.6f, th().deckHi);
        if (setTheme == 1) {   // NEXUS GLOW: neon edge on the deck body
            p.setColor(th().accent); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.5f, C * 0.12f));   // v0.99 size audit: was raw 2.5px
            tmpRf.set(bx, by, bx + bw, by + bh); cv.drawRoundRect(tmpRf, C * 1.6f, C * 1.6f, p);   // v0.99 audit: scratch rect
            p.setStyle(Paint.Style.FILL);
        }
        // v0.8: the favorite DOCK lives in the deck centre column
        drawDockRow(cv, dockDeckRects, -1);
        textPx(cv, "MATA BROS", W / 2f, by + bh * 0.30f, C * 1.05f, th().deckText, Paint.Align.CENTER);
        // ---- D-pad: a real plus-shaped cross ----
        float cx = dpadCx, cy = dpadCy, a = dpadArm, t = dpadThick;
        circlePx(cv, cx, cy, a * 1.06f, th().deckHi);   // recess ring
        int crossCol = th().deckInk, crossHi = th().deckInk == 0xFF181824 ? 0xFF2A2A3E : 0xFF45454F;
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
        // ---- action diamond (themed; CLASSIC keeps the US SNES purples) ----
        drawActionBtn(cv, btnXX, btnXY, btnR, false, th().btnX, setTheme == 0 ? 0xFF8F7CC9 : th().deckInk, "X", setTheme != 0);
        drawActionBtn(cv, btnYX, btnYY, btnR, false, th().btnY, setTheme == 0 ? 0xFF8F7CC9 : th().deckInk, "Y", setTheme != 0);
        drawActionBtn(cv, btnAX, btnAY, btnR, padJ, th().btnA, setTheme == 0 ? 0xFF3E2A6B : th().deckInk, "A", true);
        drawActionBtn(cv, btnBX, btnBY, btnR, padBDown, th().btnB, setTheme == 0 ? 0xFF4A3280 : th().deckInk, "B", true);
        textPx(cv, "JUMP", btnAX, btnAY + btnR + C * 0.95f, C * 0.8f, th().deckText, Paint.Align.CENTER);
        textPx(cv, "USE", btnBX, btnBY + btnR + C * 0.95f, C * 0.8f, th().deckText, Paint.Align.CENTER);
        // ---- centre pills: SELECT = ALL APPS, START = MAP ----
        drawPill(cv, btnAppsLvl, "SELECT");
        drawPill(cv, btnMap, testMode ? "EDIT" : "START");
        textPx(cv, "APPS", btnAppsLvl.centerX(), btnAppsLvl.bottom + C * 1.05f, C * 0.78f, th().deckText, Paint.Align.CENTER);
        textPx(cv, testMode ? "EDITOR" : "MAP", btnMap.centerX(), btnMap.bottom + C * 1.05f, C * 0.78f, th().deckText, Paint.Align.CENTER);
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
        roundRectPx(cv, r.left, r.top, r.width(), r.height(), r.height() / 2f, th().pill);
        textPx(cv, label, r.centerX(), r.top - C * 0.35f, C * 0.8f, th().deckText, Paint.Align.CENTER);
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
        // ---- v0.5 detail pass (all styles): top highlight, underside shadow,
        // corner rivets. Rects only, drawn inside the culled platform pass. ----
        if (pl.style != 3) {   // clouds stay soft
            rect(cv, x, y, w, 0.16f, 0x3DFFFFFF);
            // v0.6 polish: two-tone front face — a lit band over a shaded band
            rect(cv, x, y + 1.45f, w, 0.5f, 0x14FFFFFF);
            rect(cv, x, y + 2.55f, w, 0.45f, 0x18000000);
            rect(cv, x, y + 3.05f, w, 0.3f, 0x2A000000);
            int riv = pl.style == 2 || pl.style == 5 ? 0xFF2E3644 : 0x66000000;
            rect(cv, x + 0.28f, y + 0.32f, 0.3f, 0.3f, riv);
            rect(cv, x + w - 0.58f, y + 0.32f, 0.3f, 0.3f, riv);
            if (w > 7) { rect(cv, x + w / 2f - 0.15f, y + 0.32f, 0.3f, 0.3f, riv); }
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
    /** v0.9: a climb-wall column — dark stone with a glowing vine and rungs,
     *  so "Nova can climb this" reads instantly. */
    void drawClimbWall(Canvas cv, float x0, float top, float x1, float bot) {
        rect(cv, x0, top, x1 - x0, bot - top, 0xFF3A4152);
        rect(cv, x0, top, 0.35f, bot - top, 0xFF59637A);
        rect(cv, x1 - 0.35f, top, 0.35f, bot - top, 0xFF59637A);
        for (float ry = top + 1.6f; ry < bot - 0.6f; ry += 2.6f) {
            rect(cv, x0 + 0.5f, ry, x1 - x0 - 1f, 0.42f, 0xFFB8860B);   // rung
            rect(cv, x0 + (x1 - x0) / 2f - 0.14f, ry - 1.1f, 0.28f, 1.1f, 0xFF37E0C8);   // vine segment
        }
        rect(cv, x0 - 0.25f, top - 0.5f, x1 - x0 + 0.5f, 0.5f, 0xFF59637A);   // cap
    }
    /** v1.2 (§1.3): a gear gate — a toothed barrier in the piece's colour
     *  with the piece's glyph keyed into its face. Closed: full colour,
     *  teeth meshed. Open (owned / TEST / WATCH / AI): ghosted at low
     *  alpha, teeth retracted, and in TEST a "TEST: OPEN" tag so the
     *  sandbox reads honestly. Cell coords; shared by the world draw and
     *  the editor's standalone preview. */
    void drawGearGateShape(Canvas cv, float x0, float top, float x1, float bot, int gi, boolean open) {
        int col = GEAR_COL[gi];
        float w = x1 - x0, h = bot - top;
        if (open) {
            rect(cv, x0, top, w, h, withAlpha(col, 46));
            rect(cv, x0, top, w, 0.3f, withAlpha(col, 110));
            rect(cv, x0, bot - 0.3f, w, 0.3f, withAlpha(col, 110));
            if (testMode && screen != S_EDIT)
                text(cv, "TEST: OPEN", (x0 + x1) / 2f, top - 0.7f, 0.95f, 0xFFFFD23F, Paint.Align.CENTER);
            return;
        }
        rect(cv, x0, top, w, h, 0xFF23232E);
        rect(cv, x0, top, w, h, withAlpha(col, 64));
        rect(cv, x0, top, 0.35f, h, col); rect(cv, x1 - 0.35f, top, 0.35f, h, col);
        rect(cv, x0, top, w, 0.35f, col); rect(cv, x0, bot - 0.35f, w, 0.35f, col);
        // teeth: blocks stepping in from both jambs, meshing at the middle
        for (float ty = top + 0.9f; ty < bot - 0.8f; ty += 1.3f) {
            rect(cv, x0 + 0.35f, ty, Math.min(0.8f, w * 0.3f), 0.55f, col);
            rect(cv, x1 - 0.35f - Math.min(0.8f, w * 0.3f), ty + 0.65f, Math.min(0.8f, w * 0.3f), 0.55f, col);
        }
        // the keyed glyph at the centre (px-space helper over the cell rect)
        drawGearGlyph(cv, gi, (x0 + x1) / 2f * C, (top + bot) / 2f * C, C * 2.6f, col, true);
    }
    /** v0.9: crack lines over a cracked floor panel (it still holds — until
     *  Gearbeard pounds it). */
    void drawCracks(Canvas cv, Plat pl) {
        int col = 0xFF2A1A10;
        float y = pl.y + 0.55f;
        rect(cv, pl.x + pl.w * 0.18f, y, pl.w * 0.2f, 0.22f, col);
        rect(cv, pl.x + pl.w * 0.36f, y + 0.28f, 0.22f, 0.5f, col);
        rect(cv, pl.x + pl.w * 0.52f, y, pl.w * 0.16f, 0.22f, col);
        rect(cv, pl.x + pl.w * 0.66f, y + 0.28f, 0.22f, 0.45f, col);
        rect(cv, pl.x + pl.w * 0.78f, y, pl.w * 0.12f, 0.22f, col);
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
        // v0.5 detail: coil shading — dark edge on each strut + a mid shadow band
        rect(cv, x + 0.7f, topY + 0.42f, 0.13f, y - topY - 0.75f, 0xFF6E7A88);
        rect(cv, x + 1.95f, topY + 0.42f, 0.13f, y - topY - 0.75f, 0xFF6E7A88);
        rect(cv, x + 0.7f, (topY + y) / 2f + 0.28f, 1.6f, 0.12f, 0xFF6E7A88);
        rect(cv, x, topY, 3, 0.45f, 0xFFE63946);
        rect(cv, x, topY, 3, 0.18f, 0xFFFF8A95);
        float idle = (float) Math.sin(time * 3 + x) * 0.05f;
        rect(cv, x + 1.15f, topY - 0.55f + idle, 0.7f, 0.4f, 0xFFFFD23F);
    }
    void drawHazard(Canvas cv, Haz hz, LevelDef d) {
        // v1.1 phase-gated arena hazards: invisible before their phase;
        // while their phase's ROAR plays they show as a blinking mount-only
        // warning (present, readable, harmless) and go fully live after.
        if (hz.bossHz > 0) {
            if (!boss.present || !boss.active || boss.dead || bossPhase() < hz.bossHz) return;
            if (!bossHzLive(hz)) {
                if ((int) (time * 6) % 2 == 0) {
                    if (hz.kind == 1) {
                        rect(cv, hz.x + 0.2f, hz.y - 0.8f, 1.6f, 0.8f, 0xFF6E7A88);
                        rect(cv, hz.x, hz.y - 1.05f, 2f, 0.3f, 0xFFFF9F1C);
                    } else if (hz.kind == 2) {
                        rect(cv, hz.x, hz.y - 0.35f, hz.w + 3, 0.3f, 0xFFFF9F1C);
                    }
                }
                return;
            }
        }
        if (hz.kind == 0) {           // spikes
            rect(cv, hz.x, hz.y - 0.22f, hz.w, 0.22f, 0xFF39424C);
            rect(cv, hz.x - 0.15f, hz.y - 0.1f, hz.w + 0.3f, 0.1f, 0x33FF5A4C);   // v0.5: danger glow at the base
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
            p.setColor(0x2EFF9F1C); p.setStyle(Paint.Style.FILL);   // v0.5: hot edge glow behind the blade
            cv.drawCircle(sx * C, sy * C, 1.62f * C, p);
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
        } else if (hz.kind == 4) {    // v1.4 vine (§2.1): warning sprout -> thorn column
            float age = time - hz.phase;
            float cxv = hz.x + hz.w / 2f;
            if (age < 0.8f) {   // the warning: a small shaking sprout over a glowing crack — harmless, readable
                float sh = (float) Math.sin(time * 30 + hz.x) * 0.12f;
                rect(cv, hz.x - 0.3f, hz.y - 0.16f, hz.w + 0.6f, 0.16f, 0xFFFF5A4C);
                rect(cv, cxv - 0.14f + sh, hz.y - 0.9f, 0.28f, 0.9f, 0xFF46C93C);
                rect(cv, cxv - 0.75f + sh, hz.y - 1.25f, 0.62f, 0.4f, 0xFF37AC2E);
                rect(cv, cxv + 0.13f + sh, hz.y - 1.25f, 0.62f, 0.4f, 0xFF37AC2E);
            } else {   // the column: segmented thorny stalk, red blossoms, moss-dark bark
                float grow = Math.min(1f, (age - 0.8f) / 0.25f);
                float hgt = 3.5f * grow;
                rect(cv, cxv - 0.32f, hz.y - hgt, 0.64f, hgt, 0xFF4A3520);
                for (float sy = 0.6f; sy < hgt; sy += 0.85f) {
                    float sway = (float) Math.sin(time * 3 + hz.x + sy) * 0.1f;
                    rect(cv, cxv - 0.95f + sway, hz.y - sy - 0.3f, 0.7f, 0.26f, 0xFF46C93C);
                    rect(cv, cxv + 0.25f - sway, hz.y - sy - 0.55f, 0.7f, 0.26f, 0xFF37AC2E);
                    rect(cv, cxv - 0.16f + sway, hz.y - sy - 0.12f, 0.32f, 0.32f, 0xFFFF5A4C);
                }
                rect(cv, cxv - 0.3f, hz.y - hgt - 0.35f, 0.6f, 0.4f, 0xFFFF5A4C);
            }
        }
    }
    // ---------- v0.5 power-up art (original pixel glyphs) ----------
    static final String[] STAR_MAP = {
        ".....Y.....", ".....Y.....", "....YYY....", ".YYYYYYYYY.", "YYYYYLYYYYY",
        ".YYYYYYYYY.", "..YYYYYYY..", "...YY.YY...", "..YY...YY..", "..Y.....Y..",
    };
    static final String[] HEART_MAP = {
        ".RR...RR.", "RWRR.RRRR", "RRRRRRRRR", "RRRRRRRRR",
        ".RRRRRRR.", "..RRRRR..", "...RRR...", "....R....",
    };
    static final String[] BERRY_MAP = {
        "....G....", "...GGG...", "..OOOOO..", ".ORRRRRO.", "ORWRRRRRO",
        "ORRRRRRRO", "ORRRRRRRO", ".ORRRRRO.", "..OOOOO..",
    };
    static java.util.Map<Character, Integer> starPal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('Y', 0xFFFFD23F); m.put('L', 0xFFFFE97A); return m;
    }
    static java.util.Map<Character, Integer> heartPal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('R', 0xFFE63946); m.put('W', 0xFFFF9AA5); return m;
    }
    static java.util.Map<Character, Integer> berryPal() {
        java.util.Map<Character, Integer> m = new java.util.HashMap<>();
        m.put('O', 0xFFFF7A1C); m.put('R', 0xFFE63946); m.put('W', 0xFFFFD9B0); m.put('G', 0xFF46C93C); return m;
    }
    /** A power-up hovering over its surface: pulsing glow + bobbing glyph.
     *  The Heart Capsule wears a silver ring so it reads as a pickup, not a HUD heart. */
    void drawPower(Canvas cv, Power pw) {
        float bob = (float) Math.sin(time * 3f + pw.x * 1.3f) * 0.22f;
        float cy = pw.y - 1.6f + bob;
        int glowCol = pw.kind == PW_STAR ? 0x55FFD23F : pw.kind == PW_HEART ? 0x55E63946 : 0x55FF7A1C;
        p.setColor(glowCol); p.setStyle(Paint.Style.FILL);
        float gr = 1.8f + (float) Math.sin(time * 4f + pw.x) * 0.18f;
        tmpRf.set((pw.x - gr) * C, (cy - gr) * C, (pw.x + gr) * C, (cy + gr) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
        String[] map = pw.kind == PW_STAR ? STAR_MAP : pw.kind == PW_HEART ? HEART_MAP : BERRY_MAP;
        java.util.Map<Character, Integer> pal = pw.kind == PW_STAR ? starPal() : pw.kind == PW_HEART ? heartPal() : berryPal();
        float u = C * 0.32f;
        drawMapSprite(cv, map, pw.x * C - map[0].length() * u / 2f, cy * C - map.length * u / 2f, u, false, pal);
        if (pw.kind == PW_HEART) {
            p.setColor(0xFFD8DEE8); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.15f));
            cv.drawCircle(pw.x * C, cy * C, 1.95f * C, p);
            p.setStyle(Paint.Style.FILL);
        }
        // rising sparkle
        float tw = (time * 1.6f + pw.x) % 1.6f;
        if (tw < 0.8f) {
            float sxp = pw.x - 1.6f, syp = cy + 1.4f - tw * 2.4f;
            rect(cv, sxp, syp, 0.26f, 0.9f, 0xFFFFFFFF); rect(cv, sxp - 0.32f, syp + 0.32f, 0.9f, 0.26f, 0xFFFFFFFF);
        }
    }

    void drawCoinAt(Canvas cv, float cx, float cy) {
        float bob = (float) Math.sin(time * 2.6f + cx * 1.3f) * 0.22f;
        float sq = Math.abs((float) Math.sin(time * 3.2f + cx));
        float wdt = 0.45f + sq * 0.75f;
        rect(cv, cx - wdt / 2, cy - 0.75f + bob, wdt, 1.5f, 0xFFFFD23F);
        rect(cv, cx - wdt / 4, cy - 0.5f + bob, wdt / 2, 1f, 0xFFFFE97A);
        // v0.5 detail: a sparkle glint pops on each coin in turn
        float tw = (time * 1.3f + cx * 0.37f) % 2.6f;
        if (tw < 0.45f) {
            float gx = cx + 0.55f, gy = cy - 0.95f + bob;
            rect(cv, gx, gy, 0.2f, 0.75f, 0xFFFFFFFF);
            rect(cv, gx - 0.27f, gy + 0.27f, 0.75f, 0.2f, 0xFFFFFFFF);
        }
    }
    void drawFlagAt(Canvas cv, float fx, float fy) {
        rect(cv, fx, fy - 11, 0.45f, 11, 0xFFD8DEE8);
        rect(cv, fx - 0.8f, fy - 11.6f, 2f, 1.2f, 0xFFFFD23F);
        // v0.6 polish: the finial cap throws a little sparkle in turn
        float ftw = (time * 1.2f + fx * 0.41f) % 2.9f;
        if (ftw < 0.5f) {
            rect(cv, fx + 0.12f, fy - 12.6f, 0.2f, 0.85f, 0xFFFFFFFF);
            rect(cv, fx - 0.2f, fy - 12.32f, 0.85f, 0.2f, 0xFFFFFFFF);
        }
        // v0.5 detail: the banner waves in three segments and carries a star emblem
        float wv = (float) Math.sin(time * 5) * 0.3f;
        float wv2 = (float) Math.sin(time * 5 + 1.1f) * 0.3f;
        rect(cv, fx + 0.45f, fy - 11 + wv * 0.3f, 3.6f, 1.1f, 0xFF2EC4B6);
        rect(cv, fx + 0.45f, fy - 9.9f + wv2 * 0.3f, 3.2f + wv, 1.1f, 0xFF2EC4B6);
        rect(cv, fx + 0.45f, fy - 8.8f + wv * 0.2f, 2.6f, 1f, 0xFF2EC4B6);
        float eu = C * 0.16f;
        drawMapSprite(cv, STAR_MAP, (fx + 2.25f) * C - STAR_MAP[0].length() * eu / 2f,
                (fy - 9.9f) * C - STAR_MAP.length * eu / 2f, eu, false, starPal());
        rect(cv, fx - 1.4f, fy - 1.1f, 3.2f, 1.1f, 0xFF5A6272);
        rect(cv, fx - 1.4f, fy - 1.1f, 3.2f, 0.3f, 0xFF79839A);
        // v1.1: gear-sealed while the king lives (§1.2) — the banner dims
        // under a slowly turning gear lock. It lifts the moment he falls.
        if (boss.present && !boss.dead) {
            rect(cv, fx + 0.45f, fy - 11.2f, 3.8f, 3.6f, 0xB02A2F3A);
            drawBossGear(cv, fx + 2.3f, fy - 9.4f, 1.0f, time * 1.5f);
        }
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
        if (!b.used) {
            text(cv, "N", b.x + 1.5f, y + 2.25f, 1.7f, 0xFF7A3400, Paint.Align.CENTER);
            // v0.5 detail: a shine sweep glides across live blocks
            float sw = ((time * 0.55f + b.x * 0.13f) % 1.6f) - 0.3f;
            if (sw > 0f && sw < 1f) {
                float sx = b.x + sw * 2.2f;
                rect(cv, sx, y + 0.3f, 0.34f, 2.4f, 0x3DFFFFFF);
                rect(cv, sx + 0.4f, y + 0.3f, 0.16f, 2.4f, 0x26FFFFFF);
            }
        }
    }
    /** v0.9: app icons are CLOUDS in the sky band above the course — a soft
     *  two-tone pixel puff with the icon centred on it, a gentle bob and a
     *  slow +-1 cell drift. Clouds are NOT platforms: nothing collides with
     *  them, and the course below stays clean. The notification badge rides
     *  the cloud. (In the editor the same draw shows where the cloud will
     *  float, so placement is WYSIWYG in x.) */
    void drawIconSpot(Canvas cv, IconSpot s) {
        // World-space path (the editor's WYSIWYG view): nominal position,
        // full size, full opacity — the layer passes below are play-only.
        drawCloudAt(cv, s, cloudX(s), s.cloudY + cloudBob(s), 1f, 255);
    }

    /** v0.98: one icon cloud, drawn at an explicit centre (in whatever
     *  space the canvas is currently in), scaled and faded by its parallax
     *  layer. v1.0: the cloud itself is the RENDERED cloud_wide bitmap
     *  (assets-src/rendered-clouds/WIRING.md) — same centre, same 7.8 x 3.9
     *  silhouette, the icon rides in the bitmap's calm centre saddle. The
     *  v0.98 rect cluster below survives ONLY as the null-bitmap fallback.
     *  layer: 0 FAR / 1 MID / 2 NEAR, -1 = editor (no tint). */
    void drawCloudAt(Canvas cv, IconSpot s, float cx, float cy, float sc, int alpha) {
        drawCloudAt(cv, s, cx, cy, sc, alpha, -1);
    }
    void drawCloudAt(Canvas cv, IconSpot s, float cx, float cy, float sc, int alpha, int layer) {
        float size = 4.3f * sc;
        if (cloudWide != null) {
            bmpPaint.setAlpha(alpha);
            bmpPaint.setColorFilter(layer == 0 ? CLOUD_TINT_FAR : layer == 1 ? CLOUD_TINT_MID : null);
            tmpRf.set((cx - 3.9f * sc) * C, (cy - 1.95f * sc) * C, (cx + 3.9f * sc) * C, (cy + 1.95f * sc) * C);
            cv.drawBitmap(cloudWide, null, tmpRf, bmpPaint);
            bmpPaint.setColorFilter(null);
            bmpPaint.setAlpha(255);
        } else {
            int top = withAlpha(0xFFFFFFFF, alpha), mid = withAlpha(0xFFF4F9FF, alpha);
            int base = withAlpha(0xFFB9CDE6, alpha), shade = withAlpha(0xFF93A9C9, alpha);
            // soft shadow beneath the cluster
            rect(cv, cx - 3.6f * sc, cy + 1.85f * sc, 7.2f * sc, 0.8f * sc, withAlpha(0x2A000000, alpha));
            // shaded base band (the cloud's belly) + main body
            rect(cv, cx - 3.9f * sc, cy + 0.55f * sc, 7.8f * sc, 1.15f * sc, base);
            rect(cv, cx - 3.9f * sc, cy + 1.35f * sc, 7.8f * sc, 0.45f * sc, shade);
            rect(cv, cx - 3.9f * sc, cy - 0.55f * sc, 7.8f * sc, 1.35f * sc, mid);
            // overlapping lobes along the top — the cluster silhouette
            rect(cv, cx - 3.1f * sc, cy - 1.35f * sc, 2.6f * sc, 0.95f * sc, top);
            rect(cv, cx - 0.9f * sc, cy - 2.05f * sc, 3.0f * sc, 1.6f * sc, top);
            rect(cv, cx + 1.7f * sc, cy - 1.5f * sc, 2.5f * sc, 1.1f * sc, top);
            rect(cv, cx - 2.2f * sc, cy - 1.75f * sc, 1.7f * sc, 0.7f * sc, top);
        }
        // the app icon, centred on the cluster
        float ix = cx - size / 2f, iy = cy - size / 2f - 0.25f * sc;
        if (s.app.icon != null) {
            bmpPaint.setAlpha(alpha);
            cv.drawBitmap(s.app.icon, null, bmpDstSet(ix, iy, size), bmpPaint);
            bmpPaint.setAlpha(255);
        } else {
            rect(cv, ix, iy, size, size, withAlpha(th().accent, alpha));
        }
        int nb = notifCountFor(s.app.pkg);   // v0.8 badge, now riding the cloud
        if (nb > 0) drawBadge(cv, (ix + size) * C - C * 0.25f * sc, iy * C + C * 0.35f * sc, nb);
        float tw = (time * 1.4f + s.x) % 1.4f;
        if (tw < 0.7f) {
            float sxp = ix - 0.7f * sc, syp = iy + tw * 2f * sc;
            rect(cv, sxp, syp, 0.28f * sc, 1f * sc, withAlpha(0xFFFFFFFF, alpha));
            rect(cv, sxp - 0.36f * sc, syp + 0.36f * sc, 1f * sc, 0.28f * sc, withAlpha(0xFFFFFFFF, alpha));
        }
        String lbl = s.app.label.length() > 11 ? s.app.label.substring(0, 11) : s.app.label;
        tp.setTextSize(C * 0.92f * sc);
        float lw = tp.measureText(lbl);
        float lblPad = C * 0.2f;   // v0.99 size audit: label backing padding was raw 4px/8px
        rectPx(cv, (cx * C) - lw / 2 - lblPad, (cy + 2.15f * sc) * C, lw + lblPad * 2, C * 1.15f * sc, withAlpha(0x99000000, alpha));
        text(cv, lbl, cx, cy + (2.15f + 0.95f) * sc, 0.92f * sc, withAlpha(0xFFFFFFFF, alpha), Paint.Align.CENTER);
    }
    final RectF cloudDst = new RectF();
    RectF bmpDstSet(float x, float y, float sz) { cloudDst.set(x * C, y * C, (x + sz) * C, (y + sz) * C); return cloudDst; }
    static int withAlpha(int col, int a) {
        if (a >= 255) return col;
        return Color.argb((Color.alpha(col) * a) / 255, Color.red(col), Color.green(col), Color.blue(col));
    }

    /** v0.98: the icon clouds of ONE parallax layer, drawn in screen space
     *  (no canvas transform — positions come from cloudScreenX/Y, the same
     *  functions the tap test uses, so art and hitbox are one thing). */
    void drawIconLayer(Canvas cv, int layer, float cam) {
        float f = LAYER_F[layer];
        for (IconSpot s : spots) {
            if (s.layer != layer) continue;
            float sx = cloudScreenX(s, cam);
            if (sx < -7f || sx > COLS + 7f) continue;   // viewport + margin cull
            drawCloudAt(cv, s, sx, cloudScreenY(s), LAYER_SCALE[layer], LAYER_ALPHA[layer], layer);
        }
    }

    /** v0.98: decorative clouds of one layer (never tappable).
     *  v1.0: RENDERED sprites (rendered-clouds/WIRING.md), picked by the
     *  entry's width — puff < 6 cells, round < 11, long above — drawn
     *  aspect-true with the top edge at the entry's y, per-layer alpha
     *  (150/200/255) and the same multiply tints as the icon clouds. The
     *  old two-rect puffs remain only as the null-bitmap fallback. */
    void drawDecoLayer(Canvas cv, int layer, float cam) {
        float f = LAYER_F[layer];
        boolean art = cloudPuff != null && cloudRound != null && cloudLong != null;
        int col = layer == 0 ? 0x8FBFD4F2 : layer == 1 ? 0xC9E4EEFB : 0xF2FFFFFF;
        int colTop = layer == 0 ? 0xA8D6E6FA : layer == 1 ? 0xDDF2F8FF : 0xFFFFFFFF;
        int alpha = layer == 0 ? 150 : layer == 1 ? 200 : 255;
        for (float[] dc : deco) {
            if ((int) dc[4] != layer) continue;
            float sx = dc[0] - cam * f;
            if (sx < -16f || sx > COLS + 16f) continue;   // v1.0: cull widened for cloud_long (WIRING.md)
            float w = dc[2], y = dc[1];
            if (art) {
                Bitmap b = w < 6f ? cloudPuff : w < 11f ? cloudRound : cloudLong;
                float asp = w < 6f ? 1.50f : w < 11f ? 1.25f : 3.50f;
                bmpPaint.setAlpha(alpha);
                bmpPaint.setColorFilter(layer == 0 ? CLOUD_TINT_FAR : layer == 1 ? CLOUD_TINT_MID : null);
                tmpRf.set(sx * C, y * C, (sx + w) * C, (y + w / asp) * C);
                cv.drawBitmap(b, null, tmpRf, bmpPaint);
                bmpPaint.setColorFilter(null);
                bmpPaint.setAlpha(255);
            } else {
                rect(cv, sx, y, w, 1.5f, col);
                rect(cv, sx + w * 0.18f, y - 0.95f, w * 0.55f, 0.95f, colTop);
                rect(cv, sx + w * 0.55f, y - 0.6f, w * 0.3f, 0.6f, colTop);
                rect(cv, sx, y + 1.5f, w, 0.45f, col);
            }
        }
    }

    /** v1.0: the rendered cloud_bank as the NEAR bottom framing
     *  (rendered-clouds/WIRING.md): tiles of ~14 x 5.25 cells scroll at
     *  the NEAR factor (0.85x), anchored so the bank's dense bottom edge
     *  (at ~75% of the sprite) sits on the ground line and the body hangs
     *  below it. Full strength in Sky Circuit (zone index 2, whose NEAR
     *  layer IS cloud banks); a faint ground mist in the other zones.
     *  Seam discipline from v0.97: tile x snapped to whole pixels,
     *  neighbours overlapped by 1px — the join hides in the puffs. */
    void drawCloudBank(Canvas cv, float cam, boolean full) {
        if (cloudBank == null) return;
        float tw = 14f * C, thgt = 5.25f * C;
        float off = (cam * LAYER_F[2] * C) % tw;
        if (off < 0) off += tw;
        float x = Math.round(-off) - tw;
        float top = (groundY - 3.94f) * C;
        bmpPaint.setAlpha(full ? 235 : 120);
        bmpPaint.setColorFilter(CLOUD_TINT_BANK);
        for (; x < W; x += tw - 1f) {
            tmpRf.set(x, top, x + tw, top + thgt);
            cv.drawBitmap(cloudBank, null, tmpRf, bmpPaint);
        }
        bmpPaint.setColorFilter(null);
        bmpPaint.setAlpha(255);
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
        // v1.2 Phase A props (zone-independent): the DOOR (3 wide x 5
        // high, ▲ claims it in Phase B), the warp TUBE (rides in Phase B),
        // and the STAR SHARD (a floating crystal; pickups land in Phase B).
        if (pr.type == 10) {   // door
            rect(cv, x, y - 5f, 3f, 5f, 0xFF6B4226);
            rect(cv, x + 0.25f, y - 4.75f, 2.5f, 4.5f, 0xFF8A5A2E);
            rect(cv, x + 0.5f, y - 4.5f, 2f, 1.9f, 0xFF6B4226);
            rect(cv, x + 0.5f, y - 2.3f, 2f, 1.9f, 0xFF6B4226);
            rect(cv, x + 2.15f, y - 2.6f, 0.32f, 0.32f, 0xFFFFD23F);   // knob
            rect(cv, x + 0.9f, y - 5.6f, 1.2f, 0.55f, 0xFFFFD23F);     // the ▲ plaque (claims the door in Phase B)
            return;
        }
        if (pr.type == 11) {   // warp tube: green pipe, 3 wide x 4 high
            rect(cv, x - 0.25f, y - 4f, 3.5f, 1.1f, 0xFF2F9E44);
            rect(cv, x - 0.25f, y - 4f, 3.5f, 0.35f, 0xFF69DB7C);
            rect(cv, x, y - 2.9f, 3f, 2.9f, 0xFF37B24D);
            rect(cv, x + 0.3f, y - 2.9f, 0.5f, 2.9f, 0xFF69DB7C);
            return;
        }
        if (pr.type == 12) {   // star shard: a gold crystal star, gently bobbing
            float bob = (float) Math.sin(time * 2.2f + pr.ph) * 0.22f;
            drawStarShape(cv, (x + 1f) * C, (y - 2f + bob) * C, C * 0.95f, 0xFFFFD23F);
            drawStarShape(cv, (x + 1f) * C, (y - 2f + bob) * C, C * 0.45f, 0xFFFFF3B0);
            return;
        }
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
        if (e.state == 5 || e.state == 7) return;   // gone / carried (hero draws it overhead)
        float feet = e.feetY(time) + (e.state == 8 ? e.deadDy : 0);
        if (e.state == 8) {   // v0.5 defeated: upside-down, flipping off the screen
            cv.save();
            cv.translate(0, 2f * (feet - 1.9f) * C);
            cv.scale(1f, -1f);
            drawEnemyBody(cv, e, feet);
            cv.restore();
            return;
        }
        drawEnemyBody(cv, e, feet);
    }
    void drawEnemyBody(Canvas cv, Enemy e, float feet) {
        if (e.kind == EK_BOT) { drawBot(cv, e, feet); return; }
        if (e.state == 1 || e.state == 2) {
            // v0.5: a still shell about to wake (last 2s) wobbles as a warning
            float wx = e.x + (e.state == 1 && e.stateT < 2f ? (float) Math.sin(time * 26) * 0.09f : 0f);
            drawTurtle(cv, wx, e.surfY, e.dir, e.state, e.legPh);
            return;
        }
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
        // v0.6 polish: a subtle walk bob (matches the turtle family's leg bob)
        float x = e.x, top = feet - 3.6f + (e.state == 0 ? (float) Math.sin(e.legPh * 2f) * 0.05f : 0f);
        boolean down = e.state == 4, spikes = e.state == 3;
        p.setColor(0x30000000); p.setStyle(Paint.Style.FILL);
        tmpRf.set(x * C, (feet - 0.3f) * C, (x + 4.4f) * C, (feet + 0.25f) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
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
        // v0.6 polish: thin pixel frame around the HUD bar — teal top line,
        // stepped gold corners, a hairline inner shadow under the gold seam
        rectPx(cv, 0, 0, W, Math.max(2f, C * 0.15f), th().accent);   // v0.99 size audit: was a raw 3px line
        rectPx(cv, 0, 0, C * 1.1f, C * 0.42f, th().accent2);
        rectPx(cv, 0, 0, C * 0.42f, C * 1.1f, th().accent2);
        rectPx(cv, W - C * 1.1f, 0, C * 1.1f, C * 0.42f, th().accent2);
        rectPx(cv, W - C * 0.42f, 0, C * 0.42f, C * 1.1f, th().accent2);
        rectPx(cv, 0, 5f * C, W, 2, 0x33000000);
        int zone = curLevel / 4 + 1, lvl = curLevel % 4 + 1;
        text(cv, "WORLD " + zone + "-" + lvl, 1.2f, 2f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        text(cv, LEVELS[curLevel].name.toUpperCase(Locale.US), 1.2f, 4.05f, 1.05f, 0xFF9FD8FF, Paint.Align.LEFT);
        rect(cv, COLS * 0.40f, 1.05f, 0.95f, 0.95f, 0xFFFFD23F);
        rect(cv, COLS * 0.40f + 0.18f, 1.23f, 0.59f, 0.59f, 0xFFFFE97A);
        text(cv, "x " + coins, COLS * 0.40f + 1.25f, 2f, 1.5f, 0xFFFFD23F, Paint.Align.LEFT);
        text(cv, "SCORE", COLS * 0.60f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, battery < 0 ? "--%" : battery + "%", COLS * 0.60f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        String clk = clockText();   // v0.99 audit: cached per minute (was a new SimpleDateFormat + Date every frame)
        text(cv, "TIME", COLS * 0.76f, 2f, 1.15f, 0xFF9FB6D8, Paint.Align.LEFT);
        text(cv, clk, COLS * 0.76f, 4.05f, 1.5f, 0xFFFFFFFF, Paint.Align.LEFT);
        // v0.95: HUD tap targets — battery block (under SCORE) + clock block
        hudBattRect.set(COLS * 0.585f * C, C * 0.5f, COLS * 0.585f * C + C * 5.4f, C * 4.9f);
        hudClockRect.set(COLS * 0.745f * C, C * 0.5f, COLS * 0.745f * C + C * 4.6f, C * 4.9f);
        for (int i = 0; i < 5; i++) drawHeart(cv, COLS - 8.55f + i * 1.55f, 2.6f, i < hearts);   // v0.5: up to 5 hearts (Heart Capsule)
        // v1.2 (§1.5): gear charge pips at the LEFT end of the hearts row —
        // a shield while the Aegis is armed, a star while the Anchor is
        // unspent. The row's right end stays exactly where hearts live.
        if (aiMode == 0 && !testMode) {
            float pipX = COLS - 10.6f;
            if (gearOwned[G_AEGIS]) {
                int sc = aegisArmed ? 0xFF7FB2E5 : 0xFF3A4356;
                rect(cv, pipX, 1.55f, 1.15f, 0.7f, sc); rect(cv, pipX + 0.16f, 2.25f, 0.83f, 0.5f, sc); rect(cv, pipX + 0.4f, 2.75f, 0.35f, 0.4f, sc);
                pipX -= 1.85f;
            }
            if (gearOwned[G_ANCHOR])
                drawStarShape(cv, (pipX + 0.55f) * C, 2.35f * C, C * 0.58f, anchorUsed ? 0xFF3A4356 : 0xFFB388FF);
        }
        // v0.4 progress bar: hero position through the level, flag at the end
        float pbW = W * 0.92f, pbX = W * 0.04f, pbY = C * 5.35f, pbH = C * 0.55f;
        float pbFr = Math.max(1f, C * 0.1f);   // v0.99 size audit: progress-bar frame/ticks were raw 2px/1px
        rectPx(cv, pbX - pbFr, pbY - pbFr, pbW + pbFr * 2, pbH + pbFr * 2, 0xD9101018);
        rectPx(cv, pbX, pbY, pbW, pbH, 0xFF232A3A);
        float frac = worldW > 0 ? Math.max(0, Math.min(1f, hx / worldW)) : 0;
        rectPx(cv, pbX, pbY, pbW * frac, pbH, th().accent);
        for (int sIdx = 1; sIdx < 5; sIdx++) rectPx(cv, pbX + pbW * sIdx / 5f - pbFr / 2f, pbY, pbFr, pbH, 0xFF9FB6D8);
        float dotX = pbX + pbW * frac;
        // v0.96: the progress marker is the CURRENT hero's PORTRAIT, clipped
        // to a gold-ringed circle on the bar. Portraits are full-body
        // renders, so the portrait is drawn tall with its top at the
        // circle's top — the clip keeps the head + shoulders.
        Bitmap headBmp = castPortrait[heroChar];
        float headD = C * 1.15f, headCy = pbY + pbH / 2f;
        if (headBmp != null) {
            headClip.reset();
            headClip.addCircle(dotX, headCy, headD / 2f, android.graphics.Path.Direction.CW);
            cv.save();
            cv.clipPath(headClip);
            float ph = headD * 2.4f, pw = ph * headBmp.getWidth() / (float) headBmp.getHeight();
            bmpSrc.set(0, 0, headBmp.getWidth(), headBmp.getHeight());
            bmpDst.set(dotX - pw / 2f, headCy - headD / 2f, dotX + pw / 2f, headCy - headD / 2f + ph);
            cv.drawBitmap(headBmp, bmpSrc, bmpDst, bmpPaint);
            cv.restore();
            p.setColor(0xFFFFD23F); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(2f, C * 0.07f));
            cv.drawCircle(dotX, headCy, headD / 2f, p);
            p.setStyle(Paint.Style.FILL);
        } else {   // decode-failure fallback: the old tinted rect head
            int headCol = heroChar == CH_BOLT ? 0xFF37E0C8 : heroChar == CH_NOVA ? 0xFFF59E42
                    : heroChar == CH_GEAR ? 0xFF3E9B4F : heroChar == CH_VEX ? 0xFF5A2E8C : 0xFF2EC4B6;
            rectPx(cv, dotX - C * 0.34f, pbY + pbH * 0.18f, C * 0.68f, C * 0.52f, heroChar == CH_BOLT ? 0xFFB9C4CC : 0xFFF2C49B);
            rectPx(cv, dotX - C * 0.42f, pbY - C * 0.30f, C * 0.84f, C * 0.34f, headCol);
            rectPx(cv, dotX - C * 0.52f, pbY + C * 0.02f, C * 1.04f, C * 0.16f, headCol);
        }
        if (inRoom) {   // v1.3: in a room the bar's end wears a door, not the flag
            rectPx(cv, pbX + pbW - C * 0.62f, pbY - C * 0.95f, C * 1.05f, C * 1.5f, 0xFF8A5A2B);
            rectPx(cv, pbX + pbW - C * 0.62f, pbY - C * 0.95f, C * 1.05f, C * 0.22f, 0xFFFFD23F);
        } else {
            rectPx(cv, pbX + pbW - C * 0.55f, pbY - C * 0.85f, C * 0.28f, C * 0.85f, 0xFFD8DEE8);
            rectPx(cv, pbX + pbW - C * 0.27f, pbY - C * 0.85f, C * 0.85f, C * 0.5f, 0xFFFFD23F);
        }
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
                if (a != null) { IconSpot s = new IconSpot(); s.app = a; s.x = o.x; s.y = o.y; s.cloudY = cloudYFor(o.x); drawIconSpot(cv, s); }   // v0.9: cloud at the sky band
                break;
            }
            case O_CLIMB: drawClimbWall(cv, o.x, o.y, o.x + o.w, o.y + o.variant); break;
            case O_GEAR_GATE:   // v1.2: closed form in the editor (TEST renders it open, tagged)
                drawGearGateShape(cv, o.x, o.y - 5f, o.x + o.w, o.y, Math.max(0, Math.min(7, o.variant)), false);
                break;
            case O_DOOR: drawDoorShape(cv, o.x, o.y, zone, false); break;   // v1.3: the real door everywhere
            case O_TUBE: {   // v1.6: the editor glyph stays the pipe prop; play draws the real tube
                Prop pr = new Prop(); pr.x = o.x; pr.y = o.y; pr.type = 11; pr.ph = o.x; drawProp(cv, pr, zone); break;
            }
            case O_SHARD: {   // v1.3: the real pickup (glint suppressed in the editor via edit=true path)
                ShardR sr2 = new ShardR(); sr2.x = o.x; sr2.y = o.y; drawShardPickup(cv, sr2, true); break;
            }
            case O_CHEST: {   // v1.3
                ChestR cr = new ChestR(); cr.x = o.x; cr.y = o.y; cr.reward = Math.max(0, Math.min(3, o.variant)); cr.param = (int) o.rng;
                drawChestShape(cv, cr); break;
            }
            case O_CRACK: {
                Plat cp = new Plat(); cp.x = o.x; cp.y = o.y; cp.w = o.w; cp.cracked = true;
                drawPlatform(cv, cp, d);
                drawCracks(cv, cp);
                break;
            }
            case O_FLAG: drawFlagAt(cv, o.x, o.y); break;
            case O_START: drawStartMarker(cv, o.x, o.y); break;
            case O_COIN: drawCoinAt(cv, o.x, o.y); break;
            case O_STAR: case O_HEART: case O_BERRY: {
                Power tpw = new Power();
                tpw.kind = o.type == O_STAR ? PW_STAR : o.type == O_HEART ? PW_HEART : PW_BERRY;
                tpw.x = 1.6f; tpw.y = 3.2f;
                drawPower(cv, tpw);
                break;
            }
            case O_GROUND: {
                rect(cv, 0, 0.6f, o.w, 0.9f, 0xFF46C93C);
                rect(cv, 0, 1.5f, o.w, 1.3f, 0xFF6B4226);
                rect(cv, 0, 2.8f, o.w, 0.4f, 0xFF4E2E18);
                break;
            }
        }
    }

    /** v0.5 editor draw: the level lives in the viewport (editor camera
     *  edCamX); the top menu band sits INSIDE the viewport's safe area;
     *  everything else — minimap, hint, contextual buttons, tray — lives in
     *  the deck below. Nothing builder-related touches the screen edges or
     *  the play HUD bar. */
    void drawEditor(Canvas cv) {
        layoutEditor();
        // v1.9 (§3.7): the TEST long-press arms at 600ms, checked on the frame
        if (edTestHeld && !edTestLpFired && System.currentTimeMillis() - edTestDownMs >= 600) {
            edTestLpFired = true; edTap();
            if (testSpawnSet) { testSpawnSet = false; spawnPlacing = false; showToast("SPAWN MARKER CLEARED — TEST STARTS AT THE HERO START"); }
            else { spawnPlacing = true; showToast("TAP WHERE THE HERO SHOULD START"); }
        }
        // v1.9 (§3.11): a long-press on a customized picker slot starts a duplicate
        if (pickerOpen && pickerMode == 0 && pickerDownIdx >= 0 && !pickerLpFired
                && System.currentTimeMillis() - pickerDownMs >= 550 && customSet.contains(pickerDownIdx)) {
            pickerLpFired = true;
            int src = pickerDownIdx; pickerDownIdx = -1;
            pickerMode = 1; pickerSource = src;
            edTap(); showToast("DUPLICATE LEVEL " + (src + 1) + " — TAP A SLOT TO COPY IT TO");
        }
        if (edPanDir != 0) edCamX = clampEdCam(edCamX + edPanDir * 1.15f);
        trayAnim += ((trayOpen ? 1f : 0f) - trayAnim) * 0.22f;
        // v1.8 (§3.13): the debounced autosave draft, checked on the frame
        if (edDirty && edDraftDueMs > 0 && System.currentTimeMillis() >= edDraftDueMs && !edDraftWriting) {
            edDraftDueMs = 0;
            writeDraftAsync();
        }
        cv.save();
        cv.clipRect(0, 0, W, viewH);
        // v1.8 (§3.6): the zoom transform wraps ONLY the world layer. The
        // sky pre-fill covers the corners a zoom-out leaves behind; every
        // world draw below already computes px from (x - edCamX) * C, so
        // no draw code changes — the transform does the work.
        rectPx(cv, 0, 0, W, viewH, runDef != null ? runDef.skyB : LEVELS[editLevel].skyB);   // v1.9: the meta theme's sky (§3.9)
        cv.save();
        cv.translate(W / 2f, viewH / 2f);
        cv.scale(edZoom, edZoom);
        cv.translate(-W / 2f, -viewH / 2f);
        drawScene(cv, true);
        // half-cell grid overlay (verticals track the editor camera)
        p.setColor(0x14FFFFFF); p.setStyle(Paint.Style.FILL);
        for (float gx = (float) Math.floor(edCamX); gx <= edCamX + edVisibleCells(); gx += 2) rectPx(cv, (gx - edCamX) * C, 0, 1, viewH / edZoom + C, 0x14FFFFFF);
        for (float gy = 6; gy <= rows; gy += 2) rectPx(cv, -C, gy * C, W + 2 * C, 1, 0x10FFFFFF);
        // selection outlines (world coords, editor camera): the primary in
        // gold, every other set member in the zone accent (§3.2)
        cv.save();
        cv.translate(-edCamX * C, 0);
        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 5);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
        for (int mi : edSelSet) {
            if (mi == edSel || mi < 0 || mi >= edObjs.size()) continue;
            float[] b = bboxOf(edObjs.get(mi));
            p.setColor(edAccent());
            cv.drawRect((b[0] - 0.3f) * C, (b[1] - 0.3f) * C, (b[0] + b[2] + 0.3f) * C, (b[1] + b[3] + 0.3f) * C, p);
        }
        if (edSel >= 0 && edSel < edObjs.size()) {
            LObj sel = edObjs.get(edSel);
            float[] b = bboxOf(sel);
            p.setColor(Color.argb(140 + (int) (100 * pulse), 255, 210, 63));
            cv.drawRect((b[0] - 0.3f) * C, (b[1] - 0.3f) * C, (b[0] + b[2] + 0.3f) * C, (b[1] + b[3] + 0.3f) * C, p);
        }
        p.setStyle(Paint.Style.FILL);
        // v1.8 (§3.2): the marquee box, zone-accent, while it is being dragged
        if (mqActive) {
            float lx = Math.min(mqX0, mqX1), rx = Math.max(mqX0, mqX1);
            float ty2 = Math.min(mqY0, mqY1), by2 = Math.max(mqY0, mqY1);
            rect(cv, lx, ty2, rx - lx, by2 - ty2, 0x2E000000 | (edAccent() & 0x00FFFFFF));
            p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f);
            cv.drawRect(lx * C, ty2 * C, rx * C, by2 * C, p);
            p.setStyle(Paint.Style.FILL);
        }
        // v1.8 (§3.4): the fill preview — the very objects the release
        // would commit (buildFillObjs is shared, so the preview never lies)
        if (fillActive && armedLib != null) {
            List<LObj> prev = buildFillObjs(armedLib, fillX0, fillY0, fillX1, fillY1);
            for (LObj o : prev) {
                float[] b = bboxOf(o);
                rect(cv, b[0], b[1], b[2], b[3], 0x38000000 | (edAccent() & 0x00FFFFFF));
            }
            if (prev.size() <= 12) for (LObj o : prev) drawObjStandalone(cv, o);
        }
        // v1.8 (§3.3): the paste ghost follows the finger while armed
        if (pasteArmed && pressActive && pressY < viewH && !edClip.isEmpty()) {
            float dx = snap(edCellX(pressX)) - edClipOX, dy = snap(edCellY(pressY)) - edClipOY;
            for (LObj src : edClip) {
                LObj g = src.copy(); g.x += dx; g.y += dy;
                float[] b = bboxOf(g);
                rect(cv, b[0], b[1], b[2], b[3], 0x3000E5FF);
                drawObjStandalone(cv, g);
            }
        }
        // v1.9 (§3.5): the stamp ghost — the whole chunk, accent-tinted
        if (stampArmed >= 0 && pressActive && pressY < viewH) {
            StampDef sd = STAMPS.get(stampArmed);
            float[] or = stampOrigin(sd, edCellX(pressX), edCellY(pressY));
            for (LObj src : sd.objs) {
                LObj g = src.copy(); g.x += or[0]; g.y += or[1];
                if (g.type == O_GROUND) g.y = groundY;
                float[] b = bboxOf(g);
                rect(cv, b[0], b[1], b[2], b[3], 0x38000000 | (edAccent() & 0x00FFFFFF));
                drawObjStandalone(cv, g);
            }
        }
        // v1.9 (§3.7): the spawn marker — a pulsing hero-start ghost in
        // the space it belongs to (course, or the room being edited)
        if (testSpawnSet && (spawnRoom < 0) != edRoomMode && (spawnRoom < 0 || spawnRoom == edRoomId)) {
            float pulse2 = 0.5f + 0.5f * (float) Math.sin(time * 5);
            p.setColor(Color.argb(140 + (int) (100 * pulse2), 46, 196, 182));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f);
            cv.drawRect((spawnX - 1.6f) * C, (spawnY - 5f) * C, (spawnX + 1.6f) * C, spawnY * C, p);
            p.setStyle(Paint.Style.FILL);
            text(cv, "▼ SPAWN", spawnX, spawnY - 5.6f, 0.95f, 0xFF2EC4B6, Paint.Align.CENTER);
        }
        // v1.9 (§3.8): the VERIFY locate flash — the stranded object's outline
        if (flashObj >= 0 && flashObj < edObjs.size() && System.currentTimeMillis() < flashUntilMs) {
            float[] b = bboxOf(edObjs.get(flashObj));
            float pulse3 = 0.5f + 0.5f * (float) Math.sin(time * 9);
            p.setColor(Color.argb(160 + (int) (90 * pulse3), 255, 107, 107));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.5f);
            cv.drawRect((b[0] - 0.5f) * C, (b[1] - 0.5f) * C, (b[0] + b[2] + 0.5f) * C, (b[1] + b[3] + 0.5f) * C, p);
            p.setStyle(Paint.Style.FILL);
        }
        cv.restore();
        // drag ghost: snap highlight + the object itself at the snapped position
        if ((dragMode == 1 && dragLib != null && dragMoved) || (dragMode == 3 && dragApp != null && dragMoved)) {
            LObj ghost = dragMode == 3
                    ? new LObj(O_APP, snap(edCellX(dragPx)), snap(edCellY(dragPy)))
                    : objFromLib(dragLib, edCellX(dragPx), edCellY(dragPy));
            if (dragMode == 3) { ghost.pkg = dragApp.pkg; ghost.cls = dragApp.cls; }
            float[] gb = bboxOf(ghost);
            cv.save();
            cv.translate(-edCamX * C, 0);
            rect(cv, gb[0], gb[1], gb[2], gb[3], 0x38000000 | (edAccent() & 0x00FFFFFF));
            p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
            cv.drawRect(gb[0] * C, gb[1] * C, (gb[0] + gb[2]) * C, (gb[1] + gb[3]) * C, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x38000000);
            tmpRf.set(gb[0] * C, (gb[1] + gb[3] - 0.3f) * C, (gb[0] + gb[2]) * C, (gb[1] + gb[3] + 0.3f) * C); cv.drawOval(tmpRf, p);   // v0.99 audit: scratch rect
            drawObjStandalone(cv, ghost);
            cv.restore();
        }
        cv.restore();
        // v1.8 (§3.6): zoom cluster — chrome, drawn OUTSIDE the transform
        pixelButtonAt(cv, edBtnZoomOut, "−", th().pill, 0xFFFFFFFF);
        rectPx(cv, edZoomBox.left, edZoomBox.top, edZoomBox.width(), edZoomBox.height(), th().panel);
        p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f);
        cv.drawRect(edZoomBox.left, edZoomBox.top, edZoomBox.right, edZoomBox.bottom, p);
        p.setStyle(Paint.Style.FILL);
        String zl = edZoom == Math.round(edZoom) ? (Math.round(edZoom) + ".0×") : (Math.round(edZoom * 10) / 10f + "×");
        textPx(cv, zl, edZoomBox.centerX(), edZoomBox.top + edZoomBox.height() * 0.68f, C * 1.15f, th().panelText, Paint.Align.CENTER);
        pixelButtonAt(cv, edBtnZoomIn, "+", th().pill, 0xFFFFFFFF);
        drawEditorTopBar(cv);
        // reserved builder deck space below the level
        rectPx(cv, 0, viewH, W, H - viewH, th().deckBg);
        rectPx(cv, 0, viewH, W, Math.max(2f, C * 0.2f), th().accent);   // v0.99 size audit: seam was raw 4px
        drawEditorDeck(cv);
        if (trayOpen) drawTray(cv);
        if (edSettingsOpen) drawEdSettings(cv);   // v1.9 panels (§3.9/§3.11/§3.8)
        if (pickerOpen) drawPicker(cv);
        if (verifyOpen) drawVerify(cv);
        if (modal != null) drawModal(cv);
    }

    /** v1.8 (§2.3): the top band is kit chrome now — a shallow panel strip
     *  in th() colours with a zone-accent underline, kit buttons with real
     *  press states, and REDO beside UNDO (§3.1). Same geometry as v0.5:
     *  PREV / title / NEXT ... UNDO / REDO / RESET, all one tap. */
    void drawEditorTopBar(Canvas cv) {
        rectPx(cv, 0, C * 1.5f, W, C * 3.9f, th().panel);
        rectPx(cv, 0, C * 1.5f, W, C * 0.22f, th().edge2);
        rectPx(cv, 0, C * 5.4f, W, 3, edAccent());   // the zone owns the underline (§2.3)
        kitBolt(cv, C * 0.55f, C * 2.05f); kitBolt(cv, W - C * 0.55f, C * 2.05f);
        pixelButtonAt(cv, edBtnPrev, "<", th().pill, 0xFFFFFFFF);
        String title = edTitleText();   // v1.9: the meta name when the author set one (§3.9)
        tp.setTextSize(C * 1.28f);
        textPx(cv, title, C * 4.6f, edBtnPrev.top + edBtnPrev.height() * 0.68f, C * 1.28f, th().panelText, Paint.Align.LEFT);
        pixelButtonAt(cv, edBtnNext, ">", th().pill, 0xFFFFFFFF);
        pixelButtonAt(cv, edBtnSettings, "⚙", th().accent2, th().inkOnAccent);   // v1.9 (§3.9)
        pixelButtonAt(cv, edBtnUndo, "UNDO", th().accent, th().inkOnAccent);
        pixelButtonAt(cv, edBtnRedo, "REDO", th().accent2, th().inkOnAccent);
        pixelButtonAt(cv, edBtnReset, "RESET", th().btnWarn, 0xFFFFFFFF);
    }

    void pixelButtonAt(Canvas cv, RectF r, String label, int bg, int fg) {
        if (r.width() <= 0) return;
        pixelButton(cv, r, r.left, r.top, r.width(), r.height(), label, bg, fg);   // v0.99 audit: was a throwaway new RectF per call
    }

    /** v1.8 (§2.4): the mascot speech bubble — the designed hero's portrait
     *  in a round chip + a rounded bubble carrying the hint line. One voice
     *  for the whole builder: hints, coach tips, and (later) reports. */
    void drawMascotBubble(Canvas cv) {
        float bx = C * 0.6f, by = viewH + C * 3.32f, bw = W - C * 1.2f, bh = C * 1.58f;
        roundRectPx(cv, bx, by, bw, bh, C * 0.7f, th().panel);
        p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f);
        cv.drawRoundRect(bx, by, bx + bw, by + bh, C * 0.7f, C * 0.7f, p);
        p.setStyle(Paint.Style.FILL);
        // portrait chip: the level's designed hero, clipped to a circle
        float chipR = C * 0.72f, chipX = bx + C * 0.85f, chipY = by + bh / 2f;
        Bitmap port = castPortrait[customDesignChar(editLevel)];   // v1.9 (§2.4): the meta hero wears the mascot chip
        if (port != null) {
            cv.save();
            edClipPath.reset();
            edClipPath.addCircle(chipX, chipY, chipR, android.graphics.Path.Direction.CW);
            cv.clipPath(edClipPath);
            float ph2 = chipR * 2.6f;
            tmpRf.set(chipX - chipR, chipY - chipR * 1.15f, chipX + chipR, chipY - chipR * 1.15f + ph2);
            cv.drawBitmap(port, null, tmpRf, null);
            cv.restore();
        } else {
            circlePx(cv, chipX, chipY, chipR, edAccent());
        }
        p.setColor(th().accent2); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f);
        cv.drawCircle(chipX, chipY, chipR, p);
        p.setStyle(Paint.Style.FILL);
        // the line itself, shrunk to fit the bubble if it runs long
        String hint = edHint();
        float ts = C * 0.98f;
        tp.setTextSize(ts);
        float maxW = bw - C * 2.2f;
        while (tp.measureText(hint) > maxW && ts > C * 0.6f) { ts -= C * 0.06f; tp.setTextSize(ts); }
        textPx(cv, hint, bx + C * 1.85f, by + bh / 2f + ts * 0.36f, ts, th().panelText, Paint.Align.LEFT);
    }
    /** v1.8 (§2.1): the PLACE | MARQUEE | FILL segmented control. The armed
     *  segment wears the zone accent; PASTE's DONE parks at the right. */
    void drawToolRow(Canvas cv) {
        RectF[] segs = {edToolPlace, edToolMarquee, edToolFill};
        String[] names = {"PLACE", "MARQUEE", "FILL"};
        for (int i = 0; i < 3; i++) {
            boolean on = edTool == i;
            RectF r = segs[i];
            boolean pressed = pressActive && r.contains(pressX, pressY);
            int face = on ? edAccent() : th().pill;
            if (pressed) face = darken(face, 0.74f);
            roundRectPx(cv, r.left, r.top, r.width(), r.height(), C * 0.5f, face);
            if (on) {
                p.setColor(th().accent2); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3f);
                cv.drawRoundRect(r.left, r.top, r.right, r.bottom, C * 0.5f, C * 0.5f, p);
                p.setStyle(Paint.Style.FILL);
            }
            textPx(cv, names[i], r.centerX(), r.top + r.height() * 0.68f, C * 1.05f, 0xFFFFFFFF, Paint.Align.CENTER);
        }
        if (pasteArmed || stampArmed >= 0) pixelButtonAt(cv, edBtnPasteDone, "DONE", th().btnOk, 0xFFFFFFFF);
        else pixelButtonAt(cv, edBtnVerify, "VERIFY ✓", th().btnB, 0xFFFFFFFF);   // v1.9 (§3.8)
    }

    /** v0.5 deck, v1.8 chrome: pan buttons + minimap, the mascot bubble,
     *  the tool row, then the contextual state row (browse / selection /
     *  multi / room). All kit buttons in th() colours — no flat hexes. */
    void drawEditorDeck(Canvas cv) {
        pixelButtonAt(cv, edBtnPanL, "< PAN", th().pill, 0xFFFFFFFF);
        pixelButtonAt(cv, edBtnPanR, "PAN >", th().pill, 0xFFFFFFFF);
        drawMinimap(cv);
        drawMascotBubble(cv);
        drawToolRow(cv);
        if (trayOpen) return;
        if (edSelSet.size() >= 2) {
            // v1.8 (§2.2): MULTI state
            String[] labels = {"DEL", "DUP", "FLIP", "COPY", "DONE"};
            int[] cols = {th().btnWarn, th().btnOk, th().accent, th().btnB, th().accent};
            RectF[] tb = {tbDel, tbDup, tbFlip, tbCopy, edBtnDone};
            for (int i = 0; i < labels.length; i++) pixelButtonAt(cv, tb[i], labels[i], cols[i], i == 0 ? 0xFFFFFFFF : th().inkOnAccent);
        } else if (edSel >= 0 && edSel < edObjs.size()) {
            boolean sr = tbRoom.width() > 0;   // v1.3: the ROOM/EXIT button joins for doors / ROOM mode
            String[] labels = sr ? new String[]{"DEL", "FLIP", "VAR", "DUP", "COPY", edRoomMode ? "EXIT" : "ROOM", "W-", "W+", "DONE"}
                    : new String[]{"DEL", "FLIP", "VAR", "DUP", "COPY", "W-", "W+", "DONE"};
            int[] cols = sr ? new int[]{th().btnWarn, th().accent, th().accent2, th().btnOk, th().btnB, th().btnA, th().pill, th().pill, th().accent}
                    : new int[]{th().btnWarn, th().accent, th().accent2, th().btnOk, th().btnB, th().pill, th().pill, th().accent};
            RectF[] tb = sr ? new RectF[]{tbDel, tbFlip, tbVar, tbDup, tbCopy, tbRoom, tbWm, tbWp, edBtnDone}
                    : new RectF[]{tbDel, tbFlip, tbVar, tbDup, tbCopy, tbWm, tbWp, edBtnDone};
            for (int i = 0; i < labels.length; i++) pixelButtonAt(cv, tb[i], labels[i], cols[i], i == 0 || i == 2 ? 0xFFFFFFFF : th().inkOnAccent);
        } else {
            pixelButtonAt(cv, edBtnSave, edDirty ? "SAVE *" : "SAVE", th().accent2, th().inkOnAccent);
            pixelButtonAt(cv, edBtnExit, "EXIT", th().pill, 0xFFFFFFFF);
            if (edRoomMode) pixelButtonAt(cv, tbRoom, "EXIT ROOM", th().btnA, 0xFFFFFFFF);   // v1.3
        }
        pixelButtonAt(cv, edBtnLib, "+ LIBRARY", th().accent, th().inkOnAccent);
        pixelButtonAt(cv, edBtnTest, spawnPlacing ? "TAP LEVEL…" : testSpawnSet ? "TEST ▶ HERE" : "TEST", th().btnOk, 0xFFFFFFFF);   // v1.9 (§3.7)
        pixelButtonAt(cv, edBtnWatch, "WATCH", th().btnA, 0xFFFFFFFF);
        if (!edClip.isEmpty() && edSelSet.size() < 2 && (edSel < 0 || edSel >= edObjs.size()))
            pixelButtonAt(cv, edBtnPaste, pasteArmed ? "PASTE ●" : "PASTE", th().btnB, 0xFFFFFFFF);
    }

    /** Minimap: the whole (possibly 270-cell) level as tiny blocks with a
     *  bright window showing the editor camera. Tap/drag jumps the camera. */
    void drawMinimap(Canvas cv) {
        rectPx(cv, edMini.left, edMini.top, edMini.width(), edMini.height(), th().panel);
        p.setColor(th().edge); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2);
        cv.drawRect(edMini.left, edMini.top, edMini.right, edMini.bottom, p);
        p.setStyle(Paint.Style.FILL);
        float sx = edMini.width() / Math.max(1f, edWorldW);
        float gy = edMini.top + edMini.height() * 0.62f, gh = edMini.height() * 0.3f;
        boolean anyGround = false;
        for (LObj o : edObjs) if (o.type == O_GROUND) { anyGround = true; break; }
        if (!anyGround) rectPx(cv, edMini.left + 2, gy, edMini.width() - 4, gh, 0xFF2E7A3A);
        for (LObj o : edObjs) {
            float mx = edMini.left + o.x * sx;
            switch (o.type) {
                case O_GROUND: rectPx(cv, mx, gy, Math.max(2.5f, o.w * sx), gh, 0xFF46C93C); break;
                case O_FLAG: rectPx(cv, mx, edMini.top + 3, 3, edMini.height() - 6, 0xFFFFD23F); break;
                case O_START: rectPx(cv, mx, edMini.top + 3, 3, edMini.height() - 6, 0xFF2EC4B6); break;
                case O_ENEMY: rectPx(cv, mx, gy - 5, 3, 4, 0xFFE63946); break;
                case O_PLAT: case O_MOVING: case O_CONVEYOR: case O_STAIRS:
                    rectPx(cv, mx, edMini.top + edMini.height() * (o.y / Math.max(1f, rows)) - 2, Math.max(2.5f, o.w * sx), 3, 0xFF8A93A6); break;
                case O_STAR: case O_HEART: case O_BERRY: rectPx(cv, mx, gy - 8, 3, 3, 0xFFFFD23F); break;
                default: break;
            }
        }
        // v1.8 (§3.6): the window shows the ZOOMED view's width, so the
        // minimap stays coherent at every zoom.
        float vx = edMini.left + edCamX * sx, vw = edVisibleCells() * sx;
        p.setColor(th().accent2); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
        cv.drawRect(vx, edMini.top + 1, vx + vw, edMini.bottom - 1, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** v0.5 tray: tall tabs (selected = bright fill + dark bold label) with a
     *  big CLOSE button in the header, then the item strip. The tray only
     *  ever lives inside the deck — never over the level. */
    /** v0.5 tray, v1.8 chrome (§2.3/§2.4/§3.10): themed panel + zone-accent
     *  strip, kit tab chips (selected wears the accent), a FIND chip that
     *  becomes the search header + ✕ while a query lives, the RECENT strip
     *  under the tabs, and kit-bevel tiles whose previews are the real
     *  renderer. The tray only ever lives inside the deck. */
    void drawTray(Canvas cv) {
        float tt = trayTop();
        rectPx(cv, 0, tt, W, H - tt, th().panel);
        rectPx(cv, 0, tt, W, 3, edAccent());
        boolean searching = !libQuery.isEmpty();
        if (searching) {
            // the tab row becomes the search header (§3.10)
            String q = "SEARCH: " + libQuery.toUpperCase(Locale.US);
            tp.setTextSize(C * 1.05f);
            while (tp.measureText(q) > edBtnLibSearchX.left - C * 1.2f && q.length() > 10) q = q.substring(0, q.length() - 1);
            textPx(cv, q, C * 0.7f, tt + tabH() * 0.7f, C * 1.05f, th().panelText, Paint.Align.LEFT);
            pixelButtonAt(cv, edBtnLibSearchX, "✕", th().btnWarn, 0xFFFFFFFF);
        } else {
            float tabArea = edBtnLibSearch.left - C * 0.4f;
            float tabW = tabArea / CAT_NAMES.length;
            for (int i = 0; i < CAT_NAMES.length; i++) {
                boolean on = i == edCat;
                float tx = i * tabW + 2;
                roundRectPx(cv, tx, tt + 3, tabW - 4, tabH() - 6, C * 0.4f, on ? edAccent() : th().pill);
                if (on) rectPx(cv, tx, tt + tabH() - 9, tabW - 4, 3, th().accent2);
                textPx(cv, CAT_NAMES[i], tx + (tabW - 4) / 2f, tt + tabH() * 0.7f, Math.min(C * 1.05f, tabW * 0.17f), on ? 0xFFFFFFFF : th().panelDim, Paint.Align.CENTER);
            }
            pixelButtonAt(cv, edBtnLibSearch, "FIND", th().accent, th().inkOnAccent);
        }
        pixelButtonAt(cv, edBtnLibClose, "CLOSE", th().btnWarn, 0xFFFFFFFF);
        // v1.8 (§3.10): RECENT — the last things you placed, one tap away
        if (recentRowVisible()) {
            float ry = tt + tabH() + C * 0.4f;
            textPx(cv, "RECENT", C * 0.7f, ry + recentBox() * 0.68f, C * 0.85f, th().panelDim, Paint.Align.LEFT);
            List<Integer> rec = recentList();
            float rb = recentBox();
            for (int i = 0; i < rec.size(); i++) {
                LibItem it = LIB.get(rec.get(i));
                float rx = recentX0() + i * (rb + C * 0.5f);
                if (rx + rb > W) break;
                roundRectPx(cv, rx, ry, rb, rb, C * 0.35f, th().pill);
                rectPx(cv, rx, ry, rb, Math.max(2f, C * 0.13f), 0x2EFFFFFF);
                drawPreview(cv, it, rx, ry, rb);
                if (armedLib == it) {
                    p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3);
                    cv.drawRoundRect(rx, ry, rx + rb, ry + rb, C * 0.35f, C * 0.35f, p);
                    p.setStyle(Paint.Style.FILL);
                }
            }
        }
        float stripY = trayStripY();
        float box = itemBox();
        if (edCat == CAT_APPS && !searching) {
            float cellW = W / 5f, cellH = (H - stripY - C * 0.4f) / 2f;
            cv.save();
            cv.clipRect(0, stripY, W, H);
            for (int i = 0; i < apps.size(); i++) {
                int colI = i / 2, rowI = i % 2;
                float ax = colI * cellW - appTrayScroll, ay = stripY + rowI * cellH;
                if (ax + cellW < 0 || ax > W) continue;
                AppEntry a = apps.get(i);
                boolean armed = armedApp == a;
                if (armed) rectPx(cv, ax + 3, ay + 3, cellW - 6, cellH - 6, 0x5539E75F);
                float isz = cellH * 0.52f;
                if (a.icon != null) { tmpRf.set(ax + (cellW - isz) / 2, ay + 3, ax + (cellW + isz) / 2, ay + 3 + isz); cv.drawBitmap(a.icon, null, tmpRf, null); }   // v0.99 audit: scratch dst
                String lbl = a.label.length() > 10 ? a.label.substring(0, 10) : a.label;
                textPx(cv, lbl, ax + cellW / 2, ay + cellH - 4, C * 0.82f, 0xFFFFFFFF, Paint.Align.CENTER);
            }
            cv.restore();
            if (apps.isEmpty()) textPx(cv, "NO APPS FOUND", W / 2f, stripY + cellH, C * 1.1f, 0xFF9FB6D8, Paint.Align.CENTER);
            return;
        }
        if (edCat == CAT_STAMPS && !searching) {
            // v1.9 (§3.5): the STAMPS strip — whole-chunk previews, one tap arms
            float stripY2 = trayStripY();
            float box2 = itemBox();
            float gap2 = C * 0.8f;
            float ix2 = C * 0.7f - trayScroll;
            cv.save();
            cv.clipRect(0, stripY2 - C * 0.2f, W, H);
            for (int i = 0; i < STAMPS.size(); i++) {
                StampDef sd = STAMPS.get(i);
                if (ix2 + box2 >= -4 && ix2 <= W + 4) {
                    roundRectPx(cv, ix2, stripY2, box2, box2, C * 0.45f, th().pill);
                    rectPx(cv, ix2 + C * 0.2f, stripY2 + C * 0.15f, box2 - C * 0.4f, Math.max(2f, C * 0.16f), 0x2EFFFFFF);
                    drawStampPreview(cv, sd, ix2, stripY2, box2);
                    String nm = sd.name.length() > 14 ? sd.name.substring(0, 14) : sd.name;
                    textPx(cv, nm, ix2 + box2 / 2f, stripY2 + box2 + C * 1.05f, C * 0.72f, th().panelText, Paint.Align.CENTER);
                }
                ix2 += box2 + gap2;
            }
            cv.restore();
            float totalW2 = STAMPS.size() * (box2 + gap2) + C * 1.4f;
            float maxS2 = Math.max(0, totalW2 - W);
            if (trayScroll > maxS2) trayScroll = maxS2;
            return;
        }
        List<LibItem> items = trayItems();
        float gap = C * 0.8f;
        float ix = C * 0.7f - trayScroll;
        cv.save();
        cv.clipRect(0, stripY - C * 0.2f, W, H);
        for (int i = 0; i < items.size(); i++) {
            LibItem it = items.get(i);
            if (ix + box >= -4 && ix <= W + 4) {
                boolean armed = armedLib == it;
                // v1.8 (§2.4): kit-bevel tile — themed face, light top edge,
                // the item's real art at full box size, name underneath;
                // armed wears the zone-accent ring + the trayAnim bounce.
                roundRectPx(cv, ix, stripY, box, box, C * 0.45f, th().pill);
                rectPx(cv, ix + C * 0.2f, stripY + C * 0.15f, box - C * 0.4f, Math.max(2f, C * 0.16f), 0x2EFFFFFF);
                float bob = (float) Math.sin(time * 3 + i * 0.9f) * C * 0.08f;
                drawPreview(cv, it, ix, stripY + bob, box);
                if (armed) { p.setColor(edAccent()); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f); cv.drawRoundRect(ix, stripY, ix + box, stripY + box, C * 0.45f, C * 0.45f, p); p.setStyle(Paint.Style.FILL); }
                String nm = it.name.length() > 12 ? it.name.substring(0, 12) : it.name;
                textPx(cv, nm, ix + box / 2f, stripY + box + C * 1.05f, C * 0.78f, th().panelText, Paint.Align.CENTER);
            }
            ix += box + gap;
        }
        cv.restore();
        if (searching && items.isEmpty())
            textPx(cv, "NOTHING MATCHES — TAP ✕ TO GO BACK", W / 2f, stripY + box * 0.6f, C * 1.05f, th().panelDim, Paint.Align.CENTER);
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
        boolean isExit = "exit".equals(modal);
        boolean isDraft = "draft".equals(modal);   // v1.8 (§3.13)
        boolean isOver = "overwrite".equals(modal);   // v1.9 (§3.11/§3.12)
        // v1.0 kit frame; the question moves up into the ribbon.
        drawPanelFrame(cv, px, py, pw, ph, isDraft ? "UNSAVED DRAFT" : isExit ? "UNSAVED CHANGES" : isOver ? "SLOT TAKEN" : "RESET LEVEL?");
        textPx(cv, isDraft ? "THE MASCOT FOUND UNSAVED WORK FROM LAST TIME"
                : isExit ? "SAVE BEFORE LEAVING THE BUILDER?" : isOver ? "THIS SLOT ALREADY HAS A CUSTOM LEVEL."
                : "RESTORE THE SEEDED DEFAULT LAYOUT?",
                W / 2f, py + C * 4.4f, C * 1.0f, th().panelDim, Paint.Align.CENTER);
        if (isDraft) textPx(cv, "RESUME IT, OR THROW IT AWAY?", W / 2f, py + C * 5.9f, C * 1.0f, th().panelDim, Paint.Align.CENTER);
        if (isOver) textPx(cv, "REPLACE IT? THE OLD ONE IS GONE FOR GOOD.", W / 2f, py + C * 5.9f, C * 1.0f, th().panelDim, Paint.Align.CENTER);
        float bw = pw * 0.28f, bh = C * 3.2f, byy = py + ph - bh - C * 1.1f;
        pixelButton(cv, mBtn1, px + pw * 0.04f, byy, bw, bh, isDraft ? "RESUME" : isExit ? "SAVE+EXIT" : isOver ? "REPLACE" : "RESET", isDraft || isOver ? th().btnOk : 0xFFE63946, 0xFFFFFFFF);
        if (isExit) pixelButton(cv, mBtn2, px + pw * 0.36f, byy, bw, bh, "DISCARD", 0xFF5A6272, 0xFFFFFFFF);
        else if (isDraft) pixelButton(cv, mBtn2, px + pw * 0.36f, byy, bw, bh, "DISCARD", 0xFF5A6272, 0xFFFFFFFF);
        else mBtn2.set(0, 0, 0, 0);
        if (isDraft) mBtn3.set(0, 0, 0, 0);
        else pixelButton(cv, mBtn3, px + pw * 0.68f, byy, bw, bh, "CANCEL", 0xFF2EC4B6, 0xFF062A28);
    }

    // ================= APPS OVERLAY (v0.6: in-game SELECT MENU) =================
    /** The scene behind (level / map / start cinematic) keeps rendering; this
     *  menu dims it slightly and floats a translucent pixel panel over it:
     *  chunky gold border, SELECT APP banner, apps grouped under section
     *  banners in big spacious cells. Looks like a menu opened INSIDE the
     *  game, because it is one. */
    void drawApps(Canvas cv) {
        layoutAppsMenu();
        rectPx(cv, 0, 0, W, H, 0x59040912);                       // slight dim — the game shows through
        // chunky pixel border + translucent panel (v0.8: themed; GLOW gets
        // its neon edge from the palette's edge colours)
        rectPx(cv, apX - C * 0.32f, apY - C * 0.32f, apW + C * 0.64f, apH + C * 0.64f, th().edge2);
        rectPx(cv, apX - C * 0.16f, apY - C * 0.16f, apW + C * 0.32f, apH + C * 0.32f, th().edge);
        rectPx(cv, apX, apY, apW, apH, Color.argb(0xDE, Color.red(th().panel), Color.green(th().panel), Color.blue(th().panel)));
        rectPx(cv, apX, apY, apW, C * 0.28f, 0x3DFFFFFF);
        // banner header: ribbon + title + close X
        float ribY = apY + C * 0.85f;
        rectPx(cv, apX + C * 1.1f, ribY, apW - C * 5.9f, C * 3.3f, 0xFF8A4B00);
        rectPx(cv, apX + C * 1.1f, ribY + C * 0.28f, apW - C * 5.9f, C * 2.75f, th().accent2);
        boolean picking = appsPickSlot >= 0;   // v0.8 dock pick mode
        textPx(cv, picking ? "PICK AN APP FOR THIS SLOT" : "SELECT APP", apX + C * 2.1f, ribY + C * 2.42f, picking ? C * 1.35f : C * 1.85f, 0xFF5A3400, Paint.Align.LEFT);
        textPx(cv, picking ? "TAP AN APP TO PUT IT IN THE DOCK" : "TAP AN ICON TO OPEN IT", apX + apW / 2f, apY + C * 5.15f, C * 0.92f, th().panelDim, Paint.Align.CENTER);
        rectPx(cv, btnAppsClose.left, btnAppsClose.top, btnAppsClose.width(), btnAppsClose.height(), th().btnWarn);   // v1.0: themed (was a hardcoded red)
        rectPx(cv, btnAppsClose.left, btnAppsClose.top, btnAppsClose.width(), 4, 0xFFFF8A95);
        textPx(cv, "X", btnAppsClose.centerX(), btnAppsClose.top + C * 2.5f, C * 2f, 0xFFFFFFFF, Paint.Align.CENTER);
        // ---- v0.95 SEARCH BAR: the text you see is the query; the native
        // EditText overlays this exact rect while typing (activity bridge).
        layoutAppsMenu();
        rectPx(cv, btnSearchBar.left + 3, btnSearchBar.top + 3, btnSearchBar.width(), btnSearchBar.height(), 0xFF101018);
        rectPx(cv, btnSearchBar.left, btnSearchBar.top, btnSearchBar.width(), btnSearchBar.height(), th().edge);   // v1.0 kit: accent border + bevel on the search bar
        rectPx(cv, btnSearchBar.left + Math.max(2f, C * 0.13f), btnSearchBar.top + Math.max(2f, C * 0.13f),
                btnSearchBar.width() - Math.max(4f, C * 0.26f), btnSearchBar.height() - Math.max(4f, C * 0.26f), setTheme == 2 ? 0xFFF3DFC0 : 0xFF1B2436);
        rectPx(cv, btnSearchBar.left, btnSearchBar.top, 5, btnSearchBar.height(), th().accent);
        rectPx(cv, btnSearchBar.left, btnSearchBar.top, btnSearchBar.width(), Math.max(2f, C * 0.18f), 0x2EFFFFFF);
        boolean searching = !searchQuery.isEmpty();
        String q = searching ? searchQuery.toUpperCase(Locale.US) : (searchBridgeOk ? "SEARCH APPS..." : "SEARCH");
        tp.setTextSize(C * 1.35f);
        while (tp.measureText(q) > btnSearchBar.width() - C * 6.5f && q.length() > 4) q = q.substring(0, q.length() - 1);
        textPx(cv, q, btnSearchBar.left + C * 1.4f, btnSearchBar.top + C * 2.25f, C * 1.35f,
                searching ? th().panelText : th().panelDim, Paint.Align.LEFT);
        if (searching) {
            textPx(cv, "X", btnSearchClear.centerX(), btnSearchBar.top + C * 2.3f, C * 1.6f, 0xFFFF6B6B, Paint.Align.CENTER);
            int n = menuSections.isEmpty() ? 0 : menuSections.get(0).items.size();
            if (n == 0) textPx(cv, "NO APPS MATCH - TRY FEWER LETTERS", apX + apW / 2f, apInnerTop + C * 3.4f, C * 1.15f, th().panelDim, Paint.Align.CENTER);
        }
        // ---- scrollable sectioned content ----
        cv.save();
        cv.clipRect(apX + 2, apInnerTop, apX + apW - 2, apInnerBot);
        float colW = apW / 3f, cellH = C * 7.6f, headH = C * 2.7f;
        float cy = apInnerTop - appScroll;
        for (AppSection sec : menuSections) {   // v0.95: sections or RESULTS
            float hy = cy;
            cy += headH;
            if (hy + headH > apInnerTop && hy < apInnerBot) {
                // section banner: themed strip, accent notch, name + count
                rectPx(cv, apX + C * 0.7f, hy + C * 0.35f, apW - C * 1.4f, C * 2.1f, th().deckInk);
                rectPx(cv, apX + C * 0.7f, hy + C * 0.35f, C * 0.5f, C * 2.1f, th().accent2);
                textPx(cv, sec.name, apX + C * 1.7f, hy + C * 1.85f, C * 1.3f, 0xFFFFFFFF, Paint.Align.LEFT);
                String cnt = String.valueOf(sec.items.size());
                textPx(cv, cnt, apX + apW - C * 1.5f, hy + C * 1.85f, C * 1.15f, th().panelDim, Paint.Align.RIGHT);
            }
            for (int i = 0; i < sec.items.size(); i++) {
                AppEntry a = sec.items.get(i);
                float ax = apX + (i % 3) * colW, ay = cy + (i / 3) * cellH;
                if (ay + cellH < apInnerTop || ay > apInnerBot) continue;
                // spacious cell: faint backing, big icon, label underneath
                rectPx(cv, ax + C * 0.35f, ay + C * 0.25f, colW - C * 0.7f, cellH - C * 0.5f, 0x14FFFFFF);
                rectPx(cv, ax + C * 0.35f, ay + C * 0.25f, colW - C * 0.7f, 3, 0x22FFFFFF);
                float isz = C * 4.6f;
                if (a.icon != null) { tmpRf.set(ax + (colW - isz) / 2, ay + C * 0.55f, ax + (colW + isz) / 2, ay + C * 0.55f + isz); cv.drawBitmap(a.icon, null, tmpRf, null); }   // v0.99 audit: scratch dst
                else rectPx(cv, ax + (colW - isz) / 2, ay + C * 0.55f, isz, isz, th().accent);
                int nb = notifCountFor(a.pkg);   // v0.8: unread badge in the menu too
                if (nb > 0) drawBadge(cv, ax + (colW + isz) / 2 - C * 0.3f, ay + C * 0.85f, nb);
                String lbl = a.label.length() > 13 ? a.label.substring(0, 13) : a.label;
                textPx(cv, lbl, ax + colW / 2, ay + C * 0.55f + isz + C * 1.25f, C * 1.0f, th().panelText, Paint.Align.CENTER);
            }
            cy += ((sec.items.size() + 2) / 3) * cellH + C * 0.8f;
        }
        cv.restore();
        // scrollbar nub when the list overflows
        float innerH = apInnerBot - apInnerTop;
        if (apContentH > innerH) {
            float nubH = Math.max(C * 1.6f, innerH * innerH / apContentH);
            float nubY = apInnerTop + (innerH - nubH) * (appScroll / Math.max(1f, apContentH - innerH));
            rectPx(cv, apX + apW - C * 0.42f, nubY, C * 0.26f, nubH, 0xFFFFD23F);
        }
    }
}
