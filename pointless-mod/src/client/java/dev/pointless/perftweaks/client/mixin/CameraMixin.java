package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.client.BreathCamera;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Your view squeezes in while you breathe in and springs back out. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void perftweaks$breathFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float scale = BreathCamera.fovScale();
		if (scale != 1f) {
			cir.setReturnValue(cir.getReturnValueF() * scale);
		}
	}
}
