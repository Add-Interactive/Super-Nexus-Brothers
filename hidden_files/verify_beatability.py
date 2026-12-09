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
        self.blockers = []         # v2.3-beta15: (x0, x1, base h, top h) per solid_h — the guard's blockers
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
        self.blockers.append((x, x + 3.0, h - 3.0, h))   # v2.3-beta15: the guard's blocker record (span, base, top)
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
        b.plat_abs_h(P0(1), -3.5, 23)                  # v2.3-beta23: the lower route — under the crack AND past its end, so a plain drop off the crack lands on it
        b.spring(P0(1) + 12.5, -3.5)                   # the pound route's exit spring (unchanged)
        b.spring(P0(1) + 20.5, -3.5)                   # v2.3-beta23: the fall-in route's exit spring, at the plat's end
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
        b.plat(40, 14, 8)   # v2.3-beta26: the spring bridge — a second way to the top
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

def reachable(b, start, hero, rng_mul=1.0, rise_mul=1.0, feather=False, blockers=None):
    # v2.3-beta15: the optional parameters are the impossibility guard's
    # extensions of the Java verifyReach — gear budget multipliers
    # (Spring Soles / Drift Feather) and flight-obstruction blockers.
    # With defaults the walk is the shipped VERIFY model, unchanged.
    rng0, rise_max = BUDGETS[hero][0] * rng_mul, BUDGETS[hero][1] * rise_mul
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
                rng = 29.0 * rng_mul
            if feather and B.h < A.h - 0.01:
                rng = max(rng, rng0 * 1.25)
            ok = gap(A, B) <= rng and B.h - A.h <= rise_max
            if ok and blockers:
                clo = chi = None
                if B.x0 >= A.x1: clo, chi = A.x1, B.x0
                elif A.x0 >= B.x1: clo, chi = B.x1, A.x0
                if clo is not None and chi > clo:
                    for (bx0, bx1, btop) in blockers:
                        if bx0 < chi and bx1 > clo and btop > A.h + rise_max and btop > B.h + rise_max:
                            ok = False
                            break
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

# ---------------- v2.3-beta15: THE IMPOSSIBILITY GUARD (port) ----------------
# A faithful port of GameView's guard (guardVerdict / buildGuardGraph /
# guardAfterOp's decision rule), over LObj-style object lists. The
# refusal standard is PROOF, both ways: refuse only when the post-op
# state is IMPOSSIBLE and the pre-op state was not; UNDECIDED (a
# floating endpoint, a graph over budget, an unsettled fixed point)
# always allows. The model is VERIFY's, extended with door-room and
# tube portals, solid / gate blockers (surface splitting + flight
# obstruction) and the in-course gear fixed point.
O_PLAT, O_STAIRS, O_SLOPE, O_NEXUS, O_SOLID = 0, 1, 2, 3, 4
O_SPRING, O_MOVING, O_CONVEYOR = 5, 6, 7
O_ENEMY, O_DECOR = 12, 13
O_FLAG, O_START, O_COIN = 15, 16, 17
O_GROUND, O_CLIMB, O_CRACK = 21, 22, 23
O_DOOR, O_TUBE, O_GEAR_GATE, O_CHEST = 24, 25, 26, 28
GY = 37.0
G_SOLES, G_FEATHER = 1, 5
GV_CLEAR, GV_IMPOSSIBLE, GV_UNDECIDED = 0, 1, 2
HERO_NAME = {0: 'PAX', 1: 'BOLT', 2: 'NOVA', 3: 'GEAR', 4: 'VEX'}
GUARD_RELEVANT = {O_GROUND, O_PLAT, O_MOVING, O_CONVEYOR, O_STAIRS, O_SLOPE,
                  O_SOLID, O_NEXUS, O_CRACK, O_CLIMB, O_SPRING, O_DOOR,
                  O_TUBE, O_GEAR_GATE, O_CHEST, O_FLAG, O_START}

class Obj:
    __slots__ = ('type', 'x', 'y', 'w', 'variant', 'rng')
    def __init__(self, t, x, y, w=4.0, variant=0, rng=0.0):
        self.type, self.x, self.y, self.w, self.variant, self.rng = t, x, y, w, variant, rng

def gobj(t, x, base_h, w=4.0, variant=0, rng=0.0):
    """Fixture helper: an object whose base sits base_h above the ground line."""
    return Obj(t, x, GY - base_h, w, variant, rng)

