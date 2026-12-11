package dev.pointless.perftweaks;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;

import java.util.Collection;

/** /pointless: the host's remote control for filming. */
public final class PointlessCommand {
	private PointlessCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("pointless")
				.requires(src -> src.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
				.executes(PointlessCommand::status)
				.then(Commands.literal("stage")
						.then(Commands.argument("stage", IntegerArgumentType.integer(0, 3))
								.executes(ctx -> {
									setStage(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "stage"));
									return status(ctx);
								})))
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
				.then(Commands.literal("untie")
						.executes(ctx -> untie(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("targets", EntityArgument.players())
								.executes(ctx -> untie(ctx, EntityArgument.getPlayers(ctx, "targets"))))));
	}

	private static int status(CommandContext<CommandSourceStack> ctx) {
		ctx.getSource().sendSuccess(() -> Component.translatable("perftweaks.cmd.status", ModState.stage,
				Component.translatable(ModState.paused ? "perftweaks.cmd.paused" : "perftweaks.cmd.running")).withStyle(ChatFormatting.AQUA), false);
		return ModState.stage;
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
			if (stage > old && Config.get().stageTitleCards && !ModState.exempt(p)) {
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
