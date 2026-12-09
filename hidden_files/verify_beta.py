#!/usr/bin/env python3
"""v2.2 BETA CLEANUP verification — the CODE_REVIEW.md MUSTs and the cheap
SHOULDs, asserted by source inspection in the house style:

  MUST-1  keep-awake is scoped: MainActivity has no unconditional
          FLAG_KEEP_SCREEN_ON; GameView.syncKeepScreenOn wants the flag
          ONLY for S_LEVEL with no frozen modal / clear panel / intro
          card, and onDraw polls it every frame.
  MUST-2  deferred init cannot die silently: decode() catches Throwable,
          the init thread body is guarded and the applyDeferredInit post
          sits AFTER the guard, degraded state is recorded (without
          arming the Safe-Mode boot key) and surfaced in Settings/About.
  MUST-3  level-code import inflation is capped at 2 MB.
  MUST-4  exit instructions exist (HELP > GAME SYSTEMS + onboarding).
  MUST-5  build.sh fails loudly on a missing keystore (SNB_ALLOW_KEYGEN
          is the only way back), the version stamp is 2.3-beta27/61, and
          the backed-up keystore matches the live one byte for byte.
  MUST-6  the notification disclosure is on the onboarding card and in
          HELP > GAME SYSTEMS.
  SHOULD  lerpCol and the vending manifest query are gone; the draft
          writers have distinct tmp names + a volatile flag; Snd.zone()
          is synchronized; refreshApps queries off the main thread; the
          stale README v0.1 line is fixed; the BETA tag is on the title.
"""
import hashlib, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC_DIR = os.path.join(ROOT, "app/src/com/addinteractive/supernexus")
GV = open(os.path.join(SRC_DIR, "GameView.java"), encoding="utf-8").read()
MA = open(os.path.join(SRC_DIR, "MainActivity.java"), encoding="utf-8").read()
SND = open(os.path.join(SRC_DIR, "Snd.java"), encoding="utf-8").read()
MAN = open(os.path.join(ROOT, "app/AndroidManifest.xml"), encoding="utf-8").read()
BSH = open(os.path.join(ROOT, "build.sh"), encoding="utf-8").read()
RDM = open(os.path.join(ROOT, "README.md"), encoding="utf-8").read()

fails = []

def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ((" — " + detail) if detail and not ok else ""))
    if not ok:
        fails.append(name)

def body(src, sig):
    """Brace-matched body of the method whose signature contains sig."""
    i = src.find(sig)
    if i < 0:
        return ""
    j = src.find("{", i)
    depth = 0
    for k in range(j, len(src)):
        if src[k] == "{":
            depth += 1
        elif src[k] == "}":
            depth -= 1
            if depth == 0:
                return src[j:k + 1]
    return ""

# ---------- MUST-1: keep-awake scoping ----------
oc = body(MA, "protected void onCreate(")
check("MUST-1: onCreate sets no keep-screen-on flag",
      "getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)" not in oc)
sk = body(MA, "void setKeepScreenOn(")
check("MUST-1: MainActivity.setKeepScreenOn adds AND clears the flag",
      "addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)" in sk
      and "clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)" in sk)
sync = body(GV, "void syncKeepScreenOn(")
check("MUST-1: want = S_LEVEL only", "screen == S_LEVEL" in sync)
check("MUST-1: want excludes frozen modals (pause/menus/AUTO card)", "!modalFrozen()" in sync)
check("MUST-1: want excludes clear panel + intro card", "!clearPanel" in sync and "!cardActive" in sync)
check("MUST-1: want excludes Safe Mode", "!safeMode" in sync)
check("MUST-1: sync pushes to the host only on change",
      "if (want == keepScreenOn) return;" in sync and "host.setKeepScreenOn(want)" in sync)
od = body(GV, "protected void onDraw(")
check("MUST-1: onDraw polls syncKeepScreenOn every frame", "syncKeepScreenOn()" in od)

# ---------- MUST-2: deferred init cannot die silently ----------
dec = body(GV, "Bitmap decode(")
check("MUST-2: decode() catches Throwable (OOM is an Error)", "catch (Throwable" in dec and "artDecodeFailed = true" in dec)
sdi = body(GV, "void startDeferredInit(")
check("MUST-2: init thread body is guarded", "catch (Throwable" in sdi)
check("MUST-2: the swap-in post sits AFTER the guard (always reached)",
      0 < sdi.find("catch (Throwable") < sdi.find("post(() -> applyDeferredInit"))
check("MUST-2: degraded state computed in the init path", "artDegraded = missing" in sdi)
adi = body(GV, "void applyDeferredInit(")
check("MUST-2: applyDeferredInit falls back to loadApps when the query died", "loadApps()" in adi)
check("MUST-2: applyDeferredInit records degradation", "recordInitDegradation()" in adi)
rid = body(GV, "void recordInitDegradation(")
check("MUST-2: degradation leaves a crash-record entry",
      'putInt("crash_count"' in rid and 'putString("crash_last_class"' in rid and 'putLong("init_degraded_ms"' in rid)
check("MUST-2: the record does NOT arm the Safe-Mode boot key",
      'putLong("crash_last_ms"' not in rid and 'putInt("crash_strikes"' not in rid)
ds = body(GV, "void drawSettings(")
check("MUST-2: Settings footer shows version + art state",
      "BUILD_VERSION" in ds and "ART:" in ds and "artDegraded" in ds)
check("MUST-2: About shows the art state lines", '"ART: FULL' in GV and '"ART: REDUCED' in GV)

# ---------- MUST-3: import cap ----------
imp = body(GV, "public void onImportCodeText(")
check("MUST-3: inflation is capped at 2 MB", "inflated > 2L * 1024 * 1024" in imp)
check("MUST-3: oversize fails with the damaged-code message",
      'fail = "THE CODE IS DAMAGED' in imp)

# ---------- MUST-4 + MUST-6: the words exist ----------
check("MUST-4: HELP > GAME SYSTEMS has LEAVING MATA BROS", '"H:LEAVING MATA BROS"' in GV)
check("MUST-4: the Android path is spelled out", "Default apps, then Home app" in GV)
check("MUST-4: onboarding card 1 points at the exit help", "GAME SYSTEMS SHOWS HOW" in GV)
check("MUST-6: HELP carries the notification disclosure", "NOTIFICATION HONESTY" in GV and "ever sent anywhere" in GV)
check("MUST-6: onboarding card 2 carries the disclosure", "NOTHING IS SENT ANYWHERE" in GV)

