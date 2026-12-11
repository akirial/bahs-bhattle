package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.resources.Identifier;

/** Stage 1: press E to breathe. */
public final class Breathing {
	public static final Identifier FAINT_SPEED = PerfTweaks.id("faint_speed");
	public static final Identifier FAINT_JUMP = PerfTweaks.id("faint_jump");

	private Breathing() {
	}

	public static void tick(ServerPlayer p, PlayerData d, long now) {
		Config c = Config.get();

		if (d.fainted) {
			if (now >= d.faintUntil) {
				wakeUp(p, d);
			} else {
				if (now % 4 == 0) {
					Visuals.dizzyStars(p, now);
				}
				return;
			}
		}
		if (now < d.hyperUntil && now % 4 == 0) {
			Visuals.dizzyStars(p, now);
		}

		// No suffocating while choosing shoes.
		if (d.pickerOpen) {
			return;
		}

		// Underwater the normal air bubbles take over. Pressing E down there is a bad idea.
		if (p.isUnderWater()) {
			if (d.suffocationTicks > 0) {
				stopSuffocating(p, d);
			}
			return;
		}
		d.inhaledWater = false;

		if (now % 10 == 0) {
			d.panicking = !p.level().getEntitiesOfClass(Creeper.class, p.getBoundingBox().inflate(8), cr -> cr.getSwellDir() > 0).isEmpty();
		}

		double seconds = c.breathRestSeconds;
		boolean busy = p.isSwinging() || p.hurtTime > 0 || (!p.onGround() && d.movedY > 0.05 * p.getScale());
		if (busy) {
			seconds = Math.min(seconds, c.breathBusySeconds);
		}
		if (p.isSprinting()) {
			seconds = Math.min(seconds, c.breathSprintSeconds);
		}
		if (d.panicking) {
			seconds = Math.min(seconds, c.breathPanicSeconds);
		}
		seconds *= d.shoe.breathMultiplier();

		if (d.lung > 0) {
			d.lung = (float) Math.max(0, d.lung - 1.0 / (seconds * 20.0));
			if (d.lung <= 0) {
				Util.soundTo(p, SoundEvents.PLAYER_HURT_DROWN, 0.6f, 1.2f);
			}
			return;
		}

		// Out of breath.
		d.suffocationTicks++;
		int passOut = Config.ticks(c.passOutSeconds);
		if (d.suffocationTicks % 20 == 1) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false, false));
			d.slowedBySuffocation = true;
			float urgency = (float) d.suffocationTicks / passOut;
			Util.soundTo(p, SoundEvents.WARDEN_HEARTBEAT, 0.6f + urgency, 1.0f + urgency * 0.6f);
		}
		if (d.suffocationTicks % 5 == 0) {
			Visuals.suffocationBubbles(p);
		}
		if (d.suffocationTicks >= passOut) {
			d.addStat("forgot", 1);
			Damage.kill(p, Damage.FORGOT_TO_BREATHE);
		}
	}

	public static void onBreathe(ServerPlayer p) {
		if (!ModState.active(1) || ModState.exempt(p)) {
			return;
		}
		PlayerData d = ModState.data(p);
		long now = ModState.now();
		Config c = Config.get();

		if (p.isUnderWater()) {
			// You breathed in a lake.
			p.setAirSupply(0);
			d.inhaledWater = true;
			Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_HURT_DROWN, 1f, 0.8f, 16);
			Util.actionBar(p, Component.translatable("perftweaks.breathe.water").withStyle(ChatFormatting.AQUA));
			d.addStat("water", 1);
			return;
		}
		if (d.fainted) {
			return;
		}

		d.lung = 1f;
		if (d.suffocationTicks > 0) {
			stopSuffocating(p, d);
		}
		d.lastBreathTick = now;
		d.addStat("breaths", 1);

		// Breathing too fast makes you dizzy. Keep doing it and you pass out.
		long window = Config.ticks(c.hyperventilationWindowSeconds);
		d.recentBreaths.addLast(now);
		while (!d.recentBreaths.isEmpty() && now - d.recentBreaths.peekFirst() > window) {
			d.recentBreaths.removeFirst();
		}
		if (d.recentBreaths.size() > c.hyperventilationBreaths) {
			d.recentBreaths.clear();
			if (now < d.hyperUntil + 120) {
				faint(p, d, now);
			} else {
				d.hyperUntil = now + 100;
				p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 160, 0, false, false, false));
				Util.actionBar(p, Component.translatable("perftweaks.breathe.hyper").withStyle(ChatFormatting.YELLOW));
				d.addStat("hyper", 1);
			}
		}

		float scale = p.getScale();
		float pitch = (0.9f + p.getRandom().nextFloat() * 0.2f) * (scale < 0.5f ? 1.8f : 1f);
		if (now < d.hyperUntil) {
			pitch += 0.3f;
		}
		Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_BREATH, 1.0f, pitch, c.breathingHeardWithinBlocks);
		Visuals.broadcast(p, Net.Visual.EVENT_BREATH);
		ModState.schedule(9, () -> {
			if (p.isAlive() && !p.isRemoved()) {
				Visuals.exhalePuff(p);
			}
		});
	}

	private static void stopSuffocating(ServerPlayer p, PlayerData d) {
		d.suffocationTicks = 0;
		if (d.slowedBySuffocation) {
			p.removeEffect(MobEffects.SLOWNESS);
			d.slowedBySuffocation = false;
		}
	}

	private static void faint(ServerPlayer p, PlayerData d, long now) {
		d.fainted = true;
		d.faintUntil = now + 60;
		d.hyperUntil = -1;
		p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false, false));
		Attrs.set(p, Attributes.MOVEMENT_SPEED, FAINT_SPEED, -1.0);
		Attrs.set(p, Attributes.JUMP_STRENGTH, FAINT_JUMP, -1.0);
		Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_BIG_FALL, 1f, 0.8f, 16);
		Util.title(p, Component.translatable("perftweaks.breathe.faint").withStyle(ChatFormatting.YELLOW), null, 0, 50, 10);
		Visuals.faceplantDust(p);
		d.addStat("faints", 1);
	}

	public static void wakeUp(ServerPlayer p, PlayerData d) {
		d.fainted = false;
		d.lung = Math.max(d.lung, 0.5f);
		Attrs.remove(p, Attributes.MOVEMENT_SPEED, FAINT_SPEED);
		Attrs.remove(p, Attributes.JUMP_STRENGTH, FAINT_JUMP);
	}
}
