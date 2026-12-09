#!/usr/bin/env python3
"""v2.2-beta4: DYNAMIC auto-play simulation — a faithful Python port of the
game's physics / enemy / hazard rules and of BOTH AI brains (the v0.5-v2.0
heuristic driver = OLD, and the v2.2-beta4 perception brain = NEW), run over
the seeded campaign levels exactly as genWide authors them.

Ported from GameView.java (updateLevel hero physics, updateEnemy /
hopperUpdate / enemyGravity / enemyFloorAt, checkHazards, checkEnemyContacts,
shell rules, pitFall / heroHurt, genWide + authorLevel + the auto-aid pass).
Simplifications (documented, all conservative — they can only make the sim
HARDER or neutral vs the phone): Nexus blocks ARE placed (v2.3-beta4: the
genWide draw replay below — java.util.Random through the style/coin/block
draws, with the beta4 clearance rule; legacy_blocks() replays the pre-beta4
rule for the stall fixture). v2.3-beta14: doors / tubes / chests / shards
ARE modelled for the NEW brain's exploration layer (rooms ported from
authorRoom; the Enemy Arena wave machine IS ported as of v2.3-beta27
(waves + reward chests; the pre-beta27 lock wall was ported and then
removed again by beta27's fair-exit rule), so L18's Anchor chest spawns
here), and boss FIGHTS
(the boss driver aiBossDrive is unchanged by beta4 — a boss level's course
counts as traversed when the hero reaches the arena gate), groundY fixed at
37 cells (rows 44; only relative geometry matters), dt = 1/60.

The NEW brain here is the reference implementation: GameView.aiDecide must
mirror it (verify_ai asserts the shared constants + branch markers in the
Java source).
"""
import math, os, re

COLS, WW, ROWS, GY = 54, 270.0, 44, 37.0
CH_PAX, CH_BOLT, CH_NOVA, CH_GEAR, CH_VEX = 0, 1, 2, 3, 4
EK_WALKER, EK_SPEEDER, EK_HOPPER, EK_WINGED, EK_CHARGER, EK_SPIKY, EK_BOT = range(7)
GK_DOUBLE, GK_HOVER, GK_DASH, GK_CLIMB, GK_POUND = range(5)
HOVER_MAX = 2.2
PW_STAR, PW_HEART, PW_BERRY, PW_BLOOM = 0, 1, 2, 3   # v2.3: bloom joins the kinds
G_MAGNET, G_SOLES, G_LANTERN, G_TANK, G_AEGIS, G_FEATHER, G_CHARM, G_ANCHOR = range(8)   # v2.3-beta14 gear indices

DES_RUNS = [
    [24, 26, 24, 26, 24, 26, 24, 26], [26, 24, 22, 24, 22, 24, 22, 20], [28, 24, 22, 24, 22, 24, 22, 22], [47, 44, 41, 52, 38],
    [24, 22, 20, 22, 20, 22, 20, 18], [55, 48, 42, 55, 38], [24, 22, 20, 22, 20, 22, 20, 18], [44, 42, 40, 50, 38],
    [52, 56, 44, 22, 20], [20, 16, 15, 16, 15, 16, 15, 16, 30], [24, 22, 20, 22, 20, 22, 20, 18], [50, 52, 48, 51, 42],
    [24, 22, 20, 22, 20, 22, 20, 18], [24, 22, 20, 22, 20, 22, 20, 18], [46, 50, 40, 24, 22, 20], [42, 44, 39, 46, 38],
    [48, 52, 40, 22, 20, 18], [24, 22, 20, 22, 20, 22, 20, 18], [20, 18, 16, 18, 16, 18, 16, 14, 12], [43, 39, 36, 116],
]
DES_PITS = [
    [8, 10, 8, 11, 8, 10, 9], [7, 10, 8, 11, 9, 10, 8], [7, 9, 8, 10, 9, 11, 8], [11, 12, 11, 7],
    [9, 11, 9, 12, 10, 11, 9], [7, 12, 26, 6], [8, 10, 9, 11, 9, 10, 8], [12, 12, 11, 10],
    [6, 18, 10, 11], [11, 12, 11, 12, 11, 12, 11, 12], [9, 11, 9, 12, 10, 11, 9], [6, 32, 7, 8],
    [9, 11, 9, 12, 10, 11, 9], [8, 10, 9, 11, 9, 10, 8], [8, 19, 10, 11, 9], [12, 12, 12, 11],
    [7, 25, 10, 11, 9], [8, 10, 9, 11, 9, 10, 8], [11, 12, 11, 12, 11, 12, 11, 10], [12, 12, 12],
]
LV_REQ = [-1, -1, -1, -1, -1, CH_BOLT, -1, -1, CH_NOVA, -1,
          -1, CH_GEAR, -1, -1, CH_VEX, -1, CH_PAX, -1, -1, -1]
LV_REC = [-1, CH_PAX, CH_GEAR, CH_PAX, CH_BOLT, -1, CH_VEX, CH_NOVA, -1, CH_BOLT,
          CH_PAX, -1, CH_BOLT, CH_NOVA, -1, CH_GEAR, -1, CH_VEX, CH_BOLT, -1]
LV_SPEED = [0.85, 0.95, 1.05, 1.10, 1.00, 1.10, 1.15, 1.20, 1.10, 1.15,
            1.25, 1.30, 1.20, 1.30, 1.35, 1.40, 1.30, 1.35, 1.45, 1.55]
BOSS_LEVELS = {3, 7, 11, 15, 19}   # Brambleback, Voltclaw, Galehawk, Forgemaster, King Gear

def design_char(idx):
    if LV_REQ[idx] >= 0: return LV_REQ[idx]
    if LV_REC[idx] >= 0: return LV_REC[idx]
    return CH_PAX

def ping01(t):
    f = t - math.floor(t)
    return f * 2 if f < 0.5 else 2 - f * 2

# ---------------- world objects ----------------
class Plat:
    __slots__ = ('x', 'y', 'w', 'dyn', 'baseX', 'baseY', 'phase', 'prevDx', 'prevDy',
                 'convDir', 'cracked', 'broken', 'ghost')
    def __init__(s, x, y, w, dyn=0, variant=0, cracked=False, ghost=False):
        s.x, s.y, s.w = x, y, w
        s.dyn = dyn; s.baseX, s.baseY = x, y
        s.phase = (x + y) * 0.37
        s.prevDx = s.prevDy = 0.0
        s.convDir = -1.0 if variant == 1 else 1.0
        s.cracked, s.broken, s.ghost = cracked, False, ghost

class Enemy:
    __slots__ = ('kind', 'x', 'surfY', 'dir', 'speed', 'minX', 'maxX', 'state', 'stateT',
                 'subT', 'phase', 'hopY', 'hopVy', 'hopVx', 'hopAir', 'vy', 'airborne',
                 'sL', 'sR', 'ridePlat', 'slideV', 'deadVy', 'deadDy')
    def feetY(s, t):
        if s.kind == EK_HOPPER: return s.hopY
        if s.kind == EK_WINGED: return s.surfY + math.sin(t * 2.1 + s.phase) * 1.1
        return s.surfY
    def turtle(s): return (EK_WALKER <= s.kind <= EK_WINGED) or s.kind == EK_CHARGER

class Haz:
    __slots__ = ('kind', 'x', 'y', 'w', 'phase', 'bossHz')
    def __init__(s, kind, x, y, w, phase=0.0, bossHz=0):
        s.kind, s.x, s.y, s.w, s.phase, s.bossHz = kind, x, y, w, phase, bossHz

# ---------------- v2.3-beta14: exploration objects ----------------
class DoorS:
    __slots__ = ('x', 'y', 'room_id', 'is_exit')
    def __init__(s, x, y, room_id, is_exit):
        s.x, s.y, s.room_id, s.is_exit = x, y, room_id, is_exit
class ChestS:
    __slots__ = ('x', 'y', 'reward', 'param', 'opened')
    def __init__(s, x, y, reward, param):
        s.x, s.y, s.reward, s.param, s.opened = x, y, reward, param, False
class ShardS:
    __slots__ = ('x', 'y', 'bit', 'got')
    def __init__(s, x, y, bit):
        s.x, s.y, s.bit, s.got = x, y, bit, False
class TubeS:
    __slots__ = ('x', 'y', 'variant', 'world', 'pair', 'veiled')
    def __init__(s, x, y, variant, world=False, veiled=False):
        s.x, s.y, s.variant, s.world, s.veiled = x, y, variant, world, veiled
        s.pair = None

# authorRoom ports (room-local coords, x 0..54; the shell — ground
# 0..54, ceiling plat at GY-24, wall solids at 0 and 51, exit door at
# local 3 — is added by Sim.enter_room). Item kinds: plat (x, y, w),
# spikes (x, w), vent (x), saw (x, y), shard (x, y, bit), chest
# (x, y, reward, param), spring (x), enemy (x, y, kind, rng),
# coin (x, y), tube (x, variant).
ROOMS = {
 1: [('spikes', 20, 16),
     ('plat', 16, GY - 5, 7), ('plat', 24, GY - 10, 7), ('plat', 31, GY - 15, 7), ('plat', 38, GY - 19.5, 10),
     ('plat', 40, GY - 14, 8),   # v2.3-beta26: the spring bridge — a second way to the top
     ('shard', 27, GY - 10, 2), ('chest', 41, GY - 19.5, 0, G_SOLES), ('spring', 44),
     ('enemy', 47, GY, EK_WALKER, 2),
     ('coin', 18, GY - 6.5), ('coin', 20, GY - 6.5), ('coin', 22, GY - 6.5),
     ('coin', 33, GY - 16.5), ('coin', 35, GY - 16.5), ('coin', 37, GY - 16.5),
     ('coin', 41, GY - 21), ('coin', 43, GY - 21), ('coin', 45, GY - 21)],
 6: [('vent', 16), ('vent', 30), ('vent', 42),
     ('spikes', 22, 6), ('spikes', 36, 5), ('saw', 24, GY - 4.5),
     ('plat', 20, GY - 5.5, 6), ('plat', 34, GY - 5.5, 6),
     ('shard', 37, GY - 5.5, 2), ('enemy', 26, GY, EK_WALKER, 3),
     ('chest', 47, GY, 0, G_TANK),
     ('coin', 21, GY - 7), ('coin', 23, GY - 7), ('coin', 25, GY - 7),
     ('coin', 43, GY - 2.5), ('coin', 45, GY - 2.5), ('coin', 47, GY - 2.5)],
 9: [('enemy', 20, GY, EK_WALKER, 5), ('enemy', 34, GY, EK_WALKER, 5),
     ('plat', 24, GY - 5, 8), ('plat', 36, GY - 10, 8), ('plat', 24, GY - 15, 8),
     ('enemy', 39, GY - 10, EK_SPIKY, 1.5), ('spring', 46),
     ('chest', 27, GY - 15, 1, 2), ('chest', 47, GY, 3, 30),
     ('coin', 26, GY - 6.5), ('coin', 28, GY - 6.5), ('coin', 30, GY - 6.5),
     ('coin', 26, GY - 16.5), ('coin', 28, GY - 16.5), ('coin', 30, GY - 16.5)],
 13: [('plat', 20, GY - 6, 8), ('plat', 34, GY - 6, 8),
      ('coin', 25, GY - 8), ('coin', 27, GY - 8), ('coin', 29, GY - 8)],
 17: [('plat', 18, GY - 6, 7), ('plat', 30, GY - 9, 7), ('plat', 40, GY - 6, 7),
      ('coin', 31, GY - 11), ('coin', 33, GY - 11), ('coin', 35, GY - 11),
      ('tube', 46, 10)],
}

def pair_tubes(w):
    for t in w.tubes:
        t.pair = None
        if t.world: continue
        best = None; bd = 1e18
        for o in w.tubes:
            if o is t or o.world or o.variant != t.variant: continue
            d = abs(o.x - t.x)
            if d < bd: bd = d; best = o
        t.pair = best

class World:
    def __init__(s):
        s.segs = []; s.plats = []; s.solids = []; s.springs = []   # springs: (x, y)
        s.hazards = []; s.enemies = []; s.climbs = []              # climbs: [x0, top, x1, bot]
        s.gates = []                                               # (kind, x0, x1)
        s.powers = []                                              # [kind, x, y, got]
        s.coins = []                                               # [x, y, got] (v2.2-beta5)
        s.blocks = []                                              # [x, y, used] Nexus blocks (v2.2-beta5)
        s.boss = None                                              # boss spec dict (v2.2-beta5)
        s.bossGateX = None
        s.flagX = WW - 5.5
        # v2.3-beta14: exploration objects (authorSecrets / authorTubes ports)
        s.doors = []; s.tubes = []; s.chests = []; s.shards = []

# ---------------- bosses (v2.2-beta5: updateBoss port) ----------------
# BOSS_CFG rows mirror GameView exactly: maxHp, bodyW, bodyH, drawH,
# walk, charge, telegraph, stun. Row 0 is King Gear — his live numbers
# come from the phase helpers (boss_phase), never from the row.
BOSS_CFG = [
    [9, 8,   7,   7.9, 3.4, 24, 0.7,  3.0],   # 0 KING GEAR
    [5, 5.5, 5.3, 5.3, 3.0, 20, 0.8,  3.2],   # 1 BRAMBLEBACK
    [6, 5.5, 5.3, 5.3, 4.4, 24, 0.7,  2.8],   # 2 VOLTCLAW
    [6, 5.5, 5.3, 5.3, 5.5, 24, 1.0,  3.0],   # 3 GALEHAWK (v2.3-beta25: telegraph 0.8 -> 1.0)
    [7, 5.5, 5.3, 5.3, 3.8, 26, 0.65, 2.6],   # 4 FORGEMASTER
]
BOSS_KG, BOSS_BRAMBLE, BOSS_VOLT, BOSS_GALE, BOSS_FORGE = range(5)

class Boss:
    __slots__ = ('present', 'active', 'dead', 'cfg', 'maxHp', 'hp', 'bodyW', 'bodyH',
                 'x', 'vy', 'yOff', 'dir', 'st', 'stT', 'invulnT', 'cycles', 'teleN',
                 'chargesLeft', 'tossT', 'tossN', 'tossRelT', 'slamPh', 'slamTgtX',
                 'minionT', 'ocT', 'vineT', 'galeCycles', 'gustT', 'windForce',
                 'windWarn', 'mastX', 'heatT', 'flareT', 'flareHit',
                 'arenaX0', 'arenaX1', 'gateX', 'wallX')
    def top(s): return GY - s.bodyH
    def cx(s): return s.x + s.bodyW / 2.0

# ---------------- level generation (genWide port) ----------------
def build_level(idx, blocks='new'):
    """genWide + authorLevel + auto-aid pass, runtime objects only."""
    w = World()
    runs, pits_w = DES_RUNS[idx], DES_PITS[idx]
    segs, pits = [], []
    x = 0.0
    for i, r in enumerate(runs):
        x1 = WW if i == len(runs) - 1 else min(WW, x + r)
        segs.append([x, x1])
        if i == len(runs) - 1 or x1 >= WW: break
        pw = pits_w[min(i, len(pits_w) - 1)]
        pits.append([x1, x1 + pw])
        x = x1 + pw
        if x >= WW - 14:
            segs[-1][1] = WW
            break
    w.segs = segs
    SX0 = lambda i: segs[i][0]; SX1 = lambda i: segs[i][1]
    PX0 = lambda i: pits[i][0]; PX1 = lambda i: pits[i][1]
    plats = []   # (Plat, authored?) for the power-up pass (dPlats)
    # v2.2-beta5: DETERMINISTIC coin placement (dCoins / dCoinsAbs ports +
    # the pit-arc pass). The 55%-random plat coin lines and the random
    # Nexus block spots ride Java's seeded Random and are NOT ported —
    # the phone has a few more coins than the sim; documented, and it can
    # only make the sim's collecting numbers conservative.
    def dcoins(cx, y, n):
        for i in range(n):
            w.coins.append([cx + (i - (n - 1) / 2.0) * 2.0, y, False])
    for (p0, p1) in pits:
        dcoins((p0 + p1) / 2.0, GY - 3.6, 3)   # coin arcs over pits (genWide pass)

    def plat(x, y, wd, dyn=0, variant=0, cracked=False, ghost=False, authored=True):
        p = Plat(x, y, wd, dyn, variant, cracked, ghost)
        w.plats.append(p)
        if authored: plats.append(p)
        return p
    def tier(seg, frac, dy, wd):
        sx = SX0(seg) + frac * max(4.0, (SX1(seg) - SX0(seg)) - wd)
        return plat(sx, GY - dy, wd)
    def solid(x, topY): w.solids.append((x, topY))
    def stack(x, n):
        for i in range(n): solid(x, GY - 3.0 * (i + 1))
    def spring(x, y): w.springs.append((x, y))
    def enemy(x, y, kind, rng):
        e = make_enemy(x, y, kind, rng, LV_SPEED[idx], w)
        w.enemies.append(e); return e
    def enemy_seg(seg, frac, kind):
        ex = SX0(seg) + frac * max(6.0, SX1(seg) - SX0(seg) - 8)
        rng = min((SX1(seg) - SX0(seg) - 8) / 2.0, 13)
        return enemy(ex, GY, kind, rng)
    def haz(otype, x, y, wd):
        kind = {8: 0, 9: 1, 11: 3}[otype] if otype != 10 else 2
        if otype == 10:   # O_SAW: w from variant (0 in authoring) -> 6, phase 0
            w.hazards.append(Haz(2, x, y, 6, 0.0))
        else:
            w.hazards.append(Haz(kind, x, y, wd, (x * 0.7) % 2.6))
    def mover(x, dy, wd, variant):
        return plat(x, GY - dy, wd, dyn=2 if variant == 1 else 1, variant=variant)
    def conveyor(seg, frac, dy, wd, variant):
        cx = SX0(seg) + frac * max(4.0, (SX1(seg) - SX0(seg)) - wd)
        return plat(cx, GY - dy, wd, dyn=3, variant=variant)
    def chain(pit):
        ps, pe = PX0(pit), PX1(pit); pw = pe - ps
        if pw <= 9: plat(ps + 1, GY - 4.2, int(pw) - 2)
        else:
            plat(ps + 0.5, GY - 4.2, 4); plat(pe - 4.5, GY - 4.2, 4)
    def ferry(pit):
        ps, pw = PX0(pit), PX1(pit) - PX0(pit)
        mover(ps + pw / 2 - 3, 3.2, 6, 0)
    def bridge(pit):
        ps, pw = PX0(pit), PX1(pit) - PX0(pit)
        # stairs: 3 ghost steps up at ps-6, then the bridge plat
        for i in range(3):
            sw = 6 / 3.0
            plat(ps - 6 + sw * i, GY - 3.0 * ((i + 1) / 3.0), sw + 0.1, ghost=True, authored=False)
        plat(ps - 2, GY - 3.4, int(pw) + 4)
    def spring_aid(pit): spring(PX0(pit) - 3.4, GY)
    def sky_route(seg, off):
        bx = SX0(seg) + off
        plat(bx, GY - 5.5, 8); spring(bx + 2.5, GY - 5.5)
        plat(bx + 8, GY - 15.5, 10); plat(bx + 20, GY - 15.5, 9)
        dcoins(bx + 13, GY - 16.9, 3); dcoins(bx + 24.5, GY - 16.9, 3)
    def stairs(x, base_y):
        # dStairs port: three ghost treads climbing +1 each (as bridge's)
        for i in range(3):
            plat(x + 2 * i, base_y - (i + 1), 2.1, ghost=True, authored=False)
    def steps(x, dy, wd, n, dx, ddy):
        for i in range(n): plat(x + i * dx, GY - (dy + i * ddy), wd)
    def tower(sx):
        spring(sx, GY)
        plat(sx - 1, GY - 11.5, 8); plat(sx + 6, GY - 16.5, 8); plat(sx + 13, GY - 21, 12)
    def boss_spec(cfg, gate, ax0, ax1, home, wall, mast=-999.0):
        w.boss = {'cfg': cfg, 'gate': gate, 'ax0': ax0, 'ax1': ax1,
                  'home': home, 'wall': wall, 'mast': mast}
    def climb(x, h): w.climbs.append([x, GY - h, x + 3, GY])
    def gate(kind, x0, x1): w.gates.append((kind, x0, x1))
    def boss_arena(gateX, wallX):
        w.bossGateX = gateX
        stack(wallX, 3)

    # ---- authorLevel(idx) — v2.3-beta2: the vertical redesign ----
    if idx == 0:
        tier(0, 0.45, 5.1, 10); chain(0); steps(38, 5, 8, 3, 9, 5)
        spring(108, GY); plat(119, GY - 12, 13); stack(150, 2); chain(4)
        steps(176, 5, 8, 2, 9, 5); ferry(5); steps(208, 5, 8, 2, 9, 5)
        enemy_seg(0, 0.62, EK_WALKER); enemy(50, GY - 10, EK_WALKER, 3)
        enemy_seg(2, 0.4, EK_HOPPER); enemy_seg(4, 0.5, EK_WALKER); enemy_seg(7, 0.3, EK_WALKER)
    elif idx == 1:
        stairs(38, GY); steps(45, 8, 8, 2, 9, 0)
        spring(72, GY); plat(83, GY - 12, 13)
        steps(102, 5, 8, 2, 9, 5); plat(121, GY - 10, 10)
        tier(4, 0.35, 5.1, 9); chain(4); steps(168, 5, 8, 3, 9, 5)
        enemy_seg(0, 0.55, EK_WALKER); enemy(124, GY - 10, EK_WALKER, 3)
        enemy_seg(3, 0.5, EK_HOPPER); enemy_seg(4, 0.4, EK_WALKER); enemy_seg(6, 0.5, EK_SPEEDER)
    elif idx == 2:
        steps(8, 5, 8, 2, 9, 5); tier(1, 0.4, 5.1, 9); chain(1)
        spring(74, GY); plat(85, GY - 12, 13); bridge(3)
        steps(136, 5, 8, 2, 9, 5); ferry(5); steps(202, 5, 8, 2, 9, 5)
        enemy_seg(0, 0.3, EK_WALKER); enemy_seg(0, 0.55, EK_WALKER); enemy_seg(0, 0.8, EK_WALKER)
        enemy_seg(2, 0.45, EK_SPEEDER); enemy_seg(3, 0.5, EK_WALKER)
        enemy_seg(5, 0.5, EK_WALKER); enemy_seg(6, 0.5, EK_HOPPER)
    elif idx == 3:
        stairs(8, GY); steps(16, 8, 9, 2, 11, 5); plat(39, GY - 13, 9)
        spring(64, GY); plat(75, GY - 13, 13); plat(89, GY - 13, 12)
        steps(120, 5, 8, 3, 10, 5); plat(150, GY - 15, 9)
        tier(3, 0.18, 5.1, 9)
        haz(10, SX0(2) + 14, GY, 2)
        enemy_seg(0, 0.42, EK_WALKER); enemy(30, GY - 13, EK_WALKER, 3)
        enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.3, EK_HOPPER); enemy_seg(3, 0.55, EK_CHARGER)
        a0 = SX0(3)
        boss_arena(a0 + 46, a0 + 90)
        boss_spec(1, a0 + 46, a0 + 52, a0 + 76, a0 + 70, a0 + 90)   # BRAMBLEBACK
        dcoins(a0 + 62.5, GY - 8.8, 3); dcoins(a0 + 71.5, GY - 8.8, 3)
        plat(a0 + 51, GY, 10); solid(a0 + 48, GY - 3); solid(a0 + 50, GY - 3); solid(a0 + 50, GY - 6)
        plat(a0 + 59, GY - 6.8, 7); solid(a0 + 86, GY - 3); solid(a0 + 83, GY - 3); solid(a0 + 83, GY - 6)
        plat(a0 + 68, GY - 6.8, 7)
    elif idx == 4:
        chain(0); steps(38, 5, 8, 2, 9, 5)
        mover(76, 10, 7, 1); plat(84, GY - 16, 8)
        tier(3, 0.35, 5.1, 9); ferry(3)
        steps(133, 5, 8, 2, 9, 5); steps(164, 5, 8, 2, 9, 5)
        spring(196, GY); plat(207, GY - 12, 13)
        haz(9, SX0(1) + 6, GY, 2); haz(9, SX0(1) + 16, GY, 2)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(3, 0.5, EK_HOPPER)
        enemy_seg(5, 0.5, EK_BOT); enemy_seg(6, 0.4, EK_WALKER)
    elif idx == 5:
        dcoins((PX0(2) + PX1(2)) / 2.0, GY - 6.5, 5)   # the hover line of coins
        spring(8, GY); plat(20, GY - 12, 10); plat(32, GY - 7, 8)
        ferry(1); haz(9, SX0(1) + 12, GY, 2); haz(9, SX0(1) + 26, GY, 2)
        steps(68, 5, 8, 3, 10, 5); plat(102, GY - 15, 12)
        plat(SX1(2) - 5, GY - 2.0, 5)
        gate(GK_HOVER, PX0(2) - 4, PX1(2) + 2)
        tower(206); plat(234, GY - 10, 8)
        enemy_seg(0, 0.5, EK_WALKER); enemy_seg(3, 0.45, EK_BOT)
        enemy_seg(3, 0.75, EK_WALKER); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 6:
        spring(6, GY); plat(18, GY - 10, 13); chain(1)
        conveyor(2, 0.15, 5.1, 12, 0); steps(76, 10, 7, 1, 9, 5)
        mover(102, 10, 7, 1); plat(110, GY - 16, 8)
        bridge(4); steps(160, 5, 8, 2, 9, 5); tier(6, 0.4, 5.1, 9)
        enemy_seg(0, 0.5, EK_WALKER); enemy_seg(1, 0.5, EK_CHARGER)
        enemy_seg(3, 0.45, EK_HOPPER); enemy_seg(5, 0.45, EK_SPEEDER); enemy_seg(6, 0.45, EK_WALKER)
    elif idx == 7:
        steps(6, 5, 9, 3, 11, 5); plat(40, GY - 15, 9)
        spring(60, GY); plat(71, GY - 13, 13); plat(86, GY - 13, 12)
        steps(116, 5, 9, 3, 11, 5); plat(149, GY - 15, 9); plat(171, GY - 8, 9)
        haz(10, SX0(3) + 26, GY, 2)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.78, EK_HOPPER)
        enemy_seg(2, 0.5, EK_WALKER); enemy_seg(3, 0.55, EK_SPIKY)
        a0 = SX0(3)
        boss_arena(a0 + 46, a0 + 90)
        boss_spec(2, a0 + 46, a0 + 52, a0 + 76, a0 + 70, a0 + 90)   # VOLTCLAW
        dcoins(a0 + 62.5, GY - 8.8, 3); dcoins(a0 + 71.5, GY - 8.8, 3)
        plat(a0 + 49, GY, 12); solid(a0 + 48, GY - 3); solid(a0 + 50, GY - 3); solid(a0 + 50, GY - 6)
        plat(a0 + 59, GY - 6.8, 7); solid(a0 + 86, GY - 3); solid(a0 + 83, GY - 3); solid(a0 + 83, GY - 6)
        plat(a0 + 68, GY - 6.8, 7)
    elif idx == 8:
        dcoins(SX0(0) + 31.5, GY - 9.6, 3)
        steps(6, 5, 9, 2, 11, 5)
        climb(SX0(0) + 30, 8); climb(SX0(1) + 42, 15)
        plat(SX0(1) + 42, GY - 15.0, 32)
        gate(GK_CLIMB, SX0(1) + 40, PX1(1) + 2)
        tier(2, 0.15, 5.1, 8); chain(2); steps(190, 5, 8, 2, 9, 5); tier(4, 0.4, 5.1, 10)
        enemy_seg(0, 0.7, EK_WALKER); enemy_seg(2, 0.15, EK_HOPPER)
        enemy_seg(3, 0.5, EK_WALKER); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 9:
        ferry(0); steps(34, 5, 7, 2, 8, 5)
        plat(60, GY - 5, 8); mover(68, 11, 6, 1); plat(76, GY - 16, 9)
        tier(3, 0.4, 5.1, 8); ferry(3); steps(116, 5, 7, 2, 8, 5)
        sky_route(5, 4); chain(6); steps(196, 5, 7, 2, 8, 5)
        enemy_seg(6, 0.5, EK_WALKER); enemy_seg(8, 0.35, EK_WALKER)
    elif idx == 10:
        spring_aid(0)
        tier(1, 0.25, 5.1, 8); tier(1, 0.6, 10.2, 8)
        steps(70, 5, 8, 2, 9, 5)
        spring(100, GY); plat(111, GY - 12, 13)
        steps(133, 5, 8, 2, 9, 5); steps(164, 5, 8, 2, 9, 5); steps(196, 5, 8, 2, 9, 5)
        enemy((PX0(1) + PX1(1)) / 2 - 2.2, GY - 6.5, EK_WINGED, 7)
        enemy((PX0(3) + PX1(3)) / 2 - 2.2, GY - 6.5, EK_WINGED, 6)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.5, EK_CHARGER)
        enemy_seg(4, 0.5, EK_HOPPER); enemy_seg(5, 0.45, EK_WALKER)
    elif idx == 11:
        steps(6, 5, 9, 3, 11, 5); plat(41, GY - 15, 8); steps(62, 5, 9, 2, 11, 5)
        plat(PX0(1), GY, 14, cracked=True)   # v2.3 gate fix: crack 16 -> 14 (open span 18)
        plat(PX0(1), GY + 3.5, 23)           # v2.3-beta23: plat extends past the crack's end so a drop off the crack lands on it
        spring(PX0(1) + 12.5, GY + 3.5)      # the pound route's exit spring (unchanged — the drop lands on it)
        spring(PX0(1) + 20.5, GY + 3.5)      # v2.3-beta23: the fall-in route's exit spring, at the plat's end
        gate(GK_POUND, PX0(1) - 2, PX1(1) + 2)
        spring(146, GY); plat(157, GY - 12, 13); plat(172, GY - 17, 9); plat(183, GY - 17, 8)
        haz(9, SX0(2) + 22, GY, 2)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.6, EK_WALKER)
        dcoins(PX0(1) + 7, GY + 2.0, 3)
        a0 = SX0(3)
        boss_arena(a0 + 4, a0 + 48)
        boss_spec(3, a0 + 4, a0 + 10, a0 + 34, a0 + 28, a0 + 48, mast=a0 + 23)   # GALEHAWK
        dcoins(a0 + 16.5, GY - 8.8, 3); dcoins(a0 + 33.5, GY - 8.8, 3)
        solid(a0 + 23, GY - 3); solid(a0 + 23, GY - 6)
        solid(a0 + 8, GY - 3); solid(a0 + 10, GY - 3); solid(a0 + 10, GY - 6)
        solid(a0 + 46, GY - 3); solid(a0 + 43, GY - 3); solid(a0 + 43, GY - 6)
        plat(a0 + 13, GY - 6.8, 7); plat(a0 + 30, GY - 6.8, 7)
        spring(a0 + 61, GY)
        enemy_seg(4, 0.35, EK_WALKER)
    elif idx == 12:
        chain(0); steps(36, 5, 9, 2, 9, 5)
        spring(69, GY); plat(80, GY - 12, 13)
        conveyor(3, 0.2, 5.1, 12, 0); plat(108, GY - 10, 14)
        steps(133, 5, 8, 2, 9, 5); steps(164, 5, 8, 2, 9, 5)
        ferry(5); steps(196, 5, 8, 2, 9, 5)
        haz(9, SX0(1) + 3, GY, 2); haz(9, SX0(1) + 11, GY, 2); haz(9, SX0(1) + 18, GY, 2)
        haz(10, SX0(2) + 10, GY, 2)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.8, EK_WALKER)
        enemy_seg(3, 0.55, EK_CHARGER); enemy_seg(5, 0.5, EK_WALKER)
    elif idx == 13:
        chain(0)
        mover(44, 8, 7, 1); plat(52, GY - 14, 8)
        spring(68, GY); plat(79, GY - 13, 13)
        mover(113, 8, 7, 1); plat(122, GY - 14, 8)
        steps(130, 5, 8, 2, 9, 5); plat(160, GY - 5.1, 24); steps(191, 5, 8, 2, 9, 5)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.5, EK_HOPPER)
        enemy_seg(2, 0.45, EK_WALKER); enemy_seg(3, 0.5, EK_BOT); enemy_seg(5, 0.5, EK_SPEEDER)
    elif idx == 14:
        dcoins((PX0(1) + PX1(1)) / 2.0, GY - 3.0, 4)
        gate(GK_DASH, PX0(1) - 2, PX1(1) + 2)
        enemy((PX0(1) + PX1(1)) / 2 - 2.2, GY - 6.5, EK_WINGED, 5)
        tier(0, 0.4, 5.1, 10); steps(28, 5, 9, 2, 11, 5); chain(0)
        ferry(2); steps(177, 5, 8, 2, 9, 5); plat(196, GY - 10, 8); tier(4, 0.4, 5.1, 9)
        enemy_seg(2, 0.5, EK_CHARGER); enemy_seg(3, 0.55, EK_SPIKY)
        enemy_seg(4, 0.45, EK_BOT); enemy_seg(5, 0.5, EK_WALKER)
    elif idx == 15:
        steps(6, 5, 9, 3, 11, 5); plat(39, GY - 15, 9)
        conveyor(1, 0.2, 5.1, 12, 0); steps(74, 10, 9, 2, 11, 0)
        spring(122, GY); plat(133, GY - 13, 13); plat(148, GY - 13, 9)
        haz(10, SX0(2) + 16, GY, 2)
        enemy_seg(0, 0.55, EK_BOT); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.55, EK_BOT)
        a0 = SX0(3)
        boss_arena(a0 + 4, a0 + 43)
        boss_spec(4, a0 + 4, a0 + 10, a0 + 34, a0 + 28, a0 + 43)   # THE FORGEMASTER
        dcoins(a0 + 20.5, GY - 8.8, 3); dcoins(a0 + 29.5, GY - 8.8, 3)
        solid(a0 + 6, GY - 3); solid(a0 + 8, GY - 3); solid(a0 + 8, GY - 6)
        solid(a0 + 37, GY - 3); solid(a0 + 40, GY - 3); solid(a0 + 37, GY - 6)
        plat(a0 + 17, GY - 6.8, 7); plat(a0 + 26, GY - 6.8, 7)
        spring(a0 + 59, GY)
        enemy_seg(4, 0.5, EK_WALKER)
    elif idx == 16:
        plat(PX0(1) + 3, GY - 10.5, 14)   # v2.3: ledge 9 -> 10.5 (see GameView case 16)
        gate(GK_DOUBLE, PX0(1) - 2, PX1(1) + 2)
        tier(0, 0.4, 5.1, 10); steps(28, 10, 9, 2, 10, 5)
        chain(2); steps(186, 5, 8, 2, 9, 5); plat(205, GY - 10, 9); plat(217, GY - 5, 7); plat(232, GY - 5.1, 13)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.5, EK_HOPPER)
        enemy_seg(3, 0.55, EK_WALKER); enemy_seg(5, 0.45, EK_BOT)
    elif idx == 17:
        ferry(0); steps(36, 5, 8, 2, 9, 5); bridge(2)
        spring(97, GY); plat(108, GY - 12, 13); spring_aid(4)
        steps(159, 5, 8, 2, 9, 5); tier(6, 0.3, 5.1, 8); plat(198, GY - 10, 7)
        haz(10, SX0(2) + 6, GY, 2); haz(9, SX0(3) + 16, GY, 2)
        enemy_seg(0, 0.6, EK_CHARGER); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.55, EK_SPIKY)
        enemy_seg(3, 0.5, EK_BOT); enemy_seg(5, 0.5, EK_SPEEDER)
    elif idx == 18:
        steps(4, 5, 7, 3, 7, 5); tier(1, 0.4, 5.1, 7); chain(1)
        spring(64, GY); plat(75, GY - 13, 13)
        mover(94, 10, 6, 1); plat(102, GY - 16, 8)
        steps(121, 5, 7, 2, 8, 5); steps(149, 5, 7, 2, 8, 5)
        tier(6, 0.4, 5.1, 7); ferry(6); steps(204, 5, 7, 2, 8, 5)
        haz(10, SX0(2) + 9, GY, 2); haz(10, SX0(8) + 12, GY, 1)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.5, EK_SPIKY)
        enemy_seg(4, 0.5, EK_CHARGER); enemy_seg(6, 0.5, EK_BOT)
    elif idx == 19:
        steps(6, 5, 9, 3, 11, 5); plat(40, GY - 15, 9)
        chain(0); ferry(1); sky_route(1, 5)
        steps(112, 5, 9, 2, 11, 5); plat(126, GY - 17, 9); bridge(2)
        enemy_seg(0, 0.6, EK_CHARGER); enemy_seg(1, 0.5, EK_SPIKY); enemy_seg(2, 0.55, EK_BOT)
        a0 = SX0(3)
        boss_arena(a0 + 54, a0 + 104)
        boss_spec(0, a0 + 54, a0 + 60, a0 + 94, a0 + 88, a0 + 104)   # KING GEAR
        dcoins(a0 + 64.5, GY - 10.5, 3); dcoins(a0 + 89.5, GY - 10.5, 3)
        dcoins(a0 + 77, GY - 15.0, 3); dcoins(a0 + 30, GY - 5.1, 4)
        solid(a0 + 56, GY - 3); solid(a0 + 58, GY - 3); solid(a0 + 58, GY - 6)
        plat(a0 + 61, GY - 8.5, 8)
        solid(a0 + 100, GY - 3); solid(a0 + 97, GY - 3); solid(a0 + 97, GY - 6)
        plat(a0 + 86, GY - 8.5, 8)
        mover(a0 + 77, 13.0, 6, 0)
        spring(a0 + 79, GY)
        plat(a0 + 74, GY - 6, 8, cracked=True)
        spring(a0 + 104 + 2.5, GY)

    # ---- auto-aid pass: remaining 8..12.5 pits get a deterministic aid ----
    for i in range(len(pits)):
        pw = pits[i][1] - pits[i][0]
        if pw <= 7.5 or pw > 12.5: continue
        gated = any(g[2] > pits[i][0] - 2 and g[1] < pits[i][1] + 2 for g in w.gates)
        if gated or aid_near(w, pits[i][0], pits[i][1]): continue
        aid = (idx * 3 + i) % 4
        if aid == 0: chain(i)
        elif aid == 1: ferry(i)
        elif aid == 2: spring_aid(i)
        else: bridge(i)

    # ---- power-ups: 4-5 per level, kinds cycle STAR/BERRY/HEART/BERRY/STAR ----
    nPw = 4 + (idx % 2)
    kinds = [PW_STAR, PW_BERRY, PW_HEART, PW_BLOOM, PW_STAR]   # v2.3: slot 4 is the bloom
    for i in range(nPw):
        tx = WW * (0.16 + 0.68 * (0 if nPw == 1 else i / (nPw - 1)))
        px, py, best = tx, GY, 1e9
        for pl in plats:
            cxp = pl.x + pl.w / 2
            if abs(cxp - tx) < best: best = abs(cxp - tx); px, py = cxp, pl.y
        if best > 9:
            py = GY; px = tx
            if not any(sg[0] - 0.4 <= px <= sg[1] + 0.4 for sg in segs):
                for sg in segs:
                    if sg[0] > tx: px = sg[0] + 3; break
        w.powers.append([kinds[i], px, py, False])
    if blocks == 'new': place_blocks(w, idx)          # v2.3-beta4 clearance rule
    elif blocks == 'legacy': place_blocks(w, idx, legacy=True)
    # ---- v2.3-beta14: secrets (authorSecrets / authorTubes ports) ----
    # Added AFTER place_blocks on purpose: the genWide draw replay above
    # must see exactly the world it has always seen (the vault plats are
    # already accounted in _coin_draws), so beta13's block placement —
    # and every baseline built on it — is bit-identical. L3's veiled W0
    # end is carried inert (world tubes are never AUTO goals, so its
    # crack-cover plat geometry is not modelled).
    if idx in (1, 6, 9, 13, 17):
        w.doors.append(DoorS(12.0, GY, 0, False))
    _seeds, _style, _vault = _gen_tables()
    if idx in _vault:
        sx = float(_vault[idx])
        bit = {1: 0, 2: 1, 4: 0, 6: 1, 8: 0, 10: 1, 12: 0, 14: 1, 16: 0, 18: 1}[idx]
        w.springs.append((sx, GY))
        w.plats.append(Plat(sx - 1, GY - 11.5, 8))
        w.plats.append(Plat(sx + 6, GY - 16.5, 8))
        w.plats.append(Plat(sx + 13, GY - 21, 12))
        w.coins.append([sx + 1.5, GY - 6, False])
        w.coins.append([sx + 1.5, GY - 11, False])
        w.coins.append([sx + 1.5, GY - 15.5, False])
        w.shards.append(ShardS(sx + 18, GY - 21, bit))
    if idx == 2:
        w.chests.append(ChestS(248.5, GY - 21, 0, G_LANTERN))
        w.tubes.append(TubeS(106.0, GY, 8, world=True, veiled=True))
    if idx == 4: w.tubes += [TubeS(40.0, GY, 0), TubeS(100.0, GY, 0)]
    if idx == 5: w.tubes.append(TubeS(196.0, GY, 9, world=True))
    if idx == 8: w.tubes.append(TubeS(104.0, GY - 15, 10, world=True))
    if idx == 10:
        w.tubes += [TubeS(36.0, GY, 0), TubeS(70.0, GY, 0), TubeS(244.0, GY - 21, 8, world=True)]
    if idx == 14: w.tubes.append(TubeS(130.0, GY, 9, world=True))
    if idx == 18: w.tubes += [TubeS(36.0, GY, 0), TubeS(180.0, GY, 0)]
    if idx == 19: w.shards.append(ShardS(239.0, GY - 13, 3))
    if idx in (3, 7): w.shards.append(ShardS(segs[3][0] + 71, GY - 6.8, 3))
    if idx == 11: w.shards.append(ShardS(segs[3][0] + 33, GY - 6.8, 3))
    if idx == 15: w.shards.append(ShardS(segs[3][0] + 29, GY - 6.8, 3))
    pair_tubes(w)
    return w

