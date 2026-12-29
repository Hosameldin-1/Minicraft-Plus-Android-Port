#!/usr/bin/env python3
"""Prepare the Android-ready Java source tree: upstream Minicraft+ + compat rewrite + targeted patches + overlay."""
import os, re, shutil, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # repository root
UP = sys.argv[1]            # upstream checkout
OUT = os.path.join(ROOT, 'work', 'src')

if os.path.exists(OUT): shutil.rmtree(OUT)
os.makedirs(OUT)
for sub in ('src/client/java', 'src/common/java'):
    shutil.copytree(os.path.join(UP, sub), OUT, dirs_exist_ok=True)

def rd(p): return open(os.path.join(OUT, p), encoding='utf-8').read()
def wr(p, s): open(os.path.join(OUT, p), 'w', encoding='utf-8').write(s)

# Logging provider that depends on the real tinylog is replaced by compat/org/tinylog.
for p in ('minicraft/util/TinylogLoggingConfiguration.java', 'minicraft/util/TinylogLoggingProvider.java'):
    os.remove(os.path.join(OUT, p))

# --- 1. mechanical import rewrite -------------------------------------------------------------
REWRITES = [(r'\bjava\.awt\.', 'minicraft.compat.awt.'), (r'\bjavax\.swing\.', 'minicraft.compat.swing.'),
            (r'\bjavax\.imageio\.', 'minicraft.compat.imageio.')]
for d, _, fs in os.walk(OUT):
    for f in fs:
        if not f.endswith('.java'): continue
        p = os.path.join(d, f)
        s = open(p, encoding='utf-8').read()
        o = s
        for a, b in REWRITES: s = re.sub(a, b, s)
        if s != o: open(p, 'w', encoding='utf-8').write(s)

# org.json: Android ships an old subset under the same package name (and it wins over app classes), so the
# reference implementation (fetched by build.sh) is copied in under a private package name.
JSON_SRC = os.path.join(ROOT, 'work/json-java/src/main/java/org/json')
JSON_OUT = os.path.join(OUT, 'minicraft/json')
os.makedirs(JSON_OUT)
for f in os.listdir(JSON_SRC):
    if f.endswith('.java'):
        t = open(os.path.join(JSON_SRC, f), encoding='utf-8').read().replace('package org.json;', 'package minicraft.json;')
        t = re.sub(r'\borg\.json\b', 'minicraft.json', t)
        open(os.path.join(JSON_OUT, f), 'w', encoding='utf-8').write(t)
for d, _, fs in os.walk(OUT):
    for f in fs:
        if f.endswith('.java') and not d.startswith(JSON_OUT):
            p = os.path.join(d, f); t = open(p, encoding='utf-8').read()
            n = re.sub(r'\borg\.json\b', 'minicraft.json', t)
            if n != t: open(p, 'w', encoding='utf-8').write(n)

# --- 2. overlay: compat layer + replacement files ----------------------------------------------
shutil.copytree(os.path.join(ROOT, 'compat'), OUT, dirs_exist_ok=True)
shutil.copytree(os.path.join(ROOT, 'overrides'), OUT, dirs_exist_ok=True)

# drop rewritten imports of compat classes that do not exist (unused desktop-only imports)
compat_classes = set()
for d, _, fs in os.walk(OUT):
    for f in fs:
        if f.endswith('.java'):
            rel = os.path.relpath(os.path.join(d, f), OUT)[:-5].replace(os.sep, '.')
            compat_classes.add(rel)
for d, _, fs in os.walk(OUT):
    for f in fs:
        if not f.endswith('.java'): continue
        p = os.path.join(d, f)
        s = open(p, encoding='utf-8').read()
        def keep(m):
            return m.group(0) if m.group(1) in compat_classes else ''
        n = re.sub(r'^import (minicraft\.compat\.(?:awt|swing|imageio)\.[\w.]+);\n', keep, s, flags=re.M)
        if n != s: open(p, 'w', encoding='utf-8').write(n)

