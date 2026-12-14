package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import java.util.EnumSet;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.Level;

/**
 * Rift Shulker: the Rift Scar's guardian. A shulker with more health and armor whose bullets blink the target away like a chorus fruit
 * instead of lifting it (see ShulkerBulletMixin). Always drops the Rift armor trim template (loot table bully:entities/rift_shulker);
 * plain shulkers drop it too when a player kills them, rarely.
 */
public class RiftShulkerEntity extends Shulker {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "rift_shulker"));
	public static final EntityType<RiftShulkerEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<RiftShulkerEntity>of(RiftShulkerEntity::new, MobCategory.MONSTER).fireImmune().canSpawnFarFromPlayer().sized(1.0F, 1.0F).eyeHeight(0.5F).clientTrackingRange(10).build(KEY));
	public static float vanillaDropChance = 0.01F;
	private static final float MATERIAL_DROP_CHANCE = 0.02F;
	private static final float BLINK_DIAMETER = 32.0F; // 16 blocks each way, twice as far as a chorus fruit

	public RiftShulkerEntity(EntityType<? extends RiftShulkerEntity> type, Level level) {
		super(type, level);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		goalSelector.removeAllGoals(goal -> goal.getClass().getSimpleName().equals("ShulkerAttackGoal"));
		goalSelector.addGoal(2, new FastAttackGoal());
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, Shulker.createAttributes().add(Attributes.MAX_HEALTH, 60.0).add(Attributes.ARMOR, 4.0));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity.getType() != EntityTypes.SHULKER || !(source.getEntity() instanceof Player)) return;
			if (!(entity.level() instanceof ServerLevel level)) return;
			if (level.getRandom().nextFloat() < vanillaDropChance) {
				entity.spawnAtLocation(level, new ItemStack(ModItems.RIFT_ARMOR_TRIM_SMITHING_TEMPLATE));
			}
			if (level.getRandom().nextFloat() < MATERIAL_DROP_CHANCE) {
				entity.spawnAtLocation(level, new ItemStack(ModItems.RIFT_CRYSTAL));
			}
		});
	}

	/** The vanilla shulker attack with 40% less time between two shots: 12 to 66 ticks where the vanilla one waits 20 to 110. */
	private class FastAttackGoal extends Goal {
		private int attackTime;

		FastAttackGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			LivingEntity target = getTarget();
			return target != null && target.isAlive() && level().getDifficulty() != Difficulty.PEACEFUL;
		}

		@Override
		public void start() {
			attackTime = 12;
			peek(100);
		}

		@Override
		public void stop() {
			peek(0);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			if (level().getDifficulty() == Difficulty.PEACEFUL) return;
			attackTime--;
			LivingEntity target = getTarget();
			if (target == null) return;
			getLookControl().setLookAt(target, 180.0F, 180.0F);
			if (distanceToSqr(target) < 400.0) {
				if (attackTime <= 0) {
					attackTime = 12 + random.nextInt(10) * 6;
					level().addFreshEntity(new ShulkerBullet(level(), RiftShulkerEntity.this, target, getAttachFace().getAxis()));
					playSound(SoundEvents.SHULKER_SHOOT, 2.0F, (random.nextFloat() - random.nextFloat()) * 0.2F + 1.0F);
				}
			} else {
				setTarget(null);
			}
		}
	}

	// the lid setter is package private in Shulker, so it is called by reflection
	private void peek(int amount) {
		try {
			var method = Shulker.class.getDeclaredMethod("setRawPeekAmount", int.class);
			method.setAccessible(true);
			method.invoke(this, amount);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	/** A Rift bullet hit: the target is thrown somewhere nearby instead of levitating. */
	public static boolean blink(LivingEntity target) {
		return new TeleportRandomlyConsumeEffect(BLINK_DIAMETER, false).apply(target.level(), ItemStack.EMPTY, target);
	}
}
