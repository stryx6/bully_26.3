package net.kraftattacke.bully.client;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.item.MagicWandItem;
import net.kraftattacke.bully.item.SwordCoating;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;

/** Builds the Cloth Config screen over config/bully.json. Saving writes the file and re-applies the values live. */
public final class BullyConfigScreen {
	private BullyConfigScreen() {
	}

	public static Screen create(Screen parent) {
		BullyConfig cfg = BullyConfig.get();
		BullyConfig def = BullyConfig.defaults();
		ConfigBuilder builder = ConfigBuilder.create()
				.setParentScreen(parent)
				.setTitle(Component.translatable("config.bully.title"));
		ConfigEntryBuilder e = builder.entryBuilder();

		ConfigCategory general = builder.getOrCreateCategory(Component.translatable("config.bully.category.general"));
		general.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.bully_menu_enabled"), cfg.bullyMenuEnabled)
				.setDefaultValue(def.bullyMenuEnabled)
				.setTooltip(Component.translatable("config.bully.toggle.bully_menu_enabled.tooltip"))
				.setSaveConsumer(v -> cfg.bullyMenuEnabled = v).build());
		general.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.utility_menu_enabled"), cfg.utilityMenuEnabled)
				.setDefaultValue(def.utilityMenuEnabled)
				.setTooltip(Component.translatable("config.bully.toggle.utility_menu_enabled.tooltip"))
				.setSaveConsumer(v -> cfg.utilityMenuEnabled = v).build());
		addFloat(general, e, "config.bully.general.portable_anvil_degrade_use_fraction", cfg.portable.anvilDegradeUseFraction, def.portable.anvilDegradeUseFraction, v -> cfg.portable.anvilDegradeUseFraction = v);

		ConfigCategory visuals = builder.getOrCreateCategory(Component.translatable("config.bully.category.visuals"));
		visuals.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.screen_shake"), cfg.visuals.screenShake)
				.setDefaultValue(def.visuals.screenShake)
				.setTooltip(Component.translatable("config.bully.toggle.screen_shake.tooltip"))
				.setSaveConsumer(v -> cfg.visuals.screenShake = v).build());

		visuals.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.bloom"), cfg.visuals.bloom)
				.setDefaultValue(def.visuals.bloom)
				.setTooltip(Component.translatable("config.bully.toggle.bloom.tooltip"))
				.setSaveConsumer(v -> cfg.visuals.bloom = v).build());
		visuals.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.impact_frames"), cfg.visuals.impactFrames)
				.setDefaultValue(def.visuals.impactFrames)
				.setTooltip(Component.translatable("config.bully.toggle.impact_frames.tooltip"))
				.setSaveConsumer(v -> cfg.visuals.impactFrames = v).build());

		addFloat(visuals, e, "config.bully.visuals.magic_circle_hold_time_seconds", cfg.visuals.circleHoldSeconds, def.visuals.circleHoldSeconds, v -> cfg.visuals.circleHoldSeconds = v);
		visuals.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.scythe3d"), cfg.visuals.scythe3d)
				.setDefaultValue(def.visuals.scythe3d)
				.setTooltip(Component.translatable("config.bully.toggle.scythe3d.tooltip"))
				.setSaveConsumer(v -> cfg.visuals.scythe3d = v).build());

		ConfigCategory features = builder.getOrCreateCategory(Component.translatable("config.bully.category.features"));
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.mace_guard"), cfg.features.maceGuard).setDefaultValue(def.features.maceGuard).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.maceGuard = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.pull"), cfg.features.pull).setDefaultValue(def.features.pull).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.pull = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.hunger_leech"), cfg.features.hungerLeech).setDefaultValue(def.features.hungerLeech).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.hungerLeech = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.elytra_boost"), cfg.features.elytraBoost).setDefaultValue(def.features.elytraBoost).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.elytraBoost = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.grievous_wounds_potions"), cfg.features.grievousWoundsPotions).setDefaultValue(def.features.grievousWoundsPotions).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.grievousWoundsPotions = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.scythes"), cfg.features.scythes).setDefaultValue(def.features.scythes).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.scythes = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.sword_coating"), cfg.features.swordCoating).setDefaultValue(def.features.swordCoating).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.swordCoating = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.magic_wand"), cfg.features.magicWand).setDefaultValue(def.features.magicWand).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.magicWand = v).build());
		features.addEntry(e.startBooleanToggle(Component.translatable("config.bully.toggle.seraph_bow"), cfg.features.seraphBow).setDefaultValue(def.features.seraphBow).setTooltip(Component.translatable("config.bully.features.off_tooltip")).setSaveConsumer(v -> cfg.features.seraphBow = v).build());
		addInt(features, e, "config.bully.features.elytra_boost_cooldown_lvl_1_s", cfg.elytraBoost.cooldownSecondsLevel1, def.elytraBoost.cooldownSecondsLevel1, v -> cfg.elytraBoost.cooldownSecondsLevel1 = v);
		addInt(features, e, "config.bully.features.elytra_boost_cooldown_lvl_2_s", cfg.elytraBoost.cooldownSecondsLevel2, def.elytraBoost.cooldownSecondsLevel2, v -> cfg.elytraBoost.cooldownSecondsLevel2 = v);
		addInt(features, e, "config.bully.features.elytra_boost_cooldown_lvl_3_s", cfg.elytraBoost.cooldownSecondsLevel3, def.elytraBoost.cooldownSecondsLevel3, v -> cfg.elytraBoost.cooldownSecondsLevel3 = v);

		ConfigCategory coating = builder.getOrCreateCategory(Component.translatable("config.bully.category.coating"));
		addInt(coating, e, "config.bully.coating.hits_per_potion", cfg.swordCoating.hitsPerPotion, def.swordCoating.hitsPerPotion, v -> cfg.swordCoating.hitsPerPotion = v);
		addFloat(coating, e, "config.bully.coating.duration_scale", cfg.swordCoating.durationScale, def.swordCoating.durationScale, v -> cfg.swordCoating.durationScale = v);
		addInt(coating, e, "config.bully.coating.anvil_cost", cfg.swordCoating.anvilCost, def.swordCoating.anvilCost, v -> cfg.swordCoating.anvilCost = v);
		addInt(coating, e, "config.bully.coating.instant_hits_per_potion", cfg.swordCoating.instantHitsPerPotion, def.swordCoating.instantHitsPerPotion, v -> cfg.swordCoating.instantHitsPerPotion = v);
		addDouble(coating, e, "config.bully.coating.instant_effect_scale", cfg.swordCoating.instantEffectScale, def.swordCoating.instantEffectScale, v -> cfg.swordCoating.instantEffectScale = v);

		ConfigCategory wand = builder.getOrCreateCategory(Component.translatable("config.bully.category.wand"));
		SubCategoryBuilder wandGeneral = e.startSubCategory(Component.translatable("config.bully.category.wand_general"));
		subInt(wandGeneral, e, "config.bully.wand_general.min_charge_ticks", cfg.magicWand.minChargeTicks, def.magicWand.minChargeTicks, v -> cfg.magicWand.minChargeTicks = v);
		subInt(wandGeneral, e, "config.bully.wand_general.full_charge_ticks", cfg.magicWand.fullChargeTicks, def.magicWand.fullChargeTicks, v -> cfg.magicWand.fullChargeTicks = v);
		subInt(wandGeneral, e, "config.bully.wand_general.charge_step_ticks", cfg.magicWand.chargeStepTicks, def.magicWand.chargeStepTicks, v -> cfg.magicWand.chargeStepTicks = v);
		wandGeneral.add(e.startSelector(Component.translatable("config.bully.spell_set"), new String[] {"enhanced", "classic"}, cfg.magicWand.spellSet)
				.setDefaultValue(def.magicWand.spellSet)
				.setNameProvider(v -> Component.translatable(v.equals("classic") ? "config.bully.spell_set.classic" : "config.bully.spell_set.enhanced"))
				.setTooltip(Component.translatable("config.bully.spell_set.tooltip"))
				.setSaveConsumer(v -> cfg.magicWand.spellSet = v).build());

		var el = cfg.magicWand.emberLance;
		var eld = def.magicWand.emberLance;
		SubCategoryBuilder ember = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.red"));
		subDouble(ember, e, "config.bully.ember.base_range", el.baseRange, eld.baseRange, v -> el.baseRange = v);
		subDouble(ember, e, "config.bully.ember.charged_range_bonus", el.chargedRangeBonus, eld.chargedRangeBonus, v -> el.chargedRangeBonus = v);
		subFloat(ember, e, "config.bully.ember.base_damage", el.baseDamage, eld.baseDamage, v -> el.baseDamage = v);
		subFloat(ember, e, "config.bully.ember.charged_damage_bonus", el.chargedDamageBonus, eld.chargedDamageBonus, v -> el.chargedDamageBonus = v);
		subFloat(ember, e, "config.bully.ember.base_fire_seconds", el.baseFireSeconds, eld.baseFireSeconds, v -> el.baseFireSeconds = v);
		subFloat(ember, e, "config.bully.ember.charged_fire_seconds_bonus", el.chargedFireSecondsBonus, eld.chargedFireSecondsBonus, v -> el.chargedFireSecondsBonus = v);
		subInt(ember, e, "config.bully.ember.cooldown_ticks", el.cooldownTicks, eld.cooldownTicks, v -> el.cooldownTicks = v);
		subInt(ember, e, "config.bully.ember.shield_burn_base_damage", el.shieldBurnBaseDamage, eld.shieldBurnBaseDamage, v -> el.shieldBurnBaseDamage = v);
		subInt(ember, e, "config.bully.ember.shield_burn_charged_damage_bonus", el.shieldBurnChargedDamageBonus, eld.shieldBurnChargedDamageBonus, v -> el.shieldBurnChargedDamageBonus = v);
		subInt(ember, e, "config.bully.ember.shield_stun_base_ticks", el.shieldStunBaseTicks, eld.shieldStunBaseTicks, v -> el.shieldStunBaseTicks = v);
		subInt(ember, e, "config.bully.ember.shield_stun_charged_ticks_bonus", el.shieldStunChargedTicksBonus, eld.shieldStunChargedTicksBonus, v -> el.shieldStunChargedTicksBonus = v);

		var fb = cfg.magicWand.frostBurst;
		var fbd = def.magicWand.frostBurst;
		SubCategoryBuilder frost = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.blue"));
		subDouble(frost, e, "config.bully.frost.base_range", fb.baseRange, fbd.baseRange, v -> fb.baseRange = v);
		subDouble(frost, e, "config.bully.frost.charged_range_bonus", fb.chargedRangeBonus, fbd.chargedRangeBonus, v -> fb.chargedRangeBonus = v);
		subDouble(frost, e, "config.bully.frost.base_radius", fb.baseRadius, fbd.baseRadius, v -> fb.baseRadius = v);
		subDouble(frost, e, "config.bully.frost.charged_radius_bonus", fb.chargedRadiusBonus, fbd.chargedRadiusBonus, v -> fb.chargedRadiusBonus = v);
		subFloat(frost, e, "config.bully.frost.base_damage", fb.baseDamage, fbd.baseDamage, v -> fb.baseDamage = v);
		subFloat(frost, e, "config.bully.frost.charged_damage_bonus", fb.chargedDamageBonus, fbd.chargedDamageBonus, v -> fb.chargedDamageBonus = v);
		subInt(frost, e, "config.bully.frost.cooldown_ticks", fb.cooldownTicks, fbd.cooldownTicks, v -> fb.cooldownTicks = v);
		subFloat(frost, e, "config.bully.frost.slowness_seconds", fb.slownessSeconds, fbd.slownessSeconds, v -> fb.slownessSeconds = v);
		subFloat(frost, e, "config.bully.frost.charged_slowness_seconds_bonus", fb.chargedSlownessSecondsBonus, fbd.chargedSlownessSecondsBonus, v -> fb.chargedSlownessSecondsBonus = v);

		var lb = cfg.magicWand.lifeBloom;
		var lbd = def.magicWand.lifeBloom;
		SubCategoryBuilder life = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.green"));
		subDouble(life, e, "config.bully.life.base_range", lb.baseRange, lbd.baseRange, v -> lb.baseRange = v);
		subDouble(life, e, "config.bully.life.charged_range_bonus", lb.chargedRangeBonus, lbd.chargedRangeBonus, v -> lb.chargedRangeBonus = v);
		subDouble(life, e, "config.bully.life.base_radius", lb.baseRadius, lbd.baseRadius, v -> lb.baseRadius = v);
		subDouble(life, e, "config.bully.life.charged_radius_bonus", lb.chargedRadiusBonus, lbd.chargedRadiusBonus, v -> lb.chargedRadiusBonus = v);
		subFloat(life, e, "config.bully.life.self_heal", lb.selfHeal, lbd.selfHeal, v -> lb.selfHeal = v);
		subFloat(life, e, "config.bully.life.charged_self_heal_bonus", lb.chargedSelfHealBonus, lbd.chargedSelfHealBonus, v -> lb.chargedSelfHealBonus = v);
		subFloat(life, e, "config.bully.life.ally_heal", lb.allyHeal, lbd.allyHeal, v -> lb.allyHeal = v);
		subFloat(life, e, "config.bully.life.charged_ally_heal_bonus", lb.chargedAllyHealBonus, lbd.chargedAllyHealBonus, v -> lb.chargedAllyHealBonus = v);
		subFloat(life, e, "config.bully.life.hostile_damage", lb.hostileDamage, lbd.hostileDamage, v -> lb.hostileDamage = v);
		subFloat(life, e, "config.bully.life.charged_hostile_damage_bonus", lb.chargedHostileDamageBonus, lbd.chargedHostileDamageBonus, v -> lb.chargedHostileDamageBonus = v);
		subInt(life, e, "config.bully.life.cooldown_ticks", lb.cooldownTicks, lbd.cooldownTicks, v -> lb.cooldownTicks = v);
		subFloat(life, e, "config.bully.life.saturation_seconds", lb.saturationSeconds, lbd.saturationSeconds, v -> lb.saturationSeconds = v);
		subFloat(life, e, "config.bully.life.charged_saturation_seconds_bonus", lb.chargedSaturationSecondsBonus, lbd.chargedSaturationSecondsBonus, v -> lb.chargedSaturationSecondsBonus = v);
		subFloat(life, e, "config.bully.life.regen_seconds", lb.regenSeconds, lbd.regenSeconds, v -> lb.regenSeconds = v);
		subFloat(life, e, "config.bully.life.charged_regen_seconds_bonus", lb.chargedRegenSecondsBonus, lbd.chargedRegenSecondsBonus, v -> lb.chargedRegenSecondsBonus = v);
		subFloat(life, e, "config.bully.life.absorption_seconds", lb.absorptionSeconds, lbd.absorptionSeconds, v -> lb.absorptionSeconds = v);
		subFloat(life, e, "config.bully.life.charged_absorption_seconds_bonus", lb.chargedAbsorptionSecondsBonus, lbd.chargedAbsorptionSecondsBonus, v -> lb.chargedAbsorptionSecondsBonus = v);
		subFloat(life, e, "config.bully.life.poison_seconds", lb.poisonSeconds, lbd.poisonSeconds, v -> lb.poisonSeconds = v);
		subFloat(life, e, "config.bully.life.charged_poison_seconds_bonus", lb.chargedPoisonSecondsBonus, lbd.chargedPoisonSecondsBonus, v -> lb.chargedPoisonSecondsBonus = v);
		subFloat(life, e, "config.bully.life.wither_seconds", lb.witherSeconds, lbd.witherSeconds, v -> lb.witherSeconds = v);
		subFloat(life, e, "config.bully.life.charged_wither_seconds_bonus", lb.chargedWitherSecondsBonus, lbd.chargedWitherSecondsBonus, v -> lb.chargedWitherSecondsBonus = v);
		subFloat(life, e, "config.bully.life.darkness_seconds", lb.darknessSeconds, lbd.darknessSeconds, v -> lb.darknessSeconds = v);
		subFloat(life, e, "config.bully.life.charged_darkness_seconds_bonus", lb.chargedDarknessSecondsBonus, lbd.chargedDarknessSecondsBonus, v -> lb.chargedDarknessSecondsBonus = v);
		subFloat(life, e, "config.bully.life.grievous_wounds_seconds", lb.grievousWoundsSeconds, lbd.grievousWoundsSeconds, v -> lb.grievousWoundsSeconds = v);
		subFloat(life, e, "config.bully.life.charged_grievous_wounds_seconds_bonus", lb.chargedGrievousWoundsSecondsBonus, lbd.chargedGrievousWoundsSecondsBonus, v -> lb.chargedGrievousWoundsSecondsBonus = v);
		subFloat(life, e, "config.bully.life.weakness_seconds", lb.weaknessSeconds, lbd.weaknessSeconds, v -> lb.weaknessSeconds = v);
		subFloat(life, e, "config.bully.life.charged_weakness_seconds_bonus", lb.chargedWeaknessSecondsBonus, lbd.chargedWeaknessSecondsBonus, v -> lb.chargedWeaknessSecondsBonus = v);

		var en = cfg.magicWand.enhanced;
		var end = def.magicWand.enhanced;
		SubCategoryBuilder storm = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.yellow"));
		SubCategoryBuilder hole = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.purple"));
		SubCategoryBuilder shadow = e.startSubCategory(Component.translatable("tooltip.bully.magic_wand.mode.black"));
		subDouble(ember, e, "config.bully.ember.ember_blast_radius", en.emberBlastRadius, end.emberBlastRadius, v -> en.emberBlastRadius = v);
		subDouble(ember, e, "config.bully.ember.ember_charged_blast_radius_bonus", en.emberChargedBlastRadiusBonus, end.emberChargedBlastRadiusBonus, v -> en.emberChargedBlastRadiusBonus = v);
		subDouble(ember, e, "config.bully.ember.ember_knockback", en.emberKnockback, end.emberKnockback, v -> en.emberKnockback = v);
		subFloat(frost, e, "config.bully.frost.frost_field_seconds", en.frostFieldSeconds, end.frostFieldSeconds, v -> en.frostFieldSeconds = v);
		subFloat(frost, e, "config.bully.frost.frost_charged_field_seconds_bonus", en.frostChargedFieldSecondsBonus, end.frostChargedFieldSecondsBonus, v -> en.frostChargedFieldSecondsBonus = v);
		subInt(frost, e, "config.bully.frost.frost_slowness_level_in_field", en.frostFieldSlownessLevel, end.frostFieldSlownessLevel, v -> en.frostFieldSlownessLevel = v);
		subFloat(frost, e, "config.bully.frost.frost_shatter_damage", en.frostShatterDamage, end.frostShatterDamage, v -> en.frostShatterDamage = v);
		subFloat(life, e, "config.bully.life.bloom_zone_seconds", en.bloomZoneSeconds, end.bloomZoneSeconds, v -> en.bloomZoneSeconds = v);
		subFloat(life, e, "config.bully.life.bloom_charged_zone_seconds_bonus", en.bloomChargedZoneSecondsBonus, end.bloomChargedZoneSecondsBonus, v -> en.bloomChargedZoneSecondsBonus = v);
		subFloat(life, e, "config.bully.life.bloom_heal_per_second", en.bloomHealPerSecond, end.bloomHealPerSecond, v -> en.bloomHealPerSecond = v);
		subFloat(life, e, "config.bully.life.bloom_charged_heal_per_second_bonus", en.bloomChargedHealPerSecondBonus, end.bloomChargedHealPerSecondBonus, v -> en.bloomChargedHealPerSecondBonus = v);
		subFloat(life, e, "config.bully.life.bloom_hostile_damage_per_second", en.bloomHostileDamagePerSecond, end.bloomHostileDamagePerSecond, v -> en.bloomHostileDamagePerSecond = v);
		subDouble(storm, e, "config.bully.storm.storm_range", en.stormRange, end.stormRange, v -> en.stormRange = v);
		subDouble(storm, e, "config.bully.storm.storm_hit_radius_of_each_bolt", en.stormHitRadius, end.stormHitRadius, v -> en.stormHitRadius = v);
		subDouble(storm, e, "config.bully.storm.storm_radius", en.stormBaseRadius, end.stormBaseRadius, v -> en.stormBaseRadius = v);
		subDouble(storm, e, "config.bully.storm.storm_charged_radius_bonus", en.stormChargedRadiusBonus, end.stormChargedRadiusBonus, v -> en.stormChargedRadiusBonus = v);
		subInt(storm, e, "config.bully.storm.storm_strikes", en.stormBaseStrikes, end.stormBaseStrikes, v -> en.stormBaseStrikes = v);
		subInt(storm, e, "config.bully.storm.storm_charged_strikes_bonus", en.stormChargedStrikesBonus, end.stormChargedStrikesBonus, v -> en.stormChargedStrikesBonus = v);
		subFloat(storm, e, "config.bully.storm.storm_damage_per_strike", en.stormStrikeDamage, end.stormStrikeDamage, v -> en.stormStrikeDamage = v);
		subFloat(storm, e, "config.bully.storm.storm_charged_damage_bonus", en.stormChargedStrikeDamageBonus, end.stormChargedStrikeDamageBonus, v -> en.stormChargedStrikeDamageBonus = v);
		subInt(storm, e, "config.bully.storm.storm_stun_ticks", en.stormStunTicks, end.stormStunTicks, v -> en.stormStunTicks = v);
		subInt(storm, e, "config.bully.storm.storm_cooldown_ticks", en.stormCooldownTicks, end.stormCooldownTicks, v -> en.stormCooldownTicks = v);
		subDouble(hole, e, "config.bully.hole.black_hole_range", en.holeRange, end.holeRange, v -> en.holeRange = v);
		subDouble(hole, e, "config.bully.hole.black_hole_radius", en.holeBaseRadius, end.holeBaseRadius, v -> en.holeBaseRadius = v);
		subDouble(hole, e, "config.bully.hole.black_hole_charged_radius_bonus", en.holeChargedRadiusBonus, end.holeChargedRadiusBonus, v -> en.holeChargedRadiusBonus = v);
		subFloat(hole, e, "config.bully.hole.black_hole_seconds", en.holeSeconds, end.holeSeconds, v -> en.holeSeconds = v);
		subDouble(hole, e, "config.bully.hole.black_hole_pull_strength", en.holePullStrength, end.holePullStrength, v -> en.holePullStrength = v);
		subDouble(hole, e, "config.bully.hole.black_hole_fling_speed", en.holeFlingSpeed, end.holeFlingSpeed, v -> en.holeFlingSpeed = v);
		subFloat(hole, e, "config.bully.hole.black_hole_damage", en.holeBaseDamage, end.holeBaseDamage, v -> en.holeBaseDamage = v);
		subFloat(hole, e, "config.bully.hole.black_hole_charged_damage_bonus", en.holeChargedDamageBonus, end.holeChargedDamageBonus, v -> en.holeChargedDamageBonus = v);
		subInt(hole, e, "config.bully.hole.black_hole_cooldown_ticks", en.holeCooldownTicks, end.holeCooldownTicks, v -> en.holeCooldownTicks = v);
		subDouble(shadow, e, "config.bully.shadow.shadow_step_min_distance_shortest_charge", en.shadowMinDistance, end.shadowMinDistance, v -> en.shadowMinDistance = v);
		subDouble(shadow, e, "config.bully.shadow.shadow_step_max_distance_full_charge", en.shadowMaxDistance, end.shadowMaxDistance, v -> en.shadowMaxDistance = v);
		subInt(shadow, e, "config.bully.shadow.shadow_step_cooldown_ticks", en.shadowCooldownTicks, end.shadowCooldownTicks, v -> en.shadowCooldownTicks = v);
		for (SubCategoryBuilder spell : new SubCategoryBuilder[] {wandGeneral, ember, frost, life, storm, hole, shadow}) {
			wand.addEntry(spell.setExpanded(false).build());
		}

		builder.setSavingRunnable(() -> {
			BullyConfig.save();
			SwordCoating.reload();
			MagicWandItem.applyConfig();
		});
		return builder.build();
	}

	private static void subInt(SubCategoryBuilder sub, ConfigEntryBuilder e, String key, int current, int def, IntConsumer save) {
		sub.add(e.startIntField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save::accept).build());
	}

	private static void subFloat(SubCategoryBuilder sub, ConfigEntryBuilder e, String key, float current, float def, Consumer<Float> save) {
		sub.add(e.startFloatField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void subDouble(SubCategoryBuilder sub, ConfigEntryBuilder e, String key, double current, double def, Consumer<Double> save) {
		sub.add(e.startDoubleField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void addInt(ConfigCategory cat, ConfigEntryBuilder e, String key, int current, int def, IntConsumer save) {
		cat.addEntry(e.startIntField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save::accept).build());
	}

	private static void addFloat(ConfigCategory cat, ConfigEntryBuilder e, String key, float current, float def, Consumer<Float> save) {
		cat.addEntry(e.startFloatField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void addDouble(ConfigCategory cat, ConfigEntryBuilder e, String key, double current, double def, Consumer<Double> save) {
		cat.addEntry(e.startDoubleField(Component.translatable(key), current).setDefaultValue(def).setSaveConsumer(save).build());
	}
}