# --- 3. targeted patches -------------------------------------------------------------------------
def find_block_end(s, open_idx):
    depth = 0
    i = open_idx
    while i < len(s):
        c = s[i]
        if c == '{': depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0: return i
        i += 1
    raise ValueError('unbalanced')

def replace_method_body(s, header_regex, new_body):
    m = re.search(header_regex, s)
    if not m: raise SystemExit('patch target not found: ' + header_regex)
    ob = s.index('{', m.end() - 1) if s[m.end() - 1] != '{' else m.end() - 1
    cb = find_block_end(s, ob)
    return s[:ob + 1] + '\n' + new_body + '\n\t' + s[cb:]

def remove_method(s, header_regex):
    m = re.search(header_regex, s)
    if not m: raise SystemExit('patch target not found: ' + header_regex)
    ob = s.index('{', m.end() - 1) if s[m.end() - 1] != '{' else m.end() - 1
    cb = find_block_end(s, ob)
    return s[:m.start()] + s[cb + 1:]

def sub1(s, old, new):
    if old not in s: raise SystemExit('patch target not found: ' + old[:70])
    return s.replace(old, new, 1)

# Game: no AWT canvas / frame / java2d flags
p = 'minicraft/core/Game.java'; s = rd(p)
s = sub1(s, 'input = new InputHandler(Renderer.canvas);', 'input = new InputHandler();')
s = sub1(s, 'if ((boolean) Settings.get("hwa")) System.setProperty("sun.java2d.opengl", "true");', '')
wr(p, s)

# Renderer: logical size chosen by host; present frame via Platform instead of AWT BufferStrategy
p = 'minicraft/core/Renderer.java'; s = rd(p)
s = sub1(s, 'public static int HEIGHT = 192;', 'public static int HEIGHT = minicraft.compat.Platform.logicalHeight > 0 ? minicraft.compat.Platform.logicalHeight : 192;')
s = sub1(s, 'public static int WIDTH = 288;', 'public static int WIDTH = minicraft.compat.Platform.logicalWidth > 0 ? minicraft.compat.Platform.logicalWidth : 288;')
s = sub1(s, '\t\tcanvas.createBufferStrategy(3);\n', '')
a = s.index('\t\tif (!canvas.hasFocus())')
b = s.index('\tprivate static void renderLevel()')
s = s[:a] + '''\t\t// Flush the queued renderings into the image, then hand the finished frame to the host.
		screen.flush();
		minicraft.compat.Platform.host.presentFrame(image.intPixels(), WIDTH, HEIGHT);

		// Screen capturing.
		if (Updater.screenshot > 0) {
			new File(Game.gameDir + "/screenshots/").mkdirs();
			String stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss").format(LocalDateTime.now());
			File file = new File(String.format("%s/screenshots/%s.png", Game.gameDir, stamp));
			try {
				ImageIO.write(image, "png", file);
				Logging.PLAYER.info("Saved screenshot as {}.", file.getName());
			} catch (IOException e) {
				CrashHandler.errorHandle(e);
			}
			Updater.screenshot--;
		}
	}


''' + s[b:]
wr(p, s)

# Updater: no window to toggle fullscreen on
p = 'minicraft/core/Updater.java'; s = rd(p)
s = replace_method_body(s, r'static void updateFullscreen\(\)\s*\{', '\t\t// Always fullscreen on this platform.')
wr(p, s)

# Settings: refresh rate comes from the host
p = 'minicraft/core/io/Settings.java'; s = rd(p)
s = replace_method_body(s, r'private static int getDefaultRefreshRate\(\)\s*\{',
    '\t\tint hz = Math.round(minicraft.compat.Platform.host.refreshRate());\n\t\tif (hz > 300 || 10 >= hz) return 60;\n\t\treturn hz;')
wr(p, s)

# FileHandler: assets live in a directory extracted by the host
p = 'minicraft/core/io/FileHandler.java'; s = rd(p)
s = replace_method_body(s, r'public static Path getJarResourcesPath\(\)\s*\{',
    '\t\tif (jarResourcesPath == null) jarResourcesPath = Paths.get(minicraft.compat.Platform.host.resourceDir());\n\t\treturn jarResourcesPath;')
