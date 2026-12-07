# Mata Bros — Full Codebase Review for the Friends Beta

**Scope:** read-only audit of the v2.1 codebase (main head `266bf00`, versionName 2.1 / versionCode 29) — `GameView.java` (15,500 lines), `MainActivity.java` (536), `Snd.java` (356), `NotifListener.java` (119), `build.sh`, `AndroidManifest.xml`, resources, and the harness suite. No code was changed. Every "dead" / "unused" claim below was grep-verified across all four Java files.

**Goal this audit serves:** Jeff ships a sideloaded beta to friends for debug testing. Items are graded for *that* audience: non-Jeff users, unknown phones, no tolerance for a launcher that misbehaves.

---

## 0. Baseline

All **nine** harness scripts pass (the brief said eight; `verify_beatability.py` is the ninth — the P2 VERIFY gate):

| Harness | Result |
|---|---|
| verify_gen | PASS |
| verify_ai | PASS |
| verify_migration | PASS |
| verify_enemy_physics | PASS |
| verify_gear | PASS |
| verify_boot | PASS |
| verify_editor | PASS |
| verify_beatability | PASS (20/20 levels, 5/5 rooms) |
| verify_help | PASS |

**Papercut found while establishing the baseline:** `verify_boot.py`, `verify_beatability.py`, and `verify_help.py` open `app/src/...` by relative path and die with `FileNotFoundError` when run from `hidden_files/`; the other six run from anywhere. Standardise on a script-relative project root (see SHOULD-7).

**The codebase's overall health is genuinely good.** The draw path is near-zero-allocation, every parser input I probed is clamped, the crash guard is real, and there is exactly **one** zero-caller method in 15,500 lines. The beta risks are concentrated in a handful of specific places, listed as MUST below.

---

## 1. Correctness / crash risk

### 1.1 The crash guard is strong where it looks — and blind in three places

Covered: `onDraw` (`GameView.java:6045`) and `onTouchEvent` (`:9174`) are thin wrappers catching `Throwable` into `onGameCrash` (`:6330`), which records a strike and enters Safe Mode. `MainActivity.installCrashHandler` (`MainActivity.java:110`) is a process-wide uncaught-exception handler: records exception *class name only* + timestamp, relaunches at most 3× per 5 minutes, then lets the process die. That design is sound.

Blind spots:

1. **The deferred-init thread (`snb-init`) has no guard at all — the audit's top correctness finding.** `startDeferredInit` (`GameView.java:2533`) decodes ~111 MB of bitmaps and runs `queryApps()` in a bare thread body. `decode()` (`:2503`) catches only `Exception`. An `OutOfMemoryError` (an `Error`, not an `Exception`) — or any `Throwable` from `queryApps()` — kills the thread silently. `applyDeferredInit` never posts, `deferredInitDone` stays `false` forever, and because `refreshApps` is gated on that flag (`:2685`-region logic, "the deferred swap-in owns the first app list"), the game is left **permanently half-initialised**: placeholder-block heroes, no app list, no recovery short of process restart, and *no crash record anywhere* — the draw/touch guards never fire because nothing throws on those paths. On Jeff's phone this never happens; on a friend's 2–3 GB phone, decoding 111 MB of bitmaps at first launch is exactly where an OOM would land. → **MUST-2.**
2. **The uncaught handler is installed in `MainActivity.onCreate`.** A process started by the `NotifListener` service before the activity ever runs has only the system default handler. Low impact (the listener's own methods are all `try/catch (Exception ignored)`), but the "crash_count" record will silently miss listener-first crashes.
3. **A throw inside the `GameView` constructor defeats Safe Mode entirely.** The constructor reads dozens of prefs with typed getters (`:2375` ff.). A wrong-type value under any key (none is known to exist — all writes use matching types, and `verify_boot` locks the session keys) throws `ClassCastException` out of `MainActivity.onCreate` before any GameView exists; the relaunch cap (3×/5 min) stops a loop, but the app is then dead until the user clears data. Theoretical, listed for completeness; no fix recommended beyond knowing it.

### 1.2 Races

- **Editor autosave flag race (real, low impact).** `writeDraftAsync` (`GameView.java:~3896`) guards re-entry with the plain (non-`volatile`) boolean `edDraftWriting`, set `false` at the end of the writer thread. Cross-thread visibility is not guaranteed: the UI thread can spin on a stale `true` (drafts silently stop saving) — and the sync writer (`writeDraftNow`, `:~3880`) and the async writer write to the **same** `level_N.draft.tmp` filename, so two live writers can interleave one tmp file. Worst case is a corrupted *draft*; the saved level is never touched, and `checkDraftResume` deletes an unparseable draft quietly. Impact: a lost editing session, not lost data. → **SHOULD-2.**
- **`Snd` music-gen race (benign).** `Snd.start()` (`Snd.java:100`) spawns an untracked thread rendering all five zone loops into `zoneBuf[]`, while `playMusic` → `zone(z)` (`Snd.java:151` / `:285`) can render the same buffer concurrently under `musicLock` — a lock the gen thread doesn't hold. Double render of identical content; the loser overwrites with equivalent samples. Harmless, but one `synchronized` makes it go away. → **SHOULD-4.**
- **Deferred-init vs. surface lifecycle: clean.** The swap-in is posted to the view (queued safely pre-attach), applied on the UI thread, and double-apply is fenced by `deferredInitDone`. Bitmap fields are only written by `loadArt` (fallback) or `applyDeferredInit`, never concurrently in practice.

### 1.3 Save / prefs integrity

- All progress writes use `apply()`; the crash handler's dying write uses `commit()` correctly. Session snapshot keys are exactly the five the v1.7 cold-boot clears (harness-locked).
- Custom-level files are app-private, written via tmp-file + rename (atomic enough). `fileWorldW` (`GameView.java:~4030`) reads a whole file with a single `read()` into an `(int) f.length()` buffer — app-private files only, and every caller fail-softs to defaults; note it, don't fix it now.
- `NotifListener.persist()` stores counts as `"pkg=count;…"` — package names only, no notification content is ever persisted. Good.

### 1.4 Lifecycle / resources

- `Snd.stop()` stops and releases both `AudioTrack`s and joins the mixer (120 ms join vs. ~46 ms blocking-write chunks — adequate). Zone PCM buffers (~3.6 MB total) are retained for the process lifetime by design. No leak found.
- `AppWidgetHost.startListening()` runs in `onCreate`; `stopListening()` only in `onDestroy` (`MainActivity.java:419` / `:532`). For a HOME activity that may live for weeks this is the documented pattern's grey zone — the host keeps listening while the activity exists, which *is* the intent for a launcher. No change recommended; noted so nobody "fixes" it into breaking the billboard.
- `pkgRx` receiver is registered in `onCreate` and unregistered in `onDestroy` — paired correctly. It listens only for protected system broadcasts (`PACKAGE_ADDED/REMOVED`), so the missing exported-flag is not a hole.
- **The one true lifecycle problem is the window flag — see MUST-1.**

---

## 2. Dead code & leftovers

Grep-verified across all sources (call-site counts, not vibes):

- **`lerpCol` (`GameView.java:3175`) is the only zero-caller method in the codebase.** One occurrence: its own declaration. Delete it. → **SHOULD-5.**
- **No unreferenced drawables.** All 121 files in `drawable-nodpi/` are referenced by resource ID (the earlier v0.97 cleanup really did delete the `hero_*` set; `drawHeroCode` / string-map hero code / PAX STYLE are *gone* — only explanatory comments remain at `:511`, `:9643`, `:13003`). The 10 hero `walk1/walk2` frames (~0.48 MB) survive only as fallback/static-surface frames after the v1.5 animation pass — near-dead, but wired into the fallback chain; removing them is risk for ~0.5 MB. → **LATER.**
- **One dead manifest entry:** `<package android:name="com.android.vending"/>` in `<queries>` (`AndroidManifest.xml`) — no code path references it. Harmless; remove for cleanliness. → **SHOULD-5.**
- **Permissions are all live:** `VIBRATE` (haptics), `INTERNET` (weather only, §4), `READ_CALENDAR` (signpost), `PACKAGE_USAGE_STATS` (app ordering) — each has a working feature and a fail-soft path. No unused imports of consequence (javac build is warning-tolerant; a spot check found none that matter).
- **Duplicated logic (known, deliberate):** the LObj→runtime conversion exists twice — course build (`:~5472`) and room build (`:~5770`) — ~15 parallel `case`s including the gear-gate clamp in both. A merge is a classic regression farm and the harnesses don't cover equivalence of the pair. → **LATER.**
- **The migration machinery is "dead" only for fresh installs.** `isSeededEquivalent` + `isV13SeededEquivalent` + `isV15SeededEquivalent` (`:3965`, `:4056`, `:4070`), the `genSecrets`/`genBosses`/`genBossesD`/`genTubes` reproduction flags (`:912`), the v0.5 level-1 wipe and the `designs_v09` wipe (`:2478`, `:2491`) can never trigger for a friend's fresh install — but they are **load-bearing for Jeff's existing save** and cost nothing at runtime once their one-time flags are set. Deleting them before or during the beta risks the one save that matters, for zero user-visible gain. → **LATER**, with a "minimum supported upgrade version" decision after the beta.

---

## 3. Performance / battery

- **Decoded-bitmap residency is the perf story: ≈111 MB.** Measured from the shipped files: 115 PNGs decode to 63.2 MB RGBA + 6 JPGs (1080×1920) to 47.5 MB. The deferred-init thread decodes **everything** — all 5 zone backgrounds + map, all 5 heroes × (4 base + ~9 anim) frames, all 5 portraits, all 37 boss poses, all clouds — and nothing is ever recycled or downsampled. Boss poses are 512-tall sources drawn at 5.3–7.9 cells; zone BGs are full-screen and correctly sized. 111 MB is comfortable on a modern flagship and a genuine OOM/heap-pressure risk on low-end hardware (compounding MUST-2). A decode-on-demand or `inSampleSize` pass for off-zone/off-boss art is the single biggest robustness win available. → **SHOULD-1.**
- **Per-frame allocations: essentially solved.** Region scan of the draw path (lines 6300–9200) finds 2 `new ArrayList`, 1 `new Paint`, 4 `new float[]` — consistent with the v0.99 audit's claim. Field-level `RectF` scratch objects (71 pre-allocated in the field block) are the pattern used instead. No work needed.
- **The render loop** runs `invalidate()` at display rate whenever visible and not behind a frozen modal (`scheduleNextFrame`, `:6068`); frozen modals settle to 1 Hz, hidden = stopped. On 120 Hz phones that's 120 full-scene redraws/sec on the start/map screens (teasers keep them unfrozen by design). Acceptable for a game; the battery problem is not the loop, it's that the screen is never allowed to turn off — **MUST-1**.
- **`refreshApps` does a full `queryApps()` on the main thread** (`GameView.java:~2860`), triggered by the package receiver (forced) and every host resume (1.5 s throttle for the non-forced path). On a phone with 200+ apps this is a visible hitch risk at exactly the moment a friend returns home. → **SHOULD-3.**
- **Editor scaling:** object lists are capped (600/level by the parser; stamps/fills cap their own output), the library search is a linear scan over ~100 entries — nothing scales badly.

---

## 4. Privacy / security — **verdict: clean, with one disclosure owed**

- **Notification listener (`NotifListener.java`, 119 lines):** reads each notification's package, app label, `EXTRA_TITLE`, `EXTRA_TEXT`/`EXTRA_BIG_TEXT`, and post time. Text lives **only in a 15-entry in-memory ring**; only per-package *counts* are persisted (package names + integers). Nothing is logged, nothing is transmitted — the class has no network code at all. The in-game MAIL panel renders title+text on the map screen, which is the feature working as designed (and is behind the phone's own lock). **What a friend must be told before enabling it** (Android's own consent screen says most of this, but the beta notes should too): *the game can read the text of all your notifications; it keeps the latest 15 in memory on this phone only, shows them in its MAIL panel, and never sends them anywhere.* → **MUST-6 (disclosure, not code).**
- **INTERNET is weather-only — verified.** Exactly two URL constructions exist (`GameView.java:3081`, `:3095`): Open-Meteo geocoding + forecast. The only data sent is the city string the user typed and the resulting lat/lon. Default city is `""` — no location is baked in, no GPS permission exists. The two `example.com` references (`:2796`, `:6432`) are intent-resolution probes for the default browser; nothing is ever fetched from them. No analytics, no ads, no crash reporting leaves the device (crash records are class names in local prefs).
- **Logging:** `Log.i/w("SNB", …)` at 9 sites — migration events and route-generator warnings. No user data, no package lists, no notification content. Clean.
- **Exported surface:** `MainActivity` is `exported=true` (required for HOME/LAUNCHER), `NotifListener` is `exported=false` behind `BIND_NOTIFICATION_LISTENER_SERVICE`. No content providers, no deep links, no file providers. Minimal.
- **Level-code import (clipboard → JSON): the parser is a seatbelt with one hole.** `parseCustomRoot` caps objects at 600, clamps type to 0..28, width per type, and (on the import path, `clamp=true`) x/y to the world; every downstream `variant` use I checked is clamped at the use site (enemy kind `:5905`, gear-gate index `:5474`/`:5772`, chest reward in `addChestR`, door roomId). Version is gated 1..4 with a plain-language rejection. **The hole:** `onImportCodeText` (`:1560`) inflates the gzip stream into an unbounded `ByteArrayOutputStream` (`:1574`) on the UI thread. A crafted or corrupted "code" (a zip bomb pasted from anywhere) inflates until OOM — the uncaught handler would relaunch the app, but a friend experiences "the game crashed when I pasted that code." Legit codes are ~4–8 KB. → **MUST-3** (cap the inflated size, fail with the existing "damaged" toast).

---

## 5. Beta readiness

### 5.1 Signing & distribution (process, not code — but beta-critical)

`build.sh` signs with `${NEXUS_KEYSTORE:-$HOME/android-dev/debug.keystore}` (password `android`) and **auto-generates a fresh keystore if the file is missing**. Consequences friends will hit:

- Every beta APK must be signed with **the same keystore** or Android refuses the update and the friend must uninstall — **wiping all progress** (uninstall deletes prefs + custom levels). If this VM's `~/android-dev/debug.keystore` is ever lost or a build runs on another machine, the beta breaks for everyone at once. Back the keystore up and pin it before the first friend build ships. → **MUST-5.**
- Debug-signed sideloads trigger Play Protect's "app not scanned" flow and the per-source "install unknown apps" grant. Friends need a one-paragraph install guide (download in Chrome → open → allow → install anyway). Expect one support ping per friend at this step.
- versionCode is stamped inline in `build.sh` (`--version-code 29 --version-name 2.1`); the v1.7 cold-boot rule means every beta update greets testers at the loading screen with progress intact — good, and worth telling them so nobody reports it as a bug.

### 5.2 First run for a non-Jeff user

- Onboarding is 3 cards, **skippable** (SKIP + ✕ on every card, `touchOnboarding` `:10140`), and nothing is forced: card 1 *offers* the HOME role, card 2 *offers* notification settings, card 3 is the cast picker. Every permission is ask-in-context later, too (calendar is tap-to-enable on its signpost; usage access via the APP ORDER settings row; the widget is opt-in in Settings). Without each grant the game degrades honestly (A–Z app order, no badges, no calendar line, no weather until a city is typed). This part is genuinely beta-ready.
- **The HOME commitment is the gap.** Onboarding pushes "MAKE IT YOUR HOME" first, but **nothing anywhere in the game explains how to stop being the home app** — no Settings row, no HELP line (grep for an exit path: zero hits). A friend who sets it, dislikes it, and can't find the way back has to Google "how to change default home app Android" — or just uninstalls and is lost as a tester. Android's path (Settings → Apps → Default apps → Home app) must be in the beta notes, and ideally one line in HELP → SYSTEMS. → **MUST-4.**
- Friends can also test *without* setting HOME at all (the LAUNCHER intent works as a normal app) — the beta notes should offer that as the low-commitment path.
- Safe Mode is discoverable two ways (it announces itself after strikes; Settings → SAFE MODE TEST → TRY) and its screen offers time/date/dock/RESTART — adequate.
- **Jeff-specific assumptions: essentially none left.** Weather has no baked-in city; app defaults resolve from the *device's* dialer/SMS/camera/browser with Google/Samsung package guesses as fallback (`:~2796`); usage ordering is the friend's own stats. The credits line names Jeff and the boys — that's authorship, not an assumption.

### 5.3 The battery item (also §3)

`MainActivity.onCreate` sets `FLAG_KEEP_SCREEN_ON` (`MainActivity.java:73`) and **nothing ever clears it**. While Mata Bros is the foreground HOME app — i.e., whenever a friend is sitting on their home screen — the display will never time out. Combined with the always-animating start screen, a phone left face-up on a desk drains at full display brightness indefinitely (plus OLED burn-in risk on the static deck). For Jeff's own use this may have been invisible (he's in and out of the app all day); for friends it is the single most likely "your game killed my battery" report. → **MUST-1.**

