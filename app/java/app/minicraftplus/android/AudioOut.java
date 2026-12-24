package app.minicraftplus.android;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import minicraft.compat.Platform;

/** 44.1 kHz stereo 16-bit low-latency output; write() blocks, which paces the game's mixer thread. */
final class AudioOut implements Platform.AudioSink {
	private final AudioTrack track;

	private AudioOut(AudioTrack t) { track = t; }

	/** Must be called on the audio thread. */
	static AudioOut open() {
		try {
			try { android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO); } catch (Throwable ignored) {}
			int min = AudioTrack.getMinBufferSize(44100, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT);
			if (min <= 0) return null;
			AudioTrack.Builder b = new AudioTrack.Builder()
				.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
					.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
				.setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(44100)
					.setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
				.setBufferSizeInBytes(Math.max(min, 2048))
				.setTransferMode(AudioTrack.MODE_STREAM);
			try { b.getClass().getMethod("setPerformanceMode", int.class).invoke(b, 1 /* PERFORMANCE_MODE_LOW_LATENCY, API 26 */); } catch (Throwable ignored) {}
			AudioTrack t = b.build();
			if (t.getState() != AudioTrack.STATE_INITIALIZED) { t.release(); return null; }
			t.play();
			RunLog.log("audio: buffer " + t.getBufferSizeInFrames() + " frames");
			return new AudioOut(t);
		} catch (Throwable e) {
			RunLog.log("audio open failed: " + android.util.Log.getStackTraceString(e));
			return null;
		}
	}

	@Override
	public void write(short[] pcm, int length) {
		int off = 0;
		while (off < length) {
			int n = track.write(pcm, off, length - off);
			if (n <= 0) { try { Thread.sleep(5); } catch (InterruptedException ignored) {} return; } // paused/released: drop
			off += n;
		}
	}

	@Override public void pause() { try { track.pause(); track.flush(); } catch (Throwable ignored) {} }
	@Override public void resume() { try { track.play(); } catch (Throwable ignored) {} }
}
