package net.kraftattacke.bully.entity;

import java.util.HashSet;
import java.util.Set;
import net.kraftattacke.bully.Bully;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Arrow of the Seraph Bow: pierces 3 enemies, optionally homes softly (Halo Shot) and releases a small shockwave on every impact. Never touches blocks. */
public class SeraphArrow extends AbstractArrow {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "seraph_arrow"));
	public static final EntityType<SeraphArrow> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<SeraphArrow>of(SeraphArrow::new, MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build(KEY));

	private static final EntityDataAccessor<Boolean> HALO = SynchedEntityData.defineId(SeraphArrow.class, EntityDataSerializers.BOOLEAN);

	private static final EntityDataAccessor<Boolean> FLAT = SynchedEntityData.defineId(SeraphArrow.class, EntityDataSerializers.BOOLEAN);

	private static final int PIERCE = 2; // pierces 2, stops in the 3rd enemy = hits 3
	private static final double HOMING_RANGE = 12.0;
	private static final double HOMING_TURN = 0.10; // share of the way towards the target per tick: gentle, no hard lock
	private static final double HOMING_MIN_COS = 0.6; // only targets within ~53 degrees of the flight direction
	private static final double WAVE_RADIUS = 3.0;
	private static final double SIDE_HOMING_TURN = 0.2; // side bolts swing into the target harder
	private static final float WAVE_DAMAGE = 5.0F;
	private static final double WAVE_PUSH = 0.5;

	private final Set<Integer> hitIds = new HashSet<>();
	private final Set<Integer> waveHitIds = new HashSet<>();
	/** Server-only; a side bolt homes harder and has no impact wave (the main bolt carries it). */
	private boolean sideBolt;

	public void markSideBolt() {
		this.sideBolt = true;
	}

	public SeraphArrow(EntityType<? extends SeraphArrow> type, Level level) {
		super(type, level);
	}

	public SeraphArrow(Level level, LivingEntity owner, ItemStack pickup, ItemStack weapon) {
		super(TYPE, owner, level, pickup, weapon);
	}

	public static void register() {
		// touching TYPE registers it
	}

	public void setHalo(boolean halo) {
		this.entityData.set(HALO, halo);
	}

	public boolean isHalo() {
		return this.entityData.get(HALO);
	}

	/** Flat flight (low gravity) belongs to the fully drawn shot only; side bolts copy it from the main bolt so all three fly alike. */
	public void setFlat(boolean flat) {
		this.entityData.set(FLAT, flat);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(HALO, false);
		builder.define(FLAT, false);
	}

	@Override
	public byte getPierceLevel() {
		return PIERCE;
	}

	@Override
	protected double getDefaultGravity() {
		return this.entityData.get(FLAT) ? 0.01 : super.getDefaultGravity();
	}

	@Override
	protected ItemStack getDefaultPickupItem() {
		return new ItemStack(Items.ARROW);
	}

	@Override
	public void tick() {
		if (isHalo() && !isInGround() && !level().isClientSide()) {
			homeTowardsEnemy();
		}
		super.tick();
	}

	private void homeTowardsEnemy() {
		Vec3 velocity = getDeltaMovement();
		double speed = velocity.length();
		if (speed < 0.3) {
			return;
		}
		Vec3 dir = velocity.scale(1.0 / speed);
		LivingEntity best = null;
		Vec3 bestTo = null;
		double bestScore = Double.MAX_VALUE;
		for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(HOMING_RANGE), this::canHome)) {
			Vec3 to = e.getBoundingBox().getCenter().subtract(position());
			double dist = to.length();
			if (dist < 0.5) {
				continue;
			}
			double cos = dir.dot(to) / dist;
			if (cos < HOMING_MIN_COS) {
				continue;
			}
			double score = dist; // nearest in the cone wins
			if (score < bestScore) {
				bestScore = score;
				best = e;
				bestTo = to;
			}
		}
		if (best != null) {
			setDeltaMovement(dir.lerp(bestTo.normalize(), sideBolt ? SIDE_HOMING_TURN : HOMING_TURN).normalize().scale(speed));
		}
	}

	private boolean canHome(LivingEntity e) {
		if (!e.isAlive() || e.isSpectator() || e == getOwner() || hitIds.contains(e.getId())) {
			return false;
		}
		// every living thing in the cone is a target; only creative players are skipped
		return !(e instanceof Player p && p.isCreative());
	}

	@Override
	protected void onHitEntity(EntityHitResult result) {
		hitIds.add(result.getEntity().getId());
		// the 3 bolts of one shot land within a few ticks: reset i-frames so each hit counts
		((net.kraftattacke.bully.mixin.EntityAccessor) result.getEntity()).bully$setInvulnerableTime(0);
		super.onHitEntity(result);
		impact(result.getLocation(), result.getEntity());
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		super.onHitBlock(result);
		impact(result.getLocation(), null);
	}

	/** Small pressure wave: damage + knockback in a small radius, no blocks touched. Each entity is hit by the wave at most once per arrow. */
	private void impact(Vec3 pos, Entity direct) {
		if (sideBolt || !(level() instanceof ServerLevel level)) {
			return;
		}
		DamageSource source = level.damageSources().arrow(this, getOwner() != null ? getOwner() : this);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(WAVE_RADIUS),
				t -> t != getOwner() && t != direct && t.isAlive() && !t.isSpectator() && !waveHitIds.contains(t.getId())
						&& t.position().distanceToSqr(pos) <= WAVE_RADIUS * WAVE_RADIUS)) {
			waveHitIds.add(e.getId());
			e.hurtServer(level, source, WAVE_DAMAGE);
			Vec3 away = e.position().subtract(pos);
			away = new Vec3(away.x, 0.0, away.z);
			away = away.lengthSqr() < 1.0E-4 ? Vec3.ZERO : away.normalize().scale(WAVE_PUSH);
			e.push(away.x, 0.25, away.z);
			e.needsSync = true;
		}
		playShockwaveFx(level, pos);
	}

	/** Small gold ShockwaveFx ring plus sound. */
	private static void playShockwaveFx(ServerLevel level, Vec3 pos) {
		net.kraftattacke.bully.effect.ShockwaveFx.small(level, pos, net.kraftattacke.bully.effect.ShockwaveFx.GOLD);
		level.playSound(null, pos.x, pos.y, pos.z, net.kraftattacke.bully.ModSounds.BOW_IMPACT, SoundSource.PLAYERS, 0.8F, 1.4F);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.putBoolean("Halo", isHalo());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		setHalo(input.getBooleanOr("Halo", false));
	}
}