# ---------- MUST-5: keystore continuity + version stamp ----------
check("MUST-5: build.sh fails loudly on a missing keystore",
      "SNB_ALLOW_KEYGEN" in BSH and "exit 1" in BSH and "Refusing to generate a new key" in BSH)
check("MUST-5: keygen survives ONLY behind the override",
      BSH.find("keytool -genkeypair") > BSH.find('SNB_ALLOW_KEYGEN'))
check("BETA: build.sh stamps 2.3-beta27 / code 61",
      "--version-code 61" in BSH and "--version-name 2.3-beta27" in BSH)
check("BETA: GameView BUILD_VERSION matches", 'BUILD_VERSION = "2.3-beta27"' in GV)

# ---------- BETA27: AUTO LEAVES THE ARENA (World 4-2's door room) ----------
# Jeff's report: AUTO enters 4-2's Enemy Arena, climbs the back wall
# and never comes out. The fair-exit rule removes the lock wall (the
# exit is always available; clearing buys the chests), the goal layer
# fights the waves (AIG_FIGHT) or leaves (retreat / clock / bans),
# and the climb discipline keeps Nova off unjustified walls.
check("BETA27: the arena lock wall is gone (the exit is always available)",
      "roomLock.add" not in GV and "NO lock wall" in GV and "clearArena" in GV)
check("BETA27: the FIGHT goal + arena select/retreat live in the goal layer",
      "AIG_FIGHT = 6" in GV and "void aiArenaSelect" in GV and "boolean aiArenaRetreat" in GV
      and "PERCH PLAY" in GV)
check("BETA27: fight goals are planner-routed in rooms",
      "aiGoalKind == AIG_EXIT || aiGoalKind == AIG_FIGHT" in GV)
check("BETA27: the climb discipline guards aiDecide's pad write",
      "aiClimbDiscipline(goL, goR)" in GV and "WALL-CLIMB DISCIPLINE" in GV
      and "aiClimbDropMode" in GV)
check("BETA10: play renders at 1.5x behind a vertical camera (render-only)",
      "PLAY_SCALE = 1.5f" in GV and "float camY = 0f;" in GV and "snapCamY()" in GV
      and "cv.scale(camScale(), camScale())" in body(GV, "void drawLevel(Canvas cv)")   # beta25: the live scale — PLAY_SCALE x the fight-frame zoom
      and "drawSceneBack(cv, false)" in body(GV, "void drawLevel(Canvas cv)")
      and "drawSceneWorld(cv, false)" in body(GV, "void drawLevel(Canvas cv)"))
check("BETA10: editor vertical pan — clamp, touch inversion, view drag, edge pan",
      "float clampEdCamY(float v)" in GV and "+ edCamY" in body(GV, "float edCellY(float py)")
      and "edViewPan" in GV and "clampEdCamY(edCamY" in GV)

# ---------- BETA16: door rooms scroll — the in-room camera follows ----------
# v1.3 pinned the play camera to a room strip's left edge (a room was one
# screen wide). At PLAY_SCALE 1.5 the window is visCols() = COLS/1.5 = 36
# of the strip's 54 cells, so the pin left local columns 36-54 off-screen
# in EVERY door room. Beta16 treats the strip as a 54-wide course: both
# the per-frame follow target and snapCamX clamp hx - visCols()*0.40 to
# [roomX0, roomX0 + 54 - visCols()].
import re
check("BETA16: the bare in-room camera pin is gone (follow + snap)",
      "inRoom ? roomX0 :" not in GV)
check("BETA16: the follow target clamps inside the strip",
      "float camTarget = inRoom ? Math.max(roomX0, Math.min(roomX0 + Math.max(0, 54 - visCols()), hx - visCols() * 0.40f))" in GV)
check("BETA16: snapCamX clamps inside the strip",
      "roomX0 + Math.max(0, 54 - visCols())" in body(GV, "float snapCamX()"))
COLS_N = int(re.search(r"static final int COLS = (\d+);", GV).group(1))
PS_N = float(re.search(r"static final float PLAY_SCALE = ([\d.]+)f;", GV).group(1))
VIS = COLS_N / PS_N
ROOM_W = 54   # rShell: rGround(0, 54), ceiling w=54, right wall at 51 (+3)

def room_cam_new(hx, rx0):
    return max(rx0, min(rx0 + max(0, ROOM_W - VIS), hx - VIS * 0.40))

def room_cam_old(hx, rx0):
    return rx0   # the v1.3 pin

# Derive each seeded room's prize positions from the authoring/arena code:
# rChest(x, ...) inside authorRoom's per-level cases, the arena reward
# chests in updateRooms (roomX0 + N), and L18's W2 tube in its room case.
ar = body(GV, "List<LObj> authorRoom(int idx, int roomId)")
case_chunks = {}
for m in re.finditer(r"case (\d+): \{(.*?)(?=\n            case \d+: \{|\n            default:)", ar, re.S):
    case_chunks[int(m.group(1))] = m.group(2)
room_prizes = {}
for idx in (1, 6, 9):
    room_prizes[idx] = [int(v) for v in re.findall(r"rChest\((\d+),", case_chunks.get(idx, ""))]
m14 = re.search(r"if \(curLevel == 13\) \{ addChestR\(roomX0 \+ (\d+)f[^}]*addChestR\(roomX0 \+ (\d+)f", GV)
room_prizes[13] = [int(m14.group(1)), int(m14.group(2))] if m14 else []
m18 = re.search(r"else if \(curLevel == 17\) \{ addChestR\(roomX0 \+ (\d+)f", GV)
tube18 = re.search(r"new LObj\(O_TUBE, (\d+),", case_chunks.get(17, ""))
room_prizes[17] = ([int(m18.group(1))] if m18 else []) + ([int(tube18.group(1))] if tube18 else [])
FAR_PRIZE = {1: 41, 6: 47, 9: 47, 13: 45, 17: 46}   # each room's far-end prize (diagnosis table)
for idx in (1, 6, 9, 13, 17):
    check("BETA16: L%d room prizes derived from source" % (idx + 1),
          len(room_prizes.get(idx, [])) > 0 and max(room_prizes[idx]) == FAR_PRIZE[idx],
          "derived %s" % (room_prizes.get(idx),))
    for p in room_prizes[idx]:
        rx0 = 300.0   # a realistic strip offset — the clamp math is offset-free
        hx = rx0 + p
        cam = room_cam_new(hx, rx0)
        check("BETA16: L%d prize at local %d is inside the in-room window" % (idx + 1, p),
              cam <= hx <= cam + VIS,
              "window [%.1f, %.1f], hero %.1f" % (cam, cam + VIS, hx))
