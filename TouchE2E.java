import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.compat.PngCodec;
import minicraft.core.Game;
import java.nio.file.*;

public class TouchE2E {
	static volatile int[] last; static volatile int lw, lh; static ControlsLayout L; static ControlsState S;
	static void shot(String n) throws Exception { Files.write(Paths.get(n), PngCodec.encodeRgb(last.clone(), lw, lh)); System.out.println("shot " + n); }
	static void dpad(float ax, float ay, int ms) throws Exception { S.down(1, L.dpadCx + ax * L.dpadR, L.dpadCy + ay * L.dpadR); Thread.sleep(ms); S.up(1); Thread.sleep(250); }
	static void btn(int i, int ms) throws Exception { ControlsLayout.Btn b = L.buttons.get(i); S.down(2, b.cx, b.cy); Thread.sleep(ms); S.up(2); Thread.sleep(300); }
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		int W = 2400, H = 1080; // simulated phone
		int scale = Math.max(1, Math.round(H / 192f));
		Platform.logicalHeight = Math.max(128, H / scale); Platform.logicalWidth = Math.max(Platform.logicalHeight * 4 / 3, W / scale);
		System.out.println("logical " + Platform.logicalWidth + "x" + Platform.logicalHeight + " scale " + scale);
		L = ControlsLayout.compute(W, H, 420f, 100, 0, 0, 0);
		S = new ControlsState(new ControlsState.Sink() {
			public void key(int vk, boolean d) { KeyBridge.key(vk, d); }
			public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() {
			public void presentFrame(int[] px, int w, int h) { last = px; lw = w; lh = h; }
			public String resourceDir() { return res; }
			public void log(int l, String t, String m) { if (l >= 4) System.err.println("[" + t + "] " + m); }
			public void showCrash(String t, String x, boolean f) { System.err.println("CRASH " + t + "\n" + x); } };
		com.studiohartman.jamepad.ControllerManager.virtualControllers = 1;
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000); shot(out + "/t1_title.png");
		btn(0, 120);                                   // ATTACK = select "Play"
		Thread.sleep(400); btn(0, 120);                // select "New World"
		Thread.sleep(600); shot(out + "/t2_worldgen.png");
		dpad(0, 0.8f, 120); dpad(0, 0.8f, 120);        // D-pad down, down -> "Create World"
		btn(0, 120);                                   // ATTACK = create
		Thread.sleep(14000); shot(out + "/t3_spawn.png");
		dpad(0.8f, 0, 1500); shot(out + "/t4_walked_right.png");
		dpad(0.7f, 0.7f, 1200); shot(out + "/t5_diagonal.png");
		btn(2, 120); Thread.sleep(500); shot(out + "/t6_menu_btn.png"); btn(1, 120); // MENU opens inventory; BACK closes
		btn(3, 120); Thread.sleep(500); shot(out + "/t7_craft_btn.png");
		System.out.println("alive; player=" + (Game.player != null));
		System.exit(0);
	}
}
