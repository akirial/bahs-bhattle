package dev.pointless.perftweaks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pointless.perftweaks.MobShoes;
import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.PerfTweaks;
import dev.pointless.perftweaks.ShoeType;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws shoes on players and on mobs: the shoe itself, criss-cross laces with a big bow, or, when they come undone,
 * two floppy laces that hang down and drag along the floor. On players it also draws the blue bubble head.
 */
public class ShoeLayer<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M> {
	public static final Identifier SHOE_TEXTURE = PerfTweaks.id("textures/entity/shoe.png");
	public static final Identifier BUBBLE_TEXTURE = PerfTweaks.id("textures/entity/bubble.png");

	/** How many pieces each loose lace is made of. */
	static final int ROPE = 8;
	static final float LACE = 0.5f;
	static final float ROPE_THICK = 0.7f;
	/** Leg-space distance from the hip down to the floor. */
	static final float GROUND = 11.75f;

	/** What one entity's feet look like this frame. */
	record Look(ShoeType type, boolean untied, boolean tying, float sinceSnap) {
		static Look of(LivingEntityRenderState state) {
			if (ClientState.stage() < 1) {
				return null;
			}
			if (state instanceof AvatarRenderState avatar) {
				ShoeType type = ClientVisuals.shoe(avatar.id);
				if (type == null) {
					return null;
				}
				boolean preview = avatar.id == ClientVisuals.previewEntity && ClientVisuals.previewShoe >= 0;
				ClientVisuals.Look look = ClientVisuals.get(avatar.id);
				boolean untied = !preview && look != null && look.has(Net.Visual.UNTIED);
				return new Look(type, untied, untied && look.has(Net.Visual.TYING), look == null ? 99f : look.sinceSnap());
			}
			int worn = ((ShoeRenderState) state).perftweaks$getShoes();
			if (worn < 0) {
				return null;
			}
			ShoeType type = ShoeType.byOrdinal(worn & MobShoes.TYPE_MASK);
			if (type == null) {
				return null;
			}
			return new Look(type, (worn & MobShoes.UNTIED) != 0 && ClientState.stage() >= 2, false, 99f);
		}
	}

	private record Part<S extends LivingEntityRenderState>(int argb, FeetModel<S> model) {
	}

	private record Kit<S extends LivingEntityRenderState>(List<Part<S>> parts, FeetModel<S> laces, int laceArgb) {
	}

	/** One set of shoe models per parent model (adults and babies have different ones), built when first needed. */
	private final Map<EntityModel<?>, Map<ShoeType, Kit<S>>> kits = new IdentityHashMap<>();
	private final Map<EntityModel<?>, HeadModel> bubbles = new IdentityHashMap<>();

	public ShoeLayer(RenderLayerParent<S, M> parent) {
		super(parent);
	}

	/** Players and any mob whose model has two normal legs. */
	public static boolean fits(EntityModel<?> model) {
		return model.root().hasChild("right_leg") && model.root().hasChild("left_leg");
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, S state, float yRot, float xRot) {
		if (state.isInvisible) {
			return;
		}
		M parent = getParentModel();
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
		Look look = Look.of(state);
		if (look != null) {
			Kit<S> kit = kits.computeIfAbsent(parent, m -> new EnumMap<>(ShoeType.class))
					.computeIfAbsent(look.type(), t -> build(parent, t));
			for (Part<S> p : kit.parts()) {
				out.submitModel(p.model(), state, pose, RenderTypes.entityCutout(SHOE_TEXTURE), light, overlay, p.argb(), null, state.outlineColor);
			}
			out.submitModel(kit.laces(), state, pose, RenderTypes.entityCutout(SHOE_TEXTURE), light, overlay, kit.laceArgb(), null, state.outlineColor);
		}
		if (state instanceof AvatarRenderState avatar && parent instanceof PlayerModel player) {
			ClientVisuals.Look v = ClientVisuals.get(avatar.id);
			if (v != null && v.has(Net.Visual.SUFFOCATING)) {
				HeadModel bubble = bubbles.computeIfAbsent(parent, m -> new HeadModel(bakeBubble(), player));
				float pulse = 0.5f + 0.5f * Mth.sin(state.ageInTicks * 0.5f);
				int alpha = (int) (110 + 60 * pulse);
				out.submitModel(bubble, avatar, pose, RenderTypes.entityTranslucent(BUBBLE_TEXTURE), light, overlay, (alpha << 24) | 0x5C8CFF, null,
						state.outlineColor);
			}
		}
	}