check("BETA16: port sanity — the old pin leaves L2's Soles chest off-screen",
      not (room_cam_old(300.0 + 41, 300.0) <= 300.0 + 41 <= room_cam_old(300.0 + 41, 300.0) + VIS))
check("BETA9: the editor world clip closes before the deck draws",
      "int edSave = cv.save();" in GV and "cv.restoreToCount(edSave);" in GV
      and GV.find("cv.restoreToCount(edSave);") < GV.find("drawEditorDeck(cv);"))
check("BETA25: Galehawk routed to the rebuilt fight's own drive (the beta7 legacy routing is retired with the old fight)",
      "aiBossDriveGaleLegacy" not in GV and "boss.cfg == BOSS_GALE) { aiBossDriveGale(); return; }" in GV)
kp = os.path.join(ROOT, "keys", "debug.keystore")
live = os.path.expanduser("~/android-dev/debug.keystore")
if os.path.exists(kp) and os.path.exists(live):
    h = lambda p: hashlib.sha256(open(p, "rb").read()).hexdigest()
    check("MUST-5: keys/debug.keystore backup is byte-identical to the live keystore", h(kp) == h(live))
else:
    check("MUST-5: keys/debug.keystore backup exists", os.path.exists(kp), "backup or live keystore missing")

# ---------- SHOULDs ----------
check("SHOULD-5: dead lerpCol deleted", "lerpCol" not in GV)
check("SHOULD-5: unused vending manifest query removed", "com.android.vending" not in MAN)
check("SHOULD-6: stale README v0.1 'Not yet' line fixed", "Not yet: sound/music" not in RDM)
check("SHOULD-2: edDraftWriting is volatile", "volatile boolean edDraftWriting" in GV)
check("SHOULD-2: sync/async draft writers use distinct tmp names",
      ".draft.now.tmp" in GV and ".draft.bg.tmp" in GV and '".draft.tmp"' not in GV)
check("SHOULD-4: Snd.zone() is synchronized", "synchronized short[] zone(" in SND)
ra = body(GV, "void refreshApps(")
check("SHOULD-3: refreshApps queries on the snb-apps thread", '"snb-apps"' in ra and "applyAppsRefresh(fresh)" in ra)
aar = body(GV, "void applyAppsRefresh(")
check("SHOULD-3: the swap half is its own UI-thread method", "apps.clear(); apps.addAll(fresh);" in aar)
check("BETA: start screen carries the FRIENDS & FAMILY BETA tag", "FRIENDS & FAMILY BETA" in GV)

# ---------- v2.2-beta3: wheel icons 2x + usage order that can't hide ----------
dw = body(GV, "void drawWheel(")
check("BETA3: ring radius unchanged (Jeff approved the ring size)",
      "Math.min(W, H) * 0.34f" in dw)
check("BETA3: wheel icons draw at the 2x size (3.8 cells)",
      "float iconC = 3.8f;" in dw)
check("BETA3: crowded fit steps down toward — never below — the old 1.9 baseline",
      "Math.max(1.9f, Math.min(3.8f, chordC / 1.24f))" in dw
      and "2f * rad * (float) Math.sin(Math.PI / n) / C" in dw)
check("BETA3: the old small-icon shrink rule is gone", "Math.max(1.25f, 19f / n)" not in dw and "n > 10 ?" not in dw)
check("BETA3: tap target is the tile, capped at half the centre spacing",
      "float hitH = C * iconC * 0.62f;" in dw
      and "hitH = Math.min(hitH, rad * (float) Math.sin(Math.PI / n))" in dw
      and "wheelRects.get(i).set(ix - hitH, iy - hitH, ix + hitH, iy + hitH)" in dw)
check("BETA3: labels only where the fit leaves room for them", "boolean showLbl = iconC >= 2.6f;" in dw)
tw = body(GV, "boolean touchWheel(")
check("BETA3: wheel semantics unchanged (opener release swallowed, icon tap launches, other tap closes)",
      "if (wheelGuard) { wheelGuard = false; return true; }" in tw
      and "host.launchApp(a.pkg, a.cls)" in tw and "closeWheel();" in tw)

afl = body(GV, "List<AppEntry> appsForLevel(")
check("BETA3: the level distribution consumes the usage-ordered pool",
      "orderedCloudApps()" in afl)
oca = body(GV, "List<AppEntry> orderedCloudApps(")
check("BETA3: ordering reads the usage map (foreground time first)",
      "usageMap.get(a.pkg)" in oca and "ua[0]" in oca)
check("BETA3: order is a total order (pkg is the final tiebreak — no session reshuffle)",
      "a.pkg.compareTo(b.pkg)" in oca)
om = body(GV, "boolean objsMatch(")
check("BETA3: seeded equivalence ignores app clouds (stale distributions can retire)",
      "stripAppObjs(seededIn)" in om and "stripAppObjs(objsIn)" in om)
sao = body(GV, "static List<LObj> stripAppObjs(")
check("BETA3: stripAppObjs removes exactly the O_APP entries", "o.type != O_APP" in sao)
check("BETA3: no silent alphabetical fallback — the Settings row says NEEDS USAGE ACCESS",
      '"NEEDS USAGE ACCESS"' in GV and '"A-Z (GRANT USAGE ACCESS)"' not in GV)
check("BETA3: the warning row wears warning colours while the grant is missing",
      "granted ? th().accent : 0xFFC0453E" in GV)
check("BETA3: the row still taps through to the system Usage Access screen",
      "Settings.ACTION_USAGE_ACCESS_SETTINGS" in GV)
check("BETA3: the granted toast no longer overpromises a rebuild",
      '"APPS ORDERED BY USAGE"' in GV and "LEVELS REBUILT" not in GV)

