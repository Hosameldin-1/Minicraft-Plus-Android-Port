import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.core.Game;
import minicraft.core.Updater;
import minicraft.saveload.Save;
import minicraft.screen.WorldSelectDisplay;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

public class AutosaveStallTest {
	static volatile int renders = 0; static final java.util.concurrent.CopyOnWriteArrayList<Long> FRAMES = new java.util.concurrent.CopyOnWriteArrayList<>();
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; }
			public void presentFrame(int[] px, int w, int h) { renders++; FRAMES.add(System.nanoTime()); }
			public void log(int l, String t, String m) { if (l >= 3) System.err.println("[" + t + "] " + m); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		ControlsLayout.Btn b = L.buttons.get(0);
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(400); S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(600);
		for (int i = 0; i < 2; i++) { S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); }
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2000);
		// explore: teleport around so more chunks get generated, like a longer play session
		int ox = Game.player.x, oy = Game.player.y;
		for (int i = 1; i <= 6; i++) { Game.player.x = ox + (i % 3 - 1) * 64 * 16 * 1; Game.player.y = oy + (i / 3 - 1) * 64 * 16; Thread.sleep(2500); }
		// real autosave trigger: bring the timer to the interval and watch frame pacing around it
		java.util.concurrent.CopyOnWriteArrayList<Long> stamps = FRAMES;
		Thread.sleep(1500);
		final java.util.List<long[]> ticks = new java.util.concurrent.CopyOnWriteArrayList<>();
		Thread poll = new Thread(() -> { int lastT = -1; while (true) { int cur = Updater.tickCount; if (cur != lastT) { ticks.add(new long[] {System.nanoTime(), cur}); lastT = cur; } try { Thread.sleep(0, 200000); } catch (InterruptedException e) { return; } } });
		poll.setDaemon(true); poll.start(); Thread.sleep(500);
		long start = System.nanoTime(); Updater.asTick = 7199; Thread.sleep(4000);
		long maxTick = 0, pt = -1; for (long[] x : ticks) { if (x[0] >= start && pt >= start) maxTick = Math.max(maxTick, x[0] - pt); pt = x[0]; }
		System.out.printf("longest pause between GAME TICKS around autosave: %.0f ms (normal tick = 17 ms)%n", maxTick / 1e6);
		long maxGap = 0, prev = -1; for (long s2 : stamps) { if (s2 >= start && prev >= start) maxGap = Math.max(maxGap, s2 - prev); prev = s2; }
		String name = WorldSelectDisplay.getWorldName();
		long newest = Files.walk(Paths.get(out + "/save/saves/" + name)).filter(Files::isRegularFile).mapToLong(p -> p.toFile().lastModified()).max().getAsLong();
		System.out.printf("autosave fired: files updated %.1fs ago; longest gap between frames during autosave: %.0f ms (normal frame = 16 ms)%n", (System.currentTimeMillis() - newest) / 1000.0, maxGap / 1e6);
		System.exit(0);
	}
	static void copy(Path src, Path dst) throws Exception { for (Path p : Files.walk(src).collect(Collectors.toList())) { Path t = dst.resolve(src.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(t); else { Files.createDirectories(t.getParent()); Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING); } } }
}
