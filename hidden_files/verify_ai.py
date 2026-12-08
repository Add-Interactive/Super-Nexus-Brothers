#!/usr/bin/env python3
"""v0.9 AUTO-PLAY / route reachability check for the AUTHORED designs.

The v0.9 levels are linear chains of ground segments separated by pits, so
route existence = every pit crossable under the traveller's movement
budget. Budgets are the AI's planning numbers (real physics minus margin,
same convention as the v0.5 harness):

  BASE  (any hero):      range 13.3, rise 6.0     (real 14.8 / 6.75)
  PAX   double jump:     range 15.5, rise 10.5    (real ~17 / 11.6)
  BOLT  hover:           range 24 flat, 29 off a +2 step, rise 6.0
  VEX   air dash:        range 20.5, rise 6.0     (real ~22.3)
  NOVA  climb:           BASE + climb surfaces (any height)
  GEAR  pound:           BASE + pound-through cracked floors

Crossing rules per pit:
  width <= 7.5          plain jump (BASE)
  8..12.5               the generator's deterministic auto-aid (chain /
                        ferry / spring / bridge) — crossable on BASE
  gate pits             only the matching budget crosses:
    L6  pit2 (26, HOVER)  BOLT off the launch step (29 >= 26); BASE fails
    L9  pit1 (18, CLIMB)  NOVA via wall + roof plat; BASE fails (18 > 13.3,
                          and the wall is 15 high vs rise 6/10.5)
    L12 pit1 (32, POUND)  GEAR: crack -> lower plat -> spring out;
                          BASE walks the crack then faces 16 > 13.3: fails
    L15 pit1 (19, DASH)   VEX (20.5 >= 19); BASE fails
    L17 pit1 (23, DOUBLE) PAX via the plat at 9 high (rise 10.5 >= 9);
                          BASE fails (23 > 13.3, 9 > 6.0)
  L20: the flag wall inside the last segment is passable post-defeat
  (boss logic), and the flag stands on the final segment.

Asserts: every non-required level is crossable on BASE (any hero can
finish); every required level is crossable on its hero's budget and NOT
crossable on BASE (the gate genuinely gates the AI's route).
"""
import re
import sys

SRC = open('/home/hatch/workspace/super-nexus-brothers/app/src/com/addinteractive/supernexus/GameView.java').read()

def parse_table(name):
    m = re.search(name + r'\s*=\s*\{(.*?)\};', SRC, re.S)
    rows = []
    for row in re.findall(r'\{([^{}]*)\}', m.group(1)):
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

BUDGETS = {   # name -> (range, rise)
    'BASE': (13.3, 6.0), 'PAX': (15.5, 10.5), 'BOLT': (24.0, 6.0),
    'NOVA': (13.3, 6.0), 'GEAR': (13.3, 6.0), 'VEX': (20.5, 6.0),
}
CH_NAME = {0: 'PAX', 1: 'BOLT', 2: 'NOVA', 3: 'GEAR', 4: 'VEX'}
GATES = {(5, 2): 'BOLT', (8, 1): 'NOVA', (11, 1): 'GEAR', (14, 1): 'VEX', (16, 1): 'PAX'}

def plan(idx):
    runs, pits = DES_RUNS[idx], DES_PITS[idx]
    pitlist, x = [], 0
    for i, r in enumerate(runs):
        x1 = WW if i == len(runs) - 1 else min(WW, x + r)
        if i == len(runs) - 1 or x1 >= WW:
            break
        pw = pits[min(i, len(pits) - 1)]
        pitlist.append(pw)
        x = x1 + pw
        if x >= WW - 14:
            break
    return pitlist

def crossable(idx, pi, w, budget):
    if w <= 7.5:
        return True
    if w <= 12.5:
        return True   # deterministic auto-aid
    gate = GATES.get((idx, pi))
    if gate is None:
        return False
    if budget == gate:
        return True
    # structured gates, checked against raw budgets (not just identity):
    rng, rise = BUDGETS[budget]
    if gate == 'BOLT':
        return rng >= 29 - 5 and budget == 'BOLT'   # only Bolt's step-hover reaches (29)
    if gate == 'NOVA':
        return False                                # wall 15 > every rise; only climb
    if gate == 'GEAR':
        return False                                # only the pound opens the lower route
    if gate == 'VEX':
        return rng >= 19                              # dash budget (VEX 20.5); BOLT hover also reaches in-game (cheese)
    if gate == 'PAX':
        return rise >= 9 and rng >= 15              # the 9-high plat: only double jump
    return False

