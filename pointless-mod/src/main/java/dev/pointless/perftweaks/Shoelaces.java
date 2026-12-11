package dev.pointless.perftweaks;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Stage 2: your laces come untied and you trip until you tie them. */
public final class Shoelaces {
	public static final byte STUMBLE = 0;
	public static final byte DROP = 1;
	public static final byte FACEPLANT = 2;

	private Shoelaces() {
	}

	public static boolean moving(ServerPlayer p, PlayerData d) {
		return d.moved > 0.03 * p.getScale();
	}

	public static void tick(ServerPlayer p, PlayerData d, long now) {
		if (d.pickerOpen) {
			return;
		}
		Config c = Config.get();
		RandomSource rnd = p.getRandom();
		boolean moving = moving(p, d);

		if (!d.untied) {
			if (moving && p.onGround() && d.fainted == false) {
				double seconds = (p.isSprinting() ? c.laceUntieSprintingSeconds : c.laceUntieWalkingSeconds) / d.shoe.untieMultiplier;
				if (rnd.nextDouble() < 1.0 / (seconds * 20.0)) {
					untie(p, d);
				}
			}
			d.tieTicks = 0;
			return;
		}

		// Untied.
		if (moving) {
			d.tripCountdown--;
			if (now % 4 == 0) {
				Visuals.laceTrail(p);
			}
			if (d.tripCountdown <= 0 && p.onGround()) {
				trip(p, d, chooseTrip(p, d, rnd));
			}
		}

		// Tying: hold G, crouch, look down at your feet, stand still.
		if (d.tieKeyHeld) {
			boolean canTie = p.isShiftKeyDown() && p.getXRot() > 55 && d.moved < 0.01 && p.hurtTime == 0 && d.grid == null && !d.fainted;
			if (canTie) {
				d.tieTicks++;
				if (d.tieTicks % 12 == 1) {
					Util.soundNear(p.level(), p.position(), Util.holder(SoundEvents.LEAD_UNTIED),
							0.5f, 1.4f + rnd.nextFloat() * 0.3f, 8);
				}
				if (d.tieTicks >= tieTicks(d)) {
					tie(p, d);
				}
			} else {
				d.tieTicks = 0;
				if (now >= d.nextTieHint) {
					d.nextTieHint = now + 40;
					Util.actionBar(p, Component.translatable(d.grid != null ? "perftweaks.laces.tiny" : "perftweaks.laces.how").withStyle(ChatFormatting.GRAY));
				}
			}
		} else {
			d.tieTicks = 0;
		}
	}

	public static int tieTicks(PlayerData d) {
		return Config.ticks(Config.get().tieSeconds * d.shoe.tieMultiplier);
	}

	public static void untie(ServerPlayer p, PlayerData d) {
		Config c = Config.get();
		d.untied = true;
		d.tieTicks = 0;
		d.tripCountdown = nextTripTicks(p.getRandom(), c);
		Util.soundNear(p.level(), p.position(), SoundEvents.LEAD_BREAK, 0.7f, 1.6f, 10);
		Visuals.laceSnap(p);
		Visuals.broadcast(p, Net.Visual.EVENT_SNAP);
		Component name = Component.translatable(d.shoe.nameKey());
		Util.actionBar(p, Component.translatable("perftweaks.laces.untied", name).withStyle(ChatFormatting.RED));
		if (!d.shownTieHelp) {
			d.shownTieHelp = true;
			p.sendSystemMessage(Component.translatable("perftweaks.laces.help").withStyle(ChatFormatting.GRAY));
		}
		// "Uh oh! Your shoe's untied!" The first trip waits until it has finished.
		if (VoiceLines.once(p, d, VoiceLines.Line.LACES)) {
			d.tripCountdown = Math.max(d.tripCountdown, VoiceLines.graceTicks());
		}
		d.addStat("untied", 1);
	}

	private static int nextTripTicks(RandomSource rnd, Config c) {
		int min = Config.ticks(c.tripMinSeconds);
		int max = Math.max(min + 1, Config.ticks(c.tripMaxSeconds));
		return min + rnd.nextInt(max - min);
	}

