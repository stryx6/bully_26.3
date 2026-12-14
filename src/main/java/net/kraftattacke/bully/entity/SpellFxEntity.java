package net.kraftattacke.bully.entity;

import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.util.GeckoLibUtil;
import net.kraftattacke.bully.Bully;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Client-only spell effect: a GeckoLib model (assets/bully/geckolib) that animates for a while and removes itself. Never saved, never spawned by the server. */
public class SpellFxEntity extends Entity implements GeoEntity {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell_fx"));
	public static final EntityType<SpellFxEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<SpellFxEntity>of(SpellFxEntity::new, MobCategory.MISC).sized(0.5F, 0.5F).noSave().noSummon().clientTrackingRange(1).build(KEY));

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	public String kind = "hole";
	public float radius = 4.0F;
	public int life = 40;
	/** Model rotation in degrees (yaw about Y, pitch about X), applied by the renderer. */
	public float yawDeg;
	public float pitchDeg;
	/** Ember Lance projectile: flies from where it was placed to flyTo over flyTicks. */
	public net.minecraft.world.phys.Vec3 flyTo;
	public int flyTicks = 5;
	private net.minecraft.world.phys.Vec3 flyFrom;
	private int age;

	public SpellFxEntity(EntityType<? extends SpellFxEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void register() {
		// touching TYPE registers it
	}

	/** Name of the .geo.json / .animation.json under geckolib/models|animations/effects. */
	public String modelName() {
		return "storm_ring".equals(kind) ? "storm" : kind;
	}

	/** Name of the texture atlas textures/effect/atlas_*.png. */
	public String atlasName() {
		return kind.startsWith("shadow") ? "shadow" : kind.startsWith("bolt") ? "bolt" : "vines".equals(kind) ? "bloom" : "storm_ring".equals(kind) ? "storm" : "ember_spear".equals(kind) ? "ember" : kind;
	}

	/** Ticks of the closing animation at the end of the lifetime (0 = the model animates by itself). */
	public int endTicks() {
		return switch (kind) {
			case "hole" -> 18;
			case "storm_ring" -> 14;
			case "frost" -> 12;
			case "bloom" -> 12;
			case "vines" -> 10;
			default -> 0;
		};
	}

	/** Looping models repeat their idle animation; the others play it once. */
	public boolean loops() {
		return endTicks() > 0 || "ember_spear".equals(kind);
	}

	/** Turns the model to look along the direction from its position to target. */
	public void aimAt(net.minecraft.world.phys.Vec3 target) {
		net.minecraft.world.phys.Vec3 d = target.subtract(position());
		yawDeg = (float) Math.toDegrees(Math.atan2(d.x, d.z));
		pitchDeg = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
	}

	public int age() {
		return age;
	}

	@Override
	public void tick() {
		super.tick();
		if (flyTo != null) {
			if (flyFrom == null) {
				flyFrom = position();
			}
			net.minecraft.world.phys.Vec3 p = flyFrom.lerp(flyTo, Math.min(1.0, (age + 1) / (double) flyTicks));
			setPos(p.x, p.y, p.z);
		}
		if (++age > life) {
			discard();
		}
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		// the effect itself loops or plays once; opening and closing scale is a second controller on separate wrapper bones
		controllers.add(new AnimationController<SpellFxEntity>("main", 0, state -> state.setAndContinue(
				state.animatable().loops() ? RawAnimation.begin().thenLoop("idle") : RawAnimation.begin().thenPlayAndHold("idle"))));
		controllers.add(new AnimationController<SpellFxEntity>("life", 0, state -> {
			SpellFxEntity fx = state.animatable();
			if (fx.endTicks() == 0) {
				return PlayState.STOP;
			}
			if (fx.age() >= fx.life - fx.endTicks()) {
				return state.setAndContinue(RawAnimation.begin().thenPlayAndHold("end"));
			}
			return state.setAndContinue(RawAnimation.begin().thenPlay("spawn").thenLoop("hold"));
		}));
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}
}
