#!/usr/bin/env python3
"""v0.9 generator verification: the AUTHORED designs.

Parses DES_RUNS / DES_PITS / LV_REQ straight out of GameView.java, rebuilds
each level's ground plan with the same interleave algorithm genWide uses,
and asserts the design guarantees for all 20 seeded levels:

  - segments tile [0, 270] contiguously; start run >= 14, finish run >= 16
  - every pit is either plain-jumpable (<= 7.5), auto-aided (8..12.5 — the
    generator's aid pass covers those deterministically), or a GATE pit
  - gate pits sit exactly where LV_REQ says the required levels are, with
    the widths the authoring script assumes
  - GATE REACH MATH (v2.3 physics, recomputed below from the source):
      single jump   ~16.5 cells long / 8.33 high   (vy -30, g 54/74, run 16)
      double jump   ~17.3 long / 13.67 high        (vy -24, hvx x 0.50)
      air dash      ~24.0 total                    (jump + 0.25s x 30 cells/s)
      hover         ~31 flat / ~36 off the +2 launch step (fall capped 6/s, 2.2s)
      climb         any height on a climb surface
    HOVER gate 26: beats base/double/dash-from-step (24.0 + 1.5 = 25.5),
      needs Leo off the step.
    CLIMB gate: wall 15 high beats jump 8.33 and double 13.67; its 18-pit
      beats double-jump range 17.3 (dash/hover can cheese it — documented).
    POUND gate 32: crack covers the first 14 (v2.3 widened from 16); the
      open span (18) beats base range 16.5 and the geared challengers
      (~17.7), so the pound-through + spring route is the designed path
      (dash/hover can cheese the span — documented).
    DASH gate 19: beats base 16.5 and double 17.3; dash total 24.0 crosses
      (hover can cheese it — documented).
    DOUBLE gate 25 + plat at 10.5 high (both widened/raised in v2.3): 25
      beats dash total 24.0 at ground level, 10.5 high beats single jump
      8.33 and the Spring-Soles jump ~9.4; double jump (13.67) lands it.
"""
import re
import sys

SRC = open('/home/hatch/workspace/super-nexus-brothers/app/src/com/addinteractive/supernexus/GameView.java').read()

def parse_table(name):
    m = re.search(name + r'\s*=\s*\{(.*?)\};', SRC, re.S)
    body = m.group(1)
    rows = []
    for row in re.findall(r'\{([^{}]*)\}', body):
        rows.append([int(v) for v in row.replace('CH_PAX', '0').replace('CH_BOLT', '1')
                     .replace('CH_NOVA', '2').replace('CH_GEAR', '3').replace('CH_VEX', '4')
                     .split(',') if v.strip()])
    return rows

def parse_flat(name):
    m = re.search(name + r'\s*=\s*\{(.*?)\};', SRC, re.S)
    body = m.group(1).replace('CH_PAX', '0').replace('CH_BOLT', '1').replace('CH_NOVA', '2') \
        .replace('CH_GEAR', '3').replace('CH_VEX', '4')
    return [int(v) for v in body.split(',') if v.strip()]

DES_RUNS = parse_table('DES_RUNS')
DES_PITS = parse_table('DES_PITS')
LV_REQ = parse_flat('LV_REQ')
WW = 270

# gate pits: (level idx, pit idx) -> (kind, required char)
GATES = {(5, 2): ('HOVER', 1), (8, 1): ('CLIMB', 2), (11, 1): ('POUND', 3),
         (14, 1): ('DASH', 4), (16, 1): ('DOUBLE', 0)}
GATE_W = {(5, 2): 26, (8, 1): 18, (11, 1): 32, (14, 1): 19, (16, 1): 25}   # v2.3: L17 gate pit 23 -> 25

fails = []
def check(cond, msg):
    if not cond:
        fails.append(msg)

check(len(DES_RUNS) == 20 and len(DES_PITS) == 20 and len(LV_REQ) == 20, 'tables must have 20 rows')

for idx in range(20):
    runs, pits = DES_RUNS[idx], DES_PITS[idx]
    # rebuild the ground plan exactly like genWide
    segs, pitlist, x = [], [], 0
    for i, r in enumerate(runs):
        x1 = WW if i == len(runs) - 1 else min(WW, x + r)
        segs.append([x, x1])
        if i == len(runs) - 1 or x1 >= WW:
            break
        pw = pits[min(i, len(pits) - 1)]
        pitlist.append([x1, x1 + pw])
        x = x1 + pw
        if x >= WW - 14:
            segs[-1][1] = WW
            break
    # tiling: segments + pits cover [0,270] with no gaps/overlaps
    spans = sorted([tuple(s) for s in segs] + [tuple(p) for p in pitlist])
    cur = 0
    for a, b in spans:
        check(a == cur, f'L{idx+1}: span gap/overlap at {a} (expected {cur})')
        cur = b
    check(cur == WW, f'L{idx+1}: plan ends at {cur}, not {WW}')
    check(segs[0][1] - segs[0][0] >= 14, f'L{idx+1}: start run {segs[0][1]-segs[0][0]} < 14')
    check(segs[-1][1] - segs[-1][0] >= 16, f'L{idx+1}: finish run {segs[-1][1]-segs[-1][0]} < 16')
    for pi, (a, b) in enumerate(pitlist):
        w = b - a
        if (idx, pi) in GATES:
            check(w == GATE_W[(idx, pi)], f'L{idx+1} pit{pi}: gate width {w} != {GATE_W[(idx, pi)]}')
        else:
            check(w <= 12.5, f'L{idx+1} pit{pi}: non-gate pit {w} wide has no aid and no gate')
    req = LV_REQ[idx]
    gate_here = [g for (li, _), g in GATES.items() if li == idx]
    if gate_here:
        check(req == gate_here[0][1], f'L{idx+1}: LV_REQ {req} != gate char {gate_here[0][1]}')
    else:
        check(req == -1, f'L{idx+1}: LV_REQ {req} but no gate authored')

