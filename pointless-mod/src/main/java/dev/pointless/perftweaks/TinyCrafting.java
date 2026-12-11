package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Stage 3: using a crafting table shrinks you onto it. Walk around the 3x3 grid, place the ingredients by hand,
 * then jump into the result in the middle to claim it and grow back.
 */
public final class TinyCrafting {
	public static final String DISPLAY_TAG = "perftweaks_display";

	private static final Identifier SCALE = PerfTweaks.id("tiny_scale");
	private static final Identifier SPEED = PerfTweaks.id("tiny_speed");
	private static final Identifier JUMP = PerfTweaks.id("tiny_jump");
	private static final Identifier GRAVITY = PerfTweaks.id("tiny_gravity");
	private static final Identifier STEP = PerfTweaks.id("tiny_step");
	private static final Identifier FALL = PerfTweaks.id("tiny_fall");
	private static final Identifier REACH = PerfTweaks.id("tiny_reach");
	private static final Identifier ENTITY_REACH = PerfTweaks.id("tiny_entity_reach");

	private record Key(ResourceKey<Level> dimension, BlockPos pos) {
	}

	private static final Map<Key, Grid> GRIDS = new HashMap<>();

	private TinyCrafting() {
	}

	/** One crafting grid: a crafting table (3x3) or the block you stood on (2x2). */
	public static final class Grid {
		final ServerLevel level;
		final BlockPos pos;
		final int size;
		final boolean table;
		final double top;
		final ItemStack[] cells;
		final ItemEntity[] displays;
		final Set<UUID> tiny = new HashSet<>();
		ItemStack result = ItemStack.EMPTY;
		ItemEntity resultDisplay;
		CraftingInput matchedInput;
		RecipeHolder<CraftingRecipe> match;

		Grid(ServerLevel level, BlockPos pos, int size, boolean table, double top) {
			this.level = level;
			this.pos = pos.immutable();
			this.size = size;
			this.table = table;
			this.top = top;
			this.cells = new ItemStack[size * size];
			this.displays = new ItemEntity[size * size];
			for (int i = 0; i < cells.length; i++) {
				cells[i] = ItemStack.EMPTY;
			}
		}

		Key key() {
			return new Key(level.dimension(), pos);
		}

		Vec3 center() {
			return new Vec3(pos.getX() + 0.5, top, pos.getZ() + 0.5);
		}

		Vec3 cellCenter(int index) {
			int cx = index % size;
			int cz = index / size;
			return new Vec3(pos.getX() + (cx + 0.5) / size, top, pos.getZ() + (cz + 0.5) / size);
		}

		int cellAt(double x, double z) {
			int cx = clamp((int) Math.floor((x - pos.getX()) * size));
			int cz = clamp((int) Math.floor((z - pos.getZ()) * size));
			return cz * size + cx;
		}

		private int clamp(int v) {
			return Math.max(0, Math.min(size - 1, v));
		}

		boolean empty() {
			for (ItemStack s : cells) {
				if (!s.isEmpty()) {
					return false;
				}
			}
			return true;
		}

		boolean inside(Vec3 p) {
			return p.x >= pos.getX() && p.x <= pos.getX() + 1 && p.z >= pos.getZ() && p.z <= pos.getZ() + 1;
		}

		void setCell(int i, ItemStack stack) {
			cells[i] = stack;
			if (displays[i] != null) {
				displays[i].discard();
				displays[i] = null;
			}
			if (!stack.isEmpty()) {
				Vec3 c = cellCenter(i);
				displays[i] = display(level, c.x, c.y + 0.01, c.z, stack, false);
			}
			updateMatch();
		}

