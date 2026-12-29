# Testing

There is no Android emulator in the build environment, so the tests run the **real game headlessly on a desktop JVM**, with:
- exactly the classes that are packaged into the APK (after lambda conversion), loaded with full bytecode verification (`-Xverify:all`);
- the game's data read only from the folder produced by unpacking the built APK, as the app does on first launch;
- the same touch-control logic as the app (`ControlsLayout` / `ControlsState` → `KeyBridge` → the game's `InputHandler`).

```bash
./build.sh
tests/run_all.sh            # quick, ~1 minute (default)
tests/run_all.sh full       # everything, ~10 minutes
tests/run_all.sh tree torch # individual groups: tree torch audio save stall boat hold grow
```
Output goes to `work/tests/out/` (including screenshots).

| Group | Test | Passes when |
|---|---|---|
| quick | `PngCheck` | the PNG decoder is bit-identical to the JDK's on every game image (464) |
| quick | `ExtractTest` | unpacking the built APK reproduces all 523 game files byte for byte |
| quick | `ControlsTest` | for 6 device profiles (tall phone, 16:9, small, tablet, foldable, high-density) no control overlaps another or leaves the screen; simulated multi-touch (move + attack + diagonal + drag outside the pad) produces the exact expected key events |
| quick | `TouchE2E` | from the title screen, using only touch controls: start a world, walk, go diagonal, open inventory and crafting |
| `tree` | `TreeTest` | in survival, bare-handed punches break a tree |
| `torch` | `TorchTest` | a placed torch makes a dark night scene clearly brighter (fails if the scene was not dark) |
| `audio` | `AudioTest` | menu sounds become audible within 100 ms of the key press on a simulated real-time audio device, even after silence |
| `save` | `SaveTest` | a background autosave produces the same file set as a normal save, with no leftover `.tmp` files |
| `stall` | `AutosaveStallTest` | the longest pause between game ticks around a real autosave stays under 250 ms |
| `boat` | `BoatTest` | placing boats with the Attack button uses up one boat per boat placed |
| `hold` | `HoldRepeatTest` | in the crafting menu: tap = 1 craft, 0.45 s press = 1, 0.65 s press = 2, 3 s hold ≈ 22, none after release; holding Enter opens one menu only |
| `grow` | `GrowTest` | 40 saplings grow with a median of 70–120 game-seconds |

## What the tests cannot prove
- They do not run Android's runtime (ART), real touch hardware, real audio drivers or a real display. Two real-device problems
  (lambda bootstrap, strict call-style checks) slipped past desktop tests and were then caught by static checks that were added
  afterwards (`Desugar`'s call-style verification, `check_dex.py`).
- Screen presentation (`GameView`) and audio output (`AudioOut`) are only compile-checked, and verified by running on a phone.
- Menu navigation in the tests uses timed key presses; very rarely the world is created in an unexpected state. Tests that
  need a particular state (e.g. `TorchTest`) check it and report INCONCLUSIVE instead of passing; just rerun.

## Adding a test
Put `YourTest.java` in `tests/` (default package), start the game as in `TouchE2E`, print a clear result line, and add a `check`
line for it in `tests/run_all.sh`.