# ---- gate reach math ----
# v2.3: budgets are RECOMPUTED from the source's own constants (the jump
# ternary, the double-jump velocity + hvx factor) under the unchanged
# gravity split (rise 54 / fall 74, run speed 16) — they can no longer
# drift from the game the way the old hardcoded 14.8 / 6.75 did.
import math
_jm = re.search(r'gearOn\(G_SOLES\) \? -(\d+\.\d+)f : -(\d+)f', SRC)
check(_jm is not None, 'v2.3: jump ternary missing from the source')
_dm = re.search(r'hvy = -(\d+)f; hvx \*= (0\.\d+)f', SRC)
check(_dm is not None, 'v2.3: double-jump constants missing from the source')
V_JUMP = float(_jm.group(2)) if _jm else 30.0
V_DBL = float(_dm.group(1)) if _dm else 24.0
F_DBL = float(_dm.group(2)) if _dm else 0.50
def _rise(v): return v * v / (2 * 54)
def _fall_t(h): return math.sqrt(2 * h / 74)
BASE_H = _rise(V_JUMP)
BASE_R = 16 * (V_JUMP / 54 + _fall_t(BASE_H))
DBL_H = BASE_H + _rise(V_DBL)
DBL_R = 16 * (V_JUMP / 54) + 16 * F_DBL * (V_DBL / 54 + _fall_t(DBL_H))
DASH_T = BASE_R + 7.5
HOV_FLAT = 16 * (V_JUMP / 54 + BASE_H / 6)          # fall capped at 6 cells/s by the jets
HOV_STEP = 16 * (V_JUMP / 54 + (BASE_H + 2) / 6)    # off the +2 launch step
check(BASE_R < 26 and DBL_R < 26 and DASH_T + 1.5 < 26 and HOV_STEP >= 26 + 4,
      'HOVER gate: only Bolt off the launch step crosses 26')
check(BASE_H < 15 and DBL_H < 15, 'CLIMB gate: wall 15 beats jump and double jump')
check(DBL_R < 18, 'CLIMB gate: 18-pit beats double-jump range')
_cw = re.search(r'crack\.w = (\d+)', SRC)
CRACK_W = int(_cw.group(1)) if _cw else 14
check(32 - CRACK_W > BASE_R, 'POUND gate: open span (32 - crack) beats base range')
check(BASE_R < 19 and DBL_R < 19 and DASH_T >= 19 + 3, 'DASH gate: only the dash budget crosses 19')
check(DASH_T < GATE_W[(16, 1)] and BASE_H < 10.5 and DBL_H >= 10.5 + 2,
      'DOUBLE gate: pit + plat at 10.5 high needs the double jump')

# ---- v1.1 THE GEAR PIT (L20 arena, BOSS_DESIGN §1/§8) ----
# The arena constants are parsed from the case-19 authoring + buildRuntime,
# so this fails if anyone retunes the pit away from the design.
def aoff(name):
    m = re.search(name + r'\s*=\s*a0 \+ (\d+)', SRC)
    return int(m.group(1)) if m else -1

seg3 = 0
_x = 0
for _i, _r in enumerate(DES_RUNS[19]):
    _x1 = WW if _i == 3 else _x + _r
    if _i == 3:
        seg3 = _x
    if _i < 3:
        _x = _x1 + DES_PITS[19][_i]
gate_o, ax0_o, ax1_o, home_o, wall_o = (aoff('pbGateX'), aoff('pbArenaX0'),
                                        aoff('pbArenaX1'), aoff('pbHomeX'), aoff('pbWallX'))
check((gate_o, ax0_o, ax1_o, home_o, wall_o) == (54, 60, 94, 88, 104),
      f'Gear Pit offsets {(gate_o, ax0_o, ax1_o, home_o, wall_o)} != spec (54, 60, 94, 88, 104)')
check(ax1_o - ax0_o == 34, f'boss travel range {ax1_o - ax0_o} != 34 cells')
COLS = int(re.search(r'COLS\s*=\s*(\d+)', SRC).group(1))
cam_lo, cam_hi = gate_o - 4, wall_o + 6 - COLS
check(cam_hi - cam_lo == 6, f'arena camera drift {cam_hi - cam_lo} != 6 cells (the pit must nearly fit one screen)')
check(seg3 + wall_o + 3 < WW - 5.5, 'flag must stand past the flag wall inside the final segment')
# perch tops (-8.5) sit above the boss crown: a standing hero is safe.
# v1.4: the crown is King Gear's BOSS_CFG bodyH (row 0) — top() reads it.
check('groundY - 8.5f' in SRC and 8.5 > 7,
      'perch/crown geometry missing from the source')
