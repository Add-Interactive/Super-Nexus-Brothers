#!/usr/bin/env python3
"""v2.2-beta4: DYNAMIC auto-play simulation — a faithful Python port of the
game's physics / enemy / hazard rules and of BOTH AI brains (the v0.5-v2.0
heuristic driver = OLD, and the v2.2-beta4 perception brain = NEW), run over
the seeded campaign levels exactly as genWide authors them.

Ported from GameView.java (updateLevel hero physics, updateEnemy /
hopperUpdate / enemyGravity / enemyFloorAt, checkHazards, checkEnemyContacts,
shell rules, pitFall / heroHurt, genWide + authorLevel + the auto-aid pass).
Simplifications (documented, all conservative — they can only make the sim
HARDER or neutral vs the phone): no Nexus blocks (head-bumps only), no coins,
no doors / tubes / chests / shards (AUTO never uses them), no boss FIGHTS
(the boss driver aiBossDrive is unchanged by beta4 — a boss level's course
counts as traversed when the hero reaches the arena gate), groundY fixed at
37 cells (rows 44; only relative geometry matters), dt = 1/60.

The NEW brain here is the reference implementation: GameView.aiDecide must
mirror it (verify_ai asserts the shared constants + branch markers in the
Java source).
"""
import math

COLS, WW, ROWS, GY = 54, 270.0, 44, 37.0
CH_PAX, CH_BOLT, CH_NOVA, CH_GEAR, CH_VEX = 0, 1, 2, 3, 4
EK_WALKER, EK_SPEEDER, EK_HOPPER, EK_WINGED, EK_CHARGER, EK_SPIKY, EK_BOT = range(7)
GK_DOUBLE, GK_HOVER, GK_DASH, GK_CLIMB, GK_POUND = range(5)
HOVER_MAX = 2.2
PW_STAR, PW_HEART, PW_BERRY = 0, 1, 2

