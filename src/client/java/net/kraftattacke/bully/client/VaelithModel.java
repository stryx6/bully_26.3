package net.kraftattacke.bully.client;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bullyanim.PoseBlend;
import net.minecraft.client.animation.AnimationDefinition;
import net.minecraft.client.animation.KeyframeAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.joml.Vector3fc;

/**
 * Fallen Seraph as a vanilla model (Cataclysm style): one ModelPart tree per boss phase, built by VaelithModelData (generated from the geo files).
 * Every bone of the geo file is a part with the same name and pivot, so keyframe animations target the bone names.
 */
public class VaelithModel extends EntityModel<VaelithRenderState> {
	public static final ModelLayerLocation[] LAYERS = {layer(1), layer(2), layer(3)};

	/**
	 * Animation name -> definition. setupAnim plays each one whose AnimationState (same name) is in VaelithRenderState.animations.
	 * Fill it once at client start, e.g. VaelithModel.ANIMATIONS.put("idle", VaelithAnimations.IDLE).
	 */
	public static final Map<String, AnimationDefinition> ANIMATIONS = new HashMap<>();

	private final Map<String, KeyframeAnimation> baked = new HashMap<>();
	private final ModelPart root;
	private final PoseBlend pose;
	private final Function<String, ModelPart> parts;
	private final ModelPart bow;
	private final ModelPart scythe;