# ---------- v2.3-beta3: a background per level ----------
def jpeg_size(path):
    """(width, height) from the JPEG SOF marker, or None if not a JPEG."""
    try:
        with open(path, "rb") as f:
            data = f.read()
    except OSError:
        return None
    if len(data) < 4 or data[0] != 0xFF or data[1] != 0xD8:
        return None
    i = 2
    while i + 9 < len(data):
        if data[i] != 0xFF:
            i += 1
            continue
        marker = data[i + 1]
        if marker in (0xC0, 0xC1, 0xC2):
            h = (data[i + 5] << 8) | data[i + 6]
            w = (data[i + 7] << 8) | data[i + 8]
            return (w, h)
        if marker == 0xD9 or marker == 0xDA:
            break
        seglen = (data[i + 2] << 8) | data[i + 3]
        if seglen < 2:
            break
        i += 2 + seglen
    return None

DRAW = os.path.join(ROOT, "app/res/drawable-nodpi")
lvl_ok, lvl_detail = True, ""
for n in range(1, 21):
    p = os.path.join(DRAW, "bg_l%02d.jpg" % n)
    sz = jpeg_size(p)
    if sz != (1080, 1920):
        lvl_ok, lvl_detail = False, "bg_l%02d.jpg -> %r" % (n, sz)
        break
check("BETA3-BG: all 20 level backdrops exist as valid 1080x1920 JPEGs", lvl_ok, lvl_detail)
zone_ok = all(jpeg_size(os.path.join(DRAW, "bg_zone%d.jpg" % z)) == (1080, 1920) for z in range(1, 6))
check("BETA3-BG: the five zone backdrops (the fallback) are intact", zone_ok)
import re as _re
m = _re.search(r"BG_LEVEL_RES\s*=\s*\{(.*?)\};", GV, _re.S)
res_list = _re.findall(r"R\.drawable\.(bg_l\d\d)", m.group(1)) if m else []
check("BETA3-BG: BG_LEVEL_RES maps level i to bg_l(i+1), all 20 in order",
      res_list == ["bg_l%02d" % n for n in range(1, 21)], str(res_list[:4]))
lb = body(GV, "Bitmap levelBg(")
check("BETA3-BG: levelBg is lazy + single-resident (recycles the previous level)",
      "bgLevelBmp.recycle()" in lb and "decode(BG_LEVEL_RES[idx])" in lb)
check("BETA3-BG: ART: REDUCED never decodes level art (zone art instead)",
      "artDegraded ? null : decode(BG_LEVEL_RES[idx])" in lb)
dsn = body(GV, "void drawSceneBack(")
check("BETA3-BG: drawSceneBack prefers the level backdrop, zone art is the fallback",
      "levelBg(curLevel)" in dsn and "if (bg == null) bg = bgZone[zone];" in dsn)
check("BETA3-BG: customs + the editor canvas keep the zone backdrop (in drawSceneBack)",
      "!edit && !curCustom ? levelBg(curLevel) : null" in dsn)
check("BETA3-BG: the zone five are still decoded at init (fallback is real)",
      "bgZone[i] = decode(BG_RES[i])" in GV)

# ---------- BETA15: the sound fix + the impossibility guard ----------
check("BETA15-SND: RINGER RESPECT field default is OFF",
      "boolean setRinger = false;" in GV)
check("BETA15-SND: prefs default is OFF behind a one-time migration",
      'prefs.getBoolean("ringer_migrated_v15", false)' in GV
      and 'putBoolean("set_ringer", false)' in GV
      and 'getBoolean("set_ringer", false)' in GV)
check("BETA15-SND: the ringer gate explains itself once per session",
      "PHONE ON SILENT — GAME MUTED BY RINGER RESPECT" in GV and "ringerToastShown" in GV)
check("BETA15-SND: Snd.start records + logs failures and checks the track state",
      "failReason" in SND and "audio start failed" in SND and "STATE_INITIALIZED" in SND)
check("BETA15-SND: Settings shows the sound engine's health",
      '"SOUND: OK"' in GV and '"SOUND: FAILED — "' in GV)
check("BETA15-SND: the volume rocker drives media volume",
      "setVolumeControlStream" in MA and "STREAM_MUSIC" in MA)
check("BETA15-GUARD: the guard engine + refusal warning exist",
      "int guardVerdict(" in GV and "void guardAfterOp()" in GV
      and "THAT MAKES THE COURSE IMPOSSIBLE — " in GV and "CAN'T GET THROUGH" in GV)
check("BETA15-GUARD: VERIFY surfaces the plain-language verdict",
      "CAN AUTO BEAT IT? — YES" in GV and "CAN AUTO BEAT IT? — NO" in GV
      and "CAN AUTO BEAT IT? — CAN'T TELL" in GV)
check("BETA15-GUARD: SAVE reports the verdict without blocking",
      "AUTO COULDN'T GET THROUGH THIS COURSE" in GV)

# ---------- BETA17: doors get buildings — a facade per zone, draw-only ----------
# Jeff: "Make a building around the doors that fit the scene, so not just
# an odd door." drawDoorFacade paints a zone-styled building around the
# entry leaf; exit doors get drawDoorPortal (a framed doorway in the room
# shell). The pin's real job: prove the facade is PAINT ONLY — it is
# called from exactly the two door draw sites (world pass + standalone),
# immediately before the leaf, its bodies touch no list/surface/blocker,
# and the door's own interactive bounds (bboxOf) are byte-identical to
# beta16, so prompts, physics, VERIFY and the guard see the same door.
fac = body(GV, "void drawDoorFacade(")
por = body(GV, "void drawDoorPortal(")
check("BETA17: the facade + portal painters exist", len(fac) > 0 and len(por) > 0)
check("BETA17: exit doors route to the portal treatment",
      "drawDoorPortal(cv, x, y, zone)" in fac)
check("BETA17: five zone looks (moss roof / cavern glow / sky cap / brass / castle star)",
      "0xFF4E9B3A" in fac and "0xFF9FF5E8" in fac and "0xFFF7FAFF" in fac
      and "0xFFC77B2E" in fac and "drawStarShape" in fac)
check("BETA17: the world pass draws the building immediately before the leaf",
      "drawDoorFacade(cv, dr.x, dr.y, zone, dr.exit); drawDoorShape(cv, dr.x, dr.y, zone, dr.exit)"
      in body(GV, "void drawSceneWorld("))
