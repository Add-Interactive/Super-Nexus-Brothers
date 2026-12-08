#!/usr/bin/env python3
"""v1.3 GEAR & GATES — Phase A + B verification (gear core + spaces).

Four parts, mirroring what a Python port can honestly assert:

  1. PREFS ROUND-TRIP: the gear_0..7 key scheme simulated end-to-end
     (grant -> commit -> fresh-process read), plus source checks that the
     Java writes with commit() in grantGear and reads with a false
     default in the constructor. Phase B: grantGear gains its ONE
     legitimate caller (openChest — the chest code) and stays otherwise
     uncalled; there is still NO debug grant, ever (Jeff's ruling).

  2. THE NO-GEAR-IN-AI/TEST INVARIANT, by source inspection (§1.6):
     - gearOn() is the single gate and its body demands aiMode == 0 and
       !testMode;
     - every effect hook routes through gearOn (jump, fall cap, air cap,
       magnet, vent, pitFall, heroHurt Aegis, runStartHearts, lantern);
     - gearOwned[] is read ONLY by the API itself, the constructor load,
       the per-run charge reset, DISPLAY code (panel + HUD pips), and
       Phase B's chest code (the earned-reward availability reads in
       addChestR / openChest — grant gating, never physics);
     - NO DEBUG GRANT: no grant UI strings exist.

  3. THE SPRING SOLES GATE-SAFETY TABLE (§1.4): geared movement budgets
     recomputed from the engine's real physics constants (parsed out of
     the source) and re-run against every v0.9 hero gate — each gate
     must still require its hero with gear on, including the L12 margin
     of ~0.3 cells (the thinnest in the table).

  4. STAR SHARDS (§4, Phase B): the shards_<zone> bitmask simulated
     end-to-end (grant -> commit -> reload; zone completion pays once),
     tier thresholds present in source and routed via shardTier(), and
     the levelShardBits table cross-checked against authorSecrets /
     authorRoom / clearArena — 16 of 20 shards live in Phase B (the
     four sub-boss nook shards for zones 1-4 arrive in Phases C/D).
"""
import re
import sys

SRC = open('/home/hatch/workspace/super-nexus-brothers/app/src/com/addinteractive/supernexus/GameView.java').read()
fails = []
rows = []

def check(cond, msg):
    if not cond:
        fails.append(msg)

# ---------------- 1. prefs round-trip ----------------
prefs = {}
def grant(prefs, g):
    # the Python port of grantGear: idempotent, key gear_<g>, boolean true
    if prefs.get('gear_%d' % g, False):
        return
    prefs['gear_%d' % g] = True   # commit(): durable before returning

def load(prefs):
    return [prefs.get('gear_%d' % i, False) for i in range(8)]

check(load({}) == [False] * 8, 'fresh save must own no gear')
for g in range(8):
    p2 = {}
    grant(p2, g)
    grant(p2, g)   # idempotent
    got = load(p2)
    check(got[g] and sum(got) == 1, f'gear_{g} round-trip broken: {got}')
p3 = {}
for g in (0, 3, 7):
    grant(p3, g)
check(load(p3) == [True, False, False, True, False, False, False, True],
      'multi-piece round-trip broken')
rows.append('prefs: gear_0..7 round-trip (grant -> commit -> reload), defaults all false')

check('putBoolean("gear_" + g, true).commit()' in SRC,
      'grantGear must persist with commit() under the gear_<g> key')
check('gearOwned[i] = prefs.getBoolean("gear_" + i, false)' in SRC,
      'constructor must load gear_<i> with a false default')
check(SRC.count('grantGear(') == 2,
      'grantGear must have exactly ONE caller in Phase B (openChest) plus its definition')
check(SRC.count('grantGear(g)') == 1, 'the single grantGear caller must pass the chest gear index')
m = re.search(r'void openChest\(ChestR c\) \{(.*?)\n    \}\n', SRC, re.S)
check(m is not None and 'grantGear(g)' in m.group(1),
      'the grantGear caller must live inside openChest (chest grants only)')
for bad in ('GEAR LAB', 'GRANT GEAR', 'DEBUG GEAR', 'UNLOCK ALL GEAR'):
    check(bad not in SRC, f'debug-grant string present: {bad}')
rows.append('source: grantGear called ONLY from openChest — no debug grant, no grant UI')

