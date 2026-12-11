package dev.pointless.perftweaks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.pointless.perftweaks.Net;
import dev.pointless.perftweaks.PerfTweaks;
import dev.pointless.perftweaks.ShoeType;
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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Draws the shoes, the laces (tied bow or dangling strands) and the blue bubble head on every player. */
public class ShoeLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public static final Identifier SHOE_TEXTURE = PerfTweaks.id("textures/entity/shoe.png");
	public static final Identifier BUBBLE_TEXTURE = PerfTweaks.id("textures/entity/bubble.png");

	private record Part(int argb, FeetModel model) {
	}

	private record Set(List<Part> parts, FeetModel laces, int laceArgb) {
	}

	private final Map<ShoeType, Set> sets = new EnumMap<>(ShoeType.class);
	private final HeadModel bubble;

	public ShoeLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
		PlayerModel model = parent.getModel();
		for (ShoeType type : ShoeType.values()) {
			ShoeDesigns.Design design = ShoeDesigns.get(type);
			Map<Integer, List<ShoeDesigns.Box>> byColor = new LinkedHashMap<>();
			for (ShoeDesigns.Box b : design.boxes()) {
				byColor.computeIfAbsent(b.rgb(), c -> new ArrayList<>()).add(b);
			}
			List<Part> parts = new ArrayList<>();
			byColor.forEach((rgb, boxes) -> parts.add(new Part(0xFF000000 | rgb, new FeetModel(bakeFeet(boxes), model, null))));
			FeetModel laces = new FeetModel(bakeLaces(design), model, design);
			sets.put(type, new Set(parts, laces, 0xFF000000 | design.laceRgb()));
		}
		bubble = new HeadModel(bakeBubble(), model);
	}

	@Override
	public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState state, float yRot, float xRot) {
		if (state.isInvisible) {
			return;
		}
		int overlay = LivingEntityRenderer.getOverlayCoords(state, 0f);
		ShoeType type = ClientVisuals.shoe(state.id);
		if (type != null) {
			Set set = sets.get(type);
			for (Part p : set.parts) {
				out.submitModel(p.model, state, pose, RenderTypes.entityCutout(SHOE_TEXTURE), light, overlay, p.argb);
			}
			out.submitModel(set.laces, state, pose, RenderTypes.entityCutout(SHOE_TEXTURE), light, overlay, set.laceArgb);
		}
		ClientVisuals.Look look = ClientVisuals.get(state.id);
		if (look != null && look.has(Net.Visual.SUFFOCATING)) {
			float pulse = 0.5f + 0.5f * Mth.sin(state.ageInTicks * 0.5f);
			int alpha = (int) (110 + 60 * pulse);
			out.submitModel(bubble, state, pose, RenderTypes.entityTranslucent(BUBBLE_TEXTURE), light, overlay, (alpha << 24) | 0x5C8CFF);
		}
	}

	// ---- Model building ----

	private static ModelPart bakeFeet(List<ShoeDesigns.Box> boxes) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeListBuilder right = CubeListBuilder.create().texOffs(0, 0);
		CubeListBuilder left = CubeListBuilder.create().texOffs(0, 0);
		for (ShoeDesigns.Box b : boxes) {
			right.addBox(b.x(), b.y(), b.z(), b.w(), b.h(), b.d());
			ShoeDesigns.Box m = b.mirrored();
			left.addBox(m.x(), m.y(), m.z(), m.w(), m.h(), m.d());
		}
		root.addOrReplaceChild("right", right, PartPose.offset(-1.9f, 12f, 0f));
		root.addOrReplaceChild("left", left, PartPose.offset(1.9f, 12f, 0f));
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static ModelPart bakeLaces(ShoeDesigns.Design d) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		for (String side : new String[]{"right", "left"}) {
			PartDefinition foot = root.addOrReplaceChild(side, CubeListBuilder.create(),
					PartPose.offset(side.equals("right") ? -1.9f : 1.9f, 12f, 0f));
			// A tied bow: knot plus two loops and two short tails.
			foot.addOrReplaceChild("bow", CubeListBuilder.create().texOffs(0, 0)
							.addBox(-0.5f, -0.6f, -0.5f, 1.0f, 0.7f, 1.0f)
							.addBox(-2.0f, -1.0f, -0.25f, 1.5f, 0.9f, 0.5f)
							.addBox(0.5f, -1.0f, -0.25f, 1.5f, 0.9f, 0.5f)
							.addBox(-0.7f, 0.0f, -0.65f, 0.3f, 1.1f, 0.3f)
							.addBox(0.4f, 0.0f, -0.65f, 0.3f, 1.1f, 0.3f),
					PartPose.offset(0f, d.laceY(), d.laceZ()));
			// Untied: two long ends that drag along the ground.
			foot.addOrReplaceChild("strand_a", CubeListBuilder.create().texOffs(0, 0).addBox(-0.18f, 0f, -0.18f, 0.36f, d.strand(), 0.36f),
					PartPose.offset(-0.6f, d.laceY(), d.laceZ()));
			foot.addOrReplaceChild("strand_b", CubeListBuilder.create().texOffs(0, 0).addBox(-0.18f, 0f, -0.18f, 0.36f, d.strand(), 0.36f),
					PartPose.offset(0.6f, d.laceY(), d.laceZ()));
		}
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	private static ModelPart bakeBubble() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.8f, -8.8f, -4.8f, 9.6f, 9.6f, 9.6f),
				PartPose.ZERO);
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	/** Two feet that follow the player's legs. With a design, it is the laces and animates them. */
	static final class FeetModel extends Model<AvatarRenderState> {
		private final PlayerModel parent;
		private final ModelPart right;
		private final ModelPart left;
		private final ShoeDesigns.Design laces;

		FeetModel(ModelPart root, PlayerModel parent, ShoeDesigns.Design laces) {
			super(root, RenderTypes::entityCutout);
			this.parent = parent;
			this.right = root.getChild("right");
			this.left = root.getChild("left");
			this.laces = laces;
		}

		@Override
		public void setupAnim(AvatarRenderState state) {
			super.setupAnim(state);
			parent.setupAnim(state);
			root.loadPose(parent.root().storePose());
			right.loadPose(parent.rightLeg.storePose());
			left.loadPose(parent.leftLeg.storePose());
			if (laces != null) {
				animateLaces(state, right, 0f);
				animateLaces(state, left, 1.7f);
			}
		}

		private void animateLaces(AvatarRenderState state, ModelPart foot, float phase) {
			ClientVisuals.Look look = ClientVisuals.get(state.id);
			boolean preview = state.id == ClientVisuals.previewEntity && ClientVisuals.previewShoe >= 0;
			boolean untied = !preview && look != null && look.has(Net.Visual.UNTIED);
			boolean tying = untied && look.has(Net.Visual.TYING);
			ModelPart bow = foot.getChild("bow");
			ModelPart a = foot.getChild("strand_a");
			ModelPart b = foot.getChild("strand_b");
			bow.visible = !untied;
			a.visible = untied;
			b.visible = untied;
			if (!untied) {
				return;
			}
			float age = state.ageInTicks + phase * 10f;
			float swing = Mth.cos(state.walkAnimationPos * 0.6662f + phase) * state.walkAnimationSpeed;
			float flop = Mth.sin(age * 0.25f) * 0.12f;
			a.xRot = 0.5f + swing * 1.1f + flop;
			b.xRot = 0.25f - swing * 0.9f - flop;
			a.zRot = 0.55f + Mth.sin(age * 0.31f) * 0.15f;
			b.zRot = -0.55f - Mth.sin(age * 0.27f) * 0.15f;
			// Just snapped open: whip around.
			float snap = look.sinceSnap();
			if (snap >= 0f && snap < 1.2f) {
				float whip = (float) Math.exp(-3.5 * snap) * Mth.sin(snap * 32f) * 0.9f;
				a.zRot += whip;
				b.zRot -= whip;
				a.xRot -= whip * 0.6f;
			}
			if (tying) {
				float fiddle = Mth.sin(age * 1.9f);
				a.xRot = -1.2f + fiddle * 0.4f;
				b.xRot = -1.2f - fiddle * 0.4f;
				a.zRot = 0.9f;
				b.zRot = -0.9f;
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
			root.loadPose(parent.root().storePose());
			head.loadPose(parent.head.storePose());
			float wobble = 1f + 0.04f * Mth.sin(state.ageInTicks * 0.9f);
			head.xScale *= wobble;
			head.yScale *= 2f - wobble;
			head.zScale *= wobble;
		}
	}
}
