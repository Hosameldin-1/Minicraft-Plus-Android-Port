package minicraft.screen;

/** Multiplayer is not available on this platform; the entry just explains that. Saved-preference fields stay for save compatibility. */
public class MultiplayerDisplay extends PopupDisplay {
	public static String savedIP = "";
	public static String savedUUID = "";
	public static String savedUsername = "";

	public MultiplayerDisplay() {
		super(null, "Multiplayer is not", "available in the", "Android version.");
	}
}
