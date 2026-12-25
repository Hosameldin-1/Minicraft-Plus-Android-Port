package app.minicraftplus.android;

import minicraft.compat.awt.event.KeyEvent;
import minicraft.core.Game;
import minicraft.core.io.InputHandler;

/** Feeds key events into the game's own InputHandler (the same path a desktop keyboard would use). */
public final class KeyBridge {
	private KeyBridge() {}

	public static void key(int vk, boolean down) {
		InputHandler in = Game.input;
		if (in == null || vk == 0) return;
		KeyEvent e = new KeyEvent(null, down ? KeyEvent.KEY_PRESSED : KeyEvent.KEY_RELEASED, System.currentTimeMillis(), 0, vk, (char) 0);
		try {
			if (down) in.keyPressed(e); else in.keyReleased(e);
		} catch (RuntimeException ignored) { /* never let input crash the UI thread */ }
	}

	public static void typed(char c) {
		InputHandler in = Game.input;
		if (in == null) return;
		try {
			in.keyTyped(new KeyEvent(null, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, 0, c));
		} catch (RuntimeException ignored) {}
	}

	/** Press and release (used for one-shot actions such as auto-save and pause). */
	public static void tap(int vk) { key(vk, true); try { Thread.sleep(80); } catch (InterruptedException ignored) {} key(vk, false); }
}
