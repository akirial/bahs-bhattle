package dev.pointless.perftweaks.mixin;

import com.mojang.math.Transformation;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.class)
public interface DisplayAccessor {
	@Invoker("setTransformation")
	void perftweaks$setTransformation(Transformation transformation);

	@Invoker("setTransformationInterpolationDuration")
	void perftweaks$setInterpolationDuration(int ticks);

	@Invoker("setTransformationInterpolationDelay")
	void perftweaks$setInterpolationDelay(int ticks);

	@Invoker("setBillboardConstraints")
	void perftweaks$setBillboard(Display.BillboardConstraints billboard);

	@Invoker("setBrightnessOverride")
	void perftweaks$setBrightness(Brightness brightness);
}
