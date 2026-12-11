package dev.pointless.perftweaks.client;

import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.ShoeType;

import java.util.HashMap;
import java.util.Map;

/** What every visible player looks like right now (breathing, laces, shoes), keyed by entity id. */
public final class ClientVisuals {
	public static final class Look {
		public int flags;
		public float lung = 1f;
		public int shoe = -1;
		public long breathNanos = Long.MIN_VALUE / 2;
		/** How big the last breath was (see BreathShape). */
		public float breathSize = 1f;
		public long snapNanos = Long.MIN_VALUE / 2;

		public boolean has(int flag) {
			return (flags & flag) != 0;
		}

		/** Seconds since the last breath. */
		public float sinceBreath() {
			return (System.nanoTime() - breathNanos) / 1_000_000_000f;
		}

		public float sinceSnap() {
			return (System.nanoTime() - snapNanos) / 1_000_000_000f;
		}
	}

	private static final Map<Integer, Look> LOOKS = new HashMap<>();

	/** While the shoe menu is open, the preview of yourself wears the hovered pair. */
	public static int previewEntity = -1;
	public static int previewShoe = -1;

	private ClientVisuals() {
	}

	public static void accept(Net.Visual v) {
		Look look = LOOKS.computeIfAbsent(v.entityId(), id -> new Look());
		look.flags = v.flags();
		look.lung = v.lung();
		look.shoe = v.shoe();
		if (v.event() == Net.Visual.EVENT_BREATH) {
			look.breathNanos = System.nanoTime();
			look.breathSize = v.size() > 0f ? v.size() : 1f;
		} else if (v.event() == Net.Visual.EVENT_SNAP) {
			look.snapNanos = System.nanoTime();
		}
	}

	public static Look get(int entityId) {
		if (ClientState.stage() < 1) {
			return null;
		}
		return LOOKS.get(entityId);
	}

	/** The pair an entity is wearing, or null for none. */
	public static ShoeType shoe(int entityId) {
		if (ClientState.stage() < 1) {
			return null;
		}
		if (entityId == previewEntity && previewShoe >= 0) {
			return ShoeType.byOrdinal(previewShoe);
		}
		Look look = LOOKS.get(entityId);
		return look == null ? null : ShoeType.byOrdinal(look.shoe);
	}

	public static void clear() {
		LOOKS.clear();
		previewEntity = -1;
		previewShoe = -1;
	}
}