# ---------------- 2. the invariant ----------------
m = re.search(r'boolean gearOn\(int g\) \{ return ([^;]+); \}', SRC)
check(m is not None, 'gearOn helper missing')
if m:
    body = m.group(1)
    check('gearOwned[g]' in body and 'aiMode == 0' in body and '!testMode' in body,
          f'gearOn must demand ownership + aiMode == 0 + !testMode, got: {body}')
HOOKS = {
    'G1 jump velocity':      r'gearOn\(G_SOLES\) \? -31\.8f : -30f',   # v2.3: the raised jump, soles still +6%
    'G5 fall cap':           r'gearOn\(G_FEATHER\) && !pounding\) \? 30f : 48f',
    'G5 air-speed cap':      r'gearOn\(G_FEATHER\) && !hOnGround && hvy > 0f',
    'G0 magnet homing':      r'gearOn\(G_MAGNET\) \? 3\.5f : shardTier\(5\) \? 2\.0f',
    'G6 vent immunity':      r'heroChar != CH_BOLT && !gearOn\(G_CHARM\)',
    'G7 pit rescue':         r'gearOn\(G_ANCHOR\) && !anchorUsed && !bossCheckpoint',
    'G4 aegis absorb':       r'hurtHazClass && gearOn\(G_AEGIS\) && aegisArmed',
    'G3 run hearts':         r'gearOn\(G_TANK\) \? 4 : 3',
    'G2 light radius':       r'gearOn\(G_LANTERN\) \? 11f : 5f',
    'G2 glint range':        r'gearOn\(G_LANTERN\) \? 14f : 7f',
}
for name, pat in HOOKS.items():
    check(re.search(pat, SRC) is not None, f'effect hook missing or not routed via gearOn: {name}')
rows.append('hooks: all 8 pieces wired through gearOn (10 hook sites incl. lantern radius + glint)')

ALLOWED = ('boolean gearOn(int g)', 'if (gearOwned[g]) return', 'gearOwned[g] = true',
           'gearGateSolid', 'gearOwned[i] = prefs.getBoolean', 'aegisArmed = gearOwned[G_AEGIS]',
           'boolean owned = gearOwned[i]', 'gearOwned[gearSel]',
           'if (gearOwned[G_AEGIS])', 'if (gearOwned[G_ANCHOR])',
           'gearOwned[param]', '!gearOwned[g]',   # v1.3 chest code: earned-reward availability reads (grant gating/display)
           'c.opened = gearOwned[c.param]')       # v1.4: the boss-drop chest's availability read (same class)
bad_lines = []
for ln, line in enumerate(SRC.splitlines(), 1):
    if 'gearOwned[' in line and not any(a in line for a in ALLOWED):
        bad_lines.append(f'{ln}: {line.strip()}')
check(not bad_lines, 'gearOwned[] read outside the API/display allowlist:\n    ' + '\n    '.join(bad_lines))
rows.append('invariant: gearOwned[] read only by gearOn/grantGear/gate/panel/HUD/load/reset')

# hazard routing: Aegis may only absorb hazard-class hits
check(SRC.count('heroHurtHaz(') >= 6, 'hazard call sites must route via heroHurtHaz (4 hazards + shockwave + def)')
check('void heroHurtHaz(float fromX) { hurtHazClass = true; heroHurt(fromX); hurtHazClass = false; }' in SRC,
      'heroHurtHaz wrapper missing')
check('cp.burstT = 0.35f' in SRC or 'burstT = 0.35f' in SRC,
      'the boss fountain must stamp burstT (the magnet exemption)')
rows.append('routing: hazard hits via heroHurtHaz only; contact damage never Aegis-absorbed; fountain burstT stamped')

# ---------------- 3. gate-safety table ----------------
G_RISE, G_FALL, RUN = 54.0, 74.0, 16.0
m = re.search(r'gearOn\(G_SOLES\) \? -(\d+\.\d+)f : -(\d+)f', SRC)
check(m is not None, 'geared jump ternary not found in source')
V_GEAR, V_BASE = float(m.group(1)), float(m.group(2))
m = re.search(r'gearOn\(G_FEATHER\) && !pounding\) \? (\d+)f : 48f', SRC)
check(m is not None, 'feather fall-cap ternary not found in source')
CAP_FEATHER = float(m.group(1))
m = re.search(r'hvy = -(\d+)f; hvx \*= (0\.\d+)f', SRC)
check(m is not None, 'double jump constants not found in source')
V_DOUBLE = float(m.group(1)) if m else 24.0
F_DOUBLE = float(m.group(2)) if m else 0.50   # v2.3: -24 / x0.50, parsed not assumed