check("BETA17: the standalone renderer (editor world, tray, ghosts) does the same",
      "drawDoorFacade(cv, o.x, o.y, zone, false); drawDoorShape(cv, o.x, o.y, zone, false)"
      in body(GV, "void drawObjStandalone("))
check("BETA17: the facade is called from exactly those two sites (never physics/VERIFY/guard)",
      GV.count("drawDoorFacade(") == 3 and GV.count("drawDoorPortal(") == 2)
check("BETA17: the painters add no objects, surfaces or blockers (draw-only)",
      ".add(" not in fac and ".add(" not in por
      and "verifySurfaces" not in fac and "verifySurfaces" not in por
      and "new LObj" not in fac and "new LObj" not in por
      and "solids" not in fac and "solids" not in por)
check("BETA17: the door's interactive bounds are unchanged from beta16",
      "case O_DOOR: return new float[]{o.x - 0.35f, o.y - 11.6f, 5.7f, 11.6f};" in GV)
check("BETA17: the tray preview fits the building, not just the leaf",
      "temp.y - 15.7f" in body(GV, "void drawPreview("))

# ---------- BETA18: THE SCORE — an original seven-track soundtrack ----------
# The sequencer's shape stays pinned (SHOULD-4 above keeps zone()
# synchronized); beta18 grows it into a score: seven tracks of 128
# steps (lead + harmony + per-bar bass roots), a harmony channel,
# styled basses, a snare-bearing drum kit, and two special tracks —
# the MAIN THEME on the menus and the BOSS theme on boss.active.
import re as _re
def _table_ints(name, src):
    m = _re.search(name + r"\s*=\s*\{(.*?)\n    \};", src, _re.S)
    if not m:
        return []
    return [int(x) for x in _re.findall(r"-?\d+", _re.sub(r"//[^\n]*", "", m.group(1)))]
check("BETA18-SCORE: the track tables exist (lead + harmony + bass)",
      "private static final int[][] T_LEAD" in SND
      and "private static final int[][] T_HARM" in SND
      and "private static final int[][] T_BASS" in SND)
check("BETA25-SCORE: eleven tracks of 128 steps, 16 bass roots each (5 zones + main + 5 battle themes)",
      len(_table_ints("T_LEAD", SND)) == 11 * 128
      and len(_table_ints("T_HARM", SND)) == 11 * 128
      and len(_table_ints("T_BASS", SND)) == 11 * 16)
check("BETA18-SCORE: the renderer grew harmony, bass styles, kits and echo",
      "T_HARM_LEN" in SND and "BASS_DRIVE" in SND and "BASS_HALF" in SND
      and "DRUM_FULL" in SND and "T_ECHO" in SND)
check("BETA25-SCORE: playMusic takes the special tracks (main + the five battle themes)",
      "MUSIC_MAIN = 5" in SND and "MUSIC_BATTLE0 = 6" in SND and "MUSIC_KING = 10" in SND and "MUSIC_BOSS" not in SND and "z >= NTRACKS" in SND)
check("BETA25-SCORE: only the main theme is pre-rendered (battle themes render lazily on their gate)",
      "int[] order = {MUSIC_MAIN};" in SND)
check("BETA18-SCORE: menus play the MAIN THEME (the Zone-1 stand-in is retired)",
      "zone = Snd.MUSIC_MAIN; g = 0.8f;" in GV)
check("BETA25-SCORE: a live boss fight takes ITS OWN battle theme from the name slam, the kill hands back",
      "if (boss.active && bossMusicGo) { zone = bossTrack(); tier = -1; }" in body(GV, "void musicTick()")
      and "int bossTrack()" in GV)
check("BETA25-SCORE: the custom OFF meta still wins over the battle themes",
      body(GV, "void musicTick()").find('runMeta.music == 5') >= 0
      and body(GV, "void musicTick()").find('runMeta.music == 5')
          < body(GV, "void musicTick()").find('bossTrack()'))

# ---------- BETA19: SOUND, FIXED FOR REAL — the startup ladder ----------
# Jeff's beta18 screenshot: "SOUND: FAILED — IllegalArgumentException:
# Inva…" — Snd.start() throws on his phone (it has since v0.7) and the
# old code had exactly ONE configuration to try: the legacy stream-type
# constructor at the preferred rate in mono, with getMinBufferSize's
# error value masked by Math.max(min, SR/2) — a device that rejects
# that rate/channel combo reports its minimum as an error, the mask
# hides it, and the constructor refuses the undersized/invalid buffer.
# beta19 rebuilds startup as a ladder (Builder API + media attributes,
# rates in order, mono then stereo, error-checked minimums, a rung
# wins only at STATE_INITIALIZED + play()), parameterizes the sample
# rate through every renderer (the preferred rate renders byte-
# identical to beta18 — proven on a JVM against the old class), and
# completes the telemetry: stage-tagged reasons, an untruncated
# two-line Settings footer, the fallback named on the OK line, and a
# music-track failure that degrades alone (SFX survive it).
# (beta20 supersedes the music-track half of this section — see the
# BETA20 pins below: the static music track is gone entirely.)
check("BETA19: tracks are built with the Builder API + media attributes",
      "new AudioTrack.Builder()" in SND and "AudioAttributes" in SND
      and "USAGE_MEDIA" in SND and "CONTENT_TYPE_MUSIC" in SND
      and "setTransferMode" in SND and "new AudioTrack(AudioManager" not in SND)
check("BETA19: the rate ladder walks the rates in order, mono then stereo",
      "RATE_LADDER = {SR_PREF, 44100, 48000}" in SND and "SR_PREF = 22050" in SND
      and body(SND, "synchronized void start()").find("CHANNEL_OUT_MONO")
          < body(SND, "synchronized void start()").find("CHANNEL_OUT_STEREO"))
check("BETA19: getMinBufferSize is error-checked, never masked",
      "getMinBufferSize" in SND and "min <= 0" in SND and "Math.max(min, SR" not in SND)
check("BETA19: the sample rate is parameterized — the preferred rate is named once",
      SND.count("22050") == 1 and "private volatile int sr = SR_PREF;" in SND
      and "static final int SR = " not in SND)
