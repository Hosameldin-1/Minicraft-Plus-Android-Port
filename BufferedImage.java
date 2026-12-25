package minicraft.compat.awt.image;

import minicraft.compat.awt.Graphics2D;

public class BufferedImage {
	public static final int TYPE_INT_RGB = 1, TYPE_INT_ARGB = 2, TYPE_BYTE_GRAY = 10;
	private final int w, h, type;
	private final int[] ip;
	private final byte[] bp;
	private final WritableRaster raster;

	public BufferedImage(int w, int h, int type) {
		if (w <= 0 || h <= 0) throw new IllegalArgumentException("Width (" + w + ") and height (" + h + ") cannot be <= 0");
		this.w = w; this.h = h; this.type = type;
		if (type == TYPE_BYTE_GRAY) { bp = new byte[w * h]; ip = null; raster = new WritableRaster(new DataBufferByte(bp)); }
		else if (type == TYPE_INT_RGB || type == TYPE_INT_ARGB) { ip = new int[w * h]; bp = null; raster = new WritableRaster(new DataBufferInt(ip)); }
		else throw new IllegalArgumentException("Unsupported image type " + type);
	}

	public int getWidth() { return w; }
	public int getHeight() { return h; }
	public int getType() { return type; }
	public int[] intPixels() { return ip; }
	public byte[] bytePixels() { return bp; }
	public WritableRaster getRaster() { return raster; }
	public Graphics2D createGraphics() { return new Graphics2D(this); }

	public int getRGB(int x, int y) {
		int i = y * w + x;
		if (type == TYPE_BYTE_GRAY) { int g = bp[i] & 255; return 0xFF000000 | (g << 16) | (g << 8) | g; }
		return type == TYPE_INT_RGB ? 0xFF000000 | ip[i] : ip[i];
	}

	public int[] getRGB(int sx, int sy, int rw, int rh, int[] out, int off, int scan) {
		if (out == null) out = new int[off + rh * scan];
		for (int y = 0; y < rh; y++)
			for (int x = 0; x < rw; x++) out[off + y * scan + x] = getRGB(sx + x, sy + y);
		return out;
	}

	public void setRGB(int x, int y, int argb) {
		int i = y * w + x;
		if (type == TYPE_BYTE_GRAY) bp[i] = (byte) (((argb >> 16 & 255) * 299 + (argb >> 8 & 255) * 587 + (argb & 255) * 114) / 1000);
		else ip[i] = type == TYPE_INT_RGB ? argb & 0xFFFFFF : argb;
	}
}
