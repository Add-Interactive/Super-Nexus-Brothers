#!/usr/bin/env python3
"""v2.3-beta24 check: THE CLIMB — port Snd.renderTrack()'s tier staging
exactly as the shipped Snd.java does it (tables parsed from the shipped
source via render_score's parser, TIER_* tables parsed the same way),
render every (zone, tier), and prove the build Jeff asked for:

  * per zone, RMS and attack density climb MONOTONICALLY tier 1 -> 4
    (tier 1 subtle/spacious, tier 4 the boss's doorstep);
  * every loop wraps cleanly (wrap step <= the buffer's own p99 step,
    the beta18 yardstick) and the clamp share stays sane (<= 0.1%,
    the render_score yardstick);
  * tier 3 (index 2) is the beta18 arrangement: this port at tier
    index 2 must equal render_score.render() sample for sample.

Listening renders for Jeff land in score_renders_tiers/ (zone 1 at all
four tiers + zone 5 tier 4) — local only, never pushed.
"""
import math, os, re, struct, sys, wave

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render_score as R

SR = R.SR
C = R.C
TIER_LEAD_GAIN = R.floats_of("TIER_LEAD_GAIN")
TIER_HARM_GAIN = R.floats_of("TIER_HARM_GAIN")
TIER_BASS_GAIN = R.floats_of("TIER_BASS_GAIN")


def scalar_float(name):
    return float(re.search(name + r"\s*=\s*([\d.]+)f", R.SND).group(1))


TIER_LEAD_OCT = scalar_float("TIER_LEAD_OCT")
TIER_HARM_OST = scalar_float("TIER_HARM_OST")
OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "score_renders_tiers")


def env_lead(tier, s):
    if tier == 0:
        return TIER_LEAD_GAIN[0] if s < 32 else 0.0
    if tier == 1:
        return TIER_LEAD_GAIN[1] if s < 96 else 0.0
    if tier > 1:
        return TIER_LEAD_GAIN[tier]
    return 1.0


