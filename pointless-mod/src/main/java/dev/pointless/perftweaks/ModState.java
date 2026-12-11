package dev.pointless.perftweaks;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Global state: the current stage, pause flag, per-player data and a tiny task scheduler. */
public final class ModState {
	public static int stage;
	public static boolean paused;
	public static MinecraftServer server;

	private static final Map<UUID, PlayerData> DATA = new HashMap<>();
	private static final List<Task> TASKS = new ArrayList<>();

	private record Task(long at, Runnable run) {
	}

	private ModState() {
	}

	public static PlayerData data(ServerPlayer player) {
		return DATA.computeIfAbsent(player.getUUID(), u -> new PlayerData());
	}

	public static PlayerData data(UUID uuid) {
		return DATA.computeIfAbsent(uuid, u -> new PlayerData());
	}

	public static Iterable<Map.Entry<UUID, PlayerData>> allEntries() {
		return DATA.entrySet();
	}

	public static void forget(UUID uuid) {
		DATA.remove(uuid);
	}

	public static Iterable<PlayerData> allData() {
		return DATA.values();
	}

	/** Creative and spectator players (like the host filming) are left alone. */
	public static boolean exempt(ServerPlayer player) {
		return player.isCreative() || player.isSpectator() || !player.isAlive();
	}

	public static boolean active(int neededStage) {
		return stage >= neededStage && !paused && server != null;
	}

	public static long now() {
		return server == null ? 0 : server.getTickCount();
	}

	public static void schedule(long delayTicks, Runnable run) {
		TASKS.add(new Task(now() + delayTicks, run));
	}

	public static void runScheduled() {
		if (TASKS.isEmpty()) {
			return;
		}
		long now = now();
		List<Task> due = new ArrayList<>();
		for (Iterator<Task> it = TASKS.iterator(); it.hasNext(); ) {
			Task t = it.next();
			if (t.at <= now) {
				due.add(t);
				it.remove();
			}
		}
		due.forEach(t -> t.run.run());
	}

	public static void reset() {
		DATA.clear();
		TASKS.clear();
		stage = 0;
		paused = false;
	}
}
