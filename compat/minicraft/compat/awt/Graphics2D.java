package minicraft.compat.awt;

import minicraft.compat.awt.image.BufferedImage;

/** Tiny software Graphics2D covering what the game uses (no anti-aliasing). */
public class Graphics2D {
	private final BufferedImage img;
	private final int w, h;
	private Color color = Color.WHITE, background = Color.BLACK;
	private Paint paint = null;
	private int alpha8 = 255;

	public Graphics2D(BufferedImage img) { this.img = img; w = img.getWidth(); h = img.getHeight(); }

	public void setColor(Color c) { color = c; paint = null; }
	public void setPaint(Paint p) { if (p instanceof Color) setColor((Color) p); else paint = p; }
	public void setBackground(Color c) { background = c; }
	public void setComposite(AlphaComposite c) { alpha8 = Math.round(Math.max(0f, Math.min(1f, c.alpha)) * 255); }
	public void dispose() {}

	/** Blends src (ARGB, alpha already combined with composite) onto the target pixel. */
	private void blend(int x, int y, int srcArgb, int extraAlpha8) {
		if (x < 0 || y < 0 || x >= w || y >= h) return;
		int sa = ((srcArgb >>> 24) * extraAlpha8 + 127) / 255;
		if (sa <= 0) return;
		int sr = (srcArgb >> 16) & 255, sg = (srcArgb >> 8) & 255, sb = srcArgb & 255;
		if (img.getType() == BufferedImage.TYPE_BYTE_GRAY) {
			byte[] b = img.bytePixels();
			int gray = (sr * 299 + sg * 587 + sb * 114) / 1000;
			int d = b[y * w + x] & 255;
			b[y * w + x] = (byte) ((gray * sa + d * (255 - sa) + 127) / 255);
			return;
		}
		int[] p = img.intPixels();
		int i = y * w + x, d = p[i];
		if (sa == 255) { p[i] = img.getType() == BufferedImage.TYPE_INT_RGB ? (srcArgb & 0xFFFFFF) : srcArgb; return; }
		int dr = (d >> 16) & 255, dg = (d >> 8) & 255, db = d & 255;
		int r = (sr * sa + dr * (255 - sa) + 127) / 255, g = (sg * sa + dg * (255 - sa) + 127) / 255, bl = (sb * sa + db * (255 - sa) + 127) / 255;
		int da = img.getType() == BufferedImage.TYPE_INT_ARGB ? Math.min(255, sa + ((d >>> 24) * (255 - sa) + 127) / 255) : 0;
		p[i] = (da << 24) | (r << 16) | (g << 8) | bl;
	}

	private void raw(int x, int y, int argb) {
		if (x < 0 || y < 0 || x >= w || y >= h) return;
		if (img.getType() == BufferedImage.TYPE_BYTE_GRAY) {
			img.bytePixels()[y * w + x] = (byte) (((argb >> 16 & 255) * 299 + (argb >> 8 & 255) * 587 + (argb & 255) * 114) / 1000);
		} else img.intPixels()[y * w + x] = img.getType() == BufferedImage.TYPE_INT_RGB ? (argb & 0xFFFFFF) : argb;
	}

	public void clearRect(int x, int y, int rw, int rh) {
		int c = background.getRGB();
		for (int yy = Math.max(0, y); yy < Math.min(h, y + rh); yy++)
			for (int xx = Math.max(0, x); xx < Math.min(w, x + rw); xx++) raw(xx, yy, c);
	}

	public void fillRect(int x, int y, int rw, int rh) {
		int c = color.getRGB();
		for (int yy = Math.max(0, y); yy < Math.min(h, y + rh); yy++)
			for (int xx = Math.max(0, x); xx < Math.min(w, x + rw); xx++) blend(xx, yy, c, alpha8);
	}

	public void drawRect(int x, int y, int rw, int rh) {
		if (rw < 0 || rh < 0) return;
		drawLine(x, y, x + rw, y); drawLine(x, y + rh, x + rw, y + rh);
		drawLine(x, y, x, y + rh); drawLine(x + rw, y, x + rw, y + rh);
	}

	public void drawLine(int x0, int y0, int x1, int y1) {
		int c = color.getRGB();
		int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0), sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1, err = dx + dy;
		while (true) {
			blend(x0, y0, c, alpha8);
			if (x0 == x1 && y0 == y1) break;
			int e2 = 2 * err;
			if (e2 >= dy) { err += dy; x0 += sx; }
			if (e2 <= dx) { err += dx; y0 += sy; }
		}
	}

	public void fillOval(int x, int y, int ow, int oh) {
		double cx = x + ow / 2.0, cy = y + oh / 2.0, rx = ow / 2.0, ry = oh / 2.0;
		RadialGradientPaint rg = paint instanceof RadialGradientPaint ? (RadialGradientPaint) paint : null;
		int c = color.getRGB();
		for (int yy = Math.max(0, y); yy < Math.min(h, y + oh); yy++) {
			double ny = (yy + 0.5 - cy) / ry;
			for (int xx = Math.max(0, x); xx < Math.min(w, x + ow); xx++) {
				double nx = (xx + 0.5 - cx) / rx;
				if (nx * nx + ny * ny > 1) continue;
				if (rg != null) {
					double ddx = xx + 0.5 - rg.cx, ddy = yy + 0.5 - rg.cy;
					float t = (float) (Math.sqrt(ddx * ddx + ddy * ddy) / rg.radius);
					blend(xx, yy, rg.colorAt(Math.min(1f, t)), alpha8);
				} else blend(xx, yy, c, alpha8);
			}
		}
	}

	public boolean drawImage(BufferedImage src, Object op, int x, int y) {
		int sw = src.getWidth(), sh = src.getHeight();
		int[] sp = new int[sw * sh];
		src.getRGB(0, 0, sw, sh, sp, 0, sw);
		for (int yy = 0; yy < sh; yy++)
			for (int xx = 0; xx < sw; xx++) blend(x + xx, y + yy, sp[yy * sw + xx], alpha8);
		return true;
	}
}
