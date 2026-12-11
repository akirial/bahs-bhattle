package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * The goofy part: every breath puffs the chest out like a balloon, the shoulders shoot up, the head tips back,
 * then it all wobbles back down like jelly.
 */
public final class BreathAnimator {
	private BreathAnimator() {
	}

	/** How puffed up the chest is, 0 = normal, 1 = full balloon. Can go below 0 when it over-deflates. */
	public static float inflation(float t) {
		if (t < 0f || t > 2.2f) {
			return 0f;
		}
		if (t < 0.28f) {
			return easeOutBack(t / 0.28f);
		}
		if (t < 0.55f) {
			return 1f + 0.07f * Mth.sin((t - 0.28f) * 45f);
		}
		float u = t - 0.55f;
		return (float) (Math.exp(-4.0 * u) * Math.cos(13.0 * u));
	}

	private static float easeOutBack(float x) {
		float c1 = 2.4f;
		float c3 = c1 + 1f;
		float y = x - 1f;
		return 1f + c3 * y * y * y + c1 * y * y;
	}

	public static void apply(PlayerModel model, AvatarRenderState state) {
		ClientVisuals.Look look = ClientVisuals.get(state.id);
		if (look == null) {
			return;
		}
		float age = state.ageInTicks;
		float k = inflation(look.sinceBreath());

		// Hyperventilating: rapid little puffs on top.
		if (look.has(Net.Visual.HYPERVENTILATING)) {
			k += 0.35f * Math.abs(Mth.sin(age * 0.9f));
		}
		// Running out of air: the chest slowly shrivels.
		float deflate = (1f - Math.clamp(look.lung, 0f, 1f)) * 0.22f;
		boolean suffocating = look.has(Net.Visual.SUFFOCATING);
		if (suffocating) {
			deflate = 0.3f;
		}

		ModelPart body = model.body;
		float chest = k - deflate;
		body.zScale *= 1f + 0.85f * chest;
		body.xScale *= 1f + 0.2f * chest;
		body.yScale *= 1f + 0.05f * Math.max(chest, 0f);
		body.z -= 0.5f * chest;

		// Shoulders up, arms flap out, head tips back.
		float up = Math.max(k, 0f);
		model.rightArm.zRot += 0.4f * k;
		model.leftArm.zRot -= 0.4f * k;
		model.rightArm.x -= 0.9f * up;
		model.leftArm.x += 0.9f * up;
		model.rightArm.y -= 1.0f * up;
		model.leftArm.y -= 1.0f * up;
		model.head.y -= 1.3f * up;
		model.head.xRot -= 0.3f * k;

		if (suffocating) {
			// Shaking all over.
			float shake = Mth.sin(age * 3.1f) * 0.25f;
			body.x += shake;
			model.head.x += shake * 1.2f;
			model.head.zRot += Mth.sin(age * 2.3f) * 0.08f;
			model.rightArm.zRot += 0.15f + Mth.sin(age * 2.7f) * 0.1f;
			model.leftArm.zRot -= 0.15f + Mth.sin(age * 2.9f) * 0.1f;
		}

		if (look.has(Net.Visual.FAINTED)) {
			// Limp: arms dangle, head flops forward and sways.
			model.rightArm.xRot = 0.1f;
			model.leftArm.xRot = 0.1f;
			model.rightArm.zRot = 0.05f;
			model.leftArm.zRot = -0.05f;
			model.head.xRot = 0.9f;
			model.head.zRot = Mth.sin(age * 0.2f) * 0.3f;
			body.xRot += 0.2f;
		}

		if (look.has(Net.Visual.TYING)) {
			// Hands down at the shoes, fiddling with the laces.
			float fiddle = Mth.sin(age * 1.6f) * 0.18f;
			model.rightArm.xRot = -0.55f + fiddle;
			model.leftArm.xRot = -0.55f - fiddle;
			model.rightArm.zRot = -0.15f;
			model.leftArm.zRot = 0.15f;
		}

		// A lace just snapped: a startled jump of the head.
		float snap = look.sinceSnap();
		if (snap >= 0f && snap < 0.4f) {
			model.head.y -= Mth.sin(snap / 0.4f * Mth.PI) * 1.2f;
		}
	}
}
