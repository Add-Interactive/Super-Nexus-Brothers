#!/usr/bin/env python3
"""v2.3-beta25 check: THE BATTLE THEMES — five per-boss tracks replace
the shared beta18 boss theme. Ports Snd.renderTrack(t, -1) for the
specials path (tables parsed from the shipped source via render_score;
the MUSIC_KING env staging applied exactly as Snd.envLead/envHarm/
envBass key it — sub-boss tracks stage at 1.0 throughout), and proves:

  * the shipped tables for tracks 6-10 match score_bosses.py's intent
    note-for-note (lead, root-derived harmony, bass roots);
  * tracks 0-5 (zones + main) are byte-identical to the beta24 backup
    — beta25 retired ONLY the old shared boss row;
  * every battle loop wraps cleanly (wrap step <= the buffer's own
    p99 step) and the clamp share stays sane (<= 0.1%);
  * King Gear's staged build is real: the first two bars carry no
    lead and no bass (env gates), the full statement lands by bar 9.

Listening renders land in score_renders_bosses/ — local only.
"""
import math, os, struct, sys, wave

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_score as R
import score_bosses as SB

SR = R.SR
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "score_renders_bosses")
BAK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "Snd.java.beta24.bak")

fails = []


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ((" — " + detail) if detail and not ok else ""))
    if not ok:
        fails.append(name)


def rows_of(path, name):
    import re
    src = open(path, encoding="utf-8").read()
    m = re.search(name + r"\s*=\s*\{(.*?)\n    \};", src, re.S)
    b = re.sub(r"//[^\n]*", "", m.group(1))
    return [[int(x) for x in re.findall(r"-?\d+", r)] for r in re.findall(r"\{([^{}]+)\}", b)]


# ---------- tables: intent + regression ----------
for t in (6, 7, 8, 9, 10):
    check(f"BOSS{t}: shipped lead == score_bosses intent",
          R.LEAD[t] == SB.LEADS[t])
    check(f"BOSS{t}: shipped harmony == root-derived intent",
          R.HARM[t] == SB.harm_for(t))
    check(f"BOSS{t}: shipped bass roots == intent",
          R.BASS[t] == SB.BASS[t])

SND_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)),
                        "..", "app", "src", "com", "addinteractive", "supernexus", "Snd.java")
for name in ("T_LEAD", "T_HARM", "T_BASS"):
    now = rows_of(SND_PATH, name)
    bak = rows_of(BAK, name)
    check(f"BOSS-REG: {name} rows 0-5 (zones + main) byte-identical to beta24",
          now[:6] == bak[:6] and len(now) == 11 and len(bak) == 7)


# ---------- the render port (renderTrack at tier -1) ----------
def env_lead(t, s):
    if t == 10:   # MUSIC_KING staging (Snd.envLead)
        if s < 16: return 0.0
        if s < 32: return 0.55
        if s < 64: return 0.8
        return 1.0
    return 1.0


def env_harm(t, s):
    if t == 10:
        if s < 16: return 0.0
        if s < 32: return 0.5
        return 1.0
    return 1.0


def env_bass(t, bar):
    if t == 10:
        if bar < 2: return 0.0
        if bar < 4: return 0.5
        if bar < 8: return 0.75
        return 1.0
    return 1.0


def mf(m):
    return 440.0 * (2.0 ** ((m - 69) / 12.0))