---

## 6. Known-issue candidates for the beta notes page

Collected from README version sections, `hidden_files/BUILD_NOTES.md`, and the design docs' honesty sections:

1. **AUTO's full 20-level campaign has never completed a run on a real phone.** Feasibility is static-gate-proven (20/20) and budget-checked, but no end-to-end dynamic run exists (BUILD_NOTES, v2.0 note). Where it walls is a live finding the results card reports. *Ask beta testers to run it at 2× and report the wall level.*
2. **Galehawk's defeat frame** reads flattened/dark vs. the rest of his set (art pass flag) — cosmetic, first regen candidate.
3. **Gearbeard's pound pose** reads as a dive-bomb rather than a flat underside slam; **Leo's skid** has his foot-thrusters lit (reads as rocket braking); **Gearbeard's fall** is on his side. All flagged in the animation WIRING notes; all play fine.
4. **Level codes are one-way across versions:** a v4-format custom (anything saved by ≥v1.9) cannot be opened by an older build — the older build says so plainly, but friends on mixed versions can't share codes backward.
5. **Notification badge counts are approximate** — the listener increments on post and clears a package wholesale on removal (§1/§4); badges can drift from the shade until the listener reconnects and reseeds.
6. **Mid-run session restore is intentionally not a thing** (v0.99 design): force-kill mid-level → you restart the level fresh. Friends may file this as a bug; the notes should pre-answer it.
7. **Weather does nothing until a city is typed** (Settings → WEATHER CITY). By design (no GPS), but it reads as broken if nobody says so.
8. **README.md:911** still carries a v0.1-era "Not yet: sound/music, widget hosting…" line that contradicts shipped features — repo-facing hygiene; fix before friends read the repo. → **SHOULD-6.**

