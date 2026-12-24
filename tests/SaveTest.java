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

public class SaveTest {
	static volatile int renders = 0;
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; }
			public void presentFrame(int[] px, int w, int h) { renders++; }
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
		Updater.paused = true; Thread.sleep(500); // freeze the world so two saves are comparable
		String name = WorldSelectDisplay.getWorldName();
		File worldDir = new File(out + "/save/saves/" + name);
		int r0 = renders; long t0 = System.nanoTime();
		new Save(name);                                           // normal (blocking) save
		double syncMs = (System.nanoTime() - t0) / 1e6; int syncRenders = renders - r0;
		Path A = Paths.get(out + "/A"); copy(worldDir.toPath(), A);
		t0 = System.nanoTime(); r0 = renders;
		new Save(name, true);                                     // background autosave
		double snapMs = (System.nanoTime() - t0) / 1e6; int bgRenders = renders - r0;
		java.lang.reflect.Field wf = Save.class.getDeclaredField("writer"); wf.setAccessible(true); Thread w = (Thread) wf.get(null);
		w.join(); double totalMs = (System.nanoTime() - t0) / 1e6;
		Path B = Paths.get(out + "/B"); copy(worldDir.toPath(), B);
		List<Path> fa = Files.walk(A).filter(Files::isRegularFile).collect(Collectors.toList()); int diff = 0, tmp = 0;
		for (Path p : fa) { Path q = B.resolve(A.relativize(p).toString()); if (!Files.exists(q) || !Arrays.equals(Files.readAllBytes(p), Files.readAllBytes(q))) { diff++; System.out.println("DIFF " + A.relativize(p)); } }
		long fb = Files.walk(B).filter(Files::isRegularFile).count();
		tmp = (int) Files.walk(B).filter(p -> p.toString().endsWith(".tmp")).count();
		System.out.printf("files in world save: %d (A) vs %d (B); differing files: %d; leftover .tmp files: %d%n", fa.size(), fb, diff, tmp);
		System.out.printf("OLD (blocking) save : game thread busy %.0f ms, %d frames rendered just for the loading bar%n", syncMs, syncRenders);
		System.out.printf("NEW autosave        : game thread busy %.0f ms (snapshot), files finished %.0f ms later in background, %d loading-bar frames%n", snapMs, totalMs - snapMs, bgRenders);
		System.exit(0);
	}
	static void copy(Path src, Path dst) throws Exception { for (Path p : Files.walk(src).collect(Collectors.toList())) { Path t = dst.resolve(src.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(t); else { Files.createDirectories(t.getParent()); Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING); } } }
}
