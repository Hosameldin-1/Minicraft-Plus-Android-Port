package minicraft.compat.swing;

import minicraft.compat.awt.event.ActionEvent;
import minicraft.compat.awt.event.ActionListener;

public class Timer {
	private final int delay; private final ActionListener l; private boolean repeats = true; private java.util.Timer t;
	public Timer(int delay, ActionListener l) { this.delay = delay; this.l = l; }
	public void setRepeats(boolean r) { repeats = r; }
	public synchronized void start() {
		stop();
		t = new java.util.Timer("compat-timer", true);
		java.util.TimerTask task = new java.util.TimerTask() { public void run() { l.actionPerformed(new ActionEvent()); } };
		if (repeats) t.schedule(task, delay, delay); else t.schedule(task, delay);
	}
	public synchronized void stop() { if (t != null) { t.cancel(); t = null; } }
	public boolean isRunning() { return t != null; }
}