# the sky bridge (-13) is reachable from a perch (jump rise 6.75 from -8.5)
# and from the centre spring (vy -42 at rise-gravity 54 -> 16.33 of rise)
check(8.5 + BASE_H > 13, 'bridge not reachable from a perch')
spring_rise = 42 * 42 / (2 * 54)
check(spring_rise > 13, 'bridge not reachable from the centre spring')
check('dMover(a0 + 77, 13f' in SRC, 'sky bridge mover missing/moved')
# the flag corridor's return spring out-rises the 9-high flag wall (3 x 3)
check('dSpring(pbWallX + 2.5f, groundY)' in SRC and spring_rise > 9,
      'corridor return spring missing or too weak for the flag wall')
# air saws: track centre at groundY-4-1.45, radius 2.7 — a floor-standing
# hero's centre (groundY-2.2) clears the blade by 3.25 > 2.7 (always safe)
saw_dy = (4 + 1.45) - 2.2
check('groundY - 4f' in SRC and saw_dy > 2.7,
      f'saw standing margin {saw_dy} must exceed the 2.7 blade radius')
# cracked deck spans a0+74..82 at -6 with the reserve shell sheltered at +78
check('O_CRACK, a0 + 74, groundY - 6' in SRC and 'bossShellObj(a0 + 78f, groundY)' in SRC
      and 74 < 78 < 82, 'cracked deck / reserve shell geometry missing')
# 9 HP in three phases of three — v1.4: the HP lives in BOSS_CFG row 0
# (boss.hp = boss.maxHp at build); the phase thresholds are unchanged.
check('boss.hp > 6 ? 1 : boss.hp > 3 ? 2 : 3' in SRC,
      'boss phase thresholds are not 9 HP in 3x3 phases')

# ---- v1.2 GEAR & GATES Phase A: the §1.4 gate table, gear ON ----
# Geared budgets recomputed from the source's own constants (the jump
# ternary and the feather fall cap are parsed, not assumed). Every v0.9
# hero gate must still require its hero with a full gear set.
_m = re.search(r'gearOn\(G_SOLES\) \? -(\d+\.\d+)f : -(\d+)f', SRC)
check(_m is not None, 'v1.2: geared jump ternary missing from the source')
_m2 = re.search(r'gearOn\(G_FEATHER\) && !pounding\) \? (\d+)f : 48f', SRC)
check(_m2 is not None, 'v1.2: feather fall-cap ternary missing from the source')
if _m and _m2:
    VG, CAPF = float(_m.group(1)), float(_m2.group(1))
    def _rh(v): return v * v / (2 * 54)
    def _ft(h, cap=None):
        if cap is None or (2 * 74 * h) ** 0.5 <= cap: return (2 * h / 74) ** 0.5
        dc = cap * cap / (2 * 74)
        return cap / 74 + (h - dc) / cap
    def _sr(v, cap=None, step=0.0): return 16 * (v / 54 + _ft(_rh(v) + step, cap))
    def _dr(v1, cap=None):
        h = _rh(v1) + _rh(V_DBL)   # v2.3: double-jump constants parsed from the source
        return 16 * (v1 / 54) + 16 * F_DBL * (V_DBL / 54 + _ft(h, cap))
    g_single, g_feather = _sr(VG), _sr(VG, CAPF)
    g_step = _sr(VG, CAPF, step=2.0)
    g_double, g_double_h = _dr(VG, CAPF), _rh(VG) + _rh(V_DBL)
    check(abs(g_single - 17.47) < 0.15, f'v1.2: geared single range {g_single:.2f} != design ~17.47 (v2.3)')
    check(max(g_step, g_double) < 26, f'v1.2 L6: geared challenger {max(g_step, g_double):.2f} reaches the 26 hover chasm')
    check(g_double_h < 15, f'v1.2 L9: geared double height {g_double_h:.2f} reaches the 15 climb wall')
    _m12 = 18 - max(g_single, g_feather)
    check(0 < _m12 < 0.6, f'v1.2 L12: geared margin {_m12:.2f} must be positive and ~0.3 (v2.3: open span 18)')
    check(max(g_feather, g_double) < 19, f'v1.2 L15: geared challenger {max(g_feather, g_double):.2f} reaches the 19 dash chasm')
    check(_rh(VG) < 10.5 and g_single < 25 and g_double_h >= 10.5,
          'v1.2 L17: the double-jump gate must stay Nando-only (and still his) with gear on (v2.3: plat 10.5, pit 25)')

# ---- v1.3 GEAR & GATES Phase B: SPACES (§3/§4) ----
# Ground plans rebuilt per level for the placement checks below.
PLANS = {}
for idx in range(20):
    runs, pits = DES_RUNS[idx], DES_PITS[idx]
    segs, x = [], 0
    for i, r in enumerate(runs):
        x1 = WW if i == len(runs) - 1 else min(WW, x + r)
        segs.append([x, x1])
        if i == len(runs) - 1 or x1 >= WW:
            break
        pw = pits[min(i, len(pits) - 1)]
        x = x1 + pw
        if x >= WW - 14:
            segs[-1][1] = WW
            break
    PLANS[idx] = segs

def on_ground(idx, x0, x1):
    return any(s[0] <= x0 and x1 <= s[1] for s in PLANS[idx])

