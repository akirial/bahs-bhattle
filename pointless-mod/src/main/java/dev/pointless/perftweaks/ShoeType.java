package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Rarity;

/**
 * Every pair of shoes in the mod. They are joke look-alikes of famous laced men's shoes: the names are one letter
 * off on purpose and there are no real logos. Everyone starts in basic shoes; the hyped pairs only come from mobs.
 */
public enum ShoeType {
	// Basic pairs: everyone picks one of these at the start.
	CLEAN_KICKS("clean_kicks", Tier.STARTER, 1.0, 1.0),
	CHUNK_TAYLORS("chunk_taylors", Tier.STARTER, 1.3, 0.9),
	VAMS("vams", Tier.STARTER, 1.0, 0.8),
	BOARDROOM("boardroom", Tier.STARTER, 0.8, 1.3),
	// Only from mobs.
	AIR_FARCE("air_farce", Tier.UNCOMMON, 0.8, 0.9),
	ABIDAS("abidas", Tier.UNCOMMON, 1.1, 0.8),
	NEW_VALANCE("new_valance", Tier.UNCOMMON, 0.6, 0.8),
	TIMBERLARDS("timberlards", Tier.RARE, 0.5, 1.6),
	HAIR_MAX("hair_max", Tier.RARE, 1.5, 0.7),
	YEETYS("yeetys", Tier.EPIC, 0.5, 0.75),
	HONKERS("honkers", Tier.EPIC, 3.0, 2.0),
	GEORDANS("geordans", Tier.LEGENDARY, 0.5, 0.75);

	public enum Tier {
		STARTER(Rarity.COMMON, ChatFormatting.WHITE, 0xFFD8D8D8, 40, 100),
		UNCOMMON(Rarity.UNCOMMON, ChatFormatting.GREEN, 0xFF55D66B, 26, 45),
		RARE(Rarity.RARE, ChatFormatting.AQUA, 0xFF4FB8FF, 14, 22),
		EPIC(Rarity.EPIC, ChatFormatting.LIGHT_PURPLE, 0xFFD45CFF, 6, 10),
		LEGENDARY(Rarity.EPIC, ChatFormatting.GOLD, 0xFFFFB627, 3, 6);

		public final Rarity rarity;
		public final ChatFormatting color;
		public final int argb;
		/** Weight when a mob drops a random pair. */
		public final int dropWeight;
		/** Weight when a mob spawns wearing a pair (per pair, so one legendary pair is about 1 in 100 mobs). */
		public final int wearWeight;

		Tier(Rarity rarity, ChatFormatting color, int argb, int dropWeight, int wearWeight) {
			this.rarity = rarity;
			this.color = color;
			this.argb = argb;
			this.dropWeight = dropWeight;
			this.wearWeight = wearWeight;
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

	/** Breath lasts this much longer (breathable knit). */
	public double breathMultiplier() {
		return this == YEETYS ? 1.25 : 1.0;
	}

	/** Extra jump height, as a fraction. */
	public double jumpBonus() {
		return this == GEORDANS ? 0.2 : 0.0;
	}

	/** Extra walking speed, as a fraction. */
	public double speedBonus() {
		return this == HAIR_MAX ? 0.08 : 0.0;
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
