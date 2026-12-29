# Changelog

Port builds are numbered by Android `versionCode`; the game version (upstream snapshot) is `2.3.0-infdev3`.

## Build 10
- **New:** hold-to-repeat in menus. Holding the select/attack key or the D-pad (arrow keys) in a menu repeats it, so crafting many items, moving items to a chest, or scrolling a long list no longer needs a tap per action. A held key waits half a second before repeating (so a slightly long press is still one press), repeats 6 times a second at first and then 10 times a second, stops the moment you let go, and never repeats Escape/Menu/Craft. Holding a key through a menu change (e.g. on "Play") does not carry over into the next menu. Gameplay input is unchanged.

## Build 9
- **Fixed (upstream bug):** boats were never used up when placed, so one boat could be placed endlessly in survival. Placing a boat now removes one from the stack (creative mode is unchanged).

## Build 8
- **Fixed:** sound effects arriving late and then playing in a burst. The audio output now runs as a continuous low-latency stream (silence between sounds, small buffers, Android low-latency mode, audio-priority thread); it pauses when the app is in the background or sound is off.
- **Fixed:** the whole game freezing during autosave. The world is snapshotted on the game thread (~80 ms) and written by a background thread; no per-file loading-bar frames; files are written to a temporary name and renamed so an interrupted save cannot corrupt a world.

## Build 7
- **Fixed (upstream bug):** torches and lava produced no light outside the old fixed map box.

## Build 6
- **Fixed (upstream bug):** trees could not be broken by hand in survival (random tile updates were concentrated around the player, so a tree healed faster than a punch damaged it). Tiles now update at the original game's rate. This also restores the original sapling growth time (~1.5 minutes instead of ~12 seconds).

## Build 5
- Fixed a silent death right after start-up by using a single canvas type for the whole session.
- Added diagnostics: `run-log.txt`, and a dialog on the next launch explaining why the previous run ended (via Android's recorded exit reason).

## Build 4
- **Fixed:** `IncompatibleClassChangeError` at the title screen: direct calls to private methods made accessible by the lambda converter were rewritten to match, and a build step now verifies that no such mismatch remains.

## Build 3
- **Fixed:** crash because `pack.json` was missing: the game-file unpacker now copies every game file, not only `assets/` and `resources/`. Added a byte-for-byte unpacking test.

## Build 2
- **Fixed:** crash on launch (`LambdaMetafactory` is not available on Android). Added a build-time converter that rewrites lambdas and method references into ordinary classes.

## Build 1
- First working build: compatibility layer for the desktop-only Java classes, Android app with touch controls, audio, asset unpacking and crash dialog.
- Includes: pure-Java PNG decoder (incl. interlaced), private copy of the reference `org.json`, multiplayer/update check removed, default world name so worlds can be created without typing, hardened file-watcher screens.
