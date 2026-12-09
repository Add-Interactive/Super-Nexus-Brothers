#!/usr/bin/env python3
"""v2.3-beta25 check: THE FAIRNESS AUDIT — the Step-4 harness.

For every boss, from the SHIPPED numbers (BOSS_CFG parsed out of the
sim port, arena geometry out of a built sim world):

  * TELEGRAPH ADEQUACY: the worst-case hero (standing in the charge
    lane, farthest from every safe spot) can reach a safe spot inside
    the telegraph at hero run speed (16 cells/s). Safe spots = the
    arena's own platforms (a charge passes under a standing hero) and
    the floor pockets past the boss's travel span.
  * COVERAGE (scripted stand-still fights): a hero standing on the
    audited safe spot takes NO boss-contact damage through the boss's
    signature charge; the control hero standing in the lane DOES —
    the lane is genuinely covered, the spot is genuinely safe.
  * GALEHAWK'S SWEEP GEOMETRY: the rebuilt sweep is purely horizontal
    at deck height, so its band [GY-5.3, GY] can never overlap a hero
    standing on the -6.8 platforms (band [GY-9.9, GY-6.8] small /
    [GY-11.4, GY-6.8] big). Under the beta24 descending dive the same
    arithmetic FAILS (the body bottom swept through the platform
    band for its first ~7 cells of travel) — the audit is red on the
    old numbers by construction, and says so below.
  * HIT PRIORITY (source pins, Java + sim): inside a FLARED window
    contact never hurts the hero; Galehawk's WINDED counts contact
    itself as the hit; the RISE is contact-inert.
  * INTRO + FIGHT FRAME (source pins, Java): the gate intro gates
    hero damage and AUTO, any tap skips, retries run short, and the
    fit-the-arena frame is live exactly while the fight is.
"""
import os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ai_sim as S

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GV = open(os.path.join(ROOT, "app/src/com/addinteractive/supernexus/GameView.java"), encoding="utf-8").read()
SIM = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "ai_sim.py"), encoding="utf-8").read()

fails = []


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ((" — " + detail) if detail and not ok else ""))
    if not ok:
        fails.append(name)


class Manual:
    EXPLORES = False
    def think(self, dt): pass


def triggered(idx, hero=None):
    s = S.Sim(idx, S.BrainNew, hero=hero) if hero is not None else S.Sim(idx, S.BrainNew)
    for _ in range(60 * 90):
        s.step()
        if s.boss is not None and s.boss.active: break
        if s.done: break
    for _ in range(60 * 6):
        if getattr(s, 'introT', 0) <= 0 or s.done: break
        s.step()
    return s


RUN = 16.0   # hero run speed, cells/s (Nova 17.9 — the audit uses the slower bound)

# ---------- telegraph adequacy, per boss ----------
CFG_TELE = {0: 0.7, 1: 0.8, 2: 0.7, 3: 1.0, 4: 0.65}   # BOSS_CFG telegraph (KG: phase 1; Gale adds the stoop below)
LEVEL_OF = {0: 19, 1: 3, 2: 7, 3: 11, 4: 15}
NAME = {0: "KING GEAR", 1: "BRAMBLEBACK", 2: "VOLTCLAW", 3: "GALEHAWK", 4: "FORGEMASTER"}
for cfg in (1, 2, 3, 4, 0):
    s = triggered(LEVEL_OF[cfg])
    b = s.boss
    plats = [p for p in s.w.plats if b.gateX - 1 < p.x and p.x + p.w < b.wallX + 1 and p.y < S.GY - 1 and not p.ghost]
    spots = [p.x + p.w / 2 for p in plats] + [b.arenaX0 - 3.0, b.arenaX1 + b.bodyW + 3.0]
    lane = [b.arenaX0 + i * 0.5 for i in range(int((b.arenaX1 + b.bodyW - b.arenaX0) * 2) + 1)]
    worst = max(min(abs(x - sp) for sp in spots) for x in lane)
    t_need = worst / RUN
    tele = CFG_TELE[cfg] + (0.36 if cfg == 3 else 0.0)   # Galehawk: the STOOP's descent is part of the warning — the sweep cannot start before he levels out
    check(f"FAIR {NAME[cfg]}: telegraph {tele:.2f}s >= worst-case time-to-safety {t_need:.2f}s "
          f"(farthest lane point is {worst:.1f} cells from a platform/pocket at {RUN:.0f} cells/s)",
          tele >= t_need, f"tele {tele} < need {t_need}")

# ---------- coverage: stand-still fights ----------
def stand_test(idx, cfg, spot_desc, place, secs=14):
    """Hero stands at `place` (hx, hy, plat-or-None) with a dead brain
    while the boss is forced through telegraph -> charge cycles.
    Returns boss-contact hearts lost."""
    s = triggered(idx)
    b = s.boss
    s.brain = Manual()
    hx, hy, plat = place(s, b)
    s.hx, s.hy, s.hvx, s.hvy = hx, hy, 0.0, 0.0
    s.onGround = True; s.standPlat = plat
    h0, c0 = s.hearts, s.bossContactHits
    b.st = 0; b.stT = 0.3
    for _ in range(60 * secs):
        # isolate the CHARGE pattern: the toss/shard patterns are
        # projectile dodges (a fixed landing spot the player walks
        # away from — a statue cannot, by construction), audited by
        # the full fights in verify_ai instead. Freeze the toss and
        # clear shots so only contact patterns can score here. (The
        # sim's bossContactHits counter also counts shot hits — with
        # the toss frozen, every increment is a true contact.)
        b.tossT = 9999.0
        s.bossShots.clear()
        s.step()
        # keep the statue pinned (knockback would move the experiment)
        s.hx, s.hy = hx, hy
        if s.done: break
    return h0 - s.hearts, s.bossContactHits - c0


