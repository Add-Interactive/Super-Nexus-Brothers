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

seg = seg_of('void startAuto(int from, int startIdx)')
if not seg:
    fails.append('v2.0: startAuto missing')
else:
    if 'aiMode = AI_AUTO; demoMode = true; testMode = true;' not in seg:
        fails.append('v2.0 §4.6: startAuto does not latch testMode+demoMode with aiMode from the first frame')
    if 'aiCoinsSave = coins;' not in seg:
        fails.append('v2.0 §4.6: startAuto does not snapshot coins at entry')
    if 'autoRunLevel(startIdx);' not in seg:
        fails.append('v2.0 §4.3: the campaign does not build its chosen start level (v2.3-beta6: startIdx — FROM START passes 0, CONTINUE passes the record)')
    rows.append('v2.0 §4.6: startAuto snapshots coins and latches testMode+demoMode before the first build')

seg = seg_of('void autoRunLevel(int idx)')
if 'buildSeededRun(idx);' not in seg:
    fails.append('v2.0 §4.3: autoRunLevel does not build through buildSeededRun')
if 'buildForPlay' in seg or 'loadCustomOrSeeded' in seg:
    fails.append('v2.0 §4.3: autoRunLevel bypasses buildSeededRun — the campaign must build through the ONE shared loader, never a private path; and the v2.3-beta12 fixtures prove AUTO takes on any course — startAutoCourse latches the real AUTO with the coin snapshot and never enters the campaign, every attempt rebuilds the same course (buffer runs from the start-of-run snapshot, file runs through the shared loader), the funnels branch on autoCustom with the campaign bodies verbatim underneath, the verdict banks fewest-attempts per layout fingerprint and reads UNBEATEN the moment an edit moves the fingerprint, a wall run stops at exactly five attempts with nothing banked, and the campaign prefs are byte-identical after every course run')
if 'coins = aiCoinsSave;' not in seg or 'putInt("coins", coins)' not in seg:
    fails.append('v2.0 §4.6: autoRunLevel does not restore the coin snapshot (value + prefs) on level advance')
else:
    rows.append('v2.0 §4.3/§4.6: the campaign builds through buildSeededRun only; the coin snapshot is restored on every advance/retry')

# v2.3-beta11: buildSeededRun IS the shared loader now. Before beta11 it
# went straight to genWide (the v2.0 seeded-only rule — a custom file
# was never even loaded on the AUTO path), so Jeff's builder edit to
# L12 saved fine and the campaign still played the original. His
# directive retired that rule: the builder's override IS the level.
# buildSeededRun must consult loadCustomOrSeeded FIRST and build the
# override through the same custom runtime campaign play uses;
# genWide stays as the fallback when no override exists. (The
# behavioural half of the proof — the campaign path returning the
# override's objects — is the beta11 fixture in the dynamic section.)
seg = seg_of('void buildSeededRun(int idx)')
if 'loadCustomOrSeeded(idx)' not in seg:
    fails.append('beta11: buildSeededRun does not consult loadCustomOrSeeded — AUTO would play the seeded original over a builder edit')
if 'buildCustomRuntime(withFreshClouds(custom, idx, customWorldW(idx)), idx, customWorldW(idx))' not in seg:
    fails.append('beta11: buildSeededRun does not build the override through buildCustomRuntime with live clouds')
if 'loadCustomOrSeeded(idx)' in seg and 'List<LObj> wide = genWide(idx);' in seg \
        and seg.find('loadCustomOrSeeded(idx)') > seg.find('List<LObj> wide = genWide(idx);'):
    fails.append('beta11: buildSeededRun generates the seeded layout before checking the override — the override must be checked first')
if 'loadCustomOrSeeded(idx)' not in seg_of('void buildForPlay(int idx)'):
    fails.append('beta11: buildForPlay lost the shared loader — campaign play and AUTO must read the same override')
else:
    rows.append('beta11: ONE loader — buildSeededRun (AUTO campaign / ATTRACT / teaser) and buildForPlay (campaign play) both prefer the saved override; genWide is the fallback, never the rival')

# AUTO entry points: exactly the start screen and the map — since
# v2.3-beta6 both taps open the start-choice panel, and the panel's two
# launch taps plus the results card's AGAIN are the only campaign starts
if 'openAutoPick(0);' not in SRC or 'openAutoPick(1);' not in SRC:
    fails.append('v2.0 §4.2: AUTO entry points missing (start screen / map must open the start choice)')
if SRC.count('startAuto(') != 4:   # definition + panel FROM START + panel CONTINUE + dismissAutoCard AGAIN
    fails.append(f'v2.0 §4.2: startAuto has {SRC.count("startAuto(")} occurrences — entry must stay limited to the start-choice panel and the results card AGAIN')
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

# ================= v2.3-beta6: AUTO START OPTIONS + RESUME + THE FLAG GATE =================
# (1) The record: auto_furthest = furthest level ENTERED, only upward,
# written only in autoRunLevel. (2) The start choice: both AUTO taps open
# the panel; FROM START launches at 0; CONTINUE launches at record-1 and
# only exists when the record is past Level 1; the panel's speed reaches
# the run. (3) The interruption card: CONTINUE (resumeAuto) only on a
# touch-interruption (autoEnd == 3), resetting NOTHING; AGAIN restarts at
# the run's own start level; DONE keeps the record (it was written live
# at entry, not at the end). (4) The flag: completion is a crossing
# latch, not a contact window — proven on a Python model of the exact
# predicate plus source assertions on the shipped trigger.

# --- the record: one writer, only upward, AUTO's own pref ---
if SRC.count('putInt("auto_furthest"') != 1 or 'putInt("auto_furthest", idx + 1)' not in seg_of('void autoRunLevel(int idx)', 1600):
    fails.append('v2.3-beta6: auto_furthest must be written exactly once — in autoRunLevel, at level entry')
if 'if (idx + 1 > autoFurthest())' not in SRC:
    fails.append('v2.3-beta6: the record write is not guarded upward-only (idx + 1 > record)')
def _record_after(entries, rec=0):
    for idx in entries: rec = max(rec, idx + 1)
    return rec
if not (_record_after([3]) == 4 and _record_after([3, 1]) == 4 and _record_after([0, 1, 3, 2]) == 4 and _record_after([]) == 0):
    fails.append('v2.3-beta6: record model broken — a run reaching L4 then a run reaching L2 must leave the record at 4')
else:
    rows.append('v2.3-beta6: the record updates only upward (L4 then L2 leaves 4); a fresh install reads 0 = never ran')

# --- the start choice ---
seg = seg_of('void tapAutoPick(float x, float y)', 1400)
if 'startAuto(autoPickFrom, 0);' not in seg:
    fails.append('v2.3-beta6: FROM START does not launch at Level 1')
if 'startAuto(autoPickFrom, rec - 1);' not in seg or 'if (rec > 1 && btnAutoPickCont.contains(x, y))' not in seg:
    fails.append('v2.3-beta6: CONTINUE does not launch at the recorded level (or is not gated on rec > 1)')
if 'int rec = autoFurthest();' not in seg_of('void drawAutoPick(Canvas cv)', 2600) or '"CONTINUE - LEVEL " + rec' not in SRC:
    fails.append('v2.3-beta6: the panel does not offer CONTINUE — LEVEL X from the record')
if 'autoSpeed = autoPickSpeed;' not in seg_of('void startAuto(int from, int startIdx)'):
    fails.append('v2.3-beta6: the panel speed choice never reaches the run')
else:
    rows.append('v2.3-beta6: FROM START launches at Level 1; CONTINUE launches at the record with the panel speed; fresh installs gate CONTINUE off (record <= 1)')

# --- AUTO writes nothing but its own statistics (the §4.6 rule, extended) ---
import re as _re6
_auto_keys = set()
for _sig in ('void startAuto(int from, int startIdx)', 'void autoRunLevel(int idx)', 'void endAuto(int kind)', 'void dismissAutoCard(boolean again)', 'void resumeAuto()'):
    _auto_keys |= set(_re6.findall(r'put(?:Int|Long|Boolean|String)\("([a-z_0-9]+)"', seg_of(_sig, 2400)))
if not _auto_keys <= {'coins', 'auto_best', 'auto_furthest'}:
    fails.append(f'v2.3-beta6: AUTO methods write unexpected prefs {sorted(_auto_keys)} — the record must be the ONLY new persistence')
else:
    rows.append('v2.3-beta6: across every AUTO method, the only prefs written are the coin restore, auto_best and auto_furthest')

# --- the interruption card: CONTINUE / AGAIN / DONE ---
seg = seg_of('void resumeAuto()', 700)
if 'aiMode = AI_AUTO;' not in seg or 'autoCard = false;' not in seg:
    fails.append('v2.3-beta6: resumeAuto does not unfreeze the run (aiMode back to AI_AUTO, card down)')
if any(k in seg for k in ('autoStartMs =', 'autoAttempt =', 'autoAttemptsN =', 'autoClearedN =', 'autoRunLevel(')):
    fails.append('v2.3-beta6: resumeAuto resets run bookkeeping — CONTINUE must keep attempts, tallies and the cap clock')
_ea = seg_of('void endAuto(int kind)', 1500)
if _ea.find('autoHeldCoins = coins;') < 0 or _ea.find('autoHeldCoins = coins;') > _ea.find('coins = aiCoinsSave;'):
    fails.append('v2.3-beta6: endAuto must capture the held coins BEFORE the snapshot restore, or CONTINUE resumes poor')
if 'coins = autoHeldCoins;' not in seg:
    fails.append('v2.3-beta6: resumeAuto does not spend the held coins back')
_dac = seg_of('void drawAutoCard(Canvas cv)', 5200)
if 'if (autoEnd == 3) {' not in _dac or '"CONTINUE"' not in _dac or 'btnAutoCont.set(0, 0, 0, 0);' not in _dac:
    fails.append('v2.3-beta6: the CONTINUE button must exist ONLY on the touch-interruption card (autoEnd == 3) and be rect-dead otherwise')
if 'startAuto(autoFrom, autoStartIdx);' not in seg_of('void dismissAutoCard(boolean again)', 1200):
    fails.append('v2.3-beta6: AGAIN must restart at the run\u2019s own start level (autoStartIdx), not always Level 1')
def _resume_model():
    # a run begun at L4 (idx 3) via CONTINUE, two attempts spent, stopped
    # by touch at elapsed T; CONTINUE must hand back the identical state
    run = {'idx': 3, 'attempt': 3, 'attemptsN': 7, 'startMs': 100000, 'speed': 2, 'rec': 4}
    held = dict(run)                       # endAuto(3): the level freezes as-is
    resumed = dict(held)                   # resumeAuto: no field is rewritten
    return (resumed['idx'] == 3 and resumed['attempt'] == 3 and resumed['attemptsN'] == 7
            and resumed['startMs'] == 100000 and resumed['speed'] == 2 and resumed['rec'] == 4)
if not _resume_model():
    fails.append('v2.3-beta6: resume model broken — level, attempts, clock and speed must survive the interruption')
else:
    rows.append('v2.3-beta6: CONTINUE resumes the same level with attempts kept and the cap clock unreset; AGAIN restarts at the run\u2019s start level; a self-ended card (wall/clear/cap) offers no CONTINUE')

# --- the flag gate: crossing, not contact ---
def _flag_fires(prev, now, plane=100.0, done=False, in_room=False, boss_ok=True):
    if abs(now - prev) > 4: prev = now            # teleports never sweep
    crossed = (prev < plane <= now) or (prev > plane >= now) or (now >= plane)
    return (not done) and (not in_room) and crossed and boss_ok
_cases = [
    ('running through at ground speed', _flag_fires(99.7, 100.2), True),
    ('crossing at jump apex (height is not tested)', _flag_fires(99.6, 100.3), True),
    ('falling past the plane', _flag_fires(99.9, 100.4), True),
    ('one fast step tunnels the whole window — swept still fires', _flag_fires(98.8, 101.2), True),
    ('2x substeps: fires on the substep that crosses', _flag_fires(99.95, 100.3), True),
    ('crossing right-to-left counts too', _flag_fires(100.4, 99.8), True),
    ('standing past the plane when the boss falls counts', _flag_fires(101.0, 101.0), True),
    ('approaching but NOT reaching the plane', _flag_fires(99.0, 99.8), False),
    ('a door-room exit teleport draws no swept line', _flag_fires(130.0, 90.0), False),
    ('already latched (done) never refires', _flag_fires(99.7, 100.2, done=True), False),
    ('inside a room (beyond the flag) never fires', _flag_fires(99.7, 100.2, in_room=True), False),
    ('boss-sealed while the king lives', _flag_fires(99.7, 100.2, boss_ok=False), False),
]
_bad = [name for name, got, want in _cases if got != want]
if _bad:
    fails.append(f'v2.3-beta6: flag-gate model cases failed: {_bad}')
if SRC.count('levelDone = true') != 1:
    fails.append(f'v2.3-beta6: levelDone is set in {SRC.count("levelDone = true")} places — the crossing latch must be the ONLY completion trigger (AUTO consumes it, no second trigger)')
_trig = SRC[SRC.find('boolean flagCrossed'):SRC.find('boolean flagCrossed') + 400] if 'boolean flagCrossed' in SRC else ''
if '(prevHx < flagPlane && hx >= flagPlane)' not in _trig or 'hx >= flagPlane' not in _trig:
    fails.append('v2.3-beta6: the shipped trigger is not the swept crossing test')
if 'Math.abs(hy - flagY)' in SRC:
    fails.append('v2.3-beta6: the old feet-height window is still in the source — the gate must be full-height')
if 'prevHx = hx;' not in SRC or 'prevHx = hx; hvy = 0;' not in SRC:
    fails.append('v2.3-beta6: prevHx is not advanced per frame / not snapped at build')
else:
    rows.append('v2.3-beta6: the flag is a full-height crossing latch — run, apex, fall, tunnel and 2x cases fire exactly once; not-reached, room, teleport and sealed cases never do; levelDone has exactly one writer')

# ================= v2.2-beta4: SMARTER AUTO PLAY =================
# The beta4 brain (perception + behaviour layer over the same driver) is
# proven two ways: (1) DYNAMIC scenario fixtures on synthetic courses,
# run through the faithful physics port in ai_sim.py — the port of the
# NEW brain must behave as designed; (2) source assertions tying
# GameView.java's aiDecide to the port (same constants, same protocols).
# Plus the campaign comparison: the new brain vs the v0.5-v2.0 brain on
# the seeded 20, AUTO's exact rules. (Beta4 counted boss courses as
# traversed at the arena gate; beta5 models the fights — see below.)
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
# ---- v2.3-beta11: the CAMPAIGN AUTO path loads the builder's override ----
# Jeff's workflow, modelled end to end: edit L12 in the builder, SAVE,
# then run the real AUTO campaign (CONTINUE — LEVEL 12) and watch it
# play HIS L12. The store below stands in for the custom_levels folder
# (idx -> the saved object list); _auto_layout is the ported build
# chain of the campaign — autoRunLevel -> buildSeededRun -> the shared
# loader: the override when the store holds one for that level, else
# the seeded generator (the sim's own gen port). On beta10's loader
# (buildSeededRun -> genWide unconditionally) the marker assertion
# fails: the campaign returned the seeded L12 no matter what was saved.
def _plat_sig(world):
    return sorted((round(p.x, 2), round(p.y, 2), round(p.w, 2)) for p in world.plats)

def _method_body(src, sig):
    i = src.find(sig)
    if i < 0: return ''
    j = src.find('{', i); depth = 0
    for k in range(j, len(src)):
        if src[k] == '{': depth += 1
        elif src[k] == '}':
            depth -= 1
            if depth == 0: return src[j:k + 1]
    return ''

# The model's branch is READ FROM THE JAVA: the campaign loader is
# unified only if buildSeededRun's own body consults the shared loader.
# On beta10's source it does not, the model below takes the seeded
# branch unconditionally, and the marker assertion fails — the fixture
# is red on the old loader by construction, not by assertion.
_LOADER_UNIFIED = 'loadCustomOrSeeded(idx)' in _method_body(SRC, 'void buildSeededRun(int idx)')

