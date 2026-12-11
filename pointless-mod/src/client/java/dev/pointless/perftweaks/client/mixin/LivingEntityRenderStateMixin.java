package dev.pointless.perftweaks.client.mixin;

import dev.pointless.perftweaks.client.ShoeRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements ShoeRenderState {
	@Unique
	private int perftweaks$shoes = -1;

	@Override
	public int perftweaks$getShoes() {
		return perftweaks$shoes;
	}

	@Override
	public void perftweaks$setShoes(int shoes) {
		perftweaks$shoes = shoes;
	}
}
