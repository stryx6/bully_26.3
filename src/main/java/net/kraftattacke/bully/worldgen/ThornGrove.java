package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.ThornedHuskEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Thorn Grove (id "thorn_grove"): a small desert ruin, an old sandstone well inside a ring of cacti. Home of the Thorned Husk, which always
 * drops the Thorn armor trim template; one chest and one barrel hold desert loot. Placed like a desert pyramid (spacing 32, separation 8).
 * One code-built piece; every block, container and the husk is placed only by the chunk that contains it, so nothing is placed twice.
 */
public final class ThornGrove {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "thorn_grove");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/thorn_grove"));
	public static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/thorn_grove_barrel"));
	public static final MapCodec<GroveStructure> CODEC = Structure.simpleCodec(GroveStructure::new);
	public static StructureType<GroveStructure> TYPE;
	public static StructurePieceType PIECE;

	private static final int HALF = 13; // footprint radius of the bounding box
	private static final double CLEAR_R = 11.5, GROUND_R = 12.5, RING_R = 9.0;
	private static final int MAX_SLOPE = 6; // skip spots where the dunes are steeper than this across the footprint

	private ThornGrove() {
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new GrovePiece(tag));
	}

	public static class GroveStructure extends Structure {
		public GroveStructure(StructureSettings settings) {
			super(settings);
		}

		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
			int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
			for (int[] c : new int[][] {{0, 0}, {-HALF, -HALF}, {HALF, -HALF}, {-HALF, HALF}, {HALF, HALF}}) {
				int surface = height(ctx, x + c[0], z + c[1], Heightmap.Types.WORLD_SURFACE_WG);
				if (surface != height(ctx, x + c[0], z + c[1], Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty(); // water on the footprint
				lo = Math.min(lo, surface);
				hi = Math.max(hi, surface);
			}
			if (hi - lo > MAX_SLOPE) return Optional.empty();
			int y = height(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG);
			long seed = ctx.random().nextLong();
			return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> b.addPiece(new GrovePiece(x, y, z, seed))));
		}

		private static int height(GenerationContext ctx, int x, int z, Heightmap.Types type) {
			return ctx.chunkGenerator().getBaseHeight(x, z, type, ctx.heightAccessor(), ctx.randomState());
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class GrovePiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;

		GrovePiece(int x, int y, int z, long seed) {
			super(PIECE, 0, new BoundingBox(x - HALF, y - 5, z - HALF, x + HALF, y + 6, z + HALF));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed;
		}

		GrovePiece(CompoundTag tag) {
			super(PIECE, tag);
			this.ox = tag.getIntOr("OX", 0);
			this.oy = tag.getIntOr("OY", 0);
			this.oz = tag.getIntOr("OZ", 0);
			this.seed = tag.getLongOr("Seed", 0L);
		}

		@Override
		protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
			tag.putInt("OX", ox);
			tag.putInt("OY", oy);
			tag.putInt("OZ", oz);
			tag.putLong("Seed", seed);
		}

		@Override
		public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox chunkBB, ChunkPos chunkPos, BlockPos pivot) {
			Builder b = new Builder(level, chunkBB);
			ground(b);
			well(b);
			ruins(b);
			plants(b);
			b.container(ox + 3, oy - 1, oz + 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), random, CHEST_LOOT); // sunk flush beside the well
			b.container(ox - 3, oy, oz + 1, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), random, BARREL_LOOT);
			spawnHusk(level, chunkBB);
		}

		/** Levels the sand inside the ring, fills overhangs below it and lays worn paving around the well. */
		private void ground(Builder b) {
			for (int dx = -HALF; dx <= HALF; dx++) for (int dz = -HALF; dz <= HALF; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > GROUND_R) continue;
				int x = ox + dx, z = oz + dz;
				if (d <= CLEAR_R) for (int y = oy; y <= oy + 5; y++) b.set(x, y, z, Blocks.AIR.defaultBlockState());
				for (int y = oy - 4; y <= oy - 2; y++) b.fill(x, y, z, Blocks.SANDSTONE.defaultBlockState());
				BlockState top = Blocks.SAND.defaultBlockState();
				if (d > 2.9 && d <= 4.6) { // paving ring, half gone under the sand
					double n = noise(dx, dz);
					top = n < 0.35 ? Blocks.CUT_SANDSTONE.defaultBlockState() : n < 0.6 ? Blocks.SMOOTH_SANDSTONE.defaultBlockState() : top;
				}
				b.set(x, oy - 1, z, top);
			}
		}

		/** The old well: a 5x5 cut sandstone basin, one surviving corner pillar with a piece of its roof, the rest fallen. */
		private void well(Builder b) {
			BlockState base = Blocks.SANDSTONE.defaultBlockState(), rim = Blocks.CUT_SANDSTONE.defaultBlockState();
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
				boolean inner = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
				b.set(ox + dx, oy - 3, oz + dz, base);
				b.set(ox + dx, oy - 2, oz + dz, inner ? Blocks.WATER.defaultBlockState() : base);
				b.set(ox + dx, oy - 1, oz + dz, inner ? Blocks.WATER.defaultBlockState() : base);
				if (!inner) b.set(ox + dx, oy, oz + dz, rim);
			}
			b.set(ox + 1, oy, oz - 2, Blocks.CUT_SANDSTONE_SLAB.defaultBlockState()); // chipped rim
			b.set(ox - 2, oy, oz + 1, Blocks.CUT_SANDSTONE_SLAB.defaultBlockState());
			// north-west pillar still stands and carries a corner of the roof
			b.set(ox - 2, oy + 1, oz - 2, Blocks.SANDSTONE_WALL.defaultBlockState());
			b.set(ox - 2, oy + 2, oz - 2, Blocks.SANDSTONE_WALL.defaultBlockState());
			b.set(ox - 2, oy + 3, oz - 2, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
			BlockState roof = Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
			b.set(ox - 1, oy + 3, oz - 2, roof);
			b.set(ox - 2, oy + 3, oz - 1, roof);
			// north-east pillar broken off, south-west only a stump, south-east gone
			b.set(ox + 2, oy + 1, oz - 2, Blocks.SANDSTONE_WALL.defaultBlockState());
			b.set(ox + 2, oy + 2, oz - 2, stairs(Direction.WEST));
			b.set(ox - 2, oy + 1, oz + 2, Blocks.CHISELED_SANDSTONE.defaultBlockState());
		}

		/** A fallen wall stub west of the well, a half-buried skeleton, courtyard wall stubs, a broken gateway and a toppled column. */
		private void ruins(Builder b) {
			b.set(ox - 4, oy, oz - 1, Blocks.SANDSTONE.defaultBlockState());
			b.set(ox - 4, oy + 1, oz - 1, Blocks.SANDSTONE_WALL.defaultBlockState());
			b.set(ox - 4, oy, oz, Blocks.SANDSTONE.defaultBlockState());
			b.set(ox - 4, oy, oz + 1, stairs(Direction.NORTH));
			b.set(ox - 3, oy, oz - 1, Blocks.DECORATED_POT.defaultBlockState());
			b.set(ox + 1, oy, oz - 4, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState()); // roof rubble
			b.set(ox + 3, oy, oz + 3, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
			BlockState spine = Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
			for (int dz = -3; dz <= -1; dz++) b.set(ox + 8, oy - 1, oz + dz, spine);
			BlockState rib = Blocks.BONE_BLOCK.defaultBlockState();
			b.set(ox + 7, oy, oz - 3, rib);
			b.set(ox + 7, oy, oz - 1, rib);
			b.set(ox + 9, oy, oz - 2, rib);

			// Wall stubs of the old courtyard: north-west run and north-east corner, worn down to uneven heights.
			int[] nw = {1, 3, 2, 2, 1};
			for (int i = 0; i < nw.length; i++) wallColumn(b, ox - 6 + i, oz - 7, nw[i], i == 1);
			b.set(ox - 4, oy, oz - 6, Blocks.SANDSTONE_SLAB.defaultBlockState());
			int[][] ne = {{4, -6, 2}, {5, -6, 1}, {6, -6, 3}, {6, -5, 2}, {6, -4, 1}};
			for (int[] c : ne) wallColumn(b, ox + c[0], oz + c[1], c[2], c[2] == 3);

			// Gateway at the south opening of the ring: west pillar still carries part of the lintel, the east one snapped, the rest lies in the sand.
			BlockState cut = Blocks.CUT_SANDSTONE.defaultBlockState();
			b.set(ox - 2, oy, oz + 9, Blocks.SANDSTONE.defaultBlockState());
			b.set(ox - 2, oy + 1, oz + 9, cut);
			b.set(ox - 2, oy + 2, oz + 9, cut);
			b.set(ox - 2, oy + 3, oz + 9, Blocks.CHISELED_SANDSTONE.defaultBlockState());
			b.set(ox - 2, oy + 4, oz + 9, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
			b.set(ox - 1, oy + 4, oz + 9, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
			b.set(ox + 2, oy, oz + 9, Blocks.SANDSTONE.defaultBlockState());
			b.set(ox + 2, oy + 1, oz + 9, cut);
			b.set(ox + 2, oy + 2, oz + 9, stairs(Direction.EAST));
			b.set(ox + 3, oy, oz + 10, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
			b.set(ox + 4, oy, oz + 10, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
			b.set(ox + 3, oy, oz + 8, Blocks.CHISELED_SANDSTONE.defaultBlockState());

			// A toppled column lying west of the well.
			for (int dx = -9; dx <= -7; dx++) b.set(ox + dx, oy, oz + 3, Blocks.SMOOTH_SANDSTONE.defaultBlockState());
			b.set(ox - 6, oy, oz + 3, Blocks.SMOOTH_SANDSTONE_SLAB.defaultBlockState());
		}

		/** One worn wall column: sandstone base, cut sandstone above, optionally a chiseled block on top. */
		private void wallColumn(Builder b, int x, int z, int h, boolean chiseledTop) {
			for (int y = 0; y < h; y++) {
				BlockState s = y == 0 ? Blocks.SANDSTONE.defaultBlockState() : y == h - 1 && chiseledTop ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.CUT_SANDSTONE.defaultBlockState();
				b.set(x, oy + y, z, s);
			}
		}

		/** The cactus ring (open to the south) plus dead bushes and dry grass; cacti never touch a block so they survive updates. */
		private void plants(Builder b) {
			RandomSource rnd = RandomSource.create(seed);
			List<int[]> taken = new ArrayList<>();
			for (int[] p : new int[][] {{8, -3}, {8, -2}, {8, -1}, {7, -3}, {7, -1}, {9, -2}, {-4, -1}, {-4, 0}, {-4, 1}, {-3, -1}, {-3, 1}, {1, -4}, {3, 3}, {3, 1}, {0, 3},
					{-6, -7}, {-5, -7}, {-4, -7}, {-3, -7}, {-2, -7}, {-4, -6}, {4, -6}, {5, -6}, {6, -6}, {6, -5}, {6, -4},
					{-2, 9}, {-1, 9}, {0, 9}, {1, 9}, {2, 9}, {3, 10}, {4, 10}, {3, 8}, {-9, 3}, {-8, 3}, {-7, 3}, {-6, 3}}) taken.add(p);
			int count = 20;
			for (int i = 0; i < count; i++) {
				double angle = Math.toRadians(i * 360.0 / count + rnd.nextInt(17) - 8);
				if (Math.abs(Math.sin(angle) - 1) < 0.08) continue; // gap facing south: the way in
				double r = RING_R + rnd.nextDouble() * 1.6 - 0.8;
				int dx = (int) Math.round(Math.cos(angle) * r), dz = (int) Math.round(Math.sin(angle) * r);
				if (near(taken, dx, dz, 1)) continue;
				taken.add(new int[] {dx, dz});
				int h = 1 + rnd.nextInt(3);
				for (int y = 0; y < h; y++) b.set(ox + dx, oy + y, oz + dz, Blocks.CACTUS.defaultBlockState());
			}
			for (int i = 0; i < 44; i++) {
				int dx = rnd.nextInt(2 * HALF - 1) - HALF + 1, dz = rnd.nextInt(2 * HALF - 1) - HALF + 1;
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d < 4.8 || d > CLEAR_R || near(taken, dx, dz, 1)) continue;
				taken.add(new int[] {dx, dz});
				b.set(ox + dx, oy, oz + dz, (rnd.nextInt(3) == 0 ? Blocks.DEAD_BUSH : Blocks.SHORT_DRY_GRASS).defaultBlockState());
			}
		}

		private void spawnHusk(WorldGenLevel level, BoundingBox chunkBB) {
			BlockPos pos = new BlockPos(ox, oy, oz + 3);
			if (!chunkBB.isInside(pos)) return;
			ThornedHuskEntity husk = ThornedHuskEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (husk == null) return;
			husk.setPersistenceRequired();
			husk.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180.0F, 0.0F);
			husk.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			level.addFreshEntityWithPassengers(husk);
		}

		private static BlockState stairs(Direction facing) {
			return Blocks.SANDSTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
		}

		private static boolean near(List<int[]> taken, int dx, int dz, int dist) {
			for (int[] t : taken) if (Math.abs(t[0] - dx) <= dist && Math.abs(t[1] - dz) <= dist) return true;
			return false;
		}

		private double noise(int dx, int dz) {
			long h = seed ^ (dx * 341873128712L) ^ (dz * 132897987541L);
			h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
			return ((h >>> 11) & 0xFFFF) / 65536.0;
		}
	}

	/** Places blocks only inside the chunk being generated. */
	private record Builder(WorldGenLevel level, BoundingBox box) {
		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos)) level.setBlock(pos, state, 2);
		}

		/** Fills only air or loose blocks, so foundations never cut into the dune. */
		void fill(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos) && level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, state, 2);
		}

		void container(int x, int y, int z, BlockState state, RandomSource random, ResourceKey<LootTable> loot) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			level.setBlock(pos, state, 2);
			RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
		}
	}
}
