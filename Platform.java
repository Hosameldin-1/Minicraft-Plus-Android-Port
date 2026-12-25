package minicraft.compat;

/** Bridge between the (platform independent) game core and the host (Android, or a headless test harness). */
public final class Platform {
	private Platform() {}

	public interface AudioSink {
		/** Blocking write of interleaved 16-bit stereo 44.1kHz samples. */
		void write(short[] pcm, int length);
		/** Stop/resume output (app in background, or sound turned off). */
		default void pause() {}
		default void resume() {}
	}

	public interface Host {
		void presentFrame(int[] rgbPixels, int w, int h);
		/** Directory that contains the extracted "assets" and "resources" folders. */
		String resourceDir();
		float refreshRate();
		AudioSink openAudio();
		void log(int level, String tag, String msg);
		void showCrash(String title, String text, boolean fatal);
		String getClipboard();
		void setClipboard(String s);
		void openUrl(String url);
		void saveScreenshot(byte[] png, String name);
		/** Called when the game wants a text field: show/hide the soft keyboard. */
		void setTextInputWanted(boolean wanted);
	}

	public static class NullHost implements Host {
		public void presentFrame(int[] p, int w, int h) {}
		public String resourceDir() { return "."; }
		public float refreshRate() { return 60; }
		public AudioSink openAudio() { return null; }
		public void log(int level, String tag, String msg) { System.err.println("[" + level + "][" + tag + "] " + msg); }
		public void showCrash(String t, String x, boolean f) { System.err.println("CRASH " + t + "\n" + x); }
		public String getClipboard() { return ""; }
		public void setClipboard(String s) {}
		public void openUrl(String u) {}
		public void saveScreenshot(byte[] png, String name) {}
		public void setTextInputWanted(boolean w) {}
	}

	public static volatile Host host = new NullHost();
	/** True while the app is in the background; the game loop idles. */
	public static volatile boolean paused = false;
	/** Logical screen size chosen by the host before the game starts (0 = use the default 288x192). */
	public static int logicalWidth = 0, logicalHeight = 0;
}
