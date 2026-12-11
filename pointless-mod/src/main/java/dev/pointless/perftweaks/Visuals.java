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
		PlayerData d = ModState.data(p);
		Net.Visual payload = new Net.Visual(p.getId(), event, flags(p, d), d.lung, (byte) d.shoe.ordinal());
		Set<ServerPlayer> targets = new HashSet<>(PlayerLookup.tracking(p));
		targets.add(p);
		for (ServerPlayer t : targets) {
			if (ServerPlayNetworking.canSend(t, Net.Visual.TYPE)) {
				ServerPlayNetworking.send(t, payload);
			}
		}
	}

	/** A puff of breath out of the player's mouth. */
	public static void exhalePuff(ServerPlayer p) {
		ServerLevel level = p.level();
		Vec3 look = p.getLookAngle();
		float s = p.getScale();
		Vec3 mouth = p.getEyePosition().add(look.scale(0.35 * s)).add(0, -0.12 * s, 0);
		for (int i = 0; i < 4; i++) {
			double spread = 0.02;
			double vx = look.x * 0.12 + (level.getRandom().nextDouble() - 0.5) * spread;
			double vy = look.y * 0.12 + 0.01 + (level.getRandom().nextDouble() - 0.5) * spread;
			double vz = look.z * 0.12 + (level.getRandom().nextDouble() - 0.5) * spread;
			// count 0 = the dx/dy/dz values are the particle's velocity. POOF, not CLOUD: clouds sink to the nearest player's feet.
			level.sendParticles(ParticleTypes.POOF, mouth.x, mouth.y, mouth.z, 0, vx * s, vy * s, vz * s, 1.0);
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
