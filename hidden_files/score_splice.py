#!/usr/bin/env python3
"""v2.3-beta18: splice the composed score (score_compose.TRACKS) into
Snd.java, replacing the whole MUSIC COMPOSITION section (the old 64-step
zone tables + renderer) with the seven-track system. Run once at build
time; the result is committed Java. render_score.py independently
parses the shipped Snd.java back, so the splice is verified, not
trusted."""
import os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from score_compose import TRACKS, expand

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SND_PATH = os.path.join(ROOT, "app/src/com/addinteractive/supernexus/Snd.java")

def fmt_table(arr, per_row=8):
    rows = []
    for i in range(0, len(arr), per_row):
        rows.append("            " + ",".join(str(v) for v in arr[i:i + per_row]) + ",")
    return "\n".join(rows)

def track_block(t, arr, label):
    return ("        {   // " + label + "\n" + fmt_table(arr) + "\n        },")

def build_section():
    names = {0: "ZONE 1 - PIXEL PLAINS", 1: "ZONE 2 - CIRCUIT CAVERNS",
             2: "ZONE 3 - SKY CIRCUIT", 3: "ZONE 4 - GEARWORKS DEPTHS",
             4: "ZONE 5 - STAR NEXUS CASTLE", 5: "MAIN THEME",
             6: "BOSS - THE TYRANT'S GEARS"}
    lead_blocks, harm_blocks, bass_lines = [], [], []
    for t in range(7):
        lead, harm = expand(TRACKS[t])
        lead_blocks.append(track_block(t, lead, f"{t}: {names[t]}"))
        harm_blocks.append(track_block(t, harm, f"{t} harmony"))
        bass_lines.append("        {" + ",".join(str(v) for v in TRACKS[t]["bass"]) + "},   // " + names[t])
    section = """    // ================= MUSIC COMPOSITION =================
    // v2.3-beta18 THE SCORE — an original soundtrack composed as ONE
    // musical world (authoring source + motif map:
    // hidden_files/score_compose.py; offline renders + proofs:
    // hidden_files/render_score.py). Seven tracks: the five zone
    // themes, the MAIN THEME (track 5 — title screen + world map) and
    // the BOSS theme (track 6 — sub-bosses and King Gear alike). Every
    // track is 128 eighth-note steps (16 bars) of lead + harmony over
    // a per-bar bass root, built around one motif family: a rising
    // third-leap figure stated by the main theme, reworked in the
    // plains, arpeggiated in the sky, darkened in the castle and
    // hammered in the boss theme. Melodies are ORIGINAL — the classics
    // are a catchiness bar, never a source.
    //
    // Rendering keeps the proven architecture (render once into a
    // looping PCM buffer — streamed by the mixer since v2.3-beta20) and adds: a triangle HARMONY channel
    // (per-track ring length + gain), four bass styles (classic /
    // driving octave / half-time sustain / bounce), a FULL drum kit
    // (kick + noise-hats + a backbeat snare; SOFT for the caverns) and
    // a per-track wrap-around echo. Melodic notes render with
    // wrap-around indexing, so a note ringing past the last step lands
    // at the first: every loop is seamless by construction.
    private static final int[] T_TEMPO = {116, 100, 134, 122, 104, 126, 140};
    private static final int BASS_CLASSIC = 0, BASS_DRIVE = 1, BASS_HALF = 2, BASS_BOUNCE = 3;
    private static final int[] T_BASS_STYLE = {BASS_CLASSIC, BASS_HALF, BASS_BOUNCE, BASS_DRIVE, BASS_CLASSIC, BASS_BOUNCE, BASS_DRIVE};
    private static final int DRUM_FULL = 2, DRUM_SOFT = 3;
    private static final int[] T_DRUM = {DRUM_FULL, DRUM_SOFT, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL};
    private static final float[] T_ECHO = {0f, 0.25f, 0.12f, 0f, 0.15f, 0f, 0f};
    private static final int[] T_ECHO_STEPS = {3, 3, 2, 3, 3, 3, 3};
    private static final int[] T_LEAD_WAVE = {0, 0, 0, 0, 1, 0, 0};   // 0 soft square, 1 saw (the castle)
    private static final float[] T_LEAD_GAIN = {0.34f, 0.32f, 0.34f, 0.34f, 0.26f, 0.34f, 0.33f};
    private static final float[] T_HARM_LEN = {1.9f, 7.5f, 1.9f, 3.9f, 1.9f, 1.9f, 0.9f};   // ring length, in steps
    private static final float[] T_HARM_GAIN = {0.15f, 0.12f, 0.15f, 0.14f, 0.15f, 0.15f, 0.13f};
    private static final int[][] T_BASS = {
""" + "\n".join(bass_lines) + """
    };
    private static final int[][] T_LEAD = {
""" + "\n".join(lead_blocks) + """
    };
    private static final int[][] T_HARM = {
""" + "\n".join(harm_blocks) + """
    };

    // v2.2 (CODE_REVIEW SHOULD-4): synchronized — the snb-music-gen thread
    // and playMusic can both reach zone() for the same buffer; without the
    // guard they could double-render it concurrently. The loser now just
    // finds trackBuf[t] already filled. (The name stays zone() — the
    // render entry for every track, zones and the two specials alike.)
    private synchronized short[] zone(int t) {
        if (trackBuf[t] != null) return trackBuf[t];
        int steps = T_LEAD[t].length;
        int bars = steps / 8;
        double stepDur = 60.0 / T_TEMPO[t] / 2.0;
        int per = (int) (SR * stepDur);
        int total = per * steps;
        double[] mix = new double[total];
        // lead: soft square (saw for the castle) with a per-note envelope
        for (int s = 0; s < steps; s++) {
            int m = T_LEAD[t][s];
            if (m < 0) continue;
            double f = mf(m);
            int len = (int) (per * 0.92);
            for (int i = 0; i < len; i++) {
                double ph = (i * f / SR) % 1.0;
                double v = T_LEAD_WAVE[t] == 1
                        ? Math.tanh(1.6 * (ph * 2 - 1))
                        : Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                double env = Math.min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / (double) len));
                mix[(s * per + i) % total] += v * env * T_LEAD_GAIN[t];
            }
        }
        // harmony: triangle counterline; rings for T_HARM_LEN steps with
        // a soft release, so pads never chop at their own end
        for (int s = 0; s < steps; s++) {
            int m = T_HARM[t][s];
            if (m < 0) continue;
            double f = mf(m);
            int len = (int) (per * T_HARM_LEN[t]);
            for (int i = 0; i < len; i++) {
                double ph = (i * f / SR) % 1.0;
                double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                double env = Math.min(1, i / (SR * 0.02)) * Math.min(1, (len - i) / (SR * 0.05));
                mix[(s * per + i) % total] += tri * env * T_HARM_GAIN[t];
            }
        }
        // bass: per-bar roots in the track's style
        for (int bar = 0; bar < bars; bar++) {
            int root = T_BASS[t][bar] - 12;
            int[] at, offs;
            float bLen;
            switch (T_BASS_STYLE[t]) {
                case BASS_DRIVE:  at = new int[]{0, 1, 2, 3, 4, 5, 6, 7}; offs = new int[]{0, 0, 12, 0, 0, 0, 12, 7}; bLen = 0.85f; break;
                case BASS_HALF:   at = new int[]{0, 4}; offs = new int[]{0, 7}; bLen = 3.6f; break;
                case BASS_BOUNCE: at = new int[]{0, 2, 4, 6, 7}; offs = new int[]{0, 12, 0, 12, 7}; bLen = 0.8f; break;
                default:          at = new int[]{0, 2, 4, 6, 7}; offs = new int[]{0, 0, 0, 0, 7}; bLen = 0.9f; break;
            }
            for (int k = 0; k < at.length; k++) {
                double f = mf(root + offs[k]);
                int s = bar * 8 + at[k];
                int len = (int) (per * bLen);
                for (int i = 0; i < len; i++) {
                    double ph = (i * f / SR) % 1.0;
                    double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                    double sq = Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                    double env = Math.min(1, i / (SR * 0.008)) * (1 - 0.3 * (i / (double) len));
                    mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30;
                }
            }
        }
        // drums: kick, hats, and (FULL kits) a backbeat snare. This is
        // the ONLY consumer of rnd, in step order, so the offline port
        // in render_score.py reproduces the noise sample-for-sample.
        Random rnd = new Random(4242 + t);
        for (int s = 0; s < steps; s++) {
            int kit = T_DRUM[t];
            int inBar = s % 8;
            if (inBar == 0 || (kit != DRUM_SOFT && inBar == 4)) {
                int len = (int) (SR * 0.09);
                double ph = 0;
                for (int i = 0; i < len; i++) {
                    double f = 120 - 70 * (i / (double) len);
                    ph += f / SR;
                    mix[(s * per + i) % total] += Math.sin(2 * Math.PI * ph) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.28 : 0.32);
                }
            }
            if (kit == DRUM_FULL && (inBar == 2 || inBar == 6)) {
                int len = (int) (SR * 0.07);
                double ph = 0;
                for (int i = 0; i < len; i++) {
                    double d = 1 - i / (double) len;
                    ph += 190.0 / SR;
                    mix[(s * per + i) % total] += (rnd.nextDouble() * 2 - 1) * d * d * 0.16
                            + Math.sin(2 * Math.PI * ph) * d * 0.10;
                }
            }
            if (s % 2 == 1) {
                int len = (int) (SR * 0.03);
                for (int i = 0; i < len; i++)
                    mix[(s * per + i) % total] += (rnd.nextDouble() * 2 - 1) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.05 : 0.10);
            }
        }
        // wrap-around echo where the arrangement asks for space
        if (T_ECHO[t] > 0) {
            double[] echo = mix.clone();
            int dly = per * T_ECHO_STEPS[t];
            for (int i = 0; i < total; i++) mix[i] += echo[(i - dly + total) % total] * T_ECHO[t];
        }
        short[] out = new short[total];
        for (int i = 0; i < total; i++) {
            double v = mix[i];
            if (v > 0.85) v = 0.85; else if (v < -0.85) v = -0.85;
            out[i] = (short) (v * 30000);
        }
        trackBuf[t] = out;
        return out;
    }
"""
    return section

def main():
    src = open(SND_PATH, encoding="utf-8").read()
    marker = "    // ================= MUSIC COMPOSITION ================="
    i = src.find(marker)
    if i < 0:
        sys.exit("music section marker not found")
    tail = src.rfind("\n}")
    if tail < i:
        sys.exit("class-closing brace not found after the music section")
    new = src[:i] + build_section() + src[tail:]
    open(SND_PATH, "w", encoding="utf-8").write(new)
    print("spliced the score into Snd.java")

if __name__ == "__main__":
    main()