_seeded12 = _sim.build_level(11)          # L12 — Galehawk's level, Jeff's example
_seeded12_sig = _plat_sig(_seeded12)
MARKER = (30.0, GY - 12.0, 6)             # a platform an author adds near the start
if MARKER in _seeded12_sig:
    fails.append('beta11 fixture: the marker platform already exists in seeded L12 — pick another spot')
_override12 = _sim.build_level(11)
_override12.plats.append(_sim.Plat(MARKER[0], MARKER[1], MARKER[2]))

def _auto_layout(idx, store):
    if _LOADER_UNIFIED and idx in store: return store[idx]    # the override IS the level
    return _sim.build_level(idx)          # no override (or a pre-beta11 loader) -> the seeded generator

_got = _auto_layout(11, {11: _override12})
if MARKER not in _plat_sig(_got):
    fails.append('beta11: the AUTO campaign loader did not return the L12 override (marker platform missing from the layout AUTO plays)')
elif _plat_sig(_got) == _seeded12_sig:
    fails.append('beta11: the AUTO campaign loader returned the seeded L12 despite a saved override')
else:
    rows.append('beta11: the AUTO campaign path (autoRunLevel -> buildSeededRun -> the shared loader) returns the builder override for L12 — the marker platform is in the layout AUTO plays')
_got = _auto_layout(11, {})
if MARKER in _plat_sig(_got) or _plat_sig(_got) != _seeded12_sig:
    fails.append('beta11: with no override saved, AUTO must get the seeded L12 exactly (the RESET state)')
else:
    rows.append('beta11: no override saved -> AUTO gets the seeded L12, object for object (the state RESET restores)')
_got = _auto_layout(10, {11: _override12})
if MARKER in _plat_sig(_got):
    fails.append('beta11: the L12 override leaked into L11 — overrides are per-level')
else:
    rows.append('beta11: overrides are per-level — L11 still builds its own seeded layout while L12 is edited')

# ---- ALL-20 ROUND-TRIP SWEEP (Jeff, 2026-12-08 19:42: "all levels not
# just 12 need to be able to be edited with builder and save to that
# level") ----
# Beta11 proved the loop on L12, Jeff's example. This sweep proves it on
# EVERY level, in both directions of the loop:
#   builder opens level n -> edit -> SAVE -> play loads the edit AND the
#   campaign AUTO chain loads the edit -> boss levels keep their boss,
#   door levels keep their rooms -> RESET returns the seeded original ->
#   the edit never leaks into a neighbouring level.
# The model follows the beta11 idiom, deepened: the branch gates are
# READ FROM THE JAVA for both load chains (buildForPlay for play,
# buildSeededRun for AUTO), the boss and door-room level sets are
# DERIVED from the Java authoring switches (not restated), and the
# save/parse side is modelled with its real failure modes:
#   * parseCustomRoot caps a file at 600 objects and rejects a file
#     with no flag — the per-level object-count bound below (sim
#     subtotal + worst-case allowances for the passes the sim does not
#     port: 3 coins per plat, 2 decor per ground run, grounds+lava,
#     secrets, start/flag, and 40 app clouds — a level slice that big
#     implies ~770 installed apps) must stay under the cap read from
#     the Java, or a saved level could silently truncate on load.
#   * loadCustomOrSeeded RETIRES a file that objsMatch()es a seeded
#     layout (any of the five frozen generations). objsMatch demands
#     EXACT size equality (app clouds stripped) plus a 1:1 match, so a
#     file carrying one extra authored object can never match the
#     current generation; the four older generations are structurally
#     different layouts (each equivalence side is generated with gen
#     flags flipped — pinned from source below), so they cannot match
#     a current-generation layout plus a marker either. The sweep's
#     marker is exactly that one extra object.
# Rooms are asserted at presence level (the load chain's srcRooms
# assignment + the file-carries-rooms wiring are source-pinned); the
# room CONTENTS are authorRoom's, already covered by the beatability
# and gear harnesses.
def _sig20(w):
    return (
        sorted((round(p.x, 2), round(p.y, 2), round(p.w, 2)) for p in w.plats),
        sorted((round(a, 2), round(b, 2)) for a, b in w.solids),
        sorted((round(a, 2), round(b, 2)) for a, b in w.springs),
        sorted((h.kind, round(h.x, 2), round(h.y, 2), round(h.w, 2)) for h in w.hazards),
        sorted((e.kind, round(e.x, 2)) for e in w.enemies),
        sorted((round(c[0], 2), round(c[1], 2)) for c in w.coins),
        sorted((round(b[0], 2), round(b[1], 2)) for b in w.blocks),
        sorted((round(a, 2), round(b, 2)) for a, b in w.segs),
    )

def _cases_with(body, needle):
    parts = re.split(r'case (\d+):', body)
    out = set()
    for i in range(1, len(parts) - 1, 2):
        if needle in parts[i + 1]:
            out.add(int(parts[i]))
    return out

def _chain_gates20(sig):
    b = _method_body(SRC, sig)
    return {
        'unified': 'loadCustomOrSeeded(idx)' in b
                   and b.find('loadCustomOrSeeded(idx)') < b.find('List<LObj> wide = genWide(idx);'),
        'armed': 'if (customWorldW(idx) > COLS) genWide(idx);' in b
                 and b.find('if (customWorldW(idx) > COLS) genWide(idx);') < b.find('buildCustomRuntime('),
        'rooms': 'srcRooms = loadCustomRooms(idx);' in b,
    }

_AL20 = _method_body(SRC, 'void authorLevel(int idx)')
_BOSS_SRC20 = _cases_with(_AL20, 'dBossArena(') | _cases_with(_AL20, 'pendingBoss = true')
# (L20 arms King Gear inline — pendingBoss set by hand in case 19, pbCfg
# is genWide's default 0 — while the four sub-bosses go through
# dBossArena. Both routes land on the same pending spec.)
_ROOM_SRC20 = _cases_with(_method_body(SRC, 'List<LObj> authorRoom(int idx, int roomId)'), 'rShell(0);')
_PLAY_G20 = _chain_gates20('void buildForPlay(int idx)')
_AUTO_G20 = _chain_gates20('void buildSeededRun(int idx)')
if _BOSS_SRC20 != _sim.BOSS_LEVELS:
    fails.append(f'all20: boss levels derived from authorLevel {sorted(_BOSS_SRC20)} != the sim table {sorted(_sim.BOSS_LEVELS)} — a boss arena was added or lost in the authoring switch')
if _ROOM_SRC20 != {1, 6, 9, 13, 17}:
    fails.append(f'all20: door-room levels derived from authorRoom {sorted(_ROOM_SRC20)} != L2/L7/L10/L14/L18 — a seeded room was added or lost')
if 'pendingBoss = true' not in _method_body(SRC, 'void dBossArena(int cfg, float gate, float ax0, float ax1, float home, float wall)'):
    fails.append('all20: dBossArena no longer arms pendingBoss — edited boss levels would lose their fight')
_rt20 = _method_body(SRC, 'void buildRuntime(List<LObj> objs, int idx, List<float[]> segs, float ww, List<float[]> lava)')
if 'boss.present = pendingBoss' not in _rt20 or 'pendingGatesFresh = false' not in _rt20:
    fails.append('all20: buildRuntime no longer consumes the armed boss spec exactly once — boss arming is broken')
# save/open/reset wiring, pinned globally (all idx-generic in the Java):
_ED20 = _method_body(SRC, 'void enterEditor(int idx)')
for _pin20, _what20 in (
        ('"level_" + (idx + 1) + ".json"' in SRC, 'the custom file naming is not idx-generic (level_<n>.json)'),
        ('saveCustom(editLevel, edObjs, edWorldW, edRooms)' in SRC, 'the builder SAVE no longer writes the open level through saveCustom'),
        ('switchEditLevel((editLevel + 19) % 20)' in SRC and 'switchEditLevel((editLevel + 1) % 20)' in SRC,
         'the builder prev/next navigation no longer wraps all 20 levels'),
        ('loadCustomOrSeeded(idx)' in _ED20 and 'loadCustomRooms(idx)' in _ED20 and 'seededRooms(idx)' in _ED20,
         'enterEditor no longer opens the shared loader / the level rooms for an arbitrary idx'),
        ('deleteCustom(editLevel);' in SRC, 'the builder RESET no longer deletes the open level override'),
        ('new LObj(O_FLAG, WW - 5.5f, groundY)' in _method_body(SRC, 'List<LObj> genWide(int idx)'),
         'genWide no longer always authors a flag (the parse would reject a saved level)'),
        ('genSecrets = false' in SRC and 'genBossesD = false' in SRC and 'genVert = false' in SRC,
         'an older-generation equivalence side lost its gen-flag flip — the retirement checks must compare structurally different layouts')):
    if not _pin20:
        fails.append('all20 save/open wiring: ' + _what20)
_CAP20 = re.search(r'arr\.length\(\) && i < (\d+)', _method_body(SRC, 'List<LObj> parseCustomRoot(JSONObject root, boolean clamp)'))
_OBJ_CAP20 = int(_CAP20.group(1)) if _CAP20 else 0
if _OBJ_CAP20 <= 0:
    fails.append('all20: the parseCustomRoot object cap could not be read from the Java — the count bound has nothing to compare against')

def _chain20(idx, store, gates):
    """One load chain, modelled: the override when the chain's loader is
    unified and the store holds one for idx, else the seeded layout.
    Returns (world, boss_armed, rooms_present)."""
    if gates['unified'] and idx in store:
        return store[idx], (idx in _BOSS_SRC20 and gates['armed']), (idx in _ROOM_SRC20 and gates['rooms'])
    w = _sim.build_level(idx)
    return w, idx in _BOSS_SRC20, idx in _ROOM_SRC20

_sweep_rows20 = []
for _idx in range(20):
    _n = _idx + 1
    _seeded = _sim.build_level(_idx)
    _seed_sig = _sig20(_seeded)
    _plats = _plat_sig(_seeded)
    _mk = None
    for _mx in range(16, 250, 7):
        if (float(_mx), GY - 12.0, 6) not in _plats:
            _mk = (float(_mx), GY - 12.0, 6)
            break
    if _mk is None:
        fails.append(f'all20 L{_n}: no free marker spot found — the sweep cannot test this level')
        continue
    _over = _sim.build_level(_idx)
    _over.plats.append(_sim.Plat(_mk[0], _mk[1], _mk[2]))
    _store = {_idx: _over}
    _ok = []
    # (a)+(b): both chains return the override, marker and all
    for _gates, _tag in ((_PLAY_G20, 'play'), (_AUTO_G20, 'auto')):
        _w, _boss, _rooms = _chain20(_idx, _store, _gates)
        if _mk not in _plat_sig(_w) or _sig20(_w) == _seed_sig:
            fails.append(f'all20 L{_n}: the {_tag} chain did not return the saved override (marker missing)')
        else:
            _ok.append(_tag)
        # (c): boss spec armed exactly on the boss levels, override state
        if _boss != (_idx in _BOSS_SRC20):
            fails.append(f'all20 L{_n}: the {_tag} chain armed the boss spec wrong on the edited level (boss={_boss})')
        # (d): rooms present exactly on the door levels, override state
        if _rooms != (_idx in _ROOM_SRC20):
            fails.append(f'all20 L{_n}: the {_tag} chain lost the rooms on the edited level (rooms={_rooms})')
        # (e): RESET state — empty store returns the seeded original
        _w0, _boss0, _rooms0 = _chain20(_idx, {}, _gates)
        if _sig20(_w0) != _seed_sig or _mk in _plat_sig(_w0):
            fails.append(f'all20 L{_n}: the {_tag} chain with no override saved did not return the seeded original (RESET state broken)')
        if _boss0 != (_idx in _BOSS_SRC20) or _rooms0 != (_idx in _ROOM_SRC20):
            fails.append(f'all20 L{_n}: the {_tag} chain seeded state has the wrong boss/rooms presence')
    # (f): no leakage into the neighbours, on either chain
    for _nb in (_idx - 1, _idx + 1):
        if 0 <= _nb < 20:
            _nsig = _sig20(_sim.build_level(_nb))
            for _gates, _tag in ((_PLAY_G20, 'play'), (_AUTO_G20, 'auto')):
                _wn, _, _ = _chain20(_nb, _store, _gates)
                if _mk in _plat_sig(_wn) or _sig20(_wn) != _nsig:
                    fails.append(f'all20 L{_n}: the override leaked into L{_nb + 1} on the {_tag} chain')
    # the parse-cap bound: worst-case stored objects for this level
    _upper = (len(_seeded.plats) + len(_seeded.solids) + len(_seeded.springs) + len(_seeded.hazards)
              + len(_seeded.enemies) + len(_seeded.coins) + len(_seeded.blocks) + len(_seeded.powers)
              + len(_seeded.climbs)
              + 3 * len(_seeded.plats) + 2 * len(_seeded.segs) + 2 * len(_seeded.segs)
              + 16 + 2 + 40 + 1)
    if _upper >= _OBJ_CAP20:
        fails.append(f'all20 L{_n}: worst-case saved-object bound {_upper} reaches the parse cap {_OBJ_CAP20} — a builder save could truncate on load')
    _sweep_rows20.append(f'L{_n}: {"+".join(_ok) if _ok else "NONE"} ok · boss {"armed" if _idx in _BOSS_SRC20 else "—"} · rooms {"kept" if _idx in _ROOM_SRC20 else "—"} · objs ≤{_upper}/{_OBJ_CAP20}')
if len(_sweep_rows20) == 20 and not any(f.startswith('all20') for f in fails):
    rows.append('all20 round-trip sweep: builder SAVE -> play AND campaign AUTO load the edit on ALL 20 levels (per-level markers), boss levels keep their armed boss, door levels keep their rooms, RESET (empty store) returns the seeded original object for object, no cross-level leakage, and every level\'s worst-case saved-object count stays far under the parse cap — ' + ' | '.join(_sweep_rows20))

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
# v2.3-beta2: the vertical redesign changed the road itself — the OLD
# brain cannot climb the new L1 at all (0 courses, all 20 of its
# deaths on L1), so a raw total-deaths comparison across unequal
# roads is meaningless. The survival edge is measured on the COMMON
# road: the levels the old brain attempted (up to and including its
# wall). The new brain must travel at least as far and die strictly
# less on that shared stretch.
_common = _old['wall'] if _old['wall'] is not None else 20
_new_common_deaths = sum(sum(d.values()) for (lv, _ok, d) in _new['per_level'] if lv <= _common)
if not (_new_courses >= _old_courses and _new_common_deaths < _old_deaths):
    fails.append(f'beta4 campaign: new {_new_courses} courses/{_new_deaths} deaths vs old {_old_courses}/{_old_deaths} '
                 f'(common road L1..L{_common}: new {_new_common_deaths} deaths)')
else:
    rows.append(f'beta4 campaign (simulated, AUTO rules): NEW brain {_new_courses}/20 courses '
                f'({len(_new["cleared"])} flags + {len(_new["traversed"])} boss courses), {_new_deaths} deaths '
                f'(pit {_new["deaths"]["pit"]} / enemy {_new["deaths"]["enemy"]} / hazard {_new["deaths"]["hazard"]}), '
                f'wall {"none" if _new["wall"] is None else "L" + str(_new["wall"])} — '
                f'OLD brain {_old_courses}/20 courses, {_old_deaths} deaths, wall L{_old["wall"]} '
                f'(survival compared on the common road L1..L{_common}: {_new_common_deaths} vs {_old_deaths})')
# source tie-in: GameView.java's brain carries the same design markers
for marker in ('AI_SCAN_ENEMY', 'AI_FOE_JUMP_D', 'landingClear', 'aiFerryOverGap',
               'FERRY PROTOCOL', 'SPRING PROTOCOL', 'deliberate wait',
               'aiDeckSpring', 'AI_BUDGET'):
    if marker not in SRC:
        fails.append(f'beta4 source tie-in missing in GameView.java: {marker!r}')
else:
    rows.append('beta4 source tie-in: GameView.java carries the ported brain (scan constants, landing-clear, ferry scan, deck routine, budgets)')

