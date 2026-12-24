package com.studiohartman.jamepad;
/** Inert stand-in: Android controllers arrive as key events and are handled by the Android layer. */
public class ControllerIndex {
	public String getName() throws ControllerUnpluggedException { throw new ControllerUnpluggedException(); }
	public boolean isButtonPressed(ControllerButton b) throws ControllerUnpluggedException { throw new ControllerUnpluggedException(); }
	public boolean isButtonJustPressed(ControllerButton b) throws ControllerUnpluggedException { throw new ControllerUnpluggedException(); }
	public float getAxisState(ControllerAxis a) throws ControllerUnpluggedException { throw new ControllerUnpluggedException(); }
	public boolean doVibration(float l, float r, int ms) throws ControllerUnpluggedException { throw new ControllerUnpluggedException(); }
}
