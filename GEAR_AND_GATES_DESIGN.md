# GEAR & GATES — Expansion Design Spec (build-ready)

Jeff's creative directive (2026-12-07 13:40 EST): sub-bosses for every
zone's last level, hard-to-reach cloud places hiding power-ups and
collectable GEAR (Metroid/Zelda-style gearing up — gear eases and
sometimes gates progress, so a zone has more than one goal), Kid
Icarus-style DOORS (press ▲ in front of one to enter a challenge room
for items), and hidden WARP TUBES.

This spec is written against the CURRENT engine as verified in
`GameView.java` (v1.1, 9,551 lines) and `README.md`, and as a sibling
to `assets-src/rendered-boss/BOSS_DESIGN.md` (the King Gear spec,
cited below as **KG §n**). Every number is in engine units (cells,
cells/s). Where this spec needs something the engine doesn't have,
§8 flags it — nothing is silently assumed.

**Design pillars (the rules everything below obeys):**

1. **Gear eases, heroes define.** Gear never replaces a hero ability
   and never bypasses a v0.9 hero gate. Every gear effect that touches
   movement or survivability ships with a gate-math re-check (§1.4).
2. **One weak-point language.** Every boss in the game speaks King
   Gear's core language (KG §3): a glowing weak point that is GOLD
   (shells hurt it), FLARED (shells + stomps hurt it), or DARK
   (nothing hurts it, it can't hurt you). Players learn it once.
3. **Optional means optional.** Doors, vaults, and tubes are never
   the only way forward. The main route of every level stays exactly
   as beatable as it is today, by every hero, ungeared.
4. **Fair pressure, kind failure.** Sub-bosses reuse the arena
   checkpoint thinking (KG §5): dying to one restarts the fight, not
   the level.

---

## 0. Engine baseline (verified, the ground this stands on)

- **Objects:** `LObj{type, variant, w, x, y, rng, flip, pkg, cls}`;
  types `O_PLAT 0 … O_CRACK 23`. New types in this spec start at 24.
  The custom-JSON parser clamps `type > O_CRACK` away — new types
  require raising that clamp (one line, noted in §8).
- **Custom JSON:** v2 = `{v:2, worldW, objects:[…]}` in
  `custom_levels/level_<n>.json`; v1 still loads. §3.2 bumps this to
  v3 additively (old files keep loading; the loader is already
  defensive and falls back to seeded on any problem).
- **Seeded levels:** 270 cells, authored in `authorLevel(idx)` with
  `dXxx` helpers + `DES_RUNS`/`DES_PITS`; hero gates registered via
  `dGate(GK_*, x0, x1)` (the gate table `verify_ai.py` checks).
- **Boss today:** a single `Boss` instance, `pendingBoss` set ONLY
  by `authorLevel` case 19 (Level 20), states 0–8 per KG §0/§2,
  arena gate/flag-seal/checkpoint per KG §1/§5. Sub-bosses (§2)
  generalise this — they do not fork it.
- **Hearts:** `buildForPlay` resets hearts to 3; the Heart Capsule
  raises the in-run cap to 5. Gear that changes hearts (§1) works
  inside exactly those two numbers.
- **▲ is JUMP.** The D-pad ▲ arm calls `pressJump()` on press
  (and A is the other jump). Doors and tubes (§3, §5) must *claim*
  the ▲ press before it becomes a jump — the claim rule is specced
  in §3.1 and applies to tubes too.
- **Persistence:** flat keys in the `supernexus` SharedPreferences
  (`stars_<i>`, `char`, `coins`, …). Gear/shards/warps follow the
  same pattern (§1.5, §4.3, §5.3).
- **Modes:** `aiMode` 1 WATCH / 2 DEMO / 3 ATTRACT / 4 INTRO and
  `testMode` (builder TEST) all run the same runtime. §1.6 states
  what gear does in each (answer: nothing), and §3.5/§4.4 state
  what the AI does with doors/vaults (answer: ignores them).
- **Clouds:** v0.98 gave levels three parallax layers (FAR 0.22×,
  MID 0.5×, NEAR 0.85×) with rendered cloud sprites; v1.0 replaced
  icon clouds with rendered bitmaps. §4 builds the vaults *in* that
  sky — the top of the course, above the highest tier.

---

## 1. THE GEAR SYSTEM

Eight permanent pieces. "Permanent" means: once earned, owned
forever (per save), active in every normal level run, shown in the
inventory (§1.5). Gear is earned from sub-boss drops (§2), door
rooms (§3), and one cloud vault (§4) — never bought, never random.

### 1.1 The eight pieces

| # | Gear | Source | Effect (exact engine terms) |
|---|------|--------|------------------------------|
| G0 | **Magnet Coil** | L4 sub-boss drop (§2.1) | **Pure QoL.** Loose coins (`CoinP`) within **3.5 cells** of the hero centre accelerate toward him at 40 cells/s², capped at 18 cells/s. No effect on shells, enemies, or the boss-defeat coin burst's first 0.3 s (so King Gear's celebration arc still reads before it vacuums — KG §6.4). |
| G1 | **Spring Soles** | L2 door room — Climb Vault (§3.4) | Jump velocity −27 → **−28.6** (+6% rise ≈ 7.2 cells high, range ≈ 15.7). Eases every platforming beat in the game. Gate-safety audited in §1.4 — this is the *only* movement gear, deliberately small. |
| G2 | **Glow Lantern** | L3 cloud vault chest (§4.2) | **Route-opener.** In any darkness volume (the L7 door room, the L8 arena, §2.2/§3.4) the hero's light radius goes from the base 5 cells to **11 cells**, and shard glints (§4.3) are visible from 14 cells instead of 7. Also purely cosmetic elsewhere: a warm glow at night time-of-day. |
| G3 | **Heart Tank** | L7 door room — Dark Gauntlet (§3.4) | **Pure QoL.** `buildForPlay` starts the run at **4 hearts** instead of 3. The in-run cap stays 5 (Heart Capsule still tops you to 5). King Gear's checkpoint aids (KG §5) are unchanged — the Tank simply means the capsule aid can matter one death later. |
| G4 | **Aegis Plating** | L8 sub-boss drop (§2.2) | The **first hazard-class hit per level run costs no heart** (spikes, vents, saws, lava, shockwave-class): the hit still knocks back and grants the usual 1.2 s invincibility, the plating "breaks" (HUD pip empties, §1.5), and it re-forges at the next `buildForPlay`. Contact-class damage (enemy sides, boss body, gear tosses) is **not** absorbed — the hazard/contact split is the game's oldest rule (KG §3) and the Aegis respects it. |
| G5 | **Drift Feather** | L12 sub-boss drop (§2.3) | **Route-opener.** While airborne and falling, fall speed caps at **30 cells/s** (from 48) and horizontal air control rises 16 → **18.5 cells/s**. A glide, not a flight: it cannot cross the hover gap (§1.4), but it reaches drifting vault platforms and forgives long drops. Gearbeard's pound overrides the cap (a pound is a pound). |
| G6 | **Furnace Charm** | L16 sub-boss drop (§2.4) | **Route-opener.** Fire-vent flame no longer damages the hero (any hero — Leo's innate immunity simply becomes redundant for him, the way KG §3 already treats it). Opens vent-guarded optional routes (the L14 door room, §3.4, and vent-side vault paths). Lava and pits still hurt — the charm is about *vents*, stated on its inventory card so nobody expects more. |
| G7 | **Second-Star Anchor** | L18 door room — Enemy Arena (§3.4) | **Pure QoL (finale-grade).** Once per level run, a **pit fall respawns at `lastSafe` with NO heart loss** (the v0.4 pit rule, minus the heart). The charge is spent visibly (HUD star pip empties) and re-charges next run. Boss-arena deaths are *not* pit falls — the Anchor does nothing inside any boss arena (KG §5's checkpoint is the mercy there, and stacking both would erase the finale's stakes). |

### 1.2 Where the set leaves the player

A fully-geared player entering Zone 5 has: easier coins, +1 heart,
one free hazard mistake, a kinder jump, a glide, vent immunity, a
lantern, and one free pit fall. That is a *noticeably* easier game —
which is the point of gearing up — but §1.4 guarantees it is not a
*different* game: every hero gate still wants its hero, King Gear
still wants 9 honest hits (his §2 synergy note in §2.5), and star
pars are untouched (par is a timer, not a survivability check —
geared players earn the time star by playing better, not by
tanking).

### 1.3 Gear-gate object (builder)

**`O_GEAR_GATE = 26`** (BLOCKS tab), `variant` = gear index 0–7,
`w` = width in cells (1–6), height fixed 5 cells from its `y` base.
Drawn as a shimmering gear-toothed barrier in the gear's colour
with the gear's icon etched on it. Behaviour:

- Gear **not owned**: solid (joins the solids list like `O_SOLID`),
  with a soft clank + the gear's name on a plaque when the hero
  bumps it ("NEEDS: DRIFT FEATHER").
- Gear **owned**: non-solid, drawn at 30% alpha with sparkles —
  a trophy doorway.
- **Authoring law (seeded levels):** a gear-gate may only ever
  guard *optional* content (a vault shortcut, a room's back door,
  a coin stash). It may never sit on a level's main route, never
  in front of a hero gate, and never guard the gear that opens it
  or any later sub-boss's drop path. `verify_gen.py` enforces the
  main-route rule (§7).
- In customs it works off the player's real inventory in normal
  play. In TEST/WATCH it renders open with a "TEST: OPEN" tag —
  customs are sandboxes, and §1.6's no-gear-in-TEST rule wins.

### 1.4 Gate-safety audit (the §1 promise, kept numerically)

The v0.9 gate table (README v0.9) is the contract: single jump
~14.8 long / 6.75 high · double ~17 / 11.6 · dash ~22.3 · hover
~26 flat / ~31 off +2 · climb = any height. Gear deltas applied:

| Gate | Threshold it must keep beating | Worst geared challenger | Result |
|---|---|---|---|
| L6 hover gap (26 wide, +2 step) | hover 26 | Drift Feather from the +2 step: airtime grows, range ≈ 19.5 | ✓ still needs Leo |
| L9 climb wall (15 high, pit 18) | climb / 11.6 height | Spring Soles double jump ≈ 12.3 high | ✓ still needs Nova |
| L12 pound gate, open 2nd half (16) | base 14.8 | Spring Soles single ≈ 15.7 | ✓ under 16 — margin 0.3, **harness must assert it** |
| L15 dash chasm (19) | double 17 | Soles + Feather from flat: ≈ 18.2 | ✓ still needs Vex |
| L17 high ledge (plat at 9 high) | dash is horizontal-only | Soles single 7.2 / double 12.3 reaches it — *as Nando, who is the gate's hero* | ✓ unchanged |

Rule for any future gear: **if it moves the hero, it re-runs this
table in `verify_gen.py` before it ships.** The L12 margin (0.3
cells) is the thinnest — it's why the Soles are +6% and not +10%.

### 1.5 UI — inventory

- **Pause menu:** the pause panel (today: RESUME / RESTART /
  SETTINGS / QUIT under a PAUSED ribbon) gains a **GEAR** button
  opening the inventory panel (same kit frame): an 8-slot grid,
  4×2. Owned pieces are lit with icon + name; unowned show a
  silhouette + a one-line hint that names the *zone*, never the
  exact spot ("SOMEWHERE IN THE CIRCUIT CAVERNS…"). Tapping an
  owned piece shows its effect card (the §1.1 wording, shortened).
  Gear is never equipped/unequipped — it's all passive, all
  always on. The panel says so ("ALWAYS ON — NO EQUIPPING").
- **World map:** a **GEAR** button beside CAST opens the same
  panel, extended with the shard tracker (§4.3): five zone rows,
  four shard slots each. The map header's totals line gains
  `GEAR: n/8`.
- **HUD:** no permanent gear clutter. Exactly two contextual
  pips, drawn at the right end of the hearts row: a **shield pip**
  while the Aegis charge is live (empties when spent), and a
  **star pip** while the Second-Star Anchor is charged. Both are
  state the player must be able to read at a glance mid-level;
  everything else is read in the panel, between levels.
- **Earning moment:** a gear pickup in-world is a big deal and
  uses the King Gear banner system (KG §6.1): banner "GEAR GET!
  MAGNET COIL" + the power-up arpeggio + the piece's icon rising
  from the chest/boss drop. One banner implementation, third use.

### 1.6 Persistence & mode rules

- Prefs: `gear_0 … gear_7` booleans in the `supernexus` store,
  written with `apply()` at the moment of the pickup (the banner
  and the save are the same frame — a crash after the banner must
  not un-earn the gear; use `commit()` for gear specifically,
  it's once-per-playthrough data).
- Gear is **per-save, not per-level**: no per-level gear state
  exists anywhere. Resetting a custom level, dying, or switching
  heroes never touches it.
- **Builder / TEST / WATCH / DEMO / ATTRACT / INTRO ignore gear
  completely** — effects, HUD pips, and inventory alike. Teasers
  must show the game's true difficulty (a magnetised, 4-heart
  teaser Pax would lie about the game), TEST is a sandbox whose
  results never persist, and customs earn nothing. Gear pickups
  placed in customs (the SPECIAL tab may place gear *props* for
  decoration) grant nothing in any mode.
- Session restore (v0.99) interplay: gear lives in prefs, restore
  lives in prefs — no interaction. A restore into a level simply
  has the player's gear, like any entry.


---

## 2. SUB-BOSSES — one per zone finale (L4, L8, L12, L16)

### 2.0 The shared framework (generalise the Boss class, don't fork it)

King Gear's implementation becomes a **configured** boss:

- `pendingBoss` (set only by case 19 today) becomes
  `pendingBossCfg` — a small config record set by `authorLevel`
  cases 3, 7, 11, 15, 19: `{name, sub, hp, scale, paletteSwap,
  signature}` where `signature ∈ {NONE(King Gear), VINES, DARK,
  WIND, HEAT}`. `buildRuntime` reads it exactly where it reads
  `pendingBoss` today. King Gear is simply the config with
  everything on.
- **Scale:** sub-bosses draw at ~**5.3 cells tall** (⅔ of King
  Gear's 7.9) with a 5.5-cell body width. The Boss class's
  hard-coded 8-wide/7-tall body becomes config fields.
- **Arena pattern (the scaled Gear Pit):** every sub-boss level's
  final segment gets the KG §1 treatment at ~70% scale: a gate
  trigger that slams a solid stack behind the hero, a travel lane
  of **~24 cells** between two stun walls, **one perch pair** at
  body-height +1.5, the flag behind a sealed wall that only the
  boss's death crumbles, and the **flag-lock rule** (KG §1.2:
  the flag cannot clear while the boss lives — this rule is what
  makes all arena cheese harmless, and it applies to all five
  bosses identically).
- **Checkpoint (KG §5, generalised):** dying after the gate slams
  respawns at the arena entrance, hearts full, boss HP reset.
  Kindness ladder is one step stingier than the finale's: Heart
  Capsule appears after **3** deaths (King Gear: 2), no Power
  Berry. `bossCheckpoint`/`bossDeaths` already exist as fields;
  they key off whichever boss is configured.
- **Damage language (KG §3, unchanged):** GOLD core = sliding
  shells hurt it; FLARED core (stunned/exposed) = shells +
  stomps; DARK (roar/intro/dying) = nothing. Contact rules,
  guard/dash/star hero-side rules, and the 1.0 s post-hit
  invulnerability all carry over verbatim. Each sub-boss's core
  is a visible glowing organ (a heart-flower, a capacitor cell,
  a wind sac, a furnace heart) drawn in code over the sprite,
  exactly as KG §6.3 draws King Gear's.
- **HP bar:** the 9-segment gear bar (KG §6.2) becomes an
  `hp`-segment bar; same draw code, config length.
- **Shell economy (scaled):** each arena has exactly one
  renewable shell source (a minion drop or a shell-spawning
  hop, per boss below) + one pre-staged still shell on a perch.
  Still shells wake in 12 s, as always — the pressure is the
  same shape as the finale's, one size smaller.
- **Art note (for the later rendered pass):** each sub-boss
  needs the KG §6.3 state list at its scale — dormant, walk ×2,
  telegraph, charge/dive, stunned (core exposed), dying. The
  visual briefs in §2.1–2.4 are written for that pass.

### 2.1 Zone 1 — L4 Plains Gatehouse: **BRAMBLEBACK, the Thornback Tortoise**

- **Visual brief:** a huge gear-turtle (Gearbeard's nightmare
  cousin) whose shell is a dome of woven thorn-branches with red
  blossoms; a pink **heart-flower** blooms at the shell's centre
  (his core — GOLD petals closed, FLARED petals open). Palette:
  moss greens, bark brown, blossom red. Signature silhouette:
  the dome + two curling horn-vines over the head.
- **HP 5.** Walk 3.0, charge 20, telegraph 0.8 s, stun 3.2 s —
  every number a notch gentler than King Gear P1: this is the
  fight that *teaches* the boss grammar.
- **Signature effect — GROWING VINES:** every **6 s**, two vine
  sprouts push up from floor cracks at seeded positions offset
  toward the hero's half of the arena: 0.8 s warning sprout
  (small, shaking, harmless) → **3.5-high thorn column for
  2.2 s** (hazard-class side contact, like spikes stood upright)
  → wilts. Standing where a vine is sprouting is the mistake;
  the warning is the fairness. **When Brambleback is stunned,
  all live vines wilt instantly** — the stun is also the reset,
  so the arena never fills up. Implementation: one new `Haz`
  kind (VINE) on the existing vent/saw data path — a timed
  hazard with three phases instead of two (§8).
- **Moves:** (1) Walk/telegraph/charge/stun — the King Gear
  loop, single charges only. (2) **Seed Hop** (every 2nd cycle,
  replaces King Gear's Gear Drop): hops, lands, and *one Walker
  minion + one vine pair* sprout — the minion is the shell
  supply (stomp it), the vines are the tax on collecting it.
- **Drop:** **Magnet Coil (G0)** — bursts from the heart-flower
  on death, banner + pickup before the flag wall crumbles.
- **Teaser AI:** King Gear P1 script (KG §6.5) verbatim, plus:
  never stand on a sprouting crack (the sprout positions join
  the AI's standing-spot blacklist while in warning phase).

### 2.2 Zone 2 — L8 Crystal Capacitor: **VOLTCLAW, the Capacitor Crab**

- **Visual brief:** a wide crystal crab-bot: two huge claw
  capacitors, a faceted amethyst shell, six piston legs, and a
  single **capacitor cell** glowing cyan between its eyes (his
  core). Palette: deep violet, amethyst, cyan arcs. Signature
  silhouette: the claws — one raised (his toss arm), one low.
- **HP 6.** Scuttle (lateral walk) 4.4, charge (a sideways
  ram) 24, telegraph 0.7 s, stun 2.8 s.
- **Signature effect — DARKNESS + OVERCHARGE:** the arena is a
  **darkness volume**: a translucent black overlay with a radial
  light hole around the hero (base radius **5 cells**, **11**
  with the Glow Lantern, §1.1 G2) and a second, smaller hole
  around Voltclaw himself — he is his own lamp, so he is always
  readable; what the dark hides is the *floor*: pits in the
  arena floor and the vine— no, the *shell positions* and the
  pillar bases. Every ~14 s he stops and **charges up** for
  **4.0 s** (core swelling, arcs crawling, rising hum): if a
  sliding shell hits him during the charge-up, the overcharge
  *backfires* — FLARED stun, 3.2 s, and it counts as the cycle's
  opening. If the charge completes, he **discharges**: a
  shockwave (KG §3's Wave system, both directions) plus the
  arena lights flash full-bright for 1 s (the dark lifts —
  information as a reward for surviving). The fight is fair
  ungeared because *he* lights the arena: his glow, his
  telegraphs, and the discharge flash are all readable at the
  base 5-cell radius; the Lantern turns hard reads into easy
  ones, which is what a route-opener is for.
- **Moves:** (1) Scuttle/ram/stun — his "walls" are the two
  **crystal pillars** at the arena ends: ramming one stuns him
  (FLARED). (2) **Shard Toss** — the BossShot system (KG §8.1)
  with crystal shards: lobbed at where the hero *was*, 0.85 s
  flight, every 3.0 s while scuttling. (3) Overcharge (above)
  replaces the shell-drop hop — his shell supply is a
  **pre-staged shell on each perch** (two per attempt) plus
  shard-dodging: ammo is scarcer here by design, because the
  overcharge backfire gives a second, shell-timed opening.
- **Drop:** **Aegis Plating (G4)**.
- **Teaser AI:** KG script + two rules: during charge-up, if a
  still shell exists, kick it at him (the backfire is the
  demo's money moment); during discharge warning, get airborne
  or >6 cells from the floor lane centre. In the dark, the AI
  plays by the same positions it always did (it doesn't "see"
  the overlay — noted so nobody tries to blind it).

### 2.3 Zone 3 — L12 Aurora Airship Deck: **GALEHAWK, the Tempest Engine**

- **Visual brief:** a broad winged fan-bot: two great rotor
  wings, a balloon-kite tail, brass goggles, and a **wind sac**
  under the beak that inflates before every gust (his core —
  it visibly *breathes*). Palette: sky brass, cream canvas,
  aurora teal. Signature silhouette: the rotor disc above the
  body, always spinning, faster when he's angry.
- **HP 6.** He **flies**: a sine patrol across the arena top
  (base height groundY−12.2, amplitude 1.5, speed 5.5 — the
  beta25 baseline: the patrol band can no longer clip a hero
  standing on the −6.8 platforms). His "charge" is a **sweep**:
  telegraph (screech + sac flare + shadow spot on the deck,
  **1.0 s**) → **STOOP**: he drops STRAIGHT down at his
  telegraph position to deck height → the sweep runs **purely
  horizontal at deck level** across the arena (so the −6.8
  platforms are safe for 100% of it — the beta24 dive descended
  *during* the swoop, and a platform was safe or lethal
  depending on where the dive started) → if the sweep crosses
  the **deck mast** (a solid at arena centre, 6 high) he clips
  it and **crashes: FLARED stun on the deck, 3.0 s**. Every
  completed sweep lands him **WINDED for 1.6 s**: grounded and
  spent, a FLARED window on the deck — and every 3rd cycle the
  landing is the **long WINDED (2.2 s)**, which pays **two**
  hits before he rises (a hit landed with time to spare holds
  him down for one more beat).
- **v2.3-beta25 fairness amendment (Jeff's report: AUTO could
  not pass him, the player was hurt too easily, and hits
  TRADED — the player died even when they hit him):** inside
  any FLARED window, contact can **never** hurt the hero
  (hit priority: a stomp lands as before; any other overlap
  shoves the hero out instead of trading). In the WINDED,
  contact itself **is** the hit. The beta24 **taunt is
  retired**: it landed him grounded with a GOLD core, so the
  natural play — stomp the landed bird — punished the player;
  the long WINDED replaces it in the same every-3rd-cycle
  slot. After a landed hit he **rises** back to his patrol
  line, and the rise is **contact-inert** (the bounce off a
  converted window must not be answered on the way up). Fire
  still burns him 1 HP any time he is not flashing.
- **Signature effect — WIND GUSTS:** every **9 s**, a **3.0 s
  gust** blows across the deck (2.0 s calm between): announced
  1.0 s ahead by streamer ribbons on the mast streaming
  horizontal + a rising wind SFX. Direction alternates per
  gust (L, R, L, R — counted, learnable, like King Gear's
  double charge). In the gust, the hero takes a horizontal
  force of **9 cells/s²** (ground and air; shells and enemies
  are NOT pushed — it's a hero-handling effect, stated so the
  shell game stays honest). Overcoming it: run against it
  (16 > 9, you make slow headway), ride it (cross the arena
  at 25 cells/s — the gust is also a tool), use the low route
  under the deck platforms (gusts only blow at deck level and
  above — the under-deck lane is calm), or **plant**: Gearbeard's
  Shell Guard also anchors him against wind (guard = rooted —
  his §4 moment in this fight, same "shield, not pause"
  family as KG §4: it stops the push, not the fight).
- **Shell supply:** a Gear Drop-style **deck turtle** walks
  the under-deck lane (a Walker on a lower patrol) — stomp it
  for a shell, carry the shell up the mast steps. Plus one
  pre-staged shell on the boarding perch.
- **Drop:** **Drift Feather (G5)** — he drops it mid-crash on
  death, and it *drifts* down slowly (the pickup itself
  teaches what it does).
- **Teaser AI:** his own drive (beta25): bait the sweep from
  the post across the mast (stand ~4.5 cells past it so the
  sweep line crosses it) and take the crash stun; when the
  bait isn't set, ride a platform refuge or cross the mast
  during the stoop; convert every WINDED on contact (the long
  one twice); wait out the patrol on the platform beside the
  post, where the deck turtle can't reach and the patrol band
  passes over; during gusts, Gearbeard guards at the post,
  the others shelter in the mast's lee.

### 2.4 Zone 4 — L16 The Great Flywheel: **THE FORGEMASTER, Keeper of the Flywheel**

- **Visual brief:** an elder Gear-Bot grown into his machine:
  a great flywheel ring around his torso that he walks inside,
  riveted furnace-plate armour, a long exhaust beard of braided
  cables, and a **furnace heart** in the ring's hub (his core).
  Palette: gunmetal, furnace orange, brass. Signature
  silhouette: the ring — it spins up audibly before every
  charge, the telegraph you hear before you see it.
- **HP 7.** Walk 3.8, charge 26, telegraph 0.65 s, stun 2.6 s —
  near-King-Gear numbers; Zone 4's finale is the dress
  rehearsal for Zone 5's.
- **Signature effect — RISING HEAT / FLARE CYCLE:** the arena
  floor is a vent grate. A **heat gauge** (a thin bar under
  the boss HP bar) fills over **12 s**; at full, a **FLARE**
  fires: for **1.6 s**, flame jets cover the *entire floor*
  except two **safe grates** (marked platforms, 4 wide, at the
  arena's third-points, floor level) and the perches. Warning:
  the last 2.0 s of the gauge pulse red + vent warning puffs
  rise everywhere (the existing vent warning treatment, arena-
  wide). Then the gauge empties and the cycle restarts,
  **1.0 s shorter per phase** (12 → 11 → 10 s across his 3
  phases of 3/2/2 HP). Overcoming it is positioning, learned
  in one flare: be on a grate, a perch, the bridge, or airborne
  at the whistle. **Leo and Furnace-Charm owners are immune to
  the flame itself** (vent family) — but the Charm is *his*
  drop, so first-time players meet the flare honestly and the
  geared replay is the victory lap. Nobody else gets a
  shortcut: guard doesn't block hazard-class flame, ever.
- **Moves:** (1) Walk/telegraph/charge/stun (the full King
  Gear loop, single charges; the flywheel's spin-up whine is
  the extra telegraph channel). (2) **Gear Toss** (KG §3's
  BossShot gears, every 2.8 s while walking, from phase 2).
  (3) **Gear Drop** hop every 2nd cycle (2 shells, cap 4 —
  KG §1.1 verbatim).
- **Drop:** **Furnace Charm (G6)** — torn from the flywheel
  hub as he falls.
- **Teaser AI:** KG P1/P2 script + flare rule: when the gauge
  pulses (last 2 s), move to the nearest safe grate and wait
  out the flare; never start a stomp approach during the
  warning. This is the AI's most human moment — it visibly
  *respects* the whistle.

### 2.5 How the four drops set up King Gear

The finale is tuned for a player who *may* arrive geared
(KG §7's numbers don't change — gear is the difficulty valve,
not a rescale):

- **Magnet Coil** makes his 8-coin death burst (KG §6.4) a
  full collect instead of a scramble.
- **Aegis Plating** absorbs the first Core Slam shockwave
  misread of the player's life — one free lesson in P3.
- **Drift Feather** turns slam-dodging and perch recovery
  from frame-tight to comfortable.
- **Furnace Charm** (and Leo) neutralise his P3 floor vents
  (KG §3) — the phase's *positional* pressure remains (saws,
  gears, the wave), the *vent* pressure becomes optional.
- **Heart Tank + Anchor** stretch the attempt economy KG §5
  built. An ungeared player faces the fight exactly as
  specced in BOSS_DESIGN.md — hard, fair, 2–4 attempts. A
  geared player faces the same fight with softer edges. Both
  were the design target; neither is a bug.


---

## 3. DOORS & CHALLENGE ROOMS

### 3.1 The door object

**`O_DOOR = 24`** (SPECIAL tab in the builder), `variant` =
room id (0–3 per level), `w` fixed 3, drawn 3 wide × 5 high
standing on its `y`. Visual: a zone-styled free-standing door
(Plains: cottage door with a star knocker; Caverns: a lit
hatch; Sky: a cloud-framed gate; Depths: a riveted vault door;
Castle: a star arch) with a small floating **▲** glyph that
bobs above it — the same bob language as the gate face cues
(§4.3), so players read "interact here" in one vocabulary.

**The ▲ claim rule (the one new input behaviour in this
spec):** when the hero is **grounded** and his centre is
within **1.6 cells** of the door's centre, the door is *hot*:
a plaque draws — "▲ ENTER" — and the next ▲ press is
**claimed by the door**: it does not jump. Implementation:
the pad handler checks the hot-door test *before* `pressJump()`
for the ▲ arm only (the A button still jumps — a player who
wants to jump past a door always has A, so the claim can never
trap anyone). The claim requires grounded + hot; an airborne
▲ is always a jump (doors can't be entered mid-air, and a
falling player mashing ▲ to double-jump as Nando is never
robbed). Tubes (§5) use the identical claim with a "▲ RIDE"
plaque. Entry plays a 0.45 s door animation (hero steps in,
door swings, fade through black — the teaser-veil fade
machinery already exists) and teleports per §3.2.

### 3.2 The room data model — an appended strip in the same runtime

**Decision: a room is a 54-cell strip appended beyond the
flag, inside the same level runtime.** Not a separate scene,
not a second file. The reasoning is engine-shaped:

- The engine has exactly one runtime (one object list, one
  hero, one camera). A separate room *scene* would need a
  level-state snapshot/restore (coins taken, enemies shelled,
  shells mid-slide) that does not exist — and building it
  wrong means entering a door refills your hearts or resets
  the level, an exploit and a bug farm.
- The strip needs **no snapshot at all**: it's the same
  runtime. The hero teleports in, plays the room, teleports
  back to the door. Everything outside the room is exactly
  as he left it — the turtle he shelled is still a shell,
  still ticking its 12 s wake timer. That fidelity is free
  in this model and expensive in any other.

Mechanics of the strip:

- Strip origin: `roomX0 = worldW + 8` (an 8-cell void gap —
  unreachable by any jump, and the camera never shows it in
  normal play). Room *k* (variant k) occupies
  `x ∈ [roomX0 + k*62, roomX0 + k*62 + 54]` (54 of room, 8 of
  void between rooms). Up to 4 rooms per level.
- `inRoom` state (a field beside `testMode`): while set,
  the camera clamps to the current room's span instead of
  `[0, worldW − COLS]`; the flag-clear check requires
  `!inRoom`; par/star timing uses the stored course width
  (a new `courseW` field captured at build = the pre-strip
  `worldW`, so room excursions never inflate par — par
  already takes `worldW` as a parameter today, this just
  pins the argument); the progress bar shows a door icon
  instead of progress while in a room.
- Rooms have their own ground run + ceiling rule: the strip
  is fully enclosed (ground run + a solid cap at the room's
  top) so no jump, spring, or Feather glide exits the strip
  except the exit door. Exit is a second `O_DOOR` *inside*
  the room whose variant is the same room id — entering it
  teleports back to the parent door's position (the runtime
  remembers `roomReturnX/Y` at entry). One door object type,
  both directions, distinguished by `inRoom`.
- **Data storage:** seeded rooms are authored in code —
  `authorRoom(idx, roomId)` adds the room's objects (in strip
  coordinates) alongside `authorLevel`, the same way the boss
  arena is authored inside case 19 today. For customs, JSON
  bumps to **v3**: a top-level `"rooms": [{"id":0,
  "objects":[…]}]` array, objects stored in **room-local**
  coordinates (0–54) and offset by the loader into strip
  coordinates. v1/v2 files load unchanged (no `"rooms"` =
  no rooms). The builder edits a room by entering **ROOM
  mode** from a placed door's toolbar (a new ROOM button on
  the door's selection toolbar): the editor camera jumps to
  the strip, the tray edits room-local objects, EXIT returns
  the camera. The minimap already pans the whole world —
  the strip is simply more world to the right, marked with a
  door glyph. No new editor architecture.
- Death in a room: normal death rules (hearts, restart) —
  but a room death restarts the *level* as usual; rooms hold
  no checkpoint. The room's reward chest (§3.3) is the only
  persistent room state, in prefs, so a death after claiming
  never duplicates a gear piece.

### 3.3 Room contents language

A room is 54 cells — one screen — with ONE archetype:

| Archetype | The challenge | Engine pieces |
|---|---|---|
| **Hazard Gauntlet** | Cross a hazard-dense screen and back (the chest is at the far end; the return trip is the same hazards, now known) | vents, saws, spikes, lava — all existing `Haz` |
| **Shell Puzzle** | A shell, a high chest ledge, and targets: kick/throw the shell to break a cracked block wall or ride it across a gap | shells, `O_CRACK`, solids, springs |
| **Enemy Arena** | Door locks (a solid stack drops), N waves of enemies, chest spawns when the last falls | enemy spawns on a timer, gate solids |
| **Climb Vault** | A vertical room: tiers/springs/climb walls to a chest at the top; the floor is spikes — falling costs, never strands (a spring at the base resets the climb) | tiers, `O_CLIMB`, `O_SPRING`, spikes |

**Rewards** (one headline reward per room, in a chest — a
new draw on the Nexus-block family: bump from below or ▲-
claim beside it, same claim rule as doors):

- a **gear piece** (§3.4's three room-gear), or
- a **Star Shard** (§4), or
- a **Star Spark cache** (a guaranteed Star Spark + Heart
  Capsule pair — a "boss prep" room), or
- a **coin stash** (25 coins in an arc).

**Visit rules:** gear and shard rewards are **one-visit**
(`room_done_<level>_<roomId>` in prefs; the chest respawns
as a 10-coin stash on later visits). Coin/Spark rewards are
repeatable but only **once per level run** (a room can't be
farmed by door-cycling: the chest's per-run flag resets in
`buildForPlay`). Enemies/hazards in a room reset every entry
(the room is rebuilt from its object list on entry — the
strip's objects are re-instantiated, the course's are not).

### 3.4 Where the seeded doors hide (one per zone, non-finale)

| Zone | Level | Door placement | Room | Headline reward |
|---|---|---|---|---|
| 1 | **L2** Breezy Brick Hills | Behind the spring-chain sky route, on a cloud tier you'd normally jump *past* | Climb Vault | **Spring Soles (G1)** |
| 2 | **L7** Battery Basement | Under the conveyor line, in a dip the route hops over | Hazard Gauntlet — **darkness volume** (the L8 mechanic, previewed): the Lantern (earned L3, §4) widens the light; ungeared it's a careful, vent-glow-lit crossing | **Heart Tank (G3)** |
| 3 | **L10** Balloon Byte Bridge | On the ferry route's far landing, facing backward (you see it as you arrive) | Shell Puzzle | Star Shard (§4) + coin stash |
| 4 | **L14** Piston Pit | Past a vent field on the low route — the Furnace Charm route-opener's showcase (Bolt walks it today; everyone walks it geared) | Enemy Arena (2 waves) | Star Shard + Star Spark cache |
| 5 | **L18** Comet Courtyard | In the gauntlet's mid-tier, behind a Charger patrol | Enemy Arena (3 waves, the hardest room) | **Second-Star Anchor (G7)** |

Plus: each sub-boss arena (§2) has a **reward nook** — not
a room, just a perch alcove above the arena holding that
zone's 4th shard (§4.2), reachable during or after the
fight. And the sub-boss drops themselves are the arenas'
gear (§2). A zone therefore offers: 1 sub-boss gear + 1
door room + vaults — **three goals**, where today it has one.

---

## 4. CLOUD VAULTS

### 4.1 What a vault is

A **vault** is a short platform route in the sky, *above*
the level's highest tier, running through the v0.98 cloud
layers (the route platforms wear the NEAR-layer cloud-bank
art as their tops — you are quite literally running on the
clouds). A vault is 12–20 cells long, holds **one Star
Shard** in a small crystal chest at its end, and has no
floor beneath it: falling out of a vault is just falling
back to the course (the course is down there — a vault can
never kill you by itself, it can only waste your time,
which is the right price for a secret).

**Reaching one** is the puzzle, and it's layered:

- **Layer 1 (any hero, hard):** a spring chain or a mover
  chain placed for the level's sky route *almost* reaches —
  a perfect spring bounce + full-speed jump grazes the
  vault's first platform. Every vault has this line, so no
  vault is hero-locked.
- **Layer 2 (the designed hero):** each vault sits in a
  level whose recommended hero's ability makes the entry
  comfortable (Nando's double jump off the chain's top,
  Leo's hover from the high tier, Nova's climb up a vault
  pillar, Vex's dash across the entry gap, Gearbeard's
  pound through a cracked cloud floor from a tier above).
- **Layer 3 (gear assists):** Spring Soles (+6%) turn the
  Layer-1 line from frame-tight to comfortable; the Drift
  Feather turns the inter-platform glides from precise to
  forgiving; the Lantern reveals the shard's glint from
  twice as far (§4.3). Gear makes vaults *easier*, never
  *possible* — the §1 pillar, applied to the sky.

### 4.2 The collectable — STAR SHARDS

**4 Star Shards per zone, 20 in the game.** Per zone, the
four live at: **two cloud vaults** (in two different
non-finale levels), **one door room** (§3.4), **one sub-boss
arena nook** (§3.4). Shard state: `shards_<zone>` as a
4-bit mask in prefs (bit = shard id), because *which* shard
you found matters for the chest's claimed state, not just
the count.

**What shards buy — completion tiers (global, permanent):**

| Shards held | Bonus |
|---|---|
| 5 | **Shard Magnet:** loose-coin attract radius 2.0 cells (a baby Magnet Coil — the Coil, if owned, overrides at 3.5) |
| 10 | **Shard Heart:** +1 starting heart (stacks with the Heart Tank to the cap of 5: Tank 4 + Shard 5 — the cap is the cap, stated plainly) |
| 15 | **Shard Spark:** Star Spark duration 8 s → 12 s |
| 20 (all) | **Shard Crown:** level-clear coin bonus +25, and the map header total becomes `SHARDS: 20/20 ★` |

And **per-zone completion** (all 4 of a zone's shards):
a one-time **100-coin payout** at the moment of the fourth
pickup + a gold shard icon beside that zone's name on the
map forever. Coins are the game's soft currency for score —
a payout is a celebration that can't unbalance a single
mechanic.

### 4.3 The cue language (how a player knows)

Secrets must be *findable*, or they're just dev trivia:

- **The glint:** a shard chest throws a star-shaped sparkle
  every ~2.5 s, visible **7 cells** beyond the platform edge
  (14 with the Lantern) — far enough to catch the eye from
  the course below, close enough that you must go *up* to
  confirm it. Same sparkle vocabulary as the flag finial and
  the Star Spark — one glitter language game-wide.
- **The coin tell:** every vault's entry line is marked by
  a short arc of 3 coins curving *upward* off the sky
  route — coins already teach routes everywhere in this
  game (the hover-gap coin line is the famous one); an
  upward arc reads as "the route continues up."
- **The map tell:** a level containing an *unfound* shard
  shows a tiny hollow shard icon beside its node; found =
  filled. (Gear hints work the same way in the inventory,
  §1.5: the game always tells you *where to look*, never
  *how to get it*.)
- **Teaser tell:** the teaser rotation (README v0.6.1)
  never enters vaults — but when a teaser runs a vault
  level, the AI takes the sky route, so the glint and the
  coin arc are *on screen* behind the start UI. Watching
  is the hint, the same doctrine as the hero gates.

### 4.4 Vaults and the other systems

- Vaults are part of the course runtime (ordinary objects
  at high `y`) — no `inRoom`, no strip. Their platforms are
  `O_PLAT` with the cloud style + one new decor variant for
  the chest.
- **Stars/par:** vault detours cost time, so they usually
  cost the time star. That's the intended trade (a shard
  run and a par run are different runs) — stated here so
  nobody "fixes" par to include the vaults.
- **AI:** the demo/teaser AI does not attempt vaults (its
  route is the course route, as today). A vault can never
  be on the AI's critical path — authoring rule, harness-
  checked (§7).

---

## 5. WARP TUBES

### 5.1 The tube object

**`O_TUBE = 25`** (SPECIAL tab), `w` fixed 3, drawn 3 wide ×
4 high standing on its `y`: a chunky zone-tinted pipe with a
dark mouth (Plains green, Caverns copper, Sky white-gold,
Depths iron, Castle star-silver — the silhouette is the
reference; the name in-game is "tube" because Jeff named it
and the homage stays generic). Riding uses the **▲ claim**
(§3.1) with a "▲ RIDE" plaque while hot. The ride itself:
0.4 s sink-in at the mouth, a whoosh (new SFX blip from the
existing synth table), camera snap, 0.4 s rise-out at the
far end, **1.0 s ride cooldown** so a held ▲ can't ping-pong.

### 5.2 In-level tubes (skip ahead, both ways)

- A tube's `variant` is its **pair id** (0–3 per level);
  the two tubes sharing a pair id are partners. **Two-way,
  always** — a one-way skip in a level with pits and hero
  gates is a soft-lock machine; two-way makes every tube a
  *shortcut you own*, not a trap.
- Seeded placements (authoring intent — exact cells are the
  build's authoring pass): one pair in **L5** (skips the
  ferry segment), one in **L11** (skips the spring-chain
  spires), one in **L19** (skips the throne-steps mid-tier
  gauntlet). Each pair hides asymmetrically: the *forward*
  tube is visible on the route (a convenience you find by
  playing), the *return* tube sits somewhere you'd only
  look after riding once (behind the segment it skips).
- **Same-side rule (the anti-soft-lock core):** both ends
  of an in-level pair must lie on the **same side of every
  hero gate** in that level — a tube may never carry a hero
  across a gate span (`dGate` x-ranges) in either
  direction. `verify_gen.py` asserts it from the gate table
  (§7). Tubes also may never stand **inside a boss arena**
  (between gate trigger and flag wall) or inside a room
  strip — arenas and rooms are sealed spaces by design.

### 5.3 World tubes (cross-zone links)

Three fixed links, each a single tube standing in two
levels at once (one object per end, same world-link id in
`variant` ≥ 8):

| Link | End A | End B | Where they hide |
|---|---|---|---|
| W0 | **L3** Turtle Trot Trail — behind the shell arena's back tier | **L11** Storm Coil Spires — in its cloud vault | A's end is behind a *cracked floor* (Gearbeard's pound reveals the alcove); B's end rewards the vault climb |
| W1 | **L6** Copper Wire Deep — past the hover gate, on the far landing | **L15** Clockwork Catacombs — past the dash gate, on the far landing | Both ends sit *beyond hero gates* — reaching either end already proved the hero; the link connects two "post-gate" places, never bypasses one |
| W2 | **L9** Cloudstep Climb — atop the climb shaft's roof | **L18** Comet Courtyard — inside its door room (§3.4) | A's end crowns Nova's gate; B's end is the Enemy Arena's prize corner |

- **Discovery:** stepping within 2 cells of an end marks
  that *end* found (`warp_<link>_<end>` prefs). The world
  map then draws a small tube icon on **both** nodes of the
  link (the map shows the link exists once either end is
  found — the map tell doctrine, §4.3).
- **Riding rule (the progression guardrail):** you may
  only ride **from an end you have physically reached**,
  and only if the **destination level is already unlocked**
  (`unlocked` pref — the normal clear-chain). If the
  destination is locked, the tube is hot but the plaque
  reads "SEALED — CLEAR MORE LEVELS" and ▲ does nothing.
  A world tube is therefore a *fast-travel between places
  you've earned*, never a progression skip: it cannot
  unlock a level, cannot carry stars or clears backward,
  and arriving in a level via tube starts you at the tube
  with the level in its normal state (a fresh
  `buildForPlay` of that level, hero at the tube — riding
  a world tube *is* entering the level, with all that
  implies for hearts/coins/stars).
- World tubes never land you inside a boss arena, a room,
  or a vault's one-way drop — every end stands on ordinary
  course ground with a walkable exit in both directions.

### 5.4 The guardrails, collected (anti-soft-lock law)

1. No tube crosses a hero-gate span (same-side rule,
  harness-checked).
2. No tube enters or leaves a boss arena or a room strip.
3. No world tube rides to a locked level; discovery ≠ access.
4. No tube skips a sub-boss: sub-bosses live behind their
   arena gates at the *end* of their levels' final
   segments, and no tube end stands in a finale level's
   final segment at all (authoring rule — the finale
   segment is tube-free, so the gear drop can never be
   bypassed or arrived-at from behind).
5. Every tube end stands on solid ground with ≥3 cells of
   walkable floor both ways (harness-checked) — a ride can
   never deposit the hero over a pit or inside geometry.
6. Riding is always voluntary (▲ claim, never a walk-in
   trigger) — a tube can never fire by accident mid-fight
   or mid-chase.


---

## 6. HOW IT ALL COMPOSES — a Zone 2 playthrough, geared and not

First visit, ungeared: L5 introduces ferries; L6 wants Leo
(the hover gate, unchanged); L7's door glows in a dip —
inside, a dark gauntlet crossed by vent-light, and a Heart
Tank at the end (you now start runs at 4 hearts); L8's
crab arena is dark, his own glow your lamp, and beating
Voltclaw drops the Aegis. Zone goal count: the clear chain,
a door, a sub-boss — three threads.

Replay, geared, hunting: L5's cloud vault glints above the
grotto (shard 1 of 4); L7's room is a lantern-lit stroll
now and its chest is a coin stash; L8's nook shard is
grabbable mid-fight from the perch; the W1 tube past L6's
hover gate (found while crossing as Leo) now links to L15
— locked until the chain reaches it, then a permanent
shortcut between two post-gate landings. Nothing about the
first visit was lesser; the second visit is *denser*. That
density curve — not raw difficulty — is what the gear
economy is for.

---

## 7. PHASING — four builds, each shippable, each verifiable

**Order chosen: systems → spaces → bosses (sliced by zone
pairs).** Justification: gear persistence and UI (§1) touch
prefs, the pause panel, the map, and the hero physics — if
they land first and alone, every later phase builds on a
stable inventory instead of re-plumbing four times. Spaces
(§3/§4) come second because sub-boss *drops* need somewhere
to be displayed and door rooms are where two gear pieces
live. Bosses come last because they consume everything:
the generalised Boss config, the room/strip machinery's
sealed-space discipline, and the gear they drop. The
alternative (per-zone vertical slices) was rejected: it
re-opens the Boss class and the prefs schema four times
instead of once, and a half-geared save file mid-expansion
is a migration hazard the flat-prefs model doesn't need.

### Phase A — GEAR CORE (systems, no new content)

- Gear data + prefs + effects engine (the seven effect
  hooks: coin magnet in `CoinP` update, jump constant,
  light radius field, starting hearts, hazard-absorb in
  the hazard branch of `heroHurt`, fall-cap in hero
  physics, pit-rescue in `pitFall`) + inventory UI (pause
  + map) + HUD pips + the banner pickup moment.
- `O_GEAR_GATE`, `O_DOOR`, `O_TUBE`, `O_SHARD` object
  types registered (parser clamp raised), builder tray
  entries, gear-gate behaviour. Doors/tubes placeable but
  their *travel* lands in Phase B — in Phase A a placed
  door is a labelled prop (honest: the tray entry ships
  with a "ROOMS ARRIVE IN PHASE B" hint line).
- A debug grant: the inventory panel's long-press on a
  silhouette grants that piece *for TEST builds only*,
  behind the existing SAFE MODE TEST-style settings entry —
  so every later phase is testable without a full
  playthrough. (Removed or left as an easter egg at ship
  time — a §8 decision for Jeff, flagged now.)
- **Verification:** `verify_gen.py` gains the §1.4
  gate-table re-check *with gear on* (Soles/Feather worst
  cases); a new `verify_gear.py` asserts prefs round-trip,
  effect-hook presence by source grep, and that no gear
  hook is reachable from `aiMode != 0`/`testMode` paths.

### Phase B — SPACES (doors, rooms, vaults, shards)

- The ▲ claim, the room strip + `inRoom` + JSON v3 +
  builder ROOM mode, the five seeded door rooms (§3.4),
  chests + `room_done` persistence.
- Cloud vaults in the seeded levels (10 vaults: 2 per
  zone), shard objects + glint/coin-arc cues + map shard
  tells, shard tiers + zone-completion payout.
- Gear sources go live: Spring Soles (L2 room), Heart
  Tank (L7 room), Glow Lantern (L3 vault).
- **Verification:** `verify_gen.py` gains strip-bounds
  assertions (room spans inside strip coords, exit door
  present, rooms fully enclosed), vault reachability per
  hero budget (Layer-1 line exists within base budget;
  Layer-3 assists flagged optional, never required), and
  the AI-critical-path rule (no shard/door on the AI's
  route surface graph — reuse `verify_ai.py`'s solver).
  Migration harness: a v2 custom with a door placed loads
  as v3 without data loss; a v3 file in an old build
  falls back to seeded (the defensive loader already
  guarantees the shape of this).

### Phase C — SUB-BOSSES I (framework + Zones 1–2)

- Boss config generalisation (`pendingBossCfg`), scaled
  Gear-Pit arenas for L4/L8, checkpoint generalisation,
  HP-bar generalisation.
- Brambleback (VINE hazard kind — the one new hazard) and
  Voltclaw (darkness volume draw + overcharge state on
  the existing Wave/BossShot systems).
- Drops live: Magnet Coil, Aegis Plating. Arena nook
  shards for Zones 1–2.
- **Verification:** `verify_gen.py` arena assertions per
  KG §8's pattern (span ≤ COLS+2, perch above crown,
  flag-lock present); `verify_ai.py` gains the two
  teaser strategies' survivability targets (same style
  as KG §6.5: ≥1 hit per 3 cycles, ≥45 s median survival
  in scripting).

### Phase D — SUB-BOSSES II + WARP (Zones 3–4 + tubes)

- Galehawk (WIND force field — one conditional force in
  hero physics + the gust scheduler) and the Forgemaster
  (FLARE cycle on the existing vent system + heat gauge).
- Drops live: Drift Feather, Furnace Charm. Arena nook
  shards for Zones 3–4. Second-Star Anchor (L18 room was
  Phase B content; its gear hook was Phase A — it simply
  becomes earnable when its room is hardest, which is
  now fully true).
- Warp tubes: in-level pairs (L5/L11/L19), world links
  (W0/W1/W2), discovery + map icons + the sealed rule.
- King Gear synergy pass: confirm KG §7's numbers against
  the geared player (§2.5) — a *verification* task, not a
  rebalance; any change goes through KG §7's knob order.
- **Verification:** the same-side tube assertions in
  `verify_gen.py` (tube pairs vs gate spans, tube-free
  finale segments, ≥3-cell footing), world-tube lock
  rule by source grep + prefs simulation in
  `verify_gear.py`, and a full `verify_ai.py` pass —
  all 20 levels' AI routes unchanged by every object
  this expansion added.

**Each phase ships independently:** A is invisible-but-
real (inventory of nothing, honestly labelled), B is a
content drop, C and D are boss drops. A player mid-
expansion has a coherent game at every step; a save from
any phase loads in every later phase (all state is
additive prefs keys and additive JSON).

---

## 8. ENGINE HONESTY — costs, refusals, and open questions

**Small new systems this spec DOES require (flagged, bounded):**

1. **VINE hazard kind** — a third `Haz` phase pattern
   (warn → hold → wilt) on the existing hazard list.
   ~25 lines. No new entity type.
2. **Darkness volume** — a draw trick, not a lighting
   engine: after the world pass, fill the arena rect with
   translucent black and punch radial-gradient holes
   (Canvas `RadialGradient` with a transparent centre —
   the framework supports it today) at the hero and the
   boss. One helper, two call sites (L7 room, L8 arena).
   It darkens *drawing only* — physics, AI, and taps are
  untouched, which is why the AI note in §2.2 is safe.
3. **Wind force** — one conditional acceleration in the
   hero's airborne/grounded physics while a gust is live
   in L12's arena, plus a gust timer. ~20 lines. It is
   deliberately *not* a general weather system.
4. **Boss config generalisation** — `pendingBoss` →
   `pendingBossCfg` + body-size fields on `Boss`. A
   refactor of one class and five `authorLevel` cases;
   King Gear's behaviour must be byte-identical under
   his config (the Phase C harness diff is the proof).
5. **Room strip bookkeeping** — `inRoom`, `courseW`,
   `roomReturnX/Y`, camera-clamp switch, strip rebuild
   on entry. ~80 lines, all in the level runtime — the
   §3.2 decision exists precisely to keep this list
   this short.
6. **Parser clamp** — `o.type > O_CRACK` becomes
   `o.type > O_SHARD` (types 24–27 join the format);
   JSON v3's `"rooms"` is optional-key additive, the
   same shape as v2's `worldW` bump.

**Designed around, NOT assumed (explicit non-goals):**

- **No separate room scenes / no level-state snapshots.**
  §3.2's strip is the whole answer. Any future design
  that wants a *detached* interior (a shop, a house)
  starts from the strip, not from a scene manager.
- **No equipping, no gear stats, no gear rarity.** Eight
  passives, always on. The moment gear needs a loadout
  screen it has stopped being this game's gear system.
- **No gear in the boss *damage* path.** Gear changes
  the hero's survivability and movement, never his
  damage output — sub-boss and King Gear HP numbers stay
  meaningful for every player (§2.5). A "stronger
  shells" piece was considered and rejected for exactly
  this reason.
- **No tube network UI, no tube naming, no more than 3
  world links.** Discovery + two map icons is the whole
  surface. Fast-travel sprawl is a different game.
- **No new hero, no ninth gear, no shard trading.**
  The counts (5 heroes, 8 gear, 20 shards, 5 bosses)
  are the expansion's closed set; §1.4's audit table is
  priced for exactly these effects.
- **The teaser AI never uses doors, rooms, tubes, or
  vaults** (§3.5/§4.4 doctrine) — attract mode sells the
  *course*, and a teaser that wanders into a room would
  also break the teaser's 60 s rotation timing.

**Open questions for Jeff (flagged, not blocking):**

- The Phase A debug gear-grant (§7): ship it hidden,
  ship it as a cheat-code easter egg, or cut it before
  release? Spec recommends: keep during the expansion
  builds, cut in the release-candidate build.
- Sub-boss *names on the intro card*: King Gear gets a
  banner (KG §6.1); this spec gives sub-bosses the same
  banner at their gate slam. If that feels like too much
  ceremony four extra times, the card line "⚠ SOMETHING
  BIG SLEEPS AHEAD" on L4/L8/L12/L16 is the cheap
  alternative — build picks one in Phase C, not both.

---

*End of spec. Companion work this unlocks, in order:
rendered-art briefs for the four sub-bosses (§2 visual
briefs are written for that pass), the Phase A build
brief (§7), and a BOSS_DESIGN.md amendment if Phase D's
King Gear verification (§7) ever moves a KG §7 number.*