		/** Works out whether the grid matches a recipe. Any rotation counts, since you could be facing any way. */
		void updateMatch() {
			match = null;
			matchedInput = null;
			ItemStack newResult = ItemStack.EMPTY;
			if (!empty()) {
				ItemStack[] grid = cells.clone();
				for (int rot = 0; rot < 4 && match == null; rot++) {
					List<ItemStack> list = new ArrayList<>(grid.length);
					for (ItemStack s : grid) {
						list.add(s);
					}
					CraftingInput input = CraftingInput.of(size, size, list);
					Optional<RecipeHolder<CraftingRecipe>> found = level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
					if (found.isPresent()) {
						ItemStack out = found.get().value().assemble(input);
						if (!out.isEmpty()) {
							match = found.get();
							matchedInput = input;
							newResult = out;
						}
					}
					grid = rotate(grid);
				}
			}
			boolean changed = !ItemStack.matches(newResult, result);
			result = newResult;
			if (changed) {
				if (resultDisplay != null) {
					resultDisplay.discard();
					resultDisplay = null;
				}
				if (!result.isEmpty()) {
					Vec3 c = center();
					resultDisplay = display(level, c.x, top + 0.3, c.z, result, true);
					// Small specks: the people watching this are 1/16 size, so end rods would fill their screen.
					level.sendParticles(new DustParticleOptions(0xFFE680, 0.3f), c.x, top + 0.3, c.z, 14, 0.08, 0.06, 0.08, 0);
					Util.soundNear(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, 1.6f, 16);
					for (UUID u : tiny) {
						ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
						if (p != null) {
							Util.actionBar(p, Component.translatable("perftweaks.tiny.result", result.getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
						}
					}
				}
			}
		}

		private ItemStack[] rotate(ItemStack[] in) {
			ItemStack[] out = new ItemStack[in.length];
			for (int z = 0; z < size; z++) {
				for (int x = 0; x < size; x++) {
					out[z * size + x] = in[(size - 1 - x) * size + z];
				}
			}
			return out;
		}

		void dropEverything() {
			for (int i = 0; i < cells.length; i++) {
				if (!cells[i].isEmpty()) {
					Vec3 c = cellCenter(i);
					Util.dropAt(level, c.add(0, 0.1, 0), cells[i]);
					cells[i] = ItemStack.EMPTY;
				}
				if (displays[i] != null) {
					displays[i].discard();
					displays[i] = null;
				}
			}
			if (resultDisplay != null) {
				resultDisplay.discard();
				resultDisplay = null;
			}
			result = ItemStack.EMPTY;
			match = null;
		}
	}

	private static boolean spawningDisplay;

	private static ItemEntity display(ServerLevel level, double x, double y, double z, ItemStack stack, boolean glow) {
		ItemEntity e = new ItemEntity(level, x, y, z, stack.copyWithCount(1));
		e.setNeverPickUp();
		e.setUnlimitedLifetime();
		e.setNoGravity(true);
		e.setDeltaMovement(Vec3.ZERO);
		e.addTag(DISPLAY_TAG);
		if (glow) {
			e.setGlowingTag(true);
		}
		// ENTITY_LOAD fires inside addFreshEntity, before the grid has stored this entity: don't let it count as a leftover.
		spawningDisplay = true;
		try {
			level.addFreshEntity(e);
		} finally {
			spawningDisplay = false;
		}
		return e;
	}

	// ---- Entering ----

	public static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide() || !(player instanceof ServerPlayer p) || !ModState.active(3) || ModState.exempt(p)) {
			return InteractionResult.PASS;
		}
		PlayerData d = ModState.data(p);
		if (hand != InteractionHand.MAIN_HAND) {
			return d.grid != null ? InteractionResult.FAIL : InteractionResult.PASS;
		}
		BlockPos pos = hit.getBlockPos();

