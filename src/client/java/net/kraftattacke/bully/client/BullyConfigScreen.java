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
				.setTitle(Component.literal("Bully"));
		ConfigEntryBuilder e = builder.entryBuilder();

		ConfigCategory general = builder.getOrCreateCategory(Component.literal("General"));
		general.addEntry(e.startBooleanToggle(Component.literal("Bully menu enabled"), cfg.bullyMenuEnabled)
				.setDefaultValue(def.bullyMenuEnabled)
				.setTooltip(Component.literal("Dupe + command menu (keybind \"Debugger\"). Off by default. On a server, only the server's config counts."))
				.setSaveConsumer(v -> cfg.bullyMenuEnabled = v).build());
		general.addEntry(e.startBooleanToggle(Component.literal("Utility menu enabled"), cfg.utilityMenuEnabled)
				.setDefaultValue(def.utilityMenuEnabled)
				.setTooltip(Component.literal("Portable workbenches menu (keybind \"Utility Menu\"). On by default."))
				.setSaveConsumer(v -> cfg.utilityMenuEnabled = v).build());
		addFloat(general, e, "Portable anvil degrade use fraction", cfg.portable.anvilDegradeUseFraction, def.portable.anvilDegradeUseFraction, v -> cfg.portable.anvilDegradeUseFraction = v);

		ConfigCategory visuals = builder.getOrCreateCategory(Component.literal("Visuals"));
		visuals.addEntry(e.startBooleanToggle(Component.literal("Screen shake"), cfg.visuals.screenShake)
				.setDefaultValue(def.visuals.screenShake)
				.setTooltip(Component.literal("Camera shake when the Fallen Seraph lands a big hit. Client only."))
				.setSaveConsumer(v -> cfg.visuals.screenShake = v).build());

		visuals.addEntry(e.startBooleanToggle(Component.literal("Spell bloom"), cfg.visuals.bloom)
				.setDefaultValue(def.visuals.bloom)
				.setTooltip(Component.literal("Soft glow around bright spell effects. Off = cheaper halo sprites only. Client only."))
				.setSaveConsumer(v -> cfg.visuals.bloom = v).build());
		visuals.addEntry(e.startBooleanToggle(Component.literal("Impact frames (flashing)"), cfg.visuals.impactFrames)
				.setDefaultValue(def.visuals.impactFrames)
				.setTooltip(Component.literal("The decisive hit of a fully charged spell flashes: two inverted frames, then a white flash. Turn off if flashing bothers you. Client only."))
				.setSaveConsumer(v -> cfg.visuals.impactFrames = v).build());

		addFloat(visuals, e, "Magic circle hold time (seconds)", cfg.visuals.circleHoldSeconds, def.visuals.circleHoldSeconds, v -> cfg.visuals.circleHoldSeconds = v);
		visuals.addEntry(e.startBooleanToggle(Component.literal("3D scythe models"), cfg.visuals.scythe3d)
				.setDefaultValue(def.visuals.scythe3d)
				.setTooltip(Component.literal("On = scythes are shown as 3D models in hand, off = classic 2D sprites. Client only: only you see your choice, also on servers. Inventory always shows the sprite."))
				.setSaveConsumer(v -> cfg.visuals.scythe3d = v).build());

		ConfigCategory features = builder.getOrCreateCategory(Component.literal("Content on/off"));
		features.addEntry(e.startBooleanToggle(Component.literal("Mace Guard enchantment"), cfg.features.maceGuard).setDefaultValue(def.features.maceGuard).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.maceGuard = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Pull enchantment"), cfg.features.pull).setDefaultValue(def.features.pull).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.pull = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Hunger Leech enchantment"), cfg.features.hungerLeech).setDefaultValue(def.features.hungerLeech).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.hungerLeech = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Elytra Boost enchantment"), cfg.features.elytraBoost).setDefaultValue(def.features.elytraBoost).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.elytraBoost = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Grievous Wounds potions"), cfg.features.grievousWoundsPotions).setDefaultValue(def.features.grievousWoundsPotions).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.grievousWoundsPotions = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Scythes"), cfg.features.scythes).setDefaultValue(def.features.scythes).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.scythes = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Sword Coating"), cfg.features.swordCoating).setDefaultValue(def.features.swordCoating).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.swordCoating = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Magic Wand"), cfg.features.magicWand).setDefaultValue(def.features.magicWand).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.magicWand = v).build());
		features.addEntry(e.startBooleanToggle(Component.literal("Seraph Bow"), cfg.features.seraphBow).setDefaultValue(def.features.seraphBow).setTooltip(Component.literal("Off = cannot be obtained (existing items do nothing). Restart needed for recipes.")).setSaveConsumer(v -> cfg.features.seraphBow = v).build());
		addInt(features, e, "Elytra Boost cooldown lvl 1 (s)", cfg.elytraBoost.cooldownSecondsLevel1, def.elytraBoost.cooldownSecondsLevel1, v -> cfg.elytraBoost.cooldownSecondsLevel1 = v);
		addInt(features, e, "Elytra Boost cooldown lvl 2 (s)", cfg.elytraBoost.cooldownSecondsLevel2, def.elytraBoost.cooldownSecondsLevel2, v -> cfg.elytraBoost.cooldownSecondsLevel2 = v);
		addInt(features, e, "Elytra Boost cooldown lvl 3 (s)", cfg.elytraBoost.cooldownSecondsLevel3, def.elytraBoost.cooldownSecondsLevel3, v -> cfg.elytraBoost.cooldownSecondsLevel3 = v);

		ConfigCategory coating = builder.getOrCreateCategory(Component.literal("Sword Coating"));
		addInt(coating, e, "Hits per potion", cfg.swordCoating.hitsPerPotion, def.swordCoating.hitsPerPotion, v -> cfg.swordCoating.hitsPerPotion = v);
		addFloat(coating, e, "Duration scale", cfg.swordCoating.durationScale, def.swordCoating.durationScale, v -> cfg.swordCoating.durationScale = v);
		addInt(coating, e, "Anvil cost", cfg.swordCoating.anvilCost, def.swordCoating.anvilCost, v -> cfg.swordCoating.anvilCost = v);
		addInt(coating, e, "Instant hits per potion", cfg.swordCoating.instantHitsPerPotion, def.swordCoating.instantHitsPerPotion, v -> cfg.swordCoating.instantHitsPerPotion = v);
		addDouble(coating, e, "Instant effect scale", cfg.swordCoating.instantEffectScale, def.swordCoating.instantEffectScale, v -> cfg.swordCoating.instantEffectScale = v);

		ConfigCategory wand = builder.getOrCreateCategory(Component.literal("Spells"));
		SubCategoryBuilder wandGeneral = e.startSubCategory(Component.literal("General (charging and spell set)"));
		subInt(wandGeneral, e, "Min charge ticks", cfg.magicWand.minChargeTicks, def.magicWand.minChargeTicks, v -> cfg.magicWand.minChargeTicks = v);
		subInt(wandGeneral, e, "Full charge ticks", cfg.magicWand.fullChargeTicks, def.magicWand.fullChargeTicks, v -> cfg.magicWand.fullChargeTicks = v);
		subInt(wandGeneral, e, "Charge step ticks", cfg.magicWand.chargeStepTicks, def.magicWand.chargeStepTicks, v -> cfg.magicWand.chargeStepTicks = v);
		wandGeneral.add(e.startSelector(Component.literal("Spell set"), new String[] {"enhanced", "classic"}, cfg.magicWand.spellSet)
				.setDefaultValue(def.magicWand.spellSet)
				.setNameProvider(v -> Component.literal(v.equals("classic") ? "Classic (original 3 spells)" : "Enhanced (improved + 3 new spells)"))
				.setTooltip(Component.literal("Classic = the original Ember Lance, Frost Burst and Life Bloom, unchanged. Enhanced = improved versions plus Storm, Black Hole and Shadow Step. On a server, the server's config counts."))
				.setSaveConsumer(v -> cfg.magicWand.spellSet = v).build());

		var el = cfg.magicWand.emberLance;
		var eld = def.magicWand.emberLance;
		SubCategoryBuilder ember = e.startSubCategory(Component.literal("Ember Lance"));
		subDouble(ember, e, "Base range", el.baseRange, eld.baseRange, v -> el.baseRange = v);
		subDouble(ember, e, "Charged range bonus", el.chargedRangeBonus, eld.chargedRangeBonus, v -> el.chargedRangeBonus = v);
		subFloat(ember, e, "Base damage", el.baseDamage, eld.baseDamage, v -> el.baseDamage = v);
		subFloat(ember, e, "Charged damage bonus", el.chargedDamageBonus, eld.chargedDamageBonus, v -> el.chargedDamageBonus = v);
		subFloat(ember, e, "Base fire seconds", el.baseFireSeconds, eld.baseFireSeconds, v -> el.baseFireSeconds = v);
		subFloat(ember, e, "Charged fire seconds bonus", el.chargedFireSecondsBonus, eld.chargedFireSecondsBonus, v -> el.chargedFireSecondsBonus = v);
		subInt(ember, e, "Cooldown ticks", el.cooldownTicks, eld.cooldownTicks, v -> el.cooldownTicks = v);
		subInt(ember, e, "Shield burn base damage", el.shieldBurnBaseDamage, eld.shieldBurnBaseDamage, v -> el.shieldBurnBaseDamage = v);
		subInt(ember, e, "Shield burn charged damage bonus", el.shieldBurnChargedDamageBonus, eld.shieldBurnChargedDamageBonus, v -> el.shieldBurnChargedDamageBonus = v);
		subInt(ember, e, "Shield stun base ticks", el.shieldStunBaseTicks, eld.shieldStunBaseTicks, v -> el.shieldStunBaseTicks = v);
		subInt(ember, e, "Shield stun charged ticks bonus", el.shieldStunChargedTicksBonus, eld.shieldStunChargedTicksBonus, v -> el.shieldStunChargedTicksBonus = v);

		var fb = cfg.magicWand.frostBurst;
		var fbd = def.magicWand.frostBurst;
		SubCategoryBuilder frost = e.startSubCategory(Component.literal("Frost Burst"));
		subDouble(frost, e, "Base range", fb.baseRange, fbd.baseRange, v -> fb.baseRange = v);
		subDouble(frost, e, "Charged range bonus", fb.chargedRangeBonus, fbd.chargedRangeBonus, v -> fb.chargedRangeBonus = v);
		subDouble(frost, e, "Base radius", fb.baseRadius, fbd.baseRadius, v -> fb.baseRadius = v);
		subDouble(frost, e, "Charged radius bonus", fb.chargedRadiusBonus, fbd.chargedRadiusBonus, v -> fb.chargedRadiusBonus = v);
		subFloat(frost, e, "Base damage", fb.baseDamage, fbd.baseDamage, v -> fb.baseDamage = v);
		subFloat(frost, e, "Charged damage bonus", fb.chargedDamageBonus, fbd.chargedDamageBonus, v -> fb.chargedDamageBonus = v);
		subInt(frost, e, "Cooldown ticks", fb.cooldownTicks, fbd.cooldownTicks, v -> fb.cooldownTicks = v);
		subFloat(frost, e, "Slowness seconds", fb.slownessSeconds, fbd.slownessSeconds, v -> fb.slownessSeconds = v);
		subFloat(frost, e, "Charged slowness seconds bonus", fb.chargedSlownessSecondsBonus, fbd.chargedSlownessSecondsBonus, v -> fb.chargedSlownessSecondsBonus = v);

		var lb = cfg.magicWand.lifeBloom;
		var lbd = def.magicWand.lifeBloom;
		SubCategoryBuilder life = e.startSubCategory(Component.literal("Life Bloom"));
		subDouble(life, e, "Base range", lb.baseRange, lbd.baseRange, v -> lb.baseRange = v);
		subDouble(life, e, "Charged range bonus", lb.chargedRangeBonus, lbd.chargedRangeBonus, v -> lb.chargedRangeBonus = v);
		subDouble(life, e, "Base radius", lb.baseRadius, lbd.baseRadius, v -> lb.baseRadius = v);
		subDouble(life, e, "Charged radius bonus", lb.chargedRadiusBonus, lbd.chargedRadiusBonus, v -> lb.chargedRadiusBonus = v);
		subFloat(life, e, "Self heal", lb.selfHeal, lbd.selfHeal, v -> lb.selfHeal = v);
		subFloat(life, e, "Charged self heal bonus", lb.chargedSelfHealBonus, lbd.chargedSelfHealBonus, v -> lb.chargedSelfHealBonus = v);
		subFloat(life, e, "Ally heal", lb.allyHeal, lbd.allyHeal, v -> lb.allyHeal = v);
		subFloat(life, e, "Charged ally heal bonus", lb.chargedAllyHealBonus, lbd.chargedAllyHealBonus, v -> lb.chargedAllyHealBonus = v);
		subFloat(life, e, "Hostile damage", lb.hostileDamage, lbd.hostileDamage, v -> lb.hostileDamage = v);
		subFloat(life, e, "Charged hostile damage bonus", lb.chargedHostileDamageBonus, lbd.chargedHostileDamageBonus, v -> lb.chargedHostileDamageBonus = v);
		subInt(life, e, "Cooldown ticks", lb.cooldownTicks, lbd.cooldownTicks, v -> lb.cooldownTicks = v);
		subFloat(life, e, "Saturation seconds", lb.saturationSeconds, lbd.saturationSeconds, v -> lb.saturationSeconds = v);
		subFloat(life, e, "Charged saturation seconds bonus", lb.chargedSaturationSecondsBonus, lbd.chargedSaturationSecondsBonus, v -> lb.chargedSaturationSecondsBonus = v);
		subFloat(life, e, "Regen seconds", lb.regenSeconds, lbd.regenSeconds, v -> lb.regenSeconds = v);
		subFloat(life, e, "Charged regen seconds bonus", lb.chargedRegenSecondsBonus, lbd.chargedRegenSecondsBonus, v -> lb.chargedRegenSecondsBonus = v);
		subFloat(life, e, "Absorption seconds", lb.absorptionSeconds, lbd.absorptionSeconds, v -> lb.absorptionSeconds = v);
		subFloat(life, e, "Charged absorption seconds bonus", lb.chargedAbsorptionSecondsBonus, lbd.chargedAbsorptionSecondsBonus, v -> lb.chargedAbsorptionSecondsBonus = v);
		subFloat(life, e, "Poison seconds", lb.poisonSeconds, lbd.poisonSeconds, v -> lb.poisonSeconds = v);
		subFloat(life, e, "Charged poison seconds bonus", lb.chargedPoisonSecondsBonus, lbd.chargedPoisonSecondsBonus, v -> lb.chargedPoisonSecondsBonus = v);
		subFloat(life, e, "Wither seconds", lb.witherSeconds, lbd.witherSeconds, v -> lb.witherSeconds = v);
		subFloat(life, e, "Charged wither seconds bonus", lb.chargedWitherSecondsBonus, lbd.chargedWitherSecondsBonus, v -> lb.chargedWitherSecondsBonus = v);
		subFloat(life, e, "Darkness seconds", lb.darknessSeconds, lbd.darknessSeconds, v -> lb.darknessSeconds = v);
		subFloat(life, e, "Charged darkness seconds bonus", lb.chargedDarknessSecondsBonus, lbd.chargedDarknessSecondsBonus, v -> lb.chargedDarknessSecondsBonus = v);
		subFloat(life, e, "Grievous Wounds seconds", lb.grievousWoundsSeconds, lbd.grievousWoundsSeconds, v -> lb.grievousWoundsSeconds = v);
		subFloat(life, e, "Charged Grievous Wounds seconds bonus", lb.chargedGrievousWoundsSecondsBonus, lbd.chargedGrievousWoundsSecondsBonus, v -> lb.chargedGrievousWoundsSecondsBonus = v);
		subFloat(life, e, "Weakness seconds", lb.weaknessSeconds, lbd.weaknessSeconds, v -> lb.weaknessSeconds = v);
		subFloat(life, e, "Charged weakness seconds bonus", lb.chargedWeaknessSecondsBonus, lbd.chargedWeaknessSecondsBonus, v -> lb.chargedWeaknessSecondsBonus = v);

		var en = cfg.magicWand.enhanced;
		var end = def.magicWand.enhanced;
		SubCategoryBuilder storm = e.startSubCategory(Component.literal("Storm"));
		SubCategoryBuilder hole = e.startSubCategory(Component.literal("Black Hole"));
		SubCategoryBuilder shadow = e.startSubCategory(Component.literal("Shadow Step"));
		subDouble(ember, e, "Ember: blast radius", en.emberBlastRadius, end.emberBlastRadius, v -> en.emberBlastRadius = v);
		subDouble(ember, e, "Ember: charged blast radius bonus", en.emberChargedBlastRadiusBonus, end.emberChargedBlastRadiusBonus, v -> en.emberChargedBlastRadiusBonus = v);
		subDouble(ember, e, "Ember: knockback", en.emberKnockback, end.emberKnockback, v -> en.emberKnockback = v);
		subFloat(frost, e, "Frost: field seconds", en.frostFieldSeconds, end.frostFieldSeconds, v -> en.frostFieldSeconds = v);
		subFloat(frost, e, "Frost: charged field seconds bonus", en.frostChargedFieldSecondsBonus, end.frostChargedFieldSecondsBonus, v -> en.frostChargedFieldSecondsBonus = v);
		subInt(frost, e, "Frost: slowness level in field", en.frostFieldSlownessLevel, end.frostFieldSlownessLevel, v -> en.frostFieldSlownessLevel = v);
		subFloat(frost, e, "Frost: shatter damage", en.frostShatterDamage, end.frostShatterDamage, v -> en.frostShatterDamage = v);
		subFloat(life, e, "Bloom: zone seconds", en.bloomZoneSeconds, end.bloomZoneSeconds, v -> en.bloomZoneSeconds = v);
		subFloat(life, e, "Bloom: charged zone seconds bonus", en.bloomChargedZoneSecondsBonus, end.bloomChargedZoneSecondsBonus, v -> en.bloomChargedZoneSecondsBonus = v);
		subFloat(life, e, "Bloom: heal per second", en.bloomHealPerSecond, end.bloomHealPerSecond, v -> en.bloomHealPerSecond = v);
		subFloat(life, e, "Bloom: charged heal per second bonus", en.bloomChargedHealPerSecondBonus, end.bloomChargedHealPerSecondBonus, v -> en.bloomChargedHealPerSecondBonus = v);
		subFloat(life, e, "Bloom: hostile damage per second", en.bloomHostileDamagePerSecond, end.bloomHostileDamagePerSecond, v -> en.bloomHostileDamagePerSecond = v);
		subDouble(storm, e, "Storm: range", en.stormRange, end.stormRange, v -> en.stormRange = v);
		subDouble(storm, e, "Storm: hit radius of each bolt", en.stormHitRadius, end.stormHitRadius, v -> en.stormHitRadius = v);
		subDouble(storm, e, "Storm: radius", en.stormBaseRadius, end.stormBaseRadius, v -> en.stormBaseRadius = v);
		subDouble(storm, e, "Storm: charged radius bonus", en.stormChargedRadiusBonus, end.stormChargedRadiusBonus, v -> en.stormChargedRadiusBonus = v);
		subInt(storm, e, "Storm: strikes", en.stormBaseStrikes, end.stormBaseStrikes, v -> en.stormBaseStrikes = v);
		subInt(storm, e, "Storm: charged strikes bonus", en.stormChargedStrikesBonus, end.stormChargedStrikesBonus, v -> en.stormChargedStrikesBonus = v);
		subFloat(storm, e, "Storm: damage per strike", en.stormStrikeDamage, end.stormStrikeDamage, v -> en.stormStrikeDamage = v);
		subFloat(storm, e, "Storm: charged damage bonus", en.stormChargedStrikeDamageBonus, end.stormChargedStrikeDamageBonus, v -> en.stormChargedStrikeDamageBonus = v);
		subInt(storm, e, "Storm: stun ticks", en.stormStunTicks, end.stormStunTicks, v -> en.stormStunTicks = v);
		subInt(storm, e, "Storm: cooldown ticks", en.stormCooldownTicks, end.stormCooldownTicks, v -> en.stormCooldownTicks = v);
		subDouble(hole, e, "Black Hole: range", en.holeRange, end.holeRange, v -> en.holeRange = v);
		subDouble(hole, e, "Black Hole: radius", en.holeBaseRadius, end.holeBaseRadius, v -> en.holeBaseRadius = v);
		subDouble(hole, e, "Black Hole: charged radius bonus", en.holeChargedRadiusBonus, end.holeChargedRadiusBonus, v -> en.holeChargedRadiusBonus = v);
		subFloat(hole, e, "Black Hole: seconds", en.holeSeconds, end.holeSeconds, v -> en.holeSeconds = v);
		subDouble(hole, e, "Black Hole: pull strength", en.holePullStrength, end.holePullStrength, v -> en.holePullStrength = v);
		subDouble(hole, e, "Black Hole: fling speed", en.holeFlingSpeed, end.holeFlingSpeed, v -> en.holeFlingSpeed = v);
		subFloat(hole, e, "Black Hole: damage", en.holeBaseDamage, end.holeBaseDamage, v -> en.holeBaseDamage = v);
		subFloat(hole, e, "Black Hole: charged damage bonus", en.holeChargedDamageBonus, end.holeChargedDamageBonus, v -> en.holeChargedDamageBonus = v);
		subInt(hole, e, "Black Hole: cooldown ticks", en.holeCooldownTicks, end.holeCooldownTicks, v -> en.holeCooldownTicks = v);
		subDouble(shadow, e, "Shadow Step: min distance (shortest charge)", en.shadowMinDistance, end.shadowMinDistance, v -> en.shadowMinDistance = v);
		subDouble(shadow, e, "Shadow Step: max distance (full charge)", en.shadowMaxDistance, end.shadowMaxDistance, v -> en.shadowMaxDistance = v);
		subInt(shadow, e, "Shadow Step: cooldown ticks", en.shadowCooldownTicks, end.shadowCooldownTicks, v -> en.shadowCooldownTicks = v);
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

	private static void subInt(SubCategoryBuilder sub, ConfigEntryBuilder e, String label, int current, int def, IntConsumer save) {
		sub.add(e.startIntField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save::accept).build());
	}

	private static void subFloat(SubCategoryBuilder sub, ConfigEntryBuilder e, String label, float current, float def, Consumer<Float> save) {
		sub.add(e.startFloatField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void subDouble(SubCategoryBuilder sub, ConfigEntryBuilder e, String label, double current, double def, Consumer<Double> save) {
		sub.add(e.startDoubleField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void addInt(ConfigCategory cat, ConfigEntryBuilder e, String label, int current, int def, IntConsumer save) {
		cat.addEntry(e.startIntField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save::accept).build());
	}

	private static void addFloat(ConfigCategory cat, ConfigEntryBuilder e, String label, float current, float def, Consumer<Float> save) {
		cat.addEntry(e.startFloatField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save).build());
	}

	private static void addDouble(ConfigCategory cat, ConfigEntryBuilder e, String label, double current, double def, Consumer<Double> save) {
		cat.addEntry(e.startDoubleField(Component.literal(label), current).setDefaultValue(def).setSaveConsumer(save).build());
	}
}