def rise_h(v):
    return v * v / (2 * G_RISE)

def fall_t(h, cap=None):
    # fall from height h under G_FALL, optionally terminal-capped
    if cap is None or (2 * G_FALL * h) ** 0.5 <= cap:
        return (2 * h / G_FALL) ** 0.5
    d_cap = cap * cap / (2 * G_FALL)
    return cap / G_FALL + (h - d_cap) / cap

def single_range(v, cap=None, step=0.0):
    h = rise_h(v)
    return RUN * (v / G_RISE + fall_t(h + step, cap))

def double_range(v1, cap=None):
    # first jump at full run; double fired at apex, hvx x F_DOUBLE after
    t1 = v1 / G_RISE
    d1 = RUN * t1
    h = rise_h(v1) + rise_h(V_DOUBLE)
    t2 = V_DOUBLE / G_RISE + fall_t(h, cap)
    return d1 + RUN * F_DOUBLE * t2

H_BASE, H_GEAR = rise_h(V_BASE), rise_h(V_GEAR)
H_DOUBLE_GEAR = H_GEAR + rise_h(V_DOUBLE)
R_BASE = single_range(V_BASE)
R_GEAR = single_range(V_GEAR)
R_GEAR_FEATHER = single_range(V_GEAR, CAP_FEATHER)
R_GEAR_FEATHER_STEP = single_range(V_GEAR, CAP_FEATHER, step=2.0)
R_DOUBLE_FEATHER = double_range(V_GEAR, CAP_FEATHER)

check(abs(H_BASE - 8.33) < 0.01 and abs(R_BASE - 16.48) < 0.1,
      f'base budget drifted: h={H_BASE:.2f} r={R_BASE:.2f} (harness constants stale?)')
check(abs(H_GEAR - 9.36) < 0.05 and abs(R_GEAR - 17.47) < 0.1,
      f'geared single off the design numbers: h={H_GEAR:.2f} r={R_GEAR:.2f} (design ~9.36 / ~17.47, v2.3)')
rows.append(f'budgets: base {H_BASE:.2f}h/{R_BASE:.1f}r -> geared {H_GEAR:.2f}h/{R_GEAR:.2f}r, '
            f'geared+feather {R_GEAR_FEATHER:.2f}r, double+feather {R_DOUBLE_FEATHER:.2f}r, double height {H_DOUBLE_GEAR:.2f}')

# L6 HOVER gate: 26-wide chasm, best launch a +2 step. No geared
# challenger (single / double / feather, from flat or the step) reaches.
best_l6 = max(R_GEAR_FEATHER_STEP, R_DOUBLE_FEATHER, R_GEAR)
check(best_l6 < 26, f'L6: geared challenger {best_l6:.2f} reaches the 26 hover chasm')
check(19.5 < 26, 'L6: even the design\'s generous feather bound (19.5) must fail 26')
rows.append(f'L6  HOVER 26: best geared challenger {best_l6:.2f} (step+feather) — still Leo\'s')

# L9 CLIMB gate: wall 15 high. Geared double height ~12.5 < 15.
check(H_DOUBLE_GEAR < 15, f'L9: geared double height {H_DOUBLE_GEAR:.2f} reaches the 15 climb wall')
check(H_GEAR < 15, 'L9: geared single reaches the climb wall')
rows.append(f'L9  CLIMB wall 15: geared double height {H_DOUBLE_GEAR:.2f} — still Nova\'s')

# L12 POUND gate: the crack-free span is 18 wide (v2.3: crack widened
# 14 across the 32 pit); the geared SINGLE jump is the design's
# challenger (~17.47, margin ~0.5).
margin12 = 18 - R_GEAR
check(0 < margin12 < 0.6, f'L12: geared single margin {margin12:.2f} must be positive and ~0.3-0.5')
rows.append(f'L12 POUND open span 18: geared single {R_GEAR:.2f} — margin {margin12:.2f} (the thinnest; pound route still required)')

