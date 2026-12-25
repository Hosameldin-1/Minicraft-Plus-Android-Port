# Architecture

## Idea
Minicraft+ renders everything itself into an `int[]` pixel array and only needs the platform for: a window, key events, sound,
image decoding, files and a few dialogs. So instead of rewriting the game, this project **leaves the upstream source as is,
swaps the handful of desktop Java classes it imports for small stand-ins, and adds an Android app around it.** The upstream source
is never copied into this repository: `build.sh` downloads it at the pinned commit and `scripts/prepare.py` transforms it.

## Repository layout
```
app/          the Android app (Java): activity, view, touch controls, audio output, asset unpacking, manifest, icon
compat/       stand-ins for desktop classes the game imports (java.awt, javax.swing, javax.imageio, tinylog, jamepad, …)
overrides/    whole upstream files that are replaced (main loop, sound mixer, crash handler, clipboard, links, offline network)
scripts/      prepare.py (source transformation + patches), Desugar.java (lambda converter), check_dex.py (final sanity check)
tests/        headless regression tests (run the real game on a desktop JVM) and run_all.sh
docs/         this documentation
build.sh      the whole build, source to signed APK
UPSTREAM_COMMIT   the exact Minicraft+ commit that is built
```

## Build pipeline (`build.sh`)
1. **Fetch** the upstream game at `UPSTREAM_COMMIT` and the JSON library at a pinned tag.
2. **Prepare** (`scripts/prepare.py`):
   - copy the upstream client + common sources;
   - rewrite `java.awt.*`, `javax.swing.*`, `javax.imageio.*` and `org.json.*` imports to the stand-ins in `compat/`;
   - add `compat/` and `overrides/` (overrides replace upstream files of the same path);
   - apply a small number of **exact-match patches** (each fails the build loudly if upstream text changed, so an upstream update
     can never be silently half-applied). The patches are the bug fixes listed in [BUGFIXES.md](BUGFIXES.md).
3. **Compile** with `javac --release 8` against Android's API stubs.
4. **Desugar** (`scripts/Desugar.java`): rewrite lambdas into plain classes (Android cannot run `LambdaMetafactory`); then verify that
   no direct call targets a non-private method.
5. **Dex** with `dx --min-sdk-version=26`, then `scripts/check_dex.py` checks that every referenced platform class exists on
   Android (and that no lambda bootstrap remains).
6. **Package** with `aapt` (manifest, icon) and add `classes.dex` plus the game's own data files at the APK root.
7. **Align and sign** (`zipalign`, `apksigner`, v2/v3 signature).

The result is reproducible: building the same commit twice gives an identical `classes.dex`.

## Runtime structure
```
MainActivity ── GameView (SurfaceView) ── ControlsState/ControlsLayout (touch → keys)
     │                │
     │                └─ present(frame): scale + draw the game frame, then the controls
     ├─ AndroidHost  (Platform.Host: frames, files, audio, clipboard, links, crash dialog, logging)
     ├─ AssetExtractor  (first launch: APK → files, because the game walks its data as real files)
     ├─ AudioOut  (AudioTrack)          ◄── Sound mixer thread (overrides/…/Sound.java)
     └─ Game thread:  minicraft.core.Game.main  (unchanged game loop, with Initializer/Renderer hooks)
```

### The platform bridge: `compat/minicraft/compat/Platform.java`
A tiny interface the game core calls instead of the desktop: `presentFrame`, `resourceDir`, `openAudio`, `log`, `showCrash`,
clipboard, `openUrl`, `saveScreenshot`. The Android app implements it (`AndroidHost`); the tests implement it with a headless
host. Because the game core only ever talks to this interface, the **same classes** run in the APK and in the desktop test suite.

### Screen
- The game's `Screen` size comes from `Renderer.WIDTH/HEIGHT`, normally 288×192. The app chooses them from the safe area of
  the display: scale = round(shortSide / 192), height = shortSide / scale, width = longSide / scale. Everything the game draws
  (menus, HUD, world) is laid out from those values, so any aspect ratio works.
- `GameView.present` copies the pixel array into a `Bitmap`, scales it with nearest-neighbour filtering (integer scale when
  possible), then draws the touch controls.

### Touch controls (`ControlsLayout`, `ControlsState`)
Pure Java with no Android classes, so they are unit-tested on the desktop. `ControlsLayout.compute` derives positions and sizes
from screen size, density and safe insets; `ControlsState` is a multi-touch state machine that turns touches into held keys
(D-pad with drag tracking and diagonals, buttons with a slightly larger hit area, edge-triggered keyboard toggle). Keys are sent into
the game's own `InputHandler` through `KeyBridge`, exactly as a desktop keyboard would, so menus, in-game actions and the game's
key rebinding all work unchanged.

### Audio
`Sound` (override) decodes WAV files into 44.1 kHz stereo and runs the game's original mixing algorithm on its own thread,
feeding an `AudioTrack` in small chunks (silence when idle); see [BUGFIXES B5](BUGFIXES.md#b5-sound-effects-delayed-then-played-in-a-burst).

### Files
- Game data (textures, sounds, text) is stored in the APK and unpacked once per app version into the app's private storage,
  because the game enumerates its assets as ordinary files.
- Worlds and settings are stored in `Android/data/app.minicraftplus.android/files/minicraft/` (no storage permission needed).

### Lifecycle and safety
- Leaving the app: if a world is running, a quick-save and the pause menu are triggered, then the game loop idles (and audio stops).
- Back button = Escape.
- Crashes: the game's crash handler shows the error and writes `crash-log.txt`; `run-log.txt` records start-up steps; on the next
  launch the app reports why the previous process ended, using Android's recorded exit reason.

## The compatibility layer (`compat/`)
| Stand-in | Replaces | Notes |
|---|---|---|
| `awt/image/BufferedImage`, `DataBuffer*`, `WritableRaster` | `java.awt.image.*` | int/byte pixel arrays |
| `awt/Graphics2D`, `AlphaComposite`, `RadialGradientPaint`, `Color` | `java.awt` drawing | small software implementation of exactly what the game uses (rectangles, lines, alpha blending, radial-gradient ovals for the lighting) |
| `awt/event/KeyEvent`, `KeyListener` | AWT key events | same virtual-key codes as AWT, so key names and bindings behave identically |
| `imageio/ImageIO`, `PngCodec` | `javax.imageio` | pure-Java PNG decode/encode |
| `swing/Timer` | `javax.swing.Timer` | |
| `org/tinylog/*` | tinylog | forwards log lines to the host |
| `com/studiohartman/jamepad/*` | the Jamepad controller library | inert; Android controllers arrive as key events |

## Why patches instead of a fork?
A fork would copy ~240 source files and drift from upstream. Here the whole port is ~60 small files, the transformation is
re-run from upstream's source, and moving to a newer upstream commit is a matter of changing `UPSTREAM_COMMIT` and fixing any
patch that no longer applies (the build tells you which).
