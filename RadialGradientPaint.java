package minicraft.compat.awt;
public class RadialGradientPaint implements Paint {
	public final float cx, cy, radius; public final float[] fractions; public final Color[] colors;
	public RadialGradientPaint(float cx, float cy, float radius, float[] fractions, Color[] colors) {
		this.cx = cx; this.cy = cy; this.radius = radius; this.fractions = fractions; this.colors = colors;
	}
	/** Returns ARGB at normalised distance t (0..1), linearly interpolated between stops. */
	public int colorAt(float t) {
		if (t <= fractions[0]) return colors[0].getRGB();
		int n = fractions.length;
		if (t >= fractions[n - 1]) return colors[n - 1].getRGB();
		int i = 1;
		while (i < n - 1 && fractions[i] < t) i++;
		float f0 = fractions[i - 1], f1 = fractions[i];
		float k = f1 == f0 ? 0 : (t - f0) / (f1 - f0);
		int a = colors[i - 1].getRGB(), b = colors[i].getRGB(), out = 0;
		for (int s = 24; s >= 0; s -= 8) {
			int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
			out |= (Math.round(ca + (cb - ca) * k) & 255) << s;
		}
		return out;
	}
}
