package app.minicraftplus.android;

import java.io.*;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Copies the game's data files (assets/, resources/, pack.json, ...) out of the APK once, because the game walks them as normal files. */
final class AssetExtractor {
	private AssetExtractor() {}

	/** @return directory containing assets/ and resources/ */
	static File ensure(File filesDir, String apkPath, int versionCode) throws IOException {
		File dir = new File(filesDir, "gamefiles-" + versionCode);
		File marker = new File(dir, ".complete");
		if (marker.exists()) return dir;
		File[] old = filesDir.listFiles();
		if (old != null) for (File f : old) if (f.getName().startsWith("gamefiles-") && !f.equals(dir)) deleteRec(f);
		deleteRec(dir);
		dir.mkdirs();
		byte[] buf = new byte[32 * 1024];
		try (ZipFile zip = new ZipFile(apkPath)) {
			Enumeration<? extends ZipEntry> en = zip.entries();
			while (en.hasMoreElements()) {
				ZipEntry e = en.nextElement();
				String n = e.getName();
				if (e.isDirectory() || isApkInternal(n)) continue;
				File out = new File(dir, n);
				if (!out.getCanonicalPath().startsWith(dir.getCanonicalPath())) continue; // zip-slip guard
				out.getParentFile().mkdirs();
				try (InputStream in = zip.getInputStream(e); OutputStream os = new FileOutputStream(out)) {
					int r;
					while ((r = in.read(buf)) > 0) os.write(buf, 0, r);
				}
			}
		}
		new FileOutputStream(marker).close();
		return dir;
	}

	/** Everything in the APK that is game data (assets/, resources/ and the loose pack.json etc.) is extracted. */
	static boolean isApkInternal(String n) {
		return n.equals("classes.dex") || n.equals("AndroidManifest.xml") || n.equals("resources.arsc") || n.startsWith("META-INF/") || n.startsWith("res/");
	}

	private static void deleteRec(File f) {
		File[] c = f.listFiles();
		if (c != null) for (File x : c) deleteRec(x);
		f.delete();
	}
}
