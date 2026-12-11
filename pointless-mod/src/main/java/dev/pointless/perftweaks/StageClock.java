package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;

import java.util.List;
import java.util.UUID;

/**
 * The run clock for "beat Minecraft but...": /pointless start turns on breathing, then the next mod switches on by
 * itself after a while, then the next. A boss bar counts down to the next one without saying what it is.
 * The clock only runs while someone is actually playing (not paused, and at least one player not in creative or
 * spectator), so the host can log off between filming days.
 */
public final class StageClock {
	public static final int LAST_STAGE = 3;

	/** True while the clock is in charge of the stage. */
	public static boolean running;
	/** Play time since /pointless start, in ticks. */
	public static long ticks;
	/** Set the first time the clock starts in this world, so autoStart only ever fires once. */
	public static boolean everStarted;

	private static ServerBossEvent bar;

	private StageClock() {
	}

	/** When a stage starts, in ticks after /pointless start. */
	public static long startOf(int stage) {
		Config c = Config.get();
		return switch (stage) {
			case 2 -> minutes(c.lacesAfterMinutes);
			case 3 -> Math.max(minutes(c.lacesAfterMinutes), minutes(c.tinyCraftingAfterMinutes));
			default -> 0;
		};
	}

	private static long minutes(double m) {
		return Math.round(Math.max(0, m) * 60 * 20);
	}

	private static int stageAt(long t) {
		int stage = 1;
		for (int s = 2; s <= LAST_STAGE; s++) {
			if (t >= startOf(s)) {
				stage = s;
			}
		}
		return stage;
	}

	public static void start(MinecraftServer server) {
		running = true;
		everStarted = true;
		ticks = 0;
		Persist.markDirty();
		PointlessCommand.setStage(server, stageAt(0));
	}

	/**
	 * autoStart: the first time someone joins a fresh world in survival, start the run for them, so nobody needs
	 * commands (singleplayer without cheats, or a friend hosting). Never fires again once the world has started,
	 * or if the host already set a stage by hand.
	 */
	public static void maybeAutoStart(MinecraftServer server, ServerPlayer joined) {
		if (!Config.get().autoStart || everStarted || running || ModState.stage != 0) {
			return;
		}
		if (joined.isRemoved() || joined.isCreative() || joined.isSpectator()) {
			return;
		}
		start(server);
	}

	public static void stop() {
		running = false;
		Persist.markDirty();
		hideBar();
	}

	/** A stage set by hand while the clock runs moves the clock there, so the countdown carries on from it. */
	public static void jumpTo(int stage) {
		if (!running) {
			return;
		}
		if (stage <= 0) {
			stop();
			return;
		}
		ticks = startOf(Math.min(stage, LAST_STAGE));
		Persist.markDirty();
	}

	/** Ticks until the next stage, or -1 if there isn't one. */
	public static long untilNext() {
		if (!running || ModState.stage >= LAST_STAGE) {
			return -1;
		}
		return Math.max(0, startOf(ModState.stage + 1) - ticks);
	}

	public static String format(long t) {
		long s = (t + 19) / 20;
		return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
	}

	public static void tick(MinecraftServer server, List<ServerPlayer> players) {
		if (!running) {
			return;
		}
		boolean playing = players.stream().anyMatch(p -> !p.isCreative() && !p.isSpectator());
		if (!ModState.paused && playing) {
			ticks++;
			int target = stageAt(ticks);
			if (target > ModState.stage) {
				PointlessCommand.setStage(server, target);
			}
			if (ticks % 1200 == 0) {
				Persist.markDirty();
			}
			long left = untilNext();
			// Tick-tock for the last five seconds.
			if (left > 0 && left <= 100 && left % 20 == 0) {
				for (ServerPlayer p : players) {
					Util.soundTo(p, SoundEvents.NOTE_BLOCK_HAT, 1f, left <= 40 ? 1.6f : 1.2f);
				}
			}
		}
		if (ModState.now() % 10 == 0) {
			updateBar(players);
		}
	}

	private static void updateBar(List<ServerPlayer> players) {
		long left = untilNext();
		if (left < 0 || !Config.get().countdownBar) {
			hideBar();
			return;
		}
		if (bar == null) {
			bar = new ServerBossEvent(UUID.randomUUID(), Component.empty(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
		}
		int next = ModState.stage + 1;
		long length = Math.max(1, startOf(next) - startOf(ModState.stage));
		bar.setProgress(Math.clamp((float) left / length, 0f, 1f));
		Component what = Config.get().countdownNamesNextMod
				? Component.translatable("perftweaks.stage." + next + ".title")
				: Component.translatable("perftweaks.clock.mystery");
		Component name = ModState.paused
				? Component.translatable("perftweaks.clock.paused", what)
				: Component.translatable("perftweaks.clock.next", what, format(left));
		bar.setName(name.copy().withStyle(left <= 600 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
		bar.setColor(left <= 600 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
		for (ServerPlayer p : players) {
			if (!bar.getPlayers().contains(p)) {
				bar.addPlayer(p);
			}
		}
	}

	private static void hideBar() {
		if (bar != null) {
			bar.removeAllPlayers();
			bar = null;
		}
	}

	public static void onLeave(ServerPlayer p) {
		if (bar != null) {
			bar.removePlayer(p);
		}
	}

	public static void reset() {
		everStarted = false;
		hideBar();
		running = false;
		ticks = 0;
	}
}
