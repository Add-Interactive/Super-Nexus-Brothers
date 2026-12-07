# Mata Bros — Friends & Family Beta: Tester Guide

**Build: 2.2-beta1** — *By Add Interactive Studio — created by Jeffrey Hunt — for the boys.*

Thank you for testing! Mata Bros is a 16-bit platformer that is also a real
Android home screen: your apps live inside the levels, and the game and the
launcher are the same world. This guide gets you installed, explains every
permission before it asks, lists what we'd love you to poke at, and tells you
how to report what you find.

---

## 1. Installing

The beta is a direct APK download (it is not on the Play Store yet):

1. On your phone, open the download link **in Chrome** and download
   `supernexus.apk`.
2. Tap the downloaded file. Android will ask you to allow Chrome to
   **install unknown apps** — allow it for this install.
3. Play Protect may say the app "hasn't been scanned" or ask you to confirm.
   That's normal for a sideloaded beta signed with a development key: choose
   **Install anyway**. (Nothing is wrong — Google just hasn't seen this app
   before, because it isn't in the Store yet.)
4. Open **Mata Bros**. The first screen is the loading screen — tap **START**.
   A short 3-card intro follows; every card is skippable.

**Updating later:** install the new APK the same way, right over the old one.
Your progress carries over. One heads-up: **every update opens on the loading
screen and waits for your START tap.** That's by design — only your
"where was I standing" snapshot is reset, never your levels, stars, coins,
gear or custom builds.

## 2. Making it your home screen (optional!)

Card 1 of the intro offers **SET AS HOME**. You can also do it later from the
map's SET AS HOME button, or in Android's Settings.

**You do not have to do this to test.** The game plays fully as a normal app
from your app drawer — that's the low-commitment path, and it's a perfectly
good way to beta test.

### How to switch back (any time, nothing breaks)

1. Open the phone's **Settings → Apps → Default apps → Home app**.
2. Pick your old launcher.

That's it. Your game progress stays saved for when you come back. Uninstalling
is also clean (Android removes the game and its data, nothing else), but you
never need to uninstall just to get your old home screen back. The same
instructions live in the game: **HELP → GAME SYSTEMS → LEAVING MATA BROS**.

## 3. The permissions — what each is FOR

Nothing is forced. Every permission is asked for in context, the game runs
fine without each one, and it degrades honestly (it tells you what's off).

- **Notifications** (system notification access, card 2 of the intro or
  Settings → NOTIFICATIONS). *Why:* so unread badges can appear on your app
  clouds and dock, and the MAIL signpost can show your latest notifications.
  **The disclosure, plainly:** to do that, the game can read the text of your
  notifications. It shows that text **only inside the game's own MAIL panel,
  on your phone**. The latest 15 are kept in memory only; the only thing
  stored is a *count* per app. **Nothing about your notifications is ever
  sent anywhere** — the game has no account, no analytics, and no server.
- **Calendar** (asked when you tap the calendar signpost on the map).
  *Why:* to show your next event on the signpost. Without it, the signpost
  just says tap-to-enable.
- **Usage access** (Settings → APP ORDER). *Why:* to order your apps by how
  much you actually use them (your most-used apps land in Level 1). Without
  it, apps are ordered A–Z and the game says so. Stats never leave the device.

(Weather uses the internet for one thing only: the forecast for a city **you
type in** — Settings → WEATHER CITY. There's no location permission and no
GPS, ever.)

## 4. What to test

Play it your way first — then, if you want to be extra helpful:

- **Live in it for a day** as your home screen (or don't — see §2) and note
  anything that feels off as a *launcher*: finding apps, the dock, badges.
- **Run AUTO** (start screen or map): the game plays the whole 20-level
  campaign itself. Try it at 2× speed and **tell us where it stops** — see
  Known Issues.
- **Hunt a little:** find a door (stand in front, press ▲), earn the Spring
  Soles in Level 2, chase a Star Shard's glint into the clouds.
- **Fight a boss:** Brambleback at the end of Level 4 is the first.
- **Build something:** the red BUILD button opens the level editor. Try
  VERIFY on your level — and try sharing it with the MB1. level code.
- **Check your Settings footer:** it shows the version and `ART: FULL`. If
  yours says `ART: REDUCED — LOW MEMORY`, we especially want to hear about
  it (and what phone you have).

## 5. Known issues (honest list)

- **AUTO has never finished all 20 levels on a real phone.** It's proven
  possible on paper, but no end-to-end run exists yet. If it stops, the
  results card says which level beat it — **that is a finding, not your
  fault. Please report the level.**
- **A few animation frames are rough:** Galehawk's defeat pose looks flat,
  Gearbeard's ground-pound looks more like a dive-bomb, Leo's skid has his
  foot-thrusters lit, and Gearbeard falls on his side. Cosmetic; they play
  fine.
- **Notification badge counts can drift** from your real notifications until
  the listener reconnects (e.g. after a reboot). The MAIL panel itself is
  accurate.
- **Level codes only travel forward:** a level saved by this build can't be
  opened by an older build. The older build will say so, plainly.
- **Weather looks broken until you type a city** (Settings → WEATHER CITY).
  By design — no GPS — but it surprises everyone the first time.
- **Force-killing the app mid-level restarts that level fresh.** Session
  restore remembers your screen, hero and progress — deliberately not your
  mid-run position. This is by design, not a bug. (Same after an update:
  loading screen, START tap, progress intact.)

## 6. How to report

Anything — a crash, a weird frame, a level that felt unfair, a sentence that
confused you. Include, if you can:

1. **The version** — Settings footer or HELP → ABOUT THE GAME → THIS BUILD
   (e.g. "2.2-beta1"), plus whether it says ART: FULL or REDUCED.
2. **Where you were** — hero + level (or which screen/panel).
3. **What you did and what happened** — one or two sentences is plenty.
4. **A screenshot**, if it's something you can see.

If the game ever lands in **Safe Mode** (plain screen, clock + dock +
RESTART), it caught a crash itself — please say what you were doing when it
happened, then tap RESTART.

Thanks again for playing it early. — *Add Interactive Studio*
