package app.minicraftplus.android;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Display;
import android.widget.Toast;
import minicraft.compat.Platform;

import java.io.File;
import java.io.FileWriter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Android implementation of the game's platform services. */
final class AndroidHost implements Platform.Host {
	private final MainActivity act;
	private final GameView view;
	private final File resDir, baseDir;

	AndroidHost(MainActivity act, GameView view, File resDir, File baseDir) {
		this.act = act; this.view = view; this.resDir = resDir; this.baseDir = baseDir;
	}

	@Override public void presentFrame(int[] px, int w, int h) { view.present(px, w, h); }
	@Override public String resourceDir() { return resDir.getPath(); }

	@Override public float refreshRate() {
		try {
			Display d = act.getWindowManager().getDefaultDisplay();
			return Math.min(60f, d.getRefreshRate()); // the game logic ticks at 60/s; more frames would only drain the battery
		} catch (Throwable e) { return 60f; }
	}

	@Override public Platform.AudioSink openAudio() { return AudioOut.open(); }

	@Override public void log(int level, String tag, String msg) {
		int p = level <= 0 ? Log.VERBOSE : level == 1 ? Log.DEBUG : level == 2 ? Log.INFO : level == 3 ? Log.WARN : Log.ERROR;
		Log.println(p, "Minicraft", "[" + tag + "] " + msg);
		if (level >= 3) RunLog.log("[" + tag + "] " + (msg.length() > 600 ? msg.substring(0, 600) + "…" : msg));
	}

	@Override public void showCrash(final String title, final String text, final boolean fatal) {
		RunLog.log("showCrash fatal=" + fatal + ": " + title);
		final String full = title + "\n\n" + text + "\n\nDevice: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
			+ " (Android " + android.os.Build.VERSION.RELEASE + ", API " + android.os.Build.VERSION.SDK_INT + ")";
		try (FileWriter w = new FileWriter(new File(baseDir, "crash-log.txt"), !fatal)) { w.write(full + "\n\n"); } catch (Throwable ignored) {}
		if (act.isFinishing()) return;
		if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) { // can't show a dialog from the thread that would have to display it
			if (fatal) android.os.Process.killProcess(android.os.Process.myPid());
			return;
		}
		final CountDownLatch latch = new CountDownLatch(1);
		act.runOnUiThread(new Runnable() { public void run() {
			try {
				String shown = full.length() > 1800 ? full.substring(0, 1800) + "\n…" : full;
				new AlertDialog.Builder(act).setTitle(fatal ? "Minicraft+ crashed" : "Minicraft+ error")
					.setMessage(shown + "\n\nA copy was saved to:\n" + new File(baseDir, "crash-log.txt").getPath())
					.setCancelable(!fatal)
					.setPositiveButton(fatal ? "Close" : "OK", new DialogInterface.OnClickListener() {
						public void onClick(DialogInterface d, int w) { latch.countDown(); } })
					.show();
			} catch (Throwable t) { latch.countDown(); }
		}});
		if (fatal) {
			try { latch.await(10, TimeUnit.MINUTES); } catch (InterruptedException ignored) {}
			android.os.Process.killProcess(android.os.Process.myPid());
		}
	}

	@Override public String getClipboard() {
		final String[] out = {""};
		final CountDownLatch latch = new CountDownLatch(1);
		act.runOnUiThread(new Runnable() { public void run() {
			try {
				ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
				if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip().getItemCount() > 0) {
					CharSequence s = cm.getPrimaryClip().getItemAt(0).coerceToText(act);
					if (s != null) out[0] = s.toString();
				}
			} catch (Throwable ignored) {}
			latch.countDown();
		}});
		try { latch.await(1, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
		return out[0];
	}

	@Override public void setClipboard(final String s) {
		act.runOnUiThread(new Runnable() { public void run() {
			try {
				ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
				if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Minicraft+", s));
			} catch (Throwable ignored) {}
		}});
	}

	@Override public void openUrl(String url) {
		try {
			Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			act.startActivity(i);
		} catch (Throwable ignored) {}
	}

	@Override public void saveScreenshot(final byte[] png, final String name) {
		new Thread(new Runnable() { public void run() {
			try {
				Bitmap b = BitmapFactory.decodeByteArray(png, 0, png.length);
				if (b == null) return;
				// Upscale 4x (nearest) so the picture is a sensible size in the gallery.
				Bitmap big = Bitmap.createScaledBitmap(b, b.getWidth() * 4, b.getHeight() * 4, false);
				MediaStore.Images.Media.insertImage(act.getContentResolver(), big, name, "Minicraft+ screenshot");
				act.runOnUiThread(new Runnable() { public void run() { Toast.makeText(act, "Screenshot saved to gallery", Toast.LENGTH_SHORT).show(); } });
			} catch (Throwable ignored) {}
		}}, "screenshot").start();
	}

	@Override public void setTextInputWanted(boolean wanted) {}
}
