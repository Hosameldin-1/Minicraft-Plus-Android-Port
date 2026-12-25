package minicraft.compat;

import java.io.*;
import java.util.zip.*;

/** Small dependency-free PNG decoder/encoder, identical on every platform. */
public final class PngCodec {
	private PngCodec() {}

	public static final class Decoded {
		public int width, height;
		public int[] argb;
	}

	public static Decoded decode(InputStream in) throws IOException {
		DataInputStream d = new DataInputStream(new BufferedInputStream(in));
		byte[] sig = new byte[8];
		d.readFully(sig);
		if ((sig[0] & 0xFF) != 0x89 || sig[1] != 'P' || sig[2] != 'N' || sig[3] != 'G') throw new IOException("Not a PNG");
		int w = 0, h = 0, depth = 0, ctype = 0, interlace = 0;
		byte[] plte = null, trns = null;
		ByteArrayOutputStream idat = new ByteArrayOutputStream();
		while (true) {
			int len;
			try { len = d.readInt(); } catch (EOFException e) { break; }
			byte[] type = new byte[4];
			d.readFully(type);
			byte[] data = new byte[len];
			d.readFully(data);
			d.readInt(); // crc
			String t = new String(type, "ISO-8859-1");
			if (t.equals("IHDR")) {
				DataInputStream hd = new DataInputStream(new ByteArrayInputStream(data));
				w = hd.readInt(); h = hd.readInt(); depth = hd.readUnsignedByte(); ctype = hd.readUnsignedByte();
				hd.readUnsignedByte(); hd.readUnsignedByte(); interlace = hd.readUnsignedByte();
			} else if (t.equals("PLTE")) plte = data;
			else if (t.equals("tRNS")) trns = data;
			else if (t.equals("IDAT")) idat.write(data);
			else if (t.equals("IEND")) break;
		}
		int channels;
		switch (ctype) { case 0: channels = 1; break; case 2: channels = 3; break; case 3: channels = 1; break;
			case 4: channels = 2; break; case 6: channels = 4; break; default: throw new IOException("Bad PNG color type"); }
		int bitsPP = channels * depth;
		int bpp = Math.max(1, bitsPP / 8);
		int[][] passes = interlace == 0 ? new int[][] {{0, 0, 1, 1}}
			: new int[][] {{0, 0, 8, 8}, {4, 0, 8, 8}, {0, 4, 4, 8}, {2, 0, 4, 4}, {0, 2, 2, 4}, {1, 0, 2, 2}, {0, 1, 1, 2}};
		int total = 0;
		for (int[] ps : passes) {
			int pw = (w - ps[0] + ps[2] - 1) / ps[2], ph = (h - ps[1] + ps[3] - 1) / ps[3];
			if (pw > 0 && ph > 0) total += ((pw * bitsPP + 7) / 8 + 1) * ph;
		}
		byte[] raw = new byte[total];
		Inflater inf = new Inflater();
		inf.setInput(idat.toByteArray());
		try {
			int off = 0;
			while (off < raw.length) {
				int n = inf.inflate(raw, off, raw.length - off);
				if (n == 0 && (inf.finished() || inf.needsInput())) break;
				off += n;
			}
		} catch (DataFormatException e) { throw new IOException(e); }
		finally { inf.end(); }
		int[] out = new int[w * h];
		int pos = 0;
		for (int[] ps : passes) {
			int pw = (w - ps[0] + ps[2] - 1) / ps[2], ph = (h - ps[1] + ps[3] - 1) / ps[3];
			if (pw <= 0 || ph <= 0) continue;
			int stride = (pw * bitsPP + 7) / 8;
			byte[] cur = new byte[stride], prev = new byte[stride];
			for (int y = 0; y < ph; y++) {
				int ft = raw[pos] & 0xFF;
				System.arraycopy(raw, pos + 1, cur, 0, stride);
				pos += stride + 1;
				for (int i = 0; i < stride; i++) {
					int a = i >= bpp ? cur[i - bpp] & 0xFF : 0, b = prev[i] & 0xFF, c = i >= bpp ? prev[i - bpp] & 0xFF : 0;
					int x = cur[i] & 0xFF;
					switch (ft) {
						case 1: x += a; break;
						case 2: x += b; break;
						case 3: x += (a + b) >> 1; break;
						case 4: { int pp = a + b - c, pa = Math.abs(pp - a), pb = Math.abs(pp - b), pc = Math.abs(pp - c);
							x += (pa <= pb && pa <= pc) ? a : (pb <= pc ? b : c); break; }
						default: break;
					}
					cur[i] = (byte) x;
				}
				for (int x = 0; x < pw; x++) out[(ps[1] + y * ps[3]) * w + ps[0] + x * ps[2]] = pixel(cur, x, depth, ctype, plte, trns);
				byte[] t = prev; prev = cur; cur = t;
			}
		}
		Decoded r = new Decoded();
		r.width = w; r.height = h; r.argb = out;
		return r;
	}

