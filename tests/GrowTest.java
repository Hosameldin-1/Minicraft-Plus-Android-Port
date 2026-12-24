import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.core.Game;
import minicraft.core.Updater;
import minicraft.level.Level;
import minicraft.level.tile.Tiles;
import java.util.*;

public class GrowTest {
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; } public void log(int l, String t, String m) { if (l >= 4) System.err.println("[" + t + "] " + m); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		ControlsLayout.Btn b = L.buttons.get(0);
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(400); S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(600);
		for (int i = 0; i < 2; i++) { S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); }
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2000);
		Level lv = Game.levels[Game.currentLevel];
		int px = Game.player.x >> 4, py = Game.player.y >> 4;
		List<int[]> spots = new ArrayList<>();
		for (int dy = -20; dy <= 20 && spots.size() < 40; dy++) for (int dx = -20; dx <= 20 && spots.size() < 40; dx++)
			if ((dx * dx + dy * dy) > 36 && lv.getTile(px + dx, py + dy).name.equalsIgnoreCase("Grass")) spots.add(new int[] {px + dx, py + dy});
		for (int[] s : spots) { lv.setTile(s[0], s[1], Tiles.get("Tree Sapling")); lv.setData(s[0], s[1], 0); }
		System.out.println("planted " + spots.size() + " saplings 6-20 tiles from the player");
		Updater.gamespeed = 20; // run 20x faster so the test does not take half an hour
		// measure achieved game ticks per real second via tickCount increments
		long ticksDone = 0; int last = Updater.tickCount; long start = System.nanoTime(); List<Double> doneAt = new ArrayList<>(); Set<Integer> grown = new HashSet<>();
		while (grown.size() < spots.size() && (System.nanoTime() - start) < 240e9) {
			Thread.sleep(20);
			int cur = Updater.tickCount; if (cur >= last) ticksDone += cur - last; last = cur;
			for (int i = 0; i < spots.size(); i++) if (!grown.contains(i) && lv.getTile(spots.get(i)[0], spots.get(i)[1]).name.equalsIgnoreCase("Tree")) { grown.add(i); doneAt.add(ticksDone / 60.0); }
		}
		Collections.sort(doneAt);
		System.out.printf("grown: %d of %d%n", grown.size(), spots.size());
		System.out.printf("game time until grown (seconds at normal speed): fastest %.0f, median %.0f, slowest %.0f%n", doneAt.get(0), doneAt.get(doneAt.size() / 2), doneAt.get(doneAt.size() - 1));
		System.exit(0);
	}
}
