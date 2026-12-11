package dev.pointless.perftweaks.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Tiny players steer in the air at tiny speed too (air control is not an attribute). */
@Mixin(Player.class)
abstract class PlayerMixin {
	@Inject(method = "getFlyingSpeed", at = @At("RETURN"), cancellable = true)
	private void perftweaks$tinyAirSpeed(CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		float scale = self.getScale();
		if (scale < 0.99f && !self.getAbilities().flying) {
			cir.setReturnValue(cir.getReturnValueF() * scale);
		}
	}
}
