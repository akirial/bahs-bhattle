package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.PerfTweaks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.InteractionResult;

public class PerfTweaksClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (payload, ctx) -> ClientState.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.Trip.TYPE, (payload, ctx) -> ClientState.onTrip(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.Visual.TYPE, (payload, ctx) -> ClientVisuals.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.OpenShoePicker.TYPE, (payload, ctx) -> ctx.client().gui.setScreen(new ShoePickerScreen(payload)));
		ClientPlayNetworking.registerGlobalReceiver(Net.TinyGrid.TYPE, (payload, ctx) -> ClientGrid.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.Voice.TYPE, (payload, ctx) -> ClientVoice.accept(payload));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			ClientState.reset();
			ClientGrid.reset();
			ClientVoice.reset();
		});
		ClientTickEvents.END_CLIENT_TICK.register(ClientState::tick);
		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientGrid.tick());
		ClientTickEvents.END_CLIENT_TICK.register(client -> ClientVoice.tick());
		// Left-click while tiny breaks mini blocks (on the server this same event stops you digging into the table).
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				level.isClientSide() ? ClientGrid.attack(player, pos, hand) : InteractionResult.PASS);

		HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, PerfTweaks.id("suffocation"), LungHud::overlay);
		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, PerfTweaks.id("lungs"), LungHud::render);
		// E opens the inventory, so breath words often have to go on top of it.
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof AbstractContainerScreen<?>) {
				ScreenEvents.afterExtract(screen).register((s, g) -> LungHud.drawBreathWords(g, true));
			}
		});

		// Shoes on players, and on every mob with two normal legs (only the ones wearing a pair show anything).
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (ShoeLayer.fits(renderer.getModel())) {
				helper.register(shoeLayer(renderer));
			}
		});
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static ShoeLayer shoeLayer(LivingEntityRenderer renderer) {
		return new ShoeLayer(renderer);
	}
}
