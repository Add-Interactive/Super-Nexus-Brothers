#!/usr/bin/env python3
"""v0.4.1 migration check: port of GameView.isSeededEquivalent's MATCHER
(the multiset comparison), exercised on fixture object lists.

What this does NOT port: genSeeded itself (Android/Java). In the real code
the seeded list is regenerated with groundY temporarily set to the custom
file's own START anchor, which reproduces the layout the builder loaded —
including files saved under v0.3's taller full-screen geometry. Here the
fixture `seeded_at_anchor` stands in for that regenerated list, and fixture
C demonstrates why the anchor step is load-bearing: comparing the same
custom file against a seeded list generated at the WRONG groundY (v0.4's
smaller viewport groundY -> fewer platform tiers, shifted ground y) fails,
so without anchor regeneration the stale file would never migrate.

Matcher rules mirrored 1:1 from the Java:
  - v2.2-beta3: O_APP objects are stripped from BOTH lists before
    matching — app clouds are the live usage distribution snapshotted
    at save time, not authored layout (see Fixture M)
  - equal list sizes required (after the strip)
  - multiset match (each seeded object consumed at most once)
  - type / variant / w / flip exact; x / y / rng within 0.6 cells
  - pkg must match exactly (incl. both-null); cls compared only when both set
"""
import copy, json, sys

TOL = 0.6
O_PLAT, O_NEXUS, O_ENEMY, O_DECOR, O_APP, O_FLAG, O_START = 0, 3, 12, 13, 14, 15, 16

def obj(t, x, y, variant=0, w=8, flip=False, rng=0.0, pkg=None, cls=None):
    return dict(type=t, variant=variant, x=x, y=y, w=w, flip=flip, rng=rng, pkg=pkg, cls=cls)

def seeded_at_anchor(gy):
    """Representative genSeeded output at ground anchor gy (v0.3: gy=113)."""
    out = []
    # platform tier chain, tiers every 5.1 cells from gy-5.1 down to >= 9.5
    ty, i = gy - 5.1, 0
    while ty >= 9.5:
        out.append(obj(O_PLAT, 10 + (i % 5) * 7, ty, variant=1, w=12))
        ty -= 5.1; i += 1
    out.append(obj(O_DECOR, 4.0, gy, variant=2, w=2))
    out.append(obj(O_APP, 16.0, gy - 5.1, pkg="com.example.mail", cls=".MainActivity"))
    out.append(obj(O_APP, 30.0, gy, pkg="com.example.maps", cls=".MapsActivity"))
    out.append(obj(O_NEXUS, 8.0, gy - 5.0, w=3))
    out.append(obj(O_ENEMY, 20.0, gy, variant=0, w=4, rng=11.0))
    out.append(obj(O_START, 5.0, gy, w=3))
    out.append(obj(O_FLAG, 48.5, gy, w=3))
    return out

def is_seeded_equivalent(seeded, objs):
    """1:1 port of the Java matcher (seeded list passed in place of genSeeded)."""
    if objs is None:
        return False
    # v2.2-beta3 (Java stripAppObjs): app clouds never decide equivalence.
    seeded = [o for o in seeded if o["type"] != O_APP]
    objs = [o for o in objs if o["type"] != O_APP]
    if len(seeded) != len(objs):
        return False
    used = [False] * len(seeded)
    for o in objs:
        found = False
        for i, s in enumerate(seeded):
            if used[i]:
                continue
            if s["type"] != o["type"] or s["variant"] != o["variant"] or s["w"] != o["w"] or s["flip"] != o["flip"]:
                continue
            if abs(s["x"] - o["x"]) > TOL or abs(s["y"] - o["y"]) > TOL or abs(s["rng"] - o["rng"]) > TOL:
                continue
            if (s["pkg"] is None) != (o["pkg"] is None):
                continue
            if s["pkg"] is not None and s["pkg"] != o["pkg"]:
                continue
            if s["cls"] is not None and o["cls"] is not None and s["cls"] != o["cls"]:
                continue
            used[i] = True; found = True; break
        if not found:
            return False
    return True

def rounded(objs):
    """Simulate the JSON store: x/y/rng rounded to 0.1 (saveCustom)."""
    out = copy.deepcopy(objs)
    for o in out:
        o["x"] = round(o["x"] * 10) / 10.0
        o["y"] = round(o["y"] * 10) / 10.0
        o["rng"] = round(o["rng"] * 10) / 10.0
    return out

fails = 0
def check(name, got, want):
    global fails
    ok = got == want
    if not ok: fails += 1
    print(f"{'PASS' if ok else 'FAIL'}  {name}: equivalent={got} (expected {want})")

GY_V03 = 113.0   # v0.3 full-screen groundY on a 2400px phone (rows 120 - 7)
GY_V04 = 84.0    # v0.4 viewport groundY (rows ~91 - 7)

