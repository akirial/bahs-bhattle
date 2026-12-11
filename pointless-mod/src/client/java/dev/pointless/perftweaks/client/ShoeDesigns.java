package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.ShoeType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The 3D look of every pair, built from little coloured boxes around the bottom of each leg.
 * Coordinates are in leg space for the RIGHT foot (pixels; the leg runs from y=0 at the hip to y=12 at the ground,
 * front is -z). The left foot is the mirror image.
 */
public final class ShoeDesigns {
	public record Box(int rgb, float x, float y, float z, float w, float h, float d) {
		Box mirrored() {
			return new Box(rgb, -(x + w), y, z, w, h, d);
		}
	}

	/** Where the laces sit and what colour they are; strand = how long the untied ends are. */
	public record Design(List<Box> boxes, int laceRgb, float laceY, float laceZ, float strand) {
	}

	private static final Map<ShoeType, Design> DESIGNS = new EnumMap<>(ShoeType.class);

	private ShoeDesigns() {
	}

	public static Design get(ShoeType type) {
		return DESIGNS.get(type);
	}

	private static final class Builder {
		final List<Box> boxes = new ArrayList<>();

		Builder box(int rgb, float x, float y, float z, float w, float h, float d) {
			boxes.add(new Box(rgb, x, y, z, w, h, d));
			return this;
		}

		/** The same box on both the inner and outer side of the shoe. */
		Builder sides(int rgb, float x, float y, float z, float w, float h, float d) {
			Box b = new Box(rgb, x, y, z, w, h, d);
			boxes.add(b);
			boxes.add(b.mirrored());
			return this;
		}

		Design laces(int rgb, float y, float z, float strand) {
			return new Design(List.copyOf(boxes), rgb, y, z, strand);
		}
	}

