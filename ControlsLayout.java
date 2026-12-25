package app.minicraftplus.android;

import minicraft.compat.awt.event.KeyEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure geometry for the on-screen controls (no Android classes, so it can be unit-tested on a desktop JVM).
 * Everything is derived from the physical screen size / density, so buttons keep a comfortable physical size
 * (about 12 mm) on phones, foldables and tablets alike, and stay clear of notches and gesture areas.
 */
public final class ControlsLayout {
	public static final int KB_TOGGLE = -1;

	public static final class Btn {
		public final String label;
		public final int vk;
		public final float cx, cy, r;
		Btn(String label, int vk, float cx, float cy, float r) { this.label = label; this.vk = vk; this.cx = cx; this.cy = cy; this.r = r; }
		public boolean hit(float x, float y, float slack) { float dx = x - cx, dy = y - cy, rr = r * slack; return dx * dx + dy * dy <= rr * rr; }
	}

	public float dpadCx, dpadCy, dpadR, unit;
	public final List<Btn> buttons = new ArrayList<>();

	/** @param dpi physical density in dots per inch; safe* are the unusable edge insets (cutouts, system bars) in px. */
	public static ControlsLayout compute(int w, int h, float dpi, int safeL, int safeT, int safeR, int safeB) {
		ControlsLayout L = new ControlsLayout();
		float shortSide = Math.min(w, h);
		float minTouch = 48f * dpi / 160f;                       // Android's 48dp minimum touch target
		float b = Math.max(minTouch, 0.46f * dpi);               // ~11.7mm button diameter
		b = Math.min(b, 0.21f * shortSide);                      // never take over a small screen
		b = Math.max(b, Math.min(minTouch, 0.21f * shortSide));
		L.unit = b;
		float m = 0.22f * b;
		float left = safeL + m, right = w - safeR - m, top = safeT + m, bottom = h - safeB - m;

		// D-pad (left thumb)
		float D = Math.min(2.5f * b, 0.5f * shortSide);
		L.dpadR = D / 2f;
		L.dpadCx = left + L.dpadR;
		L.dpadCy = bottom - L.dpadR;

		// Action cluster (right thumb), 4 buttons in a diamond with the main action lowest/rightmost.
		float cx = right - 1.3f * b, cy = bottom - 1.0f * b;
		L.buttons.add(new Btn("ATTACK", KeyEvent.VK_ENTER, cx + 0.60f * b, cy + 0.35f * b, 0.66f * b)); // attack / select
		L.buttons.add(new Btn("BACK", KeyEvent.VK_ESCAPE, cx - 0.68f * b, cy + 0.58f * b, 0.50f * b)); // back / pause
		L.buttons.add(new Btn("MENU", KeyEvent.VK_X, cx + 0.22f * b, cy - 0.84f * b, 0.50f * b));      // inventory / interact
		L.buttons.add(new Btn("CRAFT", KeyEvent.VK_Z, cx - 1.28f * b, cy - 0.30f * b, 0.50f * b));     // crafting
		// Small utility buttons
		L.buttons.add(new Btn("GRAB", KeyEvent.VK_V, cx - 0.55f * b, cy - 1.75f * b, 0.36f * b));      // pick up furniture
		L.buttons.add(new Btn("DROP", KeyEvent.VK_Q, cx + 0.45f * b, cy - 1.95f * b, 0.36f * b));      // drop item
		L.buttons.add(new Btn("ABC", KB_TOGGLE, right - 0.36f * b, top + 0.36f * b, 0.36f * b));       // soft keyboard
		return L;
	}
}