DES_RUNS = [
    [66, 58, 60, 73], [48, 52, 50, 54, 44], [80, 55, 60, 50], [45, 50, 48, 52, 45],
    [50, 52, 48, 55, 40], [55, 48, 42, 55, 38], [48, 50, 46, 52, 44], [44, 48, 44, 50, 46],
    [52, 56, 48, 52, 40], [46, 50, 46, 50, 44], [44, 48, 44, 48, 46], [50, 52, 48, 51, 42],
    [44, 48, 44, 48, 44], [42, 46, 44, 48, 44], [46, 50, 44, 50, 42], [42, 46, 42, 46, 44],
    [48, 52, 46, 50, 40], [40, 44, 42, 46, 44], [40, 44, 40, 44, 42], [38, 42, 40, 116],
]
DES_PITS = [
    [4, 5, 4], [5, 8, 9, 5], [5, 6, 6], [6, 8, 9, 7],
    [6, 7, 8, 6], [7, 12, 26, 6], [7, 8, 10, 8], [8, 9, 8, 10],
    [6, 18, 7, 6], [8, 10, 9, 10], [9, 10, 11, 9], [6, 32, 7, 8],
    [8, 10, 9, 11], [9, 10, 11, 10], [8, 19, 9, 10], [10, 11, 10, 11],
    [7, 23, 9, 8], [10, 11, 12, 11], [11, 12, 11, 12], [10, 12, 12],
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
    __slots__ = ('kind', 'x', 'y', 'w', 'phase')
    def __init__(s, kind, x, y, w, phase=0.0):
        s.kind, s.x, s.y, s.w, s.phase = kind, x, y, w, phase

class World:
    def __init__(s):
        s.segs = []; s.plats = []; s.solids = []; s.springs = []   # springs: (x, y)
        s.hazards = []; s.enemies = []; s.climbs = []              # climbs: [x0, top, x1, bot]
        s.gates = []                                               # (kind, x0, x1)
        s.powers = []                                              # [kind, x, y, got]
        s.bossGateX = None
        s.flagX = WW - 5.5

# ---------------- level generation (genWide port) ----------------
def build_level(idx):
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
    def climb(x, h): w.climbs.append([x, GY - h, x + 3, GY])
    def gate(kind, x0, x1): w.gates.append((kind, x0, x1))
    def boss_arena(gateX, wallX):
        w.bossGateX = gateX
        stack(wallX, 3)

    # ---- authorLevel(idx) ----
    if idx == 0:
        tier(0, 0.45, 5.1, 10); tier(1, 0.3, 5.1, 9); tier(2, 0.5, 5.1, 10)
        enemy_seg(0, 0.62, EK_WALKER); enemy_seg(2, 0.4, EK_WALKER); enemy_seg(3, 0.5, EK_WALKER)
    elif idx == 1:
        bridge(1); spring_aid(2); sky_route(2, 6)
        tier(0, 0.4, 5.1, 9); tier(3, 0.35, 5.1, 10)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.5, EK_HOPPER)
        enemy_seg(3, 0.6, EK_WALKER); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 2:
        enemy_seg(0, 0.3, EK_WALKER); enemy_seg(0, 0.55, EK_WALKER); enemy_seg(0, 0.8, EK_WALKER)
        tier(0, 0.42, 5.1, 10); tier(1, 0.4, 5.1, 9); tier(2, 0.45, 5.1, 10)
        enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.45, EK_SPEEDER); enemy_seg(3, 0.5, EK_WALKER)
    elif idx == 3:
        sky_route(0, 5); chain(2); tier(1, 0.4, 5.1, 9); tier(3, 0.4, 5.1, 10)
        haz(10, SX0(2) + 18, GY, 2)
        enemy_seg(0, 0.7, EK_WALKER); enemy_seg(1, 0.5, EK_WALKER)
        enemy_seg(2, 0.3, EK_HOPPER); enemy_seg(3, 0.55, EK_CHARGER)
        a0 = SX0(3)
        boss_arena(a0 + 46, a0 + 90)
        plat(a0 + 51, GY, 10); solid(a0 + 48, GY - 3); solid(a0 + 50, GY - 3); solid(a0 + 50, GY - 6)
        plat(a0 + 53, GY - 6.8, 7); solid(a0 + 86, GY - 3); solid(a0 + 83, GY - 3); solid(a0 + 83, GY - 6)
        plat(a0 + 70, GY - 6.8, 7)
    elif idx == 4:
        haz(9, SX0(1) + 14, GY, 2); haz(9, SX0(1) + 30, GY, 2)
        ferry(2); tier(0, 0.4, 5.1, 10); tier(2, 0.35, 5.1, 9)
        mover(SX0(2) + 30, 10.2, 7, 1)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.75, EK_WALKER); enemy_seg(2, 0.5, EK_HOPPER)
        enemy_seg(3, 0.5, EK_BOT); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 5:
        ferry(1); haz(9, SX0(1) + 12, GY, 2); haz(9, SX0(1) + 26, GY, 2)
        plat(SX1(2) - 5, GY - 2.0, 5)
        gate(GK_HOVER, PX0(2) - 4, PX1(2) + 2)
        tier(0, 0.4, 5.1, 10); tier(3, 0.4, 5.1, 10)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.3, EK_WALKER)
        enemy_seg(3, 0.5, EK_BOT); enemy_seg(3, 0.8, EK_WALKER); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 6:
        chain(2); conveyor(2, 0.15, 5.1, 12, 0)
        spring(SX1(0) - 8, GY); plat(SX1(0) - 16, GY - 10.2, 8)
        tier(1, 0.4, 5.1, 9); tier(3, 0.4, 5.1, 10)
        enemy_seg(0, 0.5, EK_WALKER); enemy_seg(1, 0.5, EK_CHARGER); enemy_seg(2, 0.6, EK_WALKER)
        enemy_seg(3, 0.45, EK_SPEEDER); enemy_seg(4, 0.45, EK_WALKER)
    elif idx == 7:
        sky_route(2, 5); haz(10, SX0(1) + 16, GY, 2); haz(10, SX0(3) + 20, GY, 2)
        tier(0, 0.4, 5.1, 9); tier(1, 0.55, 10.2, 8)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.35, EK_HOPPER)
        enemy_seg(2, 0.5, EK_WALKER); enemy_seg(3, 0.55, EK_SPIKY)
        a0 = SX0(3)
        boss_arena(a0 + 46, a0 + 90)
        plat(a0 + 49, GY, 12); solid(a0 + 48, GY - 3); solid(a0 + 50, GY - 3); solid(a0 + 50, GY - 6)
        plat(a0 + 53, GY - 6.8, 7); solid(a0 + 86, GY - 3); solid(a0 + 83, GY - 3); solid(a0 + 83, GY - 6)
        plat(a0 + 70, GY - 6.8, 7)
    elif idx == 8:
        climb(SX0(0) + 30, 8); climb(SX0(1) + 42, 15)
        plat(SX0(1) + 42, GY - 15.0, 32)
        gate(GK_CLIMB, SX0(1) + 40, PX1(1) + 2)
        tier(0, 0.55, 5.1, 9); tier(2, 0.4, 5.1, 10); tier(3, 0.4, 5.1, 9)
        enemy_seg(0, 0.7, EK_WALKER); enemy_seg(2, 0.5, EK_HOPPER)
        enemy_seg(3, 0.5, EK_WALKER); enemy_seg(4, 0.4, EK_WALKER)
    elif idx == 9:
        ferry(1); ferry(3); sky_route(2, 5)
        tier(0, 0.4, 5.1, 9); tier(4, 0.4, 5.1, 10)
        enemy((PX0(2) + PX1(2)) / 2 - 2.2, GY - 6.5, EK_WINGED, 6)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.5, EK_HOPPER)
        enemy_seg(3, 0.5, EK_WALKER); enemy_seg(4, 0.4, EK_SPEEDER)
    elif idx == 10:
        spring_aid(0)
        tier(1, 0.25, 5.1, 8); tier(1, 0.6, 10.2, 8); tier(3, 0.3, 5.1, 9); tier(3, 0.65, 10.2, 8)
        enemy((PX0(1) + PX1(1)) / 2 - 2.2, GY - 6.5, EK_WINGED, 7)
        enemy((PX0(3) + PX1(3)) / 2 - 2.2, GY - 6.5, EK_WINGED, 6)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.45, EK_WALKER); enemy_seg(2, 0.5, EK_CHARGER)
        enemy_seg(3, 0.5, EK_HOPPER); enemy_seg(4, 0.45, EK_WALKER)
    elif idx == 11:
        plat(PX0(1), GY, 16, cracked=True)
        plat(PX0(1), GY + 3.5, 15)
        spring(PX0(1) + 12.5, GY + 3.5)
        gate(GK_POUND, PX0(1) - 2, PX1(1) + 2)
        tier(0, 0.4, 5.1, 10); tier(2, 0.4, 5.1, 9)
        haz(9, SX0(2) + 22, GY, 2)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.6, EK_WALKER)
        a0 = SX0(3)
        boss_arena(a0 + 4, a0 + 48)
        solid(a0 + 23, GY - 3); solid(a0 + 23, GY - 6)
        solid(a0 + 8, GY - 3); solid(a0 + 10, GY - 3); solid(a0 + 10, GY - 6)
        solid(a0 + 46, GY - 3); solid(a0 + 43, GY - 3); solid(a0 + 43, GY - 6)
        plat(a0 + 13, GY - 6.8, 7); plat(a0 + 30, GY - 6.8, 7)
        spring(a0 + 61, GY)
        enemy_seg(4, 0.35, EK_WALKER)
    elif idx == 12:
        haz(9, SX0(1) + 10, GY, 2); haz(9, SX0(1) + 22, GY, 2); haz(9, SX0(1) + 34, GY, 2)
        haz(10, SX0(2) + 18, GY, 2)
        conveyor(3, 0.2, 5.1, 12, 0)
        tier(0, 0.4, 5.1, 9); tier(4, 0.4, 5.1, 10)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.8, EK_WALKER); enemy_seg(2, 0.5, EK_BOT)
        enemy_seg(3, 0.55, EK_CHARGER); enemy_seg(4, 0.5, EK_WALKER)
    elif idx == 13:
        mover(SX0(1) + 12, 8.0, 7, 1); mover(SX0(3) + 20, 8.0, 7, 1)
        tier(0, 0.4, 5.1, 9); tier(2, 0.3, 5.1, 10); tier(2, 0.62, 10.2, 8)
        spring(SX1(2) - 10, GY); plat(SX1(2) - 20, GY - 15.5, 9)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(1, 0.5, EK_HOPPER); enemy_seg(2, 0.45, EK_WALKER)
        enemy_seg(3, 0.5, EK_BOT); enemy_seg(4, 0.5, EK_SPEEDER)
    elif idx == 14:
        gate(GK_DASH, PX0(1) - 2, PX1(1) + 2)
        enemy((PX0(1) + PX1(1)) / 2 - 2.2, GY - 6.5, EK_WINGED, 5)
        tier(0, 0.4, 5.1, 10); tier(3, 0.4, 5.1, 9)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.5, EK_CHARGER)
        enemy_seg(3, 0.55, EK_SPIKY); enemy_seg(4, 0.45, EK_BOT)
    elif idx == 15:
        conveyor(1, 0.2, 5.1, 12, 0)
        haz(10, SX0(2) + 16, GY, 2)
        tier(0, 0.4, 5.1, 9); tier(4, 0.4, 5.1, 10)
        enemy_seg(0, 0.55, EK_BOT); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.55, EK_BOT)
        a0 = SX0(3)
        boss_arena(a0 + 4, a0 + 43)
        solid(a0 + 6, GY - 3); solid(a0 + 8, GY - 3); solid(a0 + 8, GY - 6)
        solid(a0 + 37, GY - 3); solid(a0 + 40, GY - 3); solid(a0 + 37, GY - 6)
        plat(a0 + 11, GY - 6.8, 7); plat(a0 + 28, GY - 6.8, 7)
        spring(a0 + 59, GY)
        enemy_seg(4, 0.5, EK_WALKER)
    elif idx == 16:
        plat(PX0(1) + 3, GY - 9.0, 14)
        gate(GK_DOUBLE, PX0(1) - 2, PX1(1) + 2)
        tier(0, 0.4, 5.1, 10); tier(2, 0.45, 5.1, 9); tier(3, 0.4, 5.1, 10)
        enemy_seg(0, 0.55, EK_WALKER); enemy_seg(2, 0.5, EK_HOPPER)
        enemy_seg(3, 0.55, EK_WALKER); enemy_seg(4, 0.45, EK_BOT)
    elif idx == 17:
        ferry(0); chain(1); bridge(2); spring_aid(3)
        haz(10, SX0(2) + 14, GY, 2); haz(9, SX0(3) + 20, GY, 2)
        tier(1, 0.4, 5.1, 9); tier(4, 0.4, 5.1, 10)
        enemy_seg(0, 0.6, EK_CHARGER); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.55, EK_SPIKY)
        enemy_seg(3, 0.5, EK_BOT); enemy_seg(4, 0.5, EK_SPEEDER)
    elif idx == 18:
        tier(0, 0.4, 5.1, 7); tier(1, 0.35, 5.1, 7); tier(2, 0.45, 10.2, 7)
        tier(3, 0.4, 5.1, 7); tier(4, 0.4, 5.1, 8)
        haz(10, SX0(2) + 12, GY, 2); haz(10, SX0(4) + 24, GY, 1)
        enemy_seg(0, 0.55, EK_CHARGER); enemy_seg(1, 0.5, EK_WALKER); enemy_seg(2, 0.5, EK_SPIKY)
        enemy_seg(3, 0.55, EK_CHARGER); enemy_seg(4, 0.5, EK_BOT)
    elif idx == 19:
        chain(0); ferry(1); bridge(2); sky_route(1, 5)
        tier(0, 0.45, 5.1, 9); tier(2, 0.4, 5.1, 9)
        enemy_seg(0, 0.6, EK_CHARGER); enemy_seg(1, 0.5, EK_SPIKY); enemy_seg(2, 0.55, EK_BOT)
        a0 = SX0(3)
        boss_arena(a0 + 54, a0 + 104)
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
    kinds = [PW_STAR, PW_BERRY, PW_HEART, PW_BERRY, PW_STAR]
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
    return w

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
    def __init__(s, idx, brain_factory, hero=None, world=None):
        s.idx = idx
        s.w = world if world is not None else build_level(idx)
        s.hero = design_char(idx) if hero is None else hero
        s.brain = brain_factory()
        s.brain.bind(s)
        s.time = 0.0
        s.hx, s.hy, s.hvx, s.hvy = 5.0, GY, 0.0, 0.0
        s.prevHy = GY; s.onGround = True; s.standPlat = None
        s.hearts = 3; s.heartsLost = 0
        s.padL = s.padR = s.padD = s.padBDown = False
        s.jumpHeld = False; s.jumpBufT = 0.0; s.jumpAge = 9.0; s.jumpCut = True
        s.coyoteT = 0.0; s.djUsed = False; s.airDashUsed = False; s.hoverT = HOVER_MAX
        s.climbing = False; s.climbDir = 1; s.climbTop = 0.0; s.climbBot = 0.0; s.climbFaceX = 0.0
        s.pounding = False
        s.dashT = 0.0; s.dashDir = 1; s.dashCdT = 0.0
        s.hFace = True
        s.invT = 0.0; s.starT = 0.0; s.bigT = 0.0
        s.carrying = None
        s.lastSafeX, s.lastSafeY, s.safeClock = 5.0, GY, 0.0
        s.fallVy, s.fallPrevFeet = 0.0, GY
        s.done = False; s.cleared = False; s.reachedBoss = False; s.wiped = False; s.stalled = False
        s.deaths = {'pit': 0, 'enemy': 0, 'hazard': 0}
        s.kills = 0
        s.maxX = s.hx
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
    def next_seg_start(s, afterX):
        best = WW
        for sg in s.w.segs:
            if sg[0] > afterX + 0.3 and sg[0] < best: best = sg[0]
        return best
    def press_jump(s):
        s.jumpBufT = 0.15; s.jumpHeld = True
    def release_jump(s):
        s.jumpHeld = False
    def press_b(s):
        if s.try_shell_b(): return True
        if s.hero == CH_VEX:
            s.start_dash(); return True
        s.padBDown = True
        return False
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
        if s.invT > 0 or s.done: return
        if s.starT > 0: return
        s.drop_carried(s.hx, s.hy)
        if s.bigT > 0:
            s.bigT = 0.0; s.invT = 1.2
            s.hvx = -8.0 if s.hx < fromX else 8.0; s.hvy = -11.0; s.onGround = False
            return
        s.hearts -= 1; s.heartsLost += 1; s.deaths[cause] += 1
        s.hurtSpots.append(s.hx)
        s.invT = 1.2
        s.hvx = -11.0 if s.hx < fromX else 11.0; s.hvy = -13.0; s.onGround = False
        if s.hearts <= 0:
            s.aiFails += 1; s.wiped = True; s.done = True
    def contact_hurt(s, fromX, e):
        # Gearbeard's shell guard: holding DOWN on the ground (AI never guards
        # in this port — aiDecide never sets padD grounded except pound arming)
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
        if s.standPlat is not None and s.onGround:
            s.hx += s.standPlat.prevDx; s.hy += s.standPlat.prevDy
            if s.standPlat.dyn == 3: s.hx += s.standPlat.convDir * 5.5 * dt
        if s.dashT > 0:
            s.dashT -= dt
            s.hvx = s.dashDir * 30.0
            if s.dashT <= 0 and s.onGround: s.dashCdT = 0.6
        s.hx += s.hvx * dt
        if s.hx < 1.5: s.hx = 1.5; s.hvx = max(0.0, s.hvx)
        if s.hx > WW - 2.5: s.hx = WW - 2.5; s.hvx = min(0.0, s.hvx)
        s.jumpAge += dt
        if s.jumpBufT > 0: s.jumpBufT -= dt
        if s.dashCdT > 0: s.dashCdT -= dt
        if s.onGround:
            s.coyoteT = 0.12; s.djUsed = False; s.airDashUsed = False; s.hoverT = HOVER_MAX
        elif s.coyoteT > 0: s.coyoteT -= dt
        if s.jumpBufT > 0 and (s.onGround or s.coyoteT > 0):
            s.jumpBufT = 0; s.coyoteT = 0
            s.hvy = -27.0; s.onGround = False; s.jumpCut = False; s.jumpAge = 0.0
        elif s.jumpBufT > 0 and s.hero == CH_PAX and not s.djUsed and not s.onGround and not s.climbing:
            s.jumpBufT = 0; s.djUsed = True
            s.hvy = -23.0; s.hvx *= 0.55; s.jumpCut = False; s.jumpAge = 0.0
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
            s.hvy = -24.0; s.hvx = -s.climbDir * 13.0; s.hFace = s.climbDir < 0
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
            headY = s.hy - 4.6
            for (sx, sy) in s.w.solids:
                if sx - 1.2 < s.hx < sx + 4.2 and headY <= sy + 3.2 and headY > sy - 1.2: s.hvy = 3.0
            for r in s.w.climbs:
                if r[0] - 1.2 < s.hx < r[2] + 1.2 and headY <= r[3] and headY > r[3] - 1.5: s.hvy = 3.0
        for (sx, sy) in s.w.solids:
            if s.hy > sy + 0.4 and s.hy - 4.4 < sy + 3 and sx - 1.3 < s.hx < sx + 4.3:
                pushL = s.hx - (sx - 1.3); pushR = (sx + 4.3) - s.hx
                if pushL < pushR: s.hx = sx - 1.3; s.hvx = min(0.0, s.hvx)
                else: s.hx = sx + 4.3; s.hvx = max(0.0, s.hvx)
        if not s.climbing:
            for r in s.w.climbs:
                if s.hy > r[1] + 0.4 and s.hy - 4.4 < r[3] and r[0] - 1.3 < s.hx < r[2] + 1.3:
                    pushL = s.hx - (r[0] - 1.3); pushR = (r[2] + 1.3) - s.hx
                    if pushL < pushR: s.hx = r[0] - 1.3; s.hvx = min(0.0, s.hvx)
                    else: s.hx = r[2] + 1.3; s.hvx = max(0.0, s.hvx)
        s.hx = max(1.5, min(WW - 2.5, s.hx))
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
        hL, hR, hT = s.hx - 1.2, s.hx + 1.2, s.hy - 4.4
        for hz in list(s.w.hazards):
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
    def check_contacts(s):
        if s.done or s.dashT > 0: return
        if s.invT > 0 and s.starT <= 0: return
        for e in list(s.w.enemies):
            if e.state in (5, 4, 7, 8): continue
            eL, eR = e.x, e.x + 4.4
            eFeet = e.feetY(s.time); eTop = eFeet - 3.7
            if s.hx + 1.2 < eL + 0.3 or s.hx - 1.2 > eR - 0.3: continue
            if s.hy < eTop - 0.9 or s.hy - 4.4 > eFeet + 0.3: continue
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
                    if stomp and s.bigT > 0:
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
        s.brain.think(dt)
        if s.done: return
        s.time += dt
        if s.invT > 0: s.invT -= dt
        if s.starT > 0: s.starT -= dt
        if s.bigT > 0: s.bigT -= dt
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
        s.shell_vs_enemies()
        for pw in s.w.powers:
            if pw[3] or abs(s.hx - pw[1]) > 1.9 or s.hy < pw[2] - 4.6 or s.hy > pw[2] + 1.6: continue
            pw[3] = True
            if pw[0] == PW_STAR: s.starT = 8.0
            elif pw[0] == PW_HEART:
                if s.hearts < 5: s.hearts += 1
            else: s.bigT = 20.0
        s.check_hazards()
        if s.done: return
        s.check_contacts()
        if s.done: return
        s.maxX = max(s.maxX, s.hx)
        if s.w.bossGateX is not None and s.hx >= s.w.bossGateX:
            s.reachedBoss = True; s.done = True; return
        if abs(s.hx - (s.w.flagX + 1)) < 1.9 and abs(s.hy - GY) < 1.4:
            s.cleared = True; s.done = True

