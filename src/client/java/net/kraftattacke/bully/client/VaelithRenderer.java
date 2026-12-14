package net.kraftattacke.bully.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.client.attack.SeraphFx;
import net.kraftattacke.bully.client.attack.SeraphMeleeFx;
import net.kraftattacke.bully.client.vfx.BossBowFx;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bullyanim.AnimBlender;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Fallen Seraph with vanilla models (Cataclysm style): one VaelithModel and texture per boss phase. The GeckoLib version is VaelithGeoRenderer. */
public class VaelithRenderer extends MobRenderer<VaelithEntity, VaelithRenderState, VaelithModel> {
	private static final Identifier[] TEXTURES = {texture(1), texture(2), texture(3)};
	private static final Identifier[] GLOW = {glow(1), glow(2), glow(3)};

	private static final int FULL_BRIGHT = 0xF000F0;

	private final VaelithModel[] models;

	public VaelithRenderer(EntityRendererProvider.Context context) {
		this(context, new VaelithModel[] {
			new VaelithModel(context.bakeLayer(VaelithModel.LAYERS[0]), 1),
			new VaelithModel(context.bakeLayer(VaelithModel.LAYERS[1]), 2),
			new VaelithModel(context.bakeLayer(VaelithModel.LAYERS[2]), 3)});
	}

	private VaelithRenderer(EntityRendererProvider.Context context, VaelithModel[] models) {
		super(context, models[0], 1.0F);
		this.models = models;
		addLayer(new GlowLayer(this));
	}