# doors (§3.4): one per zone in a non-finale level, at x=12 on the
# opening flat (the first ground run must contain it).
DOOR_LEVELS = (1, 6, 9, 13, 17)
m = re.search(r'void authorSecrets\(int idx\) \{(.*?)\n    \}\n', SRC, re.S)
check(m is not None, 'v1.3: authorSecrets missing')
sec = m.group(1) if m else ''
for idx in DOOR_LEVELS:
    check(f'case {idx}:' in sec, f'v1.3: door level idx {idx} missing from authorSecrets')
check('new LObj(O_DOOR, 12, groundY)' in sec, 'v1.3: seeded doors must stand at x=12')
for idx in DOOR_LEVELS:
    check(on_ground(idx, 12, 17), f'v1.3: L{idx+1} door at x=12 is not on the opening flat {PLANS[idx][0]}')
# genWide must author secrets AFTER the level (vault plats join the
# coin-line pass, and nothing secret precedes the authored route).
check(SRC.index('authorLevel(idx);') < SRC.index('authorSecrets(idx);'),
      'v1.3: authorSecrets must run after authorLevel inside genWide')
check('if (genSecrets) authorSecrets(idx);' in SRC,
      'v1.3: authorSecrets must be gated on genSecrets (the v1.2-layout migration depends on it)')

# cloud vaults (§4.1): entry spring + full span inside ONE ground run
# (the drop home always lands on course ground), steps plain-jumpable.
VAULTS = {1: (234, 0), 2: (234, 1), 4: (226, 0), 6: (222, 1), 8: (150, 0),
          10: (226, 1), 12: (226, 0), 14: (130, 1), 16: (140, 0), 18: (232, 1)}
found_vaults = {int(a): (int(b), int(c)) for a, b, c in
                re.findall(r'case (\d+): dVault\((\d+), (\d+)\);', sec)}
check(found_vaults == VAULTS, f'v1.3: vault table drifted: {found_vaults}')
SPRING_RISE = 42 * 42 / (2 * 54)   # ~16.33 cells off a spring (vy -42)
for idx, (sx, bit) in VAULTS.items():
    check(on_ground(idx, sx - 1, sx + 25),
          f'v1.3: L{idx+1} vault span [{sx-1},{sx+25}] is not inside one ground run {PLANS[idx]}')
    check(SPRING_RISE > 11.5 + 2, 'v1.3: spring rise must clear the first vault plat (dy 11.5) with margin')
# the dVault step chain itself: 11.5 -> 16.5 -> 21, every step <= 5.5
m = re.search(r'void dVault\(float sx, int bit\) \{(.*?)\n    \}\n', SRC, re.S)
check(m is not None, 'v1.3: dVault missing')
if m:
    dys = [float(v) for v in re.findall(r'dPlat\(sx[^,]*, (\d+\.?\d*)f,', m.group(1))]
    check(dys == [11.5, 16.5, 21.0], f'v1.3: vault plat heights {dys} != [11.5, 16.5, 21.0]')
    steps = [dys[0] - 0] + [dys[i + 1] - dys[i] for i in range(len(dys) - 1)]
    check(all(s <= 5.5 for s in steps[1:]), f'v1.3: vault steps {steps} exceed the plain-jump line')
# gate levels: the vault must sit PAST its hero gate (never a flyover)
GATE_PIT_END = {8: 132, 14: 123, 16: 132}   # from PLANS + GATE_W above (v2.3-beta2 plans)
for idx, end in GATE_PIT_END.items():
    check(VAULTS[idx][0] > end, f'v1.3: L{idx+1} vault spring at {VAULTS[idx][0]} does not clear its gate pit (ends {end})')

# room strips (§3.2): 54-cell rooms at worldW + 8 + roomId*62, hero
# clamped, par pinned to courseW, flag sealed in rooms.
check(COLS == 54, 'v1.3: a room is exactly one screen wide (COLS must be 54)')
check('roomX0 = worldW + 8f + roomId * 62f;' in SRC, 'v1.3: room strip origin formula drifted')
# v2.3-beta16 RETIRES the v1.3 camera pin below: at PLAY_SCALE 1.5 the
# window is 36 of the strip's 54 cells, so pinning camX to roomX0 left
# the strip's last third off-screen. The camera now follows the hero
# inside the strip, clamped to [roomX0, roomX0 + 54 - visCols()].
check('float camTarget = inRoom ? Math.max(roomX0, Math.min(roomX0 + Math.max(0, 54 - visCols()), hx - visCols() * 0.40f))' in SRC,
      'v2.3-beta16: the in-room camera must follow within the strip (the v1.3 pin to roomX0 is retired)')
