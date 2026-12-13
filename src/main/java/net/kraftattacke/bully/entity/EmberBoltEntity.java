package net.kraftattacke.bully.entity;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.ModParticles;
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
import net.minecraft.world.phys.Vec3;

/**
 * The Ember Lance's visible bolt, built the way a spell projectile is: a real entity that flies from the caster's circle to the impact,
 * calls {@link #trailParticles()} every tick and {@link #impactParticles()} once on arrival. Damage and knockback stay in EnhancedSpells
 * (hitscan, applied at the cast); this entity is the look only and never touches blocks.
 */
public class EmberBoltEntity extends Entity {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "ember_bolt"));
	public static final EntityType<EmberBoltEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<EmberBoltEntity>of(EmberBoltEntity::new, MobCategory.MISC).sized(0.3F, 0.3F).noSave().noSummon().clientTrackingRange(12).updateInterval(1).build(KEY));

	private Vec3 step = Vec3.ZERO;
	private int ticksLeft;

	public EmberBoltEntity(EntityType<? extends EmberBoltEntity> type, Level level) {
		super(type, level);
		this.noPhysics = true;
	}

	public static void register() {
		// touching TYPE registers it
	}

	/** Spawns a bolt flying from a to b; returns the flight time in ticks so the impact burst can be timed to it. */
	public static int fire(ServerLevel level, Vec3 from, Vec3 to) {
		int ticks = Math.max(2, Math.min(14, (int) Math.ceil(from.distanceTo(to) / 3.5)));
		EmberBoltEntity bolt = new EmberBoltEntity(TYPE, level);
		bolt.setPos(from.x, from.y, from.z);
		bolt.step = to.subtract(from).scale(1.0 / ticks);
		bolt.ticksLeft = ticks;
		level.addFreshEntity(bolt);
		return ticks;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel)) {
			return;
		}
		setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
		trailParticles();
		if (--ticksLeft <= 0) {
			impactParticles();
			discard();
		}
	}

	/** The lance itself is drawn by the client effect layer; the bolt only leaves a few embers on its way. */
	private void trailParticles() {
		ServerLevel server = (ServerLevel) level();
		server.sendParticles(ModParticles.EMBER, getX(), getY(), getZ(), 1, 0.15, 0.15, 0.15, 0.03);
	}

	private void impactParticles() {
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
}
