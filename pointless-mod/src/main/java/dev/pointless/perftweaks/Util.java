package dev.pointless.perftweaks;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Small helpers for sounds, titles, messages and particles. */
public final class Util {
	private Util() {
	}

	public static Holder<SoundEvent> holder(SoundEvent event) {
		return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event);
	}

	/** Plays a sound at a position for every player within radius blocks (including the source). */
	public static void soundNear(ServerLevel level, Vec3 pos, Holder<SoundEvent> sound, float volume, float pitch, double radius) {
		long seed = level.getRandom().nextLong();
		for (ServerPlayer p : level.players()) {
			if (p.position().distanceToSqr(pos) <= radius * radius) {
				p.connection.send(new ClientboundSoundPacket(sound, SoundSource.PLAYERS, pos.x, pos.y, pos.z, volume, pitch, seed));
			}
		}
	}

	public static void soundNear(ServerLevel level, Vec3 pos, SoundEvent sound, float volume, float pitch, double radius) {
		soundNear(level, pos, holder(sound), volume, pitch, radius);
	}

	/** Plays a sound that only this player hears. */
	public static void soundTo(ServerPlayer player, Holder<SoundEvent> sound, float volume, float pitch) {
		player.connection.send(new ClientboundSoundPacket(sound, SoundSource.MASTER, player.getX(), player.getEyeY(), player.getZ(),
				volume, pitch, player.getRandom().nextLong()));
	}

	public static void soundTo(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
		soundTo(player, holder(sound), volume, pitch);
	}

	public static void title(ServerPlayer player, Component title, Component subtitle, int fadeIn, int stay, int fadeOut) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(fadeIn, stay, fadeOut));
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle == null ? Component.empty() : subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title == null ? Component.empty() : title));
	}

	public static void subtitle(ServerPlayer player, Component subtitle) {
		player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
	}

	public static void actionBar(ServerPlayer player, Component message) {
		player.sendOverlayMessage(message);
	}

	public static <T extends ParticleOptions> void particles(ServerLevel level, T type, double x, double y, double z, int count,
			double dx, double dy, double dz, double speed) {
		level.sendParticles(type, x, y, z, count, dx, dy, dz, speed);
	}

	/** Gives an item to the player, or drops it at their feet if the inventory is full. */
	public static void give(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty()) {
			return;
		}
		player.getInventory().add(stack);
		if (!stack.isEmpty()) {
			dropAt(player.level(), player.position().add(0, 0.2, 0), stack);
		}
	}

	public static ItemEntity dropAt(ServerLevel level, Vec3 pos, ItemStack stack) {
		ItemEntity e = new ItemEntity(level, pos.x, pos.y, pos.z, stack);
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
		return e;
	}

	/** Horizontal facing direction from the player's yaw. */
	public static Vec3 forward(ServerPlayer player) {
		double yaw = Math.toRadians(player.getYRot());
		return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
	}
}
