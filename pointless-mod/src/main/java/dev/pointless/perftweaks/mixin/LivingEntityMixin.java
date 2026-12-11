package dev.pointless.perftweaks.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** The sprint-jump boost is a fixed 0.2 blocks; for a tiny player that would launch them off the table. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyConstant(method = "jumpFromGround", constant = @Constant(doubleValue = 0.2))
	private double perftweaks$tinySprintJump(double value) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (self instanceof Player && self.getScale() < 0.99f) {
			return value * self.getScale();
		}
		return value;
	}
}
