package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.BreathShape;
import dev.pointless.perftweaks.Net;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/**
 * The goofy part. Every breath blows you up like a balloon: the chest swells out, the cheeks puff and the arms
 * float up and back. Then the air comes out like a let-go balloon: you buzz, your head
 * flaps, your arms flap like a chicken and you wobble back down like jelly. The emptier your lungs were, the bigger
 * the gasp. A mega breath blows you up enormous and spins you round on the spot while it all squirts out.
 */
public final class BreathAnimator {
	private BreathAnimator() {
	}

	/** How blown up you are: 0 = normal, 1 = full balloon. Overshoots going in, wobbles below 0 coming out. */
	public static float inflation(float t, float size) {
		float in = BreathShape.inhaleSeconds(size);
		float out = BreathShape.exhaleAt(size);
		if (t < 0f || t > out + 3f) {
			return 0f;
		}
		if (t < in) {
			return easeOutBack(t / in);
		}
		if (t < out) {
			// Holding it: a jiggly balloon.
			return 1f + 0.08f * Mth.sin((t - in) * 45f);
		}
		float u = t - out;
		if (BreathShape.mega(size)) {
			// Goes down slowly while it spins round.
			return (float) (Math.exp(-1.6 * u) * Math.cos(7.0 * u));
		}
		return (float) (Math.exp(-4.0 * u) * Math.cos(13.0 * u));
	}

	/** The "pbbbbt" while the air rushes out: 1 right after letting go, down to 0. */
	public static float raspberry(float t, float size) {
		float u = t - BreathShape.exhaleAt(size);
		float length = BreathShape.mega(size) ? BreathShape.MEGA_DEFLATE_SECONDS : 0.45f;
		if (u < 0f || u > length) {
			return 0f;
		}
		return 1f - u / length;
	}

	private static float easeOutBack(float x) {
		float c1 = 2.4f;
		float c3 = c1 + 1f;
		float y = x - 1f;
		return 1f + c3 * y * y * y + c1 * y * y;
	}

	public static void apply(HumanoidModel<?> model, AvatarRenderState state) {
		ClientVisuals.Look look = ClientVisuals.get(state.id);
		if (look == null) {
			return;
		}
		float age = state.ageInTicks;
		float t = look.sinceBreath();
		float size = look.breathSize;
		boolean mega = BreathShape.mega(size);
		float k = inflation(t, size) * size;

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

		ModelPart root = model.root();
		ModelPart body = model.body;
		ModelPart head = model.head;
		float up = Math.max(k, 0f);

		// Balloon chest. Squashes flat when it over-deflates.
		float chest = k - deflate;
		body.zScale *= 1f + 0.9f * chest;
		body.xScale *= 1f + 0.25f * chest;
		body.yScale *= 1f + 0.06f * up + 0.1f * Math.min(chest, 0f);
		body.z -= 0.9f * chest;

		// Puffed-out cheeks.
		head.xScale *= 1f + 0.22f * up;
		head.zScale *= 1f + 0.12f * up;
		head.yScale *= 1f - 0.04f * up;

		// Shoulders up, arms float out, head tips back.
		float tip = Math.min(k, 1.4f);
		model.rightArm.zRot += 0.45f * k;
		model.leftArm.zRot -= 0.45f * k;
		model.rightArm.x -= 0.9f * up;
		model.leftArm.x += 0.9f * up;
		model.rightArm.y -= 1.0f * up;
		model.leftArm.y -= 1.0f * up;
		// Arms pushed back by the balloon chest, so it shows from the side too.
		model.rightArm.xRot += 0.55f * Math.min(up, 1.6f);
		model.leftArm.xRot += 0.55f * Math.min(up, 1.6f);
		head.y -= 1.3f * up;
		head.xRot -= 0.3f * tip;

		// Letting it out: buzzing all over, head flapping, arms flapping like a chicken.
		float r = raspberry(t, size) * Math.min(size, 1.6f);
		if (r > 0f) {
			float buzz = Mth.sin(age * 4.1f) * r;
			body.x += 0.4f * buzz;
			head.x += 0.6f * buzz;
			head.zRot += 0.12f * buzz;
			head.yRot += 0.35f * Mth.sin(age * 3.3f) * r;
			float flap = Mth.sin(age * 2.6f) * r;
			model.rightArm.zRot += 0.25f * r + 0.55f * flap;
			model.leftArm.zRot -= 0.25f * r + 0.55f * flap;
		}

		if (mega) {
			float in = BreathShape.inhaleSeconds(size);
			float out = BreathShape.exhaleAt(size);
			if (t > in && t < out) {
				// So full it might pop: trembling.
				body.x += 0.3f * Mth.sin(age * 5.1f);
				head.zRot += 0.07f * Mth.sin(age * 4.3f);
			}
			float u = t - out;
			float length = BreathShape.MEGA_DEFLATE_SECONDS;
			if (u > 0f && u < length + 0.5f) {
				// Like a let-go balloon, but feet stay on the ground: spins round on the spot, top half wobbling.
				float x = Math.min(u / length, 1f);
				root.yRot += BreathShape.megaSpin(u);
				body.zRot += 0.2f * Mth.sin(u * 9f) * (1f - x);
				head.zRot += 0.3f * Mth.sin(u * 9f + 0.6f) * (1f - x);
			}
		}

		if (suffocating) {
			// Shaking all over, head swelling and throbbing like a balloon about to burst.
			float shake = Mth.sin(age * 3.1f) * 0.25f;
			body.x += shake;
			head.x += shake * 1.2f;
			head.zRot += Mth.sin(age * 2.3f) * 0.08f;
			float throb = 0.12f + 0.06f * Mth.sin(age * 0.7f);
			head.xScale *= 1f + throb;
			head.yScale *= 1f + throb;
			head.zScale *= 1f + throb;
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
