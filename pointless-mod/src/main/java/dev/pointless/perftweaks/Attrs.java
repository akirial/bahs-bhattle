package dev.pointless.perftweaks;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/** Temporary attribute changes (not saved with the player). */
public final class Attrs {
	private Attrs() {
	}

	/** Multiplies the attribute by (1 + amount). */
	public static void set(ServerPlayer p, Holder<Attribute> attribute, Identifier id, double amount) {
		AttributeInstance inst = p.getAttribute(attribute);
		if (inst != null) {
			inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	public static void remove(ServerPlayer p, Holder<Attribute> attribute, Identifier id) {
		AttributeInstance inst = p.getAttribute(attribute);
		if (inst != null && inst.hasModifier(id)) {
			inst.removeModifier(id);
		}
	}

	/** Sets or removes a modifier depending on whether amount is zero. */
	public static void toggle(ServerPlayer p, Holder<Attribute> attribute, Identifier id, double amount) {
		if (amount == 0) {
			remove(p, attribute, id);
		} else {
			AttributeInstance inst = p.getAttribute(attribute);
			if (inst != null) {
				AttributeModifier current = inst.getModifier(id);
				if (current == null || current.amount() != amount) {
					set(p, attribute, id, amount);
				}
			}
		}
	}
}
