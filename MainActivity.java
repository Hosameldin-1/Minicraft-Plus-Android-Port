package app.minicraftplus.android;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import com.studiohartman.jamepad.ControllerManager;
import minicraft.compat.Platform;
import minicraft.core.CrashHandler;
import minicraft.core.Game;
import minicraft.core.Renderer;

import java.io.File;

public class MainActivity extends Activity implements ControlsState.Sink {
	private GameView view;
	private AndroidHost host;
	private File baseDir, gameDir, resDir;
	private volatile boolean filesReady, viewReady, started;
	private int safeW, safeH;
	private boolean kbShown;
	private volatile int pauseGeneration;
	private boolean padL, padR, padU, padD;

	@Override
	protected void onCreate(Bundle b) {
		super.onCreate(b);
		getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
		try { // draw under the notch/camera cutout in landscape (API 28+), controls and the game stay inside the safe area
			WindowManager.LayoutParams lp = getWindow().getAttributes();
			lp.getClass().getField("layoutInDisplayCutoutMode").setInt(lp, 1 /* SHORT_EDGES */);
			getWindow().setAttributes(lp);
		} catch (Throwable ignored) {}

		File ext = getExternalFilesDir(null);
		baseDir = ext != null ? ext : getFilesDir();
		gameDir = new File(baseDir, "minicraft");
		gameDir.mkdirs();
		RunLog.init(baseDir);
		RunLog.log("onCreate");
		reportPreviousExit();
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() { // until the game installs its own
			public void uncaughtException(Thread t, Throwable e) {
				RunLog.log("uncaught on " + t.getName() + ": " + android.util.Log.getStackTraceString(e));
				android.os.Process.killProcess(android.os.Process.myPid());
			}
		});

		view = new GameView(this, this);
		setContentView(view);
		enterImmersive();
		view.setStatus("Preparing game files…");
		view.setReadyListener(new GameView.ReadyListener() {
			public void onReady(int w, int h) { safeW = w; safeH = h; viewReady = true; tryStart(); }
		});

