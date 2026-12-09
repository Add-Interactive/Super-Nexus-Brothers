#!/usr/bin/env python3
"""v2.3-beta18 THE SCORE — composition source for Snd.java's track tables.

Every melody here is ORIGINAL (Jeff's brief: catchy like the classics, a
theme you hum after one hearing — the references are a bar, never a
source). The score is built as one musical world around the MATA MOTIF:
a rising third-leap figure (do-mi-sol-mi in the main theme's home key)
whose rhythm and interval shape recur — reworked in the plains, arpeg-
giated in the sky, darkened in the castle, hammered in the boss theme.

This script is the composition's source of truth for AUTHORING: themes
are written as note names per bar (8 eighth-note steps per bar, 16 bars
= 128 steps per track), validated (shape, range, a chord-clash report
for the human eye), and emitted as Java int[] literals. The shipped
tables live in Snd.java; render_score.py parses THOSE back and renders
the WAV proofs, so what Jeff hears is what was verified.
"""
import sys

NAMES = ["C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]
BASE = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}

def midi(name):
    if name == "-":
        return -1
    if name[1:2] in ("#", "b"):
        pc, octv = name[:2], int(name[2:])
        v = BASE[pc[0]] + (1 if pc[1] == "#" else -1)
    else:
        pc, octv = name[:1], int(name[1:])
        v = BASE[pc]
    return 12 * (octv + 1) + v

