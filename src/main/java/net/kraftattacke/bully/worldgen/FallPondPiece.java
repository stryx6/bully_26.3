package net.kraftattacke.bully.worldgen;

import net.kraftattacke.bully.block.ModBlocks;
import net.kraftattacke.bully.worldgen.sky.SkyGeo;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * Where a sky waterfall lands: the water column from the island rim to the ground plus a small overgrown pond (9-11 blocks) with ruin rubble.
 * Every block is a pure function of (x,y,z) and the stored column data, so it works chunk by chunk.
 */
public class FallPondPiece extends StructurePiece {
	private static final int SEA = 63;
	private final int fx, fz, top, ground;

	public FallPondPiece(int fx, int fz, int top, int ground) {
		super(CelestialRuins.POND_PIECE, 0, new BoundingBox(fx - 7, ground - 6, fz - 7, fx + 7, top, fz + 7));
		this.fx = fx; this.fz = fz; this.top = top; this.ground = ground;
	}

	public FallPondPiece(CompoundTag tag) {
		super(CelestialRuins.POND_PIECE, tag);
		this.fx = tag.getIntOr("FX", 0);
		this.fz = tag.getIntOr("FZ", 0);
		this.top = tag.getIntOr("Top", 0);
		this.ground = tag.getIntOr("Ground", 0);
	}

	@Override
	protected void addAdditionalSaveData(StructurePieceSerializationContext ctx, CompoundTag tag) {
		tag.putInt("FX", fx);
		tag.putInt("FZ", fz);
		tag.putInt("Top", top);
		tag.putInt("Ground", ground);
	}

	private static BlockState blk(net.minecraft.world.level.block.Block b) {
		return b.defaultBlockState();
	}

	/** First solid, non-leaf block going down from a few blocks above the pond level; returns its y. */
	private int terrain(WorldGenLevel level, int x, int z) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int y = ground + 8; y > ground - 6; y--) {
			p.set(x, y, z);
			BlockState s = level.getBlockState(p);
			if (s.isSolid() && !s.is(net.minecraft.tags.BlockTags.LEAVES) && !s.is(net.minecraft.tags.BlockTags.LOGS)) return y;
		}
		return ground - 6;
	}

	@Override
	public void postProcess(WorldGenLevel level, StructureManager sm, ChunkGenerator gen, RandomSource random, BoundingBox chunkBB,
			ChunkPos chunkPos, BlockPos pivot) {
		SkyGeo.Painter P = new SkyGeo.Painter(level);
		int w = ground - 1; // water surface
		boolean ocean = ground <= SEA;
		int x0 = Math.max(chunkBB.minX(), boundingBox.minX()), x1 = Math.min(chunkBB.maxX(), boundingBox.maxX());
		int z0 = Math.max(chunkBB.minZ(), boundingBox.minZ()), z1 = Math.min(chunkBB.maxZ(), boundingBox.maxZ());
		long S = SkyGeo.CORE_SEED + 91;
		for (int x = x0; x <= x1; x++) {
			for (int z = z0; z <= z1; z++) {
				int dx = x - fx, dz = z - fz;
				if (dx == 0 && dz == 0) { // the fall itself
					for (int y = top; y > w; y--) P.setIfAir(x, y, z, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
					if (!ocean) P.set(x, w, z, blk(Blocks.WATER));
					continue;
				}
				if (ocean) continue; // falls into open water: nothing to build
				double d = Math.hypot(dx, dz), re = 4.6 + 1.3 * SkyGeo.vn(S, x * 0.35, z * 0.35);
				if (d >= re + 1.2) continue;
				int h = terrain(level, x, z);
				if (d < re - 1.3) { // pond basin
					for (int y = Math.min(h, ground + 4); y > w; y--) P.set(x, y, z, Blocks.AIR.defaultBlockState());
					float k = SkyGeo.hash(S, x, 1, z);
					P.set(x, w, z, k < 0.14f ? blk(Blocks.SEAGRASS) : blk(Blocks.WATER));
					P.set(x, w - 1, z, blk(Blocks.WATER));
					P.set(x, w - 2, z, k < 0.5f ? blk(Blocks.CLAY) : blk(Blocks.GRAVEL));
					if (SkyGeo.hash(S, x, 2, z) < 0.22f && !(k < 0.14f)) P.setIfAir(x, w + 1, z, blk(Blocks.LILY_PAD));
					continue;
				}
				// rim: stones, moss, reeds, rubble of the ruin
				for (int y = h + 1; y <= w; y++) P.set(x, y, z, blk(Blocks.MOSSY_COBBLESTONE)); // close gaps on slopes
				float r = SkyGeo.hash(S, x, 3, z);
				P.set(x, w, z, r < 0.35f ? blk(Blocks.MOSS_BLOCK) : r < 0.6f ? blk(Blocks.MOSSY_COBBLESTONE) : r < 0.8f ? blk(Blocks.STONE) : blk(Blocks.MUD));
				float q = SkyGeo.hash(S, x, 4, z);
				if (q < 0.10f) {
					int hgt = 1 + (int) (SkyGeo.hash(S, x, 5, z) * 3);
					for (int i = 1; i <= hgt; i++) P.setIfAir(x, w + i, z, blk(Blocks.SUGAR_CANE));
				} else if (q < 0.18f) {
					P.setIfAir(x, w + 1, z, blk(ModBlocks.COLUMN_SHAFT));
					if (q < 0.13f) P.setIfAir(x, w + 2, z, blk(ModBlocks.BROKEN_COLUMN));
				} else if (q < 0.26f) {
					P.setIfAir(x, w + 1, z, SkyGeo.stairs(blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_STAIRS), net.minecraft.core.Direction.from2DDataValue((int) (r * 40) & 3)));
				} else if (q < 0.34f) {
					P.setIfAir(x, w + 1, z, blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB));
				} else if (q < 0.55f) {
					P.setIfAir(x, w + 1, z, blk(Blocks.FERN));
				} else if (q < 0.8f) {
					P.setIfAir(x, w + 1, z, blk(Blocks.SHORT_GRASS));
				} else {
					P.setIfAir(x, w + 1, z, blk(Blocks.MOSS_CARPET));
				}
			}
		}
	}
}
