#!/usr/bin/env python3
"""v2.3-beta2: VERTICALITY METRICS for the seeded levels.

Loads verify_beatability.py's surface port (everything above its gate
section) and reports, per level:
  ground%   — ground-run coverage of the 270-cell course
  routeH    — max height (cells above groundY) among surfaces the
              DESIGNED hero can reach (the route, not the dressing)
  hi%       — share of the designed hero's reachable surface LENGTH at
              h >= 10 (the upper half of the authored band)
  mid%      — same at h >= 5
Prints a table; exits 0 always (it is a measuring stick, not a gate).
"""
import os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(HERE, 'verify_beatability.py')).read()
head = src.split('# ---------------- the gate ----------------')[0]
ns = {'__file__': os.path.join(HERE, 'verify_beatability.py')}
exec(head, ns)
B = ns['B']; build_level = ns['build_level']; reachable = ns['reachable']
anchor = ns['anchor']; design_char = ns['design_char']; CH_NAME = ns['CH_NAME']
WW = 270.0

print(f"{'LV':<4}{'ground%':>8}{'routeH':>7}{'mid%':>6}{'hi%':>6}  designed")
tot_g = tot_r = 0.0
for idx in range(20):
    b = build_level(idx)
    ground = sum(x1 - x0 for (x0, x1) in b.segs)
    start = anchor(b.surfs, 6.5, 0.0, 1.5)
    hero = CH_NAME[design_char(idx)]
    reach = reachable(b, start, hero)
    tot_len = 0.0; mid = 0.0; hi = 0.0; rmax = 0.0
    for i in reach:
        s = b.surfs[i]
        L = s.x1 - s.x0
        tot_len += L
        if s.h >= 5: mid += L
        if s.h >= 10: hi += L
        rmax = max(rmax, s.h)
    print(f"L{idx+1:<3}{ground/WW*100:>7.0f}%{rmax:>7.1f}"
          f"{(mid/tot_len*100 if tot_len else 0):>5.0f}%{(hi/tot_len*100 if tot_len else 0):>5.0f}%  {hero}")
    tot_g += ground / WW
print(f"avg ground coverage {tot_g/20*100:.0f}%")
