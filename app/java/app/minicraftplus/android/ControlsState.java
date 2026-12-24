package app.minicraftplus.android;

import minicraft.compat.awt.event.KeyEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Multi-touch state machine: turns touch points into held keys (pure Java, testable on a desktop JVM). */
public final class ControlsState {
	public interface Sink { void key(int vk, boolean down); void toggleKeyboard(); void haptic(); }

	private final Sink sink;
	private ControlsLayout layout;
	private final Map<Integer, float[]> pointers = new HashMap<>();   // id -> {x, y}
	private int dpadPointer = -1;
	private final Set<Integer> held = new HashSet<>();                 // virtual keys currently held
	private final Set<Integer> heldButtons = new HashSet<>();          // button indices currently pressed (for drawing + edges)
	public float knobX, knobY;                                         // normalised d-pad knob offset, -1..1
	public boolean dpadActive;

	public ControlsState(Sink sink, ControlsLayout layout) { this.sink = sink; this.layout = layout; }

	public synchronized void setLayout(ControlsLayout l) { releaseAll(); layout = l; }
	public synchronized boolean isPressed(int buttonIndex) { return heldButtons.contains(buttonIndex); }

	public synchronized void down(int id, float x, float y) {
		pointers.put(id, new float[] {x, y});
		if (dpadPointer < 0 && inDpadZone(x, y)) dpadPointer = id;
		recompute();
	}

	public synchronized void move(int id, float x, float y) {
		float[] p = pointers.get(id);
		if (p == null) return;
		p[0] = x; p[1] = y;
		recompute();
	}

	public synchronized void up(int id) {
		pointers.remove(id);
		if (dpadPointer == id) dpadPointer = -1;
		recompute();
	}

	public synchronized void releaseAll() {
		pointers.clear();
		dpadPointer = -1;
		recompute();
	}

	private boolean inDpadZone(float x, float y) {
		float dx = x - layout.dpadCx, dy = y - layout.dpadCy, r = layout.dpadR * 1.45f;
		return dx * dx + dy * dy <= r * r;
	}

	private void recompute() {
		Set<Integer> want = new HashSet<>();
		Set<Integer> buttons = new HashSet<>();
		dpadActive = false; knobX = knobY = 0;
		if (dpadPointer >= 0 && pointers.containsKey(dpadPointer)) {
			float[] p = pointers.get(dpadPointer);
			float R = layout.dpadR, dx = (p[0] - layout.dpadCx) / R, dy = (p[1] - layout.dpadCy) / R;
			float len = (float) Math.sqrt(dx * dx + dy * dy);
			dpadActive = true;
			if (len > 1f) { dx /= len; dy /= len; }
			knobX = dx; knobY = dy;
			if (len > 0.18f) {
				if (dx < -0.33f) want.add(KeyEvent.VK_LEFT);
				if (dx > 0.33f) want.add(KeyEvent.VK_RIGHT);
				if (dy < -0.33f) want.add(KeyEvent.VK_UP);
				if (dy > 0.33f) want.add(KeyEvent.VK_DOWN);
			}
		}
		for (Map.Entry<Integer, float[]> e : pointers.entrySet()) {
			if (e.getKey() == dpadPointer) continue;
			float[] p = e.getValue();
			int best = -1; float bestD = Float.MAX_VALUE;
			for (int i = 0; i < layout.buttons.size(); i++) {
				ControlsLayout.Btn b = layout.buttons.get(i);
				if (!b.hit(p[0], p[1], 1.18f)) continue;
				float dx = p[0] - b.cx, dy = p[1] - b.cy, d = (dx * dx + dy * dy) / (b.r * b.r);
				if (d < bestD) { bestD = d; best = i; }
			}
			if (best >= 0) buttons.add(best);
		}
		boolean pressedNow = false;
		for (int i : buttons) {
			if (!heldButtons.contains(i)) pressedNow = true;
			int vk = layout.buttons.get(i).vk;
			if (vk == ControlsLayout.KB_TOGGLE) { if (!heldButtons.contains(i)) sink.toggleKeyboard(); }
			else want.add(vk);
		}
		heldButtons.clear(); heldButtons.addAll(buttons);
		// Releases first so a quick re-press is seen as a new click, then presses.
		for (Integer vk : new HashSet<>(held)) if (!want.contains(vk)) { held.remove(vk); sink.key(vk, false); }
		boolean newKey = false;
		for (Integer vk : want) if (!held.contains(vk)) { held.add(vk); sink.key(vk, true); newKey = true; }
		if (pressedNow || newKey) sink.haptic();
	}
}