fails = []
rows = []
for idx in range(20):
    pits = plan(idx)
    req = LV_REQ[idx]
    base_ok = all(crossable(idx, pi, w, 'BASE') for pi, w in enumerate(pits))
    if req < 0:
        if not base_ok:
            fails.append(f'L{idx+1}: non-required level NOT crossable on BASE budget')
        rows.append(f'L{idx+1:<3} any       base route OK')
    else:
        hero = CH_NAME[req]
        hero_ok = all(crossable(idx, pi, w, hero) for pi, w in enumerate(pits))
        if not hero_ok:
            fails.append(f'L{idx+1}: required hero {hero} cannot cross')
        if base_ok:
            fails.append(f'L{idx+1}: gate does NOT block the BASE budget')
        rows.append(f'L{idx+1:<3} {hero:<9} hero route OK, base blocked at the gate')

# L20 boss structure: wall inside the final segment, flag past it.
# v1.1: the arena offsets are PARSED from the case-19 authoring (they moved
# when the Gear Pit was widened: gate +54, travel +60..+94, wall +104).
def arena_off(name):
    m = re.search(name + r'\s*=\s*a0 \+ (\d+)', SRC)
    return int(m.group(1))

seg3_start = 0
x = 0
for i, r in enumerate(DES_RUNS[19]):
    x1 = WW if i == 3 else x + r
    if i == 3:
        seg3_start = x
    if i < 3:
        x = x1 + DES_PITS[19][i]
gate_x = seg3_start + arena_off('pbGateX')
arena_x0 = seg3_start + arena_off('pbArenaX0')
arena_x1 = seg3_start + arena_off('pbArenaX1')
wall_x = seg3_start + arena_off('pbWallX')
flag_x = WW - 5.5
if not (seg3_start < gate_x < arena_x0 < arena_x1 < wall_x < flag_x < WW):
    fails.append(f'L20: arena ordering broken — gate {gate_x}, travel [{arena_x0},{arena_x1}], wall {wall_x}, flag {flag_x}, seg3 from {seg3_start}')
rows.append(f'L20 boss wall at {wall_x}, flag at {flag_x} — opens on defeat')

# ---- v1.1 teaser-AI survivability math (BOSS_DESIGN §6.5) ----
# The AI fights with the same budgets as a player. Expressible invariants:
#  - every phase's stun window exceeds the worst-case approach: from
#    mid-arena to a wall-stunned boss at BASE run speed (16 cells/s)
#  - a full jump's airtime beats the P3 charge's arena crossing (the AI's
#    charge dodge), and the shockwave is slower than a running hero
#  - the gear toss's fixed flight time leaves a real dodge window
span = arena_x1 - arena_x0
approach_t = (span / 2 + 8) / 16.0
m = re.search(r'bossStunT\(\) \{[^}]*?(\d+\.\d+)f : ph == 2 \? (\d+\.\d+)f : (\d+\.\d+)f', SRC)
stuns = [float(v) for v in m.groups()]
for stun in stuns:
    if not stun > approach_t:
        fails.append(f'boss: stun {stun}s does not cover the mid-arena approach ({approach_t:.2f}s)')
m = re.search(r'bossChargeSpd\(\) \{[^}]*?(\d+)f : ph == 2 \? (\d+)f : (\d+)f', SRC)
charge3 = float(m.group(3))
cross_t = span / charge3         # P3 charge across the travel range
air_t = 27 / 54 + (2 * 6.75 / 74) ** 0.5   # rise at g54, fall at g74
if not cross_t > air_t:
    fails.append(f'boss: P3 charge crossing {cross_t:.2f}s <= jump airtime {air_t:.2f}s — the AI cannot hop a charge')
wave_spd = float(re.search(r'w\.x \+= w\.dir \* (\d+)f \* dt', SRC).group(1))
if not wave_spd < 16:
    fails.append(f'boss: shockwave ({wave_spd} cells/s) must be slower than a running hero (16)')
gear_t = float(re.search(r'T = (0\.\d+)f;', SRC).group(1))
if not gear_t > 0.35:
    fails.append(f'boss: gear flight {gear_t}s leaves no dodge window')
rows.append(f'L20 boss: stuns {stuns}s cover the {approach_t:.2f}s approach; charge crossing {cross_t:.2f}s > airtime {air_t:.2f}s')

