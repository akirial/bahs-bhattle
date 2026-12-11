package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.BreathShape;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/** What your own breathing does to your view: it squeezes in as you suck air in and wobbles as it comes out. */
public final class BreathCamera {
	private BreathCamera() {
	}

	private static ClientVisuals.Look mine() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.getCameraEntity() != mc.player) {
			return null;
		}
		return ClientVisuals.get(mc.player.getId());
	}

	/** Multiplies the field of view. */
	public static float fovScale() {
		ClientVisuals.Look look = mine();
		if (look == null) {
			return 1f;
		}
		float k = BreathAnimator.inflation(look.sinceBreath(), look.breathSize) * look.breathSize;
		return 1f - 0.06f * Math.clamp(k, -1f, 2.5f);
	}

	/** Degrees to tilt the camera sideways, first person only. */
	public static float roll() {
		ClientVisuals.Look look = mine();
		if (look == null || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
			return 0f;
		}
		float t = look.sinceBreath();
		float size = look.breathSize;
		float r = BreathAnimator.raspberry(t, size);
		if (r <= 0f) {
			return 0f;
		}
		float seconds = (System.nanoTime() % 1_000_000_000_000L) / 1_000_000_000f;
		if (BreathShape.mega(size)) {
			// Spinning round on the spot: big slow sways on top of the buzz.
			return r * (9f * Mth.sin(seconds * 9f) + 2.5f * Mth.sin(seconds * 47f));
		}
		return r * Math.min(size, 1.6f) * 2.2f * Mth.sin(seconds * 47f);
	}
}