seeded_v03 = seeded_at_anchor(GY_V03)

# Fixture A: custom file = verbatim copy of the v0.3 seeded layout (unedited
# builder SAVE). Compared against genSeeded regenerated at its own anchor
# (113) -> must be equivalent -> file deleted, wide level used.
custom_a = rounded(seeded_at_anchor(GY_V03))
check("A unedited v0.3 save migrates", is_seeded_equivalent(seeded_v03, custom_a), True)

# Fixture B: same file but ONE platform moved +3 cells -> genuinely edited
# -> must NOT be equivalent -> custom level survives untouched.
custom_b = rounded(seeded_at_anchor(GY_V03))
for o in custom_b:
    if o["type"] == O_PLAT:
        o["x"] += 3.0
        break
check("B one moved object survives", is_seeded_equivalent(seeded_v03, custom_b), False)

# Fixture C: fixture A compared against a seeded list generated at the WRONG
# anchor (v0.4 groundY) -> count + y mismatch -> not equivalent. This is the
# failure mode the anchor-regeneration in isSeededEquivalent exists to avoid.
seeded_wrong_anchor = seeded_at_anchor(GY_V04)
check("C wrong-anchor comparison fails (anchor step is load-bearing)",
      is_seeded_equivalent(seeded_wrong_anchor, custom_a), False)

# Fixture D: an object DELETED in the builder (count changes) -> edited -> survives.
custom_d = rounded(seeded_at_anchor(GY_V03))[:-1]
check("D deleted object survives", is_seeded_equivalent(seeded_v03, custom_d), False)

# Fixture M (v2.2-beta3): the same unedited save, but its app clouds are a
# STALE DISTRIBUTION SNAPSHOT — different pkgs in different slots (the
# order the apps were in when the file was saved, e.g. alphabetical before
# Usage Access was granted). Authored objects are untouched, so the file
# must STILL migrate; before beta3 the pkg/position mismatch made this
# comparison fail forever and the frozen clouds ruled the level.
custom_m = rounded(seeded_at_anchor(GY_V03))
apps_m = [o for o in custom_m if o["type"] == O_APP]
apps_m[0]["pkg"], apps_m[1]["pkg"] = "com.example.chat", "com.example.bank"
apps_m[0]["x"], apps_m[1]["x"] = apps_m[1]["x"], apps_m[0]["x"]
check("M stale app-distribution snapshot still migrates", is_seeded_equivalent(seeded_v03, custom_m), True)

# ================= v0.5 additions =================
# Ports of: parseCustom (v1/v2 acceptance + worldW), buildCustomRuntime's
# ground derivation (O_GROUND -> segments, legacy fallback), the wide
# seeded-equivalence check, and the one-time level-1 wipe gate.
O_GROUND, O_STAR, O_HEART, O_BERRY = 21, 18, 19, 20
COLS = 54
WW = 270.0

def parse_custom(doc):
    """1:1 port of the Java parse: returns (objs, worldW) or None."""
    if doc is None:
        return None
    v = doc.get("v", 1)
    if v not in (1, 2, 3, 4):
        return None
    ww = doc.get("worldW", COLS) if v >= 2 else COLS
    ww = max(COLS, min(400, ww))
    return doc["objs"], ww

def parse_meta(doc):
    """Port of loadMetaJson (v1.9 §3.9): a missing meta block — every
    v1-v3 file — reads as inherit-slot defaults; a v4 block is honoured
    field by field, absent fields defaulting the same way."""
    m = doc.get("meta") or {}
    return {"name": m.get("name", ""), "zone": m.get("zone", -1),
            "music": m.get("music", -1), "par": m.get("par", 0),
            "hero": m.get("hero", -1), "req": bool(m.get("req", False))}

META_DEFAULT = {"name": "", "zone": -1, "music": -1, "par": 0, "hero": -1, "req": False}

def ground_segments(objs, ww):
    """1:1 port of buildCustomRuntime's ground logic."""
    grounds = sorted([o for o in objs if o["type"] == O_GROUND], key=lambda o: o["x"])
    if not grounds:
        return [(0.0, float(ww))]          # legacy fallback: full-width ground
    return [(o["x"], o["x"] + o["w"]) for o in grounds]

def check2(name, got, want):
    global fails
    ok = got == want
    if not ok: fails += 1
    print(f"{'PASS' if ok else 'FAIL'}  {name}: {got!r} (expected {want!r})")

# Fixture E: v1 file (no worldW, no O_GROUND) -> legacy single-screen:
# worldW = COLS and the ground is the full-width fallback.
v1_doc = {"v": 1, "objs": [obj(O_START, 5.0, 84.0, w=3), obj(O_FLAG, 48.5, 84.0, w=3)]}
objs_e, ww_e = parse_custom(v1_doc)
check2("E v1 worldW is COLS", ww_e, COLS)
check2("E v1 ground is full-width fallback", ground_segments(objs_e, ww_e), [(0.0, 54.0)])

