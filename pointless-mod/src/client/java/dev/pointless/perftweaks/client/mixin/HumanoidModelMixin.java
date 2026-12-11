package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.client.BreathAnimator;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every model drawn for a player (the body, its armor and its cape) breathes the same way, so armor puffs up and
 * floats along with the chest instead of being left behind.
 */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void perftweaks$breathe(HumanoidRenderState state, CallbackInfo ci) {
		if (state instanceof AvatarRenderState avatar) {
			BreathAnimator.apply((HumanoidModel<?>) (Object) this, avatar);
		}
	}
}
