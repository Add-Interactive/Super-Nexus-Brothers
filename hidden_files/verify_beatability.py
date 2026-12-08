#!/usr/bin/env python3
"""v1.9 (Builder 2.0 P2, BUILDER2_DESIGN §3.8 + §5): THE BEATABILITY GATE.

A Python port of the design's static surface-graph checker, run BEFORE
the in-game VERIFY button was wired. It rebuilds every seeded level's
surface graph from the same authoring code genWide runs (ground plan
from DES_RUNS/DES_PITS + authorLevel + authorSecrets + the auto-aid
pass, transcribed surface-for-surface), then BFS-walks the graph under
verify_ai.py's EXACT movement budgets:

    BASE (13.3 range / 6.0 rise)   PAX/Nando  (15.5 / 10.5, double jump)
    BOLT/Leo (24 flat, 29 off a +2 step / 6.0, hover)
    NOVA (BASE + climb edges)      GEAR/Gearbeard (BASE + crack drop edges)
    VEX (20.5 / 6.0, air dash)

Springs are launch edges: rise 16.3 (spring vy 42 under fall gravity 54:
42^2/(2*54), the same constant verify_gen asserts) and horizontal reach
20.0 (airtime from a -3.5 launch pit back to ground level at full run
speed is ~1.37s * 16 cells/s = ~21.9 cells; 20 keeps planning margin —
the tightest seeded use, L12's pound-route exit spring, needs 18).

Surfaces: ground runs, plat tops, mover spans (horizontal movers sweep
x-6..x+w+6; vertical movers link their two end heights), stair/slope
ramps (base linked to top), block/solid tops, crack panels (standable;
Gearbeard-only drop edge to the highest surface below), climb columns
(Nova-only edges between every surface touching the shaft). No surface
blocks another (the design's static model, §3.8.1): boss flag walls are
crossed geometrically via their perch/wall-top surfaces, which is fine —
the gate verdict is about the MAP, and the boss is a dynamic gate that
WATCH judges.

GATE (must all hold, or the in-game button does not ship):
  * all 20 seeded levels: FLAG reachable from START by the DESIGNED hero
    (LV_REQ, else LV_REC, else PAX — GameView.designChar).
  * all 5 seeded rooms (L2/L7/L10/L14/L18 room 0): every authored reward
    (chests, shards; the two arena rooms' wave chests spawn on the
    floor) reachable from the room's entry floor by the designed hero,
    and the course-side door reachable too.

Deliberately NOT modelled (they only ADD within-segment surfaces or
collectables, never remove a route): Nexus blocks, enemies, coins,
power-ups, decor, hazards. If a seeded verdict ever disagrees with the
dynamic evidence (verify_ai + the shipped game), the CHECKER is wrong
by definition — fix the checker, never the levels.
"""
import os, re, sys
from collections import deque

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))   # v2.2 (SHOULD-7): run from any cwd
SRC = open(os.path.join(ROOT, 'app/src/com/addinteractive/supernexus/GameView.java')).read()

def parse_table(name):
    m = re.search(name + r'\s*=\s*\{(.*?)\};', SRC, re.S)
    return [[int(v) for v in row.split(',')] for row in re.findall(r'\{([0-9, ]+)\}', m.group(1))]

def parse_flat(name):
    m = re.search(name + r'\s*=\s*\{(.*?)\};', SRC, re.S)
    out = []
    for tok in m.group(1).split(','):
        tok = tok.strip()
        if not tok:
            continue
        if tok.startswith('CH_'):
            out.append({'CH_PAX': 0, 'CH_BOLT': 1, 'CH_NOVA': 2, 'CH_GEAR': 3, 'CH_VEX': 4}[tok])
        else:
            out.append(int(tok))
    return out

DES_RUNS = parse_table('DES_RUNS')
DES_PITS = parse_table('DES_PITS')
LV_REQ = parse_flat('LV_REQ')
LV_REC = parse_flat('LV_REC')
WW = 270.0