def surfaces_from_objs(objs):
    """verifySurfaces, transcribed from GameView."""
    surfs, springs, climbs = [], [], []
    link_seq = 0
    for o in objs:
        h = GY - o.y
        if o.type == O_GROUND:
            surfs.append(Surf(o.x, o.x + o.w, 0.0))
        elif o.type in (O_PLAT, O_CONVEYOR):
            surfs.append(Surf(o.x, o.x + o.w, h))
        elif o.type == O_MOVING:
            if o.variant == 1:
                link_seq += 1
                surfs.append(Surf(o.x, o.x + o.w, h - 6, link_seq))
                surfs.append(Surf(o.x, o.x + o.w, h + 6, link_seq))
            else:
                surfs.append(Surf(o.x - 6, o.x + o.w + 6, h))
        elif o.type in (O_STAIRS, O_SLOPE):
            link_seq += 1
            surfs.append(Surf(o.x, o.x + o.w, h, link_seq))
            surfs.append(Surf(o.x, o.x + o.w, h + 3, link_seq))
        elif o.type in (O_SOLID, O_NEXUS):
            surfs.append(Surf(o.x, o.x + 3, h))
        elif o.type == O_CRACK:
            surfs.append(Surf(o.x, o.x + o.w, h, 0, True))
        elif o.type == O_CLIMB:
            top, bot = h, h - max(3, o.variant)
            climbs.append((o.x, o.x + max(2, o.w), top, bot))
            surfs.append(Surf(o.x, o.x + max(2, o.w), top))
        elif o.type == O_SPRING:
            springs.append((o.x + 1.5, h))
    return surfs, springs, climbs

def apply_blockers(surfs, blockers):
    """The guard's blocker processing: split a surface a standing hero
    would intersect, drop one fully inside the blocker, add a closed
    gate's top. blockers: (x0, x1, baseH, topH, is_gate)."""
    for (bx0, bx1, base, top, is_gate) in blockers:
        kept = []
        for s in surfs:
            if not (base < s.h + 3.0 and top > s.h):
                kept.append(s); continue
            if s.x0 >= bx0 - 0.001 and s.x1 <= bx1 + 0.001:
                continue   # inside the block: not standable
            if s.x0 < bx0 - 0.001 and s.x1 > bx1 + 0.001:
                kept.append(Surf(s.x0, bx0, s.h, s.link, s.crack))
                kept.append(Surf(bx1, s.x1, s.h, s.link, s.crack))
            else:
                kept.append(s)   # partial overlap: generous, keep whole
        surfs = kept
        if is_gate:
            surfs.append(Surf(bx0, bx1, top))
    return surfs

def obj_blockers(objs, gear):
    out = []
    for o in objs:
        bh = GY - o.y
        if o.type in (O_SOLID, O_NEXUS):
            out.append((o.x, o.x + 3.0, bh - 3.0, bh, False))
        elif o.type == O_GEAR_GATE and max(0, min(7, o.variant)) not in gear:
            out.append((o.x, o.x + max(1.0, o.w), bh, bh + 5.0, True))
    return out

class GB:
    """A reachable()-shaped bundle for the combined guard graph."""
    def __init__(self, surfs, springs, climbs):
        self.surfs, self.springs, self.climbs = surfs, springs, climbs

def guard_link(surfs, idx, lk):
    s = surfs[idx]
    if s.link == 0:
        s.link = lk; return
    surfs.append(Surf(s.x0, s.x1, s.h, lk, s.crack))

