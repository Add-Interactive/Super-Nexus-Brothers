#!/usr/bin/env python3
"""v2.3-beta18: offline proof for THE SCORE.

Parses the track tables out of the SHIPPED Snd.java (never the compose
source — what Jeff hears is what gets verified), ports the Java
renderer sample-for-sample (including java.util.Random's LCG, so the
hat/snare noise matches), renders every track to a WAV under
score_renders/, and reports per track: duration, peak, RMS, how many
samples hit the renderer's clamp, and loop-boundary continuity (the
sample step across the wrap vs the track's own typical step). It also
asserts the shipped tables equal score_compose.py's intent, note for
note, and dumps every melody as note names.
"""
import math, os, re, struct, sys, wave

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from score_compose import TRACKS as INTENT, expand, nname

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SND = open(os.path.join(ROOT, "app/src/com/addinteractive/supernexus/Snd.java"), encoding="utf-8").read()
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "score_renders")
SR = 22050

# ---------- parse the shipped tables ----------
def ints_of(name):
    m = re.search(name + r"\s*=\s*\{(.*?)\n    \};", SND, re.S)
    if not m:
        m = re.search(name + r"\s*=\s*\{(.*?)\};", SND, re.S)
    body = re.sub(r"//[^\n]*", "", m.group(1))   # comments carry digits ("ZONE 1")
    return [int(x) for x in re.findall(r"-?\d+", body)]

def floats_of(name):
    m = re.search(name + r"\s*=\s*\{(.*?)\};", SND, re.S)
    toks = re.findall(r"-?\d+\.\d+f?|-?\d+f", m.group(1))   # 0.25f and 0f forms
    return [float(x.rstrip("f")) for x in toks]

def consts(names):
    out = {}
    for n in names:
        out[n] = int(re.search(n + r"\s*=\s*(\d+)", SND).group(1))
    return out

def named_ints(name, cmap):
    m = re.search(name + r"\s*=\s*\{(.*?)\};", SND, re.S)
    return [cmap[tok.strip()] for tok in m.group(1).split(",") if tok.strip()]

C = consts(["BASS_CLASSIC", "BASS_DRIVE", "BASS_HALF", "BASS_BOUNCE", "DRUM_FULL", "DRUM_SOFT"])
TEMPO = ints_of("T_TEMPO")
BASS_STYLE = named_ints("T_BASS_STYLE", C)
DRUM = named_ints("T_DRUM", C)
ECHO = floats_of("T_ECHO")
ECHO_STEPS = ints_of("T_ECHO_STEPS")
LEAD_WAVE = ints_of("T_LEAD_WAVE")
LEAD_GAIN = floats_of("T_LEAD_GAIN")
HARM_LEN = floats_of("T_HARM_LEN")
HARM_GAIN = floats_of("T_HARM_GAIN")

def chunk(name, n):
    flat = ints_of(name)
    assert len(flat) % n == 0, (name, len(flat))
    return [flat[i:i + n] for i in range(0, len(flat), n)]

BASS = chunk("T_BASS", 16)
LEAD = chunk("T_LEAD", 128)
HARM = chunk("T_HARM", 128)
NAMES = ["zone1_pixel_plains", "zone2_circuit_caverns", "zone3_sky_circuit",
         "zone4_gearworks_depths", "zone5_star_nexus_castle", "main_theme", "boss_theme"]

# ---------- java.util.Random port ----------
class JavaRandom:
    def __init__(self, seed):
        self.seed = (seed ^ 0x5DEECE66D) & ((1 << 48) - 1)
    def _next(self, bits):
        self.seed = (self.seed * 0x5DEECE66D + 0xB) & ((1 << 48) - 1)
        return self.seed >> (48 - bits)
    def next_double(self):
        return ((self._next(26) << 27) + self._next(27)) / float(1 << 53)

def mf(m):
    return 440.0 * math.pow(2.0, (m - 69) / 12.0)