def run_attempt(idx, brain_factory, hero=None, world=None, max_seconds=180):
    sim = Sim(idx, brain_factory, hero=hero, world=world)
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

# ---------------- OLD BRAIN (v0.5-v2.0 aiDecide, ported as-is) ----------------
class BrainOld(BrainBase):
    def decide(s):
        g = s.g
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
    def __init__(s):
        super().__init__()
        s.landX = None      # planned landing x (gap far edge / past an enemy)
    def decide(s):
        g = s.g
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
            if g.standPlat is not None and not g.standPlat.ghost and not g.over_ground(g.hx) \
                    and (g.hy < GY - 0.6 or g.standPlat.dyn in (1, 2)):
                pl = g.standPlat
                if pl.dyn in (1, 2):
                    gEnd = g.next_seg_start(pl.x)
                    # jump off at the far side — or, on a wide pit the ferry
                    # (a ±6 sweep) can never reach across, at its right
                    # extreme, where a full jump covers the rest
                    if pl.x + pl.w >= gEnd - 0.6 or (pl.dyn == 1 and pl.x >= pl.baseX + 5.0):
                        jump = True; full = True
                    else:
                        goR = g.hx < pl.x + pl.w / 2 - 0.5
                        goL = g.hx > pl.x + pl.w / 2 + 1.5
                elif pl.x + pl.w - g.hx < 3.6: jump = True; full = True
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
                if vent is not None and not jump:
                    vd = (vent.x + 1.0) - heroCx
                    cyc = (g.time + vent.phase) % 2.6
                    unsafe = cyc < 1.1 or cyc >= 1.95    # flaming, or too late to clear before it flames
                    if unsafe and vd <= 7.5:
                        hold = True; goR = False
                        if vd < 3.4: goL = True
                if saw is not None and not jump and not hold:
                    scx = g.saw_center_x(saw)
                    sd = scx - heroCx
                    if 0.5 < sd < 6.5:
                        if s.landing_clear(scx + 3.0, scx + 9.0):
                            if sd <= 4.6: jump = True; full = True; s.landX = scx + 6.0
                        elif sd <= 5.0:
                            hold = True; goR = False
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
                        elif aid.x <= gapStart + 2.5:
                            if gapDist <= 2.6:
                                jump = True; full = True; s.landX = gapEnd + 1.0   # hop aboard
                        elif gapDist < 4.2:
                            goR = False; hold = True      # wait for the ferry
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
                    if 0.2 < sx - front < 4.2 and g.hy > sy - 0.4 and g.hy - 4.4 < sy + 3:
                        jump = True; full = False; break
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
            if hold:
                g.stuckT = 0.0    # a deliberate wait is not a stall
        else:
            # ---------- AIRBORNE: steer to the landing, spend the hero's answer ----------
            goR = True
            # the pound ends the moment the crack gives: aiPoundArm must NOT
            # stay latched through the fall, or ▼ re-engages the pound on
            # the exit spring's bounce and slams him back into the pit
            if s.poundArm and any(pl.cracked and pl.broken for pl in g.w.plats):
                s.poundArm = False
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
            if g.hvy > 0:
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
        g.padL = goL; g.padR = goR and not goL
        g.padD = s.poundArm and g.hero == CH_GEAR and not g.onGround
        if jump:
            g.press_jump(); s.holdFull = full