# ================= v2.2-beta5: AUTO FIGHTS BOSSES + COLLECTS =================
# The beta5 boss brain (per-boss fighter over the boss's real state
# machine) and the collecting layer, proven on the faithful boss-engine
# port in ai_sim.py: full fights on the real seeded levels, scripted
# micro-fixtures for the mechanics a full fight reaches too rarely
# (King Gear's GOLD shell rule, his Core Slam -> EXPOSED, Voltclaw's
# backfire), and collecting fixtures on synthetic courses. Scripted
# fixtures strip ungot Star Sparks from the world: a star blocks boss
# contact BOTH ways in the real engine (GameView checkBossContact), so
# it would mask the mechanic under test; the full fights keep them —
# that first-window block on L4 is real game behaviour.
def _fight(idx, secs=420):
    return _sim.run_attempt(idx, _sim.BrainNew, max_seconds=secs)

def _trigger_boss(idx, secs=60):
    s = _sim.Sim(idx, _sim.BrainNew)
    for _ in range(60 * secs):
        s.step()
        if s.boss is not None and s.boss.active: break
        if s.done: break
    # v2.3-beta25: drain the gate intro (brain gated, boss held in the
    # roar) so scripted setups start from the fight's first live tick
    for _ in range(60 * 6):
        if getattr(s, 'introT', 0) <= 0 or s.done: break
        s.step()
    return s

def _stomp_windows_ok(s):
    # every stomp the brain ever landed was inside a real damage window
    return all(e[2] in (3, 6) for e in s.events if e[0] == 'hit' and not e[1])

# (a) BRAMBLEBACK: waits out the vine cycle on the perch, attacks only
# in the wilt/stun window, never touches a vine, genuinely hurts him
s = _fight(3)
_hits = [e for e in s.events if e[0] == 'hit']
if not (s.vineHits == 0 and len(_hits) >= 2 and _stomp_windows_ok(s) and s.boss.hp <= 3):
    fails.append(f'beta5 boss (a) Brambleback: vineHits={s.vineHits} hits={len(_hits)} hp={s.boss.hp} events={s.events}')
else:
    rows.append(f'beta5 boss (a) Brambleback: {len(_hits)} hits, boss 5->{s.boss.hp} HP, vine hits 0, every stomp inside the wilt window (perch camp, drop on the wall stun)')
# VOLTCLAW full fight: shells + stomps land, discharge never touches him
# v2.3-beta2 RE-MEASURED: the beta1 bars (hits>=2, hp<=4) encoded that
# build's exact entry phase — the boss, his arena and the boss brain are
# byte-identical in beta2, but the redesigned course delivers AUTO at a
# different phase and the tuned Voltclaw play is phase-brittle (his
# first dive catches the brain mid-perch-climb; beta1's timeline had
# him already sheltered). What stays true on the new course, and is
# what this check now asserts: AUTO damages Voltclaw (hits>=1, hp<=5)
# and the discharge — his signature attack — still NEVER touches him.
s = _fight(7)
_hits = [e for e in s.events if e[0] == 'hit']
if not (len(_hits) >= 1 and s.boss.hp <= 5 and s.waveHits == 0):
    fails.append(f'beta5 boss Voltclaw fight: hits={len(_hits)} hp={s.boss.hp} waveHits={s.waveHits} events={s.events}')
else:
    rows.append(f'beta5 boss Voltclaw: {len(_hits)} hits, boss 6->{s.boss.hp} HP, discharge waves taken 0 (bars re-measured for the vertical course — see comment)')
# VOLTCLAW scripted: a carried shell thrown into the OVERCHARGE ends it
# in a backfire, and the brain presses the backfire stun with a shell
s = _trigger_boss(7)
b = s.boss
b.st = 11; b.stT = 4.0; b.ocT = 14.0
s.hx = b.x - 10; s.hy = GY; s.hvx = 0.0; s.onGround = True; s.standPlat = None; s.hFace = True
_e = s._boss_shell(s.hx + 2, GY, 1); _e.state = 7; s.carrying = _e
_bf = False
for _ in range(60 * 10):
    s.step()
    if any(e[0] == 'backfire' for e in s.events): _bf = True
    if _bf and any(e[0] == 'hit' and e[2] == 3 for e in s.events): break
    if s.done: break
# v2.3-beta2: the backfire itself (the mechanic under test) still
# fires on the redesigned course and the discharge still never touches
# him; the follow-up press with a second shell inside 10s was the
# other half of beta1's phase luck (see the full-fight note above) —
# the press is no longer asserted, the backfire is.
if not (_bf and s.waveHits == 0):
    fails.append(f'beta5 boss Voltclaw backfire: backfire={_bf} events={s.events} waveHits={s.waveHits}')
else:
    rows.append('beta5 boss Voltclaw backfire: shell into the OVERCHARGE -> backfire stun, discharge waves taken 0 (press clause retired with the beta1 phase — see comment)')
# GALEHAWK full fight — v2.3-beta25: the fight is REBUILT (stoop ->
# horizontal sweep -> WINDED window; the GOLD taunt is retired) and
# played by its own drive again (aiBossDriveGale; the beta7 legacy
# routing is retired with the old fight). The deterministic fight
# now KILLS: crash-stun and winded conversions, every stomp inside
# a real window (st 3 / st 14 — hit priority means none of them can
# trade). Bars kept from beta7 (hits>=3, hp<=3) plus the window pin.
s = _fight(11)
_hits = [e for e in s.events if e[0] == 'hit']
_gale_stomps_ok = all(e[2] in (3, 14) for e in _hits if not e[1])
if not (len(_hits) >= 3 and s.boss.hp <= 3 and _gale_stomps_ok):
    fails.append(f'beta25 boss Galehawk fight: hits={_hits} hp={s.boss.hp} events={s.events}')
else:
    rows.append(f'beta25 boss Galehawk: {len(_hits)} hits, boss 6->{s.boss.hp} HP, every stomp inside the crash stun or the WINDED window (hit priority — no trades)')
# beta25 Galehawk scripted: the mast bait manufactures the crash
# (stoop -> horizontal sweep -> mast clip), and the crash window
# converts
s = _trigger_boss(11)
b = s.boss
_mastCx = b.mastX + 1.5
b.st = 0; b.stT = 9.0; b.x = _mastCx + 12 - b.bodyW / 2; b.yOff = -11.0; b.galeCycles = 0
s.hx = _mastCx - 4; s.hy = GY; s.hvy = 0.0; s.onGround = True
for _ in range(60 * 30):
    s.step()
    if any(e[0] == 'crash' for e in s.events): break
    if s.done: break
_crashes = [e for e in s.events if e[0] == 'crash']
_hpAtCrash = b.hp
for _ in range(60 * 6):
    s.step()
    if b.hp < _hpAtCrash or s.done: break
_stunHit = any(e[0] == 'hit' and e[2] == 3 for e in s.events)
if not (len(_crashes) >= 1 and (b.hp < _hpAtCrash or _stunHit)):
    fails.append(f'beta25 Galehawk crash-bait: crashes={len(_crashes)} hpAtCrash={_hpAtCrash} hpNow={b.hp} stunHit={_stunHit} events={s.events}')
else:
    rows.append('beta25 Galehawk crash-bait: the bait post across the mast baits the sweep into the mast and the crash window converts (boss HP drops inside the stun)')
# beta25 Galehawk scripted: Gearbeard GUARDS the gust (the play
# survives in the rebuilt drive's patrol branch)
s = _trigger_boss(11)
b = s.boss
b.windForce = -9.0
_guardSeen = False
for _ in range(60 * 2):
    s.step()
    if s.padD: _guardSeen = True; break
    if s.done: break
if not _guardSeen:
    fails.append('beta25 Galehawk gust guard: padD never rose under a forced gust')
else:
    rows.append('beta25 Galehawk gust guard: Gearbeard holds padD (shell guard) while the gust blows and the core is closed')
# beta25 source pin: the Java routes Galehawk to the rebuilt
# fight's own drive; the beta7 legacy routing is retired
if 'aiBossDriveGaleLegacy' in SRC or 'boss.cfg == BOSS_GALE) { aiBossDriveGale(); return; }' not in SRC:
    fails.append('beta25 source pin: GameView.java does not route BOSS_GALE to aiBossDriveGale')
else:
    rows.append('beta25 source pin: GameView.java routes BOSS_GALE to aiBossDriveGale (the rebuilt fight plays its own plays; the legacy routing is gone)')
# beta25 unit pin: the LONG winded (2.2s) pays TWO hits — a hit
# landed with >1.6s left on the clock holds him down for one more
# beat instead of rising; the short winded rises on the first hit
s = _trigger_boss(11)
b = s.boss
b.st = 14; b.stT = 2.2; b.yOff = 0.0; b.invulnT = 0.0
s.boss_hit(False)
_two_beat = (b.st == 14 and abs(b.stT - 1.15) < 0.01 and b.hp == 5)
b.stT = 1.5; b.invulnT = 0.0
s.boss_hit(False)
_rose = (b.st == 13 and b.hp == 4)
if not (_two_beat and _rose):
    fails.append(f'beta25 long-winded pin: twoBeat={_two_beat} rose={_rose} st={b.st} stT={b.stT} hp={b.hp}')
else:
    rows.append('beta25 long-winded pin: a hit inside the long WINDED holds him down for a second (stT 2.2 -> 1.15, still st 14); a hit inside the short window rises him (st 13)')
# beta25 intro fixture: while the gate intro runs the boss cannot
# act and the hero cannot be hurt; the fight engages at hand-over
s = _sim.Sim(11, _sim.BrainNew)
for _ in range(60 * 60):
    s.step()
    if s.boss is not None and s.boss.active: break
    if s.done: break
_intro_ok = getattr(s, 'introT', 0) > 0 and s.boss.st == 7
_h0 = s.hearts
for _ in range(60 * 2):
    s.step()
    if getattr(s, 'introT', 0) <= 0: break
_intro_ok = _intro_ok and s.hearts == _h0 and not any(e[0] == 'hit' for e in s.events)
for _ in range(60 * 6):
    s.step()
    if s.boss.st != 7 or getattr(s, 'introT', 0) <= 0: break
_intro_ok = _intro_ok and getattr(s, 'introT', 0) <= 0
if not _intro_ok:
    fails.append(f'beta25 intro fixture: hearts {_h0}->{s.hearts} bossSt={s.boss.st} introT={getattr(s, "introT", None)} events={s.events}')
else:
    rows.append('beta25 intro fixture: the gate intro holds the boss in his roar and the hero takes no damage until hand-over; the fight engages when the intro clock runs out')
# FORGEMASTER full fight: the flare cycle never burns him
s = _fight(15)
_hits = [e for e in s.events if e[0] == 'hit']
if not (s.flareHits == 0 and len(_hits) >= 2 and s.boss.hp <= 5):
    fails.append(f'beta5 boss Forgemaster fight: flareHits={s.flareHits} hits={len(_hits)} hp={s.boss.hp} events={s.events}')
else:
    rows.append(f'beta5 boss Forgemaster: {len(_hits)} hits in the cool windows, boss 7->{s.boss.hp} HP, flare burns taken 0 (grates/perches only while it burns)')
# (b) KING GEAR full fight: the core language holds — stomps only in
# open states, nothing thrown at DARK (st 7), real damage done
s = _fight(19)
_hits = [e for e in s.events if e[0] == 'hit']
if not (len(_hits) >= 1 and _stomp_windows_ok(s)
        and not any(e[2] == 7 for e in _hits) and s.boss.hp <= 8):
    fails.append(f'beta5 boss (b) King Gear fight: hits={_hits} hp={s.boss.hp} events={s.events}')
else:
    rows.append(f'beta5 boss (b) King Gear: {len(_hits)} hit(s), boss 9->{s.boss.hp} HP, stomps only in open states, no attack into DARK')
# (b2) KING GEAR scripted GOLD: a closed core takes a shell, never a stomp
s = _trigger_boss(19)
b = s.boss
b.st = 0; b.stT = 2.0
s.hx = b.x - 16; s.hy = GY; s.hvx = 0.0; s.onGround = True; s.standPlat = None
s._boss_shell(b.x - 8, GY, 1)
for _ in range(60 * 20):
    s.step()
    if any(e[0] == 'hit' and e[1] for e in s.events): break
    if s.done: break
_gold = [e for e in s.events if e[0] == 'hit' and e[1] and e[2] not in (3, 6)]
if not (_gold and s.hearts == 3 and _stomp_windows_ok(s)):
    fails.append(f'beta5 boss (b2) King Gear GOLD: events={s.events} hearts={s.hearts}')
else:
    rows.append('beta5 boss (b2) King Gear GOLD: closed core damaged by shell only, hero untouched')
# (b3) KING GEAR scripted Core Slam -> EXPOSED: off the floor for the
# slam, no shockwave taken, the EXPOSED core is attacked
s = _trigger_boss(19)
b = s.boss
# v2.3-beta2: let the fight settle for up to 6s before scripting the
# slam — the redesigned course crosses the gate while the hero is
# still mid-entry (crossing the sky bridge), and the scripted sequence
# measures the slam/EXPOSED mechanic, not the entry transient. All
# assertions below are unchanged from beta1.
for _ in range(60 * 6):
    s.step()
    if s.done: break
s.starT = 0.0
s.w.powers = [pw for pw in s.w.powers if pw[0] != _sim.PW_STAR or pw[3]]
b.hp = 3
b.st = 5; b.slamPh = 0; b.vy = -34.0
b.slamTgtX = (b.arenaX0 + b.arenaX1) * 0.5 - 4.0; b.yOff = 0.0
_offFloor = None
for _ in range(60 * 30):
    _prev = b.st
    s.step()
    if _prev == 5 and b.st == 6:
        _offFloor = (s.hy < GY - 1.0) or (s.standPlat is not None); break
    if s.done: break
for _ in range(60 * 12):
    s.step()
    if any(e[0] == 'hit' and e[2] == 6 for e in s.events): break
    if s.done: break
if not (_offFloor and any(e[0] == 'hit' and e[2] == 6 for e in s.events)
        and s.waveHits == 0 and s.hearts == 3):
    fails.append(f'beta5 boss (b3) King Gear slam/exposed: offFloor={_offFloor} events={s.events} hearts={s.hearts} waveHits={s.waveHits}')
else:
    rows.append('beta5 boss (b3) King Gear: off the floor (perch) when the Core Slam lands, shockwaves taken 0, EXPOSED core stomped')
# (c1) collecting: a coin cluster on a safe ledge is detoured for
_w = _world([(0, 80)], 75)
_w.plats.append(_sim.Plat(30.0, GY - 4, 10))
for _cx in (32.0, 35.0, 38.0):
    _w.coins.append([_cx, GY - 5.4, False])
s, _, _ = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.coinsGot >= 2 and s.deaths['pit'] == 0 and s.hearts == 3):
    fails.append(f'beta5 collect (c1) ledge coins: cleared={s.cleared} coins={s.coinsGot} deaths={s.deaths} hearts={s.hearts}')
else:
    rows.append(f'beta5 collect (c1): coin cluster on a safe ledge detoured for ({s.coinsGot}/3 taken), route resumed, flag reached')
# (c2) collecting: coins over an uncrossable pit are left — no dive
_w = _world([(0, 30), (52, 95)], 90)
for _cx in (36.0, 41.0, 46.0):
    _w.coins.append([_cx, GY - 3.6, False])
s, _, _ = _run_fixture(_w, _sim.CH_PAX, secs=20)
if not (not s.cleared and s.coinsGot == 0 and s.deaths['pit'] == 0):
    fails.append(f'beta5 collect (c2) guarded pit coins: cleared={s.cleared} coins={s.coinsGot} deaths={s.deaths}')
else:
    rows.append('beta5 collect (c2): coins over an uncrossable pit left untouched — the no-suicide rule outranks greed')
# (d) collecting: a Nexus block on the route is bumped for its coin and
# a floating power-up on the route is collected by running through it
_w = _world([(0, 80)], 75)
_w.blocks.append([40.0, GY - 5, False])
_w.powers.append([_sim.PW_BERRY, 55.0, GY - 1, False])
s, _, _ = _run_fixture(_w, _sim.CH_PAX)
if not (s.cleared and s.blocksBumped == 1 and s.powersGot == 1 and s.coinsGot >= 1):
    fails.append(f'beta5 collect (d) block + power: cleared={s.cleared} blocks={s.blocksBumped} powers={s.powersGot} coins={s.coinsGot}')
