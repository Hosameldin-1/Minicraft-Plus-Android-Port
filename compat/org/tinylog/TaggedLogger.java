package org.tinylog;

import minicraft.compat.Platform;

public class TaggedLogger {
	private final String tag;
	TaggedLogger(String tag) { this.tag = tag == null ? "" : tag; }

	private static String fmt(Object msg, Object... args) {
		String m = String.valueOf(msg);
		if (args == null || args.length == 0) return m;
		StringBuilder sb = new StringBuilder();
		int ai = 0, i = 0;
		while (i < m.length()) {
			if (i + 1 < m.length() && m.charAt(i) == '{' && m.charAt(i + 1) == '}' && ai < args.length) { sb.append(args[ai++]); i += 2; }
			else sb.append(m.charAt(i++));
		}
		return sb.toString();
	}
	private void out(int lvl, Throwable t, Object msg, Object... args) {
		String s = fmt(msg, args);
		if (t != null) { java.io.StringWriter sw = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(sw)); s += "\n" + sw; }
		try { Platform.host.log(lvl, tag, s); } catch (Throwable ignored) {}
	}
	public void trace(Object m) { out(0, null, m); }
	public void trace(String m, Object... a) { out(0, null, m, a); }
	public void debug(Throwable t, String m, Object... a) { out(1, t, m, a); }
	public void trace(Throwable t, String m, Object... a) { out(0, t, m, a); }
	public void info(Throwable t, String m, Object... a) { out(2, t, m, a); }
	public void debug(Object m) { out(1, null, m); }
	public void debug(String m, Object... a) { out(1, null, m, a); }
	public void info(Object m) { out(2, null, m); }
	public void info(String m, Object... a) { out(2, null, m, a); }
	public void warn(Object m) { out(3, null, m); }
	public void warn(String m, Object... a) { out(3, null, m, a); }
	public void warn(Throwable t) { out(3, t, "Warning"); }
	public void warn(Throwable t, String m, Object... a) { out(3, t, m, a); }
	public void error(Object m) { out(4, null, m); }
	public void error(String m, Object... a) { out(4, null, m, a); }
	public void error(Throwable t) { out(4, t, "Error"); }
	public void error(Throwable t, String m, Object... a) { out(4, t, m, a); }
}
