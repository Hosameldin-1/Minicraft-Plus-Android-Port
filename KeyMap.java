package app.minicraftplus.android;


/** Android key codes -> the AWT-style virtual key codes the game understands. */
final class KeyMap {
	private KeyMap() {}

	static int toVk(int kc) {
		if (kc >= android.view.KeyEvent.KEYCODE_A && kc <= android.view.KeyEvent.KEYCODE_Z) return 65 + (kc - android.view.KeyEvent.KEYCODE_A);
		if (kc >= android.view.KeyEvent.KEYCODE_0 && kc <= android.view.KeyEvent.KEYCODE_9) return 48 + (kc - android.view.KeyEvent.KEYCODE_0);
		if (kc >= android.view.KeyEvent.KEYCODE_F1 && kc <= android.view.KeyEvent.KEYCODE_F12) return 112 + (kc - android.view.KeyEvent.KEYCODE_F1);
		switch (kc) {
			case android.view.KeyEvent.KEYCODE_DPAD_UP: return 38;
			case android.view.KeyEvent.KEYCODE_DPAD_DOWN: return 40;
			case android.view.KeyEvent.KEYCODE_DPAD_LEFT: return 37;
			case android.view.KeyEvent.KEYCODE_DPAD_RIGHT: return 39;
			case android.view.KeyEvent.KEYCODE_DPAD_CENTER:
			case android.view.KeyEvent.KEYCODE_ENTER:
			case android.view.KeyEvent.KEYCODE_NUMPAD_ENTER:
			case android.view.KeyEvent.KEYCODE_BUTTON_A: return 10;
			case android.view.KeyEvent.KEYCODE_ESCAPE:
			case android.view.KeyEvent.KEYCODE_BACK:
			case android.view.KeyEvent.KEYCODE_BUTTON_B:
			case android.view.KeyEvent.KEYCODE_BUTTON_START: return 27;
			case android.view.KeyEvent.KEYCODE_BUTTON_X: return 88;   // X: menu / inventory
			case android.view.KeyEvent.KEYCODE_BUTTON_Y: return 90;   // Z: crafting
			case android.view.KeyEvent.KEYCODE_BUTTON_L1: return 86;  // V: pick up
			case android.view.KeyEvent.KEYCODE_BUTTON_R1: return 81;  // Q: drop
			case android.view.KeyEvent.KEYCODE_SPACE: return 32;
			case android.view.KeyEvent.KEYCODE_DEL: return 8;
			case android.view.KeyEvent.KEYCODE_FORWARD_DEL: return 127;
			case android.view.KeyEvent.KEYCODE_TAB: return 9;
			case android.view.KeyEvent.KEYCODE_SHIFT_LEFT:
			case android.view.KeyEvent.KEYCODE_SHIFT_RIGHT: return 16;
			case android.view.KeyEvent.KEYCODE_CTRL_LEFT:
			case android.view.KeyEvent.KEYCODE_CTRL_RIGHT: return 17;
			case android.view.KeyEvent.KEYCODE_ALT_LEFT:
			case android.view.KeyEvent.KEYCODE_ALT_RIGHT: return 18;
			case android.view.KeyEvent.KEYCODE_PAGE_UP: return 33;
			case android.view.KeyEvent.KEYCODE_PAGE_DOWN: return 34;
			case android.view.KeyEvent.KEYCODE_MOVE_HOME: return 36;
			case android.view.KeyEvent.KEYCODE_MOVE_END: return 35;
			case android.view.KeyEvent.KEYCODE_INSERT: return 155;
			case android.view.KeyEvent.KEYCODE_COMMA: return 44;
			case android.view.KeyEvent.KEYCODE_PERIOD: return 46;
			case android.view.KeyEvent.KEYCODE_MINUS: return 45;
			case android.view.KeyEvent.KEYCODE_EQUALS: return 61;
			case android.view.KeyEvent.KEYCODE_SLASH: return 47;
			case android.view.KeyEvent.KEYCODE_SEMICOLON: return 59;
			case android.view.KeyEvent.KEYCODE_BACKSLASH: return 92;
			case android.view.KeyEvent.KEYCODE_LEFT_BRACKET: return 91;
			case android.view.KeyEvent.KEYCODE_RIGHT_BRACKET: return 93;
			case android.view.KeyEvent.KEYCODE_GRAVE: return 192;
			case android.view.KeyEvent.KEYCODE_APOSTROPHE: return 222;
			default: return 0;
		}
	}

	static boolean isGamepadKey(int kc) {
		return (kc >= android.view.KeyEvent.KEYCODE_BUTTON_A && kc <= android.view.KeyEvent.KEYCODE_BUTTON_MODE)
			|| kc == android.view.KeyEvent.KEYCODE_DPAD_CENTER || kc == android.view.KeyEvent.KEYCODE_BACK;
	}
}
