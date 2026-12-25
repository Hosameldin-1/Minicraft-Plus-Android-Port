package minicraft.core.io;

import minicraft.compat.Platform;
import minicraft.core.CrashHandler;
import minicraft.util.Logging;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Software mixer. Sounds are decoded from WAV into 44.1kHz stereo 16-bit; a background thread mixes the playing sounds
 * (same mixing/compression algorithm as the desktop game) and pushes them to the host's audio sink.
 */
public class Sound {
	private static final HashMap<String, Sound> sounds = new HashMap<>();
	private static final ArrayList<AudioPointer> pointers = new ArrayList<>();
	private static final Object lock = new Object();
	private static Thread audioThread;
	private static boolean threadStarted = false;
	private static final int CHUNK = 512; // samples (256 stereo frames, ~6ms): small, so a new sound starts almost immediately

	private final short[] raw;

	private static class AudioPointer {
		final short[] raw;
		int offset = 0;
		AudioPointer(short[] raw) { this.raw = raw; }
	}

	private Sound(short[] raw) { this.raw = raw; }

	public static void resetSounds() { sounds.clear(); }

	private static int le16(byte[] b, int o) { return (b[o] & 0xFF) | (b[o + 1] << 8); }
	private static int le32(byte[] b, int o) { return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24); }

	public static void loadSound(String key, InputStream in, String pack) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int n;
			while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
			byte[] b = out.toByteArray();
			if (b.length < 12 || b[0] != 'R' || b[1] != 'I' || b[2] != 'F' || b[3] != 'F') throw new IOException("Not a WAV file");
			int channels = 0, rate = 0, bits = 0, fmtTag = 0, dataOff = -1, dataLen = 0;
			int p = 12;
			while (p + 8 <= b.length) {
				String id = new String(b, p, 4, "ISO-8859-1");
				int len = le32(b, p + 4);
				if (id.equals("fmt ")) {
					fmtTag = le16(b, p + 8); channels = le16(b, p + 10); rate = le32(b, p + 12); bits = le16(b, p + 22);
				} else if (id.equals("data")) {
					dataOff = p + 8; dataLen = Math.min(len < 0 ? Integer.MAX_VALUE : len, b.length - dataOff); break;
				}
				p += 8 + len + (len & 1);
			}
			if (dataOff < 0 || fmtTag != 1 || channels < 1 || channels > 2 || (bits != 16 && bits != 8)) {
				Logging.RESOURCEHANDLER_SOUND.error("Unsupported audio format of file \"{}\" in pack \"{}\" (PCM 8/16 bit mono/stereo required)", key, pack);
				return;
			}
			int bytesPer = bits / 8;
			int frames = dataLen / (bytesPer * channels);
			short[] src = new short[frames * channels];
			for (int i = 0; i < src.length; i++) {
				int o = dataOff + i * bytesPer;
				src[i] = bits == 16 ? (short) le16(b, o) : (short) (((b[o] & 0xFF) - 128) << 8);
			}
			// To stereo at 44100 Hz (nearest-neighbour resample if needed).
			int outFrames = rate == 44100 ? frames : (int) ((long) frames * 44100 / rate);
			short[] st = new short[outFrames * 2];
			for (int i = 0; i < outFrames; i++) {
				int si = rate == 44100 ? i : (int) ((long) i * rate / 44100);
				if (si >= frames) si = frames - 1;
				short l = src[si * channels], r = channels == 2 ? src[si * channels + 1] : l;
				st[i * 2] = l; st[i * 2 + 1] = r;
			}
			sounds.put(key, new Sound(st));
			ensureAudioThread(); // warm up the audio output early so the first sound is not delayed
		} catch (IOException | RuntimeException e) {
			CrashHandler.errorHandle(e, new CrashHandler.ErrorInfo("Audio Could not Load", CrashHandler.ErrorInfo.ErrorType.REPORT,
				String.format("Could not load audio: %s in pack: %s", key, pack)));
		}
	}

	@Nullable
	public static Sound getSound(String key) { return sounds.get(key); }

	public static void play(String key) {
		Sound sound = sounds.get(key);
		if (sound != null) sound.play();
	}

	public static void loop(String key, int count) {
		Sound sound = sounds.get(key);
		if (sound != null) sound.loop(count);
	}

	/** Kept for API compatibility: mixing runs on its own thread now. */
	public static void tick() {}

	public void play() {
		if (!soundOn()) return;
		ensureAudioThread();
		synchronized (lock) {
			if (pointers.size() < 32) pointers.add(new AudioPointer(raw));
		}
	}

	private static boolean soundOn() {
		try { return (boolean) Settings.get("sound"); } catch (RuntimeException e) { return true; }
	}

	private static void ensureAudioThread() {
		synchronized (lock) {
			if (threadStarted) return;
			threadStarted = true;
			audioThread = new Thread(Sound::mixLoop, "Audio Mixer");
			audioThread.setDaemon(true);
			audioThread.start();
		}
	}

	/** @deprecated no longer supported, but reserved for future implementation. */
	@Deprecated
	public void loop(int count) {}

	/**
	 * Runs for the whole session and keeps the output stream fed (with silence when nothing plays). A stream that is
	 * allowed to run dry makes many audio drivers wait until their buffer refills before the next sound is heard, which
	 * delays short sound effects and then releases them all at once.
	 */
	private static void mixLoop() {
		Platform.AudioSink sink = Platform.host.openAudio(); // opened on this thread: creating it can take a while
		if (sink == null) return;
		short[] out = new short[CHUNK];
		boolean active = true;
		while (true) {
			if (Platform.paused || !soundOn()) { // background / sound off: stop the stream instead of burning battery
				if (active) { sink.pause(); active = false; }
				try { Thread.sleep(100); } catch (InterruptedException e) { return; }
				continue;
			}
			if (!active) { sink.resume(); active = true; }
			synchronized (lock) {
				for (int s = 0; s < CHUNK; s++) {
					int n = 0;
					long sum = 0;
					double factor = 1;
					for (int i = pointers.size() - 1; i >= 0; i--) {
						AudioPointer ap = pointers.get(i);
						if (ap.offset >= ap.raw.length) { pointers.remove(i); continue; }
						int val = ap.raw[ap.offset++];
						int net = Math.abs(val);
						if (net < 8192) factor *= Math.pow(Math.log1p((8192 - net) / 8192D) / Math.log(2) + 1, 1D / 3);
						sum += val + 32768;
						n++;
					}
					if (n == 0) { out[s] = 0; continue; }
					double val = (double) sum / n - 32768;
					val *= Math.sqrt(factor);
					double net = Math.abs(val);
					if (net > 32768 * .9D) val = (32768 * .9D + ((net - 32768 * .9D) / (net - 32768 * .9D + 1) * 32768 / 10D)) * Math.signum(val);
					out[s] = (short) val;
				}
			}
			sink.write(out, CHUNK); // blocking: paces this thread to real time
		}
	}
}
