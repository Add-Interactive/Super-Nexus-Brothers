# Mata Bros

A fully playable 16-bit-style pixel-art platformer world that is also a real
Android **HOME launcher**. Your phone becomes a living game level: your actual
installed apps stand on platforms as collectible icons, gear-turtles patrol the
level and react to you, and an original explorer hero walks and jumps
around the world at your command.

> **Name note (v1.0):** the game was renamed **Mata Bros** for Jeff's sister's
> two boys. The lead hero **Pax** is now **Nando** and the robot **Bolt** is now
> **Leo** — same characters, same art, new names (likeness-based art for the
> boys comes later). Nova, Gearbeard and Vex are unchanged. Historical version
> notes below (v0.1–v0.99) keep the names as they were when those builds
> shipped. For developers: internal identifiers did **not** change — code
> constants (`CH_PAX`, `CH_BOLT`), art/resource names (`pax_*`, `bolt_*`),
> prefs keys and the package id still use the old names; only display strings
> moved. The package-id rename is deliberately deferred to the later
> build-system phase — it is a planned step, not an oversight.

> **IP note:** Every sprite, name, and piece of art in this project is original.
> Backgrounds and character sprites are rendered pixel-art images generated for
> this project (sprites chroma-keyed from magenta with `assets-src/key_sprites.py`);
> props, platforms, and particles are drawn in code. It is a generic homage to
> 16-bit platformers — no Nintendo/Mario assets, sprites, music, characters, or
> names are used.

- Package: `com.addinteractive.supernexus`
- Portrait-locked, single Canvas view, pure framework Java (no engine)
- Registers as HOME + LAUNCHER; "SET AS HOME" on the world map uses the
  Android RoleManager HOME request.

## Flow

1. **Load screen** — pixel title, loading bar, rotating gameplay tips (~2.2s, tap to skip).
2. **World Map** — 20 level nodes on a winding path across 5 zones. Level 1 is
   unlocked; clearing a level unlocks the next (persisted). Locked nodes show a padlock.
3. **Level** — parallax sky/hills/clouds, tiled checker dirt, platforms, Nexus
   blocks, a star-flag goal, patrolling gear-turtles, and your real apps as
   collectible icons. Reach the flag to clear the level (+10 coins).
4. **Level Builder** (v0.3) — the red **BUILD** button on the world map opens a
   full drag-and-drop editor for any of the 20 levels (see below).

## The 20 levels

| # | Level | Zone |
|---|-------|------|
| 1 | First Steps Field | Zone 1 — Pixel Plains |
| 2 | Breezy Brick Hills | Zone 1 — Pixel Plains |
| 3 | Turtle Trot Trail | Zone 1 — Pixel Plains |
| 4 | Plains Gatehouse | Zone 1 — Pixel Plains |
| 5 | Glowcap Grotto | Zone 2 — Circuit Caverns |
| 6 | Copper Wire Deep | Zone 2 — Circuit Caverns |
| 7 | Battery Basement | Zone 2 — Circuit Caverns |
| 8 | Crystal Capacitor | Zone 2 — Circuit Caverns |
| 9 | Cloudstep Climb | Zone 3 — Sky Circuit |
| 10 | Balloon Byte Bridge | Zone 3 — Sky Circuit |
| 11 | Storm Coil Spires | Zone 3 — Sky Circuit |
| 12 | Aurora Airship Deck | Zone 3 — Sky Circuit |
| 13 | Brass Boiler Run | Zone 4 — Gearworks Depths |
| 14 | Piston Pit | Zone 4 — Gearworks Depths |
| 15 | Clockwork Catacombs | Zone 4 — Gearworks Depths |
| 16 | The Great Flywheel | Zone 4 — Gearworks Depths |
| 17 | Starlight Ramparts | Zone 5 — Star Nexus Castle |
| 18 | Comet Courtyard | Zone 5 — Star Nexus Castle |
| 19 | Nexus Throne Steps | Zone 5 — Star Nexus Castle |
| 20 | Final Star Gate | Zone 5 — Star Nexus Castle |

All 20 levels are enterable in v0.1: the engine is parameterised per level
(seed-generated platform layouts, zone palettes, turtle count/speed).

## Controls (v0.3 — virtual gamepad)

The hero is driven by an on-screen gamepad (play mode and builder TEST mode):

- **Bottom-left ◀ ▶ buttons** — hold to run. Smooth acceleration/deceleration,
  snappy top speed; release and friction stops him. Facing flips the sprite.
  Buttons are true multi-touch: hold ▶ and tap/hold JUMP at the same time.
- **▼ button** (above the direction pair) — fast-fall / dive while airborne.
- **Bottom-right A / JUMP button** — jump. **Variable height**: tap for a short
  hop, hold for the full jump (~5.9 cells — still clears the 5.1-cell tier gap).
  Includes ~100 ms **coyote time** and ~120 ms **jump buffering**, so jumps feel
  responsive instead of slippery.
- **Tap interactions remain** for objects, not movement: tap an **app icon** to
  launch it (+1 coin); tap a **Nexus block** to bump it (or jump under it);
  tap a **gear-turtle** to shell it, tap the shell to send it sliding.
- **Stomping** is done with the gamepad now: land on an enemy from above.
- Tap-to-walk and swipe-up jump were **removed** in v0.3 (they fought the pad).
- **MAP / EDIT button** (in level) — back to the world map (or to the builder
  in TEST mode). **APPS button / ALL APPS** — full app grid overlay.
- **Back** — closes the app grid, or returns from a level to the map.

### Getting hurt (new in v0.3)

Hearts are **real** now: you have **3 hearts**. Touching a hazard (spikes, lava,
a lit fire vent, a saw) or an enemy's side costs 1 heart, with knockback and
~1.2 s of invincibility (the hero blinks between full and ~40% opacity — never
fully invisible). At 0 hearts the level restarts with hearts refilled; coins
are kept. A kicked **sliding shell hurts too** — give it room. Stomping follows
the per-enemy rules in the table below.

## HUD (all real data)

- **WORLD z-l** and level name
- **SCORE** = your real battery %
- **COINS** = collected coins, persisted across sessions
- **TIME** = your real clock
- Hearts = your 3 real lives (v0.3)

## The cast (meet them on the loading screen)

- **Nando** — the Nexus Explorer. Curious, brave, first to tap a mystery block. Double jump.
- **Leo** — a cheerful little robot sidekick. Beeps when treasure is near. It is always near. Hover jets, and fire can't hurt him.
- **Captain Nova** — star-captain cat. Naps between galaxies; lands on her feet in all of them.
- **Gearbeard** — the oldest gear-turtle in the Depths. Grumpy, wise, and undefeated at shell chess.
- **Vex** — Nando's rival. Fast, smug, and somehow always ahead — until the flag.

## v0.2 — what's new

- **Rendered zone backgrounds**: one detailed pixel-art backdrop per zone
  (1080×1920) with a subtle hero-tied parallax drift, plus a rendered world-map
  backdrop; a light code-drawn layer (twinkling stars, drifting clouds) on top.
- **Rendered sprites**: the hero has real idle/walk/jump frames; gear-turtles use
  a rendered walk sprite and a shell-only sprite (the sliding shell rolls);
  the v0.1 code-drawn sprites remain as fallbacks.
