package net.kraftattacke.bully;

import net.kraftattacke.bully.block.ModBlocks;
import net.kraftattacke.bully.effect.ModEffects;
import net.kraftattacke.bully.item.SwordCoating;
import net.kraftattacke.bully.item.ModItems;
import net.kraftattacke.bully.item.ModTools;
import net.kraftattacke.bully.network.ModNetworking;
import net.kraftattacke.bully.villager.ModVillagers;
import net.fabricmc.api.ModInitializer;
import net.kraftattacke.bully.event.AttackEvents;
import net.kraftattacke.bully.event.MagicWandLightEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Bully implements ModInitializer {
	public static final String MOD_ID = "bully";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		net.kraftattacke.bully.config.BullyConfig.load();
		net.kraftattacke.bully.config.FeatureCondition.register();
		net.kraftattacke.bully.item.MagicWandItem.applyConfig();
		net.kraftattacke.bully.enchantment.ElytraBoost.register();
		net.kraftattacke.bully.enchantment.ModEnchantments.registerCrossbowEnchantments();
		net.kraftattacke.bully.utilitymenu.UtilityMenus.register();
		net.kraftattacke.bully.portable.PortableStations.register();
		ModNetworking.register();
		net.kraftattacke.bully.entity.SpellFxEntity.register();
		net.kraftattacke.bully.entity.EmberBoltEntity.register();
		net.kraftattacke.bully.entity.VaelithEntity.register();
		net.kraftattacke.bully.entity.ThornedHuskEntity.register();
		net.kraftattacke.bully.entity.SculkGolemEntity.register();
		net.kraftattacke.bully.entity.RiftShulkerEntity.register();
		net.kraftattacke.bully.entity.FangRavagerEntity.register();
		net.kraftattacke.bully.entity.CrownedBruteEntity.register();
		net.kraftattacke.bully.entity.SeraphArrow.register();
		net.kraftattacke.bully.entity.attack.SeraphAttackEntities.register();
		ModSounds.register();
		ModParticles.register();
		ModBlocks.registerModBlocks();
		net.kraftattacke.bully.block.SeraphAltarBlockEntity.register();
		ModItems.registerItemGroups();
		ModItems.register();
		ModTools.register();
		ModEffects.register();
		SwordCoating.register();
		ModVillagers.register();
		AttackEvents.register();
		MagicWandLightEvents.register();
		net.kraftattacke.bully.item.ElementalReactions.register();
		net.kraftattacke.bully.entity.SeraphLights.register();
		net.kraftattacke.bully.command.ModCommands.register();
		net.kraftattacke.bully.item.WandStyles.register();
		net.kraftattacke.bully.item.WandModes.register();
		net.kraftattacke.bully.item.SpellZones.register();
		net.kraftattacke.bully.item.WandRunes.register();
		net.kraftattacke.bully.worldgen.CelestialRuins.register();
		net.kraftattacke.bully.worldgen.ThornGrove.register();
		net.kraftattacke.bully.worldgen.GiantSkull.register();
		net.kraftattacke.bully.worldgen.RuinedThroneHall.register();
		net.kraftattacke.bully.worldgen.EchoShrine.register();
		net.kraftattacke.bully.worldgen.RiftScar.register();

		LOGGER.info("Bully initialized");
	}
}