	private Kit<S> build(EntityModel<S> parent, ShoeType type) {
		ShoeDesigns.Design design = ShoeDesigns.get(type);
		Map<Integer, List<Object>> byColor = new LinkedHashMap<>();
		for (ShoeDesigns.Box b : design.boxes()) {
			byColor.computeIfAbsent(b.rgb(), c -> new ArrayList<>()).add(b);
		}
		for (ShoeDesigns.Stick s : design.sticks()) {
			byColor.computeIfAbsent(s.rgb(), c -> new ArrayList<>()).add(s);
		}
		LaceGeometry laces = design.lacing() == null ? null : new LaceGeometry(design);
		if (laces != null) {
			byColor.computeIfAbsent(design.tongueRgb(), c -> new ArrayList<>()).add(laces.tongue);
		}
		List<Part<S>> parts = new ArrayList<>();
		byColor.forEach((rgb, pieces) -> parts.add(new Part<>(0xFF000000 | rgb, new FeetModel<>(bakeFeet(pieces), parent, null))));
		FeetModel<S> laceModel = new FeetModel<>(laces == null ? bakeFeet(List.of()) : laces.bake(), parent, laces);
		return new Kit<>(parts, laceModel, 0xFF000000 | design.laceRgb());
	}

	// ---- Building the models ----

	private static ModelPart bakeFeet(List<Object> pieces) {
		CubeListBuilder rightBoxes = CubeListBuilder.create().texOffs(0, 0);
		CubeListBuilder leftBoxes = CubeListBuilder.create().texOffs(0, 0);
		for (Object piece : pieces) {
			if (piece instanceof ShoeDesigns.Box b) {
				rightBoxes.addBox(b.x(), b.y(), b.z(), b.w(), b.h(), b.d());
				ShoeDesigns.Box m = b.mirrored();
				leftBoxes.addBox(m.x(), m.y(), m.z(), m.w(), m.h(), m.d());
			}
		}
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition right = root.addOrReplaceChild("right", rightBoxes, PartPose.offset(-1.9f, 12f, 0f));
		PartDefinition left = root.addOrReplaceChild("left", leftBoxes, PartPose.offset(1.9f, 12f, 0f));
		int n = 0;
		for (Object piece : pieces) {
			if (piece instanceof ShoeDesigns.Stick s) {
				stick(right, "stick" + n, s.a(), s.b(), s.w(), s.t());
				ShoeDesigns.Stick m = s.mirrored();
				stick(left, "stick" + n, m.a(), m.b(), m.w(), m.t());
				n++;
			}
		}
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	/** A straight piece from a to b, w wide (across x) and t thick, as a rotated child part. */
	static void stick(PartDefinition parent, String name, Vector3f a, Vector3f b, float w, float t) {
		Vector3f dir = new Vector3f(b).sub(a);
		float len = dir.length();
		if (len < 1e-4f) {
			dir.set(0, 1, 0);
		} else {
			dir.div(len);
		}
		float xRot = (float) Math.asin(Math.clamp(dir.z, -1f, 1f));
		float zRot = (float) Math.atan2(-dir.x, dir.y);
		parent.addOrReplaceChild(name, CubeListBuilder.create().texOffs(0, 0).addBox(-w / 2f, 0f, -t / 2f, w, Math.max(len, 0.01f), t),
				PartPose.offsetAndRotation(a.x, a.y, a.z, xRot, 0f, zRot));
	}

	/** Copies where a part is, how it is turned and how big it is (husks, for one, are scaled up). */
	static void follow(ModelPart part, ModelPart target) {
		part.loadPose(target.storePose());
		part.xScale = target.xScale;
		part.yScale = target.yScale;
		part.zScale = target.zScale;
	}

	/** Points a part's +y axis along dir, starting at p. */
	static void aim(ModelPart part, Vector3f p, Vector3f dir) {
		part.x = p.x;
		part.y = p.y;
		part.z = p.z;
		part.xRot = (float) Math.asin(Math.clamp(dir.z, -1f, 1f));
		part.yRot = 0f;
		part.zRot = (float) Math.atan2(-dir.x, dir.y);
	}

	private static ModelPart bakeBubble() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.8f, -8.8f, -4.8f, 9.6f, 9.6f, 9.6f),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	/**
	 * Where every bit of lace goes for one design: the criss-cross up the tongue, the bow, and the two loose ends that
	 * start at the top eyelets. Worked out for the right foot; the left one is mirrored.
	 */
	static final class LaceGeometry {
		final ShoeDesigns.Stick tongue;
		/** Pairs of points: one straight piece of lace each. */
		final List<Vector3f[]> lacing = new ArrayList<>();
		final List<Vector3f[]> bow = new ArrayList<>();
		final Vector3f topLeft;
		final Vector3f topRight;
		final float segment;

