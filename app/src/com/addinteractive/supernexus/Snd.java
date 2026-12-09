package com.addinteractive.supernexus;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** v0.7 SOUND — everything is synthesized PCM in code (the Nexus Gearworks
 *  pattern): no audio files, no assets. Two halves:
 *
 *  MUSIC — a chiptune sequencer playing THE SCORE (v2.3-beta18): seven
 *  ORIGINAL 128-step (16-bar) compositions — five zone themes, a main
 *  theme for the title + map, and a boss theme — composed as note tables
 *  below (lead + harmony + styled bass + drums), rendered once into
 *  looping PCM buffers and played through a MODE_STATIC AudioTrack with
 *  loop points. Buffers are generated in a background thread at start()
 *  so switching tracks never hitches.
 *
 *  SFX — short synthesized blips precomputed at construction (sweeps, arp
 *  jingles, noise thumps), mixed by a small streaming thread into one
 *  MODE_STREAM AudioTrack, so any number can overlap.
 *
 *  Lifecycle is owned by GameView: start() on host resume, stop() on host
 *  pause. Every call is guarded — if audio is unavailable the game just
 *  stays silent, never crashes. */
public class Snd {
    static final int SR = 22050;

    /** v2.3-beta18: music track ids — 0..4 are the zone themes;
     *  playMusic() also takes these two specials. */
    public static final int MUSIC_MAIN = 5, MUSIC_BOSS = 6;
    static final int NTRACKS = 7;

    // ---- SFX ids ----
    public static final int JUMP = 0, COIN = 1, STOMP = 2, KICK = 3, BUMP = 4,
            SPRING = 5, POWER = 6, HEART = 7, HURT = 8, PIT = 9, FANFARE = 10,
            TAP = 11, PAUSE = 12, WHOOSH = 13;   // v1.6: the warp-tube ride (§5.1)
    /** Shell-kill combo blips: KILL0 + 0..5, pitch rises with the chain. */
    public static final int KILL0 = 20;
    private static final int NSFX = 32;

    private final short[][] sfxBuf = new short[NSFX][];
    private final short[][] trackBuf = new short[NTRACKS][];
    private final Object musicLock = new Object();
    private AudioTrack musicTrack;
    private int musicZone = -1;
    private volatile float musicVol = 0.7f, sfxVol = 0.8f;
    private volatile boolean running = false;

    // ---- SFX mixer ----
    private static class Voice { short[] d; int pos; float gain; }
    private final List<Voice> voices = new ArrayList<>();
    private AudioTrack sfxTrack;
    private Thread mixThread;

    public Snd() {
        buildSfx();
    }

    boolean running() { return running; }

    // v2.3-beta15: the last start() failure, kept for the Settings
    // "SOUND:" line — a dead audio engine must be diagnosable from one
    // screenshot, not swallowed silently (that was Jeff's silent phone).
    private volatile String failReason = null;
    String failReason() { return failReason; }

    void setMusicVol(float v) {
        musicVol = Math.max(0f, Math.min(1f, v));
        AudioTrack t = musicTrack;
        if (t != null) try { t.setVolume(musicVol); } catch (Exception ignored) {}
    }

    void setSfxVol(float v) { sfxVol = Math.max(0f, Math.min(1f, v)); }