	public static void tie(ServerPlayer p, PlayerData d) {
		d.untied = false;
		d.tieTicks = 0;
		Util.soundNear(p.level(), p.position(), SoundEvents.LEAD_TIED, 1f, 1.2f, 10);
		Util.soundTo(p, SoundEvents.PLAYER_LEVELUP, 0.3f, 2.0f);
		p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.2 * p.getScale(), p.getZ(), 6,
				0.3 * p.getScale(), 0.1 * p.getScale(), 0.3 * p.getScale(), 0);
		Util.actionBar(p, Component.translatable("perftweaks.laces.tied").withStyle(ChatFormatting.GREEN));
		Visuals.broadcast(p, Net.Visual.EVENT_UPDATE);
		d.addStat("tied", 1);
	}

	private static byte chooseTrip(ServerPlayer p, PlayerData d, RandomSource rnd) {
		if (d.shoe == ShoeType.NEW_VALANCE) {
			return STUMBLE; // orthopedic support: dads never fully fall over
		}
		int roll = rnd.nextInt(100);
		int faceplant = d.shoe == ShoeType.HONKERS ? 45 : 20;
		if (roll < faceplant) {
			return FACEPLANT;
		}
		if (roll < faceplant + 30 && !p.getMainHandItem().isEmpty()) {
			return DROP;
		}
		return STUMBLE;
	}

	public static void trip(ServerPlayer p, PlayerData d, byte kind) {
		long now = ModState.now();
		float s = p.getScale();
		RandomSource rnd = p.getRandom();
		Vec3 fwd = Util.forward(p);
		d.lastTripTick = now;
		d.tripCountdown = nextTripTicks(rnd, Config.get());
		d.addStat("trips", 1);
		VoiceLines.once(p, d, VoiceLines.Line.TRIP);

		if (d.shoe == ShoeType.HONKERS) {
			Util.soundNear(p.level(), p.position(), SoundEvents.NOTE_BLOCK_DIDGERIDOO, 1.2f, 1.4f, 16);
		}

		switch (kind) {
			case DROP -> {
				ItemStack held = p.getMainHandItem();
				if (held.isEmpty()) {
					trip(p, d, STUMBLE);
					return;
				}
				ItemStack dropped = held.copy();
				p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				if (d.grid != null && TinyCrafting.dropIntoCellAhead(p, d.grid, dropped)) {
					// fell onto the crafting grid
				} else {
					Vec3 at = p.getEyePosition().add(fwd.scale(0.3 * s));
					ItemEntity e = Util.dropAt(p.level(), at, dropped);
					e.setDeltaMovement(fwd.x * 0.3 * Math.max(s, 0.2), 0.25 * Math.max(s, 0.2), fwd.z * 0.3 * Math.max(s, 0.2));
					e.setPickUpDelay(30);
				}
				Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_SMALL_FALL, 1f, 1.2f, 12);
				Util.actionBar(p, Component.translatable("perftweaks.laces.dropped").withStyle(ChatFormatting.RED));
				d.addStat("drops", 1);
				nudge(p, fwd.scale(0.15 * s), 0.05 * s);
			}
			case FACEPLANT -> {
				nudge(p, fwd.scale(0.45 * s), 0.15 * s);
				p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2, false, false, false));
				Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_BIG_FALL, 1f, 0.9f, 16);
				Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_HURT, 0.7f, 1.3f, 16);
				Visuals.faceplantDust(p);
				Util.actionBar(p, Component.translatable(d.shoe == ShoeType.AIR_FARCE ? "perftweaks.laces.creased" : "perftweaks.laces.faceplant")
						.withStyle(ChatFormatting.RED));
				d.addStat("faceplants", 1);
			}
			default -> {
				Vec3 side = new Vec3(-fwd.z, 0, fwd.x).scale((rnd.nextBoolean() ? 1 : -1) * 0.25 * s);
				nudge(p, side.add(fwd.scale(0.1 * s)), 0.08 * s);
				Util.soundNear(p.level(), p.position(), SoundEvents.PLAYER_SMALL_FALL, 1f, 1.0f, 12);
				Util.actionBar(p, Component.translatable("perftweaks.laces.stumble").withStyle(ChatFormatting.GOLD));
			}
		}
		if (ServerPlayNetworking.canSend(p, Net.Trip.TYPE)) {
			ServerPlayNetworking.send(p, new Net.Trip(kind));
		}
	}

	private static void nudge(ServerPlayer p, Vec3 horizontal, double up) {
		p.setDeltaMovement(p.getDeltaMovement().add(horizontal.x, up, horizontal.z));
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
	}

	/** Walking right next to someone with untied laces steps on them. */
	public static void stepOnLaces(List<ServerPlayer> players, long now) {
		for (ServerPlayer victim : players) {
			PlayerData vd = ModState.data(victim);
			if (!vd.untied || ModState.exempt(victim) || now < vd.stepCooldownUntil) {
				continue;
			}
			for (ServerPlayer stomper : players) {
				if (stomper == victim || stomper.level() != victim.level() || stomper.isSpectator()) {
					continue;
				}
				PlayerData sd = ModState.data(stomper);
				if (!moving(stomper, sd)) {
					continue;
				}
				double reach = 0.75 * Math.max(victim.getScale(), stomper.getScale());
				double dx = stomper.getX() - victim.getX();
				double dz = stomper.getZ() - victim.getZ();
				if (dx * dx + dz * dz < reach * reach && Math.abs(stomper.getY() - victim.getY()) < 0.5 * reach) {
					vd.stepCooldownUntil = now + 60;
					trip(victim, vd, FACEPLANT);
					Util.actionBar(victim, Component.translatable("perftweaks.laces.stepped_on", stomper.getDisplayName()).withStyle(ChatFormatting.RED));
					Util.actionBar(stomper, Component.translatable("perftweaks.laces.you_stepped", victim.getDisplayName()).withStyle(ChatFormatting.GOLD));
					sd.addStat("stomps", 1);
					break;
				}
			}
		}
	}
}
