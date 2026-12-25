import app.minicraftplus.android.*;
import java.awt.*; import java.awt.image.BufferedImage; import java.util.*; import java.util.List;
public class ControlsTest {
	public static void main(String[] a) throws Exception {
		String od = a.length > 0 ? a[0] : System.getProperty("java.io.tmpdir");
		// name, w, h, dpi, safeL, safeT, safeR, safeB
		Object[][] dev = {
			{"phone20x9_1080p", 2400, 1080, 420f, 100, 0, 0, 0},
			{"phone16x9_720p", 1280, 720, 320f, 0, 0, 0, 0},
			{"small_480x320", 800, 480, 240f, 0, 0, 0, 0},
			{"tablet10_2560x1600", 2560, 1600, 280f, 0, 0, 0, 40},
			{"foldable_inner_2176x1812", 2176, 1812, 380f, 0, 0, 0, 0},
			{"ultra_dense_1440x3200", 3200, 1440, 560f, 90, 0, 90, 0}};
		for (Object[] d : dev) {
			int w = (Integer) d[1], h = (Integer) d[2]; float dpi = (Float) d[3];
			ControlsLayout L = ControlsLayout.compute(w, h, dpi, (Integer) d[4], (Integer) d[5], (Integer) d[6], (Integer) d[7]);
			// sanity: inside screen, no overlaps
			String problems = "";
			float R = L.dpadR;
			if (L.dpadCx - R < (Integer) d[4] || L.dpadCy + R > h - (Integer) d[7]) problems += " dpad-out;";
			for (int i = 0; i < L.buttons.size(); i++) {
				ControlsLayout.Btn b = L.buttons.get(i);
				if (b.cx - b.r < 0 || b.cx + b.r > w || b.cy - b.r < 0 || b.cy + b.r > h) problems += " " + b.label + "-offscreen;";
				for (int j = i + 1; j < L.buttons.size(); j++) { ControlsLayout.Btn c = L.buttons.get(j);
					float dd = (float) Math.hypot(b.cx - c.cx, b.cy - c.cy); if (dd < b.r + c.r) problems += " overlap " + b.label + "/" + c.label + ";"; }
				if (Math.hypot(b.cx - L.dpadCx, b.cy - L.dpadCy) < b.r + R) problems += " " + b.label + "-hits-dpad;";
			}
			float mm = L.unit / dpi * 25.4f;
			System.out.printf("%-26s btn=%.1fmm (%dpx) dpad=%.1fmm  %s%n", d[0], mm, (int) L.unit, 2 * R / dpi * 25.4f, problems.isEmpty() ? "OK" : "PROBLEMS:" + problems);
			BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = img.createGraphics(); g.setColor(new Color(40, 90, 50)); g.fillRect(0, 0, w, h);
			g.setColor(new Color(255, 255, 255, 120)); g.setStroke(new BasicStroke(L.unit * 0.05f));
			g.draw(new java.awt.geom.Ellipse2D.Float(L.dpadCx - R, L.dpadCy - R, 2 * R, 2 * R));
			g.setFont(new Font("SansSerif", Font.BOLD, (int) (L.unit * 0.22f)));
			for (ControlsLayout.Btn b : L.buttons) { g.draw(new java.awt.geom.Ellipse2D.Float(b.cx - b.r, b.cy - b.r, 2 * b.r, 2 * b.r));
				FontMetrics fm = g.getFontMetrics(); g.drawString(b.label, b.cx - fm.stringWidth(b.label) / 2f, b.cy + fm.getAscent() / 3f); }
			javax.imageio.ImageIO.write(img, "png", new java.io.File(od + "/layout_" + d[0] + ".png"));
		}
		// ---- multi-touch simulation
		final List<String> log = new ArrayList<>();
		ControlsLayout L = ControlsLayout.compute(2400, 1080, 420f, 100, 0, 0, 0);
		ControlsState s = new ControlsState(new ControlsState.Sink() {
			public void key(int vk, boolean down) { log.add((down ? "+" : "-") + vk); }
			public void toggleKeyboard() { log.add("KB"); } public void haptic() {} }, L);
		s.down(1, L.dpadCx + L.dpadR * 0.8f, L.dpadCy);            // right
		ControlsLayout.Btn A = L.buttons.get(0);
		s.down(2, A.cx, A.cy);                                      // attack while moving
		s.move(1, L.dpadCx + L.dpadR * 0.8f, L.dpadCy - L.dpadR * 0.8f); // right+up (diagonal)
		s.move(1, L.dpadCx + L.dpadR * 3f, L.dpadCy + 500);         // dragged far outside: still dpad, now down+right
		s.up(2); s.up(1);
		s.down(3, L.buttons.get(6).cx, L.buttons.get(6).cy); s.up(3);   // keyboard button
		System.out.println("events: " + log + "\n(37L 38U 39R 40D 10ENTER)");
	}
}
