package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.client.BreathCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Your view squeezes in while you breathe in and springs back out. Tiny players can see right up to a wall. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void perftweaks$breathFov(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float scale = BreathCamera.fovScale();
		if (scale != 1f) {
			cir.setReturnValue(cir.getReturnValueF() * scale);
		}
	}

	/** The normal near plane is wider than a tiny player, so walls they walk up to would vanish. */
	@ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setupPerspective(FFFFF)V"), index = 0)
	private float perftweaks$tinyNearPlane(float near) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getCameraEntity() instanceof LivingEntity e && e.getScale() < 0.5f && mc.options.getCameraType().isFirstPerson()) {
			return Math.min(near, 0.01f);
		}
		return near;
	}
}