BUDGETS = {   # name -> (range, rise) — IDENTICAL to verify_ai.py
    'BASE': (13.3, 6.0), 'PAX': (15.5, 10.5), 'BOLT': (24.0, 6.0),
    'NOVA': (13.3, 6.0), 'GEAR': (13.3, 6.0), 'VEX': (20.5, 6.0),
}
CH_NAME = {0: 'PAX', 1: 'BOLT', 2: 'NOVA', 3: 'GEAR', 4: 'VEX'}
DISPLAY = {'BASE': 'BASE', 'PAX': 'NANDO', 'BOLT': 'LEO', 'NOVA': 'NOVA', 'GEAR': 'GEARBEARD', 'VEX': 'VEX'}
SPRING_RISE = 16.3
SPRING_RANGE = 20.0

def design_char(idx):
    if LV_REQ[idx] >= 0:
        return LV_REQ[idx]
    if LV_REC[idx] >= 0:
        return LV_REC[idx]
    return 0

# ---------------- surface graph ----------------
class Surf:
    __slots__ = ('x0', 'x1', 'h', 'link', 'crack')
    def __init__(self, x0, x1, h, link=0, crack=False):
        self.x0, self.x1, self.h, self.link, self.crack = x0, x1, h, link, crack

class B:
    """Builder: accumulates the surface graph exactly as genWide's
    authoring calls produce standable geometry (heights = cells ABOVE
    groundY; ground = 0)."""
    def __init__(self):
        self.surfs = []
        self.springs = []          # (centre x, base height)
        self.climbs = []           # (x0, x1, top h, bottom h)
        self.spans = []            # aidNear spans: (x0, x1) of PLAT/MOVING/SPRING/STAIRS/CRACK/CLIMB in dOut
        self.gates = []            # (x0, x1) hero-gate zones (aid suppression)
        self.dplats = []           # (x, w, dy) authored plats = the Java dPlats list
        self.segs = []
        self.pits = []
        self._link = 0
    # -- primitives --
    def surf(self, x0, x1, h, link=0, crack=False):
        self.surfs.append(Surf(x0, x1, h, link, crack))
        return len(self.surfs) - 1
    def plat(self, x, dy, w):
        self.surf(x, x + w, dy); self.spans.append((x, x + w))
        self.dplats.append((x, w, dy))
    def plat_abs_h(self, x, h, w):
        self.surf(x, x + w, h); self.spans.append((x, x + w))
        self.dplats.append((x, w, h))
    def tier(self, seg, frac, dy, w):
        x = self.seg_x0(seg) + frac * max(4.0, (self.seg_x1(seg) - self.seg_x0(seg)) - w)
        self.plat(x, dy, w)
    def spring(self, x, base_h):
        self.springs.append((x + 1.5, base_h)); self.spans.append((x, x + 3))
    def mover(self, x, dy, w, variant):
        if variant == 1:
            self._link += 1
            self.surf(x, x + w, dy - 6, link=self._link)
            self.surf(x, x + w, dy + 6, link=self._link)
        else:
            self.surf(x - 6, x + w + 6, dy)
        self.spans.append((x, x + w))
    def conveyor(self, seg, frac, dy, w):
        x = self.seg_x0(seg) + frac * max(4.0, (self.seg_x1(seg) - self.seg_x0(seg)) - w)
        self.surf(x, x + w, dy)   # conveyors are NOT in aidNear's type set
    def climb(self, x, h):
        self.climbs.append((x, x + 3, float(h), 0.0))
        self.surf(x, x + 3, float(h)); self.spans.append((x, x + 3))
    def solid_h(self, x, h):
        self.surf(x, x + 3, h)
    def stack(self, x, n):
        for k in range(1, n + 1):
            self.solid_h(x, 3.0 * k)
    def crack(self, x, w, h=0.0):
        self.surf(x, x + w, h, crack=True); self.spans.append((x, x + w))
    def gate(self, x0, x1):
        self.gates.append((x0, x1))
    # -- composite authoring (mirrors the d* helpers) --
    def seg_x0(self, i): return self.segs[i][0]
    def seg_x1(self, i): return self.segs[i][1]
    def pit_x0(self, i): return self.pits[i][0]
    def pit_x1(self, i): return self.pits[i][1]
    def chain(self, pit):
        ps, pe = self.pit_x0(pit), self.pit_x1(pit); pw = pe - ps
        if pw <= 9:
            self.plat(ps + 1, 4.2, int(pw) - 2)
        else:
            self.plat(ps + 0.5, 4.2, 4); self.plat(pe - 4.5, 4.2, 4)
    def ferry(self, pit):
        ps, pw = self.pit_x0(pit), self.pit_x1(pit) - self.pit_x0(pit)
        self.mover(ps + pw / 2 - 3, 3.2, 6, 0)
    def bridge(self, pit):
        ps, pw = self.pit_x0(pit), self.pit_x1(pit) - self.pit_x0(pit)
        self._link += 1
        self.surf(ps - 6, ps, 0.0, link=self._link)
        self.surf(ps - 6, ps, 3.0, link=self._link)
        self.spans.append((ps - 6, ps))
        self.plat(ps - 2, 3.4, int(pw) + 4)
    def spring_aid(self, pit):
        self.spring(self.pit_x0(pit) - 3.4, 0.0)
    def sky_route(self, seg, off):
        bx = self.seg_x0(seg) + off
        self.plat(bx, 5.5, 8)
        self.spring(bx + 2.5, 5.5)
        self.plat(bx + 8, 15.5, 10)
        self.plat(bx + 20, 15.5, 9)
    def stairs(self, x, base_h):
        # O_STAIRS: three 2-wide treads climbing +1 each (mirrors the sim's
        # ghost plats and the bridge-stair surface model)
        for i in range(3):
            self.surf(x + 2 * i, x + 2 * i + 2, base_h + i + 1)
        self.spans.append((x, x + 6))
    def steps(self, x, dy, w, n, dx, ddy):
        for i in range(n):
            self.plat(x + i * dx, dy + i * ddy, w)
    def tower(self, sx):
        self.spring(sx, 0.0)
        self.plat(sx - 1, 11.5, 8)
        self.plat(sx + 6, 16.5, 8)
        self.plat(sx + 13, 21.0, 12)
    def vault(self, sx):
        self.spring(sx, 0.0)
        self.plat(sx - 1, 11.5, 8)
        self.plat(sx + 6, 16.5, 8)
        self.plat(sx + 13, 21.0, 12)
    def aid_near(self, x0, x1):
        for (a, b) in self.spans:
            if b > x0 - 2 and a < x1 + 2:
                return True
        return False

