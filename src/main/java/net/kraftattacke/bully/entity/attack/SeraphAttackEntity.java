package net.kraftattacke.bully.entity.attack;

import java.util.List;
import java.util.UUID;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Base of every large Fallen Seraph attack (the Cataclysm way: the attack is an entity with hitbox, damage and lifetime in tick(), the boss only spawns it
 * at the hit frame). Age = tickCount (1 on the first tick). The synced fields are documented in .claude/reference/seraph_attack_entities.md.
 */
public abstract class SeraphAttackEntity extends Entity {
	protected static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.FLOAT);
	protected static final EntityDataAccessor<Float> LENGTH = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.FLOAT);
	protected static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.INT);
	protected static final EntityDataAccessor<Integer> LIFETIME = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.INT);
	protected static final EntityDataAccessor<Integer> A = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.INT);
	protected static final EntityDataAccessor<Integer> B = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.INT);

	protected static final EntityDataAccessor<Boolean> TAIL = SynchedEntityData.defineId(SeraphAttackEntity.class, EntityDataSerializers.BOOLEAN);

	protected UUID ownerId;
	private int tailLeft;

	protected SeraphAttackEntity(EntityType<?> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	/** Registers an attack entity type (never saved, never summoned, tracked from far away). */
	static <T extends SeraphAttackEntity> EntityType<T> register(String name, EntityType.EntityFactory<T> factory, float width, float height, int trackingChunks) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
				EntityType.Builder.<T>of(factory, MobCategory.MISC).sized(width, height).noSave().noSummon().fireImmune().clientTrackingRange(trackingChunks).updateInterval(1).build(key));
	}

	/** Creates and adds an attack entity owned by the boss at pos; extra fields are set by the caller before it is added via the returned init hook. */
	static <T extends SeraphAttackEntity> T spawn(EntityType<T> type, VaelithEntity boss, Vec3 pos, int lifetime, float radius, float length, int a, int b) {
		if (!(boss.level() instanceof ServerLevel level)) {
			return null;
		}
		T e = type.create(level, EntitySpawnReason.TRIGGERED);
		if (e == null) {
			return null;
		}
		e.ownerId = boss.getUUID();
		e.setPos(pos.x, pos.y, pos.z);
		e.entityData.set(LIFETIME, lifetime);
		e.entityData.set(RADIUS, radius);
		e.entityData.set(LENGTH, length);
		e.entityData.set(COLOR, boss.phaseColor());
		e.entityData.set(A, a);
		e.entityData.set(B, b);
		return e;
	}

	/** Adds a spawned entity to the world. */
	protected static <T extends SeraphAttackEntity> T add(T e) {
		if (e != null) {
			e.level().addFreshEntity(e);
		}
		return e;
	}

	/** Stun and phase change end the cancellable attacks, as cancelAttacks did for the old timers. */
	public static void cancelOwned(ServerLevel level, VaelithEntity boss) {
		for (SeraphAttackEntity e : level.getEntitiesOfClass(SeraphAttackEntity.class, boss.getBoundingBox().inflate(160.0), x -> x.cancellable() && boss.getUUID().equals(x.ownerId))) {
			e.discard();
		}
	}

	/** True for the attacks the old code ran as timers (they stop on stun); projectiles, rain feathers, nova, judgment and collapse never did. */
	protected boolean cancellable() {
		return false;
	}

	/** Ticks of fade-out after the hit window when the lifetime runs out (0 = vanish at once). */
	protected int expireTail() {
		return 0;
	}

	/** Starts the fade-out: TAIL = true, damage, hitbox and movement stop, the entity is discarded after ticks. */
	protected void beginTail(int ticks) {
		entityData.set(TAIL, true);
		tailLeft = ticks;
	}

	/** True during the fade-out (the client reads the start time itself). */
	public boolean tail() {
		return entityData.get(TAIL);
	}

	public float radius() {
		return entityData.get(RADIUS);
	}

	public float length() {
		return entityData.get(LENGTH);
	}

	public int color() {
		return entityData.get(COLOR);
	}

	public int lifetime() {
		return entityData.get(LIFETIME);
	}

	public int a() {
		return entityData.get(A);
	}

	public int b() {
		return entityData.get(B);
	}

	protected void setRadius(float r) {
		entityData.set(RADIUS, r);
	}

	protected VaelithEntity owner(ServerLevel level) {
		return ownerId != null && level.getEntity(ownerId) instanceof VaelithEntity boss ? boss : null;
	}

	protected List<Player> players(ServerLevel level, AABB box) {
		return level.getEntitiesOfClass(Player.class, box, p -> p.isAlive() && !p.isCreative() && !p.isSpectator());
	}

	/** Players whose position is within radius of center (sphere test like the old targetsAround). */
	protected List<Player> playersAround(ServerLevel level, Vec3 center, double radius) {
		return players(level, AABB.ofSize(center, radius * 2, radius * 2, radius * 2)).stream().filter(p -> p.distanceToSqr(center) <= radius * radius).toList();
	}

	/** Impact feedback: a small 3D light ring in the phase colour (no particles; count is unused, spread sets the ring size). */
	protected void sparks(ServerLevel level, Vec3 p, int count, double spread) {
		net.kraftattacke.bully.network.SpellFxPayload.send(level, "lightring", p, new Vec3(color() & 0xFFFFFF, 0, 0), (float) Math.max(1.0, spread * 2.5), 8);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		VaelithEntity boss = owner(level);
		if (boss == null || !boss.isAlive() || boss.isDeadOrDying()) {
			discard();
			return;
		}
		if (tail()) { // fade-out: nothing moves or hurts, the client plays the ending
			if (--tailLeft <= 0) {
				discard();
			}
			return;
		}
		if (tickCount > lifetime()) {
			if (expireTail() > 0) {
				beginTail(expireTail());
			} else {
				discard();
			}
			return;
		}
		serverTick(level, boss);
	}

	/** One server tick of the attack; tickCount is the age (first call = 1). */
	protected abstract void serverTick(ServerLevel level, VaelithEntity boss);

	/** Sets the rotation (yaw, pitch) so that getLookAngle() points along dir. */
	protected void aim(Vec3 dir) {
		if (dir.lengthSqr() < 1.0E-6) {
			return;
		}
		setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
		setXRot((float) -Math.toDegrees(Math.atan2(dir.y, Math.hypot(dir.x, dir.z))));
		yRotO = getYRot();
		xRotO = getXRot();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(RADIUS, 1.0F);
		builder.define(LENGTH, 1.0F);
		builder.define(COLOR, 0xFFC24A);
		builder.define(LIFETIME, 20);
		builder.define(A, 0);
		builder.define(B, 0);
		builder.define(TAIL, false);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return true;
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
	}
}