def build_guard_graph(course, rooms, gear, hero_idx):
    spaces = [course] + [(rooms[r] if rooms and r < len(rooms) else None) for r in range(4)]
    surfs, springs, climbs, combined_blockers, chest_at = [], [], [], [], []
    start_surf = flag_surf = -1
    entry = [-1] * 5
    door_ends, tube_ends = [], []
    for sp, objs in enumerate(spaces):
        if objs is None or (sp > 0 and not objs):
            continue
        ls, lspr, lcl = surfaces_from_objs(objs)
        bl = obj_blockers(objs, gear)
        ls = apply_blockers(ls, bl)
        off = sp * 100000.0
        combined_blockers.extend((b[0] + off, b[1] + off, b[3]) for b in bl)
        base = len(surfs)
        if sp == 0:
            for o in objs:
                if o.type == O_START and start_surf == -1:
                    a = anchor(ls, o.x + 1, GY - o.y, 1.5)
                    start_surf = -2 if a < 0 else base + a
                if o.type == O_FLAG and flag_surf == -1:
                    a = anchor(ls, o.x + 1, GY - o.y, 1.5)
                    flag_surf = -2 if a < 0 else base + a
        else:
            e = anchor(ls, 14, 0.0, 3.5)
            if e < 0:
                e = anchor(ls, 14, 0.0, 60.0)
            if e >= 0:
                entry[sp] = base + e
        for o in objs:
            if o.type == O_DOOR:
                a = anchor(ls, o.x + 2.5, GY - o.y, 1.5)
                if a >= 0:
                    door_ends.append((sp, max(0, min(3, o.variant)), base + a))
            elif o.type == O_TUBE and o.variant < 8:
                a = anchor(ls, o.x + 1.5, GY - o.y, 1.5)
                if a >= 0:
                    tube_ends.append((o.variant, base + a, 1 if o.rng > 0.5 else 0))
            elif o.type == O_CHEST and o.variant == 0:
                gi = int(o.rng)
                if 0 <= gi < 8:
                    a = anchor(ls, o.x + 1.7, GY - o.y, 3.5)
                    if a >= 0:
                        chest_at.append((base + a, gi))
        for s in ls:
            surfs.append(Surf(s.x0 + off, s.x1 + off, s.h, sp * 10000 + s.link if s.link else 0, s.crack))
        springs.extend((cx + off, bh) for (cx, bh) in lspr)
        climbs.extend((c0 + off, c1 + off, t, bt) for (c0, c1, t, bt) in lcl)
        if len(surfs) > 2600:
            return None
    link_seq = 900000
    for (sp, var, si) in door_ends:
        if sp == 0 and entry[var + 1] >= 0:
            link_seq += 1
            guard_link(surfs, si, link_seq); guard_link(surfs, entry[var + 1], link_seq)
    for (sp, var, si) in door_ends:
        if sp > 0:
            for (csp, cvar, csi) in door_ends:
                if csp == 0 and cvar == sp - 1:
                    link_seq += 1
                    guard_link(surfs, si, link_seq); guard_link(surfs, csi, link_seq)
    for v in range(8):
        ends = [si for (tv, si, veiled) in tube_ends if tv == v and (veiled == 0 or hero_idx == 3)]
        if len(ends) >= 2:
            link_seq += 1
            for si in ends:
                guard_link(surfs, si, link_seq)
    return GB(surfs, springs, climbs), start_surf, flag_surf, chest_at, combined_blockers

def guard_verdict(course, rooms, hero_idx):
    if not any(o.type == O_START for o in course) or not any(o.type == O_FLAG for o in course):
        return GV_IMPOSSIBLE
    gear = set()
    for _ in range(10):
        built = build_guard_graph(course, rooms, gear, hero_idx)
        if built is None:
            return GV_UNDECIDED
        g, ss, fs, chest_at, blockers = built
        if ss < 0 or fs < 0:
            return GV_UNDECIDED
        reach = reachable(g, ss, HERO_NAME[hero_idx],
                          1.06 if G_SOLES in gear else 1.0,
                          1.12 if G_SOLES in gear else 1.0,
                          G_FEATHER in gear, blockers)
        grew = False
        for (si, gi) in chest_at:
            if si in reach and gi not in gear:
                gear.add(gi); grew = True
        if fs in reach:
            return GV_CLEAR
        if not grew:
            return GV_IMPOSSIBLE
    return GV_UNDECIDED

def guard_refuses(pre, post, rooms, hero_idx, pre_rooms=None):
    """guardAfterOp's decision, ported: refuse iff the post-op state is
    PROVEN impossible and the pre-op state was not."""
    if guard_verdict(post, rooms, hero_idx) != GV_IMPOSSIBLE:
        return False
    return guard_verdict(pre, rooms if pre_rooms is None else pre_rooms, hero_idx) != GV_IMPOSSIBLE

def guard_sig(objs):
    parts = []
    for o in objs:
        if o.type not in GUARD_RELEVANT:
            continue
        parts.append((o.type, round(o.x * 16), round(o.y * 16), round(o.w * 16), o.variant, round(o.rng * 16)))
    return sorted(parts)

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

