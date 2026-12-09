package com.addinteractive.supernexus;

import android.media.AudioAttributes;
import android.media.AudioFormat;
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
 *  looping PCM buffers. Buffers are generated in a background thread at
 *  start() so switching tracks never hitches. Since v2.3-beta20 the
 *  mixer thread streams the current loop itself (see below) — there is
 *  no separate music track.
 *
 *  SFX — short synthesized blips precomputed at construction (sweeps, arp
 *  jingles, noise thumps), mixed by the same streaming thread into the
 *  engine's one MODE_STREAM AudioTrack, so any number can overlap.
 *
 *  Lifecycle is owned by GameView: start() on host resume, stop() on host
 *  pause. Every call is guarded — if audio is unavailable the game just
 *  stays silent, never crashes.
 *
 *  v2.3-beta19 SOUND, FIXED FOR REAL — Jeff's beta18 Settings screenshot
 *  ("SOUND: FAILED — IllegalArgumentException: Inva…") proved start()
 *  itself throws on his phone: the engine had exactly ONE configuration
 *  to try (the legacy constructor, the preferred rate, mono) and one
 *  unchecked assumption inside it — getMinBufferSize's error value was
 *  masked by Math.max, so a device that rejects that rate/channel combo
 *  handed the constructor a buffer size it then refused. Startup is now
 *  a LADDER: the modern Builder API, sample rates in order, mono then
 *  stereo, every minimum error-checked, and a rung only wins when its
 *  track reaches STATE_INITIALIZED. The winning configuration is kept
 *  in sr/chMask/chCount and ALL synthesis reads those fields, so a
 *  fallback rate renders the same score at the same pitch and tempo —
 *  every step length, envelope and phase step is computed from sr.
 *
 *  v2.3-beta20 MUSIC GOES STREAMING — Jeff's beta19 verdict: "I have
 *  some sound — the effects, jumping, coins — but no theme music", and
 *  the footer named the stage: the music track never reached
 *  STATE_INITIALIZED at the chosen configuration. The ladder had fixed
 *  the STREAMING SFX track, but the music still lived on its own
 *  static-buffer track holding the whole rendered loop (~1.3 MB at the
 *  preferred rate), a shape his phone's audio HAL refuses — and the
 *  music path only ever tried the one chosen configuration once. So
 *  the static track is GONE: the mixer thread that already streams
 *  the SFX now reads the current music loop too, sample-accurately
 *  with wrap, music gain applied, SFX voices mixed on top exactly as
 *  before. One audio track total; playMusic() only swaps a loop
 *  pointer the mixer picks up at the next chunk boundary. There is
 *  no music-side track left to fail initialization.
 *
 *  v2.3-beta22 THE MAIN THEME, ORCHESTRATED — Jeff's beta21 verdict:
 *  the volume is right, now the main theme needs DEPTH — "more
 *  instruments like harp and violins, a slow intro with a build up,
 *  more of a Final Fantasy sound" (the classics stay a bar, never a
 *  source: the melody is the same original main theme, untouched).
 *  Track 5 only, zone() adds an ORCHESTRA LAYER and a staged build:
 *  bars 1–2 harp arpeggios alone (chord tones of the theme's own
 *  progression), violins entering underneath; bars 3–4 harmony joins
 *  softly; bars 5–8 the lead states the theme over half drums and a
 *  gentler bass; bars 9–16 the full arrangement — lead, harmony,
 *  bounce bass, full kit, harp still sparkling under it, violins
 *  sustaining the chords AND doubling the lead line, plus a touch of
 *  wrap echo for space. The staging lives in envLead/envHarm/envBass
 *  and the drum gates inside zone(); every other track renders
 *  exactly as before. (The drum gates change rnd consumption for
 *  track 5, so render_score.py's sample-parity note now holds for
 *  tracks 0–4 and 6.)
 *
 *  v2.3-beta24 THE CLIMB — Jeff's direction (2026-12-09): the zone
 *  music is not the main theme, and it must BUILD toward the
 *  sub-bosses — "more subtle, and create suspense as the player
 *  climbs levels." Each zone theme now renders in four intensity
 *  TIERS, one per level-in-zone. Tier 1 is sparse and spacious: the
 *  lead states only its opening phrase, softly; the harmony visits
 *  in even-bar fragments; the bass ostinato is soft; a lone kick
 *  keeps time; the echo opens up — suspense from what is missing.
 *  Tier 2 lets the lead in under a half kit. Tier 3 is the full
 *  beta18 arrangement (its staging row is all 1s — the same values
 *  the track has always rendered with). Tier 4 is the boss's
 *  doorstep: everything in tier 3, plus the lead doubled at the
 *  octave, a pulsing harmony ostinato, driving extra hats and a
 *  push kick on each bar's last step, and the echo tightened — the
 *  arrangement leaning forward into the arena gate, where the boss
 *  theme takes over as it always has. The beta18 composition tables
 *  are untouched inputs; the staging lives in envLead / envHarm /
 *  envBass and the drum + echo tier gates inside renderTrack().
 *  The MAIN THEME and the BOSS theme render exactly as before
 *  (they are rendered with tier -1: no tier staging). Tier buffers
 *  render LAZILY per (zone, tier) on first need and live in a small
 *  LRU cache (TIER_CACHE_CAP): at the preferred rate a zone buffer
 *  is ~1.3–1.7 MB, so the worst case resident is the cap's four
 *  tier buffers (≈6.8 MB) plus the main + boss buffers (≈2.6 MB) —
 *  the full 20-buffer climb (≈29 MB) never sits resident at once,
 *  and the cache never evicts the buffer the mixer is streaming.
 *  A course with no honest position in its zone (a custom wearing
 *  another zone's theme) plays at TIER_DEFAULT, the middle weight;
 *  GameView.musicTick derives the tier from the level's position
 *  in its zone, tiers change only at level load, and swaps still
 *  land on the mixer's chunk boundary — no mid-level tier changes,
 *  no clicks. */
public class Snd {
    /** The PREFERRED sample rate — the rate the score was composed and
     *  proven at (hidden_files/render_score.py renders at this rate and
     *  the shipped tables are unchanged). It is the ladder's first rung;
     *  the numeral lives on this line only. */
    static final int SR_PREF = 22050;
    private static final int[] RATE_LADDER = {SR_PREF, 44100, 48000};
    private volatile int sr = SR_PREF;
    private volatile int chMask = AudioFormat.CHANNEL_OUT_MONO;
    private volatile int chCount = 1;
    // the configuration the cached buffers (sfxBuf + trackBuf) were
    // rendered for; start() re-renders them if the ladder lands elsewhere
    private int builtSr = SR_PREF, builtCh = 1;

    /** v2.3-beta18: music track ids — 0..4 are the zone themes;
     *  playMusic() also takes these two specials. */
    public static final int MUSIC_MAIN = 5, MUSIC_BATTLE0 = 6, MUSIC_KING = 10;   // v2.3-beta25: tracks 6-9 are the sub-bosses' own battle themes (cfg order), 10 is King Gear's — the shared beta18 boss theme is retired
    static final int NTRACKS = 11;   // v2.3-beta25: + the five battle themes (6-10)

    /** v2.3-beta24 THE CLIMB: zone themes render in NTIERS intensity
     *  tiers (index 0..3 = the level's position 1..4 in its zone).
     *  TIER_DEFAULT is where a course with no honest position in the
     *  zone it plays lands — the middle weight. Tiered loops key the
     *  current-music identity from TIER_KEY_BASE up, so a tier key
     *  can never collide with a track id. */
    static final int NTIERS = 4;
    static final int TIER_DEFAULT = 1;
    private static final int TIER_KEY_BASE = 100;

    // ---- SFX ids ----
    public static final int JUMP = 0, COIN = 1, STOMP = 2, KICK = 3, BUMP = 4,
            SPRING = 5, POWER = 6, HEART = 7, HURT = 8, PIT = 9, FANFARE = 10,
            TAP = 11, PAUSE = 12, WHOOSH = 13;   // v1.6: the warp-tube ride (§5.1)
    /** Shell-kill combo blips: KILL0 + 0..5, pitch rises with the chain. */
    public static final int KILL0 = 20;
    private static final int NSFX = 32;

    private final short[][] sfxBuf = new short[NSFX][];
    private final short[][] trackBuf = new short[NTRACKS][];
    // v2.3-beta24: the tiered zone buffers (index zone * NTIERS +
    // tier) — rendered lazily by zoneTier() and kept in a small LRU
    // (TIER_CACHE_CAP entries; tierUse is the recency stamp). The
    // specials (main + boss) keep their single buffers in trackBuf;
    // trackBuf's zone slots stay unused from beta24 on.
    private final short[][] tierBuf = new short[MUSIC_MAIN * NTIERS][];
    private final int[] tierUse = new int[MUSIC_MAIN * NTIERS];
    private int tierClock = 0;
    // v2.3-beta20: the music loop the MIXER is streaming (mono, at the
    // chosen rate) and the pending swap it picks up at the next chunk
    // boundary — playMusic() writes the pending pair, mixLoop() owns
    // musicBuf + musicPos. A swap restarts the new loop at sample 0,
    // exactly as the old track hand-off did.
    private volatile short[] musicBuf;
    private volatile short[] pendingMusicBuf;
    private volatile boolean musicSwapPending = false;
    private int musicPos = 0;   // mixer thread only
    private int musicZone = -1;
    private volatile float musicVol = 0.7f, sfxVol = 0.8f;
    private volatile boolean running = false;

    /** v2.3-beta21 MASTER GAIN — Jeff's beta20 verdict: the theme
     *  finally plays, but everything is too loud. His ruling: game
     *  sound AND music 80% quieter, so at max volume the game is only
     *  as loud as 20% of the old max. Applied once, at the mixer's
     *  final stage, so music and every SFX voice scale together and
     *  the in-game MUSIC/SFX sliders keep their relative balance —
     *  slider 100% now means 20% of the pre-beta21 output. */
    private static final float MASTER_GAIN = 0.2f;

    // ---- SFX mixer ----
    private static class Voice { short[] d; int pos; float gain; }
    private final List<Voice> voices = new ArrayList<>();
    private AudioTrack sfxTrack;
    private Thread mixThread;

    public Snd() {
        buildSfx();
    }

    boolean running() { return running; }

    // v2.3-beta15: the last audio failure, kept for the Settings
    // "SOUND:" line — a dead audio engine must be diagnosable from one
    // screenshot, not swallowed silently (that was Jeff's silent phone).
    // v2.3-beta19: the record is STAGE-tagged ("sfx-track: …",
    // "mixer-thread: …") with the exception class and its FULL
    // message — never truncated at the source — and every failure is
    // also Log.e'd under SNB-Snd. (v2.3-beta20 retired the third
    // stage: music is mixed into the stream now, so there is no
    // music-side track left to fail.)
    private volatile String failReason = null;
    String failReason() { return failReason; }

    private static String describe(String stage, Exception e) {
        return stage + ": " + e.getClass().getSimpleName()
                + (e.getMessage() != null ? ": " + e.getMessage() : "");
    }

    private void recordFail(String stage, Exception e) {
        failReason = describe(stage, e);
        android.util.Log.e("SNB-Snd", "audio " + stage + " failed: " + failReason, e);
    }

    /** "" on the preferred configuration; otherwise what the ladder
     *  settled for, so Settings can show e.g. "SOUND: OK · 44100HZ". */
    String rateNote() {
        if (sr == SR_PREF && chCount == 1) return "";
        String s = "";
        if (sr != SR_PREF) s += " · " + sr + "HZ";
        if (chCount == 2) s += " · STEREO";
        return s;
    }

    void setMusicVol(float v) {
        // v2.3-beta20: the gain lives in the mixer — musicVol is read
        // per chunk by mixLoop(); there is no music track to set it on.
        // The semantics are unchanged (zone/menu gains, the ringer
        // gate and the custom OFF meta all steer this one value, and
        // at 0 the loop position still advances silently, exactly as
        // the old zero-volume track did).
        musicVol = Math.max(0f, Math.min(1f, v));
    }

    void setSfxVol(float v) { sfxVol = Math.max(0f, Math.min(1f, v)); }

    /** v2.3-beta19: one ladder rung — build a track with the modern
     *  Builder API (media attributes, not the deprecated stream-type
     *  constructor) and prove it reached STATE_INITIALIZED. The rung's
     *  minimum buffer is ERROR-CHECKED first: getMinBufferSize returns
     *  ERROR / ERROR_BAD_VALUE (<= 0) for a rate+channel combo the
     *  device does not have, and the pre-beta19 code masked that value
     *  with Math.max and handed the constructor a size it refused.
     *  Returns null and appends the reason to errs when this
     *  configuration is unusable here; bufBytes is a floor (the max()
     *  with the device minimum covers the rest). Since v2.3-beta20 the
     *  only caller is start()'s stream ladder — the engine's one
     *  track; nothing else in the engine constructs an AudioTrack. */
    private AudioTrack tryTrack(int rate, int ch, int mode, int bufBytes, String stage, StringBuilder errs) {
        int channels = ch == AudioFormat.CHANNEL_OUT_STEREO ? 2 : 1;
        int min = AudioTrack.getMinBufferSize(rate, ch, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) {
            String d = stage + ": getMinBufferSize=" + min + " @ " + rate + "Hz x" + channels;
            android.util.Log.e("SNB-Snd", "audio rung unusable: " + d);
            if (errs.length() > 0) errs.append(" | ");
            errs.append(d);
            return null;
        }
        int bytes = Math.max(min, bufBytes);
        bytes -= bytes % (channels * 2);   // whole frames only
        try {
            AudioTrack t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setSampleRate(rate)
                            .setChannelMask(ch)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .build())
                    .setBufferSizeInBytes(bytes)
                    .setTransferMode(mode)
                    .build();
            if (t.getState() != AudioTrack.STATE_INITIALIZED) {
                String d = stage + ": track not STATE_INITIALIZED @ " + rate + "Hz x" + channels;
                android.util.Log.e("SNB-Snd", "audio rung unusable: " + d);
                if (errs.length() > 0) errs.append(" | ");
                errs.append(d);
                try { t.release(); } catch (Exception ignored) {}
                return null;
            }
            return t;
        } catch (Exception e) {
            String d = describe(stage, e);
            android.util.Log.e("SNB-Snd", "audio rung failed: " + d, e);
            if (errs.length() > 0) errs.append(" | ");
            errs.append(d);
            return null;
        }
    }

    synchronized void start() {
        if (running) return;
        // a dead mixer can leave a stale track behind; the retry on
        // every host resume starts from a clean slate either way
        if (sfxTrack != null) { try { sfxTrack.release(); } catch (Exception ignored) {} sfxTrack = null; }
        mixThread = null;
        // THE LADDER (v2.3-beta19): rates in order, mono then stereo —
        // the first rung whose track constructs, initializes AND plays
        // becomes the engine's configuration
        StringBuilder errs = new StringBuilder();
        AudioTrack t = null;
        int pickRate = 0, pickCh = AudioFormat.CHANNEL_OUT_MONO;
        outer:
        for (int rate : RATE_LADDER) {
            for (int ch : new int[]{AudioFormat.CHANNEL_OUT_MONO, AudioFormat.CHANNEL_OUT_STEREO}) {
                int channels = ch == AudioFormat.CHANNEL_OUT_STEREO ? 2 : 1;
                AudioTrack cand = tryTrack(rate, ch, AudioTrack.MODE_STREAM, rate * channels, "sfx-track", errs);
                if (cand == null) continue;
                try {
                    cand.play();
                    t = cand; pickRate = rate; pickCh = ch;
                    break outer;
                } catch (Exception e) {
                    String d = describe("sfx-track", e);
                    android.util.Log.e("SNB-Snd", "audio rung failed at play(): " + d, e);
                    if (errs.length() > 0) errs.append(" | ");
                    errs.append(d);
                    try { cand.release(); } catch (Exception ignored) {}
                }
            }
        }
        if (t == null) {
            // every rung refused: record the whole ladder (the FIRST
            // rung's reason leads — it is the pre-beta19 failure,
            // reproduced), log it, and stay not-running; the host
            // retries start() on every resume until the engine is up
            failReason = errs.toString();
            android.util.Log.e("SNB-Snd", "audio start failed: " + failReason);
            running = false;
            return;
        }
        int pickCount = pickCh == AudioFormat.CHANNEL_OUT_STEREO ? 2 : 1;
        sr = pickRate; chMask = pickCh; chCount = pickCount;
        if (pickRate != builtSr || pickCount != builtCh) {
            // the cached buffers were rendered for another rate: drop
            // them (zone() is synchronized on this monitor, so no
            // render can be in flight) and rebuild SFX at the new rate.
            // The mixer's loop pointer is cleared with them — it must
            // never stream a buffer rendered for the old rate.
            clearMusicLocked();
            java.util.Arrays.fill(trackBuf, null);
            java.util.Arrays.fill(tierBuf, null);   // v2.3-beta24: tier buffers are rate-bound too
            java.util.Arrays.fill(tierUse, 0);
            buildSfx();
            builtSr = pickRate; builtCh = pickCount;
        }
        sfxTrack = t;
        running = true;
        failReason = null;
        try {
            mixThread = new Thread(this::mixLoop, "snb-sfx");
            mixThread.setPriority(Thread.MIN_PRIORITY + 1);
            mixThread.start();
        } catch (Exception e) {
            recordFail("mixer-thread", e);
            running = false;
            if (sfxTrack != null) { try { sfxTrack.release(); } catch (Exception ignored) {} sfxTrack = null; }
            return;
        }
        // pre-render the specials off the UI thread — the main theme
        // first: the title screen is already asking for it.
        // v2.3-beta24: the zone themes are NOT pre-rendered — each
        // (zone, tier) buffer renders lazily on first need and lives
        // in the tier LRU, so startup never pays for the whole climb
        try {
            Thread gen = new Thread(() -> {
                int[] order = {MUSIC_MAIN};   // v2.3-beta25: the battle themes are NOT warmed — each renders lazily on its gate, like the tiers (five boss buffers ≈ 5 × ~1.3 MB would otherwise sit resident all session)
                for (int tr : order) zone(tr);
            }, "snb-music-gen");
            gen.setPriority(Thread.MIN_PRIORITY);
            gen.start();
        } catch (Exception e) {
            // non-fatal: playMusic renders lazily on first use
            android.util.Log.e("SNB-Snd", "audio music pre-render thread failed: " + describe("music-render", e), e);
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
        clearMusicLocked();
    }

    /** v2.3-beta20: forget the current loop — the mixer falls silent
     *  (music-wise) at its next chunk and the next playMusic() selects
     *  fresh. Called with the start()/stop() monitor held; the fields
     *  are volatile, so the mixer sees the clear without one. */
    private void clearMusicLocked() {
        musicBuf = null;
        pendingMusicBuf = null;
        musicSwapPending = false;
        musicPos = 0;
        musicZone = -1;
    }

    /** Play track z's loop (0..4 zone themes, MUSIC_MAIN, 6..10 the battle themes).
     *  No-op if already playing it.
     *  v2.3-beta20: this only swaps the loop pointer — the rendered
     *  buffer is handed to the mixer, which picks it up at the next
     *  chunk boundary and streams it from sample 0. No track is
     *  constructed here (or anywhere in the music path), so there is
     *  nothing left to fail initialization. The gain is NOT touched
     *  here: musicTick steers musicVol every frame (zone/menu gain,
     *  boss override, ringer gate, custom OFF), and the mixer applies
     *  it per chunk. */
    void playMusic(int z) {
        if (!running || z < 0 || z >= NTRACKS) return;
        if (z == musicZone) return;
        short[] buf = zone(z);
        if (buf == null) return;
        pendingMusicBuf = buf;
        musicSwapPending = true;
        musicZone = z;
    }

    /** v2.3-beta24 THE CLIMB: play zone z's theme at an intensity
     *  tier (0..3 = the level's position in its zone). Same contract
     *  as playMusic — a loop-pointer swap the mixer picks up at the
     *  next chunk boundary — but the identity is the (zone, tier)
     *  pair, keyed from TIER_KEY_BASE so it can never alias a track
     *  id. The buffer renders lazily on this first need (zoneTier);
     *  later visits hit the LRU cache. */
    void playMusicTier(int z, int tier) {
        if (!running || z < 0 || z >= MUSIC_MAIN) return;
        tier = Math.max(0, Math.min(NTIERS - 1, tier));
        int key = TIER_KEY_BASE + z * NTIERS + tier;
        if (key == musicZone) return;
        short[] buf = zoneTier(z, tier);
        if (buf == null) return;
        pendingMusicBuf = buf;
        musicSwapPending = true;
        musicZone = key;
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
        short[] out = new short[1024 * 2];   // stereo rung: mono mix duplicated L=R
        while (running) {
            // v2.3-beta20: a pending music swap lands on a chunk
            // boundary — the new loop starts at its first sample,
            // never mid-note
            if (musicSwapPending) {
                musicBuf = pendingMusicBuf;
                pendingMusicBuf = null;
                musicSwapPending = false;
                musicPos = 0;
            }
            for (int i = 0; i < mix.length; i++) mix[i] = 0;
            // v2.3-beta20: the music itself — the current loop, read
            // sample-accurately with wrap (the buffers were rendered
            // wrap-clean in beta18, wrap-around note indexing and
            // all), under the music gain, with the SFX voices mixed
            // on top below exactly as before. At gain 0 the position
            // still advances: the ringer gate and the custom OFF
            // meta silence the music without parking it, as the old
            // zero-volume track behaved. On a stereo rung the whole
            // mono mix (music + SFX together) is duplicated L=R at
            // write time below, as the SFX-only mix was in beta19.
            short[] mb = musicBuf;
            if (mb != null && mb.length > 0) {
                float g = musicVol;
                int pos = musicPos;
                if (pos >= mb.length) pos = 0;
                for (int i = 0; i < chunk.length; i++) {
                    mix[i] += (int) (mb[pos] * g);
                    if (++pos >= mb.length) pos = 0;
                }
                musicPos = pos;
            }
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
                int s = (int) (mix[i] * MASTER_GAIN);   // v2.3-beta21: master gain (see field note)
                if (s > 30000) s = 30000; else if (s < -30000) s = -30000;
                chunk[i] = (short) s;
            }
            if (sfxTrack != null) {
                try {
                    if (chCount == 2) {
                        for (int i = 0; i < chunk.length; i++) out[2 * i] = out[2 * i + 1] = chunk[i];
                        sfxTrack.write(out, 0, out.length);
                    } else {
                        sfxTrack.write(chunk, 0, chunk.length);
                    }
                } catch (Exception e) {
                    // v2.3-beta19: a dead mixer is a RECORDED failure,
                    // not a silent one — running drops so the Settings
                    // footer flips to FAILED and the next host resume
                    // retries start() from the top of the ladder
                    recordFail("mixer-thread", e);
                    running = false;
                    return;
                }
            }
        }
    }

    // ================= SFX SYNTHESIS =================
    private static double mf(int midi) { return 440.0 * Math.pow(2.0, (midi - 69) / 12.0); }

    /** One swept tone. wave: 0 square(soft), 1 sine, 2 triangle, 3 saw(soft). */
    private short[] tone(double f0, double f1, double dur, int wave, double vol, double noiseAmt, long seed) {
        int n = Math.max(1, (int) (sr * dur));
        short[] out = new short[n];
        Random rnd = new Random(seed);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            double t = i / (double) n;
            double f = f0 + (f1 - f0) * t;
            phase += f / sr;
            double ph = phase - Math.floor(phase);
            double s;
            switch (wave) {
                case 0: s = Math.tanh(2.2 * Math.sin(2 * Math.PI * ph)); break;
                case 2: s = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4); break;
                case 3: s = Math.tanh(1.6 * (ph * 2 - 1)); break;
                default: s = Math.sin(2 * Math.PI * ph);
            }
            if (noiseAmt > 0) s = s * (1 - noiseAmt) + (rnd.nextDouble() * 2 - 1) * noiseAmt;
            double env = Math.min(1, i / (sr * 0.008)) * Math.pow(1 - t, 1.4);
            out[i] = (short) (s * env * vol * 30000);
        }
        return out;
    }

    /** A little note sequence rendered into one buffer (jingles/fanfares). */
    private short[] seq(int[] notes, double step, int wave, double vol) {
        int per = (int) (sr * step);
        short[] out = new short[per * notes.length + sr / 10];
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
            int n = (int) (sr * 0.28); short[] b = new short[n];
            double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) n;
                double f = 200 + 1000 * t + 60 * Math.sin(t * 40);
                ph += f / sr;
                double env = Math.min(1, i / (sr * 0.006)) * Math.pow(1 - t, 1.1);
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
            int n = (int) (sr * 0.38); short[] b = new short[n];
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
    // looping PCM buffer — streamed by the mixer since v2.3-beta20)
    // and adds: a triangle HARMONY channel
    // (per-track ring length + gain), four bass styles (classic /
    // driving octave / half-time sustain / bounce), a FULL drum kit
    // (kick + noise-hats + a backbeat snare; SOFT for the caverns) and
    // a per-track wrap-around echo. Melodic notes render with
    // wrap-around indexing, so a note ringing past the last step lands
    // at the first: every loop is seamless by construction.
    private static final int[] T_TEMPO = {116, 100, 134, 122, 104, 126, 148, 138, 156, 142, 132};
    private static final int BASS_CLASSIC = 0, BASS_DRIVE = 1, BASS_HALF = 2, BASS_BOUNCE = 3;
    private static final int[] T_BASS_STYLE = {BASS_CLASSIC, BASS_HALF, BASS_BOUNCE, BASS_DRIVE, BASS_CLASSIC, BASS_BOUNCE, BASS_DRIVE, BASS_DRIVE, BASS_DRIVE, BASS_DRIVE, BASS_DRIVE};
    private static final int DRUM_FULL = 2, DRUM_SOFT = 3;
    private static final int[] T_DRUM = {DRUM_FULL, DRUM_SOFT, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL, DRUM_FULL};
    private static final float[] T_ECHO = {0f, 0.25f, 0.12f, 0f, 0.15f, 0.18f, 0.10f, 0.22f, 0.12f, 0f, 0.15f};   // index 5 (main theme) gained its space in beta22; v2.3-beta25: 6-10 the battle themes (Voltclaw keeps the caverns' space)
    private static final int[] T_ECHO_STEPS = {3, 3, 2, 3, 3, 3, 3, 2, 2, 3, 3};
    private static final int[] T_LEAD_WAVE = {0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1};   // 0 soft square, 1 saw (the castle — and the King)
    private static final float[] T_LEAD_GAIN = {0.34f, 0.32f, 0.34f, 0.34f, 0.26f, 0.34f, 0.34f, 0.33f, 0.34f, 0.34f, 0.30f};
    private static final float[] T_HARM_LEN = {1.9f, 7.5f, 1.9f, 3.9f, 1.9f, 1.9f, 1.9f, 3.9f, 1.9f, 0.9f, 1.9f};   // ring length, in steps
    private static final float[] T_HARM_GAIN = {0.15f, 0.12f, 0.15f, 0.14f, 0.15f, 0.15f, 0.14f, 0.12f, 0.14f, 0.15f, 0.13f};
    // v2.3-beta24 THE CLIMB: per-tier layer gains for the zone themes
    // (index = tier 0..3). The composition tables are untouched
    // inputs — this is arrangement only. Tier 3's row (index 2) is
    // all 1s: the beta18 arrangement verbatim. Tier 4 (index 3) is
    // tier 3 at full gains PLUS its tension devices (the lead octave
    // double and the harmony ostinato, below; the drum + echo tier
    // gates live in renderTrack()).
    private static final float[] TIER_LEAD_GAIN = {0.50f, 0.78f, 1f, 1f};
    private static final float[] TIER_HARM_GAIN = {0.50f, 0.80f, 1f, 1f};
    private static final float[] TIER_BASS_GAIN = {0.45f, 0.75f, 1f, 1f};
    private static final float TIER_LEAD_OCT = 0.35f;   // tier 4 lead octave double (relative gain)
    private static final float TIER_HARM_OST = 0.45f;   // tier 4 harmony ostinato (relative gain)
    private static final int TIER_CACHE_CAP = 4;        // tier buffers kept resident (LRU) — see header
    private static final int[][] T_BASS = {
        {48,43,45,41,48,43,41,43,48,43,45,41,41,43,48,43},   // ZONE 1 - PIXEL PLAINS
        {45,45,41,43,45,45,41,40,45,41,43,45,45,41,40,45},   // ZONE 2 - CIRCUIT CAVERNS
        {41,48,38,46,41,48,46,48,41,48,38,46,46,48,41,48},   // ZONE 3 - SKY CIRCUIT
        {38,38,34,36,38,38,34,33,38,43,38,33,38,34,36,38},   // ZONE 4 - GEARWORKS DEPTHS
        {38,34,43,33,38,34,41,33,38,43,34,33,38,34,33,38},   // ZONE 5 - STAR NEXUS CASTLE
        {48,48,41,43,48,48,41,43,45,41,48,43,48,41,48,43},   // MAIN THEME
        {48,48,43,43,48,48,41,43,48,48,43,45,41,43,45,43},   // BRAMBLEBACK - THORN BACK CHARGE
        {45,45,41,43,45,45,40,41,45,45,41,43,40,41,43,45},   // VOLTCLAW - CAPACITOR PANIC
        {41,41,48,46,41,41,38,46,41,41,48,46,38,46,48,41},   // GALEHAWK - TEMPEST DIVE
        {38,38,34,36,38,38,33,36,38,38,34,36,33,34,36,38},   // FORGEMASTER - FLYWHEEL WARDEN
        {36,36,39,38,36,36,34,36,41,39,38,36,34,36,38,39},   // KING GEAR - THE TYRANT'S CROWN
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
        {   // 6: BRAMBLEBACK - THORN BACK CHARGE
            72,72,76,79,79,-1,76,-1,
            81,81,79,76,74,-1,76,-1,
            77,77,81,84,84,-1,81,-1,
            79,79,76,74,72,-1,-1,-1,
            84,84,79,-1,88,-1,86,-1,
            84,84,81,-1,79,-1,76,-1,
            77,77,81,84,86,-1,84,-1,
            81,79,76,74,72,-1,71,-1,
            72,72,76,79,79,-1,88,-1,
            86,86,84,81,79,-1,76,-1,
            81,81,84,88,89,-1,88,-1,
            86,84,81,79,76,-1,74,-1,
            72,76,79,84,88,-1,86,-1,
            84,81,79,76,74,-1,71,-1,
            72,72,76,79,81,-1,79,-1,
            84,-1,-1,-1,79,-1,76,-1,
        },
        {   // 7: VOLTCLAW - CAPACITOR PANIC
            69,69,-1,72,76,-1,74,-1,
            76,76,-1,77,76,-1,72,-1,
            69,69,-1,72,76,-1,79,-1,
            81,-1,79,76,74,-1,-1,-1,
            81,81,-1,84,81,-1,77,-1,
            76,76,-1,79,76,-1,72,-1,
            74,74,-1,76,77,-1,76,-1,
            74,-1,71,-1,69,-1,-1,-1,
            69,69,-1,72,76,-1,74,-1,
            77,77,-1,81,79,-1,76,-1,
            81,81,-1,84,86,-1,84,-1,
            81,79,76,74,72,-1,69,-1,
            88,-1,84,-1,81,-1,77,-1,
            81,-1,79,-1,76,-1,74,-1,
            69,69,-1,72,76,-1,79,-1,
            81,-1,-1,-1,76,-1,74,-1,
        },
        {   // 8: GALEHAWK - TEMPEST DIVE
            77,81,84,81,77,81,84,88,
            86,84,81,84,77,-1,76,-1,
            77,81,84,81,77,81,84,88,
            89,88,84,81,79,-1,76,-1,
            81,84,88,84,81,84,88,91,
            89,88,84,88,84,-1,81,-1,
            79,81,84,81,79,81,84,86,
            84,81,79,76,77,-1,-1,-1,
            77,81,84,81,77,81,84,88,
            86,84,81,84,88,-1,86,-1,
            89,89,88,84,86,84,81,79,
            81,79,77,76,74,-1,72,-1,
            77,81,84,88,91,-1,89,-1,
            88,86,84,81,79,-1,76,-1,
            77,81,84,81,77,-1,76,-1,
            77,-1,-1,-1,81,-1,84,-1,
        },
        {   // 9: FORGEMASTER - FLYWHEEL WARDEN
            74,74,77,76,74,74,72,74,
            77,77,81,79,77,-1,76,-1,
            74,74,77,76,74,74,72,74,
            76,-1,74,-1,72,-1,69,-1,
            81,81,84,82,81,81,79,81,
            84,84,88,86,84,-1,82,-1,
            81,81,84,82,81,-1,79,-1,
            77,76,74,72,74,-1,-1,-1,
            74,74,77,76,74,77,79,81,
            82,81,79,77,76,-1,74,-1,
            77,77,81,84,82,-1,81,-1,
            79,77,76,74,72,-1,74,-1,
            86,-1,84,-1,82,-1,81,-1,
            79,-1,77,-1,76,-1,74,-1,
            74,74,77,76,74,-1,72,-1,
            74,-1,-1,-1,69,-1,72,-1,
        },
        {   // 10: KING GEAR - THE TYRANT'S CROWN
            75,-1,79,-1,84,-1,79,-1,
            80,-1,79,-1,75,-1,74,-1,
            72,-1,75,-1,79,-1,75,-1,
            74,-1,75,-1,74,-1,-1,-1,
            75,75,79,-1,84,-1,79,-1,
            80,80,84,-1,87,-1,84,-1,
            86,-1,84,-1,80,-1,79,-1,
            79,-1,75,-1,74,-1,-1,-1,
            75,-1,79,-1,84,-1,88,-1,
            87,-1,84,-1,80,-1,79,-1,
            84,-1,80,-1,79,-1,75,-1,
            74,-1,79,-1,82,-1,79,-1,
            75,75,79,84,87,-1,84,-1,
            80,80,79,75,74,-1,71,-1,
            72,72,75,79,84,-1,79,-1,
            75,-1,-1,-1,79,-1,84,-1,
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
        {   // 6: BRAMBLEBACK - THORN BACK CHARGE (harmony: root-derived third/fifth stabs)
            76,-1,-1,-1,79,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            71,-1,-1,-1,74,-1,-1,-1,
            71,-1,-1,-1,74,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            71,-1,-1,-1,74,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            71,-1,-1,-1,74,-1,-1,-1,
            73,-1,-1,-1,76,-1,-1,-1,
            69,-1,72,-1,72,-1,69,-1,
            71,-1,74,-1,74,-1,71,-1,
            73,-1,76,-1,76,-1,73,-1,
            71,-1,74,-1,74,-1,71,-1,
        },
        {   // 7: VOLTCLAW - CAPACITOR PANIC (harmony: root-derived third/fifth stabs)
            72,-1,-1,-1,76,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
            68,-1,-1,-1,72,-1,-1,-1,
            70,-1,-1,-1,74,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
            67,-1,-1,-1,71,-1,-1,-1,
            68,-1,-1,-1,72,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
            68,-1,-1,-1,72,-1,-1,-1,
            70,-1,-1,-1,74,-1,-1,-1,
            67,-1,-1,-1,71,-1,-1,-1,
            68,-1,-1,-1,72,-1,-1,-1,
            70,-1,-1,-1,74,-1,-1,-1,
            72,-1,-1,-1,76,-1,-1,-1,
        },
        {   // 8: GALEHAWK - TEMPEST DIVE (harmony: root-derived third/fifth stabs)
            69,-1,-1,-1,72,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            74,-1,-1,-1,77,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            66,-1,-1,-1,69,-1,-1,-1,
            74,-1,-1,-1,77,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            69,-1,-1,-1,72,-1,-1,-1,
            76,-1,-1,-1,79,-1,-1,-1,
            74,-1,-1,-1,77,-1,-1,-1,
            66,-1,69,-1,69,-1,66,-1,
            74,-1,77,-1,77,-1,74,-1,
            76,-1,79,-1,79,-1,76,-1,
            69,-1,72,-1,72,-1,69,-1,
        },
        {   // 9: FORGEMASTER - FLYWHEEL WARDEN (harmony: root-derived third/fifth stabs)
            65,-1,-1,-1,69,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            61,-1,-1,-1,65,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            60,-1,-1,-1,64,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            61,-1,-1,-1,65,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            60,-1,64,-1,64,-1,60,-1,
            61,-1,65,-1,65,-1,61,-1,
            63,-1,67,-1,67,-1,63,-1,
            65,-1,69,-1,69,-1,65,-1,
        },
        {   // 10: KING GEAR - THE TYRANT'S CROWN (harmony: root-derived third/fifth stabs)
            63,-1,-1,-1,67,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            66,-1,-1,-1,70,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            61,-1,-1,-1,65,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            68,-1,-1,-1,72,-1,-1,-1,
            66,-1,-1,-1,70,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            61,-1,-1,-1,65,-1,-1,-1,
            63,-1,-1,-1,67,-1,-1,-1,
            65,-1,-1,-1,69,-1,-1,-1,
            66,-1,-1,-1,70,-1,-1,-1,
        },
    };

    // v2.3-beta22: the main theme's build-up staging (see header).
    // v2.3-beta24: the same functions now also carry the CLIMB —
    // for a zone track rendered at a tier, they return the tier's
    // layer gain and phrase gates (the lead's bar gates live here:
    // tier 1 hears only the opening phrase, steps 0-31; tier 2
    // hears three phrases of four, steps 0-95; tiers 3-4 the whole
    // line; the harmony at tier 1 visits only even bars). The main
    // theme keeps its beta22 staging verbatim, the sub-boss battle themes (and
    // any tier -1 render) gets a flat 1 — so the specials render
    // byte-identically to before, and a zone at tier 3 (index 2)
    // renders with the exact staging values beta18 shipped.
    private static float envLead(int t, int tier, int s) {
        if (t == MUSIC_MAIN || t == MUSIC_KING) {   // v2.3-beta25: the King's theme builds across its loop on the main theme's staging (a free-running build — deliberately NOT coupled to his phases; if loop and fight drift, the music is still whole)
            if (s < 16) return 0f;        // harp + violins alone
            if (s < 32) return 0.55f;     // the theme, stated softly
            if (s < 64) return 0.8f;
            return 1f;                    // full statement
        }
        if (tier == 0) return s < 32 ? TIER_LEAD_GAIN[0] : 0f;
        if (tier == 1) return s < 96 ? TIER_LEAD_GAIN[1] : 0f;
        if (tier > 1) return TIER_LEAD_GAIN[tier];
        return 1f;
    }
    private static float envHarm(int t, int tier, int s) {
        if (t == MUSIC_MAIN || t == MUSIC_KING) {   // v2.3-beta25: the King's build (see envLead)
            if (s < 16) return 0f;
            if (s < 32) return 0.5f;
            return 1f;
        }
        if (tier == 0) return (s / 8) % 2 == 0 ? TIER_HARM_GAIN[0] : 0f;   // fragments: even bars only
        if (tier > 0) return TIER_HARM_GAIN[tier];
        return 1f;
    }
    private static float envBass(int t, int tier, int bar) {
        if (t == MUSIC_MAIN || t == MUSIC_KING) {   // v2.3-beta25: the King's build (see envLead)
            if (bar < 2) return 0f;
            if (bar < 4) return 0.5f;
            if (bar < 8) return 0.75f;
            return 1f;
        }
        if (tier >= 0) return TIER_BASS_GAIN[tier];
        return 1f;
    }

    /** v2.3-beta22: one sustained violin note into the mix — softened
     *  saw with a slow bow attack, a short release, and vibrato that
     *  blooms in after the attack, the way a string line sings. */
    private static void addViolin(double[] mix, int total, int start, int len, double f, float gain, int sr) {
        double phase = 0;
        for (int i = 0; i < len; i++) {
            double tt = i / (double) sr;
            double vib = tt > 0.25 ? 1.0 + 0.0045 * Math.sin(2 * Math.PI * 5.2 * (tt - 0.25)) : 1.0;
            phase += f * vib / sr;
            double ph = phase - Math.floor(phase);
            double saw = Math.tanh(1.5 * (ph * 2 - 1));
            double env = Math.min(1, tt / 0.22) * Math.min(1, (len - i) / (sr * 0.12));
            mix[(start + i) % total] += saw * env * gain;
        }
    }

    // v2.2 (CODE_REVIEW SHOULD-4): synchronized — the snb-music-gen thread
    // and playMusic can both reach the render for the same buffer; without
    // the guard they could double-render it concurrently. The loser now
    // just finds the buffer already filled. (The name stays zone() — the
    // render entry for the two specials, and the safety net that routes
    // a bare zone id to its TIER_DEFAULT buffer.)
    // v2.3-beta24: the render itself lives in renderTrack(t, tier);
    // zone tracks are cached per (zone, tier) in the tier LRU by
    // zoneTier(), the specials keep their single trackBuf slots.
    private synchronized short[] zone(int t) {
        if (t >= MUSIC_MAIN) {
            if (trackBuf[t] != null) return trackBuf[t];
            return renderTrack(t, -1);
        }
        return zoneTier(t, TIER_DEFAULT);
    }

    /** v2.3-beta24: the (zone, tier) buffer — the tier LRU's front
     *  door. A hit refreshes the entry's recency stamp; a miss
     *  renders, caches, and evicts down to TIER_CACHE_CAP. */
    synchronized short[] zoneTier(int z, int tier) {
        if (z < 0 || z >= MUSIC_MAIN) return zone(z);
        tier = Math.max(0, Math.min(NTIERS - 1, tier));
        int idx = z * NTIERS + tier;
        short[] b = tierBuf[idx];
        if (b != null) { tierUse[idx] = ++tierClock; return b; }
        b = renderTrack(z, tier);
        tierBuf[idx] = b;
        tierUse[idx] = ++tierClock;
        evictTierCache();
        return b;
    }

    /** v2.3-beta24: trim the tier LRU to TIER_CACHE_CAP, coldest
     *  first — but never a buffer the mixer holds (the streaming
     *  loop or the pending swap): evicting one of those would only
     *  force a re-render of what is audibly playing. If everything
     *  cached is in the mixer's hands the cache rides over the cap
     *  until a later insert can trim it. */
    private void evictTierCache() {
        int n = 0;
        for (short[] b : tierBuf) if (b != null) n++;
        while (n > TIER_CACHE_CAP) {
            int lru = -1;
            for (int i = 0; i < tierBuf.length; i++) {
                if (tierBuf[i] == null) continue;
                if (tierBuf[i] == musicBuf || tierBuf[i] == pendingMusicBuf) continue;
                if (lru < 0 || tierUse[i] < tierUse[lru]) lru = i;
            }
            if (lru < 0) return;
            tierBuf[lru] = null;
            n--;
        }
    }

    /** Render track t's loop. tier is the CLIMB tier (0..3) for a
     *  zone track, or -1 for the specials (no tier staging — the
     *  main theme's beta22 build-up lives in the env functions, the
     *  the sub-boss battle themes render flat; the King's builds
     *  like the main theme's). Callers own the caching: zone()
     *  stores the specials into trackBuf, zoneTier() stores zone
     *  buffers into the tier LRU. Only called with the Snd monitor
     *  held (from the two synchronized entries above). */
    private short[] renderTrack(int t, int tier) {
        int steps = T_LEAD[t].length;
        int bars = steps / 8;
        double stepDur = 60.0 / T_TEMPO[t] / 2.0;
        int per = (int) (sr * stepDur);
        int total = per * steps;
        double[] mix = new double[total];
        // lead: soft square (saw for the castle) with a per-note envelope.
        // v2.3-beta24: at tier 4 every note is rendered twice — the
        // line itself and its octave double at TIER_LEAD_OCT — the
        // arrangement leaning forward into the boss gate.
        for (int s = 0; s < steps; s++) {
            int m = T_LEAD[t][s];
            if (m < 0) continue;
            float lg = envLead(t, tier, s);
            if (lg <= 0f) continue;   // a gated phrase (tiers 1-2, the main theme's intro)
            int passes = tier == 3 ? 2 : 1;
            for (int p = 0; p < passes; p++) {
                double f = mf(m + (p == 1 ? 12 : 0));
                int len = (int) (per * 0.92);
                for (int i = 0; i < len; i++) {
                    double ph = (i * f / sr) % 1.0;
                    double v = T_LEAD_WAVE[t] == 1
                            ? Math.tanh(1.6 * (ph * 2 - 1))
                            : Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                    double env = Math.min(1, i / (sr * 0.01)) * (1 - 0.45 * (i / (double) len));
                    mix[(s * per + i) % total] += v * env * T_LEAD_GAIN[t] * lg * (p == 1 ? TIER_LEAD_OCT : 1.0);
                }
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
                double ph = (i * f / sr) % 1.0;
                double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                double env = Math.min(1, i / (sr * 0.02)) * Math.min(1, (len - i) / (sr * 0.05));
                mix[(s * per + i) % total] += tri * env * T_HARM_GAIN[t] * envHarm(t, tier, s);
            }
        }
        // v2.3-beta24 tier 4: the harmony OSTINATO — each bar's own
        // harmony pitch (its first note) pulses on the bar's even
        // steps as short triangle stabs under the line: a counter-
        // rhythm built from the track's own harmony table, leaning
        // the arrangement forward. Bars with no harmony note skip.
        if (tier == 3) {
            for (int bar = 0; bar < bars; bar++) {
                int hm = -1;
                for (int k = 0; k < 8; k++) if (T_HARM[t][bar * 8 + k] >= 0) { hm = T_HARM[t][bar * 8 + k]; break; }
                if (hm < 0) continue;
                double f = mf(hm);
                int len = (int) (per * 0.45);
                for (int q = 0; q < 8; q += 2) {
                    int s0 = (bar * 8 + q) * per;
                    for (int i = 0; i < len; i++) {
                        double ph = (i * f / sr) % 1.0;
                        double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                        double env = Math.min(1, i / (sr * 0.02)) * Math.min(1, (len - i) / (sr * 0.05));
                        mix[(s0 + i) % total] += tri * env * T_HARM_GAIN[t] * TIER_HARM_OST;
                    }
                }
            }
        }
        // bass: per-bar roots in the track's style
        for (int bar = 0; bar < bars; bar++) {
            float bGain = envBass(t, tier, bar);
            if (bGain <= 0f) continue;   // beta22: the main theme's first two bars have no bass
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
                    double ph = (i * f / sr) % 1.0;
                    double tri = ph < 0.5 ? (ph * 4 - 1) : (3 - ph * 4);
                    double sq = Math.tanh(2.0 * Math.sin(2 * Math.PI * ph));
                    double env = Math.min(1, i / (sr * 0.008)) * (1 - 0.3 * (i / (double) len));
                    mix[(s * per + i) % total] += (tri * 0.7 + sq * 0.3) * env * 0.30 * bGain;
                }
            }
        }
        // drums: kick, hats, and (FULL kits) a backbeat snare. This is
        // the ONLY consumer of rnd, in step order, so the offline port
        // in render_score.py reproduces the noise sample-for-sample.
        // v2.3-beta24: the kit is staged by tier (zone tracks only —
        // at tier 3 (index 2) and for the specials every condition
        // below reduces to the beta18/beta22 behaviour verbatim):
        // tier 1 keeps a lone soft kick per bar, tier 2 is a half kit
        // (the track's own kick pattern, hats at 0.6, no snare — for
        // the SOFT-kit caverns that pattern is the bar-top kick
        // alone, so the climb stays monotone there too), tier 4 adds
        // driving hats on the even steps and a push kick on each
        // bar's last step on top of the track's own kit.
        Random rnd = new Random(4242 + t);
        boolean orch = (t == MUSIC_MAIN);   // beta22 build-up gates, main theme only
        for (int s = 0; s < steps; s++) {
            int kit = T_DRUM[t];
            int inBar = s % 8;
            boolean kickHit = tier == 0 ? inBar == 0
                    : (inBar == 0 || (kit != DRUM_SOFT && inBar == 4));
            if (kickHit && (!orch || s >= 32)) {
                int len = (int) (sr * 0.09);
                double ph = 0;
                for (int i = 0; i < len; i++) {
                    double f = 120 - 70 * (i / (double) len);
                    ph += f / sr;
                    mix[(s * per + i) % total] += Math.sin(2 * Math.PI * ph) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.28 : 0.32) * (tier == 0 ? 0.7 : 1.0);
                }
            }
            if (tier == 3 && inBar == 7) {
                // tier 4: the push kick — each bar shoves into the next
                int len = (int) (sr * 0.09);
                double ph = 0;
                for (int i = 0; i < len; i++) {
                    double f = 120 - 70 * (i / (double) len);
                    ph += f / sr;
                    mix[(s * per + i) % total] += Math.sin(2 * Math.PI * ph) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.28 : 0.32) * 0.8;
                }
            }
            if (kit == DRUM_FULL && (inBar == 2 || inBar == 6) && tier != 0 && tier != 1 && (!orch || s >= 64)) {
                int len = (int) (sr * 0.07);
                double ph = 0;
                for (int i = 0; i < len; i++) {
                    double d = 1 - i / (double) len;
                    ph += 190.0 / sr;
                    mix[(s * per + i) % total] += (rnd.nextDouble() * 2 - 1) * d * d * 0.16
                            + Math.sin(2 * Math.PI * ph) * d * 0.10;
                }
            }
            if (s % 2 == 1 && tier != 0 && (!orch || s >= 16)) {
                int len = (int) (sr * 0.03);
                for (int i = 0; i < len; i++)
                    mix[(s * per + i) % total] += (rnd.nextDouble() * 2 - 1) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.05 : 0.10) * (orch && s < 64 ? 0.6 : 1.0) * (tier == 1 ? 0.6 : 1.0);
            }
            if (tier == 3 && s % 2 == 0) {
                // tier 4: driving hats on the off-steps too
                int len = (int) (sr * 0.03);
                for (int i = 0; i < len; i++)
                    mix[(s * per + i) % total] += (rnd.nextDouble() * 2 - 1) * (1 - i / (double) len) * (kit == DRUM_SOFT ? 0.05 : 0.10) * 0.65;
            }
        }
        // v2.3-beta22 ORCHESTRA LAYER — main theme only: a harp and a
        // violin section join the chiptune band. The harp arpeggiates
        // the theme's own chord progression (T_BASS[5]; bar 9 is the
        // A-minor bar, third flattened) in a flowing up-and-over
        // pattern; the violins sustain each bar's third and fifth,
        // legato into the next bar, and in the full section (bars
        // 9–16) they double the lead line itself.
        if (orch) {
            int[] pat = {0, 1, 2, 3, 2, 3, 1, 2};
            for (int s = 0; s < steps; s++) {
                int bar = s / 8;
                int root = T_BASS[t][bar];
                int third = (bar == 8) ? 3 : 4;
                int[] tones = {0, third, 7, 12};
                double f = mf(root + 24 + tones[pat[s % 8]]);
                float hg = s < 16 ? 0.20f : s < 32 ? 0.17f : s < 64 ? 0.14f : 0.11f;
                int len = per * 2;
                for (int i = 0; i < len; i++) {
                    double ph = (i * f / sr) % 1.0;
                    double v = Math.sin(2 * Math.PI * ph) + 0.5 * Math.sin(4 * Math.PI * ph) + 0.22 * Math.sin(6 * Math.PI * ph);
                    double env = Math.exp(-(i / (double) sr) * 7.0);
                    mix[(s * per + i) % total] += v * env * hg;
                }
            }
            for (int bar = 1; bar < bars; bar++) {
                int root = T_BASS[t][bar];
                int third = (bar == 8) ? 3 : 4;
                float vg = bar < 4 ? 0.055f : bar < 8 ? 0.085f : 0.10f;
                addViolin(mix, total, bar * 8 * per, per * 9, mf(root + 24 + third), vg, sr);
                addViolin(mix, total, bar * 8 * per, per * 9, mf(root + 24 + 7), vg, sr);
            }
            for (int s = 64; s < steps; s++) {
                int m = T_LEAD[t][s];
                if (m < 0) continue;
                addViolin(mix, total, s * per, (int) (per * 0.92), mf(m), 0.075f, sr);
            }
        }
        // wrap-around echo where the arrangement asks for space.
        // v2.3-beta24: the echo is staged by tier — tier 1 opens it
        // up (more air; a floor for the dry zones, so the suspense
        // has somewhere to ring), tier 2 a touch more than the
        // track's own, tier 4 tightens it (less wash, a step closer:
        // rhythmic pressure instead of space). Tier 3 (index 2) and
        // the specials use the track's own values verbatim.
        float echoG = T_ECHO[t];
        int echoSteps = T_ECHO_STEPS[t];
        if (tier == 0) echoG = echoG > 0f ? echoG * 1.5f : 0.15f;
        else if (tier == 1) echoG *= 1.25f;
        else if (tier == 3) { echoG *= 0.8f; echoSteps = Math.max(1, echoSteps - 1); }
        if (echoG > 0f) {
            double[] echo = mix.clone();
            int dly = per * echoSteps;
            for (int i = 0; i < total; i++) mix[i] += echo[(i - dly + total) % total] * echoG;
        }
        short[] out = new short[total];
        for (int i = 0; i < total; i++) {
            double v = mix[i];
            if (v > 0.85) v = 0.85; else if (v < -0.85) v = -0.85;
            out[i] = (short) (v * 30000);
        }
        if (t >= MUSIC_MAIN) trackBuf[t] = out;   // zone tiers are cached by zoneTier()
        return out;
    }

}