# ---------------- v2.3-beta4: genWide draw replay (Nexus blocks) ----------------
# The phone's genWide draws EVERYTHING from one java.util.Random(seed):
# style picks (authorLevel + authorSecrets + authorTubes), then one
# nextFloat per coin-line plat, then the block pass. The sim never drew
# blocks at all before beta4 — its worlds were block-free, which is why
# the L1 first-star stall (a block embedded in the staircase at the
# star's own height) could not reproduce here. This replay parses the
# draw counts out of GameView.java and replays the exact sequence.
class JavaRandom:
    _MASK = (1 << 48) - 1; _MULT = 0x5DEECE66D; _ADD = 0xB
    def __init__(s, seed): s.s = (seed ^ JavaRandom._MULT) & JavaRandom._MASK
    def _next(s, bits):
        s.s = (s.s * JavaRandom._MULT + JavaRandom._ADD) & JavaRandom._MASK
        return s.s >> (48 - bits)
    def next_int4(s): return (4 * s._next(31)) >> 31   # nextInt(4): (int)((4 * next(31)) >> 31)
    def next_float(s): return s._next(24) / float(1 << 24)

_GEN = None
def _gen_tables():
    """(SEEDS, STYLE_DRAWS, VAULT_SX) parsed from GameView.java. Style
    draws per level = textual dStyle() in the authorLevel case + dTier
    x1 + sum of dSteps n + dTower x3 + dSkyRoute x3 + dVault x3
    (authorSecrets) + dStyle() in the authorTubes case (L3's crack
    plat). verify_ai re-derives the same numbers independently."""
    global _GEN
    if _GEN is not None: return _GEN
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..',
                        'app', 'src', 'com', 'addinteractive', 'supernexus', 'GameView.java')
    src = open(path).read()
    seeds = [int(m.group(1)) for m in re.finditer(r'new LevelDef\("[^"]+",\s*"[^"]+",\s*(\d+)', src)]
    def cases(body):
        parts = re.split(r'(?m)^            case (\d+):', body)
        return {int(parts[i]): parts[i + 1] for i in range(1, len(parts), 2)}
    al = cases(src[src.index('void authorLevel(int idx)'):src.index('void authorLevelV23')])
    asec = cases(src[src.index('void authorSecrets(int idx)'):src.index('void authorTubes(int idx)')])
    atub = cases(src[src.index('void authorTubes(int idx)'):src.index('void dTube')])
    def clean(t): return '\n'.join(l.split('//')[0] for l in t.split('\n'))
    style = {}; vault = {}
    for idx in range(20):
        txt = clean(al[idx])
        n = txt.count('dStyle()') + len(re.findall(r'\bdTier\(', txt))
        for m in re.finditer(r'\bdSteps\(([^)]*)\)', txt):
            n += int(float(m.group(1).split(',')[3].strip().rstrip('f')))
        n += len(re.findall(r'\bdTower\(', txt)) * 3 + len(re.findall(r'\bdSkyRoute\(', txt)) * 3
        sec = clean(asec.get(idx, ''))
        n += len(re.findall(r'\bdVault\(', sec)) * 3
        mv = re.search(r'\bdVault\((\d+)', sec)
        if mv: vault[idx] = int(mv.group(1))
        n += clean(atub.get(idx, '')).count('dStyle()')
        style[idx] = n
    _GEN = (seeds, style, vault)
    return _GEN

def _coin_draws(idx, w):
    """One nextFloat per dPlats plat above the ground line: the sim's
    static non-ghost plats + the secrets plats the sim does not build
    (3 per cloud vault, 1 for L3's tube-cover plat)."""
    seeds, style, vault = _gen_tables()
    n = sum(1 for p in w.plats if p.dyn == 0 and not p.ghost and p.y < GY - 1)
    if idx in vault: n += 3
    if idx == 2: n += 1
    return n

def block_clear(bx, plats, springs, solids=(), arena=None):
    """The beta4 clearance rule (GameView.blockClear mirrors it): a
    block is clear iff its bump span [bx-1.4, bx+4.4] overlaps no plat
    at the block's own height, no spring's launch column, and no
    ground-reachable solid stack's hop zone [sx-7, sx+7] — a block
    hanging over a stack's takeoff column bump-kills the hop the
    stack demands (the L1 seg-4 park: block span ending at 148.8,
    the stack's contact column at 148.7). v2.3-beta5 adds: never
    inside a boss arena (arena = (gate-2, wall+2)) — a head-height
    block roofs the fight's own perch climbs and stomp dives."""
    lo, hi = bx - 1.4, bx + 4.4
    for (px, py, pw) in plats:
        if abs(py - (GY - 5)) < 1.6 and px < hi and px + pw > lo: return False
    for (sx, sy) in springs:
        if sx - 0.8 < hi and sx + 3.8 > lo: return False
    for (sx, sy) in solids:
        if sy >= GY - 9 and sx - 7 < hi and sx + 7 > lo: return False
    if arena is not None and lo < arena[1] and hi > arena[0]: return False
    return True

def place_blocks(w, idx, legacy=False):
    """Replay genWide's draws and place the segment blocks. legacy=True
    replays the pre-beta4 rule (first candidate always kept, fixed-x
    second block unchecked) — the stall fixture's world."""
    seeds, style, vault = _gen_tables()
    r = JavaRandom(seeds[idx])
    for _ in range(style[idx]): r.next_int4()
    for _ in range(_coin_draws(idx, w)): r.next_float()
    plats = [(p.x, p.y, p.w) for p in w.plats if p.dyn == 0 and not p.ghost]
    if idx == 2: plats.append((102.0, GY - 5.1, 12.0))   # authorTubes' crack-cover plat
    springs = list(w.springs)
    solids = list(w.solids)
    arena = None
    if getattr(w, 'boss', None) is not None:
        arena = (w.boss['gate'] - 2, w.boss['wall'] + 2)   # v2.3-beta5: arenas stay block-free
    out = []
    for (a, b) in w.segs:
        ln = b - a
        if legacy:
            out.append([a + 5 + r.next_float() * max(2.0, ln - 12), GY - 5, False])
            if ln > 34: out.append([a + ln * 0.62, GY - 5, False])
            continue
        bx = a + 5 + r.next_float() * max(2.0, ln - 12)
        tries = 0
        while not block_clear(bx, plats, springs, solids, arena) and tries < 4:
            bx = a + 5 + r.next_float() * max(2.0, ln - 12); tries += 1
        if not block_clear(bx, plats, springs, solids, arena):
            bx = -1.0; cand = a + 5
            while cand <= b - 8:
                if block_clear(cand, plats, springs, solids, arena): bx = cand; break
                cand += 2
        if bx >= 0: out.append([bx, GY - 5, False])
        if ln > 34:
            bx2 = a + ln * 0.62
            if not block_clear(bx2, plats, springs, solids, arena):
                bx2 = -1.0
                for off in (2, -2, 4, -4):
                    c = a + ln * 0.62 + off
                    if a + 3 <= c <= b - 6 and block_clear(c, plats, springs, solids, arena): bx2 = c; break
            if bx2 >= 0: out.append([bx2, GY - 5, False])
    w.blocks = out

def legacy_blocks_world(idx):
    """The level as the pre-beta4 phone generated it (old block rule)."""
    return build_level(idx, blocks='legacy')

def aid_near(w, x0, x1):
    for p in w.plats:
        if p.x + max(p.w, 3) > x0 - 2 and p.x < x1 + 2: return True
    for (sx, sy) in w.springs:
        if sx + 3 > x0 - 2 and sx < x1 + 2: return True
    return False

def make_enemy(x, y, kind, rng, dspeed, w):
    e = Enemy()
    e.kind = kind; e.x = x; e.surfY = y; e.phase = x * 0.91
    e.dir = 1; e.state = 0; e.stateT = 0.0; e.subT = 0.0
    e.hopY = y; e.hopVy = 0.0; e.hopVx = 0.0; e.hopAir = False
    e.vy = 0.0; e.slideV = 26.0; e.deadVy = 0.0; e.deadDy = 0.0
    base = 2.2 + ((int(x * 13) % 10) / 10.0) * 1.2
    if kind == EK_SPEEDER: e.speed = base * 2.1 * dspeed
    elif kind == EK_HOPPER: e.speed = base * 1.15 * dspeed
    elif kind == EK_WINGED: e.speed = base * 1.2 * dspeed
    elif kind == EK_CHARGER: e.speed = base * dspeed
    elif kind == EK_BOT: e.speed = 2.4 * dspeed; e.stateT = 2.2
    else: e.speed = base * dspeed
    if rng > 0.5:
        e.minX, e.maxX = x - rng, x + rng
    elif kind == EK_WINGED:
        e.minX, e.maxX = max(0, x - 8), min(WW - 4.4, x + 8)
    elif y >= GY - 0.1:
        e.minX, e.maxX = 1, WW - 5.4
    else:
        e.minX, e.maxX = max(0, x - 3), x + 3
        for pl in w.plats:
            if pl.ghost or pl.dyn != 0: continue
            if abs(pl.y - y) < 0.6 and pl.x - 1 <= x <= pl.x + pl.w:
                e.minX, e.maxX = pl.x, pl.x + pl.w - 4.4; break
        if e.maxX < e.minX: e.maxX = e.minX + 2
    e.x = max(e.minX, min(e.maxX, e.x))
    e.airborne = kind != EK_WINGED
    e.sL, e.sR, e.ridePlat = e.minX, e.maxX + 4.4, None
    return e

# ---------------- simulation engine ----------------
DT = 1.0 / 60.0

