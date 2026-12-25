package app.minicraftplus.android;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Tiny breadcrumb log (run-log.txt) that is flushed on every line, so it survives a hard crash. */
final class RunLog {
	private static File file;
	private static final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

	private RunLog() {}

	static synchronized void init(File dir) {
		file = new File(dir, "run-log.txt");
		File prev = new File(dir, "run-log-previous.txt");
		try {
			if (file.exists()) { prev.delete(); file.renameTo(prev); }
		} catch (Throwable ignored) {}
		log("=== new run: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + ", Android " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")");
	}

	static synchronized void log(String s) {
		if (file == null) return;
		try (FileWriter w = new FileWriter(file, true)) {
			w.write(fmt.format(new Date()) + " [" + Thread.currentThread().getName() + "] " + s + "\n");
		} catch (IOException ignored) {}
	}
}