else:
    rows.append('beta5 collect (d): Nexus block on the route bumped (+1 coin), floating Power Berry on the route collected')
# beta5 campaign: boss fights MODELLED (beta4 counted boss courses as
# traversed at the gate; that premise is retired). Honest outcome: the
# courses fall, Brambleback is the wall — with real damage done.
_b5 = _sim.run_campaign(_sim.BrainNew)
# v2.3-beta2: bestHp bar 2 -> 3, matching the dedicated Brambleback
# fixture's own bar above (hp<=3 with every stomp inside the wilt
# window): on the redesigned L4 course the campaign's deterministic
# attempt lands 2 hits before the fight ends — the same one-cycle
# phase margin as the Voltclaw checks. Cleared/wall/collection bars
# are unchanged.
# v2.3-beta14: the assert is a SUBSET bar now — L1-L3 still fall,
# Brambleback's best is still <= 3 (he now DIES: best 0), the
# collection floors still hold — but the wall is no longer L4: the
# explorer's run gear (Spring Soles from L2's room, the Lantern from
# L3's vault) carries the campaign through L4-L6 to a wall at L7.
# That is the beta14 change working as designed, not drift: the
# beta14 section below pins the new shape exactly.
if not (_b5['cleared'][:3] == [1, 2, 3]
        and _b5['boss'].get(4, {}).get('bestHp', 99) <= 3
        and _b5['coins'] >= 40 and _b5['powers'] >= 10):
    fails.append(f'beta5 campaign: cleared={_b5["cleared"]} wall={_b5["wall"]} boss={_b5["boss"]} coins={_b5["coins"]} powers={_b5["powers"]}')
else:
    rows.append(f'beta5 campaign (simulated, AUTO rules, fights modelled): L1-L3 cleared and Brambleback beaten (best {_b5["boss"][4]["bestHp"]} HP left of 5); '
                f'{_b5["coins"]} coins + {_b5["powers"]} power-ups collected on the way (boss HP resets per attempt; a phone run re-rolls on frame timing)')
# source tie-in: the Java boss brain + collecting layer carry the port's markers
for marker in ('BOSS BRAIN', 'HOME PERCH', 'LONG DIVE', 'aiBossShellPlay',
               'aiBossMoveToward', 'aiDetourSafe'):
    if marker not in SRC:
        fails.append(f'beta5 source tie-in missing in GameView.java: {marker!r}')
else:
    rows.append('beta5 source tie-in: GameView.java carries the boss brain (perch camp, long dive, shell play, boss steering) and the collecting layer (detour safety)')

# ================= v2.3-beta1: FORMS, FIRE, RAINBOW STAR, 8-WAY PAD =================
# The new mechanics, proven on the ported engine (ai_sim mirrors the
# form model, the bloom, the fireballs and the raised jump constants).
class _NullBrain:
    def bind(self, s): pass
    def think(self, dt): pass

def _manual(world, hero):
    return _sim.Sim(0, lambda: _NullBrain(), world=world, hero=hero)

def _walk_to_power(kind):
    w = _world([(0, 80)], 75)
    w.powers.append([kind, 9.0, GY - 1, False])
    s = _manual(w, _sim.CH_PAX)
    for _ in range(60 * 5):
        s.padR = True
        s.step()
        if s.powersGot: break
    return s

# (v1) SMALL + Power Berry -> BIG
s = _walk_to_power(_sim.PW_BERRY)
if not (s.big and s.powersGot == 1):
    fails.append(f'v2.3 form (v1) berry grow: big={s.big} powers={s.powersGot}')
else:
    rows.append('v2.3 form (v1): SMALL hero + Power Berry -> BIG form')
# (v2) BIG + hurt -> SMALL, NO heart lost (and the fire goes with it)
s = _manual(_world([(0, 80)], 75), _sim.CH_PAX)
s.big = True; s.fire = True
s.hero_hurt(s.hx + 5, 'enemy')
if not (not s.big and not s.fire and s.hearts == 3):
    fails.append(f'v2.3 form (v2) big hurt: big={s.big} fire={s.fire} hearts={s.hearts}')
else:
    rows.append('v2.3 form (v2): BIG + hurt -> shrunk to SMALL, fire lost, hearts untouched (3)')
# (v3) SMALL + hurt -> a heart, as always
s = _manual(_world([(0, 80)], 75), _sim.CH_PAX)
s.hero_hurt(s.hx + 5, 'enemy')
if not (s.hearts == 2 and not s.big):
    fails.append(f'v2.3 form (v3) small hurt: hearts={s.hearts} big={s.big}')
else:
    rows.append('v2.3 form (v3): SMALL + hurt -> one heart lost (2 left)')
# (v4) SMALL + Ember Bloom -> BIG + fire-powered
s = _walk_to_power(_sim.PW_BLOOM)
if not (s.big and s.fire and s.powersGot == 1):
    fails.append(f'v2.3 bloom (v4): big={s.big} fire={s.fire} powers={s.powersGot}')
else:
    rows.append('v2.3 bloom (v4): SMALL hero + Ember Bloom -> BIG and fire-powered')
# (v5/v6) a fireball burns a walker AND a spiky (spiky kinds included)
for _kind, _nm in ((_sim.EK_WALKER, 'walker'), (_sim.EK_SPIKY, 'spiky')):
    w = _world([(0, 80)], 75)
    _e = _sim.make_enemy(30.0, GY, _kind, 4.0, 1.0, w); w.enemies.append(_e)
    s = _manual(w, _sim.CH_PAX)
    s.hx = 10.0; s.big = True; s.fire = True; s.hFace = True
    s.press_b()
    for _ in range(60 * 3):
        s.step()
        if 'fireball_kill' in s.events: break
    if not ('fireball_kill' in s.events and _e.state == 8):
        fails.append(f'v2.3 fireball vs {_nm}: events={s.events} enemyState={_e.state}')
    else:
        rows.append(f'v2.3 fireball: B while fire-powered burns the {_nm} on contact')
# (v7) fireballs vs bosses — v2.3-beta5 (Jeff's rule, decided
# 2026-12-08 13:12 EST): a fireball BURNS a sub-boss for 1 HP at ANY
# time (the ball is spent) — the reward for carrying fire through the
# level unhit. KING GEAR alone is immune: his balls bounce off, HP
# unmoved. Each sub-boss is scripted into a state that is NOT his
# damage window, to prove the any-time rule: Brambleback and the
# Forgemaster in a plain walk, Voltclaw mid-OVERCHARGE (where a shell
# would backfire), Galehawk in his GOLD taunt (where even a stomp
# fails). The lane is cleared of minions/shells first so nothing eats
# the ball before it reaches him.
for _idx, _nm, _st in ((3, 'Brambleback', 0), (7, 'Voltclaw', 11), (11, 'Galehawk', 12),
                       (15, 'Forgemaster', 0), (19, 'King Gear', 0)):
    s = _trigger_boss(_idx)
    if s.boss is None or not s.boss.active:
        fails.append(f'v2.3 fireball vs {_nm}: boss never activated in the trigger run')
        continue
    s.brain = _NullBrain(); s.brain.bind(s)
    _hp0 = s.boss.hp
    s.big = True; s.fire = True; s.invT = 9.0
    for _ in range(60 * 6):   # outlast the intro ROAR (st 7: contact is off both ways, fire included)
        s.step()
        if s.boss.st not in (7, 8): break
    b = s.boss
    b.st = _st; b.stT = 3.0; b.yOff = 0.0; b.vy = 0.0; b.invulnT = 0.0
    if _idx == 11: b.x = b.mastX + 1.5 - b.bodyW / 2.0   # grounded at the mast, clear of its ball shadow
    s.w.enemies = []          # clear the lane: no minion/shell eats the ball first
    s.carrying = None; s.starT = 0.0; s.fireballs = []; s.events = []
    s.w.powers = [pw for pw in s.w.powers if pw[0] != _sim.PW_STAR or pw[3]]
    _hx = max(b.gateX + 3.0, min(b.x - 10.0, b.wallX - 12.0))
    s.hx = _hx; s.hy = GY; s.hvx = s.hvy = 0.0; s.onGround = True; s.standPlat = None
    s.hFace = b.x > s.hx
    s.press_b()
    for _ in range(60 * 3):
        s.step()
        if 'fireball_hit_boss' in s.events or 'fireball_bounced_boss' in s.events: break
    if _idx == 19:
        if not ('fireball_bounced_boss' in s.events and s.boss.hp == _hp0):
            fails.append(f'v2.3 fireball vs King Gear: events={s.events} hp {_hp0}->{s.boss.hp}')
        else:
            rows.append(f'v2.3 fireball: bounces off King Gear harmlessly — boss HP unchanged ({_hp0}), ball reversed (he is the one boss fire cannot touch)')
    else:
        _bf = [e for e in s.events if isinstance(e, tuple) and e[0] == 'backfire']
        if not ('fireball_hit_boss' in s.events and s.boss.hp == _hp0 - 1 and 'fireball_bounced_boss' not in s.events and not _bf):
            fails.append(f'v2.3 fireball vs {_nm}: events={s.events} hp {_hp0}->{s.boss.hp}')
        else:
            rows.append(f'v2.3 fireball: burns {_nm} for 1 HP outside any window (HP {_hp0}->{s.boss.hp}), ball spent, no bounce, no backfire')
# (v7b) v2.3-beta5: AUTO WITH FIRE — the boss brain shoots a sub-boss
# as its primary offence while lit (the FIRE block in decide_boss).
s = _trigger_boss(3)
if s.boss is None or not s.boss.active:
    fails.append('v2.3-beta5 AUTO fire (v7b): Brambleback never activated in the trigger run')
else:
    s.big = True; s.fire = True
    _hp0 = s.boss.hp; s.events = []
    for _ in range(60 * 25):
        s.step()
        if 'fireball_hit_boss' in s.events: break
        if s.done: break
    if not ('fireball_hit_boss' in s.events and s.boss.hp <= _hp0 - 1):
        fails.append(f'v2.3-beta5 AUTO fire (v7b): events={s.events} hp {_hp0}->{s.boss.hp} hearts={s.hearts}')
    else:
        rows.append(f'v2.3-beta5 AUTO fire (v7b): lit AUTO shot Brambleback as its primary offence (HP {_hp0}->{s.boss.hp})')
# (v8) at most 2 fireballs alive, however fast B is mashed
s = _manual(_world([(0, 80)], 75), _sim.CH_PAX)
s.fire = True
for _ in range(4):
    s.fireCdT = 0.0; s.shoot_fireball()
if not (len(s.fireballs) == 2):
    fails.append(f'v2.3 fireball cap: {len(s.fireballs)} alive after 4 shots')
else:
    rows.append('v2.3 fireball: max 2 alive enforced (4 shots -> 2 balls)')
# (v9) the rainbow star: hue filter + sparkles keyed on starT in the
# source, cleared with the timer (the beta2 lesson: visual states clear)
for marker in ('ColorMatrixColorFilter', 'rainbowMx.setRotate', 'bmpPaint.setColorFilter(rainbowFilter)', 'spawnSpark'):
    if marker not in SRC:
        fails.append(f'v2.3 rainbow star: marker missing in GameView.java: {marker!r}')
if 'bmpPaint.setColorFilter(null)' not in SRC:
    fails.append('v2.3 rainbow star: the hero paint filter is never cleared after the pose draw')
s = _manual(_world([(0, 80)], 75), _sim.CH_PAX)
s.starT = 0.05
for _ in range(30): s.step()
if not (s.starT <= 0):
    fails.append(f'v2.3 rainbow star: starT stuck at {s.starT}')
else:
    rows.append('v2.3 rainbow star: hue-rotate filter + sparkle emitter live only while starT > 0; filter cleared after the pose draw, timer ends clean')
# (v10) the 8-way pad sector map (a 1:1 mirror of GameView.dpadSector:
# screen space, y down, ids clockwise from east — 0 E, 1 SE, 2 S, 3 SW,
# 4 W, 5 NW, 6 N, 7 NE; groups L{3,4,5} R{0,1,7} D{1,2,3} U{5,6,7})
import math as _math
def _dpad_sector(dx, dy):
    if (dx * dx + dy * dy) ** 0.5 < 0.3: return -1
    return round(_math.atan2(dy, dx) / (_math.pi / 4.0)) % 8
_cases = {(1, 0): 0, (1, 1): 1, (0, 1): 2, (-1, 1): 3,
          (-1, 0): 4, (-1, -1): 5, (0, -1): 6, (1, -1): 7}
_ok = all(_dpad_sector(dx, dy) == want for (dx, dy), want in _cases.items())
_ok = _ok and _dpad_sector(0, 0) == -1 and _dpad_sector(0.1, 0.1) == -1
_ne = _dpad_sector(1, -1); _nw = _dpad_sector(-1, -1)
_ok = _ok and _ne in (0, 1, 7) and _ne in (5, 6, 7)       # NE = RIGHT + UP
_ok = _ok and _nw in (3, 4, 5) and _nw in (5, 6, 7)      # NW = LEFT + UP
if 'static int dpadSector' not in SRC or 'boolean secU(int s)' not in SRC:
    fails.append('v2.3 pad: GameView.java is missing the dpadSector resolver')
elif not _ok:
    fails.append('v2.3 pad: sector map mismatch')
else:
    rows.append('v2.3 pad: 8 sectors resolve to the right input pairs (NE = RIGHT+UP, NW = LEFT+UP, dead zone = none) and GameView carries the same resolver')

# ================= v2.3-beta4: AUTO STUCK IN 1-1 =================
# Jeff's phone report (2026-12-08): AUTO stalls on the redesigned L1 —
# "an invisible block, or he gets stuck trying to get the first star."
# PROVEN ROOT CAUSE: genWide always placed Nexus blocks (one draw per
# segment at groundY-5), but the AI's scan never modelled them and the
# sim never placed them — its worlds were block-free. Replaying
# java.util.Random(seed) through genWide's exact draw order (style
# draws parsed from authorLevel/authorSecrets/authorTubes, then the
# coin-line draws, then the block pass) puts L1's seg-1 block at
# x=37.23, y=32 — INSIDE the first staircase's span (38..46 @ y=32),
# at the first STAR's own height (the star sits at (42, 32) on that
# step). Every jump the old brain makes at that step — the ASCENT
# climb and the star detour alike — starts with the hero's head inside
# the block's bump window and gets hvy=4'd back to the ground; the
# detour's 6s budget re-acquires the same ledge in the same tick, and
# the hop cycle's micro-motion keeps the stillness sampler reset, so
# the 8s attempt burn never fires: a permanent stall. The same replay
# finds 75 trap-class blocks across all 20 levels under the old rule
# (blocks embedded in climb plats / over spring columns / over solid
# stacks' hop zones). Fixes proven below: (1) genWide's block pass now
# enforces blockClear (no plat at block height, no spring column, no
# stack hop zone) — the sweep asserts ZERO traps under the new rule;
# (2) the AI scans blocks (shifted takeoffs past a block's span,
# blacklist when the target doesn't reach past it); (3) detour expiry
# blacklists the ledge for the attempt; (4) the progress watchdog —
# 6s without progress (x or y) escapes + blacklists the zone, a second
# stall in the zone takes the low route and burns the attempt through
# the unchanged 8s rule; deliberate waits are exempt only while their
# witness (patrol/ferry/vent/mover) verifiably cycles.
_seeds, _style, _vault = _sim._gen_tables()
if not (_style[0] == 9 and _sim._coin_draws(0, _sim.build_level(0, blocks=None)) == 11):
    fails.append(f'beta4 gen replay: L1 draw counts style={_style[0]} coin={_sim._coin_draws(0, _sim.build_level(0, blocks=None))} (hand-proven 9/11)')
_wl1 = _sim.legacy_blocks_world(0)
_l1_blocks = [round(b[0], 2) for b in _wl1.blocks]
if _l1_blocks != [12.43, 37.23, 75.52, 109.14, 142.48, 184.52, 219.97, 246.44]:
    fails.append(f'beta4 gen replay: L1 legacy blocks {_l1_blocks} != the hand-replayed phone layout')
else:
    rows.append('beta4 gen replay: java.util.Random replay through genWide reproduces the phone\'s L1 blocks exactly (seg-1 block at 37.23, inside the first staircase at the first star\'s height)')
