package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.MobShoes;
import dev.pointless.perftweaks.client.ShoeRenderState;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Copies the shoes a mob is wearing into its render state, so the shoe layer can draw them. */
@Mixin(LivingEntityRenderer.class)
public class LivingEntityRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
			at = @At("TAIL"))
	private void perftweaks$extractShoes(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
		Integer worn = ((AttachmentTarget) entity).getAttached(MobShoes.WORN);
		((ShoeRenderState) state).perftweaks$setShoes(worn == null ? -1 : worn);
	}
}