def ground_plan(b, idx):
    runs, pits = DES_RUNS[idx], DES_PITS[idx]
    x = 0.0
    for i in range(len(runs)):
        x1 = WW if i == len(runs) - 1 else min(WW, x + runs[i])
        b.segs.append((x, x1))
        if i == len(runs) - 1 or x1 >= WW:
            break
        pw = pits[min(i, len(pits) - 1)]
        b.pits.append((x1, x1 + pw))
        x = x1 + pw
        if x >= WW - 14:
            b.segs[-1] = (b.segs[-1][0], WW)
            break
    for (x0, x1) in b.segs:
        b.surf(x0, x1, 0.0)

def author_level(b, idx):
    S = lambda i: b.seg_x0(i)
    E = lambda i: b.seg_x1(i)
    P0 = lambda i: b.pit_x0(i)
    P1 = lambda i: b.pit_x1(i)
    if idx == 0:
        # L1: chain hop, first staircase + high line, springboard, ferry
        b.tier(0, 0.45, 5.1, 10)
        b.chain(0)
        b.steps(38, 5, 8, 3, 9, 5)
        b.spring(108, 0.0); b.plat(119, 12, 13)
        b.stack(150, 2)
        b.chain(4)
        b.steps(176, 5, 8, 2, 9, 5)
        b.ferry(5)
        b.steps(208, 5, 8, 2, 9, 5)
    elif idx == 1:
        # L2: brick stairs + traverse, springboard, highway, triple climb
        b.stairs(38, 0.0); b.steps(45, 8, 8, 2, 9, 0)
        b.spring(72, 0.0); b.plat(83, 12, 13)
        b.steps(102, 5, 8, 2, 9, 5); b.plat(121, 10, 10)
        b.tier(4, 0.35, 5.1, 9)
        b.chain(4)
        b.steps(168, 5, 8, 3, 9, 5)
    elif idx == 2:
        # L3: steps over the shell field, chain, springboard, bridge, ferry
        b.steps(8, 5, 8, 2, 9, 5)
        b.tier(1, 0.4, 5.1, 9)
        b.chain(1)
        b.spring(74, 0.0); b.plat(85, 12, 13)
        b.bridge(3)
        b.steps(136, 5, 8, 2, 9, 5)
        b.ferry(5)
        b.steps(202, 5, 8, 2, 9, 5)
    elif idx == 3:
        # L4: stairs + high traverse over both course pits; arena untouched
        b.stairs(8, 0.0); b.steps(16, 8, 9, 2, 11, 5); b.plat(39, 13, 9)
        b.spring(64, 0.0); b.plat(75, 13, 13); b.plat(89, 13, 12)
        b.steps(120, 5, 8, 3, 10, 5); b.plat(150, 15, 9)
        b.tier(3, 0.18, 5.1, 9)
        a0 = S(3)   # Brambleback arena (genBosses)
        b.plat_abs_h(a0 + 51, 0.0, 10)
        b.solid_h(a0 + 48, 3); b.solid_h(a0 + 50, 3); b.solid_h(a0 + 50, 6)
        b.plat_abs_h(a0 + 59, 6.8, 7)
        b.solid_h(a0 + 86, 3); b.solid_h(a0 + 83, 3); b.solid_h(a0 + 83, 6)
        b.plat_abs_h(a0 + 68, 6.8, 7)
        b.stack(a0 + 90, 3)
    elif idx == 4:
        # L5: chain, vent-tower steps, elevator mover, ferry, springboard
        b.chain(0)
        b.steps(38, 5, 8, 2, 9, 5)
        b.mover(76, 10, 7, 1); b.plat(84, 16, 8)
        b.tier(3, 0.35, 5.1, 9)
        b.ferry(3)
        b.steps(133, 5, 8, 2, 9, 5)
        b.steps(164, 5, 8, 2, 9, 5)
        b.spring(196, 0.0); b.plat(207, 12, 13)
    elif idx == 5:
        # L6 (hover gate, plan unchanged): springboard, high line over the
        # ferry pit, the gate, then a course tower past it
        b.spring(8, 0.0); b.plat(20, 12, 10); b.plat(32, 7, 8)
        b.ferry(1)
        b.steps(68, 5, 8, 3, 10, 5); b.plat(102, 15, 12)
        b.plat(E(2) - 5, 2.0, 5)                       # the +2 launch step
        b.gate(P0(2) - 4, P1(2) + 2)
        b.tower(206); b.plat(234, 10, 8)
    elif idx == 6:
        # L7: springboard in, chain, conveyor climb, elevator, bridge
        b.spring(6, 0.0); b.plat(18, 10, 13)
        b.chain(1)
        b.conveyor(2, 0.15, 5.1, 12); b.steps(76, 10, 7, 1, 9, 5)
        b.mover(102, 10, 7, 1); b.plat(110, 16, 8)
        b.bridge(4)
        b.steps(160, 5, 8, 2, 9, 5)
        b.tier(6, 0.4, 5.1, 9)
    elif idx == 7:
        # L8: long stair traverse, springboard highway, steps; arena untouched
        b.steps(6, 5, 9, 3, 11, 5); b.plat(40, 15, 9)
        b.spring(60, 0.0); b.plat(71, 13, 13); b.plat(86, 13, 12)
        b.steps(116, 5, 9, 3, 11, 5); b.plat(149, 15, 9); b.plat(171, 8, 9)
        a0 = S(3)   # Voltclaw arena (genBosses)
        b.plat_abs_h(a0 + 49, 0.0, 12)
        b.solid_h(a0 + 48, 3); b.solid_h(a0 + 50, 3); b.solid_h(a0 + 50, 6)
        b.plat_abs_h(a0 + 59, 6.8, 7)
        b.solid_h(a0 + 86, 3); b.solid_h(a0 + 83, 3); b.solid_h(a0 + 83, 6)
        b.plat_abs_h(a0 + 68, 6.8, 7)
        b.stack(a0 + 90, 3)
    elif idx == 8:
        # L9 (climb gate, head unchanged): practice climb + high line, THE
        # WALL + roof, vault tower, chain, steps out
        b.steps(6, 5, 9, 2, 11, 5)
        b.climb(S(0) + 30, 8)
        b.climb(S(1) + 42, 15)
        b.plat_abs_h(S(1) + 42, 15.0, 32)              # the roof over the 18-pit
        b.gate(S(1) + 40, P1(1) + 2)
        b.tier(2, 0.15, 5.1, 8)
        b.chain(2)
        b.steps(190, 5, 8, 2, 9, 5)
        b.tier(4, 0.4, 5.1, 10)
    elif idx == 9:
        # L10 (Sky Circuit): ferry, steps, mover elevator, ferry, sky route
        b.ferry(0)
        b.steps(34, 5, 7, 2, 8, 5)
        b.plat(60, 5, 8); b.mover(68, 11, 6, 1); b.plat(76, 16, 9)
        b.tier(3, 0.4, 5.1, 8)
        b.ferry(3)
        b.steps(116, 5, 7, 2, 8, 5)
        b.sky_route(5, 4)
        b.chain(6)
        b.steps(196, 5, 7, 2, 8, 5)
    elif idx == 10:
        # L11: spring-aided pit, double tier, springboard, step chains
        b.spring_aid(0)
        b.tier(1, 0.25, 5.1, 8); b.tier(1, 0.6, 10.2, 8)
        b.steps(70, 5, 8, 2, 9, 5)
        b.spring(100, 0.0); b.plat(111, 12, 13)
        b.steps(133, 5, 8, 2, 9, 5)
        b.steps(164, 5, 8, 2, 9, 5)
        b.steps(196, 5, 8, 2, 9, 5)
    elif idx == 11:
        # L12 (pound gate, plan unchanged): high line in, the crack, an
        # airship traverse out; arena untouched
        b.steps(6, 5, 9, 3, 11, 5); b.plat(41, 15, 8)
        b.steps(62, 5, 9, 2, 11, 5)
        b.crack(P0(1), 14)                             # v2.3 gate fix: crack 16 -> 14 (open span 18 beats the raised jump)
        b.plat_abs_h(P0(1), -3.5, 14)                  # the lower route, exactly under the crack
        b.spring(P0(1) + 12.5, -3.5)                   # bounce out the far side
        b.gate(P0(1) - 2, P1(1) + 2)
        b.spring(146, 0.0); b.plat(157, 12, 13); b.plat(172, 17, 9); b.plat(183, 17, 8)
        a0 = S(3)   # Galehawk arena (genBossesD)
        b.solid_h(a0 + 23, 3); b.solid_h(a0 + 23, 6)   # the mast
        b.solid_h(a0 + 8, 3); b.solid_h(a0 + 10, 3); b.solid_h(a0 + 10, 6)
        b.solid_h(a0 + 46, 3); b.solid_h(a0 + 43, 3); b.solid_h(a0 + 43, 6)
        b.plat_abs_h(a0 + 13, 6.8, 7); b.plat_abs_h(a0 + 30, 6.8, 7)
        b.stack(a0 + 48, 3)
        b.spring(a0 + 61, 0.0)                         # corridor return spring
    elif idx == 12:
        # L13: chain, vent-tower steps, springboard over the saw, conveyor
        b.chain(0)
        b.steps(36, 5, 9, 2, 9, 5)
        b.spring(69, 0.0); b.plat(80, 12, 13)
        b.conveyor(3, 0.2, 5.1, 12); b.plat(108, 10, 14)
        b.steps(133, 5, 8, 2, 9, 5)
        b.steps(164, 5, 8, 2, 9, 5)
        b.ferry(5)
        b.steps(196, 5, 8, 2, 9, 5)
    elif idx == 13:
        # L14: chain, piston mover, springboard, piston mover, steps
        b.chain(0)
        b.mover(44, 8, 7, 1); b.plat(52, 14, 8)
        b.spring(68, 0.0); b.plat(79, 13, 13)
        b.mover(113, 8, 7, 1); b.plat(122, 14, 8)
        b.steps(130, 5, 8, 2, 9, 5)
        b.plat(160, 5.1, 24)
        b.steps(191, 5, 8, 2, 9, 5)
    elif idx == 14:
        # L15 (dash gate, head unchanged): tier + steps over the chain pit,
        # the gate, ferry, steps out
        b.tier(0, 0.4, 5.1, 10)
        b.steps(28, 5, 9, 2, 11, 5)
        b.chain(0)
        b.gate(P0(1) - 2, P1(1) + 2)
        b.ferry(2)
        b.steps(177, 5, 8, 2, 9, 5); b.plat(196, 10, 8)
        b.tier(4, 0.4, 5.1, 9)
    elif idx == 15:
        # L16: steps, conveyor traverse, springboard pair; arena untouched
        b.steps(6, 5, 9, 3, 11, 5); b.plat(39, 15, 9)
        b.conveyor(1, 0.2, 5.1, 12); b.steps(74, 10, 9, 2, 11, 0)
        b.spring(122, 0.0); b.plat(133, 13, 13); b.plat(148, 13, 9)
        a0 = S(3)   # Forgemaster arena (genBossesD; sky route yielded)
        b.solid_h(a0 + 6, 3); b.solid_h(a0 + 8, 3); b.solid_h(a0 + 8, 6)
        b.solid_h(a0 + 37, 3); b.solid_h(a0 + 40, 3); b.solid_h(a0 + 37, 6)
        b.plat_abs_h(a0 + 17, 6.8, 7); b.plat_abs_h(a0 + 26, 6.8, 7)
        b.stack(a0 + 43, 3)
        b.spring(a0 + 59, 0.0)
    elif idx == 16:
        # L17 (double-jump gate, head unchanged): tier + high line in, the
        # ledge, vault, chain, steps out
        b.tier(0, 0.4, 5.1, 10)
        b.steps(28, 10, 9, 2, 10, 5)
        b.plat(P0(1) + 3, 10.5, 14)                    # the double-jump ledge (v2.3: raised 9 -> 10.5)
        b.gate(P0(1) - 2, P1(1) + 2)
        b.chain(2)
        b.steps(186, 5, 8, 2, 9, 5); b.plat(205, 10, 9)
        b.plat(217, 5, 7); b.plat(232, 5.1, 13)
    elif idx == 17:
        # L18 gauntlet: ferry, steps, bridge, springboard, spring-aid, steps
        b.ferry(0); b.steps(36, 5, 8, 2, 9, 5); b.bridge(2)
        b.spring(97, 0.0); b.plat(108, 12, 13)
        b.spring_aid(4)
        b.steps(159, 5, 8, 2, 9, 5)
        b.tier(6, 0.3, 5.1, 8); b.plat(198, 10, 7)
    elif idx == 18:
        # L19: the grand staircase, chain, springboard, elevator, step chains
        b.steps(4, 5, 7, 3, 7, 5)
        b.tier(1, 0.4, 5.1, 7)
        b.chain(1)
        b.spring(64, 0.0); b.plat(75, 13, 13)
        b.mover(94, 10, 6, 1); b.plat(102, 16, 8)
        b.steps(121, 5, 7, 2, 8, 5)
        b.steps(149, 5, 7, 2, 8, 5)
        b.tier(6, 0.4, 5.1, 7)
        b.ferry(6)
        b.steps(204, 5, 7, 2, 8, 5)
    elif idx == 19:
        # L20: stair traverse + chain (low), sky route + ferry, steps +
        # bridge; the Gear Pit untouched
        b.steps(6, 5, 9, 3, 11, 5); b.plat(40, 15, 9)
        b.chain(0); b.ferry(1); b.sky_route(1, 5)
        b.steps(112, 5, 9, 2, 11, 5); b.plat(126, 17, 9)
        b.bridge(2)
        a0 = S(3)   # THE GEAR PIT
        b.solid_h(a0 + 56, 3); b.solid_h(a0 + 58, 3); b.solid_h(a0 + 58, 6)
        b.plat_abs_h(a0 + 61, 8.5, 8)
        b.solid_h(a0 + 100, 3); b.solid_h(a0 + 97, 3); b.solid_h(a0 + 97, 6)
        b.plat_abs_h(a0 + 86, 8.5, 8)
        b.mover(a0 + 77, 13.0, 6, 0)                   # the sky bridge
        b.spring(a0 + 79, 0.0)                         # centre spring
        b.crack(a0 + 74, 8, h=6.0)                     # cracked mid-deck
        b.spring(a0 + 104 + 2.5, 0.0)                  # corridor return spring
        b.stack(a0 + 104, 3)                           # the flag wall

