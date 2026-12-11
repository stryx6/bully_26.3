package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Crowned Brute: the king of the Ruined Throne Hall, a piglin brute with a painted crown and a royal mantle. Royal Command: the first
 * time it is hurt, and every 20 seconds after that while it still fights, it roars and every piglin within 16 blocks turns on its
 * enemy with Strength I for 30 seconds. It never turns into a zombified piglin and always drops the Crown armor trim template
 * (loot table bully:entities/crowned_brute); ordinary piglin brutes drop the template anywhere with 1 %.
 */
public class CrownedBruteEntity extends PiglinBrute {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "crowned_brute"));
	public static final EntityType<CrownedBruteEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<CrownedBruteEntity>of(CrownedBruteEntity::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.79F).clientTrackingRange(8).build(KEY));
	public static final int COMMAND_RADIUS = 16;
	public static final int COMMAND_TICKS = 600;
	private static final int COMMAND_COOLDOWN = 400;
	private static final float VANILLA_DROP_CHANCE = 0.01F;
	private static final float MATERIAL_DROP_CHANCE = 0.02F; // player kills only
	/** Game time from which the next Royal Command may sound; 0 until the first one. Not saved: a reloaded king commands again. */
	private long nextCommand;

	public CrownedBruteEntity(EntityType<? extends CrownedBruteEntity> type, Level level) {
		super(type, level);
		this.setImmuneToZombification(true);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, PiglinBrute.createAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.ATTACK_DAMAGE, 9.0)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6));
		// Ordinary piglin brutes drop the Crown template anywhere, rarely.
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (EntityTypes.PIGLIN_BRUTE.getDefaultLootTable().filter(key::equals).isEmpty()) return;
			builder.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(VANILLA_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.CROWN_ARMOR_TRIM_SMITHING_TEMPLATE)));
			builder.withPool(LootPool.lootPool().when(LootItemKilledByPlayerCondition.killedByPlayer()).when(LootItemRandomChanceCondition.randomChance(MATERIAL_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.CROWN_INGOT)));
		});
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		if (hurt && nextCommand == 0 && this.isAlive() && source.getEntity() instanceof LivingEntity attacker && !(attacker instanceof AbstractPiglin)) {
			royalCommand(level, attacker);
		}
		return hurt;
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (nextCommand == 0 || level.getGameTime() < nextCommand) return;
		this.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET)
				.filter(LivingEntity::isAlive)
				.filter(target -> !(target instanceof AbstractPiglin))
				.ifPresent(target -> royalCommand(level, target));
	}

	/** Roars, then every other piglin within 16 blocks gets Strength I and turns on the enemy for 30 seconds. Returns how many obeyed. */
	public int royalCommand(ServerLevel level, LivingEntity enemy) {
		nextCommand = level.getGameTime() + COMMAND_COOLDOWN;
		level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.PIGLIN_BRUTE_ANGRY, this.getSoundSource(), 3.0F, 0.6F);
		level.sendParticles(ParticleTypes.ANGRY_VILLAGER, this.getX(), this.getEyeY() + 0.6, this.getZ(), 5, 0.4, 0.2, 0.4, 0.0);
		int obeyed = 0;
		for (AbstractPiglin piglin : level.getEntitiesOfClass(AbstractPiglin.class, this.getBoundingBox().inflate(COMMAND_RADIUS), p -> p != this && p.isAlive())) {
			piglin.addEffect(new MobEffectInstance(MobEffects.STRENGTH, COMMAND_TICKS, 0), this);
			piglin.getBrain().setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, enemy.getUUID(), COMMAND_TICKS);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, piglin.getX(), piglin.getEyeY() + 0.5, piglin.getZ(), 2, 0.3, 0.2, 0.3, 0.0);
			obeyed++;
		}
		return obeyed;
	}
}
