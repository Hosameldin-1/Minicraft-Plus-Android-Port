package minicraft.network;

import minicraft.core.Action;
import minicraft.core.Game;
import minicraft.core.VersionInfo;
import minicraft.entity.Entity;
import minicraft.level.Level;
import minicraft.util.Logging;
import org.jetbrains.annotations.Nullable;

import java.util.Random;

/** Offline version: no update check / multiplayer (the Android build is updated by reinstalling the APK). */
public class Network extends Game {
	private Network() {
	}

	private static final Random random = new Random();
	private static VersionInfo latestVersion = null;

	@Nullable
	public static VersionInfo getLatestVersion() {
		return latestVersion;
	}

	public static void findLatestVersion(Action callback) {
		latestVersion = new VersionInfo(VERSION, "", ""); // Report "up to date".
		callback.act();
	}

	@Nullable
	public static Entity getEntity(int eid) {
		for (Level level : levels) {
			if (level == null) continue;
			for (Entity e : level.getEntityArray())
				if (e.eid == eid)
					return e;
		}
		return null;
	}

	public static int generateUniqueEntityId() {
		int eid;
		int tries = 0;
		do {
			tries++;
			if (tries == 1000)
				Logging.NETWORK.info("Note: Trying 1000th time to find valid entity id...(Will continue)");
			eid = random.nextInt();
		} while (!idIsAvailable(eid));
		return eid;
	}

	public static boolean idIsAvailable(int eid) {
		if (eid == 0) return false; // Reserved for the main player.
		if (eid < 0) return false;
		for (Level level : levels) {
			if (level == null) continue;
			for (Entity e : level.getEntityArray())
				if (e.eid == eid) return false;
		}
		return true;
	}
}