	private static Identifier texture(int phase) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/vaelith_phase_" + phase + ".png");
	}

	private static Identifier glow(int phase) {
		return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/vaelith_phase_" + phase + "_glow.png");
	}

	/** Halo, eyes, chest gem, scythe edge, gem and cracks: the same model drawn again from the glow sheet at full brightness, with a slow pulse. */
	private static final class GlowLayer extends RenderLayer<VaelithRenderState, VaelithModel> {
		GlowLayer(RenderLayerParent<VaelithRenderState, VaelithModel> parent) {
			super(parent);
		}

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector collector, int light, VaelithRenderState state, float yRot, float xRot) {
			int level = (int) (255 * (0.82F + 0.18F * Mth.sin(state.ageInTicks * 0.1F)));
			int color = 0xFF000000 | level << 16 | level << 8 | level;
			collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.eyes(GLOW[state.phase - 1]), FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
					color, null, state.outlineColor);
		}
	}

	@Override
	public VaelithRenderState createRenderState() {
		return new VaelithRenderState();
	}

	@Override
	public void extractRenderState(VaelithEntity entity, VaelithRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.phase = Math.max(1, Math.min(3, entity.syncedPhase()));
		state.holdsScythe = entity.holdsScythe();
		state.entityId = entity.getId();
		state.sealed = SealedCrystal.holdsBoss(entity);
		state.hideWeapons = state.sealed;
		state.crystalTime = entity.level().getGameTime() + partialTick;
		state.stance = state.phase < 2 || state.sealed || entity.isDeadOrDying() ? 0 : entity.isGoldStance() ? 1 : 2;
		state.dying = entity.isDeadOrDying();
		var aimTarget = entity.level().getEntity(entity.aimTargetId());
		state.aimAt = aimTarget == null ? null : aimTarget.getPosition(partialTick).add(0.0, 1.0, 0.0);
		trackMotion(entity, state);
		for (String clip : VaelithModel.ANIMATIONS.keySet()) { // only clips the model can play
			// still in the crystal: only the curled-up "sealed" pose, as on the altar
			net.minecraft.world.entity.AnimationState source = state.sealed ? ("sealed".equals(clip) ? SealedCrystal.LOOP : null) : entity.animation(clip);
			if (source != null) {
				state.animations.computeIfAbsent(clip, k -> new net.minecraft.world.entity.AnimationState()).copyFrom(source);
			} else {
				state.animations.remove(clip);
			}
		}
		fadeClips(entity.getId(), state);
		springs(entity.getId(), state);
	}

	/** entityId -> springs of cloth, wings and halo, stepped here once per frame. */
	private final java.util.Map<Integer, VaelithSecondary> secondaries = new java.util.HashMap<>();

	private void springs(int id, VaelithRenderState state) {
		if (secondaries.size() > 64) { // shortcut: dropped bosses are never removed one by one, clearing all just starts the springs calm
			secondaries.clear();
		}
		VaelithSecondary springs = secondaries.computeIfAbsent(id, k -> new VaelithSecondary());
		springs.update(state.ageInTicks, state.moveFwd, state.moveSide, state.bodyRot, state.phase);
		Object[] clip = SeraphMeleeFx.currentClip(state.animations, state.ageInTicks);
		if (clip != null) {
			String name = (String) clip[0];
			float tick = (Float) clip[1];
			if (name.equals(springs.clip) && SeraphMeleeFx.struck(name, springs.clipTick, tick)) {
				springs.kick(1.0F);
			}
			springs.clip = name;
			springs.clipTick = tick;
		} else {
			springs.clip = null;
		}
		state.secondary = springs;
	}

	/** entityId -> blender: keeps the clip that just ended playing under the new one while it fades in. */
	private final java.util.Map<Integer, AnimBlender> blenders = new java.util.HashMap<>();

	private void fadeClips(int id, VaelithRenderState state) {
		if (blenders.size() > 64) { // shortcut: dropped bosses are never removed one by one, clearing all just skips one fade
			blenders.clear();
		}
		AnimBlender blender = blenders.computeIfAbsent(id, k -> new AnimBlender());
		for (var entry : state.animations.entrySet()) {
			if (entry.getValue().isStarted()) {
				blender.play(entry.getKey(), entry.getValue(), VaelithFades.of(entry.getKey()), state.ageInTicks);
				break;
			}
		}
		state.blender = blender;
	}

	/** Flight speed (blocks per tick) that gives the full lean; the boss's movement speed attribute is 0.3. */
	private static final double FULL_LEAN_SPEED = 0.3;
	/** entityId -> {fwd, side, fwdSlow, lastAge}: smoothed per entity, frame-rate independent. */
	private final java.util.Map<Integer, float[]> motion = new java.util.HashMap<>();

	/** Movement relative to the body yaw, from the position change of the last tick (velocity is zero while the server carries the boss). */
	private void trackMotion(VaelithEntity entity, VaelithRenderState state) {
		double dx = entity.getX() - entity.xo, dz = entity.getZ() - entity.zo;
		if (dx * dx + dz * dz > 1.0) { // a teleport, not a flight
			dx = dz = 0;
		}
		double yaw = Math.toRadians(state.bodyRot), sin = Math.sin(yaw), cos = Math.cos(yaw);
		float fwd = (float) Mth.clamp((-dx * sin + dz * cos) / FULL_LEAN_SPEED, -1, 1);
		float side = (float) Mth.clamp((-dx * cos - dz * sin) / FULL_LEAN_SPEED, -1, 1);
		if (motion.size() > 64) { // shortcut: dropped bosses are never removed one by one, clearing all just restarts the smoothing
			motion.clear();
		}
		float[] m = motion.computeIfAbsent(entity.getId(), k -> new float[] {fwd, side, fwd, state.ageInTicks});
		float dt = Mth.clamp(state.ageInTicks - m[3], 0, 5);
		m[3] = state.ageInTicks;
		float k = 1 - (float) Math.exp(-dt * 0.25), slow = 1 - (float) Math.exp(-dt * 0.1);
		m[0] += (fwd - m[0]) * k;
		m[1] += (side - m[1]) * k;
		m[2] += (fwd - m[2]) * slow;
		state.moveFwd = m[0];
		state.moveSide = m[1];
		state.moveFwdSlow = m[2];
	}

	@Override
	public Identifier getTextureLocation(VaelithRenderState state) {
		return TEXTURES[state.phase - 1];
	}

	/** The boss has its own death animation: no vanilla tipping over. */
	@Override
	protected float getFlipDegrees() {
		return 0.0F;
	}

	@Override
	public void submit(VaelithRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
		model = models[state.phase - 1]; // the collector keeps this model with the state, so switching per entity is safe
		if (state.sealed) { // first spawn ticks: still in the static crystal (world-aligned, never turned with the body)
			poseStack.pushPose();
			super.submit(state, poseStack, collector, camera);
			poseStack.translate(0.0F, SealedCrystal.CENTER_ABOVE_FEET, 0.0F);
			SealedCrystal.submit(poseStack, collector, state.crystalTime);
			poseStack.popPose();
			return;
		}
		super.submit(state, poseStack, collector, camera);
		feedSlashFx(state);
		feedBowFx(state);
		if (state.stance != 0) {
			submitStanceAura(state, poseStack, collector);
		}
		Vec3 origin = new Vec3(state.x, state.y, state.z);
		SeraphMeleeFx.submit(state.entityId, state.ageInTicks, state.phase, poseStack, collector, origin,
				new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z)));
	}

	/** Stance from phase 2: a slowly turning ground ring under the boss, gold or black with a cold rim. Next to the model, never on it (no glow on the boss). */
	private static void submitStanceAura(VaelithRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		int color = state.stance == 1 ? 0xFFC24A : 0x121110, tint = SeraphFx.glowTint(color);
		float t = state.ageInTicks, pulse = 0.8F + 0.2F * net.minecraft.util.Mth.sin(t * 0.15F);
		pose.pushPose();
		pose.rotateDegrees(Axis.YP, t * (state.stance == 1 ? 1.5F : -1.5F));
		SeraphFx.draw(collector, pose, SeraphFx.body(SeraphFx.RING),
				(p, v) -> SeraphFx.ring(v, p, 0.03F, 1.9F, 2.25F, 32, 6, 0,
						SeraphFx.argb(0.85F, color), SeraphFx.argb(0.85F, color)));
		SeraphFx.draw(collector, pose, SeraphFx.glow(SeraphFx.BEAM),
				(p, v) -> {
					SeraphFx.ring(v, p, 0.04F, 2.15F, 2.4F, 32, 8, t * 0.05F,
							SeraphFx.argb(0.6F * pulse, tint), SeraphFx.argb(0, tint));
					SeraphFx.ring(v, p, 0.04F, 0.0F, 2.0F, 32, 1, 0,
							SeraphFx.argb(0, tint), SeraphFx.argb(0.18F * pulse, tint));
				});
		pose.popPose();
	}

	/** World positions of the weapon hand, the scythe and its tip for the slash trails (SeraphSlashFx), with the same transforms as LivingEntityRenderer.submit. */
	private void feedSlashFx(VaelithRenderState state) {
		model.setupAnim(state); // the real render runs setupAnim later; the pose must be current now
		PoseStack pose = new PoseStack();
		pose.translate(state.x, state.y, state.z);
		pose.scale(state.scale, state.scale, state.scale);
		pose.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
		pose.scale(-1.0F, -1.0F, 1.0F);
		pose.translate(0.0F, -1.501F, 0.0F);
		ModelPart last = null;
		for (String name : VaelithModelData.PATH_SCYTHE) {
			ModelPart part = model.part(name);
			part.translateAndRotate(pose);
			if (name.equals("right_hand")) {
				SeraphSlashFx.bone(state.entityId, "right_hand", point(pose, 0, 0, 0));
			}
			last = part;
		}
		if (last != null) {
			float[] tip = VaelithModelData.SCYTHE_TIP;
			Vec3 grip = point(pose, 0, 0, 0), tipPos = point(pose, tip[0] / 16.0F, tip[1] / 16.0F, tip[2] / 16.0F);
			SeraphSlashFx.bone(state.entityId, "scythe", grip);
			SeraphSlashFx.bone(state.entityId, "scythe_tip", tipPos);
			// client-timed scythe trail, strike crescents and finisher (SeraphMeleeFx): only while the scythe is drawn
			Object[] clip = state.holdsScythe && !state.hideWeapons ? SeraphMeleeFx.currentClip(state.animations, state.ageInTicks) : null;
			Vec3 chest = new Vec3(state.x, state.y + 0.62 * state.boundingBoxHeight, state.z);
			SeraphMeleeFx.track(state.entityId, state.ageInTicks, clip == null ? null : (String) clip[0], clip == null ? 0 : (Float) clip[1], tipPos, grip, chest);
		}
	}

	/** Draw, aim lines and release flashes of the bow attacks (BossBowFx), anchored at the bow string. */
	private void feedBowFx(VaelithRenderState state) {
		Object[] clip = state.holdsScythe || state.hideWeapons || state.dying ? null : BossBowFx.currentClip(state.animations, state.ageInTicks);
		if (clip == null) {
			return;
		}
		PoseStack pose = new PoseStack(); // same transforms as feedSlashFx, the pose is current from its setupAnim
		pose.translate(state.x, state.y, state.z);
		pose.scale(state.scale, state.scale, state.scale);
		pose.rotateDegrees(Axis.YP, 180.0F - state.bodyRot);
		pose.scale(-1.0F, -1.0F, 1.0F);
		pose.translate(0.0F, -1.501F, 0.0F);
		for (String name : VaelithModelData.PATH_BOW_STRING) {
			model.part(name).translateAndRotate(pose);
		}
		Vec3 shoulder = new Vec3(state.x, state.y + 2.4, state.z); // where the server starts the arrows
		Vec3 aim = state.aimAt == null ? Vec3.directionFromRotation(0.0F, state.bodyRot) : state.aimAt.subtract(shoulder).normalize();
		BossBowFx.boss((String) clip[0], (Float) clip[1], point(pose, 0, 0, 0), aim, state.phase == 3);
	}

	private static Vec3 point(PoseStack pose, float x, float y, float z) {
		Vector3f v = pose.last().pose().transformPosition(x, y, z, new Vector3f());
		return new Vec3(v.x(), v.y(), v.z());
	}
}