def render(t):
    steps = len(LEAD[t])
    bars = steps // 8
    step_dur = 60.0 / TEMPO[t] / 2.0
    per = int(SR * step_dur)
    total = per * steps
    mix = [0.0] * total
    for s in range(steps):  # lead
        m = LEAD[t][s]
        if m < 0:
            continue
        f = mf(m)
        ln = int(per * 0.92)
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            if LEAD_WAVE[t] == 1:
                v = math.tanh(1.6 * (ph * 2 - 1))
            else:
                v = math.tanh(2.0 * math.sin(2 * math.pi * ph))
            env = min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / ln))
            mix[(s * per + i) % total] += v * env * LEAD_GAIN[t]
    for s in range(steps):  # harmony
        m = HARM[t][s]
        if m < 0:
            continue
        f = mf(m)
        ln = int(per * HARM_LEN[t])
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
            env = min(1, i / (SR * 0.02)) * min(1, (ln - i) / (SR * 0.05))
            mix[(s * per + i) % total] += tri * env * HARM_GAIN[t]
    for bar in range(bars):  # bass
        root = BASS[t][bar] - 12
        st = BASS_STYLE[t]
        if st == C["BASS_DRIVE"]:
            at, offs, blen = [0, 1, 2, 3, 4, 5, 6, 7], [0, 0, 12, 0, 0, 0, 12, 7], 0.85
        elif st == C["BASS_HALF"]:
            at, offs, blen = [0, 4], [0, 7], 3.6
        elif st == C["BASS_BOUNCE"]:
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
                mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30
    rnd = JavaRandom(4242 + t)  # drums — the only rnd consumer, in step order
    for s in range(steps):
        kit = DRUM[t]
        in_bar = s % 8
        if in_bar == 0 or (kit != C["DRUM_SOFT"] and in_bar == 4):
            ln = int(SR * 0.09)
            ph = 0.0
            for i in range(ln):
                f = 120 - 70 * (i / ln)
                ph += f / SR
                mix[(s * per + i) % total] += math.sin(2 * math.pi * ph) * (1 - i / ln) * (0.28 if kit == C["DRUM_SOFT"] else 0.32)
        if kit == C["DRUM_FULL"] and in_bar in (2, 6):
            ln = int(SR * 0.07)
            ph = 0.0
            for i in range(ln):
                d = 1 - i / ln
                ph += 190.0 / SR
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * d * d * 0.16 + math.sin(2 * math.pi * ph) * d * 0.10
        if s % 2 == 1:
            ln = int(SR * 0.03)
            for i in range(ln):
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * (1 - i / ln) * (0.05 if kit == C["DRUM_SOFT"] else 0.10)
    if ECHO[t] > 0:
        echo = mix[:]
        dly = per * ECHO_STEPS[t]
        for i in range(total):
            mix[i] += echo[(i - dly + total) % total] * ECHO[t]
    out = []
    clamped = 0
    for v in mix:
        if v > 0.85:
            v = 0.85; clamped += 1
        elif v < -0.85:
            v = -0.85; clamped += 1
        out.append(int(v * 30000))
    return out, clamped

def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    ok = True
    # 1) shipped tables == composed intent, note for note
    for t in range(7):
        lead_i, harm_i = expand(INTENT[t])
        if LEAD[t] != lead_i or HARM[t] != harm_i or BASS[t] != INTENT[t]["bass"]:
            print(f"TABLE MISMATCH track {t}"); ok = False
    print("tables match the composed intent note-for-note:", ok)
    # 2) render + measure
    for t in range(7):
        buf, clamped = render(t)
        peak = max(abs(x) for x in buf)
        rms = math.sqrt(sum(x * x for x in buf) / len(buf))
        steps = [abs(buf[i + 1] - buf[i]) for i in range(len(buf) - 1)]
        wrap = abs(buf[0] - buf[-1])
        med = sorted(steps)[len(steps) // 2]
        p99 = sorted(steps)[int(len(steps) * 0.99)]
        path = os.path.join(OUT_DIR, f"track{t}_{NAMES[t]}.wav")
        with wave.open(path, "wb") as w:
            w.setnchannels(1); w.setsampwidth(2); w.setframerate(SR)
            w.writeframes(b"".join(struct.pack("<h", x) for x in buf))
        print(f"track {t} {NAMES[t]}: {len(buf)} samples = {len(buf)/SR:.2f}s @ {TEMPO[t]} BPM | "
              f"peak {peak} ({peak/32767:.2f} FS) | RMS {rms:.0f} | clamped {clamped} ({100.0*clamped/len(buf):.3f}%) | "
              f"wrap step {wrap} LSB (median step {med}, p99 {p99})")
        if clamped > len(buf) * 0.001:
            print(f"  !! clamp rate above 0.1% on track {t}"); ok = False
        if wrap > p99:
            print(f"  !! wrap step exceeds the track's own p99 step on track {t}"); ok = False
    # 3) melody dumps
    for t in range(7):
        print(f"\n--- track {t} {NAMES[t]} melody ---")
        for b in range(16):
            print("  " + " ".join(f"{nname(m):>4}" for m in LEAD[t][b * 8:(b + 1) * 8]))
    print("\nRENDER " + ("OK" if ok else "PROBLEMS FOUND"))
    sys.exit(0 if ok else 1)

if __name__ == "__main__":
    main()