VAULT_SX = {1: 234, 2: 234, 4: 226, 6: 222, 8: 150, 10: 226, 12: 226, 14: 130, 16: 140, 18: 232}
DOOR_LEVELS = (1, 6, 9, 13, 17)

def author_secrets(b, idx):
    if idx in VAULT_SX:
        b.vault(VAULT_SX[idx])
    if idx == 2:   # authorTubes: the W0 end's veiling plat + crack panel
        b.plat_abs_h(102, 5.1, 12)
        b.crack(101, 8)

def build_level(idx):
    b = B()
    ground_plan(b, idx)
    author_level(b, idx)
    author_secrets(b, idx)
    # auto-aid pass (genWide): remaining 8..12.5-wide pits
    for i in range(len(b.pits)):
        pw = b.pits[i][1] - b.pits[i][0]
        if pw <= 7.5 or pw > 12.5:
            continue
        gated = any(g[1] > b.pits[i][0] - 2 and g[0] < b.pits[i][1] + 2 for g in b.gates)
        if gated or b.aid_near(b.pits[i][0], b.pits[i][1]):
            continue
        aid = (idx * 3 + i) % 4
        if aid == 0: b.chain(i)
        elif aid == 1: b.ferry(i)
        elif aid == 2: b.spring_aid(i)
        else: b.bridge(i)
    return b