# Fixture F: v2 wide file -> worldW 270, segments come from the O_GROUND
# runs (sorted), pits are the gaps between runs.
v2_doc = {"v": 2, "worldW": 270, "objs": [
    obj(O_GROUND, 40.0, 84.0, w=30), obj(O_GROUND, 0.0, 84.0, w=32),
    obj(O_GROUND, 78.0, 84.0, w=192), obj(O_START, 5.0, 84.0, w=3), obj(O_FLAG, 264.5, 84.0, w=3)]}
objs_f, ww_f = parse_custom(v2_doc)
check2("F v2 worldW is 270", ww_f, 270)
check2("F v2 segments from O_GROUND", ground_segments(objs_f, ww_f),
       [(0.0, 32.0), (40.0, 70.0), (78.0, 270.0)])

# Fixture G: v2 file equal to the wide seeded list -> wide equivalence ->
# treated as seeded (file deleted on load, wide seeded level used).
def wide_seeded_fixture():
    out = [obj(O_GROUND, 0.0, 84.0, w=32), obj(O_GROUND, 40.0, 84.0, w=30),
           obj(O_GROUND, 78.0, 84.0, w=192)]
    out.append(obj(O_START, 5.0, 84.0, w=3))
    out.append(obj(O_FLAG, 264.5, 84.0, w=3))
    out.append(obj(O_STAR, 60.0, 80.0, w=3))
    return out
check2("G v2 == wide seeded migrates", is_seeded_equivalent(wide_seeded_fixture(), rounded(wide_seeded_fixture())), True)

# Fixture H: same v2 file + one power-up moved/added -> genuinely custom -> survives.
custom_h = rounded(wide_seeded_fixture())
custom_h.append(obj(O_BERRY, 120.0, 79.0, w=3))
check2("H v2 with extra power-up survives", is_seeded_equivalent(wide_seeded_fixture(), custom_h), False)

# Fixture I: the one-time level-1 wipe. Model of the constructor gate:
# flag unset -> delete index 0 only, set flag. Flag set -> nothing deleted.
def first_launch_v05(prefs, files):
    if not prefs.get("wipe_level1_v05_done", False):
        files.discard(0)
        prefs["wipe_level1_v05_done"] = True
        return True
    return False
prefs_i, files_i = {}, {0, 3, 7}
check2("I wipe fires on first v0.5 launch", first_launch_v05(prefs_i, files_i), True)
check2("I only index 0 deleted", files_i, {3, 7})
check2("I wipe does not refire", first_launch_v05(prefs_i, files_i), False)
check2("I other files untouched after refire check", files_i, {3, 7})

# Fixture J (v1.9 §3.9): a v4 file with an all-default meta block parses
# exactly like its v2 twin, and the meta reads as inherit-slot defaults.
v4_default = {"v": 4, "worldW": 270, "meta": dict(META_DEFAULT), "objs": rounded(wide_seeded_fixture())}
objs_j, ww_j = parse_custom(v4_default)
check2("J v4 worldW honoured", ww_j, 270)
check2("J v4 default meta", parse_meta(v4_default), META_DEFAULT)
check2("J v1-v3 file (no meta) defaults the same", parse_meta({"v": 2, "objs": []}), META_DEFAULT)

# Fixture K (v1.9 §3.9): a v4 file with a real meta block keeps every
# field through the parse — name, theme, music-off, par, designed hero.
v4_meta = {"v": 4, "worldW": 270,
           "meta": {"name": "SKY FORT", "zone": 2, "music": 5, "par": 95, "hero": 3, "req": True},
           "objs": rounded(wide_seeded_fixture())}
check2("K v4 meta preserved", parse_meta(v4_meta),
       {"name": "SKY FORT", "zone": 2, "music": 5, "par": 95, "hero": 3, "req": True})
check2("K partial meta defaults the rest", parse_meta({"v": 4, "meta": {"hero": 1}}),
       {"name": "", "zone": -1, "music": -1, "par": 0, "hero": 1, "req": False})

# Fixture L (v1.9 §3.14): seeded retirement now requires BOTH object
# equivalence AND default meta — a settings-only custom (seeded layout,
# custom name/par) must survive the load path.
def retires(objs, doc):
    return is_seeded_equivalent(wide_seeded_fixture(), objs) and parse_meta(doc) == META_DEFAULT
check2("L seeded layout + default meta retires", retires(rounded(wide_seeded_fixture()), v4_default), True)
check2("L seeded layout + custom meta survives", retires(rounded(wide_seeded_fixture()), v4_meta), False)