wr(p, s)

# File watchers (resource packs / skins): if the platform cannot watch folders, just run without live reload
for p, lg in (('minicraft/screen/ResourcePackDisplay.java', 'RESOURCEHANDLER_RESOURCEPACK'), ('minicraft/screen/SkinDisplay.java', 'RESOURCEHANDLER_SKIN')):
    s = rd(p)
    s = sub1(s, '} catch (IOException e) {\n\t\t\t\tCrashHandler.errorHandle(e, new CrashHandler.ErrorInfo("Unable to Watch File", CrashHandler.ErrorInfo.ErrorType.UNHANDLEABLE, "Unable to create file water service."));\n\t\t\t}',
        '} catch (IOException | RuntimeException e) {\n\t\t\t\tLogging.' + lg + '.warn(e, "File watching unavailable; continuing without live reload.");\n\t\t\t\treturn;\n\t\t\t}')
    wr(p, s)

# Upstream snapshot bug: random tile ticks were sampled with CHUNK_SIZE added to a *pixel* position, so every tile within ~4 tiles of the
# player ticked ~9x/second (trees healed faster than bare hands could damage them). Restore the original rate: ~1 tick per tile per 50 ticks.
p = 'minicraft/level/Level.java'; s = rd(p)
a = s.index('for (int i = 0; i < 10; i++) { // remain using tick rate')
b = s.index('getTile(xt, yt).tick(this, xt, yt);', a)
b = s.index('}', b) + 1
s = s[:a] + '''for (int i = 0; i < 81; i++) { // 64x64 tiles around the player, each ticked about once per 50 ticks (as in the original game)
					int xt = (player.x >> 4) + random.nextInt(64) - 32;
					int yt = (player.y >> 4) + random.nextInt(64) - 32;
					getTile(xt, yt).tick(this, xt, yt);
				}''' + s[b:]
wr(p, s)

# Light sources (torches, lava) were skipped outside the old fixed 0..w x 0..h box, but this snapshot's world is unbounded
p = 'minicraft/level/Level.java'; s = rd(p)
s = sub1(s, '\t\t\t\tif (x < 0 || y < 0 || x >= this.w || y >= this.h) continue;\n\n\t\t\t\tint lr = getTile(x, y).getLightRadius(this, x, y);', '\t\t\t\tint lr = getTile(x, y).getLightRadius(this, x, y);')
wr(p, s)

# Autosave: snapshot on the game thread, write files on a background thread (no freeze, no per-file frame rendering);
# all world files are written to a temp file and renamed so an interrupted save cannot corrupt them.
p = 'minicraft/saveload/Save.java'; s = rd(p)
s = sub1(s, '\tList<String> data;\n', '''\tList<String> data;

	private boolean background = false;
	private final List<Object[]> pending = new ArrayList<>();
	private static Thread writer;

	/** Waits for a running background save, so two saves never write the same files at once. */
	static void awaitPendingWrites() {
		Thread t;
		synchronized (Save.class) { t = writer; }
		if (t != null) try { t.join(); } catch (InterruptedException ignored) {}
	}

	private void flushInBackground() {
		final List<Object[]> jobs = new ArrayList<>(pending);
		pending.clear();
		Thread t = new Thread(() -> {
			for (Object[] j : jobs) {
				try {
					writeToFile((String) j[0], (String[]) j[1], true);
				} catch (IOException e) {
					Logging.SAVELOAD.error(e, "Background save failed for {}", j[0]);
				}
			}
			Logging.SAVELOAD.debug("Background autosave finished ({} files)", jobs.size());
		}, "Autosave Writer");
		synchronized (Save.class) { writer = t; }
		t.start();
	}
''')
s = sub1(s, '\tprivate Save(File worldFolder) {\n\t\tdata = new ArrayList<>();', '\tprivate Save(File worldFolder) {\n\t\tawaitPendingWrites();\n\t\tdata = new ArrayList<>();')
s = sub1(s, '\tpublic Save(String worldname) {\n\t\tthis(new File(Game.gameDir + "/saves/" + worldname + "/"));\n',
    '\tpublic Save(String worldname) {\n\t\tthis(worldname, false);\n\t}\n\n\t/** @param background true for autosave: snapshot now, write the files on a background thread. */\n\tpublic Save(String worldname, boolean background) {\n\t\tthis(new File(Game.gameDir + "/saves/" + worldname + "/"));\n\t\tthis.background = background;\n')