	private static int sample(byte[] row, int index, int depth) {
		if (depth == 8) return row[index] & 0xFF;
		if (depth == 16) return ((row[index * 2] & 0xFF) << 8) | (row[index * 2 + 1] & 0xFF);
		int perByte = 8 / depth, b = row[index / perByte] & 0xFF;
		int shift = 8 - depth * (index % perByte + 1);
		return (b >> shift) & ((1 << depth) - 1);
	}

	private static int to8(int v, int depth) {
		if (depth == 8) return v;
		if (depth == 16) return v >> 8;
		return v * 255 / ((1 << depth) - 1);
	}

	private static int pixel(byte[] row, int x, int depth, int ctype, byte[] plte, byte[] trns) {
		switch (ctype) {
			case 0: { int g = sample(row, x, depth); int a = 255;
				if (trns != null && trns.length >= 2 && g == (((trns[0] & 0xFF) << 8) | (trns[1] & 0xFF))) a = 0;
				int g8 = to8(g, depth); return (a << 24) | (g8 << 16) | (g8 << 8) | g8; }
			case 2: { int r = sample(row, x * 3, depth), g = sample(row, x * 3 + 1, depth), b = sample(row, x * 3 + 2, depth);
				int a = 255;
				if (trns != null && trns.length >= 6 && r == (((trns[0] & 0xFF) << 8) | (trns[1] & 0xFF))
					&& g == (((trns[2] & 0xFF) << 8) | (trns[3] & 0xFF)) && b == (((trns[4] & 0xFF) << 8) | (trns[5] & 0xFF))) a = 0;
				return (a << 24) | (to8(r, depth) << 16) | (to8(g, depth) << 8) | to8(b, depth); }
			case 3: { int i = sample(row, x, depth); int a = (trns != null && i < trns.length) ? trns[i] & 0xFF : 255;
				if (plte == null || i * 3 + 2 >= plte.length) return 0;
				return (a << 24) | ((plte[i * 3] & 0xFF) << 16) | ((plte[i * 3 + 1] & 0xFF) << 8) | (plte[i * 3 + 2] & 0xFF); }
			case 4: { int g = to8(sample(row, x * 2, depth), depth), a = to8(sample(row, x * 2 + 1, depth), depth);
				return (a << 24) | (g << 16) | (g << 8) | g; }
			default: { int r = to8(sample(row, x * 4, depth), depth), g = to8(sample(row, x * 4 + 1, depth), depth),
				b = to8(sample(row, x * 4 + 2, depth), depth), a = to8(sample(row, x * 4 + 3, depth), depth);
				return (a << 24) | (r << 16) | (g << 8) | b; }
		}
	}

	public static byte[] encodeRgb(int[] rgb, int w, int h) throws IOException {
		ByteArrayOutputStream raw = new ByteArrayOutputStream();
		for (int y = 0; y < h; y++) {
			raw.write(0);
			for (int x = 0; x < w; x++) { int p = rgb[y * w + x]; raw.write(p >> 16); raw.write(p >> 8); raw.write(p); }
		}
		Deflater def = new Deflater(6);
		def.setInput(raw.toByteArray()); def.finish();
		ByteArrayOutputStream z = new ByteArrayOutputStream();
		byte[] buf = new byte[8192];
		while (!def.finished()) z.write(buf, 0, def.deflate(buf));
		def.end();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
		ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
		DataOutputStream di = new DataOutputStream(ihdr);
		di.writeInt(w); di.writeInt(h); di.write(new byte[] {8, 2, 0, 0, 0});
		chunk(out, "IHDR", ihdr.toByteArray());
		chunk(out, "IDAT", z.toByteArray());
		chunk(out, "IEND", new byte[0]);
		return out.toByteArray();
	}

	private static void chunk(OutputStream o, String type, byte[] data) throws IOException {
		DataOutputStream d = new DataOutputStream(o);
		d.writeInt(data.length);
		byte[] t = type.getBytes("ISO-8859-1");
		d.write(t); d.write(data);
		CRC32 crc = new CRC32(); crc.update(t); crc.update(data);
		d.writeInt((int) crc.getValue());
	}
}
