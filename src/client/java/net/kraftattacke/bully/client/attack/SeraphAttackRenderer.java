package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.entity.attack.*;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.joml.Vector3f;

/**
 * One renderer class for all Fallen Seraph attack entities: it copies the synced data into the state, a Painter per entity type draws it.
 * Always rendered (beams and rings reach far beyond the tiny hitbox), always full bright.
 */
public class SeraphAttackRenderer<T extends SeraphAttackEntity> extends EntityRenderer<T, SeraphAttackRenderer.State> {
	/** Draws one attack; the pose origin is the entity position, cam is the camera relative to it. */
	@FunctionalInterface
	public interface Painter {
		void paint(State s, PoseStack pose, SubmitNodeCollector collector, Vector3f cam);
	}

	public static class State extends EntityRenderState {
		public float radius, length;
		public int color, lifetime, a, b;
		public int entityId;
		/** Age in ticks with partial tick (tickCount + partialTick). */
		public float age;
		public float yaw, pitch;
		/** Ticks since the attack ended (tail(), shield A = 1, halo scale B = 0): its fade or shatter, -1 while active. */
		public float end = -1;
		/** Chain: the target's chest relative to the entity, null when the target is not loaded. */
		public Vector3f target;

		/** 1 while active, then 1 -> 0 over `ticks` of the tail (end). */
		public float tailFade(float ticks) {
			return end < 0 ? 1.0F : 1.0F - SeraphFx.smooth(end / ticks);
		}

		/** Unit vector of yaw / pitch (Entity.getLookAngle convention). */
		public Vector3f dir() {
			float y = yaw * Mth.DEG_TO_RAD, p = pitch * Mth.DEG_TO_RAD;
			return new Vector3f(-Mth.sin(y) * Mth.cos(p), -Mth.sin(p), Mth.cos(y) * Mth.cos(p));
		}
	}

	/** Client age at which each entity's shatter began (the server only flags it). */
	private static final java.util.Map<Entity, Float> END = new java.util.WeakHashMap<>();
	private final Painter painter;

	public SeraphAttackRenderer(EntityRendererProvider.Context context, Painter painter) {
		super(context);
		this.painter = painter;
	}

	public static void register() {
		reg(SeraphLaserEntity.TYPE, BossHaloFx::laser);
		reg(SeraphChainEntity.TYPE, BossHaloFx::chain);
		reg(SeraphHaloEntity.TYPE, BossHaloFx::halo);
		reg(SeraphFeatherEntity.TYPE, (s, pose, c, cam) -> { if (s.b == 1) BossFeatherFx.waveFeather(s); else ProjectilePainters.feather(s, pose, c, cam); });
		reg(SeraphRainFeatherEntity.TYPE, (s, pose, c, cam) -> BossFeatherFx.rainFeather(s));
		reg(SeraphFeatherShieldEntity.TYPE, (s, pose, c, cam) -> BossFeatherFx.featherShield(s));
		reg(SeraphHaloScaleEntity.TYPE, ProjectilePainters::haloScale);
		reg(SeraphBladeCircleEntity.TYPE, BossHaloFx::bladeCircle);
		reg(SeraphCageEntity.TYPE, BossHaloFx::cage);
		reg(SeraphLightBladeEntity.TYPE, BladePainters::lightBlade);
		reg(SeraphJudgmentEntity.TYPE, ZonePainters::judgment);
		reg(SeraphNovaEntity.TYPE, ZonePainters::nova);
		reg(SeraphShockwaveEntity.TYPE, ZonePainters::shockwave);
		reg(SeraphCollapseEntity.TYPE, ZonePainters::collapse);
		reg(net.kraftattacke.bully.entity.attack.SeraphPillarEntity.TYPE, PillarFx::paint);
		reg(net.kraftattacke.bully.entity.attack.SeraphClockEntity.TYPE, (s, pose, c, cam) -> net.kraftattacke.bully.client.vfx.BossUltimateFx.clock(s.x, s.y, s.z, s.age, s.a, s.b, s.end));
	}

	private static <E extends SeraphAttackEntity> void reg(EntityType<E> type, Painter painter) {
		EntityRendererRegistry.register(type, context -> new SeraphAttackRenderer<>(context, painter));
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T entity, State state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.radius = entity.radius();
		state.length = entity.length();
		state.color = entity.color();
		state.entityId = entity.getId();
		state.lifetime = entity.lifetime();
		state.a = entity.a();
		state.b = entity.b();
		state.age = entity.tickCount + partialTick;
		state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
		state.pitch = Mth.lerp(partialTick, entity.xRotO, entity.getXRot());
		state.lightCoords = SeraphFx.FULL_BRIGHT;
		boolean ended = entity.tail() || (entity instanceof SeraphFeatherShieldEntity ? entity.a() == 1 : entity instanceof SeraphHaloScaleEntity && entity.b() <= 0);
		state.end = ended ? state.age - END.computeIfAbsent(entity, e -> state.age) : -1;
		state.target = null;
		if (entity instanceof SeraphChainEntity) {
			Entity target = entity.level().getEntity(entity.a());
			if (target != null) {
				state.target = new Vector3f((float) (Mth.lerp(partialTick, target.xo, target.getX()) - state.x),
						(float) (Mth.lerp(partialTick, target.yo, target.getY()) + target.getBbHeight() * 0.55 - state.y),
						(float) (Mth.lerp(partialTick, target.zo, target.getZ()) - state.z));
			}
		}
	}

	@Override
	public boolean shouldRender(T entity, Frustum frustum, double x, double y, double z, float partialTick) {
		return true;
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		Vector3f cam = new Vector3f((float) (camera.pos.x - state.x), (float) (camera.pos.y - state.y), (float) (camera.pos.z - state.z));
		painter.paint(state, pose, collector, cam);
	}
}
