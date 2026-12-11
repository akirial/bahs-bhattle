package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.PerfTweaks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import java.util.ArrayDeque;

/**
 * Plays the voice lines: in your ear wherever you walk (not from a spot in the world), on the Voice/Speech volume
 * slider, one at a time so two lines never talk over each other.
 */
public final class ClientVoice {
	private static final ArrayDeque<Net.Voice> QUEUE = new ArrayDeque<>();
	private static SoundInstance current;

	private ClientVoice() {
	}

	public static void accept(Net.Voice voice) {
		if (QUEUE.size() < 3) {
			QUEUE.add(voice);
		}
		tick();
	}

	public static void tick() {
		Minecraft mc = Minecraft.getInstance();
		if (current != null && mc.getSoundManager().isActive(current)) {
			return;
		}
		current = null;
		Net.Voice next = QUEUE.poll();
		if (next == null) {
			return;
		}
		current = new SimpleSoundInstance(PerfTweaks.id("voice." + next.line()), SoundSource.VOICE, next.volume(), 1f,
				RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
		mc.getSoundManager().play(current);
	}

	public static void reset() {
		QUEUE.clear();
		if (current != null) {
			Minecraft.getInstance().getSoundManager().stop(current);
			current = null;
		}
	}
}
