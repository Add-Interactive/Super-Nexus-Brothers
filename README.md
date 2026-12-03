# Super Nexus Brothers

A fully playable 16-bit-style pixel-art platformer world that is also a real
Android **HOME launcher**. Your phone becomes a living game level: your actual
installed apps stand on platforms as collectible icons, gear-turtles patrol the
level and react to you, and an original Nexus explorer hero walks and jumps
around the world at your command.

> **IP note:** Every sprite, name, and piece of art in this project is original
> and drawn in code at runtime. It is a generic homage to 16-bit platformers —
> no Nintendo/Mario assets, sprites, music, characters, or names are used.

- Package: `com.addinteractive.supernexus`
- Portrait-locked, single Canvas view, pure framework Java (no assets, no engine)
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