class Sim:
    """One attempt at one level with one brain. Mirrors updateLevel's order:
    aiThink -> updateAmbient (movers, enemies) -> hero physics -> hazards ->
    enemy contacts -> flag. Deaths are recorded, not fatal to the object:
    pitFall / heroHurt respawn exactly as the game does; hearts == 0 ends
    the attempt (wipeout)."""
    def __init__(s, idx, brain_factory, hero=None, world=None, gear=None):
        s.idx = idx
        s.w = world if world is not None else build_level(idx)
        s.hero = design_char(idx) if hero is None else hero
        s.brain = brain_factory()
        s.brain.bind(s)
        s.time = 0.0
        s.introT = 0.0; s.introDur = 0.0; s.introWalk = False   # v2.3-beta25: the gate-intro port
        s.hx, s.hy, s.hvx, s.hvy = 5.0, GY, 0.0, 0.0
        s.prevHy = GY; s.prevHx = 5.0; s.onGround = True; s.standPlat = None
        s.gear = set(gear) if gear else set()   # v2.3-beta14: the run's earned set
        s.hearts = 4 if G_TANK in s.gear else 3; s.heartsLost = 0
        s.padL = s.padR = s.padD = s.padBDown = False
        s.jumpHeld = False; s.jumpBufT = 0.0; s.jumpAge = 9.0; s.jumpCut = True
        s.coyoteT = 0.0; s.djUsed = False; s.airDashUsed = False; s.hoverT = HOVER_MAX
        s.climbing = False; s.climbDir = 1; s.climbTop = 0.0; s.climbBot = 0.0; s.climbFaceX = 0.0
        s.pounding = False
        s.dashT = 0.0; s.dashDir = 1; s.dashCdT = 0.0
        s.hFace = True
        s.invT = 0.0; s.starT = 0.0
        s.big = False; s.fire = False; s.fireCdT = 0.0; s.fireballs = []   # v2.3 forms + fire (was the timed bigT)
        s.carrying = None
        s.lastSafeX, s.lastSafeY, s.safeClock = 5.0, GY, 0.0
        s.fallVy, s.fallPrevFeet = 0.0, GY
        s.done = False; s.cleared = False; s.reachedBoss = False; s.wiped = False; s.stalled = False
        s.deaths = {'pit': 0, 'enemy': 0, 'hazard': 0}
        s.kills = 0
        s.maxX = s.hx
        # v2.2-beta5: collecting + boss-fight bookkeeping
        s.coinsGot = 0; s.blocksBumped = 0; s.powersGot = 0
        s.events = []            # boss-fight event log for the fixtures
        s.vineHits = 0; s.flareHits = 0; s.bossContactHits = 0; s.waveHits = 0
        s.boss = None; s.bossShots = []; s.bossWaves = []
        s.aiFails = 0; s.deathPits = []; s.hurtSpots = []; s.stuckT = 0.0
        # v2.3-beta14: exploration state (rooms / tubes / counters)
        s.in_room = False; s.room_id = -1; s.room_x0 = 0.0
        s.room_return = (5.0, GY); s.room_base = None
        s.tube_cd = 0.0; s.room_spark_taken = False
        # v2.3-beta27: the Enemy Arena wave machine (updateRooms port —
        # L14/L18 rooms): wave state, the inter-wave timer, the door
        # lock wall's solids, and the per-attempt "arena already run"
        # flag (Java reads the player's roomDone pref here; an AUTO
        # attempt never sets that pref, so a fresh attempt always
        # faces the waves — the conservative reading).
        s.arena_wave = 0; s.arena_t = 0.0; s.room_lock = []; s.arena_done = False
        s.doorsUsed = 0; s.tubesUsed = 0; s.chestsOpened = 0; s.shardsGot = 0
        if s.w.boss is not None:
            s._init_boss()

    # ---------- boss setup (buildRuntime port) ----------
    def _boss_shell(s, x, y, state):
        e = make_enemy(x, y, EK_WALKER, 0.0, LV_SPEED[s.idx], s.w)
        e.state = state; e.stateT = 12.0
        s.w.enemies.append(e)
        return e

    def _init_boss(s):
        spec = s.w.boss
        b = Boss()
        b.present = True; b.active = False; b.dead = False
        b.cfg = spec['cfg']
        row = BOSS_CFG[b.cfg]
        b.maxHp = b.hp = int(row[0]); b.bodyW = row[1]; b.bodyH = row[2]
        b.x = spec['home']; b.gateX = spec['gate']; b.wallX = spec['wall']
        b.arenaX0 = spec['ax0']; b.arenaX1 = spec['ax1']; b.mastX = spec['mast']
        b.dir = -1; b.yOff = 0.0; b.vy = 0.0; b.invulnT = 0.0
        b.st = 0; b.stT = 0.0; b.cycles = 0; b.teleN = 0; b.chargesLeft = 0
        b.tossT = 1.5; b.tossN = 0; b.tossRelT = 0.0
        b.slamPh = 0; b.slamTgtX = 0.0; b.minionT = 0.0
        b.ocT = 14.0; b.vineT = 6.0
        b.galeCycles = 0; b.gustT = 0.0; b.windForce = 0.0; b.windWarn = False
        b.heatT = 0.0; b.flareT = 0.0; b.flareHit = False
        s.boss = b
        if b.cfg == BOSS_KG:
            a0 = b.gateX - 54.0
            s._boss_shell(a0 + 89.5, GY - 8.5, 1)   # right-perch shell
            s._boss_shell(a0 + 78.0, GY, 1)         # reserve nook shell
            s.w.hazards.append(Haz(2, a0 + 68, GY - 4, 8, 0.0, bossHz=2))
            s.w.hazards.append(Haz(2, a0 + 82, GY - 4, 8, 0.5, bossHz=2))
            s.w.hazards.append(Haz(1, a0 + 70, GY, 2, 0.0, bossHz=3))
            s.w.hazards.append(Haz(1, a0 + 88, GY, 2, 1.3, bossHz=3))
        else:
            s._boss_shell(b.arenaX1 - 2.5, GY - 6.8, 1)   # right-perch shell
            if b.cfg == BOSS_VOLT:
                s._boss_shell(b.arenaX0 + 7.5, GY - 6.8, 1)   # left-perch shell
                b.tossT = 2.0
            if b.cfg == BOSS_GALE:
                s._boss_shell(b.arenaX0 + 6.0, GY, 0)   # the deck turtle walks the lane
        # brain-visible mirrors of the Java fields
        s.aiFails = 0; s.deathPits = []; s.hurtSpots = []
        s.stuckT = 0.0

    # ---------- helpers mirroring GameView ----------
    def over_ground(s, x):
        return any(x >= sg[0] - 0.4 and x <= sg[1] + 0.4 for sg in s.w.segs)
    def seg_at(s, x):
        for sg in s.w.segs:
            if sg[0] - 0.3 <= x <= sg[1] + 0.3: return sg
        return None
    # ---------- v2.3-beta14: rooms / tubes / chests (GameView ports) ----------
    def enter_room(s, door):
        s.room_id = door.room_id
        s.room_x0 = WW + 8.0 + door.room_id * 62.0
        s.room_return = (s.hx, s.hy)
        off = s.room_x0
        w = s.w
        s.room_base = {k: len(getattr(w, k)) for k in
                       ('segs', 'plats', 'solids', 'springs', 'hazards', 'enemies',
                        'coins', 'chests', 'shards', 'doors', 'tubes', 'powers')}
        w.segs.append([off, off + 54.0])
        w.plats.append(Plat(off, GY - 24, 54))
        for i in range(8):
            w.solids.append((off, GY - 3.0 * (i + 1)))
            w.solids.append((off + 51, GY - 3.0 * (i + 1)))
        w.doors.append(DoorS(off + 3, GY, door.room_id, True))
        for it in ROOMS.get(s.idx, []):
            k = it[0]
            if k == 'plat': w.plats.append(Plat(off + it[1], it[2], it[3]))
            elif k == 'spikes': w.hazards.append(Haz(0, off + it[1], GY, it[2], ((off + it[1]) * 0.7) % 2.6))
            elif k == 'vent': w.hazards.append(Haz(1, off + it[1], GY, 2, ((off + it[1]) * 0.7) % 2.6))
            elif k == 'saw': w.hazards.append(Haz(2, off + it[1], it[2], 6, 0.0))
            elif k == 'shard': w.shards.append(ShardS(off + it[1], it[2], it[3]))
            elif k == 'chest': w.chests.append(ChestS(off + it[1], it[2], it[3], it[4]))
            elif k == 'spring': w.springs.append((off + it[1], GY))
            elif k == 'enemy': w.enemies.append(make_enemy(off + it[1], it[2], it[3], it[4], LV_SPEED[s.idx], w))
            elif k == 'coin': w.coins.append([off + it[1], it[2], False])
            elif k == 'tube': w.tubes.append(TubeS(off + it[1], GY, it[2], world=True))
        pair_tubes(w)
        s.in_room = True
        # v2.3-beta27: entering an Enemy Arena room arms wave 1
        # (enterRoom port: L14/L18, room 0, arena not yet done)
        s.arena_wave = 0; s.arena_t = 0.0; s.room_lock = []
        if s.idx in (13, 17) and door.room_id == 0 and not s.arena_done:
            s.arena_wave = 1; s.arena_t = 1.0
        s.hx, s.hy = off + 12.5, GY
        s.hvx = s.hvy = 0.0; s.onGround = True; s.standPlat = None
        s.lastSafeX, s.lastSafeY = s.hx, s.hy
        s.room_spark_taken = False
        s.doorsUsed += 1
    def exit_room(s):
        w = s.w
        for k, n in s.room_base.items(): del getattr(w, k)[n:]
        pair_tubes(w)
        s.in_room = False; s.room_id = -1
        s.arena_wave = 0; s.arena_t = 0.0; s.room_lock = []   # exitRoom port
        s.hx, s.hy = s.room_return
        s.hvx = s.hvy = 0.0; s.onGround = True; s.standPlat = None
        s.lastSafeX, s.lastSafeY = s.hx, s.hy
        s.doorsUsed += 1
    def claim_door(s, door):
        if door.is_exit: s.exit_room()
        else: s.enter_room(door)
    def claim_tube(s, t):
        pr = t.pair
        s.hx, s.hy = pr.x + 0.2, pr.y
        s.hvx = 0.0; s.hvy = 0.0; s.onGround = True; s.standPlat = None
        s.lastSafeX, s.lastSafeY = s.hx, s.hy
        s.tube_cd = 1.0
        s.tubesUsed += 1
    def open_chest(s, c):
        c.opened = True; s.chestsOpened += 1
        if c.reward == 0: s.gear.add(c.param)          # run gear only — no save exists here to touch
        elif c.reward == 1: s.shardsGot += 1
        elif c.reward == 2:
            if not s.room_spark_taken:
                s.room_spark_taken = True
                s.w.powers.append([PW_STAR, c.x + 1.7, c.y, False])
        elif c.reward == 3: s.coinsGot += c.param
    # ---------- v2.3-beta27: the Enemy Arena (updateRooms port) ----------
    def arena_waves(s): return 3 if s.idx == 17 else 2
    def arena_alive(s):
        return sum(1 for e in s.w.enemies
                   if e.state == 0 and s.room_x0 <= e.x < s.room_x0 + 54.0)
    def spawn_room_enemy(s, kind, x):
        s.w.enemies.append(make_enemy(x, GY, kind, 5.0, LV_SPEED[s.idx], s.w))
    def spawn_arena_wave(s, n):
        if n == 1:
            # v2.3-beta27: NO lock wall. Pre-beta27 the wave sealed the
            # exit door behind a full-height wall at +8.2 until the
            # arena cleared — a roach motel if the waves could not be
            # finished (the wave-2 Spiky dies only to a shell or fire).
            # The fair rule, shipped in the Java too: the exit is
            # ALWAYS available; clearing the arena is what buys the
            # reward chests. room_lock stays as an always-empty list
            # so clear_arena/exit keep their shape.
            s.spawn_room_enemy(EK_WALKER, s.room_x0 + 30.0)
            s.spawn_room_enemy(EK_WALKER, s.room_x0 + 44.0)
        elif n == 2:
            s.spawn_room_enemy(EK_WALKER, s.room_x0 + 26.0)
            s.spawn_room_enemy(EK_SPIKY, s.room_x0 + 38.0)
            s.spawn_room_enemy(EK_CHARGER, s.room_x0 + 47.0)
            if s.idx == 17: s.spawn_room_enemy(EK_WALKER, s.room_x0 + 33.0)
        else:
            s.spawn_room_enemy(EK_WALKER, s.room_x0 + 26.0)
            s.spawn_room_enemy(EK_BOT, s.room_x0 + 38.0)
            s.spawn_room_enemy(EK_CHARGER, s.room_x0 + 47.0)
    def clear_arena(s):
        for t in s.room_lock:
            if t in s.w.solids: s.w.solids.remove(t)
        s.room_lock = []
        s.arena_done = True   # per-attempt: AUTO never re-enters a done door
        if s.idx == 13:
            s.w.chests.append(ChestS(s.room_x0 + 38.0, GY, 1, 2))
            s.w.chests.append(ChestS(s.room_x0 + 45.0, GY, 2, 0))
        elif s.idx == 17:
            s.w.chests.append(ChestS(s.room_x0 + 40.0, GY, 0, G_ANCHOR))
    def update_rooms(s, dt):
        if s.in_room and 1 <= s.arena_wave <= 3:
            if s.arena_t > 0:
                s.arena_t -= dt
                if s.arena_t <= 0: s.spawn_arena_wave(s.arena_wave)
            elif s.arena_alive() == 0:
                if s.arena_wave < s.arena_waves():
                    s.arena_wave += 1; s.arena_t = 1.1
                else:
                    s.arena_wave = 9; s.clear_arena()
    def next_seg_start(s, afterX):
        best = WW
        for sg in s.w.segs:
            if sg[0] > afterX + 0.3 and sg[0] < best: best = sg[0]
        return best
    def press_jump(s):
        if s.introT > 0: return   # v2.3-beta25: input locked during the gate intro
        s.jumpBufT = 0.15; s.jumpHeld = True
    def release_jump(s):
        s.jumpHeld = False
    def press_b(s):
        if s.introT > 0: return False   # v2.3-beta25: input locked during the gate intro
        if s.try_shell_b(): return True
        if s.fire and not (s.hero == CH_VEX and not s.onGround):   # v2.3: B shoots while fire-powered (Vex keeps his air dash)
            s.shoot_fireball(); return True
        if s.hero == CH_VEX:
            s.start_dash(); return True
        s.padBDown = True
        return False
    # ---------- v2.3 fireballs (GameView updateFireballs port) ----------
    def shoot_fireball(s):
        if s.fireCdT > 0: return
        if sum(1 for fb in s.fireballs if not fb['dead']) >= 2: return
        s.fireCdT = 0.30
        s.fireballs.append({'x': s.hx + (1.8 if s.hFace else -1.8), 'y': s.hy - (2.2 if s.big else 1.5),
                            'vx': 24.0 if s.hFace else -24.0, 'vy': 2.0, 'life': 0.0, 'dead': False})
    def update_fireballs(s, dt):
        for fb in s.fireballs:
            if fb['dead']: continue
            fb['life'] += dt
            if fb['life'] > 4.5 or fb['y'] > ROWS + 3: fb['dead'] = True; continue
            fb['vy'] = min(fb['vy'] + 54.0 * dt, 40.0)
            fb['x'] += fb['vx'] * dt; fb['y'] += fb['vy'] * dt
            floor = GY if s.over_ground(fb['x']) else 1e9
            for pl in s.w.plats:
                if pl.broken: continue
                if pl.x - 0.5 < fb['x'] < pl.x + pl.w + 0.5 and pl.y >= fb['y'] - fb['vy'] * dt - 0.6 and pl.y < floor: floor = pl.y
            if fb['y'] >= floor and fb['vy'] > 0: fb['y'] = floor; fb['vy'] = -13.0
            walled = False
            for (sx, sy) in s.w.solids:
                if sx - 0.4 < fb['x'] < sx + 3.4 and sy - 1 < fb['y'] < sy + 3: walled = True; break
            if not walled:
                for r in s.w.climbs:
                    if r[0] - 0.4 < fb['x'] < r[2] + 0.4 and r[1] - 1 < fb['y'] < r[3]: walled = True; break
            if walled: fb['dead'] = True; continue
            b = s.boss
            if b is not None and b.active and not b.dead and b.st not in (7, 8):
                if b.x - 0.4 < fb['x'] < b.x + b.bodyW + 0.4 and b.top() + b.yOff < fb['y'] < GY + b.yOff + 0.5:
                    if b.cfg != BOSS_KG and b.invulnT <= 0:
                        # v2.3-beta5 (Jeff's rule): fire burns a SUB-BOSS —
                        # 1 HP at any time, the ball is spent. King Gear
                        # (cfg 0) stays immune: his balls bounce, below.
                        fb['dead'] = True
                        s.events.append('fireball_hit_boss')
                        s.boss_hit(True)
                        continue
                    if b.cfg == BOSS_KG:
                        fb['vx'] = -fb['vx']
                        fb['x'] = b.x + b.bodyW + 0.8 if fb['vx'] > 0 else b.x - 0.8
                        fb['vy'] = -8.0
                        s.events.append('fireball_bounced_boss')
                        continue
                    # a sub-boss in his invuln flash: the ball flies on unspent
            for e in s.w.enemies:
                if e.state in (4, 5, 7, 8): continue
                eFeet = e.feetY(s.time); eTop = eFeet - 3.7
                if fb['x'] < e.x - 0.3 or fb['x'] > e.x + 4.7 or fb['y'] < eTop - 0.4 or fb['y'] > eFeet + 0.4: continue
                fb['dead'] = True
                if e.state in (1, 2):
                    s.events.append('fireball_shell_swallow')
                else:
                    s.defeat_enemy(e); s.events.append('fireball_kill')
                break
        s.fireballs = [fb for fb in s.fireballs if not fb['dead']]
    def start_dash(s):
        if s.dashT > 0 or s.dashCdT > 0: return
        if not s.onGround and s.airDashUsed: return
        s.dashT = 0.25
        s.dashDir = -1 if (s.padL and not s.padR) else (1 if (s.padR and not s.padL) else (1 if s.hFace else -1))
        if not s.onGround: s.airDashUsed = True
        s.climbing = False; s.hFace = s.dashDir > 0
    def try_shell_b(s):
        if s.carrying is not None:
            e = s.carrying; s.carrying = None
            e.state = 2; e.slideV = 30.0; e.dir = 1 if s.hFace else -1
            e.surfY = s.hy; e.x = s.hx + 1.2 if s.hFace else s.hx - 5.6
            return True
        for e in s.w.enemies:
            if e.state != 1: continue
            if abs((e.x + 2.2) - s.hx) < 4.4 and abs(e.surfY - s.hy) < 3.4:
                e.state = 7; s.carrying = e
                return True
        return False
    def drop_carried(s, atX, atY):
        if s.carrying is None: return
        e = s.carrying
        e.state = 1; e.stateT = 12.0; e.x = atX - 2.2; e.surfY = atY
        e.airborne = True; e.vy = 0.0
        s.carrying = None
    def kick_shell(s, e, d):
        e.state = 2; e.slideV = 26.0; e.dir = d
    def defeat_enemy(s, e):
        if e.state in (5, 8): return
        if s.carrying is e: s.carrying = None
        e.state = 8; e.deadVy = -23.0; e.deadDy = 0.0
        s.kills += 1

    # ---------- deaths ----------
    def pit_fall(s):
        s.hearts -= 1; s.heartsLost += 1; s.deaths['pit'] += 1
        s.drop_carried(s.lastSafeX, s.lastSafeY)
        s.aiFails += 1
        for sg in s.w.segs:
            if sg[0] - 0.5 <= s.lastSafeX <= sg[1] + 0.5:
                s.deathPits.append(sg[1]); break
        if s.hearts <= 0:
            s.wiped = True; s.done = True; return
        s.hx, s.hy, s.prevHy = s.lastSafeX, s.lastSafeY, s.lastSafeY
        s.hvx = s.hvy = 0.0; s.onGround = True; s.standPlat = None
        s.invT = 1.5; s.clear_pad()
    def hero_hurt(s, fromX, cause):
        if s.introT > 0: return   # v2.3-beta25: NO DAMAGE during the gate intro
        if s.invT > 0 or s.done: return
        if s.starT > 0: return
        s.drop_carried(s.hx, s.hy)
        if s.big:   # v2.3: BIG form shrinks instead of costing a heart; the fire goes with it
            s.big = False; s.fire = False; s.invT = 1.2
            s.hvx = -8.0 if s.hx < fromX else 8.0; s.hvy = -11.0; s.onGround = False
            return
        s.hearts -= 1; s.heartsLost += 1; s.deaths[cause] += 1
        s.hurtSpots.append(s.hx)
        s.invT = 1.2
        s.hvx = -11.0 if s.hx < fromX else 11.0; s.hvy = -13.0; s.onGround = False
        if s.hearts <= 0:
            s.aiFails += 1; s.wiped = True; s.done = True
    def contact_hurt(s, fromX, e):
        # Gearbeard's shell guard (contactHurt port): holding DOWN on the
        # ground blocks contact damage outright — the boss brain guards
        # Galehawk's gusts and tossed gears this way (v2.2-beta5)
        if s.guard_on():
            s.invT = max(s.invT, 0.35)
            return
        s.hero_hurt(fromX, 'enemy')
    def clear_pad(s):
        s.padL = s.padR = s.padD = s.padBDown = False
        s.jumpHeld = False

    # ---------- enemy floor / gravity (v0.5.1 port) ----------
    def enemy_floor_at(s, cx, prevFeet, lip):
        floor = 1e9; efL = efR = 0.0; efPlat = None
        if s.over_ground(cx):
            floor = GY
            for sg in s.w.segs:
                if sg[0] - 0.4 <= cx <= sg[1] + 0.4: efL, efR = sg[0], sg[1]; break
        for pl in s.w.plats:
            if pl.broken: continue
            if pl.x - 1 < cx < pl.x + pl.w + 1 and pl.y >= prevFeet - lip and pl.y < floor:
                floor = pl.y; efL, efR, efPlat = pl.x, pl.x + pl.w, pl
        for r in s.w.climbs:
            if r[0] - 1 < cx < r[2] + 1 and r[1] >= prevFeet - lip and r[1] < floor:
                floor = r[1]; efL, efR, efPlat = r[0], r[2], None
        for (sx, sy) in s.w.solids:
            if sx - 1 < cx < sx + 4 and sy >= prevFeet - lip and sy < floor:
                floor = sy; efL, efR, efPlat = sx, sx + 3, None
        s._ef = (efL, efR, efPlat)
        return floor
    def enemy_land(s, e):
        e.airborne = False; e.vy = 0.0
        e.sL, e.sR, e.ridePlat = s._ef
        if e.kind == EK_HOPPER: e.hopY = e.surfY
    def enemy_gravity(s, e, dt):
        cx = e.x + 2.2
        if not e.airborne and e.ridePlat is not None and e.ridePlat.dyn in (1, 2):
            e.x += e.ridePlat.prevDx; e.surfY += e.ridePlat.prevDy
            cx = e.x + 2.2
        if e.airborne:
            prevFeet = e.surfY
            e.vy = min(40.0, e.vy + 62.0 * dt)
            e.surfY += e.vy * dt
            f = s.enemy_floor_at(cx, prevFeet, 0.6)
            if f < 1e8 and e.surfY >= f:
                e.surfY = f; s.enemy_land(e)
            elif e.surfY > ROWS + 2:
                e.state = 5; return False
        else:
            f = s.enemy_floor_at(cx, e.surfY, 0.6)
            if f > 1e8 or f > e.surfY + 1.2:
                e.airborne = True; e.vy = 0.0
            elif f != e.surfY or s._ef[2] is not e.ridePlat or s._ef[0] != e.sL or s._ef[1] != e.sR:
                e.surfY = f; s.enemy_land(e)
        return True

    def update_enemy(s, e, dt):
        if e.state == 5 or e.state == 7: return
        if e.state == 8:
            e.deadVy += 95.0 * dt; e.deadDy += e.deadVy * dt
            if e.deadDy > ROWS + 6: e.state = 5
            return
        if e.state == 1:
            if not s.enemy_gravity(e, dt): return
            e.stateT -= dt
            if e.stateT <= 0:
                e.state = 0
                if e.kind == EK_WINGED: e.airborne = False; e.vy = 0.0
            return
        if e.state == 2:
            e.x += e.dir * e.slideV * dt
            for (sx, sy) in s.w.solids:
                if sy - 1.2 < e.surfY < sy + 3.6 and e.x + 4.4 > sx and e.x < sx + 3:
                    e.dir = -1 if e.x + 2.2 < sx + 1.5 else 1
                    e.x = sx - 4.5 if e.dir < 0 else sx + 3.1
            if e.x < 1 or e.x > WW - 5:
                e.dir *= -1; e.x = max(1, min(WW - 5, e.x))
            cx = e.x + 2.2
            if e.airborne:
                prevFeet = e.surfY
                e.vy = min(40.0, e.vy + 62.0 * dt)
                e.surfY += e.vy * dt
                f = s.enemy_floor_at(cx, prevFeet, 1.6)
                if f < 1e8 and e.surfY >= f:
                    e.surfY = f; s.enemy_land(e)
                elif e.surfY > ROWS + 2: e.state = 5
            else:
                f = s.enemy_floor_at(cx, e.surfY, 0.6)
                if f > 1e8 or f > e.surfY + 1.2:
                    e.airborne = True; e.vy = 0.0
                elif f != e.surfY or s._ef[2] is not e.ridePlat:
                    e.surfY = f; s.enemy_land(e)
            return
        if e.state == 4:
            if not s.enemy_gravity(e, dt): return
            e.stateT -= dt
            if e.stateT <= 0: e.state = 0
            return
        if e.kind == EK_WINGED and e.state == 0:
            e.x += e.dir * e.speed * dt
            if e.x <= e.minX: e.x = e.minX; e.dir = 1
            if e.x >= e.maxX: e.x = e.maxX; e.dir = -1
            return
        if e.kind == EK_BOT and e.state == 3:
            if not s.enemy_gravity(e, dt): return
            e.stateT -= dt
            if e.stateT <= 0: e.state = 0; e.stateT = 2.2
            return
        if e.kind == EK_HOPPER:
            s.hopper_update(e, dt); return
        if not s.enemy_gravity(e, dt): return
        if e.airborne: return
        if e.kind == EK_BOT:
            e.stateT -= dt
            if e.stateT <= 0: e.state = 3; e.stateT = 1.3; return
        sp = e.speed; dashing = False
        if e.kind == EK_CHARGER:
            e.subT -= dt
            dxH = s.hx - (e.x + 2.2)
            near = abs(dxH) < 11 and abs(s.hy - e.surfY) < 3.2
            if e.state == 0 and near and e.subT <= -1.1:
                e.state = 6; e.subT = 0.75; e.dir = 1 if dxH >= 0 else -1
            if e.state == 6:
                sp = e.speed * 3.6; dashing = True
                if e.subT <= 0: e.state = 0; e.subT = 0.0; dashing = False
            else:
                sp = e.speed * 0.55 if near else 0.0
        effMin = max(e.minX, e.sL); effMax = min(e.maxX, e.sR - 4.4)
        if effMax < effMin: effMin = e.sL; effMax = max(e.sL, e.sR - 4.4)
        probeX = e.x + (4.4 + 0.35 if e.dir > 0 else -0.35)
        pf = s.enemy_floor_at(probeX, e.surfY, 0.6)
        edgeAhead = pf > 1e8 or pf > e.surfY + 2.6
        nx = e.x + e.dir * sp * dt
        boundAhead = nx >= effMax if e.dir > 0 else nx <= effMin
        if dashing and edgeAhead:
            e.state = 0; e.subT = 0.9; e.dir *= -1; return
        if edgeAhead or boundAhead:
            if boundAhead and not edgeAhead: e.x = effMax if e.dir > 0 else effMin
            e.dir *= -1; return
        e.x = nx

    def hopper_update(s, e, dt):
        cx = e.x + 2.2
        if not e.hopAir:
            f = s.enemy_floor_at(cx, e.surfY, 0.6)
            if f > 1e8 or f > e.surfY + 1.2:
                e.hopAir = True; e.hopVy = 0.0; e.hopVx = 0.0; e.hopY = e.surfY; e.airborne = True
            else:
                if f != e.surfY or s._ef[2] is not e.ridePlat:
                    e.surfY = f; s.enemy_land(e); e.hopY = f
                effMin = max(e.minX, e.sL); effMax = min(e.maxX, e.sR - 4.4)
                if effMax < effMin: effMin = e.sL; effMax = max(e.sL, e.sR - 4.4)
                hopDist = e.speed * (2 * 16.5 / 62.0)
                e.hopVx = e.dir * e.speed
                for tries in range(2):
                    landX = e.x + e.dir * hopDist
                    lf = s.enemy_floor_at(landX + 2.2, e.surfY, 0.6)
                    bad = lf > 1e8 or lf > e.surfY + 2.6 or landX < effMin - 0.01 or landX > effMax + 0.01
                    if not bad: break
                    if tries == 0: e.dir *= -1; e.hopVx = e.dir * e.speed
                    else: e.hopVx = 0.0
                e.hopVy = -16.5; e.hopAir = True; e.airborne = True
        if e.hopAir:
            prevFeet = e.hopY
            e.hopVy = min(40.0, e.hopVy + 62.0 * dt)
            e.hopY += e.hopVy * dt
            e.x += e.hopVx * dt
            f = s.enemy_floor_at(e.x + 2.2, prevFeet, 0.6)
            if f < 1e8 and e.hopY >= f:
                e.hopY = f; e.surfY = f; e.hopAir = False; e.hopVy = 0.0; e.hopVx = 0.0
                s.enemy_land(e)
            elif e.hopY > ROWS + 2: e.state = 5

    def shell_vs_enemies(s):
        for sh in s.w.enemies:
            if sh.state != 2: continue
            for o in s.w.enemies:
                if o is sh or o.state in (5, 7, 8): continue
                if abs((o.x + 2.2) - (sh.x + 2.2)) > 4.3: continue
                if abs(o.feetY(s.time) - sh.surfY) > 3.2: continue
                if o.state == 1:
                    o.state = 2; o.slideV = 26.0; o.dir = sh.dir
                else:
                    s.defeat_enemy(o)
        # v2.2-beta5: the boss branch (shellVsEnemies port) — a sliding
        # shell hurts any boss except during the roar / death beat;
        # airborne Galehawk passes over floor shells; a shell into
        # Voltclaw's OVERCHARGE backfires instead of damaging.
        b = s.boss
        if b is not None and b.active and not b.dead and b.invulnT <= 0 \
                and b.st not in (7, 8) and not (b.cfg == BOSS_GALE and b.yOff < -6.5):
            for sh in s.w.enemies:
                if sh.state != 2: continue
                if abs((sh.x + 2.2) - b.cx()) > b.bodyW / 2 + 2.4: continue
                if sh.surfY < GY - 10 or sh.surfY > GY + 3.5: continue
                sh.state = 1; sh.stateT = 12.0
                if b.cfg == BOSS_VOLT and b.st == 11: s.volt_backfire()
                else: s.boss_hit(True)
                break

    # ---------- boss engine (updateBoss & friends, ported) ----------
    def guard_on(s):
        return s.hero == CH_GEAR and s.padD and s.onGround
    def boss_phase(s):
        b = s.boss
        if b.cfg != 0: return 1
        return 1 if b.hp > 6 else (2 if b.hp > 3 else 3)
    def forge_phase(s):
        b = s.boss
        if b.cfg != BOSS_FORGE: return s.boss_phase()
        return 1 if b.hp > 4 else (2 if b.hp > 2 else 3)
    def flare_cycle(s): return 12.0 - (s.forge_phase() - 1)
    def boss_walk_spd(s):
        b = s.boss
        if b.cfg != 0: return BOSS_CFG[b.cfg][4]
        return (3.4, 4.1, 4.8)[s.boss_phase() - 1]
    def boss_charge_spd(s):
        b = s.boss
        if b.cfg != 0: return BOSS_CFG[b.cfg][5]
        return (24.0, 27.0, 30.0)[s.boss_phase() - 1]
    def boss_tele_t(s):
        b = s.boss
        if b.cfg != 0: return BOSS_CFG[b.cfg][6]
        return (0.7, 0.6, 0.55)[s.boss_phase() - 1]
    def boss_stun_t(s):
        b = s.boss
        if b.cfg != 0: return BOSS_CFG[b.cfg][7]
        return (3.0, 2.7, 2.4)[s.boss_phase() - 1]
    def forge_grate(s, i):
        b = s.boss
        f0, f1 = b.gateX + 3.0, b.wallX
        c = f0 + (f1 - f0) * (1.0 / 3.0 if i == 0 else 2.0 / 3.0)
        return (c - 2.0, c + 2.0)
    def boss_hz_live(s, hz):
        if hz.bossHz == 0: return True
        b = s.boss
        return b is not None and b.active and not b.dead and b.st not in (7, 8) \
            and s.boss_phase() >= hz.bossHz

    def boss_trigger_check(s):
        b = s.boss
        if b is None or b.active or b.dead: return
        if s.hx > b.gateX + 3:
            b.active = True
            for i in range(3):
                s.w.solids.append((b.gateX, GY - 3.0 * (i + 1)))
            # v2.3-beta25: the gate intro (startBossIntro port) — the
            # boss holds his ROAR for the cinema's whole length; sim
            # fights are first entries, so it is always the FULL intro
            s.introDur = 4.0 if b.cfg == 0 else 3.3
            s.introT = s.introDur
            b.st = 7; b.stT = s.introT + 0.05
            if b.cfg == BOSS_GALE: b.yOff = -12.2
            s.events.append(('trigger', b.cfg))

    def boss_stun(s):
        b = s.boss
        b.st = 3; b.stT = s.boss_stun_t()
        if b.cfg == BOSS_BRAMBLE: s.wilt_vines()
        s.events.append(('stun', b.cfg))
    def boss_wall_hit(s):
        b = s.boss
        b.chargesLeft -= 1
        if b.chargesLeft > 0:
            b.st = 9; b.stT = 0.4
            s.events.append(('scrape', b.cfg))
        else:
            s.boss_stun()
    def volt_backfire(s):
        b = s.boss
        b.st = 3; b.stT = 3.2; b.ocT = 14.0
        s.events.append(('backfire', b.cfg))
    def boss_hit(s, byShell):
        b = s.boss
        if b.invulnT > 0 or b.dead or b.st in (7, 8): return
        s.events.append(('hit', byShell, b.st, b.cfg, s.boss_phase()))
        b.hp -= 1; b.invulnT = 1.0
        if not byShell:
            s.hvy = -16.0; s.onGround = False
        if b.hp <= 0:
            b.st = 8; b.stT = 1.6; b.yOff = 0.0
            s.events.append(('dying', b.cfg))
            return
        if b.cfg == 0 and b.hp in (6, 3):
            b.st = 7; b.stT = 1.0; b.yOff = 0.0; b.vy = 0.0
            if b.hp == 3:
                s.spawn_minion(); b.minionT = 22.0
            s.events.append(('phasebreak', b.hp))
            return
        if b.cfg == BOSS_GALE:   # v2.3-beta25: a hit hawk climbs back to his line
            if b.st == 14 and b.yOff >= 0 and b.stT > 1.6:
                # the LONG winded (2.2s) pays TWO hits: he stays down
                # one more beat (invuln gates the second), then rises
                b.stT = 1.15
                return
            b.st = 13
            return
        b.st = 0; b.stT = 1.2; b.yOff = 0.0
    def boss_die(s):
        b = s.boss
        b.dead = True; b.active = False
        s.bossShots = []; s.bossWaves = []
        s.w.solids = [sd for sd in s.w.solids if abs(sd[0] - b.wallX) >= 0.6]
        n = 8 if b.cfg == 0 else 5
        for i in range(n):   # the fountain lands as pickups (visual arc not modelled)
            s.w.coins.append([b.cx() - 1 + (i - (n - 1) / 2.0) * 2.2, GY - 1.4, False])
        s.wilt_vines()
        if b.cfg != 0:   # v2.3-beta14: the sub-boss drop (bossDie port)
            param = {BOSS_BRAMBLE: G_MAGNET, BOSS_VOLT: G_AEGIS,
                     BOSS_GALE: G_FEATHER, BOSS_FORGE: G_CHARM}[b.cfg]
            cxp = max(b.arenaX0, min(b.arenaX1 + b.bodyW - 3.4, b.cx() - 1.7))
            s.w.chests.append(ChestS(cxp, GY, 0, param))
        s.events.append(('boss_down', b.cfg))
    def wilt_vines(s):
        s.w.hazards = [hz for hz in s.w.hazards if hz.kind != 4]
    def spawn_vines(s):
        b = s.boss
        cracks = [b.arenaX0 + 3, b.arenaX0 + 9, b.arenaX0 + 15, b.arenaX0 + 21]
        hcx = s.hx + 1
        live = [hz.x for hz in s.w.hazards if hz.kind == 4]
        cand = [c for c in cracks if all(abs(c - lx) >= 0.5 for lx in live)]
        cand.sort(key=lambda c: abs(c + 1 - hcx))
        for c in cand[:2]:
            s.w.hazards.append(Haz(4, c, GY, 2, s.time))
    def seed_hop_land(s):
        b = s.boss
        minionLive = any(e.kind == EK_WALKER and e.state != 5 and b.gateX < e.x < b.wallX
                         for e in s.w.enemies)
        if not minionLive:
            mx = b.x + b.bodyW + 3 if s.hx < b.cx() else b.x - 8
            mx = max(b.arenaX0 + 1, min(b.arenaX1 + b.bodyW - 5, mx))
            e = make_enemy(mx, GY, EK_WALKER, 0.0, LV_SPEED[s.idx], s.w)
            e.state = 0
            s.w.enemies.append(e)
        s.spawn_vines()
        b.vineT = 6.0
    def boss_drop_shells(s):
        b = s.boss
        live = sum(1 for e in s.w.enemies
                   if e.state in (1, 2) and b.gateX < e.x < b.wallX + 8)
        if live >= 4:
            for i in range(2):
                cx = max(b.arenaX0 + 1, min(b.arenaX1, b.x + (-5 if i == 0 else 13)))
                s.w.coins.append([cx, GY - 2.0, False])
            return
        for i in range(2):
            sx = max(b.arenaX0 + 1, b.x - 7) if i == 0 else min(b.wallX - 5, b.x + 11)
            e = make_enemy(sx, GY, EK_WALKER, 0.0, LV_SPEED[s.idx], s.w)
            e.state = 1; e.stateT = 12.0
            s.w.enemies.append(e)
    def spawn_minion(s):
        b = s.boss
        for e in s.w.enemies:
            if e.kind == EK_WALKER and e.state not in (5, 7, 8) and b.gateX < e.x < b.wallX:
                return
        e = make_enemy(b.gateX + 16, GY - 12, EK_WALKER, 0.0, LV_SPEED[s.idx], s.w)
        e.state = 0
        s.w.enemies.append(e)
    def fire_shot(s, kind):
        b = s.boss
        sx = b.cx() + b.dir * 2.5; sy = b.top() + 1.0
        tx, ty, T = s.hx, s.hy - 2.2, 0.85
        vx = (tx - sx) / T
        vy = (ty - sy) / T - 0.5 * 62.0 * T
        s.bossShots.append([sx, sy, vx, vy, kind])
    def spawn_waves(s):
        b = s.boss
        s.bossWaves.append([b.x + 0.5, -1])
        s.bossWaves.append([b.x + b.bodyW - 0.5, 1])

    def gale_patrol(s, dt):
        b = s.boss
        # v2.3-beta25: baseline -12.2 (the patrol band can no longer
        # clip a hero standing on the -6.8 platforms); the 3rd cycle
        # lands the long WINDED instead of the GOLD taunt
        b.yOff = -12.2 + math.sin(s.time * 1.6) * 1.5
        b.x += b.dir * s.boss_walk_spd() * dt
        if b.x <= b.arenaX0: b.x = b.arenaX0; b.dir = 1
        if b.x >= b.arenaX1: b.x = b.arenaX1; b.dir = -1
        if b.galeCycles >= 3:
            b.galeCycles = 0; b.st = 14; b.stT = 2.2
            s.events.append(('winded', b.cfg))
            return
        if b.stT <= 0 and b.yOff <= -11.2 and abs(s.hx - b.cx()) < 17:
            b.teleN += 1; b.st = 1; b.stT = s.boss_tele_t()
    def gale_dive(s, dt):
        b = s.boss
        # v2.3-beta25: the SWEEP — the STOOP (st 15) already levelled
        # him at deck height, so the sweep is purely horizontal and
        # the -6.8 platforms are safe for its whole length; a lane end
        # lands him WINDED (st 14) — every cycle pays out a window
        prevCx = b.cx()
        b.x += b.dir * s.boss_charge_spd() * dt
        mastCx = b.mastX + 1.5
        if b.mastX > -100 and prevCx != b.cx() \
                and (prevCx - mastCx) * (b.cx() - mastCx) <= 0:
            b.yOff = 0.0
            s.events.append(('crash', b.cfg))
            s.boss_stun()
            b.galeCycles += 1
            return
        if (b.dir < 0 and b.x <= b.arenaX0) or (b.dir > 0 and b.x >= b.arenaX1):
            b.x = max(b.arenaX0, min(b.arenaX1, b.x))
            b.galeCycles += 1
            b.st = 14; b.stT = 1.6
            s.events.append(('winded', b.cfg))

    def update_boss(s, dt):
        b = s.boss
        if b is None or not b.active or b.dead: return
        if b.invulnT > 0: b.invulnT -= dt
        ph = s.boss_phase()
        if b.cfg == BOSS_BRAMBLE and b.st not in (3, 7, 8):
            b.vineT -= dt
            if b.vineT <= 0:
                b.vineT = 6.0; s.spawn_vines()
        s.w.hazards = [hz for hz in s.w.hazards if not (hz.kind == 4 and s.time - hz.phase > 3.0)]
        if b.cfg == BOSS_GALE and b.st not in (7, 8):
            cyc = b.gustT % 9.0
            b.gustT += dt
            cyc = b.gustT % 9.0
            gustIdx = int(b.gustT / 9.0)
            b.windWarn = 4.0 <= cyc < 5.0
            b.windForce = (-9.0 if gustIdx % 2 == 0 else 9.0) if 5.0 <= cyc < 8.0 else 0.0
        if b.cfg == BOSS_FORGE and b.st not in (7, 8):
            if b.flareT > 0: b.flareT -= dt
            else:
                b.heatT += dt
                if b.heatT >= s.flare_cycle():
                    b.heatT = 0.0; b.flareT = 1.6; b.flareHit = False
                    s.events.append(('flare', b.cfg))
        if ph == 3 and b.st not in (3, 6, 7, 8):
            b.minionT -= dt
            if b.minionT <= 0:
                s.spawn_minion(); b.minionT = 22.0
        b.stT -= dt
        st = b.st
        if st == 7:   # ROAR
            if b.stT <= 0: b.st = 0; b.stT = 1.2
        elif st == 8:   # DYING
            if b.stT <= 0: s.boss_die()
        elif st == 0:   # walk
            if b.cfg == BOSS_GALE:
                s.gale_patrol(dt)
            else:
                if b.cfg == BOSS_FORGE and s.forge_phase() >= 2:
                    b.tossT -= dt
                    if b.tossT <= 0:
                        b.st = 10; b.tossN = 1; b.tossRelT = 0.0; b.stT = 0.5
                        return
                b.dir = -1 if s.hx < b.cx() else 1
                b.x += b.dir * s.boss_walk_spd() * dt
                b.x = max(b.arenaX0, min(b.arenaX1, b.x))
                if ph >= 2:
                    b.tossT -= dt
                    if b.tossT <= 0:
                        b.st = 10; b.tossN = 2 if ph == 3 else 1; b.tossRelT = 0.0
                        b.stT = 0.75 if ph == 3 else 0.5
                        return
                if b.cfg == BOSS_VOLT:
                    b.tossT -= dt
                    if b.tossT <= 0:
                        b.st = 10; b.tossN = 1; b.tossRelT = 0.0; b.stT = 0.5
                        return
                    b.ocT -= dt
                    if b.ocT <= 0:
                        b.st = 11; b.stT = 4.0
                        s.events.append(('overcharge', b.cfg))
                        return
                if b.stT <= 0 and abs(s.hx - b.cx()) < 17:
                    b.teleN += 1; b.st = 1; b.stT = s.boss_tele_t()
        elif st == 10:   # TOSS wind-up
            if b.cfg == BOSS_VOLT:
                b.tossRelT += dt
                if b.tossN > 0 and b.tossRelT >= 0.3:
                    s.fire_shot(1); b.tossN -= 1
                if b.stT <= 0: b.st = 0; b.stT = 1.0; b.tossT = 3.0
            else:
                b.tossRelT += dt
                if b.tossN > 0 and b.tossRelT >= (0.55 if (ph == 3 and b.tossN == 1) else 0.3):
                    s.fire_shot(0); b.tossN -= 1
                if b.stT <= 0:
                    b.st = 0; b.stT = 1.0
                    b.tossT = 2.6 if ph == 2 else 2.1
                    if b.cfg == BOSS_FORGE: b.tossT = 2.8
        elif st == 11:   # VOLTCLAW OVERCHARGE -> DISCHARGE
            if b.stT <= 0:
                s.spawn_waves()
                s.events.append(('discharge', b.cfg))
                b.st = 0; b.stT = 1.2; b.ocT = 14.0
        elif st == 1:   # telegraph
            if b.stT <= 0:
                if b.cfg == BOSS_GALE:   # v2.3-beta25: the STOOP comes first
                    b.st = 15; b.dir = -1 if s.hx < b.cx() else 1
                else:
                    b.st = 2; b.dir = -1 if s.hx < b.cx() else 1
                    b.chargesLeft = 2 if (ph >= 2 and b.teleN % 2 == 0) else 1
        elif st == 15:   # v2.3-beta25 GALEHAWK STOOP: falls STRAIGHT at his telegraph x (no drift — drift pre-crossed the mast and disarmed the crash), then the sweep
            b.yOff = min(0.0, b.yOff + 34.0 * dt)
            if b.yOff >= 0: b.st = 2
        elif st == 14:   # v2.3-beta25 GALEHAWK WINDED (the cycle's clean window)
            if b.yOff < 0:
                b.yOff = min(0.0, b.yOff + 26.0 * dt); b.stT = 2.2
            if b.stT <= 0 and b.yOff >= 0: b.st = 13
        elif st == 2:   # CHARGE / DIVE
            if b.cfg == BOSS_GALE:
                s.gale_dive(dt)
            else:
                b.x += b.dir * s.boss_charge_spd() * dt
                if b.dir < 0 and b.x <= b.arenaX0:
                    b.x = b.arenaX0; s.boss_wall_hit()
                elif b.dir > 0 and b.x >= b.arenaX1:
                    b.x = b.arenaX1; s.boss_wall_hit()
        elif st == 9:   # SCRAPE
            if b.stT <= 0:
                b.dir = -b.dir; b.st = 2
        elif st == 3:   # STUNNED — the cycle ends
            if b.stT <= 0:
                b.cycles += 1
                if b.cfg == BOSS_BRAMBLE:
                    if b.cycles % 2 == 0: b.st = 4; b.vy = -26.0
                    else: b.st = 0; b.stT = 1.4
                elif b.cfg == BOSS_VOLT:
                    b.st = 0; b.stT = 1.2
                elif b.cfg == BOSS_GALE:
                    b.st = 13
                elif ph == 3 and b.cycles % 3 == 0:
                    b.st = 5; b.slamPh = 0; b.vy = -34.0
                    b.slamTgtX = (b.arenaX0 + b.arenaX1) * 0.5 - 4.0
                elif ph == 1 and b.cycles % 2 != 0:
                    b.st = 0; b.stT = 1.4
                else:
                    b.st = 4; b.vy = -26.0   # Gear Drop hop
        elif st == 5:   # CORE SLAM
            if b.slamPh == 0:
                b.vy = min(-8.0, b.vy + 62.0 * dt)
                b.yOff += b.vy * dt
                dx = b.slamTgtX - b.x
                b.x += max(-10.0 * dt, min(10.0 * dt, dx))
                if b.vy >= -8.5: b.slamPh = 1; b.stT = 0.3
            elif b.slamPh == 1:
                if b.stT <= 0: b.slamPh = 2; b.vy = 42.0
            else:
                b.yOff += b.vy * dt
                if b.yOff >= 0:
                    b.yOff = 0.0; b.st = 6; b.stT = 2.2   # EXPOSED
                    s.spawn_waves()
                    s.events.append(('exposed', b.cfg))
        elif st == 6:   # EXPOSED
            if b.stT <= 0: b.st = 0; b.stT = 1.2
        elif st == 4:   # hop (Gear Drop / Seed Hop)
            b.vy = min(40.0, b.vy + 62.0 * dt)
            b.yOff += b.vy * dt
            if b.yOff >= 0:
                b.yOff = 0.0
                if b.cfg == BOSS_BRAMBLE: s.seed_hop_land()
                else: s.boss_drop_shells()
                b.st = 0; b.stT = 1.4
        elif st == 12:   # GALEHAWK TAUNT (GOLD, grounded)
            if b.yOff < 0:
                b.yOff = min(0.0, b.yOff + 26.0 * dt); b.stT = 2.6
            if b.stT <= 0 and b.yOff >= 0: b.st = 13
        elif st == 13:   # GALEHAWK RISE
            b.yOff -= 16.0 * dt
            if b.yOff <= -12.2:
                b.yOff = -12.2; b.st = 0; b.stT = 1.4   # v2.3-beta25: baseline -12.2 + the 1.4s recovery beat

    def update_boss_shots(s, dt):
        b = s.boss
        keep = []
        for sh in s.bossShots:
            sh[3] += 62.0 * dt; sh[0] += sh[2] * dt; sh[1] += sh[3] * dt
            dead = sh[1] >= GY or sh[0] < b.gateX or sh[0] > b.wallX + 3
            if not dead and s.dashT <= 0 and s.invT <= 0:
                dx = (s.hx + 1) - sh[0]; dy = (s.hy - 2.2) - sh[1]
                if dx * dx + dy * dy < 5.3:
                    if s.guard_on(): s.invT = max(s.invT, 0.35)
                    else:
                        h0 = s.hearts; s.hero_hurt(sh[0], 'enemy')
                        if s.hearts < h0: s.bossContactHits += 1
                    dead = True
            if not dead: keep.append(sh)
        s.bossShots = keep

    def update_waves(s, dt):
        b = s.boss
        keep = []
        for wv in s.bossWaves:
            wv[0] += wv[1] * 14.0 * dt
            if wv[0] < b.gateX + 1 or wv[0] > b.wallX - 0.5: continue
            if s.invT <= 0 and s.hy > GY - 1.2 and abs((s.hx + 1) - wv[0]) < 1.7:
                h0 = s.hearts; s.hero_hurt(wv[0], 'hazard')
                if s.hearts < h0: s.waveHits += 1
                continue
            keep.append(wv)
        s.bossWaves = keep

    def check_boss_contact(s):
        b = s.boss
        if b is None or not b.active or b.dead or s.done: return
        if b.st in (7, 8): return
        if b.st == 13: return   # v2.3-beta25: Galehawk's RISE is inert (the converted window's bounce must not be answered)
        if b.st == 5 and b.slamPh != 1: return
        bTop = b.top() + b.yOff; bFeet = GY + b.yOff
        hw = 1.2 if s.big else 0.95
        if s.hx + hw < b.x + 0.3 or s.hx - hw > b.x + b.bodyW - 0.3: return
        if s.hy < bTop - 0.9 or s.hy - (4.4 if s.big else 2.95) > bFeet + 0.3: return   # v2.3 form box
        stomp = s.fallVy > 0.5 and s.fallPrevFeet <= bTop + 1.7
        if s.dashT > 0: return
        if s.starT > 0: return
        coreOpen = b.st in (3, 6) or (b.st == 5 and b.slamPh == 1)
        # v2.3-beta25 HIT PRIORITY (checkBossContact port): inside a
        # FLARED window the boss can NEVER deal contact damage — a
        # stomp lands as before, any other overlap shoves the hero out
        # instead of trading. Galehawk's WINDED goes further: contact
        # itself is the hit.
        window = coreOpen or (b.cfg == BOSS_GALE and b.st == 14)
        if window:
            if b.cfg == BOSS_GALE and b.st == 14:
                if b.invulnT <= 0: s.boss_hit(False)
                elif s.hvy > -12.0: s.hvy = -12.0; s.onGround = False
                return
            if stomp:
                if b.invulnT <= 0: s.boss_hit(False)
                else: s.hvy = -12.0
                return
            if s.hx + 1 < b.cx(): s.hx = b.x - 2.05
            else: s.hx = b.x + b.bodyW + 0.05
            return
        if stomp:
            if s.guard_on(): s.invT = max(s.invT, 0.35)
            else:
                h0 = s.hearts; s.hero_hurt(b.cx(), 'enemy')
                if s.hearts < h0: s.bossContactHits += 1
            return
        if s.guard_on():
            if s.hx + 1 < b.cx(): s.hx = b.x - 2.05
            else: s.hx = b.x + b.bodyW + 0.05
            s.invT = max(s.invT, 0.35)
            return
        if s.invT > 0: return
        h0 = s.hearts; s.hero_hurt(b.cx(), 'enemy')
        if s.hearts < h0: s.bossContactHits += 1

    def check_flare(s):
        b = s.boss
        if b is None or b.cfg != BOSS_FORGE or not b.active or b.dead: return
        if b.flareT <= 0 or b.flareHit or s.invT > 0 or s.done: return
        if b.st in (7, 8): return
        if s.hero == CH_BOLT: return
        if not s.onGround: return
        if s.standPlat is not None and s.standPlat.y < GY - 1: return
        if s.hx + 2.6 < b.gateX or s.hx > b.wallX: return
        hcx = s.hx + 1.3
        for i in (0, 1):
            g0, g1 = s.forge_grate(i)
            if g0 <= hcx <= g1: return
        b.flareHit = True
        h0 = s.hearts; s.hero_hurt(b.cx(), 'hazard')
        if s.hearts < h0: s.flareHits += 1

    # ---------- hero physics (updateLevel port) ----------
    def climb_face_at(s, d):
        sideX = s.hx + d * 1.35
        for r in s.w.climbs:
            fx = r[0] if d > 0 else r[2]
            if abs(sideX - fx) < 0.65 and s.hy > r[1] + 0.4 and s.hy - 4.6 < r[3]:
                return (r[1], r[3], fx)
        for (sx, sy) in s.w.solids:
            fx = sx if d > 0 else sx + 3
            if abs(sideX - fx) < 0.65 and s.hy > sy + 0.4 and s.hy - 4.6 < sy + 3:
                return (sy, sy + 3, fx)
        return None

    def step_hero(s, dt):
        want = (1.0 if s.padR else 0.0) - (1.0 if s.padL else 0.0)
        MAXV = 18.5 if s.starT > 0 else 16.0
        if s.hero == CH_NOVA: MAXV *= 1.12
        if want != 0:
            s.hvx += want * 115.0 * dt
            s.hvx = max(-MAXV, min(MAXV, s.hvx))
            s.hFace = want > 0
        else:
            fr = 115.0 * dt
            if abs(s.hvx) <= fr: s.hvx = 0.0
            else: s.hvx -= math.copysign(fr, s.hvx)
        if s.introWalk: s.hvx = max(-5.0, min(5.0, s.hvx))   # v2.3-beta25: the walk-in is a WALK (after the accel/friction pair, never inside it)
        if s.standPlat is not None and s.onGround:
            s.hx += s.standPlat.prevDx; s.hy += s.standPlat.prevDy
            if s.standPlat.dyn == 3: s.hx += s.standPlat.convDir * 5.5 * dt
        if s.dashT > 0:
            s.dashT -= dt
            s.hvx = s.dashDir * 30.0
            if s.dashT <= 0 and s.onGround: s.dashCdT = 0.6
        # v1.6 §2.3 WIND (updateLevel port): Galehawk's gusts push the hero
        # past the run cap; Gearbeard's guard anchors him outright and the
        # mast's lee shelters a grounded hero.
        b = s.boss
        if b is not None and b.cfg == BOSS_GALE and b.active and not b.dead \
                and b.windForce != 0 and s.dashT <= 0:
            sheltered = s.guard_on()
            if not sheltered and s.onGround and b.mastX > -100:
                lee0 = b.mastX + 3.0 if b.windForce > 0 else b.mastX - 4.5
                lee1 = b.mastX + 7.5 if b.windForce > 0 else b.mastX
                if lee0 <= s.hx + 1.3 <= lee1: sheltered = True
            if not sheltered and s.hy <= GY + 0.5:
                s.hvx += b.windForce * dt
                s.hvx = max(-25.0, min(25.0, s.hvx))
        s.hx += s.hvx * dt
        if s.hx < 1.5: s.hx = 1.5; s.hvx = max(0.0, s.hvx)
        _lim = (s.room_x0 + 51.5) if s.in_room else WW - 2.5   # v2.3-beta14: room strips live past WW
        if s.hx > _lim: s.hx = _lim; s.hvx = min(0.0, s.hvx)
        s.jumpAge += dt
        if s.jumpBufT > 0: s.jumpBufT -= dt
        if s.dashCdT > 0: s.dashCdT -= dt
        if s.onGround:
            s.coyoteT = 0.12; s.djUsed = False; s.airDashUsed = False; s.hoverT = HOVER_MAX
        elif s.coyoteT > 0: s.coyoteT -= dt
        if s.jumpBufT > 0 and (s.onGround or s.coyoteT > 0):
            s.jumpBufT = 0; s.coyoteT = 0
            s.hvy = -31.8 if G_SOLES in s.gear else -30.0; s.onGround = False; s.jumpCut = False; s.jumpAge = 0.0   # v2.3 jump -27 -> -30 (v2.3-beta14: run-gear Soles -31.8)
        elif s.jumpBufT > 0 and s.hero == CH_PAX and not s.djUsed and not s.onGround and not s.climbing:
            s.jumpBufT = 0; s.djUsed = True
            s.hvy = -24.0; s.hvx *= 0.50; s.jumpCut = False; s.jumpAge = 0.0   # v2.3 double jump -23/x0.55 -> -24/x0.50
        if not s.jumpHeld and not s.jumpCut and s.jumpAge > 0.09 and s.hvy < -10:
            s.hvy = -10.0; s.jumpCut = True
        if s.hero == CH_GEAR and s.padD and not s.onGround and not s.climbing: s.pounding = True
        if s.pounding and not s.onGround: s.hvy = max(s.hvy, 44.0)
        elif (s.padD or s.padBDown) and not s.onGround: s.hvy = max(s.hvy, 34.0)
        # Nova climb entry
        if s.hero == CH_NOVA and not s.climbing and want != 0 and s.dashT <= 0:
            d = 1 if want > 0 else -1
            f = s.climb_face_at(d)
            if f is not None:
                s.climbing = True; s.climbDir = d
                s.climbTop, s.climbBot, s.climbFaceX = f
                s.onGround = False; s.hvy = 0.0; s.standPlat = None
        s.prevHy = s.hy
        if s.climbing and s.jumpBufT > 0:
            s.jumpBufT = 0; s.climbing = False
            s.hvy = -26.0; s.hvx = -s.climbDir * 13.0; s.hFace = s.climbDir < 0   # v2.3 wall jump -24 -> -26
            s.jumpCut = False; s.jumpAge = 0.0
        if s.climbing:
            s.hvy = 0.0
            s.hx = s.climbFaceX - s.climbDir * 1.35; s.hvx = 0.0
            if want == -s.climbDir:
                s.climbing = False; s.hvx = -s.climbDir * 4.0
            else:
                s.hy += (9.0 if s.padD else -7.0) * dt
                if s.hy <= s.climbTop + 1.1:
                    s.hy = s.climbTop; s.hx += s.climbDir * 2.2; s.climbing = False; s.onGround = True
                elif s.hy >= s.climbBot:
                    s.hy = s.climbBot; s.climbing = False
        elif s.dashT > 0:
            s.hvy = 0.0
        else:
            s.hvy += (54.0 if s.hvy < 0 else 74.0) * dt
            if s.hvy > 48.0: s.hvy = 48.0
        s.hy += s.hvy * dt
        if s.hero == CH_BOLT and not s.onGround and not s.climbing and s.jumpHeld and s.hvy > 6 and s.hoverT > 0:
            s.hy = s.prevHy + 6.0 * dt; s.hvy = 6.0; s.hoverT -= dt
        s.fallVy = s.hvy; s.fallPrevFeet = s.prevHy
        floor = GY if s.over_ground(s.hx) else 1e9
        floorPlat = None; floorSpring = None
        for pl in s.w.plats:
            if pl.broken: continue
            if pl.x - 1 < s.hx < pl.x + pl.w + 1 and pl.y >= s.prevHy - 0.6 and pl.y < floor:
                floor = pl.y; floorPlat = pl
        for r in s.w.climbs:
            if r[0] - 1 < s.hx < r[2] + 1 and r[1] >= s.prevHy - 0.6 and r[1] < floor:
                floor = r[1]; floorPlat = None
        for (sx, sy) in s.w.springs:
            top = sy - 1.0
            if sx - 0.8 < s.hx < sx + 3.8 and top >= s.prevHy - 0.6 and top < floor:
                floor = top; floorPlat = None; floorSpring = (sx, sy)
        for (sx, sy) in s.w.solids:
            if sx - 1 < s.hx < sx + 4 and sy >= s.prevHy - 0.6 and sy < floor:
                floor = sy; floorPlat = None
        if s.hy >= floor:
            if floorPlat is not None and floorPlat.cracked and s.pounding and not floorPlat.broken:
                floorPlat.broken = True; s.pounding = False
                s.onGround = False; s.standPlat = None; s.hvy = 6.0
            elif floorSpring is not None and s.hvy > 4:
                s.hvy = -42.0; s.hy = floor; s.onGround = False
            else:
                if s.pounding: s.pounding = False
                s.hy = floor; s.hvy = 0.0; s.onGround = True; s.standPlat = floorPlat
        elif s.hy < floor - 0.05:
            s.onGround = False; s.standPlat = None
        if s.hvy < 0:
            headY = s.hy - (4.6 if s.big else 3.1)
            for bl in s.w.blocks:   # v2.2-beta5: Nexus blocks (bumpBlock port)
                if bl[0] - 1.4 < s.hx < bl[0] + 4.4 and headY <= bl[1] + 3.2 and headY > bl[1] - 1.5:
                    if not bl[2]:
                        bl[2] = True; s.coinsGot += 1; s.blocksBumped += 1
                    s.hvy = 4.0; headY = s.hy - (4.6 if s.big else 3.1)
            for (sx, sy) in s.w.solids:
                if sx - 1.2 < s.hx < sx + 4.2 and headY <= sy + 3.2 and headY > sy - 1.2: s.hvy = 3.0
            for r in s.w.climbs:
                if r[0] - 1.2 < s.hx < r[2] + 1.2 and headY <= r[3] and headY > r[3] - 1.5: s.hvy = 3.0
        for (sx, sy) in s.w.solids:
            if s.hy > sy + 0.4 and s.hy - (4.4 if s.big else 2.95) < sy + 3 and sx - 1.3 < s.hx < sx + 4.3:
                pushL = s.hx - (sx - 1.3); pushR = (sx + 4.3) - s.hx
                if pushL < pushR: s.hx = sx - 1.3; s.hvx = min(0.0, s.hvx)
                else: s.hx = sx + 4.3; s.hvx = max(0.0, s.hvx)
        if not s.climbing:
            for r in s.w.climbs:
                if s.hy > r[1] + 0.4 and s.hy - (4.4 if s.big else 2.95) < r[3] and r[0] - 1.3 < s.hx < r[2] + 1.3:
                    pushL = s.hx - (r[0] - 1.3); pushR = (r[2] + 1.3) - s.hx
                    if pushL < pushR: s.hx = r[0] - 1.3; s.hvx = min(0.0, s.hvx)
                    else: s.hx = r[2] + 1.3; s.hvx = max(0.0, s.hvx)
        s.hx = max(1.5, min((s.room_x0 + 51.5) if s.in_room else WW - 2.5, s.hx))   # v2.3-beta14: room-aware
        if s.onGround and s.standPlat is None and s.over_ground(s.hx):
            s.safeClock += dt
            if s.safeClock >= 0.5:
                s.lastSafeX, s.lastSafeY, s.safeClock = s.hx, GY, 0.0
        else:
            s.safeClock = 0.0
        if s.hy > ROWS + 2:
            s.pit_fall()

    # ---------- hazards + contacts ----------
    def vent_flaming(s, hz):
        return (s.time + hz.phase) % 2.6 < 1.1
    def vent_warning(s, hz):
        return (s.time + hz.phase) % 2.6 >= 2.15
    def saw_center_x(s, hz):
        return hz.x + 1.5 + ping01(s.time * 0.22 + hz.phase) * hz.w
    def check_hazards(s):
        if s.invT > 0 or s.done: return
        hw = 1.2 if s.big else 0.95
        hL, hR, hT = s.hx - hw, s.hx + hw, s.hy - (4.4 if s.big else 2.95)   # v2.3 form box
        for hz in list(s.w.hazards):
            if not s.boss_hz_live(hz): continue   # v1.1: phase-gated arena hazards
            if hz.kind == 0:
                if hR > hz.x + 0.2 and hL < hz.x + hz.w - 0.2 and s.hy > hz.y - 0.95 and s.hy <= hz.y + 0.4:
                    s.hero_hurt(hz.x + hz.w / 2, 'hazard'); return
            elif hz.kind == 3:
                if hR > hz.x + 0.2 and hL < hz.x + hz.w - 0.2 and s.hy > hz.y - 0.5 and hT < hz.y + 1.5:
                    s.hero_hurt(hz.x + hz.w / 2, 'hazard'); return
            elif hz.kind == 1:
                if s.hero != CH_BOLT and s.vent_flaming(hz) and hR > hz.x + 0.15 and hL < hz.x + 1.85 \
                        and s.hy > hz.y - 4.7 and hT < hz.y:
                    s.hero_hurt(hz.x + 1.0, 'hazard'); return
            elif hz.kind == 2:
                sx = s.saw_center_x(hz); sy = hz.y - 1.45
                dx = s.hx - sx; dy = (s.hy - 2.2) - sy
                if dx * dx + dy * dy < 2.7 * 2.7:
                    s.hero_hurt(sx, 'hazard'); return
            elif hz.kind == 4:   # v1.4 vine column: live only in its hold window
                age = s.time - hz.phase
                if 0.8 <= age <= 3.0 and hR > hz.x + 0.2 and hL < hz.x + hz.w - 0.2 \
                        and s.hy > hz.y - 3.5 and s.hy <= hz.y + 0.4:
                    h0 = s.hearts; s.hero_hurt(hz.x + hz.w / 2, 'hazard')
                    if s.hearts < h0: s.vineHits += 1
                    return
    def check_contacts(s):
        if s.done or s.dashT > 0: return
        if s.invT > 0 and s.starT <= 0: return
        for e in list(s.w.enemies):
            if e.state in (5, 4, 7, 8): continue
            eL, eR = e.x, e.x + 4.4
            eFeet = e.feetY(s.time); eTop = eFeet - 3.7
            hw = 1.2 if s.big else 0.95
            if s.hx + hw < eL + 0.3 or s.hx - hw > eR - 0.3: continue
            if s.hy < eTop - 0.9 or s.hy - (4.4 if s.big else 2.95) > eFeet + 0.3: continue   # v2.3 form box
            stomp = s.fallVy > 0.5 and s.fallPrevFeet <= eTop + 1.7
            if s.starT > 0:
                if e.state == 1: s.kick_shell(e, 1 if s.hx < e.x + 2.2 else -1)
                else: s.defeat_enemy(e)
                continue
            if e.state == 1:
                if stomp:
                    s.kick_shell(e, 1 if s.hFace else -1); s.hvy = -12.0
                else:
                    s.kick_shell(e, 1 if s.hx < e.x + 2.2 else -1)
                continue
            if e.state == 2:
                if stomp:
                    e.state = 1; e.stateT = 12.0; s.hvy = -12.0
                else:
                    s.contact_hurt(e.x + 2.2, e); return
                continue
            if e.kind == EK_SPIKY:
                if stomp: s.hvy = -13.0; s.hvx = -8.0 if s.hx < e.x + 2.2 else 8.0
                else: s.contact_hurt(e.x + 2.2, e); return
                continue
            if e.kind == EK_BOT:
                if e.state == 3:
                    if stomp and s.big:
                        s.defeat_enemy(e); s.hvy = -13.0
                    elif stomp: s.hvy = -13.0
                    else: s.contact_hurt(e.x + 2.2, e); return
                elif stomp:
                    e.state = 4; e.stateT = 3.0; s.hvy = -13.0
                else: s.contact_hurt(e.x + 2.2, e); return
                continue
            if stomp:
                if e.kind == EK_WINGED: e.surfY = eFeet
                e.state = 1; e.stateT = 12.0; s.hvy = -13.0
            else:
                s.contact_hurt(e.x + 2.2, e); return

    # ---------- frame ----------
    def step(s, dt=DT):
        if s.done: return
        s.prevHx = s.hx   # v2.3-beta6: the flag gate sweeps prevHx -> hx (crossing, not contact)
        s.brain.think(dt)
        if s.done: return
        # v2.3-beta25: the gate intro is a WAIT STATE (updateLevel port):
        # the brain's pads are wiped, the hero walks in at the slowed
        # pace during the last beat, and hero_hurt is frozen (below)
        s.introWalk = False
        if s.introT > 0:
            s.introT -= dt
            s.clear_pad()
            if s.boss is not None and s.introT < 1.15:
                s.introWalk = True
                mark = s.boss.arenaX0 + 2.0
                hcx = s.hx + 1.3
                if hcx < mark - 0.5: s.padR = True
                elif hcx > mark + 0.5: s.padL = True
                if (s.padL or s.padR) and s.onGround and abs(s.hvx) < 0.4 and s.introT < 1.05:
                    s.jumpBufT = 0.15; s.jumpHeld = True
        s.time += dt
        if s.invT > 0: s.invT -= dt
        if s.starT > 0: s.starT -= dt
        if s.fireCdT > 0: s.fireCdT -= dt
        if s.tube_cd > 0: s.tube_cd -= dt   # v2.3-beta14
        for pl in s.w.plats:
            if pl.dyn in (1, 2):
                off = (ping01(s.time * 0.14 + pl.phase) - 0.5) * 12.0
                nx = pl.baseX + off if pl.dyn == 1 else pl.baseX
                ny = pl.baseY + off if pl.dyn == 2 else pl.baseY
                pl.prevDx, pl.prevDy = nx - pl.x, ny - pl.y
                pl.x, pl.y = nx, ny
            else:
                pl.prevDx = pl.prevDy = 0.0
        for e in s.w.enemies: s.update_enemy(e, dt)
        s.step_hero(dt)
        if s.done: return
        s.update_fireballs(dt)
        s.shell_vs_enemies()
        for c in s.w.coins:   # v2.2-beta5: coin pickups (updateLevel port)
            if c[2] or abs(s.hx - c[0]) >= 1.7: continue
            if s.hy > c[1] - 3.4 and s.hy < c[1] + 1.6:
                c[2] = True; s.coinsGot += 1
        for pw in s.w.powers:
            if pw[3] or abs(s.hx - pw[1]) > 1.9 or s.hy < pw[2] - (4.6 if s.big else 3.1) or s.hy > pw[2] + 1.6: continue
            pw[3] = True; s.powersGot += 1
            if pw[0] == PW_STAR: s.starT = 8.0
            elif pw[0] == PW_HEART:
                if s.hearts < 5: s.hearts += 1
            elif pw[0] == PW_BLOOM: s.big = True; s.fire = True   # v2.3: grow + fire
            elif not s.big: s.big = True                          # v2.3: berry grows the form
            else: s.coinsGot += 5                                 # berry while BIG pays coins
        if getattr(s.brain, 'EXPLORES', False):   # v2.3-beta14: shard touch (updateRooms port)
            for sh in s.w.shards:
                if sh.got: continue
                if abs((s.hx + 1.3) - (sh.x + 1)) < 2.3 and s.hy > sh.y - 6.4 \
                        and s.hy - (4.6 if s.big else 3.1) < sh.y - 0.2:
                    sh.got = True; s.shardsGot += 1
        s.update_rooms(dt)   # v2.3-beta27: the arena wave machine (updateRooms port)
        s.check_hazards()
        if s.done: return
        s.check_flare()
        if s.done: return
        s.check_contacts()
        if s.done: return
        # v2.2-beta5: the boss sequence (bossTriggerCheck / updateBoss /
        # checkBossContact / shots / waves — updateLevel's order)
        if s.boss is not None:
            s.boss_trigger_check()
            s.update_boss(dt)
            s.check_boss_contact()
            if s.done: return
            s.update_boss_shots(dt)
            s.update_waves(dt)
            if s.done: return
        s.maxX = max(s.maxX, s.hx)
        if not s.in_room and s.boss is None and s.w.bossGateX is not None and s.hx >= s.w.bossGateX:
            s.reachedBoss = True; s.done = True; return
        # v2.3-beta6: CROSSING, not contact (the updateLevel port) — the
        # old window (hx within 1.9 of flagX+1 AND feet within 1.4 of the
        # ground) let a hero jump the pole or fall past it and never
        # clear. The gate is the full-height plane at flagX+1, tested on
        # the swept segment; a >4-cell step is a teleport and sweeps
        # nothing; standing past the plane counts as crossed.
        if abs(s.hx - s.prevHx) > 4: s.prevHx = s.hx
        _plane = s.w.flagX + 1
        _crossed = (s.prevHx < _plane <= s.hx) or (s.prevHx > _plane >= s.hx) or (s.hx >= _plane)
        if _crossed and not s.in_room:   # v2.3-beta14: room strips live past the flag plane
            if s.boss is None or s.boss.dead:   # the flag is boss-sealed while he lives
                s.cleared = True; s.done = True