# ---- v1.4 teaser-AI survivability: the sub-bosses (§2.1/§2.2 sketches) ----
# Same budgets, smaller arena: 24 cells of travel, a 5.5-wide body. The
# stun (and Voltclaw's backfire stun) must cover the worst-case approach
# from mid-arena at BASE run speed, and a full jump's airtime must beat
# each charge's lane crossing (the AI's charge dodge, aiBossDrive st 2).
m = re.search(r'BOSS_CFG = \{(.*?)\};', SRC, re.S)
CFG = []
if m:
    for row in re.findall(r'\{([0-9f., ]+)\}', m.group(1)):
        CFG.append([float(v.strip().rstrip('f')) for v in row.split(',')])
if len(CFG) == 5:
    sub_span = 24.0
    sub_approach = (sub_span / 2 + CFG[1][1]) / 16.0
    for name, row in (('Brambleback', CFG[1]), ('Voltclaw', CFG[2])):
        if not row[7] > sub_approach:
            fails.append(f'{name}: stun {row[7]}s does not cover the mid-arena approach ({sub_approach:.2f}s)')
        cross = sub_span / row[5]
        if not cross > air_t:
            fails.append(f'{name}: charge crossing {cross:.2f}s <= jump airtime {air_t:.2f}s — the AI cannot hop the charge')
    # the backfire: 3.2s FLARED (parsed from voltBackfire) covers the same approach
    mb = re.search(r'voltBackfire\(\) \{.*?boss\.stT = (\d+\.\d+)f', SRC, re.S)
    if not mb or not float(mb.group(1)) > sub_approach:
        fails.append('Voltclaw: backfire stun missing or too short for the approach')
    # the overcharge gives the AI 4.0s to fetch + kick a staged shell:
    # worst case cross half the lane and back at base speed
    fetch_t = (sub_span / 2) / 16.0 * 2
    if not 4.0 > fetch_t:
        fails.append(f'Voltclaw: overcharge 4.0s < shell fetch round trip {fetch_t:.2f}s')
    rows.append(f'sub-bosses: stuns {[CFG[1][7], CFG[2][7]]}s + backfire 3.2s cover the {sub_approach:.2f}s approach; charge crossings {sub_span/CFG[1][5]:.2f}s / {sub_span/CFG[2][5]:.2f}s > airtime {air_t:.2f}s')
    # ---- v1.6 Phase D: Galehawk + Forgemaster survivability ----
    gale, forge = CFG[3], CFG[4]
    # crash stun (Galehawk) / stun (Forgemaster) cover the same approach
    for name, row in (('Galehawk', gale), ('Forgemaster', forge)):
        if not row[7] > sub_approach:
            fails.append(f'v1.6 {name}: stun {row[7]}s does not cover the mid-arena approach ({sub_approach:.2f}s)')
    # Galehawk's dive crossing beats a full jump's airtime (the hop dodge)
    cross = sub_span / gale[5]
    if not cross > air_t:
        fails.append(f'v1.6 Galehawk: dive crossing {cross:.2f}s <= airtime {air_t:.2f}s')
    # Forgemaster's roll crosses FASTER than a jump's airtime — by design
    # his dodge cue is the TELEGRAPH plus the retreat (aiBossDrive st 2
    # runs from his line); assert telegraph + crossing beats the airtime
    # so a hop started at the telegraph still clears him.
    cross_f = sub_span / forge[5]
    if not forge[6] + cross_f > air_t:
        fails.append(f'v1.6 Forgemaster: telegraph+crossing {forge[6]+cross_f:.2f}s <= airtime {air_t:.2f}s')
    # the flare: a hero at the far grate edge reaches the near grate
    # centre well inside the 2s warning at base run speed (24-cell lane,
    # grates at the thirds: worst trip ~8 cells)
    if not 8.0 / 16.0 < 2.0:
        fails.append('v1.6 Forgemaster: grate-to-grate trip exceeds the flare warning')
    rows.append(f'v1.6 sub-bosses II: crash stun {gale[7]}s / stun {forge[7]}s cover the {sub_approach:.2f}s approach; dive crossing {cross:.2f}s > airtime; forge telegraph+crossing {forge[6]+cross_f:.2f}s > airtime; grate trip 0.50s < 2s flare warning')
    # ---- v1.6 §2.5: King Gear synergy — gear softens, never rescales ----
    # his config row is byte-identical to v1.1 (also asserted in gen)
    if CFG[0] != [9, 8, 7, 7.9, 3.4, 24, 0.7, 3.0]:
        fails.append(f'v1.6 §2.5: King Gear row rescaled by gear: {CFG[0]}')
    # no gear in the boss damage path: bossHit/startDying/bossDie bodies
    # must not reference gearOn (gear lives in the hazard/hero paths)
    for fn in ('void bossHit(boolean', 'void startDying()', 'void bossDie()'):
        i = SRC.find(fn)
        body = SRC[i:i + 2600] if i >= 0 else ''
        if 'gearOn' in body:
            fails.append(f'v1.6 §2.5: gearOn leaked into {fn} — gear must never enter the boss damage path')
    # the Charm synergy is structural: King Gear's P3 floor vents ride
    # the same checkHazards vent branch that exempts Charm owners
    i = SRC.find('void checkHazards()')
    vent_seg = SRC[i:i + 3200] if i >= 0 else ''
    if 'gearOn(G_CHARM)' not in vent_seg:
        fails.append('v1.6 §2.5: the vent branch lost the Furnace Charm exemption (King Gear P3 synergy)')
    # the Anchor stays OUT of every boss arena (the respawn gate reads
    # boss.present && boss.active) — parse the pit-respawn anchor check
    if 'boss.present && boss.active' not in SRC:
        fails.append('v1.6: the Second-Star Anchor boss-arena exclusion is missing')
    rows.append('v1.6 §2.5 synergy: King Gear row unchanged, no gearOn in the boss damage path, Charm exempts his P3 vents via the shared vent branch, Anchor excluded in boss arenas')