def build_room(idx):
    """Room 0 surfaces + reward anchors (authorRoom port). Returns
    (builder, entry_surf_idx, [(label, anchor_x, anchor_h), ...])."""
    b = B()
    floor = b.surf(0, 54, 0.0)
    b.surf(0, 54, 24.0)                                   # ceiling
    for k in range(1, 9):                                 # side walls
        b.solid_h(0, 3.0 * k); b.solid_h(51, 3.0 * k)
    rewards = []
    if idx == 1:      # L2 CLIMB VAULT
        b.plat(16, 5, 7); b.plat(24, 10, 7); b.plat(31, 15, 7); b.plat(38, 19.5, 10)
        b.spring(44, 0.0)
        rewards = [('SHARD', 28.0, 10.0), ('SPRING SOLES CHEST', 42.7, 19.5)]
    elif idx == 6:    # L7 DARK GAUNTLET
        b.plat(20, 5.5, 6); b.plat(34, 5.5, 6)
        rewards = [('SHARD', 38.0, 5.5), ('HEART TANK CHEST', 48.7, 0.0)]
    elif idx == 9:    # L10 SHELL PUZZLE
        b.plat(24, 5, 8); b.plat(36, 10, 8); b.plat(24, 15, 8)
        b.spring(46, 0.0)
        rewards = [('SHARD CHEST', 28.7, 15.0), ('COIN CHEST', 48.7, 0.0)]
    elif idx == 13:   # L14 ENEMY ARENA (wave chests spawn on the floor)
        b.plat(20, 6, 8); b.plat(34, 6, 8)
        rewards = [('ARENA REWARDS (FLOOR)', 27.0, 0.0)]
    elif idx == 17:   # L18 ENEMY ARENA (the Anchor chest spawns on the floor)
        b.plat(18, 6, 7); b.plat(30, 9, 7); b.plat(40, 6, 7)
        rewards = [('ANCHOR CHEST (FLOOR)', 27.0, 0.0)]
    return b, floor, rewards

