package dev.pointless.perftweaks.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.pointless.perftweaks.client.ClientGrid;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.sugar.Local;

/** The block outline goes around the mini block you are aiming at, not the whole crafting table. */
@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
	@ModifyExpressionValue(method = "extractBlockOutline", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/state/BlockState;getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
	private VoxelShape perftweaks$miniOutline(VoxelShape original, @Local BlockPos pos) {
		return ClientGrid.outline(pos, original);
	}
}
