package dev.pointless.perftweaks.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.pointless.perftweaks.client.ClientGrid;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** Tiny crafting mini blocks are solid for the local tiny player. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@ModifyExpressionValue(method = "collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/Level;getEntityCollisions(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<VoxelShape> perftweaks$miniBlocks(List<VoxelShape> original) {
		return ClientGrid.addCollisions((Entity) (Object) this, original);
	}
}