def run_attempt(idx, brain_factory, hero=None, world=None, max_seconds=180, gear=None):
    sim = Sim(idx, brain_factory, hero=hero, world=world, gear=gear)
    steps = int(max_seconds / DT)
    for _ in range(steps):
        sim.step()
        if sim.done: break
        if sim.stuckT >= 8.0:
            sim.done = True; sim.stalled = True   # AUTO's >= 8s no-progress burn (§4.3)
            break
    return sim

# ---------------- shared brain plumbing (aiThink port) ----------------
class BrainBase:
    def bind(s, sim): s.g = sim
    def __init__(s):
        s.thinkT = 0.0; s.sampleT = 0.0; s.lastX = -999.0; s.lastY = 0.0
        s.holdFull = False; s.hoverHold = False; s.poundArm = False
    def think(s, dt):
        g = s.g
        s.sampleT += dt
        if s.sampleT >= 0.5:
            s.sampleT = 0.0
            if g.onGround and abs(g.hx - s.lastX) < 0.4 and abs(g.hy - s.lastY) < 0.4:
                g.stuckT += 0.5
            else:
                g.stuckT = 0.0
            s.lastX, s.lastY = g.hx, g.hy
        s.thinkT -= dt
        if s.thinkT > 0: return
        s.thinkT = 0.1
        s.decide()
        if getattr(s, 'watchdog_on', False): s.watchdog()   # v2.3-beta4 (BrainNew only)
    # helpers shared by both brains (GameView helpers, ported)
    def gate_near(s, ahead):
        g = s.g
        for (kind, x0, x1) in g.w.gates:
            if g.hx > x0 - ahead and g.hx < x1: return (kind, x0, x1)
        return None
    def plat_over_gap(s, g0, g1):
        g = s.g
        for pl in g.w.plats:
            if pl.ghost: continue
            if pl.x + pl.w > g0 - 0.5 and pl.x < g1 + 0.5 and GY - 6.8 < pl.y < GY - 0.4: return pl
        return None
    def landing_clear(s, x0, x1):
        g = s.g
        if not g.over_ground((x0 + x1) / 2): return False
        for e in g.w.enemies:
            if e.state in (0, 6):
                if e.feetY(g.time) > GY - 2.5 and e.x + 4.4 > x0 and e.x < x1: return False
        for hz in g.w.hazards:
            if hz.kind == 0 and hz.x + hz.w > x0 and hz.x < x1 and hz.y > GY - 1.5: return False
        return True
    def died_at_pit(s, pitStart):
        g = s.g
        return any(abs(ps - pitStart) < 1.5 for ps in g.deathPits)
    def hurt_near(s, x):
        g = s.g
        return any(abs(hs - x) < 4.5 for hs in g.hurtSpots)

    def boss_floor_shell(s, g):
        # the shared floor-shell lookup (BrainNew's helper, hoisted to
        # the base in beta25 — the shared Galehawk drive reads it too)
        for e in g.w.enemies:
            if e.state == 1 and abs(e.surfY - GY) < 2: return e
        return None

    def boss_perch_shell(s, g):
        """v2.3-beta5: a still shell ON the perch the hero stands on AND
        inside try_shell_b's pickup reach — the mirror of Java's
        aiBossPerchShell. The Voltclaw st-3 branch used to press B at
        any shell merely listed on the perch; the pickup no-ops when
        the shell is out of reach and the branch had already claimed
        the tick, freezing the hero for the whole stun."""
        if g.standPlat is None: return None
        for e in g.w.enemies:
            if e.state != 1: continue
            if abs(e.surfY - g.standPlat.y) >= 0.6: continue
            if not (g.standPlat.x - 1 < e.x < g.standPlat.x + g.standPlat.w): continue
            if abs((e.x + 2.2) - g.hx) < 4.4 and abs(e.surfY - g.hy) < 3.4: return e
        return None

    def gale_plat(s, g, hcx):
        # the sweep-proof platform nearest the hero (the authored
        # pair rides at GY-6.8) — aiGalePlat port
        best = None
        for pl in g.w.plats:
            if pl.dyn != 0 or pl.ghost: continue
            if abs(pl.y - (GY - 6.8)) > 1.5: continue
            pc = pl.x + pl.w / 2
            if abs(pc - hcx) > 7.5: continue
            if best is None or abs(pc - hcx) < abs(best.x + best.w / 2 - hcx): best = pl
        return best

    # v2.3-beta25: GALEHAWK'S REAL PLAYS (aiBossDriveGale port — the
    # bait post across the mast, hold for the crash, convert the
    # WINDED, renew shells from the deck turtle, guard the gusts).
    # Shared by both brains: the game has exactly one Galehawk drive
    # now (the beta7 legacy routing is retired with its fight).
    def decide_boss_gale(s):
        g = s.g; b = g.boss
        goR = goL = jump = guard = False
        full = True
        bcx = b.cx(); hcx = g.hx + 1.3
        mastCx = b.mastX + 1.5
        window = b.st == 3 or b.st == 14
        post = mastCx + 4.5 if bcx < mastCx else mastCx - 4.5
        if not g.onGround:
            if b.invulnT > 0.35 and b.st == 14: tgt = bcx   # he stayed down (long winded): stay over him — contact only bounces while he flashes
            elif b.invulnT > 0.35: tgt = hcx + (8.0 if hcx >= bcx else -8.0)   # just hit him: clear straight away (the plat-level bounce arcs through his patrol band)
            elif not window and g.hvy > 3:
                # falling with the deck turtle under the arc: land ON it, not beside it
                tgt = post
                for e in g.w.enemies:
                    if e.kind == EK_WALKER and e.state == 0 and abs(e.x + 2.2 - hcx) < 2.4 and e.surfY > g.hy - 4:
                        tgt = e.x + 2.2; break
            else: tgt = bcx if window else post
            if abs(tgt - hcx) > 1.2: goR = tgt > hcx; goL = not goR
            g.padL = goL; g.padR = goR and not goL; g.padD = False
            if s.holdFull and g.hvy > 3: g.release_jump()
            return
        # the deck turtle is a contact hazard in every beat: stomp it
        # when it walks into the hero's ground (never mid-stoop; in a
        # window the stomp doubles as the conversion hop, tighter reach)
        if b.st != 15 and (g.standPlat is None or g.standPlat.y > GY - 1):
            reach = 2.8 if window else 3.6
            for e in g.w.enemies:
                if e.kind == EK_WALKER and e.state == 0 and abs(e.surfY - GY) < 2 \
                        and abs(e.x + 2.2 - hcx) < reach:
                    jump = True; break
            if jump:
                g.padL = False; g.padR = False; g.padD = False
                g.press_jump(); s.holdFull = full
                return
        if window:
            if g.carrying is not None:
                d = bcx - hcx
                if abs(d) > 7: goR = d > 0; goL = d < 0
                else:
                    g.hFace = d > 0; g.press_b()
            elif b.invulnT > 0.35 and b.st == 14:
                d = bcx - hcx   # he stayed down (the long winded pays two): stay on him for the second
                if abs(d) > 2.6: goR = d > 0; goL = d < 0
            elif b.invulnT > 0.35:
                d = post - hcx
                if abs(d) > 1.3: goR = d > 0; goL = d < 0
            elif (hcx - mastCx) * (bcx - mastCx) < 0 and abs(hcx - mastCx) < 5.5 \
                    and g.standPlat is None:
                # he is down ACROSS THE MAST and the hero is in the
                # mast's jump shadow (a hop from here bonks the mast's
                # upper blocks): back out to a launch point first
                launch = mastCx + (5.5 if hcx > mastCx else -5.5)
                d = launch - hcx
                if abs(d) > 1.2: goR = d > 0; goL = d < 0
            else:
                d = bcx - hcx
                if abs(d) > 2.2: goR = d > 0; goL = d < 0
                if abs(d) < 6.5: jump = True
        elif b.st == 2:
            across = (hcx - mastCx) * (bcx - mastCx) < 0
            onPlat = g.standPlat is not None and abs(g.standPlat.y - (GY - 6.8)) < 1.5
            if not across and not onPlat:
                pl = s.gale_plat(g, hcx)
                if pl is not None and abs(pl.x + pl.w / 2 - hcx) < 5:
                    d = (pl.x + pl.w / 2) - hcx
                    if abs(d) > 1.2: goR = d > 0; goL = d < 0
                    if abs(d) < 2.8: jump = True
                else:
                    d = hcx - bcx
                    goR = d > 0; goL = d < 0
                    if abs(d) < 9: jump = True
        elif b.st == 15:
            under = (b.x - 1.5 < hcx < b.x + b.bodyW + 1.5)
            across = (hcx - mastCx) * (bcx - mastCx) < 0
            if under:
                goR = hcx >= bcx; goL = not goR
            elif not across:
                pl = s.gale_plat(g, hcx)
                if pl is not None:
                    if g.standPlat is not pl:
                        d = (pl.x + pl.w / 2) - hcx
                        if abs(d) > 1.2: goR = d > 0; goL = d < 0
                        if abs(d) < 3.4: jump = True
                else:
                    d = mastCx - hcx
                    if abs(d) > 1.0: goR = d > 0; goL = d < 0
                    if abs(d) < 3.4: jump = True
        elif b.st == 1 and (b.x - 1.5 < hcx < b.x + b.bodyW + 1.5):
            # telegraphing with his body over the hero: step out from
            # under the coming stoop, away from his centre
            goR = hcx >= bcx; goL = not goR
        else:
            psh = s.boss_perch_shell(g)
            if g.carrying is None and psh is not None and b.st == 0:
                g.hFace = bcx > hcx; g.press_b()
                g.padL = False; g.padR = False; g.padD = False
                return
            sh = s.boss_floor_shell(g)
            if g.carrying is None and sh is not None and sh.state == 1 and b.st == 0 \
                    and abs(sh.x + 2.2 - hcx) < 9:
                d = (sh.x + 2.2) - hcx
                if abs(d) > 1.1: goR = d > 0; goL = d < 0
                else:
                    g.hFace = bcx > hcx; g.press_b()
            elif b.st == 0 and g.carrying is None and s.gale_plat(g, post) is not None:
                # wait out the patrol on the platform beside the post:
                # the turtle can't reach it, the patrol band passes over
                pl = s.gale_plat(g, post)
                if g.standPlat is not pl:
                    d = (pl.x + pl.w / 2) - hcx
                    if abs(d) > 1.2: goR = d > 0; goL = d < 0
                    if abs(d) < 3.2: jump = True
            else:
                d = post - hcx
                if abs(d) > 1.3: goR = d > 0; goL = d < 0
                for e in g.w.enemies:
                    if e.kind == EK_WALKER and e.state == 0 and abs(e.surfY - GY) < 2 \
                            and abs(e.x + 2.2 - hcx) < 4.5 and abs(e.x + 2.2 - post) < abs(hcx - post):
                        jump = True; break
            if b.windForce != 0 and g.hero == CH_GEAR:
                goR = goL = False; guard = True; jump = False
        g.padL = goL; g.padR = goR and not goL; g.padD = guard
        if jump: g.press_jump(); s.holdFull = full

