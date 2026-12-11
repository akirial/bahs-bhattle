package dev.pointless.perftweaks;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;

import java.util.Collection;

/** /pointless: the host's remote control for filming. */
public final class PointlessCommand {
	private PointlessCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("pointless")
				.requires(Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_GAMEMASTER)))
				.executes(PointlessCommand::status)
				.then(stageArgs())
				.then(Commands.literal("start")
						.executes(ctx -> {
							StageClock.start(ctx.getSource().getServer());
							Config c = Config.get();
							Component msg = StageClock.startOf(StageClock.LAST_STAGE) == 0
									? Component.translatable("perftweaks.cmd.started_all")
									: Component.translatable("perftweaks.cmd.started",
											fmtMinutes(c.lacesAfterMinutes), fmtMinutes(Math.max(c.lacesAfterMinutes, c.tinyCraftingAfterMinutes)));
							ctx.getSource().sendSuccess(() -> msg.copy().withStyle(ChatFormatting.AQUA), true);
							return 1;
						}))
				.then(Commands.literal("skip")
						.executes(ctx -> {
							int next = Math.min(ModState.stage + 1, StageClock.LAST_STAGE);
							setStage(ctx.getSource().getServer(), next);
							StageClock.jumpTo(next);
							return status(ctx);
						}))
				.then(Commands.literal("stopclock")
						.executes(ctx -> {
							StageClock.stop();
							return status(ctx);
						}))
				.then(Commands.literal("pause")
						.executes(ctx -> {
							ModState.paused = !ModState.paused;
							Persist.markDirty();
							return status(ctx);
						}))
				.then(Commands.literal("awards")
						.executes(ctx -> {
							Awards.start(ctx.getSource().getServer());
							return 1;
						}))
				.then(Commands.literal("resetstats")
						.executes(ctx -> {
							ModState.allData().forEach(d -> d.stats.clear());
							Persist.markDirty();
							ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.stats_reset"), false);
							return 1;
						}))
				.then(Commands.literal("reload")
						.executes(ctx -> {
							Config.load();
							ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.reloaded"), false);
							return 1;
						}))
				.then(Commands.literal("shoes")
						.executes(ctx -> openShoes(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("targets", EntityArgument.players())
								.executes(ctx -> openShoes(ctx, EntityArgument.getPlayers(ctx, "targets")))))
				.then(Commands.literal("giveshoe").then(giveShoeArgs()))
				.then(Commands.literal("dressmob").then(dressMobArgs()))
				.then(Commands.literal("untie")
						.executes(ctx -> untie(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("targets", EntityArgument.players())
								.executes(ctx -> untie(ctx, EntityArgument.getPlayers(ctx, "targets")))))
				.then(Commands.literal("voice").then(voiceArgs()))
				.then(Commands.literal("resetvoice")
						.executes(ctx -> resetVoice(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("targets", EntityArgument.players())
								.executes(ctx -> resetVoice(ctx, EntityArgument.getPlayers(ctx, "targets"))))));
	}

	/** /pointless voice <players> <line>: play a voice line right now (for a retake). */
	private static RequiredArgumentBuilder<CommandSourceStack, ?> voiceArgs() {
		RequiredArgumentBuilder<CommandSourceStack, ?> targets = Commands.argument("targets", EntityArgument.players());
		for (VoiceLines.Line line : VoiceLines.Line.values()) {
			targets.then(Commands.literal(line.id).executes(ctx -> {
				Collection<ServerPlayer> players = EntityArgument.getPlayers(ctx, "targets");
				players.forEach(p -> VoiceLines.play(p, line));
				return players.size();
			}));
		}
		return targets;
	}

	/** /pointless resetvoice [players]: they hear every voice line again the next time it happens. */
	private static int resetVoice(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
		for (ServerPlayer p : targets) {
			ModState.data(p).heardLines.clear();
		}
		Persist.markDirty();
		ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.voice_reset", targets.size()), false);
		return targets.size();
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> stageArgs() {
		var stage = Commands.literal("stage");
		for (int i = 0; i <= 3; i++) {
			int n = i;
			stage.then(Commands.literal(String.valueOf(n)).executes(ctx -> {
				setStage(ctx.getSource().getServer(), n);
				StageClock.jumpTo(n);
				return status(ctx);
			}));
		}
		return stage;
	}

	private static int status(CommandContext<CommandSourceStack> ctx) {
		ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.status", ModState.stage,
				Component.translatable(ModState.paused ? "perftweaks.cmd.paused" : "perftweaks.cmd.running")).withStyle(ChatFormatting.AQUA), false);
		if (StageClock.running) {
			long next = StageClock.untilNext();
			ctx.getSource().sendSuccess(() -> (next < 0
					? Component.translatable("perftweaks.cmd.clock_done", StageClock.format(StageClock.ticks))
					: Component.translatable("perftweaks.cmd.clock", StageClock.format(StageClock.ticks), ModState.stage + 1, StageClock.format(next)))
					.withStyle(ChatFormatting.GRAY), false);
		} else {
			ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.clock_off").withStyle(ChatFormatting.GRAY), false);
		}
		return ModState.stage;
	}

	private static String fmtMinutes(double m) {
		return m == Math.rint(m) ? String.valueOf((long) m) : String.valueOf(m);
	}

	public static void setStage(MinecraftServer server, int stage) {
		int old = ModState.stage;
		ModState.stage = stage;
		Persist.markDirty();
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (stage < old) {
				PlayerData d = ModState.data(p);
				if (stage < 1) {
					d.resetBody();
					Breathing.wakeUp(p, d);
					Shoes.clearPerks(p);
				}
				if (stage < 2) {
					d.untied = false;
				}
			}
			PerfTweaks.sendState(p);
			if (stage > old && Config.get().stageTitleCards && !Config.get().voiceLines && !ModState.exempt(p)) {
				Util.title(p, Component.translatable("perftweaks.stage." + stage + ".title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
						Component.translatable("perftweaks.stage." + stage + ".subtitle").withStyle(ChatFormatting.YELLOW), 10, 70, 20);
				Util.soundTo(p, SoundEvents.RAID_HORN, 0.6f, 1.2f);
			}
			// Give the title card a moment before the shoe menu covers it.
			ModState.schedule(stage > old ? 60 : 1, () -> {
				if (!p.isRemoved()) {
					Shoes.maybeOpenPicker(p);
				}
			});
		}
	}

	private static int openShoes(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
		targets.forEach(Shoes::openPicker);
		return targets.size();
	}

	private static RequiredArgumentBuilder<CommandSourceStack, ?> giveShoeArgs() {
		RequiredArgumentBuilder<CommandSourceStack, ?> targets = Commands.argument("targets", EntityArgument.players());
		for (ShoeType type : ShoeType.values()) {
			targets.then(Commands.literal(type.id).executes(ctx -> giveShoe(ctx, type)));
		}
		return targets;
	}

	private static int giveShoe(CommandContext<CommandSourceStack> ctx, ShoeType type) throws CommandSyntaxException {
		Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
		for (ServerPlayer p : targets) {
			Util.give(p, Shoes.stack(type));
		}
		return targets.size();
	}

	private static RequiredArgumentBuilder<CommandSourceStack, ?> dressMobArgs() {
		RequiredArgumentBuilder<CommandSourceStack, ?> targets = Commands.argument("targets", EntityArgument.entities());
		for (ShoeType type : ShoeType.values()) {
			targets.then(Commands.literal(type.id).executes(ctx -> dressMob(ctx, type, false))
					.then(Commands.literal("untied").executes(ctx -> dressMob(ctx, type, true))));
		}
		return targets;
	}

	/** Puts a chosen pair on zombies, skeletons, piglins or illagers, e.g. to film one in the legendary pair. */
	private static int dressMob(CommandContext<CommandSourceStack> ctx, ShoeType type, boolean untied) throws CommandSyntaxException {
		int count = 0;
		for (Entity e : EntityArgument.getEntities(ctx, "targets")) {
			if (MobShoes.canWear(e)) {
				((AttachmentTarget) e).setAttached(MobShoes.WORN, type.ordinal() | (untied ? MobShoes.UNTIED : 0));
				count++;
			}
		}
		int n = count;
		Component name = Component.translatable(type.nameKey()).withStyle(type.tier.color);
		ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.command.dressmob", name, n), true);
		return n;
	}

	private static int untie(CommandContext<CommandSourceStack> ctx, Collection<ServerPlayer> targets) {
		for (ServerPlayer p : targets) {
			PlayerData d = ModState.data(p);
			if (!d.untied) {
				Shoelaces.untie(p, d);
			}
		}
		return targets.size();
	}
}