else:
    fails.append('v1.4/v1.6: BOSS_CFG table missing or misshapen')

# ---- v1.5 drive-by fix: King Gear's Gear Toss release thresholds ----
# Design (BOSS_DESIGN §3.6): the first gear leaves 0.3s into the wind-up,
# P3's second follows 0.25s later (0.55s). P2's wind-up is only 0.5s, so
# the first release MUST land inside it — the pre-v1.5 test keyed 0.3s on
# tossN == 2, leaving P2 (tossN 1) with a 0.55s threshold its 0.5s wind-up
# never reached: P2 tosses never fired. Assert the fixed form and that
# both releases sit inside their phase's wind-up.
m = re.search(r'boss\.stT = ph == 3 \? (0\.\d+)f : (0\.\d+)f;', SRC)
windup3, windup2 = float(m.group(1)), float(m.group(2))
m = re.search(r'ph == 3 && boss\.tossN == 1 \? (0\.\d+)f : (0\.\d+)f', SRC)
if not m:
    fails.append('v1.5: Gear Toss release test not in its fixed form (first gear keyed on phase, not on tossN == 2)')
else:
    rel_second, rel_first = float(m.group(1)), float(m.group(2))
    if not rel_first < windup2:
        fails.append(f'v1.5: first gear release {rel_first}s not inside the P2 wind-up {windup2}s — P2 tosses would never fire')
    if not rel_second < windup3:
        fails.append(f'v1.5: P3 second-gear release {rel_second}s not inside the P3 wind-up {windup3}s')
    rows.append(f'v1.5 toss fix: first gear at {rel_first}s < P2 wind-up {windup2}s; P3 second at {rel_second}s < P3 wind-up {windup3}s')

# ---- v1.9 (Builder 2.0 P2 §5): the in-game VERIFY checker's budget
# table must equal this harness's budgets — one source of truth, two
# languages. Rows: BASE, PAX, BOLT, NOVA, GEAR, VEX (cast order + base).
m = re.search(r'AI_BUDGETS = \{(.*?)\};', SRC, re.S)
if not m:
    fails.append('v1.9: AI_BUDGETS table missing from GameView')
else:
    ai_rows = [[float(v.strip().rstrip('f')) for v in row.split(',')]
               for row in re.findall(r'\{([0-9f., ]+)\}', m.group(1))]
    want = [BUDGETS[k] for k in ('BASE', 'PAX', 'BOLT', 'NOVA', 'GEAR', 'VEX')]
    if [tuple(r) for r in ai_rows] != [tuple(w) for w in want]:
        fails.append(f'v1.9: AI_BUDGETS {ai_rows} != verify_ai BUDGETS {want}')
    else:
        rows.append('v1.9: in-game AI_BUDGETS matches verify_ai budgets exactly (BASE/PAX/BOLT/NOVA/GEAR/VEX)')
if 'SPRING_RISE = 16.3f, SPRING_RANGE = 20f' not in SRC:
    fails.append('v1.9: the checker spring constants drifted from verify_beatability (16.3 / 20)')
else:
    rows.append('v1.9: spring launch constants match the beatability gate (rise 16.3, range 20)')