		new Thread(new Runnable() { public void run() {
			try {
				PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
				resDir = AssetExtractor.ensure(getFilesDir(), getPackageCodePath(), pi.versionCode);
				filesReady = true;
				RunLog.log("game files ready: " + resDir);
				runOnUiThread(new Runnable() { public void run() { view.recheckReady(); } });
				tryStart();
			} catch (Throwable t) {
				host = new AndroidHost(MainActivity.this, view, getFilesDir(), baseDir);
				host.showCrash("Could not unpack game files", android.util.Log.getStackTraceString(t), true);
			}
		}}, "Extract").start();
	}

	private synchronized void tryStart() {
		if (started || !filesReady || !viewReady) return;
		started = true;
		RunLog.log("starting game thread; safe area " + safeW + "x" + safeH);
		host = new AndroidHost(this, view, resDir, baseDir);
		Platform.host = host;
		ControllerManager.virtualControllers = 1; // makes the game offer its on-screen keyboard in text prompts

		// Choose the game's internal resolution so the picture fills this screen at an integer pixel scale,
		// keeping roughly the original ~192 rows tall view (the original is 288x192).
		int lng = Math.max(safeW, safeH), sht = Math.min(safeW, safeH);
		int scale = Math.max(1, Math.round(sht / 192f));
		Platform.logicalHeight = Math.max(128, sht / scale);
		Platform.logicalWidth = Math.max(Platform.logicalHeight * 4 / 3, lng / scale);

		view.setGameDrawing();
		Thread t = new Thread(null, new Runnable() { public void run() {
			try {
				Game.main(new String[] {"--savedir", gameDir.getPath()});
				RunLog.log("Game.main returned normally");
			} catch (Throwable e) {
				RunLog.log("Game.main threw: " + android.util.Log.getStackTraceString(e));
				CrashHandler.crashHandle(e);
			}
		}}, "Game", 16L * 1024 * 1024);
		t.start();
	}

	/** Android remembers why each of our processes ended; if the last run died unexpectedly, show the reason. */
	private void reportPreviousExit() {
		try {
			final android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
			java.util.List<?> list = (java.util.List<?>) am.getClass().getMethod("getHistoricalProcessExitReasons", String.class, int.class, int.class).invoke(am, null, 0, 1);
			if (list == null || list.isEmpty()) return;
			Object info = list.get(0);
			Class<?> k = info.getClass();
			long ts = (Long) k.getMethod("getTimestamp").invoke(info);
			android.content.SharedPreferences prefs = getSharedPreferences("diag", MODE_PRIVATE);
			if (ts <= prefs.getLong("lastExitReported", 0)) return;
			prefs.edit().putLong("lastExitReported", ts).apply();
			int reason = (Integer) k.getMethod("getReason").invoke(info);
			int status = (Integer) k.getMethod("getStatus").invoke(info);
			String desc = String.valueOf(k.getMethod("getDescription").invoke(info));
			String[] names = {"?", "EXIT_SELF (System.exit)", "SIGNALED", "LOW_MEMORY", "CRASH (Java)", "CRASH_NATIVE", "ANR", "INITIALIZATION_FAILURE",
				"PERMISSION_CHANGE", "EXCESSIVE_RESOURCE_USAGE", "USER_REQUESTED", "USER_STOPPED", "DEPENDENCY_DIED", "OTHER", "FREEZER", "PACKAGE_STATE_CHANGE", "PACKAGE_UPDATED"};
			String rn = reason >= 0 && reason < names.length ? names[reason] : String.valueOf(reason);
			StringBuilder sb = new StringBuilder("Last run ended with: " + rn + "\nstatus=" + status + "\n" + desc);
			try {
				java.io.InputStream in = (java.io.InputStream) k.getMethod("getTraceInputStream").invoke(info);
				if (in != null) {
					byte[] buf = new byte[3500]; int n = in.read(buf); in.close();
					if (n > 0) sb.append("\n\n--- trace ---\n").append(new String(buf, 0, n, "UTF-8"));
				}
			} catch (Throwable ignored) {}
			final String text = sb.toString();
			RunLog.log("PREVIOUS EXIT: " + text);
			boolean routine = reason == 10 || reason == 11 || reason == 16 || reason == 15; // user swiped it away / app updated
			if (routine) return;
			try (java.io.FileWriter w = new java.io.FileWriter(new File(baseDir, "last-exit.txt"))) { w.write(text); } catch (Throwable ignored) {}
			runOnUiThread(new Runnable() { public void run() {
				try {
					new android.app.AlertDialog.Builder(MainActivity.this).setTitle("Minicraft+ closed unexpectedly last time")
						.setMessage((text.length() > 1800 ? text.substring(0, 1800) + "…" : text) + "\n\n(saved to last-exit.txt and run-log-previous.txt)")
						.setPositiveButton("OK", null).show();
				} catch (Throwable ignored) {}
			}});
		} catch (Throwable ignored) {}
	}

	// ---- lifecycle -----------------------------------------------------------------------------------------------

	@Override
	protected void onPause() {
		super.onPause();
		RunLog.log("onPause");
		view.releaseTouches();
		final int gen = ++pauseGeneration;
		if (!started) return;
		new Thread(new Runnable() { public void run() {
			try {
				// If a world is running, quick-save it and open the pause menu before going to the background,
				// because Android may kill background apps at any time.
				if (Game.getDisplay() == null && Game.player != null && Renderer.readyToRenderGameplay) {
					KeyBridge.tap(82);          // R: quick save
					Thread.sleep(500);
					if (gen != pauseGeneration) return;
					KeyBridge.tap(27);          // Escape: pause menu
					Thread.sleep(300);
				}
				if (gen == pauseGeneration) Platform.paused = true;
			} catch (Throwable ignored) {}
		}}, "PauseHandler").start();
	}

	@Override
	protected void onResume() {
		super.onResume();
		RunLog.log("onResume");
		pauseGeneration++;
		Platform.paused = false;
		enterImmersive();
	}

	@Override
	public void onWindowFocusChanged(boolean hasFocus) {
		super.onWindowFocusChanged(hasFocus);
		if (hasFocus) enterImmersive(); else view.releaseTouches();
	}

	private void enterImmersive() {
		getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
			| View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
			| View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
	}

	// ---- on-screen control callbacks -----------------------------------------------------------------------------

	@Override public void key(int vk, boolean down) { KeyBridge.key(vk, down); }

	@Override
	public void toggleKeyboard() {
		runOnUiThread(new Runnable() { public void run() {
			InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
			if (imm == null) return;
			view.requestFocus();
			if (kbShown) imm.hideSoftInputFromWindow(view.getWindowToken(), 0); else imm.showSoftInput(view, InputMethodManager.SHOW_FORCED);
			kbShown = !kbShown;
			enterImmersive();
		}});
	}

	@Override
	public void haptic() {
		view.post(new Runnable() { public void run() { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); } });
	}

	// ---- hardware keyboard / gamepad -----------------------------------------------------------------------------

	@Override
	public boolean dispatchKeyEvent(android.view.KeyEvent ev) {
		int kc = ev.getKeyCode();
		if (kc == android.view.KeyEvent.KEYCODE_VOLUME_UP || kc == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || kc == android.view.KeyEvent.KEYCODE_VOLUME_MUTE)
			return super.dispatchKeyEvent(ev);
		int vk = KeyMap.toVk(kc);
		if (vk == 0) return super.dispatchKeyEvent(ev);
		boolean down = ev.getAction() == android.view.KeyEvent.ACTION_DOWN;
		if (down && ev.getRepeatCount() > 0) return true; // the game does its own key repeat
		if (kc != android.view.KeyEvent.KEYCODE_BACK) view.hideControls(); // a real keyboard / gamepad is in use
		KeyBridge.key(vk, down);
		if (down && !KeyMap.isGamepadKey(kc)) {
			if (kc == android.view.KeyEvent.KEYCODE_DEL) KeyBridge.typed('\b');
			else if (kc == android.view.KeyEvent.KEYCODE_ENTER || kc == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER) KeyBridge.typed('\n');
			else { int u = ev.getUnicodeChar(); if (u >= 32 && u < 0xFFFF) KeyBridge.typed((char) u); }
		}
		return true;
	}

	@Override
	public boolean onGenericMotionEvent(MotionEvent ev) {
		if ((ev.getSource() & InputDevice.SOURCE_JOYSTICK) != 0 && ev.getAction() == MotionEvent.ACTION_MOVE) {
			float x = ev.getAxisValue(MotionEvent.AXIS_X), y = ev.getAxisValue(MotionEvent.AXIS_Y);
			float hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X), hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y);
			if (Math.abs(hx) > Math.abs(x)) x = hx;
			if (Math.abs(hy) > Math.abs(y)) y = hy;
			boolean l = x < -0.5f, r = x > 0.5f, u = y < -0.5f, d = y > 0.5f;
			if (l != padL) { padL = l; KeyBridge.key(37, l); }
			if (r != padR) { padR = r; KeyBridge.key(39, r); }
			if (u != padU) { padU = u; KeyBridge.key(38, u); }
			if (d != padD) { padD = d; KeyBridge.key(40, d); }
			if (l || r || u || d) view.hideControls();
			return true;
		}
		return super.onGenericMotionEvent(ev);
	}
}