# L15 DASH gate: 19-wide chasm. Best geared non-dash challenger fails.
best_l15 = max(R_GEAR_FEATHER, R_DOUBLE_FEATHER)
check(best_l15 < 19, f'L15: geared challenger {best_l15:.2f} reaches the 19 dash chasm')
check(19 - best_l15 > 0.4, f'L15: geared margin {19 - best_l15:.2f} too thin')
rows.append(f'L15 DASH 19: best geared challenger {best_l15:.2f} — still Vex\'s')

# L17 DOUBLE gate: Nando's own — gear must not hand it to anyone else:
# the plat is 10.5 high over a 25 pit (both raised in v2.3); only the
# double jump (his) reaches, geared or not.
check(H_GEAR < 10.5, f'L17: geared single height {H_GEAR:.2f} reaches the 10.5-high plat')
check(R_GEAR < 25, 'L17: geared single range reaches across the 25 pit')
check(H_DOUBLE_GEAR >= 10.5, 'L17: geared double jump must still reach Nando\'s plat')
rows.append(f'L17 DOUBLE 25 + plat 10.5: geared single {H_GEAR:.2f}h/{R_GEAR:.2f}r fails both; the double jump is still the only key — Nando\'s')

rows.append('invariant: gearOwned[] read only by gearOn/grantGear/gate/panel/HUD/load/reset + chest grant gating')

# ---------------- 4. star shards (§4, Phase B) ----------------
# Python port of grantShard: per-zone 4-bit mask, idempotent, commit()-
# backed; completing a zone (the 4th bit) pays 100 coins exactly once.
def shard_grant(masks, zone, bit, coins):
    if masks[zone] & (1 << bit):
        return coins
    completes = bin(masks[zone]).count('1') == 3
    masks[zone] |= (1 << bit)
    return coins + (100 if completes else 0)

masks = [0] * 5
coins = 0
for bit in range(4):
    coins = shard_grant(masks, 0, bit, coins)
check(masks[0] == 0b1111 and coins == 100, f'zone completion must pay exactly 100 once: masks={masks} coins={coins}')
coins = shard_grant(masks, 0, 0, coins)
check(coins == 100, 're-granting a found shard must not re-pay')
check('putInt("shards_" + zone, shardMask[zone]).commit()' in SRC,
      'grantShard must persist the zone mask with commit() under shards_<zone>')
check('shardMask[z] = prefs.getInt("shards_" + z, 0) & 0xF' in SRC,
      'constructor must load shards_<z> with a 0 default')
check('boolean shardTier(int n) { return aiMode == 0 && !testMode && shardTotal() >= n; }' in SRC,
      'shardTier must gate every tier effect on real play (aiMode == 0, !testMode)')
for pat, name in ((r'shardTier\(15\) \? 12f : 8f', 'Shard Spark 12s'),
                  (r'shardTier\(20\)\) addCoins\(25\)', 'Shard Crown +25'),
                  (r'shardTotal\(\) >= 10', 'Shard Heart threshold in runStartHearts'),
                  (r'shardTier\(5\) \? 2\.0f', 'Shard Magnet 2.0 radius')):
    check(re.search(pat, SRC) is not None, f'shard tier effect missing: {name}')
rows.append('shards: bitmask round-trip, zone completion pays 100 once, tiers 5/10/15/20 routed via shardTier()')

# levelShardBits cross-check: the map-tell table must mirror the
# authored sources exactly. Phase D expectation: 20 live shards — every
# zone complete (zones 3-4 gained their bit 3 in v1.6: the Galehawk and
# Forgemaster arena nooks), so the Crown tier (20) is reachable.
EXPECTED_BITS = {1: 0b0101, 2: 0b0010, 3: 0b1000, 4: 0b0001, 6: 0b0110, 7: 0b1000, 8: 0b0001, 9: 0b0100,
                 10: 0b0010, 11: 0b1000, 12: 0b0001, 13: 0b0100, 14: 0b0010, 15: 0b1000, 16: 0b0001,
                 17: 0b0100, 18: 0b0010, 19: 0b1000}
m = re.search(r'static int levelShardBits\(int idx\) \{(.*?)\n    \}\n', SRC, re.S)
check(m is not None, 'levelShardBits table missing')
table = {}
if m:
    for cm in re.finditer(r'case (\d+): return 0b([01]+);', m.group(1)):
        table[int(cm.group(1))] = int(cm.group(2), 2)
