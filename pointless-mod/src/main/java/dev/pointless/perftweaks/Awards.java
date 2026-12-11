package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** End-of-video awards ceremony, based on everyone's stats. */
public final class Awards {
	private record Award(String key, String stat) {
	}

	private record Winner(Award award, String name, int value) {
	}

	private static final List<Award> AWARDS = List.of(
			new Award("breather", "breaths"),
			new Award("forgot", "forgot"),
			new Award("panic", "hyper"),
			new Award("clumsy", "trips"),
			new Award("butterfingers", "drops"),
			new Award("stomper", "stomps"),
			new Award("chef", "crafts"),
			new Award("fell", "fell"),
			new Award("pancake", "squished"),
			new Award("saboteur", "sabotage"),
			new Award("drip", "shoe_drops"),
			new Award("least_alive", "deaths"));

	private Awards() {
	}

	public static void start(MinecraftServer server) {
		List<Winner> winners = new ArrayList<>();
		for (Award a : AWARDS) {
			String best = null;
			int bestValue = 0;
			for (Map.Entry<UUID, PlayerData> e : ModState.allEntries()) {
				int v = e.getValue().stat(a.stat);
				if (v > bestValue) {
					bestValue = v;
					best = e.getValue().name;
				}
			}
			if (best != null) {
				winners.add(new Winner(a, best, bestValue));
			}
		}
		if (winners.isEmpty()) {
			broadcast(server, p -> p.sendSystemMessage(Component.translatable("perftweaks.awards.none")));
			return;
		}
		broadcast(server, p -> Util.title(p, Component.translatable("perftweaks.awards.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("perftweaks.awards.subtitle"), 10, 60, 10));
		long delay = 80;
		for (Winner w : winners) {
			long start = delay;
			// Drum roll...
			for (int i = 0; i < 40; i += 3) {
				float pitch = 0.8f + i / 80f;
				ModState.schedule(start + i, () -> broadcast(server, p -> Util.soundTo(p, SoundEvents.NOTE_BLOCK_SNARE, 0.8f, pitch)));
			}
			ModState.schedule(start + 42, () -> broadcast(server, p -> {
				Util.title(p, Component.translatable("perftweaks.award." + w.award.key).withStyle(ChatFormatting.GOLD),
						Component.translatable("perftweaks.awards.winner", w.name, w.value).withStyle(ChatFormatting.YELLOW), 5, 50, 5);
				Util.soundTo(p, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
			}));
			delay += 100;
		}
		ModState.schedule(delay, () -> broadcast(server, p -> {
			p.sendSystemMessage(Component.translatable("perftweaks.awards.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
			for (Winner w : winners) {
				p.sendSystemMessage(Component.literal(" - ").append(Component.translatable("perftweaks.award." + w.award.key).withStyle(ChatFormatting.GOLD))
						.append(Component.literal(": " + w.name + " (" + w.value + ")").withStyle(ChatFormatting.WHITE)));
			}
		}));
	}

	private static void broadcast(MinecraftServer server, java.util.function.Consumer<ServerPlayer> action) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			action.accept(p);
		}
	}
}
