# Super Nexus Brothers

A fully playable 16-bit-style pixel-art platformer world that is also a real
Android **HOME launcher**. Your phone becomes a living game level: your actual
installed apps stand on platforms as collectible icons, gear-turtles patrol the
level and react to you, and an original Nexus explorer hero walks and jumps
around the world at your command.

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

## Controls

- **Tap an app icon** — launches that real app (+1 coin).
- **Tap the ground** — the explorer walks there (dust puffs); nearby turtles startle and dash.
- **Swipe up / double-tap** — jump. Jump under a Nexus block (or tap it) to bump it for coins.
- **Tap a gear-turtle** — it pops into its shell ("HEY!"), tap the shell and it spins away; after ~3s it pops back out.
- **Swipe down on a turtle** — stomp: shell + shell-slide.
- **Tap the star flag / walk to it** — level clear.
- **MAP button** (in level) — back to the world map. **APPS button / ALL APPS** — full app grid overlay.
- **Back** — closes the app grid, or returns from a level to the map.

## HUD (all real data)

- **WORLD z-l** and level name
- **SCORE** = your real battery %
- **COINS** = collected coins, persisted across sessions
- **TIME** = your real clock
- Hearts = lives (decorative in v0.1)

## The cast (meet them on the loading screen)

- **Pax** — the Nexus Explorer. Curious, brave, first to tap a mystery block.
- **Bolt** — a cheerful little robot sidekick. Beeps when treasure is near. It is always near.
- **Captain Nova** — star-captain cat. Naps between galaxies; lands on her feet in all of them.
- **Gearbeard** — the oldest gear-turtle in the Depths. Grumpy, wise, and undefeated at shell chess.
- **Vex** — Pax's rival. Fast, smug, and somehow always ahead — until the flag.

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

## v0.1 scope vs roadmap

In v0.1: load screen, world map + progression, full level engine, reactive
turtles, hero walk/jump, real app icons + app grid, SET AS HOME, HUD.
Not yet: sound/music (visual only for now), long-press icon edit mode
(swap/remove apps on platforms), per-level unique hand-built layouts,
widget hosting, hero power-ups, boss levels for x-4 stages.

## Build

```bash
source ~/android-dev/env.sh
./build.sh   # produces build/supernexus.apk (debug-signed)
```
