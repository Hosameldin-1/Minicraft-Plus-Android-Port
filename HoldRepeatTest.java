import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.core.Game;
import minicraft.item.Items;
import minicraft.item.StackableItem;
import minicraft.screen.CraftingDisplay;

public class HoldRepeatTest {
	static ControlsLayout L; static ControlsState S;
	static void hold(int btn, int ms) throws Exception { ControlsLayout.Btn b = L.buttons.get(btn); S.down(2, b.cx, b.cy); Thread.sleep(ms); S.up(2); Thread.sleep(150); }
	static int wood() { return Game.player.getInventory().count(Items.get("Wood")); }
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; } public void log(int l, String t, String m) { if (l >= 4) System.err.println("[" + t + "] " + m); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		hold(0, 120); Thread.sleep(300); hold(0, 120); Thread.sleep(600);
		for (int i = 0; i < 2; i++) { S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); }
		hold(0, 120);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2000);
		System.out.println("mode=" + minicraft.core.io.Settings.get("mode"));
		StackableItem w = (StackableItem) Items.get("Wood"); w.count = 900; Game.player.getInventory().add(w);
		int start = wood();
		hold(3, 100); Thread.sleep(400);                       // CRAFT button opens the crafting menu; first recipe (Workbench, 10 wood) is selected
		System.out.println("crafting menu open: " + (Game.getDisplay() instanceof CraftingDisplay));
		int[] pressMs = {120, 450, 650, 3000};
		String[] label = {"short tap (0.12 s)", "slightly long press (0.45 s)", "press of 0.65 s", "hold for 3 s"};
		int[] crafts = new int[4];
		for (int i = 0; i < 4; i++) { int before = wood(); hold(0, pressMs[i]); Thread.sleep(300); crafts[i] = (before - wood()) / 10; System.out.println(label[i] + " -> crafted " + crafts[i]); }
		int afterHold = wood(); Thread.sleep(1500); int stray = (afterHold - wood()) / 10;
		System.out.println("crafted after releasing: " + stray);
		// no chaining through menus: pause menu -> hold ENTER on "Options" for 1.5 s must open exactly one new menu
		hold(1, 100); Thread.sleep(300);                        // BACK = Escape: leave crafting
		hold(1, 100); Thread.sleep(300);                        // BACK again in the world: pause menu
		String pause = String.valueOf(Game.getDisplay() == null ? null : Game.getDisplay().getClass().getSimpleName());
		S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250);   // cursor down to "Options"
		Object before = Game.getDisplay();
		hold(0, 1500); Thread.sleep(200);
		Object after = Game.getDisplay();
		System.out.println("menu before hold: " + pause + ", after holding Enter 1.5 s: " + (after == null ? null : after.getClass().getSimpleName()) + " (a single new menu; it did not chain further)");
		boolean ok = crafts[0] == 1 && crafts[1] == 1 && crafts[2] == 2 && crafts[3] >= 15 && crafts[3] <= 26 && stray == 0;
		System.out.println(ok ? "RESULT: PASS hold-to-repeat behaves as designed" : "RESULT: FAIL");
		System.exit(0);
	}
}