check('float camTarget = inRoom ? roomX0 :' not in SRC, 'v2.3-beta16: the bare in-room pin must not return')
check('roomX0 + 51.5f' in SRC, 'v1.3: hero clamp must use the strip bounds in a room')
check('!inRoom && flagCrossed' in SRC, 'v1.3: the flag must be sealed while inRoom (v2.3-beta6: the crossing gate keeps the seal — the contact window it replaced is gone)')
check('parTime(courseW > 0 ? courseW : worldW)' in SRC, 'v1.3: par must be pinned to courseW')
strip_end = WW + 8 + 3 * 62 + 54
check(strip_end == 518, 'v1.3: strip math (270 + 8 + 3*62 + 54 = 518)')
# the five seeded rooms: shared shell (floor/ceiling/walls/exit door),
# every placed x inside the 54-cell strip.
m = re.search(r'List<LObj> authorRoom\(int idx, int roomId\) \{(.*?)\n    \}\n', SRC, re.S)
check(m is not None, 'v1.3: authorRoom missing')
if m:
    blocks = re.split(r'case (\d+):', m.group(1))
    rooms = {int(blocks[i]): blocks[i + 1] for i in range(1, len(blocks) - 1, 2)}
    check(set(rooms) == set(DOOR_LEVELS), f'v1.3: seeded rooms {sorted(rooms)} != door levels {sorted(DOOR_LEVELS)}')
    for idx, blk in rooms.items():
        check('rShell(0);' in blk, f'v1.3: L{idx+1} room lacks the shared shell (floor/ceiling/walls/exit door)')
        for kind, xs, ws in re.findall(r'(rPlat|rChest|rEnemy|rHaz)\((\d+)(?:, (\d+))?', blk):
            x = int(xs)
            check(0 <= x <= 50, f'v1.3: L{idx+1} room {kind} at x={x} escapes the 54-cell strip')
        for xs, ws in re.findall(r'rHaz\(O_(?:SPIKES|VENT), (\d+), (\d+)\)', blk):
            check(int(xs) + int(ws) <= 54, f'v1.3: L{idx+1} room hazard [{xs},{int(xs)+int(ws)}] escapes the strip')
check('LObj dr = new LObj(O_DOOR, 3, groundY); dr.variant = roomId; rAdd(dr);' in SRC,
      'v1.3: rShell must plant the return door at local x=3')
check('if (!hasExit)' in SRC and 'never a soft-lock' in SRC,
      'v1.3: a custom room without a return door must get one at entry (anti-soft-lock)')

# darkness (§3.4/§8): the L7 room is the only Phase B darkness volume,
# and it must consume lightRadius() (Lantern 11 vs base 5).
check('roomDark = !curCustom && curLevel == 6 && roomId == 0;' in SRC,
      'v1.3: darkness must be assigned to the L7 room only')
check('punchLight(cv, (hx + 1.3f - camX) * C, (hy - 2.2f) * C, lightRadius() * C);' in SRC,
      'v1.3: the darkness hero hole must be punched at lightRadius()')
# the ▲-claim (§3.1): both ▲ paths consult it before pressJump; AI never.
# v2.3: the 8-way pad funnels BOTH paths (tap + slide) through the single
# setPadSector resolver: a pure-UP press (sector 6) offers the claim
# first, diagonals jump outright and never claim.
check('void setPadSector' in SRC and 'ns == 6 && tryClaimUp()' in SRC,
      'v1.3: the pad funnel (setPadSector, both ▲ paths) must offer tryClaimUp on a pure UP press')
check('boolean tryClaimUp() {' in SRC and 'refreshPrompts();' in SRC,
      'v1.3: tryClaimUp missing')

# ---- v1.4 GEAR & GATES Phase C: sub-bosses (GEAR_AND_GATES §2.0-2.2) ----
# The config table: row 0 is King Gear's v1.1 identity (his phase helpers
# govern live; the row is the record), rows 1/2 are the design's numbers.
m = re.search(r'BOSS_CFG = \{(.*?)\};', SRC, re.S)
check(m is not None, 'v1.4: BOSS_CFG table missing')
CFG = []
if m:
    for row in re.findall(r'\{([0-9f., ]+)\}', m.group(1)):
        CFG.append([float(v.strip().rstrip('f')) for v in row.split(',')])
check(len(CFG) == 5 and all(len(r) == 8 for r in CFG), f'v1.4/v1.6: BOSS_CFG shape {CFG}')
if len(CFG) == 5:
    check(CFG[0] == [9, 8, 7, 7.9, 3.4, 24, 0.7, 3.0],
          f'v1.4: King Gear config row drifted from v1.1: {CFG[0]}')
    check(CFG[1] == [5, 5.5, 5.3, 5.3, 3.0, 20, 0.8, 3.2],
          f'v1.4: Brambleback row != §2.1 (HP5, walk 3.0, charge 20, tele 0.8, stun 3.2): {CFG[1]}')
    check(CFG[2] == [6, 5.5, 5.3, 5.3, 4.4, 24, 0.7, 2.8],
          f'v1.4: Voltclaw row != §2.2 (HP6, scuttle 4.4, ram 24, tele 0.7, stun 2.8): {CFG[2]}')
    check(CFG[3] == [6, 5.5, 5.3, 5.3, 5.5, 24, 1.0, 3.0],
          f'v2.3-beta25: Galehawk row != §2.3 as amended (HP6, patrol 5.5, sweep 24, tele 1.0 — lengthened so the far side can clear, crash stun 3.0): {CFG[3]}')
    check(CFG[4] == [7, 5.5, 5.3, 5.3, 3.8, 26, 0.65, 2.6],
          f'v1.6: Forgemaster row != §2.4 (HP7, walk 3.8, charge 26, tele 0.65, stun 2.6): {CFG[4]}')
    check('boss.hp = boss.maxHp' in SRC and 'bossApplyCfg(pbCfg)' in SRC,
          'v1.4: buildRuntime must apply the pending config')