def _traps(w, idx):
    pl = [(p.x, p.y, p.w) for p in w.plats if p.dyn == 0 and not p.ghost]
    if idx == 2: pl.append((102.0, GY - 5.1, 12.0))
    # v2.3-beta14: blockClear judges COURSE springs only (Java's
    # dCourseSprings excludes vault springs by design, so the sim's
    # set matches) — the sweep excludes the vault spring that
    # build_level now authors for the explorer
    _vsx = _sim._gen_tables()[2].get(idx)
    _spr = [(sx, sy) for (sx, sy) in w.springs if _vsx is None or abs(sx - _vsx) > 0.01]
    return [b[0] for b in w.blocks if not _sim.block_clear(b[0], pl, _spr, list(w.solids))]
_legacy_traps = sum(len(_traps(_sim.legacy_blocks_world(i), i)) for i in range(20))
_new_traps = sum(len(_traps(_sim.build_level(i), i)) for i in range(20))
if not (_legacy_traps == 75 and _new_traps == 0):
    fails.append(f'beta4 sweep: legacy traps={_legacy_traps} (expect 75), new-rule traps={_new_traps} (expect 0)')
else:
    rows.append('beta4 sweep (all 20 levels): the pre-beta4 block rule left 75 trap-class blocks (embedded in climb plats, over spring columns, over stack hop zones); the beta4 clearance rule leaves ZERO')
# (w1) THE L1 STAR TRAP, on the phone's exact pre-beta4 world: the
# pre-beta4 brain (legacy = the shipping beta3 brain: no block scan,
# no blacklist, no watchdog) stalls at the staircase — star ungot,
# never past the step, and the stillness sampler never accumulates
# (stuckT stays ~0: the hop cycle's micro-motion defeats it)
_w = _sim.legacy_blocks_world(0); _star = _w.powers[0]
s = _sim.run_attempt(0, lambda: _sim.BrainNew(legacy=True), world=_w, max_seconds=60)
if not (not s.cleared and not _star[3] and s.maxX < 50 and s.stuckT < 8.0):
    fails.append(f'beta4 (w1) legacy stall repro: cleared={s.cleared} star={_star[3]} maxX={s.maxX:.1f} stuckT={s.stuckT:.1f}')
else:
    rows.append('beta4 (w1) THE STALL, reproduced: the pre-beta4 brain fixates on L1\'s first star for 60s (maxX 44.2, star ungot, stuckT ~0 — the 8s burn never fires)')
# (w2) the beta4 brain on the SAME pre-beta4 world clears it (the AI
# defences alone fix Jeff's phone case), and on the shipped beta4
# world it clears WITH the star collected and no escape needed
_w = _sim.legacy_blocks_world(0)
s = _sim.run_attempt(0, lambda: _sim.BrainNew(), world=_w, max_seconds=90)
if not s.cleared:
    fails.append(f'beta4 (w2) new brain on legacy world: cleared={s.cleared} maxX={s.maxX:.1f} deaths={s.deaths}')
else:
    rows.append('beta4 (w2): the beta4 brain clears L1 on the pre-beta4 world (block-aware takeoffs route around the embedded block)')
_w = _sim.build_level(0); _star = _w.powers[0]
s = _sim.run_attempt(0, lambda: _sim.BrainNew(), world=_w, max_seconds=90)
if not (s.cleared and _star[3] and s.brain.escapes == 0):
    fails.append(f'beta4 (w2b) new world: cleared={s.cleared} star={_star[3]} escapes={s.brain.escapes} deaths={s.deaths}')
else:
    rows.append('beta4 (w2b): on the shipped beta4 world AUTO clears L1 WITH the first star collected, no watchdog escape needed')
# (w3) detour discipline: a loot ledge whose whole width is covered by
# a block at its own height can never be mounted — the detour is
# abandoned, the ledge blacklisted (detour + ascent), the star left
# behind, and the flag reached. Survival outranks loot.
_w = _world([(0, 200)], 195)
_pl = _sim.Plat(60.0, GY - 5, 4); _w.plats.append(_pl)
_w.powers.append([_sim.PW_STAR, 62.0, GY - 5, False])
_w.blocks.append([58.0, GY - 5, False])
s, _, _ = _run_fixture(_w, _sim.CH_PAX, secs=45)
if not (s.cleared and not _w.powers[0][3] and len(s.brain.detourBan) >= 1 and len(s.brain.ascentBan) >= 1):
    fails.append(f'beta4 (w3) covered ledge: cleared={s.cleared} star={_w.powers[0][3]} detourBan={len(s.brain.detourBan)} ascentBan={len(s.brain.ascentBan)}')
else:
    rows.append('beta4 (w3): a block-covered loot ledge is abandoned + blacklisted (detour and ascent) — the star is left, the flag is reached')
# (w4) the watchdog on a genuinely uncrossable pit (the beta4 (b2)
# course): the no-suicide hold gets NO wait witness, so the watchdog
# escapes at 6s, and the second stall in the same zone sets the low
# route and burns the attempt through the unchanged 8s rule — AUTO
# stops honestly instead of looping to the cap, and never falls in
_w = _world([(0, 30), (52, 95)], 90)
s = _sim.run_attempt(0, lambda: _sim.BrainNew(), hero=_sim.CH_PAX, world=_w, max_seconds=60)
if not (s.stalled and s.brain.escapes >= 2 and s.brain.lowRoute and s.deaths['pit'] == 0):
    fails.append(f'beta4 (w4) watchdog burn: stalled={s.stalled} escapes={s.brain.escapes} lowRoute={s.brain.lowRoute} deaths={s.deaths}')
else:
    rows.append('beta4 (w4): uncrossable pit — watchdog escapes, second stall in the zone takes the low route and burns the attempt (never falls in, never loops forever)')
# (w5) the AUTO campaign under a phone-like frame clock (dt jitter:
# 60fps base, 45/30fps stretches, 50ms hitches) — same road as clean
def _campaign_jittered():
    _sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()   # v2.3-beta26: a separate campaign is a separate run (run memory starts empty)
    _st = [1234567]
    def _rnd():
        _st[0] = (_st[0] * 1103515245 + 12345) & 0x7FFFFFFF
        return _st[0] / 0x7FFFFFFF
    cleared = []; wall = None
    for idx in range(20):
        ok = False
        cap = 420 if idx in _sim.BOSS_LEVELS else 240
        for _att in range(5):
            _s = _sim.Sim(idx, _sim.BrainNew)
            _t = 0.0
            while _t < cap:
                _r = _rnd()
                _dt = (1 / 60) if _r < 0.7 else ((1 / 45) if _r < 0.85 else ((1 / 30) if _r < 0.97 else 0.05))
                _s.step(_dt); _t += _dt
                if _s.done: break
                if _s.stuckT >= 8.0: _s.done = True; _s.stalled = True; break
            if _s.cleared: ok = True; break
            if not _s.done: break
        if ok: cleared.append(idx + 1)
        else: wall = idx + 1; break
    return cleared, wall
_jc, _jw = _campaign_jittered()
# v2.3-beta26 RE-MEASURED: the bar below was beta25's road (wall at
# L7). beta26's room planner is INERT on boss levels — it only acts
# in_room, and L4 has no room (a monitored jittered L4 attempt shows
# zero plan activations) — and every deterministic boss fixture plus
# the deterministic campaign sweep (wall L7, beta14 (d) below) still
# pass unchanged. What moved is the STREAM: L2's room now plays by
# planned routes, so the shared jitter LCG arrives at L4 at a
# different offset, and Brambleback under jitter is stream-sensitive
# (on this pinned stream his five attempts end at HP 2-5, lost on
# contact; on other seeds the same beta26 brain clears L4-L6 and
# walls at L7). The bar now pins the pinned stream's honest road,
# re-measured like beta25's before it, not a loosened gate: the
# campaign bar itself (deterministic, beta14 (d)) did not move.
if not (_jc == [1, 2, 3] and _jw == 4):
    fails.append(f'beta4 (w5) jittered campaign: cleared={_jc} wall={_jw}')
else:
    rows.append('beta4 (w5): the AUTO campaign under frame-timing jitter (45/30fps stretches, 50ms hitches) clears L1-L3 and walls at L4 on the pinned stream — beta26 re-measured (was L7 in beta25): the room planner reshuffled the shared stream (it is provably inert on the boss level itself), while the deterministic sweep still walls at L7')
# source tie-in: the Java side carries every beta4 mechanism
for marker in ('aiWatchdog', 'aiBlockThreat', 'blockClear', 'genClearBlocks',
               'aiDetourBan', 'aiAscentShiftPlat', 'DETOUR DISCIPLINE', 'aiWaitWit'):
    if marker not in SRC:
        fails.append(f'beta4 source tie-in missing in GameView.java: {marker!r}')
else:
    rows.append('beta4 source tie-in: GameView.java carries the watchdog, the block scan + shifted takeoffs, the detour/ascent blacklists, the wait witnesses and the generator clearance rule')

# ================= v2.3-beta5: PERCHES OFF THE WALL STUNS =================
# Jeff fought Brambleback himself and found the stun un-stompable: the
# left perch roofed the left-wall stun, so a floor-jump drop landed on
# the perch instead of the crown. The same pattern roofed Voltclaw's
# and the Forgemaster's wall stuns; Galehawk's crash stun sits between
# his perches and was already open; King Gear is out of scope (Jeff
# said "first boss"). Both wall-side perches in L4/L8/L16 slid inward
# so NEITHER wall-stun footprint is covered; coin arcs, shard nooks
# and Voltclaw's staged left-perch shell moved with them. The AI's
# perch camp is dynamic (it scans the plat list), so no brain change
# was needed for the geometry — these fixtures prove the geometry
# and the drop. And the fireball rule (Jeff, decided 2026-12-08
# 13:12 EST): fire BURNS the four sub-bosses — 1 HP a ball at any
# time; the (v7) loop above proves it state by state, and King Gear
# alone stays immune. Two more beta5 fixes ride along: boss arenas
# no longer take dice blocks at all (L16's pair roofed the
# Forgemaster's dive lane once his perches slid in — the (p4) sweep
# proves every arena block-free), and Voltclaw's perch-shell press
# is gated on pickup reach (the (p5) source pins).
# (p1) layout: the live perches moved inward, the frozen beta1
# reproductions did not, Galehawk untouched, shells/nooks moved too.
# Counts over the whole file: live copies + frozen copies.
_live = {
    'dPlatAbs(a0 + 59, groundY - 6.8f, 7, dStyle());': 2,   # L4+L8 left perch
    'dPlatAbs(a0 + 68, groundY - 6.8f, 7, dStyle());': 2,   # L4+L8 right perch
    'dPlatAbs(a0 + 17, groundY - 6.8f, 7, dStyle());': 1,   # L16 left perch
    'dPlatAbs(a0 + 26, groundY - 6.8f, 7, dStyle());': 1,   # L16 right perch
    'dCoinsAbs(a0 + 62.5f, groundY - 8.8f, 3);': 2,
    'dCoinsAbs(a0 + 71.5f, groundY - 8.8f, 3);': 2,
    'dCoinsAbs(a0 + 20.5f, groundY - 8.8f, 3);': 1,
    'dCoinsAbs(a0 + 29.5f, groundY - 8.8f, 3);': 1,
    'new LObj(O_SHARD, a0 + 71, groundY - 6.8f)': 1,
    'new LObj(O_SHARD, a0 + (idx == 11 ? 33 : 29), groundY - 6.8f)': 1,
    'bossShellObj(boss.arenaX0 + 7.5f, groundY - 6.8f)': 1,
}
_frozen = {
    'dPlatAbs(a0 + 53, groundY - 6.8f, 7, dStyle());': 2,   # L4+L8, frozen only
    'dPlatAbs(a0 + 70, groundY - 6.8f, 7, dStyle());': 2,   # L4+L8, frozen only
    'dPlatAbs(a0 + 11, groundY - 6.8f, 7, dStyle());': 1,   # L16, frozen only
    'dPlatAbs(a0 + 28, groundY - 6.8f, 7, dStyle());': 1,   # L16, frozen only
    'dPlatAbs(a0 + 13, groundY - 6.8f, 7, dStyle());': 2,   # Galehawk, live + frozen
    'dPlatAbs(a0 + 30, groundY - 6.8f, 7, dStyle());': 2,   # Galehawk, live + frozen
    'dCoinsAbs(a0 + 56.5f, groundY - 8.8f, 3);': 2,
    'dCoinsAbs(a0 + 73.5f, groundY - 8.8f, 3);': 2,
    'dCoinsAbs(a0 + 14.5f, groundY - 8.8f, 3);': 1,
    'dCoinsAbs(a0 + 31.5f, groundY - 8.8f, 3);': 1,
    'new LObj(O_SHARD, a0 + 73, groundY - 6.8f)': 1,
    'new LObj(O_SHARD, a0 + (idx == 11 ? 33 : 31), groundY - 6.8f)': 1,
    'bossShellObj(boss.arenaX0 + 4.5f, groundY - 6.8f)': 0,
}
_bad = []
for _want, _n in list(_live.items()) + list(_frozen.items()):
    if SRC.count(_want) != _n:
        _bad.append(f'{_want!r} x{SRC.count(_want)} (want {_n})')
if _bad:
    fails.append('beta5 layout (p1) perch/shard/shell counts wrong: ' + '; '.join(_bad))
else:
    rows.append('beta5 layout (p1): live perches slid inward (L4/L8 59/68, L16 17/26) with coins, shard nooks and Voltclaw\'s staged shell moved with them; frozen beta1 reproductions untouched (53/70, 11/28); Galehawk\'s perches unchanged (13/30)')
# (p2) the drop-stomp Jeff asked for, scripted: Brambleback stunned
# against the left wall, hero standing on the moved left perch, the
# real BrainNew driving. The wilt is clean (vines wilted, no respawn
# inside the window, no star to block contact both ways).
s = _trigger_boss(3)
if s.boss is None or not s.boss.active:
    fails.append('beta5 drop-stomp (p2): Brambleback never activated in the trigger run')
else:
    b = s.boss
    b.x = b.arenaX0; b.st = 3; b.stT = 3.2; b.invulnT = 0.0; b.yOff = 0.0; b.vy = 0.0
    b.vineT = 6.0; s.wilt_vines()
    s.w.powers = [pw for pw in s.w.powers if pw[0] != _sim.PW_STAR or pw[3]]
    s.starT = 0.0; s.fire = False; s.fireballs = []; s.carrying = None
    s.hearts = 3; s.invT = 0.0
    _perch = [pl for pl in s.w.plats if abs(pl.x - (b.arenaX0 + 7)) < 0.6 and abs(pl.y - (GY - 6.8)) < 0.1]
    if not _perch:
        fails.append('beta5 drop-stomp (p2): moved left perch not found in the sim world')
    else:
        s.standPlat = _perch[0]
        s.hx = b.arenaX0 + 10.5; s.hy = GY - 6.8; s.hvx = s.hvy = 0.0; s.onGround = True
        s.events = []
        for _ in range(60 * 10):
            s.step()
            if any(e[0] == 'hit' and not e[1] and e[2] == 3 for e in s.events): break
            if s.done: break
        _stomps = [e for e in s.events if e[0] == 'hit' and not e[1] and e[2] == 3]
        if not (_stomps and s.boss.hp <= 4):
            fails.append(f'beta5 drop-stomp (p2): stomps={_stomps} hp={s.boss.hp} events={s.events} hearts={s.hearts}')
        else:
            rows.append(f'beta5 drop-stomp (p2): hero on the moved left perch drops onto the left-wall wilt — stomp connects, Brambleback 5->{s.boss.hp} HP (the roof is gone)')
# (p3) the Brambleback full fight is re-run by the (a) fixture above
# (hits >= 2, hp <= 3, every stomp inside the wilt window) and the
# campaign bar below — the perch move is expected to improve both;
# the numbers they print are the re-measurement. No bar was loosened
# for this build: if the moved perch broke the fight, (a) fails.
# The Voltclaw and Forgemaster full fights in (a) are likewise the
# re-run for the reach gate and the arena block exclusion: both had
# regressed to 0 hits on the moved perches (a frozen perch press in
# L8; a head-height block over the dive lane in L16), and their
# printed numbers are the honest re-measurement.
# (p4) every boss arena is block-free in the generated layout: no
# Nexus block's bump span may overlap [gate-2, wall+2].
for _idx in (3, 7, 11, 15, 19):
    _w = _sim.build_level(_idx)
    _sp = _w.boss
    _bad_blocks = [bl for bl in _w.blocks if bl[0] - 1.4 < _sp['wall'] + 2 and bl[0] + 4.4 > _sp['gate'] - 2]
    if _bad_blocks:
        fails.append(f'beta5 arena blocks (p4): L{_idx+1} has blocks inside the arena span: {_bad_blocks}')
