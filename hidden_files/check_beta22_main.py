#!/usr/bin/env python3
"""v2.3-beta22 check: port the ORCHESTRATED main-theme render (track 5)
exactly as Snd.java now does it — staged envelopes, drum gates, harp,
violins, echo 0.18 — and report per-bar RMS/peak so the build-up shape
is verified numerically, not assumed. Tables are parsed from the
shipped Snd.java via render_score's parser."""
import math, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_score as R

SR = R.SR
t = 5
LEAD, HARM, BASS = R.LEAD[t], R.HARM[t], R.BASS[t]
TEMPO = R.TEMPO[t]

def env_lead(s):
    return 0.0 if s < 16 else 0.55 if s < 32 else 0.8 if s < 64 else 1.0
def env_harm(s):
    return 0.0 if s < 16 else 0.5 if s < 32 else 1.0
def env_bass(bar):
    return 0.0 if bar < 2 else 0.5 if bar < 4 else 0.75 if bar < 8 else 1.0

def add_violin(mix, total, start, ln, f, gain):
    phase = 0.0
    for i in range(ln):
        tt = i / SR
        vib = 1.0 + 0.0045 * math.sin(2 * math.pi * 5.2 * (tt - 0.25)) if tt > 0.25 else 1.0
        phase += f * vib / SR
        ph = phase - math.floor(phase)
        saw = math.tanh(1.5 * (ph * 2 - 1))
        env = min(1, tt / 0.22) * min(1, (ln - i) / (SR * 0.12))
        mix[(start + i) % total] += saw * env * gain

def render():
    steps = len(LEAD); bars = steps // 8
    per = int(SR * (60.0 / TEMPO / 2.0)); total = per * steps
    mix = [0.0] * total
    for s in range(steps):
        m = LEAD[s]
        if m < 0: continue
        f = R.mf(m); ln = int(per * 0.92)
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            v = math.tanh(2.0 * math.sin(2 * math.pi * ph))
            env = min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / ln))
            mix[(s * per + i) % total] += v * env * R.LEAD_GAIN[t] * env_lead(s)
    for s in range(steps):
        m = HARM[s]
        if m < 0: continue
        f = R.mf(m); ln = int(per * R.HARM_LEN[t])
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
            env = min(1, i / (SR * 0.02)) * min(1, (ln - i) / (SR * 0.05))
            mix[(s * per + i) % total] += tri * env * R.HARM_GAIN[t] * env_harm(s)
    for bar in range(bars):
        bg = env_bass(bar)
        if bg <= 0: continue
        root = BASS[bar] - 12
        at, offs, blen = [0, 2, 4, 6, 7], [0, 12, 0, 12, 7], 0.8  # BASS_BOUNCE
        for k in range(len(at)):
            f = R.mf(root + offs[k]); s = bar * 8 + at[k]; ln = int(per * blen)
            for i in range(ln):
                ph = (i * f / SR) % 1.0
                tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
                sq = math.tanh(2.0 * math.sin(2 * math.pi * ph))
                env = min(1, i / (SR * 0.008)) * (1 - 0.3 * (i / ln))
                mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30 * bg
    rnd = R.JavaRandom(4242 + t)
    for s in range(steps):
        in_bar = s % 8
        if (in_bar == 0 or in_bar == 4) and s >= 32:
            ln = int(SR * 0.09); ph = 0.0
            for i in range(ln):
                f = 120 - 70 * (i / ln); ph += f / SR
                mix[(s * per + i) % total] += math.sin(2 * math.pi * ph) * (1 - i / ln) * 0.32
        if in_bar in (2, 6) and s >= 64:
            ln = int(SR * 0.07); ph = 0.0
            for i in range(ln):
                d = 1 - i / ln; ph += 190.0 / SR
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * d * d * 0.16 + math.sin(2 * math.pi * ph) * d * 0.10
        if s % 2 == 1 and s >= 16:
            ln = int(SR * 0.03)
            for i in range(ln):
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * (1 - i / ln) * 0.10 * (0.6 if s < 64 else 1.0)
    # orchestra layer
    pat = [0, 1, 2, 3, 2, 3, 1, 2]
    for s in range(steps):
        bar = s // 8; root = BASS[bar]; third = 3 if bar == 8 else 4
        tones = [0, third, 7, 12]
        f = R.mf(root + 24 + tones[pat[s % 8]])
        hg = 0.20 if s < 16 else 0.17 if s < 32 else 0.14 if s < 64 else 0.11
        ln = per * 2
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            v = math.sin(2 * math.pi * ph) + 0.5 * math.sin(4 * math.pi * ph) + 0.22 * math.sin(6 * math.pi * ph)
            mix[(s * per + i) % total] += v * math.exp(-(i / SR) * 7.0) * hg
    for bar in range(1, bars):
        root = BASS[bar]; third = 3 if bar == 8 else 4
        vg = 0.055 if bar < 4 else 0.085 if bar < 8 else 0.10
        add_violin(mix, total, bar * 8 * per, per * 9, R.mf(root + 24 + third), vg)
        add_violin(mix, total, bar * 8 * per, per * 9, R.mf(root + 24 + 7), vg)
    for s in range(64, steps):
        m = LEAD[s]
        if m < 0: continue
        add_violin(mix, total, s * per, int(per * 0.92), R.mf(m), 0.075)
    if R.ECHO[t] > 0:
        echo = mix[:]; dly = per * R.ECHO_STEPS[t]
        for i in range(total):
            mix[i] += echo[(i - dly + total) % total] * R.ECHO[t]
    out, clamped = [], 0
    for v in mix:
        if v > 0.85: v = 0.85; clamped += 1
        elif v < -0.85: v = -0.85; clamped += 1
        out.append(int(v * 30000))
    return out, clamped, per

buf, clamped, per = render()
print(f"main theme beta22: {len(buf)} samples = {len(buf)/SR:.2f}s, echo={R.ECHO[t]}, clamped {clamped} ({100.0*clamped/len(buf):.3f}%)")
for bar in range(16):
    seg = buf[bar * 8 * per:(bar + 1) * 8 * per]
    rms = math.sqrt(sum(x * x for x in seg) / len(seg))
    print(f"  bar {bar+1:2d}: RMS {rms:6.0f}  peak {max(abs(x) for x in seg):5d}")