	private static ModelLayerLocation layer(int phase) {
		return new ModelLayerLocation(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "vaelith_phase_" + phase), "main");
	}

	public static void registerLayers() {
		for (int i = 0; i < LAYERS.length; i++) {
			int phase = i + 1;
			ModelLayerRegistry.registerModelLayer(LAYERS[i], () -> VaelithModelData.create(phase));
		}
	}

	public VaelithModel(ModelPart root, int phase) {
		super(applyUvs(root, phase));
		this.root = root;
		this.pose = new PoseBlend(root);
		this.parts = root.createPartLookup();
		this.bow = part("bow");
		this.scythe = part("scythe");
	}

	/** Part by bone name (e.g. "right_hand", "left_wing_tip"). */
	public ModelPart part(String name) {
		ModelPart part = parts.apply(name);
		if (part == null) {
			throw new IllegalArgumentException("Fallen Seraph model has no part " + name);
		}
		return part;
	}

	@Override
	public void setupAnim(VaelithRenderState state) {
		super.setupAnim(state); // back to the rest pose
		bow.visible = !state.hideWeapons && !state.holdsScythe;
		scythe.visible = !state.hideWeapons && state.holdsScythe;
		if (state.blender != null) {
			state.blender.apply(pose, this::clip, state.ageInTicks);
		}
		if (!state.sealed && !state.dying && !state.animations.containsKey("sealed")) { // the crystal hugs the curled pose; death keeps its own clip
			motion(state);
		}
	}

	private KeyframeAnimation clip(String name) {
		AnimationDefinition definition = ANIMATIONS.get(name);
		return definition == null ? null : baked.computeIfAbsent(name, n -> definition.bake(root));
	}

	private static final float DEG = (float) (Math.PI / 180);

	/**
	 * Procedural layer on top of the clips (Cataclysm style): hover, lean into the flight direction, trailing legs with asymmetric knees and offset
	 * breathing of chest, head and arms. Full strength while only the idle clip runs, a third during attacks so the clip's own swing stays readable
	 * (faded with the clips, so it does not pop either).
	 */
	private void motion(VaelithRenderState state) {
		float attacking = state.blender == null ? 0 : state.blender.weight(name -> !name.startsWith("idle"), state.ageInTicks);
		float w = 1.0F - 0.65F * attacking, t = state.ageInTicks, fwd = state.moveFwd, side = state.moveSide, slow = state.moveFwdSlow;
		ModelPart body = part("body");
		body.y += (float) Math.sin(t * 0.09F) * 1.2F * w;
		body.xRot += fwd * 14 * DEG; // forward = +X tips the torso into the flight
		body.zRot -= side * 12 * DEG;
		part("chest").xRot += ((float) Math.sin(t * 0.09F - 0.7F) * 1.6F - fwd * 3) * DEG * w;
		ModelPart head = part("head");
		head.xRot += ((float) Math.sin(t * 0.09F - 1.3F) * 1.5F - fwd * 6) * DEG; // keeps the gaze level while the body tips
		head.yRot += (float) Math.sin(t * 0.045F) * 4 * DEG * w;
		head.zRot += side * 4 * DEG;
		for (int s = 0; s < 2; s++) {
			String n = s == 0 ? "left_" : "right_";
			float sign = s == 0 ? 1 : -1, phase = s * 0.8F;
			part(n + "arm").zRot += sign * ((float) Math.sin(t * 0.09F - 0.9F - phase) * 2.2F + Math.abs(fwd) * 4) * DEG * w;
			part(n + "forearm").xRot -= (float) Math.sin(t * 0.09F - 1.4F - phase) * 2.5F * DEG * w;
			// legs trail behind the flight (+X = back), the right one further; knees bend unevenly and swing after with the slow copy
			part(n + "leg").xRot += (slow * (s == 0 ? 10 : 16) + (float) Math.sin(t * 0.09F - 0.4F - phase) * 2) * DEG;
			part(n + "leg").zRot += side * 5 * DEG;
			part(n + "knee").xRot += ((s == 0 ? 5 : 13) + Math.abs(slow) * (s == 0 ? 8 : 14) + (float) Math.sin(t * 0.09F - 0.8F - phase) * 3) * DEG * Math.max(w, 0.6F);
		}
	}

	/** Vanilla cubes only know box UV: replace every polygon with the per-face UV of the geo file (same texture pixels as before). */
	private static ModelPart applyUvs(ModelPart root, int phase) {
		Map<String, String> uvs = VaelithModelData.uvs(phase);
		root.visit(new PoseStack(), (pose, path, index, cube) -> {
			String trimmed = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
			String name = trimmed.substring(trimmed.lastIndexOf('/') + 1);
			String data = uvs.get(name);
			if (data == null) {
				throw new IllegalStateException("No UVs for Fallen Seraph part " + path);
			}
			String[] t = data.split(" ");
			for (int i = 0; i < cube.polygons.length; i++) {
				ModelPart.Polygon polygon = cube.polygons[i];
				Direction direction = direction(polygon.normal());
				int at = index * 24 + FACE_ORDER.indexOf(direction.getSerializedName().charAt(0)) * 4;
				if ("x".equals(t[at])) {
					continue; // face not in the geo file: data says so, keep it
				}
				cube.polygons[i] = new ModelPart.Polygon(polygon.vertices().clone(), Float.parseFloat(t[at]), Float.parseFloat(t[at + 1]), Float.parseFloat(t[at + 2]),
					Float.parseFloat(t[at + 3]), VaelithModelData.TEXTURE_WIDTH, VaelithModelData.TEXTURE_HEIGHT, false, direction);
			}
		});
		// Sodium draws vanilla cubes from their box UV and never reads the polygons replaced above (in game: a plain white boss)
		for (ModelPart part : root.getAllParts()) {
			var access = (kraftattacke.bully.net.mixin.client.ModelPartCubesAccessor) (Object) part;
			access.bully$setCubes(access.bully$cubes().stream().map(c -> (ModelPart.Cube) new FaceUvCube(c)).toList());
		}
		return root;
	}

	/** Draws the source cube's own polygons with the vanilla vertex code; as a subclass it skips Sodium's injection into Cube.compile. */
	private static final class FaceUvCube extends ModelPart.Cube {
		private final ModelPart.Polygon[] faces;

		FaceUvCube(ModelPart.Cube source) {
			super(0, 0, source.minX, source.minY, source.minZ, source.maxX - source.minX, source.maxY - source.minY, source.maxZ - source.minZ,
				0, 0, 0, false, 1, 1, java.util.Set.of());
			this.faces = source.polygons;
		}

		@Override
		public void compile(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, int light, int overlay, int color) {
			org.joml.Matrix4f matrix = pose.pose();
			org.joml.Vector3f v = new org.joml.Vector3f();
			for (ModelPart.Polygon polygon : faces) {
				org.joml.Vector3f n = pose.transformNormal(polygon.normal(), v);
				float nx = n.x(), ny = n.y(), nz = n.z();
				for (ModelPart.Vertex vertex : polygon.vertices()) {
					matrix.transformPosition(vertex.worldX(), vertex.worldY(), vertex.worldZ(), v);
					buffer.addVertex(v.x(), v.y(), v.z(), color, vertex.u(), vertex.v(), overlay, light, nx, ny, nz);
				}
			}
		}
	}

	/** First letters of DOWN UP WEST NORTH EAST SOUTH: the face order of VaelithModelData.uvs. */
	private static final String FACE_ORDER = "duwnes";

	private static Direction direction(Vector3fc n) {
		if (Math.abs(n.x()) > 0.5F) {
			return n.x() > 0 ? Direction.EAST : Direction.WEST;
		}
		if (Math.abs(n.y()) > 0.5F) {
			return n.y() > 0 ? Direction.UP : Direction.DOWN;
		}
		return n.z() > 0 ? Direction.SOUTH : Direction.NORTH;
	}
}
