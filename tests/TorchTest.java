import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.compat.PngCodec;
import minicraft.core.Game;
import minicraft.level.Level;
import minicraft.level.tile.Tiles;
import java.nio.file.*;

public class TorchTest {
	static volatile int[] last; static volatile int lw, lh;
	static void shot(String n) throws Exception { Files.write(Paths.get(n), PngCodec.encodeRgb(last.clone(), lw, lh)); }
	static double lum(int[] px, int w, int cx, int cy, int r) { double s = 0; int n = 0; for (int y = cy - r; y <= cy + r; y++) for (int x = cx - r; x <= cx + r; x++) { if (x < 0 || y < 0 || x >= w || y >= lh) continue; int p = px[y * w + x]; s += ((p >> 16 & 255) + (p >> 8 & 255) + (p & 255)) / 3.0; n++; } return s / Math.max(1, n); }
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; }
			public void presentFrame(int[] px, int w, int h) { last = px; lw = w; lh = h; }
			public void log(int l, String t, String m) { if (l >= 3) System.err.println("[" + t + "] " + m); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		ControlsLayout.Btn b = L.buttons.get(0);
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(400); S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2); Thread.sleep(600);
		S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250);
		S.down(2, b.cx, b.cy); Thread.sleep(120); S.up(2);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2500);
		Level lv = Game.levels[Game.currentLevel];
		int px = Game.player.x >> 4, py = Game.player.y >> 4;
		// find a plain walkable tile 5-11 tiles to the right (grass, sand or dirt: it depends on the random world)
		int tx = -1, ty = -1; short under = 0;
		for (int dx = 5; dx <= 11 && tx < 0; dx++) for (int dy = -4; dy <= 4; dy++) {
			String n = lv.getTile(px + dx, py + dy).name;
			if (n.equalsIgnoreCase("Grass") || n.equalsIgnoreCase("Sand") || n.equalsIgnoreCase("Dirt")) { tx = px + dx; ty = py + dy; under = lv.getTile(tx, ty).id; break; }
		}
		if (tx < 0) { System.out.println("no suitable tile near the spawn point in this random world - rerun"); System.exit(2); }
		System.out.println("player " + px + "," + py + " torch tile " + tx + "," + ty);
		minicraft.core.Updater.setTime(minicraft.core.Updater.Time.Night.tickTime); Thread.sleep(1500);
		int sx = lw / 2 + (tx * 16 + 8 - Game.player.x), sy = (lh - 8) / 2 + (ty * 16 + 8 - Game.player.y); System.out.println("torch on screen at " + sx + "," + sy);
		Thread.sleep(500); int[] before = last.clone(); double lb = lum(before, lw, sx, sy, 20); shot(out + "/torch_before.png");
		short grass = under;
		lv.setTile(tx, ty, Tiles.get((short) 57)); lv.setData(tx, ty, grass);
		System.out.println("placed: tile=" + lv.getTile(tx, ty).name + " radius=" + lv.getTile(tx, ty).getLightRadius(lv, tx, ty));
		Thread.sleep(1500); int[] after = last.clone(); double la = lum(after, lw, sx, sy, 20); shot(out + "/torch_after.png");
		System.out.printf("brightness around torch (40x40px): before=%.1f after=%.1f%n", lb, la);
		System.out.println("mode=" + minicraft.core.io.Settings.get("mode") + " level=" + Game.currentLevel + " tickCount=" + minicraft.core.Updater.tickCount);
		if (lb > 60) { System.out.println("RESULT: INCONCLUSIVE - the scene was not dark before placing the torch (is the world in creative mode?)"); System.exit(2); }
		System.out.println(la > lb + 40 ? "RESULT: PASS torch lights its surroundings" : "RESULT: FAIL torch made no visible difference");
		System.exit(0);
	}
}