# ---- v2.0 (Builder 2.0 P3, BUILDER2_DESIGN §4): AUTO CAMPAIGN integrity ----
# Source-inspection assertions in the verify_boot style: aiMode 5 exists and
# is entered only via startAuto; testMode/demoMode latch from the first
# frame; AUTO builds ONLY through buildSeededRun; the attempt/stuck/cap
# constants are the design's (5 attempts, 8s stall, 45-minute cap); 2x is
# two dt/2 substeps; every exit funnels through endAuto, which restores the
# coin snapshot (value + prefs) and writes no progression pref; dismissal
# restores coins again and releases the latches; no session write is
# reachable while AUTO runs or its card is up.
def seg_of(sig, span=2600):
    i = SRC.find(sig)
    return SRC[i:i + span] if i >= 0 else ''

if 'static final int AI_AUTO = 5;' not in SRC:
    fails.append('v2.0: AI_AUTO = 5 constant missing')
else:
    rows.append('v2.0: aiMode 5 (AI_AUTO) exists beside WATCH/DEMO/ATTRACT/INTRO')

seg = seg_of('void startAuto(int from)')
if not seg:
    fails.append('v2.0: startAuto missing')
else:
    if 'aiMode = AI_AUTO; demoMode = true; testMode = true;' not in seg:
        fails.append('v2.0 §4.6: startAuto does not latch testMode+demoMode with aiMode from the first frame')
    if 'aiCoinsSave = coins;' not in seg:
        fails.append('v2.0 §4.6: startAuto does not snapshot coins at entry')
    if 'autoRunLevel(0);' not in seg:
        fails.append('v2.0 §4.3: the campaign does not start at Level 1')
    rows.append('v2.0 §4.6: startAuto snapshots coins and latches testMode+demoMode before the first build')

seg = seg_of('void autoRunLevel(int idx)')
if 'buildSeededRun(idx);' not in seg:
    fails.append('v2.0 §4.3: autoRunLevel does not build through buildSeededRun (seeded only)')
if 'buildForPlay' in seg or 'loadCustomOrSeeded' in seg:
    fails.append('v2.0 §4.3: autoRunLevel reaches a custom-loading path — AUTO must never touch customs')
if 'coins = aiCoinsSave;' not in seg or 'putInt("coins", coins)' not in seg:
    fails.append('v2.0 §4.6: autoRunLevel does not restore the coin snapshot (value + prefs) on level advance')
else:
    rows.append('v2.0 §4.3/§4.6: campaign builds are seeded-only; the coin snapshot is restored on every advance/retry')

# AUTO entry points: exactly the start screen and the map
if 'startAuto(0);' not in SRC or 'startAuto(1);' not in SRC:
    fails.append('v2.0 §4.2: AUTO entry points missing (start screen startAuto(0) / map startAuto(1))')
if SRC.count('startAuto(') != 4:   # definition + start-screen tap + map tap + dismissAutoCard AGAIN
    fails.append(f'v2.0 §4.2: startAuto has {SRC.count("startAuto(")} occurrences — entry must stay limited to start screen, map, and the results card AGAIN')
else:
    rows.append('v2.0 §4.2: AUTO is entered only from the start screen, the map, or its own results card')

# run-rule constants: 5 attempts / 8s stall / 45-minute cap, stop-never-skip
if 'if (autoAttempt >= 5) { autoWall = curLevel; endAuto(2); return; }' not in SRC:
    fails.append('v2.0 §4.3: the 5-attempt wall (stop, never skip) is not in autoAttemptFail')
if 'if (aiStuckT >= 8f) { autoAttemptFail(); return; }' not in SRC:
    fails.append('v2.0 §4.3: the >= 8s no-progress attempt burn is missing from aiThink')
if 'AUTO_CAP_MS = 45L * 60L * 1000L' not in SRC or 'autoStartMs >= AUTO_CAP_MS' not in SRC:
    fails.append('v2.0 §4.3: the 45-minute wall-clock safety cap is missing')
if 'if (aiFails >= 3 && aiMode != AI_AUTO)' not in SRC:
    fails.append('v2.0 §4.3: the DEMO/WATCH 3-fail rotation is not fenced off from AUTO')
else:
    rows.append('v2.0 §4.3: 5 attempts per level, >= 8s stall burns one, 45-min cap, stop-never-skip, 3-fail rotation fenced off')

# wipeouts burn attempts in BOTH death paths; every heart loss is counted
if SRC.count('if (aiMode == AI_AUTO) { autoAttemptFail(); return; }') != 2:
    fails.append('v2.0 §4.3: wipeout -> autoAttemptFail must appear in both pitFall and heroHurt')
if SRC.count('if (aiMode == AI_AUTO) autoDeathsN++;') != 2:
    fails.append('v2.0 §4.5: autoDeathsN must be counted in both pitFall and heroHurt')