# ---------------- graph walk ----------------
def gap(a, b):
    return max(0.0, max(a.x0 - b.x1, b.x0 - a.x1))

def anchor(surfs, px, ph, maxdrop):
    best, bestdrop = -1, 1e9
    for i, s in enumerate(surfs):
        if px < s.x0 - 0.75 or px > s.x1 + 0.75:
            continue
        drop = ph - s.h
        if drop < -0.75 or drop > maxdrop:
            continue
        if drop < bestdrop:
            best, bestdrop = i, drop
    return best

def reachable(b, start, hero):
    rng0, rise_max = BUDGETS[hero]
    n = len(b.surfs)
    # climb groups (Nova only)
    groups = []
    if hero == 'NOVA':
        for (cx0, cx1, top, bot) in b.climbs:
            g = [i for i, s in enumerate(b.surfs)
                 if s.x1 >= cx0 - 1.6 and s.x0 <= cx1 + 1.6 and bot - 0.6 <= s.h <= top + 0.6]
            if len(g) > 1:
                groups.append(g)
    # crack drop targets (Gearbeard only)
    crack_down = {}
    if hero == 'GEAR':
        for i, s in enumerate(b.surfs):
            if not s.crack:
                continue
            best = None
            for j, t in enumerate(b.surfs):
                if j == i or t.h >= s.h:
                    continue
                if t.x0 < s.x1 and s.x0 < t.x1 and (best is None or t.h > b.surfs[best].h):
                    best = j
            if best is not None:
                crack_down[i] = best
    # springs grouped by their footing surface
    spring_from = {}
    for (cx, bh) in b.springs:
        ai = anchor(b.surfs, cx, bh, 0.75)
        if ai >= 0:
            spring_from.setdefault(ai, []).append((cx, bh))
    seen = {start}
    dq = deque([start])
    while dq:
        a = dq.popleft()
        A = b.surfs[a]
        cand = []
        for j in range(n):
            if j in seen:
                continue
            B = b.surfs[j]
            rng = rng0
            if hero == 'BOLT' and A.h - B.h >= 2:
                rng = 29.0
            ok = gap(A, B) <= rng and B.h - A.h <= rise_max
            if ok and B.h < A.h - 0.01 and B.x0 >= A.x0 - 0.5 and B.x1 <= A.x1 + 0.5:
                ok = False   # B is fully shadowed under A: you cannot fall
                # through A to land on it (this is what makes a crack panel
                # over its lower route a real gate for non-Gearbeards)
            if ok and B.h < A.h - 0.01:
                # landing interception: a third surface C at or above the
                # fall's start height that fully covers B catches the fall
                # first (L12: the crack panel itself catches anyone walking
                # off the segment edge toward the lower route below it)
                for ci, C in enumerate(b.surfs):
                    if ci == a or ci == j:
                        continue
                    if B.h < C.h <= A.h and B.x0 >= C.x0 - 0.5 and B.x1 <= C.x1 + 0.5:
                        ok = False
                        break
            if ok:
                cand.append(j)
            elif A.link and B.link == A.link:
                cand.append(j)
        for g in groups:
            if a in g:
                cand.extend(x for x in g if x not in seen)
        if a in crack_down:
            cand.append(crack_down[a])
        for (cx, bh) in spring_from.get(a, []):
            for j in range(n):
                if j in seen:
                    continue
                T = b.surfs[j]
                if T.h - bh <= SPRING_RISE and gap(Surf(cx, cx, bh), T) <= SPRING_RANGE:
                    cand.append(j)
        for j in cand:
            if j not in seen:
                seen.add(j); dq.append(j)
    return seen

