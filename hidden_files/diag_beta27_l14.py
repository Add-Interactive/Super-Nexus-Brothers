#!/usr/bin/env python3
"""beta27 repro: AUTO/Nova in World 4-2's (L14) Enemy Arena room under
the phone-like jittered clock (verify_ai's w5/_b26 LCG + dt pattern).
Traces the room visit: wave state, live enemies, hero local position,
climb episodes, active goal, hearts. The beta26 expectation (Jeff's
report): she climbs the back (right) wall and never comes back out."""
import sys, os
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ai_sim as S

def jittered_l14(seed=1234567, cap=360.0, trace=True):
    st = [seed]
    def rnd():
        st[0] = (st[0] * 25214903917 + 11) & 0xFFFFFFFFFFFF
        return st[0] / float(1 << 48)
    S.BrainNew.RUN_BAN.clear(); S.BrainNew.RUN_FAILS.clear()
    sim = S.Sim(13, S.BrainNew)   # designed hero: Nova
    assert sim.hero == S.CH_NOVA, sim.hero
    t = 0.0; visit = 0.0; was_in = False
    climb_ep = 0; in_climb = False; climb_time = 0.0
    last_print = -1.0
    while t < cap:
        r = rnd()
        dt = (1/60) if r < 0.86 else ((1/45) if r < 0.93 else ((1/30) if r < 0.98 else 0.05))
        sim.step(dt); t += dt
        if sim.in_room:
            visit += dt; was_in = True
            if sim.climbing and not in_climb: climb_ep += 1; in_climb = True
            if not sim.climbing: in_climb = False
            if sim.climbing: climb_time += dt
            if trace and t - last_print >= 2.0:
                last_print = t
                lx = sim.hx - sim.room_x0
                alive = [(e.kind, round(e.x - sim.room_x0, 1), e.state) for e in sim.w.enemies
                         if sim.room_x0 <= e.x < sim.room_x0 + 54 and e.state in (0, 1, 6)]
                print(f'  t={t:6.1f} visit={visit:5.1f} wave={sim.arena_wave} alive={sim.arena_alive()} '
                      f'hero=({lx:5.1f},{sim.hy - S.GY:6.1f}) climb={sim.climbing} goal={sim.brain.goalKind} '
                      f'hearts={sim.hearts} foes={alive}')
        elif was_in:
            if trace: print(f'  t={t:6.1f} EXITED room after {visit:.1f}s (wave={sim.arena_wave})')
            was_in = False
        if sim.done: break
    print(f'RESULT: cleared={sim.cleared} wiped={sim.wiped} done={sim.done} t={t:.1f} '
          f'visitTotal={visit:.1f}s climbEpisodes={climb_ep} climbTime={climb_time:.1f}s '
          f'hearts={sim.hearts} deaths={sim.deaths} doors={sim.doorsUsed} chests={sim.chestsOpened} '
          f'wave={sim.arena_wave} goalsSeen=see trace')
    return sim, visit, climb_ep, climb_time

if __name__ == '__main__':
    jittered_l14()