def env_harm(tier, s):
    if tier == 0:
        return TIER_HARM_GAIN[0] if (s // 8) % 2 == 0 else 0.0
    if tier > 0:
        return TIER_HARM_GAIN[tier]
    return 1.0


def env_bass(tier, bar):
    return TIER_BASS_GAIN[tier] if tier >= 0 else 1.0


def render_tier(t, tier):
    """(samples, clamped, density) — density counts attacks that
    actually sound (gain > 0), per layer, summed for the report."""
    LEAD, HARM, BASS = R.LEAD[t], R.HARM[t], R.BASS[t]
    steps = len(LEAD)
    bars = steps // 8
    per = int(SR * (60.0 / R.TEMPO[t] / 2.0))
    total = per * steps
    mix = [0.0] * total
    dens = {"lead": 0, "oct": 0, "harm": 0, "ost": 0, "bass": 0, "drums": 0}
    # lead (+ tier 4 octave double)
    for s in range(steps):
        m = LEAD[s]
        if m < 0:
            continue
        lg = env_lead(tier, s)
        if lg <= 0:
            continue
        dens["lead"] += 1
        passes = 2 if tier == 3 else 1
        for p in range(passes):
            f = R.mf(m + (12 if p == 1 else 0))
            ln = int(per * 0.92)
            for i in range(ln):
                ph = (i * f / SR) % 1.0
                if R.LEAD_WAVE[t] == 1:
                    v = math.tanh(1.6 * (ph * 2 - 1))
                else:
                    v = math.tanh(2.0 * math.sin(2 * math.pi * ph))
                env = min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / ln))
                mix[(s * per + i) % total] += v * env * R.LEAD_GAIN[t] * lg * (TIER_LEAD_OCT if p == 1 else 1.0)
            if p == 1:
                dens["oct"] += 1
    # harmony
    for s in range(steps):
        m = HARM[s]
        if m < 0:
            continue
        hg = env_harm(tier, s)
        f = R.mf(m)
        ln = int(per * R.HARM_LEN[t])
        for i in range(ln):
            ph = (i * f / SR) % 1.0
            tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
            env = min(1, i / (SR * 0.02)) * min(1, (ln - i) / (SR * 0.05))
            mix[(s * per + i) % total] += tri * env * R.HARM_GAIN[t] * hg
        if hg > 0:
            dens["harm"] += 1
    # tier 4 harmony ostinato
    if tier == 3:
        for bar in range(bars):
            hm = -1
            for k in range(8):
                if HARM[bar * 8 + k] >= 0:
                    hm = HARM[bar * 8 + k]
                    break
            if hm < 0:
                continue
            f = R.mf(hm)
            ln = int(per * 0.45)
            for q in (0, 2, 4, 6):
                s0 = (bar * 8 + q) * per
                for i in range(ln):
                    ph = (i * f / SR) % 1.0
                    tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
                    env = min(1, i / (SR * 0.02)) * min(1, (ln - i) / (SR * 0.05))
                    mix[(s0 + i) % total] += tri * env * R.HARM_GAIN[t] * TIER_HARM_OST
                dens["ost"] += 1
    # bass
    for bar in range(bars):
        bg = env_bass(tier, bar)
        if bg <= 0:
            continue
        root = BASS[bar] - 12
        st = R.BASS_STYLE[t]
        if st == C["BASS_DRIVE"]:
            at, offs, blen = [0, 1, 2, 3, 4, 5, 6, 7], [0, 0, 12, 0, 0, 0, 12, 7], 0.85
        elif st == C["BASS_HALF"]:
            at, offs, blen = [0, 4], [0, 7], 3.6
        elif st == C["BASS_BOUNCE"]:
            at, offs, blen = [0, 2, 4, 6, 7], [0, 12, 0, 12, 7], 0.8
        else:
            at, offs, blen = [0, 2, 4, 6, 7], [0, 0, 0, 0, 7], 0.9
        for k in range(len(at)):
            f = R.mf(root + offs[k])
            s = bar * 8 + at[k]
            ln = int(per * blen)
            for i in range(ln):
                ph = (i * f / SR) % 1.0
                tri = ph * 4 - 1 if ph < 0.5 else 3 - ph * 4
                sq = math.tanh(2.0 * math.sin(2 * math.pi * ph))
                env = min(1, i / (SR * 0.008)) * (1 - 0.3 * (i / ln))
                mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30 * bg
            dens["bass"] += 1
    # drums — the only rnd consumer, in step order, as in Java
    rnd = R.JavaRandom(4242 + t)
    kit = R.DRUM[t]
    for s in range(steps):
        in_bar = s % 8
        kick_hit = (in_bar == 0) if tier == 0 else \
            (in_bar == 0 or (kit != C["DRUM_SOFT"] and in_bar == 4))
        if kick_hit:
            ln = int(SR * 0.09)
            ph = 0.0
            for i in range(ln):
                f = 120 - 70 * (i / ln)
                ph += f / SR
                mix[(s * per + i) % total] += math.sin(2 * math.pi * ph) * (1 - i / ln) * \
                    (0.28 if kit == C["DRUM_SOFT"] else 0.32) * (0.7 if tier == 0 else 1.0)
            dens["drums"] += 1
        if tier == 3 and in_bar == 7:
            ln = int(SR * 0.09)
            ph = 0.0
            for i in range(ln):
                f = 120 - 70 * (i / ln)
                ph += f / SR
                mix[(s * per + i) % total] += math.sin(2 * math.pi * ph) * (1 - i / ln) * \
                    (0.28 if kit == C["DRUM_SOFT"] else 0.32) * 0.8
            dens["drums"] += 1
        if kit == C["DRUM_FULL"] and in_bar in (2, 6) and tier not in (0, 1):
            ln = int(SR * 0.07)
            ph = 0.0
            for i in range(ln):
                d = 1 - i / ln
                ph += 190.0 / SR
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * d * d * 0.16 \
                    + math.sin(2 * math.pi * ph) * d * 0.10
            dens["drums"] += 1
        if s % 2 == 1 and tier != 0:
            ln = int(SR * 0.03)
            for i in range(ln):
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * (1 - i / ln) * \
                    (0.05 if kit == C["DRUM_SOFT"] else 0.10) * (0.6 if tier == 1 else 1.0)
            dens["drums"] += 1
        if tier == 3 and s % 2 == 0:
            ln = int(SR * 0.03)
            for i in range(ln):
                mix[(s * per + i) % total] += (rnd.next_double() * 2 - 1) * (1 - i / ln) * \
                    (0.05 if kit == C["DRUM_SOFT"] else 0.10) * 0.65
            dens["drums"] += 1
    # echo, staged by tier
    echo_g = R.ECHO[t]
    echo_steps = R.ECHO_STEPS[t]
    if tier == 0:
        echo_g = echo_g * 1.5 if echo_g > 0 else 0.15
    elif tier == 1:
        echo_g *= 1.25
    elif tier == 3:
        echo_g *= 0.8
        echo_steps = max(1, echo_steps - 1)
    if echo_g > 0:
        echo = mix[:]
        dly = per * echo_steps
        for i in range(total):
            mix[i] += echo[(i - dly + total) % total] * echo_g
    out = []
    clamped = 0
    for v in mix:
        if v > 0.85:
            v = 0.85
            clamped += 1
        elif v < -0.85:
            v = -0.85
            clamped += 1
        out.append(int(v * 30000))
    return out, clamped, dens


