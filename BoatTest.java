import app.minicraftplus.android.*;
import minicraft.compat.Platform;
import minicraft.core.Game;
import minicraft.item.Items;
import minicraft.item.StackableItem;
import minicraft.level.Level;
import minicraft.entity.Entity;
import minicraft.entity.vehicle.Boat;

public class BoatTest {
	static int boats(Level lv) { int n = 0; for (Entity e : lv.getEntityArray()) if (e instanceof Boat) n++; return n; }
	public static void main(String[] a) throws Exception {
		String out = a[0], res = a[1];
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState S = new ControlsState(new ControlsState.Sink() { public void key(int vk, boolean d) { KeyBridge.key(vk, d); } public void toggleKeyboard() {} public void haptic() {} }, L);
		Platform.host = new Platform.NullHost() { public String resourceDir() { return res; } public void log(int l, String t, String m) { if (l >= 4) System.err.println("[" + t + "] " + m); } };
		new Thread(() -> Game.main(new String[] {"--savedir", out + "/save"}), "game").start();
		Thread.sleep(5000);
		ControlsLayout.Btn atk = L.buttons.get(0);
		S.down(2, atk.cx, atk.cy); Thread.sleep(120); S.up(2); Thread.sleep(400); S.down(2, atk.cx, atk.cy); Thread.sleep(120); S.up(2); Thread.sleep(600);
		for (int i = 0; i < 2; i++) { S.down(1, L.dpadCx, L.dpadCy + 0.8f * L.dpadR); Thread.sleep(120); S.up(1); Thread.sleep(250); }
		S.down(2, atk.cx, atk.cy); Thread.sleep(120); S.up(2);
		long w0 = System.currentTimeMillis(); while (!(Game.getDisplay() == null && minicraft.core.Renderer.readyToRenderGameplay && Game.player != null) && System.currentTimeMillis() - w0 < 120000) Thread.sleep(250);
		Thread.sleep(2000);
		Level lv = Game.levels[Game.currentLevel];
		System.out.println("mode=" + minicraft.core.io.Settings.get("mode"));
		StackableItem boat = (StackableItem) Items.get("Boat"); boat.count = 3;
		Game.player.activeItem = boat;
		int b0 = boats(lv);
		for (int i = 0; i < 3; i++) { S.down(2, atk.cx, atk.cy); Thread.sleep(100); S.up(2); Thread.sleep(500); }   // place three boats with the ATTACK button
		int left = Game.player.activeItem == null ? 0 : ((StackableItem) Game.player.activeItem).count;
		System.out.println("boats placed: " + (boats(lv) - b0) + ", boats left in hand: " + left);
		int placed = boats(lv) - b0;
		System.out.println(placed >= 1 && left == 3 - placed ? "RESULT: PASS each placed boat uses up one from the stack" : "RESULT: FAIL boats are not consumed correctly");
		System.exit(0);
	}
}
