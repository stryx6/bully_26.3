package net.kraftattacke.bully.item;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.block.ModBlocks;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs {
	public static final CreativeModeTab BULLY_ITEMS = Registry.register(
			BuiltInRegistries.CREATIVE_MODE_TAB,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "bully_items"),
			CreativeModeTab.builder(CreativeModeTab.Row.BOTTOM, 0)
					.title(Component.translatable("itemGroup.bully.bully_items"))
					.icon(() -> new ItemStack(ModItems.ANTIMATTER))
					.displayItems((parameters, output) -> {
						addAntimatterSection(output);
						addTier(output, ModItems.AETHERALD, ModTools.AETHERALD,
								ModItems.AETHERALD_HELMET,
								ModItems.AETHERALD_CHESTPLATE,
								ModItems.AETHERALD_LEGGINGS,
								ModItems.AETHERALD_BOOTS);
						addTier(output, ModItems.AURELITH, ModTools.AURELITH,
								ModItems.AURELITH_HELMET,
								ModItems.AURELITH_CHESTPLATE,
								ModItems.AURELITH_LEGGINGS,
								ModItems.AURELITH_BOOTS);
						addTier(output, ModItems.AMBRION, ModTools.AMBRION,
								ModItems.AMBRION_HELMET,
								ModItems.AMBRION_CHESTPLATE,
								ModItems.AMBRION_LEGGINGS,
								ModItems.AMBRION_BOOTS);
						addTier(output, ModItems.PULSYTH, ModTools.PULSYTH,
								ModItems.PULSYTH_HELMET,
								ModItems.PULSYTH_CHESTPLATE,
								ModItems.PULSYTH_LEGGINGS,
								ModItems.PULSYTH_BOOTS);
						addTier(output, ModItems.MYSTRALITE, ModTools.MYSTRALITE,
								ModItems.MYSTRALITE_HELMET,
								ModItems.MYSTRALITE_CHESTPLATE,
								ModItems.MYSTRALITE_LEGGINGS,
								ModItems.MYSTRALITE_BOOTS);
						addTier(output, ModItems.AZURITH, ModTools.AZURITH,
								ModItems.AZURITH_HELMET,
								ModItems.AZURITH_CHESTPLATE,
								ModItems.AZURITH_LEGGINGS,
								ModItems.AZURITH_BOOTS);
						addTier(output, ModItems.NOCTYST, ModTools.NOCTYST,
								ModItems.NOCTYST_HELMET,
								ModItems.NOCTYST_CHESTPLATE,
								ModItems.NOCTYST_LEGGINGS,
								ModItems.NOCTYST_BOOTS);
						addEnchantBooksAndPotions(parameters, output);
						output.accept(ModItems.MUSIC_DISC_ATTACK);
						output.accept(ModItems.MUSIC_DISC_ELDERWOOD);
						output.accept(ModItems.MUSIC_DISC_EVERMERE);
						output.accept(ModItems.MUSIC_DISC_FORGOTTEN_TALE);
						output.accept(ModItems.MUSIC_DISC_ONRYO);
						output.accept(ModItems.MUSIC_DISC_SHADOWROOT);
						output.accept(ModItems.MUSIC_DISC_SILVERROAD);
						output.accept(ModItems.MUSIC_DISC_UNDERTALE);
						output.accept(ModItems.MUSIC_DISC_VAELITH);
						addSkyRuinsBlocks(output);
					})
					.build()
	);

	private ModCreativeTabs() {
	}

	public static void register() {
		// Static initialization performs the registration.
	}

	private static void addEnchantBooksAndPotions(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
		var features = net.kraftattacke.bully.config.BullyConfig.get().features;
		var enchantments = parameters.holders().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
		record Book(net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, int maxLevel, boolean enabled) { }
		for (Book book : new Book[] {
				new Book(net.kraftattacke.bully.enchantment.ModEnchantments.MACE_GUARD_KEY, 4, features.maceGuard),
				new Book(net.kraftattacke.bully.enchantment.ModEnchantments.PULL_KEY, 1, features.pull),
				new Book(net.kraftattacke.bully.enchantment.ModEnchantments.HUNGER_LEECH_KEY, 3, features.hungerLeech),
				new Book(net.kraftattacke.bully.enchantment.ModEnchantments.ELYTRA_BOOST_KEY, 3, features.elytraBoost)}) {
			if (!book.enabled()) continue;
			var holder = enchantments.getOrThrow(book.key());
			for (int level = 1; level <= book.maxLevel(); level++) {
				output.accept(net.minecraft.world.item.enchantment.EnchantmentHelper.createBook(
						new net.minecraft.world.item.enchantment.EnchantmentInstance(holder, level)));
			}
		}
		if (features.grievousWoundsPotions) {
			for (var potion : java.util.List.of(net.kraftattacke.bully.effect.ModEffects.GRIEVOUS_WOUNDS_POTION,
					net.kraftattacke.bully.effect.ModEffects.LONG_GRIEVOUS_WOUNDS_POTION,
					net.kraftattacke.bully.effect.ModEffects.STRONG_GRIEVOUS_WOUNDS_POTION)) {
				for (Item item : new Item[] {net.minecraft.world.item.Items.POTION, net.minecraft.world.item.Items.SPLASH_POTION,
						net.minecraft.world.item.Items.LINGERING_POTION, net.minecraft.world.item.Items.TIPPED_ARROW}) {
					output.accept(net.minecraft.world.item.alchemy.PotionContents.createItemStack(item, potion));
				}
			}
		}
	}

	private static void addSkyRuinsBlocks(CreativeModeTab.Output output) {
		output.accept(ModBlocks.SKY_MARBLE);
		output.accept(ModBlocks.SKY_MARBLE_BRICKS);
		output.accept(ModBlocks.GILDED_SKY_MARBLE);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_BRICKS);
		output.accept(ModBlocks.GILDED_COLUMN_SHAFT);
		output.accept(ModBlocks.CRACKED_SKY_MARBLE_BRICKS);
		output.accept(ModBlocks.MOSSY_SKY_MARBLE_BRICKS);
		output.accept(ModBlocks.OVERGROWN_SKY_MARBLE_BRICKS);
		output.accept(ModBlocks.CHISELED_SKY_MARBLE);
		output.accept(ModBlocks.POLISHED_SKY_MARBLE);
		output.accept(ModBlocks.COLUMN_SHAFT);
		output.accept(ModBlocks.COLUMN_BASE);
		output.accept(ModBlocks.COLUMN_CAPITAL);
		output.accept(ModBlocks.BROKEN_COLUMN);
		output.accept(ModBlocks.ARENA_TILE_LIGHT);
		output.accept(ModBlocks.ARENA_TILE_DARK);
		output.accept(ModBlocks.ARENA_GOLD_INLAY);
		output.accept(ModBlocks.ARENA_TURQUOISE_INLAY);
		output.accept(ModBlocks.ARENA_RUNE_TILE);
		output.accept(ModBlocks.GOLD_TRIM_BLOCK);
		output.accept(ModBlocks.TURQUOISE_CRYSTAL_BLOCK);
		output.accept(ModBlocks.SKY_ROCK);
		output.accept(ModBlocks.SKY_ROCK_MOSSY);
		output.accept(ModBlocks.ROOT_ROCK);
		output.accept(ModBlocks.SKY_MARBLE_STAIRS);
		output.accept(ModBlocks.SKY_MARBLE_SLAB);
		output.accept(ModBlocks.SKY_MARBLE_BRICKS_STAIRS);
		output.accept(ModBlocks.SKY_MARBLE_BRICKS_SLAB);
		output.accept(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_STAIRS);
		output.accept(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB);
		output.accept(ModBlocks.POLISHED_SKY_MARBLE_STAIRS);
		output.accept(ModBlocks.POLISHED_SKY_MARBLE_SLAB);
		output.accept(ModBlocks.GOLD_TRIM_SLAB);
		output.accept(ModBlocks.SKY_MARBLE_BRICKS_WALL);
		output.accept(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_WALL);
		output.accept(ModBlocks.SKY_MARBLE_WALL);
		output.accept(ModBlocks.POLISHED_SKY_MARBLE_WALL);
		output.accept(ModBlocks.CRACKED_SKY_MARBLE_BRICKS_STAIRS);
		output.accept(ModBlocks.CRACKED_SKY_MARBLE_BRICKS_SLAB);
		output.accept(ModBlocks.CRACKED_SKY_MARBLE_BRICKS_WALL);
		output.accept(ModBlocks.OVERGROWN_SKY_MARBLE_BRICKS_STAIRS);
		output.accept(ModBlocks.OVERGROWN_SKY_MARBLE_BRICKS_SLAB);
		output.accept(ModBlocks.OVERGROWN_SKY_MARBLE_BRICKS_WALL);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_STAIRS);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_SLAB);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_WALL);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_BRICKS_STAIRS);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_BRICKS_SLAB);
		output.accept(ModBlocks.GILDED_SKY_MARBLE_BRICKS_WALL);
		output.accept(ModBlocks.GOLD_TRIM_STAIRS);
		output.accept(ModBlocks.GOLD_TRIM_WALL);
		output.accept(ModBlocks.TURQUOISE_CRYSTAL_BLOCK_STAIRS);
		output.accept(ModBlocks.TURQUOISE_CRYSTAL_BLOCK_SLAB);
		output.accept(ModBlocks.SKY_ROCK_STAIRS);
		output.accept(ModBlocks.SKY_ROCK_SLAB);
		output.accept(ModBlocks.SKY_ROCK_WALL);
		output.accept(ModBlocks.SKY_ROCK_MOSSY_STAIRS);
		output.accept(ModBlocks.SKY_ROCK_MOSSY_SLAB);
		output.accept(ModBlocks.SKY_ROCK_MOSSY_WALL);
		output.accept(ModBlocks.ROOT_ROCK_STAIRS);
		output.accept(ModBlocks.ROOT_ROCK_SLAB);
		output.accept(ModBlocks.ROOT_ROCK_WALL);
		output.accept(ModBlocks.ARENA_TILE_LIGHT_STAIRS);
		output.accept(ModBlocks.ARENA_TILE_LIGHT_SLAB);
		output.accept(ModBlocks.ARENA_TILE_DARK_STAIRS);
		output.accept(ModBlocks.ARENA_TILE_DARK_SLAB);
		output.accept(ModBlocks.GOLD_LANTERN);
		output.accept(ModBlocks.GOLD_CHAIN);
		output.accept(ModBlocks.GOLD_TORCH);
		output.accept(ModBlocks.HANGING_IVY);
		output.accept(ModBlocks.SKY_FERN);
		output.accept(ModBlocks.GLOWING_BLOOM);
	}

	private static void addAntimatterSection(CreativeModeTab.Output output) {
		output.accept(ModItems.ANTIMATTER);
		output.accept(ModBlocks.ANTIMATTER_BLOCK);
		output.accept(ModItems.THORN_HEART);
		output.accept(ModItems.FANG_AMBER);
		output.accept(ModItems.CROWN_INGOT);
		output.accept(ModItems.ECHO_CORE);
		output.accept(ModItems.RIFT_CRYSTAL);
		output.accept(ModItems.CROWN_RUNE);
		output.accept(ModItems.FANG_RUNE);
		output.accept(ModItems.THORN_RUNE);
		output.accept(ModItems.ECHO_RUNE);
		output.accept(ModItems.RIFT_RUNE);
		output.accept(ModItems.ROSARIUM_CRYSTAL);
		output.accept(ModBlocks.ROSARIUM_CRYSTAL_BLOCK);
		output.accept(ModItems.LARGE_STICK);
		output.accept(ModItems.DARK_STAR);
		output.accept(ModItems.HALO_SHARD);
		output.accept(ModItems.SERAPH_BOW);
		output.accept(ModItems.MAGIC_CRYSTAL);
		output.accept(ModItems.EMPTY_TRIM_TEMPLATE);
		output.accept(ModItems.ECHO_ARMOR_TRIM_SMITHING_TEMPLATE);
		output.accept(ModItems.RIFT_ARMOR_TRIM_SMITHING_TEMPLATE);
		output.accept(ModItems.CROWN_ARMOR_TRIM_SMITHING_TEMPLATE);
		output.accept(ModItems.FANG_ARMOR_TRIM_SMITHING_TEMPLATE);
		output.accept(ModItems.THORN_ARMOR_TRIM_SMITHING_TEMPLATE);
		output.accept(ModItems.ANTIMATTER_UPGRADE_SMITHING_TEMPLATE);
		output.accept(ModItems.ASCENSION_UPGRADE_SMITHING_TEMPLATE);
		output.accept(ModItems.ARMOR_UPGRADE_SMITHING_TEMPLATE);
		output.accept(ModItems.TOOL_UPGRADE_SMITHING_TEMPLATE);
		if (net.kraftattacke.bully.config.BullyConfig.get().features.magicWand) output.accept(ModItems.MAGIC_WAND);
		output.accept(ModItems.ANTIMATTER_SWORD);
		output.accept(ModItems.ANTIMATTER_PICKAXE);
		output.accept(ModItems.ANTIMATTER_AXE);
		output.accept(ModItems.ANTIMATTER_SHOVEL);
		output.accept(ModItems.ANTIMATTER_HOE);
		if (net.kraftattacke.bully.config.BullyConfig.get().features.scythes) output.accept(ModItems.ANTIMATTER_SCYTHE);
		output.accept(ModItems.ANTIMATTER_SPEAR);

		output.accept(ModItems.ANTIMATTER_ELYTRA);
		output.accept(ModItems.ANTIMATTER_HELMET);
		output.accept(ModItems.ANTIMATTER_CHESTPLATE);
		output.accept(ModItems.ANTIMATTER_LEGGINGS);
		output.accept(ModItems.ANTIMATTER_BOOTS);
	}

	private static void addTier(
			CreativeModeTab.Output output,
			Item material,
			ModTools.MaterialToolSet tools,
			Item helmet,
			Item chestplate,
			Item leggings,
			Item boots
	) {
		output.accept(material);
		output.accept(tools.sword());
		output.accept(tools.pickaxe());
		output.accept(tools.axe());
		output.accept(tools.shovel());
		output.accept(tools.hoe());
		if (net.kraftattacke.bully.config.BullyConfig.get().features.scythes) output.accept(tools.scythe());
		output.accept(tools.spear());
		output.accept(helmet);
		output.accept(chestplate);
		output.accept(leggings);
		output.accept(boots);
	}
}
