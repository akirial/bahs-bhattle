package dev.pointless.perftweaks;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Goofy voice lines that introduce each mod the first time it happens to a player. Only that player hears them.
 * The sounds live in assets/perftweaks/sounds/voice/, so anyone can swap in their own recordings.
 */
public final class VoiceLines {
	public enum Line {
		/** First time the lungs run low: "Ope! Don't forget to breathe!" */
		BREATHE("breathe", 1),
		/** First time someone dies from not breathing. */
		FORGOT("forgot", 0),
		/** First lace that comes undone: "Uh oh! Your shoe's untied!" */
		LACES("laces", 2),
		/** First trip: "Oof! That must have hurt." */
		TRIP("trip", 0),
		/** First shrink onto a crafting table. */
		TINY("tiny", 3);

		public final String id;
		/** The mod's title card that shows with this line, or 0 for none. */
		public final int titleStage;

		Line(String id, int titleStage) {
			this.id = id;
			this.titleStage = titleStage;
		}

		public static Line byId(String id) {
			for (Line line : values()) {
				if (line.id.equals(id)) {
					return line;
				}
			}
			return null;
		}
	}

	private VoiceLines() {
	}

	/** Plays the line if this is the first time it has happened to this player. Returns true if it played. */
	public static boolean once(ServerPlayer p, PlayerData d, Line line) {
		if (!Config.get().voiceLines || d.heardLines.contains(line)) {
			return false;
		}
		d.heardLines.add(line);
		Persist.markDirty();
		play(p, line);
		return true;
	}

	/** Plays the line now, heard before or not (for /pointless voice). */
	public static void play(ServerPlayer p, Line line) {
		Config c = Config.get();
		if (line.titleStage > 0 && c.stageTitleCards) {
			Util.title(p, Component.translatable("perftweaks.stage." + line.titleStage + ".title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
					Component.translatable("perftweaks.voice." + line.id + ".subtitle").withStyle(ChatFormatting.YELLOW), 5, 90, 20);
		}
		if (ServerPlayNetworking.canSend(p, Net.Voice.TYPE)) {
			ServerPlayNetworking.send(p, new Net.Voice(line.id, (float) c.voiceVolume));
		}
	}

	/** How long breathing (and the first trip) waits while an intro plays. */
	public static int graceTicks() {
		return Config.ticks(Config.get().introGraceSeconds);
	}
}
