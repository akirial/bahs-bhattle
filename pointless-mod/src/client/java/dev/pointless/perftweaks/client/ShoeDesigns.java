package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.ShoeType;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The 3D look of every pair: little coloured boxes and sticks around the bottom of each leg, plus criss-cross laces.
 * Coordinates are in leg space for the RIGHT foot, in pixels: the leg runs from y=0 at the hip down to y=12 at the
 * ground, x and z go from -2 to 2 across the leg, and the front is -z. The left foot is the mirror image.
 */
public final class ShoeDesigns {
	public record Box(int rgb, float x, float y, float z, float w, float h, float d) {
		Box mirrored() {
			return new Box(rgb, -(x + w), y, z, w, h, d);
		}
	}

	/** A straight piece from a to b with a w (across x) by t cross-section. Used for tongues and side stripes. */
	public record Stick(int rgb, Vector3f a, Vector3f b, float w, float t) {
		Stick mirrored() {
			return new Stick(rgb, new Vector3f(-a.x, a.y, a.z), new Vector3f(-b.x, b.y, b.z), w, t);
		}
	}

	/**
	 * Where the laces go: up the middle of the shoe from the bottom row (y0, z0), near the toe, to the top row
	 * (y1, z1), with eyelets halfWidth either side of the middle.
	 */
	public record Lacing(float y0, float z0, float y1, float z1, float halfWidth, int rows) {
	}

	public record Design(List<Box> boxes, List<Stick> sticks, Lacing lacing, int tongueRgb, int laceRgb, float strand) {
	}

	private static final Map<ShoeType, Design> DESIGNS = new EnumMap<>(ShoeType.class);

	private ShoeDesigns() {
	}

	public static Design get(ShoeType type) {
		return DESIGNS.get(type);
	}

	private static Vector3f v(float x, float y, float z) {
		return new Vector3f(x, y, z);
	}

	private static final class Builder {
		final List<Box> boxes = new ArrayList<>();
		final List<Stick> sticks = new ArrayList<>();
		Lacing lacing;
		int tongue;

		Builder box(int rgb, float x, float y, float z, float w, float h, float d) {
			boxes.add(new Box(rgb, x, y, z, w, h, d));
			return this;
		}

		/** The same box on the outer and inner side of the shoe. */
		Builder sides(int rgb, float x, float y, float z, float w, float h, float d) {
			Box b = new Box(rgb, x, y, z, w, h, d);
			boxes.add(b);
			boxes.add(b.mirrored());
			return this;
		}

		/** A thin stripe on both sides of the shoe (x is the outer face), from (y1, z1) to (y2, z2). */
		Builder stripe(int rgb, float x, float y1, float z1, float y2, float z2, float thick) {
			Stick s = new Stick(rgb, v(x, y1, z1), v(x, y2, z2), 0.1f, thick);
			sticks.add(s);
			sticks.add(s.mirrored());
			return this;
		}

		/** A plain low-top: outsole, midsole, the back half, the front half and a rounded toe. */
		Builder low(int sole, int mid, int upper, float midTop) {
			box(sole, -2.6f, 11.45f, -4.35f, 5.2f, 0.55f, 7.1f);
			box(mid, -2.55f, midTop, -4.25f, 5.1f, 11.5f - midTop, 6.9f);
			box(upper, -2.45f, 8.9f, -1.95f, 4.9f, midTop - 8.9f, 4.55f);
			box(upper, -2.4f, 9.4f, -3.75f, 4.8f, midTop - 9.4f, 1.85f);
			box(upper, -2.25f, 9.85f, -4.15f, 4.5f, midTop - 9.85f, 0.45f);
			return this;
		}

		Builder lowLaces(int tongueRgb) {
			lacing = new Lacing(9.3f, -3.4f, 8.35f, -2.15f, 1.15f, 3);
			tongue = tongueRgb;
			return this;
		}

		/** A high-top: outsole, midsole, a tall ankle shaft and a toe box. */
		Builder high(int sole, int mid, int upper, int toe) {
			box(sole, -2.65f, 11.45f, -4.4f, 5.3f, 0.55f, 7.2f);
			box(mid, -2.6f, 10.7f, -4.3f, 5.2f, 0.8f, 7.0f);
			box(upper, -2.55f, 6.0f, -2.55f, 5.1f, 4.75f, 5.1f);
			box(toe, -2.4f, 9.5f, -4.2f, 4.8f, 1.25f, 1.7f);
			box(toe, -1.6f, 8.4f, -3.05f, 3.2f, 1.15f, 0.55f);
			return this;
		}