def nname(m):
    return "-" if m < 0 else NAMES[m % 12] + str(m // 12 - 1)

# Each track: bars of lead (8 step-names each), harm as {step: name} per
# bar, bass roots per bar (MIDI, the renderer's root convention — it
# plays root-12), and the chord names for the clash report.
TRACKS = {}

TRACKS[5] = dict(  # MAIN — "the Mata Bros theme", C major
    name="MAIN THEME", chords=["C","C","F","G","C","C","F","G","Am","F","C","G","C","F","C","G"],
    bass=[48,48,41,43,48,48,41,43,45,41,48,43,48,41,48,43],
    lead=[
        ["E5","-","G5","-","C6","-","G5","-"],   # the hook: the Mata motif
        ["A5","-","G5","-","E5","-","D5","-"],
        ["C5","-","E5","-","G5","-","E5","-"],
        ["D5","-","E5","-","D5","-","-","-"],
        ["E5","-","G5","-","C6","-","G5","-"],
        ["A5","-","C6","-","E6","-","C6","-"],   # the lift begins
        ["D6","-","C6","-","A5","-","G5","-"],
        ["G5","-","E5","-","D5","-","-","-"],
        ["A5","-","C6","-","E6","-","C6","-"],   # B section soars (Am)
        ["F6","-","E6","-","C6","-","A5","-"],   # the peak: F6 over F
        ["C6","-","A5","-","G5","-","E5","-"],
        ["D5","-","G5","-","B5","-","G5","-"],   # dominant arpeggio, tension
        ["E5","-","G5","-","C6","-","G5","-"],   # the hook returns
        ["A5","-","G5","-","F5","-","E5","-"],
        ["E5","-","D5","-","C5","-","D5","-"],
        ["D5","-","-","-","B4","-","-","-"],     # ends on dominant tones -> loops
    ],
    harm=[{0:"E4",4:"G4"},{0:"G4",4:"E4"},{0:"F4",4:"A4"},{0:"G4",4:"B4"},
          {0:"E4",4:"G4"},{0:"G4",4:"E4"},{0:"A4",4:"F4"},{0:"B4",4:"G4"},
          {0:"A4",4:"C5"},{0:"A4",4:"F4"},{0:"G4",4:"E4"},{0:"G4",4:"B4"},
          {0:"E4",4:"G4"},{0:"F4",4:"A4"},{0:"E4",4:"G4"},{0:"G4",4:"D4"}],
)

TRACKS[0] = dict(  # Z1 PIXEL PLAINS — C major, the motif's home key family
    name="ZONE 1 - PIXEL PLAINS", chords=["C","G","Am","F","C","G","F","G","C","G","Am","F","F","G","C","G"],
    bass=[48,43,45,41,48,43,41,43,48,43,45,41,41,43,48,43],
    lead=[
        ["C5","-","E5","G5","-","E5","-","-"],
        ["D5","-","G5","-","A5","G5","E5","-"],
        ["A5","-","G5","E5","-","D5","-","-"],
        ["F5","-","A5","-","C6","-","A5","-"],
        ["C6","-","G5","-","E5","-","G5","-"],
        ["A5","-","G5","-","D5","-","G5","-"],
        ["F5","-","E5","-","D5","-","E5","-"],
        ["D5","-","-","-","B4","-","-","-"],
        ["E5","-","G5","-","C6","-","E6","-"],   # the family shape, mid-theme lift
        ["D6","-","C6","-","G5","-","C6","-"],
        ["A5","-","C6","-","A5","-","G5","-"],
        ["F5","-","A5","-","C6","-","A5","-"],
        ["F6","-","C6","-","A5","-","F5","-"],
        ["G5","-","E5","-","D5","-","B4","-"],
        ["C5","-","E5","-","G5","-","E5","-"],
        ["D5","-","B4","-","D5","-","-","-"],
    ],
    harm=[{0:"E4",4:"G4"},{0:"B4",4:"G4"},{0:"A4",4:"E4"},{0:"F4",4:"A4"},
          {0:"G4",4:"E4"},{0:"B4",4:"G4"},{0:"A4",4:"F4"},{0:"G4",4:"D4"},
          {0:"E4",4:"G4"},{0:"B4",4:"G4"},{0:"A4",4:"C5"},{0:"F4",4:"A4"},
          {0:"A4",4:"F4"},{0:"G4",4:"B4"},{0:"E4",4:"G4"},{0:"D4",4:"G4"}],
)

TRACKS[1] = dict(  # Z2 CIRCUIT CAVERNS — A minor, space for the echo to answer
    name="ZONE 2 - CIRCUIT CAVERNS", chords=["Am","Am","F","G","Am","Am","F","E","Am","F","G","Am","Am","F","E","Am"],
    bass=[45,45,41,43,45,45,41,40,45,41,43,45,45,41,40,45],
    lead=[
        ["A4","-","-","-","C5","-","-","-"],
        ["E5","-","-","D5","-","-","-","-"],
        ["F5","-","-","-","E5","-","-","-"],
        ["D5","-","-","-","-","-","-","-"],
        ["A4","-","-","-","C5","-","-","-"],
        ["E5","-","G5","-","E5","-","-","-"],
        ["A5","-","-","-","F5","-","-","-"],
        ["E5","-","-","Eb5","-","-","-","-"],   # Eb5 = D#5: the E-major leading pull
        ["A5","-","-","-","C6","-","-","-"],
        ["A5","-","-","-","F5","-","-","-"],
        ["G5","-","-","-","D5","-","-","-"],
        ["E5","-","-","-","-","-","-","-"],
        ["A4","-","-","C5","-","-","E5","-"],
        ["F5","-","-","E5","-","-","D5","-"],
        ["Eb5","-","-","-","E5","-","-","-"],
        ["A4","-","-","-","-","-","-","-"],
    ],
    harm=[{0:"A3"},{0:"A3"},{0:"F3"},{0:"G3"},{0:"A3"},{0:"A3"},{0:"F3"},{0:"E3"},
          {0:"A3"},{0:"F3"},{0:"G3"},{0:"A3"},{0:"A3"},{0:"F3"},{0:"E3"},{0:"A3"}],
)

TRACKS[2] = dict(  # Z3 SKY CIRCUIT — F major, the motif arpeggiated upward
    name="ZONE 3 - SKY CIRCUIT", chords=["F","C","Dm","Bb","F","C","Bb","C","F","C","Dm","Bb","Bb","C","F","C"],
    bass=[41,48,38,46,41,48,46,48,41,48,38,46,46,48,41,48],
    lead=[
        ["F5","-","A5","-","C6","-","A5","-"],
        ["G5","-","C6","-","E6","-","C6","-"],
        ["D6","-","C6","-","A5","-","F5","-"],
        ["Bb5","-","A5","-","G5","-","-","-"],
        ["F5","-","A5","-","C6","-","F6","-"],
        ["E6","-","C6","-","A5","-","C6","-"],
        ["D6","-","Bb5","-","A5","-","G5","-"],
        ["E5","-","G5","-","A5","-","-","-"],
        ["A5","-","C6","-","F6","-","C6","-"],   # the motif shape, airborne
        ["E6","-","-","C6","-","A5","-","-"],
        ["D6","-","F6","-","D6","-","C6","-"],
        ["Bb5","-","D6","-","F6","-","D6","-"],
        ["F6","-","D6","-","Bb5","-","A5","-"],
        ["G5","-","A5","-","C6","-","A5","-"],
        ["F5","-","A5","-","C6","-","A5","-"],
        ["G5","-","E5","-","G5","-","-","-"],
    ],
    harm=[{0:"F4",4:"A4"},{0:"E4",4:"G4"},{0:"F4",4:"A4"},{0:"Bb4",4:"F4"},
          {0:"F4",4:"A4"},{0:"G4",4:"E4"},{0:"Bb4",4:"F4"},{0:"E4",4:"G4"},
          {0:"A4",4:"F4"},{0:"E4",4:"G4"},{0:"F4",4:"A4"},{0:"F4",4:"Bb4"},
          {0:"Bb4",4:"F4"},{0:"G4",4:"E4"},{0:"F4",4:"A4"},{0:"G4",4:"E4"}],
)

TRACKS[3] = dict(  # Z4 GEARWORKS DEPTHS — D minor, machine pulse
    name="ZONE 4 - GEARWORKS DEPTHS", chords=["Dm","Dm","Bb","C","Dm","Dm","Bb","A","Dm","Gm","Dm","A","Dm","Bb","C","Dm"],
    bass=[38,38,34,36,38,38,34,33,38,43,38,33,38,34,36,38],
    lead=[
        ["D5","D5","-","D5","-","D5","-","-"],
        ["F5","-","D5","-","A5","-","F5","-"],
        ["D5","-","Bb4","-","D5","-","-","-"],
        ["C5","-","E5","-","G5","-","-","-"],
        ["D5","D5","-","D5","-","F5","-","-"],
        ["A5","-","G5","-","F5","-","D5","-"],
        ["Bb5","-","A5","-","F5","-","D5","-"],
        ["A5","-","-","G#5","-","-","-","-"],
        ["D6","-","A5","-","D6","-","-","-"],
        ["D6","-","Bb5","-","G5","-","-","-"],
        ["A5","-","F5","-","D5","-","F5","-"],
        ["E5","-","G#5","-","A5","-","-","-"],
        ["D5","D5","-","F5","-","A5","-","-"],
        ["Bb5","-","A5","-","G5","-","F5","-"],
        ["E5","-","G5","-","A5","-","G5","-"],
        ["D5","-","-","-","-","-","-","-"],
    ],
    harm=[{0:"A4"},{0:"A4"},{0:"F4"},{0:"G4"},{0:"A4"},{0:"A4"},{0:"F4"},{0:"E4"},
          {0:"A4"},{0:"D4"},{0:"A4"},{0:"E4"},{0:"A4"},{0:"F4"},{0:"G4"},{0:"A4"}],
)

TRACKS[4] = dict(  # Z5 STAR NEXUS CASTLE — D minor, processional; motif darkened
    name="ZONE 5 - STAR NEXUS CASTLE", chords=["Dm","Bb","Gm","A","Dm","Bb","F","A","Dm","Gm","Bb","A","Dm","Bb","A","Dm"],
    bass=[38,34,43,33,38,34,41,33,38,43,34,33,38,34,33,38],
    lead=[
        ["D5","-","-","-","F5","-","-","-"],
        ["Bb5","-","-","A5","-","-","-","-"],
        ["G5","-","-","-","D5","-","-","-"],
        ["E5","-","-","-","G#5","-","-","-"],
        ["A5","-","-","-","F5","-","-","-"],
        ["D6","-","-","C6","-","-","-","-"],
        ["C6","-","-","A5","-","-","-","-"],
        ["G#5","-","-","-","E5","-","-","-"],
        ["D5","-","F5","-","A5","-","-","-"],   # the family shape in minor, stately
        ["Bb5","-","-","G5","-","-","-","-"],
        ["D6","-","-","Bb5","-","-","A5","-"],
        ["A5","-","-","G#5","-","-","-","-"],
        ["F6","-","-","-","D6","-","-","-"],   # the castle's highest bell
        ["C6","-","-","Bb5","-","-","-","-"],
        ["A5","-","-","G#5","-","-","E5","-"],
        ["D5","-","-","-","-","-","-","-"],
    ],
    harm=[{0:"F4",4:"A4"},{0:"D4",4:"F4"},{0:"D4",4:"G4"},{0:"E4",4:"G#4"},
          {0:"A4",4:"F4"},{0:"D4",4:"F4"},{0:"F4",4:"A4"},{0:"G#4",4:"E4"},
          {0:"F4",4:"A4"},{0:"G4",4:"D4"},{0:"D4",4:"F4"},{0:"E4",4:"G#4"},
          {0:"A4",4:"F4"},{0:"F4",4:"D4"},{0:"G#4",4:"E4"},{0:"F4",4:"A4"}],
)

TRACKS[6] = dict(  # BOSS — the motif's rhythm, hammered in minor
    name="BOSS - THE TYRANT'S GEARS", chords=["Dm","Dm","Eb","Dm","Dm","Dm","Eb","A","Dm","F","Eb","Dm","Dm","Eb","A","Dm"],
    bass=[38,38,39,38,38,38,39,33,38,41,39,38,38,39,33,38],
    lead=[
        ["D5","-","D5","F5","-","D5","-","-"],
        ["D5","-","D5","A5","-","F5","-","-"],
        ["Eb5","-","G5","-","Bb5","-","G5","-"],
        ["A5","-","F5","-","D5","-","-","-"],
        ["D6","-","A5","-","D6","-","F6","-"],
        ["E6","-","D6","-","A5","-","F5","-"],
        ["Eb6","-","D6","-","Bb5","-","G5","-"],
        ["A5","-","G#5","-","E5","-","-","-"],
        ["D5","D5","-","F5","-","A5","-","-"],
        ["C6","-","A5","-","F5","-","A5","-"],
        ["Bb5","-","G5","-","Eb5","-","G5","-"],
        ["F5","-","D5","-","A5","-","-","-"],
        ["D6","-","F6","-","G6","-","F6","-"],
        ["F6","-","D6","-","Bb5","-","G5","-"],
        ["A5","-","C#6","-","E6","-","G#5","-"],
        ["D5","-","-","F5","-","-","-","-"],
    ],
    harm=[{0:"A4",4:"G#4"},{0:"A4",4:"G#4"},{0:"Bb4",4:"G4"},{0:"G#4",4:"A4"},
          {0:"A4",4:"G#4"},{0:"G#4",4:"A4"},{0:"Bb4",4:"G4"},{0:"E4",4:"G#4"},
          {0:"A4",4:"G#4"},{0:"F4",4:"A4"},{0:"Bb4",4:"G4"},{0:"G#4",4:"A4"},
          {0:"A4",4:"G#4"},{0:"Bb4",4:"G4"},{0:"G#4",4:"E4"},{0:"A4",4:"G#4"}],
)

CHORD_TONES = {  # for the clash report: pitch classes of each chord
    "C": {0, 4, 7}, "G": {7, 11, 2}, "F": {5, 9, 0}, "Am": {9, 0, 4},
    "Dm": {2, 5, 9}, "Bb": {10, 2, 5}, "A": {9, 1, 4}, "E": {4, 8, 11},
    "Eb": {3, 7, 10}, "Gm": {7, 10, 2},
}

def expand(track):
    lead, harm = [], []
    for b in range(16):
        lead += [midi(n) for n in track["lead"][b]]
        bar = [-1] * 8
        for step, n in track["harm"][b].items():
            bar[step] = midi(n)
        harm += bar
    return lead, harm

def main():
    ok = True
    for t in sorted(TRACKS):
        tr = TRACKS[t]
        lead, harm = expand(tr)
        assert len(tr["lead"]) == 16 and all(len(b) == 8 for b in tr["lead"]), tr["name"]
        assert len(lead) == 128 and len(harm) == 128 and len(tr["bass"]) == 16, tr["name"]
        for m in lead + harm:
            if m != -1 and not (36 <= m <= 96):
                print(f"RANGE FAIL track {t} note {m}"); ok = False
        # clash report: a lead note on a bar's step 0 that sits a semitone
        # from every chord tone is worth a human look (passing tones mid-bar
        # are normal chiptune practice and are not flagged).
        for b in range(16):
            n0 = lead[b * 8]
            if n0 >= 0:
                tones = CHORD_TONES[tr["chords"][b]]
                if all((n0 - tc) % 12 not in (0, 1, 11) for tc in tones) and (n0 % 12) not in tones:
                    print(f"LOOK track {t} bar {b+1}: step-0 {nname(n0)} over {tr['chords'][b]}")
        notes = sum(1 for m in lead if m >= 0)
        print(f"track {t} {tr['name']}: 128 steps, {notes} lead notes, "
              f"range {nname(min(m for m in lead if m>=0))}..{nname(max(lead))}")
    if not ok:
        sys.exit(1)
    # emit Java literals
    out = []
    for t in sorted(TRACKS):
        tr = TRACKS[t]
        lead, harm = expand(tr)
        def fmt(arr):
            rows = []
            for b in range(16):
                rows.append("            " + ",".join(str(v) for v in arr[b*8:(b+1)*8]) + ",")
            return "\n".join(rows)
        out.append(f"        {{   // {t}: {tr['name']}\n{fmt(lead)}\n        }},")
        out.append(f"        {{   // {t} harmony\n{fmt(harm)}\n        }},")
        out.append(f"        {{ {','.join(str(v) for v in tr['bass'])} }},   // {t} bass roots")
    with open("score_tables.txt", "w") as f:
        f.write("\n".join(out))
    print("\nwrote score_tables.txt")

if __name__ == "__main__":
    main()
