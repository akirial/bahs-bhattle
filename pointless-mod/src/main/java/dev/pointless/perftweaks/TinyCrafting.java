package dev.pointless.perftweaks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.mojang.math.Transformation;
import dev.pointless.perftweaks.mixin.BlockDisplayAccessor;
import dev.pointless.perftweaks.mixin.DisplayAccessor;
import dev.pointless.perftweaks.mixin.ItemDisplayAccessor;
import dev.pointless.perftweaks.mixin.TextDisplayAccessor;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Brightness;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.sounds.BlockSoundSet;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
 * Stage 3: using a crafting table shrinks you onto it. Walk around the 3x3 grid and build the recipe: each item you
 * put on a square becomes a mini block filling that square (or lies flat on it, for things that aren't blocks). Then
 * jump into the result in the middle to claim it and grow back.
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
		final Entity[] displays;
		final Set<UUID> tiny = new HashSet<>();
		ItemStack result = ItemStack.EMPTY;
		/** The result, floating up in the sky over the table, and its name above it. */
		Display.ItemDisplay resultDisplay;
		Display.TextDisplay resultLabel;
		int skyTicks;
		CraftingInput matchedInput;
		RecipeHolder<CraftingRecipe> match;

		Grid(ServerLevel level, BlockPos pos, int size, boolean table, double top) {
			this.level = level;
			this.pos = pos.immutable();
			this.size = size;
			this.table = table;
			this.top = top;
			this.cells = new ItemStack[size * size];
			this.displays = new Entity[size * size];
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
			return new Vec3(pos.getX() + MiniBlocks.squareCentre(index % size, size, table), top,
					pos.getZ() + MiniBlocks.squareCentre(index / size, size, table));
		}

		/** Width of one square (on a crafting table: the 2x2-pixel squares drawn on its top). */
		double cell() {
			return MiniBlocks.squareSize(size, table);
		}

		/** The square next to this one in a direction, or -1 off the edge. */
		int neighbour(int index, Direction dir) {
			int cx = index % size + dir.getStepX();
			int cz = index / size + dir.getStepZ();
			return cx < 0 || cz < 0 || cx >= size || cz >= size ? -1 : cz * size + cx;
		}

		List<AABB> cellBoxes(int index) {
			return MiniBlocks.gridBoxes(MiniBlocks.code(cells[index]), index, size, table, pos.getX(), top, pos.getZ());
		}

		/** The space a square's contents take up (the whole square, up to the top of what is there). */
		AABB cellSpace(int index) {
			double x0 = pos.getX() + MiniBlocks.squareMin(index % size, size, table);
			double z0 = pos.getZ() + MiniBlocks.squareMin(index / size, size, table);
			return new AABB(x0, top, z0, x0 + cell(), top + MiniBlocks.height(MiniBlocks.code(cells[index]), cell()), z0 + cell());
		}

		int[] codes() {
			int[] out = new int[cells.length];
			for (int i = 0; i < cells.length; i++) {
				out[i] = MiniBlocks.code(cells[i]);
			}
			return out;
		}

		/** How tall the build is where the result appears. */
		double centreHeight() {
			if (size % 2 == 1) {
				return MiniBlocks.height(MiniBlocks.code(cells[cells.length / 2]), cell());
			}
			double h = 0;
			for (ItemStack s : cells) {
				h = Math.max(h, MiniBlocks.height(MiniBlocks.code(s), cell()));
			}
			return h;
		}

		/** Height of the floating result: high enough to be in a tiny player's sky, low enough to see while building. */
		double resultY() {
			return top + SKY_HEIGHT;
		}

		void removeResult() {
			if (resultDisplay != null) {
				resultDisplay.discard();
				resultDisplay = null;
			}
			if (resultLabel != null) {
				resultLabel.discard();
				resultLabel = null;
			}
		}

		void sync() {
			for (UUID u : tiny) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
				if (p != null) {
					sendGrid(p, this);
				}
			}
		}

		/** The square nearest to a point. */
		int cellAt(double x, double z) {
			return MiniBlocks.nearestSquare(z - pos.getZ(), size, table) * size + MiniBlocks.nearestSquare(x - pos.getX(), size, table);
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
				displays[i] = miniDisplay(this, i, stack);
				liftOutOf(i);
			}
			updateMatch();
			sync();
		}

		/** Anyone standing where a mini block just appeared ends up on top of it (that's how you build up). */
		private void liftOutOf(int i) {
			List<AABB> boxes = cellBoxes(i);
			for (UUID u : tiny) {
				ServerPlayer p = level.getServer().getPlayerList().getPlayer(u);
				if (p == null) {
					continue;
				}
				AABB body = p.getBoundingBox().deflate(1.0E-4);
				double up = Double.NEGATIVE_INFINITY;
				for (AABB b : boxes) {
					if (b.intersects(body)) {
						up = Math.max(up, b.maxY);
					}
				}
				if (up > p.getY()) {
					p.teleportTo(p.getX(), up + 1.0E-3, p.getZ());
					p.setDeltaMovement(Vec3.ZERO);
				}
			}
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
				removeResult();
				if (!result.isEmpty()) {
					Vec3 c = center();
					showResult(this, result);
					// Small specks: the people watching this are 1/16 size, so end rods would fill their screen.
					level.sendParticles(new DustParticleOptions(0xFFE680, 0.3f), c.x, resultY(), c.z, 14, 0.08, 0.06, 0.08, 0);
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
			removeResult();
			result = ItemStack.EMPTY;
			match = null;
			sync();
		}
	}

	/** What the server tells a tiny player's game about the grid under them (null: you are not on one). */
	public static void sendGrid(ServerPlayer p, Grid g) {
		if (ServerPlayNetworking.canSend(p, Net.TinyGrid.TYPE)) {
			ServerPlayNetworking.send(p, g == null ? Net.TinyGrid.NONE : new Net.TinyGrid(g.pos, g.size, g.table, g.top, g.codes()));
		}
	}

	// ---- Mini blocks ----

	private enum Look {
		/** A real block model, scaled down to the square. */
		BLOCK,
		/** A block drawn by its item model (chests, beds...), scaled to the square. */
		ITEM_BLOCK,
		/** A flat item lying on the square. */
		FLAT
	}

	private static Entity miniDisplay(Grid g, int i, ItemStack stack) {
		BlockState state = MiniBlocks.blockFor(stack);
		Display display;
		Look look;
		if (state != null && state.getRenderShape() == RenderShape.MODEL) {
			Display.BlockDisplay block = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, g.level);
			((BlockDisplayAccessor) block).perftweaks$setBlockState(state);
			display = block;
			look = Look.BLOCK;
		} else {
			Display.ItemDisplay item = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, g.level);
			((ItemDisplayAccessor) item).perftweaks$setItemStack(stack.copyWithCount(1));
			((ItemDisplayAccessor) item).perftweaks$setItemTransform(ItemDisplayContext.NONE);
			display = item;
			look = state != null ? Look.ITEM_BLOCK : Look.FLAT;
		}
		Vec3 c = g.cellCenter(i);
		display.setPos(c.x, g.top, c.z);
		display.addTag(DISPLAY_TAG);
		double cell = g.cell();
		DisplayAccessor access = (DisplayAccessor) display;
		access.perftweaks$setTransformation(miniTransform(look, cell, 0.3f));
		spawn(g.level, display);
		// Pop in: grow past full size, then settle.
		ModState.schedule(1, () -> resize(display, miniTransform(look, cell, 1.12f), 2));
		ModState.schedule(3, () -> resize(display, miniTransform(look, cell, 1.0f), 2));
		return display;
	}

	private static void resize(Display display, Transformation to, int ticks) {
		if (display.isRemoved()) {
			return;
		}
		DisplayAccessor access = (DisplayAccessor) display;
		access.perftweaks$setInterpolationDuration(ticks);
		access.perftweaks$setInterpolationDelay(0);
		access.perftweaks$setTransformation(to);
	}

	/** Scales a model to fill one square, standing on the table. */
	private static Transformation miniTransform(Look look, double cell, float grow) {
		float w = (float) (cell * (1 - 2 * MiniBlocks.INSET)) * grow;
		float h = (float) cell * grow;
		Quaternionf none = new Quaternionf();
		return switch (look) {
			// Block models go from 0 to 1, so shift back by half to centre them on the square.
			case BLOCK -> new Transformation(new Vector3f(-w / 2, 0, -w / 2), none, new Vector3f(w, h, w), new Quaternionf());
			// Item models are centred on the entity.
			case ITEM_BLOCK -> new Transformation(new Vector3f(0, h / 2, 0), none, new Vector3f(w, h, w), new Quaternionf());
			// Lie the item down, face up. It is one pixel thick.
			case FLAT -> new Transformation(new Vector3f(0, w / 32 + 0.0015f, 0), new Quaternionf().rotationX((float) (-Math.PI / 2)),
					new Vector3f(w, w, w), new Quaternionf());
		};
	}

	private static BlockState stateOf(ItemStack stack) {
		return MiniBlocks.blockFor(stack);
	}

	private static void playBlockSound(Grid g, int i, ItemStack stack, boolean place) {
		Vec3 c = g.cellCenter(i);
		BlockState state = stateOf(stack);
		if (state == null) {
			if (place) {
				Util.soundNear(g.level, c, SoundEvents.CHICKEN_EGG, 0.7f, 1.8f, 8);
			} else {
				Util.soundNear(g.level, c, SoundEvents.ITEM_PICKUP, 0.6f, 1.6f, 8);
			}
			return;
		}
		BlockSoundSet sounds = state.getSounds(g.level);
		Optional<Holder<SoundEvent>> sound = place ? sounds.placeSound() : sounds.breakSound();
		// Higher pitched, because it is a tiny block.
		sound.ifPresent(s -> Util.soundNear(g.level, c, s, (sounds.volume() + 1f) / 2f, sounds.pitch() * 0.8f * 1.6f, 10));
		if (!place) {
			// Block crumbs are as big as a mini block, so break it into small specks of its colour instead.
			double h = MiniBlocks.height(Block.getId(state), g.cell());
			int colour = state.getMapColor(g.level, g.pos).col;
			g.level.sendParticles(new DustParticleOptions(colour == 0 ? 0x8B6B4A : colour, 0.45f), c.x, g.top + h / 2, c.z, 14,
					g.cell() / 4, h / 4, g.cell() / 4, 0);
			g.level.sendParticles(new DustParticleOptions(0xFFFFFF, 0.3f), c.x, g.top + h, c.z, 4, g.cell() / 4, 0.01, g.cell() / 4, 0);
		}
	}

	private static void place(Grid g, int i, ItemStack one) {
		g.setCell(i, one);
		playBlockSound(g, i, one, true);
	}

	private static void takeBack(ServerPlayer p, Grid g, int i) {
		ItemStack taken = g.cells[i];
		g.setCell(i, ItemStack.EMPTY);
		playBlockSound(g, i, taken, false);
		Util.give(p, taken);
	}

	private static boolean spawningDisplay;

	private static void spawn(ServerLevel level, Entity e) {
		// ENTITY_LOAD fires inside addFreshEntity, before the grid has stored this entity: don't let it count as a leftover.
		spawningDisplay = true;
		try {
			level.addFreshEntity(e);
		} finally {
			spawningDisplay = false;
		}
	}

	// ---- The result, floating in the sky ----

	private static final double SKY_HEIGHT = 0.32;
	private static final float SKY_SIZE = 0.24f;
	private static final double LABEL_HEIGHT = 0.52;
	private static final float LABEL_SIZE = 0.2f;
	/** Ticks for the floating result to turn a third of the way round. */
	private static final int SPIN_TICKS = 20;

	/** A big glowing copy of what you are about to craft, up over the table, with its name above it. */
	private static void showResult(Grid g, ItemStack result) {
		Vec3 c = g.center();
		Display.ItemDisplay item = new Display.ItemDisplay(EntityTypes.ITEM_DISPLAY, g.level);
		((ItemDisplayAccessor) item).perftweaks$setItemStack(result.copyWithCount(1));
		((ItemDisplayAccessor) item).perftweaks$setItemTransform(ItemDisplayContext.NONE);
		DisplayAccessor itemAccess = (DisplayAccessor) item;
		itemAccess.perftweaks$setBrightness(Brightness.FULL_BRIGHT);
		itemAccess.perftweaks$setTransformation(skyTransform(0, 0.15f));
		item.setPos(c.x, g.top + SKY_HEIGHT, c.z);
		item.setGlowingTag(true);
		item.addTag(DISPLAY_TAG);
		spawn(g.level, item);

		Display.TextDisplay label = new Display.TextDisplay(EntityTypes.TEXT_DISPLAY, g.level);
		((TextDisplayAccessor) label).perftweaks$setText(result.getHoverName().copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
		((TextDisplayAccessor) label).perftweaks$setBackgroundColor(0x60000000);
		DisplayAccessor labelAccess = (DisplayAccessor) label;
		labelAccess.perftweaks$setBillboard(Display.BillboardConstraints.CENTER);
		labelAccess.perftweaks$setBrightness(Brightness.FULL_BRIGHT);
		labelAccess.perftweaks$setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(LABEL_SIZE), new Quaternionf()));
		label.setPos(c.x, g.top + LABEL_HEIGHT, c.z);
		label.addTag(DISPLAY_TAG);
		spawn(g.level, label);

		g.resultDisplay = item;
		g.resultLabel = label;
		g.skyTicks = 0;
		// Pop in (a tick later, so the game has already been told about the small version).
		ModState.schedule(1, () -> resize(item, skyTransform(0, 1f), 4));
	}

	private static Transformation skyTransform(int turn, float grow) {
		float angle = (float) (turn * 2 * Math.PI / 3);
		float bob = turn % 2 == 0 ? 0.012f : -0.012f;
		float s = SKY_SIZE * grow;
		return new Transformation(new Vector3f(0, bob, 0), new Quaternionf().rotationY(angle), new Vector3f(s, s, s), new Quaternionf());
	}

	/**
	 * Keeps the floating result turning and bobbing. A ring of sparkles marks the middle square where you jump to get
	 * it, and people watching full-size also see a beam from it up to the result (tiny players would get it in the face).
	 */
	private static void animateResult(Grid g) {
		if (g.resultDisplay == null || g.resultDisplay.isRemoved()) {
			return;
		}
		g.skyTicks++;
		if (g.skyTicks % SPIN_TICKS == 5) {
			resize(g.resultDisplay, skyTransform(g.skyTicks / SPIN_TICKS + 1, 1f), SPIN_TICKS);
		}
		if (g.skyTicks % 4 != 0) {
			return;
		}
		Vec3 c = g.center();
		DustParticleOptions gold = new DustParticleOptions(0xFFE680, 0.25f);
		double half = g.table ? g.cell() / 2 + 0.012 : 0.1;
		for (int i = 0; i < 3; i++) {
			// A random point on the edge of the middle square.
			double along = (g.level.getRandom().nextDouble() * 2 - 1) * half;
			int side = g.level.getRandom().nextInt(4);
			double x = side < 2 ? along : (side == 2 ? -half : half);
			double z = side < 2 ? (side == 0 ? -half : half) : along;
			g.level.sendParticles(gold, c.x + x, g.top + 0.006, c.z + z, 1, 0, 0, 0, 0);
		}
		double bottom = g.top + SKY_HEIGHT - SKY_SIZE / 2;
		for (ServerPlayer viewer : g.level.players()) {
			if (g.tiny.contains(viewer.getUUID()) || viewer.distanceToSqr(c) > 32 * 32) {
				continue;
			}
			for (int i = 0; i < 3; i++) {
				double y = g.top + 0.01 + g.level.getRandom().nextDouble() * (bottom - g.top - 0.01);
				g.level.sendParticles(viewer, gold, false, false, c.x, y, c.z, 1, 0.004, 0, 0.004, 0);
			}
		}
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
			if (pos.equals(d.grid.pos)) {
				useOnGrid(p, d.grid, hit);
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
				sabotage(p, existing, hit.getLocation());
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
		d.lastJumpStat = jumpCount(p);
		g.tiny.add(p.getUUID());
		setTiny(p, true);
		sendGrid(p, g);
		Vec3 c = g.center();
		// Start on the corner of the frame on your side, off the squares, looking at the grid.
		double sx = p.getX() >= c.x ? 1 : -1;
		double sz = p.getZ() >= c.z ? 1 : -1;
		float yaw = (float) Math.toDegrees(Math.atan2(sx, -sz));
		p.teleportTo(p.level(), c.x + sx * 0.405, g.top + 0.01, c.z + sz * 0.405, Set.of(), yaw, 25f, true);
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
		VoiceLines.once(p, d, VoiceLines.Line.TINY);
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
		sendGrid(p, null);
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

	private static double reach(ServerPlayer p) {
		return p.blockInteractionRange() + 0.25;
	}

	/** Right-click on the grid while tiny: build on a square, or take back what is there with an empty hand. */
	private static void useOnGrid(ServerPlayer p, Grid g, BlockHitResult hit) {
		Vec3 at = hit.getLocation();
		Direction face = hit.getDirection();
		if (at.y < g.top - 1.0E-3 || p.getEyePosition().distanceTo(at) > reach(p)) {
			return;
		}
		// The square that was clicked: nudge into the face, so clicking the side of a mini block counts as that block.
		int clicked = g.cellAt(at.x - face.getStepX() * 1.0E-3, at.z - face.getStepZ() * 1.0E-3);
		ItemStack held = p.getMainHandItem();
		if (held.isEmpty()) {
			if (!g.cells[clicked].isEmpty()) {
				takeBack(p, g, clicked);
			}
			return;
		}
		// Like building normally: clicking the side of a block puts the new one next to it.
		int target = face.getAxis().isHorizontal() ? g.neighbour(clicked, face) : clicked;
		if (target < 0) {
			return;
		}
		if (!g.cells[target].isEmpty()) {
			Util.actionBar(p, Component.translatable("perftweaks.tiny.occupied").withStyle(ChatFormatting.GRAY));
			return;
		}
		place(g, target, held.split(1));
	}

	/** A full-size player shift-right-clicks an item onto someone's grid. */
	private static void sabotage(ServerPlayer p, Grid g, Vec3 at) {
		int cell = g.cellAt(at.x, at.z);
		ItemStack held = p.getMainHandItem();
		if (held.isEmpty() || !g.cells[cell].isEmpty()) {
			return;
		}
		place(g, cell, held.split(1));
		ModState.data(p).addStat("sabotage", 1);
	}

	/** Tiny players can't dig into the table they are standing on (they punch mini blocks instead). */
	public static InteractionResult onAttackBlock(Player player, Level level, InteractionHand hand, BlockPos pos, Direction dir) {
		if (level.isClientSide() || !(player instanceof ServerPlayer p)) {
			return InteractionResult.PASS;
		}
		Grid g = ModState.data(p).grid;
		return g != null && pos.equals(g.pos) ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/** Left-click on a square while tiny: break the mini block (or pick up the flat item) and get it back. */
	public static void onMiniBreak(ServerPlayer p, int cell) {
		PlayerData d = ModState.data(p);
		Grid g = d.grid;
		if (g == null || cell < 0 || cell >= g.cells.length || g.cells[cell].isEmpty()) {
			return;
		}
		long now = ModState.now();
		if (now - d.lastMiniBreak < 4) {
			return;
		}
		AABB space = g.cellSpace(cell);
		Vec3 eye = p.getEyePosition();
		Vec3 nearest = new Vec3(Math.clamp(eye.x, space.minX, space.maxX), Math.clamp(eye.y, space.minY, space.maxY), Math.clamp(eye.z, space.minZ, space.maxZ));
		if (eye.distanceTo(nearest) > reach(p)) {
			Util.actionBar(p, Component.translatable("perftweaks.tiny.too_far").withStyle(ChatFormatting.GRAY));
			return;
		}
		d.lastMiniBreak = now;
		takeBack(p, g, cell);
	}

	/** A tripping tiny player throws their item onto the cell in front of them. */
	public static boolean dropIntoCellAhead(ServerPlayer p, Grid g, ItemStack stack) {
		Vec3 ahead = p.position().add(Util.forward(p).scale(MiniBlocks.squareStep(g.size, g.table)));
		if (!g.inside(ahead)) {
			return false;
		}
		int cell = g.cellAt(ahead.x, ahead.z);
		if (!g.cells[cell].isEmpty()) {
			return false;
		}
		place(g, cell, stack.split(1));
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
			sendGrid(p, null);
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
		// Jump into the result to claim it. It has to be a real jump: stepping off a flat item doesn't count.
		int jumps = jumpCount(p);
		if (jumps != d.lastJumpStat) {
			d.lastJumpStat = jumps;
			d.jumpedAt = now;
		}
		if (!g.result.isEmpty() && !p.onGround() && now - d.jumpedAt < 15) {
			Vec3 c0 = g.center();
			// With a block in the middle you can't get into it, so jumping right next to it counts.
			double radius = !g.table ? 0.25 : g.centreHeight() < 0.02 ? 0.09 : 0.13;
			double dx = p.getX() - c0.x;
			double dz = p.getZ() - c0.z;
			if (dx * dx + dz * dz < radius * radius) {
				claim(p, d, g);
			}
		}
	}

	private static int jumpCount(ServerPlayer p) {
		return p.getStats().getValue(Stats.CUSTOM, Stats.JUMP);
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
		double burstY = g.resultY();
		for (int i = 0; i < g.cells.length; i++) {
			g.cells[i] = ItemStack.EMPTY;
			if (g.displays[i] != null) {
				g.displays[i].discard();
				g.displays[i] = null;
			}
		}
		g.updateMatch();
		g.sync();
		Vec3 c = g.center();
		g.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, burstY, c.z, 30, 0.2, 0.2, 0.2, 0.3);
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
			animateResult(g);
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
					sendGrid(p, null);
					Util.actionBar(p, Component.translatable("perftweaks.tiny.table_broken").withStyle(ChatFormatting.RED));
				}
			}
			g.tiny.clear();
			g.dropEverything();
		}
	}

	/** Displays left over from a crash or restart: remove them. Their items were already dropped. */
	public static void onEntityLoad(Entity entity, ServerLevel level) {
		if (!spawningDisplay && entity.entityTags().contains(DISPLAY_TAG)) {
			for (Grid g : GRIDS.values()) {
				for (Entity e : g.displays) {
					if (e == entity) {
						return;
					}
				}
				if (g.resultDisplay == entity || g.resultLabel == entity) {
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
