package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Sculk Golem: the Echo Shrine's guardian, an iron golem the deep dark grew over. Hunts players. Its Echo Slam hits twice, one second apart.
 * Always drops the Echo armor trim template (loot table bully:entities/sculk_golem). Ordinary iron golems that came with a village
 * (tagged in MobFinalizeSpawnMixin) drop it too when a player kills them, rarely.
 */
public class SculkGolemEntity extends IronGolem {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "sculk_golem"));
	public static final EntityType<SculkGolemEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<SculkGolemEntity>of(SculkGolemEntity::new, MobCategory.MONSTER).sized(1.4F, 2.7F).clientTrackingRange(10).build(KEY));
	public static final String VILLAGE_TAG = "bully_village_golem";
	public static float villageDropChance = 0.01F;
	private static final float MATERIAL_DROP_CHANCE = 0.02F;
	private static final float SLAM_DAMAGE = 6.0F;
	private static final double SLAM_RADIUS = 7.0;
	private static final int DARKNESS_TICKS = 200;
	private static final int SLAM_COOLDOWN = 120;

	private int slamTimer = -1; // counts up while a slam is running
	private int slamCooldown = 60;
	public int waves;
	public long lastWaveTick;

	public SculkGolemEntity(EntityType<? extends SculkGolemEntity> type, Level level) {
		super(type, level);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, IronGolem.createAttributes().add(Attributes.MAX_HEALTH, 120.0).add(Attributes.ATTACK_DAMAGE, 10.0).add(Attributes.FOLLOW_RANGE, 24.0));
		// Village golems come from worldgen with the tag, golems a player built or a villager summoned never do.
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.getType() != EntityTypes.IRON_GOLEM || !entity.entityTags().contains(VILLAGE_TAG)) return;
			if (!(source.getEntity() instanceof Player) || !(entity.level() instanceof ServerLevel level)) return;
			if (level.getRandom().nextFloat() < villageDropChance) {
				entity.spawnAtLocation(level, new ItemStack(ModItems.ECHO_ARMOR_TRIM_SMITHING_TEMPLATE));
			}
			if (level.getRandom().nextFloat() < MATERIAL_DROP_CHANCE) {
				entity.spawnAtLocation(level, new ItemStack(ModItems.ECHO_CORE));
			}
		});
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (slamTimer < 0) {
			if (slamCooldown > 0) slamCooldown--;
			else if (getTarget() != null && distanceToSqr(getTarget()) < 36.0) startSlam();
			return;
		}
		slamTimer++;
		if (slamTimer == 5) this.level().broadcastEntityEvent(this, (byte) 4); // raise the arms before the wave
		if (slamTimer == 10 || slamTimer == 30) wave(level);
		if (slamTimer == 30) slamTimer = -1;
	}

	public void startSlam() {
		slamTimer = 0;
		slamCooldown = SLAM_COOLDOWN;
	}

	public void wave(ServerLevel level) {
		waves++;
		lastWaveTick = level.getGameTime();
		for (var player : level.getPlayers(p -> p.isAlive() && p.distanceToSqr(this) <= SLAM_RADIUS * SLAM_RADIUS && p.getY() - getY() < 0.8)) {
			player.hurtServer(level, level.damageSources().mobAttack(this), SLAM_DAMAGE);
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, DARKNESS_TICKS, 0), this);
			player.push(0.0, 0.45, 0.0);
			player.needsSync = true;
		}
		for (int i = 0; i < 40; i++) {
			double angle = i * Math.PI * 2 / 40;
			double x = getX() + Math.cos(angle) * 5.0, z = getZ() + Math.sin(angle) * 5.0;
			level.sendParticles(ParticleTypes.SCULK_SOUL, x, getY() + 0.1, z, 1, 0.0, 0.1, 0.0, 0.03);
			if (i % 4 == 0) level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, x, getY() + 0.2, z, 3, 0.2, 0.1, 0.2, 0.02);
		}
		level.playSound(null, blockPosition(), SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.HOSTILE, 2.0F, waves % 2 == 0 ? 0.8F : 1.0F);
	}
}