def render_battle(t):
    LEAD, HARM, BASS = R.LEAD[t], R.HARM[t], R.BASS[t]
    steps = len(LEAD)
    bars = steps // 8
    per = int(SR * (60.0 / R.TEMPO[t] / 2.0))
    total = per * steps
    mix = [0.0] * total
    for s in range(steps):
        m = LEAD[s]
        if m < 0: continue
        lg = env_lead(t, s)
        if lg <= 0: continue
        f = mf(m)
        ln = int(per * 0.92)
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            if R.LEAD_WAVE[t] == 1:
                v = math.tanh(1.6 * (ph * 2 - 1))
            else:
                v = math.tanh(2.0 * math.sin(2 * math.pi * ph))
            env = min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / ln))
            mix[(s * per + i) % total] += v * env * R.LEAD_GAIN[t] * lg
    for s in range(steps):
        m = HARM[s]
        if m < 0: continue
        hg = env_harm(t, s)
        if hg <= 0: continue
        f = mf(m)
        ln = int(per * R.HARM_LEN[t])
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
            env = min(1, i / (SR * 0.02)) * min(1, (ln - i) / (SR * 0.05))
            mix[(s * per + i) % total] += tri * env * R.HARM_GAIN[t] * hg
    for bar in range(bars):
        bg = env_bass(t, bar)
        if bg <= 0: continue
        root = BASS[bar] - 12
        st = R.BASS_STYLE[t]
        if st == R.C["BASS_DRIVE"]:
            at, offs, blen = [0, 1, 2, 3, 4, 5, 6, 7], [0, 0, 12, 0, 0, 0, 12, 7], 0.85
        elif st == R.C["BASS_HALF"]:
            at, offs, blen = [0, 4], [0, 7], 3.6
        elif st == R.C["BASS_BOUNCE"]:
            at, offs, blen = [0, 2, 4, 6, 7], [0, 12, 0, 12, 7], 0.8
        else:
            at, offs, blen = [0, 2, 4, 6, 7], [0, 0, 0, 0, 7], 0.9
        for k in range(len(at)):
            f = mf(root + offs[k])
            s = bar * 8 + at[k]
            ln = int(per * blen)
            for i in range(ln):
                ph = (i * f / SR) % 1.0
                tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
                sq = math.tanh(2.0 * math.sin(2 * math.pi * ph))
                env = min(1, i / (SR * 0.008)) * (1 - 0.3 * (i / ln))
                mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30 * bg
    rnd = R.JavaRandom(4242 + t)
    for s in range(steps):
        kit = R.DRUM[t]
        in_bar = s % 8
        if in_bar == 0 or (kit != R.C["DRUM_SOFT"] and in_bar == 4):
            ln = int(SR * 0.09)
            ph = 0.0
            for i in range(ln):
                f = 120 - 70 * (i / ln)
                ph += f / SR
                mix[(s * per + i) % total] += math.sin(2 * math.pi * ph) * (1 - i / ln) * (0.28 if kit == R.C["DRUM_SOFT"] else 0.32)
        if kit == R.C["DRUM_FULL"] and in_bar in (2, 6):
            ln = int(SR * 0.07)
            ph = 0.0
            for i in range(ln):
                d = 1 - i / ln
                ph += 190.0 / SR
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * d * d * 0.16 + math.sin(2 * math.pi * ph) * d * 0.10
        if s % 2 == 1:
            ln = int(SR * 0.03)
            for i in range(ln):
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * (1 - i / ln) * (0.05 if kit == R.C["DRUM_SOFT"] else 0.10)
    if R.ECHO[t] > 0:
        echo = mix[:]
        dly = per * R.ECHO_STEPS[t]
        for i in range(total):
            mix[i] += echo[(i - dly + total) % total] * R.ECHO[t]
    out = []
    clamped = 0
    for v in mix:
        if v > 0.85:
            v = 0.85; clamped += 1
        elif v < -0.85:
            v = -0.85; clamped += 1
        out.append(int(v * 30000))
    return out, clamped


def p99_step(buf):
    diffs = sorted(abs(buf[i] - buf[i - 1]) for i in range(1, len(buf)))
    return diffs[int(0.99 * (len(diffs) - 1))]


os.makedirs(OUT_DIR, exist_ok=True)
NAMES = {6: "brambleback_thornback_charge", 7: "voltclaw_capacitor_panic",
         8: "galehawk_tempest_dive", 9: "forgemaster_flywheel_warden",
         10: "king_gear_the_tyrants_crown"}
for t in (6, 7, 8, 9, 10):
    buf, clamped = render_battle(t)
    share = clamped / len(buf)
    wrap = abs(buf[0] - buf[-1])
    p99 = p99_step(buf)
    peak = max(max(buf), -min(buf))
    check(f"BOSS{t}: clamp share <= 0.1%", share <= 0.001, f"{share * 100:.3f}%")
    check(f"BOSS{t}: loop wrap step <= its own p99 step", wrap <= p99, f"wrap {wrap} vs p99 {p99}")
    check(f"BOSS{t}: peak at the 0.85 clamp ceiling, never above", peak <= 25500, f"peak {peak}")
    path = os.path.join(OUT_DIR, NAMES[t] + ".wav")
    with wave.open(path, "wb") as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", v) for v in buf))
    print(f"  track {t} ({NAMES[t]}): {len(buf) / SR:.1f}s, tempo {R.TEMPO[t]}, clamp {share * 100:.3f}%, wrap {wrap} <= p99 {p99}, peak {peak} -> {path}")

# King Gear's staged build: bars 1-2 silent of lead+bass, full by bar 9
buf10, _ = render_battle(10)
per10 = int(SR * (60.0 / R.TEMPO[10] / 2.0))
bar1 = max(abs(v) for v in buf10[:per10 * 8 * 2])
bar9 = max(abs(v) for v in buf10[per10 * 8 * 8:per10 * 8 * 9])
check("BOSS10: the King's build is staged (bars 1-2 are drums alone — peak at the lone-kick level, no lead/bass/harmony — and the full statement lands by bar 9)",
      bar1 <= 11000 and bar9 >= 24000, f"bar1-2 peak {bar1}, bar 9 peak {bar9}")

print()
if fails:
    print("check_beta25_bosses: FAIL — " + ", ".join(fails))
    sys.exit(1)
print("check_beta25_bosses: PASS — five battle themes verified against intent, zones+main untouched, loops wrap clean, the King's build is staged; WAVs in score_renders_bosses/")
