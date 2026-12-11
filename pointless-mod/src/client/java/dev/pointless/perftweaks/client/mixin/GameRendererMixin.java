package dev.pointless.perftweaks.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pointless.perftweaks.client.BreathCamera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera wobbles while the air comes back out. Added where the hurt tilt is, so the hand wobbles too. */
@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(method = "bobHurt", at = @At("TAIL"))
	private void perftweaks$breathWobble(CameraRenderState camera, PoseStack poseStack, CallbackInfo ci) {
		float roll = BreathCamera.roll();
		if (roll != 0f) {
			poseStack.rotate(new Quaternionf().rotationZ((float) Math.toRadians(roll)));
		}
	}
}
