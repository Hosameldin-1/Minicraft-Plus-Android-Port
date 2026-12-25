package minicraft.compat.awt;
public final class AlphaComposite {
	public static final int SRC_OVER = 3;
	public final int rule; public final float alpha;
	private AlphaComposite(int r, float a) { rule = r; alpha = a; }
	public static AlphaComposite getInstance(int rule, float alpha) { return new AlphaComposite(rule, alpha); }
}