# ---------------- campaign runner (AUTO rules, ported) ----------------
def run_campaign(brain_factory, max_seconds_per_attempt=240):
    """AUTO's rules exactly: levels 1->20 in order, designed hero, 3 hearts
    per attempt, a wipeout OR an 8s no-progress stall burns the attempt,
    5 attempts then STOP (never skip). Boss levels: the course counts as
    traversed when the arena gate is reached (the boss driver is a
    separate, unchanged brain). Returns a report dict."""
    rep = {'cleared': [], 'traversed': [], 'wall': None, 'deaths': {'pit': 0, 'enemy': 0, 'hazard': 0},
           'attempts': 0, 'kills': 0, 'per_level': []}
    for idx in range(20):
        ok = False; lvlDeaths = {'pit': 0, 'enemy': 0, 'hazard': 0}
        for attempt in range(5):
            rep['attempts'] += 1
            sim = run_attempt(idx, brain_factory, max_seconds=max_seconds_per_attempt)
            for k in rep['deaths']: rep['deaths'][k] += sim.deaths[k]; lvlDeaths[k] += sim.deaths[k]
            rep['kills'] += sim.kills
            # an 8s stall inside the attempt also burns it (aiThink's AUTO rule):
            # run_attempt ends on wipeout/clear; a stall shows as stuckT >= 8
            if sim.cleared or sim.reachedBoss:
                ok = True; break
            if not sim.done:
                break   # timed out in sim: count as a wall (honest)
        rep['per_level'].append((idx + 1, ok, lvlDeaths))
        if ok:
            if idx in BOSS_LEVELS: rep['traversed'].append(idx + 1)
            else: rep['cleared'].append(idx + 1)
        else:
            rep['wall'] = idx + 1
            break
    return rep
