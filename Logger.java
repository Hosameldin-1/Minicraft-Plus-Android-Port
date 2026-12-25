package org.tinylog;
public final class Logger {
	private Logger() {}
	public static TaggedLogger tag(String t) { return new TaggedLogger(t); }
	public static TaggedLogger tags(String... t) { return new TaggedLogger(t != null && t.length > 0 ? t[0] : ""); }
	public static void error(Object m) { tag("").error(m); }
	public static void error(Throwable t) { tag("").error(t); }
	public static void error(Throwable t, String m, Object... a) { tag("").error(t, m, a); }
	public static void warn(Object m) { tag("").warn(m); }
	public static void info(Object m) { tag("").info(m); }
	public static void debug(Object m) { tag("").debug(m); }
}