    synchronized void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(SR, AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);
            sfxTrack = new AudioTrack(AudioManager.STREAM_MUSIC, SR,
                    AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(min, SR / 2), AudioTrack.MODE_STREAM);
            if (sfxTrack.getState() != AudioTrack.STATE_INITIALIZED)
                throw new IllegalStateException("SFX track not initialized");
            sfxTrack.play();
            running = true;
            failReason = null;
            mixThread = new Thread(this::mixLoop, "snb-sfx");
            mixThread.setPriority(Thread.MIN_PRIORITY + 1);
            mixThread.start();
            // pre-render the score off the UI thread — the main theme
            // first: the title screen is already asking for it
            Thread gen = new Thread(() -> {
                int[] order = {MUSIC_MAIN, 0, 1, 2, 3, 4, MUSIC_BOSS};
                for (int t : order) zone(t);
            }, "snb-music-gen");
            gen.setPriority(Thread.MIN_PRIORITY);
            gen.start();
        } catch (Exception e) {
            // v2.3-beta15: record + log the failure (Settings shows it),
            // drop any half-built track, and stay not-running — the host
            // retries start() on every resume until the engine is up.
            failReason = e.getClass().getSimpleName()
                    + (e.getMessage() != null ? ": " + e.getMessage() : "");
            android.util.Log.e("SNB-Snd", "audio start failed: " + failReason, e);
            if (sfxTrack != null) { try { sfxTrack.release(); } catch (Exception ignored) {} sfxTrack = null; }
            running = false;
        }
    }

    synchronized void stop() {
        running = false;
        if (mixThread != null) {
            try { mixThread.join(120); } catch (Exception ignored) {}
            mixThread = null;
        }
        if (sfxTrack != null) {
            try { sfxTrack.stop(); } catch (Exception ignored) {}
            sfxTrack.release(); sfxTrack = null;
        }
        stopMusicLocked();
    }

    private void stopMusicLocked() {
        if (musicTrack != null) {
            try { musicTrack.stop(); } catch (Exception ignored) {}
            musicTrack.release(); musicTrack = null;
        }
        musicZone = -1;
    }

    /** Play track z's loop (0..4 zone themes, MUSIC_MAIN, MUSIC_BOSS).
     *  No-op if already playing it. */
    void playMusic(int z) {
        if (!running || z < 0 || z >= NTRACKS) return;
        synchronized (musicLock) {
            if (z == musicZone && musicTrack != null) return;
            short[] buf = zone(z);
            if (buf == null) return;
            try {
                AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, SR,
                        AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                        buf.length * 2, AudioTrack.MODE_STATIC);
                t.write(buf, 0, buf.length);
                t.setLoopPoints(0, buf.length, -1);
                t.setVolume(musicVol);
                t.play();
                AudioTrack old = musicTrack;
                musicTrack = t; musicZone = z;
                if (old != null) { try { old.stop(); } catch (Exception ignored) {} old.release(); }
            } catch (Exception ignored) {}
        }
    }

    void play(int id) {
        if (!running || id < 0 || id >= NSFX) return;
        short[] d = sfxBuf[id];
        if (d == null) return;
        synchronized (voices) {
            if (voices.size() > 10) voices.remove(0);   // cap pile-ups (shell chains)
            Voice v = new Voice(); v.d = d; v.pos = 0; v.gain = sfxVol;
            voices.add(v);
        }
    }

    private void mixLoop() {
        short[] chunk = new short[1024];
        int[] mix = new int[1024];
        while (running) {
            for (int i = 0; i < mix.length; i++) mix[i] = 0;
            synchronized (voices) {
                for (int vi = voices.size() - 1; vi >= 0; vi--) {
                    Voice v = voices.get(vi);
                    int n = Math.min(chunk.length, v.d.length - v.pos);
                    for (int i = 0; i < n; i++) mix[i] += (int) (v.d[v.pos + i] * v.gain);
                    v.pos += n;
                    if (v.pos >= v.d.length) voices.remove(vi);
                }
            }
            for (int i = 0; i < chunk.length; i++) {
                int s = mix[i];
                if (s > 30000) s = 30000; else if (s < -30000) s = -30000;
                chunk[i] = (short) s;
            }
            if (sfxTrack != null) {
                try { sfxTrack.write(chunk, 0, chunk.length); }
                catch (Exception e) { return; }
            }
        }
    }

    // ================= SFX SYNTHESIS =================
    private static double mf(int midi) { return 440.0 * Math.pow(2.0, (midi - 69) / 12.0); }

    /** One swept tone. wave: 0 square(soft), 1 sine, 2 triangle, 3 saw(soft). */
    private static short[] tone(double f0, double f1, double dur, int wave, double vol, double noiseAmt, long seed) {
        int n = Math.max(1, (int) (SR * dur));
        short[] out = new short[n];
        Random rnd = new Random(seed);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            double f = f0 + (f1 - f0) * t;
            phase += f / SR;
            double ph = phase - Math.floor(phase);
            double s;
            switch (wave) {
                case 0: s = Math.tanh(2.2 * Math.sin(2 * Math.PI * ph)); break;
                case 2: s = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4); break;
                case 3: s = Math.tanh(1.6 * (ph * 2 - 1)); break;
                default: s = Math.sin(2 * Math.PI * ph);
            }
            if (noiseAmt > 0) s = s * (1 - noiseAmt) + (rnd.nextDouble() * 2 - 1) * noiseAmt;
            double env = Math.min(1, i / (SR * 0.008)) * Math.pow(1 - t, 1.4);
            out[i] = (short) (s * env * vol * 30000);
        }
        return out;
    }

    /** A little note sequence rendered into one buffer (jingles/fanfares). */
    private static short[] seq(int[] notes, double step, int wave, double vol) {
        int per = (int) (SR * step);
        short[] out = new short[per * notes.length + SR / 10];
        for (int k = 0; k < notes.length; k++) {
            if (notes[k] < 0) continue;
            short[] one = tone(mf(notes[k]), mf(notes[k]), step * 1.15, wave, vol, 0, 77 + k);
            for (int i = 0; i < one.length && k * per + i < out.length; i++) {
                int s = out[k * per + i] + one[i];
                out[k * per + i] = (short) Math.max(-30000, Math.min(30000, s));
            }
        }
        return out;
    }

    private void buildSfx() {
        sfxBuf[JUMP] = tone(300, 920, 0.18, 0, 0.45, 0, 11);
        sfxBuf[COIN] = seq(new int[]{83, 88}, 0.16, 0, 0.4);              // B5 ding -> E6 ring
        sfxBuf[STOMP] = tone(170, 48, 0.16, 1, 0.8, 0.35, 12);
        sfxBuf[KICK] = tone(520, 190, 0.13, 0, 0.5, 0.25, 13);
        sfxBuf[BUMP] = tone(150, 110, 0.09, 0, 0.55, 0.3, 14);
        // spring: rising sweep with a wobble
        {
            int n = (int) (SR * 0.28); short[] b = new short[n];
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) n;
                double f = 200 + 1000 * t + 60 * Math.sin(t * 40);
                ph += f / SR;
                double env = Math.min(1, i / (SR * 0.006)) * Math.pow(1 - t, 1.1);
                b[i] = (short) (Math.sin(2 * Math.PI * ph) * env * 0.5 * 30000);
            }
            sfxBuf[SPRING] = b;
        }
        sfxBuf[POWER] = seq(new int[]{60, 64, 67, 72, 76}, 0.07, 0, 0.45);
        sfxBuf[HEART] = seq(new int[]{72, 76, 79, 84, 79, 84}, 0.09, 1, 0.5);
        sfxBuf[HURT] = tone(620, 110, 0.30, 3, 0.5, 0, 15);
        sfxBuf[PIT] = tone(820, 55, 0.55, 1, 0.55, 0, 16);
        sfxBuf[FANFARE] = seq(new int[]{60, 64, 67, 72, -1, 67, 72, 72, 76, 79, 84}, 0.095, 0, 0.45);
        sfxBuf[TAP] = tone(1250, 1250, 0.045, 1, 0.3, 0, 17);
        // v1.6 whoosh: a filtered-noise sweep that dives as it fades —
        // the warp tube swallowing (and spitting out) the hero.
        {
            int n = (int) (SR * 0.38); short[] b = new short[n];
            long seed = 1234567L; double lp = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) n;
                seed = (seed * 1103515245L + 12345L) & 0x7fffffffL;
                double noise = seed / (double) 0x40000000 - 1.0;
                double k = 0.04 + 0.30 * t;   // the filter opens as the sweep falls
                lp += k * (noise - lp);
                double env = Math.sin(Math.PI * Math.min(1, t * 1.15)) * (1 - t * 0.55);
                b[i] = (short) (lp * env * 0.85 * 30000);
            }
            sfxBuf[WHOOSH] = b;
        }
        sfxBuf[PAUSE] = seq(new int[]{79, 74}, 0.06, 0, 0.35);
        for (int k = 0; k < 6; k++) {
            double f = 480 * Math.pow(2.0, k * 2.0 / 12.0);
            sfxBuf[KILL0 + k] = tone(f, f * 1.6, 0.13, 0, 0.5, 0, 20 + k);
        }
    }

    // ================= MUSIC COMPOSITION =================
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
    // looping MODE_STATIC buffer) and adds: a triangle HARMONY channel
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
        {48,43,45,41,48,43,41,43,48,43,45,41,41,43,48,43},   // ZONE 1 - PIXEL PLAINS
        {45,45,41,43,45,45,41,40,45,41,43,45,45,41,40,45},   // ZONE 2 - CIRCUIT CAVERNS
        {41,48,38,46,41,48,46,48,41,48,38,46,46,48,41,48},   // ZONE 3 - SKY CIRCUIT
        {38,38,34,36,38,38,34,33,38,43,38,33,38,34,36,38},   // ZONE 4 - GEARWORKS DEPTHS
        {38,34,43,33,38,34,41,33,38,43,34,33,38,34,33,38},   // ZONE 5 - STAR NEXUS CASTLE
        {48,48,41,43,48,48,41,43,45,41,48,43,48,41,48,43},   // MAIN THEME
        {38,38,39,38,38,38,39,33,38,41,39,38,38,39,33,38},   // BOSS - THE TYRANT'S GEARS
    };
    private static final int[][] T_LEAD = {
        {   // 0: ZONE 1 - PIXEL PLAINS
            72,-1,76,79,-1,76,-1,-1,
            74,-1,79,-1,81,79,76,-1,
            81,-1,79,76,-1,74,-1,-1,
            77,-1,81,-1,84,-1,81,-1,
            84,-1,79,-1,76,-1,79,-1,
            81,-1,79,-1,74,-1,79,-1,
            77,-1,76,-1,74,-1,76,-1,
            74,-1,-1,-1,71,-1,-1,-1,
            76,-1,79,-1,84,-1,88,-1,
            86,-1,84,-1,79,-1,84,-1,
            81,-1,84,-1,81,-1,79,-1,
            77,-1,81,-1,84,-1,81,-1,
            89,-1,84,-1,81,-1,77,-1,
            79,-1,76,-1,74,-1,71,-1,
            72,-1,76,-1,79,-1,76,-1,
            74,-1,71,-1,74,-1,-1,-1,
        },
        {   // 1: ZONE 2 - CIRCUIT CAVERNS
            69,-1,-1,-1,72,-1,-1,-1,
            76,-1,-1,74,-1,-1,-1,-1,
            77,-1,-1,-1,76,-1,-1,-1,
            74,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            76,-1,79,-1,76,-1,-1,-1,
            81,-1,-1,-1,77,-1,-1,-1,
            76,-1,-1,75,-1,-1,-1,-1,
            81,-1,-1,-1,84,-1,-1,-1,
            81,-1,-1,-1,77,-1,-1,-1,
            79,-1,-1,-1,74,-1,-1,-1,
            76,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,72,-1,-1,76,-1,
            77,-1,-1,76,-1,-1,74,-1,
            75,-1,-1,-1,76,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
        },
        {   // 2: ZONE 3 - SKY CIRCUIT
            77,-1,81,-1,84,-1,81,-1,
            79,-1,84,-1,88,-1,84,-1,
            86,-1,84,-1,81,-1,77,-1,
            82,-1,81,-1,79,-1,-1,-1,
            77,-1,81,-1,84,-1,89,-1,
            88,-1,84,-1,81,-1,84,-1,
            86,-1,82,-1,81,-1,79,-1,
            76,-1,79,-1,81,-1,-1,-1,
            81,-1,84,-1,89,-1,84,-1,
            88,-1,-1,84,-1,81,-1,-1,
            86,-1,89,-1,86,-1,84,-1,
            82,-1,86,-1,89,-1,86,-1,
            89,-1,86,-1,82,-1,81,-1,
            79,-1,81,-1,84,-1,81,-1,
            77,-1,81,-1,84,-1,81,-1,
            79,-1,76,-1,79,-1,-1,-1,
        },
        {   // 3: ZONE 4 - GEARWORKS DEPTHS
            74,74,-1,74,-1,74,-1,-1,
            77,-1,74,-1,81,-1,77,-1,
            74,-1,70,-1,74,-1,-1,-1,
            72,-1,76,-1,79,-1,-1,-1,
            74,74,-1,74,-1,77,-1,-1,
            81,-1,79,-1,77,-1,74,-1,
            82,-1,81,-1,77,-1,74,-1,
            81,-1,-1,80,-1,-1,-1,-1,
            86,-1,81,-1,86,-1,-1,-1,
            86,-1,82,-1,79,-1,-1,-1,
            81,-1,77,-1,74,-1,77,-1,
            76,-1,80,-1,81,-1,-1,-1,
            74,74,-1,77,-1,81,-1,-1,
            82,-1,81,-1,79,-1,77,-1,
            76,-1,79,-1,81,-1,79,-1,
            74,-1,-1,-1,-1,-1,-1,-1,
        },
        {   // 4: ZONE 5 - STAR NEXUS CASTLE
            74,-1,-1,-1,77,-1,-1,-1,
            82,-1,-1,81,-1,-1,-1,-1,
            79,-1,-1,-1,74,-1,-1,-1,
            76,-1,-1,-1,80,-1,-1,-1,
            81,-1,-1,-1,77,-1,-1,-1,
            86,-1,-1,84,-1,-1,-1,-1,
            84,-1,-1,81,-1,-1,-1,-1,
            80,-1,-1,-1,76,-1,-1,-1,
            74,-1,77,-1,81,-1,-1,-1,
            82,-1,-1,79,-1,-1,-1,-1,
            86,-1,-1,82,-1,-1,81,-1,
            81,-1,-1,80,-1,-1,-1,-1,
            89,-1,-1,-1,86,-1,-1,-1,
            84,-1,-1,82,-1,-1,-1,-1,
            81,-1,-1,80,-1,-1,76,-1,
            74,-1,-1,-1,-1,-1,-1,-1,
        },
        {   // 5: MAIN THEME
            76,-1,79,-1,84,-1,79,-1,
            81,-1,79,-1,76,-1,74,-1,
            72,-1,76,-1,79,-1,76,-1,
            74,-1,76,-1,74,-1,-1,-1,
            76,-1,79,-1,84,-1,79,-1,
            81,-1,84,-1,88,-1,84,-1,
            86,-1,84,-1,81,-1,79,-1,
            79,-1,76,-1,74,-1,-1,-1,
            81,-1,84,-1,88,-1,84,-1,
            89,-1,88,-1,84,-1,81,-1,
            84,-1,81,-1,79,-1,76,-1,
            74,-1,79,-1,83,-1,79,-1,
            76,-1,79,-1,84,-1,79,-1,
            81,-1,79,-1,77,-1,76,-1,
            76,-1,74,-1,72,-1,74,-1,
            74,-1,-1,-1,71,-1,-1,-1,
        },
        {   // 6: BOSS - THE TYRANT'S GEARS
            74,-1,74,77,-1,74,-1,-1,
            74,-1,74,81,-1,77,-1,-1,
            75,-1,79,-1,82,-1,79,-1,
            81,-1,77,-1,74,-1,-1,-1,
            86,-1,81,-1,86,-1,89,-1,
            88,-1,86,-1,81,-1,77,-1,
            87,-1,86,-1,82,-1,79,-1,
            81,-1,80,-1,76,-1,-1,-1,
            74,74,-1,77,-1,81,-1,-1,
            84,-1,81,-1,77,-1,81,-1,
            82,-1,79,-1,75,-1,79,-1,
            77,-1,74,-1,81,-1,-1,-1,
            86,-1,89,-1,91,-1,89,-1,
            89,-1,86,-1,82,-1,79,-1,
            81,-1,85,-1,88,-1,80,-1,
            74,-1,-1,77,-1,-1,-1,-1,
        },
    };
    private static final int[][] T_HARM = {
        {   // 0 harmony
            64,-1,-1,-1,67,-1,-1,-1,
            71,-1,-1,-1,67,-1,-1,-1,
            69,-1,-1,-1,64,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            71,-1,-1,-1,67,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            67,-1,-1,-1,62,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            71,-1,-1,-1,67,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            67,-1,-1,-1,71,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            62,-1,-1,-1,67,-1,-1,-1,
        },
        {   // 1 harmony
            57,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            53,-1,-1,-1,-1,-1,-1,-1,
            55,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            53,-1,-1,-1,-1,-1,-1,-1,
            52,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            53,-1,-1,-1,-1,-1,-1,-1,
            55,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
            53,-1,-1,-1,-1,-1,-1,-1,
            52,-1,-1,-1,-1,-1,-1,-1,
            57,-1,-1,-1,-1,-1,-1,-1,
        },
        {   // 2 harmony
            65,-1,-1,-1,69,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            70,-1,-1,-1,65,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            70,-1,-1,-1,65,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            65,-1,-1,-1,70,-1,-1,-1,
            70,-1,-1,-1,65,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
        },
        {   // 3 harmony
            69,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            65,-1,-1,-1,-1,-1,-1,-1,
            67,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            65,-1,-1,-1,-1,-1,-1,-1,
            64,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            62,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            64,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
            65,-1,-1,-1,-1,-1,-1,-1,
            67,-1,-1,-1,-1,-1,-1,-1,
            69,-1,-1,-1,-1,-1,-1,-1,
        },
        {   // 4 harmony
            65,-1,-1,-1,69,-1,-1,-1,
            62,-1,-1,-1,65,-1,-1,-1,
            62,-1,-1,-1,67,-1,-1,-1,
            64,-1,-1,-1,68,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            62,-1,-1,-1,65,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            68,-1,-1,-1,64,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            67,-1,-1,-1,62,-1,-1,-1,
            62,-1,-1,-1,65,-1,-1,-1,
            64,-1,-1,-1,68,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            65,-1,-1,-1,62,-1,-1,-1,
            68,-1,-1,-1,64,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
        },
        {   // 5 harmony
            64,-1,-1,-1,67,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            67,-1,-1,-1,71,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            71,-1,-1,-1,67,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            69,-1,-1,-1,65,-1,-1,-1,
            67,-1,-1,-1,64,-1,-1,-1,
            67,-1,-1,-1,71,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            64,-1,-1,-1,67,-1,-1,-1,
            67,-1,-1,-1,62,-1,-1,-1,
        },
        {   // 6 harmony
            69,-1,-1,-1,68,-1,-1,-1,
            69,-1,-1,-1,68,-1,-1,-1,
            70,-1,-1,-1,67,-1,-1,-1,
            68,-1,-1,-1,69,-1,-1,-1,
            69,-1,-1,-1,68,-1,-1,-1,
            68,-1,-1,-1,69,-1,-1,-1,
            70,-1,-1,-1,67,-1,-1,-1,
            64,-1,-1,-1,68,-1,-1,-1,
            69,-1,-1,-1,68,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            70,-1,-1,-1,67,-1,-1,-1,
            68,-1,-1,-1,69,-1,-1,-1,
            69,-1,-1,-1,68,-1,-1,-1,
            70,-1,-1,-1,67,-1,-1,-1,
            68,-1,-1,-1,64,-1,-1,-1,
            69,-1,-1,-1,68,-1,-1,-1,
        },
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

}
