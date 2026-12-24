package minicraft.compat.awt;

public class Color implements Paint {
	public static final Color WHITE = new Color(255, 255, 255), BLACK = new Color(0, 0, 0), RED = new Color(255, 0, 0),
		GREEN = new Color(0, 255, 0), BLUE = new Color(0, 0, 255), GRAY = new Color(128, 128, 128),
		DARK_GRAY = new Color(64, 64, 64), LIGHT_GRAY = new Color(192, 192, 192), YELLOW = new Color(255, 255, 0),
		ORANGE = new Color(255, 200, 0), CYAN = new Color(0, 255, 255), MAGENTA = new Color(255, 0, 255), PINK = new Color(255, 175, 175);
	private final int argb;
	public Color(int rgb) { this.argb = 0xFF000000 | rgb; }
	public Color(int rgba, boolean hasAlpha) { this.argb = hasAlpha ? rgba : (0xFF000000 | rgba); }
	public Color(int r, int g, int b) { this(r, g, b, 255); }
	public Color(int r, int g, int b, int a) { argb = ((a & 255) << 24) | ((r & 255) << 16) | ((g & 255) << 8) | (b & 255); }
	public int getRGB() { return argb; }
	public int getRed() { return (argb >> 16) & 255; }
	public int getGreen() { return (argb >> 8) & 255; }
	public int getBlue() { return argb & 255; }
	public int getAlpha() { return argb >>> 24; }
}