# ---- v2.3-beta15: the guard must declare NO stock course impossible ----
# The guard's blocker extensions (surface splitting + flight
# obstruction) run over every seeded graph; the designed hero must
# still reach the flag everywhere, and every room reward too.
for idx in range(20):
    b = build_level(idx)
    hero = CH_NAME[design_char(idx)]
    surfs2 = apply_blockers([Surf(s.x0, s.x1, s.h, s.link, s.crack) for s in b.surfs],
                            [(x0, x1, base, top, False) for (x0, x1, base, top) in b.blockers])
    b2 = GB(surfs2, b.springs, b.climbs)
    start = anchor(surfs2, 6.5, 0.0, 1.5)
    flag = anchor(surfs2, WW - 5.5, 0.0, 1.5)
    flight = [(x0, x1, top) for (x0, x1, base, top) in b.blockers]
    if start < 0 or flag < 0 or flag not in reachable(b2, start, hero, blockers=flight):
        fails.append(f'L{idx+1}: the guard (blocker model) declares the stock course impossible for {hero}')
        rows.append(f'L{idx+1:<3} GUARD SWEEP: BLOCKER MODEL BREAKS THE STOCK COURSE')
for idx in DOOR_LEVELS:
    b, entry, rewards = build_room(idx)
    hero = CH_NAME[design_char(idx)]
    surfs2 = apply_blockers([Surf(s.x0, s.x1, s.h, s.link, s.crack) for s in b.surfs],
                            [(x0, x1, base, top, False) for (x0, x1, base, top) in b.blockers])
    b2 = GB(surfs2, b.springs, b.climbs)
    e2 = anchor(surfs2, 14, 0.0, 3.5)
    reach = reachable(b2, e2, hero, blockers=[(x0, x1, top) for (x0, x1, base, top) in b.blockers])
    bad = [label for (label, ax, ah) in rewards
           if anchor(surfs2, ax, ah, 3.5) < 0 or anchor(surfs2, ax, ah, 3.5) not in reach]
    if bad:
        fails.append(f'L{idx+1} room: the guard (blocker model) strands rewards: {bad}')
rows.append('GUARD SWEEP: blocker model over all 20 seeded courses + 5 rooms — none declared impossible'
            if not any('GUARD' in f or 'guard' in f for f in fails) else 'GUARD SWEEP: FAILURES ABOVE')

# ---- v2.3-beta15 guard fixtures (a)-(f) ----
# The port above is only meaningful while the shipped Java carries the
# same engine — pin its presence (this is what turns the fixtures red
# on a pre-beta15 tree).
if 'int guardVerdict(' not in SRC or 'void guardAfterOp()' not in SRC or 'buildGuardGraph(' not in SRC:
    fails.append('guard: GameView.java does not carry the beta15 guard engine (guardVerdict/buildGuardGraph/guardAfterOp)')

def flat_course(extra=()):
    return [gobj(O_GROUND, 0, 0, w=120), gobj(O_START, 5, 0), gobj(O_FLAG, 110, 0)] + list(extra)

def wall(x, cols, height_blocks):
    return [gobj(O_SOLID, x + 3 * c, 3 * k) for c in range(cols) for k in range(height_blocks)]

# (a) walling off the only path with a solid block column -> refused
pre, post = flat_course(), flat_course(wall(60, 1, 6))
if not (guard_verdict(pre, None, 0) == GV_CLEAR and guard_verdict(post, None, 0) == GV_IMPOSSIBLE
        and guard_refuses(pre, post, None, 0)):
    fails.append('guard fixture (a): an 18-tall solid wall on the only path is not refused')
# (a-control) a jumpable 2-block wall must NOT be refused (proof, both ways)
post_low = flat_course(wall(60, 1, 2))
if guard_verdict(post_low, None, 0) != GV_CLEAR or guard_refuses(pre, post_low, None, 0):
    fails.append('guard fixture (a-control): a jumpable 6-tall wall was refused')
# (b) the same wall WITH a tube pair bypassing it -> allowed
post_b = flat_course(wall(60, 1, 6) + [gobj(O_TUBE, 50, 0, variant=0), gobj(O_TUBE, 70, 0, variant=0)])
if guard_verdict(post_b, None, 0) != GV_CLEAR or guard_refuses(pre, post_b, None, 0):
    fails.append('guard fixture (b): a tube pair bypassing the wall was refused')