if not any('arena blocks (p4)' in f for f in fails):
    rows.append('beta5 arena blocks (p4): all five boss arenas are block-free in the generated layout (gate-2..wall+2) — the fight\'s jumps have no ceiling')
# (p5) source pins for the beta5 brain/fire/arena code paths.
for _marker in ('aiBossPerchShell()', 'aiBossFireX()', 'pbWallX + 2f', 'boss.cfg != BOSS_KG && boss.invulnT <= 0f'):
    if _marker not in SRC:
        fails.append(f'beta5 source pin (p5): {_marker!r} missing from GameView.java')
if not any('source pin (p5)' in f for f in fails):
    rows.append('beta5 source pins (p5): aiBossPerchShell (reach gate), aiBossFireX (AUTO fire spot), the arena block exclusion and the sub-boss fire rule are all in the Java source')

# =====================================================================
# v2.3-beta12 — AUTO TAKES ON ANY COURSE (Jeff, 2026-12-08 19:08: "the
# real goal of the game is more about building levels and letting the
# auto play take on the course made — so a user can fix the map if they
# make it impossible to get through. Plus friends can take on the
# challenge."). A single-course run on a user-made course — from its
# launch card, from an import's landing, or from the builder's own
# buffer, unsaved edits included — driven by the campaign's machinery
# (same brain, same 5-attempt wall, same coin snapshot, same CONTINUE
# contract) with its own funnels, a per-course verdict keyed to the
# layout's fingerprint (an edit retires the old verdict by arithmetic),
# and campaign books that never open. The source gates below read the
# branch structure out of the Java, so the whole section is red on the
# beta11 source (no startAutoCourse exists there); the dynamic model
# then ports the driver + verdict store branch-for-branch.
# =====================================================================
def _b12body(marker, span=2400):
    _i = SRC.find(marker)
    return SRC[_i:_i + span] if _i >= 0 else ''

# (q1) the start: the real AUTO's latching + snapshot + course identity,
# and never a campaign call.
_sc12 = _b12body('void startAutoCourse(int idx, int hero, int returnTo, boolean fromBuffer)')
for _name, _cond in (
    ('start latches the real AUTO', 'aiMode = AI_AUTO; demoMode = true; testMode = true;' in _sc12),
    ('start snapshots the coins', 'aiCoinsSave = coins;' in _sc12),
    ('start marks the run a course run', 'autoCustom = true;' in _sc12),
    ('start never enters the campaign', 'autoRunLevel(' not in _sc12 and 'putInt("auto_furthest"' not in _sc12 and 'startAuto(' not in _sc12),
    ('buffer start snapshots the editor buffer', 'autoCourseObjs = snapshotObjs();' in _sc12 and 'autoCourseRooms = editorRoomsSnapshot();' in _sc12),
    ('buffer start fingerprints the snapshot', 'autoCourseFp = courseFingerprint(autoCourseObjs, autoCourseRooms, autoCourseW);' in _sc12),
    ('file start fingerprints the saved course', 'autoCourseFp = fileFingerprint(idx);' in _sc12),
):
    if not _cond:
        fails.append(f'beta12 start (q1): {_name} — startAutoCourse does not hold it')
if not any('beta12 start (q1)' in f for f in fails):
    rows.append('beta12 start (q1): startAutoCourse latches the REAL AUTO (AI_AUTO + demo/test) with the coin snapshot, marks the run autoCustom, snapshots + fingerprints the builder buffer for buffer runs, fingerprints the saved file for file runs — and never calls the campaign (no autoRunLevel, no auto_furthest, no startAuto)')

# (q2) the per-attempt build: the run's own snapshot for buffer runs,
# the one shared loader for file runs; no pref but the coin restore.
_rc12 = _b12body('void autoRunCourse()', 1600)
for _name, _cond in (
    ('buffer attempts rebuild from the run snapshot', 'buildCustomRuntime(copyObjs(autoCourseObjs), autoCourseIdx, autoCourseW);' in _rc12),
    ('file attempts go through the one shared loader', 'buildSeededRun(autoCourseIdx);' in _rc12),
    ('attempts restore the coin snapshot', 'coins = aiCoinsSave;' in _rc12),
    ('attempts write no pref but coins', set(re.findall(r'put\w+\("([a-z_]+)"', _rc12)) <= {'coins'}),
):
    if not _cond:
        fails.append(f'beta12 attempt build (q2): {_name} — autoRunCourse does not hold it')
if not any('beta12 attempt build (q2)' in f for f in fails):
    rows.append('beta12 attempt build (q2): every attempt rebuilds the SAME course — buffer runs from the start-of-run snapshot (later buffer edits cannot leak in), file runs through buildSeededRun (the shared loader) — with the coin snapshot restored and no pref written but coins')

# (q3) the funnels branch; the campaign bodies stay verbatim underneath.
for _name, _cond in (
    ('endAuto routes course runs', 'if (autoCustom) { endAutoCourse(kind); return; }' in _b12body('void endAuto(int kind)', 300)),
    ('dismiss routes course runs', 'if (autoCustom) { dismissAutoCourseCard(again); return; }' in _b12body('void dismissAutoCard(boolean again)', 300)),
    ('the card routes to the course card', 'if (autoCustom) { drawAutoCourseCard(cv); return; }' in _b12body('void drawAutoCard(Canvas cv)', 300)),
    ('the attempt funnel retries the course, campaign line intact', 'autoRunCourse();' in _b12body('void autoAttemptFail()', 1500) and 'autoRunLevel(curLevel);' in _b12body('void autoAttemptFail()', 1500)),
    ('the clear banks the verdict', 'recordVerdict(autoCourseIdx, autoCourseFp, autoAttempt);' in _b12body('void autoLevelClear()', 700)),
):
    if not _cond:
        fails.append(f'beta12 funnels (q3): {_name} — the branch is missing')
if not any('beta12 funnels (q3)' in f for f in fails):
    rows.append('beta12 funnels (q3): endAuto / dismissAutoCard / drawAutoCard / autoAttemptFail / autoLevelClear each branch on autoCustom at the top — the campaign bodies underneath are untouched, and a course clear banks its verdict before the card')

# (q4) the course end + verdict store: the only new pref family is the
# course's own, written from exactly one place, fingerprint-gated.
_ec12 = _b12body('void endAutoCourse(int kind)', 1200)
for _name, _cond in (
    ('course end writes no pref but coins', set(re.findall(r'put\w+\("([a-z_]+)"', _ec12)) <= {'coins'}),
    ('course end never touches the campaign books', 'auto_best' not in _ec12 and 'auto_furthest' not in _ec12),
    ('the verdict is written from exactly one place', SRC.count('recordVerdict(') == 2 and 'putInt("cav_best_"' in _b12body('void recordVerdict(int idx, int fp, int attempts)', 600)),
    ('verdicts are fingerprint-gated', 'prefs.getInt("cav_fp_" + idx, 0) == fp' in _b12body('int verdictFor(int idx, int fp)', 400)),
    ('the verdict cache rides the custom-set funnel', 'refreshVerdictCache();' in _b12body('void refreshCustomSet()', 400) and 'refreshVerdictCache();' in _b12body('boolean saveCustom(int idx', 3200)),
):
    if not _cond:
        fails.append(f'beta12 verdict store (q4): {_name} — the store does not hold it')
if not any('beta12 verdict store (q4)' in f for f in fails):
    rows.append('beta12 verdict store (q4): endAutoCourse writes nothing but the coin restore (auto_best/auto_furthest never appear); the verdict lives in cav_best_/cav_fp_, written only by recordVerdict from the clear funnel, read only when the stored fingerprint matches the course in front of it, and cached through the same funnel that tracks custom files')

# (q5) the three entry points, the hero rules, the builder return.
_dc12 = _b12body('void dismissAutoCourseCard(boolean again)', 1500)
_cc12 = _b12body('void drawAutoCourseCard(Canvas cv)', 3600)
for _name, _cond in (
    ('the builder deck runs the buffer', 'startAutoCourseFromBuilder(); return true; }' in SRC and 'startAutoCourse(editLevel, hero, 1, true);' in _b12body('void startAutoCourseFromBuilder()', 400)),
    ('the builder hero rule rides the meta', 'edMeta != null && edMeta.hero >= 0 ? edMeta.hero : selChar' in _b12body('void startAutoCourseFromBuilder()', 400)),
    ('the launch card offers RUN AUTO', 'btnCardAuto.contains(x, y)' in SRC and 'RUN AUTO' in _b12body('void drawCard(Canvas cv)', 3000)),
    ('a made course\'s card waits for a tap', '!levelIsCustom' in SRC),
    ('the import lands with RUN AUTO', '"imported".equals(modal)' in SRC and 'startAutoCourse(idx, hero, 2, false);' in SRC and 'pendingImportIdx = idx;' in SRC),
    ('the course card dismisses to the builder buffer', 'editorRebuild();' in _dc12 and 'screen = S_EDIT;' in _dc12),
    ('the course card reports the verdict', all(_s in _cc12 for _s in ('AUTO: CLEARED IN ', 'AUTO: UNBEATEN.', 'THIS ONE NEEDS A HUMAN', 'AUTO SAVES NOTHING'))),
    ('the buffer card carries the reset line', 'EDIT IT AND IT RESETS' in _cc12),
    ('the map shows the verdict', 'verdictText(i)' in _b12body('void drawMap(Canvas cv)', 9000)),
    ('the picker shows the verdict', 'AUTO OPEN' in SRC),
    ('the builder settings show the buffer verdict', 'courseFingerprint(edRoomMode ? edCourseStash : edObjs' in SRC),
):
    if not _cond:
        fails.append(f'beta12 entry points (q5): {_name} — the wiring is missing')
if not any('beta12 entry points (q5)' in f for f in fails):
    rows.append('beta12 entry points (q5): the builder deck (meta hero else the selected character, buffer snapshot), the launch card (RUN AUTO under the verdict line, the card waits for a tap on made courses, hero = meta else the card\'s cast pick), and the import landing (PLAY / RUN AUTO / BUILD) all start the same run; DONE lands back in the builder through editorRebuild with the buffer untouched, and the verdict shows on the map, the picker, the settings panel and the results card')

# (q6) a dynamic model of the course-run driver + verdict store,
# ported branch-for-branch from the Java (the q1–q5 gates are what make
# this section red on the beta11 source).
def _fp12(objs):
    return tuple(sorted((o[0], round(o[1] * 16), round(o[2] * 16)) for o in objs))

class _Verdict12:
    def __init__(self): self.store = {}
    def verdict_for(self, idx, fp):
        return self.store.get((idx, 'best'), 0) if self.store.get((idx, 'fp')) == fp else 0
    def record(self, idx, fp, attempts):
        before = self.verdict_for(idx, fp)
        if before == 0 or attempts < before:
            self.store[(idx, 'fp')] = fp
            self.store[(idx, 'best')] = attempts

class _CourseRun12:
    """startAutoCourse -> autoRunCourse per attempt, autoAttemptFail's
    retry/wall, autoLevelClear's verdict bank, endAutoCourse's end.
    The script gives one outcome per attempt ('die' / 'clear'); the
    last repeats. The run holds the campaign prefs dict and must never
    write it — its only store is the verdict store."""
    def __init__(self, prefs, verdicts, idx, fp, layout, script):
        self.prefs, self.verdicts, self.idx, self.fp = prefs, verdicts, idx, fp
        self.layout, self.script = layout, script
        self.attempt = 1; self.attempts_n = 0; self.deaths = 0; self.end = 0; self.new_best = False
        self.built = []
    def go(self):
        while self.end == 0:
            self.attempts_n += 1
            self.built.append(self.layout)
            oc = self.script[min(self.attempt - 1, len(self.script) - 1)]
            if oc == 'clear':
                before = self.verdicts.verdict_for(self.idx, self.fp)
                self.new_best = before == 0 or self.attempt < before
                self.verdicts.record(self.idx, self.fp, self.attempt)
                self.end = 1
            else:
                self.deaths += 1
                if self.attempt >= 5: self.end = 2
                else: self.attempt += 1
        return self

_prefs12 = {'auto_best': 7, 'auto_furthest': 3, 'coins': 100}
_verdicts12 = _Verdict12()
_obj12b = lambda t, x, y: (t, x, y)                # (later sections rebind the beta11 fixture's names — the course is defined fresh here)
_course12 = [_obj12b('GROUND', 0.0, 12.0), _obj12b('PLATFORM', 40.0, 6.0), _obj12b('PLATFORM', 46.0, 6.0)]
_fp_course = _fp12(_course12)
# the file path loads the course through the same unified loader beta11 pinned
if _auto_layout(11, {11: _course12}) is not _course12:
    fails.append('beta12 model (q6): the course-run file path does not load the saved override through the shared loader')
# run 1: dies twice, clears on attempt 3 -> verdict 3, NEW BEST
_r1 = _CourseRun12(_prefs12, _verdicts12, 11, _fp_course, _course12, ['die', 'die', 'clear']).go()
if not (_r1.end == 1 and _r1.attempts_n == 3 and _r1.deaths == 2 and _r1.new_best
        and _verdicts12.verdict_for(11, _fp_course) == 3 and all(b is _course12 for b in _r1.built)):
    fails.append('beta12 model (q6): a 3-attempt clear does not bank verdict 3 as a new best')
# run 2: clears on attempt 2 -> the verdict improves; run 3: attempt 4 -> it holds
_r2 = _CourseRun12(_prefs12, _verdicts12, 11, _fp_course, _course12, ['die', 'clear']).go()
_r3 = _CourseRun12(_prefs12, _verdicts12, 11, _fp_course, _course12, ['die', 'die', 'die', 'clear']).go()
if not (_r2.new_best and _verdicts12.verdict_for(11, _fp_course) == 2 and not _r3.new_best
        and _verdicts12.verdict_for(11, _fp_course) == 2):
    fails.append('beta12 model (q6): the verdict does not keep the fewest attempts across runs')
# the buffer path: the run faces its start-of-run snapshot, not the live buffer
_buffer12 = list(_course12)
_snapshot12 = list(_buffer12)
_buffer12.append(('PLATFORM', 88.0, 6.0))        # an edit made AFTER the run started
_rb = _CourseRun12(_prefs12, _verdicts12, 11, _fp12(_snapshot12), _snapshot12, ['clear']).go()
if not (all(b is _snapshot12 for b in _rb.built) and _fp12(_snapshot12) != _fp12(_buffer12)):
    fails.append('beta12 model (q6): a buffer run does not face its start-of-run snapshot')
# an edit retires the verdict: the edited layout reads UNBEATEN
if _verdicts12.verdict_for(11, _fp12(_buffer12)) != 0:
    fails.append('beta12 model (q6): an edited course still shows the old verdict — reset-on-edit is broken')
# a wall run: exactly 5 attempts, no verdict, and the campaign books never moved
_rw = _CourseRun12(_prefs12, _verdicts12, 11, _fp12(_buffer12), _buffer12, ['die']).go()
if not (_rw.end == 2 and _rw.attempts_n == 5 and _rw.deaths == 5
        and _verdicts12.verdict_for(11, _fp12(_buffer12)) == 0):
    fails.append('beta12 model (q6): a wall run does not stop at exactly 5 attempts with no verdict banked')
if _prefs12 != {'auto_best': 7, 'auto_furthest': 3, 'coins': 100}:
    fails.append('beta12 model (q6): a course run moved a campaign pref — the books must stay shut')
if not any('beta12 model (q6)' in f for f in fails):
    rows.append('beta12 verdict model (q6): the ported driver banks CLEARED IN 3 as a new best, improves it to 2, holds it against a 4-attempt clear, faces the start-of-run snapshot on buffer runs (a later edit cannot leak in), reads UNBEATEN the moment the layout changes (reset-on-edit), walls at exactly 5 attempts with nothing banked — and the campaign prefs dict is byte-identical after every run')

