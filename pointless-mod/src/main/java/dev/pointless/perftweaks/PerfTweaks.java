package dev.pointless.perftweaks;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * "Performance Tweaks". It is not. It is three pointless mods:
 * press E to breathe, shoelaces that come untied, and crafting where you shrink onto the table.
 */
public class PerfTweaks implements ModInitializer {
	public static final String MOD_ID = "perftweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger("Performance Tweaks");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		Config.load();
		Shoes.registerItems();
		MobShoes.init();

		PayloadTypeRegistry.serverboundPlay().register(Net.Breathe.TYPE, Net.Breathe.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Net.TieKey.TYPE, Net.TieKey.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Net.MenuOpen.TYPE, Net.MenuOpen.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Net.PickShoe.TYPE, Net.PickShoe.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Net.MiniBreak.TYPE, Net.MiniBreak.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.State.TYPE, Net.State.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.Trip.TYPE, Net.Trip.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.Visual.TYPE, Net.Visual.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.OpenShoePicker.TYPE, Net.OpenShoePicker.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.TinyGrid.TYPE, Net.TinyGrid.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Net.Voice.TYPE, Net.Voice.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(Net.Breathe.TYPE, (payload, ctx) -> Breathing.onBreathe(ctx.player()));
		ServerPlayNetworking.registerGlobalReceiver(Net.TieKey.TYPE, (payload, ctx) -> ModState.data(ctx.player()).tieKeyHeld = payload.held());
		ServerPlayNetworking.registerGlobalReceiver(Net.MenuOpen.TYPE, (payload, ctx) -> ModState.data(ctx.player()).menuOpen = payload.open());
		ServerPlayNetworking.registerGlobalReceiver(Net.PickShoe.TYPE, (payload, ctx) -> Shoes.onPick(ctx.player(), payload.shoe()));
		ServerPlayNetworking.registerGlobalReceiver(Net.MiniBreak.TYPE, (payload, ctx) -> TinyCrafting.onMiniBreak(ctx.player(), payload.cell()));

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			ModState.server = server;
			Persist.load(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			TinyCrafting.shutdown();
			Persist.save(server);
			StageClock.reset();
			ModState.reset();
			ModState.server = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(PerfTweaks::tick);

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer p = handler.player;
			PlayerData d = ModState.data(p);
			d.name = p.getGameProfile().name();
			d.resetBody();
			d.pickerOpen = false;
			d.menuOpen = false;
			sendState(p);
			ModState.schedule(40, () -> {
				if (!p.isRemoved()) {
					StageClock.maybeAutoStart(server, p);
					Shoes.maybeOpenPicker(p);
				}
			});
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ServerPlayer p = handler.player;
			TinyCrafting.leave(p);
			StageClock.onLeave(p);
			PlayerData d = ModState.data(p);
			if (d.fainted) {
				Breathing.wakeUp(p, d);
			}
			d.tieKeyHeld = false;
			d.pickerOpen = false;
			d.menuOpen = false;
			Persist.markDirty();
		});

		ServerLivingEntityEvents.ALLOW_DAMAGE.register(Damage::allowDamage);
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> Damage.allowDeath(entity, source));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				PlayerData d = ModState.data(p);
				TinyCrafting.leave(p);
				if (ModState.stage >= 1) {
					d.addStat("deaths", 1);
				}
			} else {
				Shoes.onMobDeath(entity, source);
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			PlayerData d = ModState.data(newPlayer);
			d.resetBody();
			d.grid = null;
			TinyCrafting.sendGrid(newPlayer, null);
			Shoes.applyPerks(newPlayer, d);
		});
		EntitySleepEvents.ALLOW_RESETTING_TIME.register(SleepSync::allowResettingTime);
		UseBlockCallback.EVENT.register(TinyCrafting::onUseBlock);
		AttackBlockCallback.EVENT.register(TinyCrafting::onAttackBlock);
		ServerEntityEvents.ENTITY_LOAD.register(TinyCrafting::onEntityLoad);
		ServerEntityEvents.ENTITY_LOAD.register(MobShoes::onEntityLoad);
		CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) -> PointlessCommand.register(dispatcher));

		LOGGER.info("Performance Tweaks loaded");
	}

	public static void sendState(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, Net.State.TYPE)) {
			return;
		}
		PlayerData d = ModState.data(p);
		long now = ModState.now();
		int flags = 0;
		if (d.suffocationTicks > 0) flags |= Net.State.SUFFOCATING;
		if (p.isUnderWater()) flags |= Net.State.UNDERWATER;
		if (d.untied && ModState.stage >= 2) flags |= Net.State.UNTIED;
		if (now < d.hyperUntil) flags |= Net.State.HYPERVENTILATING;
		if (d.fainted) flags |= Net.State.FAINTED;
		if (d.grid != null) flags |= Net.State.TINY;
		if (Config.get().evilEKey) flags |= Net.State.EVIL_E;
		if (ModState.exempt(p)) flags |= Net.State.EXEMPT;
		float suffocation = d.suffocationTicks / (float) Config.ticks(Config.get().passOutSeconds);
		float tie = d.tieTicks > 0 ? d.tieTicks / (float) Shoelaces.tieTicks(d) : 0f;
		ServerPlayNetworking.send(p, new Net.State(ModState.stage, ModState.paused, d.lung, suffocation, tie, flags));
	}

	private static void tick(MinecraftServer server) {
		ModState.runScheduled();
		long now = ModState.now();
		List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
		boolean running = ModState.stage >= 1 && !ModState.paused;

		for (ServerPlayer p : players) {
			PlayerData d = ModState.data(p);
			Vec3 pos = p.position();
			if (d.lastPos != null) {
				double dx = pos.x - d.lastPos.x;
				double dz = pos.z - d.lastPos.z;
				d.moved = Math.sqrt(dx * dx + dz * dz);
				d.movedY = pos.y - d.lastPos.y;
			}
			d.lastPos = pos;

			if (running && !ModState.exempt(p)) {
				Breathing.tick(p, d, now);
				if (ModState.stage >= 2) {
					Shoelaces.tick(p, d, now);
				}
				if (ModState.stage >= 3 && Config.get().tinyCraftingInInventory) {
					TinyCrafting.checkInventoryGrid(p, d);
				}
			} else if (d.fainted) {
				Breathing.wakeUp(p, d);
			}
			TinyCrafting.tickPlayer(p, d, now);
			if (now % 20 == 0) {
				Shoes.applyPerks(p, d);
			}
			if (ModState.stage >= 1) {
				sendState(p);
				if ((now + p.getId()) % 5 == 0) {
					Visuals.broadcast(p, Net.Visual.EVENT_UPDATE);
				}
			}
		}
		if (running && ModState.stage >= 2) {
			Shoelaces.stepOnLaces(players, now);
		}
		SleepSync.tick(server, now);
		TinyCrafting.tickGrids();
		StageClock.tick(server, players);
		Persist.autosave(server, now);
	}
}