# Fixture N (v2.3-beta2): the beta1 seeded-copy retirement. A builder
# file saved under beta1 that is still just the beta1 seeded layout must
# retire against the frozen beta1 reproduction (v23SeededObjs), so the
# vertical redesign takes over; a genuinely edited file must survive.
# Progress preservation is structural: stars/shards/gear/unlocks are
# prefs, the retirement deletes only the level file — asserted against
# the Java block below (it must contain no prefs write).
def beta1_seeded_fixture():
    # stands in for the frozen beta1 reproduction of one level
    out = [obj(O_GROUND, 0.0, 84.0, w=54), obj(O_GROUND, 62.0, 84.0, w=44),
           obj(O_GROUND, 118.0, 84.0, w=152)]
    out.append(obj(O_START, 5.0, 84.0, w=3))
    out.append(obj(O_FLAG, 264.5, 84.0, w=3))
    out.append(obj(O_PLAT, 23.0, 78.9, w=10))   # a beta1 tier plat
    return out
check2("N beta1 seeded copy retires", is_seeded_equivalent(beta1_seeded_fixture(), rounded(beta1_seeded_fixture())), True)
moved_n = rounded(beta1_seeded_fixture())
moved_n[5] = obj(O_PLAT, 25.0, 78.9, w=10)   # one object moved 2 cells: a real edit
check2("N edited beta1-era file survives", is_seeded_equivalent(beta1_seeded_fixture(), moved_n), False)
GV = open('/home/hatch/workspace/super-nexus-brothers/app/src/com/addinteractive/supernexus/GameView.java').read()
check2("N Java carries isV23SeededEquivalent", 'isV23SeededEquivalent' in GV, True)
check2("N Java genVert defaults to the vertical layout", 'boolean genVert = true;' in GV, True)
_blk = GV[GV.index('isV23SeededEquivalent(idx, raw)') - 400: GV.index('isV23SeededEquivalent(idx, raw)') + 400]
check2("N retirement block writes no prefs (progress survives)", ('prefs.edit' not in _blk) and ('.putInt(' not in _blk) and ('.putBoolean(' not in _blk), True)
check2("N retirement is meta/rooms guarded like the seeded path", ('customVersion(idx) >= 2' in _blk) and ('!customHasRooms(idx)' in _blk) and ('metaDefault' in _blk), True)

# Fixture O (v2.3-beta23): the pre-beta23 seeded-copy retirement. A
# builder file saved under beta22 or earlier that is still just the
# pre-beta23 seeded layout (L12's pound-gate lower route in its
# original shape) must retire against the frozen reproduction
# (preBeta23SeededObjs), so the fall-in spring fix takes over; a
# genuinely edited file must survive. Same structural guarantees as N.
def pre_beta23_seeded_fixture():
    # stands in for the frozen pre-beta23 reproduction of one level
    out = [obj(O_GROUND, 0.0, 84.0, w=54), obj(O_GROUND, 62.0, 84.0, w=44),
           obj(O_GROUND, 118.0, 84.0, w=152)]
    out.append(obj(O_START, 5.0, 84.0, w=3))
    out.append(obj(O_FLAG, 264.5, 84.0, w=3))
    out.append(obj(O_PLAT, 108.0, 87.5, w=14))   # the old lower plat, exactly under the crack
    return out
check2("O pre-beta23 seeded copy retires", is_seeded_equivalent(pre_beta23_seeded_fixture(), rounded(pre_beta23_seeded_fixture())), True)
moved_o = rounded(pre_beta23_seeded_fixture())
moved_o[5] = obj(O_PLAT, 108.0, 87.5, w=23)   # the beta23 plat width: a different generation, not this fixture's
check2("O beta23-generation file does not retire against the old reproduction", is_seeded_equivalent(pre_beta23_seeded_fixture(), moved_o), False)
check2("O Java carries isPreBeta23SeededEquivalent", 'isPreBeta23SeededEquivalent' in GV, True)
check2("O Java genBeta23 defaults to the fixed gate", 'boolean genBeta23 = true;' in GV, True)
_blk_o = GV[GV.index('isPreBeta23SeededEquivalent(idx, raw)') - 400: GV.index('isPreBeta23SeededEquivalent(idx, raw)') + 400]
check2("O retirement block writes no prefs (progress survives)", ('prefs.edit' not in _blk_o) and ('.putInt(' not in _blk_o) and ('.putBoolean(' not in _blk_o), True)
check2("O retirement is meta/rooms guarded like the seeded path", ('customVersion(idx) >= 2' in _blk_o) and ('!customHasRooms(idx)' in _blk_o) and ('metaDefault' in _blk_o), True)

print("RESULT:", "ALL MIGRATION CHECKS PASS" if fails == 0 else f"{fails} FAILURES")
sys.exit(1 if fails else 0)
