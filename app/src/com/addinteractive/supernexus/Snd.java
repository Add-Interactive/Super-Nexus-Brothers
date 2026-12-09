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
 *  MUSIC — a chiptune sequencer. Each of the 5 zones has an ORIGINAL 64-step
 *  (8-bar) lead melody + bass line composed as note tables below, rendered
 *  once into a looping PCM buffer (square lead, triangle-ish bass, noise
 *  hats, a soft kick; the caverns get a wrap-around echo). Played through a
 *  MODE_STATIC AudioTrack with loop points. Zone buffers are generated
 *  lazily in a background thread at start() so switching zones never hitches.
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

    // ---- SFX ids ----
    public static final int JUMP = 0, COIN = 1, STOMP = 2, KICK = 3, BUMP = 4,
            SPRING = 5, POWER = 6, HEART = 7, HURT = 8, PIT = 9, FANFARE = 10,
            TAP = 11, PAUSE = 12, WHOOSH = 13;   // v1.6: the warp-tube ride (§5.1)
    /** Shell-kill combo blips: KILL0 + 0..5, pitch rises with the chain. */
    public static final int KILL0 = 20;
    private static final int NSFX = 32;

    private final short[][] sfxBuf = new short[NSFX][];
    private final short[][] zoneBuf = new short[5][];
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
            // pre-render the five zone loops off the UI thread
            Thread gen = new Thread(() -> {
                for (int z = 0; z < 5; z++) zone(z);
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

    /** Play zone z's loop (0..4). No-op if already playing it. */
    void playMusic(int z) {
        if (!running || z < 0 || z > 4) return;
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
    // 64 steps of 8th notes (8 bars). Lead: MIDI notes, -1 = rest.
    // Bass: one root (MIDI) per bar; the groove pattern is shared.
    private static final int[] TEMPO = {116, 104, 122, 120, 100};       // BPM per zone
    private static final int[][] BASS_ROOT = {
        {48, 43, 45, 41, 48, 43, 41, 43},   // plains:  C G Am F C G F G
        {45, 41, 48, 43, 45, 41, 43, 45},   // caverns: Am F C G Am F G Am
        {41, 46, 38, 48, 41, 46, 48, 41},   // sky:     F Bb Dm C F Bb C F
        {38, 34, 38, 36, 38, 34, 36, 38},   // depths:  D Bb D C D Bb C D
        {38, 34, 36, 33, 38, 34, 36, 38},   // castle:  D Bb C A D Bb C D
    };
    private static final int[][] LEAD = {
        {72,-1,76,-1,79,-1,76,-1, 81,-1,79,76,74,-1,-1,-1, 77,-1,81,-1,84,-1,81,-1, 79,-1,76,74,72,-1,-1,-1,
         72,-1,76,-1,79,-1,84,-1, 81,-1,79,76,79,-1,-1,-1, 77,76,74,72,74,-1,76,-1, 79,-1,-1,-1,76,-1,-1,-1},
        {69,-1,-1,72,-1,-1,69,-1, 65,-1,-1,69,-1,-1,-1,-1, 64,-1,-1,67,-1,-1,64,-1, 69,-1,-1,-1,-1,-1,-1,-1,
         69,-1,-1,72,-1,74,-1,-1, 76,-1,74,72,69,-1,-1,-1, 67,-1,-1,64,-1,-1,-1,-1, 69,-1,-1,-1,-1,-1,-1,-1},
        {77,-1,81,-1,84,81,77,-1, 79,-1,84,-1,86,-1,-1,-1, 81,-1,84,-1,89,-1,84,-1, 86,84,81,79,77,-1,-1,-1,
         77,-1,81,-1,84,-1,88,-1, 89,-1,86,84,81,-1,-1,-1, 84,-1,81,-1,79,-1,77,-1, 81,-1,-1,-1,-1,-1,-1,-1},
        {62,-1,62,-1,65,-1,62,-1, 60,-1,60,-1,62,-1,-1,-1, 58,-1,58,-1,62,-1,58,-1, 60,-1,-1,-1,62,-1,-1,-1,
         62,-1,62,-1,69,-1,65,-1, 67,-1,65,62,60,-1,-1,-1, 58,-1,60,-1,62,-1,-1,-1, 62,-1,-1,-1,-1,-1,-1,-1},
        {74,-1,-1,69,-1,-1,74,-1, 77,-1,-1,76,74,-1,-1,-1, 72,-1,-1,69,-1,-1,67,-1, 69,-1,-1,-1,-1,-1,-1,-1,
         74,-1,-1,81,-1,-1,79,-1, 77,-1,76,74,72,-1,74,-1, 76,-1,-1,-1,77,-1,79,-1, 74,-1,-1,-1,-1,-1,-1,-1},
    };

    // v2.2 (CODE_REVIEW SHOULD-4): synchronized — the snb-music-gen thread
    // and playMusic can both reach zone() for the same buffer; without the
    // guard they could double-render it concurrently. The loser now just
    // finds zoneBuf[z] already filled.
    private synchronized short[] zone(int z) {
        if (zoneBuf[z] != null) return zoneBuf[z];
        double stepDur = 60.0 / TEMPO[z] / 2.0;
        int per = (int) (SR * stepDur);
        int total = per * 64;
        double[] mix = new double[total];
        Random rnd = new Random(4242 + z);
        // lead: soft square with per-note envelope
        for (int s = 0; s < 64; s++) {
            int m = LEAD[z][s];
            if (m < 0) continue;
            double f = mf(m);
            int len = (int) (per * 0.92);
            for (int i = 0; i < len; i++) {
                double ph = (i * f / SR) % 1.0;
                double v = Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                double env = Math.min(1, i / (SR * 0.01)) * (1 - 0.45 * (i / (double) len));
                mix[s * per + i] += v * env * 0.34;
            }
        }
        // bass: root pattern per bar — steps 0,2,4 root, step 6 root, step 7 fifth
        for (int bar = 0; bar < 8; bar++) {
            int root = BASS_ROOT[z][bar] - 12;
            int[] steps = {0, 2, 4, 6, 7};
            for (int si = 0; si < steps.length; si++) {
                int m = root + (steps[si] == 7 ? 7 : 0);
                double f = mf(m);
                int s = bar * 8 + steps[si];
                int len = (int) (per * 0.9);
                for (int i = 0; i < len; i++) {
                    double ph = (i * f / SR) % 1.0;
                    double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                    double sq = Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                    double env = Math.min(1, i / (SR * 0.008)) * (1 - 0.3 * (i / (double) len));
                    mix[s * per + i] += (tri * 0.7 + sq * 0.3) * env * 0.30;
                }
            }
        }
        // kick on steps 0 and 4 of each bar + noise hats on odd steps
        for (int s = 0; s < 64; s++) {
            if (s % 8 == 0 || s % 8 == 4) {
                int len = (int) (SR * 0.09);
                double ph = 0;
                for (int i = 0; i < len && s * per + i < total; i++) {
                    double f = 120 - 70 * (i / (double) len);
                    ph += f / SR;
                    mix[s * per + i] += Math.sin(2 * Math.PI * ph) * (1 - i / (double) len) * 0.32;
                }
            }
            if (s % 2 == 1) {
                int len = (int) (SR * 0.03);
                for (int i = 0; i < len && s * per + i < total; i++)
                    mix[s * per + i] += (rnd.nextDouble() * 2 - 1) * (1 - i / (double) len) * 0.10;
            }
        }
        // caverns echo: wrap-around copy delayed 3 steps
        if (z == 1) {
            double[] echo = mix.clone();
            int dly = per * 3;
            for (int i = 0; i < total; i++) mix[i] += echo[(i - dly + total) % total] * 0.25;
        }
        short[] out = new short[total];
        for (int i = 0; i < total; i++) {
            double v = mix[i];
            if (v > 0.85) v = 0.85; else if (v < -0.85) v = -0.85;
            out[i] = (short) (v * 30000);
        }
        zoneBuf[z] = out;
        return out;
    }
}