s = sub1(s, '\t\tWorldSelectDisplay.updateWorlds();\n\n\t\tUpdater.notifyAll("minicraft.notification.world_saved");', '\t\tif (background) flushInBackground();\n\n\t\tWorldSelectDisplay.updateWorlds();\n\n\t\tUpdater.notifyAll("minicraft.notification.world_saved");')
s = sub1(s, '\tpublic void writeToFile(String filename, List<String> savedata) {\n', '\tpublic void writeToFile(String filename, List<String> savedata) {\n\t\tif (background) { // keep a copy of the data now; the file is written later\n\t\t\tpending.add(new Object[] {filename, savedata.toArray(new String[0])});\n\t\t\tdata.clear();\n\t\t\treturn;\n\t\t}\n')
s = sub1(s, '''public static void writeToFile(String filename, String[] savedata, boolean isWorldSave) throws IOException {
		try (BufferedWriter bufferedWriter = new BufferedWriter(new FileWriter(filename))) {''', '''public static void writeToFile(String filename, String[] savedata, boolean isWorldSave) throws IOException {
		java.nio.file.Path tmpPath = java.nio.file.Paths.get(filename + ".tmp");
		try (BufferedWriter bufferedWriter = new BufferedWriter(new FileWriter(tmpPath.toFile()))) {''')
a = s.index('public static void writeToFile(String filename, String[] savedata, boolean isWorldSave)')
b = s.index('\n\t}\n', a)
s = s[:b] + '''
		java.nio.file.Path destPath = java.nio.file.Paths.get(filename);
		try {
			java.nio.file.Files.move(tmpPath, destPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
		} catch (java.nio.file.AtomicMoveNotSupportedException e) {
			java.nio.file.Files.move(tmpPath, destPath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		}''' + s[b:]
wr(p, s)
p = 'minicraft/core/Updater.java'; s = rd(p)
s = sub1(s, '\t\t\t\tnew Save(WorldSelectDisplay.getWorldName());\n\t\t\t}\n\n\t\t\tasTick = 0;', '\t\t\t\tnew Save(WorldSelectDisplay.getWorldName(), true); // background: no freezing\n\t\t\t}\n\n\t\t\tasTick = 0;')
wr(p, s)

# Boats were never used up when placed (the item never subtracted itself from its stack, unlike every other placeable item)
p = 'minicraft/item/EntitySummonItem.java'; s = rd(p)
s = sub1(s, 'player.y + 12 * attackDir.getY());\n\t\treturn true;', 'player.y + 12 * attackDir.getY());\n\t\treturn interactOn(true); // use up one from the stack (not in creative mode)')
wr(p, s)

# Hold-to-repeat in menus (crafting, chest transfers, scrolling...): a held cursor/action key repeats after an initial pause,
# slowly at first and then a bit faster. Outside menus (gameplay) key handling is unchanged.
p = 'minicraft/core/io/InputHandler.java'; s = rd(p)
s = sub1(s, '\tprivate static class PhysicalKey extends Key {', '''\t// Keys that repeat while held inside menus. (Escape, menu, craft, drop... deliberately do not.)
	private static final java.util.Set<String> MENU_REPEAT_KEYS = new java.util.HashSet<>(java.util.Arrays.asList(
		"UP", "DOWN", "LEFT", "RIGHT", "ENTER", "SPACE", "C"));
	/** Game ticks (60 per second) a key must be held before it starts repeating, so a slightly long press is still one press. */
	private static final int HOLD_DELAY_TICKS = 30;       // 0.5 s
	private static final int SLOW_REPEAT_TICKS = 10;      // 6 repeats per second at first, so you can stop at the right amount...
	private static final int SLOW_REPEATS = 8;
	private static final int FAST_REPEAT_TICKS = 6;       // ...then 10 per second for long holds

	private static class PhysicalKey extends Key {''')
