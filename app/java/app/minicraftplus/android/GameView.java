package app.minicraftplus.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.InputType;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.WindowInsets;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

import java.lang.reflect.Method;

/** Shows the game's frame buffer (pixel-perfect scaled) and the touch controls, and turns touches into key presses. */
public class GameView extends SurfaceView implements SurfaceHolder.Callback {
	public interface ReadyListener { void onReady(int safeW, int safeH); }

	private final SurfaceHolder holder;
	private final ControlsState.Sink sink;
	private ReadyListener readyListener;
	private boolean readyFired;
	private volatile boolean surfaceOk, gameDrawing;
	private volatile String status = "";
	private int insL, insT, insR, insB;

	private volatile ControlsLayout layout;
	private ControlsState state;
	private volatile boolean controlsVisible = true;

	private Bitmap bmp;
	private int[] scratch;
	private final RectF dst = new RectF();
	private final Paint bitmapPaint = new Paint(), fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path path = new Path();
	private int presentCount;

	public GameView(Context c, ControlsState.Sink sink) {
		super(c);
		this.sink = sink;
		holder = getHolder();
		holder.addCallback(this);
		setFocusable(true);
		setFocusableInTouchMode(true);
		bitmapPaint.setFilterBitmap(false);
		bitmapPaint.setAntiAlias(false);
		bitmapPaint.setDither(false);
		stroke.setStyle(Paint.Style.STROKE);
		text.setTextAlign(Paint.Align.CENTER);
		text.setFakeBoldText(true);
	}

	public void setReadyListener(ReadyListener l) { readyListener = l; }
	public void setGameDrawing() { gameDrawing = true; }
	public void hideControls() { controlsVisible = false; }
	public void releaseTouches() { ControlsState s = state; if (s != null) s.releaseAll(); }

	public void setStatus(String s) {
		status = s;
		if (!gameDrawing) drawStatus();
	}

	// ---- layout / insets -------------------------------------------------------------------------------------------

	@Override
	public WindowInsets onApplyWindowInsets(WindowInsets in) {
		int l = in.getSystemWindowInsetLeft(), t = in.getSystemWindowInsetTop(), r = in.getSystemWindowInsetRight(), b = in.getSystemWindowInsetBottom();
		try { // display cutout (API 28+) via reflection so this still builds against older SDK stubs
			Object cut = in.getClass().getMethod("getDisplayCutout").invoke(in);
			if (cut != null) {
				Class<?> k = cut.getClass();
				l = Math.max(l, (Integer) k.getMethod("getSafeInsetLeft").invoke(cut));
				t = Math.max(t, (Integer) k.getMethod("getSafeInsetTop").invoke(cut));
				r = Math.max(r, (Integer) k.getMethod("getSafeInsetRight").invoke(cut));
				b = Math.max(b, (Integer) k.getMethod("getSafeInsetBottom").invoke(cut));
			}
		} catch (Throwable ignored) {}
		insL = l; insT = t; insR = r; insB = b;
		updateLayout();
		fireReadyIfPossible();
		return super.onApplyWindowInsets(in);
	}

	@Override
	protected void onAttachedToWindow() {
		super.onAttachedToWindow();
		requestApplyInsets();
		postDelayed(new Runnable() { public void run() { fireReadyIfPossible(true); } }, 700); // in case no insets are ever dispatched
	}

	@Override
	protected void onSizeChanged(int w, int h, int ow, int oh) {
		super.onSizeChanged(w, h, ow, oh);
		updateLayout();
	}

	private void updateLayout() {
		int w = getWidth(), h = getHeight();
		if (w <= 0 || h <= 0) return;
		float dpi = getResources().getDisplayMetrics().densityDpi;
		ControlsLayout l = ControlsLayout.compute(w, h, dpi, insL, insT, insR, insB);
		layout = l;
		if (state == null) state = new ControlsState(sink, l); else state.setLayout(l);
	}

	private void fireReadyIfPossible() { fireReadyIfPossible(false); }

	private synchronized void fireReadyIfPossible(boolean force) {
		if (readyFired || readyListener == null || getWidth() <= 0 || getHeight() <= 0) return;
		readyFired = true;
		readyListener.onReady(getWidth() - insL - insR, getHeight() - insT - insB);
	}

