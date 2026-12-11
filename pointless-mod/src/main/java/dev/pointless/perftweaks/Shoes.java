package dev.pointless.perftweaks;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Shoe items, the start menu, perks and mob drops. */
public final class Shoes {
	public static final Map<ShoeType, ShoeItem> ITEMS = new EnumMap<>(ShoeType.class);
	private static final Identifier JUMP_ID = PerfTweaks.id("shoe_jump");
	private static final Identifier SPEED_ID = PerfTweaks.id("shoe_speed");

	private Shoes() {
	}

	public static void registerItems() {
		for (ShoeType type : ShoeType.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, PerfTweaks.id(type.id));
			ShoeItem item = new ShoeItem(type, new Item.Properties().setId(key).stacksTo(1).rarity(type.tier.rarity));
			Registry.register(BuiltInRegistries.ITEM, key, item);
			ITEMS.put(type, item);
		}
	}

	public static ItemStack stack(ShoeType type) {
		return new ItemStack(ITEMS.get(type));
	}

	public static MutableComponent statsLine(ShoeType type) {
		return Component.translatable("perftweaks.shoe.stats", times(type.untieMultiplier), times(type.tieMultiplier));
	}

	private static String times(double v) {
		String s = Math.abs(v - Math.round(v)) < 0.001 ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.2f", v).replaceAll("0+$", "");
		return "x" + s;
	}

	/** Puts a pair on. Returns false if nothing changed (so the item is not used up). */
	public static boolean equip(ServerPlayer p, ShoeType type, boolean fromItem) {
		PlayerData d = ModState.data(p);
		ShoeType old = d.shoe;
		if (fromItem && old == type && d.pickedShoe) {
			Util.actionBar(p, Component.translatable("perftweaks.shoe.already").withStyle(ChatFormatting.GRAY));
			return false;
		}
		d.shoe = type;
		d.pickedShoe = true;
		if (!type.starter()) {
			d.unlocked.add(type);
		}
		d.untied = false;
		d.tieTicks = 0;
		if (fromItem && old != null && old != type) {
			Util.give(p, stack(old));
		}
		applyPerks(p, d);

		Util.soundNear(p.level(), p.position(), SoundEvents.ARMOR_EQUIP_LEATHER, 1f, 1f, 12);
		p.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 0.15 * p.getScale(), p.getZ(), 10,
				0.35 * p.getScale(), 0.1 * p.getScale(), 0.35 * p.getScale(), 0);
		Component name = Component.translatable(type.nameKey()).withStyle(type.tier.color);
		Util.title(p, Component.empty(), Component.translatable("perftweaks.shoe.equipped", name), 5, 40, 10);
		Visuals.broadcast(p, Net.Visual.EVENT_UPDATE);
		Persist.markDirty();
		return true;
	}

	/** Shoe bonuses only apply while the mod is running. */
	public static void applyPerks(ServerPlayer p, PlayerData d) {
		boolean on = ModState.active(1) && !ModState.exempt(p);
		Attrs.toggle(p, Attributes.JUMP_STRENGTH, JUMP_ID, on ? d.shoe.jumpBonus() : 0);
		Attrs.toggle(p, Attributes.MOVEMENT_SPEED, SPEED_ID, on ? d.shoe.speedBonus() : 0);
	}

	public static void clearPerks(ServerPlayer p) {
		Attrs.remove(p, Attributes.JUMP_STRENGTH, JUMP_ID);
		Attrs.remove(p, Attributes.MOVEMENT_SPEED, SPEED_ID);
	}

	public static int unlockedMask(PlayerData d) {
		int mask = 0;
		for (ShoeType t : d.unlocked) {
			mask |= 1 << t.ordinal();
		}
		return mask;
	}

	public static void openPicker(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, Net.OpenShoePicker.TYPE)) {
			return;
		}
		PlayerData d = ModState.data(p);
		d.pickerOpen = true;
		ServerPlayNetworking.send(p, new Net.OpenShoePicker(d.shoe.ordinal(), unlockedMask(d)));
	}

	/** Opens the start menu for anyone who has not picked a pair yet. */
	public static void maybeOpenPicker(ServerPlayer p) {
		PlayerData d = ModState.data(p);
		if (!d.pickedShoe && !d.pickerOpen && ModState.server != null && ModState.stage >= Config.get().shoePickerStage && !ModState.paused) {
			openPicker(p);
		}
	}

	public static void onPick(ServerPlayer p, int ordinal) {
		PlayerData d = ModState.data(p);
		d.pickerOpen = false;
		ShoeType type = ShoeType.byOrdinal(ordinal);
		if (type == null || !d.owns(type)) {
			if (!d.pickedShoe) {
				// Closed the menu: keep the default pair.
				d.pickedShoe = true;
				Persist.markDirty();
				Visuals.broadcast(p, Net.Visual.EVENT_UPDATE);
			}
			return;
		}
		equip(p, type, false);
	}

	// ---- Mob drops ----

	public static void onMobDeath(LivingEntity entity, DamageSource source) {
		if (!(entity instanceof Mob) || !ModState.active(1)) {
			return;
		}
		if (!(source.getEntity() instanceof ServerPlayer killer) || ModState.exempt(killer)) {
			return;
		}
		Config c = Config.get();
		RandomSource rnd = entity.getRandom();
		boolean boss = entity instanceof WitherBoss || entity instanceof EnderDragon;
		boolean humanoid = entity instanceof Zombie || entity instanceof AbstractSkeleton || entity instanceof Raider || entity instanceof AbstractPiglin;
		double chance = boss ? 1.0 : humanoid ? c.humanoidMobShoeDropChance : c.mobShoeDropChance;
		if (rnd.nextDouble() >= chance) {
			return;
		}
		ShoeType type = boss ? ShoeType.SKY_DUNKERS : roll(rnd);
		dropPair(killer, entity, type);
	}

	public static ShoeType roll(RandomSource rnd) {
		int total = 0;
		for (ShoeType t : ShoeType.values()) {
			total += t.tier.dropWeight;
		}
		int r = rnd.nextInt(total);
		for (ShoeType t : ShoeType.values()) {
			r -= t.tier.dropWeight;
			if (r < 0) {
				return t;
			}
		}
		return ShoeType.CLEAN_KICKS;
	}

	public static void dropPair(ServerPlayer killer, LivingEntity from, ShoeType type) {
		ItemEntity e = Util.dropAt(killer.level(), from.position().add(0, from.getBbHeight() * 0.5, 0), stack(type));
		e.setDeltaMovement((from.getRandom().nextDouble() - 0.5) * 0.1, 0.35, (from.getRandom().nextDouble() - 0.5) * 0.1);
		boolean fancy = type.tier.ordinal() >= ShoeType.Tier.RARE.ordinal();
		if (fancy) {
			e.setGlowingTag(true);
		}
		killer.level().sendParticles(type.tier == ShoeType.Tier.LEGENDARY ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.HAPPY_VILLAGER,
				from.getX(), from.getY() + from.getBbHeight() * 0.6, from.getZ(), fancy ? 30 : 8, 0.4, 0.4, 0.4, 0.2);
		switch (type.tier) {
			case LEGENDARY -> Util.soundTo(killer, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
			case EPIC -> Util.soundTo(killer, SoundEvents.NOTE_BLOCK_DIDGERIDOO, 1f, 1.6f);
			case RARE -> Util.soundTo(killer, SoundEvents.NOTE_BLOCK_BELL, 1f, 1.2f);
			default -> Util.soundTo(killer, SoundEvents.CHICKEN_EGG, 1f, 0.8f);
		}
		Component name = Component.translatable(type.nameKey()).withStyle(type.tier.color);
		Component tier = Component.translatable(type.tier.key()).withStyle(type.tier.color, ChatFormatting.BOLD);
		Util.actionBar(killer, Component.translatable("perftweaks.shoe.dropped", name, tier));
		if (type.tier == ShoeType.Tier.LEGENDARY || type.tier == ShoeType.Tier.EPIC) {
			List<ServerPlayer> all = new ArrayList<>(killer.level().getServer().getPlayerList().getPlayers());
			for (ServerPlayer p : all) {
				p.sendSystemMessage(Component.translatable("perftweaks.shoe.dropped_chat", killer.getDisplayName(), name, tier));
			}
		}
		ModState.data(killer).addStat("shoe_drops", 1);
	}
}
