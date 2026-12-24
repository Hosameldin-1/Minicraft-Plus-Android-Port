import minicraft.compat.Platform;
import minicraft.compat.awt.event.KeyEvent;
import minicraft.core.Game;
import java.util.*;

public class AudioTest {
	static final List<double[]> audible = new ArrayList<>();   // {start ms, nonzero?}
	static long t0; static volatile long bufferedEnd; static int writes, silentWrites;
	public static void main(String[] a) throws Exception {
		Platform.logicalWidth = 400; Platform.logicalHeight = 180;
		final long capNs = (long) (2 * 256 / 44100.0 * 1e9); // device buffer: 2 chunks ~ 11.6 ms
		Platform.host = new Platform.NullHost() {
			public String resourceDir() { return a[1]; }
			public void log(int l, String t, String m) { if (l >= 4) System.err.println("[" + t + "] " + m); }
			public Platform.AudioSink openAudio() { return new Platform.AudioSink() {
				public void write(short[] pcm, int len) {
					long durNs = (long) (len / 2 / 44100.0 * 1e9);
					while (true) { long now = System.nanoTime(); if (bufferedEnd < now) bufferedEnd = now; if (bufferedEnd - now <= capNs) break;
						try { Thread.sleep(0, 500000); } catch (InterruptedException e) { return; } }
					boolean nz = false; for (int i = 0; i < len; i++) if (pcm[i] != 0) { nz = true; break; }
					double startMs = (bufferedEnd - t0) / 1e6; bufferedEnd += durNs; writes++; if (!nz) silentWrites++;
					synchronized (audible) { audible.add(new double[] {startMs, nz ? 1 : 0}); } } }; } };
		t0 = System.nanoTime();
		new Thread(() -> Game.main(new String[] {"--savedir", a[0] + "/save"}), "game").start();
		Thread.sleep(6000);
		int[] keys = {KeyEvent.VK_DOWN, KeyEvent.VK_UP, KeyEvent.VK_DOWN, KeyEvent.VK_DOWN, KeyEvent.VK_UP};
		List<Double> lat = new ArrayList<>();
		for (int k : keys) {
			Thread.sleep(2500); // idle gap: the old design let the stream run dry here
			double press = (System.nanoTime() - t0) / 1e6;
			Game.input.keyPressed(new KeyEvent(null, KeyEvent.KEY_PRESSED, 0, 0, k, (char) 0)); Thread.sleep(80);
			Game.input.keyReleased(new KeyEvent(null, KeyEvent.KEY_RELEASED, 0, 0, k, (char) 0)); Thread.sleep(500);
			double first = -1; synchronized (audible) { for (double[] c : audible) if (c[0] >= press && c[1] == 1) { first = c[0]; break; } }
			lat.add(first < 0 ? -1 : first - press);
		}
		System.out.printf("key press -> sound audible (ms): %s%n", lat);
		System.out.printf("audio writes: %d total, %d silence (stream stayed continuous while idle)%n", writes, silentWrites);
		System.exit(0);
	}
}
