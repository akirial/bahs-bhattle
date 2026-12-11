package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Rarity;

/**
 * Every pair of shoes in the mod. All designs are original: they are styled after kinds of men's shoes
 * (court sneakers, runners, oxfords, work boots, high-top basketball shoes...), with no real brand names or logos.
 */
public enum ShoeType {
	// Starter pairs: pick one from the menu.
	CLEAN_KICKS("clean_kicks", Tier.STARTER, 1.0, 1.0),
	ZOOMIES("zoomies", Tier.STARTER, 1.5, 0.7),
	BOARDROOM("boardroom", Tier.STARTER, 0.8, 1.3),
	WORK_BOOTS("work_boots", Tier.STARTER, 0.5, 1.6),
	SOCKS_AND_SANDALS("socks_and_sandals", Tier.STARTER, 1.2, 0.35),
	LOAFERS("loafers", Tier.STARTER, 0.9, 0.9),
	// Only from mobs.
	FOAM_CLOGS("foam_clogs", Tier.UNCOMMON, 0.7, 0.8),
	FUZZY_SLIPPERS("fuzzy_slippers", Tier.UNCOMMON, 0.6, 0.6),
	FLAME_SKATERS("flame_skaters", Tier.RARE, 0.6, 0.8),
	YEEHAWS("yeehaws", Tier.RARE, 0.3, 1.2),
	CLOWN_SHOES("clown_shoes", Tier.EPIC, 3.0, 2.0),
	SKY_DUNKERS("sky_dunkers", Tier.LEGENDARY, 0.5, 0.75);

	public enum Tier {
		STARTER(Rarity.COMMON, ChatFormatting.WHITE, 0xFFD8D8D8, 40),
		UNCOMMON(Rarity.UNCOMMON, ChatFormatting.GREEN, 0xFF55D66B, 26),
		RARE(Rarity.RARE, ChatFormatting.AQUA, 0xFF4FB8FF, 14),
		EPIC(Rarity.EPIC, ChatFormatting.LIGHT_PURPLE, 0xFFD45CFF, 6),
		LEGENDARY(Rarity.EPIC, ChatFormatting.GOLD, 0xFFFFB627, 3);

		public final Rarity rarity;
		public final ChatFormatting color;
		public final int argb;
		/** Weight when a mob drops a random pair. */
		public final int dropWeight;

		Tier(Rarity rarity, ChatFormatting color, int argb, int dropWeight) {
			this.rarity = rarity;
			this.color = color;
			this.argb = argb;
			this.dropWeight = dropWeight;
		}

		public String key() {
			return "perftweaks.tier." + name().toLowerCase();
		}
	}

	public final String id;
	public final Tier tier;
	/** How much faster the laces come undone (2 = twice as often). */
	public final double untieMultiplier;
	/** How much longer tying takes (0.5 = half the time). */
	public final double tieMultiplier;

	ShoeType(String id, Tier tier, double untieMultiplier, double tieMultiplier) {
		this.id = id;
		this.tier = tier;
		this.untieMultiplier = untieMultiplier;
		this.tieMultiplier = tieMultiplier;
	}

	public boolean starter() {
		return tier == Tier.STARTER;
	}

	public String nameKey() {
		return "item.perftweaks." + id;
	}

	public String traitKey() {
		return "item.perftweaks." + id + ".trait";
	}

	/** Breath lasts this much longer (vented clogs). */
	public double breathMultiplier() {
		return this == FOAM_CLOGS ? 1.25 : 1.0;
	}

	/** Extra jump height, as a fraction. */
	public double jumpBonus() {
		return this == SKY_DUNKERS ? 0.2 : 0.0;
	}

	/** Extra walking speed, as a fraction. */
	public double speedBonus() {
		return this == ZOOMIES ? 0.08 : 0.0;
	}

	public static ShoeType byOrdinal(int ordinal) {
		ShoeType[] all = values();
		return ordinal >= 0 && ordinal < all.length ? all[ordinal] : null;
	}

	public static ShoeType byId(String id) {
		for (ShoeType t : values()) {
			if (t.id.equals(id)) {
				return t;
			}
		}
		return null;
	}
}