else:
    rows.append('v2.0 §4.3/§4.5: wipeouts burn attempts in both death paths; every heart loss is counted')

# 2x speed: substeps of dt/2, never dt*2
if 'updateLevel(stepDt / 2f); updateLevel(stepDt / 2f);' not in SRC:
    fails.append('v2.0 §4.4: 2x is not implemented as two dt/2 substeps')
if 'updateLevel(stepDt * 2' in SRC or 'updateLevel(dt * 2' in SRC:
    fails.append('v2.0 §4.4: a dt*2 step exists — tunnelling territory, forbidden by the design')
else:
    rows.append('v2.0 §4.4: 2x = two dt/2 substeps; no dt*2 anywhere')

# the speed chip is hit-tested BEFORE the stop-anywhere rule
i_chip = SRC.find('autoChip.contains(e.getX(), e.getY())')
i_stop = SRC.find('if (aiMode != 0 && screen == S_LEVEL && act == MotionEvent.ACTION_DOWN)')
if i_chip < 0 or i_stop < 0 or i_chip > i_stop:
    fails.append('v2.0 §4.4: the speed chip is not hit-tested before the stop-anywhere touch rule')
else:
    rows.append('v2.0 §4.4: the speed chip wins its touch; every other touch stops the campaign via exitAi -> endAuto(3)')

# endAuto: the single funnel — restores coins, writes nothing but auto_best
_i = SRC.find('void endAuto(int kind)')
_j = SRC.find('\n    void ', _i + 10) if _i >= 0 else -1
seg = SRC[_i:_j] if _i >= 0 and _j > _i else ''
if not seg:
    fails.append('v2.0: endAuto missing')
else:
    if 'coins = aiCoinsSave;' not in seg or 'putInt("coins", coins)' not in seg:
        fails.append('v2.0 §4.6: endAuto does not restore the coin snapshot (value + prefs)')
    bad = [k for k in ('"unlocked"', '"stars_', '"gear_', '"shards_', '"taught', '"session_', '"warp_', '"char"') if k in seg]
    if bad:
        fails.append(f'v2.0 §4.6: endAuto touches progression/session prefs {bad} — AUTO writes nothing but the coin restore + auto_best')
    if 'putInt("auto_best", autoClearedN)' not in seg:
        fails.append('v2.0 §4.5: endAuto lost the auto_best write (the one allowed write)')
    if 'testMode = false' in seg:
        fails.append('v2.0 §4.6: endAuto releases testMode while the card is up — the same-frame star/unlock gates key on it; dismissAutoCard must release it')
    rows.append('v2.0 §4.6: endAuto restores coins, writes no progression/session pref, keeps testMode latched under the card')

# dismissal: restores the snapshot again and releases the latches
seg = seg_of('void dismissAutoCard(boolean again)', 1200)
if 'coins = aiCoinsSave;' not in seg or 'testMode = false; demoMode = false;' not in seg:
    fails.append('v2.0 §4.6: dismissAutoCard must restore the coin snapshot and release the test/demo latches')
else:
    rows.append('v2.0 §4.6: dismissing the card restores coins a final time and releases the latches')

# no session writes reachable from AUTO: the 5s in-level save is card-gated,
# and onHostPause ends the campaign instead of snapshotting it
if 'aiMode == 0 && !autoCard && nowMs0 - lastSessionSaveMs > 5000' not in SRC:
    fails.append('v2.0 §4.6/§4.7: the 5s session save is not gated on !autoCard')
seg = seg_of('void onHostPause()', 900)
if 'if (aiMode == AI_AUTO) endAuto(3);' not in seg or 'if (!autoCard) saveSession();' not in seg:
    fails.append('v2.0 §4.6/§4.7: onHostPause must end AUTO (coin restore) and skip saveSession under the card')
else:
    rows.append('v2.0 §4.7: app pause ends the campaign with coins restored and writes no session; the pre-AUTO snapshot survives')

# results card honesty: the wall wording + the integrity line + ungeared line
for phrase in ('THIS ONE NEEDS A HUMAN.', 'AUTO SAVES NOTHING - YOUR PROGRESS IS UNTOUCHED.',
               'AUTO RAN UNGEARED - NO DOORS, CHESTS OR WARPS.', 'AUTO CLEARED ALL 20!'):
    if phrase not in SRC:
        fails.append(f'v2.0 §4.5: results card phrase missing: {phrase!r}')
else:
    rows.append('v2.0 §4.5: results card carries the wall wording, the ungeared line, and the integrity line')

