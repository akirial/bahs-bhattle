package dev.pointless.perftweaks.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.pointless.perftweaks.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/** The HUD state the server last sent, plus local key handling. */
public final class ClientState {
	private static Net.State state = new Net.State(0, false, 1f, 0f, 0f, 0);
	private static boolean tieHeld;
	/** Camera wobble after a trip, counts down in ticks. */
	private static int tripTicks;
	private static byte tripKind;
	private static long lastStateNanos;

	private ClientState() {
	}

	public static Net.State state() {
		return state;
	}

	public static int stage() {
		return state.stage();
	}

	public static boolean running() {
		return state.stage() >= 1 && !state.paused() && !state.has(Net.State.EXEMPT);
	}

	public static void accept(Net.State s) {
		boolean stageDropped = s.stage() < state.stage();
		state = s;
		lastStateNanos = System.nanoTime();
		if (s.stage() == 0 || stageDropped) {
			if (s.stage() == 0) {
				ClientVisuals.clear();
			}
		}
	}

	public static void reset() {
		state = new Net.State(0, false, 1f, 0f, 0f, 0);
		tieHeld = false;
		tripTicks = 0;
		ClientVisuals.clear();
	}

	public static void onTrip(Net.Trip trip) {
		tripKind = trip.kind();
		tripTicks = trip.kind() == 2 ? 12 : 6;
		LocalPlayer p = Minecraft.getInstance().player;
		if (p != null && trip.kind() == 0) {
			p.setYRot(p.getYRot() + (p.getRandom().nextBoolean() ? 12f : -12f));
		}
	}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) {
			return;
		}
		// Face-plant: the camera slams down, then you look back up.
		if (tripTicks > 0) {
			tripTicks--;
			if (tripKind == 2) {
				float target = tripTicks > 6 ? 12f : -6f;
				p.setXRot(Math.max(-90f, Math.min(90f, p.getXRot() + target)));
			} else {
				p.setXRot(Math.max(-90f, Math.min(90f, p.getXRot() + (tripTicks > 3 ? 4f : -4f))));
			}
		}

		// G to tie laces, read straight from the keyboard so it never shows up in Controls.
		boolean held = state.stage() >= 2 && mc.gui.screen() == null
				&& InputConstants.isKeyDown(InputConstants.KEY_G);
		if (held != tieHeld) {
			tieHeld = held;
			if (ClientPlayNetworking.canSend(Net.TieKey.TYPE)) {
				ClientPlayNetworking.send(new Net.TieKey(held));
			}
		}

		// The evil E: inventory always goes back to E while breathing is on.
		if (state.stage() >= 1 && state.has(Net.State.EVIL_E)) {
			KeyMapping inv = mc.options.keyInventory;
			if (!"key.keyboard.e".equals(inv.saveString())) {
				inv.setKey(InputConstants.getKey("key.keyboard.e"));
				KeyMapping.resetMapping();
				mc.options.save();
			}
		}
	}
}
