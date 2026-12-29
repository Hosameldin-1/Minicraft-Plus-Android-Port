# Bug fixes and compatibility work

Everything here is implemented in this repository and applied to the upstream source at build time. Each entry says what was
seen, why it happened, what was changed, and how it was verified. "Upstream" means the Minicraft+ development snapshot
`2.3.0-infdev3` (commit in `UPSTREAM_COMMIT`); "port" means a problem caused by running on Android.

- [A. Bugs in the upstream game snapshot](#a-bugs-in-the-upstream-game-snapshot)
- [B. Problems from running on Android](#b-problems-from-running-on-android)
- [C. Behaviour changes by design](#c-behaviour-changes-by-design)

---

## A. Bugs in the upstream game snapshot

### A1. Trees cannot be broken by hand in survival
| | |
|---|---|
| **Symptom** | Punching a tree does nothing in survival (creative works). Animals and flowers can be hit normally, so wood and every tool after it are unreachable. |
| **Cause** | `Level.tick` picks random tiles around the player to update. It adds `ChunkManager.CHUNK_SIZE` (64) to a **pixel** position, so all updates land within ~4 tiles of the player: each nearby tile was updated ~9 times a second instead of about once per 50 ticks (~1.2 per second). A damaged tree heals one point per update, so it healed ~9 HP/s while a bare-handed punch does 1–3 damage against 20 HP. |
| **Fix** | Sample 81 tiles per tick over a 64×64 *tile* area around the player, which gives each tile ~1 update per 50 ticks, the original game's rate. (`scripts/prepare.py`, patch of `Level.java`) |
| **Verified** | `tests/TreeTest`: before, 80+ punches left the tree at 0 damage; after, the tree breaks after about 4 quick punches. |
| **Side effect (intended)** | Anything driven by tile updates near the player (saplings, crops, grass spread…) now runs at its designed speed. Saplings take ~1.5 min instead of ~12 s. `tests/GrowTest` measures it (40 saplings: fastest 78 s, median 94 s, slowest 107 s). |

### A2. Torches and lava give no light
| | |
|---|---|
| **Symptom** | A placed torch lights nothing at night or underground. |
| **Cause** | `Level.renderLight` skips light sources whose tile is outside `0 ≤ x < width, 0 ≤ y < height`, but this snapshot's world is unbounded (tile coordinates are routinely negative), so most torches were skipped. |
| **Fix** | Removed the bounds check in the light loop. |
| **Verified** | `tests/TorchTest`: brightness around the torch rises from ~23–57 to ~109–116 (of 255); the test fails if the scene wasn't dark to begin with. |

### A3. Autosave freezes the game
| | |
|---|---|
| **Symptom** | Every autosave stops the whole game until it finishes; it gets worse as the world grows. |
| **Cause** | The save runs on the game thread, writes two files per explored area per level, and renders a full frame after **every file** just to animate a loading bar (211 frames in the test world, and each frame costs more on a phone). |
| **Fix** | Autosave takes a snapshot on the game thread, then a background thread writes the files; no loading-bar frames. Manual saves are unchanged. All world files are written to `name.tmp` and renamed, so an interrupted save cannot leave a half-written file. A new save waits for a running background save. (`Save.java`, `Updater.java` patches) |
| **Verified** | `tests/SaveTest`: same files, no leftover `.tmp`; only live-changing data differs between a normal and a background save of the same world. `tests/AutosaveStallTest`: longest pause in game ticks around a real autosave trigger fell from ~750 ms to ~80 ms. |
| **Remaining** | The snapshot itself still takes a few frames (longer on a phone / in large worlds). A future improvement is snapshotting only changed areas. |

### A4. Cannot create a world on a touch screen without typing
| | |
|---|---|
| **Symptom** | "Create World" does nothing while the world name is empty. |
| **Fix** | The name is pre-filled with the first free "World 1", "World 2", … |

### A6. Boats are never used up
| | |
|---|---|
| **Symptom** | Placing a boat does not remove it from the inventory, so one boat can be placed infinitely (survival). |
| **Cause** | `EntitySummonItem.interactOn` adds the boat entity and returns `true` but never subtracts one from the stack. Every other placeable item calls the stack helper `interactOn(true)`, which does the subtraction (and skips it in creative mode). |
| **Fix** | `return interactOn(true);` instead of `return true;` (`scripts/prepare.py`, patch of `EntitySummonItem.java`). |
| **Verified** | `tests/BoatTest`: before the fix, placing boats left the stack at 3; after, the stack drops by exactly the number of boats placed. |

### A5. Resource-pack / skin screens depend on folder watching
The pack and skin screens start a file-watcher thread; if the platform cannot watch folders the screen would crash. The
patch makes it degrade to "no live reload" instead.

---

## B. Problems from running on Android

### B1. Crash at launch: `LambdaMetafactory.metafactory` not found
Java lambdas and method references compile to `invokedynamic` calls that Android's runtime cannot execute. `scripts/Desugar.java`
(ASM) rewrites all ~240 sites into small generated classes at build time, including bridge methods, captured arguments,
primitive boxing/unboxing and constructor references. It also makes lambda target methods package-private where needed.

### B2. Crash at the title screen: `IncompatibleClassChangeError … expected to be of type direct`
Making private lambda targets accessible (B1) turned them into virtual methods, but other calls to them still used the
"private method" call style (`invokespecial`). The desktop JVM tolerates that; Android's runtime does not. The converter now
rewrites those calls, and **a build step scans every class and fails the build if any `invokespecial` of a non-private method
of the same class remains**. I confirmed the check flags the build that crashed and passes the fixed one.

### B3. Crash: `pack.json` not found
The first-launch unpacker copied only `assets/` and `resources/`, but the game also reads loose files from the root of its
data folder. It now unpacks every game file. `tests/ExtractTest` unpacks the real APK and compares all 523 files byte for byte.

### B4. App closed silently on the first frame
No crash dialog and no log. The "Preparing game files" screen used one kind of drawing surface and the game then switched to
another on the same surface, which is fragile on some devices. The app now uses a single canvas type for the whole session,
and frame presentation is wrapped so a drawing error is logged instead of killing the game. Because the failure left no trace,
`run-log.txt` and the "closed unexpectedly last time" dialog (using Android's recorded exit reason) were added. After this change
the game started on the reporter's phone. *(The exact trigger was not captured, so this is the best-supported explanation.)*

### B5. Sound effects delayed, then played in a burst
| | |
|---|---|
| **Cause** | The mixer only fed audio while a sound was playing. When the output ran dry, many audio drivers wait for the buffer to refill before playing, so short sounds were held back until later sounds arrived. |
| **Fix** | The stream runs continuously (silence between sounds) in 256-frame chunks, using the low-latency audio mode and an audio-priority thread; the output is created early on the audio thread so the first sound is not delayed; it pauses in the background / when sound is off. |
| **Verified** | `tests/AudioTest` (simulated real-time device with a ~12 ms buffer): key press → audible in ~20–37 ms, even after 2.5 s of silence, and the stream stays continuous. Real latency depends on the phone's audio hardware. |

### B6. Image loading
The game's own textures include interlaced PNGs; a small pure-Java decoder (`compat/.../PngCodec.java`) handles all PNG
variants and behaves identically on every platform. `tests/PngCheck` compares it with the JDK's decoder on all 464 game images
(bit-identical).

### B7. Different `org.json` on Android
Android ships an old subset of `org.json` (no `keySet()`, no iteration…) under the same package name, and the platform copy
always wins over the app's. The reference implementation is fetched at build time and compiled under the private package
`minicraft.json`.

### B8. Other platform differences handled
- Desktop-only classes (`java.awt`, `javax.swing`, `javax.imageio`, `javax.sound`, the tinylog provider, the Jamepad controller
  library) are replaced by small stand-ins; see [ARCHITECTURE.md](ARCHITECTURE.md).
- `AndroidManifest` `configChanges` needs flags newer than the API 23 stubs used by the build tools; the compiled manifest is
  patched (and asserted) in `build.sh`.
- A crash on Android's UI thread would have deadlocked the crash dialog (the dialog needs that thread); it now just records
  the crash and exits.

---

## C. Behaviour changes by design

| Change | Why |
|---|---|
| Multiplayer removed; "Multiplayer" shows a notice | needs libraries/network not used in this port; not reachable from the menus in this snapshot anyway |
| Update check removed (no "could not check for updates" message) | the APK is updated by installing a new one; the app makes no network connections |
| Hold-to-repeat in menus (crafting, chests, lists) | a tap per action was too slow on a touch screen; see below |
| Refresh rate capped at 60 | game logic ticks at 60/s, more frames only cost battery |
| App is landscape-only | the game's UI is designed for a wide screen |

### Hold-to-repeat in menus (build 10)
The game only produced one click for a held key in menus (apart from a quirk where tapping the same key four or more times in a
row made it fire on **every tick**, 60 times a second, which is what makes over-crafting easy). `InputHandler` now handles menus
like this:

| | |
|---|---|
| Keys | `UP DOWN LEFT RIGHT` and `ENTER SPACE C` (cursor and select/attack) only. Escape, menu, craft, drop etc. never repeat. |
| First press | acts immediately |
| Initial pause | 0.5 s: a slightly long press is still a single press |
| Speed | 6 repeats/second for the first 8 repeats, then 10/second (`HOLD_DELAY_TICKS`, `SLOW_REPEAT_TICKS`, `SLOW_REPEATS`, `FAST_REPEAT_TICKS` in the patch in `scripts/prepare.py`) |
| Release | stops immediately |
| Menu changes | when the menu changes (or opens while the key is held) the key must be pressed again, so holding Enter on "Play" cannot chain through several menus |
| Gameplay | unchanged |

`tests/HoldRepeatTest` (crafting screen): 0.12 s tap = 1 craft, 0.45 s press = 1, 0.65 s press = 2, 3 s hold = 22, nothing after release,
and a 1.5 s hold of Enter opens exactly one new menu.