# (c) a gap widened beyond the hero's jump -> refused; with Spring
# Soles in a reachable room chest -> allowed (gear fixed point)
pre_c = [gobj(O_GROUND, 0, 0, w=62), gobj(O_GROUND, 76, 0, w=44), gobj(O_START, 5, 0), gobj(O_FLAG, 110, 0)]
post_c = [gobj(O_GROUND, 0, 0, w=62), gobj(O_GROUND, 78, 0, w=42), gobj(O_START, 5, 0), gobj(O_FLAG, 110, 0)]
if not (guard_verdict(pre_c, None, 0) == GV_CLEAR and guard_verdict(post_c, None, 0) == GV_IMPOSSIBLE
        and guard_refuses(pre_c, post_c, None, 0)):
    fails.append('guard fixture (c): a 16-wide gap (past Nando\'s 15.5 jump) is not refused')
room_soles = [[gobj(O_GROUND, 0, 0, w=54), gobj(O_DOOR, 3, 0, variant=0),
               gobj(O_CHEST, 30, 0, variant=0, rng=G_SOLES)], None, None, None]
post_c2 = post_c + [gobj(O_DOOR, 20, 0, variant=0)]
if guard_verdict(post_c2, room_soles, 0) != GV_CLEAR or guard_refuses(pre_c, post_c2, room_soles, 0):
    fails.append('guard fixture (c-soles): Spring Soles in a reachable room chest did not legalise the 16-wide gap')
# (d) deleting the only bridge platform -> refused
pre_d = [gobj(O_GROUND, 0, 0, w=60), gobj(O_GROUND, 84, 0, w=36), gobj(O_PLAT, 60, 0, w=24),
         gobj(O_START, 5, 0), gobj(O_FLAG, 110, 0)]
post_d = [o for o in pre_d if o.type != O_PLAT]
if not (guard_verdict(pre_d, None, 0) == GV_CLEAR and guard_verdict(post_d, None, 0) == GV_IMPOSSIBLE
        and guard_refuses(pre_d, post_d, None, 0)):
    fails.append('guard fixture (d): deleting the only bridge platform is not refused')
# (e) a decor/enemy placement on the path -> allowed, and the guard
# skips the check entirely (the relevance signature is unchanged)
post_e = flat_course([gobj(O_DECOR, 60, 0), gobj(O_ENEMY, 62, 0), gobj(O_COIN, 64, 0)])
if not (guard_sig(pre) == guard_sig(post_e) and guard_verdict(post_e, None, 0) == GV_CLEAR
        and not guard_refuses(pre, post_e, None, 0)):
    fails.append('guard fixture (e): a decor/enemy/coin placement on the path was checked or refused')
# (f) an imported already-impossible course -> opens and saves without
# refusal (the guard never traps an old course; SAVE reports it)
pre_f = flat_course(wall(60, 1, 6))
post_f = flat_course(wall(60, 1, 6) + [gobj(O_PLAT, 20, 6, w=6)])
if not (guard_verdict(pre_f, None, 0) == GV_IMPOSSIBLE and not guard_refuses(pre_f, post_f, None, 0)):
    fails.append('guard fixture (f): an already-impossible course was trapped by a later edit')
rows.append('GUARD FIXTURES (a)-(f): wall refused / jumpable wall allowed / tube bypass allowed / '
            'gap refused / soles-in-room allowed / bridge deletion refused / decor skipped / '
            'already-impossible never trapped'
            if not any(f.startswith('guard fixture') for f in fails) else 'GUARD FIXTURES: FAILURES ABOVE')

for r in rows:
    print(' ', r)
if fails:
    print('verify_beatability: GATE FAIL — the checker or its budget port is wrong; do NOT wire the VERIFY button')
    for f in fails:
        print('  -', f)
    sys.exit(1)
print('verify_beatability: GATE PASS — all 20 seeded levels clearable by their designed hero; '
      'all 5 seeded rooms\' rewards reachable by theirs. The in-game VERIFY button may be wired. '
      'v2.3-beta15: the impossibility guard\'s blocker model declares no stock course impossible, '
      'and fixtures (a)-(f) hold (refusal only on proof, gear fixed point, never traps an old course).')
