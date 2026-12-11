package dev.pointless.perftweaks;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/** Custom damage types, so each death gets its own message (see data/perftweaks/damage_type). */
public final class Damage {
	public static final ResourceKey<DamageType> FORGOT_TO_BREATHE = key("forgot_to_breathe");
	public static final ResourceKey<DamageType> BREATHED_TOO_HARD = key("breathed_too_hard");
	public static final ResourceKey<DamageType> INHALED_LAKE = key("inhaled_lake");
	public static final ResourceKey<DamageType> TRIPPED_OVER_LACE = key("tripped_over_lace");
	public static final ResourceKey<DamageType> TRIPPED_INTO_LAVA = key("tripped_into_lava");
	public static final ResourceKey<DamageType> DIED_TYING = key("died_tying");
	public static final ResourceKey<DamageType> FELL_OFF_TABLE = key("fell_off_table");
	public static final ResourceKey<DamageType> SQUISHED = key("squished");
	public static final ResourceKey<DamageType> GREW_INTO_CEILING = key("grew_into_ceiling");

	/** Set while we re-kill a player with a different cause, so we don't loop. */
	private static boolean rewriting;

	private Damage() {
	}

	private static ResourceKey<DamageType> key(String path) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, PerfTweaks.id(path));
	}

	public static DamageSource source(ServerLevel level, ResourceKey<DamageType> key) {
		return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(key));
	}

	public static boolean isOurs(DamageSource source) {
		return source.getMsgId().startsWith(PerfTweaks.MOD_ID + ".");
	}

	/** Kills the player outright with the given cause. */
	public static void kill(ServerPlayer player, ResourceKey<DamageType> key) {
		player.hurtServer(player.level(), source(player.level(), key), Float.MAX_VALUE);
	}

	public static void hurt(ServerPlayer player, ResourceKey<DamageType> key, float amount) {
		player.hurtServer(player.level(), source(player.level(), key), amount);
	}

	/**
	 * Swaps in a funnier death message when a player dies while fainted, tying a lace,
	 * or right after tripping. Returns false when it replaced the death.
	 */
	public static boolean allowDeath(LivingEntity entity, DamageSource source) {
		if (rewriting || !(entity instanceof ServerPlayer player) || isOurs(source) || !ModState.active(1)) {
			return true;
		}
		PlayerData d = ModState.data(player);
		long now = ModState.now();
		ResourceKey<DamageType> replacement = null;
		if (d.fainted && now < d.faintUntil) {
			replacement = BREATHED_TOO_HARD;
		} else if (d.tieTicks > 0) {
			replacement = DIED_TYING;
		} else if (now - d.lastTripTick < 100) {
			if (source.is(DamageTypes.LAVA) || source.is(DamageTypes.IN_FIRE) || source.is(DamageTypes.ON_FIRE)
					|| source.is(DamageTypes.HOT_FLOOR) || source.is(DamageTypes.CAMPFIRE)) {
				replacement = TRIPPED_INTO_LAVA;
			} else if (source.is(DamageTypes.FALL)) {
				replacement = TRIPPED_OVER_LACE;
			}
		}
		if (replacement == null) {
			return true;
		}
		rewriting = true;
		try {
			player.setHealth(1f);
			kill(player, replacement);
		} finally {
			rewriting = false;
		}
		return false;
	}

	/** Drowning after pressing E underwater becomes "inhaled a lake". */
	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (rewriting || !(entity instanceof ServerPlayer player) || !source.is(DamageTypes.DROWN) || !ModState.active(1)) {
			return true;
		}
		if (!ModState.data(player).inhaledWater) {
			return true;
		}
		rewriting = true;
		try {
			hurt(player, INHALED_LAKE, amount);
		} finally {
			rewriting = false;
		}
		return false;
	}
}