		LaceGeometry(ShoeDesigns.Design d) {
			ShoeDesigns.Lacing l = d.lacing();
			Vector3f start = new Vector3f(0f, l.y0(), l.z0());
			Vector3f end = new Vector3f(0f, l.y1(), l.z1());
			Vector3f up = new Vector3f(end).sub(start).normalize();
			// The outward normal of the tongue: the one pointing up and out the front.
			Vector3f out = new Vector3f(0f, -up.z, up.y);
			if (out.y + out.z > 0) {
				out.negate();
			}
			Vector3f x = new Vector3f(1f, 0f, 0f);
			float hw = l.halfWidth();

			// The tongue sits just under the laces and sticks out a little past them at both ends.
			Vector3f tongueTop = new Vector3f(end).fma(0.45f, up).fma(-0.25f, out);
			Vector3f tongueBottom = new Vector3f(start).fma(-0.5f, up).fma(-0.25f, out);
			tongue = new ShoeDesigns.Stick(d.tongueRgb(), tongueTop, tongueBottom, hw * 2f + 0.9f, 0.6f);

			List<Vector3f> left = new ArrayList<>();
			List<Vector3f> right = new ArrayList<>();
			for (int i = 0; i < l.rows(); i++) {
				float t = l.rows() == 1 ? 0f : i / (float) (l.rows() - 1);
				Vector3f c = new Vector3f(start).lerp(end, t).fma(0.25f, out);
				left.add(new Vector3f(c).fma(-hw, x));
				right.add(new Vector3f(c).fma(hw, x));
			}
			lacing.add(new Vector3f[]{left.get(0), right.get(0)});
			for (int i = 0; i + 1 < l.rows(); i++) {
				lacing.add(new Vector3f[]{left.get(i), right.get(i + 1)});
				lacing.add(new Vector3f[]{right.get(i), left.get(i + 1)});
			}
			topLeft = left.get(l.rows() - 1);
			topRight = right.get(l.rows() - 1);

			// A bow: a knot, two loops that flop out to the sides and two short tails, all lying close to the tongue.
			Vector3f knot = new Vector3f(end).fma(0.5f, out).fma(0.1f, up);
			bow.add(new Vector3f[]{new Vector3f(knot).fma(-0.3f, up), new Vector3f(knot).fma(0.3f, up)});
			for (int s = -1; s <= 1; s += 2) {
				Vector3f a = new Vector3f(knot).fma(s * 1.55f, x).fma(0.75f, up).fma(0.2f, out);
				Vector3f b = new Vector3f(knot).fma(s * 1.35f, x).fma(-0.45f, up).fma(0.35f, out);
				bow.add(new Vector3f[]{knot, a});
				bow.add(new Vector3f[]{a, b});
				bow.add(new Vector3f[]{b, knot});
				bow.add(new Vector3f[]{knot, new Vector3f(knot).fma(s * 0.55f, x).fma(-1.7f, up).fma(0.3f, out)});
			}
			segment = d.strand() / ROPE;
		}