# ---------------- OLD BRAIN (v0.5-v2.0 aiDecide, ported as-is) ----------------
class BrainOld(BrainBase):
    def decide(s):
        g = s.g
        if g.boss is not None and g.boss.active and not g.boss.dead:
            s.decide_boss(); return
        goR, goL, jump, full = True, False, False, True
        front = g.hx + 1.2
        if g.onGround:
            s.holdFull = False
            gNow = s.gate_near(30.0)
            if gNow is None or gNow[0] != GK_HOVER: s.hoverHold = False
            if g.standPlat is None or not g.standPlat.cracked: s.poundArm = False
            if gNow is not None:
                if gNow[0] == GK_HOVER and g.hero == CH_BOLT: s.hoverHold = True
                if gNow[0] == GK_POUND and g.hero == CH_GEAR and g.standPlat is not None \
                        and g.standPlat.cracked and not s.poundArm:
                    jump = True; full = False; s.poundArm = True
            seg = g.seg_at(g.hx)
            if g.standPlat is not None and not g.standPlat.ghost and g.hy < GY - 0.6 and not g.over_ground(g.hx):
                pl = g.standPlat
                if pl.dyn in (1, 2):
                    gEnd = g.next_seg_start(pl.x)
                    if pl.x + pl.w >= gEnd - 0.6: jump = True; full = True
                    else:
                        goR = g.hx < pl.x + pl.w / 2 - 0.5
                        goL = g.hx > pl.x + pl.w / 2 + 1.5
                elif pl.x + pl.w - g.hx < 3.6: jump = True; full = True
            if g.standPlat is not None and g.standPlat.ghost and GY - 3.3 < g.hy < GY - 0.2:
                jump = True; full = False
            if seg is not None and g.standPlat is None:
                gapStart = seg[1]; gapEnd = g.next_seg_start(gapStart)
                dist = gapStart - g.hx
                if gapEnd > gapStart + 0.5 and dist < 30 and dist > -2:
                    aid = s.plat_over_gap(gapStart, gapEnd)
                    spr = None
                    for (sx, sy) in g.w.springs:
                        if abs(sy - GY) < 0.6 and gapStart - 7 < sx < gapStart + 1: spr = (sx, sy)
                    if spr is not None and dist > 3.4:
                        if 0 < spr[0] + 1.5 - g.hx < 5.5: jump = True; full = False
                    elif aid is not None and aid.dyn in (1, 2):
                        if dist < 4.2 and aid.x > gapStart + 1.2: goR = False
                    elif dist <= (4.4 if s.died_at_pit(gapStart) else 2.1) and dist > -0.5:
                        jump = True; full = True
            for e in g.w.enemies:
                if e.state not in (0, 6): continue
                ef = e.feetY(g.time)
                if abs(ef - g.hy) > 2.6: continue
                d = (e.x + 2.2) - g.hx
                if d < 0.5 or d > 9.5: continue
                risky = e.kind == EK_SPIKY or (e.kind == EK_BOT and e.state == 3) or s.hurt_near(e.x + 2.2)
                if risky:
                    if d < 6: jump = True; full = True
                elif s.landing_clear(g.hx + 11, g.hx + 17):
                    if d < 6: jump = True; full = True
                elif d < 4.4:
                    jump = True; full = False
                break
            for (sx, sy) in g.w.solids:
                if 0.2 < sx - front < 4.2 and g.hy > sy - 0.4 and g.hy - 4.4 < sy + 3:
                    jump = True; full = False; break
            if g.stuckT > 4.5: goL = True; goR = False
            elif g.stuckT > 2.5: jump = True; full = True
        else:
            goR = True
            gAir = s.gate_near(30.0)
            if gAir is not None and gAir[0] == GK_DASH and g.hero == CH_VEX and not g.airDashUsed and g.hvy > 1:
                g.press_b()
            if gAir is not None and gAir[0] == GK_DOUBLE and g.hero == CH_PAX and not g.djUsed and g.hvy > -3:
                g.press_jump(); s.holdFull = True
            if s.hoverHold and g.hero == CH_BOLT:
                g.jumpHeld = True
            elif s.holdFull:
                if g.hvy > 3: g.release_jump()
            elif g.jumpHeld:
                g.release_jump()
            if g.standPlat is None and g.hvy > 6:
                for pl in g.w.plats:
                    if pl.ghost or pl.dyn != 0: continue
                    if g.hy < pl.y and pl.y - g.hy < 4 and pl.x + pl.w - 0.5 < g.hx < pl.x + pl.w + 3:
                        goL = True; goR = False
        g.padL = goL; g.padR = goR and not goL
        g.padD = s.poundArm and g.hero == CH_GEAR and not g.onGround
        if jump:
            g.press_jump(); s.holdFull = full

    # ---- the v1.1-v2.2-beta4 boss driver (aiBossDrive, ported as-is):
    # the shallow teaser brain AUTO took into boss fights through beta4.
    # It is King-Gear-shaped: stomp the open core, stage shells, dodge the
    # charge — with per-boss rules only where v1.4/v1.6 bolted them on.
    def decide_boss(s):
        g = s.g; b = g.boss
        if b.cfg == BOSS_GALE:
            return s.decide_boss_gale()   # v2.3-beta25: one Galehawk drive (see BrainBase)
        goR = goL = jump = guard = False
        full = True
        bcx = b.cx()
        coreOpen = b.st == 3 or b.st == 6 or (b.st == 5 and b.slamPh == 1)
        if not g.onGround:
            if coreOpen:
                d = bcx - g.hx
                if abs(d) > 1.2: goR = d > 0; goL = d < 0
            g.padL = goL; g.padR = goR and not goL; g.padD = False
            if s.holdFull and g.hvy > 3: g.release_jump()
            return
        for wv in g.bossWaves:
            d = (g.hx + 1.0) - wv[0]
            sgn = 0 if d == 0 else (1 if d > 0 else -1)
            if sgn == wv[1] and abs(d) < 3.2: jump = True; break
            if abs(d) < 1.2: jump = True; break
        gearGuard = False
        if not jump:
            for sh in g.bossShots:
                sx, sy, svy, svx = sh[0], sh[1], sh[3], sh[2]
                tLand = -1.0; lx = sx
                t = 0.05
                while t < 1.2:
                    svy += 62.0 * 0.05; sx += svx * 0.05; sy += svy * 0.05
                    if sy >= GY: tLand = t; lx = sx; break
                    t += 0.05
                if 0 < tLand <= 0.35 and abs(lx - (g.hx + 1)) < 3:
                    if g.hero == CH_GEAR and b.st == 2: gearGuard = True
                    elif g.hero == CH_BOLT: jump = True; full = False
                    else:
                        d = (g.hx + 1) - lx
                        goR = d > 0; goL = d < 0; jump = abs(d) < 1.2
                    break
        if gearGuard:
            g.padL = False; g.padR = False; g.padD = True; return
        flareFlee = b.cfg == BOSS_FORGE and g.hero != CH_BOLT \
            and (b.flareT > 0 or b.heatT > g.flare_cycle() - 2)
        flareX = 0.0
        if flareFlee:
            gA = g.forge_grate(0); gB = g.forge_grate(1)
            cA = (gA[0] + gA[1]) / 2; cB = (gB[0] + gB[1]) / 2
            flareX = cA if abs(cA - (g.hx + 1.3)) < abs(cB - (g.hx + 1.3)) else cB
            if abs(g.hx + 1.3 - flareX) < 1.6: flareFlee = False
        if flareFlee:
            d = flareX - (g.hx + 1.3)
            goR = d > 0; goL = d < 0; jump = False
        elif not jump and coreOpen:
            shell = None
            for e in g.w.enemies:
                if e.state == 1 and abs(e.surfY - GY) < 2: shell = e; break
            if shell is not None and g.boss_phase() >= 2 and abs(shell.x - b.x) < 13:
                scx = shell.x + 2.2
                standX = scx - 5.4 if bcx < scx else scx + 5.4
                d = standX - g.hx
                if abs(d) > 1.3: goR = d > 0; goL = d < 0
                else: goR = bcx > scx; goL = bcx < scx
            else:
                d = bcx - g.hx
                if abs(d) > 2.4: goR = d > 0; goL = d < 0
                if abs(d) < 6: jump = True
        elif not jump and b.st == 5:
            mid = (b.arenaX0 + b.arenaX1) / 2
            d = g.hx - mid
            want = mid + 10 if d >= 0 else mid - 10
            dd = want - g.hx
            if abs(dd) > 1.5: goR = dd > 0; goL = dd < 0
        elif not jump and b.st in (2, 9):
            d = g.hx - bcx
            goR = d > 0; goL = d < 0
            if g.hero == CH_VEX and (g.hx < b.arenaX0 + 7 or g.hx > b.arenaX1 + 1):
                g.press_b()
            elif abs(d) < 7:
                jump = True
                if g.hero == CH_BOLT: full = False
        elif not jump:
            onVent = False
            if g.boss_phase() >= 3:
                for hz in g.w.hazards:
                    if hz.kind == 1 and hz.bossHz == 3 and (g.time + hz.phase) % 2.6 >= 2.15 \
                            and hz.x - 2.5 < g.hx < hz.x + 3.5: onVent = True; break
            onVine = False
            if b.cfg == BOSS_BRAMBLE:
                for hz in g.w.hazards:
                    if hz.kind == 4 and g.time - hz.phase < 3.0 and hz.x - 2.5 < g.hx < hz.x + 3.5:
                        onVine = True; break
            minion = None
            for e in g.w.enemies:
                if e.kind == EK_WALKER and e.state == 0 and abs(e.surfY - GY) < 2 \
                        and ((e.x - g.hx) > 0) == ((bcx - g.hx) > 0) and abs(e.x - g.hx) < abs(bcx - g.hx):
                    minion = e; break
            shell = None
            for e in g.w.enemies:
                if e.state == 1 and abs(e.surfY - GY) < 2: shell = e; break
            if onVent or onVine:
                goR = g.hx < (b.arenaX0 + b.arenaX1) / 2; goL = not goR
            elif minion is not None:
                d = (minion.x + 2.2) - g.hx
                if abs(d) > 2.2: goR = d > 0; goL = d < 0
                if abs(d) < 5.5: jump = True
            elif shell is not None and b.st not in (1, 10):
                scx = shell.x + 2.2
                standX = scx - 5.4 if bcx < scx else scx + 5.4
                d = standX - g.hx
                if abs(d) > 1.3: goR = d > 0; goL = d < 0
                else: goR = bcx > scx; goL = bcx < scx
            elif b.cfg == BOSS_GALE and b.st in (0, 1):
                mastCx = b.mastX + 1.5
                standX = mastCx + 4 if b.cx() < mastCx else mastCx - 4
                d = standX - g.hx
                if abs(d) > 1.3: goR = d > 0; goL = d < 0
            else:
                mid = (b.arenaX0 + b.arenaX1) / 2 + 4
                d = mid - g.hx
                if abs(d) > 3: goR = d > 0; goL = d < 0
                if abs(bcx - g.hx) < 6: goR = g.hx > bcx; goL = g.hx < bcx
        if b.cfg == BOSS_GALE and b.windForce != 0 and not coreOpen:
            if g.hero == CH_GEAR:
                goR = False; goL = False; guard = True; jump = False
            elif ((b.cx() - g.hx) > 0) == (b.windForce > 0):
                goR = b.windForce > 0; goL = not goR
        g.padL = goL; g.padR = goR and not goL; g.padD = guard
        if jump:
            g.press_jump(); s.holdFull = full

# ---------------- NEW BRAIN (v2.2-beta4 perception brain) ----------------
# Shared constants — GameView.java carries the same names/values; verify_ai
# asserts them in the Java source.
AI_SCAN_ENEMY = 13.0    # enemy lookahead, centre distance (cells)
AI_SCAN_HAZ = 10.0      # hazard lookahead
AI_FOE_JUMP_D = 7.4     # start the (full, held) jump at this centre distance:
                        # the rise clears the enemy's top band before the boxes
                        # overlap, and the fall lands ON it (the v0.5 short hop
                        # only rose ~3.3 cells into a 3.7-tall enemy = a hit)
AI_FOE_JUMP_FAST_D = 8.6  # fast closers (speeder / dashing charger) jump earlier
AI_FOE_CLOSE_D = 2.6    # point blank: retreat a step to reopen the jump window
AI_HOLD_D = 9.0         # hold position inside this distance to an unhandled threat
AI_SAFE_D = 5.6         # distance the brain keeps while holding
AI_BUDGET = {           # planning ranges (verify_ai budgets): a gap wider than
    CH_PAX: 15.5, CH_BOLT: 24.0, CH_NOVA: 13.3, CH_GEAR: 13.3, CH_VEX: 20.5,
}