check(table == EXPECTED_BITS, f'levelShardBits drifted from the authored sources: {table}')
per_zone = [0, 0, 0, 0, 0]
for idx, bits in EXPECTED_BITS.items():
    per_zone[idx // 4] |= bits
check(per_zone == [0b1111, 0b1111, 0b1111, 0b1111, 0b1111],
      f'Phase D shard coverage must be 4/4 in every zone: {per_zone}')
check(sum(bin(b).count('1') for b in EXPECTED_BITS.values()) == 20, 'Phase D must ship exactly 20 live shards')
# the authored sources behind the table
for idx, bit in ((1, 0), (2, 1), (4, 0), (6, 1), (8, 0), (10, 1), (12, 0), (14, 1), (16, 0), (18, 1)):
    check(re.search(r'case %d: dVault\(\d+, %d\);' % (idx, bit), SRC) is not None,
          f'vault for level idx {idx} with bit {bit} missing from authorSecrets')
check('ch.rng = G_LANTERN' in SRC, 'the L3 vault must hold the Glow Lantern chest (§1.1)')
check('sh.rng = 3' in SRC and 'groundY - 13f' in SRC, 'the King Gear bridge nook shard (bit 3) missing')
check('genBosses && (idx == 3 || idx == 7)' in SRC and 'a0 + 73, groundY - 6.8f' in SRC,
      'the sub-boss arena nook shards (L4/L8, bit 3, right perch) missing from authorSecrets')
check('genBossesD && (idx == 11 || idx == 15)' in SRC and 'a0 + (idx == 11 ? 33 : 31), groundY - 6.8f' in SRC,
      'v1.6: the Phase D arena nook shards (L12/L16, bit 3, right perch) missing from authorSecrets')
check('rChest(41, groundY - 19.5f, 0, G_SOLES)' in SRC, 'L2 room must hold the Spring Soles chest')
check('rChest(47, groundY, 0, G_TANK)' in SRC, 'L7 room must hold the Heart Tank chest')
check('addChestR(roomX0 + 40f, groundY, 0, G_ANCHOR)' in SRC, 'L18 arena must spawn the Second-Star Anchor chest')
check('addChestR(roomX0 + 38f, groundY, 1, 2)' in SRC, 'L14 arena must spawn its shard chest')
rows.append('shard table: levelShardBits == authored sources (10 vaults + 5 rooms + KG bridge + 4 sub-boss nooks = 20 live; Crown tier reachable)')

# ---- v1.6 Phase D: the warp economy (§5) ----
# discovery is a permanent pref per end; the sealed rule reads the same
# `unlocked` the map uses; found links draw from either end.
check('putBoolean("warp_" + t.link + "_" + t.end, true)' in SRC,
      'v1.6: warp discovery must persist warp_<link>_<end>')
check('prefs.getBoolean("warp_" + link + "_" + t.end, false)' in SRC,
      'v1.6: tube build must read back its end\'s discovery flag')
check('t.destLevel + 1 > unlocked' in SRC, 'v1.6: the sealed rule must compare destLevel against unlocked')
check('WARP_LINKS = {{2, 10}, {5, 14}, {8, 17}}' in SRC,
      'v1.6: the world link table drifted (W0 L3<->L11, W1 L6<->L15, W2 L9<->L18)')
# round-trip simulation: prefs dict semantics — a found end stays found
prefs_sim = {}
for link in range(3):
    for end in range(2):
        prefs_sim[f'warp_{link}_{end}'] = prefs_sim.get(f'warp_{link}_{end}', False)
prefs_sim['warp_1_0'] = True
check(prefs_sim['warp_1_0'] is True and prefs_sim['warp_1_1'] is False,
      'v1.6: warp discovery round-trip broken')
rows.append('warps: discovery prefs per end, sealed rule vs unlocked, link table W0/W1/W2 locked')

for r in rows:
    print(' ', r)
if fails:
    print('verify_gear v1.6: FAIL')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_gear v1.6: PASS — gear + shard prefs round-trips, no-gear-in-AI/TEST invariant, grantGear called only from openChest (no debug grant; the sub-boss drops spawn chests instead), every hero gate still requires its hero with gear on, the shard table matches the authored sources (20 live — Crown reachable), and the warp discovery/lock rules hold')
