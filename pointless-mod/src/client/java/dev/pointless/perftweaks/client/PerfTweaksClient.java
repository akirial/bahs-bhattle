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
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

public class PerfTweaksClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(Net.State.TYPE, (payload, ctx) -> ClientState.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.Trip.TYPE, (payload, ctx) -> ClientState.onTrip(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.Visual.TYPE, (payload, ctx) -> ClientVisuals.accept(payload));
		ClientPlayNetworking.registerGlobalReceiver(Net.OpenShoePicker.TYPE, (payload, ctx) -> ctx.client().gui.setScreen(new ShoePickerScreen(payload)));

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
		ClientTickEvents.END_CLIENT_TICK.register(ClientState::tick);

		HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, PerfTweaks.id("suffocation"), LungHud::overlay);
		HudElementRegistry.attachElementAfter(VanillaHudElements.FOOD_BAR, PerfTweaks.id("lungs"), LungHud::render);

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