		Builder highLaces(int tongueRgb) {
			lacing = new Lacing(9.4f, -3.3f, 6.3f, -2.8f, 1.2f, 5);
			tongue = tongueRgb;
			return this;
		}

		Builder lacing(Lacing l, int tongueRgb) {
			lacing = l;
			tongue = tongueRgb;
			return this;
		}

		Design laces(int rgb, float strand) {
			return new Design(List.copyOf(boxes), List.copyOf(sticks), lacing, tongue, rgb, strand);
		}
	}

	static {
		// Plain white sneakers with navy laces. Nothing special.
		DESIGNS.put(ShoeType.CLEAN_KICKS, new Builder()
				.low(0xC9C9C0, 0xF0F0EA, 0xFAFAF6, 10.75f)
				.box(0xE2E2DC, -2.5f, 9.4f, 1.3f, 5.0f, 1.4f, 1.35f)
				.sides(0xA9B8C8, -2.52f, 9.8f, -1.4f, 0.1f, 0.5f, 2.6f)
				.lowLaces(0xEDEDE8)
				.laces(0x2B3A67, 10f));

		// Black canvas high-tops: white rubber toe cap, red and blue stripes round the sole, ankle patch.
		DESIGNS.put(ShoeType.CHUNK_TAYLORS, new Builder()
				.high(0xD4D4CA, 0xF2F2EA, 0x1E1E24, 0x1E1E24)
				.box(0xF2F2EA, -2.45f, 10.0f, -4.35f, 4.9f, 0.75f, 1.15f)
				.box(0xB83232, -2.62f, 10.9f, -4.32f, 5.24f, 0.13f, 7.04f)
				.box(0x2F45A8, -2.62f, 11.15f, -4.32f, 5.24f, 0.13f, 7.04f)
				.box(0xF2F2F2, 2.55f, 7.0f, -0.5f, 0.1f, 1.3f, 1.3f)
				.box(0xD9332F, 2.6f, 7.45f, -0.05f, 0.08f, 0.4f, 0.4f)
				.highLaces(0x1E1E24)
				.laces(0xF7F7F7, 12f));

		// Black skate shoes with a white wavy side stripe and a white sole.
		DESIGNS.put(ShoeType.VAMS, new Builder()
				.low(0x3A3A3A, 0xF4F4EE, 0x1C1C20, 10.6f)
				.box(0x111114, -2.62f, 11.0f, -4.32f, 5.24f, 0.12f, 7.04f)
				.stripe(0xF6F6F6, -2.5f, 10.35f, 2.2f, 9.4f, 0.6f, 0.38f)
				.stripe(0xF6F6F6, -2.5f, 9.4f, 0.6f, 10.2f, -0.9f, 0.38f)
				.stripe(0xF6F6F6, -2.5f, 10.2f, -0.9f, 9.6f, -2.2f, 0.38f)
				.lowLaces(0x1C1C20)
				.laces(0xF7F7F7, 10f));

		// Shiny brown oxford dress shoes with a heel, and thin dark laces.
		DESIGNS.put(ShoeType.BOARDROOM, new Builder()
				.box(0x2B1A0E, -2.5f, 11.4f, -4.4f, 5.0f, 0.6f, 5.2f)
				.box(0x24150B, -2.3f, 11.0f, 0.8f, 4.6f, 1.0f, 1.9f)
				.box(0x5A3218, -2.35f, 9.3f, -1.9f, 4.7f, 2.1f, 4.5f)
				.box(0x5A3218, -2.3f, 10.2f, -4.3f, 4.6f, 1.2f, 2.45f)
				.box(0x5A3218, -2.25f, 9.7f, -3.0f, 4.5f, 0.5f, 1.15f)
				.box(0x3F230F, -2.35f, 10.1f, -3.5f, 4.7f, 0.25f, 0.35f)
				.box(0xB07A4E, -0.9f, 10.12f, -4.1f, 1.0f, 0.1f, 0.9f)
				.lacing(new Lacing(9.65f, -3.05f, 9.0f, -2.0f, 0.95f, 3), 0x4A2812)
				.laces(0x140A04, 8f));

		// Box-fresh all white with a chunky sole and holes in the toe.
		DESIGNS.put(ShoeType.AIR_FARCE, new Builder()
				.low(0xE2E2E2, 0xFFFFFF, 0xFAFAFA, 10.35f)
				.box(0xEFEFEF, -2.5f, 9.3f, 1.3f, 5.0f, 1.1f, 1.35f)
				.sides(0xEDEDED, -2.55f, 9.2f, -1.5f, 0.12f, 1.0f, 2.4f)
				.box(0xD0D0D0, -1.3f, 9.36f, -3.55f, 0.3f, 0.05f, 0.3f)
				.box(0xD0D0D0, -0.15f, 9.36f, -3.55f, 0.3f, 0.05f, 0.3f)
				.box(0xD0D0D0, 1.0f, 9.36f, -3.55f, 0.3f, 0.05f, 0.3f)
				.box(0xC0C4C8, -0.45f, 9.1f, -3.75f, 0.9f, 0.45f, 0.12f)
				.lowLaces(0xD6D6D6)
				.laces(0xFFFFFF, 10f));

		// White shell toes with FOUR black stripes on each side. Totally real.
		DESIGNS.put(ShoeType.ABIDAS, new Builder()
				.low(0xBDBDB5, 0xF2F2EE, 0xF8F8F8, 10.7f)
				.box(0xEDEDE6, -2.45f, 9.5f, -4.35f, 4.9f, 1.25f, 1.55f)
				.box(0xC8C8C0, -2.47f, 9.75f, -4.37f, 4.94f, 0.08f, 1.0f)
				.box(0xC8C8C0, -2.47f, 10.05f, -4.37f, 4.94f, 0.08f, 1.0f)
				.box(0x151515, -1.0f, 8.6f, 2.45f, 2.0f, 1.9f, 0.35f)
				.stripe(0x151515, -2.52f, 10.65f, -1.0f, 9.0f, -1.7f, 0.34f)
				.stripe(0x151515, -2.52f, 10.65f, -0.2f, 9.0f, -0.9f, 0.34f)
				.stripe(0x151515, -2.52f, 10.65f, 0.6f, 9.0f, -0.1f, 0.34f)
				.stripe(0x151515, -2.52f, 10.65f, 1.4f, 9.0f, 0.7f, 0.34f)
				.lowLaces(0xDCDCDC)
				.laces(0xFFFFFF, 10f));

		// Grey suede dad shoes: chunky white sole, darker suede on the toe and heel.
		DESIGNS.put(ShoeType.NEW_VALANCE, new Builder()
				.low(0x8F949A, 0xEFEFEA, 0xAEB3B8, 10.3f)
				.box(0x868B91, -2.5f, 9.2f, -4.2f, 5.0f, 1.1f, 1.0f)
				.box(0x868B91, -2.5f, 9.0f, 1.0f, 5.0f, 1.3f, 1.65f)
				.sides(0x868B91, -2.52f, 9.1f, -1.6f, 0.1f, 1.2f, 0.9f)
				.sides(0xDADDE0, -2.53f, 9.4f, -0.4f, 0.08f, 0.55f, 1.2f)
				.lowLaces(0xA2A7AC)
				.laces(0x4E535A, 10f));

		// Wheat work boots: padded collar, chunky lug sole, loads of eyelets.
		DESIGNS.put(ShoeType.TIMBERLARDS, new Builder()
				.box(0x2E2018, -2.8f, 11.2f, -4.5f, 5.6f, 0.8f, 7.4f)
				.box(0x6E4C2E, -2.75f, 10.6f, -4.4f, 5.5f, 0.65f, 7.2f)
				.box(0xD9A441, -2.6f, 5.3f, -2.6f, 5.2f, 5.35f, 5.2f)
				.box(0xD9A441, -2.5f, 9.0f, -4.3f, 5.0f, 1.65f, 1.75f)
				.box(0xD9A441, -1.6f, 7.8f, -3.2f, 3.2f, 1.3f, 0.65f)
				.box(0x5A3A22, -2.8f, 4.7f, -2.8f, 5.6f, 0.9f, 5.6f)
				.box(0xC48E30, -2.62f, 8.9f, -2.62f, 5.24f, 0.12f, 5.24f)
				.lacing(new Lacing(9.0f, -3.45f, 5.7f, -2.9f, 1.3f, 6), 0xD9A441)
				.laces(0x5A3A22, 11f));

		// Silver runners with ripples down the sides, a see-through air bubble and a red heel.
		DESIGNS.put(ShoeType.HAIR_MAX, new Builder()
				.low(0x2A2A2A, 0xF2F2F2, 0xC9CED4, 10.7f)
				.sides(0x9FD4FF, -2.6f, 10.85f, -1.2f, 0.08f, 0.45f, 3.3f)
				.sides(0x9AA1A9, -2.5f, 9.35f, -1.8f, 0.08f, 0.12f, 4.2f)
				.sides(0x9AA1A9, -2.5f, 9.75f, -3.4f, 0.08f, 0.12f, 5.8f)
				.sides(0x9AA1A9, -2.5f, 10.2f, -3.9f, 0.08f, 0.12f, 6.3f)
				.box(0xD22B2B, -0.7f, 9.0f, 2.55f, 1.4f, 1.3f, 0.3f)
				.sides(0xD22B2B, -2.55f, 10.3f, 1.6f, 0.1f, 0.3f, 0.3f)
				.lowLaces(0xB5BAC0)
				.laces(0x6E747C, 10f));

		// Zebra knit socks on a chunky sole, with a red stripe down the side.
		DESIGNS.put(ShoeType.YEETYS, new Builder()
				.low(0xDCDCD4, 0xF5F5F0, 0xEDEDED, 10.55f)
				.box(0xE6E6E0, -2.62f, 10.95f, -4.32f, 5.24f, 0.1f, 7.04f)
				.box(0xEDEDED, -0.5f, 8.1f, 2.5f, 1.0f, 1.3f, 0.3f)
				.stripe(0x1A1A1A, -2.5f, 10.4f, 1.8f, 9.0f, 1.0f, 0.25f)
				.stripe(0x1A1A1A, -2.5f, 10.4f, 0.6f, 9.0f, -0.2f, 0.25f)
				.stripe(0x1A1A1A, -2.5f, 10.4f, -0.6f, 9.0f, -1.4f, 0.25f)
				.stripe(0x1A1A1A, -2.45f, 10.45f, -1.9f, 9.45f, -2.6f, 0.25f)
				.stripe(0x1A1A1A, -2.45f, 10.45f, -3.1f, 9.45f, -3.6f, 0.25f)
				.stripe(0xD03A3A, -2.55f, 9.8f, -1.4f, 9.8f, 1.6f, 0.22f)
				.lowLaces(0xCFCFCF)
				.laces(0xFFFFFF, 10f));

		// Enormous red clown shoes with yellow polka dots and giant yellow laces.
		DESIGNS.put(ShoeType.HONKERS, new Builder()
				.box(0xF5F5F5, -3.7f, 11.6f, -8.7f, 7.4f, 0.4f, 11.6f)
				.box(0xE52B2B, -3.6f, 8.6f, -8.5f, 7.2f, 3.0f, 6.5f)
				.box(0xE52B2B, -2.8f, 9.2f, -2.2f, 5.6f, 2.4f, 5.0f)
				.box(0xE52B2B, -1.8f, 8.1f, -3.4f, 3.6f, 0.5f, 1.5f)
				.box(0xFFD400, -2.4f, 8.52f, -7.6f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, 0.9f, 8.52f, -6.4f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, -1.2f, 8.52f, -5.4f, 1.0f, 0.1f, 1.0f)
				.box(0xFFD400, 1.6f, 9.2f, -1.2f, 1.0f, 0.1f, 1.0f)
				.sides(0xFFD400, -3.62f, 9.6f, -7.0f, 0.1f, 1.0f, 1.0f)
				.lacing(new Lacing(8.5f, -4.6f, 7.9f, -2.3f, 1.7f, 3), 0xC81E1E)
				.laces(0xFFD400, 14f));

		// The grails: white high-tops with red toe, heel, eyestays and collar, a black top and a red sole.
		DESIGNS.put(ShoeType.GEORDANS, new Builder()
				.high(0xC8102E, 0xF7F7F7, 0xF7F7F7, 0xF7F7F7)
				.box(0xC8102E, -2.48f, 9.45f, -4.28f, 4.96f, 1.3f, 1.15f)
				.box(0xC8102E, -2.62f, 7.6f, 1.25f, 5.24f, 3.15f, 1.4f)
				.box(0xC8102E, -2.6f, 6.0f, -2.6f, 5.2f, 1.25f, 5.2f)
				.box(0x151515, -2.65f, 5.6f, -2.65f, 5.3f, 0.5f, 5.3f)
				.box(0xC8102E, -2.0f, 6.3f, -2.68f, 0.55f, 3.2f, 0.12f)
				.box(0xC8102E, 1.45f, 6.3f, -2.68f, 0.55f, 3.2f, 0.12f)
				.sides(0x151515, -2.6f, 8.2f, -1.6f, 0.08f, 0.4f, 2.6f)
				.highLaces(0xC9C9C9)
				.laces(0xFFFFFF, 11f));
	}
}