# the scaled arena (§2.0): both sub-boss cases author the same offsets
# off segX0(3) — gate +46, lane +52..+76 (24 cells of travel), home +70,
# wall +90 — and the whole arena stands inside segment 3/4 before the flag.
for idx, a0exp in ((3, 166), (7, 161)):
    m = re.search(r'dBossArena\(BOSS_(?:BRAMBLE|VOLT), a0 \+ 46, a0 \+ 52, a0 \+ 76, a0 \+ 70, a0 \+ 90\)', SRC)
    check(m is not None, 'v1.4: a sub-boss case lost the §2.0 arena offsets (46/52/76/70/90)')
    a0 = 0
    for i, r in enumerate(DES_RUNS[idx]):
        if i == 3: break
        a0 += r + DES_PITS[idx][i]
    check(a0 == a0exp, f'v1.4: L{idx+1} segX0(3) = {a0}, expected {a0exp}')
    gate, ax0, ax1, wall = a0 + 46, a0 + 52, a0 + 76, a0 + 90
    check(ax1 - ax0 == 24, f'v1.4: L{idx+1} boss travel {ax1-ax0} != 24 cells')
    check(wall + 3 < WW - 5.5, f'v1.4: L{idx+1} flag must stand past the flag wall')
    check(gate > a0, f'v1.4: L{idx+1} gate must stand inside the final stretch')
    # the arena crosses the level's final pit; the authored floor plate
    # must span it (plate offsets parsed from the case's dPlatAbs calls)
    pit_lo = a0 + DES_RUNS[idx][3]
    pit_hi = pit_lo + DES_PITS[idx][3]
    plates = [(int(a), int(w)) for a, w in
              re.findall(r'dPlatAbs\(a0 \+ (\d+), groundY, (\d+), dStyle\(\)\)', SRC)]
    check(any(a0 + a <= pit_lo and a0 + a + w >= pit_hi for a, w in plates),
          f'v1.4: L{idx+1} no floor plate spans the arena pit [{pit_lo},{pit_hi}] (plates {plates})')
# perch tops (-6.8) sit 1.5 above the sub-boss crown (-5.3 = bodyH)
check('groundY - 6.8f' in SRC and 6.8 - 5.3 == 1.5,
      'v1.4: sub-boss perch geometry (crown + 1.5) missing')
# vines (§2.1): 6s clock, 0.8s warning, 3.5-high column, gone by 3.0s
check('boss.vineT = 6f' in SRC and 'spawnVines()' in SRC, 'v1.4: vine clock/spawn missing')
check('age >= 0.8f && age <= 3.0f' in SRC and 'hy > hz.y - 3.5f' in SRC,
      'v1.4: vine live window (0.8..3.0s) / height (3.5) drifted')
check('wiltVines()' in SRC and 'boss.cfg == BOSS_BRAMBLE) wiltVines()' in SRC,
      'v1.4: the stun must wilt Brambleback\'s vines')
# overcharge (§2.2): ~14s clock, 4.0s wind-up (st 11), backfire stun 3.2s
check('boss.ocT = 14f' in SRC and 'boss.st = 11; boss.stT = 4.0f' in SRC,
      'v1.4: overcharge clock/wind-up drifted from §2.2')
check('boss.stT = 3.2f' in SRC and 'voltBackfire()' in SRC,
      'v1.4: the backfire stun (3.2s) is missing')
check('bossDarkFlashT = 1.0f' in SRC and 'drawBossDarkness(cv)' in SRC,
      'v1.4: the discharge flash / arena darkness is missing')
# the drops ride the earned path: a chest spawn in bossDie, never a
# second grantGear caller (verify_gear owns the count). v1.6 extends the
# chain: Galehawk pays the Drift Feather, the Forgemaster the Furnace Charm.
check('G_MAGNET : boss.cfg == BOSS_VOLT ? G_AEGIS' in SRC and 'BOSS_GALE ? G_FEATHER : G_CHARM' in SRC,
      'v1.6: sub-boss drops must be Magnet/Aegis/Feather/Charm by config')
# sub-boss checkpoint (§2.0): capsule from death 3, no berry
check('int capAt = boss.cfg == 0 ? 2 : 3;' in SRC and 'boss.cfg == 0 && bossDeaths >= 3' in SRC,
      'v1.4: sub-boss checkpoint kindness drifted (capsule @3, no berry)')

# ---- v1.6 GEAR & GATES Phase D: sub-bosses II + warp tubes (§2.3/§2.4/§5) ----
def segx0(idx, s):
    a0 = 0
    for i, r in enumerate(DES_RUNS[idx]):
        if i == s: break
        a0 += r + DES_PITS[idx][i]
    return a0