	public synchronized void recheckReady() { fireReadyIfPossible(); }

	// ---- surface -------------------------------------------------------------------------------------------------------

	@Override public void surfaceCreated(SurfaceHolder h) { surfaceOk = true; if (!gameDrawing) drawStatus(); }
	@Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) { updateLayout(); if (!gameDrawing) drawStatus(); }
	@Override public void surfaceDestroyed(SurfaceHolder h) { surfaceOk = false; }

	/** Always the plain (CPU) canvas: mixing it with the GPU canvas on one surface is fragile on some devices. */
	private Canvas lock() { return holder.lockCanvas(); }

	private synchronized void drawStatus() {
		if (!surfaceOk) return;
		Canvas c = null;
		try {
			c = lock();
			if (c == null) return;
			c.drawColor(Color.BLACK);
			text.setColor(Color.WHITE);
			text.setTextSize(getResources().getDisplayMetrics().density * 18);
			c.drawText(status, c.getWidth() / 2f, c.getHeight() / 2f, text);
		} catch (Throwable ignored) {
		} finally {
			if (c != null) try { holder.unlockCanvasAndPost(c); } catch (Throwable ignored) {}
		}
	}

	/** Called on the game thread with the finished RGB frame. */
	public void present(int[] px, int w, int h) {
		if (!surfaceOk) return;
		try {
			presentInner(px, w, h);
			if (presentCount < 3) RunLog.log("frame " + (presentCount + 1) + " presented (" + w + "x" + h + ")");
			presentCount++;
		} catch (Throwable t) {
			if (presentCount < 50) RunLog.log("present failed: " + android.util.Log.getStackTraceString(t));
			presentCount++;
		}
	}

	private synchronized void presentInner(int[] px, int w, int h) {
		if (bmp == null || bmp.getWidth() != w || bmp.getHeight() != h) {
			bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
			scratch = new int[w * h];
		}
		int n = w * h;
		for (int i = 0; i < n; i++) scratch[i] = px[i] | 0xFF000000;
		bmp.setPixels(scratch, 0, w, 0, 0, w, h);
		Canvas c = lock();
		if (c == null) { if (presentCount < 5) RunLog.log("lockCanvas returned null"); return; }
		try {
			int cw = c.getWidth(), ch = c.getHeight();
			c.drawColor(Color.BLACK);
			// Fit inside the safe area; use an integer scale whenever it is (nearly) possible so pixels stay square and crisp.
			float availW = cw - insL - insR, availH = ch - insT - insB;
			float s = Math.min(availW / w, availH / h);
			if (s >= 1f) { float f = (float) Math.floor(s); if (s - f < 0.3f) s = f; }
			float dw = w * s, dh = h * s;
			float x = insL + (availW - dw) / 2f, y = insT + (availH - dh) / 2f;
			dst.set(x, y, x + dw, y + dh);
			c.drawBitmap(bmp, null, dst, bitmapPaint);
			drawControls(c);
		} finally {
			try { holder.unlockCanvasAndPost(c); } catch (Throwable ignored) {}
		}
	}

	// ---- controls drawing --------------------------------------------------------------------------------------------

	private void drawControls(Canvas c) {
		ControlsLayout l = layout;
		ControlsState st = state;
		if (!controlsVisible || l == null || st == null) return;
		float u = l.unit, R = l.dpadR;
		stroke.setStrokeWidth(Math.max(2f, u * 0.045f));
		// D-pad base
		fill.setColor(0x26FFFFFF); stroke.setColor(0x70FFFFFF);
		c.drawCircle(l.dpadCx, l.dpadCy, R, fill);
		c.drawCircle(l.dpadCx, l.dpadCy, R, stroke);
		fill.setColor(0x55FFFFFF);
		float a = R * 0.78f, t = R * 0.2f;
		arrow(c, l.dpadCx, l.dpadCy - a, 0, -1, t);
		arrow(c, l.dpadCx, l.dpadCy + a, 0, 1, t);
		arrow(c, l.dpadCx - a, l.dpadCy, -1, 0, t);
		arrow(c, l.dpadCx + a, l.dpadCy, 1, 0, t);
		fill.setColor(st.dpadActive ? 0x99FFFFFF : 0x44FFFFFF);
		c.drawCircle(l.dpadCx + st.knobX * R * 0.55f, l.dpadCy + st.knobY * R * 0.55f, R * 0.38f, fill);
		// Buttons
		for (int i = 0; i < l.buttons.size(); i++) {
			ControlsLayout.Btn b = l.buttons.get(i);
			boolean pressed = st.isPressed(i);
			fill.setColor(pressed ? 0x99FFFFFF : 0x28FFFFFF);
			c.drawCircle(b.cx, b.cy, b.r, fill);
			stroke.setColor(pressed ? 0xDDFFFFFF : 0x70FFFFFF);
			c.drawCircle(b.cx, b.cy, b.r, stroke);
			text.setColor(pressed ? 0xFF000000 : 0xD0FFFFFF);
			text.setTextSize(b.r > 0.45f * u ? u * 0.2f : u * 0.16f);
			c.drawText(b.label, b.cx, b.cy + text.getTextSize() * 0.35f, text);
		}
	}

	private void arrow(Canvas c, float x, float y, float dx, float dy, float s) {
		path.reset();
		path.moveTo(x + dx * s, y + dy * s);
		path.lineTo(x - dy * s - dx * s * 0.6f, y + dx * s - dy * s * 0.6f);
		path.lineTo(x + dy * s - dx * s * 0.6f, y - dx * s - dy * s * 0.6f);
		path.close();
		c.drawPath(path, fill);
	}

	// ---- touch ----------------------------------------------------------------------------------------------------------

	@Override
	public boolean onTouchEvent(MotionEvent e) {
		ControlsState st = state;
		if (st == null) return true;
		controlsVisible = true;
		switch (e.getActionMasked()) {
			case MotionEvent.ACTION_DOWN:
			case MotionEvent.ACTION_POINTER_DOWN: {
				int i = e.getActionIndex();
				st.down(e.getPointerId(i), e.getX(i), e.getY(i));
				break;
			}
			case MotionEvent.ACTION_MOVE:
				for (int i = 0; i < e.getPointerCount(); i++) st.move(e.getPointerId(i), e.getX(i), e.getY(i));
				break;
			case MotionEvent.ACTION_UP:
			case MotionEvent.ACTION_POINTER_UP:
				st.up(e.getPointerId(e.getActionIndex()));
				break;
			case MotionEvent.ACTION_CANCEL:
				st.releaseAll();
				break;
			default: break;
		}
		return true;
	}

	// ---- soft keyboard -------------------------------------------------------------------------------------------------

	@Override public boolean onCheckIsTextEditor() { return true; }

	@Override
	public InputConnection onCreateInputConnection(EditorInfo out) {
		out.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
		out.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_NONE;
		return new BaseInputConnection(this, false) {
			private CharSequence composing = "";

			private void send(CharSequence s) { for (int i = 0; i < s.length(); i++) KeyBridge.typed(s.charAt(i)); }

			@Override public boolean commitText(CharSequence t, int pos) { composing = ""; send(t); return true; }
			@Override public boolean setComposingText(CharSequence t, int pos) { composing = t; return true; }
			@Override public boolean finishComposingText() { send(composing); composing = ""; return true; }
			@Override public boolean deleteSurroundingText(int before, int after) {
				for (int i = 0; i < Math.max(1, before); i++) KeyBridge.typed('\b');
				return true;
			}
			@Override public boolean sendKeyEvent(android.view.KeyEvent ev) {
				if (ev.getAction() == android.view.KeyEvent.ACTION_DOWN) {
					int kc = ev.getKeyCode();
					if (kc == android.view.KeyEvent.KEYCODE_DEL) KeyBridge.typed('\b');
					else if (kc == android.view.KeyEvent.KEYCODE_ENTER) { KeyBridge.tap(10); KeyBridge.typed('\n'); }
					else { int u = ev.getUnicodeChar(); if (u >= 32) KeyBridge.typed((char) u); }
				}
				return true;
			}
		};
	}
}