s = sub1(s, '\t\tprivate boolean sticky;\n', '''\t\tprivate boolean sticky;

		// Hold-to-repeat in menus.
		protected boolean menuRepeat;
		private int heldTicks, repeats, sinceRepeat;
		private boolean armed = true;
		private Object lastDisplay;
		private boolean wasInMenu;

		/** @return true if this tick was handled by the menu hold-to-repeat logic. */
		private boolean tickMenuHold() {
			Object display = minicraft.core.Game.getDisplay();
			boolean inMenu = display != null;
			if (!inMenu) { wasInMenu = false; lastDisplay = null; return false; }
			if (!wasInMenu || display != lastDisplay) { // entered a menu, or the menu changed: a held key must be pressed again
				wasInMenu = true;
				lastDisplay = display;
				heldTicks = repeats = sinceRepeat = 0;
				armed = !down;
			}
			if (absorbs < presses) { // a fresh press: one click per tick, never the fast "sticky" repeat
				absorbs++;
				if (presses - absorbs > 3) absorbs = presses - 3;
				clicked = true; sticky = false; armed = true;
				heldTicks = repeats = sinceRepeat = 0;
				return true;
			}
			presses = 0; absorbs = 0; sticky = false; clicked = false;
			if (!down) { heldTicks = repeats = sinceRepeat = 0; armed = true; return true; }
			if (!armed) return true;
			heldTicks++;
			if (heldTicks >= HOLD_DELAY_TICKS) {
				sinceRepeat++;
				int interval = repeats < SLOW_REPEATS ? SLOW_REPEAT_TICKS : FAST_REPEAT_TICKS;
				if (repeats == 0 || sinceRepeat >= interval) { clicked = true; repeats++; sinceRepeat = 0; }
			}
			return true;
		}
''')
s = sub1(s, '\t\tpublic void tick() {\n\t\t\tif (absorbs < presses) {', '\t\tpublic void tick() {\n\t\t\tif (menuRepeat && tickMenuHold()) return;\n\t\t\tif (absorbs < presses) {')
s = sub1(s, 'PhysicalKey key = new PhysicalKey(); // Make new key\n', 'PhysicalKey key = new PhysicalKey(); // Make new key\n\t\t\t\t\tkey.menuRepeat = MENU_REPEAT_KEYS.contains(s.toUpperCase());\n')
wr(p, s)

# World creation: pre-fill a unique name so touch users can create a world without typing
p = 'minicraft/screen/WorldGenDisplay.java'; s = rd(p)
s = sub1(s, 'WorldSelectDisplay.getWorldNames(), "", true);', 'WorldSelectDisplay.getWorldNames(), java.util.stream.IntStream.iterate(1, i -> i + 1).mapToObj(i -> "World " + i).filter(n -> !WorldSelectDisplay.getWorldNames().contains(n)).findFirst().get(), true);')
wr(p, s)

# Title screen: no update check on this platform, so show nothing instead of "could not check"
p = 'minicraft/screen/TitleDisplay.java'; s = rd(p)
s = sub1(s, 'new StringEntry("minicraft.displays.title.display.cannot_check", Color.RED, true)', 'new StringEntry("", Color.RED, false)')
wr(p, s)

# Desktop-only developer tools living in main() methods
p = 'minicraft/item/Recipes.java'; s = rd(p)
s = remove_method(s, r'public static void main\(String\[\] args\)\s*\{')
s = remove_method(s, r'private static SpringLayout\.Constraints getConstraintsForCell\(')
s = remove_method(s, r'private static void makeCompactGrid\(')
s = s.replace('\t@SuppressWarnings("SameParameterValue")\n\t\n}', '}')
wr(p, s)
p = 'minicraft/level/LevelGen.java'; s = rd(p)
s = remove_method(s, r'public static void main\(String\[\] args\)\s*\{'); wr(p, s)
print('prepared', OUT)