- **Full-screen levels**: the seeded layout now fills the whole portrait screen —
  a guaranteed staircase platform chain climbs from the ground to just under the
  HUD (tier gap 5.1 cells, inside the hero's ~5.9-cell jump), extra seeded
  platforms fill each tier, and app icons spread across the whole layout
  (chain platforms first, so they're all reachable; the flag stays on the ground).
- **Level dressing**: 6 platform styles (classic, brick, riveted metal, cloud,
  wood, crystal-stone) mixed per zone, zone-themed props on platforms and ground
  (bushes/signposts, crystals/glowcaps, coils/banners, rotating gears/pistons/
  valves, castle banners/flickering torches), textured ground (pebbles, cracks,
  rivets, crystal glints, grass tufts), and ambient particles per zone
  (pollen, cavern motes, sky sparkles, rising embers, falling star sparkle).
- **The cast on the loading screen**: all five characters lined up with name
  labels and rotating one-liners, alongside the loading bar and tips.

## Level Builder (v0.3) — the manual

Open it with the red **BUILD** button on the world map. It opens on the last
level you played; use the **◀ ▶ arrows** next to the level name in the top bar
to switch to any of the 20 levels (locked levels can be edited too — building
is creative mode). Levels with a saved custom layout carry a gold **B** badge
on the world map, and normal play from the map uses the custom layout.

**The scene is alive while you edit**: enemies patrol, hop, fly and dash, saws
run their tracks, fire vents cycle, moving platforms glide — what you see is
what plays.

### The object library (bottom tray)

The tray slides up/down by its handle. Seven category tabs, every item a live
animated preview with a name label:

- **LAND** — platforms in all 8 styles (Classic, Brick, Metal, Cloud, Wood,
  Crystal, Bridge, Island), Stairs, Slope. Platforms resize from 1–14 cells.
  Stairs and slopes use stepped collision under a smooth look — no fakes.
- **BLOCKS** — Nexus Block (bump for coins), Solid Block (stand on it, bump
  your head, can't walk through it), Spring Pad (launches the hero ~14 cells),
  Mover Side / Mover Up-Dn (moving platforms that carry the hero, dotted rail
  shows the path), Belt Right / Belt Left (conveyor platforms that push the
  hero along while he stands on them).
- **HAZARDS** — Spikes (1–4 cells wide), Fire Vent (warning puff, then a timed
  flame burst), Saw Short / Saw Long (a spinning saw running a track), Lava Pit.
- **ENEMIES** — seven kinds, each with a real, different ability (table below).
- **DECOR** — the zone's prop set (bushes, crystals, coils, gears, torches…),
  purely decorative, no collision.
- **APPS** — your real installed apps. Drag one onto the level to place its
  icon as a launcher (tap in play = open the app, +1 coin). A customized level
  contains **exactly** the icons you placed — the auto-spread is replaced.
  Max 30 app icons per level.
- **SPECIAL** — Star Flag (the goal), Hero Start, Coin (walk-through pickup,
  +1 coin). There is always exactly one flag and one start: placing a new one
  moves the existing one.

### Editing gestures

- **Drag** an item out of the tray: a ghost follows your finger with a lift
  shadow and a snap highlight (half-cell grid). Release to place — particle
  burst included. Or **tap** a tray item to *arm* it, then tap the level to
  place it (tap the item again to disarm).
- **Drag a placed object** to move it. **Tap it** to select: a pulsing ring and
  a floating toolbar appear — **DEL** (delete), **FLIP** (mirror), **VAR**
  (cycle style/behavior: platform style, mover direction, belt direction, saw
  track, decor type, enemy kind), **DUP** (duplicate), and **W− / W+** width
  buttons on resizable objects.
- **UNDO** (top bar) — up to 20 steps. **SAVE** persists the layout.
  **TEST** plays your layout immediately with the gamepad (sandbox: clearing
  a TEST does not unlock anything; the MAP button reads EDIT and returns you
  to the builder). **RESET** restores the seeded default (asks first).
  **EXIT** returns to the map — with unsaved changes it asks
  SAVE+EXIT / DISCARD / CANCEL.
- The ground row always exists and can't be deleted; there are no pits.

### Enemy abilities

| Enemy | Behaviour | Stomp rule |
|-------|-----------|------------|
| **Walker** | Classic gear-turtle patrol. | Shells it; stomp/tap the shell to kick it sliding. |
| **Speeder** | Same patrol at ~2× speed, shorter fuse. | Same as Walker. |
| **Hopper** | Hops forward in arcs as it patrols. | Same as Walker. |
| **Winged** | Flies a sine wave across its range, ignores platforms. | Stomp defeats it outright (+1 coin). Side contact hurts. |
| **Charger** | Idles until the hero comes near, then dashes at him, then rests. | Same as Walker (shell it mid-dash for style points). |
| **Spiky** | Patrols; its shell is covered in steel spikes. | **Do not stomp** — you bounce off with knockback (no damage). Side contact hurts. It never shells. |
| **Gear-Bot** | Walks, then periodically stops and pops spikes out. | Stomp it **only while it's moving**: it powers down for ~3 s (+1 coin). While paused with spikes out, stomping bounces you off and side contact hurts. While powered down it's harmless. |

Side contact with any active enemy (or a sliding shell) costs a heart — see
"Getting hurt" above.

### Persistence

Each custom level is JSON in the app's private files
(`custom_levels/level_<n>.json`, format `"v": 1`): a list of objects
`{type, variant, x, y, w, flip, rng, pkg, cls}` in cell coordinates. Loading is
defensive — a corrupt or flag-less file falls back to the seeded default and
never crashes. Deleting a level's file (or RESET in the builder) restores the
seeded default.

## v0.3 — what's new

- **Level Builder** (above): full drag-and-drop editor, 7-tab object library,
  undo, test mode, per-level JSON persistence, custom badges on the map.
- **Virtual gamepad + real platformer controls**: multi-touch ◀ ▶ ▼ and a big
  JUMP button, acceleration/friction running, variable jump height, coyote
  time, jump buffering. Tap-to-walk removed.
- **Hero visibility fixes**: the hero is always drawn on top of everything,
  with a dark outline, soft glow and drop shadow; he's clamped on-screen at
  all times; respawns get a flash ring; a bouncing edge arrow points to him
  if he ever leaves the visible area; the hurt-blink never goes fully invisible.
- **Real hearts + hurt system**, springs, moving platforms, conveyors, solid
  blocks, stairs, slopes, coins, and hazards (spikes, fire vents, saws, lava).
- **Seven enemy kinds** with distinct abilities (table above).

## v0.4 — what's new (side scroller + SNES controller deck)

- **True side-scrolling levels**: seeded levels are now **5 screens wide
  (270 cells)**. A smooth camera follows the hero (background bitmap parallaxes
  at 0.35x, fallback hills at 0.6x, world at 1.0x); off-screen objects are
  culled from drawing. The route — platforms, app icons, Nexus blocks, coins,
  hazards and enemies — is spread along the whole length.
- **Ground gaps / pits**: the ground is a series of solid runs (22–42 cells)
  separated by pits 4–11 cells wide, with a solid start run and a solid finish
  run where the flag stands. Narrow pits (≤7 cells) are plain full-speed jumps.
  Every wider pit has a guaranteed crossing aid: a floating platform chain, a
  moving-platform ferry, a spring pad on the near edge, or a staircase with a
  bridge over the top. Some pits have a lava pool glowing at the bottom
  (visual only).
- **Pit falls**: dropping into a pit costs 1 heart and respawns you at the
  last safe ground spot you stood on (with brief invincibility and a camera
  snap). Losing all 3 hearts restarts the level, as before.
- **Progress bar**: a slim bar under the HUD shows your position through the
  level, with screen dividers and a flag marker at the end.
- **Dedicated SNES-style controller deck**: the screen now splits — game
  viewport on top (~76%), controller deck below. The game moved up; nothing
  control-related floats over the level anymore. The deck is a classic SNES
  gamepad: light-grey rounded body, a dark **plus-shaped D-pad** (◀ ▶ run,
  ▼ fast-fall, ▲ also jumps), four round buttons in a diamond in US SNES
  purple two-tone (**A** = jump, **B** = fast-fall/dive, X/Y decorative for
  now), and grey **SELECT** (= All Apps) / **START** (= Map) pills in the
  centre. Multi-touch pointer tracking is unchanged — hold a direction and
  jump at the same time.
- **Builder in its own space**: the editor's level view uses the exact same
  viewport rect as play mode, and the tray/toolbars live in the reserved deck
  space below — the tray no longer covers the level you're building.
- Builder/custom levels remain **single-screen** for now (camera locked);
  wide 5-screen building is a future update.

## v0.4.1 — first phone-test fixes (2026-12-07)

From Jeff's first v0.4 phone test: level 1 not scrolling, hero disappearing
walking left, jump feeling broken.

- **Level 1 scrolls again**: a custom-level file saved by the builder —
  even SAVE pressed with no real edits — shadowed the wide seeded level in
  play. Now a stored layout that is object-for-object the seeded default is
  migrated away (file deleted, logcat `SNB`) and the wide level is used; the
  comparison regenerates the seeded layout at the file's own ground anchor,
  so v0.3-era saves are recognised too. The builder also refuses to write a
  custom file for an unedited default layout. Genuinely edited levels are
  untouched.
- **Hero no longer vanishes facing left**: bitmap flipping used an inverted
  destination rect (left > right), which some Canvas implementations draw as
  nothing. Flipping now uses a canvas translate/scale(-1,1) transform — hero,
  his outline stamps, and turtles alike.
- **Jump fixed + controls polished**: a quick tap could deliver DOWN+UP
  between two frames, and the variable-height cut then clamped the jump on
  its very first frame (~0.8-cell hop). The cut now waits 0.09s, so every
  tap gives a real hop. Also: jump buffer 0.12 -> 0.15s, coyote time
  0.10 -> 0.12s, split gravity (rise 54 / fall 74, max fall 48), softer
  ground friction (130 -> 115), A/B touch targets +20% and D-pad arms +15%
  beyond the drawn art, and D-pad sliding now works between all arms —
  sliding onto the ▲ arm jumps.

## v0.7 — the release polish build: sound, cards, pause + settings, battery manners, teaching hints, stars, haptics (2026-12-07)

- **SOUND — the game is no longer silent, and there are still no audio
  files.** A new `Snd` engine synthesizes everything as PCM in code (the
  Nexus Gearworks pattern). **Music:** an original chiptune loop per zone
  (square-wave lead + triangle bass + noise hats + soft kick, composed as
  note tables; the caverns get an echo) — bright plains, minor caverns,
  light sky, industrial depths, dramatic castle. Levels play their zone
  theme; the map and start screen play the plains theme at reduced gain;
  intro/demo/attract play music too. **SFX:** jump, coin, stomp, shell
  kick, shell-kill chains that rise in pitch per combo, block bump, spring
  boing, power-up arpeggio, a 1-up-style Heart Capsule jingle, hurt, pit
  fall, a flag fanfare, and UI blips — all precomputed blips mixed live.
  The engine starts/stops with the host activity; if audio is unavailable
  the game simply stays silent.
- **LEVEL INTRO CARDS + CLEAR SCREENS.** Starting a level from the map
  shows a ~1.6s card — *WORLD 1-1*, the level name, its zone, Pax and his
  hearts — over the dimmed level (tap to skip). Clearing a level in player
  mode ends on a **LEVEL CLEAR panel**: your time, the coins earned *this
  level*, hearts left, and your stars animating in. Demo/TEST/WATCH clears
  behave exactly as before.
- **PAUSE + SETTINGS.** The deck's START pill is now **PAUSE** in player
  runs (Back pauses too): RESUME / RESTART LEVEL / SETTINGS / QUIT TO MAP,
  the level frozen behind the panel. **Settings** is also on the map and
  the start screen (SETTINGS button, top-right): MUSIC and SFX volume
  sliders, HAPTICS on/off, ATTRACT on/off (the map's idle auto-demo), and
  INTRO on/off (the start screen's 10-second cinematic). Everything
  persists and applies live. Defaults: music 70, SFX 80, haptics on,
  attract on, intro on.
- **BATTERY MANNERS.** This is a home screen, so the self-playing modes
  (intro, attract, demo) now render at ~30fps, and after ~10 minutes of
  continuous self-play they ease to ~15fps with halved particle counts.
  Any touch returns full rate instantly.
- **LEVEL 1 TEACHING PROMPTS.** Until you clear Level 1 once, floating
  plaques teach as you go: *HOLD > TO RUN* at the start (fades once you've
  run for a second), *A = JUMP THE GAP* at the first pit, *STOMP!* over
  the first turtle, *WALK IN = KICK - B = CARRY* at your first shell, and
  *TRY IT!* at the first power-up — each retiring the moment you do the
  thing. Never in TEST/WATCH/demo.
- **STAR RATINGS.** Clearing a level earns 1–3 stars: one for the clear,
  +1 for a near-clean run (at most 1 heart lost — pit falls count), and
  +1 for beating **par** (par = the level's world width ÷ 10.5 cells/sec,
  a brisk flowing run, not a perfect one). Best ratings persist per level,
  show as gold stars under the map nodes, and the map header totals them
  (*STARS: n/60*). Custom-built levels earn no stars.
- **HAPTICS.** Short pulses for stomps, kicks and power-ups, a double
  pulse for hurt, a long one down a pit, and a three-pulse celebration at
  the flag — all through the VIBRATE permission, all silenced by the
  HAPTICS setting, and **never during self-play** (a phone idling as a
  home-screen background must not buzz on a table).

## v0.6.1 — intro teaser rotation (2026-12-07)

- **The intro movie is now a TEASER ROTATION.** The start-screen cinematic
  no longer runs Level 1 forever: Pax runs randomly through the levels in
  the background so you see other worlds — including **locked levels** you
  haven't opened yet (it's a teaser; everything still runs under demo
  rules: no unlocks, no saved coins).
- **Finale first.** Each rotation opens with the last levels as the hook —
  **Level 20, 19, 18, 17, 16** in that order — then continues with a
  **shuffled random order of all 20 levels**, reshuffled every full pass,
  never repeating the level just shown (and the first shuffled pass never
  starts with Level 16 again).
- **Switches every ~60 seconds**, or sooner on a clear or 3 AI fails —
  whichever comes first — with a short dip-to-dark cross-fade instead of a
  hard cut. A small caption in the corner names what's playing:
  *TEASER - WORLD 5-4 - NEXUS THRONE STEPS*.
- **The map attract mode (25s idle) uses the same teaser rotation.** The
  map DEMO button is unchanged — it still walks the levels in progression
  order.

## v0.6 — start screen + intro movie, in-game SELECT app menu, polish pass 2 (2026-12-07)

- **The load screen is now a GAME START SCREEN.** It no longer
  auto-advances and there is no tap-to-skip: after a brief (~0.9s)
  LOADING shimmer, the pixel title, cast row and a big pulsing **START**
  button wait for your tap. START goes to the world map. Since this app
  is the HOME screen, pressing Home lands here — START is one tap in.
- **Animated intro movie, in-engine.** If START isn't tapped within
  **10 seconds**, an intro cinematic fades in *behind* the start screen:
  it is literally the game playing itself — the v0.5 auto-play AI running
  seeded Level 1's wide layout with the real camera, enemies, shells and
  power-ups, rendered by the normal level renderer (no video files, no
  new assets). The title and START stay on top over a translucent panel
  while it plays; it loops (clear or 3 failed attempts restarts the run)
  and START enters the map instantly at any point. A small **INTRO**
  button starts the movie immediately. The intro runs under demo rules:
  no unlocks, and any coins it collects are snapshotted and restored when
  it ends — your save is never touched. The map's 25-second attract mode
  is unchanged.
- **APPS button on the start screen**, right next to START, opens the app
  menu directly — no detour through the map. (The map's ALL APPS button
  and the in-level SELECT pill still work too.)
- **All Apps is now an in-game SELECT MENU.** The scene behind it — the
  level, the map, or the intro cinematic — keeps rendering, dimmed,
  behind a translucent panel with a chunky pixel border and a SELECT APP
  banner. Opened from a level, the level **pauses** behind the menu; from
  the start screen the intro keeps playing behind it. Apps are
  **organized by type** under banner sub-headers — GAMES, SOCIAL,
  MUSIC & VIDEO, PHOTOS, SHOPPING, TOOLS, OTHER (empty sections hidden).
  Typing comes from Android's own app category
  (`ApplicationInfo.category`, API 26+) with a package-name heuristic
  fallback for common apps; apps are alphabetical inside a section.
  Layout is spacious now: 3 columns of big icons (~4.6 cells) with labels
  and generous gaps, smooth scrolling with momentum and a scrollbar nub,
  a big red X (and phone Back) to close.
- **Graphics polish pass 2** (all code-drawn, no new assets): animated
  start title (gentle bob, shine sweep, twinkling stars, drifting
  clouds); a mid-ground parallax silhouette layer in every zone at 0.55x
  (plains hills, cavern crystals, sky islands, gearworks towers, castle
  ramparts) between the background art and the world; lava pits shimmer
  and throw rising embers; PIXEL PLAINS clouds carry sky sparkles;
  platform faces are two-tone (lit band over shade band); app-icon
  pedestals pulse a soft gold glow ring; the flag finial sparkles;
  walkers and Gear-Bots bob with their stride; a glint rides the rim of a
  spinning shell; the Star Spark trail cycles a rainbow; the HUD bar got
  a thin pixel frame and the progress bar's marker is now a mini Pax head
  (teal cap + face) instead of a plain dot.

## v0.5.1 — enemy gravity + edge awareness (2026-12-07)

- **Enemies have gravity now.** Every ground enemy (and every shell)
  falls to the first surface below it, using the same floor rules as Pax
  — ground runs, platforms, moving platforms (they ride them), solids
  and stair steps. Place an enemy in mid-air in the builder and at level
  start it drops onto whatever it lands on, then starts patrolling
  *that*. Place one over a pit with nothing under it and it falls in and
  is gone — nothing hangs in the air any more.
- **Enemies know their floor.** Patrol limits are no longer fixed when
  the level loads: they come from the surface the enemy is actually
  standing on, re-checked every time it lands. Walkers probe the ground
  ahead and **turn at pit edges and platform ends** instead of walking
  off; Chargers brake their dash at an edge; Hoppers pick hop lengths
  that land back on their own surface (and hop in place when both ways
  are bad). If the floor moves out from under an enemy — a platform
  slides away, the surface changes — it falls to whatever is below and
  carries on patrolling there.
- **Shells still don't care about edges**: a sliding shell rolls off,
  keeps its speed while it falls, lands on a lower surface and keeps
  sliding (it can even catch the far lip of a narrow pit). It only dies
  when it falls out of the world, same as Pax. Winged enemies still fly;
  only their shell form falls.

## v0.5 — builder overhaul, wide building, power-ups, shells, AUTO-PLAY (2026-12-07)

- **Builder UI rebuilt around big targets.** Nothing builder-related sits
  under the system bars or the play HUD any more: the level menu (PREV /
  NEXT / UNDO / RESET) is a band INSIDE the game viewport below a safety
  margin, every button at least ~3.2 cells tall. The bottom deck is
  contextual: the object library opens from a big **+ LIBRARY** button
  (~45% of the deck) whenever the tray is closed, and the open tray carries
  an equally big **CLOSE** button in its header — the library can never be
  stranded shut. With an object selected the deck shows DELETE / FLIP /
  VAR / DUP / W- / W+ / DONE (the cramped in-canvas toolbar is gone); with
  nothing selected it shows LIBRARY / TEST / WATCH / SAVE / EXIT. Tray tabs
  are taller with an unmistakable selected state, and a one-line hint bar
  always says what to do next ("TAP AN ITEM TO ARM IT, THEN TAP THE
  LEVEL…"). Drag-from-tray, tap-to-arm, half-cell snap, 20-step undo,
  RESET, the dirty-exit dialog and the gold B badge all carry over.
- **The builder builds WIDE levels now.** Opening any level with no
  genuine custom loads its full 270-cell seeded layout as editable
  objects, ground included: ground is a placeable **GROUND RUN** object
  (LAND tab) and pits are simply the gaps between runs — delete, move or
  resize runs to reshape the terrain. The editor has its own camera: a
  **minimap strip** in the deck shows the whole level with a bright
  viewport window (tap or drag to jump there), **◀ PAN / PAN ▶** buttons
  scroll on hold, and dragging an object against the viewport edge
  auto-pans. Custom files are now JSON **v2** (they store the world
  width); v1 files still load as legacy single-screen levels. TEST and
  WATCH play the full wide custom from x=0, and playing a wide custom
  from the map scrolls exactly like a seeded level.
- **Level 1's old saved layout was reset at Jeff's request** so it starts
  fresh on the wide map: v0.5 deletes level 1's stored custom layout once,
  on first launch (no other level is touched).
- **Object detail pass** (code-drawn only, no new art files): platform
  rivets, top highlights and underside shadows per style; Nexus blocks get
  corner bolts and an animated shine sweep; spring coils are shaded;
  spikes and saws carry a danger glow; coins sparkle; the goal flag waves
  in segments with a star emblem; ground edges gain per-zone trim (circuit
  traces, star flecks).
- **Power-ups** — three original pickups, bobbing and glowing, placeable
  from the SPECIAL tab and sprinkled 4–5 per seeded wide level (one heart
  max): **STAR SPARK** (8s invincible + faster, enemies touched flip away),
  **HEART CAPSULE** (+1 heart, max 5; +5 coins when full), **POWER BERRY**
  (Pax grows ~30% for 20s: one-stomp defeats incl. a paused Gear-Bot, and
  the first hit shrinks him instead of costing a heart). The B button is
  now labelled **USE**.
- **Turtle shells, classic rules.** Stomping a turtle now leaves a STILL
  shell (it no longer goes flying). Walk into a still shell to **kick** it
  sliding; press **B** next to one to **pick it up** (carried overhead),
  **B** again to **throw** it; damage while carrying drops it. A sliding
  shell defeats every enemy it touches (+1 coin each), bounces off solid
  blocks and walls, falls into pits, and hurts Pax from the side — stomp
  it to stop it dead. A still shell wakes after ~12s (it wobbles as a
  warning for the last 2s). Shells defeat even Spiky and a paused
  Gear-Bot — that's the point of a shell.
- **Damage fix:** Pax was taking damage on clean top landings. The stomp
  test read his vertical speed AFTER floor collision had already zeroed
  it, so ground landings on enemies never registered as stomps; and the
  feet test tunnelled at high fall speeds. The impact speed and foot
  position are now captured before collision resolution, with a generous
  tolerance — no damage on any clean top landing, for every stompable
  enemy.
- **AUTO-PLAY — the self-playing home screen.** A heuristic AI driver
  plays through the same pad inputs as the player (identical physics, no
  teleporting): it runs for the flag, times jumps over pits with a safety
  margin, hops platform chains, waits for and rides ferries, bounces
  springs, climbs stairs/bridges, stomps or leaps enemies, kicks still
  shells forward, and learns within the run — a pit it fell into gets an
  earlier jump next try, an enemy that hurt it gets leapt over. Three
  doors in: **WATCH** in the builder (auto-plays the level being edited;
  "AUTO CLEAR!" on success, gives up after 3 failed attempts), **DEMO**
  on the world map (rotates through levels; clears don't unlock or save
  coins), and **attract mode** — leave the map idle ~25 seconds and the
  game starts playing itself, like a living wallpaper. Any touch or Back
  ends auto-play instantly. Honest note: the AI is a heuristic, not a
  solver — a surface-graph analysis (`hidden_files/verify_ai.py`) confirms
  a route its own rules can execute exists on all 20 seeded levels, but
  wild custom levels can still stump it; that's what the 3-strikes
  rotation is for.

## v0.8 — THE HOME SCREEN BUILD: dock, notifications, calendar, time-of-day, themes, widget billboard, quick toggles (2026-12-07)

The build that turns the game into a real daily-driver home screen. Every new
integration is opt-in and fail-soft: no permission, no service, no widget —
the feature quietly hides and the game runs exactly as before.

- **A. FAVORITE DOCK** — 4 favorite-app slots in the SNES deck centre (above
  the SELECT/START pills) and the same 4 slots as a slim bar on the MAP and
  START screens, one shared state. Tap = launch. Long-press = the apps menu
  opens in PICK mode ("PICK AN APP FOR THIS SLOT") and tapping an app assigns
  it. **(Amended in v0.95: long-pressing a FILLED slot now opens that app's
  action sheet — OPEN / CHANGE APP / APP INFO / REMOVE FROM DOCK — and
  CHANGE APP is what opens the pick mode. A "+" slot still goes straight to
  the picker.)** Persisted as `dock_i_pkg` / `dock_i_cls`. First-run defaults come from
  the system (default dialer, default SMS app, camera, default browser) with
  package-guess fallbacks; an unresolved slot shows "+" and opens the picker
  on tap.
- **B. NOTIFICATIONS IN-WORLD** — a `NotificationListenerService` keeps
  per-package unread counts and the latest 15 notifications; counts persist
  to prefs so badges survive process death approximately. Red pixel badges
  appear on in-world app pedestals and in the All Apps menu. The map's MAIL
  signpost shows the total unread count and opens a NOTIFICATIONS game-menu
  panel (tap a row to launch that app; an ENABLE NOTIFICATIONS footer opens
  the system listener settings when the listener is off). Settings has a
  NOTIFICATIONS row showing ON/OFF. **Privacy: notification text is shown
  only inside that panel — never on the start screen or in attract mode.**
- **C. CALENDAR SIGNPOST** — the map's NEXT signpost shows the next event
  starting within 7 days ("TITLE - TODAY/TOMORROW/WEEKDAY + time") via
  `CalendarContract.Instances`, re-queried on map entry and every 60s.
  `READ_CALENDAR` is a runtime permission requested when the signpost (or the
  Settings CALENDAR row) is tapped while ungranted; without it the signpost
  reads "CALENDAR - TAP TO ENABLE". No calendar provider = the query returns
  nothing and the signpost just says nothing is coming up.
- **D. TIME-OF-DAY WORLD** — the sky on the map, start screen and in levels
  (editor excluded) blends ~55% toward the real local hour: NIGHT 21–05
  (deep blue, stars, moon), DAWN 05–08 (peach horizon, low sun), DAY 08–17
  (as before, high sun), DUSK 17–21 (orange/purple, low sun, early stars).
  Sun/moon ride the parallax background layer; zone identity survives — it's
  a blend, not a replacement. Settings toggle TIME WORLD (default ON; OFF =
  always DAY). Phase rechecked every ~30s.
- **E. THEMES + PAX STYLE** — three UI packs recolor all chrome (deck,
  menus, panels, HUD frame, map and start chrome, builder seams): CLASSIC
  (the v0.7 look), NEXUS GLOW (near-black chrome, cyan/magenta neon trims),
  PAPER SUNSET (warm cream panels, orange/brown ink). Settings THEME row
  cycles them live; persisted as `set_theme`. PAX STYLE cycles Pax's cap
  (TEAL / RED / VIOLET) in his **code-drawn** appearances — map marker,
  progress-bar head, start-screen cast, intro card. **Honest note: the
  in-level hero is a bitmap and stays classic teal; recoloring the bitmap
  set is a future art task.**
- **F. MAP WIDGET BILLBOARD** — MainActivity is now a FrameLayout hosting
  ONE real Android widget in a pixel-framed billboard on the world map
  (~55% wide, ~14% tall, under the header; the level bands shift down to
  make room). Settings MAP WIDGET row: PICK runs the system widget picker +
  bind + configure flow; REMOVE deletes it. The widget is a real view — its
  taps go to the widget — and it only shows while the map is up with no
  menus open. Any failure anywhere in the host flow = no billboard, game
  unaffected.
- **G. QUICK TOGGLES** — a big-row panel from the pause menu and from
  Settings: WIFI and BLUETOOTH open their system settings pages, TORCH flips
  the real camera torch (guarded, toast on failure), DO NOT DISTURB opens
  notification-policy settings, BRIGHTNESS is an in-panel slider that writes
  system brightness when the write-settings grant exists (otherwise tapping
  it opens that grant screen), AIRPLANE opens its settings page.

## v0.9 — CHARACTER SELECT + ABILITIES, HAND-DESIGNED LEVELS, ICON CLOUDS, FINAL BOSS (2026-12-07)

### The cast is playable — all five heroes

Tap a hero on the start screen's cast row (or MAP → CAST) to choose your
player; the choice persists (`char` pref) and the map marker becomes that
hero. Pax keeps his bitmap sprites; Bolt, Nova, Gearbeard and Vex are
code-drawn pixel sprites in the same family. Everyone shares the hero
physics box — what differs is ONE special ability each:

| Hero | Ability | Controls | Numbers |
|------|---------|----------|---------|
| PAX | **Double Jump** | press A again mid-air | 2nd jump at 85% power, horizontal speed × 0.55 — a height tool: ~11.6 high / ~17 long |
| BOLT | **Hover Jets** | hold A while falling | fall capped at 6 cells/s for up to 2.2 s (meter refills on landing); also immune to FIRE VENTS (metal body) — not spikes/lava |
| CAPTAIN NOVA | **Wall Climb** | press toward a wall (solids, blocks, CLIMB WALL columns) | climbs at 7 cells/s, ▼ slides down at 9, jump while climbing = wall jump away; +12% run speed |
| GEARBEARD | **Shell Guard + Ground Pound** | hold ▼ on the ground / press ▼ mid-air | guard blocks ALL enemy-contact damage (hazards/pits still hurt); the pound falls at 44+ cells/s, breaks CRACKED FLOOR panels, and pounds count as stomps |
| VEX | **Air Dash** | press B | 0.25 s at 30 cells/s, gravity suspended, passes through enemies unharmed; one air dash per jump, 0.6 s ground cooldown. B still picks up/throws shells first when a shell is in reach — the dash only fires when no shell claims the press |

### Hand-designed levels

The procedural scatter is gone: every level is an AUTHORED design
(`DES_RUNS`/`DES_PITS` ground plans + a per-level feature script in
`authorLevel`) — tiered routes using the full window height, sky routes,
coin arcs, a secret or high route in most levels, and a difficulty curve
(gentle 1–4, one new mechanic each in 5–8, required heroes from 6 on,
gauntlets at 18–20). Five levels have a **gate** — a feature only one
hero's ability passes. A small floating face of the owning hero marks
each gate in-world, and the intro card names NEEDS/RECOMMENDED: if a
required hero isn't picked, the card won't start until you tap the right
hero right there on the card.

| # | Level | Needs | Rec. | The idea |
|---|-------|-------|------|----------|
| 1 | First Steps Field | — | — | Tutorial meadow: three small pits, first turtles, first power-up, one coin tier |
| 2 | Breezy Brick Hills | — | Pax | Brick hills: bridge and spring aids, first sky route, hopper intro |
| 3 | Turtle Trot Trail | — | Gearbeard | Shell arena: a long flat turtle playground — stomp, kick, carry; guard practice |
| 4 | Plains Gatehouse | — | Pax | Mixed aids, first saw, charger patrol, layered tiers |
| 5 | Glowcap Grotto | — | Bolt | Cavern intro: fire vents to time, ferry crossings, mover aid |
| 6 | Copper Wire Deep | **BOLT** | — | The hover gap: a 26-wide chasm only hover jets cross |
| 7 | Battery Basement | — | Vex | Charger country, conveyor rides, spring chains |
| 8 | Crystal Capacitor | — | Nova | Saw runs under a spring-fed sky route; the sneaky line is up high |
| 9 | Cloudstep Climb | **NOVA** | — | The climb shaft: a 15-high wall, then walk its roof over the pit |
| 10 | Balloon Byte Bridge | — | Bolt | Mover ferries and a high sky route over long pits |
| 11 | Storm Coil Spires | — | Pax | Winged flocks, spring chains, double-tier platforms |
| 12 | Aurora Airship Deck | **GEARBEARD** | — | The cracked deck: pound through to the lower route and spring out |
| 13 | Brass Boiler Run | — | Bolt | Vent fields (Bolt walks them), saws, hot conveyor lines |
| 14 | Piston Pit | — | Nova | Vertical movers, stacked tiers, spring shortcuts |
| 15 | Clockwork Catacombs | **VEX** | — | The dash chasm: 19 wide, nothing to land on — dash it |
| 16 | The Great Flywheel | — | Gearbeard | Gear-bot patrols, conveyor loops, hard mixed pits |
| 17 | Starlight Ramparts | **PAX** | — | The high ledge: a floating plat at 9 high only a double jump reaches |
| 18 | Comet Courtyard | — | Vex | Gauntlet: every aid type, dense patrols, no free rides |
| 19 | Nexus Throne Steps | — | Bolt | The hardest road: wide pits, saws, chargers, thin tiers |
| 20 | Final Star Gate | — | — | Gauntlet run, then KING GEAR's arena |

**Gate reach math** (verified in `hidden_files/verify_gen.py` /
`verify_ai.py`): single jump ~14.8 long / 6.75 high · double jump ~17 /
11.6 · dash total ~22.3 · hover ~26 flat / ~31 off a +2 step · climb =
any height on a climb surface. The hover gap (26) beats dash-from-step
(~23.5); the climb wall (15) beats double-jump height (11.6) and its pit
(18) beats double-jump range (17); the pound gate's open second half (16)
beats base range (14.8); the dash chasm (19) beats base and double; the
double-jump gate is 23 wide with the landing plat at 9 high (dash is
horizontal-only and 22.3 < 23). Known cheeses, accepted by design: Bolt's
hover can also cross the dash chasm and the climb pit, and double/dash/
hover can cross the pound gate's second half — the gates block the
*designed* route for everyone else, and the intro card + teasers teach
the intended hero.

**Teasers teach**: the start-screen intro movie and map attract/demo run
each level with its DESIGNED hero (required ?? recommended ?? Pax), and
the teaser caption names them — "TEASER - WORLD 2-2 - BOLT" — so watching
is the hint for who to use. Builder WATCH/TEST play your selected hero.

### Icon clouds

App icons no longer sit on pedestals in the course: they float as
**clouds** in the sky band (top ~16–28% of the view), spread along the
level, bobbing and drifting ±1 cell, with the label and the notification
badge riding the cloud. Clouds are not platforms — nothing collides with
them — and the tap target is generous. The builder shows the cloud glyph
at the sky band too, so placement is WYSIWYG in x.

### Final boss — KING GEAR (Level 20)

Past the gauntlet, an arena: crossing the trigger slams a gate of blocks
down behind you and King Gear wakes — a Gear-Bot at 2× size with a crown
and 3 crown-pip HP. He walks, telegraphs (watch the shake), then CHARGES;
the wall stuns him for 3 s. Hurt him ONLY by stomping him while stunned
or hitting him with a sliding shell (every 2 cycles he hops and drops
two fresh shells — that's your ammo). Each hit makes him faster. Contact
with an unstunned King Gear hurts (Gearbeard's guard and Vex's dash
still work). Beat him and the flag wall crumbles. The demo AI fights him
the same simple way: stomp the stun, kick shells at the walk, dodge the
charge.

### Builder additions

Two new library objects: **CLIMB WALL** (BLOCKS tab; variant cycles its
height 6→21) and **CRACKED FLOOR** (LAND tab; resizable). Both work in
custom levels for fun — customs have no required-hero concept. One-time
migration: saved customs that still match the OLD v0.8 seeded layout are
replaced by the new designs on first v0.9 launch; genuinely edited
customs survive.

## v0.95 — DAILY DRIVER: search, app actions, live apps, HUD actions, weather, gestures, ringer respect, onboarding + two phone-test fixes (2026-12-07)

The release-plan build (Gizmo leads the product now): everything a home
screen gets used for twenty times a day, in game language. Same rule as
v0.8 — every integration is opt-in and fails soft.

- **1. APP SEARCH** — a search bar pinned at the top of the All Apps
  (SELECT) menu. Tapping it raises a native text field (an EditText hosted
  by MainActivity over the painted bar — the same bridge pattern as the
  widget host). Typing filters live: the sections collapse into one flat
  RESULTS grid of label matches (case-insensitive substring). The bar's X
  clears the query and restores the sections; closing the menu or launching
  an app always takes the keyboard down. If the bridge ever fails on a
  device, the bar just sits there inert and the menu works unfiltered.
- **2. LONG-PRESS APP ACTIONS** — hold any app (500ms) in the All Apps menu
  or on an icon cloud in a level and an action sheet opens: OPEN / APP INFO
  (system app-details page) / UNINSTALL (system uninstaller) / ADD TO DOCK /
  HIDE APP. ADD TO DOCK fills the first empty slot; with a full dock the
  sheet turns into a slot picker. HIDE APP removes the app from the menu,
  from search, and from cloud assignment in levels (even in old custom
  levels); Settings → HIDDEN APPS lists them, tap to unhide. The game
  refuses to hide itself. **Dock amendment:** long-pressing a filled dock
  slot now opens ITS sheet (OPEN / CHANGE APP / APP INFO / REMOVE FROM
  DOCK); CHANGE APP is the old pick mode; tap still launches.
- **3. FRESH APPS, LIVE** — the installed-apps cache re-queries on every
  activity resume (throttled) and instantly via a PACKAGE_ADDED /
  PACKAGE_REMOVED broadcast receiver. After a refresh the menu and clouds
  use the new list, dock slots whose app vanished re-resolve to the system
  defaults or fall back to "+", and the hidden list prunes uninstalled
  packages. A failed query keeps the old cache — the launcher never blinks.
- **4. HUD ACTIONS** — the HUD clock and battery are buttons now: clock →
  the stock Clock app (AlarmClock intent, deskclock-package fallbacks),
  battery → the power-usage summary (settings fallback). Works in the
  in-level HUD and on the new clock/battery strip on the start screen and
  world map. The taps live in the HUD band only; the gamepad never sees
  them.
- **5. WEATHER SIGNPOST** — a third map signpost: WEATHER. Settings →
  WEATHER CITY opens a text prompt for a city name (typed only — no
  location permission, no GPS). Data comes from Open-Meteo (no API key):
  the geocoding API resolves the city (lat/lon cached), the forecast API
  returns the current temperature (°F) and WMO weather code, mapped to
  CLEAR / CLOUDY / RAIN / SNOW / STORM / FOG with a tiny pixel icon on the
  board. Fetched on a background thread when the map shows and the cache
  is older than 30 minutes; the last good reading persists. Any failure —
  no network, unknown city, timeout — leaves the cached reading (or the
  set-city hint) on the board. Never a spinner, never a crash. New
  permission: INTERNET (the only one this build adds).
- **6. SWIPE GESTURES** — on the MAP and START screens: swipe UP opens All
  Apps, swipe DOWN opens Quick Toggles. In a LEVEL the same gestures work
  only when the swipe starts in the top HUD band (~top 12% of the game
  viewport); the deck and the course never gesture. Threshold ~2.5 cells,
  clearly vertical. A swipe that starts on a cloud, a dock slot or a
  button is the gesture — it never also fires that tap. While a teaser /
  attract is running, the first touch still just exits it, as before.
- **7. RINGER RESPECT** — a Settings toggle (default ON). When the phone's
  ringer is SILENT or VIBRATE, music doesn't start and SFX stay muted —
  checked on resume and re-polled every ~5 seconds; the pause menu shows
  "MUTED - PHONE ON SILENT" while gated. Flip the ringer back to NORMAL
  and the sound returns on its own, at your slider levels. OFF restores
  the v0.9 behaviour (sliders rule). Haptics and toasts are unaffected.
- **8. FIRST-RUN ONBOARDING** — on the very first launch, right after the
  loading shimmer, three game-styled cards walk the setup: 1) MAKE IT
  YOUR HOME (SET AS HOME button + NEXT), 2) YOUR APPS SEND YOU MAIL
  (ENABLE NOTIFICATIONS button + NEXT), 3) MEET THE CREW (tap a hero to
  pick them; LET'S GO). SKIP and X are on every card, hardware Back skips
  the whole sequence — the cards never trap. The teaser/intro timers stay
  parked until the cards are done. Settings → REPLAY INTRO reopens them
  any time.
- **9. FIX: START-SCREEN FLICKER** (Jeff's v0.9 phone test) — root cause:
  the v0.7 battery gate skipped whole frames during self-play
  (`invalidate()` + return before drawing). While the start-screen teaser
  ran, half (later three quarters) of the display's frames were never
  drawn, and the compositor alternated presented frames with
  stale/cleared buffers — the flicker. The gate now throttles only the
  WORLD STEP (AI + physics at ~30fps, ~15fps in the deep-idle tier);
  every display frame runs the full draw path — backgrounds always
  painted, fades as overlay alpha over a complete frame. Verified by
  inspection: no draw path for any screen can emit a blank or
  intermediate frame.
- **10. STOPGAP: PAX ON THE START SCREEN** (Jeff's v0.9 phone test) — Pax
  was drawn on the start screen's cast row with the coarse 10×14
  code-drawn figure (a v0.8 choice, so the PAX STYLE cap tint showed),
  while the other four used their detailed rendered sprites — so he read
  as a big blocky sprite next to them. He now draws from the same
  rendered set (heroIdle) at the same footing as the cast. The cap tint
  pauses on this one screen (it still applies to his code-drawn
  appearances: map marker, cards, gate cues) until the full rendered
  cast set — all five characters as detailed rendered sprites — is wired
  in next build. The in-level bitmap hero is unchanged.

## v0.96 — THE RENDERED CAST: all five heroes, rendered everywhere (2026-12-07)

The art pass Jeff asked for after the v0.9 phone test ("way more
detailed"): **every hero is now a detailed rendered sprite everywhere he
or she appears.** The new sets were produced in Pax's original pipeline
(magenta sheet → chroma-key → slice → height-256 normalize; see
`assets-src/rendered-cast/INVENTORY.md` + `WIRING.md`): 20 animation
frames (idle / walk1 / walk2 / jump per character) + a brand-new
front-facing Pax portrait, all transparent, zero magenta.

- **LOAD SCREEN (the headline fix)** — the cast row is the five
  PORTRAITS (`cast_pax` — new — `cast_bolt`, `cast_nova`,
  `cast_gearbeard`, `cast_vex`) drawn at **one uniform height, 10.0
  cells** (was five mismatched heights 8.2–10.5 with Pax on his side-view
  idle). The code figure never appears on this screen again.
- **IN-LEVEL** — `drawHero` is generalized: a `Bitmap[5][4]` table holds
  every hero's frames and the selected hero renders through the exact
  pipeline Pax always had — 4.9 cells tall, bottom-center anchor,
  transform flip, glow + drop shadow + 4-offset dark silhouette outline,
  hurt-blink (255↔110), spawn ring. Frame mapping preserved (0 idle,
  1 walk1, 3 walk2, 2 jump). The ability tells moved in with it and draw
  after the sprite: Bolt's hover jets + meter, Gearbeard's guard arc,
  Nova's climb spark (Vex's dash streaks and the Star Spark aura were
  already in `drawPlayHero`). Gearbeard is wide (266–315px frames) —
  that's correct, he's a big turtle; the physics box is unchanged.
- **SMALL FIGURES** — `drawCharFigure` now draws the character's
  rendered **idle frame** at the caller's height, so the intro-card cast
  row, onboarding "meet the crew", the map marker, the CAST panel rows
  and the level gate cues (float/bob animation kept) all show the real
  game sprites. Pax goes through the same function as everyone (index
  0) — the structural fix for "Pax looks different". `drawPaxFigure` is
  deleted.
- **PROGRESS HEAD** — the HUD progress marker is the **current hero's
  portrait**, clipped to a gold-ringed circle on the bar (portraits are
  full-body renders, drawn tall so the clip keeps the head + shoulders).
- **PAX STYLE — honest outcome** — the cap tint only ever existed on the
  code-drawn Pax figure, and that figure is retired from every normal
  path. The Settings row still exists and the preference still saves,
  but the tint now shows ONLY in the decode-failure fallback sprite
  (i.e. effectively nowhere in normal use). Bitmap-region tinting of the
  rendered Pax is a future art task; nothing was silently dropped — this
  paragraph is the note. The old `hero_*` resources are unreferenced as
  of this build and can be deleted.
- **Fallbacks** — the code-drawn hero string maps survive ONLY as the
  guarded decode-failure fallback (bitmap null → old sprite). Turtle and
  enemy art is untouched, as are physics, abilities, AI, teasers and the
  boss — this is a rendering swap only.
- **Binary note** — the 21 new PNGs (20 frames + `cast_pax.png`) live in
  `app/res/drawable-nodpi/` locally and are in the APK, but PNG binaries
  do not travel through the GitHub connector: they must be pushed via
  Jeff's local git (exact list in the v0.96 build notes). The connector
  push for this build carries text only (GameView.java, README.md,
  build.sh), same as every prior build.

## v0.97 — CLEAR VIEW + FULL CAST AUDIT + CLEANUP + SEAMLESS SKIES + NEW ICON (2026-12-07)

Five fixes from Jeff's v0.96 phone review, in one build.

- **1. START SCREEN: THE MOVIE PLAYS UNOBSTRUCTED** — START, APPS,
  INTRO and SETTINGS, the dock bar, the tip line and even the LOADING
  shimmer moved DOWN into the **deck band** — the same controller space
  the SNES deck occupies in levels, drawn as a themed controller body
  (`drawStartDeckBand`). The old translucent mid-stage panel is deleted.
  Above the deck seam the stage now carries only the title and the cast
  selector; the cast row moved UP to the stage's bottom edge (feet at
  `viewH − 6.2 cells`, ground strip ends at the seam) so the portraits,
  names, ability line and hint all stay out of the controller space.
  The one deliberate overlay left is the teaser caption (top-left, over
  the sky) — it's the hint that names the world + hero on show.
  Onboarding cards still overlay centre (modal + temporary, by design).
- **2. CHARACTER AUDIT — RENDERED ART ON EVERY SURFACE** — every place
  any hero is drawn was re-checked against the rendered set:
  start-screen cast row (portraits ✓), load shimmer (no character art),
  level intro card cast row (rendered idle via `drawCharFigure`),
  onboarding "meet the crew" (same), map marker (same), map CAST panel
  (same), gate face cues (same, bob kept), progress-bar head (current
  hero's portrait), in-level hero in **play / TEST / WATCH / DEMO /
  start-screen intro / map attract / boss arena** — all funnel through
  `drawPlayHero → drawHero → heroBmp`, verified path by path — the
  editor's HERO START marker (`drawStartMarker → drawHero`), and the
  start screen's no-portraits fallback (`drawHero`). Pause menu and the
  level-clear panel draw no hero art (hearts/stars only) — nothing to
  fix there. After this build the ONLY non-rendered hero pixels in the
  app are the decode-failure placeholder (next item).
- **3. CLEANUP — THE OLD WORLD IS GONE** — deleted from the app:
  the legacy `hero_idle / hero_walk1 / hero_walk2 / hero_jump` drawable
  PNGs (unreferenced since v0.96); the old flat vector icon
  `drawable/ic_launcher.xml` (replaced, item 5); the v0.9 code-drawn
  hero string maps (`HERO_TOP`, `BOLT_TOP`, `NOVA_TOP`, `GEAR_TOP`,
  `VEX_TOP` + all leg frames + the `CHAR_*` tables); `charPal`,
  `heroPal`, `drawCharSprite`, `drawHeroCode`, and the dead
  `drawCharHero` shim (zero callers). The decode-failure fallback is now
  `drawHeroPlaceholder`: a solid rounded block in the hero's colour —
  deliberately not a character likeness, so missing art can never
  masquerade as the old sprites. **PAX STYLE is removed** (Settings row,
  `set_pax` pref handling, `PAX_CAPS/PAX_NAMES/paxCapColor`): since
  v0.96 it changed nothing on any normal screen, and a setting that
  does nothing is worse than no setting. The settings panel closed up
  one row (height 78 → 73.8 cells). Turtle/enemy code sprites are
  untouched — they're still the live enemy art. GameView.java:
  8,303 → 8,253 lines net (about 110 lines of sprite code deleted,
  offset by the new deck-band + placeholder code).
- **4. SEAMLESS SKIES (World 3-2 background seam)** — two causes, both
  fixed. (a) RENDER: the parallax background's two tiles were placed at
  fractional x, letting the rasteriser leave a 1px gap/step at the
  join; the first tile is now snapped to a whole pixel, the second
  overlaps it by 1px, and the bottom edge tucks 1px under the deck.
  (b) IMAGE: every zone background failed the wrap test — the left and
  right edge columns didn't match (mean per-row edge step vs average
  interior column step: zone1 54.4 vs 7.0, zone2 23.2 vs 7.5, **zone3
  (Sky Circuit) 49.4 vs 5.3 — the confirmed offender**, zone4 19.8 vs
  8.1, zone5 32.7 vs 4.7). All five were wrap-blended over 96px at both
  edges (each edge cross-fades toward the opposite edge's continuation,
  so the wrap step becomes an ordinary interior step). After (measured
  on the shipped files, post JPEG re-encode): zone1 10.1, zone2 9.4,
  zone3 **6.9**, zone4 8.4, zone5 5.2 — every seam now within
  1.05–1.50× of normal interior variation (was 2.8–14.3×). Originals kept in
  `assets-src/bg-originals/`. `bg_map` is drawn stretched once, never
  tiled, so it can't seam and was left alone. The processed JPGs are
  binary changes — they ride Jeff's local-git push like the PNGs.
- **5. NEW APP ICON** — before: a flat vector (teal block sky, orange
  sun square, white cloud bars) — simple shapes, no character. After: a
  detailed icon composited from the game's own rendered art — the Zone
  1 (Pixel Plains) background as the scene (sky, mountains, hills, the
  brick platform band) with **Pax's new portrait front-and-centre** at
  66% of frame height and a small pixel coin accent. Delivered as a
  modern adaptive icon (`mipmap-anydpi-v26` XML: background + foreground
  layers) plus legacy square/round mipmaps at mdpi→xxxhdpi, all exported
  from a 1024px master kept in `assets-src/icon/` (with 48px/round-mask
  previews — Pax stays legible at 48px and his head stays inside the
  round mask). Manifest now points `android:icon` at
  `@mipmap/ic_launcher` and adds `android:roundIcon`.

## v0.1 scope vs roadmap

In v0.1: load screen, world map + progression, full level engine, reactive
turtles, hero walk/jump, real app icons + app grid, SET AS HOME, HUD.
(Historical note: this was the v0.1 snapshot. Everything it once listed as
"not yet" — synthesized sound/music, widget hosting, hero power-ups, and a
boss at the end of every zone — has long since shipped; see the version
sections below.)

## Build

## v0.98 — DEPTH & DISTRIBUTION: three-layer parallax, detailed layered clouds, apps by real usage, radial app wheel (2026-12-07)

Four changes from Jeff's v0.97 review, all about depth and finding apps fast.

- **1. THREE-LAYER PARALLAX WORLD** — every level scene (seeded and
  custom; map/start unchanged) is now a depth stack of three
  camera-driven layers:
  - **FAR (0.22x)** — the zone background art (the v0.97 seamless set;
    it scrolled at 0.35x before) + small blue-tinted decorative clouds
    at ~55% opacity.
  - **MID (0.5x)** — the zone silhouette scenery (the v0.6 mid-ground,
    retuned from 0.55x to sit clearly behind the course) + medium
    decorative clouds at ~80%.
  - **NEAR (0.85x)** — a NEW framing layer: low zone-themed silhouettes
    along the bottom edge (Plains hill crests, Caverns crystal bases,
    Sky cloud banks, Depths half-sunk gears, Castle battlements), drawn
    behind the course geometry, crests no higher than ~12% of the
    viewport so pits and platforms always read clean over them + the
    largest decorative clouds at full opacity.
  Decorative clouds are procedural, seeded per level and layer (16/12/7
  per layer), drift slowly in their own layer space, are never tappable,
  and are culled to the viewport plus a margin. No per-frame allocations
  in the layer passes.
- **2. DETAILED ICON CLOUDS, LIVING IN THE LAYERS** — the app clouds
  were restyled from a two-tone blob into a designed cluster: four
  overlapping lobes, a bright white top, a blue-grey shaded base band
  and a soft shadow underneath; icon centred, label beneath, unread
  badge top-right, as before. Clouds are distributed across the three
  depth layers (cycling FAR → MID → NEAR in placement order): far
  clouds are smaller (0.68x) and faded (alpha 165), mid 0.85x/210, near
  full size and crisp. Each cloud's anchor is baked into its layer's
  own space, and **drawing and tap detection share one formula**
  (`cloudScreenX/cloudScreenY`) — a cloud is tappable exactly where it
  is drawn, at every layer. Bob and drift are unchanged, applied to the
  anchor before the layer transform. The editor still shows clouds at
  their nominal course positions (WYSIWYG).
- **3. APPS DISTRIBUTED BY REAL USAGE** — seeded levels no longer get a
  rotating slice of the alphabet. Apps are ordered by **real usage**
  (UsageStatsManager aggregate foreground time over the last ~30 days;
  ties by last-used, then label) and dealt out: **Level 1 gets the 10
  most-used apps**; all remaining apps spread as evenly as possible
  across Levels 2–20 (count per level = M/19, the first M mod 19 of
  those levels get one extra; with 10 or fewer apps installed,
  everything sits in Level 1). Within a level, apps keep usage order
  left-to-right. The distribution recomputes whenever the app cache
  refreshes (installs/uninstalls) and on resume (grant changes). Hidden
  apps are excluded before dealing. Custom/builder levels keep their
  manually placed apps (rendered with the new style and layers, layer
  from placed order). The All Apps menu keeps its type sections.
  - **The grant, honestly:** usage ordering needs the system's
    usage-access permission. Settings → **APP ORDER** shows **BY USAGE**
    when granted and **A-Z (GRANT USAGE ACCESS)** when not; tapping it
    ungranted opens the system's usage-access screen. Without the grant
    — or if stats come back empty — the order is plain A–Z and the game
    says so. Usage data never leaves the device.
- **4. LONG-PRESS A LEVEL = RADIAL APP WHEEL** — on the world map,
  holding a level node for ~450ms opens its apps in a circle around the
  node (radius ~3.4 cells, icons ~1.15 cells — ~0.95 when a level holds
  more than 8 — with tiny labels, notification badges, and hit targets
  larger than the art). The centre names the level; locked levels still
  open their wheel (the apps are the point) with a small LEVEL LOCKED
  note. Tap an icon to launch it; tap anywhere else or Back to close.
  The finger that opened the wheel can't accidentally fire it, and the
  release after a long-press never falls through to the level card. A
  level with no apps answers with a "NO APPS ON THIS LEVEL" toast, and
  the map attract timer pauses while the wheel is up.

```bash
source ~/android-dev/env.sh
./build.sh   # produces build/supernexus.apk (debug-signed)
```

## v0.99 — ROCK SOLID: idle render discipline, allocation audit, crash guard + Safe Mode, session restore, startup pass (2026-12-07)

The final engineering build before 1.0. No new features — this is the
build that makes the game safe to be a **home screen**: it can never
leave the user with a dead, black, or battery-burning launcher. Every
guard below is itself fail-safe; a guard that throws is worse than no
guard, so each one is wrapped end to end.

- **1. IDLE RENDER DISCIPLINE** — the draw loop now stops outright when
  the app is not visible. `onDraw` ends in a scheduler, not a bare
  `invalidate()`: no next frame is queued unless the host is resumed
  (MainActivity `onResume`/`onPause` → `onHostResume`/`onHostPause`)
  AND the view is attached AND its window is visible (the View
  lifecycle callbacks are backstops if a host callback is ever
  missed). While hidden there are no draws and no `Snd` ticks (the
  audio engine already stopped on pause; now the frame loop that feeds
  it stops too). **Frozen modals settle to 1 Hz:** when a surface that
  freezes the scene is open — pause, settings, the app-actions sheet,
  quick toggles, the radial wheel, the notifications panel, the CAST
  panel, the apps menu, the hidden-apps panel, the onboarding cards —
  the loop keeps full rate while the surface is opening (~1.2s), while
  the user is touching it, or while a scroll/slider is live, then
  ticks once a second so clocks and badges stay honest. The intro
  card and the clear panel deliberately keep full rate (both run on
  frame timers). Toasts count down in real elapsed time so they still
  expire on schedule behind a throttled modal. **Power-save:**
  `PowerManager.isPowerSaveMode()` is polled on the ringer's ~5s
  cadence, and when it's on, self-play (teasers / attract / demo)
  steps at the deep-idle ~15fps tier from the first second instead of
  after 600s. The v0.95 rule is untouched: throttling gates steps and
  rates, never draws — every frame that runs, draws completely.
- **2. ALLOCATION AUDIT** — method: `grep` counts of allocation
  expressions (`new RectF`, `new Particle`, `new Random`,
  `new SimpleDateFormat`/`new Date`, `new PorterDuffColorFilter`,
  `String.format`) over the draw/update half of GameView.java, before
  → after, plus a manual pass over the level draw path.
  - `new RectF` in per-frame draw/update code: **32 sites → 5**, and
    the worst offender is gone entirely: `roundRectPx` allocated a
    RectF on **every call** (dozens per frame across the deck, panels
    and buttons) and now writes into a shared scratch rect. The hero's
    glow/shadow/guard-arc, turtle/boss/enemy shadows, gate glows,
    power glows, the deck glow strokes, every panel icon destination,
    and the `new RectF(existing)` copy-constructor rings (start cast,
    intro card, onboarding, CAST panel) all reuse scratch rects or
    pass the rect directly. The 5 remaining sites: 3 are rects that
    are **stored in touch-hit lists** (notification / sheet / hidden
    rows — they must be real objects; the panels are frozen-modal
    throttled and row counts are small) and 2 are pool-growth branches
    in the apps-menu layout and the wheel (they allocate only when
    the reused pool actually grows). The apps menu's layout — which
    runs per frame while open — now reuses its cell rects the same
    way instead of rebuilding the list every frame.
  - **Particles are pooled:** the four `new Particle()` spawn sites
    (dust, spark, coin pop, ambient motes) now draw from a pool;
    dead particles recycle on removal and on level rebuilds. Per-frame
    particle allocation in steady state: **zero**.
  - **Clocks:** the HUD and the start/map strip each built a
    `SimpleDateFormat` + `Date` **every frame**; both now read a
    string cached per minute. The hero outline's
    `PorterDuffColorFilter` (one per frame) is a single hoisted
    field. `drawStart`'s twinkling stars and the gradient-fallback
    hills each allocated a `new Random` per frame; both now reseed a
    shared scratch `Random`. `fmtTime` no longer uses
    `String.format`.
  - Net: in the steady-state level draw path, per-frame allocations
    are **zero** outside of text strings whose content actually
    changed (labels, the minute clock) and the stored-rect panels
    above. No behaviour or visual change anywhere in this item.
- **3. CRASH GUARD + SAFE MODE** — `onDraw` and `onTouchEvent` are
  thin wrappers over the real implementations, inside a `Throwable`
  catch. A caught failure records a **strike** (prefs `crash_strikes`,
  `crash_count`, the exception's class name, a timestamp — never a
  message or stack trace), blames a **surface** derived from live
  state (`apps`, `settings`, `level`, `map`, …), and switches to
  **Safe Mode** for the rest of the session. Safe Mode is drawn by
  the dumbest code in the app — one dedicated Paint, flat rects,
  `drawText`, zero game state: current time and date, the four dock
  slots (tap to launch; an unresolved slot falls back to the system
  role default — dialer / messaging / camera / browser), an
  **ALL APPS** button, a **RESTART GAME** button, and the line
  "Safe mode - the game hit a problem." ALL APPS reopens the game's
  apps menu only when the strike did **not** come from the menu path
  (and strikes are under 3); otherwise it fires the system
  home/drawer intent when that resolves to another app, and stays
  put when it doesn't — a dead button beats a crash loop. RESTART
  GAME clears Safe Mode and the strike/crash records and returns to
  the start screen. **Uncaught exceptions** (anything outside the
  draw/touch paths): MainActivity installs a default handler that
  writes the same record with `commit()` and relaunches
  MainActivity — capped at **3 relaunches per 5 minutes**, after
  which the system default happens and the process dies like any
  other app. No boot loop, ever. A boot that finds a crash record
  **< 60 seconds old** starts in Safe Mode. **Try it:**
  Settings → **SAFE MODE TEST → TRY** enters Safe Mode on purpose
  (session only, no crash recorded) — check the dock launches, ALL
  APPS, and RESTART GAME from there. On-device crash *injection*
  beyond that trigger is a phone tap-through item; both entry paths
  (caught + handler) are code-traced in this build's report.
- **4. PROCESS-DEATH RESTORE** — a light session snapshot lives in
  prefs (`session_screen/level/char/mapscroll/ms`), written on host
  pause and refreshed every ~5s while in a level (cheap `apply()`,
  never `commit()`). On a cold start, a snapshot **< 12 hours old**
  of a map, level, or editor session is restored — level → straight
  into that level **fresh** with the saved hero (mid-run coins and
  hearts are **not** restored; a restored level is a new run),
  editor → that level's editor, map → the map (the map is a single
  fixed screen, so the saved scroll offset is 0 — there is no map
  scroll state) — with a brief **WELCOME BACK** toast. Start-screen
  sessions, demo/teaser states (they save as "nothing to restore"),
  and stale snapshots boot to the normal start screen. Onboarding
  always wins over restore on a first run, a Safe Mode boot wins
  over restore, and a restored snapshot is consumed so the next
  cold start doesn't loop-restore.
- **5. STARTUP + SIZE AUDIT** — the cold start used to run the two
  heaviest synchronous costs **in the constructor, ahead of the
  first frame**: decoding ~31 bitmaps and the installed-apps query
  (a PackageManager sweep plus a 96×96 icon raster for every app).
  Both now run on a background thread (`snb-init`) and swap in when
  ready; every draw path already tolerates missing art (gradient
  sky, block-placeholder heroes, an empty cast row) and an empty
  app cache, so frame one paints immediately and the real content
  lands a beat later. The swap-in performs the same repairs a live
  refresh does (hidden-list prune, dock healing — including the
  first-run case where the constructor's `loadDock` ran before any
  apps existed). The usage-stats query stays behind the same gate
  (it never runs before the deferred swap-in). Weather was already
  backgrounded; the custom-level file probes and migrations are
  small file-exists/JSON reads and stay synchronous. If the init
  thread can't even start, the old synchronous path runs as a
  fallback — a slow start beats a broken one. **Size audit:** the
  raw-pixel constants in the v0.97/v0.98 surfaces are now
  cell-scaled — the deck + deck-band + editor seams (was 4px), the
  deck shadow offsets (4px/6px) and glow stroke (2.5px),
  `pixelButton`'s shadow and sheen strips (3px/4px — this also
  fixes every settings/panel button), the APP ORDER row's shadow
  and strip (3px/4px), the HUD top line (3px) and progress-bar
  frame/ticks (2px/1px), the cast-ring corner radii (14px/10px)
  and the start ring's stroke (4px), and the cloud label backing
  padding (4px/8px). All are `Math.max(floor, C × factor)` with the
  factors chosen to match the old pixels at the reference C≈20, so
  the reference-size rendering is unchanged and smaller/larger
  screens now scale proportionally. This half of the audit is a
  code audit — there is no emulator in the build environment, and
  multi-size rendering remains a phone tap-through item.

## v1.0 — MATA BROS: the rebrand, rendered clouds, one game menu (2026-12-07)

A checkpoint build (no public release — releases resume after the boss
and build-system work). Three workstreams:

### The rename
- The game is **Mata Bros**, named for Jeff's sister's two boys. App
  label, start-screen title (now stacked MATA / BROS), deck brand,
  onboarding copy and every other "Super Nexus" display string moved.
- **Pax → Nando** and **Bolt → Leo** in every display string: cast
  selector + captions, intro cards (incl. the L6 "NEEDS: LEO" gate
  card), gate captions and level-idea lines, teaser captions, the map
  CAST panel, onboarding card 3, and the power-berry toast ("BIG
  NANDO!"). Leo's copy calls him Leo the robot — he keeps Bolt's hover
  jets and fire immunity; Nando keeps the double jump.
- Display-level only, by design: internal identifiers (`CH_PAX`,
  `CH_BOLT`), art/resource names (`pax_*`, `bolt_*`), prefs keys and
  the package id are unchanged, and hero selection persists by index,
  so existing installs keep their hero, progress and settings. The
  package-id rename is scheduled for the later build-system phase.
  Nando uses Pax's rendered art set and Leo uses Bolt's until
  likeness-based art of the boys replaces them.

### Rendered clouds (assets-src/rendered-clouds/)
The code-drawn cloud clusters are replaced by the finished rendered
art, wired per `assets-src/rendered-clouds/WIRING.md`:
- Icon clouds are `cloud_wide` at 7.8 × 3.9 cells × the layer scale,
  the app icon riding in the sprite's calm centre saddle; FAR/MID
  layers get the spec's multiply tints so distance still reads.
- Decorative clouds pick `cloud_puff` / `cloud_round` / `cloud_long`
  by width, aspect-true, with per-layer alpha (150/200/255) and the
  same tints; the cull margin widened to ±16 cells for the long sprite.
- `cloud_bank` tiles the NEAR bottom framing at the 0.85× parallax
  factor — full strength in Sky Circuit, a faint ground mist in the
  other zones — with the v0.97 seam discipline (whole-pixel snap, 1px
  overlap).
- `spotAt` was retuned to the rendered cloud's drawn rect + label
  strip, so what you see is still exactly what you tap. The old rect
  clusters survive only as the null-bitmap fallback.

### One game menu (the design system)
Every menu/panel now draws from a single visual kit — visuals only;
no logic changed and no hit rect shrank:
- **`drawPanelFrame`** — themed double border (outer gold rim + inner
  accent line), corner bolts, an inner shadow band, and a **title
  ribbon**: an accent banner straddling the panel's top edge carrying
  the panel's title. Used by pause, settings, quick toggles, the app
  actions sheet, notifications, hidden apps, CAST, the level intro
  card, level clear, onboarding cards and the editor modal.
- **Kit buttons** — `pixelButton` is the kit button now: theme accent
  border, beveled face (light top/left, dark bottom), and a live
  pressed state (face drops and darkens while held, tracked from the
  real touch point). Panel close Xs and the notifications ENABLE
  button joined the kit; list rows (sheet, toggles, notifications,
  hidden apps) share the bevel sheen and press feedback.
- **Rows & cursor** — settings rows get a left glyph chip (slider /
  toggle / action / star), a stitch divider, and the kit bevel on the
  APP ORDER button; a bobbing star-and-chevron cursor marks the
  primary action on the start screen (START), pause (RESUME), level
  clear (CONTINUE), the intro card and onboarding.
- The radial wheel's frame joins the kit (double theme ring, kit cell
  rings), the All Apps search bar gets the kit border/bevel, the apps
  close button uses the theme's warn colour, and the start screen's
  deck-band button cluster sits on a translucent kit plate.
- All colours come from the existing theme palettes
  (CLASSIC / NEXUS GLOW / PAPER SUNSET) — no new chrome colours.
  **Safe Mode is deliberately excluded**: it stays dead-simple by
  design, untouched.

## v1.1 — KING GEAR, THE REAL FINALE: the rendered boss fight (2026-12-07)

A checkpoint build (no public release — the parent publishes). Level 20's
boss is rebuilt to the full design in
`assets-src/rendered-boss/BOSS_DESIGN.md`, with the rendered sprite set
wired per that folder's `WIRING.md`. The v0.9 Gear-Bot body with 3 HP is
gone; what replaces it is a three-phase arena fight.

### The fight as built
- **The Gear Pit arena** (Level 20, final segment): the gate slams at
  a0+54, he patrols a 34-cell travel range (a0+60…94) from a home at
  a0+88, and the flag wall stands at a0+104 with the flag gear-sealed
  behind it until he falls. Symmetric perches at −8.5 over both walls
  (his crown is −7), a moving sky bridge at −13, a centre spring in the
  charge lane, a cracked mid-deck with a reserve shell sheltered under
  it, a second shell staged on the right perch, coin arcs on the
  perches and bridge (none on the fight floor), and a return spring in
  the flag corridor so the corridor can never soft-lock. While the
  fight is live the camera clamps to the pit (6 cells of drift).
- **9 HP, 3 phases** — Rusty King (9–7), Overdrive (6–4), Meltdown
  (3–1) — with a ROAR state on entry and at both phase breaks:
  invulnerable, contact off both ways, incoming hazards shown as
  blinking mount-only warnings. Phase tuning per the design table
  (walk 3.4/4.1/4.8, charge 24/27/30, telegraph 0.7/0.6/0.55s, stun
  3.0/2.7/2.4s, post-hit invulnerability 1.0s).
- **The core is the language**: a code-drawn glow over his chest plate —
  GOLD pulsing (sliding shells hurt him, stomps don't), FLARED with a
  white ring and spin ticks while stunned / exposed / hanging in the
  slam (shells AND stomps hurt), DARK while roaring or dying (nothing
  hurts). Star Spark never damages him; a dash is passage only.
- **Moves**: walk / telegraph / charge / stun as before at phase
  numbers; **Double Charge** from Phase 2 (telegraphs alternate 1, 2,
  1, 2 and the bubble calls it — "!" vs "!!"; the first wall is a
  SCRAPE — sparks, a bark, no stun, no shake — the second stuns);
  **Gear Toss** from Phase 2 (walk-only, lobbed at the hero's position
  at release, fixed 0.85s flight, shatters on floor/wall, contact-class
  damage); **Core Slam** in Meltdown (every 3rd cycle replaces the Gear
  Drop: leap toward centre, 0.3s hang with the core FLARED, slam →
  shockwaves both directions — hazard-class, Gearbeard's guard does
  NOT block them, height does — then EXPOSED for 2.2s); a **Walker
  minion** in Meltdown (phase start + every 22s, max one, never while
  he's open); phase-gated **air saws** (Phase 2+, tracks at −4 whose
  blades a floor-standing hero always clears: centre margin 3.25 >
  radius 2.7) and **floor vents** (Phase 3, half-cycle offset; Leo is
  vent-immune as usual). Gear Drop cadence: every 2nd cycle in Phase 1,
  every cycle after; at 4+ live arena shells the drop pays out 2 coins
  instead.
- **Hero fairness**: Gearbeard's guard negates contact damage but the
  king's body shoves him out like a moving wall (the shockwave ignores
  the guard entirely); Vex's dash passes through and never staggers
  him; Nova climbs the gate wall (climb column registered when the gate
  slams) but the flag wall's solids are flagged `noClimb` — no
  handholds, ever; Gearbeard's pound opens the cracked deck to the
  reserve shell; every hero can win on shells alone.
- **Checkpoint**: death after the gate slams respawns at the arena
  entrance with full hearts and the boss reset (his HP never persists);
  the re-intro is short ("YOU AGAIN?", no fanfare). A Heart Capsule
  waits outside the gate from the 2nd death, a Power Berry too from
  the 3rd. AI/teaser/editor runs never take the checkpoint.
- **Presentation**: the 9 rendered poses (idle/walk1/walk2/telegraph/
  charge/stunned/hit/defeat/roar, 512px, facing left) drawn 7.9 cells
  tall at the boss pivot, flipped by transform; `hitT` (0.35s) drives
  the king_hit recoil; the hop reuses king_walk2. A 9-segment
  gear-tooth HP bar (phase-coloured, crown at the left end) replaces
  the crown pips and the per-hit toast; one banner system carries the
  intro ("KING GEAR / THE CLOCKWORK TYRANT"), the phase roars and
  "KING GEAR DOWN!". Every hit lands with 0.09s of hit-stop (world
  steps gate, draws never skip — the v0.95 rule) and the stun slam
  shakes the camera ±0.15 cells (the scrape never does). Defeat is a
  1.6s DYING beat on king_defeat with the core sparking, then the wall
  crumbles and 8 real coins arc out and land as pickups.
- **Teaser AI** (`aiBossDrive`) is phase-aware: stun and exposed are
  one "core open" concept, it never approaches during a scrape, stages
  shells over stomping from Phase 2, dodges tossed gears by their
  projected landing, jumps the shockwave front, keeps off warning
  vents, stomps the minion when it blocks the lane, and plays each
  hero's own answer (Leo hovers charges, Vex dashes when cornered,
  Gearbeard guards a gear he can't jump clear of).
- **Harnesses**: `verify_gen` now parses the arena constants from the
  source and asserts the §8 geometry invariants (offsets, 34-cell
  travel, 6-cell camera drift, perch-over-crown, saw standing margin,
  bridge reach from perch and spring, corridor spring vs the 9-high
  wall, deck/reserve-shell span, 9 HP in 3×3 phases); `verify_ai`
  parses the flag wall from the authoring (a0+104, was a hardcoded
  +102) and asserts the §6.5 survivability math (stun windows cover
  the mid-arena approach; the P3 charge crossing beats a full jump's
  airtime; the shockwave is slower than a running hero). All four
  harnesses pass.

### Deviations from BOSS_DESIGN.md (with reasons)
- **Sky bridge travel**: the design's path is a0+68…86 (18 cells); the
  engine's movers travel a fixed ±6 around their base, so the bridge is
  authored at base a0+77 spanning a0+71…89. Boarding math is unchanged
  (reachable from both perches and the centre spring — harness-proven);
  the Phase 3 speed-up is implemented as the bridge's own accumulated
  clock running 1.5×, so it never teleports.
- **Minion drop point**: the design drops the Walker at the bridge
  midpoint (a0+77); that x is over the cracked deck, and the engine
  would land the Walker ON the deck to patrol it. It drops at a0+70
  instead — clear of the deck, onto the fight floor it is meant to
  patrol.
- **Two extra boss states**: the design's state list is extended with
  st 9 (SCRAPE pause) and st 10 (Gear Toss wind-up) rather than folding
  them into timers inside other states; behaviour and timings are the
  design's.
- **Gate climb column**: registered when the gate slams, not at build,
  so Nova can't climb an invisible wall before the gate exists. (The
  gate's solids are also climbable faces in their own right; the flag
  wall's are explicitly not.)
- **Camera clamp release**: the pit clamp holds only while the hero is
  at or inside the gate line — a double-jump escape over the gate hands
  the camera back to normal follow instead of stranding the hero
  off-screen.
- **Slam contact**: during the Core Slam's rise and fall the boss is
  non-contact (like the roar); only the hang is interactive, as the
  design specifies. Where he lands, the shockwave and EXPOSED rules
  apply as designed.

### Binaries for Jeff's local git push (not in the connector push)
The 9 boss sprites in `app/res/drawable-nodpi/`:
`king_idle.png king_walk1.png king_walk2.png king_telegraph.png
king_charge.png king_stunned.png king_hit.png king_defeat.png
king_roar.png`.

## v1.2 — GEAR & GATES, PHASE A: THE GEAR CORE (2026-12-07)

A checkpoint build (no public release — the parent publishes). Phase A
of `GEAR_AND_GATES_DESIGN.md`: the gear system itself — state, effects,
the inventory panel, and the builder's gear-gate object. **No gear
sources exist yet**: nothing in the seeded levels grants a piece, so a
fresh save's GEAR panel honestly shows eight silhouettes. Sources
arrive in Phases B–D (door rooms, cloud vaults, sub-boss drops).

**The ruling (Jeff, 2026-12-07): "Secrets should be earned."** There is
NO debug gear-grant anywhere in this app — no long-press cheat, no
settings lab, no test menu. Gear is acquired through play only, and
the design's one open question is closed. `verify_gear.py` enforces it:
`grantGear` has zero callers in Phase A and no grant UI strings exist.

### The eight pieces, as built (§1.1)
- **G0 MAGNET COIL** — loose coins within 3.5 cells of the hero's
  centre accelerate toward it (40 cells/s², capped at 18 cells/s) and
  fly straight. The King Gear defeat fountain is exempt for its first
  0.35s (`burstT`) so the celebration arc reads before the vacuum.
- **G1 SPRING SOLES** — jump velocity −27 → −28.6 (+6%), one ternary
  in one place. Nando's double jump is untouched (his −23 kick derives
  its geared height from the boosted first jump).
- **G2 GLOW LANTERN** — the light-radius hook ships: `lightRadius()`
  (5 → 11) and `glintRange()` (7 → 14) are live parameters, plus a
  cosmetic warm glow around the hero at night/dawn/dusk. DORMANT
  mechanically — no darkness volume exists until Phase B/C consumes
  the radius (the L7 room, the L8 arena).
- **G3 HEART TANK** — runs start at 4 hearts (`runStartHearts()`,
  swapped in at level build, pause RESTART, and both death paths;
  AI/test/demo keep literal 3s because `gearOn` is false there).
- **G4 AEGIS PLATING** — the first HAZARD-class hit per run (spikes,
  lava, vents, saws, the boss shockwave) is absorbed: no heart, no
  star damage, knockback + 1.2s blink + "AEGIS PLATING!". Contact
  damage is NEVER absorbed — hazard sites route through a
  `heroHurtHaz` wrapper that flags the class; enemy/boss contact calls
  plain `heroHurt`. Power Berry shrink still resolves first. A shield
  pip sits at the left end of the HUD hearts row while armed.
- **G5 DRIFT FEATHER** — fall-speed cap 48 → 30 and the airborne
  air-speed cap rises to 18.5, both only while falling. The ground
  pound overrides (pounding skips the cap; dive is set before the
  clamp, as before).
- **G6 FURNACE CHARM** — fire-vent immunity for ANY hero, the same
  rule Leo has natively (one added condition at the vent hazard site).
- **G7 SECOND-STAR ANCHOR** — one free pit-fall respawn per run at the
  last safe spot: no heart, no star damage. NEVER inside a boss arena
  (the check reads `bossCheckpoint`, set at the King Gear gate slam).
  A star pip sits by the hearts while unspent.

### The invariant (§1.6)
Every effect resolves through ONE helper, `gearOn(g)`, which returns
false whenever `aiMode != 0` (DEMO / ATTRACT / INTRO teasers) or in
builder TEST/WATCH. Teasers show the game's true difficulty; customs
earn nothing. Ownership persists in prefs `gear_0..7`, written by
`grantGear` with `commit()` (gear is once-per-playthrough data).
Per-run charges (Aegis armed, Anchor unspent) reset at the top of
`buildForPlay`. Display code (panel, HUD pips) reads `gearOwned`
directly; effects never do — `verify_gear.py` allowlists every
`gearOwned[]` read in the source.

### The GEAR panel (§1.5)
Reachable from the pause menu (new GEAR row; the panel grew a row)
and the world map (GEAR button beside CAST; the totals line now reads
`GEAR: n/8`). v1.0 menu kit: owned pieces in their colours with glyph,
name and EARNED tag — tap a cell for its effect card; unowned pieces
are dark silhouettes with the ZONE hint ("SOMEWHERE IN THE PIXEL
PLAINS..." — never the level, never the spot). The panel header says
what the system is: "ALWAYS ON — NO EQUIPPING", and the footer:
"EARNED: n/8 — GEAR IS EARNED, NEVER BOUGHT". No shop. Back closes
it; it freezes the scene like the other kit panels (Safe Mode knows
it as surface "gear").

### The gear gate + Phase A props (§1.3)
`O_GEAR_GATE` (type 26) joins the builder: BLOCKS tab, width 1–6,
fixed 5 cells high from its base, variant = gear index (cycled like
any variant; placement toasts the piece's name). Runtime: a closed
gate is a full barrier (floor / head-bump / side push-out, never
climbable) in the piece's colour with its glyph keyed into the face;
bumping it shows "NEEDS: <PIECE>" with a soft clank, throttled.
Owning the piece — or running in TEST/WATCH/AI — renders it open and
ghosted (TEST adds a "TEST: OPEN" tag). It guards OPTIONAL content
only, by authoring law. Also registered as labelled props (travel
arrives in Phase B): `O_DOOR` (24, wooden door with a ▲ plaque),
`O_TUBE` (25, green warp pipe), `O_SHARD` (27, a gold star
crystal). The custom-JSON type clamp rises to `O_SHARD`; the
format version stays 2 (v3 is Phase B's room strips). Seeded levels
use none of the new types yet.

### Verification
- **New `verify_gear.py`**: prefs round-trip as a Python port +
  source checks (commit() write, false-default load); the
  no-gear-in-AI/TEST invariant by source inspection (gearOn body, all
  10 hook sites, the gearOwned[] allowlist, hazard routing); the
  no-debug-grant assertion; and the §1.4 gate-safety table recomputed
  from the source's own constants — geared single 15.71 vs L12's open
  16 (**margin 0.29**, the thinnest), double+feather 17.66 vs L6's 26,
  geared double height 12.47 vs L9's 15 wall, 17.66 vs L15's 19, and
  L17 unchanged (geared single 7.57 high / 15.71 long fails both the
  9-high plat and the 23 pit; only Nando's double jump passes).
- **`verify_gen.py` gains the same geared gate assertions** (parsed
  constants, not assumed). All five harnesses pass: verify_gear,
  verify_gen, verify_ai, verify_migration, verify_enemy_physics.
- King Gear (v1.1) untouched except the Anchor's arena exclusion,
  which is this build's hook by design. Stars/par times unchanged.

## v1.3 — GEAR & GATES, PHASE B: SPACES — doors, rooms, cloud vaults, Star Shards (2026-12-07)

Phase B of `GEAR_AND_GATES_DESIGN.md` (§3 doors/rooms, §4 vaults/
shards): the world gains INTERIORS and a sky worth climbing. The first
gear sources go live — **Spring Soles, Glow Lantern and Heart Tank are
earnable now**, plus the Second-Star Anchor behind L18's arena — and
16 of the 20 Star Shards can be found. A checkpoint build (no public
release — the parent publishes).

### Doors and the ▲-claim (§3.1/§3.2)
- **The ▲-claim rule, exactly as specced:** grounded + hero centre
  within 1.6 cells of a door's (or chest's) centre claims the ▲ press
  BEFORE the jump — on both ▲ paths (the tap and the d-pad slide). A
  always jumps; airborne ▲ always jumps; a missed claim is just a jump,
  so the claim can never trap movement. When a door or chest is hot, a
  bobbing plaque says so: **"▲ ENTER" / "▲ LEAVE" / "▲ OPEN"**.
- **Five seeded doors** (L2/L7/L10/L14/L18 — one per zone, on each
  level's opening flat) open **room strips**: 54-cell rooms appended
  beyond the flag in the same runtime (`roomX0 = worldW + 8 +
  roomId * 62`). Entering records every runtime list's size, appends
  the room's objects, and pins the camera to the strip; exiting
  truncates the lists back, so the course resumes EXACTLY — a ticking
  shell keeps its state. The flag is sealed while `inRoom`, and **par
  is pinned to `courseW`** — room/vault time can never buy or burn a
  star. A carried shell is left behind at the door. Death in a room is
  a normal level restart. A custom room with no return door gets one
  auto-placed at entry — never a soft-lock.
- **The five seeded rooms** (code-authored via `authorRoom`, all
  sharing a shell of floor/ceiling/walls/return door):
  - **L2 — CLIMB VAULT:** a platform staircase over a spike bed.
    **SPRING SOLES** chest on the top platform; the room's Star Shard
    rides the middle tier.
  - **L7 — DARK GAUNTLET:** the game's first **darkness volume** — a
    radial light punched around the hero at `lightRadius()` (5 cells,
    11 with the Lantern), vent flames and unopened rewards glowing
    small through the black. **HEART TANK** chest at the far end;
    shard on a perch over the spikes.
  - **L10 — SHELL PUZZLE:** two turtles to stomp and kick around a
    zigzag climb; the **shard chest** crowns it, a 30-coin stash chest
    waits below.
  - **L14 — ENEMY ARENA (2 waves):** the door locks behind you (a
    full-height wall); clear both waves and the **shard chest** + a
    Star Spark cache chest appear.
  - **L18 — ENEMY ARENA (3 waves):** same law, one more wave — the
    prize is the **SECOND-STAR ANCHOR** chest.
- **One-visit rewards, honestly kept:** gear/shard rewards persist via
  `room_done_<level>_<room>` prefs + the ownership masks themselves —
  repeat visits are welcome, but an earned chest rests open and pays
  nothing twice. Coin stashes and Spark caches re-fill once per run.
  Arena waves re-arm per run until their chest is taken; after that
  the room is a quiet shortcut. Chests also open by **bump from
  below**, not only by claim.

### Cloud vaults + Star Shards (§4)
- **Ten vault routes** (2 per zone) climb above the highest tiers:
  a spring and a 3-coin arc cue the entry; the steps (dy 11.5 → 16.5
  → 21) are plain-jumpable by ANY hero — the design's tight line.
  Designed heroes and gear only make a vault easier, never possible.
  In gate levels (L9/L15/L17) the vault sits PAST the hero gate, so no
  vault is ever a flyover. The **Glow Lantern** waits in the L3
  vault's chest, its shard beside it; Zone 5's fourth shard sits on
  King Gear's sky bridge.
- **Shards are per-zone 4-bit masks** in prefs (`shards_<zone>`,
  commit()-written like gear): bits 0/1 = the zone's vaults, 2 = its
  door room, 3 = its sub-boss nook. **Global tiers** (real play only,
  via `shardTier()`): **5 = Shard Magnet** (coins home from 2.0 cells;
  the Magnet Coil's 3.5 overrides), **10 = Shard Heart** (+1 starting
  heart, stacks with the Tank to the cap of 5), **15 = Shard Spark**
  (Star Spark lasts 12s), **20 = Shard Crown** (+25 clear bonus).
  Completing a zone pays a one-time **100 coins** and puts a gold
  shard beside the zone's name on the map.
- **The cue language (§4.3):** every unfound shard GLINTS — a sparkle
  pulse every ~2.5s that carries `glintRange()` cells (7, or 14 with
  the Lantern), so a shard calls from off-screen; vault entries wear
  the upward 3-coin arc. The map tells the truth per level: a slate
  shard beside a node's name while it still hides one, gold when all
  are found. Counters live in the map header (`SHARDS: n/20`) and in
  the GEAR panel's new tracker (per-zone shards + the next tier).
- **Deferred to C/D, by design:** the four sub-boss NOOK shards for
  zones 1–4 (L4/L8/L12/L16) — those arenas don't exist until their
  bosses do, so tiers 5/10/15 are reachable in Phase B and the Crown
  (20) completes in Phase D. Warp tubes remain props (Phase D); the
  tray label and placement toast say so.

### Customs: JSON v3 + builder ROOM mode (§3.5)
- Custom format bumps to **v3**: a top-level `"rooms"` array of
  `{id, objects}` in room-local coordinates (x 0–54), written only
  when a room is non-empty (roomless customs stay v2). v1/v2 files
  keep loading; an old build reading a v3 file falls back to the
  seeded level, never a crash. A file carrying rooms is never treated
  as a seeded copy.
- **Builder ROOM mode:** select a door and its toolbar gains an 8th
  button — **ROOM**. The editor swaps the course for the room's own
  54-cell list (EXIT ROOM swaps back); a fresh room is seeded with a
  floor and its return door. SAVE writes course + rooms together;
  TEST/WATCH exit room mode first and play the whole level, doors
  included. Doors now cycle **variant = room id (0–3)**; the new
  **CHEST** tray object cycles **variant = reward kind** (gear / shard
  / spark / coins, `rng` = its parameter). In customs, chests and
  shards degrade to coin-only rewards — customs still earn nothing
  persistent (§1.6), and the toasts say so.
- **Migration:** a v2-era builder file that is just the v1.2 seeded
  layout (an unedited save from before doors/vaults) is retired on
  load exactly like the older stale-copy migrations, so the Phase B
  layout takes over. Genuinely edited files never match and survive.
  (Mechanics: `genSecrets=false` reproduces the v1.2 layout for the
  comparison; the flag exists for nothing else.)

### Honesty + regression guards
- Gear and shards stay inert in AI/TEST/demo (`gearOn` / `shardTier`
  gates); the AI ignores doors entirely — teasers never enter rooms or
  vaults, and found shards never respawn. `grantGear` has exactly ONE
  caller in the whole app — `openChest` — and there is still **no
  debug grant** (Jeff's ruling; `verify_gear.py` enforces it).
- Doors render as real doors everywhere now (frame, zone-trim lintel,
  paneled leaf, gold knob) in levels and in the builder; the old
  Phase A prop drawings are retired. The GEAR panel's "sources arrive
  in B–D" era is over for four pieces: Magnet Coil + Aegis Plating
  still wait for their sub-bosses (Phase C), Drift Feather + Furnace
  Charm for Phase D.
- **Verification:** `verify_gen.py` gains the Phase B assertions
  (doors on opening flats; every vault span inside one ground run with
  plain-jump steps and no gate flyovers; room-strip bounds, camera
  pin, flag seal, par pin; L7 darkness on `lightRadius()`; both ▲
  paths routed through `tryClaimUp`). `verify_gear.py` gains the shard
  section (bitmask round-trip, zone payout once, tier routing, and the
  `levelShardBits` table cross-checked against the authored sources —
  16 live, 4 deferred). All five harnesses pass; hero gates re-verified
  with gear on; King Gear and Phase A behaviour unchanged.

## v1.4 — GEAR & GATES, PHASE C: SUB-BOSSES I — Brambleback + Voltclaw (2026-12-07)

Phase C of `GEAR_AND_GATES_DESIGN.md` (§2.0 framework, §2.1
Brambleback, §2.2 Voltclaw): King Gear stops being a special case. The
boss code is now CONFIGURED — one `Boss`, one `BOSS_CFG` table
(maxHp / body / draw size / walk / charge / telegraph / stun per boss) —
and two sub-bosses move into L4 and L8 on the scaled Gear Pit pattern.
**Magnet Coil and Aegis Plating are earnable now**, and the shard count
goes to **18 of 20**. A checkpoint build (no public release — the
parent publishes).

### The generalisation (§2.0) — King Gear's fight is untouched
- `BOSS_CFG` row 0 records King Gear's identity (9 HP, 8×7 body, 7.9
  draw); his LIVE numbers still come from the v1.1 phase helpers
  (`bossPhase` + walk/charge/tele/stun tables), which now read the
  config row only for cfg ≠ 0. Every shared formula that used his
  literals (body width in contact/waves/shell tolerance, crown in
  `top()`/`cx()`, the HP bar's segment count, banner/roar/toast text)
  is parameterised so cfg 0 reproduces v1.1 exactly — harness-locked.
- Sub-boss arenas reuse the Gear Pit at ~70%: gate slam + Nova climb
  column, a 24-cell lane, a perch pair at crown + 1.5 (tops at −6.8),
  the sealed flag wall with its corridor return spring, the banner
  ceremony, and the arena-entrance checkpoint — with §2.0's stingier
  kindness: **Heart Capsule from the THIRD death, no Power Berry ever**.
  The Second-Star Anchor stays excluded (boss arenas, per Phase A).
- Both arenas cross their level's final pit (L4: 218–225, L8: 211–221):
  an authored floor plate at ground level makes the arena floor
  continuous (and suppresses the auto-aid pass there). The DES tables
  are unchanged; the rest of both levels is untouched.
- Checkpoint/mercy, stars and par are exactly as before: par stays
  pinned to the course width (`courseW`), which already accounts for
  the fight — the arena lives inside the level's own 270 cells.

### BRAMBLEBACK (L4 Plains Gatehouse, HP 5) — drops the Magnet Coil
- The Thornback Tortoise at §2.1's numbers: walk 3.0, charge 20,
  telegraph 0.8s, stun 3.2s. One pre-staged perch shell; his **Seed Hop**
  (every 2nd stun cycle) renews the supply — a Walker minion on the far
  side plus a fresh vine pair.
- **VINES are the game's one new hazard kind** (Haz kind 4): every 6s
  two sprouts push up from floor cracks on the hero's half of the arena
  — 0.8s of harmless shaking warning sprout, then a 3.5-high thorn
  column until 3.0s, then they wilt. **Stunning him wilts every live
  vine at once** — the arena resets around the opening.
- Core language unchanged (GOLD shells only / FLARED shells + stomps /
  DARK nothing), drawn in code at the WIRING §4 per-pose anchors on his
  rendered sprite set (7 poses; the hop rides walk2, the hit recoil is
  the hitT jitter — WIRING's reuse options).

### VOLTCLAW (L8 Crystal Capacitor, HP 6) — drops the Aegis Plating
- The Capacitor Crab at §2.2's numbers: scuttle 4.4, ram 24, telegraph
  0.7s, stun 2.8s. **Shard Toss** every ~3s (the Gear Toss arc with a
  crystal's face, contact-class), and a pre-staged shell on EACH perch.
- **DARKNESS arena**: the Phase B radial light, reused whole — hero
  hole at `lightRadius()` (the Glow Lantern earned in L3's vault pays
  off here), a second hole around the boss (he is his own lamp), small
  holes on tossed shards, the drop chest and the nook shard. The
  staged shells get NO holes: in the dark they're found by feel.
- **The OVERCHARGE rule**: every ~14s he stops and swells for 4.0s (the
  core glow grows with the wind-up). Shell him mid-charge and it
  **BACKFIRES** — no damage, but a 3.2s FLARED stun: the stun IS the
  opening. Let him finish and he **DISCHARGES**: shockwaves both ways
  and the lights flash full-bright for 1s. His stunned core anchor is
  the WIRING's moved one (0.53, 0.19 — the shell cracks open on top).
- Crystal pillars flank the lane as drawn dressing (he "rams" them via
  the ordinary wall-stun at the lane ends). Deviation, deliberate:
  §2.2's flavour line about pits in the arena floor is NOT implemented
  — §2.0's arena pattern (continuous floor, perch pair) governs, and
  L8's arena floor is the plate over the final pit, as in L4.

### Drops, shards, AI
- On defeat each sub-boss drops a **gear chest on the arena floor**
  (Magnet Coil in L4, Aegis Plating in L8), opened through the same
  earned path as every chest — `grantGear` still has exactly one
  caller (`openChest`); Jeff's rule holds: secrets are earned.
- **Nook shards live**: zone 1's and zone 2's 4th shards ride the right
  perch of each arena → **18/20** (zones 1, 2 and 5 complete; zones
  3–4 nooks land with Phase D's bosses).
- Teaser AI per the design sketches: Brambleback's sprouting cracks
  join the standing-spot blacklist; Voltclaw's overcharge is NOT
  excluded from shell staging — the AI kicks a staged shell into the
  swelling crab and earns the backfire on purpose; discharge waves are
  dodged by the existing wave rule. AI never benefits from gear.
- **Migration**: unedited v1.3-era builder saves of L4/L8 retire like
  the Phase B ones did (`genBosses` flag + `isV13SeededEquivalent`);
  genuinely edited files and anything with rooms survive untouched.
- **Verification**: `verify_gen.py` locks the BOSS_CFG table (King
  Gear's row = v1.1), both arenas' bounds (offsets, 24-cell travel,
  floored pits, crown+1.5 perches), vine timing (6s / 0.8 / 3.0 / 3.5)
  and the overcharge constants (14s / 4.0s / backfire 3.2s);
  `verify_ai.py` adds sub-boss survivability (stuns + backfire cover
  the mid-arena approach, both charges are hoppable, the overcharge
  fits a shell fetch); `verify_gear.py` moves the shard cross-check to
  18 live. All five harnesses pass; hero gates unchanged.
- **Observed, not changed**: King Gear's P2 Gear Toss wind-up is 0.5s
  but its single-gear release threshold sits at 0.55s, so a P2 toss may
  never actually fire — a latent v1.1 quirk, left exactly as shipped;
  Voltclaw's toss uses its own 0.3s release.
- Jeff's local-git tab grows by the 14 sub-boss PNGs
  (`bramble_*` ×7, `volt_*` ×7 in `app/res/drawable-nodpi/`).

## v1.5 — ANIMATION PASS + BIG CENTRE WHEEL + the P2 toss fix (2026-12-07)

Jeff's direction (2026-12-07 14:39 / 14:43 EST): the heroes' walk/run
animation needed more frames and more movement, all movement polished —
and the map's long-press app wheel was too small around the level node:
it should open big, in the centre of the screen, and close on an
outside tap. Both land here, plus one drive-by fix.

### Animation (assets-src/rendered-anim/WIRING.md, followed faithfully)
- **46 new frames wired** (`animBmp[char][slot]`: run1..run6, fall,
  skid, ability A, Gearbeard's pound as ability B). The old walk1/walk2
  shuffle is gone from play: grounded movement above creep speed is the
  6-frame cycle for every hero, on every surface that plays a hero
  (levels, builder TEST/WATCH, teasers/AI — the AI animates identically).
- **Distance-tied timing**: one full cycle per 3.6 cells travelled,
  frame duration clamped to [1/24s, 1/6s], so feet match the ground at
  every speed. Frames are drawn by CANVAS height, bottom-anchored —
  the per-sheet shared scale means the baked-in bob (Leo's 0→66px lift,
  Gearbeard's bound) plays with zero per-frame offsets. Per-frame
  renormalising would have deleted the bob and shrunk Gearbeard ~15%.
- **Poses by state**: fall (vy > 2 sustained 60ms — short hops keep the
  jump frame), skid (grounded reversal against |vx| > 4, with heel dust
  every 60ms), Nando's flip (double-jump kick → apex or 0.28s), Leo's
  hover (flames are in the sprite now; the canvas bottom sits 0.85
  cells BELOW the feet point so he doesn't pop up, the code jet rects
  stand down, the meter stays), Nova's climb, Gearbeard's guard drawn
  at **3.4 cells** (the tuck is ~0.69× standing — at 4.9 the shell
  rendered enormous) and his pound, Vex's dash (+80ms pose hold).
- **Polish**: landing squash (Y ×0.88 / X ×1.06, 90ms, eased by the
  clock, around the feet anchor), run lean (vx × 0.55°, capped ±7°,
  run frames only), air tilt (vx × 0.4°, capped ±5°, jump/fall only —
  never flip/hover/climb/guard/pound/dash), footstep dust exactly on
  the contact frames run1/run5 (Gearbeard gets a second, heavier puff;
  Leo gets a spark — metal feet). No step *sound*: Snd has no fitting
  tick (TAP is a UI blip), so footsteps are visual only.
- **Presentation only**: hitboxes and every physics constant are
  untouched (grep-verified: accel 115, MAXV 16/18.5, jump −27/−28.6,
  double −23 ×0.55, gravity 54/74, fall cap 48/30, dash 30). Frame
  selection is index math; squash/lean are canvas transforms on the
  existing draw path — no new per-frame allocations. Static surfaces
  (start figure, editor start marker, portraits) keep the shipped
  frames; a missing anim bitmap falls back to the shipped-frame path,
  and a missing shipped frame still falls back to the colour block.

### Big centre wheel
- Long-press a level node and the app wheel now opens **centred on the
  screen**: ring radius = 34% of the smaller screen dimension, icons at
  1.9 cells (only a ring of 11+ apps shrinks them), the kit's double
  theme ring scaled up around a bigger disc. Centre shows the level
  number, name, and the app count ("10 APPS"), plus LEVEL LOCKED where
  it applies — locked levels still get their wheel, same as before.
- Tap an icon to launch (unchanged). **Tap anywhere outside the ring
  closes it, launching nothing** (unchanged rule, now the obvious one).
  The opening finger's release is still swallowed, and a long-press
  still never fires the level card underneath.

### Drive-by fix: King Gear's P2 Gear Toss now fires
- v1.4's README flagged it as observed-not-changed: the P2 wind-up is
  0.5s but the single-gear release threshold was 0.55s, keyed on
  `tossN == 2` — a P2 toss (tossN 1) could never release. Fixed per
  BOSS_DESIGN §3.6: the first gear leaves at **0.3s in both phases**;
  only P3's second gear waits for 0.55s (0.3 + 0.25 apart). Voltclaw's
  own 0.3s Shard Toss release is untouched. `verify_ai.py` now asserts
  both releases land inside their phase's wind-up.

### Verification
- All five harnesses pass (verify_ai extended with the toss assertion;
  its jump/trajectory math is unaffected — animation is draw-only, and
  no harness reads hero draw code).
- Jeff's local-git tab grows by the 46 animation PNGs
  (`pax_run1..6/fall/skid/flip`, `bolt_run1..6/fall/skid/hover`,
  `nova_run1..6/fall/skid/climb`, `gearbeard_run1..6/fall/skid/guard/pound`,
  `vex_run1..6/fall/skid/dash` in `app/res/drawable-nodpi/`).

## v1.6 — GEAR & GATES, PHASE D: SUB-BOSSES II + WARP TUBES — THE EXPANSION COMPLETES (2026-12-07)

Phase D closes GEAR_AND_GATES_DESIGN: the last two sub-bosses, the warp
tubes, and the King Gear synergy verification. Final tallies for the
expansion: **gear 8/8 earnable, shards 20/20 live (Crown tier
reachable), tubes 3 in-level pairs + 3 world links, bosses 5** (King
Gear + Brambleback + Voltclaw + Galehawk + The Forgemaster). All five
verification harnesses pass, extended for Phase D.

### GALEHAWK (L12, HP 6) — the flying boss (§2.3)
- **Config row locked**: HP 6, body 5.5×5.3, draw 5.3, patrol 5.5,
  dive 24, telegraph 0.8, crash stun 3.0. Rendered `gale_*` sprites
  (WIRING §3: walk frames are the fly frames, landed taunt = idle,
  stunned/defeat anchored on the deck — the crash slams him to it).
- **Flight**: a sine patrol across the arena top (baseline 11 cells up,
  ±1.5 bob); the telegraph trigger is the shared proximity rule, gated
  to the low half of the bob so a dive always starts readable. The
  **dive** (state 2) swoops at 24 cells/s, descending to deck level at
  30/s. His projected shadow stays on the deck — it IS the dive
  telegraph. Floor shells pass under him while he's airborne; only the
  taunt, the crash and the low swoop are shellable.
- **The deck mast** stands mid-lane. A swoop whose line crosses the
  mast centre low **clips it: CRASH — the FLARED stun (3.0s)**. Every
  3rd completed dive cycle he lands instead for the **TAUNT** (2.6s,
  GOLD core, grounded — the guaranteed shell window). A deck turtle
  walks the lane as the renewable shell supply, plus the staged perch
  shell.
- **WIND GUSTS**: a 9s scheduler — 1s of streamer warning (the mast-top
  ribbons tremble in the coming direction), then a 3s gust at
  9 cells/s², direction alternating per gust. Gusts push the HERO only
  (never shells or enemies), past the run cap to 25 — riding one is a
  tool. **Gearbeard's guard anchors him outright**; the mast's lee
  shelters a grounded hero. (Adaptation, stated plainly: the design's
  calm under-deck lane becomes the mast lee + guard anchor here — the
  authored deck is one flat lane with no under-passage.)
- **Drops the DRIFT FEATHER** (the standard earned chest on the arena
  floor). Zone 3's nook shard rides his right perch — live.

### THE FORGEMASTER (L16, HP 7) — the flare cycle (§2.4)
- **Config row locked**: HP 7, walk 3.8, charge 26, telegraph 0.65,
  stun 2.6. Rendered `forge_*` sprites (the ring ~1.0 aspect at 5.3
  cells; core anchor = the ring hub (0.50, 0.50) every pose). His
  phases (7→4→2 HP) drive ONLY the flare clock and the Gear Toss
  unlock — walk/charge/stun stay the config row's, and his cycle
  cadence is the generic one (Gear Drop hop every 2nd cycle).
- **THE FLARE**: a heat gauge under his HP bar fills over 12s (11s in
  phase 2, 10s in phase 3); the last 2s pulse red with warning puffs at
  the floor seams; then the floor BURNS for 1.6s — hazard-class (Aegis
  may absorb the one hit; the guard never blocks hazard flame) —
  except the **two marked grates** at the arena floor's third-points,
  the perch plats, and the air itself. **Leo and Furnace-Charm owners
  are vent-family immune**, exactly as at a fire vent. One hit per
  flare.
- **Gear Toss from phase 2**, every 2.8s while walking (his own
  cadence; King Gear's is untouched).
- **Drops the FURNACE CHARM**. Zone 4's nook shard rides his right
  perch — live. **Shards are now 20/20: the Crown tier (20) is
  reachable**, verified end-to-end in `verify_gear.py` (per-zone masks
  0b1111 ×5, the authored-source table, the tier routing).

### WARP TUBES (§5) — O_TUBE is live
- **In-level pairs** (variant = pair id, ▲-claim to ride, the swap
  happens at the ride veil's midpoint, 1s post-arrival ▲ cooldown):
  **L5** (skips the ferry pit), **L11** (skips the spring-aid pit),
  **L19** (skips the mid-tier gauntlet). An unpaired tube honestly
  says "THIS TUBE LEADS NOWHERE (YET)".
- **World links** (variant = 8 + link): **W0 L3↔L11, W1 L6↔L15,
  W2 L9↔L18**. Riding enters the destination level FRESH (hearts,
  timers and boss state all normal) and the hero emerges at the far
  end. A link is rideable only to an already-unlocked level — otherwise
  the plaque reads **"SEALED — CLEAR MORE LEVELS"** and the ▲ is
  consumed. **Discovery is permanent** (a pref per end,
  `warp_<link>_<end>`): stand at a world tube's mouth and that end is
  found; the map then draws the link's tube icon on BOTH nodes.
- **Guardrails, harness-asserted** (`verify_gen.py`): ≥3 cells of
  footing at every end (ground runs, or the carrying plat for the two
  elevated ends); the same-side-of-every-hero-gate rule — every world
  end stands on its gate's EARNED side (W1's ends are the far landings
  past the hover and dash gates; W2's L9 end stands atop the climb
  shaft's own roof); no course-side tube in a finale level or inside a
  boss arena. Two documented placements deserve their words:
  - **W0's L3 end is VEILED** under a cracked floor panel beneath the
    shell arena's back tier — pound the panel (Gearbeard) and the tube
    is revealed. Its L11 end waits in the cloud vault.
  - **W2's L18 end stands inside L18's door room** — §5.4's general
    no-rooms guardrail vs §5.3's own placement table ("its far end
    inside its door room (§3.4)"): the specific table wins, and the
    exception is asserted as such in the harness. Riding W2 to L18
    enters the level and steps through the door into the room.
- **Builder**: TUBE is placeable; the variant cycles pair 1–4 then
  world 1–3. In customs, in-level pairs work by variant pairing
  (nearest same-variant partner); world variants have no link table to
  ride in a custom and behave as unpaired — stated on the placement
  toast.
- Tubes draw per zone (Plains green, Caverns copper, Sky white-gold,
  Depths iron, Castle star-silver); a found world link wears a gold
  rim. A synthesized WHOOSH (Snd id 13) plays on the claim and the
  emergence.

### King Gear synergy (§2.5) — verified, not assumed
- His config row and phase numbers are byte-identical to v1.1
  (asserted in both `verify_gen` and `verify_ai`).
- **No gear in the boss damage path**: `gearOn` appears nowhere in
  bossHit / startDying / bossDie (harness-parsed).
- The softening is structural and shared: the Furnace Charm exempts
  its owner from King Gear's phase-3 floor vents through the SAME
  `checkHazards` vent branch as every vent; the Second-Star Anchor
  stays excluded in every boss arena (`boss.present && boss.active`
  gate on the pit respawn). An ungeared player faces him exactly as
  specced.

### Migration
- L12/L16 were re-authored in their boss segments only (arena +
  approach); every other call is untouched. The seeded-save migration
  follows the Phase C pattern: `genBossesD`/`genTubes` flags reproduce
  the exact v1.5 layout, and a stored custom equal to it is retired so
  the Phase D layout takes over. Genuinely edited files never match
  and survive; files with rooms are never retired.

### Verification
- All five harnesses pass: `verify_gen` (Phase D block: config rows
  locked, arena geometry, gust/flare literals, the 11-end tube table
  with footing + gate-side assertions), `verify_gear` (shard economy
  20/20 + warp discovery/lock round-trips), `verify_ai` (Phase D
  survivability + the §2.5 synergy checks), `verify_migration`,
  `verify_enemy_physics`. King Gear / Brambleback / Voltclaw config
  rows are locked byte-for-byte; their fight code paths are unchanged.
- Jeff's local-git tab grows by the 14 Phase D sprites (`gale_*` ×7,
  `forge_*` ×7 in `app/res/drawable-nodpi/`).
- Note on size: the APK is 24,235,335 bytes — the sub-boss art set
  (all four bosses) ships as height-512 renders; the growth is the
  art, not the code.

## v1.7 — UPDATE = COLD BOOT: every update starts at the loading screen (2026-12-07)

Jeff's rule: an update is a fresh meeting. Whenever the app's version
changes, the game boots exactly like a first install — loading screen,
then the start screen, and the player taps START — no matter where the
last session left off. While the same version keeps running as the
home screen, nothing changes: it stays where it was, and the v0.99
session restore (WELCOME BACK after process death) works as before.

- **The check**: in the GameView constructor, BEFORE any session
  restore is applied, the running versionCode — read live from
  PackageManager (`getPackageInfo(...).versionCode`; the build stamps
  it in aapt2) — is compared with the stored `last_version_code` pref.
  Different in either direction (upgrade OR downgrade) → cold boot.
  No stored value but an existing save → cold boot (that install
  predates this feature). No stored value and no save → the normal
  first boot, which already loads in. Same version → untouched.
- **What a cold boot touches**: ONLY the ephemeral session snapshot
  (the five `session_*` keys are removed) plus `last_version_code`
  itself. Unlocks, stars, coins, gear, shards, settings, customs,
  dock, hidden apps — all progress — are never read for writing,
  never removed, never reset. The WELCOME BACK toast cannot fire on a
  cold boot: it lives inside the restore block, which is gated off.
- **Fail-safe**: if the version read itself fails, the boot fails
  toward the loading screen — a spurious cold boot costs one START
  tap; a missed one would break the rule.
- **Safe Mode is not fought**: the crash boot still wins the screen
  when a fresh crash record exists, the version check never touches
  the crash keys, and a Safe Mode RESTART on the same version behaves
  exactly as it did in v0.99 — it is not an update.
- **Verification**: new `hidden_files/verify_boot.py` ports the
  decision and asserts the full logic table (upgrade / same / pre-
  feature-with-save / first install / downgrade / unreadable version)
  plus source inspection: the comparison precedes the restore, the
  cold-boot block removes exactly the five session keys and writes
  exactly one key, no progress key appears in it, and safeRestart()
  is untouched. All five prior harnesses still pass.

## v1.8 — BUILDER 2.0, PHASE P1: THE BUILDER BECOMES A GAME (2026-12-07)

The level builder stops looking like a settings screen. The whole
builder is re-chromed through the v1.0 menu kit and the app's three
themes (`th()`), one **zone accent** follows the level you're editing
(Plains green, Caverns violet, Sky cyan, Depths orange, Castle gold),
every button is a kit button with a real press state, every editor
action clicks and ticks (SFX + haptics), and the level's designed hero
stands in a **mascot speech bubble** coaching you instead of the old
bare hint line — long coach lines the first time, terse forever after.
**Nothing you know costs more taps than it did**: place, delete, dup,
flip, variant, resize, save, test, watch and undo are all still one
tap, in the same places (asserted by the new harness).

New tools (BUILDER2_DESIGN.md §3, P1 column):

- **Redo** — UNDO finally has its pair in the top bar. Whole-list
  snapshots make it exact: edit → undo → redo lands you back
  object-for-object.
- **Marquee multi-select** — the new PLACE / MARQUEE / FILL tool row
  under the mascot. In MARQUEE, drag a box (or tap objects) to select
  a group, then move it as one, DUP it, FLIP it around its centre, or
  DEL it — all from the deck's MULTI row. Selection can never dangle:
  every structural edit clears or rebuilds it.
- **Copy / paste** — COPY any selection (or single object), then PASTE
  it anywhere: another spot, another level, or inside a door room
  (groups that don't fit the room are clamped in, and anything that
  still can't fit is reported, never silently dropped).
- **Line draw + rect fill** — in FILL, drag with a platform armed and
  the drag *is* the platform: horizontal runs size to the drag,
  vertical drags stack a PLAT tower or a CLIMB column, and a 2-D drag
  lays a GROUND / SPIKES / LAVA run (or a grid of platforms). One drag
  = one undo step, previewed live as you pull.
- **Zoom** — pinch, or the − / 1.0× / + cluster at the viewport's
  corner (0.7×–2× steps; double-tap the readout to reset). Only the
  world layer scales — chrome, deck and minimap stay put, and the
  minimap's window shrinks and grows with the real view.
- **Search + RECENT** — FIND in the tray searches the whole library by
  name (live keyboard, same bridge as app search), and a RECENT strip
  keeps your last eight placed pieces one tap away.
- **Autosave drafts** — edits autosave (debounced, and on pause) to a
  separate `.draft` file — never the live level. Kill the app mid-edit
  and re-entering the builder offers **RESUME / DISCARD**. SAVE
  promotes the work and deletes the draft; RESET deletes both. Drafts
  never affect play.

Unchanged on purpose: the custom-level JSON format is still v3 (v2
without rooms) — P1 writes byte-for-byte what v1.7 wrote. All 20
seeded levels, ROOM mode, TEST/WATCH, half-cell snap, the minimap and
every object type 0–28 work exactly as before.

**Verification**: new `hidden_files/verify_editor.py` — undo/redo
symmetry + a ported round-trip model (300 random sequences), the
selection index-clearing rule, clipboard deep-copy paths, the zoom
transform's scoping (world only), draft-file separation, the
JSON-unchanged assertion, and the tap-parity hooks. All six prior
harnesses (gen / ai / migration / enemy physics / gear / boot) still
pass.

**Coming next (not in this build)**: P2 / v1.9 — reusable stamps,
level settings + JSON v4, a level picker, TEST FROM HERE, the VERIFY
reachability checker, and shareable level codes. P3 / v2.0 — the AUTO
campaign: pick AUTO on the map and a designed hero attempts the whole
game level by level.

## v1.9 — BUILDER 2.0, PHASE P2: STAMPS, SETTINGS, VERIFY, CODES (2026-12-07)

The builder grows up. Six new systems, all per BUILDER2_DESIGN.md §3:

- **Stamps (§3.5)** — a new STAMPS tab in the tray holds seven
  ready-made chunks: PIT CHAIN, PIT FERRY, STAIR SET, TUBE PAIR,
  VAULT STARTER, ARENA SHELL, COIN ARC. One tap arms a stamp, the next
  tap on the level places the whole chunk as ordinary objects — one
  undo step, the group selected, the stamp still armed for the next
  spot. Stamps never enter the file format; the tube pair places two
  variant-1 tubes that pair with each other, and the arena shell is
  honest about what it is: the walls and gates, no boss (customs
  never get one).
- **Level settings + JSON v4 (§3.9)** — the ⚙ button in the top bar
  opens a settings panel the mascot explains row by row: NAME (your
  own title, shown in the top bar and the picker), THEME (the slot's
  palette or any zone's), MUSIC (auto, a zone track, or off), PAR
  (auto, or drag the slider 15–180s — it feeds the star rating), and
  HERO (the designed hero VERIFY checks against, and the face on the
  level card). Every field defaults to **inherit slot**, and the file
  format moves to v4 to carry them: `{"v":4, ..., "meta":{...}}` with
  the meta object always written explicitly. v1–v3 files load
  unchanged (a missing meta block *is* the defaults), drafts carry
  meta too, and a seeded-identical layout with non-default meta no
  longer retires as a "seeded copy" — settings alone make a level
  yours (§3.14). Downgrade note: a v1.8 build reading a v4 file
  rejects it — v4 is a one-way door.
- **Level picker (§3.11)** — tap the level's title in the top bar and
  the 20 slots open as cards with real minimap thumbnails, custom
  names, CUSTOM tags and earned stars. Long-press a customized card
  (or DUPLICATE in settings) to copy a level onto another slot —
  verbatim, with a confirm before anything is replaced.
- **TEST FROM HERE (§3.7)** — hold TEST for a moment, then tap any
  cell: the hero starts there, even inside a door room. Hold TEST
  again to clear the marker. The spawn override is session-only —
  the level file is never touched.
- **VERIFY (§3.8)** — the VERIFY button runs a static reachability
  check over the level's surfaces with each hero's real movement
  budget and reports in plain language under a "THE MAP SAYS…"
  banner: clearable-by-designed-hero verdicts, gate-without-hero
  warnings, gear gates that must be earned elsewhere, and a tappable
  stranded-objects list that pans the camera to each lost coin,
  chest or door. RUN THE AI is the dynamic tiebreaker — it plays the
  level for real and VERIFY reports what actually happened. VERIFY
  never writes the file or any progress.
- **Level codes (§3.12)** — EXPORT CODE (in settings) packs the whole
  level — objects, rooms, meta — into an `MB1.` clipboard code
  (gzip + Base64) and offers it to the share sheet. IMPORT CODE in
  the picker pastes one back: version-checked, clamped through the
  same parser as files, meta carried. A damaged or foreign code
  fails with a plain-language message and changes nothing.

**The VERIFY gate (§5).** Before the button was wired, the checker
was ported to Python (`hidden_files/verify_beatability.py` — a
surface-graph BFS with verify_ai.py's exact per-hero budgets) and
had to verdict every seeded level and room clearable by its designed
hero. **GATE PASS**: all 20 seeded levels clear by their designed
hero (L6 by Leo only — the hover gate is absolute; L9, L12, L15 and
L17 also admit documented alternate-hero routes), and all 5 seeded
door rooms' rewards are reachable by theirs. Two checker-model
corrections were needed to get there — the levels were never wrong:
a spring's *range* is 20 cells (its rise stays verify_gen's 16.3),
and drops are occluded by the surface you fall past and intercepted
by any surface that fully covers the landing — without those rules
the checker "cleared" L12 by falling through its crack panel. The
Java checker implements the identical model, and verify_ai.py now
asserts the two budget tables can never drift apart.

**Verification**: all seven prior harnesses pass (gen / ai /
migration — extended with v4 fixtures J/K/L / enemy physics / gear /
boot / editor — extended with the P2 surface checks), plus the new
beatability gate. Tap-parity for every pre-P2 editor action still
holds.

**Coming next (not in this build)**: P3 / v2.0 — the AUTO campaign:
pick AUTO on the map and a designed hero attempts the whole game
level by level, stopping honestly at the first level it can't beat.

## v2.0 — AUTO CAMPAIGN (2026-12-07)

The AI sits down and plays the whole game. Tap **AUTO** — on the
start screen beside APPS / INTRO, or on the world map beside DEMO
(teal, with a gold "1→20" tag, so it never reads as DEMO) — and the
campaign runs the shipped game in order, Level 1 to Level 20, each
level played by the hero it was designed for, all five bosses fought
with the same phase-aware boss AI the teasers use. Locked levels are
played too: AUTO is a demonstration, not a progression.

**The two rules, plainly:**

1. **AUTO stops at a level it cannot beat — it never skips.** Each
   level gets 5 attempts; a wipeout, or 8 seconds with no progress,
   burns one. Run out and the campaign ends there, and the results
   card names the level and says so: *"THIS ONE NEEDS A HUMAN."* A
   45-minute safety cap ends a runaway campaign the same honest way.
2. **AUTO saves nothing.** It plays under the demo/test latches from
   the first frame, its coins are snapshotted and restored on every
   way out (clearing a level, stopping, hitting the wall, the app
   pausing), and it cannot earn unlocks, stars, gear, shards or warp
   discoveries — those systems are closed to it by the same gates
   that keep the teasers honest. It never uses doors, tubes or
   chests, so it runs every level **ungeared**, exactly as the game
   was designed to be beaten. The results card says all of this,
   ending with the line that matters: **"AUTO SAVES NOTHING — YOUR
   PROGRESS IS UNTOUCHED."** The single thing AUTO ever writes is
   its own best score (`auto_best`, shown on the AUTO buttons as
   "BEST n/20") — a statistic about AUTO, not about you.

**While it runs**: a ribbon across the level shows the level and
hero, five attempt pips, and the clock. Tap the **1x/2x chip** to
double the speed (two half-steps per frame — the physics are
identical, just twice as often); tap **anywhere else** (or press
Back) to stop — stopping is not failing, and the results card still
appears with the run's numbers: levels cleared, attempts, deaths,
flawless levels, total time. There is no resume: a stopped campaign
is over, and AGAIN starts a fresh one from Level 1. If the app is
put away mid-campaign, the campaign ends cleanly and your last
pre-AUTO place is what comes back — AUTO leaves no half-finished
state behind.

**Verification**: verify_ai gains the §4 integrity assertions
(seeded-only builds, latched gates, coin restore on every exit
path, no progression or session writes reachable from AUTO, the
5 / 8s / 45-min constants, substep 2x, the chip-before-stop touch
order) and all eight harnesses pass — gen / ai / migration / enemy
physics / gear / boot / editor / beatability. The beatability gate
already proved every seeded level clearable by its designed hero on
paper; AUTO is that claim, run live. Where it walls on a real phone
is a finding about the AI, not the levels — and the card will say
which level, so it can be reported exactly.

## v2.1 — THE HELP HUB: ABOUT, HINTS, AND THE GEAR PATH (2026-12-07)

Everything Gizmo has been telling Jeff, in the game, in one place
(Jeff's directive, 2026-12-07 16:46). A **HELP** button now sits in
the start screen's deck band (the row is five buttons: APPS / INTRO /
AUTO / HELP / SETTINGS), in the map's top row (HELP / GEAR / CAST /
SETTINGS), and in the pause menu (**HELP & HINTS**, under GEAR — the
pause frame grew to fit). All three open the same kit-styled hub,
with the current hero's portrait as mascot, themed like every other
panel, scrollable with the same momentum feel as the notifications
panel, frozen-modal like the GEAR panel, and Back walking out one
layer at a time. It is deliberately **not** in Safe Mode.

**The seven sections:**

1. **ABOUT THE GAME** — what Mata Bros is (the platformer that is
   your home screen), the premise, the cast with their one-liners,
   and the credits, in Jeff's words: *"By Add Interactive Studio —
   created by Jeffrey Hunt — for the boys."* — plus the line that
   the game is modelled on his nephews, Nando and Leo.
2. **CONTROLS** — the whole control language in one list: the pad
   (variable jump, coyote time, jump buffering), B's shell-first
   rule, SELECT/START, the ▲-claim for doors and tubes, the
   long-press app wheel, the swipe rules, and how menus behave.
3. **THE HEROES** — each hero's ability in numbers, the level that
   REQUIRES them (from `LV_REQ`), and a play tip.
4. **THE GEAR PATH** — the centrepiece: the eight pieces in earning
   order (Spring Soles → Glow Lantern → Magnet Coil → Heart Tank →
   Aegis Plating → Drift Feather → Furnace Charm → Second-Star
   Anchor), each with its effect and its source, and the chain made
   explicit — the Lantern before Voltclaw's dark arena, the Charm
   answering King Gear's phase-3 vents. The shard economy (4 per
   zone: 2 vaults, 1 door room, 1 arena nook; tiers at 5/10/15/20)
   and the tube map (the three world links and the sealed rule) are
   told in the same path language.
5. **LEVEL HINTS** — all 20 levels (world number, name, designed
   hero, NEEDS marker, BOSS marker). Each card opens on the gentle
   **nudge**; a **TELL ME** button reveals the walkthrough tier —
   gate solutions, door/vault/shard/nook locations, tube ends, boss
   plans. Finale cards grow a **BOSS CARD** button that jumps to the
   boss's own entry. TELL ME state is per-card and session-only:
   closing the hub re-hides every spoiler. Secrets stay earned-ish.
6. **THE BOSSES** — the core language once (GOLD = shells only,
   FLARED = shells + stomps, DARK = nothing; arena checkpoints and
   the sub-boss stinginess rule), then a card per boss: signature,
   what to watch for, how to punish it, what it drops.
7. **GAME SYSTEMS** — stars + par, hearts + hurt, Shells 101,
   power-ups, the builder in five lines (VERIFY and MB1. codes
   included), AUTO's two rules, the update cold-boot rule, and the
   home-screen integrations.

**Facts are grounded, not remembered**: the copy was written from
the shipped game's own tables (`BOSS_CFG`, `LV_REQ`/`LV_REC`,
`GEAR_SOURCE`, `levelShardBits`, the authored rooms/vaults/tubes)
and the design docs, and a new harness — `hidden_files/verify_help.py`
— cross-checks it mechanically: both tiers exist for all 20 levels,
every gear entry names the source level `GEAR_SOURCE` declares,
boss cards match `BOSS_CFG` levels/HP and the drops `GEAR_SOURCE`
implies, gate-level TELLs name their required hero, the credits are
verbatim, all three entry points are wired in draw + touch, and no
help-system function writes prefs or game state. The hub is
read-only: its only state is view state, and it touches no gameplay
code path. All nine harnesses pass (gen / ai / migration / enemy
physics / gear / boot / editor / beatability / help).

## v2.3-beta24 — THE CLIMB (2026-12-09)

Each zone's music now climbs with you. The first level of a zone
plays its theme quietly and sparsely — just the opening phrase of
the melody, soft bass, a lone drumbeat, lots of echo and space:
suspense from what's missing. Each level after adds weight — the
full melody comes in, the drums fill out, the harmony thickens —
and on the fourth level, the sub-boss's doorstep, the theme is at
full strength and leaning forward: the melody doubled at the
octave, a pulsing counter-line underneath, driving drums, the
echo tightened. Same tune all the way up — it's the arrangement
that grows teeth, so by the time you reach the boss gate the
music has been warning you for three levels. (The title-screen
theme and the boss music are unchanged.)

## v2.3-beta25 — GALEHAWK, REBUILT FAIR (2026-12-09)

Galehawk was unfair, and this build is the fix. His swoops used
to cover the whole deck — the same platform could be safe or
lethal depending on where a dive started — and landing a hit on
him could cost you a heart in the same instant: hits traded
instead of counting clean.

- **Every attack is telegraphed, and there's always somewhere
  safe to stand.** He now pauses and screeches for a full
  second, drops straight down where he hovers, then sweeps
  across the deck at one readable height. The high platforms
  dodge the sweep every time. Bait him from the far side of
  the mast and the sweep clips it — he crashes, stunned.
- **After every attack run he lands tired — and there, your
  hits count clean.** While he's down (and after every crash),
  touching him can never hurt you back: stomp him, run into
  him, shell him — the hit is yours alone. Every third run he
  lands extra tired, long enough to hit him twice.
- **Boss fights now open like they mean it.** Walk through a
  boss gate and the game goes cinematic: the screen letterboxes,
  the camera pulls in on the arena, the boss makes its entrance,
  and its name slams across the screen — then you walk in and
  the fight starts. Tap to skip; if you fall and retry, you get
  the short version. The camera then frames the WHOLE arena for
  the entire fight — every safe corner and every incoming
  attack on screen at once — and only pulls back when the boss
  goes down.
- **Every boss has its own battle music.** Each sub-boss theme
  is its own zone's music turned hostile — faster, driven,
  tense — and King Gear gets the biggest track in the game:
  the main theme darkened and hammered flat, building across
  its loop like his fight builds. The music starts on the name
  slam.
- The other four bosses were audited for the same unfairness
  while we were in there (telegraphs, safe spots, hit-trading).
  Their fights play the same as ever — AUTO just fights them
  smarter now: it waits out a star instead of wasting a boss's
  weak moment under it, and it never dives through Forgemaster's
  fire to reach him.

## v2.3-beta26 — AUTO LEARNS THE ROOMS (2026-12-09)

Jeff watched AUTO walk into the treasure room in World 1-2 and
get stuck in there, chasing the last few coins in circles until
the room's walker wore it down. Two things were wrong: the room
only had one way up, and AUTO didn't really know how to climb —
it just steered straight at whatever it wanted, even when the
prize was on the far side of the ceiling. Both are fixed:

- **World 1-2's room has more ways to the top.** There's a new
  bridge platform on the spring's side of the room: bounce on
  the spring and you land on the bridge, and from the bridge
  it's one hop up to the Spring Soles chest. The staircase on
  the left still works exactly as before — now the room climbs
  from both ends. (If you saved an unedited copy of World 1-2
  in the builder, it updates to the new room on its own; any
  room you actually edited is left untouched.)
- **AUTO plans its routes through rooms now.** Before it goes
  after a chest, a shard or a ledge full of coins, it maps the
  room — every floor, platform and spring — and works out an
  actual route: up the stairs, across, bounce the spring. No
  more beelining under a prize and shuffling in circles.
- **And it remembers what didn't work.** If a route falls
  apart twice, AUTO gives that prize up for the rest of the
  run and moves on — and if there's simply no way to reach
  something, it knows that up front and doesn't waste time
  trying. Coins it can't reach get skipped, the room always
  ends with AUTO walking back out, and the run goes on. The
  memory lasts for the one run only; the next run starts
  fresh, and your own game is never touched.

## v2.3-beta27 — AUTO LEAVES THE ARENA (2026-12-09)

Jeff watched AUTO walk through the door on World 4-2, into the
Enemy Arena — and never come back out. AUTO got mesmerised by
4-2's arena wall: Nova climbed it like it was a ladder to
somewhere, parked herself at the top, and stayed there while the
waves milled around below. Three separate things were conspiring
to keep her up there, and all three are fixed:

- **The arena door doesn't lock anymore — for anyone.** The
  waves used to seal the exit behind a wall until the arena was
  cleared. That wall is gone: you can always walk back out, and
  clearing the arena is now purely about earning the reward
  chests that appear when the last wave falls. (That's a rule
  change for players too, and a fair one: the wave-two Spiky can
  only be beaten with a shell or fire, and nobody should be
  trapped in a room with a fight they can't finish.)
- **AUTO actually fights the arena now.** Before, AUTO's brain
  simply switched off for the whole fight. Now it picks its
  targets, uses the room's platforms as a perch when the pack
  closes in, and drops on enemies as they pass underneath. And
  it knows when it's losing: down to its last heart, or bleeding
  while outnumbered, it turns around and walks out — the level
  matters more than the loot. Same when a fight drags on too
  long, or the room's clock runs out: done is done, and out
  it goes.
- **AUTO doesn't climb walls for no reason anymore.** Climbing
  is for the climb shafts the levels actually build (World 3-1's
  big wall still works exactly as before). Anywhere else, if
  Nova starts up a wall and there's no reason for it, AUTO
  climbs back down, remembers that wall, and doesn't get
  mesmerised twice. When a room is done — cleared, looted, or
  honestly given up on — AUTO turns around and walks out the
  door, every time.

## v2.3-beta20 — MUSIC GOES STREAMING (2026-12-08)

Beta19 fixed the sound effects on phones that had been silent —
but on some of those same phones the music still wouldn't play.
The effects and the music were travelling through two different
kinds of audio track, and the kind the music used is one those
phones simply refuse to switch on. So the music changed trains:

- **Music now plays through the same proven path as the effects.**
  One audio track total — the one beta19's ladder already proved
  your phone accepts — and the game's mixer streams the current
  theme through it, with the sound effects mixed in on top, exactly
  as they always were.
- **Nothing else about the music changes.** Same score, same loops,
  same volume sliders, same boss-theme swap, same silence when a
  course's music is set to OFF or RINGER RESPECT mutes the phone.
  The Settings line goes back to reporting one honest state:
  SOUND: OK means the whole engine — music and effects together —
  is up.

## v2.3-beta19 — SOUND, FIXED FOR REAL (2026-12-08)

The Settings line did its job: on some phones the sound engine was
failing to start at all — it had exactly one audio setup to try,
and if your phone didn't like that one, the game stayed silent
forever. This time it's fixed properly:

- **Sound startup is a ladder now.** The game tries several audio
  configurations in order — the modern audio API, different sample
  rates, mono then stereo — and keeps the first one your phone
  actually accepts, checking each one really switched on before
  trusting it.
- **The music follows wherever the ladder lands.** If your phone
  settles on a different sample rate, the whole score is
  synthesized at that rate, so the tunes play at the right pitch
  and speed — never chipmunked, never dragged. On phones that take
  the first choice, the sound is sample-for-sample the beta18
  score.
- **Settings tells the whole truth.** A working engine reads
  SOUND: OK — plus the configuration it settled on, if it needed a
  fallback. If anything still fails, the reason now prints in full
  across two lines instead of cutting off mid-word, and a music-only
  failure no longer takes the sound effects down with it.

## v2.3-beta18 — THE SCORE (2026-12-08)

The game has a real soundtrack now — a whole original score,
composed as one musical world. Hum responsibly.

- **A main theme — the Mata Bros theme.** One strong, singable
  melody with a hook you'll catch yourself humming: it plays on
  the title screen and the world map (the old Zone-1 stand-in is
  retired). The whole score grows out of its motif — a rising
  leap figure that comes back reworked in the plains, floats up
  as arpeggios in the sky, turns dark and stately in the castle,
  and gets hammered flat in the boss theme. One family of tunes,
  the way the great scores do it — and every note is ours.
- **Five new zone themes**, each 16 bars (the old loops were 8):
  bright meadows, echoing caverns, a light fast sky, heavy
  driving depths, and a grand, tense castle. There's a harmony
  line under the melody now, proper bass movement, and a full
  drum kit — kick, hats and a backbeat snare.
- **A boss theme.** Cross a boss's gate and the music swaps to
  the fight theme — sub-bosses and King Gear alike; kill the
  boss and your zone theme takes back over.
- **Loops that don't grate:** every theme is twice the old
  length and wraps seamlessly — a note ringing at the end lands
  at the start, so there's never a jarring restart.
- Custom courses keep their music settings: OFF still means
  silence, and a zone pick now plays that zone's new theme.

## v2.3-beta17 — DOORS GET BUILDINGS (2026-12-08)

Jeff: "Make a building around the doors that fit the scene, so
not just an odd door." Done — a door is an entrance now, not an
oddity standing in the grass.

- **Every door stands in a little building styled for its zone:**
  a stone cottage with a mossy pitched roof in Pixel Plains; a
  riveted metal hatch-house with a glowing trim line in Circuit
  Caverns; a pale sky shrine with a stepped cloud-white cap and a
  gold finial in Sky Circuit; a brick-and-brass gatehouse with a
  chimney and a gear badge in Gearworks Depths; and a dark castle
  gate with battlements and a star emblem in Star Nexus Castle.
  Each one has real walls, a roofline, windows, and a stone step
  at the door's foot — and it follows the course's zone, so a
  custom course's doors match the world they stand in.
- **Room exit doors get a framed portal** — stone pilasters, a
  lintel with the zone's trim colour, and a wide threshold — so
  the way home reads as a doorway built into the room's wall.
- **The builder shows it too:** the door in the library, the drag
  ghost and the editor view all draw the building, so what you
  place is what you get.
- **It's paint, nothing more.** The buildings have no collision
  and change nothing about how a course plays or proves out —
  the door underneath works exactly as it always has.

## v2.3-beta16 — THE ROOMS SCROLL AGAIN (2026-12-08)

Jeff: "The room you enter in Level 1-2 through the door doesn't
side scroll." He was right — and it was every room, not just that
one.

- **Door rooms scroll again.** A door room is a 54-cell strip, but
  since the game went 1.5x the screen only shows 36 cells at a
  time — and the camera still pinned itself to the room's left
  edge, the way it did back when a room fit on one screen. The
  last third of every room was off-screen: you walked it blind.
  The camera now follows you inside the room, clamped to the
  strip, and at the far end the room's end wall lands exactly on
  the edge of the screen.
- **Every room's prize is back on screen.** All five door rooms
  were checked: the Spring Soles chest at the top of 1-2's
  staircase, the Heart Tank at the end of 2-3's dark gauntlet,
  the coin chest in 3-2, both reward chests in 4-2's arena (and
  the waves that spawn beside them), and 5-2's Anchor chest plus
  its warp tube. Entering, leaving and the course camera outside
  the rooms are exactly as before — only the in-room camera moved.

## v2.3-beta15 — THE IMPOSSIBILITY GUARD + THE SOUND FIX (2026-12-08)

Jeff: "As the user builds, if they make an obstacle that makes it
impossible, give a warning and don't allow it." The builder now
watches every edit you make — and it also fixes the silence.

- **The builder stops you sealing a course shut.** After any edit
  that can change the route — placing, dragging, nudging, resizing,
  deleting, duplicating, pasting, stamping, room edits — the builder
  re-checks the whole course: can its hero still get from the start
  to the flag? If the answer is provably NO, the edit is undone on
  the spot and you get the warning: "THAT MAKES THE COURSE
  IMPOSSIBLE — NANDO CAN'T GET THROUGH" (it names whichever hero
  the course belongs to).
- **Only proof refuses — clever courses are safe.** The check uses
  the full traversal model: doors and their rooms, tube pairs,
  springs, movers, conveyors, climbs, and the gear a run can earn
  inside the course itself. Wall off the path but leave a tube pair
  around the wall? Allowed — the tube route counts. Widen a pit past
  jumping? Refused — unless the Spring Soles sit in a reachable room
  chest, because then the longer jump is real and the gap is legal.
  And if the checker can't decide, the edit is allowed: it never
  refuses on a guess.
- **Old courses are never trapped.** A course that's already
  impossible (an old save, an imported code) opens, edits and saves
  exactly as before — saving just tells you the verdict ("AUTO
  COULDN'T GET THROUGH THIS COURSE") instead of blocking you. The
  VERIFY panel now leads with the same answer in plain language:
  "CAN AUTO BEAT IT? — YES / NO / CAN'T TELL".
- **Sound: the vibrate-mute default is off for good.** RINGER
  RESPECT used to default ON, which muted the whole game whenever
  the phone was on vibrate or silent — sliders looking healthy, not
  a peep. It defaults OFF now, and this update flips the saved
  setting on existing installs once (if you truly want it, switch it
  back on in Settings). If it ever does mute you, the game says so
  out loud: "PHONE ON SILENT — GAME MUTED BY RINGER RESPECT".
- **Settings now shows the sound engine's health.** A new line at
  the foot of Settings reads "SOUND: OK" — or "SOUND: FAILED —"
  with the reason, so any future silence can be diagnosed from one
  screenshot. Under the hood the engine also logs its failures and
  retries starting on every resume instead of giving up silently,
  and the volume rocker now drives media volume while the game is
  up.

## v2.3-beta14 — AUTO THE EXPLORER (2026-12-08)

Jeff: "Make the auto player smarter — seek items, and use the doors
and tubes; also have it try and get the gear. Make it so users have
a hard time stopping the auto now." That's the core loop of the
game — you build a course to try to stop AUTO, AUTO tries to beat
it anyway — so AUTO stops beelining for the flag and starts
EXPLORING. It works in the campaign and in single-course AUTO
alike (they share one brain):

- **Doors are doors now.** When AUTO passes a door, it ducks
  through, plays the room behind it — gear chests, shards, coins,
  the room's own enemies and hazards — and comes back out to the
  course and carries on to the flag.
- **Tubes are routes.** An in-level warp tube pair is a shortcut
  AUTO will ride when it leaps it forward. It never rides the same
  pair in circles — a ride is remembered, and a goal that stops
  producing progress is blacklisted for the attempt, same spirit as
  the watchdog's zone bans. (The world-link tubes that jump between
  levels are the one thing it won't take: they leave the course
  entirely, and AUTO's job is the course in front of it.)
- **Gear is worth hunting.** Room chests, the sky-vault chests, and
  the chest a sub-boss drops when it falls are explicit goals now.
  AUTO climbs the vaults the player's way — stands over the spring
  pad, hops, drops onto it, and rides the bounce up the tower.
- **What it earns, it keeps — for that run only.** Gear AUTO picks
  up is equipped for the rest of the run: Spring Soles lift its
  jumps on every later attempt and level, the Heart Tank starts it
  a heart richer, the Coil pulls coins in. When the run ends, it's
  gone. **Your save is never touched** — not by a coin, not by a
  chest; the "AUTO saves nothing" rule stands exactly as before.
- **Bait is still bait.** Loot floating over a pit with nothing
  under it is never even selected — a prize has to stand somewhere
  provable before AUTO spends a second on it. And a boss fight
  still outranks everything: no detours while a boss is up, and the
  drop is collected after the kill, as spoils.

In the simulator the change is not subtle: the AUTO campaign that
used to wall at L4 now clears L1–L6 and reaches L7, carrying four
pieces of gear it hunted down on the way (the Soles from L2's room,
the Lantern from L3's vault, Brambleback's Magnet Coil, the Heart
Tank from L7's room). Your courses just got a much more determined
opponent.

## v2.3-beta13 — BUILDER PRECISION PACK (2026-12-08)

Jeff, mid-build: "Beside drag to move objects I need a pop-up menu
for items based on the type of object — shrink, grow, move pixel by
pixel, movement pad. I would like objects to snap together when
placed on top or together — have snap a toggle on and off, with the
fine movement pad able to open or close, so you can drag an object
roughly where you like it, then open the movement pad or turn on
snapping to have it snap to edges as you drag around." This build is
exactly that toolkit. Everything lives in the viewport, over the
level — the deck was already full.

- **Tap an object, get its menu.** A tap that selects (press, no
  drag) now opens a pop-up beside the object — never on top of it —
  with the actions that make sense for *that* object: **NUDGE**
  (opens the movement pad), **GROW / SHRINK** when the object has a
  size, **VARIANT**, **FLIP**, **ROOM** on doors, **DUPLICATE**,
  **COPY**, **DELETE**, and the **SNAP** toggle. Grow and shrink step
  one cell at a time and stay open for repeat taps. A marquee group
  gets the group menu: nudge, duplicate, copy, flip, delete — resize
  stays single-object only. Tap anywhere else and the menu goes away;
  change the selection and it closes.
- **Grow/shrink covers what has a size.** Platforms, movers, belts,
  ground runs, cracked floors, slopes, spikes, lava and gear gates
  step their width (the same sizes the deck's W−/W+ already used);
  stairs step their width too, and a climb wall grows by height.
  Fixed-size blocks and the point props (coins, pickups, enemies,
  doors…) don't offer it — they have no size to change.
- **The movement pad nudges by a hair.** Open it from the menu or
  the NUDGE PAD chip: a small D-pad parks in the bottom-left corner
  of the view and steps the selection exactly **1/16 of a cell** per
  tap — hold a direction and it keeps stepping. It moves objects,
  never the camera, and its steps are never snapped: fine means fine.
- **SNAP makes edges click together.** The SNAP chip (top-left of
  the view) shows the state at a glance, and it remembers your
  choice between visits. With SNAP on, dragging runs free and the
  edges do the aligning: within about a third of a cell, the dragged
  object clicks onto whole-cell grid lines or a neighbour's edges —
  side to side, stacked exactly on top, corners lined up — and the
  shared edge lights up in the zone colour while it's engaged.
  Groups snap by their whole outline. Items dragged out of the
  library snap too, so what you see hovering is what you place.
  Turn SNAP off and dragging is exactly the drag you already know.
- **The workflow is the one Jeff described:** drag a piece roughly
  where it belongs, flip SNAP on and slide it until it clicks, or
  open the pad and tap it the last few hairs into place.

## v2.3-beta12 — AUTO TAKES ON ANY COURSE (2026-12-08)

Jeff, on where this game is really headed: "The real goal of the game
is more about building levels and letting the auto play take on the
course made — so a user can fix the map if they make it impossible to
get through. Plus friends can take on the challenge." Beta11 made your
edits the level; this build points the AUTO at *any single course* —
yours, a friend's, or the one still open in front of you in the
builder — and lets it have a proper go. It's the same AUTO as the
campaign: same brain, same five attempts, same honesty. It just
doesn't need the whole campaign to test one course any more.

- **From the course's own launch card.** Tap a level you've made on
  the map and its card now stays up like a real launch panel: pick a
  hero on the card's cast row (unless the course's author already
  chose one in its settings — then that hero runs), and hit
  **RUN AUTO ▶**. AUTO takes the course on from the start flag.
- **From a friend's code.** Import a level by its MB1. code and the
  import now lands with three choices: **PLAY**, **RUN AUTO**, or
  **BUILD**. Send AUTO in first if you want to know whether your
  friend's course can be beaten at all before you spend your own
  lives on it.
- **From inside the builder — no saving first.** The deck has a new
  **AUTO ▶** button next to TEST and WATCH. It runs AUTO on the course
  exactly as it stands in the editor, *unsaved edits included* — that's
  the fix loop this game is about: edit, run AUTO, watch where it gets
  stuck, tap DONE, and you're back in the builder with your work
  untouched, ready to fix the spot and run it again. No save
  round-trip, ever.
- **The verdict — your scoreboard.** Every made course keeps an AUTO
  verdict: **AUTO: CLEARED IN 3** once AUTO has beaten it (the fewest
  attempts it ever needed), **AUTO: UNBEATEN** until then. You'll see
  it on the map under the course's name, in the level picker, on the
  launch card, and in the builder's settings. That's the challenge to
  hand a friend: *my course is AUTO-unbeaten — can you do better?*
- **Edit a course and its verdict resets.** The number belongs to the
  course AUTO actually ran. Change so much as one block and the old
  verdict no longer describes what's there, so it goes back to
  UNBEATEN until AUTO clears the new version. The builder's settings
  panel shows the verdict for the course as it stands *right now*, so
  you can watch it reset the moment you change something.
- **The results card tells the story.** Course name, the hero who ran
  it, attempts, deaths, time — and the verdict line, with
  **NEW BEST!** when AUTO just beat its own record. Five failed
  attempts and it stops with the campaign's own words: *this one needs
  a human* — or a fix in the builder. Touch mid-run and you get the
  same card with **CONTINUE**, resuming exactly where it stopped.
- **Your game is untouched.** A course run is a test, like TEST and
  WATCH: it can't earn coins, stars, gear or progress, and it never
  moves the campaign AUTO's own records (its furthest level and best
  run are the campaign's business alone). The only thing a course run
  ever writes down is the course's verdict.

## v2.3-beta11 — BUILDER EDITS ARE THE LEVEL (2026-12-08)

Jeff, from the builder: "I changed level 12 and saved, but it didn't
change the AUTO play level. The builder needs to actually change the
game level and not save separately — so a user can adjust a level,
then have AUTO play test it out." He was right, and here's the whole
story: a builder SAVE always wrote the level file, and ordinary play
always read it — but the AUTO campaign (and the attract/teaser
showcases) were built on a separate path that never loaded the file
at all, on an old rule that AUTO only ever plays the factory-seeded
courses. That rule is retired. **There is now one loader, and every
way into a level reads it the same way:** tap the level on the map,
DEMO, the attract rotation, the start-screen teaser, and the AUTO
campaign all play your saved version. Edit a level, save it, then run
AUTO from the start screen or the map (CONTINUE — LEVEL 12, say) and
AUTO plays *your* course, marker platform and all — that's the
workflow this build exists for.

The details, so nothing surprises you:

- **The header tells you.** A level with a saved edit is marked
  **· EDITED** in the builder's title bar, and its map node keeps the
  gold **B** badge it already had.
- **RESET means everywhere.** The reset confirm now spells it out —
  "YOUR EDIT IS DELETED — PLAY AND AUTO USE THE ORIGINAL AGAIN" —
  and that's exactly what it does: one delete, and every path is back
  on the original seeded course.
- **Your sky stays live.** The app-icon clouds were never really
  layout — they're your most-used apps, dealt fresh. A saved edit
  stores your designed course, and when the game builds it, the
  clouds are re-dealt from your phone's current apps, exactly like a
  seeded level. Install or remove apps and an edited level's sky
  keeps up; it never freezes the app list from the day you saved.
- **Bosses and hero gates still show up.** Those live in the level's
  design spec rather than in the saved objects, so an edited boss
  level (L12's Galehawk included) arms its current spec when it
  builds — your edit changes the course, not the fight's rules.
- **Your edits are yours.** They're stored with the rest of your
  game data, survive updates untouched, and if a saved file ever
  comes back unreadable the game quietly falls back to the original
  course instead of breaking the level. Standalone custom levels and
  level codes work exactly as before.

The AUTO brain itself didn't change — same eyes, same rules, same
five attempts. It just finally plays the level you actually made.

## v2.3-beta10 — THE BIGGER GAME (2026-12-08)

Jeff, in the builder at 1.5x zoom: "I feel this is a better size for
the game all together. The characters are so small with all the screen
space — increase the size of the game." Done: **the whole game now
plays at 1.5x.** Every hero, enemy, block, coin and flag is half again
as big on screen, and you see a smaller, closer slice of the course at
a time — the same view the builder's 1.5x zoom always gave.

Because a closer view can't show the whole height of a course at
once, the camera now follows you **up and down** as well as left and
right: it frames the ground when you're on it, climbs with you up the
towers, and settles back down as you drop — same smooth follow as the
sideways camera. Boss arenas still read whole: fights live at ground
level, where the camera's window already covers the arena's full
height. The painted level backdrops were reworked for the closer
view: each is drawn taller and slides with the vertical camera,
anchored so the painting's ground sits at the screen's foot when
you're on the ground — no edges, no swimming. The HUD and the
controller deck are unchanged (they were never part of the world).

This is a rendering change only: physics, jumps, enemies, AUTO and
the level designs are byte-for-byte the same game in cell space —
everything you could do before, you can do now, just bigger.

Also fixed, from the same builder visit: **zoomed-in builders can
scroll down again.** Zooming used to strand the bottom rows of a
level behind the deck with no way to reach them — the builder only
had a sideways camera. It has a vertical one now, clamped from the
zoomed world's real extents so the bottom row can always be brought
to the viewport's bottom edge (and the world can never be panned
off-screen). Drag on empty canvas to pan the view, or hold an object
or library item against the top/bottom edge to auto-scroll, same as
the sideways edge-scroll.

## v2.3-beta9 — THE BUILDER'S DECK PAINTS AGAIN (2026-12-08)

One fix, from Jeff's phone — a screenshot this time: open the level
builder and the whole bottom deck was **black**. No PAN buttons, no
minimap, no PLACE row, no SAVE, no library — yet the buttons still
answered taps, because they were never gone. They were being drawn
and then clipped away before they could reach the screen.

What happened, in plain terms: the builder draws the level first,
inside an invisible window that keeps the world from spilling into
the deck. When the world is done, that window is supposed to close
so the deck can paint below it. A drawing bug left the window open
for the rest of the frame — so everything the builder tried to draw
underneath it (the deck background, the teal seam line, every button,
the library tray, even popups) fell outside the window and never
appeared. The buttons' tap targets don't depend on drawing at all,
which is why the black deck still responded to touch.

The window now closes the moment the world pass ends, the way the
play screen has always done it — the full deck paints again: the
PAN buttons and minimap, the PLACE / MARQUEE / FILL row, SAVE and
EXIT, the + LIBRARY button, the library tray when it opens, and the
builder's popups. Nothing else changed: no gameplay, no layouts, no
level data — and beta8's library-in-rooms fix is untouched.

The guard this time is a new check in the editor's own test harness:
it walks every drawing routine in the game, replays its canvas
save/restore stack, and fails the build if a clip like this is ever
left open again — or if any screen-space chrome is drawn while a
world clip is still up. Run against the old build it fails on
exactly this bug; on this build it passes, alongside all ten
harnesses.

## v2.3-beta8 — THE BUILDER'S LIBRARY IS BACK (2026-12-08)

One fix, from Jeff's phone: inside a door room, the level builder
had **no library at all** — no button, no panel, no way to add a
single object to the room you were building. The room layout had
quietly switched the LIBRARY, TEST and WATCH buttons off (the room
row belonged to EXIT ROOM alone), and since the library tray is the
only way to put objects into a room, a room could be entered but
never really built.

Now the room row carries all four: **EXIT ROOM · + LIBRARY · TEST ·
WATCH**, side by side, with SAVE and EXIT where they always were.
The library you open inside a room edits that room's own objects —
pick a door, step in, and build the room properly. And the library
now **opens fresh every time you enter the builder**: first tab, no
leftover search text, scrolled back to the start, instead of
greeting you with whatever filter an earlier visit left behind.

The guard against it ever happening again is in the editor's own
test harness: it now walks every layout the builder deck can be in
— tray closed, with nothing selected, one object selected, many
selected, and room mode — and fails the build if any of them ever
leaves the library (or TEST/WATCH) without a real button again.

## v2.3-beta7 — AUTO VS GALEHAWK: THE OLD PLAYS WIN THE SKY (2026-12-08)

One change, from Jeff's phone: the auto player couldn't pass the
World 3-4 sub-boss. The diagnosis ran in the boss simulator first,
and it was humbling — the fault wasn't Galehawk, and it wasn't the
bait. AUTO's per-boss Galehawk plays (the careful fire positioning,
the perch shelters, the dive choreography added in beta5) were
converting almost nothing: on identical arrivals they killed him
**0 times in 16 fights**. The older, simpler generic boss plays —
stand past the mast on the side away from him so his dive crashes
or decks short, hop straight at the open core, kick whatever shell
is on the floor into him, guard the gusts and take the deck run on
the shell — killed him **10 times in 16**. A fancier beta7 draft
(bait posts, mast climbs, dive guards) measured worse than both
and was thrown away.

So beta7 routes Galehawk — and only Galehawk — back to those
legacy generic plays (`aiBossDriveGaleLegacy`). The boss himself,
his numbers, and the other four bosses' plays are untouched, and
AUTO's rules are unchanged (five attempts, then it stops; it still
saves nothing but its own records). In a 40-seed simulated sweep
of the full AUTO protocol at Level 12, the legacy plays kill
Galehawk in one attempt 24 times out of 40 and inside the five
attempts **40 times out of 40**. One honest note from the same
diagnosis: fireballs were left out of this fight on purpose — the
measured evidence says the shell-and-stomp game is what converts
on him; the fire rule itself (sub-bosses burn, King Gear immune)
is unchanged everywhere else.

## v2.3-beta6 — AUTO CHOOSES ITS START, RESUMES ITS RUNS, AND THE FLAG IS A GATE (2026-12-08)

Three changes, all from Jeff's couch sessions with the beta.

**AUTO starts where you tell it to.** AUTO now keeps a durable
record — the furthest level it has ever *entered*, its own statistic
that unlocks nothing and touches no player progress — and tapping
AUTO (start screen or map) opens a choice instead of launching:
**FROM START** for the classic Level 1 campaign, or **CONTINUE —
LEVEL X** to begin at the record with a fresh five attempts and play
on to Level 20. The 1x/2x speed is picked on the same panel (the
in-run chip still toggles it). The results card now reports
**FURTHEST: LEVEL X** — and calls out a NEW RECORD when a run sets
one. Before AUTO has ever passed Level 1, CONTINUE simply reads
LEVEL 1, dimmed: there is nothing to continue yet.

**A touched run is a paused run.** Touching the screen mid-campaign
used to end it: DONE or AGAIN, nothing else. The interruption card
now offers three ways out. **DONE** ends the run (the record keeps
whatever it earned). **AGAIN** restarts the way that run began —
from Level 1, or from the CONTINUE level it started at — with fresh
attempts. And **CONTINUE** resumes *this* run: the level behind the
card was only ever frozen, never rebuilt, so AUTO picks up mid-stride
with the same level, the same attempt count, the same speed, the
same boss — and the same 45-minute clock, which never reset. Only a
touch-interruption offers CONTINUE; a run that ended itself (a wall,
a clear, the time cap) has nothing left to resume, and its card says
so by omission.

**The flag is a gate now, not a doormat.** The old finish test was a
contact window: the hero's centre within 1.9 cells of the pole *and
his feet within 1.4 cells of the flag's base*. Jump the pole — feet
high at the crossing — and nothing fired; fall past it, same; and
once past the window there was no second chance, so a player toured
the tail of the level and AUTO ran to the world edge and stalled.
Completion is now a **crossing latch**: crossing the flag's vertical
plane — the swept path between last frame and this one, so no speed
can tunnel through it — at any height, in either direction, ends the
level, exactly once. Door teleports and respawns draw no swept line,
rooms beyond the flag still can't clear, and King Gear's flag stays
sealed while he lives (a hero standing past it the moment he falls
finishes on that frame). AUTO consumes the same latch — there is no
second trigger to disagree with it. The flag itself grew into the
role: a 13.5-cell pole, a glowing finial, a bigger banner waving in
the zone's accent colour, and a lit marker pulsing on the ground at
its base. You can see the goal from across the screen now — and you
cannot run past it.

## v2.3-beta5 — THE FIRST BOSS'S ROOF IS GONE, AND FIRE IS A SUB-BOSS WEAPON (2026-12-08)

Jeff fought Brambleback himself and found the stun broken: *"there
is a platform that covers the boss when he is stunned — move this
platform or get rid of it so the player can stomp on him."* He was
right. When Brambleback charges a wall and wilts, a perch platform
sat directly over his left-wall stun — a drop aimed at his crown
landed on the perch instead, and the stomp never connected. The
same roof covered Voltclaw's and the Forgemaster's wall stuns.

**The perches MOVED — they were not deleted.** They are the only
shelter from a boss charge (a shockwave is beaten by height, and the
perches are the height), so in Levels 4, 8 and 16 both wall-side
perches slid inward, far enough that NEITHER wall-stun footprint is
covered any more, close enough to still shelter a charge. The coin
arcs, the shard nooks and the shell staged on Voltclaw's perch moved
with them. Galehawk's crash stun already sat open between his
perches — Level 12 is untouched — and King Gear's arena was left
exactly as designed, at Jeff's word ("first boss").

**Boss arenas are now block-free, too.** Fixing the perches exposed
a second ceiling of the same kind: the generator's dice blocks hung
at head height over two arenas (the Forgemaster's pair sat over his
dive lane, and every jump off that floor died on its first frame).
Boss arenas are authored fight spaces, so the generator no longer
places dice blocks inside any of the five — the fight's jumps have
no ceiling. The course clearance rule from beta4 is unchanged
everywhere else.

**And fire is now a sub-boss weapon — by design, Jeff's call.**
*"I want sub bosses to be killed by fire balls."* A fireball burns
any of the four sub-bosses for 1 HP, at ANY time — no stun window,
no mechanics needed. That is the reward for the hard part: carrying
an Ember Bloom through a whole level without taking a single hit,
because one hit still spends the form and the fire together. King
Gear alone is immune — his fireballs bounce off harmlessly, and his
fight stays the full core-language exam. AUTO knows the new rule:
arrive at a sub-boss lit and it stands off and shoots as its primary
offence, falling back to the mechanics the moment fire is lost. The
in-game Help says all of this now, in the boss cards and the Ember
Bloom entry.

AUTO also got two quiet brain repairs the perch move shook loose:
it no longer presses B at a perch shell it cannot reach (that froze
it on Voltclaw's perch for a whole stun), and the Forgemaster fight
works again now that his arena has no ceiling. Measured in the
simulator: Brambleback's dedicated fight is a clean kill now (5
hits, 5 → 0 HP — beta4's best left him at 3), Voltclaw takes 2 hits
(6 → 4), the Forgemaster 3 (7 → 4), and the AUTO campaign still
walls at Level 4 on the full road — the campaign fights him with
reset HP per attempt, so the honest wall stands until AUTO learns
to survive the whole fight in one go.

## v2.3-beta4 — AUTO NEVER GETS STUCK IN 1-1 AGAIN (2026-12-08)

Jeff watched AUTO play the redesigned Level 1 and caught it frozen:
*"the auto play gets stuck 1-1 — from an invisible block, or he gets
stuck trying to get the first star."* He was right on both counts,
and it was one bug wearing two masks. The level generator has always
scattered Nexus blocks (the bump-for-a-coin kind) at head height —
but where they land was pure dice. On the new Level 1 the dice put
one **inside the first staircase, at exactly the first Star Spark's
height**. Every jump at that staircase — the climb, and the detour
up to the star — began with the hero's head inside the block's bump
zone and got knocked straight back down. The loot brain kept
re-trying the star forever (its 6-second patience restarted the
moment it gave up), the constant little hops kept the "is it stuck?"
clock reset, and the run simply never ended. The block wasn't drawn
wrong — it was hiding inside the staircase, so all Jeff could see
was a hero bouncing off thin air.

The sweep said Level 1 wasn't special: replaying the generator's
dice across all 20 levels found **75 blocks** parked in jump-killing
spots — embedded in climb platforms, hanging over spring pads (the
bounce rises into the block and falls back onto the pad, forever),
or over the hop-off point of a solid staircase. All three classes
are fixed, in depth:

- **The generator thinks before it places.** A block now has to be
  *clear*: not overlapping a same-height platform, not over a
  spring's launch column, not over a solid stack's hop zone.
  Blocked spots re-roll, then scan, then the segment simply goes
  without a block. The sweep now finds **zero** traps in 20 levels.
  (Old saved layouts still retire exactly as before — the old dice
  are kept behind a flag for the migration checks.)
- **AUTO can finally see blocks.** Its scan now reads the block
  layer: when a block covers the jump it is about to make, it shifts
  its takeoff past the block and rises through the (one-way) step
  from beneath — or, if the step doesn't reach past the block, it
  blacklists that step for the attempt and walks on. Same for loot
  detours: a covered ledge is abandoned and blacklisted, never
  re-tried. It also no longer bump-hops a block whose fall lands on
  a spring, and the hop-up-a-stack reflex now works even when it's
  already pressed against the stack (a bump hop used to be able to
  park it there, pushing on the wall forever).
- **A watchdog guarantees it.** AUTO tracks real progress — ground
  covered, height gained, loot banked. Six seconds with none of
  those and it escapes: backs out of the spot, blacklists the area,
  and plays on. Waiting only counts as "not stuck" while the thing
  it's waiting for is verifiably moving (a patrol, a ferry, a vent's
  cycle). Get stuck twice in the same area and it drops the fancy
  play there, takes the low road — and if even that fails, the
  attempt ends honestly under the same old 8-second rule instead of
  looping until the 45-minute cap. All the AUTO rules are unchanged:
  5 attempts, stop — never skip — and it still saves nothing but its
  best-level stat.

Proven off-device before shipping: the stall reproduces exactly on
the old brain + old dice (60 seconds frozen at the staircase, star
untouched); the new brain clears that same old world, and clears
the new world *with* the star collected and no escape needed. The
simulated campaign — including a run under phone-like frame jitter
(45/30 fps stretches, hitches) — walks the same road as before:
Levels 1–3 down, Brambleback still the wall at Level 4. HELP >
HOW AUTO PLAYS gained one honest sentence about giving up on a
spot. Nothing else changed: no physics, no level layouts (beyond
where the dice may park blocks), no art.

## v2.3-beta3 — A BACKGROUND PER LEVEL: EVERY ZONE IS A JOURNEY (2026-12-08)

Until now each zone wore one backdrop for all four of its levels.
Now **every level has its own painted background**, and a zone's
four pictures tell one trip — you don't just finish levels, you
travel somewhere:

- **Pixel Plains** — dawn meadows at the journey's start, midday
  hills with ancient block ruins, golden late-day fields under long
  shadows, then dusk at the plains' edge, where a dark cavern mouth
  waits in the hills ahead.
- **Circuit Caverns** — the entrance, with daylight still falling
  in shafts from above; deeper dark lit by glowing circuit veins;
  the deep dark, where huge machinery sleeps; and the deepest
  chamber, with one bright opening high overhead.
- **Sky Circuit** — the lower sky above a sea of clouds, floating
  isles and copper towers, the bright storm heights, and finally
  the summit, looking down at the gearworks rooftops far below.
- **Gearworks Depths** — factory gates and smokestacks, vast gear
  halls, the molten furnace depths, and the great foundry, where
  castle spires show through a colossal opening.
- **Star Nexus Castle** — the starlit approach, the outer walls and
  courtyard, grand terraces and stair halls, and the throne heights
  under a cosmic nexus sky.

The backdrops wrap seamlessly as they scroll, exactly like the zone
art before them, and the time-of-day light still washes over them.
Under the hood: each level's picture loads when you enter the level
and is released when you leave (only one is ever in memory), and if
a picture can't load — or your phone is in reduced-art mode — the
zone's classic backdrop quietly stands in. The level builder still
shows the zone backdrop while you build. Nothing else changed: no
gameplay, physics or AUTO changes in this build.

## v2.3-beta2 — THE VERTICAL REDESIGN: ALL 20 LEVELS RE-IMAGINED FOR THE SKY (2026-12-08)

beta1 gave you the jump. beta2 gives it somewhere to go. **Every one
of the 20 courses has been rebuilt from the floor up** — literally:
the floor is mostly gone. Continuous ground shrank from ~86% of a
level to ~77% (and to two-thirds in Sky Circuit), and what replaced
it is the course itself: block staircases, platform chains,
springboard towers, conveyor climbs, elevator movers and ferries,
all stacked through the full height of the portrait screen. Every
level now climbs at least twice, and every level has a **high route
and a low route** — the low road is safer and poorer; the coins, the
power-ups and the Ember Bloom live up high (the bloom rides at height
on most levels now).

**By zone:**
- **Pixel Plains** — rolling stair-hills and spring towers. Level 1
  teaches the new grammar in its first screens: chain hop, block
  staircase, springboard, ferry.
- **Circuit Caverns** — platform chains over dark pits and vent
  towers you climb like scaffolding; an elevator mover does the
  heavy lifting mid-level.
- **Sky Circuit** — mostly airborne. Ferries, elevators and a sky
  route over thin ground; Level 10 is two-thirds sky.
- **Gearworks Depths** — scaffolds, conveyor traverses, springboard
  pairs, and Gearbeard's pound-through descents.
- **Star Nexus Castle** — grand staircases and rooftop runs: Level
  19 opens with a staircase that climbs the whole first screen.

**The heroes' lessons got taller, not different.** The five hero
gates keep their proven dimensions — Leo's 26-wide hover chasm,
Nova's 15-high climb shaft (now with a real shaft course around it),
Gearbeard's cracked deck, Vex's 19-wide dash chasm, Nando's ledge at
10.5 high — re-proven in the new layouts by the beatability gate.
Boss arenas are untouched fights; only the roads to them changed.
Door rooms, cloud vaults, Star Shards and warp tubes all survived
the rebuild (several vaults and tubes moved to match their new
courses — the hints know where). **Your progress is safe:** stars,
shards, gear and unlocks live outside the level files, and a beta1
builder save of an unedited level quietly retires so the new course
takes over; anything you actually edited is never touched.

AUTO learned to climb, too: it takes platform staircases, uses
springboards properly, and walks off high platforms with a pilot's
care. It still clears the first three levels and still meets its
honest wall at Brambleback. All 20 in-game level hints were rewritten
for the new courses — if a hint ever described flat ground, it
doesn't anymore.

## v2.3-beta1 — VERTICAL MECHANICS: HIGHER JUMP, SIZE FORMS, EMBER BLOOM, RAINBOW STAR, 8-WAY PAD (2026-12-08)

Jeff's direction: the portrait screen has a whole sky the game never
used — "right now it's a basic run straight, jump a little game."
This build changes the MECHANICS so courses can go up; the full
20-level vertical redesign is the next build and is designed against
these final numbers.

**The jump.** Jump power is raised (velocity −27 → −30, gravity
unchanged): a running jump now rises **8.33 cells** (was 6.75) and
carries **~16.5 cells** (was ~14.8). The double jump, wall jump and
Spring Soles all scale with it, so every hero keeps their edge —
Nando's double jump still reaches highest (~13.7), Leo's hover still
goes farthest, Nova is still fastest, Vex's dash still flies level.
Every hero gate was re-proven against the new numbers; two gates
needed minimal, flagged repairs (below).

**Size forms.** Heroes now have SMALL and BIG forms with a clear
size difference (BIG is the familiar full-size hero; SMALL is about
two-thirds, hitbox to match). A run starts SMALL. A **Power Berry**
grows you to BIG. Getting hurt while BIG just shrinks you back to
SMALL — no heart lost. Hurt while SMALL costs a heart, as always.
Death resets you to SMALL; your form otherwise carries across levels
within a run.

**Ember Bloom (new power-up).** One blooms in every level now.
Collecting it makes you BIG *and* fire-powered (from SMALL it does
both at once). While fire-powered, **B fires fireballs** — at most
two alive, arcing and bouncing along the ground, burning every
ordinary enemy they touch, spiky ones included. Fireballs bounce
harmlessly off bosses. Getting hurt ends the fire (with the shrink).
Your dive stays on D-pad DOWN in the air while fire-powered, and
Gearbeard's ground pound is unchanged. A small flame mark by the
hearts shows the fire is lit.

**Rainbow star.** While a Star Spark burns, the hero's own colours
now cycle through the rainbow (a hue-rotate shimmer over the sprite)
with sparkles streaming off him the whole time — and it all switches
off cleanly the moment the star ends.

**8-way D-pad.** The deck's D-pad is a true 8-way: the diagonals are
their own touch sectors, so UP+RIGHT or UP+LEFT is a running jump in
one touch, and DOWN pairs with the diagonals the same way. A pure UP
tap still offers doors, chests and tubes first, exactly as the old ▲
did. The pad face now draws diagonal pips so the 8 ways read at a
glance. A and B work exactly as before (with fire, B shoots — Vex
keeps his air-dash on B while flying).

**Gate repairs (flagged, minimal).** Two hero gates were honestly
broken by the bigger jump and got the smallest fix that restores
them: Level 12's cracked panel narrows (16 → 14 across its 32-wide
pit, lower deck matched) so the open span (18) again beats every
jump and the pound route is required; Level 17's pit widens
(23 → 25) and its ledge rises (9 → 10.5) so only Nando's double jump
still reaches it — a Spring-Soles jump now gets close, which is why
the ledge had to move. The other three gates (hover, climb, dash)
were re-proven untouched.

**AUTO, honestly.** The AUTO brain was re-tuned for the new physics
where the taller arcs changed its plays (Voltclaw's backfire is now
pressed by shell — the old floor dive lands on the perch that shields
him; short boss windows get a cut dive; spring bounces no longer get
their run braked by a spent landing target; two-high stair stacks get
a full hop). In simulation the campaign still stops at Level 4's
boss — but Brambleback now *dies* in some run contexts (best 0–2 HP
left across contexts, where beta5 never got him below 2). All ten
verification harnesses pass, including new fixtures for the forms,
the bloom, the fireballs, the rainbow star and the pad sectors.

## v2.2-beta5 — AUTO FIGHTS BOSSES + COLLECTS (2026-12-08)

Jeff's phone report, watching beta4's AUTO live: "He can't get
through first boss" — AUTO reached Brambleback and burned its five
attempts — "the auto needs to know the boss mechanics to fight
them", and AUTO ignored every coin and power-up on the way. This
build teaches the brain the fights and lets it gather. The bosses
did not get easier: physics, enemy behaviour, level data, BOSS_CFG
and boss behaviour are untouched, and AUTO's rules are unchanged
(5 attempts then STOP — never skip — 45-minute cap, 1x/2x, touch
stops, saves nothing but its best-level stat, ungeared, no
doors/tubes/chests; loot it gathers is in-run only — the coin
snapshot/restore rules are exactly as before). Version-name
**2.2-beta5**, version-code **34**.

**The boss brain.** `aiBossDrive` is rewritten as a per-boss
fighter driven by the boss's actual state machine, living by the
engine's own damage language: GOLD (a closed core) takes shells
only, FLARED (st 3 / st 6 / the Core Slam hang) takes shells +
stomps, DARK (st 7 / st 8) takes nothing. When no window is open
the job is survival + positioning; when one opens, it commits.
The old driver jump-spammed on the arena perch over a stunned
Brambleback — the perch surface sits *above* the boss's contact
band, so it could never stomp, landed zero hits, and wiped. The
new brain is footing-aware: above the band it walks off the edge
and DROPS onto the core; on the arena steps it walks off and
drops the last step; from the floor it takes the LONG DIVE (a
floor jump only stomps if the x-overlap begins on the fall —
jump from ~10–12.5 cells out; the old tight arc's rise entered
the span first and was scored a side-contact hit). Between
windows it camps the HOME PERCH — the ledge over the boss's
band, where charges, vines, flares and walk contact all play
out below — and since the boss always charges *toward* the hero,
his stun lands at the wall under the perch, in drop range.
Post-hit, it clears out away from the nearest wall, over the
boss's body (steering at the gate stack gets the bounce ejected
out of the arena by the wall's push-out — a real engine quirk,
found in simulation). Arena company is handled: the walker
patrolling the Brambleback/Voltclaw right perch is stomped from
its own level or steered around mid-fall, and loose sliding
shells are hopped, never lingered beside.

- **Brambleback (L4).** Camps the perch, never ends a tick on a
  live vine crack, lets the charge die on the wall, and drops on
  the wilt/stun — the only window a stomp counts.
- **Voltclaw (L8).** Fetches a perch shell and HOLDS it: when the
  OVERCHARGE comes, the shell goes in and the backfire stun is
  pressed with a second shell. Shards are dodged by their
  predicted landing; discharge waves are jumped; the walk is
  chipped by thrown shells.
- **Galehawk (L12).** Predicts the dive's mast crossing from its
  descent rate (yOff + 1.25 per cell of travel): a crash course
  means holding the far side of the mast as bait; anything else
  means running *under* him while he's still high. The TAUNT is
  GOLD — shells only, never a stomp. Gearbeard anchors the gusts
  with his guard; the rest lean in.
- **Forgemaster (L16).** Fights the flare cycle: while the gauge
  warns or the flare burns, he is on a brass grate or a perch —
  nowhere else — and attacks in the cool window. (Leo is
  flare-immune and exempt, as ever.)
- **King Gear (L20).** The full core language: GOLD by shell
  only (arena shells, incl. a carried perch shell thrown at his
  walk), FLARED by shell or stomp — from P2 a floor shell close
  by is preferred to a stomp — DARK never attacked, the Double
  Charge answered with the perch or the wall pocket (his floor
  pockets are sealed by the staircases), Gear Toss arcs dodged
  by their landing point, OFF the floor / on a perch for the
  Core Slam, and the EXPOSED core attacked before it closes.

**Collecting.** AUTO now gathers as it goes, survival first,
greed second — the layer only runs when nothing else claimed
the tick. Coin lines and arcs on the route are taken by walking
them. Loot on a ledge earns a detour only if the ledge passes
the safety proof (`aiDetourSafe`: static, within a full jump's
rise, solid ground under its middle *and* past its far edge for
the drop back, nothing patrolling it, no spikes on it, no saw
sweeping it); a power-up justifies the trip first — a Heart
Capsule at low hearts searches twice as far — then a coin
cluster (2+ coins riding one ledge). Nexus blocks on the route
are bumped with a short hop from beneath, as a player does.
Anything guarded, or hanging over a pit AUTO can't cross, is
left: no coin justifies a death. (One correction to the beta5
brief: in this game power-ups are floating pickups, not block
contents — blocks pay a coin. AUTO collects both, each the way
the game actually offers it.)

**Proof.** `ai_sim.py` now ports the boss engine itself (all
five state machines, faithfully, like the physics port), and
`verify_ai.py` runs full fights on the real seeded levels plus
scripted fixtures for the rare mechanics (King Gear's GOLD
shell rule, Core Slam → EXPOSED, Voltclaw's backfire) and the
collecting fixtures. Honest simulated results, one AUTO attempt
each: Brambleback 5→2 HP (3 hits, vine hits 0), Voltclaw 6→3–4
(shell in his walk, backfire pressed), Galehawk 6→3 (mast
crashes baited), Forgemaster 7→5 (flare burns taken 0), King
Gear 9→8. The beta4 driver scored **zero** hits on Brambleback
and died in 31s. Simulated campaign under AUTO's exact rules
with fights modelled: L1–L3 cleared deathless (100 coins + 29
power-ups collected on the way), wall at L4 — Brambleback keeps
2 HP. Two honest caveats: boss HP resets every attempt, so a
kill needs the whole fight inside one attempt's hearts; and the
sim is deterministic while a phone run re-rolls on frame timing
— expect attempts on the phone to vary around the sim's line,
some better, some worse. This is simulation, not a phone
promise: the tap-through below is the real test.

## v2.2-beta4 — SMARTER AUTO PLAY (2026-12-07)

Jeff's report: AUTO "don't make it through just running out right —
needs to play the levels." He was right: the old brain mostly ran
right and died — it walked into enemies (17 enemy deaths in 7
attempts, walled at Level 3 in simulation) and fell in pits. This
build rewrites the BRAIN. The game did not get easier: physics,
enemy behaviour, level data and the boss fights are untouched, and
AUTO's rules are unchanged (5 attempts then STOP — never skip —
45-minute cap, saves nothing but its best-level stat, ungeared, no
doors/chests/warps). Version-name **2.2-beta4**, version-code **33**.

**How it plays now.** The driver scans the level ahead — floor
gaps, enemies, vents, saws, springs, ferries — and plays what it
sees:

- **Enemies: never walked into.** Every approach jump is full and
  held, so the rise clears the enemy's top and the fall lands ON it
  (a stomp) or PAST it. Untouchable enemies — Spiky, a paused
  Gear-Bot, a dashing Charger — are leapt only when the landing
  beyond is proven clear (a patrol at a pit edge fails that proof),
  and otherwise waited out at a safe distance. Point-blank, it backs
  up a step to reopen the jump window. A shell at hand gets picked
  up and thrown down the corridor.
- **Pits: jumped at the edge, ridden across, or honestly refused.**
  Short pits are jumped at the last safe cell. Pits too wide to fly
  use the level's own answer: Leo hovers, Vex air-dashes, Nando
  double-jumps, Nova climbs the far wall — over any pit, not just
  at the marked gates. Spring pads are hopped onto so the arc
  *descends* onto them; ferries are waited for, boarded when their
  deck covers the drop, ridden, and jumped off at the far side. A
  pit with no honest answer stops him at the edge — he never walks
  off. Gearbeard's pound gate is played properly: pound onto the
  lower deck (never straight onto the spring — the pound latch
  would slam the bounce back down), brake to a stop, then hop onto
  the pad.
- **Hazards are timed.** Vents are crossed on their off-beat (Leo
  still ignores them), saws are jumped or waited out, spike strips
  are hopped when the far side is clear.
- **Waiting is free.** Patrol waits, vent waits and ferry waits are
  deliberate — they never read as a stall, so patience can't burn
  an attempt. A real stall gets real recovery first: hop to
  re-scan, back up for a run-up, then charge.
- **Coins stay on-path only.** AUTO finishes levels; it does not
  detour into danger for coins.

**Proof.** `hidden_files/ai_sim.py` is a faithful physics port of
both brains; `verify_ai.py` now runs six scenario fixtures (plain
pit crossed · wide pit by hover, with a no-suicide hold for a hero
without the answer · wide pit by ferry · enemy stomped or cleanly
leapt · untouchable enemy waited out · vent timed · guarded pit
waited out then run up) plus a full simulated campaign under
AUTO's exact rules. Simulation result — OLD brain: 2/20 courses,
17 deaths, walled at Level 3. NEW brain: **20/20 courses reached**
(15 flags + all 5 boss courses traversed to their arena gates;
the boss fights themselves run the same unchanged boss driver as
before), 20 attempts, 3 deaths total (1 pit, 2 enemy). The teaser
/ demo attract mode shares the brain and inherits the improvement;
the phase-aware King Gear teaser play is untouched. Honest limit:
this is simulation — the port is line-for-line, but only a phone
run proves the campaign end to end.

## v2.2-beta3 — WHEEL ICONS 2×, AND THE APP ORDER TELLS THE TRUTH (2026-12-07)

Two phone reports from Jeff, one build. Version-name
**2.2-beta3**, version-code **32**.

**The wheel icons are twice as big.** The big centre wheel (v1.5)
had the ring right and the icons wrong — they now draw at 3.8 cells
against the old 1.9. On a crowded wheel a fit rule steps them down
only as far as the ring's spacing forces (the tile is 1.24× the icon;
adjacent centres sit a chord apart), and never below the old 1.9 —
past roughly 44 apps the floor wins and tiles may touch, but no
level in the game holds that many. Tap targets grew with the tiles,
capped at half the centre spacing so neighbours never overlap, and
name labels stay wherever the fit leaves room for them (they drop
only on truly crowded wheels). Ring, disc, centre text, and the
open/close rules are untouched.

**The levels really do run most-used → least-used now — and say so
when they can't.** The v0.98 ordering code was correct but it failed
*silently and stickily*, in two ways. First, nothing ever asked for
Usage Access: the onboarding never mentions it, and the only sign
was a value string on the Settings APP ORDER row — no grant, no
stats, plain A–Z forever, no reason given. The row now reads
**NEEDS USAGE ACCESS** in warning red when the grant is missing,
and its tap goes straight to the system's Usage Access screen;
grant it, come back, and the order fixes itself on the next level
(the stats refresh on resume, the distribution is computed live).
Second, a real bug: seeded-level retirement judged a builder-saved
copy by *every* object including its app clouds — a snapshot of the
distribution at save time. Once the order moved (a grant, an
install, anything), that copy could never match again, and its
frozen alphabetical clouds ruled the level for good. App clouds are
not layout: equivalence now compares authored objects only, so a
stale copy retires and the live distribution takes over. (A genuine
custom differs in authored objects and is still never touched.)
The ordering itself is also a strict total order now — package name
breaks the last tie — so equal-usage apps can't reshuffle between
sessions. The APP ORDER tap toast no longer claims "LEVELS REBUILT";
it says what happened: APPS ORDERED BY USAGE.

## v2.2-beta2 — TIME-OF-DAY TINT FIX (2026-12-07)

Jeff's 17:43 phone report: *"a weird yellowish tint throughout
everything."* He was right. The time-of-day blend laid two flat
translucent bands over the whole background — at dusk the lower band
was a saturated orange at nearly half strength — and because the zone
art is a full painted scene, the whole world read yellow. Version-name
**2.2-beta2**, version-code **31**.

Time-of-day is sky light now, not a colour filter. The blend is a
vertical gradient: strongest at the top of the sky, fading to nothing
at the ground line, so the ground, the bricks, your hero and the
enemies keep their true colours while the sky still turns golden at
dusk and soft at dawn (both also run gentler than before — about half
the old strength, less yellow in the mix). Night keeps its old depth
up top and fades the same way. The sun and moon are unchanged, and
TIME WORLD off still means no tint at all.

## v2.2-beta1 — BETA CLEANUP: the CODE_REVIEW fixes, dressed for friends (2026-12-07)

The full-codebase review (`CODE_REVIEW.md`) graded the game for a new
audience — friends on unknown phones — and this build works its list.
Version-name **2.2-beta1**, version-code **30**. A tenth harness,
`hidden_files/verify_beta.py`, asserts every item below; all ten
harnesses pass.

**The six MUSTs:**

1. **The screen can sleep again.** `MainActivity` no longer sets
   `FLAG_KEEP_SCREEN_ON` unconditionally. `GameView.syncKeepScreenOn()`
   recomputes the answer every frame from live state — awake ONLY
   during active level play and AUTO (never with pause, a menu, the
   intro card, the clear panel, or the AUTO results card up) — and
   touches the window flag only when the answer changes. As a HOME
   app, the phone now times out normally on the start screen and map.
2. **Deferred init cannot die silently.** `decode()` catches
   `Throwable` (an `OutOfMemoryError` is an `Error` — the old
   `Exception` catch let it kill the `snb-init` thread and leave the
   game half-initialised forever). The thread body is fully guarded and
   the swap-in post sits *after* the guard, so it is always reached;
   if the app query died, `applyDeferredInit` falls back to the
   synchronous `loadApps()`. Any missing art sets the degraded state:
   a crash-record entry (count + class name; deliberately *not*
   `crash_last_ms`, so it can't arm the Safe-Mode boot) and an honest
   line — `ART: FULL` vs `ART: REDUCED — LOW MEMORY` — in the Settings
   footer and in HELP → ABOUT → THIS BUILD.
3. **Level-code import is capped.** Gzip inflation is a bounded read:
   past 2 MB (real codes are ~8 KB) the import fails with the existing
   "THE CODE IS DAMAGED" message and changes nothing. The parser
   clamps behind it are untouched.
4. **Friends can leave.** HELP → GAME SYSTEMS gains **LEAVING MATA
   BROS** (Settings → Apps → Default apps → Home app; uninstalling is
   clean; you never need to uninstall to switch back), and onboarding
   card 1 gains a line pointing at it.
5. **The signing key is pinned.** The debug keystore is backed up to
   `keys/debug.keystore` (see `keys/README-keys.md`), and `build.sh`
   now **fails loudly** if the keystore is missing instead of silently
   generating a new one — a new key would force every tester to
   uninstall and lose all progress. (`SNB_ALLOW_KEYGEN=1` restores the
   old behaviour for CI only.) This build's certificate SHA-256 is
   verified identical to v2.1's at ship time.
6. **The notification disclosure is written down.** HELP → GAME
   SYSTEMS and onboarding card 2 both say it plainly: notification
   text shows only in the game's own MAIL panel, on-device; the latest
   15 live in memory; only per-app counts are kept; nothing is sent
   anywhere. (The code was already clean — this is the telling.)

**The cheap SHOULDs:** dead `lerpCol` deleted; the unused
`com.android.vending` manifest query removed; the stale v0.1-era
"Not yet" line in this README corrected; `verify_boot` /
`verify_beatability` / `verify_help` now resolve the project root from
the script location and run from any cwd; the editor draft writers got
a `volatile` flag and distinct tmp filenames (`.draft.now.tmp` /
`.draft.bg.tmp`) so two live writers can't interleave one file;
`queryApps()` moved off the main thread in `refreshApps` (background
query + posted swap, same throttle/in-flight semantics, synchronous
fallback); `Snd.zone()` synchronized so the music-gen thread and
`playMusic` can't double-render a loop. **Not done, deliberately:**
the bitmap memory diet (SHOULD-1) — noted for the beta notes, not
this build.

**Beta dressing:** a gold **★ FRIENDS & FAMILY BETA ★** tag under the
start-screen title; HELP → ABOUT gains a THIS BUILD block (version +
art state); the Settings footer shows `MATA BROS 2.2-beta1 • ART: …`
on every visit. **`BETA_TESTER_GUIDE.md`** at the project root covers
installing (Chrome download, unknown-apps grant, the Play Protect
note), setting HOME and undoing it, the three permissions and what
each is for, what to test, the honest known-issues list, how to
report, and the mid-run force-kill behaviour pre-answered as
by-design.

**Untouched, per the review's MUST-NOT-TOUCH list:** `BOSS_CFG` and
every boss state machine, the physics constants, the gear invariants,
the v1.7 cold-boot block, AUTO's integrity latches, the
`parseCustomRoot` clamps, Safe Mode's entry paths, and the migration
machinery.
