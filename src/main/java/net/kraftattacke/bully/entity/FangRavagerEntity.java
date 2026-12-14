package net.kraftattacke.bully.entity;

import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.effect.ModEffects;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

/**
 * Fang Ravager: the Giant Skull's guardian, a bone-plated ravager. Its bite inflicts Grievous Wounds I (healing halved) for 8 seconds.
 * It always drops the Fang armor trim template (loot table bully:entities/fang_ravager) and never joins a raid.
 */
public class FangRavagerEntity extends Ravager {
	public static final ResourceKey<EntityType<?>> KEY = ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fang_ravager"));
	public static final EntityType<FangRavagerEntity> TYPE = Registry.register(BuiltInRegistries.ENTITY_TYPE, KEY,
			EntityType.Builder.<FangRavagerEntity>of(FangRavagerEntity::new, MobCategory.MONSTER).sized(1.95F, 2.2F).passengerAttachments(2.2625F).clientTrackingRange(10).build(KEY));
	private static final int WOUND_TICKS = 160;
	private static final float VANILLA_DROP_CHANCE = 0.01F;
	private static final float MATERIAL_DROP_CHANCE = 0.02F; // player kills only

	public FangRavagerEntity(EntityType<? extends FangRavagerEntity> type, Level level) {
		super(type, level);
		this.setCanJoinRaid(false);
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(TYPE, Ravager.createAttributes().add(Attributes.MAX_HEALTH, 150.0));
		// Ordinary ravagers drop the Fang template anywhere, rarely.
		LootTableEvents.MODIFY.register((key, builder, source, registries) -> {
			if (EntityTypes.RAVAGER.getDefaultLootTable().filter(key::equals).isEmpty()) return;
			builder.withPool(LootPool.lootPool().when(LootItemRandomChanceCondition.randomChance(VANILLA_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.FANG_ARMOR_TRIM_SMITHING_TEMPLATE)));
			builder.withPool(LootPool.lootPool().when(LootItemKilledByPlayerCondition.killedByPlayer()).when(LootItemRandomChanceCondition.randomChance(MATERIAL_DROP_CHANCE)).add(LootItem.lootTableItem(ModItems.FANG_AMBER)));
		});
	}

	@Override
	public boolean doHurtTarget(ServerLevel level, Entity target) {
		boolean hit = super.doHurtTarget(level, target);
		if (hit && target instanceof LivingEntity living) {
			living.addEffect(new MobEffectInstance(ModEffects.GRIEVOUS_WOUNDS, WOUND_TICKS, 0), this);
		}
		return hit;
	}

	@Override
	public boolean canJoinRaid() {
		return false;
	}
}