class BrainNew(BrainBase):
    # v2.3-beta26: RUN MEMORY — class state on purpose: a fresh brain
    # is built per attempt, so what must survive an attempt boundary
    # inside a run lives here. run_campaign clears it at entry (the
    # Java startAuto / startAutoCourse clears); prefs never see it.
    RUN_BAN = set()
    RUN_FAILS = {}
    def __init__(s, legacy=False):
        super().__init__()
        s.landX = None      # planned landing x (gap far edge / past an enemy)
        # v2.2-beta5: boss-brain + collecting state
        s.bossStompX = None   # airborne steering target (a minion to stomp)
        s.bossGoalX = None    # airborne steering target (a fetch / perch goal)
        s.bossPerch = None    # the ledge targeted as charge shelter
        s.detourPlat = None   # the ledge AUTO is detouring onto for loot
        s.detourPw = None     # the power-up that justified the detour (or None)
        s.detourT = 0.0       # detour patience (s); expiry abandons the loot
        # v2.3-beta4: block awareness + detour blacklist + progress
        # watchdog. legacy=True replays the pre-beta4 brain (the stall
        # fixture's control): no block scan, no blacklist, no watchdog.
        s.legacy = legacy
        s.watchdog_on = not legacy
        s.detourBan = []        # plats blacklisted for this attempt
        s.ascentBan = []        # climb targets blacklisted for this attempt
        s.ascentShift = None    # (plat, block): a shifted-takeoff climb in progress
        s.banZones = []         # (x0, x1) zones the watchdog escaped from
        s.lowRoute = False      # second stall in a zone: fancy play off there
        s.progX, s.progY, s.progT = 5.0, GY, 0.0   # watchdog anchor + timer
        s.escapeT = 0.0
        s.escapes = 0
        s.waitWit = None; s.waitWitPrev = None   # deliberate-wait witness value
        # v2.3-beta14 EXPLORATION state (GameView aiExplore* mirror).
        # legacy replays the pre-beta4 brain: no exploration at all.
        s.EXPLORES = not legacy
        s.goalKind = None; s.goalObj = None   # 'door'/'exit'/'chest'/'shard'/'tube'
        s.goalX = 0.0; s.goalY = 0.0; s.goalT = 0.0
        s.goalPlat = None                     # the ledge handed to the detour layer
        s.goalBan = []                        # goals blacklisted for this attempt
        s.doorsDone = []                      # doors whose rooms are explored
        s.tubeMemo = []                       # (tube, expiry) rides, pair-wide
        s.roomT = 0.0; s.roomExpired = False; s.roomWasIn = False
        s.mountT = 0.0   # vault-mount hop in flight: steering stays neutral
        # v2.3-beta26: the ROOM PLANNER state (GameView aiPlan* mirror).
        # Per-attempt (a fresh brain per attempt): the plan itself.
        s.pNodes = []        # [x0, x1, topY, springX|-1] per node
        s.pNodePlat = []     # the Plat behind a node (None = floor)
        s.planPath = []      # node indices, hero's node first
        s.planStep = 0
        s.planGoal = None    # the goal object (or detour Plat) served
        s.planForDetour = False
        s.planTx = 0.0; s.planTy = 0.0
        s.planEdgeT = 0.0
        s.planFails = 0
        s.planBanEdges = []  # "a>b" edges banned for this goal
        # v2.3-beta27: the ARENA FIGHT goal + Nova's CLIMB DISCIPLINE
        # (GameView aiArenaSelect / aiClimb* mirror). fightShell is the
        # still shell the current fight goal means to kick at a Spiky.
        s.fightShell = None
        s.fightPerch = None    # the plat the fight goal is serving as a refuge
        s.fightFromState = 0   # the enemy state the fight goal was chosen in
        s.arenaBans = 0        # fight goals that burned their whole budget this visit
        s.climbKey = None      # face key of the current climb episode
        s.climbT = 0.0         # accumulated climb seconds this episode
        s.climbBaseY = 0.0     # hy where the episode's first climb began
        s.climbIdleT = 9.0     # seconds since the last climb (episode window)
        s.climbStruck = False  # this episode already paid its strike
        s.climbDropMode = False  # dropping off an unjustified face: press away, no re-grab till grounded
        s.climbDropDir = 1       # the face direction the drop mode is escaping

    def block_threat(s, x0, x1, refY=None):
        """A Nexus block whose bump span intersects [x0, x1] at the
        height a jump from the current footing would meet it — the
        block the old brain could not see at all (genWide places blocks
        the AI's scan never modelled). None when legacy or clear."""
        if s.legacy: return None
        g = s.g
        ry = (g.hy - 5.0) if refY is None else refY
        for bl in g.w.blocks:
            if abs(bl[1] - ry) < 1.6 and bl[0] - 1.4 < x1 and bl[0] + 4.4 > x0:
                return bl
        return None

    def in_ban_zone(s, x):
        return any(b0 - 2 < x < b1 + 2 for (b0, b1) in s.banZones)

    def watchdog(s):
        """v2.3-beta4: NO PERMANENT STALLS. Runs at the 10 Hz think
        tick after decide(). Progress = passing the anchor by 2.5 in x,
        or a 3+ height change while not losing ground (climbs count).
        A deliberate wait is exempt ONLY while its witness verifiably
        cycles (patrol x, ferry x, vent cycle). At 6.0s without
        progress: ESCAPE — blacklist the zone, drop any detour, back
        out to the anchor's left with a full jump; a second stall
        inside an already-banned zone sets lowRoute (detours and
        climbs in the zone are suppressed for the rest of the
        attempt). Boss fights are exempt (the anchor follows the
        hero). Escapes never burn attempts — the 8s stillness rule
        in aiThink is unchanged and still can."""
        g = s.g
        if g.boss is not None and g.boss.active and not g.boss.dead:
            s.progX, s.progY, s.progT = g.hx, g.hy, 0.0
            return
        if abs(g.hx - s.progX) > 30 or abs(g.hy - s.progY) > 30:
            s.progX, s.progY, s.progT = g.hx, g.hy, 0.0   # respawn teleport: re-anchor
            return
        if s.escapeT > 0:
            s.escapeT -= 0.1
            g.padR = False
            g.padL = g.hx > s.progX - 6.0
            if s.escapeT <= 0: s.progX, s.progY, s.progT = g.hx, g.hy, 0.0
            s.waitWitPrev = s.waitWit
            return
        if g.hx > s.progX + 2.5 or (abs(g.hy - s.progY) > 3.0 and g.hx > s.progX - 1.0):
            s.progX, s.progY, s.progT = g.hx, g.hy, 0.0
        else:
            wit = s.waitWit
            if wit is not None and s.waitWitPrev is not None and abs(wit - s.waitWitPrev) > 0.03:
                s.progT = 0.0    # the thing waited for is verifiably cycling
            else:
                s.progT += 0.1
        s.waitWitPrev = s.waitWit
        if s.progT >= 6.0:
            zx0, zx1 = s.progX - 6.0, s.progX + 10.0
            if any(zx0 < b1 and zx1 > b0 for (b0, b1) in s.banZones):
                # second stall in a zone the watchdog already escaped:
                # fancy play is off here AND the attempt burns through
                # the unchanged 8s rule — a motion loop in a banned zone
                # defeats the stillness sampler by construction, so the
                # watchdog feeds the sampler the truth. AUTO then moves
                # to its next attempt (and stops after 5, as designed)
                # instead of looping until the 45-minute cap.
                s.lowRoute = True
                g.stuckT = 8.0
            s.banZones.append((zx0, zx1))
            if s.detourPlat is not None:
                if s.detourPlat not in s.detourBan: s.detourBan.append(s.detourPlat)
                s.detourPlat = None; s.detourPw = None
            if s.goalKind is not None: s.goal_ban_now()   # v2.3-beta14: an escape abandons the goal that stalled
            s.landX = None
            s.escapes += 1
            s.escapeT = 1.1
            s.progT = 0.0
            if g.onGround: g.press_jump(); s.holdFull = True
    # ---------- v2.3-beta14 EXPLORATION (GameView aiExplore* ports) ----------
    def loot_reachable(s, x, y):
        g = s.g
        if g.in_room: return True
        if abs(y - GY) < 1.2 and g.seg_at(x) is not None: return True
        for pl in g.w.plats:
            if abs(pl.y - y) < 0.9 and pl.x - 1 < x < pl.x + pl.w + 1: return True
        return False
    def set_goal(s, kind, obj, x, y, budget):
        s.goalKind, s.goalObj, s.goalX, s.goalY, s.goalT = kind, obj, x, y, budget
        s.goalPlat = None
        if kind == 'fight': s.fightFromState = obj.state   # v2.3-beta27: done when the target leaves this state
    def goal_clear(s):
        s.goalKind = None; s.goalObj = None; s.goalPlat = None
        s.fightShell = None   # v2.3-beta27: a cleared goal drops its shell play
        s.fightPerch = None
    def goal_ban_now(s):
        if s.goalObj is not None and not any(b is s.goalObj for b in s.goalBan):
            s.goalBan.append(s.goalObj)
        if s.planGoal is not None and s.planGoal is s.goalObj: s.plan_clear()   # v2.3-beta26
        s.goal_clear()
    def tube_memo_live(s, t):
        g = s.g
        return any((m is t or (t.pair is not None and m is t.pair)) and g.time < mt
                   for (m, mt) in s.tubeMemo)
    def explore_tick(s):
        g = s.g
        heroCx = g.hx + 1.3
        if g.in_room and not s.roomWasIn: s.roomT = 50.0; s.roomExpired = False; s.arenaBans = 0   # v2.3-beta27: per-visit fight tally
        if not g.in_room and s.roomWasIn: s.roomT = 0.0; s.plan_clear()   # v2.3-beta26: leaving retires the plan
        s.roomWasIn = g.in_room
        if s.goalKind is not None:
            done = False
            if s.goalKind == 'fight':
                # v2.3-beta27: the target moves — refresh the steering
                # point every tick. The shell we meant to kick may wake
                # (state 0): then IT is the stompable target again.
                if s.fightShell is not None and s.fightShell.state == 0:
                    s.goalObj = s.fightShell; s.fightShell = None
                    s.goalT = max(s.goalT, 6.0)
                e = s.goalObj
                # v2.3-beta27 PERCH PLAY: the room's plats are the
                # designed refuge. When foes converge (2+ live foes
                # close at her level, or a charger dashing near), the
                # serve point becomes the nearest plat top and the
                # planner routes her up — from the perch the pack
                # passes below out of reach; when the target crosses
                # under her, the serve flips back to the foe and the
                # plan's drop edge + the air branch's stomp steering
                # put her on his head.
                perch = None
                if g.in_room:
                    near = 0; dashNear = False
                    for oe in g.w.enemies:
                        if oe.state not in (0, 6) or not (g.room_x0 <= oe.x < g.room_x0 + 54.0): continue
                        if abs(oe.feetY(g.time) - g.hy) >= 3.5: continue
                        od = abs((oe.x + 2.2) - heroCx)
                        if od < 9: near += 1
                        if oe.kind == EK_CHARGER and oe.state == 6 and od < 13: dashNear = True
                    if near >= 2 or dashNear:
                        # the perch nearest the TARGET (she fights
                        # where he patrols, not where she happens to be)
                        bd = 1e9
                        for pl in g.w.plats:
                            if pl.ghost or pl.dyn != 0 or pl.cracked or pl.w >= 53: continue
                            if pl.x < g.room_x0 - 0.5 or pl.x + pl.w > g.room_x0 + 54.5: continue
                            d = abs((pl.x + pl.w / 2) - (e.x + 2.2))
                            if d < bd: bd = d; perch = pl
                if perch is not None and not (g.standPlat is perch and e.state in (0, 6)
                        and abs((e.x + 2.2) - heroCx) < 5.5):
                    s.fightPerch = perch
                    s.goalX = perch.x + perch.w / 2; s.goalY = perch.y
                else:
                    s.fightPerch = None
                    if s.fightShell is not None and s.fightShell.state == 1:
                        # aim THROUGH the shell, at a point past it on
                        # the Spiky's side: walking to the serve point
                        # crosses the shell, and the crossing IS the
                        # kick (a stand-off point short of the shell
                        # was never crossed, so the kick never fired)
                        scx = s.fightShell.x + 2.2; tcx = e.x + 2.2
                        s.goalX = scx + (2.6 if scx < tcx else -2.6)
                    else:
                        if s.fightShell is not None and s.fightShell.state != 1:
                            s.fightShell = None   # kicked / gone: steer at the target itself
                        s.goalX = e.x + 2.2
                    s.goalY = GY
                if s.planGoal is e and abs(s.planTx - s.goalX) + abs(s.planTy - s.goalY) > 7:
                    s.plan_clear()   # the serve point moved: replan to it
                if s.fightFromState == 1:
                    # a WAIT goal (a still shell between waves): done
                    # when the shell leaves state 1 — and it YIELDS the
                    # moment any real foe is live in the strip, so a
                    # fresh wave never finds her parked beside it.
                    done = (e.state != 1) or not (1 <= g.arena_wave <= 8)
                    if not done:
                        for oe in g.w.enemies:
                            if oe is not e and oe.state in (0, 6) \
                                    and g.room_x0 <= oe.x < g.room_x0 + 54.0:
                                done = True; break
                else:
                    # a live target is engaged in state 0 AND in the
                    # charger's dash state 6 (the foe scan's own pair);
                    # done only when it is neutralised (shelled / dead)
                    done = (e.state not in (0, 6)) or not (1 <= g.arena_wave <= 8)
                if s.arena_retreat():
                    # v2.3-beta27: the arena is OPTIONAL content (its
                    # chests are the prize, the level is the job) — a
                    # losing fight is abandoned AT ONCE: the exit goal
                    # is set directly, not via the (grounded-gated)
                    # selection, so even a wall-clinging hero gets it —
                    # the return steering's away-press is itself the
                    # climb disengage, then the plan routes her out
                    # from the floor.
                    for d in g.w.doors:
                        if d.is_exit:
                            s.goal_clear()
                            s.set_goal('exit', d, d.x + 2.5, d.y, 20.0)
                            done = False
                            break
                    else:
                        done = True
            elif s.goalKind == 'chest': done = s.goalObj.opened
            elif s.goalKind == 'shard': done = s.goalObj.got
            elif s.goalKind == 'door': done = g.in_room
            elif s.goalKind == 'exit': done = not g.in_room
            elif s.goalKind == 'tube':
                t = s.goalObj
                done = t.pair is not None and abs(heroCx - (t.pair.x + 1.5)) < 4 and abs(g.hy - t.pair.y) < 3.5
            if done:
                if s.goalKind == 'door' and not any(d is s.goalObj for d in s.doorsDone):
                    s.doorsDone.append(s.goalObj)
                if s.goalKind == 'tube':
                    s.tubeMemo.append((s.goalObj, g.time + 25.0))
                    if s.goalObj.pair is not None: s.tubeMemo.append((s.goalObj.pair, g.time + 25.0))
                s.goal_clear()
                s.progX, s.progY, s.progT = g.hx, g.hy, 0.0
            elif s.goalPlat is not None and any(b is s.goalPlat for b in s.detourBan):
                s.goal_ban_now()
            else:
                s.goalT -= 0.1
                if s.goalT <= 0:
                    # v2.3-beta26: a room prize that burned its budget is
                    # an execution failure in the run memory
                    if g.in_room and s.goalKind in ('chest', 'shard'):
                        s.run_note_fail(s.goal_key(s.goalKind, s.goalX, s.goalY), False)
                    if g.in_room and s.goalKind == 'fight':
                        s.arenaBans += 1   # v2.3-beta27: two burned fights = the arena is done-as-possible
                    s.goal_ban_now()
        if s.mountT > 0: s.mountT -= 0.1
        if g.in_room and s.roomT > 0:
            s.roomT -= 0.1
            if s.roomT <= 0 and not s.roomExpired:
                s.roomExpired = True
                if s.goalKind is not None and s.goalKind != 'exit':
                    if s.goalKind in ('chest', 'shard'):
                        s.run_note_fail(s.goal_key(s.goalKind, s.goalX, s.goalY), False)   # v2.3-beta26
                    s.goal_ban_now()
        if s.goalKind is None and g.onGround: s.explore_select(heroCx)
        if s.goalKind is not None:
            s.waitWit = abs(s.goalX - heroCx) + abs(s.goalY - g.hy)
    def climb_key(s, faceX, d):
        return f'{s.g.idx}:CLIMB:{round(faceX * 2)}:{d}'
    def climb_justified(s):
        """A climb is a means, never a behaviour: it is justified only
        inside a designed climb shaft (a GK_CLIMB gate is near). The
        planner's graph has no climb edges, so no plan ever needs one;
        boss fights never reach this code (decide_boss returns first)."""
        gt = s.gate_near(30.0)
        return gt is not None and gt[0] == GK_CLIMB
    def climb_discipline(s, goR, goL):
        """v2.3-beta27 WALL-CLIMB DISCIPLINE (GameView aiClimbDiscipline
        mirror). Runs at the pad-write end of decide. Climbing is a
        means, never a behaviour: while Nova climbs a face no climb
        gate justifies, seven cells of ascent in one episode (or 2.5s
        of slow creep — the bound is distance-first because the room
        wall re-grabs seamlessly and summits in ~1.5s) pays one
        run-memory strike against the face and enters DROP MODE: the
        pads press AWAY from the face — the physics' own disengage —
        and keep the toward-press suppressed until she is grounded,
        so the fall cannot re-grab (a padD slide only reaches the
        current wall segment's bottom and ratchets). An episode spans
        re-grabs at the same face within a second. A face with two
        strikes is banned for the run: the want-press toward it is
        suppressed at the pads and the grab never engages."""
        g = s.g
        if g.hero != CH_NOVA:
            s.climbDropMode = False
            return goR, goL
        if g.climbing:
            key = s.climb_key(g.climbFaceX, g.climbDir)
            if key != s.climbKey:
                s.climbKey = key; s.climbT = 0.0; s.climbStruck = False
                s.climbBaseY = g.hy
            s.climbIdleT = 0.0
            s.climbT += 0.1
            if (s.climbBaseY - g.hy > 7.0 or s.climbT > 2.5) and not s.climb_justified():
                if not s.climbStruck:
                    s.climbStruck = True
                    s.run_note_fail(key, False)
                s.climbDropMode = True; s.climbDropDir = g.climbDir
            if s.climbDropMode:
                if g.climbDir > 0: return False, True
                return True, False
            return goR, goL
        s.climbIdleT += 0.1
        if s.climbIdleT > 1.0:
            s.climbKey = None; s.climbT = 0.0; s.climbStruck = False
        if s.climbDropMode:
            if g.onGround:
                s.climbDropMode = False
            else:
                if s.climbDropDir > 0: goR = False
                else: goL = False
                return goR, goL
        want = (1 if goR else 0) - (1 if goL else 0)
        if want != 0:
            f = g.climb_face_at(want)
            if f is not None and s.run_banned(s.climb_key(f[2], want)):
                if want > 0: goR = False
                else: goL = False
        return goR, goL
    def arena_retreat(s):
        """v2.3-beta27: is this fight a losing one? At one heart,
        always. At two hearts, only while two or more foes are still
        live in the strip — one stomp from finishing a wave, she
        finishes it; outnumbered and bleeding, she leaves."""
        g = s.g
        if g.hearts <= 1: return True
        if g.hearts <= 2:
            live = 0
            for oe in g.w.enemies:
                if oe.state in (0, 6) and g.room_x0 <= oe.x < g.room_x0 + 54.0: live += 1
            if live >= 2: return True
        return False
    def arena_select(s, heroCx):
        """v2.3-beta27: pick the fight goal while an Enemy Arena's
        waves are live. The goal rides the base brain's own foe play
        (stomp / leap / wait, mirrored on the way back) — the goal
        only supplies the heading and keeps it current (explore_tick
        tracks the target). Order: a carried shell goes to the Spiky;
        a still shell is kicked at the Spiky; otherwise the nearest
        stompable enemy; a lone Spiky is approached last (the base
        brain leaps or waits it out, and its shell source — a shelled
        walker — always wakes back into a stompable target)."""
        g = s.g
        x0 = g.room_x0
        def in_strip(e): return x0 <= e.x < x0 + 54.0
        spiky = None; bd = 1e9
        for e in g.w.enemies:
            if e.state == 0 and e.kind == EK_SPIKY and in_strip(e):
                d = abs((e.x + 2.2) - heroCx)
                if d < bd: bd = d; spiky = e
        if spiky is not None and not any(b is spiky for b in s.goalBan):
            if g.carrying is not None:
                s.fightShell = None
                s.set_goal('fight', spiky, spiky.x + 2.2, GY, 12.0); return
            for e in g.w.enemies:
                if e.state == 1 and in_strip(e):
                    s.fightShell = e
                    scx = e.x + 2.2; tcx = spiky.x + 2.2
                    s.set_goal('fight', spiky, scx + (2.6 if scx < tcx else -2.6), GY, 12.0); return
        best = None; bd = 1e9
        for e in g.w.enemies:
            if e.state not in (0, 6) or e.kind == EK_SPIKY or not in_strip(e): continue
            if any(b is e for b in s.goalBan): continue
            d = abs((e.x + 2.2) - heroCx)
            if d < bd: bd = d; best = e
        if best is not None:
            s.fightShell = None
            s.set_goal('fight', best, best.x + 2.2, GY, 12.0); return
        if spiky is not None and not any(b is spiky for b in s.goalBan):
            s.fightShell = None
            s.set_goal('fight', spiky, spiky.x + 2.2, GY, 12.0); return
        # between waves (or with every live enemy banned): wait by the
        # nearest still shell instead of charging the room's far wall —
        # it wakes into the next stompable target on its own clock.
        best = None; bd = 1e9
        for e in g.w.enemies:
            if e.state != 1 or not in_strip(e): continue
            if any(b is e for b in s.goalBan): continue
            d = abs((e.x + 2.2) - heroCx)
            if d < bd: bd = d; best = e
        if best is not None:
            s.fightShell = None
            s.set_goal('fight', best, best.x + 2.2, GY, 12.0); return
    def explore_select(s, heroCx):
        g = s.g
        if g.in_room:
            if 1 <= g.arena_wave <= 8:
                # v2.3-beta27: an Enemy Arena mid-waves owns the room,
                # but it no longer owns the BRAIN. Pre-beta27 the goal
                # layer went silent for the whole fight (the shipped
                # suppression) and the course brain — whose only drive
                # is rightward — parked Nova on the room's back wall.
                # Now: while the room clock runs, AUTO fights
                # (arena_select); once the clock is spent, the exit
                # outranks the fight. The exit is never locked since
                # beta27, so a room is always leavable. The retreat is
                # also honest about a losing fight (arena_retreat),
                # or after two targets burned their whole budget, the
                # arena is done-as-possible and AUTO leaves with the
                # level still winnable.
                if s.roomExpired or s.arena_retreat() or s.arenaBans >= 2:
                    for d in g.w.doors:
                        if d.is_exit:
                            s.set_goal('exit', d, d.x + 2.5, d.y, 20.0); return
                    return
                s.arena_select(heroCx)
                return
            if not s.roomExpired:
                # v2.3-beta26: a room prize is only selected when the
                # planner can route to it FROM HERE and the run memory
                # hasn't retired it; an unroutable prize is retired for
                # the whole run the moment the graph proves it.
                bestC = None
                for _pass in range(8):
                    if bestC is not None: break
                    cand = None; bd = 1e9
                    for c in g.w.chests:
                        if c.opened or c.x < g.room_x0 or any(b is c for b in s.goalBan): continue
                        if s.run_banned(s.goal_key('chest', c.x + 1.7, c.y)): continue
                        d = abs((c.x + 1.7) - heroCx)
                        if d < bd: bd = d; cand = c
                    if cand is None: break
                    if s.plan_reachable(cand.x + 1.7, cand.y): bestC = cand
                    else:
                        s.run_note_fail(s.goal_key('chest', cand.x + 1.7, cand.y), True)
                        s.goalBan.append(cand)
                if bestC is not None:
                    s.set_goal('chest', bestC, bestC.x + 1.7, bestC.y, 20.0); return
                bestS = None
                for _pass in range(8):
                    if bestS is not None: break
                    cand = None; bd = 1e9
                    for sh in g.w.shards:
                        if sh.got or sh.x < g.room_x0 or any(b is sh for b in s.goalBan): continue
                        if s.run_banned(s.goal_key('shard', sh.x + 1, sh.y)): continue
                        d = abs((sh.x + 1) - heroCx)
                        if d < bd: bd = d; cand = sh
                    if cand is None: break
                    if s.plan_reachable(cand.x + 1, cand.y): bestS = cand
                    else:
                        s.run_note_fail(s.goal_key('shard', cand.x + 1, cand.y), True)
                        s.goalBan.append(cand)
                if bestS is not None:
                    s.set_goal('shard', bestS, bestS.x + 1, bestS.y, 15.0); return
                if s.detourPlat is not None: return
            for d in g.w.doors:
                if d.is_exit:
                    s.set_goal('exit', d, d.x + 2.5, d.y, 20.0); return
            return
        bossLevel = g.boss is not None
        if bossLevel and not g.boss.dead: return
        bestC = None; bd = 1e9
        for c in g.w.chests:
            if c.opened or c.reward != 0 or any(b is c for b in s.goalBan): continue
            cxp = c.x + 1.7; d = cxp - heroCx
            if bossLevel:
                if d < -3 or d > 34: continue
            elif d < -2 or d > 70: continue
            if not s.loot_reachable(cxp, c.y): continue
            if abs(d) < bd: bd = abs(d); bestC = c
        if bestC is not None:
            s.set_goal('chest', bestC, bestC.x + 1.7, bestC.y, 25.0); return
        if bossLevel: return
        bestD = None; bd = 1e9
        for d in g.w.doors:
            if d.is_exit or any(b is d for b in s.doorsDone) or any(b is d for b in s.goalBan): continue
            dxx = (d.x + 2.5) - heroCx
            if dxx < -2 or dxx > 42: continue
            if abs(dxx) < bd: bd = abs(dxx); bestD = d
        if bestD is not None:
            s.set_goal('door', bestD, bestD.x + 2.5, bestD.y, 25.0); return
        bestS = None; bd = 1e9
        for sh in g.w.shards:
            if sh.got or any(b is sh for b in s.goalBan): continue
            sxp = sh.x + 1; d = sxp - heroCx
            if d < -2 or d > 30: continue
            if not s.loot_reachable(sxp, sh.y): continue
            if abs(d) < bd: bd = abs(d); bestS = sh
        if bestS is not None:
            s.set_goal('shard', bestS, bestS.x + 1, bestS.y, 15.0); return
        bestC = None; bd = 1e9
        for c in g.w.chests:
            if c.opened or c.reward == 0 or any(b is c for b in s.goalBan): continue
            cxp = c.x + 1.7; d = cxp - heroCx
            rng = 30.0 if c.reward == 1 else 18.0
            if d < -2 or d > rng: continue
            if not s.loot_reachable(cxp, c.y): continue
            if abs(d) < bd: bd = abs(d); bestC = c
        if bestC is not None:
            s.set_goal('chest', bestC, bestC.x + 1.7, bestC.y, 20.0); return
        bestT = None; bd = 1e9
        for t in g.w.tubes:
            if t.world or t.pair is None or t.veiled or g.tube_cd > 0: continue
            if any(b is t for b in s.goalBan) or s.tube_memo_live(t): continue
            dxx = (t.x + 1.5) - heroCx
            if dxx < -2 or dxx > 30: continue
            if t.pair.x < g.hx + 12: continue
            if t.pair.x > g.w.flagX - 4: continue
            if not s.loot_reachable(t.pair.x + 1.5, t.pair.y): continue
            if abs(dxx) < bd: bd = abs(dxx); bestT = t
        if bestT is not None:
            s.set_goal('tube', bestT, bestT.x + 1.5, bestT.y, 15.0); return
    def claim_goal(s):
        g = s.g
        if s.goalKind == 'chest':
            if s.goalObj.opened: return False
            g.open_chest(s.goalObj); return True
        if s.goalKind in ('door', 'exit'):
            g.claim_door(s.goalObj); return True
        if s.goalKind == 'tube':
            t = s.goalObj
            if t.world or t.pair is None or t.veiled or g.tube_cd > 0: return False
            g.claim_tube(t); return True
        return False

    # ================= v2.3-beta26: the ROOM PLANNER (Java mirror) ====
    def plan_clear(s):
        s.planGoal = None; s.planForDetour = False
        s.planPath = []; s.planStep = 0; s.planEdgeT = 0.0
    def plan_rise_max(s):
        # Nando's graph budget is his SINGLE jump (8.3): a double-jump
        # edge would need the gate/pit machinery to spend the second
        # jump — the staircase's multi-hop routes are the honest path.
        r = 8.3 if s.g.hero == 0 else 6.2
        if G_SOLES in s.g.gear: r *= 1.06   # the guard's own Soles modifier
        return r
    def plan_range_max(s):
        return {0: 8.0, 1: 14.0, 4: 12.0}.get(s.g.hero, 6.0)
    def plan_build_graph(s):
        g = s.g
        s.pNodes = []; s.pNodePlat = []
        x0, x1 = g.room_x0, g.room_x0 + 54.0
        spans = []
        for sg in g.w.segs:
            a, b = max(sg[0], x0), min(sg[1], x1)
            if b - a > 0.5: spans.append([a, b])
        for hz in g.w.hazards:
            if hz.kind != 0 or abs(hz.y - GY) > 1.2: continue
            if hz.x + hz.w < x0 or hz.x > x1: continue
            out = []
            for sp in spans:
                if hz.x + hz.w <= sp[0] or hz.x >= sp[1]: out.append(sp); continue
                if hz.x > sp[0]: out.append([sp[0], hz.x])
                if hz.x + hz.w < sp[1]: out.append([hz.x + hz.w, sp[1]])
            spans = out
        for sp in spans:
            if sp[1] - sp[0] < 1.5: continue
            s.pNodes.append([sp[0], sp[1], GY, -1.0]); s.pNodePlat.append(None)
        for pl in g.w.plats:
            if pl.dyn != 0 or pl.ghost or pl.cracked or pl.broken: continue
            if pl.x < x0 - 0.5 or pl.x > x1 - 0.5: continue
            if pl.w >= 53: continue   # the room shell's ceiling
            s.pNodes.append([pl.x, pl.x + pl.w, pl.y, -1.0]); s.pNodePlat.append(pl)
        for (spx, spy) in g.w.springs:
            if spx < x0 or spx > x1: continue
            for i, nd in enumerate(s.pNodes):
                if nd[0] - 0.5 <= spx <= nd[1] + 0.5 and abs(nd[2] - spy) <= 1.5:
                    nd[3] = spx; break
    def plan_edge(s, a, b):
        if a == b: return 0
        if ('%d>%d' % (a, b)) in s.planBanEdges: return 0
        A = s.pNodes[a]; B = s.pNodes[b]
        rise = A[2] - B[2]
        gap = max(0.0, max(B[0] - A[1], A[0] - B[1]))
        if A[3] >= 0:
            spx = A[3]
            # the vault-mount's own proven envelope: the target's LEFT
            # edge within [sp.x - 4, sp.x + 21], top inside the bounce
            if A[2] - 16.2 <= B[2] <= A[2] - 5 and spx - 4 <= B[0] <= spx + 21: return 3
        if rise <= 0.4 and gap <= 7: return 1
        rng = s.plan_range_max() - max(0.0, rise - 4) * 0.5
        if 0.4 < rise <= s.plan_rise_max() and gap <= rng: return 2
        return 0
    def plan_serves(s, n, tx, ty):
        N = s.pNodes[n]
        if tx < N[0] - 1.6 or tx > N[1] + 1.6: return False
        return abs(ty - N[2]) < 2.6 or abs(ty - (N[2] - 1.4)) < 2.2
    def plan_hero_node(s):
        g = s.g
        if g.standPlat is not None:
            for i, pl in enumerate(s.pNodePlat):
                if pl is g.standPlat: return i
            return -1
        if not g.onGround: return -1
        cx = g.hx + 1.3
        best = -1; bd = 1e18
        for i, N in enumerate(s.pNodes):
            if s.pNodePlat[i] is not None: continue
            if N[0] - 0.5 <= cx <= N[1] + 0.5: return i
            d = abs((N[0] + N[1]) / 2 - cx)
            if d < bd: bd = d; best = i
        return best
    def plan_find(s, tx, ty):
        from collections import deque
        s.plan_build_graph()
        start = s.plan_hero_node()
        if start < 0: return None
        n = len(s.pNodes)
        prev = [-2] * n; prev[start] = -1
        q = deque([start]); found = -1
        while q:
            a = q.popleft()
            if s.plan_serves(a, tx, ty): found = a; break
            for b in range(n):
                if prev[b] == -2 and s.plan_edge(a, b) != 0:
                    prev[b] = a; q.append(b)
        if found < 0: return None
        path = []
        c = found
        while c != -1: path.append(c); c = prev[c]
        path.reverse()
        return path
    def plan_reachable(s, tx, ty): return s.plan_find(tx, ty) is not None
    def plan_start(s, goal, for_detour, tx, ty, replan):
        path = s.plan_find(tx, ty)
        if path is None: return False
        if not replan: s.planBanEdges = []; s.planFails = 0
        s.planPath = path
        s.planStep = 1 if len(path) > 1 else 0
        s.planGoal = goal; s.planForDetour = for_detour
        s.planTx = tx; s.planTy = ty; s.planEdgeT = 0.0
        return True
    def goal_key(s, kind, x, y):
        return '%d:%s:%d:%d' % (s.g.idx, kind, round(x * 2), round(y * 2))
    def run_note_fail(s, key, proof):
        if proof: BrainNew.RUN_BAN.add(key); return
        n = BrainNew.RUN_FAILS.get(key, 0) + 1
        BrainNew.RUN_FAILS[key] = n
        if n >= 2: BrainNew.RUN_BAN.add(key)
    def run_banned(s, key): return key in BrainNew.RUN_BAN
    def plan_fail_goal(s):
        if s.planForDetour:
            pl = s.planGoal
            if pl is not None:
                if not any(b is pl for b in s.detourBan): s.detourBan.append(pl)
                s.run_note_fail(s.goal_key('P', pl.x + pl.w / 2, pl.y), False)
            if s.detourPlat is s.planGoal: s.detourPlat = None; s.detourPw = None
            s.plan_clear()
        else:
            if s.goalObj is not None and s.goalObj is s.planGoal:
                s.run_note_fail(s.goal_key(s.goalKind, s.goalX, s.goalY), False)
                if s.goalKind == 'fight': s.arenaBans += 1   # v2.3-beta27: an unroutable fight counts toward the retreat
                s.goal_ban_now()
            s.plan_clear()
    def plan_drive(s):
        """Drive the active plan one think tick. Returns
        (goR, goL, jump, full, hold) when the plan produced the tick's
        steering, else None (no plan / airborne / just completed)."""
        g = s.g
        if s.planGoal is None or not s.planPath: return None
        cur = s.plan_hero_node()
        if cur < 0: return None   # airborne: the air branch steers
        if cur == s.planPath[-1]: s.plan_clear(); return None   # arrived
        if s.planStep >= len(s.planPath) or s.planPath[s.planStep - 1] != cur:
            if not s.plan_start(s.planGoal, s.planForDetour, s.planTx, s.planTy, True):
                s.plan_fail_goal(); return (False, False, False, True, False)
            if len(s.planPath) <= 1: s.plan_clear(); return None
            cur = s.planPath[0]
        src = s.planPath[s.planStep - 1]; dst = s.planPath[s.planStep]
        s.planEdgeT += 0.1
        if s.planEdgeT > 4.5:
            s.planBanEdges.append('%d>%d' % (src, dst))
            s.planFails += 1
            s.planEdgeT = 0.0
            if s.planFails >= 2: s.plan_fail_goal(); return (False, False, False, True, False)
            if not s.plan_start(s.planGoal, s.planForDetour, s.planTx, s.planTy, True):
                s.plan_fail_goal()
            return (False, False, False, True, False)
        kind = s.plan_edge(src, dst)
        A = s.pNodes[src]; B = s.pNodes[dst]
        heroCx = g.hx + 1.3; dstCx = (B[0] + B[1]) / 2
        goR = goL = jump = hold = False; full = True
        if kind == 3:
            spx = A[3]
            if abs(g.hx - spx) <= 1.0: jump = True; full = False; s.mountT = 0.9
            elif g.hx < spx - 1.0: goR = True
            else: goL = True
        elif kind == 2:
            rise = A[2] - B[2]
            if B[0] < A[1] and B[1] > A[0]:
                # overlapping spans: the target rides (partly) above
                # this surface — hop from under its centre
                if abs(heroCx - dstCx) > 1.5:
                    if dstCx > heroCx: goR = True
                    else: goL = True
                else: jump = True; full = rise > 3.4; s.landX = dstCx
            elif dstCx > heroCx:
                if g.hx >= A[1] - 3.0: jump = True; full = rise > 3.4; s.landX = dstCx
                else: goR = True
            else:
                if g.hx <= A[0] + 0.4: jump = True; full = rise > 3.4; s.landX = dstCx
                else: goL = True
        else:
            if dstCx > heroCx + 0.9: goR = True
            elif dstCx < heroCx - 0.9: goL = True
            s.landX = dstCx
        return (goR, goL, jump, full, hold)
    def plat_hostile(s, pl):
        """The hostile half of detour_safe: a patrol walking the ledge,
        spikes on it, a saw sweeping it."""
        g = s.g
        for e in g.w.enemies:
            if e.state in (1, 5, 7, 8): continue
            ef = e.feetY(g.time)
            if abs(ef - pl.y) < 1.6 and e.minX < pl.x + pl.w and e.maxX + 4.4 > pl.x:
                return True
        for hz in g.w.hazards:
            if hz.kind == 0 and abs(hz.y - pl.y) <= 1.6 and hz.x + hz.w > pl.x and hz.x < pl.x + pl.w:
                return True
            if hz.kind == 2:
                scx = g.saw_center_x(hz)
                if abs((hz.y - 1.45) - (pl.y - 2.2)) < 3.0 and pl.x - 3 < scx < pl.x + pl.w + 3:
                    return True
        return False

    def decide(s):
        g = s.g
        if g.boss is not None and g.boss.active and not g.boss.dead:
            s.decide_boss(); return
        s.waitWit = None    # v2.3-beta4: deliberate-wait witness, set below
        if s.EXPLORES: s.explore_tick()   # v2.3-beta14: the goal keeper
        goR, goL, jump, full = True, False, False, True
        hold = False        # deliberate wait: patrol / vent window / ferry
        front = g.hx + 1.2
        heroCx = g.hx + 1.3
        if g.onGround:
            s.holdFull = False
            s.landX = None
            gNow = s.gate_near(30.0)
            if gNow is None or gNow[0] != GK_HOVER: s.hoverHold = False
            if g.standPlat is None or not g.standPlat.cracked: s.poundArm = False
            if gNow is not None:
                if gNow[0] == GK_HOVER and g.hero == CH_BOLT: s.hoverHold = True
                if gNow[0] == GK_POUND and g.hero == CH_GEAR and g.standPlat is not None \
                        and g.standPlat.cracked and not s.poundArm:
                    # pound through onto the lower DECK, left of its exit
                    # spring — never directly onto the spring: ▼ stays
                    # latched at frame rate while the brain thinks at
                    # 10 Hz, so a spring bounce under a live pound gets
                    # slammed back down before any think tick can clear
                    # it. Landing on the deck clears the latch (the
                    # grounded branch below), then the deck's own
                    # spring-hop rule bounces him out. The arming window
                    # [spring-8.5, spring-4.5] is where he STANDS; the
                    # hop's drift carries the drop ~2.5 cells right.
                    # No spring below -> pound where he stands.
                    pl = g.standPlat; ready = True
                    for (sx, sy) in g.w.springs:
                        if sy > GY + 1 and pl.x - 1 <= sx <= pl.x + pl.w:
                            if g.hx > sx - 4.5:
                                ready = False; goL = True; goR = False   # too far: walk back into the window
                            elif g.hx < sx - 8.5:
                                ready = False                            # not there yet: keep walking
                            break
                    if ready:
                        jump = True; full = False; s.poundArm = True
            # ---------- PERCEPTION ----------
            seg = g.seg_at(g.hx)
            gapStart = gapEnd = None; gapDist = 1e9; aid = None; spr = None; deck = None
            if seg is not None and g.standPlat is None:
                gapStart = seg[1]; gapEnd = g.next_seg_start(gapStart)
                if gapEnd <= gapStart + 0.5: gapStart = gapEnd = None
                else:
                    gapDist = gapStart - g.hx
                    aid = s.plat_over_gap(gapStart, gapEnd)
                    if aid is None:
                        # authored ferries float BELOW the ground line
                        # (GY + 3.5), outside plat_over_gap's window —
                        # scan for a mover overlapping the gap directly
                        for pl in g.w.plats:
                            if pl.dyn in (1, 2) and pl.x + pl.w > gapStart - 1 \
                                    and pl.x < gapEnd + 1 and pl.y > GY - 7:
                                aid = pl; break
                    for pl in g.w.plats:
                        # a ground-level deck over the gap start (the pound
                        # gate's crack): plat_over_gap's window only sees
                        # plats ABOVE the ground line, so decks need this
                        if abs(pl.y - GY) <= 0.6 and pl.x <= gapStart + 0.5 and pl.x + pl.w > gapStart + 1:
                            deck = pl; break
                    for (sx, sy) in g.w.springs:
                        if abs(sy - GY) < 0.6 and gapStart - 7 < sx < gapStart + 1: spr = (sx, sy)
                if spr is not None and s.block_threat(spr[0] - 0.8, spr[0] + 3.8, GY - 5.0) is not None:
                    spr = None   # v2.3-beta4: a block over the pad kills the bounce mid-rise — treat the pad as absent
            # nearest enemy ahead at hero height
            foe = None; foeD = 1e9
            for e in g.w.enemies:
                if e.state not in (0, 6): continue
                if abs(e.feetY(g.time) - g.hy) > 3.2: continue
                d = (e.x + 2.2) - heroCx
                if 0 < d < foeD: foe, foeD = e, d
            # a still shell at hand / an enemy to throw at
            shellNear = None
            for e in g.w.enemies:
                if e.state == 1 and abs(e.surfY - g.hy) < 3.4 and abs((e.x + 2.2) - heroCx) < 4.0:
                    shellNear = e; break
            # hazards ahead
            spikes = None; vent = None; saw = None
            for hz in g.w.hazards:
                if hz.kind == 0 and abs(hz.y - g.hy) <= 1.6 and 0 < hz.x + hz.w - front < AI_SCAN_HAZ + hz.w:
                    if spikes is None or hz.x < spikes.x: spikes = hz
                elif hz.kind == 1 and g.hero != CH_BOLT and 0 < (hz.x + 1.0) - heroCx < 8.5:
                    if vent is None or hz.x < vent.x: vent = hz
                elif hz.kind == 2 and abs((hz.y - 1.45) - (g.hy - 2.2)) < 3.4:
                    scx = g.saw_center_x(hz)
                    if abs(scx - heroCx) < 7.5 and (saw is None or abs(scx - heroCx) < abs(g.saw_center_x(saw) - heroCx)):
                        saw = hz
            # ---------- SHELLS: pick up, then throw down the corridor ----------
            if g.carrying is not None:
                if foe is not None and foeD < 12.0:
                    g.press_b()   # throw: the shell clears the corridor
            elif shellNear is not None and foe is not None and foeD < AI_SCAN_ENEMY:
                g.press_b()       # pick it up; the throw comes next ticks
            # ---------- PLATFORM OVER A PIT / STAIR HOPS (v0.5 rules kept) ----------
            # (beta4: mover decks BELOW the ground line count too — authored
            # ferries ride at GY + 3.5 and the v0.5 hy window never saw them)
            # (v2.3-beta2: the block also fires when the plat's END hangs
            # over a pit the walk-off drop cannot clear — the redesign's
            # high traverses end over pits by design, and dropping from
            # dy 10-17 travels only ~8-11 cells: he must JUMP the exit,
            # never walk off it. The probe estimates the drop's landing
            # point from the fall height.)
            walkOffPit = False
            walkOffFull = True
            if g.standPlat is not None and not g.standPlat.ghost and g.standPlat.dyn == 0 \
                    and g.hy < GY - 0.6:
                _pl = g.standPlat
                _probe = _pl.x + _pl.w + 14.5 * math.sqrt(2 * (GY - g.hy) / 74.0)
                walkOffPit = not g.over_ground(_probe)
                # jump strength by the far bank's distance: a FULL jump
                # flies ~20 cells and overshoots a short far segment
                # into the NEXT pit (L14's tier -> pit -> pit chain);
                # a cut hop (~14) is the right exit for a near bank
                _edge = _pl.x + _pl.w
                _segE = g.seg_at(_edge + 0.1)
                _far = g.next_seg_start(_segE[1]) if _segE is not None else g.next_seg_start(_edge)
                walkOffFull = (_far - _edge) > 10.0
            if g.standPlat is not None and not g.standPlat.ghost \
                    and (not g.over_ground(g.hx) or walkOffPit) \
                    and (g.hy < GY - 0.6 or g.standPlat.dyn in (1, 2)):
                pl = g.standPlat
                if pl.dyn in (1, 2):
                    exiting = False
                    if pl.dyn == 2:
                        # v2.3-beta2: a vertical ride exits onto an
                        # adjacent static ledge when the car is level
                        # with it — walk off, don't centre-seek past it
                        for p2 in g.w.plats:
                            if p2.dyn == 0 and not p2.ghost and abs(p2.y - g.hy) <= 1.6 \
                                    and -3.5 <= p2.x - (pl.x + pl.w) <= 2.5:
                                exiting = True; goR = True; goL = False; break
                    gEnd = g.next_seg_start(pl.x)
                    # jump off at the far side — or, on a wide pit the ferry
                    # (a ±6 sweep) can never reach across, at its right
                    # extreme, where a full jump covers the rest
                    if pl.x + pl.w >= gEnd - 0.6 or (pl.dyn == 1 and pl.x >= pl.baseX + 5.0):
                        jump = True; full = True
                    elif not exiting:
                        goR = g.hx < pl.x + pl.w / 2 - 0.5
                        goL = g.hx > pl.x + pl.w / 2 + 1.5
                elif pl.x + pl.w - g.hx < 3.6: jump = True; full = walkOffFull
            if g.standPlat is not None and g.standPlat.ghost and GY - 3.3 < g.hy < GY - 0.2:
                jump = True; full = False
            # below-ground route (the pound gate's lower deck): a spring on
            # this deck only fires when FALLEN onto, and a full-speed hop
            # sails clean over it (the arc is 8-10 cells; the deck gives
            # him ~5). The deck routine: walk to the braking zone, STOP,
            # then hop from a near-standstill so the arc drops onto the
            # spring. Too close already -> back up into the zone first.
            if g.standPlat is not None and g.hy > GY + 0.6 and not jump:
                for (sx, sy) in g.w.springs:
                    if abs(sy - g.hy) < 0.6 and (sx + 1.5) - heroCx > 0:
                        dSpr = (sx + 1.5) - heroCx
                        if dSpr > 6.5:
                            pass                      # keep walking right
                        elif dSpr >= 4.0:
                            if abs(g.hvx) > 3.0:
                                goR = False; goL = False   # brake to a stop
                            else:
                                jump = True; full = False; s.landX = sx + 1.5
                        else:
                            goL = True; goR = False        # too close: back up
                        break
            # ---------- ENEMIES: stomp, leap, or wait out — never walk in ----------
            # Every enemy jump is FULL and held: the rise must clear the
            # enemy's top band before the boxes overlap, then the airborne
            # steering lands the fall ON it (stomp) or PAST it (risky kinds).
            if foe is not None and foeD < AI_SCAN_ENEMY and not jump:
                ec = foe.x + 2.2
                risky = foe.kind == EK_SPIKY or (foe.kind == EK_BOT and foe.state == 3) \
                    or foe.state == 6 or s.hurt_near(ec)
                approaching = (ec - heroCx) * foe.dir < 0
                # the leap must land PAST the foe with ground under the
                # whole overshoot: probe the landing window AND a far point
                # (a foe patrolling at a pit edge fails the far probe —
                # leaping there drops him in the pit; he waits instead)
                beyond = s.landing_clear(foe.x + 5.2, foe.x + 11.5) and g.over_ground(foe.x + 13.0)
                fast = foe.kind == EK_SPEEDER or foe.state == 6
                jumpD = AI_FOE_JUMP_FAST_D if fast else AI_FOE_JUMP_D
                if foeD <= AI_FOE_CLOSE_D and approaching:
                    goL = True; goR = False   # point blank: reopen the jump window
                elif risky:
                    if beyond and 3.0 < foeD <= jumpD:
                        jump = True; full = True; s.landX = foe.x + 9.0   # leap clean over
                    elif foeD <= AI_HOLD_D and (approaching or foeD <= 4.2):
                        hold = True
                        s.waitWit = foe.x   # v2.3-beta4: the patrol is the witness
                        goR = False
                        if foeD < AI_SAFE_D: goL = True
                elif foeD <= jumpD:
                    jump = True; full = True
                    s.landX = foe.x + 9.0 if (fast and beyond) else ec    # stomp target (speeders: fly over)
            # ---------- HAZARDS: time them or route around ----------
            if not jump and not hold:
                if spikes is not None:
                    dSp = spikes.x - front
                    if dSp < 4.6:
                        if s.landing_clear(spikes.x + spikes.w + 0.5, spikes.x + spikes.w + 6.5):
                            if dSp <= 3.4:
                                jump = True; full = spikes.w > 3
                                s.landX = spikes.x + spikes.w + 3.0
                        elif dSp < 3.4:
                            hold = True; goR = False
                            if foe is not None: s.waitWit = foe.x   # v2.3-beta4: waiting on the landing guard
                if vent is not None and not jump:
                    vd = (vent.x + 1.0) - heroCx
                    cyc = (g.time + vent.phase) % 2.6
                    unsafe = cyc < 1.1 or cyc >= 1.95    # flaming, or too late to clear before it flames
                    if unsafe and vd <= 7.5:
                        hold = True; goR = False
                        s.waitWit = cyc   # v2.3-beta4: the vent cycle always advances
                        if vd < 3.4: goL = True
                if saw is not None and not jump and not hold:
                    scx = g.saw_center_x(saw)
                    sd = scx - heroCx
                    if 0.5 < sd < 6.5:
                        if s.landing_clear(scx + 3.0, scx + 9.0):
                            if sd <= 4.6: jump = True; full = True; s.landX = scx + 6.0
                        elif sd <= 5.0:
                            hold = True; goR = False
                            if foe is not None: s.waitWit = foe.x   # v2.3-beta4
            # ---------- GAPS: jump at the edge, ride the aid, never walk off ----------
            if gapStart is not None and g.standPlat is None and not hold:
                gapW = gapEnd - gapStart
                trig = 4.4 if s.died_at_pit(gapStart) else (2.6 if abs(g.hvx) > 12 else 2.1)
                if spr is not None and gapDist > 3.4 and aid is None and gapW > 12.5:
                    # SPRING PROTOCOL (pits too wide to fly): hop so the arc
                    # DESCENDS onto the pad — takeoff with the pad's centre
                    # 6.8-10.5 ahead (a cut hop falls back to pad height
                    # ~10 cells out). Narrower pits ignore the pad and take
                    # the plain jump below: the v0.5 window (hop at < 5.5)
                    # rose OVER the pad and dropped him in the pit.
                    if 6.8 < spr[0] + 1.5 - g.hx < 10.5: jump = True; full = False
                elif aid is not None and aid.dyn in (1, 2) and gapW > 12.5:
                    # FERRY PROTOCOL (pits too wide to fly): board only when
                    # the ferry sits at the near edge, else wait (deliberate
                    # wait). Above-line ferries are hopped aboard; authored
                    # ferries ride BELOW the line (GY + 3.5) — he steps off
                    # the edge and drops onto the deck.
                    if gapDist < 7:
                        if aid.y > GY:
                            # below-line ferry: board only when its deck
                            # covers the drop zone past the edge (he falls
                            # ~4.5 cells travelling) — boarding at the left
                            # extreme drops him on the lip at full speed
                            # and he slides off before he can centre.
                            if aid.x + aid.w >= gapStart + 5.5 and aid.x <= gapStart + 1.5:
                                pass          # in the window: walk on, drop on
                            elif gapDist < 4.2:
                                goR = False; hold = True
                                s.waitWit = aid.x   # v2.3-beta4: the ferry is the witness
                        elif aid.x <= gapStart + 2.5:
                            if gapDist <= 2.6:
                                jump = True; full = True; s.landX = gapEnd + 1.0   # hop aboard
                        elif gapDist < 4.2:
                            goR = False; hold = True      # wait for the ferry
                            s.waitWit = aid.x   # v2.3-beta4
                elif deck is not None:
                    pass   # a ground-level deck (the pound gate's crack)
                           # covers the gap start: WALK onto it — jumping
                           # here carries him across the deck and strands
                           # the pound past its far edge
                elif not jump:
                    gated = s.gate_near(6.0) is not None and s.gate_near(6.0)[1] - 2 <= gapStart <= s.gate_near(6.0)[2] + 2
                    tooWide = gapW > AI_BUDGET[g.hero] + 1.0 and aid is None and not gated
                    if gapDist <= trig and gapDist > -0.5:
                        jump = True; full = True; s.landX = gapEnd + 1.0
                    elif tooWide and gapDist < 5.0 and gapDist > -0.5:
                        hold = True; goR = False      # no honest way across: stop at the edge
            # ---------- SOLID BLOCKS in the way ----------
            if not jump and not hold:
                for (sx, sy) in g.w.solids:
                    # v2.3-beta4: the window reaches to -1.0 (already
                    # touching): a bump hop can land him pressed against
                    # a stack, where the old 0.2 lower bound left the hop
                    # branch dead and he parked forever, pushing on the
                    # wall (the L1 seg-4 stack park)
                    if -1.0 < sx - front < 4.2 and g.hy > sy - 0.4 and g.hy - 4.4 < sy + 3:
                        # v2.3: the hop is FULL only when the column is
                        # a real 2-stack (another box directly on top —
                        # a 6 rise the cut hop's ~3.7 can never mount,
                        # e.g. the arena exit stairs); single blocks keep
                        # the old cut hop (a full one sails onto whatever
                        # the block was guarding)
                        stacked = any(sx2 == sx and abs(sy2 - (sy - 3)) < 0.1 for (sx2, sy2) in g.w.solids)
                        jump = True; full = stacked; break
            # ---------- ASCENT (v2.3-beta2): climb the step chains ----------
            # The vertical redesign's staircases and step flights are
            # solid plats 1.2-6.2 above the footing, just ahead: run to
            # the near edge and hop up (FULL when the rise beats a cut
            # hop's ~3.4, with the landing aimed at the step's middle).
            # Movers count when their current height is in range — that
            # is how AUTO boards the elevator towers; from a mover's
            # top, the same rule walks/hops him onto the exit ledge.
            if not jump and not hold:
                best = None
                for pl in g.w.plats:
                    if pl.ghost or pl.cracked or pl.broken: continue
                    if pl is g.standPlat: continue
                    if pl in s.ascentBan: continue   # v2.3-beta4 blacklist
                    if s.lowRoute and s.in_ban_zone(pl.x + pl.w / 2): continue   # v2.3-beta4: low route in escaped zones
                    # a plat hanging over a pit belongs to the GAP
                    # protocol when he is on the ground — sniping it
                    # with a full hop strands him mid-pit (the chain
                    # plats are a crossing, not a climb)
                    if pl.dyn == 0 and g.standPlat is None \
                            and not g.over_ground(pl.x + 1.0):
                        continue
                    rise = g.hy - pl.y
                    if not (1.2 <= rise <= 6.2): continue
                    d = pl.x - heroCx
                    if -1.0 <= d <= 10.0 and (best is None or pl.x < best.x):
                        best = pl
                if best is not None and best.dyn in (1, 2):
                    s.waitWit = best.x   # v2.3-beta4: waiting on a mover is a witnessed wait
                if s.ascentShift is not None and not jump:
                    # v2.3-beta4: executing a shifted takeoff — walk right
                    # past the block's span, then jump up through the step
                    pl, bl = s.ascentShift
                    if g.standPlat is pl or pl.broken:
                        s.ascentShift = None   # arrived (or the step is gone)
                    elif g.hx >= bl[0] + 4.7:
                        jump = True; full = (g.hy - pl.y) > 3.4
                        s.landX = pl.x + pl.w / 2
                        s.ascentShift = None
                    elif g.hx > pl.x + pl.w - 1.0:
                        if pl not in s.ascentBan: s.ascentBan.append(pl)
                        s.ascentShift = None   # walked past the step: it can't be mounted from here
                    else:
                        goR = True; goL = False   # walk to the shifted takeoff
                if best is not None and best.x - heroCx <= 2.6 and s.ascentShift is None:
                    # v2.3-beta4: a Nexus block in the rise column kills
                    # the jump dead (head-bump) — the old brain jumped
                    # into it forever. Shift the takeoff past the
                    # block's span when the step reaches past it
                    # (one-way plats let him rise through from beneath);
                    # when it doesn't, blacklist the step for the attempt.
                    bl = s.block_threat(g.hx - 0.3, g.hx + 2.4)
                    if bl is None:
                        jump = True; full = (g.hy - best.y) > 3.4
                        if full: s.landX = best.x + best.w / 2
                    elif best.x + best.w >= bl[0] + 4.4 + 2.6:
                        s.ascentShift = (best, bl)
                    else:
                        if best not in s.ascentBan: s.ascentBan.append(best)
            # ---------- SPRINGBOARD (v2.3-beta2): ride the course springs ----------
            # Standing on a spring with a route plat inside the bounce
            # envelope (6-16 above the pad, up to ~21 ahead): a tap hop
            # drops him back onto the pad with falling speed and the
            # spring fires him up the tower.
            if not jump and not hold and g.standPlat is None:
                for (sx, sy) in g.w.springs:
                    if abs(g.hy - (sy - 1.0)) < 0.7 and sx - 0.8 < g.hx < sx + 3.8:
                        tgt = None
                        for pl in g.w.plats:
                            if pl.ghost or pl.cracked or pl.dyn != 0: continue
                            if sy - 16.2 <= pl.y < sy - 6.0 and sx - 4 <= pl.x <= sx + 21:
                                tgt = pl; break
                        if tgt is not None and s.block_threat(sx - 0.8, sx + 3.8, GY - 5.0) is None:
                            jump = True; full = False
                        # v2.3-beta4: a block over the pad kills the bounce
                        # mid-rise (bump -> fall back onto the pad -> bounce
                        # -> ...): with one overhead he just walks over it
                        break
            # ---------- COLLECTING (v2.2-beta5): loot on safe ledges, Nexus blocks ----------
            # Only when nothing above claimed the tick (survival first,
            # greed second): AUTO gathers what a player would — coin
            # lines and power-ups on ledges it can reach and leave
            # safely — and leaves anything guarded or over a pit. Ground
            # coins are collected by walking the route (physics does it).
            if not jump and not hold:
                planDrove = False
                if g.in_room and s.planForDetour:
                    if s.detourPlat is not None and s.planGoal is s.detourPlat \
                            and (s.goalKind is None or s.goalPlat is s.detourPlat):
                        # v2.3-beta26: the planner drives the approach —
                        # the detour's own clock is superseded by the
                        # plan's edge budgets while it drives. One plan
                        # slot, one driver: a detour only drives when no
                        # goal owns the brain, or when it IS the goal's
                        # own ledge hand-off.
                        out = s.plan_drive()
                        if out is not None:
                            planDrove = True
                            goR, goL, jump, full, hold = out
                        # a plan that completed this tick falls through
                        # to the detour execution on the right surface
                    elif s.goalKind is not None:
                        # a goal owns the brain: the detour yields (it
                        # can re-acquire once the goal completes)
                        s.detourPlat = None; s.detourPw = None; s.plan_clear()
                    else:
                        s.plan_clear()   # stale plan (its ledge went away)
                if not planDrove and s.detourPlat is not None:
                    s.detourT -= 0.1
                    pl = s.detourPlat
                    if s.detourPw is not None and s.detourPw[3]:
                        s.detourPlat = None; s.detourPw = None
                        s.progX, s.progY, s.progT = g.hx, g.hy, 0.0   # v2.3-beta4: loot secured = progress
                    elif s.detourT <= 0:
                        # v2.3-beta4 DETOUR DISCIPLINE: the budget is a
                        # hard budget — on expiry the ledge is BLACKLISTED
                        # for the attempt (the pre-beta4 brain re-acquired
                        # the same ledge in the same tick, forever)
                        if not s.legacy and pl not in s.detourBan: s.detourBan.append(pl)
                        s.detourPlat = None; s.detourPw = None
                    elif g.standPlat is pl:
                        goR = True; goL = False   # cross the ledge; pickups collect by touch
                        if g.hx > pl.x + pl.w - 0.5:
                            s.detourPlat = None; s.detourPw = None   # far edge: drop back to the route
                    elif g.standPlat is None and abs(g.hy - GY) < 0.6:
                        tgt = pl.x + min(2.0, pl.w / 2)
                        # v2.3-beta4: a block in the rise column (the L1
                        # first-star trap: a block embedded in the step at
                        # the star's own height) — shift the takeoff past
                        # the span if the ledge reaches past it, else
                        # abandon + blacklist. The flag outranks loot.
                        bl = s.block_threat(g.hx - 0.3, g.hx + 2.4) if abs(tgt - heroCx) <= 3.4 else None
                        if bl is not None and bl[0] + 6.0 > tgt:
                            if bl[0] + 6.0 <= pl.x + pl.w - 1.0:
                                tgt = bl[0] + 6.0
                            else:
                                if pl not in s.detourBan: s.detourBan.append(pl)
                                s.detourPlat = None; s.detourPw = None
                                tgt = None
                        if tgt is not None:
                            d = tgt - heroCx
                            if abs(d) > 1.0: goR = d > 0; goL = d < 0
                            if abs(d) <= 2.2: jump = True; full = True
                    else:
                        s.detourPlat = None; s.detourPw = None   # knocked off course: abandon
                if s.detourPlat is None and not jump:
                    # a Nexus block overhead on the route: a short hop bumps it
                    for bl in g.w.blocks:
                        if not bl[2] and bl[0] - 0.2 < heroCx < bl[0] + 3.2 \
                                and abs(bl[1] - (g.hy - 5.0)) < 1.6:
                            # v2.3-beta4: never bump-hop where the fall can
                            # land on a spring — the bounce rises straight
                            # back into the (now used, still solid) block,
                            # forever (the L1 seg-3 spring trap)
                            if any(abs(sy - GY) < 0.6 and sx - 0.8 < bl[0] + 7 and sx + 3.8 > bl[0] - 4
                                   for (sx, sy) in g.w.springs):
                                continue
                            jump = True; full = False; break
                if s.detourPlat is None and not jump and (foe is None or foeD >= 10.0) \
                        and not (g.in_room and s.goalKind is not None):
                    # (v2.3-beta26: in a room, no detour is acquired under
                    # an active goal — one plan slot)
                    # acquire: a power-up on a safe ledge first (a Heart
                    # Capsule at low hearts earns a wider search), then a
                    # coin cluster (2+ coins riding one ledge)
                    best = None
                    for pw in g.w.powers:
                        if pw[3] or pw[2] >= GY - 0.6: continue
                        d = pw[1] - heroCx
                        rng = 22.0 if (pw[0] == PW_HEART and g.hearts < 3) else 15.0
                        if g.in_room:
                            if abs(d) > 60.0: continue   # v2.3-beta26: the whole strip is in reach of a plan
                        elif d < -2.0 or d > rng: continue
                        pl = None
                        for p2 in g.w.plats:
                            if abs(p2.y - pw[2]) < 0.8 and p2.x - 1 < pw[1] < p2.x + p2.w + 1:
                                pl = p2; break
                        if pl is not None and pl not in s.detourBan \
                                and not s.in_ban_zone(pl.x + pl.w / 2) \
                                and (not s.plat_hostile(pl) if g.in_room else s.detour_safe(pl)) \
                                and (best is None or abs(d) < best[0]):
                            best = (abs(d), pl, pw)
                    if best is None:
                        for pl in g.w.plats:
                            if pl.dyn != 0 or pl.ghost or pl.cracked: continue
                            if pl in s.detourBan or s.in_ban_zone(pl.x + pl.w / 2): continue   # v2.3-beta4 blacklist
                            n = 0
                            for c in g.w.coins:
                                if not c[2] and abs(c[1] - (pl.y - 1.4)) < 0.9 \
                                        and pl.x - 1 < c[0] < pl.x + pl.w + 1: n += 1
                            if n < 2: continue
                            d = (pl.x + pl.w / 2) - heroCx
                            # v2.3-beta26: in a room, the plan (checked
                            # below) is the reachability proof, not the
                            # single-hop safety test
                            if g.in_room:
                                if abs(d) <= 60.0 and not s.plat_hostile(pl):
                                    best = (d, pl, None); break
                            elif -2.0 < d < 15.0 and s.detour_safe(pl):
                                best = (d, pl, None); break
                    if best is not None and g.in_room and g.standPlat is not best[1]:
                        # v2.3-beta26: in a room a ledge is only chased
                        # along a PLANNED route — no plan, no chase; a
                        # run-banned ledge is never re-chased this run
                        pl = best[1]
                        if s.run_banned(s.goal_key('P', pl.x + pl.w / 2, pl.y)) \
                                or not s.plan_start(pl, True, pl.x + pl.w / 2, pl.y, False):
                            best = None
                    if best is not None:
                        s.detourPlat = best[1]; s.detourPw = best[2]; s.detourT = 6.0
            # ---------- RECOVERY: hop, back up for a run-up, then charge ----------
            if not hold and not jump:
                if g.stuckT > 5.5:
                    goR = True; goL = False
                    if gapStart is not None and gapDist < 7.0:
                        jump = True; full = True; s.landX = gapEnd + 1.0
                    else:
                        jump = True; full = True
                elif g.stuckT > 3.2:
                    goL = True; goR = False
                elif g.stuckT > 1.6:
                    jump = True; full = False
            # ---------- EXPLORATION STEERING (v2.3-beta14) ----------
            if s.EXPLORES and s.goalKind is not None:
                gdx = s.goalX - heroCx
                if s.goalKind in ('chest', 'door', 'exit', 'tube'):
                    if abs(gdx) <= 1.61 and abs(g.hy - s.goalY) < 2.6 and s.claim_goal():
                        goR = False; goL = False; jump = False; hold = True
                # v2.3-beta26: in a room, chest / shard / exit goals are
                # routed by the PLANNER, not by beelining (the Java
                # mirror). Survival pre-empts: while a foe forces a
                # jump or a hold, the plan waits its turn.
                goalPlanDrove = False
                if s.goalKind is not None and g.in_room and s.goalKind in ('chest', 'shard', 'exit', 'fight'):
                    if s.planGoal is not s.goalObj:
                        if s.planForDetour and s.goalPlat is not None and s.goalPlat is s.planGoal:
                            goalPlanDrove = True   # the goal's own hand-off detour is driving its plan
                        elif not s.plan_start(s.goalObj, False, s.goalX, s.goalY, False):
                            s.run_note_fail(s.goal_key(s.goalKind, s.goalX, s.goalY), True)
                            s.goal_ban_now()
                    if s.goalKind is not None and s.planGoal is s.goalObj and not jump and not hold:
                        out = s.plan_drive()
                        if out is not None:
                            goalPlanDrove = True
                            goR, goL, jump, full, hold = out
                if not goalPlanDrove and s.goalKind is not None and gdx < -1.2:
                    # RETURN STEERING: walk back with mirrored survival
                    goR = False; goL = True; jump = False; hold = False; s.landX = None
                    bf = None; bfD = 1e9
                    for e in g.w.enemies:
                        if e.state not in (0, 6): continue
                        if abs(e.feetY(g.time) - g.hy) > 3.2: continue
                        d = heroCx - (e.x + 2.2)
                        if 0 < d < bfD: bf, bfD = e, d
                    if bf is not None and bfD < 7.4:
                        ec = bf.x + 2.2
                        riskyB = bf.kind == EK_SPIKY or (bf.kind == EK_BOT and bf.state == 3) \
                            or bf.state == 6 or s.hurt_near(ec)
                        approachingB = (ec - heroCx) * bf.dir < 0
                        if bfD <= 2.6 and approachingB:
                            goL = False; goR = True
                        elif not riskyB:
                            jump = True; full = True; s.landX = ec
                        elif s.landing_clear(bf.x - 11.5, bf.x - 5.2):
                            jump = True; full = True; s.landX = bf.x - 5.0
                        else:
                            goL = False; hold = True; s.waitWit = bf.x
                    if not jump and not hold:
                        for hz in g.w.hazards:
                            if hz.kind == 0 and abs(hz.y - g.hy) <= 1.6:
                                dSp = heroCx - (hz.x + hz.w)
                                if 0 < dSp < 4.6:
                                    if s.landing_clear(hz.x - 6.5, hz.x - 0.5):
                                        if dSp <= 3.4: jump = True; full = hz.w > 3; s.landX = hz.x - 3.0
                                    elif dSp < 3.4: goL = False; hold = True
                            elif hz.kind == 1 and g.hero != CH_BOLT:
                                vd = heroCx - (hz.x + 1.0)
                                if -2.2 < vd <= 7.5:   # the window covers the vent's own lip
                                    cyc = (g.time + hz.phase) % 2.6
                                    if cyc < 1.1 or cyc >= 1.95:   # flaming, or too late to clear
                                        hold = True; s.waitWit = cyc
                                        if vd < 3.4: goL = False; goR = True   # point blank: back off to the standoff
                                        else: goL = False
                    if not jump and not hold:
                        for (sx, sy) in g.w.solids:
                            dS = heroCx - (sx + 3)
                            if -1.0 < dS < 4.2 and g.hy > sy - 0.4 and g.hy - 4.4 < sy + 3:
                                stacked = any(s2x == sx and abs(s2y - (sy - 3)) < 0.1
                                              for (s2x, s2y) in g.w.solids)
                                jump = True; full = stacked; break
                    if not jump and not hold and g.standPlat is None and abs(g.hy - GY) < 0.6:
                        segB = g.seg_at(g.hx)
                        if segB is not None and g.hx - segB[0] < 2.4:
                            prevEnd = -1.0
                            for sg in g.w.segs:
                                if sg[1] < segB[0] - 0.3 and sg[1] > prevEnd: prevEnd = sg[1]
                            if prevEnd > 0 and segB[0] - prevEnd <= AI_BUDGET[g.hero] + 1.0:
                                jump = True; full = True; s.landX = prevEnd - 1.0
                            elif prevEnd > 0: goL = False; hold = True
                elif not goalPlanDrove and s.goalKind in ('chest', 'shard') and g.standPlat is None \
                        and abs(g.hy - GY) < 0.6 and s.goalY < GY - 1.2:
                    # VAULT MOUNT (v2.3-beta14): stand over the pad, hop
                    # straight up, drop back onto it — a spring only
                    # fires when fallen onto
                    mounted = False
                    if s.goalY < GY - 8:
                        for (sx, sy) in g.w.springs:
                            if abs(sy - GY) > 0.6: continue
                            chain = False; top = False
                            for pl in g.w.plats:
                                if pl.ghost or pl.cracked or pl.dyn != 0: continue
                                if sy - 16.2 <= pl.y < sy - 6 and sx - 4 <= pl.x <= sx + 21: chain = True
                                if abs(pl.y - s.goalY) < 0.9 and sx - 2 <= pl.x <= sx + 30: top = True
                            if not chain or not top: continue
                            rel = g.hx - sx
                            if -0.6 <= rel <= 1.0:
                                jump = True; full = False; goR = False; goL = False; mounted = True
                                s.mountT = 0.9
                            elif rel > 1.0:
                                goL = True; goR = False; mounted = True   # past the mount point: walk back
                            break
                    if not mounted and s.goalY > g.hy - 8.5 and s.detourPlat is None:
                        for pl in g.w.plats:
                            if abs(pl.y - s.goalY) < 0.9 and pl.x - 1 < s.goalX < pl.x + pl.w + 1:
                                if not any(b is pl for b in s.detourBan):
                                    s.detourPlat = pl; s.detourPw = None; s.detourT = 6.0; s.goalPlat = pl
                                break
            if hold:
                g.stuckT = 0.0    # a deliberate wait is not a stall
        else:
            # ---------- AIRBORNE: steer to the landing, spend the hero's answer ----------
            goR = True
            if s.EXPLORES and s.mountT > 0: goR = False; goL = False   # v2.3-beta14: the mount drop falls straight
            # the pound ends the moment the crack gives: aiPoundArm must NOT
            # stay latched through the fall, or ▼ re-engages the pound on
            # the exit spring's bounce and slams him back into the pit
            if s.poundArm and any(pl.cracked and pl.broken for pl in g.w.plats):
                s.poundArm = False
            if g.hvy < -34:
                # v2.3: a spring launch (hvy -42; no jump beats -34,
                # soles included) spends the hop's landX — the bounce
                # flies its own arc, and the fall-straight brake below
                # must not kill its run just short of the far bank
                s.landX = None
            gAir = s.gate_near(30.0)
            overPit = not g.over_ground(g.hx) and g.standPlat is None
            if gAir is not None and gAir[0] == GK_DASH and g.hero == CH_VEX and not g.airDashUsed and g.hvy > 1:
                g.press_b()
            elif g.hero == CH_VEX and overPit and not g.airDashUsed and g.hvy > 1 \
                    and s.landX is not None and g.hx < s.landX - 6.0:
                g.press_b()       # falling short of a wide landing: the dash is Vex's answer
            if gAir is not None and gAir[0] == GK_DOUBLE and g.hero == CH_PAX and not g.djUsed and g.hvy > -3:
                g.press_jump(); s.holdFull = True
            elif g.hero == CH_PAX and overPit and not g.djUsed and g.hvy > -2 \
                    and s.landX is not None and g.hx < s.landX - 4.5:
                g.press_jump(); s.holdFull = True   # falling short: the double jump is Nando's answer
            if (s.hoverHold or (g.hero == CH_BOLT and overPit)) and g.hero == CH_BOLT:
                g.jumpHeld = True   # jets lit over any pit, not only at the gate
            elif s.holdFull:
                if g.hvy > 3: g.release_jump()
            elif g.jumpHeld:
                g.release_jump()
            # Nova: fall toward a climbable face and let the grab happen
            if g.hero == CH_NOVA and not g.climbing:
                f = g.climb_face_at(1)
                if f is not None and g.hy > f[0] + 1.0:
                    goR = True; goL = False
            # steer onto an enemy below (the stomp landing); on a leap
            # (landX well past the enemy) keep flying — never steer back
            if s.planGoal is not None and s.planPath and s.planStep < len(s.planPath) and g.hvy > 0 and s.mountT <= 0:
                # v2.3-beta26: a planned flight — steer onto the target
                # node's middle. mountT suppresses it: while a vault
                # mount is pending the fall must stay neutral, or the
                # steer drags him off the spring pad before it fires.
                B = s.pNodes[s.planPath[s.planStep]]
                d = (B[0] + B[1]) / 2 - (g.hx + 1.3)
                if abs(d) > 0.9: goR = d > 0; goL = d < 0
            elif s.detourPlat is not None and g.hvy > 0 and g.hy > s.detourPlat.y - 0.5:
                # v2.2-beta5: a loot detour in flight — aim for the ledge's middle
                d = (s.detourPlat.x + s.detourPlat.w / 2) - (g.hx + 1.3)
                if abs(d) > 0.9: goR = d > 0; goL = d < 0
            elif s.EXPLORES and s.goalKind is not None and s.goalX < heroCx - 1.2 and g.hvy > 0:
                # v2.3-beta14: a return flight — steer onto the goal behind
                d = s.goalX - (g.hx + 1.3)
                if abs(d) > 0.9: goR = d > 0; goL = d < 0
            elif g.hvy > 0:
                leaping = s.landX is not None and s.landX - (g.hx + 1.3) > 3.5
                tgt = None
                if not leaping:
                    for e in g.w.enemies:
                        if e.state not in (0, 6): continue
                        ef = e.feetY(g.time)
                        if g.hy < ef <= g.hy + 6.5 and abs((e.x + 2.2) - (g.hx + 1.3)) < 4.5:
                            tgt = e.x + 2.2; break
                if tgt is not None:
                    d = tgt - (g.hx + 1.3)
                    if abs(d) > 0.9: goR = d > 0; goL = d < 0
                elif s.landX is not None and g.hx > s.landX + 2.5:
                    goR = False; goL = False   # already past the target: fall straight
            if g.standPlat is None and g.hvy > 6:
                for pl in g.w.plats:
                    if pl.ghost or pl.dyn != 0: continue
                    if g.hy < pl.y and pl.y - g.hy < 4 and pl.x + pl.w - 0.5 < g.hx < pl.x + pl.w + 3:
                        goL = True; goR = False
        goR, goL = s.climb_discipline(goR, goL)   # v2.3-beta27: Nova never parks on a wall
        g.padL = goL; g.padR = goR and not goL
        g.padD = s.poundArm and g.hero == CH_GEAR and not g.onGround
        if jump:
            g.press_jump(); s.holdFull = full

    # ---- v2.2-beta5 BOSS BRAIN: fights each boss by its own state
    # machine — damage windows, telegraphs and arena hazards read from
    # the boss itself; the bosses are NOT retuned. When no window is
    # open the job is survival + positioning; when one opens, commit.
    # (The beta4 driver jump-spammed on the arena perch over a stunned
    # Brambleback — the perch surface sits above the boss's contact
    # band, so it landed zero hits and wiped. This brain is
    # footing-aware: above the band it walks off the edge and DROPS.)
    def boss_vine_threat(s, g, x):
        """True if a live Brambleback vine column covers hero-centre x."""
        for hz in g.w.hazards:
            if hz.kind == 4 and g.time - hz.phase < 3.2 and hz.x - 0.8 < x < hz.x + 2.8:
                return True
        return False

    def boss_floor_shell(s, g):
        for e in g.w.enemies:
            if e.state == 1 and abs(e.surfY - GY) < 2: return e
        return None

    def boss_perch_shell(s, g):
        """v2.3-beta5: a still shell ON the perch the hero stands on AND
        inside try_shell_b's pickup reach — the mirror of Java's
        aiBossPerchShell. The Voltclaw st-3 branch used to press B at
        any shell merely listed on the perch; the pickup no-ops when
        the shell is out of reach and the branch had already claimed
        the tick, freezing the hero for the whole stun."""
        if g.standPlat is None: return None
        for e in g.w.enemies:
            if e.state != 1: continue
            if abs(e.surfY - g.standPlat.y) >= 0.6: continue
            if not (g.standPlat.x - 1 < e.x < g.standPlat.x + g.standPlat.w): continue
            if abs((e.x + 2.2) - g.hx) < 4.4 and abs(e.surfY - g.hy) < 3.4: return e
        return None

    def boss_shell_play(s, g, b, shell):
        """(goR, goL) for the walk-in kick: stage on the far side of the
        shell from the boss, then walk through it toward him."""
        bcx = b.cx(); scx = shell.x + 2.2
        standX = scx - 5.4 if bcx < scx else scx + 5.4
        d = standX - g.hx
        if abs(d) > 1.3: return (d > 0, d < 0)
        return (bcx > scx, bcx < scx)

    def boss_move_toward(s, g, tx, ty=None):
        """(goR, goL, jump, full) steering to (tx, ty): hops a solid that
        blocks the way (a full hop when the goal is well above), and
        jumps when the goal is overhead within reach."""
        goR = goL = jump = False; full = True
        hcx = g.hx + 1.3
        d = tx - hcx
        if abs(d) > 1.2: goR = d > 0; goL = d < 0
        front = g.hx + 1.2
        for (sx, sy) in g.w.solids:
            blocked = (goR and 0.2 < sx - front < 4.2) or \
                      (goL and 0.2 < (g.hx - 1.2) - (sx + 3) < 4.2)
            if blocked and g.hy > sy - 0.4 and g.hy - 4.4 < sy + 3:
                jump = True
                full = ty is not None and ty < g.hy - 3.5
                break
        if ty is not None and ty < g.hy - 1.0 and abs(d) < 3.0:
            jump = True; full = True
        return goR, goL, jump, full

    def boss_move_toward_gale(s, g, tx, ty=None):
        """v2.3-beta7: boss_move_toward with the hop sized to the
        blocking solid. The base helper's ground-target hops are cut
        (~3.3 cells of rise) — USUALLY enough for this arena's 3-high
        steps, but the release timing makes the clearance marginal
        from a step's own top, and its hop window (gap > 0.2) never
        fires at all once the hero is pressed against a face: the two
        halves of the step park that owned the beta6 fight. So: a
        pressed face, or a step taller than the cut's rise, gets a
        FULL hop; everything else keeps the base cut hop (a full hop
        beside the mast reaches the patrol band — the t~15s hurt in
        the beta7 traces was exactly that). Galehawk's branches only;
        the other bosses keep the base helper exactly as tuned."""
        goR, goL, jump, full = s.boss_move_toward(g, tx, ty)
        if g.onGround and (goR or goL):
            front = g.hx + 1.2
            bestGap = None; bestSy = 0.0
            for (sx, sy) in g.w.solids:
                gap = (sx - front) if goR else ((g.hx - 1.2) - (sx + 3))
                # the sizing solid is the LOWEST blocking step (the
                # largest sy — the first landing), not the nearest
                # face: the mast's upper stone must not turn a floor
                # approach into a full hop into the patrol band
                if -1.5 < gap < 4.2 and g.hy > sy - 0.4 and g.hy - 6.6 < sy + 3:
                    if bestGap is None or sy > bestSy or (sy == bestSy and gap < bestGap):
                        bestGap = gap; bestSy = sy
            if bestGap is not None and (bestGap <= 0.2 or g.hy - bestSy > 3.2):
                jump = True; full = True
        return goR, goL, jump, full

    def boss_ready_x(s, g, b):
        """The ready spot: ~9.5 cells from the boss on the side with
        room, clamped inside the arena; Brambleback's spot also steps
        off any live vine crack."""
        bcx = b.cx()
        roomL = bcx - b.gateX; roomR = b.wallX - bcx
        dist = 10.0 if b.cfg == BOSS_KG else 9.5
        x = bcx - dist if roomL >= roomR else bcx + dist
        x = max(b.gateX + 3.5, min(b.wallX - 5.0, x))
        if b.cfg == BOSS_BRAMBLE and s.boss_vine_threat(g, x):
            for cand in (x + 3.5, x - 3.5, x + 7.0, x - 7.0):
                if b.gateX + 2 < cand < b.wallX - 3 and not s.boss_vine_threat(g, cand):
                    x = cand; break
        return x

    def boss_fire_x(s, g, b):
        """v2.3-beta5: the firing spot — ~10.5 cells from a sub-boss on
        the side with room, clamped inside the arena; Brambleback's
        spot also steps off any live vine crack. Mirrors aiBossFireX."""
        bcx = b.cx()
        roomL = bcx - b.gateX; roomR = b.wallX - bcx
        x = bcx - 10.5 if roomL >= roomR else bcx + 10.5
        x = max(b.gateX + 3.5, min(b.wallX - 5.0, x))
        if b.cfg == BOSS_BRAMBLE and s.boss_vine_threat(g, x):
            for cand in (x + 3.5, x - 3.5, x + 7.0, x - 7.0):
                if b.gateX + 2 < cand < b.wallX - 3 and not s.boss_vine_threat(g, cand):
                    x = cand; break
        return x

    def decide_boss(s):
        g = s.g; b = g.boss
        if b.cfg == BOSS_GALE:
            # v2.3-beta25: the rebuilt fight has its OWN plays (the
            # shared drive on BrainBase) — the beta7 legacy routing
            # and the beta5 bespoke branches it beat are both retired
            # with the fight they measured against.
            return s.decide_boss_gale()
        goR = goL = jump = guard = False
        full = True
        wait = False          # deliberate wait: zeroes the stall clock
        bcx = b.cx(); hcx = g.hx + 1.3
        coreOpen = b.st == 3 or b.st == 6 or (b.st == 5 and b.slamPh == 1)
        aboveBand = g.hy < b.top() + b.yOff - 0.9   # over his contact band
        # ---------- airborne: steer the fall onto the open core / target ----------
        if not g.onGround:
            tgt = None
            if b.invulnT > 0.4:
                # just hit him: clear out before he wakes — AWAY FROM
                # THE NEAREST WALL, over his body (bounce height is in
                # the safe band). Steering toward the gate stack gets
                # the bounce ejected OUT of the arena by its push-out.
                goIn = 1.0 if (bcx - b.arenaX0) <= (b.arenaX1 - bcx) else -1.0
                tgt = hcx + 8.0 * goIn
                # the landing must clear his SPAN's contact fringe,
                # not just a fixed offset from wherever the stomp fell
                if goIn > 0: tgt = max(tgt, b.x + b.bodyW + 4.5)
                else: tgt = min(tgt, b.x - 4.5)
                if g.hero == CH_PAX and not g.djUsed and g.hvy > -3:
                    g.press_jump(); s.holdFull = True   # Nando's second jump rides the bounce clear
                if b.cfg == BOSS_FORGE and (b.flareT > 0 or b.heatT > g.flare_cycle() - 1.2) and g.hero != CH_BOLT:
                    # v2.3-beta25: a lit (or about-to-light) flare burns
                    # the open deck — the post-hit bounce must come down
                    # on a grate
                    gA = g.forge_grate(0); gB = g.forge_grate(1)
                    cA = (gA[0] + gA[1]) / 2; cB = (gB[0] + gB[1]) / 2
                    tgt = cA if abs(cA - hcx) <= abs(cB - hcx) else cB
            elif b.cfg == BOSS_GALE and b.st in (1, 2):
                # v2.3-beta7: a dive caught him mid-hop — steer by the
                # dive prediction, not a stale conversion goal (the
                # old steering set him down on the mast top, inside
                # the dive's kill band at the crossing)
                mastCx = b.mastX + 1.5
                heading = 1.0 if hcx > bcx else -1.0
                mastAhead = (mastCx - bcx) * heading > 0
                crash = mastAhead and (b.yOff + 1.25 * abs(mastCx - bcx)) > -6.2
                if crash: tgt = mastCx + 5.2 * heading
                else: tgt = mastCx   # flyover: hug the mast — its base is safe from any flyover; steering "past" it walked him back into the decking segment
            elif b.cfg == BOSS_GALE and b.st == 12 and b.yOff < -1.0:
                # v2.3-beta7: the taunt's descent — a falling GOLD
                # body over the mast. Steer down to his OWN side's
                # floor spot, never across the landing column.
                mastCx = b.mastX + 1.5
                tgt = mastCx + (5.2 if hcx >= mastCx else -5.2)
            elif s.bossStompX is not None and b.cfg == BOSS_VOLT and b.st == 3: tgt = s.bossStompX   # v2.3: Voltclaw's stun only (see GameView)
            elif b.cfg == BOSS_FORGE and (b.flareT > 0 or b.heatT > g.flare_cycle() - 1.2) and g.hero != CH_BOLT:
                # v2.3-beta25: falling onto the boss through a lit (or
                # about-to-light) flare lands in the burn — fall to a
                # grate instead
                gA = g.forge_grate(0); gB = g.forge_grate(1)
                cA = (gA[0] + gA[1]) / 2; cB = (gB[0] + gB[1]) / 2
                tgt = cA if abs(cA - hcx) <= abs(cB - hcx) else cB
            elif coreOpen: tgt = bcx
            elif s.bossStompX is not None: tgt = s.bossStompX
            elif g.hvy > 0:
                # a foe directly in the fall path: land ON it, not beside it
                for e in g.w.enemies:
                    if e.state in (0, 6) and 0 < e.feetY(g.time) - g.hy < 7.5 \
                            and abs((e.x + 2.2) - hcx) < 4.5:
                        tgt = e.x + 2.2; break
                if tgt is None: tgt = s.bossGoalX
            elif s.bossGoalX is not None: tgt = s.bossGoalX
            if g.hvy > 0:
                # a foe whose band is BESIDE the fall (its feet above
                # the hero's, e.g. the perch walker while he falls past
                # its ledge) can never be stomped from below — steer
                # the fall clear of it instead of drifting into it
                for e in g.w.enemies:
                    if e.state in (0, 6):
                        fd = (e.x + 2.2) - hcx
                        if -7.0 < e.feetY(g.time) - g.hy < -0.8 and abs(fd) < 4.0:
                            tgt = hcx - (6.0 if fd > 0 else -6.0); break
            if tgt is not None:
                d = tgt - hcx
                if abs(d) > 1.2: goR = d > 0; goL = d < 0
            g.padL = goL; g.padR = goR and not goL; g.padD = False
            if s.holdFull and g.hvy > 3: g.release_jump()
            return
        s.bossStompX = None; s.bossGoalX = None
        if b.st not in (1, 2): s.bossPerch = None
        # ---------- survival: shockwaves (slam landings, the discharge) ----------
        for wv in g.bossWaves:
            d = (g.hx + 1.0) - wv[0]
            sgn = 0 if d == 0 else (1 if d > 0 else -1)
            if (sgn == wv[1] and abs(d) < 3.2) or abs(d) < 1.2: jump = True; break
        # ---------- survival: tossed gears / shards ----------
        gearGuard = False
        if not jump:
            for sh in g.bossShots:
                sx, sy, svy, svx = sh[0], sh[1], sh[3], sh[2]
                tLand = -1.0; lx = sx; t = 0.05
                while t < 1.2:
                    svy += 62.0 * 0.05; sx += svx * 0.05; sy += svy * 0.05
                    if sy >= GY: tLand = t; lx = sx; break
                    t += 0.05
                if 0 < tLand <= 0.35 and abs(lx - (g.hx + 1)) < 3:
                    if g.hero == CH_GEAR and b.st == 2: gearGuard = True
                    elif g.hero == CH_BOLT: jump = True; full = False
                    else:
                        d = (g.hx + 1) - lx
                        goR = d > 0; goL = d < 0; jump = abs(d) < 1.2
                    break
        if gearGuard:
            g.padL = False; g.padR = False; g.padD = True; return
        moveSet = jump or goR or goL
        # ---------- survival: the Forgemaster's flare — grates / perches only ----------
        if not moveSet and b.cfg == BOSS_FORGE and g.hero != CH_BOLT \
                and (b.flareT > 0 or b.heatT > g.flare_cycle() - 2):
            gA = g.forge_grate(0); gB = g.forge_grate(1)
            onGrate = (gA[0] <= hcx <= gA[1]) or (gB[0] <= hcx <= gB[1])
            onPerch = g.standPlat is not None and g.standPlat.y < GY - 1
            if onGrate or onPerch:
                goR = goL = False; wait = True; moveSet = True
            else:
                cA = (gA[0] + gA[1]) / 2; cB = (gB[0] + gB[1]) / 2
                tx = cA if abs(cA - hcx) < abs(cB - hcx) else cB
                goR, goL, jump, full = s.boss_move_toward(g, tx, GY)
                moveSet = True
        # ---------- survival: his hop (Seed Hop / Gear Drop) rises INTO the hero ----------
        if not moveSet and b.st == 4:
            # the hop is vertical — he lands where he stood — but his
            # body rises ~5.5 cells: a hero on the perch beside him can
            # be clipped at the apex. Clear his column.
            if abs(bcx - hcx) < b.bodyW / 2 + 3.5:
                goR = hcx > bcx; goL = not goR; moveSet = True
        # ---------- arena company: a patrolling foe on (or over) the hero ----------
        # Course enemies share the arenas (a walker patrols the right
        # perch in the Brambleback/Voltclaw arenas) — the beta5 brain's
        # first runs ignored them and were walked into repeatedly,
        # including mid-climb to the shelter perch. Stomp what can be
        # stomped, leap what can't, never linger under a foe patrolling
        # overhead. Hoisted above the charge/telegraph blocks (a foe at
        # the hero's height is an immediate threat), but it yields to a
        # close charge: that evade is the bigger emergency.
        if not moveSet and not (b.st == 2 and b.cfg != BOSS_GALE and abs(bcx - hcx) < 11 and not aboveBand) \
                and not (b.cfg == BOSS_GALE and b.st in (1, 2)):
            for e in g.w.enemies:
                if e.state == 2:
                    # a loose sliding shell ricocheting in the arena:
                    # hop its line or step off it — its side contact
                    # hurts. (During an open-core window it is either
                    # free damage or a later problem: never pre-empts.)
                    d2 = (e.x + 2.2) - hcx
                    if not coreOpen and abs(e.surfY - g.hy) < 3.2 and abs(d2) < 6.0:
                        if abs(d2) < 2.6: goR = hcx > e.x + 2.2; goL = not goR
                        else:
                            s.bossGoalX = e.x + 11.0
                            goR = d2 > 0; goL = d2 < 0; jump = True; full = True
                        moveSet = True; break
                    continue
                if e.state not in (0, 6): continue
                ef = e.feetY(g.time)
                d = (e.x + 2.2) - hcx
                risky = e.kind == EK_SPIKY or e.state == 6
                if abs(ef - g.hy) <= 3.2 and abs(d) < 6.0:
                    if risky:
                        if abs(d) < 2.6: goR = hcx > e.x + 2.2; goL = not goR
                        else:
                            s.bossGoalX = e.x + 11.0
                            goR = d > 0; goL = d < 0; jump = True; full = True
                    else:
                        s.bossStompX = e.x + 2.2
                        if abs(d) > 2.2: goR = d > 0; goL = d < 0
                        if abs(d) < 5.5: jump = True; full = True
                    moveSet = True; break
                if not risky and g.hy - 7.6 <= ef < g.hy - 3.2 and abs(d) < 8.0 and (
                        (coreOpen and (d > 0) == (bcx > hcx))
                        or (s.bossPerch is not None and abs(ef - s.bossPerch.y) < 1.6)):
                    # a foe patrolling the perch that shields the boss
                    # (or the perch targeted as charge shelter): clear
                    # it first — but ONLY from near its own level: a
                    # floor jump's feet never reach its stomp band
                    # (apex 30.25 vs band top feetY-1.7), so jumping at
                    # it from the floor is a trap, not a stomp
                    if g.hy < ef + 1.5:
                        s.bossStompX = e.x + 2.2
                        if abs(d) > 2.2: goR = d > 0; goL = d < 0
                        if abs(d) < 5.5: jump = True; full = True
                        moveSet = True; break
                if 0 <= g.hy - ef <= 5.0 and abs(d) < 5.0 and e.minX < hcx < e.maxX + 4.4:
                    goR = hcx > e.x + 2.2; goL = not goR   # step out from under it
                    moveSet = True; break
        # ---------- Galehawk telegraph / dive: predict the mast crossing ----------
        # His dive descends 30/s at 24/s across: yOff gains 1.25 per cell
        # of travel. Crossing the mast above -6.2 CRASHES him (the stomp
        # window); crossing below it is a flyover that decks just past
        # the mast — the mast +/- 4 bait stands exactly in that kill lane.
        # Crash coming: hold the far side. Anything else: run UNDER him
        # toward the mast while he is still high (safe while yOff < -4.7).
        if not moveSet and b.cfg == BOSS_GALE and b.st in (1, 2) and g.onGround:
            mastCx = b.mastX + 1.5
            heading = b.dir if b.st == 2 else (1 if hcx > bcx else -1)   # the dive's dir locks at st 2; the telegraph predicts it from the hero's side
            mastAhead = (mastCx - bcx) * heading > 0
            crash = mastAhead and (b.yOff + 1.25 * abs(mastCx - bcx)) > -6.2
            if g.hy < GY - 1.0:
                # caught elevated (perch / mast top / steps): DROP
                # INWARD to the floor beside the mast — the dive is
                # still high there (or crashes), and inward travel
                # can never eject him over the gate stack (a guard
                # push-out on the left perch could: out is lost —
                # the 9-high stack can't be re-jumped from outside).
                if g.standPlat is None and abs(hcx - mastCx) < 2.5:
                    tgt = mastCx + 5.2 * heading   # on the mast top: off toward the bait side
                else:
                    tgt = mastCx
                s.bossGoalX = tgt
                goR, goL, jump, full = s.boss_move_toward_gale(g, tgt, GY)
                moveSet = True
            elif crash:
                if (hcx - mastCx) * heading > 0 and abs(hcx - mastCx) >= 5.2:
                    wait = True; moveSet = True   # far side, clear of the crashed boss's contact box: hold the bait
                else:
                    s.bossGoalX = mastCx + 5.2 * heading
                    goR, goL, jump, full = s.boss_move_toward_gale(g, mastCx + 5.2 * heading, GY)
                    moveSet = True
            else:
                # flyover: does his body reach DECK level at the
                # hero's x (yOff there > ~-3 = his bottom edge at
                # the hero's head)? If not, the dive passes
                # overhead — HOLD; running is what created the
                # decking accidents (the old play ran the hero
                # right into the ground run's path). If yes and
                # he's Gearbeard: GUARD — the shell turns the
                # ground run's contact into a free push-out.
                # Anyone else runs for the mast as before.
                toward = (hcx - bcx) * heading > 0
                yOffAtHero = b.yOff + 1.25 * abs(hcx - bcx)
                if toward and yOffAtHero > -3.4 and g.hero == CH_GEAR:
                    guard = True; moveSet = True
                elif toward and yOffAtHero > -3.4:
                    s.bossGoalX = mastCx
                    goR, goL, jump, full = s.boss_move_toward_gale(g, mastCx, GY)
                    moveSet = True
                else:
                    wait = True; moveSet = True
        # ---------- survival: charges and dives ----------
        if not moveSet and b.st == 2:
            if b.cfg == BOSS_GALE:
                wait = True; moveSet = True   # handled above; hold otherwise
            elif aboveBand:
                wait = True; moveSet = True   # on a perch: he passes underneath
            else:
                if s.bossPerch is not None and (g.hy < GY - 0.5
                        or abs((s.bossPerch.x + s.bossPerch.w / 2) - hcx) < 10):
                    # the climb was the telegraph play: finish it — the
                    # charge passes under the perch
                    pc = s.bossPerch.x + s.bossPerch.w / 2
                    s.bossGoalX = pc
                    goR, goL, jump, full = s.boss_move_toward(g, pc, s.bossPerch.y)
                else:
                    # RUN for the wall pocket. He can only chase as far
                    # as his wall clamp (arenaX0/arenaX1), where he stuns;
                    # the telegraph's head start means he dies on the
                    # wall before the gap closes. A floor hop gains
                    # nothing — air speed equals run speed in this
                    # engine, and landing mid-lane on a closed boss is
                    # a hit.
                    goR = hcx > bcx; goL = not goR
                    if g.hero == CH_VEX and (g.hx < b.arenaX0 + 7 or g.hx > b.arenaX1 + 1):
                        g.press_b()
                moveSet = True
        # ---------- telegraphs: shelter first, then RUN ----------
        if not moveSet and b.st in (1, 9) and b.cfg != BOSS_GALE:
            if not aboveBand:
                gap = abs(bcx - hcx)
                if b.st == 1:
                    # a perch over his band is the only SURE shelter —
                    # King Gear's floor pockets are sealed by the wall
                    # staircases, so against him the floor has no safe
                    # strip at all. Steps climb via move_toward's solid
                    # hops; a perch with no steps (or the bridge mover)
                    # is reached by the arena spring where one exists.
                    perch = None
                    for pl in g.w.plats:
                        if pl.ghost or pl.cracked or pl.y > GY - 6.5: continue
                        pc = pl.x + pl.w / 2
                        if abs(pc - hcx) < 14 and (perch is None
                                or abs(pc - hcx) < abs(perch.x + perch.w / 2 - hcx)):
                            perch = pl
                    if perch is not None:
                        s.bossPerch = perch
                        pc = perch.x + perch.w / 2
                        s.bossGoalX = pc
                        stepped = perch.dyn == 0 and any(
                            GY - 6.5 < sy < GY - 2.0
                            and (abs(sx + 1.5 - perch.x) < 8 or abs(sx + 1.5 - (perch.x + perch.w)) < 8)
                            for (sx, sy) in g.w.solids)
                        spr = None
                        for (sx2, sy2) in g.w.springs:
                            if abs(sy2 - GY) < 0.6: spr = sx2 + 1.5; break
                        if not stepped and spr is not None:
                            if abs(spr - hcx) < 2.5: jump = True; full = False   # hop onto the spring: it does the lifting
                            else: goR, goL, jump, full = s.boss_move_toward(g, spr, GY)
                        else:
                            goR, goL, jump, full = s.boss_move_toward(g, pc, perch.y)
                    else:
                        # no perch in reach: run for the pocket — 0.8s of
                        # telegraph running opens the gap past anything
                        # the charge can close before his wall clamp
                        goR = hcx > bcx; goL = not goR
                    moveSet = True
                elif gap < 8.0:
                    goR = hcx > bcx; goL = not goR; moveSet = True   # scrape pause: reopen the gap
                elif gap > 15.0:
                    goR = bcx > hcx; goL = not goR; moveSet = True   # scrape pause: close for the stun
        # ---------- v2.3-beta25 survival: telegraph discipline (sub-bosses) ----------
        if not moveSet and b.cfg != BOSS_KG and b.st in (1, 2) \
                and not (b.cfg == BOSS_FORGE and b.flareT > 0):
            inPocket = hcx < b.arenaX0 - 1 or hcx > b.arenaX1 + b.bodyW + 1
            onPerch = g.standPlat is not None and g.standPlat.y < GY - 1
            if inPocket or onPerch:
                goR = goL = False; wait = True; moveSet = True
            else:
                lp = (b.gateX + b.arenaX0) / 2; rp = (b.arenaX1 + b.bodyW + b.wallX) / 2
                tx = lp if abs(lp - hcx) <= abs(rp - hcx) else rp
                for pl in g.w.plats:
                    if pl.dyn != 0 or pl.ghost: continue
                    pc = pl.x + pl.w / 2
                    if GY - 8.5 < pl.y < GY - 3 and abs(pc - hcx) < 6 and abs(pc - hcx) < abs(tx - hcx):
                        tx = pc; break
                d = tx - hcx
                if abs(d) > 1.2: goR = d > 0; goL = d < 0
                if abs(d) < 3.2 and g.standPlat is None: jump = True
                if b.st == 2 and abs(bcx - hcx) < 7: jump = True
                moveSet = True
        # ---------- King Gear's Core Slam: a perch if one is close, else off-centre ----------
        if not moveSet and b.st == 5 and b.cfg == BOSS_KG:
            mid = (b.arenaX0 + b.arenaX1) / 2
            perch = None
            for pl in g.w.plats:
                if pl.ghost or pl.cracked or pl.y > GY - 7.0: continue
                pc = pl.x + pl.w / 2
                if abs(pc - hcx) < 11 and (perch is None
                        or abs(pc - hcx) < abs(perch.x + perch.w / 2 - hcx)):
                    perch = pl
            if perch is not None:
                s.bossGoalX = perch.x + perch.w / 2
                goR, goL, jump, full = s.boss_move_toward(g, s.bossGoalX, perch.y)
            else:
                want = mid + 10 if hcx >= mid else mid - 10
                goR, goL, jump, full = s.boss_move_toward(g, want, GY)
            moveSet = True
        # ---------- survival: never end a tick on a Brambleback crack ----------
        # (Below the telegraph/charge blocks on purpose: the pocket run
        # outranks crack avoidance — crossing a crack at full speed is a
        # small risk, standing on one is the real danger, and the run
        # never stands.)
        if not moveSet and b.cfg == BOSS_BRAMBLE and s.boss_vine_threat(g, hcx):
            best = None
            for k in range(-12, 13):
                cand = hcx + k * 0.5
                if cand < b.gateX + 2 or cand > b.wallX - 3: continue
                if not s.boss_vine_threat(g, cand) \
                        and (best is None or abs(cand - hcx) < abs(best - hcx)):
                    best = cand
            if best is not None and abs(best - hcx) > 0.3:
                goR = best > hcx; goL = best < hcx; moveSet = True
        # ---------- just hit him: he wakes angry — be elsewhere ----------
        if not moveSet and b.invulnT > 0 and abs(bcx - hcx) < 7.5:
            goR = hcx > bcx; goL = not goR; moveSet = True
        # ---------- FIRE: lit at a sub-boss — shoot him (v2.3-beta5) ----------
        # Jeff's rule: fire burns a sub-boss at any time, so while AUTO
        # holds fire it is the primary offence — stand off at the firing
        # spot, face him, and shoot; the mechanics strategy below takes
        # over again the moment fire is lost. King Gear is immune and a
        # high Galehawk is beyond a floor ball's reach, so neither is
        # engaged this way. Survival above still outranks shooting.
        # v2.3-beta7: Galehawk leaves this block entirely — his fire
        # lives in his own crash-stun/taunt branches below, the only
        # windows where a ball demonstrably connects (the generic
        # firing spot lands inside his mast for a wall taunt, and the
        # block kept dragging him off the bait during low passes).
        if not moveSet and g.fire and g.carrying is None and b.cfg != BOSS_KG \
                and b.cfg != BOSS_GALE and b.st not in (7, 8):
            fx = s.boss_fire_x(g, b)
            if abs(fx - hcx) > 1.2:
                goR, goL, jump, full = s.boss_move_toward(g, fx, GY)
            elif (bcx > hcx) == g.hFace:
                g.press_b(); wait = True
            else:
                goR = bcx > hcx; goL = not goR
            moveSet = True
        # ---------- ATTACK: Galehawk's CRASH STUN (v2.3-beta7) ----------
        # He only ever crashes AT the mast, and the bait spot is ~4
        # cells out — inside the generic long dive's dead zone, and
        # from the right the dive dies on the mast/perch geometry
        # (beta6 probes: unlit conversion 3/3 from the left, 0/3 from
        # the right). bossHit ends the stun, so a window holds exactly
        # ONE hit — spend it on the surest play: a carried shell thrown
        # point-blank, a lit ball from right where he stands (from
        # either side the ball meets the span's edge a step before the
        # mast box can wall it — probe-verified), or the perch drop:
        # climb the perch on the hero's side of the mast and let the
        # generic open-core branch walk him off its edge next ticks.
        # Anything else (airborne, or the window nearly closed) falls
        # through to the generic branch untouched.
        if not moveSet and b.cfg == BOSS_GALE and b.st == 3:
            galeStunPlay = False
            if g.carrying is not None:
                galeStunPlay = True
                if abs(bcx - hcx) < 15:
                    if (bcx > hcx) == g.hFace: g.press_b(); wait = True
                    else: goR = bcx > hcx; goL = not goR
                else:
                    s.bossGoalX = bcx
                    goR, goL, jump, full = s.boss_move_toward_gale(g, bcx, GY)
            elif g.fire and g.hy > GY - 1.0:
                galeStunPlay = True
                if (bcx > hcx) == g.hFace: g.press_b(); wait = True
                else: goR = bcx > hcx; goL = not goR
            # unlit + empty-handed on the floor: FALL THROUGH to
            # the generic core-open attack — scripted probes
            # (diag_gale9) show it converts from the bait offsets.
            # NO climb: the perch drop mistimed by ~0.3 cells of
            # fallPrevFeet, and the mast's own 34-step stands
            # INSIDE the crashed boss's contact box (span
            # 216.75..222.25 covers the whole mast) — every climb
            # tested cost hearts instead of converting.
            if galeStunPlay: moveSet = True
        # ---------- v2.3-beta25: never spend a window under a star ----------
        # A star blocks boss contact BOTH ways (checkBossContact), so
        # diving into an open window while starred wastes it: hold
        # position and convert as the star fades — but only when the
        # window outlasts the star (else it is lost either way).
        if not moveSet and coreOpen and g.starT > 0.4 and b.stT > g.starT + 0.3:
            wait = True; moveSet = True
        # ---------- ATTACK: the core is open — stomp it (P2+ King Gear: shell it) ----------
        if not moveSet and coreOpen:
            shell = s.boss_floor_shell(g)
            if b.cfg == BOSS_VOLT and b.st == 3 and shell is None and not aboveBand and b.stT > 1.2:
                # v2.3: the backfire's press shell is still settling
                # (sliding / falling): hold the floor for it — the dive
                # only feeds the shielding perch now (see below)
                pass
            elif shell is not None and b.cfg == BOSS_KG and g.boss_phase() >= 2 \
                    and abs(shell.x - b.x) < 13:
                goR, goL = s.boss_shell_play(g, b, shell)
            elif shell is not None and b.cfg == BOSS_VOLT and b.st == 3:
                # v2.3: the backfire press is a SHELL's job — the raised
                # jump (apex 8.33) lands the old floor dive on the perch
                # (6.8 high) that shields him, so when the shell the
                # backfire just dropped is on the floor, kick it in
                goR, goL = s.boss_shell_play(g, b, shell)
            elif b.cfg == BOSS_VOLT and b.st == 3 and g.carrying is not None:
                # v2.3: carrying during the stun — throw it at him NOW
                # (from the perch the shell drops off the edge and
                # slides in; the st-0-only throw rule wasted the window)
                if (bcx > hcx) == g.hFace: g.press_b()
                else: goR = bcx > hcx; goL = not goR
            elif b.cfg == BOSS_VOLT and b.st == 3 and s.boss_perch_shell(g) is not None:
                # v2.3: on the perch over him, take the perch's own
                # stilled shell: pick it up, the throw comes next tick
                # via the branch above. v2.3-beta5: gated on the shell
                # being in pickup REACH (boss_perch_shell) — pressing B
                # at an unreachable perch shell froze the hero for the
                # whole stun; with no shell in reach the chain falls
                # through to the drop play below, which CAN land now
                # that the perches no longer roof his stun.
                g.press_b()
            elif aboveBand and g.standPlat is not None:
                # on a perch over his band: the stomp is a DROP — walk off
                # the edge whose fall lands on him (not "toward his
                # centre": from the right perch that walks off the wrong
                # edge). Jumping in place up here lands back on the perch.
                pl = g.standPlat
                dropL = pl.x - 1.3; dropR = pl.x + pl.w + 1.3
                onL = b.x - 0.9 < dropL < b.x + b.bodyW + 0.9
                onR = b.x - 0.9 < dropR < b.x + b.bodyW + 0.9
                if b.stT <= 0.35:
                    pass   # the window closes before the drop lands: stay put
                elif onL and (not onR or abs(dropL - g.hx) < abs(dropR - g.hx)): goL = True
                elif onR: goR = True
                else:
                    d = bcx - hcx
                    if abs(d) > 0.9: goR = d > 0; goL = d < 0
            elif g.hy < GY - 1.0:
                # elevated footing (the arena steps): walk off toward him
                # and DROP the last step onto the core — a jump from here
                # arcs back onto the perch that shields him (the perch
                # surface sits above his contact band, so the fall lands
                # on the perch, never on him)
                d = bcx - hcx
                if abs(d) > 0.9: goR = d > 0; goL = d < 0
            else:
                # the LONG DIVE: a floor jump only stomps if the
                # x-overlap begins on the FALL (fallPrevFeet within
                # bTop+1.7, fallVy > 0) — jump from ~10-12.5 out and
                # the arc's fall crosses his top inside the span.
                # Closer, the RISE enters his span first and the engine
                # scores it a side-contact hit; the old tight arc and
                # the point-blank hop both died that way.
                d = bcx - g.hx
                ad = abs(d)
                if ad > 12.5: goR = d > 0; goL = d < 0
                elif ad >= 9.8:
                    if b.stT > 1.35: jump = True; full = True
                    elif b.stT > 0.55: jump = True; full = False   # v2.3: CUT dive — the taller full arc (apex 8.33) lands after a short window closes
                    else: goR = d < 0; goL = d > 0   # too late to land it: step off
                else: goR = d < 0; goL = d > 0   # too close to dive: back out, survive the wake
            moveSet = True
        # ---------- ATTACK: Voltclaw's OVERCHARGE — end it with a shell (backfire) ----------
        if not moveSet and b.cfg == BOSS_VOLT and b.st == 11:
            if g.carrying is not None:
                if abs(bcx - hcx) < 14:
                    if (bcx > hcx) == g.hFace: g.press_b()   # throw: backfire stun
                    else: goR = bcx > hcx; goL = not goR
                else:
                    goR, goL, jump, full = s.boss_move_toward(g, bcx, GY)
            else:
                shell = s.boss_floor_shell(g)
                if shell is not None:
                    goR, goL = s.boss_shell_play(g, b, shell)
                elif abs(bcx - hcx) < 8:
                    goR = hcx > bcx; goL = not goR   # keep clear of the discharge
                else: wait = True
            moveSet = True
        # ---------- ATTACK: Galehawk's TAUNT is GOLD — shells and fire only (v2.3-beta7) ----------
        # beta6 probes: 0 conversions in 8 scripted setups and 0/11 in
        # full fights. The generic firing spot lands INSIDE the mast
        # for a wall taunt (fx = bcx ± 10.5 = the mast column — he
        # pressed against it and never fired a shot), boss_shell_play
        # stages on the boss's side of the shell and walks away from
        # it (into him at a mast taunt: 2 hearts), and a carried shell
        # was never thrown. The plays here are his alone: fire from
        # his own side of the mast, throw the carried shell, or kick
        # a floor shell in with the staging on the FAR side of the
        # shell from him, so the walk-through kick flies toward him.
        if not moveSet and b.cfg == BOSS_GALE and b.st == 12:
            mastCx = b.mastX + 1.5
            if b.yOff < -1.0:
                # v2.3-beta7: still descending to the taunt — a
                # falling GOLD body. Never cross his column mid-air:
                # step out of the landing column, else hold.
                if abs(hcx - bcx) < 4.5:
                    tgt = mastCx + (5.2 if hcx >= mastCx else -5.2)
                    s.bossGoalX = tgt
                    goR, goL, jump, full = s.boss_move_toward_gale(g, tgt, GY)
                else: wait = True
            elif g.fire and g.carrying is None:
                fx = bcx + (-9.5 if hcx < bcx else 9.5)
                fx = max(b.gateX + 3.0, min(b.wallX - 4.5, fx))
                if bcx < mastCx - 3.5: fx = min(fx, b.mastX - 2.5)
                elif bcx > mastCx + 3.5: fx = max(fx, b.mastX + 5.5)
                if abs(fx - hcx) > 1.2:
                    s.bossGoalX = fx
                    goR, goL, jump, full = s.boss_move_toward_gale(g, fx, GY)
                elif (bcx > hcx) == g.hFace: g.press_b(); wait = True
                else: goR = bcx > hcx; goL = not goR
            elif g.carrying is not None:
                if abs(bcx - hcx) < 15:
                    if (bcx > hcx) == g.hFace: g.press_b(); wait = True
                    else: goR = bcx > hcx; goL = not goR
                else:
                    s.bossGoalX = bcx + (-10.0 if hcx < bcx else 10.0)
                    goR, goL, jump, full = s.boss_move_toward_gale(g, s.bossGoalX, GY)
            else:
                shell = s.boss_floor_shell(g)
                # a kicked shell only reaches him if it never has to
                # cross the mast (it reverses on the column) — his
                # side of it, or he taunts AT the mast, where the
                # span's edge meets the shell before the column does;
                # and the staging walk must not pass THROUGH him
                # (GOLD contact) to reach the shell's far side
                scx = shell.x + 2.2 if shell is not None else 0.0
                stageX = scx + 5.4 if bcx < scx else scx - 5.4
                shellOk = shell is not None and (
                    ((scx < mastCx) == (bcx < mastCx)) or abs(bcx - mastCx) <= 3.5) \
                    and not ((bcx - hcx) * (stageX - bcx) > 0) \
                    and (stageX - mastCx) * (hcx - mastCx) >= 0   # staging must not cross the mast either (its steps stand in the grounded boss's contact band)
                if shellOk:
                    if abs(stageX - hcx) > 1.3:
                        s.bossGoalX = stageX
                        goR, goL, jump, full = s.boss_move_toward_gale(g, stageX, GY)
                    else: goR = bcx > scx; goL = not goR
                else:
                    turtle = None
                    for e in g.w.enemies:
                        if e.state == 0 and abs(e.surfY - GY) < 2: turtle = e; break
                    if turtle is not None and abs((turtle.x + 2.2) - hcx) < 8:
                        s.bossStompX = turtle.x + 2.2
                        d = (turtle.x + 2.2) - hcx
                        if abs(d) > 2.2: goR = d > 0; goL = d < 0
                        if abs(d) < 5.5: jump = True; full = True
                    elif abs(bcx - hcx) < 7:
                        goR = hcx > bcx; goL = not goR
                    else: wait = True
            moveSet = True
        # ---------- ATTACK: shells and minions while he walks ----------
        # v2.3-beta7: NOT vs Galehawk — he's airborne through both
        # states, so a patrol shell can never reach him, and the
        # sport stomp hop's airtime spans his telegraph + dive:
        # the aggregate showed the dive killing an airborne hero
        # more than every other source combined. The deck turtle
        # is still fetched deliberately (the positioning errand)
        # and walkers are answered by the company block's defence.
        if not moveSet and b.st in (0, 10) and b.cfg != BOSS_GALE:
            minion = None
            for e in g.w.enemies:
                if e.kind == EK_WALKER and e.state == 0 and abs(e.surfY - GY) < 2 \
                        and ((e.x - g.hx) > 0) == ((bcx - g.hx) > 0) \
                        and abs(e.x - g.hx) < abs(bcx - g.hx):
                    minion = e; break
            shell = s.boss_floor_shell(g)
            if shell is not None and g.carrying is None:
                goR, goL = s.boss_shell_play(g, b, shell); moveSet = True
            elif minion is not None and abs((minion.x + 2.2) - hcx) < 10:
                s.bossStompX = minion.x + 2.2
                d = (minion.x + 2.2) - hcx
                if abs(d) > 2.2: goR = d > 0; goL = d < 0
                if abs(d) < 5.5: jump = True; full = True
                moveSet = True
        # ---------- POSITIONING: be where the next window finds him ready ----------
        if not moveSet:
            if b.cfg == BOSS_GALE and b.st in (0, 7, 13):
                # v2.3-beta7 BAIT DISCIPLINE: his telegraph fires on
                # proximity alone (|hx - cx| < 17; he never moves
                # during it, so the trigger spot IS the dive start),
                # and a dive starting >= ~5.1 cells from the mast
                # always crashes (descent 1.25/cell vs the -6.2 crash
                # line, from a -12.5..-9.5 start). Proximity is a
                # resource: stay OUT of range while he crosses the
                # mast's dead zone, be AT the far-side bait the moment
                # he clears it — crashes stop being luck (beta6: 3/16
                # dives crashed on the lit clock, 0/14 unlit).
                mastCx = b.mastX + 1.5
                dMast = abs(bcx - mastCx)
                bossSide = -1 if bcx < mastCx else 1
                if dMast < 1.0: bossSide = -1 if b.dir < 0 else 1   # at the mast: the side he is leaving toward
                baitX = mastCx - bossSide * 5.2   # hcx 5.2 out: hx clears the crashed boss's contact box with margin
                waitX = max(b.gateX + 2.5, min(b.wallX - 4.5, mastCx - bossSide * 13.5))
                # v2.3-beta7 FIXED POST: the bait-flip draft had
                # him crossing the mast zone on every sweep pass,
                # and the crossing hops (apex feet ~28.7, inside
                # the patrol contact band) were the fight's top
                # heart leak (22 of 26 losses in the aggregate
                # came with the hero elevated). He now PARKS at
                # the left bait: right-side telegraphs still crash
                # (dive-start >= 5.1 from the mast), left-side
                # dives deck harmlessly under the dive block's
                # evade, and the floor walk under a patrolling
                # boss is always safe (his band never reaches
                # the deck).
                galeTarget = mastCx - 5.2
                if g.hy < GY - 1.0 and not (b.st == 13 and abs(hcx - bcx) < 4.5 and b.yOff > -7.0):
                    # elevated (perch / mast top / steps): drop to
                    # the mast base on the side AWAY from the boss,
                    # before anything else. The perch is a trap —
                    # a hero standing on it is inside the patrol's
                    # contact band for half of every bob cycle
                    # (bottom edge 27.5 vs his head 27.25 at the
                    # shallow bob) — and the post's own hcx sits
                    # INSIDE the left perch's span, so targeting
                    # the post from the perch "arrives" without
                    # ever stepping off it. The mast-base target
                    # forces the inward drop; the floor walk back
                    # to the post passes under him safely.
                    s.bossGoalX = mastCx - 2.0 if bcx >= mastCx else mastCx + 2.0
                    goR, goL, jump, full = s.boss_move_toward_gale(g, s.bossGoalX, GY)
                elif b.st == 13 and (galeTarget - hcx) * (bcx - hcx) > 0 and abs(hcx - bcx) >= 4.5:
                    # the rise: never cross his column mid-rise —
                    # the crossing hop beside the rising body was
                    # a traced heart. Wait it out on this side;
                    # the floor walk under the patrol is safe.
                    wait = True
                elif b.st == 13 and abs(hcx - bcx) < 4.5 and b.yOff > -7.0:
                    # his rise column: clear it before anything else —
                    # he comes up through the deck at the mast or the
                    # lane end he decked at, and the old code ran the
                    # hero straight through it toward the bait
                    clearX = max(b.gateX + 2.5, bcx - 12.0) if hcx < bcx \
                        else min(b.wallX - 4.5, bcx + 12.0)
                    s.bossGoalX = clearX
                    goR, goL, jump, full = s.boss_move_toward_gale(g, clearX, GY)
                elif b.galeCycles >= 2 and g.carrying is None \
                        and (dMast < 6.0 or abs(g.hx - bcx) >= 17.0):
                    # PRE-STAGE: the taunt follows the next dive, and a
                    # shell chain cannot be built inside its 2.6s — so
                    # fetch the deck turtle's shell NOW, while no crash
                    # can be baited this pass, and CARRY it into the
                    # taunt (the taunt branch throws it point-blank)
                    staged = s.boss_floor_shell(g)
                    if staged is not None and abs((staged.x + 2.2) - hcx) >= 8.0:
                        staged = None   # a shell across the arena is not a fetch — stay at the post
                    turtle = None
                    for e in g.w.enemies:
                        if e.state == 0 and abs(e.surfY - GY) < 2 and abs((e.x + 2.2) - hcx) < 8.0:
                            turtle = e; break
                    if staged is not None:
                        scx = staged.x + 2.2
                        if abs(scx - g.hx) < 4.4 and abs(staged.surfY - g.hy) < 3.4:
                            g.press_b(); wait = True
                        else:
                            s.bossGoalX = scx
                            goR, goL, jump, full = s.boss_move_toward_gale(g, scx, staged.surfY)
                    elif turtle is not None:
                        s.bossStompX = turtle.x + 2.2
                        d = (turtle.x + 2.2) - hcx
                        if abs(d) > 5.5:
                            goR, goL, jump, full = s.boss_move_toward_gale(g, turtle.x + 2.2, GY)
                        elif abs(bcx - hcx) < 8.0:
                            wait = True   # boss about to be overhead: a stomp hop's apex (feet ~28.7) is inside his patrol band — fetch it next pass
                        else:
                            if abs(d) > 2.2: goR = d > 0; goL = d < 0
                            jump = True; full = True
                    else:
                        s.bossGoalX = galeTarget
                        goR, goL, jump, full = s.boss_move_toward_gale(g, galeTarget, GY)
                        if abs(galeTarget - hcx) <= 1.2: wait = True
                else:
                    s.bossGoalX = galeTarget
                    goR, goL, jump, full = s.boss_move_toward_gale(g, galeTarget, GY)
                    if abs(galeTarget - hcx) <= 1.2: wait = True
                # a gust is coming (the warn second) or blowing: do not
                # be airborne for it — a hop launched now drifts him
                # out of the bait and into the boss's side (the t~5s
                # death in the beta7 traces). Hold the floor and let
                # the gust block's guard anchor him; the rise clearance
                # above is exempt (the column is the bigger threat)
                if (b.windWarn or b.windForce != 0) and jump and g.onGround \
                        and not (b.st == 13 and abs(hcx - bcx) < 4.5 and b.yOff > -7.0):
                    goR = goL = False; jump = False; wait = True
            elif b.cfg == BOSS_GALE and b.st == 2:
                wait = True   # mid-dive and no evade fired: hold the bait
            elif b.cfg == BOSS_VOLT and b.st == 0 and g.carrying is None \
                    and s.boss_floor_shell(g) is None:
                # fetch a perch shell and HOLD it: the next OVERCHARGE
                # ends in a backfire, and a walk-state throw hurts him too
                shell = None
                for e in g.w.enemies:
                    if e.state == 1 and e.surfY < GY - 1.0:
                        if shell is None or abs(e.x - g.hx) < abs(shell.x - g.hx): shell = e
                if shell is not None:
                    scx = shell.x + 2.2
                    if abs(scx - hcx) < 4.2 and abs(shell.surfY - g.hy) < 3.4:
                        g.press_b()   # pick it up
                    else:
                        s.bossGoalX = scx
                        goR, goL, jump, full = s.boss_move_toward(g, scx, shell.surfY)
                else:
                    goR, goL, jump, full = s.boss_move_toward(g, s.boss_ready_x(g, b), GY)
            elif b.cfg == BOSS_VOLT and g.carrying is not None and b.st == 0 and b.ocT <= 6.0:
                wait = True   # the overcharge is coming: hold the shell for it
            elif b.cfg != BOSS_GALE and g.carrying is not None and b.st == 0 \
                    and abs(bcx - hcx) < 13 and (bcx > hcx) == g.hFace:
                g.press_b()   # a carried shell thrown at his walk hurts him
                wait = True
            else:
                # HOME PERCH (ground bosses): the ledge over his band is
                # the arena's safe address — charges, vines, flares and
                # walk contact all play out on the floor below, and he
                # always charges TOWARD the hero, so his stun lands at
                # the wall under the perch, in drop range. Camp it.
                perch = None
                if b.cfg != BOSS_GALE:
                    for pl in g.w.plats:
                        if pl.dyn != 0 or pl.ghost or pl.cracked or pl.y > GY - 6.5: continue
                        pc = pl.x + pl.w / 2
                        if perch is None or abs(pc - hcx) < abs(perch.x + perch.w / 2 - hcx):
                            perch = pl
                if perch is not None:
                    s.bossPerch = perch
                    if g.standPlat is perch:
                        # home: hold the ledge, he comes to us — and if
                        # the perch's own shell sits here, pick it up:
                        # a thrown shell chips him in any state
                        if g.carrying is None:
                            for e in g.w.enemies:
                                if e.state == 1 and abs(e.surfY - perch.y) < 0.6 \
                                        and perch.x - 1 < e.x < perch.x + perch.w:
                                    g.press_b(); break
                        wait = True
                    else:
                        goR, goL, jump, full = s.boss_move_toward(g, perch.x + perch.w / 2, perch.y)
                else:
                    goR, goL, jump, full = s.boss_move_toward(g, s.boss_ready_x(g, b), GY)
        # ---------- gusts: Gearbeard anchors; the rest lean in ----------
        if b.cfg == BOSS_GALE and b.windForce != 0 and not coreOpen:
            if g.hero == CH_GEAR:
                goR = False; goL = False; guard = True; jump = False
            elif ((bcx - g.hx) > 0) == (b.windForce > 0):
                goR = b.windForce > 0; goL = not goR
        # ---------- King Gear P3 floor vents: never end a tick on one ----------
        if b.cfg == BOSS_KG and g.boss_phase() >= 3 and not jump:
            for hz in g.w.hazards:
                if hz.kind == 1 and hz.bossHz == 3 and (g.time + hz.phase) % 2.6 >= 2.15 \
                        and hz.x - 2.5 < g.hx < hz.x + 3.5:
                    goR = g.hx < (b.arenaX0 + b.arenaX1) / 2; goL = not goR; break
        if wait: g.stuckT = 0.0    # a deliberate wait is not a stall
        g.padL = goL; g.padR = goR and not goL; g.padD = guard
        if jump:
            g.press_jump(); s.holdFull = full

    # ---- v2.2-beta5 COLLECTING: is a loot ledge safe to visit? ----
    def detour_safe(s, pl):
        """A ledge is worth a detour only if AUTO can get up, cross, and
        drop back without meeting anything it cannot handle: a static
        plat within a full jump's rise, solid ground under its middle
        AND past its far edge for the drop back, no enemy patrolling it,
        no spikes on it, no saw sweeping it."""
        g = s.g
        if pl.dyn != 0 or pl.ghost or pl.cracked: return False
        if pl.y < g.hy - 6.6: return False        # beyond a full jump's rise
        if pl.y > g.hy - 1.2: return False        # not a ledge above the route
        if not g.over_ground(pl.x + pl.w / 2): return False
        if not g.over_ground(pl.x + pl.w + 1.0): return False
        for e in g.w.enemies:
            if e.state in (1, 5, 7, 8): continue  # a still shell is harmless
            ef = e.feetY(g.time)
            if abs(ef - pl.y) < 1.6 and e.minX < pl.x + pl.w and e.maxX + 4.4 > pl.x:
                return False
        for hz in g.w.hazards:
            if hz.kind == 0 and abs(hz.y - pl.y) <= 1.6 \
                    and hz.x + hz.w > pl.x and hz.x < pl.x + pl.w: return False
            if hz.kind == 2:
                scx = g.saw_center_x(hz)
                if abs((hz.y - 1.45) - (pl.y - 2.2)) < 3.0 \
                        and pl.x - 3 < scx < pl.x + pl.w + 3: return False
        return True

