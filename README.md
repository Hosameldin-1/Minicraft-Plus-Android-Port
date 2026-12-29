<div align="center">

# Minicraft+ for Android

**An unofficial community port of [Minicraft+ Revived](https://github.com/MinicraftPlus/minicraft-plus-revived) to Android phones and tablets.**

![License: GPL v3](https://img.shields.io/badge/license-GPL--3.0-blue)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84)
![APK size](https://img.shields.io/badge/APK-1.3%20MB-informational)
![No permissions](https://img.shields.io/badge/permissions-none-success)

<img src="docs/images/hero.png" alt="Minicraft+ running with on-screen touch controls" width="780">

<sub>Rendered preview: a real game frame with the touch controls drawn over it at phone scale.</sub>

</div>

---

> **Transparency: this project is "vibe-coded".** It was directed, tested and bug-reported by **Hosameldin**, who did not write any of
> the code. All of the code, patches, tests and documentation were written by **Claude** (Anthropic's AI model, Claude Sonnet 5.5)
> in a long chat conversation. No human has reviewed the code line by line. It was checked by an automated test suite and by
> playing it on one real phone (see [Testing](docs/TESTING.md)), so treat it as a hobby project and not as audited software.

Minicraft+ is a Java desktop game (a `.jar`) that cannot run on Android as-is. This project turns it into a normal
installable app: **one APK, no setup, no internet, no permissions.**

It is *not* a rewrite. The original game code runs unchanged except for a small, documented set of patches, so it plays
like the desktop game and can follow upstream updates.

## Features

- **Plays like the desktop game**: the real game code, assets and sounds, with the same save format
- **Touch controls that fit any screen**: buttons keep a constant physical size (about 12 mm) on a small phone, a tall
  phone, a foldable or a tablet, and stay clear of notches ([details](#fits-any-screen))
- **Gamepad and keyboard support**: Bluetooth/USB controllers and hardware keyboards work, and the touch controls hide
- **Fills your screen**: the game picks an internal resolution that matches your screen's shape at whole-pixel scale: sharp, no
  black bars
- **Hold to repeat in menus**: craft or transfer many items by holding the button
- **Smooth autosave**: saves happen in the background instead of freezing the game
- **Low-latency sound**: menu and game sounds play immediately
- **Auto-save on exit**: leaving the app quick-saves your world and opens the pause menu
- **Fixes for several bugs** in the upstream development snapshot (trees that cannot be chopped, torches that give no light,
  …): see [docs/BUGFIXES.md](docs/BUGFIXES.md)

## Screenshots

| Title | New world (game's own on-screen keyboard) | In the world |
|:--:|:--:|:--:|
| <img src="docs/images/title.png" width="260"> | <img src="docs/images/worldgen.png" width="260"> | <img src="docs/images/gameplay.png" width="260"> |

| Inventory (`MENU`) | Crafting (`CRAFT`) |
|:--:|:--:|
| <img src="docs/images/inventory.png" width="380"> | <img src="docs/images/crafting.png" width="380"> |

<sub>Frames captured from the real game running on this port's code; the touch controls are drawn by the Android app and are
shown in the hero image above.</sub>

## Install

1. Download `Minicraft-Plus-Android.apk` from the **[Releases](../../releases)** page (or build it yourself, see below).
2. Open the file on your phone. Android will ask you to allow *"install unknown apps"* for the app you opened it with (your
   browser or file manager). Google Play Protect may warn that the app is unrecognised, because it is not from the Play
   Store. Choose *Install anyway*.
3. Start **Minicraft+**. The first launch takes a few seconds while the game files unpack.

**Requirements:** Android 8.0 (API 26) or newer · landscape · about 10 MB of storage.

**Updating:** install a newer APK over the old one. Your worlds are kept, as long as the new APK is signed with the same
key (APKs from the same release series are). **Uninstalling deletes your worlds**, so copy
`Android/data/app.minicraftplus.android/files/minicraft/` somewhere safe first if you need to.

## Controls

### Touch

| Button | Sends | In the world | In menus |
|---|---|---|---|
| D-pad (left thumb) | arrow keys | walk / aim (diagonals work) | move cursor |
| **ATTACK** | Enter | attack / use item / interact | select |
| **BACK** | Esc | pause menu | back / close |
| **MENU** | X | inventory & interact menu | |
| **CRAFT** | Z | crafting menu | |
| **GRAB** | V | pick up furniture / torches | |
| **DROP** | Q | drop the held item | |
| **ABC** | | opens the phone keyboard for typing | |

The Android back button works like **BACK**.
In menus, **hold** ATTACK or the D-pad to repeat (after half a second, then 6 then 10 times a second), for example to craft many items,
move a stack to a chest or scroll a long list. A slightly long press is still a single press.
To turn toward something that blocks you (a tree, say), hold the D-pad toward it for a moment before attacking.

### Gamepad / keyboard

- **Gamepad:** D-pad or left stick moves · A = attack/select · B = back/pause · X = menu · Y = craft · L1 = grab · R1 = drop · Start = pause
- **Keyboard:** the normal desktop keys (WASD/arrows, `C` attack, `X` menu, `Z` craft, `Esc` pause, `R` quick-save, `F2` screenshot).

## Fits any screen

<img src="docs/images/control-layouts.png" alt="Control layouts on six different screens" width="900">

- **Buttons are sized in millimetres, not pixels**: derived from the screen density, so they are ~11.7 mm on every device,
  never smaller than Android's 48 dp touch target, and capped so they never take over a small screen.
- **Safe-area aware**: the picture and controls avoid camera cut-outs and system bars.
- **Pixel-perfect picture**: the original game is 288×192. This port chooses the internal resolution from your screen
  (about 192 rows tall, as wide as the screen needs) so it is drawn at a whole-number scale. A 20:9 phone shows a wider view
  instead of black bars.

## What was fixed

The game snapshot this port is based on (`2.3.0-infdev3`) is a development version and has real bugs, and making it run on
Android turned up more. Highlights (full write-ups with causes, fixes and how each was verified are in
**[docs/BUGFIXES.md](docs/BUGFIXES.md)**):

| Problem | Cause | Result |
|---|---|---|
| Trees could not be broken by hand in survival | tile updates were concentrated near the player, so trees healed ~9 HP/s | breaks in a few punches |
| Torches and lava gave no light | the light loop skipped anything outside the old fixed map box | torches light up their surroundings |
| Autosave froze the game (0.8 s+ on desktop, worse on phones) | saved on the game thread and rendered a frame per file | ~80 ms hitch, files written in the background |
| Sounds late, then played in a burst | audio stream ran dry between sounds | continuous low-latency stream |
| Crash at start-up (several different ones) | Android cannot run Java lambdas or some call styles the desktop JVM accepts | converted at build time, with automatic checks |
| Saplings grew in ~12 s | same tile-update bug as the trees | ~1.5 min, like the original game |
| Crafting/transferring many items needed a tap each | menus did not repeat held keys | hold to repeat, with a pause and a controlled speed |
| One boat could be placed infinitely | the boat item never subtracted itself from the stack | each placed boat is used up |

## How it works

```
 Minicraft+ source (pinned commit) ──► scripts/prepare.py ──► javac ──► Desugar ──► dx ──► aapt ──► sign ──► APK
        (GitHub, unchanged)             • desktop-API imports     lambdas →      Android   resources
                                          → compat/ stand-ins     plain classes  bytecode  + assets
                                        • a few exact patches
                                        • overrides/ + app/ added
```

The game draws with its own software renderer into a pixel array, so only a thin layer touches desktop-only Java (AWT,
Swing, `javax.sound`, ImageIO). That layer is replaced by small stand-in classes (`compat/`), a few whole files are replaced
(`overrides/`), and a native Android app (`app/`) provides the screen, touch controls, audio and storage.
See **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)**.

## Build from source

Needs Ubuntu/Debian (or Windows with WSL2/Ubuntu):

```bash
sudo apt-get install openjdk-21-jdk-headless libasm-java aapt dalvik-exchange zipalign apksigner \
                     libandroid-23-java libjetbrains-annotations-java python3 git
./build.sh            # ~30 s; produces out/Minicraft-Plus-Android.apk
```

The build downloads the game source at the commit in `UPSTREAM_COMMIT` and the JSON library, applies the patches, and
produces a signed APK. See **[docs/BUILDING.md](docs/BUILDING.md)** for signing keys and troubleshooting.

## Tests

```bash
tests/run_all.sh          # quick: PNG decoder, control layouts, asset unpacking, touch playthrough  (~1 min)
tests/run_all.sh full     # + tree punching, torch light, audio latency, autosave, sapling growth    (~10 min)
```

The tests run the real game headlessly with the exact classes that go into the APK and drive it through the same touch-control
logic as the app. See **[docs/TESTING.md](docs/TESTING.md)** for what they prove and what they cannot.

## Saves and diagnostics

Everything lives in `Android/data/app.minicraftplus.android/files/`:

| File / folder | What |
|---|---|
| `minicraft/` | your worlds, settings, screenshots, resource packs |
| `crash-log.txt` | written when the game crashes (also shown on screen) |
| `run-log.txt`, `run-log-previous.txt` | start-up/exit breadcrumbs of this and the previous run |
| `last-exit.txt` | if the previous run died unexpectedly, the reason Android recorded |

Please attach these when reporting a bug.

## Known limitations

- Landscape only. Multiplayer and the in-game update check are removed (no network use at all).
- The health/hunger bars sit in the screen corners, under the translucent touch controls.
- Tested on real hardware on **one** phone (Samsung, Android 17) plus the desktop test suite. Other devices may hit problems
  that have not been seen yet. Please open an issue.
- Gamepad and keyboard input, and the save-when-leaving-the-app behaviour, are implemented but have **not** been tested on real
  hardware.
- The text field for world names needs the game's own on-screen keyboard (shown automatically) or the **ABC** button.
- The first launch unpacks ~3.7 MB of game files, so it takes a few seconds.

## How this was made

This port was made by a person and an AI working together in a chat:

- **Hosameldin** (project owner) had the idea, supplied the goal and the requirements (an installable APK, controls that fit any
  screen, good performance), tested every build on his phone, and reported each crash and bug with screenshots and logs.
- **Claude** (Anthropic's AI model, Claude Sonnet 5.5) researched the game, wrote every line of code, the build system, the tests
  and the documentation, and fixed each problem that was reported. Several fixes were found by reproducing the bug in the test suite
  first.

Nobody wrote code by hand, and nobody has audited it. If you spot a mistake, please open an issue.

## Credits and license

- **[Minicraft+ Revived](https://github.com/MinicraftPlus/minicraft-plus-revived)** by the Minicraft+ team: the game this port runs.
- **Minicraft** by Markus "Notch" Persson, made for Ludum Dare 22: the original game.
- [JSON-java](https://github.com/stleary/JSON-java) (public domain), fetched at build time.

This repository is licensed under the **GNU General Public License v3.0** (see [LICENSE](LICENSE)), the same license as
Minicraft+. The APK is a modified version of Minicraft+, so the complete corresponding source is this repository plus the
upstream commit named in `UPSTREAM_COMMIT`. See [NOTICE.md](NOTICE.md).

> This is an unofficial port. It is not made, endorsed or supported by the Minicraft+ team, Notch or Mojang.