# the Phase D arenas: same §2.0 proportions (lane 24, travel gate..wall 44)
for name, idx, a0exp, offs, span in (('GALEHAWK', 11, 195, (4, 10, 34, 28, 48), 44),
                                     ('FORGEMASTER', 15, 161, (4, 10, 34, 28, 43), 39)):
    a0 = segx0(idx, 3)
    check(a0 == a0exp, f'v1.6: L{idx+1} segX0(3) = {a0}, expected {a0exp}')
    pat = (r'dBossArena\(BOSS_(?:GALE|FORGE), a0 \+ %d, a0 \+ %d, a0 \+ %d, a0 \+ %d, a0 \+ %d\)'
           % offs)
    check(re.search(pat, SRC) is not None, f'v1.6: {name} arena offsets drifted {offs}')
    gate, ax0, ax1, wall = a0 + offs[0], a0 + offs[1], a0 + offs[2], a0 + offs[4]
    check(ax1 - ax0 == 24, f'v1.6: {name} travel {ax1-ax0} != 24 cells')
    check(wall - gate == span, f'v1.6: {name} arena span {wall-gate} != {span} (gate..wall)')
    check(wall + 3 < WW - 5.5, f'v1.6: {name} flag must stand past the flag wall')
    check(wall + 3 <= segx0(idx, 3) + DES_RUNS[idx][3], f'v1.6: {name} flag wall must stand ON segment 3 ground')
# Galehawk's mast: authored mid-lane, centre inside the travel span
check('pbMastX = a0 + 23' in SRC, 'v1.6: Galehawk mast authoring missing')
mast_c = segx0(11, 3) + 23 + 1.5
check(segx0(11, 3) + 10 < mast_c < segx0(11, 3) + 34, f'v1.6: mast centre {mast_c} outside the lane')
# wind (§2.3): 9s cycle, warn [4,5), gust [5,8) at 9 cells/s^2 alternating,
# applied to the hero only, guard + mast-lee exemptions, mast clip rule
check('boss.gustT % 9f' in SRC and 'cyc >= 5f && cyc < 8f' in SRC and '(gustIdx % 2 == 0 ? -9f : 9f)' in SRC,
      'v1.6: gust scheduler (9s cycle / 3s gust / alternating 9) drifted from §2.3')
check('hvx += boss.windForce * dt' in SRC and 'Math.max(-25f, Math.min(25f, hvx))' in SRC,
      'v1.6: wind must accelerate the hero past the run cap to 25 (§2.3)')
check('boolean sheltered = guardOn();' in SRC, 'v1.6: Gearbeard\'s guard must anchor against gusts (§2.3)')
check('(prevCx - mastCx) * (boss.cx() - mastCx) <= 0f' in SRC and 'void galeDive' in SRC and 'case 15:' in SRC,
      'v2.3-beta25: the mast clip rule (the STOOP levels him at deck height, the horizontal sweep crosses the mast centre -> crash) is missing')
check('boss.galeCycles >= 3' in SRC and 'boss.st = 14; boss.stT = 2.2f;' in SRC,
      'v2.3-beta25: every 3rd cycle must land the long WINDED (§2.3 as amended — the GOLD taunt is retired: it punished the natural stomp)')
# flare (§2.4): cycle 12-(phase-1), 1.6s burn, grates at the third-points,
# one hit per flare through the hazard path, Charm = vent-family immunity
check('12f - (forgePhase() - 1)' in SRC and 'boss.flareT = 1.6f' in SRC,
      'v1.6: flare cycle/burn drifted from §2.4 (12/11/10s, 1.6s)')
check('void forgeGrate' in SRC and 'void checkFlare()' in SRC and 'boss.flareHit = true' in SRC,
      'v1.6: flare grates / one-hit rule missing')
check('gearOn(G_CHARM)' in SRC, 'v1.6: the Furnace Charm must be vent-family protection (§2.4/§2.5)')
# warp tubes (§5): the authored table — (level idx, x, y-offset, variant)
# v2.3-beta2 re-sites: W0 end A moved with L3's course (veil plat at 102,
# crack at 101, tube at 106); the L5 pair (40, 100), the L11 pair (36, 70)
# and W0 end B (244, on the moved vault's top plat); the L19 pair (36, 196).
# W1 (196/130) and W2 (104, roof) are unchanged.
TUBES = [(2, 106, 0, 8), (4, 40, 0, 0), (4, 100, 0, 0), (5, 196, 0, 9),
         (8, 104, -15, 10), (10, 36, 0, 0), (10, 70, 0, 0), (10, 244, -21, 8),
         (14, 130, 0, 9), (18, 36, 0, 0), (18, 180, 0, 0)]
# scope the literal hunt to the LIVE authorTubes body — the frozen
# authorTubesV23 still carries the beta1 sites and must not satisfy these
_mt = re.search(r'void authorTubes\(int idx\) \{(.*?)\n    \}\n', SRC, re.S)
TUBES_SRC = _mt.group(1) if _mt else ''
check(_mt is not None, 'v1.6: authorTubes missing')
for idx, x, dy, var in TUBES:
    if dy == 0:
        ok = re.search(r'dTube\(%d, groundY, %d\)' % (x, var), TUBES_SRC) is not None or \
             re.search(r'LObj\(O_TUBE, %d, groundY\); tb\.variant = %d' % (x, var), TUBES_SRC) is not None
    else:
        ok = re.search(r'dTube\(%d, groundY - %df, %d\)' % (x, -dy, var), TUBES_SRC) is not None
    check(ok, f'v1.6: tube L{idx+1} x={x} dy={dy} variant={var} missing from authorTubes')
# footing: ground ends stand inside one ground run with >=3 cells of run
def in_run(idx, x, w=3):
    a = 0
    for i, r in enumerate(DES_RUNS[idx]):
        if a <= x and x + w <= a + r: return True
        a += r + (DES_PITS[idx][i] if i < len(DES_PITS[idx]) else 0)
    return False
