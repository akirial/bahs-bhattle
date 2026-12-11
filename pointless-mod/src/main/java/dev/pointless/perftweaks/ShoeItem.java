package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** A pair of shoes. Right-click to put them on. */
public class ShoeItem extends Item {
	public final ShoeType type;

	public ShoeItem(ShoeType type, Properties properties) {
		super(properties);
		this.type = type;
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.translatable(type.nameKey()).withStyle(type.tier.color);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
		out.accept(Component.translatable(type.tier.key()).withStyle(type.tier.color, ChatFormatting.BOLD));
		out.accept(Component.translatable(type.traitKey()).withStyle(ChatFormatting.GRAY));
		out.accept(Shoes.statsLine(type).withStyle(ChatFormatting.DARK_GRAY));
		out.accept(Component.translatable("perftweaks.shoe.right_click").withStyle(ChatFormatting.DARK_AQUA));
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer sp) {
			ItemStack stack = player.getItemInHand(hand);
			if (Shoes.equip(sp, type, true)) {
				stack.shrink(1);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
