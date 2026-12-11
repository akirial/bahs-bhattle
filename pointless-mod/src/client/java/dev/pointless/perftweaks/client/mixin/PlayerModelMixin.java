package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.client.BreathAnimator;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void perftweaks$breathe(AvatarRenderState state, CallbackInfo ci) {
		BreathAnimator.apply((PlayerModel) (Object) this, state);
	}
}
