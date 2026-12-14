package net.kraftattacke.bully.block;

import java.util.function.Function;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.ModParticles;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;

public class ModBlocks {
	public static final Block ANTIMATTER_BLOCK = registerBlock(
			"antimatter_block",
			Block::new,
			BlockBehaviour.Properties.of().strength(4.0F).requiresCorrectToolForDrops().sound(SoundType.NETHERITE_BLOCK)
	);
	public static final Block SERAPH_ALTAR = registerBlock(
			"seraph_altar",
			SeraphAltarBlock::new,
			BlockBehaviour.Properties.of().strength(50.0F, 3600000.0F).sound(SoundType.STONE).noLootTable().lightLevel(s -> 7).noOcclusion()
	);
	public static final Block ROSARIUM_CRYSTAL_BLOCK = registerBlock(
			"rosarium_crystal_block",
			Block::new,
			BlockBehaviour.Properties.of().strength(1.5F).requiresCorrectToolForDrops().sound(SoundType.AMETHYST)
	);

	// --- Himmelruine (Sky Ruins) building blocks ---
	public static final Block SKY_MARBLE = registerBlock("sky_marble", Block::new, ruinStone());
	public static final Block SKY_MARBLE_BRICKS = registerBlock("sky_marble_bricks", Block::new, ruinStone());
	public static final Block GILDED_SKY_MARBLE = registerBlock("gilded_sky_marble", Block::new, ruinStone());
	public static final Block GILDED_SKY_MARBLE_BRICKS = registerBlock("gilded_sky_marble_bricks", Block::new, ruinStone());
	public static final Block GILDED_COLUMN_SHAFT = registerBlock("gilded_column_shaft", RotatedPillarBlock::new, ruinStone());
	public static final Block CRACKED_SKY_MARBLE_BRICKS = registerBlock("cracked_sky_marble_bricks", Block::new, ruinStone());
	public static final Block MOSSY_SKY_MARBLE_BRICKS = registerBlock("mossy_sky_marble_bricks", Block::new, ruinStone());
	public static final Block OVERGROWN_SKY_MARBLE_BRICKS = registerBlock("overgrown_sky_marble_bricks", Block::new, ruinStone());
	public static final Block CHISELED_SKY_MARBLE = registerBlock("chiseled_sky_marble", Block::new, ruinStone());
	public static final Block POLISHED_SKY_MARBLE = registerBlock("polished_sky_marble", Block::new, ruinStone());
	public static final Block COLUMN_SHAFT = registerBlock("column_shaft", RotatedPillarBlock::new, ruinStone());
	public static final Block COLUMN_BASE = registerBlock("column_base", Block::new, ruinStone());
	public static final Block COLUMN_CAPITAL = registerBlock("column_capital", Block::new, ruinStone());
	public static final Block BROKEN_COLUMN = registerBlock("broken_column", Block::new, ruinStone());
	public static final Block ARENA_TILE_LIGHT = registerBlock("arena_tile_light", Block::new, ruinStone());
	public static final Block ARENA_TILE_DARK = registerBlock("arena_tile_dark", Block::new, ruinStone());
	public static final Block ARENA_GOLD_INLAY = registerBlock("arena_gold_inlay", Block::new, ruinStone());
	public static final Block ARENA_TURQUOISE_INLAY = registerBlock("arena_turquoise_inlay", Block::new, ruinStone());
	public static final Block ARENA_RUNE_TILE = registerBlock("arena_rune_tile", Block::new, ruinStone());
	public static final Block GOLD_TRIM_BLOCK = registerBlock("gold_trim_block", Block::new, BlockBehaviour.Properties.of().strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL));
	public static final Block TURQUOISE_CRYSTAL_BLOCK = registerBlock("turquoise_crystal_block", Block::new, BlockBehaviour.Properties.of().strength(1.5F).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 5));
	public static final Block SKY_ROCK = registerBlock("sky_rock", Block::new, skyRock());
	public static final Block SKY_ROCK_MOSSY = registerBlock("sky_rock_mossy", Block::new, skyRock());
	public static final Block ROOT_ROCK = registerBlock("root_rock", Block::new, skyRock());
	public static final Block SKY_MARBLE_STAIRS = registerBlock("sky_marble_stairs", p -> new StairBlock(SKY_MARBLE.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE));
	public static final Block SKY_MARBLE_SLAB = registerBlock("sky_marble_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE));
	public static final Block SKY_MARBLE_BRICKS_STAIRS = registerBlock("sky_marble_bricks_stairs", p -> new StairBlock(SKY_MARBLE_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE_BRICKS));
	public static final Block SKY_MARBLE_BRICKS_SLAB = registerBlock("sky_marble_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE_BRICKS));
	public static final Block MOSSY_SKY_MARBLE_BRICKS_STAIRS = registerBlock("mossy_sky_marble_bricks_stairs", p -> new StairBlock(MOSSY_SKY_MARBLE_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(MOSSY_SKY_MARBLE_BRICKS));
	public static final Block MOSSY_SKY_MARBLE_BRICKS_SLAB = registerBlock("mossy_sky_marble_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(MOSSY_SKY_MARBLE_BRICKS));
	public static final Block POLISHED_SKY_MARBLE_STAIRS = registerBlock("polished_sky_marble_stairs", p -> new StairBlock(POLISHED_SKY_MARBLE.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(POLISHED_SKY_MARBLE));
	public static final Block POLISHED_SKY_MARBLE_SLAB = registerBlock("polished_sky_marble_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(POLISHED_SKY_MARBLE));
	public static final Block GOLD_TRIM_SLAB = registerBlock("gold_trim_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(GOLD_TRIM_BLOCK));
	public static final Block SKY_MARBLE_BRICKS_WALL = registerBlock("sky_marble_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE_BRICKS));
	public static final Block MOSSY_SKY_MARBLE_BRICKS_WALL = registerBlock("mossy_sky_marble_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(MOSSY_SKY_MARBLE_BRICKS));
	public static final Block SKY_MARBLE_WALL = registerBlock("sky_marble_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_MARBLE));
	public static final Block POLISHED_SKY_MARBLE_WALL = registerBlock("polished_sky_marble_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(POLISHED_SKY_MARBLE));
	public static final Block CRACKED_SKY_MARBLE_BRICKS_STAIRS = registerBlock("cracked_sky_marble_bricks_stairs", p -> new StairBlock(CRACKED_SKY_MARBLE_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(CRACKED_SKY_MARBLE_BRICKS));
	public static final Block CRACKED_SKY_MARBLE_BRICKS_SLAB = registerBlock("cracked_sky_marble_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(CRACKED_SKY_MARBLE_BRICKS));
	public static final Block CRACKED_SKY_MARBLE_BRICKS_WALL = registerBlock("cracked_sky_marble_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(CRACKED_SKY_MARBLE_BRICKS));
	public static final Block OVERGROWN_SKY_MARBLE_BRICKS_STAIRS = registerBlock("overgrown_sky_marble_bricks_stairs", p -> new StairBlock(OVERGROWN_SKY_MARBLE_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(OVERGROWN_SKY_MARBLE_BRICKS));
	public static final Block OVERGROWN_SKY_MARBLE_BRICKS_SLAB = registerBlock("overgrown_sky_marble_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(OVERGROWN_SKY_MARBLE_BRICKS));
	public static final Block OVERGROWN_SKY_MARBLE_BRICKS_WALL = registerBlock("overgrown_sky_marble_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(OVERGROWN_SKY_MARBLE_BRICKS));
	public static final Block GILDED_SKY_MARBLE_STAIRS = registerBlock("gilded_sky_marble_stairs", p -> new StairBlock(GILDED_SKY_MARBLE.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE));
	public static final Block GILDED_SKY_MARBLE_SLAB = registerBlock("gilded_sky_marble_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE));
	public static final Block GILDED_SKY_MARBLE_WALL = registerBlock("gilded_sky_marble_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE));
	public static final Block GILDED_SKY_MARBLE_BRICKS_STAIRS = registerBlock("gilded_sky_marble_bricks_stairs", p -> new StairBlock(GILDED_SKY_MARBLE_BRICKS.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE_BRICKS));
	public static final Block GILDED_SKY_MARBLE_BRICKS_SLAB = registerBlock("gilded_sky_marble_bricks_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE_BRICKS));
	public static final Block GILDED_SKY_MARBLE_BRICKS_WALL = registerBlock("gilded_sky_marble_bricks_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(GILDED_SKY_MARBLE_BRICKS));
	public static final Block GOLD_TRIM_STAIRS = registerBlock("gold_trim_stairs", p -> new StairBlock(GOLD_TRIM_BLOCK.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(GOLD_TRIM_BLOCK));
	public static final Block GOLD_TRIM_WALL = registerBlock("gold_trim_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(GOLD_TRIM_BLOCK));
	public static final Block TURQUOISE_CRYSTAL_BLOCK_STAIRS = registerBlock("turquoise_crystal_block_stairs", p -> new StairBlock(TURQUOISE_CRYSTAL_BLOCK.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(TURQUOISE_CRYSTAL_BLOCK));
	public static final Block TURQUOISE_CRYSTAL_BLOCK_SLAB = registerBlock("turquoise_crystal_block_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(TURQUOISE_CRYSTAL_BLOCK));
	public static final Block SKY_ROCK_STAIRS = registerBlock("sky_rock_stairs", p -> new StairBlock(SKY_ROCK.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(SKY_ROCK));
	public static final Block SKY_ROCK_SLAB = registerBlock("sky_rock_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_ROCK));
	public static final Block SKY_ROCK_WALL = registerBlock("sky_rock_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_ROCK));
	public static final Block SKY_ROCK_MOSSY_STAIRS = registerBlock("sky_rock_mossy_stairs", p -> new StairBlock(SKY_ROCK_MOSSY.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(SKY_ROCK_MOSSY));
	public static final Block SKY_ROCK_MOSSY_SLAB = registerBlock("sky_rock_mossy_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_ROCK_MOSSY));
	public static final Block SKY_ROCK_MOSSY_WALL = registerBlock("sky_rock_mossy_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(SKY_ROCK_MOSSY));
	public static final Block ROOT_ROCK_STAIRS = registerBlock("root_rock_stairs", p -> new StairBlock(ROOT_ROCK.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(ROOT_ROCK));
	public static final Block ROOT_ROCK_SLAB = registerBlock("root_rock_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(ROOT_ROCK));
	public static final Block ROOT_ROCK_WALL = registerBlock("root_rock_wall", WallBlock::new, BlockBehaviour.Properties.ofFullCopy(ROOT_ROCK));
	public static final Block ARENA_TILE_LIGHT_STAIRS = registerBlock("arena_tile_light_stairs", p -> new StairBlock(ARENA_TILE_LIGHT.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(ARENA_TILE_LIGHT));
	public static final Block ARENA_TILE_LIGHT_SLAB = registerBlock("arena_tile_light_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(ARENA_TILE_LIGHT));
	public static final Block ARENA_TILE_DARK_STAIRS = registerBlock("arena_tile_dark_stairs", p -> new StairBlock(ARENA_TILE_DARK.defaultBlockState(), p), BlockBehaviour.Properties.ofFullCopy(ARENA_TILE_DARK));
	public static final Block ARENA_TILE_DARK_SLAB = registerBlock("arena_tile_dark_slab", SlabBlock::new, BlockBehaviour.Properties.ofFullCopy(ARENA_TILE_DARK));
	public static final Block GOLD_LANTERN = registerBlock("gold_lantern", LanternBlock::new, BlockBehaviour.Properties.of().strength(3.5F).requiresCorrectToolForDrops().sound(SoundType.LANTERN).lightLevel(s -> 15).noOcclusion());
	public static final Block GOLD_CHAIN = registerBlock("gold_chain", ChainBlock::new, BlockBehaviour.Properties.of().forceSolidOn().requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.CHAIN).noOcclusion());
	// Gold torch: one item places the standing or the wall block; the wall block shares loot table and name.
	public static final Block GOLD_TORCH = registerBlockOnly("gold_torch", p -> new TorchBlock(ModParticles.GOLD_FLAME, p), goldTorch());
	public static final Block GOLD_WALL_TORCH = registerBlockOnly("gold_wall_torch", p -> new WallTorchBlock(ModParticles.GOLD_FLAME, p),
			goldTorch().overrideLootTable(GOLD_TORCH.getLootTable()).overrideDescription(GOLD_TORCH.getDescriptionId()));
	static {
		Identifier id = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "gold_torch");
		Item.Properties properties = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
		Registry.register(BuiltInRegistries.ITEM, id, new StandingAndWallBlockItem(GOLD_TORCH, GOLD_WALL_TORCH, Direction.DOWN, properties));
	}
	public static final Block HANGING_IVY = registerBlock("hanging_ivy", HangingIvyBlock::new, BlockBehaviour.Properties.of().replaceable().noCollision().instabreak().sound(SoundType.HANGING_ROOTS));
	public static final Block SKY_FERN = registerBlock("sky_fern", SkyPlantBlock::new, BlockBehaviour.Properties.of().replaceable().noCollision().instabreak().sound(SoundType.GRASS).offsetType(BlockBehaviour.OffsetType.XZ));
	public static final Block GLOWING_BLOOM = registerBlock("glowing_bloom", SkyPlantBlock::new, BlockBehaviour.Properties.of().noCollision().instabreak().sound(SoundType.GRASS).lightLevel(s -> 11).offsetType(BlockBehaviour.OffsetType.XZ));

	private static BlockBehaviour.Properties goldTorch() {
		return BlockBehaviour.Properties.of().noCollision().instabreak().lightLevel(s -> 15).sound(SoundType.WOOD).pushReaction(PushReaction.POPPED);
	}

	private static BlockBehaviour.Properties ruinStone() {
		return BlockBehaviour.Properties.of().strength(1.5F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE);
	}

	private static BlockBehaviour.Properties skyRock() {
		return BlockBehaviour.Properties.of().strength(2.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.STONE);
	}

	private static <T extends Block> T registerBlock(
			String name,
			Function<BlockBehaviour.Properties, T> factory,
			BlockBehaviour.Properties properties
	) {
		T block = registerBlockOnly(name, factory, properties);
		registerBlockItem(name, block);
		return block;
	}

	private static <T extends Block> T registerBlockOnly(
			String name,
			Function<BlockBehaviour.Properties, T> factory,
			BlockBehaviour.Properties properties
	) {
		Identifier id = Identifier.fromNamespaceAndPath(Bully.MOD_ID, name);
		// 26.2 requires block properties to have their id set before Block construction.
		BlockBehaviour.Properties propertiesWithId = properties.setId(ResourceKey.create(Registries.BLOCK, id));
		T block = factory.apply(propertiesWithId);
		Registry.register(BuiltInRegistries.BLOCK, id, block);
		return block;
	}

	private static void registerBlockItem(String name, Block block) {
		Identifier id = Identifier.fromNamespaceAndPath(Bully.MOD_ID, name);
		Item.Properties properties = new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id));
		Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, properties));
	}

	public static void registerModBlocks() {
		Bully.LOGGER.info("Registering Mod Blocks for {}", Bully.MOD_ID);

	}
}