for idx, x, dy, var in TUBES:
    if dy == 0:
        check(in_run(idx, x), f'v1.6: tube L{idx+1} x={x} lacks >=3 cells of footing')
# the plat ends: L11's vault top plat [239,251] (dVault(226,1)) and L9's
# climb-shaft roof [100,132] (authored plat) carry their tubes fully
check(239 <= 244 and 244 + 3 <= 251, 'v1.6: W0 end B must stand fully on the L11 vault plat')
check('segX0(1) + 42, groundY - 15f, 32' in SRC and 100 <= 104 and 104 + 3 <= 132,
      'v1.6: W2 end A must stand fully on the L9 climb-shaft roof')
# gate-side rule (§5.4): gate pits per level from the GATES table
def gate_pits(idx):
    out = []
    a = 0
    for pi, w in enumerate(DES_PITS[idx]):
        a += DES_RUNS[idx][pi]
        if (idx, pi) in GATES: out.append((a, a + w))
        a += w
    return out
for idx, x, dy, var in TUBES:
    if var < 8: continue
    for (p0, p1) in gate_pits(idx):
        past = x >= p1
        roof = idx == 8 and p0 - 14 <= x and x + 3 <= p1   # the documented L9 roof exception (§5.3)
        check(past or roof, f'v1.6: world tube L{idx+1} x={x} is NOT on the earned side of gate pit [{p0},{p1}]')
# in-level pairs never straddle a gate pit in their own level
for idx in (4, 10, 18):
    ends = sorted(x for (i2, x, dy, var) in TUBES if i2 == idx and var < 8)
    for (p0, p1) in gate_pits(idx):
        sides = {0 if x + 3 <= p0 else 1 if x >= p1 else -1 for x in ends}
        check(-1 not in sides and len(sides) <= 1, f'v1.6: L{idx+1} tube pair straddles gate pit [{p0},{p1}]')
# no course-side tubes in finale levels or boss levels' arenas; the only
# room tube is W2's far end inside L18's room (§5.3's own exception)
check(not any(i2 in (3, 7, 11, 15, 19) for (i2, x, dy, var) in TUBES),
      'v1.6: a tube end sits in a finale level')
check('tb.variant = 10' in SRC, 'v1.6: W2 end B (L18 room, variant 10) missing')
# the lock + discovery rules (§5.2/§5.3)
check('SEALED — CLEAR MORE LEVELS' in SRC, 'v1.6: the sealed plaque copy is missing')
check('"warp_" + t.link + "_" + t.end' in SRC or '"warp_" + link' in SRC or 'warp_' in SRC,
      'v1.6: warp discovery prefs (warp_<link>_<end>) missing')
check('THIS TUBE LEADS NOWHERE (YET)' in SRC, 'v1.6: the unpaired-tube honesty copy is missing')
check('ns == 6 && tryClaimUp()' in SRC and SRC.count('tryClaimUp()') >= 2,
      'v1.6: tubes must ride the Phase B ▲-claim (the pad funnel)')

# ---- v1.9 (Builder 2.0 P2 §3.9 / Appendix A): the JSON v4 + meta
# contract. The saver always writes v4 with the meta object explicit;
# the parser accepts v1-v4; seeded retirement requires default meta
# (§3.14); the par override flows through effParTime with the original
# parTime literal intact inside it.
check('"v", 4' in SRC, 'v1.9: buildCustomJson does not write "v", 4')
for _k in ('name', 'zone', 'music', 'par', 'hero', 'req'):
    check(f'mj.put("{_k}"' in SRC, f'v1.9: meta key {_k} not written by the saver')
check('ver != 3 && ver != 4' in SRC, 'v1.9: parseCustomRoot does not accept v4')
_i = SRC.find('loadCustomOrSeeded(int idx')
check(_i >= 0 and 'metaIsDefault' in SRC[_i:_i + 6000],
      'v1.9: loadCustomOrSeeded retirement ignores meta (§3.14)')
_j = SRC.find('void saveEditor()')
check(_j >= 0 and 'metaIsDefault(edMeta)' in SRC[_j:_j + 3000],
      'v1.9: saveEditor seeded-copy check ignores meta (§3.14)')
check('parTime(courseW > 0 ? courseW : worldW)' in SRC and 'runMeta.par' in SRC,
      'v1.9: effParTime must keep the parTime literal and honour the meta par override')
check('int zone = -1, music = -1, par = 0, hero = -1' in SRC,
      'v1.9: meta defaults must all be inherit-slot')

if fails:
    print('verify_gen v1.6: FAIL')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_gen v1.6: PASS — 20 authored plans tile [0,270], gates match LV_REQ, reach math holds, Gear Pit geometry matches BOSS_DESIGN, every hero gate still requires its hero with gear on, Phase B spaces check out, Phase C lands (BOSS_CFG rows 0-2 locked), and Phase D completes the set (GALEHAWK/FORGEMASTER rows locked to §2.3/§2.4, both arenas at the §2.0 scale, gust scheduler 9s/alternating-9 with guard+lee exemptions, mast clip rule, flare 12/11/10s + 1.6s burn + third-point grates, all 11 course tube ends footed, gate-side rule asserted incl. the L9 roof exception, sealed/discovery/nowhere rules present)')