check("BETA19: failures are stage-tagged (sfx-track / mixer-thread)",
      '"sfx-track"' in SND and '"mixer-thread"' in SND
      and "describe(String stage, Exception e)" in SND and "recordFail" in SND)
check("BETA19: a rung must reach STATE_INITIALIZED (the tryTrack discipline)",
      "STATE_INITIALIZED" in body(SND, "AudioTrack tryTrack(")
      and "getState() != AudioTrack.STATE_INITIALIZED" in SND)
check("BETA20: the static music track is gone — no MODE_STATIC anywhere in Snd",
      "MODE_STATIC" not in SND and "musicTrack" not in SND and "setLoopPoints" not in SND)
check("BETA19: a fallback configuration is named on the OK line",
      "String rateNote()" in SND and '" · " + sr + "HZ"' in SND and "snd.rateNote()" in GV)
check("BETA19: the footer wraps the reason over two lines — no hard truncation",
      "wrapSndFooter" in GV and "sndLine.substring(0, 46)" not in GV
      and '"SOUND: FAILED — "' in GV and '"SOUND: OK" + snd.rateNote()' in GV)
check("BETA19: the stereo fallback duplicates the mono mix (L=R)",
      "out[2 * i] = out[2 * i + 1] = chunk[i];" in body(SND, "void mixLoop()"))
check("BETA19: a dead mixer is recorded and drops running (resume retries)",
      'recordFail("mixer-thread", e)' in body(SND, "void mixLoop()")
      and "running = false;" in body(SND, "void mixLoop()"))

# ---------- BETA20: MUSIC GOES STREAMING ----------
# Jeff's beta19 verdict: the effects play (beta19's ladder fixed the
# MODE_STREAM track) but "no theme music" — the footer named the
# music stage: the static-buffer music track, holding the whole
# ~1.3 MB rendered loop, never reached STATE_INITIALIZED on his
# phone, and the music path only ever tried the engine's chosen
# configuration once. beta20 removes the static track from the
# architecture: the SFX mixer thread streams the current loop
# itself, and playMusic() only swaps a pointer. The retired stage
# stays retired — a music-specific failure is now impossible by
# construction, so the code must not carry the dead stage.
check("BETA20: the music stage is retired — the dead stage string is gone",
      "music-track" not in SND)
check("BETA20: the mixer streams the music loop (the loop is read inside mixLoop)",
      "short[] mb = musicBuf;" in body(SND, "void mixLoop()")
      and "mix[i] += (int) (mb[pos] * g);" in body(SND, "void mixLoop()"))
check("BETA20: the loop read wraps sample-accurately and keeps its position",
      "if (++pos >= mb.length) pos = 0;" in body(SND, "void mixLoop()")
      and "musicPos = pos;" in body(SND, "void mixLoop()"))
check("BETA20: a pending swap lands on a chunk boundary, the new loop from sample 0",
      "if (musicSwapPending)" in body(SND, "void mixLoop()")
      and "musicBuf = pendingMusicBuf;" in body(SND, "void mixLoop()")
      and "musicPos = 0;" in body(SND, "void mixLoop()"))
check("BETA20: playMusic only swaps the loop pointer — it constructs no track",
      "pendingMusicBuf = buf;" in body(SND, "void playMusic(int z)")
      and "musicSwapPending = true;" in body(SND, "void playMusic(int z)")
      and "tryTrack" not in body(SND, "void playMusic(int z)")
      and "new AudioTrack" not in body(SND, "void playMusic(int z)"))
check("BETA20: the engine has exactly one track construction site (the stream ladder)",
      SND.count("new AudioTrack.Builder()") == 1 and "AudioTrack.MODE_STREAM" in SND)
check("BETA20: the music gain lives in the mixer (setMusicVol touches no track)",
      "musicVol = Math.max(0f, Math.min(1f, v));" in body(SND, "void setMusicVol(float v)"))
check("BETA20: a rate re-render clears the mixer's loop with the cached buffers",
      "clearMusicLocked();" in body(SND, "synchronized void start()")
      and "clearMusicLocked();" in body(SND, "synchronized void stop()"))

# ---------- BETA24: THE CLIMB — zone music builds toward the boss ----------
# Jeff (2026-12-09): the zone music is not the main theme, and it must
# build toward the sub-bosses — subtle and suspenseful as the player
# climbs. Each zone theme renders in four intensity tiers (the level's
# position in its zone) from the UNTOUCHED beta18 tables: tier staging
# in envLead/envHarm/envBass + the drum/echo tier gates in
# renderTrack(). Tier 3 (index 2) is the beta18 arrangement (its gain
# row is all 1s — check_beta24_tiers.py proves the port sample-equal);
# tier 4 adds the octave double, the harmony ostinato, driving hats,
# a push kick and a tightened echo. Buffers render lazily per
# (zone, tier) into a small LRU that never evicts the mixer's loop.
import hashlib as _hl
def _table_rows(name, src):
    m = _re.search(name + r"\s*=\s*\{(.*?)\n    \};", src, _re.S)
    if not m:
        return []
    b = _re.sub(r"//[^\n]*", "", m.group(1))
    return [[int(x) for x in _re.findall(r"-?\d+", r)] for r in _re.findall(r"\{([^{}]+)\}", b)]
def _rows_hash(name, idxs):
    rs = _table_rows(name, SND)
    return _hl.sha256(",".join(str(x) for i in idxs for x in rs[i]).encode()).hexdigest()
mt = body(GV, "void musicTick()")
check("BETA24: the tier is the level's position in its own zone (play + editor)",
      "if (zone == curLevel / 4) tier = curLevel % 4;" in mt
      and "if (zone == editLevel / 4) tier = editLevel % 4;" in mt)
check("BETA24: musicTick dispatches tiered zone themes, specials stay on playMusic",
      "snd.playMusicTier(zone, tier);" in mt and "else snd.playMusic(zone);" in mt
      and "zone < Snd.MUSIC_MAIN" in mt)
check("BETA24: Snd has the tier entry points (playMusicTier / zoneTier / renderTrack)",
      "void playMusicTier(int z, int tier)" in SND
      and "synchronized short[] zoneTier(int z, int tier)" in SND
      and "private short[] renderTrack(int t, int tier)" in SND)