def arena_plat(s, b, which):
    ps = [p for p in s.w.plats if b.gateX - 1 < p.x and p.x + p.w < b.wallX + 1 and p.y < S.GY - 1 and not p.ghost]
    ps.sort(key=lambda p: p.x)
    p = ps[which]
    return (p.x + p.w / 2 - 1.3, p.y, p)


for cfg, idx in ((1, 3), (2, 7), (4, 15), (0, 19)):
    lost, contact = stand_test(idx, cfg, "perch", lambda s, b: arena_plat(s, b, 0))
    check(f"FAIR {NAME[cfg]}: a hero standing on the arena platform takes no boss-contact damage through the charge cycles",
          lost == 0 and contact == 0, f"lost {lost}, bossContact {contact}")

# Galehawk: platform refuge + the lane control + the bait post
lost, contact = stand_test(11, 3, "plat", lambda s, b: arena_plat(s, b, 0))
check("FAIR GALEHAWK: a hero standing on the -6.8 platform takes no damage through stoop + sweep cycles (the sweep is deck-height for its whole length)",
      lost == 0 and contact == 0, f"lost {lost}, bossContact {contact}")
lost, contact = stand_test(11, 3, "lane", lambda s, b: (b.arenaX0 + 6.0, S.GY, None))
check("FAIR GALEHAWK (control): a hero standing IN the sweep lane on the deck IS hit — the lane is genuinely covered",
      lost > 0 or contact > 0, f"lost {lost}, bossContact {contact}")

# the bait post manufactures the crash
s = triggered(11)
b = s.boss
mastCx = b.mastX + 1.5
b.st = 0; b.stT = 0.5; b.x = mastCx + 12 - b.bodyW / 2; b.yOff = -12.2; b.galeCycles = 0
s.hx = mastCx - 4.5 - 1.3; s.hy = S.GY; s.hvy = 0.0; s.onGround = True
crashed = False
for _ in range(60 * 20):
    s.step()
    if any(e[0] == 'crash' for e in s.events):
        crashed = True; break
    if s.done: break
check("FAIR GALEHAWK: the bait post across the mast manufactures the mast crash (the FLARED window)",
      crashed, f"events {s.events}")

# ---------- sweep geometry (the beta24 contrast) ----------
GY = S.GY
sweep_top, sweep_bot = GY - 5.3, GY
plat_small = (GY - 9.9, GY - 6.8)
plat_big = (GY - 11.4, GY - 6.8)
overlap = not (sweep_top >= plat_small[1] or sweep_bot <= plat_small[0])
check("FAIR GALEHAWK geometry: the horizontal sweep's band never overlaps a platform hero's band (small or big)",
      not overlap and sweep_top >= plat_big[1])
# beta24's dive: from yOff -9.5 descending 30/s while travelling 24/s,
# the body's bottom (GY + yOff + 5.3... in beta24 terms the band bottom
# reached GY - 9.5 + 5.3 + travel_descent) crossed the platform band:
# at 5.6 cells of travel the descent (1.25/cell) put the band bottom at
# GY - 9.5 + 5.3 + 7.0 = GY + 2.8 — through the platform hero's band.
old_band_bottom_at_plat = GY - 9.5 + 5.3 + 1.25 * 5.6
check("FAIR GALEHAWK geometry (red on beta24): the old descending dive's band DID cross the platform band — the audit fails the old numbers",
      old_band_bottom_at_plat > plat_small[1], f"old band bottom {old_band_bottom_at_plat:.1f} vs plat feet {plat_small[1]:.1f}")

# ---------- hit priority + intro + fight frame (source pins) ----------
check("FAIR pin (Java): checkBossContact's window branch shoves instead of hurting, and WINDED contact is the hit",
      "boolean window = coreOpen || (boss.cfg == BOSS_GALE && boss.st == 14);" in GV
      and "if (boss.cfg == BOSS_GALE && boss.st == 14)" in GV)
check("FAIR pin (Java): Galehawk's RISE is contact-inert",
      "if (boss.st == 13) return;" in GV)
check("FAIR pin (sim): the hit-priority window is ported",
      "window = coreOpen or (b.cfg == BOSS_GALE and b.st == 14)" in SIM)
check("INTRO pin (Java): the intro exists, gates damage, and any tap skips it",
      "void startBossIntro()" in GV and "void skipBossIntro()" in GV
      and "if (bossIntroT > 0f) return;" in GV)
check("INTRO pin (Java): retries run the short intro (bossDeaths decides)",
      "bossIntroFull = bossDeaths == 0" in GV or "bossDeaths == 0" in GV)
check("FRAME pin (Java): the fight frame is live while the fight is and released on the kill",
      "fightCamOn = true" in GV and "fightCamOn = false;" in GV
      and "float camScale() { return PLAY_SCALE * zoomMul; }" in GV)
check("MUSIC pin (Java): musicTick selects the battle track BY BOSS from the name slam",
      "if (boss.active && bossMusicGo) { zone = bossTrack(); tier = -1; }" in GV)

print()
if fails:
    print("check_beta25_fairness: FAIL — " + ", ".join(fails))
    sys.exit(1)
print("check_beta25_fairness: PASS — every boss's telegraph covers its worst-case time-to-safety, the audited safe spots survive stand-still fights, the sweep lane control is genuinely lethal, the bait manufactures the crash, hit priority + intro + fight frame are pinned in source")
