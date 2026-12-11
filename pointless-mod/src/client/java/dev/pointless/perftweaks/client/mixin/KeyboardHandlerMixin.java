package dev.pointless.perftweaks.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.client.ClientState;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every press of E is a breath (and it still opens your inventory). */
@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"))
	private void perftweaks$breathe(long window, int action, KeyEvent event, CallbackInfo ci) {
		if (action != 1 || event.key() != InputConstants.KEY_E || !ClientState.running()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return;
		}
		Screen screen = mc.gui.screen();
		if (screen == null || screen instanceof AbstractContainerScreen<?> || screen instanceof InBedChatScreen) {
			if (ClientPlayNetworking.canSend(Net.Breathe.TYPE)) {
				ClientPlayNetworking.send(new Net.Breathe());
			}
		}
	}
}
