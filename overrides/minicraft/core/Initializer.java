package minicraft.core;

import minicraft.compat.Platform;
import minicraft.core.io.FileHandler;
import minicraft.core.io.Localization;
import minicraft.util.Logging;
import org.jetbrains.annotations.Nullable;

/** Android/headless version: no window; the host owns the screen and calls Game.main on a game thread. */
public class Initializer extends Game {
	private Initializer() {
	}

	static int fra, tik; // These store the number of frames and ticks in the previous second; used for fps, at least.

	public static int getCurFps() {
		return fra;
	}

	static void parseArgs(String[] args) {
		@Nullable
		String saveDir = null;
		for (int i = 0; i < args.length; i++) {
			if (args[i].equalsIgnoreCase("--savedir") && i + 1 < args.length) {
				i++;
				saveDir = args[i];
			} else if (args[i].equalsIgnoreCase("--debug-locale")) {
				Localization.isDebugLocaleEnabled = true;
			}
		}
		FileHandler.determineGameDir(saveDir);
	}

	/** Maximum catch-up ticks after a stall (e.g. returning from the background) to avoid a freeze. */
	private static final int MAX_CATCHUP_TICKS = 5;

	static void run() {
		long lastTick = System.nanoTime();
		long lastRender = System.nanoTime();
		double unprocessed = 0;
		int frames = 0;
		int ticks = 0;
		long lastTimer1 = System.currentTimeMillis();

		while (running) {
			if (Platform.paused) { // App is in the background: idle without burning battery.
				try { Thread.sleep(100); } catch (InterruptedException ignored) {}
				lastTick = lastRender = System.nanoTime();
				unprocessed = 0;
				continue;
			}
			long now = System.nanoTime();
			double nsPerTick = 1E9D / Updater.normSpeed;
			if (currentDisplay == null) nsPerTick /= Updater.gamespeed;
			unprocessed += (now - lastTick) / nsPerTick;
			lastTick = now;
			int caught = 0;
			while (unprocessed >= 1) {
				if (caught++ >= MAX_CATCHUP_TICKS) { unprocessed = 0; break; }
				ticks++;
				Updater.tick();
				unprocessed--;
			}

			now = System.nanoTime();
			if (now >= lastRender + 1E9D / MAX_FPS / 1.01) {
				frames++;
				lastRender = now;
				Renderer.render();
			}

			try {
				long curNano = System.nanoTime();
				long untilNextTick = (long) (lastTick + nsPerTick - curNano);
				long untilNextFrame = (long) (lastRender + 1E9D / MAX_FPS - curNano);
				if (untilNextTick > 1E3 && untilNextFrame > 1E3) {
					long ns = (long) (Math.min(untilNextTick, untilNextFrame) / 1.2);
					Thread.sleep(ns / 1000000L, (int) (ns % 1000000L));
				}
			} catch (InterruptedException ignored) {
			}

			if (System.currentTimeMillis() - lastTimer1 > 1000) {
				long interval = System.currentTimeMillis() - lastTimer1;
				lastTimer1 = System.currentTimeMillis();
				fra = (int) Math.round(frames * 1000D / interval);
				tik = (int) Math.round(ticks * 1000D / interval);
				frames = 0;
				ticks = 0;
			}
		}
	}

	static void createAndDisplayFrame() {}

	static void launchWindow() {}

	public static String getExceptionTrace(final Throwable throwable) {
		final java.io.ByteArrayOutputStream bytestream = new java.io.ByteArrayOutputStream();
		final java.io.PrintStream printStream = new java.io.PrintStream(bytestream);
		throwable.printStackTrace(printStream);
		try {
			return bytestream.toString("UTF-8");
		} catch (Exception ex) {
			return "Unavailable";
		}
	}
}
