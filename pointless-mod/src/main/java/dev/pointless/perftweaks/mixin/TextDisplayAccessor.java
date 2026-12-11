package dev.pointless.perftweaks.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Display.TextDisplay.class)
public interface TextDisplayAccessor {
	@Invoker("setText")
	void perftweaks$setText(Component text);

	@Invoker("setBackgroundColor")
	void perftweaks$setBackgroundColor(int argb);
}