		static Vector3f mirror(Vector3f v) {
			return new Vector3f(-v.x, v.y, v.z);
		}

		ModelPart bake() {
			MeshDefinition mesh = new MeshDefinition();
			PartDefinition root = mesh.getRoot();
			for (String side : new String[]{"right", "left"}) {
				boolean mirror = side.equals("left");
				PartDefinition foot = root.addOrReplaceChild(side, CubeListBuilder.create(), PartPose.offset(mirror ? 1.9f : -1.9f, 12f, 0f));
				int n = 0;
				for (Vector3f[] seg : lacing) {
					stick(foot, "lace" + n++, mirror ? mirror(seg[0]) : seg[0], mirror ? mirror(seg[1]) : seg[1], LACE, LACE);
				}
				PartDefinition bowPart = foot.addOrReplaceChild("bow", CubeListBuilder.create(), PartPose.ZERO);
				n = 0;
				for (Vector3f[] seg : bow) {
					float thick = n == 0 ? 0.75f : 0.42f;
					stick(bowPart, "b" + n++, mirror ? mirror(seg[0]) : seg[0], mirror ? mirror(seg[1]) : seg[1], thick, thick);
				}
				for (String strand : new String[]{"a", "b"}) {
					for (int j = 0; j < ROPE; j++) {
						foot.addOrReplaceChild("rope_" + strand + j, CubeListBuilder.create().texOffs(0, 0)
								.addBox(-ROPE_THICK / 2f, 0f, -ROPE_THICK / 2f, ROPE_THICK, segment + ROPE_THICK * 0.6f, ROPE_THICK), PartPose.ZERO);
					}
				}
			}
			return LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}
	}

	/** Two feet that follow the parent model's legs. With lace geometry, it is the laces, and it animates them. */
	static final class FeetModel<S extends LivingEntityRenderState> extends Model<S> {
		private final EntityModel<S> parent;
		private final ModelPart parentRight;
		private final ModelPart parentLeft;
		private final ModelPart right;
		private final ModelPart left;
		private final LaceGeometry laces;
		private final ModelPart[][][] ropes = new ModelPart[2][2][ROPE];
		private final ModelPart[] bows = new ModelPart[2];
		private final Vector3f down = new Vector3f();
		private final Vector3f back = new Vector3f();
		private final Vector3f p = new Vector3f();
		private final Vector3f q = new Vector3f();
		private final Vector3f dir = new Vector3f();

		FeetModel(ModelPart root, EntityModel<S> parent, LaceGeometry laces) {
			super(root, RenderTypes::entityCutout);
			this.parent = parent;
			this.parentRight = parent.root().getChild("right_leg");
			this.parentLeft = parent.root().getChild("left_leg");
			this.right = root.getChild("right");
			this.left = root.getChild("left");
			this.laces = laces;
			if (laces != null) {
				ModelPart[] feet = {right, left};
				for (int f = 0; f < 2; f++) {
					bows[f] = feet[f].getChild("bow");
					for (int s = 0; s < 2; s++) {
						for (int j = 0; j < ROPE; j++) {
							ropes[f][s][j] = feet[f].getChild("rope_" + (s == 0 ? "a" : "b") + j);
						}
					}
				}
			}
		}

		@Override
		public void setupAnim(S state) {
			super.setupAnim(state);
			parent.setupAnim(state);
			follow(root, parent.root());
			follow(right, parentRight);
			follow(left, parentLeft);
			if (laces != null) {
				Look look = Look.of(state);
				animate(state, look, right, 0, 0f);
				animate(state, look, left, 1, 1.7f);
			}
		}