		if (d.grid != null) {
			if (pos.equals(d.grid.pos) && hit.getDirection() == Direction.UP) {
				clickCell(p, d.grid, hit.getLocation(), true);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.FAIL;
		}

		BlockState state = level.getBlockState(pos);
		if (!state.is(Blocks.CRAFTING_TABLE)) {
			return InteractionResult.PASS;
		}
		Grid existing = GRIDS.get(new Key(level.dimension(), pos));
		ItemStack held = p.getMainHandItem();
		if (p.isShiftKeyDown() && !held.isEmpty()) {
			if (held.getItem() instanceof BlockItem) {
				return InteractionResult.PASS; // vanilla places the block on top. Hope nobody was standing there.
			}
			if (existing != null && hit.getDirection() == Direction.UP) {
				clickCell(p, existing, hit.getLocation(), false);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}
		if (blocked(p.level(), pos.above())) {
			Util.actionBar(p, Component.translatable("perftweaks.tiny.blocked").withStyle(ChatFormatting.RED));
			return InteractionResult.FAIL;
		}
		Grid grid = existing != null ? existing : create(p.level(), pos, 3, true, pos.getY() + 1.0);
		shrink(p, d, grid);
		return InteractionResult.SUCCESS;
	}

	private static boolean blocked(ServerLevel level, BlockPos pos) {
		return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
	}

	private static Grid create(ServerLevel level, BlockPos pos, int size, boolean table, double top) {
		Grid g = new Grid(level, pos, size, table, top);
		GRIDS.put(g.key(), g);
		return g;
	}

	/** With tinyCraftingInInventory on, the 2x2 grid in the inventory shrinks you onto the block you are standing on. */
	public static void checkInventoryGrid(ServerPlayer p, PlayerData d) {
		if (d.grid != null || p.containerMenu != p.inventoryMenu) {
			return;
		}
		CraftingContainer slots = p.inventoryMenu.getCraftSlots();
		if (slots.isEmpty()) {
			return;
		}
		p.closeContainer(); // gives the items back
		BlockPos below = BlockPos.containing(p.getX(), p.getY() - 0.05, p.getZ());
		ServerLevel level = p.level();
		BlockState state = level.getBlockState(below);
		if (!p.onGround() || !state.isFaceSturdy(level, below, Direction.UP) || blocked(level, below.above())) {
			Util.actionBar(p, Component.translatable("perftweaks.tiny.need_ground").withStyle(ChatFormatting.RED));
			return;
		}
		VoxelShape shape = state.getCollisionShape(level, below);
		double top = below.getY() + shape.max(Direction.Axis.Y);
		Grid existing = GRIDS.get(new Key(level.dimension(), below));
		Grid grid = existing != null ? existing : create(level, below, 2, false, top);
		shrink(p, d, grid);
	}

	public static void shrink(ServerPlayer p, PlayerData d, Grid g) {
		d.grid = g;
		d.crouchTicks = 0;
		g.tiny.add(p.getUUID());
		setTiny(p, true);
		Vec3 c = g.center();
		// Start on a corner cell so the middle (where the result appears) is free.
		Vec3 start = g.cellCenter(g.size == 3 ? g.size * g.size - 1 : 0);
		p.teleportTo(start.x, g.top + 0.01, start.z);
		p.setDeltaMovement(Vec3.ZERO);
		Util.soundNear(p.level(), c, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 2f, 12);
		ModState.schedule(4, () -> Util.soundNear(p.level(), c, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.6f, 12));
		ModState.schedule(8, () -> Util.soundNear(p.level(), c, SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 1.2f, 12));
		p.level().sendParticles(ParticleTypes.END_ROD, c.x, g.top + 0.5, c.z, 25, 0.4, 0.5, 0.4, 0.02);
		Util.title(p, Component.empty(), Component.translatable(g.table ? "perftweaks.tiny.shrunk" : "perftweaks.tiny.shrunk_ground")
				.withStyle(ChatFormatting.LIGHT_PURPLE), 5, 50, 10);
		if (!d.shownTinyHelp) {
			d.shownTinyHelp = true;
			p.sendSystemMessage(Component.translatable("perftweaks.tiny.help").withStyle(ChatFormatting.GRAY));
		}
		d.addStat("shrinks", 1);
	}

	public static void setTiny(ServerPlayer p, boolean on) {
		if (on) {
			double m = Config.get().tinyScale - 1.0;
			Attrs.set(p, Attributes.SCALE, SCALE, m);
			Attrs.set(p, Attributes.MOVEMENT_SPEED, SPEED, m);
			Attrs.set(p, Attributes.JUMP_STRENGTH, JUMP, m);
			Attrs.set(p, Attributes.GRAVITY, GRAVITY, m);
			Attrs.set(p, Attributes.STEP_HEIGHT, STEP, m);
			Attrs.set(p, Attributes.FALL_DAMAGE_MULTIPLIER, FALL, -1.0);
			Attrs.set(p, Attributes.BLOCK_INTERACTION_RANGE, REACH, 0.75 / 4.5 - 1.0);
			Attrs.set(p, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH, 0.5 / 3.0 - 1.0);
		} else {
			Attrs.remove(p, Attributes.SCALE, SCALE);
			Attrs.remove(p, Attributes.MOVEMENT_SPEED, SPEED);
			Attrs.remove(p, Attributes.JUMP_STRENGTH, JUMP);
			Attrs.remove(p, Attributes.GRAVITY, GRAVITY);
			Attrs.remove(p, Attributes.STEP_HEIGHT, STEP);
			Attrs.remove(p, Attributes.FALL_DAMAGE_MULTIPLIER, FALL);
			Attrs.remove(p, Attributes.BLOCK_INTERACTION_RANGE, REACH);
			Attrs.remove(p, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH);
		}
	}

	public enum Exit {
		/** Just remove the shrink (leaving, dying, stage turned off). */
		NONE,
		/** Grow where you are; a ceiling squashes you. */
		IN_PLACE,
		/** Step off the table onto the floor beside it, or grow on top of it. */
		STEP_OFF
	}

	/** Grows the player back. Returns false if they died doing it. */
	public static boolean grow(ServerPlayer p, PlayerData d, Exit exit) {
		Grid g = d.grid;
		d.grid = null;
		d.crouchTicks = 0;
		if (g != null) {
			g.tiny.remove(p.getUUID());
			forgetIfUnused(g);
		}
		if (exit != Exit.NONE && p.isAlive()) {
			Vec3 spot = exit == Exit.STEP_OFF && g != null && g.table ? exitSpot(p, g) : (fits(p, p.position()) ? p.position() : null);
			if (spot == null) {
				setTiny(p, false);
				Damage.kill(p, Damage.GREW_INTO_CEILING);
				return false;
			}
			p.teleportTo(spot.x, spot.y, spot.z);
		}
		setTiny(p, false);
		if (p.isAlive()) {
			Util.soundNear(p.level(), p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1f, 0.6f, 12);
			p.level().sendParticles(ParticleTypes.POOF, p.getX(), p.getY() + 0.9, p.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
		}
		return true;
	}

	private static boolean fits(ServerPlayer p, Vec3 at) {
		double w = 0.6;
		AABB full = new AABB(at.x - w / 2, at.y, at.z - w / 2, at.x + w / 2, at.y + 1.8, at.z + w / 2);
		return p.level().noBlockCollision(p, full.deflate(0.01));
	}

	/** Somewhere next to the table (the way you are facing first) where a full-size player fits. */
	private static Vec3 exitSpot(ServerPlayer p, Grid g) {
		List<Direction> order = new ArrayList<>();
		order.add(p.getDirection());
		for (Direction dir : Direction.Plane.HORIZONTAL) {
			if (!order.contains(dir)) {
				order.add(dir);
			}
		}
		for (Direction dir : order) {
			BlockPos side = g.pos.relative(dir);
			Vec3 spot = new Vec3(side.getX() + 0.5, side.getY(), side.getZ() + 0.5);
			if (fits(p, spot) && blocked(g.level, side.below())) {
				return spot;
			}
		}
		Vec3 onTop = g.center();
		return fits(p, onTop) ? onTop : null;
	}

	private static void forgetIfUnused(Grid g) {
		if (g.tiny.isEmpty() && g.empty()) {
			g.dropEverything();
			GRIDS.remove(g.key());
		}
	}

	// ---- On the table ----

	private static void clickCell(ServerPlayer p, Grid g, Vec3 hit, boolean fromInside) {
		int cell = g.cellAt(hit.x, hit.z);
		if (fromInside) {
			int mine = g.cellAt(p.getX(), p.getZ());
			int dx = Math.abs(cell % g.size - mine % g.size);
			int dz = Math.abs(cell / g.size - mine / g.size);
			if (Math.max(dx, dz) > 1) {
				Util.actionBar(p, Component.translatable("perftweaks.tiny.too_far").withStyle(ChatFormatting.GRAY));
				return;
			}
		}
		ItemStack held = p.getMainHandItem();
		if (!g.cells[cell].isEmpty()) {
			if (!fromInside) {
				return;
			}
			ItemStack taken = g.cells[cell];
			g.setCell(cell, ItemStack.EMPTY);
			Util.give(p, taken);
			Util.soundNear(g.level, g.cellCenter(cell), SoundEvents.ITEM_PICKUP, 0.6f, 1.6f, 8);
			return;
		}
		if (held.isEmpty()) {
			return;
		}
		ItemStack one = held.split(1);
		g.setCell(cell, one);
		Util.soundNear(g.level, g.cellCenter(cell), SoundEvents.CHICKEN_EGG, 0.7f, 1.8f, 8);
		if (!fromInside) {
			ModState.data(p).addStat("sabotage", 1);
		}
	}

	/** A tripping tiny player throws their item onto the cell in front of them. */
	public static boolean dropIntoCellAhead(ServerPlayer p, Grid g, ItemStack stack) {
		Vec3 ahead = p.position().add(Util.forward(p).scale(1.0 / g.size));
		if (!g.inside(ahead)) {
			return false;
		}
		int cell = g.cellAt(ahead.x, ahead.z);
		if (!g.cells[cell].isEmpty()) {
			return false;
		}
		g.setCell(cell, stack.split(1));
		if (!stack.isEmpty()) {
			Util.give(p, stack);
		}
		return true;
	}

	public static void tickPlayer(ServerPlayer p, PlayerData d, long now) {
		Grid g = d.grid;
		if (g == null) {
			return;
		}
		Config c = Config.get();
		if (!ModState.active(3) || ModState.exempt(p) || p.level() != g.level) {
			grow(p, d, Exit.NONE);
			return;
		}
		// Squished by a block placed on the table.
		if (blocked(g.level, g.pos.above())) {
			setTiny(p, false);
			d.grid = null;
			g.tiny.remove(p.getUUID());
			d.addStat("squished", 1);
			Damage.kill(p, Damage.SQUISHED);
			forgetIfUnused(g);
			return;
		}
		// Fell off the edge.
		if (p.getY() < g.top - 0.05) {
			if (grow(p, d, Exit.IN_PLACE) && g.table) {
				d.addStat("fell", 1);
				Damage.hurt(p, Damage.FELL_OFF_TABLE, (float) (c.tableFallHearts * 2));
				Util.actionBar(p, Component.translatable("perftweaks.tiny.fell").withStyle(ChatFormatting.RED));
			}
			return;
		}
		if (!g.inside(p.position())) {
			grow(p, d, Exit.IN_PLACE);
			return;
		}
		// Crouch for a while to give up.
		if (p.isShiftKeyDown()) {
			d.crouchTicks++;
			if (d.crouchTicks % 10 == 0) {
				int left = Config.ticks(c.giveUpSeconds) - d.crouchTicks;
				Util.actionBar(p, Component.translatable("perftweaks.tiny.giving_up", Math.max(0, (left + 19) / 20)).withStyle(ChatFormatting.GRAY));
			}
			if (d.crouchTicks >= Config.ticks(c.giveUpSeconds)) {
				grow(p, d, Exit.STEP_OFF);
				Util.actionBar(p, Component.translatable("perftweaks.tiny.gave_up").withStyle(ChatFormatting.GRAY));
				d.addStat("gave_up", 1);
			}
			return;
		}
		d.crouchTicks = 0;
		// Jump into the result to claim it.
		if (!g.result.isEmpty() && !p.onGround()) {
			Vec3 c0 = g.center();
			double radius = g.size == 3 ? 0.17 : 0.25;
			double dx = p.getX() - c0.x;
			double dz = p.getZ() - c0.z;
			if (dx * dx + dz * dz < radius * radius) {
				claim(p, d, g);
			}
		}
	}

	private static void claim(ServerPlayer p, PlayerData d, Grid g) {
		ItemStack result = g.result.copy();
		CraftingInput input = g.matchedInput;
		RecipeHolder<CraftingRecipe> recipe = g.match;
		List<ItemStack> remainders = new ArrayList<>();
		if (recipe != null && input != null) {
			for (ItemStack r : recipe.value().getRemainingItems(input)) {
				if (!r.isEmpty()) {
					remainders.add(r);
				}
			}
		}
		for (int i = 0; i < g.cells.length; i++) {
			g.cells[i] = ItemStack.EMPTY;
			if (g.displays[i] != null) {
				g.displays[i].discard();
				g.displays[i] = null;
			}
		}
		g.updateMatch();
		Vec3 c = g.center();
		g.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, g.top + 0.3, c.z, 30, 0.2, 0.2, 0.2, 0.3);
		Util.soundNear(g.level, c, SoundEvents.PLAYER_LEVELUP, 1f, 1.5f, 16);
		d.addStat("crafts", 1);
		if (grow(p, d, Exit.STEP_OFF)) {
			// Read the name first: giving the stack empties it, and an empty stack is called "Air".
			Component name = result.getHoverName();
			Util.give(p, result);
			remainders.forEach(r -> Util.give(p, r));
			Util.title(p, Component.empty(), Component.translatable("perftweaks.tiny.crafted", name).withStyle(ChatFormatting.GREEN), 5, 40, 10);
		} else {
			Util.dropAt(g.level, c.add(0, 0.2, 0), result);
			remainders.forEach(r -> Util.dropAt(g.level, c.add(0, 0.2, 0), r));
		}
	}

	/** Grids whose block was broken spill their items, and everyone on them grows back. */
	public static void tickGrids() {
		for (Iterator<Grid> it = GRIDS.values().iterator(); it.hasNext(); ) {
			Grid g = it.next();
			BlockState state = g.level.getBlockState(g.pos);
			boolean gone = g.table ? !state.is(Blocks.CRAFTING_TABLE) : state.getCollisionShape(g.level, g.pos).isEmpty();
			if (!gone) {
				continue;
			}
			it.remove();
			for (UUID u : new ArrayList<>(g.tiny)) {
				ServerPlayer p = g.level.getServer().getPlayerList().getPlayer(u);
				if (p != null) {
					PlayerData d = ModState.data(p);
					d.grid = null;
					setTiny(p, false);
					Util.actionBar(p, Component.translatable("perftweaks.tiny.table_broken").withStyle(ChatFormatting.RED));
				}
			}
			g.tiny.clear();
			g.dropEverything();
		}
	}

	/** Display items left over from a crash or restart: remove them. Their items were already dropped. */
	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (!spawningDisplay && entity instanceof ItemEntity && entity.entityTags().contains(DISPLAY_TAG)) {
			for (Grid g : GRIDS.values()) {
				for (ItemEntity e : g.displays) {
					if (e == entity) {
						return;
					}
				}
				if (g.resultDisplay == entity) {
					return;
				}
			}
			entity.discard();
		}
	}

	public static void leave(ServerPlayer p) {
		PlayerData d = ModState.data(p);
		if (d.grid != null) {
			grow(p, d, Exit.NONE);
		}
	}

	public static void shutdown() {
		for (Grid g : GRIDS.values()) {
			for (UUID u : g.tiny) {
				ServerPlayer p = g.level.getServer().getPlayerList().getPlayer(u);
				if (p != null) {
					ModState.data(p).grid = null;
					setTiny(p, false);
				}
			}
			g.dropEverything();
		}
		GRIDS.clear();
	}

	public static boolean isTiny(ServerPlayer p) {
		return ModState.data(p).grid != null;
	}
}