---

## 7. Cleanup plan for the cleanup build

### MUST — beta blockers (6)

| # | Item | Anchor | Effort |
|---|---|---|---|
| MUST-1 | Remove `FLAG_KEEP_SCREEN_ON` (or scope it to active gameplay only). The OS screen timeout must rule on the home screen. | `MainActivity.java:73` | XS |
| MUST-2 | Guard the deferred init: `decode()` catches `Throwable`; the `snb-init` thread body is wrapped so **any** failure still posts a fallback (`loadArt`/`loadApps`) and sets `deferredInitDone`. No silent half-initialised state. | `GameView.java:2503`, `:2533–2568` | S |
| MUST-3 | Cap gzip inflation in level-code import (e.g. 2 MB — legit codes are ~8 KB) and fail with the existing "damaged code" toast. | `GameView.java:1574–1580` | XS |
| MUST-4 | Tell friends how to leave: beta-notes paragraph + one HELP → SYSTEMS line ("To switch back: Settings → Apps → Default apps → Home app"). Offer the no-HOME test path in the notes. | HELP text table (`:~12487` SYSTEMS block); beta notes doc | XS |
| MUST-5 | Keystore continuity: back up `~/android-dev/debug.keystore`, note in the beta checklist that **all** friend builds must be signed with it, and that a new key = uninstall + lost progress for every tester. | `build.sh` (KEY block) | XS (process) |
| MUST-6 | Notification-access disclosure in the beta notes (what the listener reads, that text is memory-only/on-device, that counts persist by package name). Code needs no change. | Beta notes doc; behaviour at `NotifListener.java:80–95` | XS (docs) |

