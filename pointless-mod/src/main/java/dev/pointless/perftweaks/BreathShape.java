package dev.pointless.perftweaks;

/**
 * How big one breath is and when it gets let out. Shared by the server (sounds, the puff of air) and the game
 * (the animation), so they line up.
 */
public final class BreathShape {
	/** Size of a mega breath. Normal breaths are 0.55 (topping up) to 1.5 (gasping from empty). */
	public static final float MEGA = 2.4f;

	private BreathShape() {
	}

	/** The emptier your lungs were, the bigger the gasp. */
	public static float size(float lungBefore, boolean suffocating) {
		float empty = suffocating ? 1f : 1f - Math.clamp(lungBefore, 0f, 1f);
		return 0.55f + 0.95f * empty;
	}

	public static boolean mega(float size) {
		return size >= MEGA - 0.01f;
	}

	/** Seconds spent sucking air in. */
	public static float inhaleSeconds(float size) {
		return 0.22f + 0.08f * Math.min(size, 1.5f) + (mega(size) ? 0.25f : 0f);
	}

	/** Seconds after pressing E when the air comes back out. */
	public static float exhaleAt(float size) {
		return inhaleSeconds(size) + (mega(size) ? 0.6f : 0.22f);
	}

	/** How long a mega breath spends spinning around letting the air out. */
	public static final float MEGA_DEFLATE_SECONDS = 1.5f;

	/** How far (radians) a deflating mega breath has spun u seconds after letting go: two fast turns, slowing down. */
	public static float megaSpin(float u) {
		float x = Math.clamp(u / MEGA_DEFLATE_SECONDS, 0f, 1f);
		return (float) (4 * Math.PI * (1 - (1 - x) * (1 - x)));
	}
}
