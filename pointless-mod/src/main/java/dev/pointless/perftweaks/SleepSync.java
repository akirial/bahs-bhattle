package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** To skip the night, everyone in bed has to breathe together: 3, 2, 1, BREATHE! Three times in a row. */
public final class SleepSync {
	private static final int CYCLE = 70;
	private static final int WINDOW_START = 33;
	private static final int WINDOW_END = 56;

	private static long cycleStart = -1;
	private static int successes;
	private static boolean allowed;

	private SleepSync() {
	}

	public static boolean allowResettingTime(Player player) {
		if (!ModState.active(1) || !Config.get().syncBreathingToSkipNight) {
			return true;
		}
		return allowed;
	}

	public static void tick(MinecraftServer server, long now) {
		List<ServerPlayer> sleepers = new ArrayList<>();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (p.isSleeping() && !ModState.exempt(p)) {
				sleepers.add(p);
			}
		}
		if (sleepers.isEmpty() || !ModState.active(1) || !Config.get().syncBreathingToSkipNight) {
			cycleStart = -1;
			successes = 0;
			allowed = false;
			return;
		}
		if (allowed) {
			return;
		}
		if (cycleStart < 0) {
			cycleStart = now + 40;
			for (ServerPlayer p : sleepers) {
				p.sendSystemMessage(Component.translatable("perftweaks.sleep.intro").withStyle(ChatFormatting.AQUA));
			}
		}
		long t = now - cycleStart;
		if (t < 0) {
			return;
		}
		Component title = null;
		float pitch = 1f;
		if (t == 0) {
			title = Component.literal("3");
			pitch = 0.8f;
		} else if (t == 11) {
			title = Component.literal("2");
			pitch = 0.9f;
		} else if (t == 22) {
			title = Component.literal("1");
			pitch = 1.0f;
		} else if (t == WINDOW_START + 3) {
			title = Component.translatable("perftweaks.sleep.breathe").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD);
			pitch = 1.5f;
		}
		if (title != null) {
			for (ServerPlayer p : sleepers) {
				Util.title(p, title, Component.translatable("perftweaks.sleep.progress", successes), 0, 12, 4);
				Util.soundTo(p, SoundEvents.NOTE_BLOCK_SNARE, 1f, pitch);
			}
		}
		if (t == WINDOW_END + 1) {
			boolean everyone = true;
			for (ServerPlayer p : sleepers) {
				long b = ModState.data(p).lastBreathTick - cycleStart;
				if (b < WINDOW_START || b > WINDOW_END) {
					everyone = false;
					break;
				}
			}
			if (everyone) {
				successes++;
			} else {
				successes = 0;
			}
			for (ServerPlayer p : sleepers) {
				if (successes >= 3) {
					Util.title(p, Component.translatable("perftweaks.sleep.done").withStyle(ChatFormatting.GREEN), null, 0, 30, 10);
					Util.soundTo(p, SoundEvents.PLAYER_LEVELUP, 1f, 1.2f);
				} else if (everyone) {
					Util.title(p, Component.empty(), Component.translatable("perftweaks.sleep.in_sync", successes).withStyle(ChatFormatting.GREEN), 0, 20, 5);
					Util.soundTo(p, SoundEvents.NOTE_BLOCK_BELL, 1f, 1.5f);
				} else {
					Util.title(p, Component.empty(), Component.translatable("perftweaks.sleep.out_of_sync").withStyle(ChatFormatting.RED), 0, 20, 5);
					Util.soundTo(p, SoundEvents.NOTE_BLOCK_DIDGERIDOO, 1f, 0.6f);
				}
			}
			if (successes >= 3) {
				allowed = true;
			}
			cycleStart += CYCLE;
		}
	}
}
