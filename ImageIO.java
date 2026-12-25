package minicraft.compat.imageio;

import minicraft.compat.PngCodec;
import minicraft.compat.Platform;
import minicraft.compat.awt.image.BufferedImage;

import java.io.*;

public final class ImageIO {
	private ImageIO() {}

	public static BufferedImage read(InputStream in) throws IOException {
		if (in == null) throw new IllegalArgumentException("input == null!");
		PngCodec.Decoded d = PngCodec.decode(in);
		BufferedImage img = new BufferedImage(d.width, d.height, BufferedImage.TYPE_INT_ARGB);
		System.arraycopy(d.argb, 0, img.intPixels(), 0, d.argb.length);
		return img;
	}

	public static BufferedImage read(File f) throws IOException {
		try (InputStream in = new FileInputStream(f)) { return read(in); }
	}

	public static boolean write(BufferedImage img, String format, File out) throws IOException {
		int[] rgb = new int[img.getWidth() * img.getHeight()];
		img.getRGB(0, 0, img.getWidth(), img.getHeight(), rgb, 0, img.getWidth());
		byte[] png = PngCodec.encodeRgb(rgb, img.getWidth(), img.getHeight());
		File parent = out.getParentFile();
		if (parent != null) parent.mkdirs();
		try (OutputStream o = new FileOutputStream(out)) { o.write(png); }
		Platform.host.saveScreenshot(png, out.getName());
		return true;
	}
}