	static {
		// Clean white court sneaker with a red heel tab.
		DESIGNS.put(ShoeType.CLEAN_KICKS, new Builder()
				.box(0xE2E2DC, -2.6f, 11.1f, -4.2f, 5.2f, 0.9f, 7.0f)
				.box(0xF8F8F4, -2.45f, 9.0f, -1.9f, 4.9f, 2.1f, 4.6f)
				.box(0xF8F8F4, -2.4f, 10.1f, -4.0f, 4.8f, 1.0f, 2.15f)
				.sides(0x9DB3C8, -2.6f, 9.7f, -2.8f, 0.2f, 0.7f, 4.2f)
				.box(0xD63A3A, -0.9f, 8.4f, 2.55f, 1.8f, 1.8f, 0.4f)
				.laces(0xE9E9E9, 9.9f, -2.3f, 3.4f));

		// Neon running shoe with a big orange foam midsole.
		DESIGNS.put(ShoeType.ZOOMIES, new Builder()
				.box(0x202020, -2.6f, 11.5f, -4.3f, 5.2f, 0.5f, 7.1f)
				.box(0xFF7A1A, -2.55f, 10.8f, -4.2f, 5.1f, 0.7f, 6.9f)
				.box(0xC6FF3A, -2.4f, 8.8f, -1.8f, 4.8f, 2.0f, 4.5f)
				.box(0xC6FF3A, -2.35f, 9.8f, -4.1f, 4.7f, 1.0f, 2.35f)
				.box(0x202020, -2.5f, 9.2f, 2.3f, 5.0f, 1.6f, 0.5f)
				.sides(0xFFFFFF, -2.55f, 9.4f, -1.4f, 0.2f, 0.5f, 2.8f)
				.laces(0x1E1E1E, 9.8f, -2.2f, 3.4f));

		// Shiny brown oxford dress shoe with a heel.
		DESIGNS.put(ShoeType.BOARDROOM, new Builder()
				.box(0x2B1A0E, -2.5f, 11.4f, -4.4f, 5.0f, 0.6f, 5.2f)
				.box(0x24150B, -2.3f, 11.0f, 0.8f, 4.6f, 1.0f, 1.9f)
				.box(0x5A3218, -2.35f, 9.3f, -1.9f, 4.7f, 2.1f, 4.5f)
				.box(0x5A3218, -2.3f, 10.2f, -4.3f, 4.6f, 1.2f, 2.45f)
				.box(0x3F230F, -2.35f, 10.1f, -3.3f, 4.7f, 0.25f, 0.4f)
				.box(0xB07A4E, -0.9f, 10.12f, -4.1f, 1.0f, 0.1f, 0.9f)
				.laces(0x2A170B, 9.3f, -2.0f, 3.0f));

		// Tall tan work boots with a chunky sole.
		DESIGNS.put(ShoeType.WORK_BOOTS, new Builder()
				.box(0x3A2A1E, -2.7f, 11.2f, -4.0f, 5.4f, 0.8f, 6.8f)
				.box(0xC08A3E, -2.5f, 6.5f, -2.5f, 5.0f, 4.7f, 5.0f)
				.box(0xC08A3E, -2.45f, 9.6f, -3.9f, 4.9f, 1.6f, 1.45f)
				.box(0x6B4A2A, -2.65f, 6.2f, -2.65f, 5.3f, 0.8f, 5.3f)
				.box(0xA0702F, -2.5f, 10.3f, -4.05f, 5.0f, 0.95f, 0.5f)
				.sides(0x8A5E28, -2.6f, 10.2f, -1.5f, 0.15f, 0.25f, 3.5f)
				.laces(0x9A3A1E, 7.2f, -2.6f, 4.6f));

		// White socks pulled way up, with sandals. Velcro straps instead of laces.
		DESIGNS.put(ShoeType.SOCKS_AND_SANDALS, new Builder()
				.box(0xF4F4F4, -2.4f, 4.0f, -2.4f, 4.8f, 7.4f, 4.8f)
				.box(0xF4F4F4, -2.35f, 10.0f, -3.9f, 4.7f, 1.4f, 1.6f)
				.box(0xD83B3B, -2.5f, 4.4f, -2.5f, 5.0f, 0.5f, 5.0f)
				.box(0x3B64D8, -2.5f, 5.2f, -2.5f, 5.0f, 0.5f, 5.0f)
				.box(0x7A5230, -2.6f, 11.4f, -4.2f, 5.2f, 0.6f, 6.8f)
				.box(0x4A2F18, -2.55f, 10.0f, -3.3f, 5.1f, 0.6f, 0.8f)
				.box(0x4A2F18, -2.55f, 9.6f, -0.6f, 5.1f, 0.6f, 0.8f)
				.laces(0x4A2F18, 9.6f, -0.7f, 2.6f));

		// Burgundy loafers with a gold bit and tassels.
		DESIGNS.put(ShoeType.LOAFERS, new Builder()
				.box(0x1C1414, -2.45f, 11.5f, -4.3f, 4.9f, 0.5f, 6.9f)
				.box(0x6E1F2A, -2.35f, 10.2f, -1.8f, 4.7f, 1.3f, 4.4f)
				.box(0x6E1F2A, -2.3f, 10.5f, -4.2f, 4.6f, 1.0f, 2.45f)
				.box(0x4E141D, -1.6f, 10.4f, -3.6f, 3.2f, 0.2f, 1.8f)
				.box(0xD9A93A, -1.0f, 10.05f, -2.1f, 2.0f, 0.35f, 0.35f)
				.laces(0xD9A93A, 10.1f, -2.0f, 2.0f));

		// Chunky foam clogs with holes and a little charm.
		DESIGNS.put(ShoeType.FOAM_CLOGS, new Builder()
				.box(0xFF7F2A, -2.8f, 9.6f, -4.4f, 5.6f, 2.4f, 7.0f)
				.box(0xFF7F2A, -2.6f, 9.3f, -4.2f, 5.2f, 0.4f, 3.0f)
				.box(0xB4541A, -1.7f, 9.22f, -3.7f, 0.6f, 0.1f, 0.6f)
				.box(0xB4541A, -0.3f, 9.22f, -3.7f, 0.6f, 0.1f, 0.6f)
				.box(0xB4541A, 1.1f, 9.22f, -3.7f, 0.6f, 0.1f, 0.6f)
				.box(0xB4541A, -1.0f, 9.22f, -2.5f, 0.6f, 0.1f, 0.6f)
				.box(0xB4541A, 0.4f, 9.22f, -2.5f, 0.6f, 0.1f, 0.6f)
				.box(0x55D66B, 1.5f, 8.9f, -2.6f, 0.7f, 0.5f, 0.7f)
				.sides(0xE66A18, -2.95f, 9.4f, 0.6f, 0.3f, 0.8f, 1.8f)
				.box(0xE66A18, -2.95f, 9.4f, 2.4f, 5.9f, 0.8f, 0.3f)
				.laces(0xE66A18, 9.5f, 1.4f, 2.4f));

		// Fuzzy pink slippers with googly eyes.
		DESIGNS.put(ShoeType.FUZZY_SLIPPERS, new Builder()
				.box(0xF7A8C8, -2.9f, 9.4f, -4.4f, 5.8f, 2.6f, 7.1f)
				.box(0xFFFFFF, -3.0f, 9.1f, -1.0f, 6.0f, 0.7f, 3.8f)
				.box(0xFFFFFF, -2.0f, 8.6f, -4.1f, 1.3f, 1.3f, 0.6f)
				.box(0xFFFFFF, 0.7f, 8.6f, -4.1f, 1.3f, 1.3f, 0.6f)
				.box(0x111111, -1.6f, 9.1f, -4.25f, 0.6f, 0.6f, 0.2f)
				.box(0x111111, 1.0f, 9.0f, -4.25f, 0.6f, 0.6f, 0.2f)
				.box(0xE86A9A, -0.4f, 10.1f, -4.6f, 0.8f, 0.6f, 0.3f)
				.laces(0xE86A9A, 9.1f, -0.3f, 2.4f));

		// Black skate shoes with a fat white sole and flames down the sides.
		DESIGNS.put(ShoeType.FLAME_SKATERS, new Builder()
				.box(0xF2F2F2, -2.7f, 10.9f, -4.3f, 5.4f, 1.1f, 7.1f)
				.box(0x1E1E22, -2.5f, 8.6f, -1.9f, 5.0f, 2.3f, 4.7f)
				.box(0x1E1E22, -2.45f, 9.7f, -4.15f, 4.9f, 1.2f, 2.3f)
				.sides(0xFF7A00, -2.7f, 9.7f, -3.4f, 0.22f, 0.9f, 3.6f)
				.sides(0xFFD23A, -2.72f, 9.2f, -1.0f, 0.22f, 0.6f, 1.8f)
				.sides(0xFF3D00, -2.71f, 9.9f, 0.2f, 0.22f, 0.5f, 1.4f)
				.box(0xC8282A, -2.6f, 8.4f, -0.4f, 5.2f, 0.5f, 3.2f)
				.laces(0xFFFFFF, 9.6f, -2.3f, 3.4f));

		// Cowboy boots: pointy toe, stitched shaft, heel and a spur.
		DESIGNS.put(ShoeType.YEEHAWS, new Builder()
				.box(0xB5793A, -2.45f, 3.5f, -2.45f, 4.9f, 7.0f, 4.9f)
				.box(0x6B3E1A, -2.55f, 5.0f, -2.55f, 5.1f, 0.4f, 5.1f)
				.box(0x6B3E1A, -2.55f, 3.3f, -2.55f, 5.1f, 0.5f, 5.1f)
				.box(0xB5793A, -2.4f, 10.0f, -4.0f, 4.8f, 1.5f, 1.6f)
				.box(0xB5793A, -1.4f, 10.4f, -5.0f, 2.8f, 1.0f, 1.05f)
				.box(0x4A2C14, -2.45f, 11.5f, -5.0f, 4.9f, 0.5f, 6.2f)
				.box(0x4A2C14, -2.0f, 11.2f, 1.3f, 4.0f, 0.8f, 1.6f)
				.box(0xC9CED6, -0.3f, 10.6f, 2.5f, 0.6f, 0.5f, 1.4f)
				.box(0xE8ECF2, -0.6f, 10.3f, 3.8f, 1.2f, 1.2f, 0.3f)
				.laces(0x8C5A2B, 4.0f, -2.6f, 3.0f));

		// Enormous red clown shoes with yellow polka dots.
		DESIGNS.put(ShoeType.CLOWN_SHOES, new Builder()
				.box(0xF5F5F5, -3.7f, 11.6f, -8.7f, 7.4f, 0.4f, 11.6f)
				.box(0xE52B2B, -3.6f, 8.6f, -8.5f, 7.2f, 3.0f, 6.5f)
				.box(0xE52B2B, -2.8f, 9.2f, -2.2f, 5.6f, 2.4f, 5.0f)
				.box(0xFFD400, -2.4f, 8.52f, -7.6f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, 0.9f, 8.52f, -6.4f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, -1.2f, 8.52f, -4.6f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, 1.6f, 8.52f, -3.4f, 1.0f, 0.1f, 1.0f)
				.laces(0xFFD400, 9.2f, -2.4f, 4.0f));

		// High-top basketball shoes: royal blue and white with gold wings.
		DESIGNS.put(ShoeType.SKY_DUNKERS, new Builder()
				.box(0xF5F5F5, -2.8f, 10.9f, -4.4f, 5.6f, 1.1f, 7.2f)
				.box(0xFFB627, -2.85f, 11.1f, -1.0f, 5.7f, 0.4f, 3.0f)
				.box(0x2453D6, -2.55f, 6.6f, -2.55f, 5.1f, 4.4f, 5.1f)
				.box(0xF5F5F5, -2.5f, 9.6f, -4.25f, 5.0f, 1.35f, 1.75f)
				.box(0x2453D6, -2.55f, 10.3f, -4.35f, 5.1f, 0.6f, 1.0f)
				.box(0xF5F5F5, -2.7f, 7.4f, -2.7f, 5.4f, 0.8f, 5.4f)
				.sides(0xFFB627, -2.78f, 8.0f, -0.6f, 0.2f, 1.2f, 1.2f)
				.sides(0xFFB627, -2.76f, 8.4f, -1.8f, 0.2f, 0.4f, 3.4f)
				.box(0xFFB627, -0.8f, 6.0f, 2.5f, 1.6f, 1.6f, 0.4f)
				.laces(0xFFFFFF, 7.0f, -2.7f, 4.4f));
	}
}