### SHOULD — real wins, not blockers (7)

| # | Item | Anchor | Effort |
|---|---|---|---|
| SHOULD-1 | Bitmap memory diet: decode boss sets / zone BGs on demand (or `inSampleSize` for off-screen sets); optionally WebP-convert the boss PNGs (14.5 MB = 65% of the APK's 22.3 MB of art; classes.dex is only 0.47 MB — the APK *is* the art). Target: residency well under 111 MB, APK toward ~15 MB. | `GameView.java:2535–2560` decode lists; `app/res/drawable-nodpi/` | M |
| SHOULD-2 | Draft-writer race: make `edDraftWriting` `volatile` (or an `AtomicBoolean`) and give the sync/async writers distinct tmp filenames. | `GameView.java:~3880–3912` | XS |
| SHOULD-3 | Move `queryApps()` off the main thread in `refreshApps` (background query + posted swap, mirroring the deferred-init pattern). | `GameView.java:~2860` | S |
| SHOULD-4 | Synchronize `Snd.zone()` so the gen thread and `playMusic` can't double-render. | `Snd.java:285` | XS |
| SHOULD-5 | Delete dead code: `lerpCol`; the unused `com.android.vending` `<queries>` entry. | `GameView.java:3175`; `AndroidManifest.xml` | XS |
| SHOULD-6 | README hygiene: remove/correct the stale v0.1 "Not yet" section; add a beta-notes page carrying §6 + MUST-4/5/6 text; suggest a `.gitignore` (`build/`, `*.apk`, `hidden_files/`) for the GitHub repo so a local push can't commit 118 MB of build output. | `README.md:911` | XS |
| SHOULD-7 | Harness path hygiene: make `verify_boot` / `verify_beatability` / `verify_help` resolve the project root from the script location like the others. | `hidden_files/verify_*.py` | XS |

*(Also noted, folded into SHOULD-1's theme: `NotifListener` badge counts could be recomputed from `getActiveNotifications()` on post/remove instead of increment/clear — small correctness win, S effort, not beta-blocking.)*

### LATER — leave alone, deliberately

- **Migration/reproduction machinery** (§2): dead for fresh installs, load-bearing for Jeff's save, zero runtime cost. Revisit only with a post-beta "minimum supported upgrade" decision.
- **Course/room conversion duplication** (§2): merging two harness-uncovered switch blocks is the riskiest refactor on the list and buys nothing a friend can see.
- **Hero `walk1/walk2` frames** (~0.5 MB): still in the fallback chain; negligible.
- **Frame-rate cap / further perf work:** the loop already gates on visibility and frozen modals; measure on a friend's mid-range phone before optimising blind.

### MUST NOT TOUCH in the cleanup build

- `BOSS_CFG` rows and every boss state machine (harness-locked to the design docs).
- Physics constants (accel/gravity/jump family — `verify_ai` budgets are derived from them).
- Gear invariants: `grantGear`'s single caller (`openChest`), the `gearOn` AI/TEST gate, the geared gate margins (thinnest: 0.29 cells at L12).
- The v1.7 cold-boot decision block and its five session keys (`verify_boot`-locked).
- AUTO's integrity latches (testMode/demoMode from frame one, coin snapshot/restore, no session writes).
- `parseCustomRoot`'s clamps — they are the import path's seatbelt; MUST-3 adds a cap *around* them, not instead of them.
- Safe Mode entry paths and the crash-handler relaunch cap.

---

## 8. Top beta risks, ranked

1. **Battery:** `FLAG_KEEP_SCREEN_ON` means a friend's home screen never sleeps (MUST-1). Most likely source of an uninstall.
2. **Low-RAM first launch:** OOM during the unguarded init decode leaves a silently broken game (MUST-2) — and the 111 MB residency (SHOULD-1) is what makes it plausible.
3. **Keystore continuity:** one lost/regenerated debug key forces every tester to uninstall and lose everything (MUST-5).
4. **Trapped-as-home feeling:** no in-game exit instructions (MUST-4).
5. **Trust:** notification access is a big ask; without the one-paragraph disclosure (MUST-6) friends either refuse (badges dead) or accept without understanding.
6. **Pasted-code crash:** unbounded gzip import (MUST-3) — the only remotely-triggerable crash found in the audit.