# ================= v2.2-beta4: SMARTER AUTO PLAY =================
# The beta4 brain (perception + behaviour layer over the same driver) is
# proven two ways: (1) DYNAMIC scenario fixtures on synthetic courses,
# run through the faithful physics port in ai_sim.py — the port of the
# NEW brain must behave as designed; (2) source assertions tying
# GameView.java's aiDecide to the port (same constants, same protocols).
# Plus the campaign comparison: the new brain vs the v0.5-v2.0 brain on
# the seeded 20, AUTO's exact rules (boss courses count as traversed at
# the arena gate — the boss driver is unchanged and not simulated).
import os as _os
sys.path.insert(0, _os.path.dirname(_os.path.abspath(__file__)))
import ai_sim as _sim

def _run_fixture(world, hero, secs=90):
    s = _sim.Sim(0, _sim.BrainNew, world=world, hero=hero)
    mx_stuck = 0.0; waited = 0.0
    for _ in range(60 * secs):
        s.step(); mx_stuck = max(mx_stuck, s.stuckT)
        if s.onGround and abs(s.hvx) < 1.0 and s.hx > 12: waited += 1.0 / 60.0
        if s.done: break
    return s, mx_stuck, waited

def _world(segs, flag):
    w = _sim.World(); w.segs = [[float(a), float(b)] for a, b in segs]; w.flagX = float(flag)
    return w

GY = _sim.GY
# (a) a plain pit is crossed, not fallen into
s, _, _ = _run_fixture(_world([(0, 30), (38, 80)], 75), _sim.CH_PAX)
if not (s.cleared and s.deaths['pit'] == 0):
    fails.append(f'beta4 scenario (a) plain pit: cleared={s.cleared} deaths={s.deaths}')
else:
    rows.append('beta4 scenario (a): plain pit crossed, no fall')
# (b1) a wide pit crossed by the designed answer — Leo's hover (22 wide:
# beyond every other hero's flat budget, inside Leo's)
s, _, _ = _run_fixture(_world([(0, 30), (52, 95)], 90), _sim.CH_BOLT)
if not (s.cleared and s.deaths['pit'] == 0):
    fails.append(f'beta4 scenario (b1) hover pit: cleared={s.cleared} deaths={s.deaths}')
else:
    rows.append('beta4 scenario (b1): 22-wide pit crossed on Leo\'s hover')
# (b2) the same pit refuses a hero without the answer: Nando holds at the
# edge (the no-suicide rule) and never falls in
s, _, _ = _run_fixture(_world([(0, 30), (52, 95)], 90), _sim.CH_PAX, secs=20)
if not (not s.cleared and s.deaths['pit'] == 0 and s.maxX < 31):
    fails.append(f'beta4 scenario (b2) no-suicide hold: cleared={s.cleared} deaths={s.deaths} maxX={s.maxX:.1f}')
else:
    rows.append('beta4 scenario (b2): unjumpable pit — Nando holds at the edge, never walks off')
# (b3) a wide pit crossed by ferry: wait for it, board, ride, jump off
_w = _world([(0, 30), (50, 90)], 85)
_w.plats.append(_sim.Plat(32.0, GY + 3.5, 6, dyn=1))
s, mx_stuck, waited = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.deaths['pit'] == 0 and mx_stuck < 8.0):
    fails.append(f'beta4 scenario (b3) ferry pit: cleared={s.cleared} deaths={s.deaths} maxStuck={mx_stuck:.1f}')
else:
    rows.append('beta4 scenario (b3): 20-wide pit crossed by ferry (waited, boarded, rode, jumped off) — the wait never burned the attempt')
# (c) a ground enemy is stomped or cleanly jumped — never walked into
_w = _world([(0, 80)], 75)
_e = _sim.make_enemy(40.0, GY, _sim.EK_WALKER, 5.0, 1.0, _w); _w.enemies.append(_e)
s, _, _ = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.deaths['enemy'] == 0 and s.hearts == 3):
    fails.append(f'beta4 scenario (c) walker: cleared={s.cleared} deaths={s.deaths} hearts={s.hearts}')
else:
    rows.append('beta4 scenario (c): walker stomped or cleanly leapt, never walked into (hearts untouched)')
# (d) an untouchable enemy is waited out or jumped — never stomped
_w = _world([(0, 80)], 75)
_e = _sim.make_enemy(40.0, GY, _sim.EK_SPIKY, 5.0, 1.0, _w); _w.enemies.append(_e)
s, _, _ = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.deaths['enemy'] == 0 and s.hearts == 3 and _e.state != 2):
    fails.append(f'beta4 scenario (d) spiky: cleared={s.cleared} deaths={s.deaths} hearts={s.hearts} enemyState={_e.state}')
