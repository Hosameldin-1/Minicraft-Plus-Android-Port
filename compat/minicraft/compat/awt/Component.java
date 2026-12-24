package minicraft.compat.awt;
import minicraft.compat.awt.event.KeyListener;
public class Component {
	public void addKeyListener(KeyListener l) {}
	public boolean hasFocus() { return true; }
	public void requestFocus() {}
}
