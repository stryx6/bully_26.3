package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.worldgen.sky.SkyGeo;
import net.kraftattacke.bully.worldgen.sky.SkyIsland;
import net.kraftattacke.bully.worldgen.sky.SkyLayout;
import net.kraftattacke.bully.worldgen.sky.SkyParams;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Himmelruine (id "celestial_ruins"): a large floating temple complex in the overworld sky. Registration and chunk-wise placement live here,
 * the content is in the {@code sky} package: SkyCore (fixed core), SkyModules/SkyLayout (seeded island rings + bridges), SkyIsland (rock),
 * SkyParams (all dimensions). Pure world generation: nothing here destroys blocks at runtime.
 */
public final class CelestialRuins {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "celestial_ruins");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/celestial_ruins"));
	public static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
			Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/celestial_ruins_barrel"));

	public static final MapCodec<RuinsStructure> CODEC = Structure.simpleCodec(RuinsStructure::new);
	public static StructureType<RuinsStructure> TYPE;
	public static StructurePieceType PIECE, POND_PIECE, CENTER_PIECE;
	public static final Identifier CENTER_TEMPLATE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "celestial_ruins/center");
	/** Layout of the most recently started structure (debug / tests). */
	public static volatile SkyLayout lastLayout;

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new RuinsPiece(tag));
		POND_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fall_pond"), (StructurePieceType) (ctx, tag) -> new FallPondPiece(tag));
		CENTER_PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "ruins_center"), (StructurePieceType) (ctx, tag) -> new CenterPiece(ctx.structureTemplateManager(), tag));
		net.kraftattacke.bully.worldgen.sky.IslandTemplatePiece.TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "ruins_island"), (StructurePieceType) (ctx, tag) -> new net.kraftattacke.bully.worldgen.sky.IslandTemplatePiece(ctx.structureTemplateManager(), tag));
	}

	/** World position of the altar block (boss spawn marker) of a piece box. */
	public static BlockPos altarOf(BoundingBox box) {
		return new BlockPos((box.minX() + box.maxX()) / 2, box.minY() + SkyParams.MAIN_TOP + SkyParams.ALTAR_LIFT, (box.minZ() + box.maxZ()) / 2);
	}

	public static class RuinsStructure extends Structure {
		public RuinsStructure(StructureSettings settings) {
			super(settings);
		}

		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			var cfg = BullyConfig.get();
			if (!cfg.features.celestialRuins) return Optional.empty();
			RandomSource rnd = ctx.random();
			if (rnd.nextFloat() >= cfg.celestialRuinsChance) return Optional.empty();
			int x = ctx.chunkPos().getMiddleBlockX();
			int z = ctx.chunkPos().getMiddleBlockZ();
			int baseY = 125 + rnd.nextInt(46); // main island surface lands at y 195-240
			long seed = rnd.nextLong();
			var options = new SkyParams.Cfg(cfg.celestialRuinsIslands, cfg.celestialRuinsWaterfalls, cfg.celestialRuinsVegetation);
			return Optional.of(new GenerationStub(new BlockPos(x, 63, z), b -> { // sea level: the warm-ocean biome tag must see the surface biome, not the sky column
				var piece = new RuinsPiece(x, baseY, z, seed, options);
				lastLayout = piece.layout();
				SkyLayout.log(lastLayout.debug.toString());
				b.addPiece(piece);
				if (SkyParams.USE_TEMPLATE) b.addPiece(new CenterPiece(ctx.structureTemplateManager(), new BlockPos(x - SkyParams.MAIN_R, baseY + SkyParams.MAIN_TOP + 1, z - SkyParams.MAIN_R)));
					if (SkyParams.ISLAND_TEMPLATES) for (SkyIsland is : lastLayout.islands) if (!is.core()) b.addPiece(new net.kraftattacke.bully.worldgen.sky.IslandTemplatePiece(ctx.structureTemplateManager(), is, seed, options.waterfalls()));
				if (options.waterfalls()) for (SkyIsland is : lastLayout.islands) if (is.waterfall != null) {
					int fx = is.waterfall[0] + is.waterfall[2], fz = is.waterfall[1] + is.waterfall[3];
					int g = ctx.chunkGenerator().getBaseHeight(fx, fz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
					b.addPiece(new FallPondPiece(fx, fz, is.topY, g));
				}
			}));
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class RuinsPiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;
		private final SkyParams.Cfg options;
		private volatile SkyLayout layout;

		RuinsPiece(int x, int y, int z, long seed, SkyParams.Cfg options) {
			super(PIECE, 0, new BoundingBox(x - SkyParams.HALF, y, z - SkyParams.HALF, x + SkyParams.HALF, y + SkyParams.HEIGHT, z + SkyParams.HALF));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed; this.options = options;
		}

		RuinsPiece(CompoundTag tag) {
			super(PIECE, tag);
			this.ox = tag.getIntOr("OX", 0);
			this.oy = tag.getIntOr("OY", 0);
			this.oz = tag.getIntOr("OZ", 0);
			this.seed = tag.getLongOr("Seed", 0L);
			this.options = new SkyParams.Cfg(tag.getIntOr("Islands", 18), tag.getBooleanOr("Falls", true), tag.getFloatOr("Veg", 1.0F));
		}

		@Override
		protected void addAdditionalSaveData(net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext ctx, CompoundTag tag) {
			tag.putInt("OX", ox);
			tag.putInt("OY", oy);
			tag.putInt("OZ", oz);
			tag.putLong("Seed", seed);
			tag.putInt("Islands", options.islands());
			tag.putBoolean("Falls", options.waterfalls());
			tag.putFloat("Veg", options.vegetation());
		}

		public SkyLayout layout() {
			SkyLayout l = layout;
			if (l == null) layout = l = SkyLayout.compute(seed, ox, oz, oy, options);
			return l;
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random,
				BoundingBox chunkBB, ChunkPos chunkPos, BlockPos pivot) {
			SkyLayout l = layout();
			SkyGeo.Painter P = new SkyGeo.Painter(level);
			int x0 = Math.max(chunkBB.minX(), boundingBox.minX()), x1 = Math.min(chunkBB.maxX(), boundingBox.maxX());
			int z0 = Math.max(chunkBB.minZ(), boundingBox.minZ()), z1 = Math.min(chunkBB.maxZ(), boundingBox.maxZ());
			for (int x = x0; x <= x1; x++) {
				for (int z = z0; z <= z1; z++) {
					l.bridgeColumn(P, x, z);
					for (SkyIsland is : l.islands) {
						double reach = is.r * 1.45 + 2;
						if (Math.abs(x - is.cx) > reach || Math.abs(z - is.cz) > reach) continue;
						is.column(P, random, x, z, options);
					}
				}
			}
		}
	}

	/** Everything above the ground layer of the core island, loaded from the exported NBT template (rock underside, ground, waterfalls stay code). */
	public static class CenterPiece extends net.minecraft.world.level.levelgen.structure.TemplateStructurePiece {
		private static net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings settings() {
			return new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setIgnoreEntities(true);
		}

		CenterPiece(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager mgr, BlockPos pos) {
			super(CENTER_PIECE, 0, mgr, CENTER_TEMPLATE, CENTER_TEMPLATE.toString(), settings(), pos);
		}

		CenterPiece(net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager mgr, CompoundTag tag) {
			super(CENTER_PIECE, tag, mgr, id -> settings());
		}

		@Override
		protected void handleDataMarker(String name, BlockPos pos, net.minecraft.world.level.ServerLevelAccessor level, RandomSource random, BoundingBox box) {
		}
	}
}
