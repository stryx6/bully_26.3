package net.kraftattacke.bully.enchantment;

import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.kraftattacke.bully.Bully;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.Items;

public final class ModEnchantments {
	public static Holder<Enchantment> MACE_GUARD;
	public static final ResourceKey<Enchantment> MACE_GUARD_KEY = ResourceKey.create(
			Registries.ENCHANTMENT,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "mace_guard")
	);

	public static final ResourceKey<Enchantment> PULL_KEY = ResourceKey.create(
			Registries.ENCHANTMENT,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "pull")
	);

	public static final ResourceKey<Enchantment> HUNGER_LEECH_KEY = ResourceKey.create(
			Registries.ENCHANTMENT,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "hunger_leech")
	);

	public static final ResourceKey<Enchantment> ELYTRA_BOOST_KEY = ResourceKey.create(
			Registries.ENCHANTMENT,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "elytra_boost")
	);

	/** True for a Bully enchantment switched off in config/bully.json. */
	public static boolean isDisabled(Holder<Enchantment> enchantment) {
		return enchantment.unwrapKey()
				.map(key -> key.identifier().getNamespace().equals(Bully.MOD_ID)
						&& !net.kraftattacke.bully.config.BullyConfig.get().features.isEnabled(key.identifier().getPath()))
				.orElse(false);
	}

	/** Crossbows accept these from books, commands and random loot, never from the enchanting table or as mob gear. */
	public static void registerCrossbowEnchantments() {
		EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, stack, context) ->
				context == net.fabricmc.fabric.api.item.v1.EnchantingContext.ACCEPTABLE
						&& stack.is(Items.CROSSBOW)
						&& (enchantment.is(Enchantments.FLAME) || enchantment.is(Enchantments.INFINITY)
								|| enchantment.is(Enchantments.POWER))
						? TriState.TRUE : TriState.DEFAULT);
	}

	private ModEnchantments() {
	}

	public static Holder.Reference<Enchantment> getMaceGuard(RegistryAccess registryAccess) {
		HolderGetter<Enchantment> enchantments = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
		return enchantments.getOrThrow(MACE_GUARD_KEY);
	}

	/** Mace Guard levels summed over all four armor pieces (max 16). */
	public static int getTotalMaceGuardLevel(LivingEntity entity) {
		Holder.Reference<Enchantment> maceGuard = getMaceGuard(entity.level().registryAccess());
		int total = 0;
		for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			total += EnchantmentHelper.getItemEnchantmentLevel(maceGuard, entity.getItemBySlot(slot));
		}
		return total;
	}

	public static Holder.Reference<Enchantment> getPull(RegistryAccess registryAccess) {
		HolderGetter<Enchantment> enchantments = registryAccess.lookupOrThrow(Registries.ENCHANTMENT);
		return enchantments.getOrThrow(PULL_KEY);
	}
}
