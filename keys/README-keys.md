# The beta signing key — READ THIS BEFORE BUILDING

`debug.keystore` in this folder is a backup of `~/android-dev/debug.keystore`,
the key that signs **every** Mata Bros build since v0.1, including every
friends-beta APK.

## Why it matters

Android only installs an update over an existing install when the new APK is
signed with the **same key**. If this key is lost and a new one is generated:

- every beta tester must **uninstall the game and reinstall** to get updates,
- and uninstalling **deletes all their progress** — unlocks, stars, coins,
  gear, shards, and every custom level they built.

One lost key breaks the beta for everyone at once.

## The rules

1. **Never delete or regenerate this key.** `build.sh` now FAILS LOUDLY if
   the keystore is missing instead of silently generating a fresh one.
   (CI can opt out with `SNB_ALLOW_KEYGEN=1` — never use that for a build
   a tester will install.)
2. Keep this backup. If `~/android-dev/debug.keystore` ever disappears,
   restore it from here before building.
3. The signing certificate (SHA-256) of every beta build must read:
   `821a95da68398393d8a063d9ac8116832d01be0a8ffe2bfb0c918b9bafb70330`
   Verify with `apksigner verify --print-certs <apk>` — if a build ever
   shows a different digest, DO NOT ship it.
4. This is a *debug* key (password `android`, alias `androiddebugkey`).
   It is fine for a sideloaded friends beta. The Play Store release will
   use a separate, private release key — that is a later decision, and
   store builds will be a fresh install for testers by design.