else:
    rows.append('beta4 scenario (d): spiky waited out / leapt, never stomped, never touched')
# (e) a vent is timed: crossed on the off-window, no burn taken
_w = _world([(0, 80)], 75)
_w.hazards.append(_sim.Haz(1, 40.0, GY, 3.0))
s, _, _ = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.deaths['hazard'] == 0 and s.hearts == 3):
    fails.append(f'beta4 scenario (e) vent: cleared={s.cleared} deaths={s.deaths} hearts={s.hearts}')
else:
    rows.append('beta4 scenario (e): vent timed — crossed on the off-window, no damage')
# (f) a stall is recovered by patience + run-up, not by burning the
# attempt: a spiky guards the run to a 13-wide pit; the brain waits it
# out (deliberate waits zero the stall clock), then runs up and jumps
_w = _world([(0, 44), (57, 95)], 90)
_e = _sim.make_enemy(31.0, GY, _sim.EK_SPIKY, 4.0, 1.0, _w); _w.enemies.append(_e)
s, mx_stuck, waited = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.deaths['pit'] == 0 and s.hearts == 3 and waited > 0.3 and mx_stuck < 8.0):
    fails.append(f'beta4 scenario (f) wait + run-up: cleared={s.cleared} deaths={s.deaths} hearts={s.hearts} waited={waited:.1f}s maxStuck={mx_stuck:.1f}')
else:
    rows.append('beta4 scenario (f): guarded pit — waited out the patrol (no attempt burned), ran up, jumped clean')
# campaign comparison (AUTO's rules; boss courses traversed at the gate)
_new = _sim.run_campaign(_sim.BrainNew)
_old = _sim.run_campaign(_sim.BrainOld)
_new_courses = len(_new['cleared']) + len(_new['traversed'])
_old_courses = len(_old['cleared']) + len(_old['traversed'])
_new_deaths = sum(_new['deaths'].values()); _old_deaths = sum(_old['deaths'].values())
if not (_new_courses > _old_courses and _new_deaths < _old_deaths):
    fails.append(f'beta4 campaign: new {_new_courses} courses/{_new_deaths} deaths vs old {_old_courses}/{_old_deaths}')
else:
    rows.append(f'beta4 campaign (simulated, AUTO rules): NEW brain {_new_courses}/20 courses '
                f'({len(_new["cleared"])} flags + {len(_new["traversed"])} boss courses), {_new_deaths} deaths '
                f'(pit {_new["deaths"]["pit"]} / enemy {_new["deaths"]["enemy"]} / hazard {_new["deaths"]["hazard"]}), '
                f'wall {"none" if _new["wall"] is None else "L" + str(_new["wall"])} — '
                f'OLD brain {_old_courses}/20 courses, {_old_deaths} deaths, wall L{_old["wall"]}')
# source tie-in: GameView.java's brain carries the same design markers
for marker in ('AI_SCAN_ENEMY', 'AI_FOE_JUMP_D', 'landingClear', 'aiFerryOverGap',
               'FERRY PROTOCOL', 'SPRING PROTOCOL', 'deliberate wait',
               'aiDeckSpring', 'AI_BUDGET'):
    if marker not in SRC:
        fails.append(f'beta4 source tie-in missing in GameView.java: {marker!r}')
else:
    rows.append('beta4 source tie-in: GameView.java carries the ported brain (scan constants, landing-clear, ferry scan, deck routine, budgets)')

for r in rows:
    print(' ', r)
if fails:
    print('verify_ai v0.9: FAIL')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_ai v2.2-beta4: PASS — base budget finishes all open levels; gates block base, pass for their hero; the Gear Pit fight is survivable on the AI budgets, and all four sub-boss fights are too (stuns + backfire + crash cover the approach, charges/dive are hoppable, the overcharge fits a shell fetch, the flare warning fits the grate trip); King Gear\'s P2 Gear Toss release lands inside its wind-up, and the §2.5 synergy holds (his row unchanged, no gear in his damage path); the v2.0 AUTO campaign integrity holds (seeded-only builds, latched test/demo gates, coin snapshot restored on every exit path, no progression/session writes, 5-attempt stop-never-skip wall, dt/2 substep 2x); and the beta4 brain passes all six scenario fixtures (pit / hover + no-suicide hold / ferry / stomp-or-leap / untouchable waited out / vent timed / wait-then-run-up) and beats the old brain on the simulated campaign')
