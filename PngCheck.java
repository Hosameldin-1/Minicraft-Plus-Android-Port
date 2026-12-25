import minicraft.compat.PngCodec;
import java.io.*; import java.nio.file.*; import java.util.stream.*;
public class PngCheck {
	public static void main(String[] a) throws Exception {
		int ok = 0, bad = 0, inter = 0;
		for (Path p : Files.walk(Paths.get(a[0])).filter(x -> x.toString().endsWith(".png")).collect(Collectors.toList())) {
			java.awt.image.BufferedImage ref = javax.imageio.ImageIO.read(p.toFile());
			PngCodec.Decoded d;
			try (InputStream in = Files.newInputStream(p)) { d = PngCodec.decode(in); } catch (Exception e) { System.out.println("FAIL " + p + " " + e); bad++; continue; }
			boolean same = d.width == ref.getWidth() && d.height == ref.getHeight();
			for (int y = 0; same && y < d.height; y++) for (int x = 0; x < d.width; x++) {
				int r = ref.getRGB(x, y), m = d.argb[y * d.width + x];
				if ((r >>> 24) == 0 && (m >>> 24) == 0) continue; // colour of fully transparent pixels is irrelevant
				if (r != m) { System.out.println("DIFF " + p + " at " + x + "," + y + " ref=" + Integer.toHexString(r) + " mine=" + Integer.toHexString(m)); same = false; break; }
			}
			if (same) ok++; else bad++;
		}
		System.out.println("PNG decode vs JDK ImageIO: ok=" + ok + " bad=" + bad);
	}
}
