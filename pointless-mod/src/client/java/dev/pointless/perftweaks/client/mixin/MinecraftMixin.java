package dev.pointless.perftweaks.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.pointless.perftweaks.client.ClientGrid;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The crosshair can land on tiny crafting mini blocks. */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@ModifyExpressionValue(method = "pick(F)V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"))
	private HitResult perftweaks$pickMiniBlocks(HitResult original, float partialTicks) {
		return ClientGrid.pick(original, partialTicks);
	}
}
