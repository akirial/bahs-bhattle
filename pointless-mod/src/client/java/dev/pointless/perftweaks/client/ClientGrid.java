package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.MiniBlocks;
import dev.pointless.perftweaks.Net;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * The tiny crafting grid the local player is standing on. Its mini blocks are solid for you, you can aim at them,
 * and left-click breaks them.
 */
public final class ClientGrid {
	private static Net.TinyGrid grid = Net.TinyGrid.NONE;
	/** Solid boxes of each square, in world coordinates. */
	private static List<List<AABB>> cellBoxes = List.of();
	private static List<VoxelShape> shapes = List.of();
	private static int breakCooldown;

	private ClientGrid() {
	}

	public static void accept(Net.TinyGrid g) {
		grid = g;
		List<List<AABB>> boxes = new ArrayList<>();
		List<VoxelShape> all = new ArrayList<>();
		for (int i = 0; i < g.cells().length; i++) {
			List<AABB> b = MiniBlocks.gridBoxes(g.cells()[i], i, g.size(), g.table(), g.pos().getX(), g.top(), g.pos().getZ());
			boxes.add(b);
			for (AABB box : b) {
				all.add(Shapes.create(box));
			}
		}
		cellBoxes = boxes;
		shapes = all;
	}

	public static void reset() {
		accept(Net.TinyGrid.NONE);
		breakCooldown = 0;
	}

	public static void tick() {
		if (breakCooldown > 0) {
			breakCooldown--;
		}
	}

	private static boolean appliesTo(Entity e) {
		return grid.size() > 0 && e != null && e == Minecraft.getInstance().player && ((LocalPlayer) e).getScale() < 0.5f;
	}

	/** Adds the mini blocks to what the local tiny player bumps into. */
	public static List<VoxelShape> addCollisions(Entity e, List<VoxelShape> original) {
		if (!appliesTo(e) || shapes.isEmpty()) {
			return original;
		}
		List<VoxelShape> out = new ArrayList<>(original.size() + shapes.size());
		out.addAll(original);
		out.addAll(shapes);
		return out;
	}

	/** The nearest mini block along a line, as a hit on the crafting table (so clicking it talks to the table). */
	private static BlockHitResult raycast(Vec3 from, Vec3 to) {
		BlockPos pos = grid.pos();
		List<AABB> local = new ArrayList<>();
		for (List<AABB> cell : cellBoxes) {
			for (AABB b : cell) {
				local.add(b.move(-pos.getX(), -pos.getY(), -pos.getZ()));
			}
		}
		return local.isEmpty() ? null : AABB.clip(local, from, to, pos);
	}

	/** Lets the crosshair land on mini blocks, which the game would otherwise look straight through. */
	public static HitResult pick(HitResult original, float partialTicks) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (!appliesTo(p) || mc.getCameraEntity() != p) {
			return original;
		}
		Vec3 eye = p.getEyePosition(partialTicks);
		Vec3 end = eye.add(p.getViewVector(partialTicks).scale(p.blockInteractionRange()));
		BlockHitResult mini = raycast(eye, end);
		if (mini == null) {
			return original;
		}
		if (original != null && original.getType() != HitResult.Type.MISS
				&& original.getLocation().distanceToSqr(eye) <= mini.getLocation().distanceToSqr(eye)) {
			return original;
		}
		return mini;
	}

	/** Which square a hit on the table is in, or -1. */
	private static int cellOf(HitResult hit) {
		if (!(hit instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK || !b.getBlockPos().equals(grid.pos())) {
			return -1;
		}
		Vec3 at = b.getLocation();
		if (at.y < grid.top() - 1.0E-3) {
			return -1;
		}
		Direction face = b.getDirection();
		int size = grid.size();
		int cx = MiniBlocks.nearestSquare(at.x - face.getStepX() * 1.0E-3 - grid.pos().getX(), size, grid.table());
		int cz = MiniBlocks.nearestSquare(at.z - face.getStepZ() * 1.0E-3 - grid.pos().getZ(), size, grid.table());
		return cz * size + cx;
	}

	/** Outline the mini block (or the empty square) you are aiming at, instead of the whole giant table. */
	public static VoxelShape outline(BlockPos pos, VoxelShape original) {
		Minecraft mc = Minecraft.getInstance();
		if (!appliesTo(mc.player) || !pos.equals(grid.pos())) {
			return original;
		}
		int cell = cellOf(mc.hitResult);
		if (cell < 0) {
			return original;
		}
		VoxelShape shape = Shapes.empty();
		for (AABB b : cellBoxes.get(cell)) {
			shape = Shapes.or(shape, Shapes.create(b.move(-pos.getX(), -pos.getY(), -pos.getZ())));
		}
		if (shape.isEmpty()) {
			double c = MiniBlocks.squareSize(grid.size(), grid.table());
			double x0 = MiniBlocks.squareMin(cell % grid.size(), grid.size(), grid.table());
			double z0 = MiniBlocks.squareMin(cell / grid.size(), grid.size(), grid.table());
			double y = grid.top() - pos.getY();
			shape = Shapes.create(x0, y, z0, x0 + c, y + 0.002, z0 + c);
		}
		return shape;
	}

	/** Left-click while tiny on your grid: break the thing in that square instead of digging into the table. */
	public static InteractionResult attack(Player player, BlockPos pos, InteractionHand hand) {
		Minecraft mc = Minecraft.getInstance();
		if (!appliesTo(player) || !pos.equals(grid.pos())) {
			return InteractionResult.PASS;
		}
		int cell = cellOf(mc.hitResult);
		if (breakCooldown <= 0 && cell >= 0 && grid.cells()[cell] != 0) {
			ClientPlayNetworking.send(new Net.MiniBreak(cell));
			breakCooldown = 5;
		}
		return InteractionResult.FAIL;
	}
}
