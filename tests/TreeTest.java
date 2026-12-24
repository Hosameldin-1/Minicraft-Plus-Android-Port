import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.core.Game;
import minicraft.level.Level;
import minicraft.level.tile.Tile;
import minicraft.gfx.Rectangle;

public class TreeTest {
	static ControlsLayout L; static ControlsState S;
	static void btn(int i, int ms) throws Exception { ControlsLayout.Btn b = L.buttons.get(i); S.down(2, b.cx, b.cy); Thread.sleep(ms); S.up(2); Thread.sleep(150); }
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; }
			public void log(int l, String t, String m) { if (l >= 3) System.err.println("[" + t + "] " + m); }
			public void showCrash(String t, String x, boolean f) { System.err.println("CRASH " + t + "\n" + x); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		btn(0, 120); Thread.sleep(400); btn(0, 120); Thread.sleep(600);
		for (int i = 0; i < 2; i++) { ControlsLayout.Btn b = null; S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); }
		btn(0, 120);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null && Game.levels[Game.currentLevel] != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2000); System.out.println("world ready after " + (System.currentTimeMillis() - w0) / 1000 + "s");
		Level lv = Game.levels[Game.currentLevel];
		int px = Game.player.x >> 4, py = Game.player.y >> 4, tx = -1, ty = -1, best = 1 << 30;
		for (int y = 1; y < lv.h - 1; y++) for (int x = 1; x < lv.w - 1; x++)
			if (lv.getTile(x, y).name.equalsIgnoreCase("Tree") && lv.getTile(x - 1, y).mayPass(lv, x - 1, y, Game.player)) {
				int d = (x - px) * (x - px) + (y - py) * (y - py); if (d < best) { best = d; tx = x; ty = y; } }
		System.out.println("player tile " + px + "," + py + " nearest tree " + tx + "," + ty);
		Game.player.x = (tx - 1) * 16 + 8; Game.player.y = ty * 16 + 8;
		Thread.sleep(300);
		// face right (towards the tree) with the d-pad, then punch with the ATTACK button
		for (int ms : new int[] {80, 250, 600}) {
			S.down(1, L.dpadCx + 0.8f * L.dpadR, L.dpadCy); Thread.sleep(ms); S.up(1); Thread.sleep(300);
			System.out.println("pressed right for " + ms + "ms -> dir=" + Game.player.dir + " pos=" + Game.player.x + "," + Game.player.y);
			if (Game.player.dir.toString().equals("RIGHT")) break;
			S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(250); S.up(1); Thread.sleep(300); // turn away again
			Game.player.x = (tx - 1) * 16 + 8; Game.player.y = ty * 16 + 8;
		}
		System.out.println("tree before: " + lv.getTile(tx, ty).name + " data=" + lv.getData(tx, ty) + ", mode=" + minicraft.core.io.Settings.get("mode"));
		java.lang.reflect.Method git = Game.player.getClass().getDeclaredMethod("getInteractionTile"); git.setAccessible(true);
		Object pt = git.invoke(Game.player);
		System.out.println("player px=" + Game.player.x + "," + Game.player.y + " dir=" + Game.player.dir + " interactionTile=" + ((minicraft.gfx.Point) pt).x + "," + ((minicraft.gfx.Point) pt).y + " (tree at " + tx + "," + ty + ") activeItem=" + Game.player.activeItem);
		String[] patterns = {"slow taps (1/sec)", "fast taps (4/sec)", "holding"};
		for (int round = 0; round < 3; round++) {
			int hits = 0; long t0 = System.currentTimeMillis();
			while (lv.getTile(tx, ty).name.equalsIgnoreCase("Tree") && System.currentTimeMillis() - t0 < 25000) {
				if (round == 2) { ControlsLayout.Btn b = L.buttons.get(0); S.down(2, b.cx, b.cy); Thread.sleep(1500); S.up(2); }
				else { btn(0, 60); hits++; Thread.sleep(round == 0 ? 900 : 100); }
				if (hits % 5 == 0 || round == 2) System.out.println("  " + patterns[round] + ": hits=" + hits + " tree=" + lv.getTile(tx, ty).name + " damage=" + lv.getData(tx, ty));
				if (round == 2) break;
			}
			System.out.println(patterns[round] + " -> tree is now " + lv.getTile(tx, ty).name + " after " + hits + " taps, " + (System.currentTimeMillis() - t0) / 1000 + "s");
			if (!lv.getTile(tx, ty).name.equalsIgnoreCase("Tree")) break;
		}
		System.exit(0);
	}
}