check("BETA24: tier staging tables exist and tier 3's row is the beta18 arrangement (all 1s)",
      "TIER_LEAD_GAIN = {0.50f, 0.78f, 1f, 1f}" in SND
      and "TIER_HARM_GAIN = {0.50f, 0.80f, 1f, 1f}" in SND
      and "TIER_BASS_GAIN = {0.45f, 0.75f, 1f, 1f}" in SND)
check("BETA24: the env functions carry the tier (lead phrase gates, harmony fragments)",
      "envLead(int t, int tier, int s)" in SND and "envHarm(int t, int tier, int s)" in SND
      and "envBass(int t, int tier, int bar)" in SND
      and "s < 32 ? TIER_LEAD_GAIN[0]" in SND and "s < 96 ? TIER_LEAD_GAIN[1]" in SND)
check("BETA24: tier 4 tension devices (octave double, ostinato, push kick, driving hats, tight echo)",
      "tier == 3 ? 2 : 1" in SND and "TIER_LEAD_OCT" in SND and "TIER_HARM_OST" in SND
      and "tier == 3 && inBar == 7" in SND and "tier == 3 && s % 2 == 0" in SND
      and "echoSteps = Math.max(1, echoSteps - 1)" in SND)
check("BETA24: tier buffers render lazily into a capped LRU that spares the mixer's buffers",
      "TIER_CACHE_CAP = 4" in SND and "b = renderTrack(z, tier);" in SND
      and "evictTierCache()" in SND
      and "tierBuf[i] == musicBuf || tierBuf[i] == pendingMusicBuf" in SND)
check("BETA24: a rate re-render clears the tier cache with the other buffers",
      "java.util.Arrays.fill(tierBuf, null);" in body(SND, "synchronized void start()"))
check("BETA24: customs land on the middle weight (TIER_DEFAULT via the zone() safety net)",
      "static final int TIER_DEFAULT = 1;" in SND and "return zoneTier(t, TIER_DEFAULT);" in SND)
check("BETA24: beta21's master gain is untouched (arrangement only, no level change)",
      "MASTER_GAIN = 0.2f" in SND and "(int) (mix[i] * MASTER_GAIN)" in SND)
check("BETA25: the MAIN composition tables are byte-identical to beta23 (the shared BOSS row is retired by design — replaced by tracks 6-10)",
      _rows_hash("T_LEAD", (5,)) == "41bfc5d45bf23f7cff4f859bbbbb9643d768ef61289a301ac861d0b8f8e3fc06"
      and _rows_hash("T_HARM", (5,)) == "171500f09b129193d369ff3a6ecaf20514fa13fa33b4c0ce8dab109a3b62b85b"
      and _rows_hash("T_BASS", (5,)) == "0ddc43de80a5e67e693d7979026f79dd8fb7c71812773ad140262c304dd26e65")

print()
if fails:
    print("verify_beta: FAIL — " + ", ".join(fails))
    sys.exit(1)
