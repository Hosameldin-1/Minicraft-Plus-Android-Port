import minicraft.compat.Platform;
import minicraft.compat.PngCodec;
import minicraft.compat.awt.event.KeyEvent;
import minicraft.core.Game;
import java.io.*;
import java.nio.file.*;

public class Headless {
	static volatile int[] last; static volatile int lw, lh; static volatile long frames = 0;
	static void key(int vk, int holdMs) throws Exception {
		KeyEvent d = new KeyEvent(null, KeyEvent.KEY_PRESSED, 0, 0, vk, (char) 0);
		Game.input.keyPressed(d); Thread.sleep(holdMs);
		Game.input.keyReleased(new KeyEvent(null, KeyEvent.KEY_RELEASED, 0, 0, vk, (char) 0)); Thread.sleep(250);
	}
	static void shot(String name) throws Exception {
		int[] p = last.clone();
		Files.write(Paths.get(name), PngCodec.encodeRgb(p, lw, lh));
		System.out.println("shot " + name + " " + lw + "x" + lh + " frames=" + frames);
	}
	public static void main(String[] a) throws Exception {
		int W = Integer.parseInt(a[0]), H = Integer.parseInt(a[1]); String out = a[2], res = a[3];
		Platform.logicalWidth = W; Platform.logicalHeight = H;
		Platform.host = new Platform.NullHost() {
			public void presentFrame(int[] px, int w, int h) { last = px; lw = w; lh = h; frames++; }
			public String resourceDir() { return res; }
			public void log(int l, String t, String m) { if (l >= 3) System.err.println("[" + l + "][" + t + "] " + m); }
			public void showCrash(String t, String x, boolean f) { System.err.println("CRASH: " + t + "\n" + x); }
		};
		Files.createDirectories(Paths.get(out));
		Thread g = new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game");
		g.start();
		Thread.sleep(6000);
		shot(out + "/01_title.png");
		key(KeyEvent.VK_ENTER, 100); Thread.sleep(500); shot(out + "/02_play.png");
		key(KeyEvent.VK_ENTER, 100); Thread.sleep(800); shot(out + "/03_worldgen.png");
		for (char c : "Test".toCharArray()) { Game.input.keyTyped(new KeyEvent(null, KeyEvent.KEY_TYPED, 0, 0, 0, c)); Thread.sleep(200); }
		shot(out + "/03b_named.png");
		key(KeyEvent.VK_DOWN, 100); key(KeyEvent.VK_DOWN, 100); key(KeyEvent.VK_ENTER, 100); Thread.sleep(500);
		shot(out + "/04_generating.png");
		Thread.sleep(15000);
		shot(out + "/05_world.png");
		for (int i = 0; i < 3; i++) key(KeyEvent.VK_RIGHT, 400);
		shot(out + "/06_moved.png");
		key(KeyEvent.VK_X, 100); Thread.sleep(500); shot(out + "/07_inventory.png");
		key(KeyEvent.VK_ESCAPE, 100);
		minicraft.core.Updater.setTime(minicraft.core.Updater.Time.Night.tickTime); Thread.sleep(1500); shot(out + "/08_night.png");
		System.out.println("done; frames=" + frames);
		System.exit(0);
	}
}
