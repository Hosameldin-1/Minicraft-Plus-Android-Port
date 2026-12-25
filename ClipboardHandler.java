package minicraft.core.io;

import minicraft.compat.Platform;

public final class ClipboardHandler {
	public void setClipboardContents(String string) { Platform.host.setClipboard(string); }
	public String getClipboardContents() { String s = Platform.host.getClipboard(); return s == null ? "" : s; }
}