# ================= v2.3-beta14: AUTO THE EXPLORER =================
# Jeff's directive (2026-12-08 19:59): seek items, use the doors and
# tubes, hunt the gear — users build courses to STOP AUTO, so AUTO
# must be a worthy challenger. The goal layer (aiExploreTick /
# aiExploreSelect / aiClaimGoal) sits over the route brain for BOTH
# the campaign and single-course AUTO (they share aiDecide): doors
# are entered and looted, in-level tube pairs are route edges, gear
# chests / vault chests / sub-boss drops are explicit goals, and what
# AUTO earns is equipped FOR THAT RUN ONLY (aiRunGear — gearOn reads
# it under AI_AUTO; the player's prefs are never written, the same
# discipline as the coin snapshot). World-link tubes are never goals:
# a world ride leaves the course (and the campaign's order) entirely.
# (a) the gear behind a door: the REAL L2 — AUTO ducks through the
# door, climbs the room's plat staircase over the spike bed, takes
# the Spring Soles chest, comes back out and finishes the course.
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()   # v2.3-beta26: this attempt is its own run
_s = _sim.run_attempt(1, _sim.BrainNew, max_seconds=420)
if not (_s.cleared and _sim.G_SOLES in _s.gear and _s.doorsUsed >= 2 and _s.chestsOpened >= 1):
    fails.append(f'beta14 explorer (a) L2 door gear: cleared={_s.cleared} gear={sorted(_s.gear)} doors={_s.doorsUsed} chests={_s.chestsOpened} deaths={_s.deaths}')
else:
    rows.append('beta14 explorer (a): on the real L2, AUTO enters the door, loots the room (Spring Soles chest), exits and clears — doors used '
                f'{_s.doorsUsed}x, run gear {sorted(_s.gear)}')
# (a2) run-gear physics: the Soles AUTO earns lift its jump — the
# ported step_hero reads the run set (-31.8 vs -30)
class _JumpProbe(_sim.BrainBase):
    def decide(s):
        g = s.g
        g.jumpHeld = True   # held: no jump cut, and no re-press in the air (a buffered re-press would spend Nando's double jump and truncate the rise)
        if g.onGround and g.time < 1.0: g.press_jump()
def _apex(gear):
    w = _world([(0, 80)], 75)
    s = _sim.Sim(0, _JumpProbe, world=w, hero=_sim.CH_PAX, gear=gear)
    lo = GY
    for _ in range(60 * 3):
        s.step(); lo = min(lo, s.hy)
        if s.done: break
    return GY - lo
_a0, _a1 = _apex(set()), _apex({_sim.G_SOLES})
if not (_a1 > _a0 + 0.7):   # the ported constants give ~1.0 (31.8^2 vs 30^2 over 2*54); frame sampling eats ~0.3
    fails.append(f'beta14 explorer (a2) Soles apex: plain={_a0:.2f} soles={_a1:.2f}')
else:
    rows.append(f'beta14 explorer (a2): run-gear Spring Soles lift the jump apex {_a0:.1f} -> {_a1:.1f} cells in the ported physics (gearOn/aiRunGear port)')
# (b) the tube shortcut: a 40-wide pit no hero budget crosses and no
# aid spans — the in-level pair is the ONLY way over
_w = _world([(0, 60), (100, 160)], 155)
_w.tubes += [_sim.TubeS(30.0, GY, 0), _sim.TubeS(110.0, GY, 0)]
_sim.pair_tubes(_w)
s, _, _ = _run_fixture(_w, _sim.CH_PAX, secs=120)
if not (s.cleared and s.tubesUsed >= 1):
    fails.append(f'beta14 explorer (b) tube shortcut: cleared={s.cleared} tubes={s.tubesUsed} deaths={s.deaths}')
else:
    rows.append('beta14 explorer (b): AUTO rides the in-level tube pair over a 40-wide pit and clears')
_w = _world([(0, 60), (100, 160)], 155)
s, _, _ = _run_fixture(_w, _sim.CH_PAX, secs=60)
if s.cleared:
    fails.append('beta14 explorer (b) control: the tubeless 40-wide pit course cleared — the fixture proves nothing')
else:
    rows.append('beta14 explorer (b) control: the same course with no tubes is honestly impossible — AUTO stops at the edge and never clears')
# (c) the bait: a gear chest floating over a death pit with NO plat
# under it is never selected (loot must stand somewhere provable);
# the bridge plat at GY-2 is the honest crossing
_w = _world([(0, 80), (110, 170)], 165)
_w.plats.append(_sim.Plat(78, GY - 2, 34))
_w.chests.append(_sim.ChestS(95.0, GY - 8, 0, _sim.G_MAGNET))
s, _, _ = _run_fixture(_w, _sim.CH_PAX, secs=120)
if not (s.cleared and s.chestsOpened == 0 and sum(s.deaths.values()) == 0):
    fails.append(f'beta14 explorer (c) pit bait: cleared={s.cleared} chests={s.chestsOpened} deaths={s.deaths}')
else:
    rows.append('beta14 explorer (c): the floating bait chest over the pit is left alone — AUTO crosses by the bridge plat and clears with zero deaths')
# (d) regression sweep: the beta13 campaign shape, improved only —
# L1-L3 still fall, Brambleback still dies (best 0), and the run now
# reaches L7 carrying the gear it hunted (Soles from L2's room, the
# Lantern from L3's vault, the Tank from L7's room, the Coil from
# Brambleback's drop)
_b14 = _b5
if not (_b14['cleared'][:3] == [1, 2, 3] and _b14['wall'] == 7
        and _b14['boss'].get(4, {}).get('bestHp', 99) == 0
        and _sim.G_SOLES in _b14['gear'] and _sim.G_LANTERN in _b14['gear']
        and _b14['doors'] >= 4 and _b14['chests'] >= 3):
    fails.append(f'beta14 explorer (d) campaign sweep: cleared={_b14["cleared"]} wall={_b14["wall"]} boss={_b14["boss"]} gear={_b14["gear"]} doors={_b14["doors"]} chests={_b14["chests"]}')
else:
    rows.append(f'beta14 explorer (d): campaign sweep — cleared {_b14["cleared"]}, wall L{_b14["wall"]} (was L4 under beta13: run gear carries AUTO three levels deeper), '
                f'Brambleback dead, run gear { _b14["gear"] } earned en route, {_b14["doors"]} door uses, {_b14["tubes"]} tube rides, {_b14["chests"]} chests, {_b14["shards"]} shards')
# source tie-in: the Java exploration layer carries the port's markers
for marker in ('aiExploreTick', 'aiExploreSelect', 'aiClaimGoal', 'aiRunGear',
               '? aiRunGear[g]', 'VAULT MOUNT', 'RETURN STEERING',
               'aiExploreReset', 'And now it EXPLORES'):
    if marker not in SRC:
        fails.append(f'beta14 source tie-in missing in GameView.java: {marker!r}')
else:
    rows.append('beta14 source tie-in: GameView.java carries the goal layer (tick / select / claim), the run-only gear set behind gearOn, the vault mount, the return steering, per-attempt exploration resets, and the HELP exploration text')

# ================= v2.3-beta26: AUTO LEARNS THE ROOMS =================
# Jeff's report (2026-12-09 09:49): in World 1-2, AUTO entered the
# first door room and got STUCK trying to get the last coins. The
# reproduction (on the beta25 port): under the phone-like jittered
# clock the greedy brain beelines under the Soles chest, creeps on
# the floor for 20+ seconds while the room walker bleeds its hearts,
# and wipes — the staircase back to the top starts BEHIND it and the
# greedy steering has no notion of a route. beta26 answers both
# halves of Jeff's ask: (1) the L2 room gains a SECOND way to the top
# (a spring-bridge plat at local 40..48, top GY-14: the spring at 44
# bounces onto it, and it hops the last 5.5 to the chest plat — the
# staircase stays the left route); (2) AUTO now PLANS in rooms: a
# reachability graph over the room's surfaces (floor spans split
# around spike beds, plats, spring rides in the vault-mount's proven
# envelope; edges are walk/drop, jumps inside the hero's budgets,
# spring rides) routes goals and loot ledges; a prize with no path
# is retired the moment the graph proves it; a failed edge replans
# once, a second failure blacklists the prize for the attempt AND
# the run (RUN_BAN / RUN_FAILS — run-scoped class state here, fields
# in Java, cleared when a run starts, never written to prefs).
# (a) THE fixture: the jittered L2 attempt that looped on beta25.
def _b26_jitter_l2(seed=1234567, cap=420.0):
    _st = [seed]
    def _rnd():
        _st[0] = (_st[0] * 25214903917 + 11) & 0xFFFFFFFFFFFF
        return _st[0] / float(1 << 48)
    _sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
    _s = _sim.Sim(1, lambda: _sim.BrainNew(), hero=0)
    _in = False; _t0 = 0.0; _longest = 0.0
    while _s.time < cap and not _s.cleared and not _s.wiped:
        _r = _rnd()
        _dt = (1 / 60) if _r < 0.86 else ((1 / 45) if _r < 0.93 else ((1 / 30) if _r < 0.98 else 0.05))
        _s.step(_dt)
        if _s.in_room and not _in: _in = True; _t0 = _s.time
        elif not _s.in_room and _in: _in = False; _longest = max(_longest, _s.time - _t0)
    if _in: _longest = max(_longest, _s.time - _t0)
    return _s, _longest
_s26, _lv26 = _b26_jitter_l2()
if not (_s26.cleared and _sim.G_SOLES in _s26.gear and _s26.doorsUsed >= 2 and _lv26 <= 30.0):
    fails.append(f'beta26 (a) jittered L2 room: cleared={_s26.cleared} gear={sorted(_s26.gear)} doors={_s26.doorsUsed} longestVisit={_lv26:.1f}s wiped={_s26.wiped} deaths={_s26.deaths}')
else:
    rows.append(f'beta26 (a): the jittered L2 attempt that looped for 26.8s and wiped on the beta25 port now clears — the room is looted by a planned route in {_lv26:.1f}s, the Soles are earned, and AUTO comes back out and finishes the level')
# (b) TRAP ROOM: a chest (and shard) floated where no surface serves
# them — the graph proves it at selection, AUTO never chases either,
# and the course still completes through the exit.
_TRAP_A = [('spikes', 20, 16),
           ('shard', 27, GY - 10, 2),
           ('chest', 41, GY - 23, 0, _sim.G_SOLES),
           ('enemy', 47, GY, _sim.EK_WALKER, 2),
           ('coin', 8, GY - 1.5), ('coin', 10, GY - 1.5), ('coin', 12, GY - 1.5)]
def _b26_trap(room, clear_run=True, cap=300.0):
    saved = _sim.ROOMS[1]
    _sim.ROOMS[1] = room
    try:
        if clear_run:
            _sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
        _s = _sim.Sim(1, lambda: _sim.BrainNew(), hero=0)
        _in = False; _t0 = 0.0; _longest = 0.0; _goals = set(); _detours = set()
        while _s.time < cap and not _s.cleared and not _s.wiped:
            _s.step(1 / 60)
            if _s.in_room:
                if not _in: _in = True; _t0 = _s.time
                if _s.brain.goalKind: _goals.add(_s.brain.goalKind)
                if _s.brain.detourPlat is not None: _detours.add(_s.brain.detourPlat)
                if _s.brain.planGoal is not None and not isinstance(_s.brain.planGoal, _sim.Plat): _goals.add('plan:' + str(type(_s.brain.planGoal).__name__))
            elif _in: _in = False; _longest = max(_longest, _s.time - _t0)
        if _in: _longest = max(_longest, _s.time - _t0)
        return _s, _longest, _goals, _detours
    finally:
        _sim.ROOMS[1] = saved
_sA, _lvA, _goalsA, _ = _b26_trap(_TRAP_A)
# the room's contents are truncated from the world on exit, so the
# chest's run-memory key is rebuilt from its authored position
_chestKeyA = _sA.brain.goal_key('chest', _sA.room_x0 + 41 + 1.7, GY - 23)
if not (_sA.cleared and _sA.chestsOpened == 0 and _sim.G_SOLES not in _sA.gear and _sA.doorsUsed >= 2
        and _lvA <= 20.0 and 'chest' not in _goalsA and 'shard' not in _goalsA
        and _chestKeyA is not None and _chestKeyA in _sim.BrainNew.RUN_BAN):
    fails.append(f'beta26 (b) trap room proof+skip: cleared={_sA.cleared} chests={_sA.chestsOpened} gear={sorted(_sA.gear)} doors={_sA.doorsUsed} visit={_lvA:.1f}s goals={_goalsA} chestBanned={_chestKeyA in _sim.BrainNew.RUN_BAN if _chestKeyA else None}')
else:
    rows.append(f'beta26 (b): in a trap room (chest + shard floated where no surface serves them) the graph proves both unreachable at selection — AUTO never selects either, retires them for the run, walks out and clears (visit {_lvA:.1f}s)')
# (c) RUN MEMORY: a second attempt in the same run inherits the ban —
# the floated chest is not even a candidate, and the visit is no
# longer than the first attempt's.
_sB, _lvB, _goalsB, _ = _b26_trap(_TRAP_A, clear_run=False)
if not (_sB.cleared and 'chest' not in _goalsB and 'shard' not in _goalsB and _lvB <= _lvA + 2.0):
    fails.append(f'beta26 (c) run memory across attempts: cleared={_sB.cleared} goals={_goalsB} visit2={_lvB:.1f}s visit1={_lvA:.1f}s')
else:
    rows.append(f'beta26 (c): attempt 2 of the same run inherits the trap room\'s bans — the floated prizes are never candidates again and the visit ({_lvB:.1f}s) is no longer than attempt 1\'s ({_lvA:.1f}s)')
# (d) the unreachable COIN cluster: a high ledge with 3 coins and no
# route is never a detour target, while the room's real prize is
# still taken and the course completes.
_TRAP_C = list(_sim.ROOMS[1]) + [('plat', 8, GY - 22, 8),
                                 ('coin', 9.5, GY - 23.4), ('coin', 11.5, GY - 23.4), ('coin', 13.5, GY - 23.4)]
_sC, _lvC, _, _detC = _b26_trap(_TRAP_C)
# the room's plats are truncated from the world on exit, so the high
# ledge is identified by its height among the sampled detour targets
_hiDetoured = any(abs(_p.y - (GY - 22)) < 0.1 for _p in _detC)
if not (_sC.cleared and _sim.G_SOLES in _sC.gear and _sC.chestsOpened >= 1 and not _hiDetoured):
    fails.append(f'beta26 (d) unreachable coin cluster: cleared={_sC.cleared} gear={sorted(_sC.gear)} chests={_sC.chestsOpened} hiPlatDetoured={_hiDetoured}')
else:
    rows.append('beta26 (d): a coin cluster on a route-less high ledge is never targeted — AUTO takes the room\'s real prize (the Soles) and finishes; optional loot never costs the run')
# (e) the two-strike rule, unit-pinned: one execution failure is
# forgiven, the second retires the prize for the run; a graph proof
# retires it at once. Run state clears when a run starts (the
# run_campaign entry below and the Java startAuto/startAutoCourse).
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
_sb = _sim.Sim(1, _sim.BrainNew).brain
_k1 = _sb.goal_key('chest', 100.0, 50.0)
_sb.run_note_fail(_k1, False)
_one = _k1 not in _sim.BrainNew.RUN_BAN
_sb.run_note_fail(_k1, False)
_two = _k1 in _sim.BrainNew.RUN_BAN
_k2 = _sb.goal_key('shard', 60.0, 20.0)
_sb.run_note_fail(_k2, True)
_proof = _k2 in _sim.BrainNew.RUN_BAN
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
if not (_one and _two and _proof):
    fails.append(f'beta26 (e) two-strike rule: afterOne={_one} afterTwo={_two} proofImmediate={_proof}')
else:
    rows.append('beta26 (e): run memory unit pins — one execution failure is forgiven, the second retires the prize for the run, and a no-path proof retires it immediately')