def metrics(buf):
    peak = max(abs(x) for x in buf)
    rms = math.sqrt(sum(x * x for x in buf) / len(buf))
    steps = [abs(buf[i + 1] - buf[i]) for i in range(len(buf) - 1)]
    wrap = abs(buf[0] - buf[-1])
    p99 = sorted(steps)[int(len(steps) * 0.99)]
    return rms, peak, wrap, p99


def write_wav(path, buf):
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes(b"".join(struct.pack("<h", x) for x in buf))


def main():
    ok = True
    print(f"TIER gains: lead {TIER_LEAD_GAIN} harm {TIER_HARM_GAIN} bass {TIER_BASS_GAIN} "
          f"oct {TIER_LEAD_OCT} ost {TIER_HARM_OST}")
    os.makedirs(OUT_DIR, exist_ok=True)
    table = {}
    for t in range(5):
        # anchor: this port at tier index 2 == the beta18 renderer, sample for sample
        base, _ = R.render(t)
        mine, _, _ = render_tier(t, 2)
        ident = (base == mine)
        print(f"\nzone {t + 1} {R.NAMES[t]}: tier-3 port == beta18 render: {ident}")
        if not ident:
            ok = False
        rows = []
        for tier in range(4):
            buf, clamped, dens = render_tier(t, tier)
            rms, peak, wrap, p99 = metrics(buf)
            dtot = sum(dens.values())
            rows.append((rms, dtot))
            table[(t, tier)] = buf
            flag = ""
            if clamped > len(buf) * 0.001:
                flag += " !! CLAMP>0.1%"
                ok = False
            if wrap > p99:
                flag += " !! WRAP>p99"
                ok = False
            print(f"  tier {tier + 1}: RMS {rms:7.0f} | peak {peak:5d} | clamp {clamped} "
                  f"({100.0 * clamped / len(buf):.3f}%) | wrap {wrap} (p99 {p99}) | "
                  f"density {dtot} (lead {dens['lead']}+oct {dens['oct']}, harm {dens['harm']}+ost {dens['ost']}, "
                  f"bass {dens['bass']}, drums {dens['drums']}){flag}")
        mono_rms = all(rows[i][0] < rows[i + 1][0] for i in range(3))
        mono_den = all(rows[i][1] < rows[i + 1][1] for i in range(3))
        print(f"  monotone build: RMS {'OK' if mono_rms else 'FAIL'} | density {'OK' if mono_den else 'FAIL'}")
        if not (mono_rms and mono_den):
            ok = False
    # listening renders: zone 1 all tiers + zone 5 tier 4
    for tier in range(4):
        p = os.path.join(OUT_DIR, f"zone1_tier{tier + 1}.wav")
        write_wav(p, table[(0, tier)])
        print("wrote", p)
    p = os.path.join(OUT_DIR, "zone5_tier4.wav")
    write_wav(p, table[(4, 3)])
    print("wrote", p)
    print("\nTIER CHECK " + ("OK — every zone climbs" if ok else "PROBLEMS FOUND"))
    sys.exit(0 if ok else 1)


if __name__ == "__main__":
    main()