# ---------------- campaign runner (AUTO rules, ported) ----------------
def run_campaign(brain_factory, max_seconds_per_attempt=240):
    """AUTO's rules exactly: levels 1->20 in order, designed hero, 3 hearts
    per attempt, a wipeout OR an 8s no-progress stall burns the attempt,
    5 attempts then STOP (never skip). v2.2-beta5: boss fights are
    MODELLED — a boss level clears only when the boss dies and the flag
    is reached (beta4 counted the course as traversed at the gate).
    Boss attempts get a 420s sim cap: the fights are long. Returns a
    report dict."""
    rep = {'cleared': [], 'traversed': [], 'wall': None, 'deaths': {'pit': 0, 'enemy': 0, 'hazard': 0},
           'attempts': 0, 'kills': 0, 'per_level': [], 'boss': {},
           'coins': 0, 'powers': 0, 'blocks': 0,
           'gear': [], 'doors': 0, 'tubes': 0, 'chests': 0, 'shards': 0}   # v2.3-beta14: exploration report
    BrainNew.RUN_BAN.clear(); BrainNew.RUN_FAILS.clear()   # v2.3-beta26: a run starts with an empty run memory
    gear = set()   # v2.3-beta14: the run's earned set, threaded across attempts AND levels
    for idx in range(20):
        ok = False; lvlDeaths = {'pit': 0, 'enemy': 0, 'hazard': 0}
        cap = 420 if idx in BOSS_LEVELS else max_seconds_per_attempt
        bestBossHp = None
        for attempt in range(5):
            rep['attempts'] += 1
            sim = run_attempt(idx, brain_factory, max_seconds=cap, gear=gear)
            gear |= sim.gear
            rep['doors'] += sim.doorsUsed; rep['tubes'] += sim.tubesUsed
            rep['chests'] += sim.chestsOpened; rep['shards'] += sim.shardsGot
            for k in rep['deaths']: rep['deaths'][k] += sim.deaths[k]; lvlDeaths[k] += sim.deaths[k]
            rep['kills'] += sim.kills
            rep['coins'] += sim.coinsGot; rep['powers'] += sim.powersGot
            rep['blocks'] += sim.blocksBumped
            if idx in BOSS_LEVELS and sim.boss is not None:
                if bestBossHp is None or sim.boss.hp < bestBossHp: bestBossHp = sim.boss.hp
            # an 8s stall inside the attempt also burns it (aiThink's AUTO rule):
            # run_attempt ends on wipeout/clear; a stall shows as stuckT >= 8
            if sim.cleared:
                ok = True; break
            if not sim.done:
                break   # timed out in sim: count as a wall (honest)
        if idx in BOSS_LEVELS:
            rep['boss'][idx + 1] = {'dead': ok, 'bestHp': bestBossHp}
        rep['gear'] = sorted(gear)
        rep['per_level'].append((idx + 1, ok, lvlDeaths))
        if ok:
            rep['cleared'].append(idx + 1)
        else:
            rep['wall'] = idx + 1
            break
    return rep