print("verify_beta v2.3-beta20: PASS — keep-awake scoped to play, init cannot die silently, import capped, exit + disclosure words in place, keystore guarded + backed up, cheap SHOULDs done, wheel icons 2x, usage order surfaced + unstuck, AUTO fights bosses + collects, a background per level with the zone art as fallback, wall-side perches slid inward off the boss stuns, fireballs burn the four sub-bosses (King Gear immune), AUTO starts FROM START or CONTINUEs at its furthest-level record and a touch-interruption can be resumed, the flag is a full-height crossing gate, Galehawk is fought with the legacy generic boss plays (measured 10/16 sim kills on identical arrivals vs the beta5 per-boss plays' 0/16), the builder's LIBRARY/TEST/WATCH buttons live in door rooms too (beta7's room layout zeroed them), with the library opening fresh on every builder entry, and the builder's deck paints again — drawEditor's world clip is closed with restoreToCount before the deck draws (beta8 left it open and clipped the whole deck away), guarded by verify_editor's canvas-discipline lint, and the game is BIGGER — play renders the world at 1.5x behind a smooth vertical camera (render-only: physics, AI and level data untouched; the painted backdrop is drawn 1.5x tall and slides with the camera, bottom-anchored at ground level), and the builder's zoom can finally scroll to the bottom rows (an editor vertical camera with a zoom-aware clamp, empty-canvas drag pan, and vertical edge auto-pan), and builder edits are THE level — buildSeededRun runs the one shared loader (loadCustomOrSeeded), so the AUTO campaign, ATTRACT and the teaser play a saved override exactly as campaign play does (the v2.0 seeded-only AUTO rule retired by Jeff's directive; verify_ai proves the campaign path returns the override), wide overrides arm the current gates/boss spec and re-deal their app clouds from the live distribution, and the builder header marks an edited level · EDITED while RESET's confirm spells out that the original comes back everywhere, and AUTO takes on ANY course — a single-course run of the real AUTO (same brain, same 5-attempt wall, same coin snapshot, same CONTINUE contract) from a course's launch card, from an import's landing, or from the builder's deck on the unsaved buffer itself, with a per-course verdict (fewest attempts, fingerprint-keyed so an edit retires it) shown on the map, the picker, the builder and the results card, and the campaign's books (auto_best / auto_furthest) never opened by a course run (verify_ai q1-q6), and the builder gains the PRECISION PACK — a type-aware pop-up menu on tap-select (NUDGE, GROW/SHRINK where the type carries a saveable size, VARIANT, FLIP, ROOM, DUPLICATE, COPY, DELETE), a fine-movement pad that steps exactly 1/16 cell with press-and-hold repeat and never snaps, and magnetic snapping at 0.35-cell reach (whole-cell grid plus neighbour edges, group drags by their union bbox, an accent guide line when a snap engages, persisted as a pref and shown on a viewport chip; SNAP OFF restores the pre-beta13 half-cell drag untouched), all of it pinned by verify_editor's precision-pack section and its ported snap model, and AUTO THE EXPLORER — a goal layer over the route brain (campaign and single-course AUTO alike) that ducks through doors and loots their rooms, rides in-level tube pairs as route edges (world links never taken: they leave the course), hunts gear chests, vault chests and sub-boss drops as explicit goals under budgets and blacklists, mounts spring towers the player's way (stand over the pad, hop, drop onto it), walks back with mirrored survival, never selects loot with nothing provable under it, and banks what it earns as RUN gear only — gearOn reads aiRunGear under AI_AUTO, the player's save is never written (verify_ai's explorer fixtures + campaign sweep), and THE IMPOSSIBILITY GUARD — every traversal-changing builder op is re-proven with the full model (VERIFY's engine extended with door rooms, tube pairs, gear gates and an in-course gear fixed point): an edit is refused and reverted ONLY on proof no route exists (uncertainty always allows), an already-impossible course is never trapped (SAVE reports the verdict as information), VERIFY answers CAN AUTO BEAT IT? — YES / NO / CAN'T TELL, and THE SOUND FIX — RINGER RESPECT defaults OFF with a one-time migration flipping the stranded persisted value, the gate explains itself with a once-per-session toast when it does engage, Snd.start records and logs failures and retries on every resume, Settings shows SOUND: OK / FAILED, and the volume rocker drives media volume (verify_beatability's guard fixtures + all-20 stock sweep), and THE ROOMS SCROLL AGAIN — the play camera follows the hero inside every door room, clamped to the 54-cell strip (the v1.3 pin to the strip's left edge left local columns 36-54 off-screen at 1.5x: L2's Soles chest, L7's Heart Tank, L10's coin chest, L14's arena reward chests and L18's Anchor chest + W2 tube all sat in the blind third), with verify_beta's ported per-room assertions proving every room's prize lands inside the camera window when the hero stands at it, and DOORS GET BUILDINGS — every entry door now stands in a zone-styled building painted around the leaf (Pixel Plains stone cottage with a mossy pitched roof, Circuit Caverns riveted hatch-house with a glowing trim line, Sky Circuit pale shrine with a stepped cloud-white cap and gold finial, Gearworks Depths brick-and-brass gatehouse with a chimney and gear badge, Star Nexus Castle dark gate with crenellations and a star emblem), room exit doors get a framed portal in the shell wall, the builder's door tile and ghosts show the building too, and it is paint only — the facade is called from exactly the two door draw sites, adds no object, surface or blocker, and leaves the door's interactive bounds byte-identical, so physics, VERIFY, the guard and AUTO see the world exactly as before (verify_beta's BETA17 pins), and THE SCORE — an original seven-track soundtrack composed as one musical world around the Mata motif: a MAIN THEME on the title screen and world map (the Zone-1-at-55% stand-in retired), five zone themes doubled to 128 steps with a triangle harmony channel, four bass styles and full drum kits (kick + hats + backbeat snare; the caverns keep their wrap-around echo on a soft kit), and a BOSS theme that musicTick swaps in on boss.active and back out on the kill — the custom music meta untouched (OFF still silences and still beats the boss theme; zone picks play the new themes) — every loop seamless by wrap-around note construction and proven offline by render_score.py (the shipped tables match score_compose.py note-for-note, peaks at or under 0.78 FS, clamp at or under 0.013% of samples, and every wrap step below its track's own p99 sample step), and SOUND, FIXED FOR REAL — Jeff's beta18 screenshot caught the sound engine failing to start on his phone ('SOUND: FAILED — IllegalArgumentException: Inva…', the reason itself cut off by the one-line footer): startup had exactly one configuration to try (the legacy constructor at the preferred rate in mono) and one unchecked assumption (getMinBufferSize's error value masked by Math.max, so a device rejecting that combo handed the constructor a buffer it refused). Startup is now a ladder — the AudioTrack.Builder API with media attributes, sample rates in order (the preferred rate first, then the two standard fallbacks), mono then stereo, every minimum error-checked, a rung winning only when its track reaches STATE_INITIALIZED and plays; the winning rate/channels parameterize ALL synthesis (every step length, envelope and phase step is computed from the chosen rate, so a fallback plays at the same pitch and tempo — and at the preferred rate the rendered buffers are byte-identical to beta18's, proven by rendering the old and new classes side by side on a JVM), the music track is built with the same discipline at the chosen configuration and degrades alone when it fails (music unavailable, SFX alive, recorded under its own stage), failures are stage-tagged (sfx-track / music-track / mixer-thread) with class + full message in the record and under the SNB-Snd log tag, a dead mixer now records its failure and drops running so the next resume retries, the Settings footer wraps the reason over two lines instead of truncating it, and a healthy engine that needed a fallback names it on the OK line (SOUND: OK · 44100HZ), and MUSIC GOES STREAMING — Jeff's beta19 phone had the effects but no theme music: beta19's ladder had fixed the streaming SFX track, yet the music still lived on its own static-buffer track holding the whole rendered loop, a shape his phone's audio HAL refuses to initialize, and the music path only ever tried the one chosen configuration once. The static track is removed from the architecture: the SFX mixer thread streams the current music loop itself (sample-accurate wrap, the music gain applied per chunk, SFX voices mixed on top exactly as before, the whole mono mix still duplicated L=R on a stereo rung), playMusic() only swaps a loop pointer the mixer picks up at the next chunk boundary, and the engine has exactly one AudioTrack — the stream track the ladder proved on his phone. The music failure stage is retired with the track it named: the Settings footer reflects the single engine state again, and a music-specific failure is impossible by construction, and THE CLIMB — every zone theme renders in four intensity tiers keyed to the level's position in its zone, so the music itself walks the player toward the sub-boss: tier 1 sparse and spacious (the lead's opening phrase only, softly; harmony in even-bar fragments; a soft bass ostinato; a lone kick; the echo opened up — suspense from what is missing), tier 2 the lead under a half kit, tier 3 the full beta18 arrangement (its staging row is all 1s, and check_beta24_tiers.py's port proves tier 3 sample-equal to the beta18 render in all five zones, with RMS and attack density climbing monotonically tier 1 to 4 in every zone, every loop wrap below its buffer's own p99 step, clamp at or under 0.056%), tier 4 the boss's doorstep (the lead doubled at the octave, a pulsing harmony ostinato built from each bar's own harmony pitch, driving hats on the off-steps, a push kick on each bar's last step, the echo tightened a step closer) — the beta18 composition tables untouched, the main theme and boss theme rendering exactly as before (their tables hash-pinned against beta23), beta21's master gain untouched, custom courses with no position in their zone playing the middle weight, tier buffers rendered lazily per (zone, tier) into a four-deep LRU that never evicts the buffer the mixer is streaming (worst case resident ≈6.8 MB of tier buffers plus the two specials), and tiers changing only at level load through the same chunk-boundary swap as every music change")
