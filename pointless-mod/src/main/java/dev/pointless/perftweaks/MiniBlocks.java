package dev.pointless.perftweaks;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * What an item turns into when you put it on a tiny crafting square. Blocks become a solid mini block that fills
 * the square; everything else lies flat on it like a giant rug. Shared by the server and the client, so both agree on
 * where the walls are.
 */
public final class MiniBlocks {
	/** Gap left on each side of a mini block, as a fraction of its square. */
	public static final double INSET = 0.015;
	/** Code for a square with a flat item on it (block state ids are 0 for air and positive otherwise). */
	public static final int FLAT = -1;

	// The crafting table's top texture has a 3x3 grid of 2-pixel squares, 1-pixel lines between them, and a
	// 3-pixel frame around it. Mini blocks sit exactly in those squares.
	private static final double TABLE_SQUARE = 2 / 16.0;
	private static final double TABLE_FIRST = 4 / 16.0;
	private static final double TABLE_STEP = 3 / 16.0;

	/** Width of one square. */
	public static double squareSize(int size, boolean table) {
		return table ? TABLE_SQUARE : 1.0 / size * 0.8;
	}

	/** Where square k (along x or z) starts, from the edge of the block. */
	public static double squareMin(int k, int size, boolean table) {
		if (table) {
			return TABLE_FIRST + k * TABLE_STEP;
		}
		double slot = 1.0 / size;
		return k * slot + (slot - squareSize(size, false)) / 2;
	}

	public static double squareCentre(int k, int size, boolean table) {
		return squareMin(k, size, table) + squareSize(size, table) / 2;
	}

	/** Distance between neighbouring squares. */
	public static double squareStep(int size, boolean table) {
		return table ? TABLE_STEP : 1.0 / size;
	}

	/** The square nearest to a point (measured from the edge of the block), along one axis. */
	public static int nearestSquare(double local, int size, boolean table) {
		int best = 0;
		for (int k = 1; k < size; k++) {
			if (Math.abs(local - squareCentre(k, size, table)) < Math.abs(local - squareCentre(best, size, table))) {
				best = k;
			}
		}
		return best;
	}

	private MiniBlocks() {
	}

	/** The block a stack builds, or null if it lies flat. */
	public static BlockState blockFor(ItemStack stack) {
		if (stack.getItem() instanceof BlockItem item) {
			BlockState state = item.getBlock().defaultBlockState();
			if (!collision(state).isEmpty()) {
				return state;
			}
		}
		return null;
	}

	/** 0 for an empty square, FLAT for a flat item, otherwise the block state id. */
	public static int code(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}
		BlockState state = blockFor(stack);
		return state == null ? FLAT : Block.getId(state);
	}

	private static VoxelShape collision(BlockState state) {
		return state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
	}

	/** How thick a flat item is: the item model is one pixel deep. */
	public static double flatThickness(double cell) {
		return cell * (1 - 2 * INSET) / 16.0;
	}

	/** The solid boxes in one square (x0, z0 is its corner, cell its width), in world coordinates. */
	public static List<AABB> boxes(int code, double x0, double y0, double z0, double cell) {
		List<AABB> out = new ArrayList<>();
		if (code == 0) {
			return out;
		}
		double w = 1 - 2 * INSET;
		if (code == FLAT) {
			double m = cell * INSET;
			out.add(new AABB(x0 + m, y0, z0 + m, x0 + cell - m, y0 + flatThickness(cell), z0 + cell - m));
			return out;
		}
		BlockState state = Block.stateById(code);
		for (AABB b : collision(state).toAabbs()) {
			out.add(new AABB(
					x0 + cell * (INSET + b.minX * w), y0 + cell * b.minY, z0 + cell * (INSET + b.minZ * w),
					x0 + cell * (INSET + b.maxX * w), y0 + cell * b.maxY, z0 + cell * (INSET + b.maxZ * w)));
		}
		return out;
	}

	/** The solid boxes in square i of a grid whose block is at (bx, by, bz) and whose top is at y = top. */
	public static List<AABB> gridBoxes(int code, int i, int size, boolean table, double bx, double top, double bz) {
		return boxes(code, bx + squareMin(i % size, size, table), top, bz + squareMin(i / size, size, table), squareSize(size, table));
	}

	/** Height of the top of a square's contents above the table. */
	public static double height(int code, double cell) {
		double h = 0;
		for (AABB b : boxes(code, 0, 0, 0, cell)) {
			h = Math.max(h, b.maxY);
		}
		return h;
	}
}