# ---------------- the gate ----------------
fails = []
rows = []
for idx in range(20):
    b = build_level(idx)
    start = anchor(b.surfs, 6.5, 0.0, 1.5)
    flag = anchor(b.surfs, WW - 5.5, 0.0, 1.5)
    if start < 0 or flag < 0:
        fails.append(f'L{idx+1}: START/FLAG has no footing surface in the port')
        continue
    hero = CH_NAME[design_char(idx)]
    reach = {h: reachable(b, start, h) for h in BUDGETS}
    ok = flag in reach[hero]
    also = [DISPLAY[h] for h in ('BASE', 'PAX', 'BOLT', 'NOVA', 'GEAR', 'VEX')
            if h != hero and flag in reach[h]]
    rows.append(f'L{idx+1:<3} designed {DISPLAY[hero]:<9} flag '
                f'{"CLEARABLE" if ok else "NOT REACHABLE"}'
                + (f'   (also: {", ".join(also)})' if also else ''))
    if not ok:
        fails.append(f'L{idx+1}: designed hero {hero} cannot reach the flag in the static graph')
    if idx in DOOR_LEVELS:
        door = anchor(b.surfs, 14.5, 0.0, 1.5)
        if door < 0 or door not in reach[hero]:
            fails.append(f'L{idx+1}: the seeded door is not reachable by {hero}')
            rows[-1] += '   [DOOR UNREACHABLE]'
for idx in DOOR_LEVELS:
    b, entry, rewards = build_room(idx)
    hero = CH_NAME[design_char(idx)]
    reach = reachable(b, entry, hero)
    bad = [label for (label, ax, ah) in rewards
           if anchor(b.surfs, ax, ah, 3.5) < 0 or anchor(b.surfs, ax, ah, 3.5) not in reach]
    rows.append(f'L{idx+1} ROOM  designed {DISPLAY[hero]:<9} rewards '
                f'{"ALL REACHABLE" if not bad else "STRANDED: " + ", ".join(bad)}')
    if bad:
        fails.append(f'L{idx+1} room: rewards unreachable by {hero}: {bad}')

for r in rows:
    print(' ', r)
if fails:
    print('verify_beatability: GATE FAIL — the checker or its budget port is wrong; do NOT wire the VERIFY button')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_beatability: GATE PASS — all 20 seeded levels clearable by their designed hero; '
      'all 5 seeded rooms\' rewards reachable by theirs. The in-game VERIFY button may be wired.')
