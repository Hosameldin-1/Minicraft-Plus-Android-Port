package com.studiohartman.jamepad;
public class ControllerManager {
	/** Set to 1 by the host on touch devices so the game offers its on-screen keyboard. */
	public static volatile int virtualControllers = 0;
	public void initSDLGamepad() {}
	public ControllerIndex getControllerIndex(int i) { return new ControllerIndex(); }
	public int getNumControllers() { return virtualControllers; }
	public void update() {}
}
