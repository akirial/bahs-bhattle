package dev.pointless.perftweaks;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Sends what a player looks like to everyone nearby, and spawns the goofy particles. */
public final class Visuals {
	private Visuals() {
	}

	public static int flags(ServerPlayer p, PlayerData d) {
		int f = 0;
		if (ModState.stage >= 2 && d.untied) f |= Net.Visual.UNTIED;
		if (d.tieTicks > 0) f |= Net.Visual.TYING;
		if (d.suffocationTicks > 0) f |= Net.Visual.SUFFOCATING;
		long now = ModState.now();
		if (now < d.hyperUntil) f |= Net.Visual.HYPERVENTILATING;
		if (d.fainted && now < d.faintUntil) f |= Net.Visual.FAINTED;
		return f;
	}

	public static void broadcast(ServerPlayer p, byte event) {
		broadcast(p, event, 0f);
	}

	/** size: for a breath, how big it is (see BreathShape). */
	public static void broadcast(ServerPlayer p, byte event, float size) {
		PlayerData d = ModState.data(p);
		Net.Visual payload = new Net.Visual(p.getId(), event, flags(p, d), d.lung, (byte) d.shoe.ordinal(), size);
		Set<ServerPlayer> targets = new HashSet<>(PlayerLookup.tracking(p));
		targets.add(p);
		for (ServerPlayer t : targets) {
			if (ServerPlayNetworking.canSend(t, Net.Visual.TYPE)) {
				ServerPlayNetworking.send(t, payload);
			}
		}
	}

	/**
	 * A puff of breath out of the player's mouth. Bigger breaths blow a bigger, faster cloud. The breather gets a
	 * small one lower down instead, so it doesn't cover the middle of their screen in first person.
	 */
	public static void exhalePuff(ServerPlayer p, float size) {
		ServerLevel level = p.level();
		Vec3 look = p.getLookAngle();
		float s = p.getScale();
		Vec3 mouth = p.getEyePosition().add(look.scale(0.35 * s)).add(0, -0.12 * s, 0);
		Vec3 ownMouth = p.getEyePosition().add(look.scale(0.9 * s)).add(0, -0.55 * s, 0);
		int count = 2 + Math.round(3 * size);
		double speed = 0.08 + 0.06 * size;
		for (int i = 0; i < count; i++) {
			double spread = 0.02 + 0.02 * size;
			double vx = look.x * speed + (level.getRandom().nextDouble() - 0.5) * spread;
			double vy = look.y * speed + 0.01 + (level.getRandom().nextDouble() - 0.5) * spread;
			double vz = look.z * speed + (level.getRandom().nextDouble() - 0.5) * spread;
			puff(p, mouth, i < 2 ? ownMouth : null, vx * s, vy * s, vz * s);
		}
	}

	/** Air squirting out sideways while a mega breath spins around. */
	public static void deflateSpurt(ServerPlayer p, float spin) {
		ServerLevel level = p.level();
		float s = p.getScale();
		double yaw = Math.toRadians(p.getYRot()) + spin;
		// Out of the side of the mouth, at right angles to where the spinning face points.
		double dx = Math.cos(yaw);
		double dz = Math.sin(yaw);
		Vec3 from = p.getEyePosition().add(0, -0.15 * s, 0);
		Vec3 ownFrom = p.getEyePosition().add(0, -0.6 * s, 0);
		for (int i = 0; i < 2; i++) {
			double jitter = (level.getRandom().nextDouble() - 0.5) * 0.03;
			puff(p, from, i == 0 ? ownFrom : null, (dx * 0.18 + jitter) * s, 0.02 * s, (dz * 0.18 - jitter) * s);
		}
	}

	/**
	 * One POOF particle moving at (vx, vy, vz): at {@code at} for everyone else, at {@code own} for the breather
	 * (null: they don't get this one). POOF, not CLOUD: clouds sink to the nearest player's feet.
	 */
	private static void puff(ServerPlayer breather, Vec3 at, Vec3 own, double vx, double vy, double vz) {
		ServerLevel level = breather.level();
		for (ServerPlayer viewer : level.players()) {
			Vec3 pos = viewer == breather ? own : at;
			if (pos != null) {
				// count 0 = the dx/dy/dz values are the particle's velocity.
				level.sendParticles(viewer, ParticleTypes.POOF, false, false, pos.x, pos.y, pos.z, 0, vx, vy, vz, 1.0);
			}
		}
	}

	/** Little yellow "stars" circling the head while hyperventilating or fainted. */
	public static void dizzyStars(ServerPlayer p, long now) {
		ServerLevel level = p.level();
		float s = p.getScale();
		double angle = (now % 20) / 20.0 * Math.PI * 2;
		for (int i = 0; i < 3; i++) {
			double a = angle + i * (Math.PI * 2 / 3);
			double x = p.getX() + Math.cos(a) * 0.45 * s;
			double z = p.getZ() + Math.sin(a) * 0.45 * s;
			double y = p.getY() + p.getBbHeight() + 0.15 * s;
			level.sendParticles(new DustParticleOptions(0xFFE14A, 0.9f * Math.max(s, 0.3f)), x, y, z, 1, 0, 0, 0, 0);
		}
	}

	/** Blue bubbles over a suffocating player's head. */
	public static void suffocationBubbles(ServerPlayer p) {
		ServerLevel level = p.level();
		float s = p.getScale();
		level.sendParticles(new DustParticleOptions(0x3E6BFF, 1.0f * Math.max(s, 0.3f)),
				p.getX(), p.getY() + p.getBbHeight() + 0.1 * s, p.getZ(), 2, 0.2 * s, 0.1 * s, 0.2 * s, 0);
	}

	/** A trail of loose lace bits behind untied shoes. */
	public static void laceTrail(ServerPlayer p) {
		ServerLevel level = p.level();
		float s = p.getScale();
		Vec3 back = Util.forward(p).scale(-0.3 * s);
		level.sendParticles(new DustParticleOptions(0xFFFFFF, 0.5f * Math.max(s, 0.3f)),
				p.getX() + back.x, p.getY() + 0.05 * s, p.getZ() + back.z, 1, 0.1 * s, 0, 0.1 * s, 0);
	}

	/** Burst of white bits when a lace snaps open. */
	public static void laceSnap(ServerPlayer p) {
		ServerLevel level = p.level();
		float s = p.getScale();
		level.sendParticles(new DustParticleOptions(0xFFFFFF, 0.7f), p.getX(), p.getY() + 0.1 * s, p.getZ(), 10, 0.25 * s, 0.05 * s, 0.25 * s, 0);
		level.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 0.1 * s, p.getZ(), 6, 0.2 * s, 0.05 * s, 0.2 * s, 0.1);
	}

	/** Dust cloud for a face-plant. */
	public static void faceplantDust(ServerPlayer p) {
		ServerLevel level = p.level();
		float s = p.getScale();
		level.sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.1 * s, p.getZ(), 14, 0.5 * s, 0.05 * s, 0.5 * s, 0.02);
	}
}