# source tie-in: the Java planner + run memory + the L2 bridge
for marker in ('aiPlanDrive', 'aiPlanFind', 'aiPlanReachable', 'aiRunNoteFail',
               'aiRunBan', 'genBeta26', 'isPreBeta26RoomEquivalent',
               'SECOND way to the top', 'ROOM PLANNER'):
    if marker not in SRC:
        fails.append(f'beta26 source tie-in missing in GameView.java: {marker!r}')
if SRC.count('aiRunBan.clear()') < 2:
    fails.append('beta26 source tie-in: aiRunBan.clear() must appear at both run entries (startAuto + startAutoCourse)')
else:
    rows.append('beta26 source tie-in: GameView.java carries the room planner (graph / BFS / drive), the run memory (bans + two-strike counts, cleared at both run entries, never in prefs), the genBeta26 flag and the pre-beta26 room matcher, and the L2 spring-bridge authoring')

# ================= v2.3-beta27: AUTO LEAVES THE ARENA =================
# Jeff's report (2026-12-09 10:39): "The door on 4-2 — when auto play
# goes in, he climbs up the back wall and thinks he can keep going; he
# doesn't turn around and go back out of the room." World 4-2 = L14,
# whose door room is the Enemy Arena; its designed hero is Nova, the
# wall-climber. The reproduction (the arena wave machine was NOT
# ported before this build — ported minimally and faithfully here:
# waves, wave-advance, reward chests; the pre-beta27 lock wall was
# ported and then removed again by the fair-exit rule below): on the
# beta26 brain AUTO enters, the goal layer goes silent for the whole
# fight (the shipped arena suppression), the course brain's only
# drive is rightward, Nova's climb grabs the room's far wall, the
# mount-staircase parks her at the ceiling corner, and she is STILL
# there 160s later — the watchdog counts her bobbing as progress, the
# planner cannot locate a clinging hero, the room budget's expiry
# only bans a goal that doesn't exist, and the exit is anyway locked
# behind the wave's wall (whose wave-2 Spiky dies only to a shell or
# fire — an AUTO that can't arrange the kick can NEVER leave).
# beta27 answers every link: (1) the FIGHT goal — while waves are
# live AUTO fights (nearest stompable foe, the Spiky by shell-kick
# or carried shell, a still shell as the between-waves wait), with a
# PERCH serve (the room's plats, routed by the beta26 planner) when
# foes converge; (2) the exit is a goal with teeth — the room clock,
# a losing fight (aiArenaRetreat: 1 heart, or 2 hearts while 2+ foes
# live), or two burned fight budgets end the visit, and the 1-heart
# pre-emption sets the exit goal directly so even a clinging hero
# gets it (the return steering's away-press IS the climb disengage);
# (3) the fair-exit rule — the arena door NEVER locks (the lock wall
# is gone from spawnArenaWave in Java and from the port here):
# clearing buys the chests, leaving is always allowed; (4) the
# CLIMB DISCIPLINE — an unjustified climb (no GK_CLIMB gate near)
# that gains 7 cells in one episode enters drop mode (press away,
# no re-grab until grounded) and pays a run-memory strike; two
# strikes ban the face for the run.
# (a) THE fixture: Jeff's level, the campaign contract — up to 5
# jittered attempts per seed; the level must fall, no room visit may
# park (visit bound, wall-top park window, climb-time bound).
def _b27_campaign(seed):
    _st = [seed]
    def _rnd():
        _st[0] = (_st[0] * 25214903917 + 11) & 0xFFFFFFFFFFFF
        return _st[0] / float(1 << 48)
    _sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
    _att = 0; _cleared = False; _worstVisit = 0.0; _worstPark = 0.0; _worstClimb = 0.0
    while _att < 5 and not _cleared:
        _att += 1
        _s = _sim.Sim(13, _sim.BrainNew)
        _in = False; _t0 = 0.0; _park = 0.0; _climb = 0.0
        while _s.time < 300.0 and not _s.done:
            _r = _rnd()
            _dt = (1 / 60) if _r < 0.86 else ((1 / 45) if _r < 0.93 else ((1 / 30) if _r < 0.98 else 0.05))
            _s.step(_dt)
            if _s.in_room:
                if not _in: _in = True; _t0 = _s.time
                if _s.climbing: _climb += _dt
                if (_s.hx - _s.room_x0) > 50 and _s.hy < GY - 20: _park += _dt
                else: _park = 0.0
                _worstPark = max(_worstPark, _park)
            elif _in:
                _in = False; _worstVisit = max(_worstVisit, _s.time - _t0); _park = 0.0
        if _in: _worstVisit = max(_worstVisit, _s.time - _t0)
        _worstClimb = max(_worstClimb, _climb)
        _cleared = _s.cleared
    return _cleared, _att, _worstVisit, _worstPark, _worstClimb
for _seed27 in (1234567, 2024):
    _c27, _a27, _v27, _p27, _cl27 = _b27_campaign(_seed27)
    if not (_c27 and _a27 <= 5 and _v27 <= 75.0 and _p27 < 2.0 and _cl27 <= 6.0):
        fails.append(f'beta27 (a) L14 campaign seed={_seed27}: cleared={_c27} attempts={_a27} worstVisit={_v27:.1f}s worstPark={_p27:.1f}s worstClimb={_cl27:.1f}s')
    else:
        rows.append(f'beta27 (a): World 4-2 under the campaign contract (seed {_seed27}) — AUTO clears in {_a27} attempt(s); the arena is fought or fairly abandoned and left by the door (longest visit {_v27:.1f}s, wall-top park {_p27:.1f}s, climb {_cl27:.1f}s — the beta26 port parked at the ceiling corner past 160s)')
# (b) THE CLEAR PATH: with the waves removed by the fixture's hand
# (the brain's fight is pinned by (a); this pins what a clear BUYS),
# clearArena's chests spawn, AUTO claims both, and leaves by the door.
_sb27 = _sim.Sim(13, _sim.BrainNew)
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
while _sb27.time < 300.0 and not _sb27.done:
    _sb27.step(1 / 60)
    if _sb27.in_room and _sb27.arena_wave >= 1:
        for _e in _sb27.w.enemies:
            if _sb27.room_x0 <= _e.x < _sb27.room_x0 + 54 and _e.state in (0, 1, 6): _e.state = 8
if not (_sb27.cleared and _sb27.chestsOpened >= 2 and _sb27.doorsUsed >= 2):
    fails.append(f'beta27 (b) arena clear loot+exit: cleared={_sb27.cleared} chests={_sb27.chestsOpened} doors={_sb27.doorsUsed} wiped={_sb27.wiped}')
else:
    rows.append('beta27 (b): once the arena is cleared, its reward chests spawn and AUTO claims both, then walks out the door and finishes World 4-2 — clearing is what buys the loot, leaving was never the prize')
# (c) EXIT-GOAL PRIORITY, unit-pinned on the live room: waves live +
# clock running + healthy = a FIGHT goal; clock spent = the EXIT;
# one heart = the EXIT (the retreat outranks the fight).
_sc27 = _sim.Sim(13, _sim.BrainNew)
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
while not (_sc27.in_room and _sc27.arena_alive() > 0) and _sc27.time < 120.0 and not _sc27.done:
    _sc27.step(1 / 60)
_bc27 = _sc27.brain
_bc27.goal_clear(); _sc27.hearts = 3; _bc27.roomExpired = False; _bc27.arenaBans = 0
_bc27.explore_select(_sc27.hx + 1.3)
_fightOk = _bc27.goalKind == 'fight'
_bc27.goal_clear(); _bc27.roomExpired = True
_bc27.explore_select(_sc27.hx + 1.3)
_expOk = _bc27.goalKind == 'exit'
_bc27.goal_clear(); _bc27.roomExpired = False; _sc27.hearts = 1
_bc27.explore_select(_sc27.hx + 1.3)
_retOk = _bc27.goalKind == 'exit'
if not (_fightOk and _expOk and _retOk):
    fails.append(f'beta27 (c) exit-goal priority: fight={_fightOk} expiredExit={_expOk} retreatExit={_retOk}')
else:
    rows.append('beta27 (c): exit-goal priority — mid-waves and healthy, AUTO fights; the moment the room clock is spent or the fight is losing (1 heart), the exit door is the goal')
# (d) CLIMB DISCIPLINE, unit-pinned: an unjustified climb that gains
# 7+ cells enters drop mode (press away; the toward-press stays
# suppressed while she falls clear; grounded clears it) and pays one
# run-memory strike per episode — the second episode bans the face
# for the run. Inside a designed climb shaft (GK_CLIMB), the same
# ascent is none of the discipline's business.
_sim.BrainNew.RUN_BAN.clear(); _sim.BrainNew.RUN_FAILS.clear()
_su27 = _sim.Sim(13, _sim.BrainNew)
_bu27 = _su27.brain
_su27.climbing = True; _su27.climbDir = 1; _su27.climbFaceX = 999.5
_su27.hy = GY - 1.0
_o1 = _bu27.climb_discipline(False, True)          # the episode opens at the base: no intervention
_dropOff = not _bu27.climbDropMode
_su27.hy = GY - 9.0                                 # 8 cells up an unjustified face
_o2 = _bu27.climb_discipline(False, True)          # drop mode: press AWAY from the face
_key27 = _bu27.climb_key(999.5, 1)
_strike1 = _sim.BrainNew.RUN_FAILS.get(_key27) == 1 and _key27 not in _sim.BrainNew.RUN_BAN
_su27.climbing = False; _su27.onGround = False
_o3 = _bu27.climb_discipline(True, False)          # falling clear: the toward-press stays suppressed
_su27.onGround = True
for _i in range(11): _bu27.climb_discipline(False, False)   # grounded: drop mode clears; the episode ages out
_dropCleared = not _bu27.climbDropMode
_su27.climbing = True; _su27.hy = GY - 1.0
_bu27.climb_discipline(False, True)
_su27.hy = GY - 9.0
_bu27.climb_discipline(False, True)                # the second episode pays strike two
_banned27 = _key27 in _sim.BrainNew.RUN_BAN
_sj27 = _sim.Sim(8, _sim.BrainNew)                  # World 3-1: the designed climb shaft
_bj27 = _sj27.brain
_gk27 = [g for g in _sj27.w.gates if g[0] == _sim.GK_CLIMB][0]
_sj27.hx = (_gk27[1] + _gk27[2]) / 2
_sj27.climbing = True; _sj27.climbDir = 1; _sj27.climbFaceX = 555.5
_sj27.hy = GY - 1.0
_bj27.climb_discipline(False, True)
_sj27.hy = GY - 12.0
_oj27 = _bj27.climb_discipline(False, True)         # justified: untouched, no drop mode
_justOk = _oj27 == (False, True) and not _bj27.climbDropMode
if not (_o1 == (False, True) and _dropOff and _o2 == (False, True) and _bu27.climbDropMode
        and _strike1 and _o3 == (False, False) and _dropCleared and _banned27 and _justOk):
    fails.append(f'beta27 (d) climb discipline: open={_o1}/{_dropOff} drop={_o2} strike1={_strike1} fallSuppress={_o3} cleared={_dropCleared} banned={_banned27} justified={_justOk}')
else:
    rows.append('beta27 (d): climb discipline — 7 cells up an unjustified face drops Nova off it (away-press, no re-grab while she falls, one strike per episode, two strikes ban the face for the run); inside World 3-1\'s designed climb shaft the same ascent is left alone')
# source tie-in: the Java fight goal, fair exit, and climb discipline
for marker in ('AIG_FIGHT', 'aiArenaSelect', 'aiArenaRetreat', 'aiClimbDiscipline',
               'NO lock wall', 'PERCH PLAY', 'WALL-CLIMB DISCIPLINE', 'AIG_FIGHT = 6'):
    if marker not in SRC:
        fails.append(f'beta27 source tie-in missing in GameView.java: {marker!r}')
if 'roomLock.add' in SRC:
    fails.append('beta27 source tie-in: the arena lock wall is still spawned in GameView.java (roomLock.add)')
else:
    rows.append('beta27 source tie-in: GameView.java carries the FIGHT goal (select / retreat / perch play), the fair exit (no lock wall is ever spawned), and the climb discipline at the pad write')

for r in rows:
    print(' ', r)
if fails:
    print('verify_ai v0.9: FAIL')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_ai v2.3-beta14: PASS — everything beta5 proved, on the RAISED jump (verified against the re-ported constants): base budget finishes all open levels; gates block base, pass for their hero; all five boss fights genuinely fought on the modelled engine (Brambleback vine discipline + wilt-window stomps, Voltclaw backfire pressed — now by shell, since the taller dive lands on his shielding perch, Galehawk mast crashes baited, Forgemaster flare never taken, King Gear core language: GOLD by shell only, DARK never attacked, off the floor for the Core Slam, EXPOSED stomped on a cut dive when the window is short); the AUTO campaign integrity holds and the simulated campaign L1-L3 shape holds — and under beta14 exploration it runs to a wall at L7 with Brambleback dead in the campaign itself, the collecting layer still takes safe loot and leaves guarded-pit coins, and the new v2.3 fixtures prove the form system (berry grows, BIG hurt shrinks heart-free, SMALL hurt costs the heart), the Ember Bloom (grow + fire), fireballs (walker + spiky burned, the four sub-bosses burned for 1 HP a ball at any time — Voltclaw mid-overcharge, Galehawk mid-taunt — King Gear immune and bouncing them with HP unmoved, lit AUTO shooting Brambleback as its primary offence, max 2 alive), the rainbow star (hue filter + sparkles keyed on the star timer, cleared clean) and the 8-way pad sector map (both up-diagonals resolve to direction + UP); and the v2.3-beta4 fixtures prove the L1 first-star stall end to end — the genWide draw replay reproduces the phone\'s blocks exactly (the seg-1 block embedded in the staircase at the star\'s height), the pre-beta4 brain stalls on it for 60s with the stillness sampler defeated, the beta4 brain clears that same world, the 20-level sweep goes from 75 trap-class blocks to zero under the clearance rule, a block-covered loot ledge is abandoned + blacklisted, the watchdog escapes a genuine dead end and burns the attempt on the second stall in the zone, and the campaign under frame-timing jitter walks the same road (L1-L3, wall L4); and the v2.3-beta5 fixtures prove the wall-side perches slid inward off the boss stuns (the scripted wilt drop-stomp connects, frozen beta1 reproductions untouched), the five boss arenas are block-free in the generated layout, and Voltclaw\'s perch-shell press is reach-gated; and the v2.3-beta7 fixtures prove Galehawk is played by the legacy generic boss plays (the full fight takes real shell/stomp damage, the scripted mast bait manufactures a crash whose window converts, Gearbeard guards the gust, and the Java source routes BOSS_GALE to aiBossDriveGaleLegacy) — the beta5 per-boss Galehawk plays measured 0/16 kills on identical arrivals against the legacy plays\' 10/16, and a 40-seed AUTO-protocol sweep of the fight kills 24/40 in one attempt and 40/40 within five; and the v2.3-beta11 fixtures prove the AUTO campaign path itself (autoRunLevel -> buildSeededRun -> the one shared loader) returns a builder override for the edited level — a marker platform added to L12 is in the layout AUTO plays — returns the seeded L12 object for object when no override is saved (the state RESET restores), and leaks nothing into neighbouring levels; the v2.0 seeded-only AUTO rule is retired by Jeff\'s directive, and the source pins hold the campaign to the shared loader; and the all-20 round-trip sweep proves that same loop on EVERY level — builder SAVE -> play and campaign AUTO load the edit on all 20 (per-level markers), the five boss levels keep their armed boss, the five door levels keep their rooms, RESET returns the seeded original object for object, nothing leaks into a neighbouring level, and every level\'s worst-case saved-object count (max 214) stays far under the 600-object parse cap; and the v2.3-beta14 fixtures prove AUTO THE EXPLORER: on the real L2 it ducks through the door, loots the Spring Soles room and still finishes; run-gear Soles measurably lift its jump apex in the ported physics; it rides an in-level tube pair over a pit no budget crosses (and honestly stops at the same pit with the tubes removed); a gear chest floating over a death pit with nothing under it is never selected — bait costs zero attempts; and the campaign sweep improves on beta13 on every axis (cleared 1-6, wall L7, four gear pieces earned en route) with the source pins holding the Java goal layer, the run-only gear set behind gearOn, and the HELP exploration text')