		private void animate(S state, Look look, ModelPart foot, int f, float phase) {
			boolean untied = look != null && look.untied();
			bows[f].visible = !untied;
			for (ModelPart[] rope : ropes[f]) {
				for (ModelPart part : rope) {
					part.visible = untied;
				}
			}
			if (!untied) {
				return;
			}
			// Which way is down and which way is behind, as seen from inside the swinging leg.
			float theta = foot.xRot;
			down.set(0f, Mth.cos(theta), -Mth.sin(theta));
			back.set(0f, Mth.sin(theta), Mth.cos(theta));
			float speed = Math.min(1f, state.walkAnimationSpeed);
			float swing = Mth.cos(state.walkAnimationPos * 0.6662f + phase * 2f) * speed;
			float age = state.ageInTicks + phase * 9f;
			float snap = look.sinceSnap();
			float whip = snap >= 0f && snap < 1.2f ? (float) Math.exp(-3.5 * snap) * Mth.sin(snap * 32f) * 1.6f : 0f;
			Vector3f topLeft = f == 0 ? laces.topLeft : LaceGeometry.mirror(laces.topLeft);
			Vector3f topRight = f == 0 ? laces.topRight : LaceGeometry.mirror(laces.topRight);
			rope(ropes[f][0], topLeft, Math.signum(topLeft.x), speed, swing, age, whip, look.tying());
			rope(ropes[f][1], topRight, Math.signum(topRight.x), speed, swing, age + 3.1f, -whip, look.tying());
		}

		/** Lays one loose lace out from its eyelet: it hangs down, then drags along the floor behind the foot. */
		private void rope(ModelPart[] parts, Vector3f start, float side, float speed, float swing, float age, float whip, boolean tying) {
			float len = laces.segment;
			p.set(start);
			for (int j = 0; j < parts.length; j++) {
				float wiggle = Mth.sin(age * 0.33f + j * 0.85f) * 0.25f;
				float height = p.dot(down);
				if (tying && j < 4) {
					// Pulled up towards the hands.
					float fiddle = Mth.sin(age * 1.9f + j) * 0.4f;
					dir.set(side * (0.45f + fiddle), 0f, 0f).fma(-1f, down).fma(-0.5f, back);
				} else if (height < GROUND - 0.4f) {
					// Hanging: falls down, swings with the stride and splays out a little.
					dir.set(side * (0.3f + 0.12f * j) + whip * side, 0f, 0f).fma(1f, down).fma(-swing * 0.9f + wiggle, back);
				} else {
					// On the floor: trails behind when walking, flops out to the side when standing still.
					dir.set(side * (0.9f - speed * 0.45f + wiggle) + whip * side * 0.5f, 0f, 0f).fma(0.3f + speed * 1.7f + wiggle * 0.5f, back);
					dir.fma(-dir.dot(down), down);
				}
				if (dir.lengthSquared() < 1e-6f) {
					dir.set(down);
				}
				dir.normalize();
				q.set(p).fma(len, dir);
				float under = q.dot(down) - GROUND;
				if (under > 0f) {
					q.fma(-under, down);
					dir.set(q).sub(p);
					if (dir.lengthSquared() < 1e-6f) {
						dir.set(back);
					}
					dir.normalize();
					q.set(p).fma(len, dir);
				}
				aim(parts[j], p, dir);
				p.set(q);
			}
		}
	}

	/** Follows the head; used for the blue bubble when someone forgets to breathe. */
	static final class HeadModel extends Model<AvatarRenderState> {
		private final PlayerModel parent;
		private final ModelPart head;

		HeadModel(ModelPart root, PlayerModel parent) {
			super(root, RenderTypes::entityTranslucent);
			this.parent = parent;
			this.head = root.getChild("head");
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			parent.setupAnim(state);
			follow(root, parent.root());
			follow(head, parent.head);
			float wobble = 1f + 0.04f * Mth.sin(state.ageInTicks * 0.9f);
			head.xScale *= wobble;
			head.yScale *= 2f - wobble;
			head.zScale *= wobble;
		}
	}
}
