#!/usr/bin/env python3
"""v2.3-beta26 ROOM AUDIT — every pickup in every door room, checked
against the SHIPPED planner graph (BrainNew.plan_* in ai_sim.py, the
port of GameView's aiPlan*): build the graph from the room's authored
contents (ai_sim.ROOMS, the mirror of authorRoom) for each hero,
BFS from the room's entry floor, and require every coin / chest /
shard / exit door to be SERVED by a reachable node — or be explicitly
waived below with a reason. Runtime-spawned rewards are checked too:
L14's arena pays two chests onto the room floor mid-fight (local
38/45, from updateRooms), and L18's room chest carries the
Second-Star Anchor at local 40 on the floor.

Run: python3 check_beta26_rooms.py   (exit 1 on any unwaived miss)
"""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ai_sim as S

GY = S.GY
HEROES = [('Nando', S.CH_PAX), ('Leo', S.CH_BOLT), ('Nova', S.CH_NOVA),
          ('Gearbeard', S.CH_GEAR), ('Vex', S.CH_VEX)]
DESIGNED = {1: 0, 6: 1, 9: 1, 13: 3, 17: 4}   # level idx -> hero id (L2/L7/L10/L14/L18)

# Explicit waivers: (level idx, kind, local x) -> reason. Anything not
# listed here and not served FAILS the audit.
WAIVERS = {}

def room_points(idx):
    """(kind, local x, y) for every authored pickup + the exit door."""
    pts = [('exit', 3.0, GY)]
    for it in S.ROOMS[idx]:
        k = it[0]
        if k == 'coin': pts.append(('coin', it[1], it[2]))
        elif k == 'chest': pts.append(('chest', it[1] + 1.7, it[2]))
        elif k == 'shard': pts.append(('shard', it[1] + 1, it[2]))
    if idx == 13:   # L14 arena runtime rewards (updateRooms): floor chests
        pts += [('chest(runtime)', 38 + 1.7, GY), ('chest(runtime)', 45 + 1.7, GY)]
    if idx == 17:   # L18's Anchor chest is authored in ROOMS already;
        pass        # (kept here as the reminder that it is floor-level)
    return pts

def audit_room(idx, hero):
    """Graph from the room strip as the planner builds it in-world:
    a stub Sim world is overkill — drive the planner's own builder
    against a synthetic brain bound to a real Sim of the level, with
    the hero placed at the room entry floor."""
    sim = S.Sim(idx, S.BrainNew, hero=hero)
    b = sim.brain
    # enter the room the way the game does (its contents only exist
    # in the world once the door is used), then stand at the entry
    door = next(d for d in sim.w.doors if not d.is_exit)
    sim.enter_room(door)
    sim.in_room = True
    sim.hx = sim.room_x0 + 12.5
    sim.hy = GY
    sim.onGround = True
    sim.standPlat = None
    b.plan_build_graph()
    start = b.plan_hero_node()
    if start < 0:
        return None, 'no hero node at the room entry'
    # BFS over the shipped edge test
    n = len(b.pNodes)
    seen = {start}
    stack = [start]
    while stack:
        a = stack.pop()
        for nb in range(n):
            if nb not in seen and b.plan_edge(a, nb) != 0:
                seen.add(nb); stack.append(nb)
    missed = []
    for (kind, lx, y) in room_points(idx):
        tx = sim.room_x0 + lx
        if not any(b.plan_serves(i, tx, y) for i in seen):
            missed.append((kind, lx, y))
    return missed, None

def main():
    bad = 0
    for idx in (1, 6, 9, 13, 17):
        for (hname, hero) in HEROES:
            missed, err = audit_room(idx, hero)
            tag = 'DESIGNED' if DESIGNED[idx] == hero else '        '
            if err:
                print(f'L{idx + 1} {tag} {hname:9s}: ERROR {err}'); bad += 1; continue
            real = [m for m in missed if (idx, m[0], m[1]) not in WAIVERS]
            waived = [m for m in missed if (idx, m[0], m[1]) in WAIVERS]
            if real:
                bad += 1
                print(f'L{idx + 1} {tag} {hname:9s}: UNSERVED {real}')
            else:
                extra = f' (waived: {[(m[0], m[1], WAIVERS[(idx, m[0], m[1])]) for m in waived]})' if waived else ''
                print(f'L{idx + 1} {tag} {hname:9s}: all pickups served{extra}')
    if bad:
        print(f'check_beta26_rooms: FAIL ({bad} room/hero audits with unserved pickups)')
        return 1
    print('check_beta26_rooms: PASS — every authored pickup in all five rooms is served by a reachable graph node for every hero')
    return 0

if __name__ == '__main__':
    sys.exit(main())
