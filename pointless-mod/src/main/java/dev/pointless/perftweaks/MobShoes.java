package dev.pointless.perftweaks;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Zombies, skeletons, piglins and illagers walk around in random shoes. Everyone can see them, and killing the mob
 * drops the pair it was wearing.
 */
public final class MobShoes {
	/** The shoe's ordinal, plus UNTIED when its laces are dragging. Saved with the mob and sent to every client. */
	public static final AttachmentType<Integer> WORN = AttachmentRegistry.create(PerfTweaks.id("worn_shoes"),
			b -> b.persistent(Codec.INT).syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
	public static final int TYPE_MASK = 0xFF;
	public static final int UNTIED = 0x100;
	/** Marks a mob that already rolled "no shoes", so it does not roll again every time it loads. */
	public static final int BAREFOOT = 0xFF;

	private MobShoes() {
	}

	/** Loads the class so the attachment is registered during startup. */
	public static void init() {
	}

	public static boolean canWear(Entity e) {
		return e instanceof Zombie || e instanceof AbstractSkeleton || e instanceof AbstractPiglin || e instanceof AbstractIllager;
	}

	/** The pair a mob has on, or null. */
	public static ShoeType worn(Entity e) {
		Integer v = ((AttachmentTarget) e).getAttached(WORN);
		return v == null ? null : ShoeType.byOrdinal(v & TYPE_MASK);
	}

	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (!(entity instanceof Mob mob) || !canWear(mob)) {
			return;
		}
		AttachmentTarget t = (AttachmentTarget) mob;
		if (t.hasAttached(WORN)) {
			return;
		}
		Config c = Config.get();
		RandomSource rnd = mob.getRandom();
		if (!c.mobsWearShoes || rnd.nextDouble() >= c.mobShoeWearChance) {
			t.setAttached(WORN, BAREFOOT);
			return;
		}
		int v = rollWorn(rnd).ordinal();
		if (rnd.nextDouble() < c.mobUntiedChance) {
			v |= UNTIED;
		}
		t.setAttached(WORN, v);
	}

	/** Takes the shoes off a dead mob, returning what it was wearing. */
	public static ShoeType strip(Entity e) {
		ShoeType type = worn(e);
		if (type != null) {
			((AttachmentTarget) e).setAttached(WORN, BAREFOOT);
		}
		return type;
	}

	/** Mostly basic pairs; about 1 mob in 100 has the legendary ones on. */
	public static ShoeType rollWorn(RandomSource rnd) {
		int total = 0;
		for (ShoeType t : ShoeType.values()) {
			total += t.tier.wearWeight;
		}
		int r = rnd.nextInt(total);
		for (ShoeType t : ShoeType.values()) {
			r -= t.tier.wearWeight;
			if (r < 0) {
				return t;
			}
		}
		return ShoeType.CLEAN_KICKS;
	}
}
