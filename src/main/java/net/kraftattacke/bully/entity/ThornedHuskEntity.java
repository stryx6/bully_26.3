package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Thorned Husk: the Thorn Grove's guardian. A husk grown through with cactus. Melee attackers take thorn damage back and its hits slow.
 * It always drops the Thorn armor trim template (loot table bully:entities/thorned_husk), so it never calls reinforcements (they would be
 * Thorned Husks too), never spawns as a baby and never turns into a zombie in water.
 */
public class ThornedHuskEntity extends Husk {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "thorned_husk"));
	public static final EntityType<ThornedHuskEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<ThornedHuskEntity>of(ThornedHuskEntity::new, MobCategory.MONSTER).sized(0.6F, 1.95F).eyeHeight(1.74F).passengerAttachments(2.075F).ridingOffset(-0.7F).clientTrackingRange(8).build(KEY));
	private static final float THORN_DAMAGE = 3.0F;
	private static final int SLOW_TICKS = 100;
	private static final float VANILLA_DROP_CHANCE = 0.01F;
	private static final float MATERIAL_DROP_CHANCE = 0.02F; // player kills only

	public ThornedHuskEntity(EntityType<? extends ThornedHuskEntity> type, Level level) {
		super(type, level);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, Zombie.createAttributes().add(Attributes.MAX_HEALTH, 60.0).add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.ARMOR, 4.0));
		// Ordinary husks drop the Thorn template anywhere, rarely.
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (EntityTypes.HUSK.getDefaultLootTable().filter(key::equals).isEmpty()) return;
			builder.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(VANILLA_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.THORN_ARMOR_TRIM_SMITHING_TEMPLATE)));
			builder.withPool(LootPool.lootPool().when(LootItemKilledByPlayerCondition.killedByPlayer()).when(LootItemRandomChanceCondition.randomChance(MATERIAL_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.THORN_HEART)));
		});
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		boolean hurt = super.hurtServer(level, source, amount);
		// Melee only (direct attacker == owner) and never thorns itself, so a player in Thorns armor cannot start a reflect loop.
		if (hurt && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker && attacker != this && !source.is(DamageTypes.THORNS)) {
			attacker.hurtServer(level, this.damageSources().thorns(this), THORN_DAMAGE);
		}
		return hurt;
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, SLOW_TICKS, 1), this);
		}
		return hit;
	}

	@Override
	protected void handleAttributes(float difficulty, EntitySpawnReason reason) {
		super.handleAttributes(difficulty, reason);
		var reinforcements = this.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
		if (reinforcements != null) {
			reinforcements.removeModifiers();
			reinforcements.setBaseValue(0.0);
		}
	}

	@Override
	public void setBaby(boolean baby) {
		super.setBaby(false);
	}

	@Override
	protected boolean convertsInWater() {
		return false;
	}
}
