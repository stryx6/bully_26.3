package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BiFunction;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.RiftShulkerEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.ChorusPlantBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Rift Scar (id "rift_scar"): the Impact Crater. Something from the rift slammed into one of the big outer End islands and dug a wide bowl into it. The rim is
 * thrown up around the bowl and streaks of rubble run out over the ground, the wall is scorched darker and glassier towards the bottom, and the meteor itself lies
 * half buried at the bottom with a purpur altar on top, where the Rift Shulker stands. A crown of obsidian spikes grows from the rim and leans in over the bowl,
 * chorus grows on the outer rim and a chest is half buried in the wall. Everything follows the real ground, column by column, so the structure only goes where
 * the island is solid and thick enough (see siteHeight). Like EchoShrine it is one piece that only places its own chunk; the seed decides the outline and the spikes.
 */
public final class RiftScar {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "rift_scar");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/rift_scar"));
	public static final MapCodec<ScarStructure> CODEC = Structure.simpleCodec(ScarStructure::new);
	public static StructureType<ScarStructure> TYPE;
	public static StructurePieceType PIECE;

	public static final int NO_GROUND = Integer.MIN_VALUE;
	public static final int ALTAR_TOP = -6; // y of the top block of the altar under the first free block above the ground; the shulker stands one above
	private static final int REACH = 24; // furthest block from the middle
	private static final int MIN_GROUND = 30, SCAN_TOP = 140;
	private static final double RIM = 15.5, EJECTA = 7.0, FLAT = 3.5; // radius of the rim, how far thrown-up rock reaches past it, radius of the flat bottom
	private static final double DEPTH = 8.6, CREST = 2.5; // depth of the bowl under the old ground, height of the rim over it
	private static final int BOTTOM = -10; // y of the top block at the bottom of the bowl over the first free block above the ground
	private static final int SPIKES = 11;

	private RiftScar() {
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new ScarPiece(tag));
	}

	/** Y of the first free block above the highest solid block in this column, or NO_GROUND. */
	public static int ground(NoiseColumn column) {
		for (int y = SCAN_TOP; y >= MIN_GROUND; y--) {
			if (!column.getBlock(y).isAir()) return y + 1;
		}
		return NO_GROUND;
	}

	/** True when every block from just under y down to bottom is solid. */
	private static boolean solid(NoiseColumn column, int y, int bottom) {
		for (int i = y - 1; i >= bottom; i--) {
			if (column.getBlock(i).isAir()) return false;
		}
		return true;
	}

	/**
	 * Y of the first free block over the middle of a crater at x/z, or empty. The ground must be there over the whole footprint (a ring at the edge of the
	 * thrown-up rock and two more inside it) and within a few blocks of the height in the middle, and the island must be solid for several blocks under the bowl.
	 */
	public static OptionalInt siteHeight(BiFunction<Integer, Integer, NoiseColumn> columns, int x, int z) {
		NoiseColumn middle = columns.apply(x, z);
		int center = ground(middle);
		if (center == NO_GROUND || center + 30 >= 250 || !solid(middle, center, center + BOTTOM - 3)) return OptionalInt.empty();
		for (int[] ring : new int[][] {{8, 8}, {16, 12}, {23, 16}}) {
			for (int k = 0; k < ring[1]; k++) {
				double angle = 2 * Math.PI * k / ring[1];
				NoiseColumn column = columns.apply(x + (int) Math.round(Math.cos(angle) * ring[0]), z + (int) Math.round(Math.sin(angle) * ring[0]));
				int g = ground(column);
				if (g == NO_GROUND || Math.abs(g - center) > 4) return OptionalInt.empty();
				if (ring[0] == 8 && !solid(column, g, center - 10)) return OptionalInt.empty();
			}
		}
		return OptionalInt.of(center);
	}

	public static class ScarStructure extends Structure {
		public ScarStructure(StructureSettings settings) {
			super(settings);
		}

		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
			OptionalInt top = siteHeight((cx, cz) -> ctx.chunkGenerator().getBaseColumn(cx, cz, ctx.heightAccessor(), ctx.randomState()), x, z);
			if (top.isEmpty()) return Optional.empty();
			int y = top.getAsInt();
			long seed = ctx.random().nextLong();
			return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> b.addPiece(new ScarPiece(x, y, z, seed))));
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class ScarPiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;

		public ScarPiece(int x, int y, int z, long seed) {
			super(PIECE, 0, new BoundingBox(x - REACH, Math.max(y - 24, 0), z - REACH, x + REACH, y + 26, z + REACH));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed;
		}

		ScarPiece(CompoundTag tag) {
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
			bowl(b);
			meteor(b);
			cracks(b);
			altar(b);
			boulders(b);
			rays(b);
			for (int i = 0; i < SPIKES; i++) spike(b, i);
			chorus(level, b);
			// the chest goes in last and nothing after this may replace it
			double angle = (spikeAngle(0) + spikeAngle(1)) / 2, radius = rim(angle) * 0.75;
			int cx = (int) Math.round(Math.cos(angle) * radius), cz = (int) Math.round(Math.sin(angle) * radius);
			Direction toMiddle = towards(-cx, -cz);
			int top = topAt(b, ox + cx, oz + cz);
			// it replaces the top block of the wall, so it sits half buried
			if (top != NO_GROUND) b.container(ox + cx, top, oz + cz, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, toMiddle), random, CHEST_LOOT);
			spawnShulker(level, chunkBB);
		}

		/** Radius of the rim at this angle: a circle with a slightly wandering outline. */
		private double rim(double angle) {
			double p1 = (seed & 255L) / 40.0, p2 = ((seed >>> 8) & 255L) / 40.0;
			return RIM + 0.6 * Math.sin(3 * angle + p1) + 0.4 * Math.sin(5 * angle + p2);
		}

		/** How far the new ground lies over the old ground at distance d from the middle: a smooth bowl, flat at the bottom, a crest at the rim and a slope out over the ground. */
		private static double offset(double d, double rim) {
			if (d <= rim) {
				double v = Mth.clamp((d - FLAT) / (rim - FLAT), 0.0, 1.0);
				return -DEPTH + (DEPTH + CREST) * v * v * (3 - 2 * v);
			}
			double out = (d - rim) / EJECTA;
			return out >= 1.0 ? 0.0 : CREST * (1 - out) * (1 - out);
		}

		/** Y of the highest solid block of this column, or NO_GROUND when it is not in the chunk being generated or has no ground. */
		private int topAt(Builder b, int x, int z) {
			if (!b.box().isInside(new BlockPos(x, oy, z))) return NO_GROUND;
			for (int y = oy + 20; y >= oy - 24; y--) {
				if (!b.level().getBlockState(new BlockPos(x, y, z)).isAir()) return y;
			}
			return NO_GROUND;
		}

		/** Digs the bowl into the real ground, column by column, and piles the rim and the rubble slope on top of it. */
		private void bowl(Builder b) {
			for (int dx = -REACH; dx <= REACH; dx++) for (int dz = -REACH; dz <= REACH; dz++) {
				double d = Math.hypot(dx, dz), rim = rim(Math.atan2(dz, dx));
				if (d > rim + EJECTA) continue;
				int g = topAt(b, ox + dx, oz + dz);
				if (g == NO_GROUND) continue;
				double u = d / rim, wanted = g + offset(d, rim);
				boolean scorched = u < 0.9;
				int top = scorched ? (int) Math.round(wanted) : (int) Math.floor(wanted);
				for (int y = g; y > top; y--) b.set(ox + dx, y, oz + dz, Blocks.AIR.defaultBlockState());
				for (int y = g + 1; y < top; y++) b.set(ox + dx, y, oz + dz, of(Blocks.END_STONE));
				b.set(ox + dx, top, oz + dz, skin(dx, top, dz, u));
				if (u < 0.4) b.set(ox + dx, top - 1, oz + dz, skin(dx, top - 1, dz, u));
				if (scorched) continue;
				if (u >= 0.93 && u <= 1.12 && hash(dx, 3, dz) < 0.3) b.set(ox + dx, top + 1, oz + dz, crust(dx, dz));
				else if (wanted - top >= 0.5) b.set(ox + dx, top + 1, oz + dz, lip(dx, dz, u));
			}
		}

		/** A piece of the broken crust on the rim: bricks, or a stair or slab turned any way. */
		private BlockState crust(int dx, int dz) {
			double n = hash(dx, 4, dz);
			if (n < 0.3) return of(Blocks.END_STONE_BRICKS);
			Half half = hash(dx, 5, dz) < 0.5 ? Half.BOTTOM : Half.TOP;
			if (n < 0.7) return Blocks.END_STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.from2DDataValue((int) (hash(dx, 6, dz) * 4))).setValue(StairBlock.HALF, half);
			return Blocks.END_STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, half == Half.TOP ? SlabType.TOP : SlabType.BOTTOM);
		}

		/** A half step that makes the rim and its slope read smooth: a slab on the inside, a stair that rises towards the middle on the way out. */
		private BlockState lip(int dx, int dz, double u) {
			if (u <= 1.0) return Blocks.END_STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
			return Blocks.END_STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, towards(-dx, -dz)).setValue(StairBlock.HALF, Half.BOTTOM);
		}

		/** End stone on the wall, getting darker with patches of obsidian, and crying obsidian near the bottom. */
		private BlockState skin(int dx, int y, int dz, double u) {
			if (u >= 0.9) return of(Blocks.END_STONE);
			double n = hash(Math.floorDiv(dx, 2), y, Math.floorDiv(dz, 2)), p = (0.9 - u) / 0.6;
			if (u < 0.3) return of(n < 0.6 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
			return of(n < p * 0.85 ? Blocks.OBSIDIAN : Blocks.END_STONE);
		}

		/** The horizontal direction that points along (dx, dz) on its longer axis. */
		private static Direction towards(int dx, int dz) {
			return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
		}

		/** The meteor: a lumpy dome of obsidian, dark stone and crying obsidian, half buried at the bottom of the bowl, with three cracks across it. */
		private void meteor(Builder b) {
			double p3 = ((seed >>> 16) & 255L) / 40.0, start = ((seed >>> 24) & 255L) / 40.0;
			for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int y = BOTTOM - 1; y <= BOTTOM + 4; y++) {
				double angle = Math.atan2(dz, dx), radius = 3.2 + 0.5 * Math.sin(2 * angle + p3) + 0.4 * Math.sin(3 * angle - p3);
				double across = Math.hypot(dx, dz) / radius, up = (y - BOTTOM) / 3.5;
				if (across * across + up * up > 1.0) continue;
				boolean crack = false;
				for (int k = 0; k < 3; k++) {
					double a = start + k * 2.1;
					crack |= Math.abs(dx * Math.sin(a) - dz * Math.cos(a)) < 0.6 && dx * Math.cos(a) + dz * Math.sin(a) > 0;
				}
				double n = hash(dx, y, dz);
				set(b, dx, y, dz, of(crack || n > 0.85 ? Blocks.CRYING_OBSIDIAN : n < 0.6 ? Blocks.OBSIDIAN : Blocks.BLACKSTONE));
			}
		}

		/** Thin lines of crying obsidian that run out of the meteor across the bowl and a little way over the rim. */
		private void cracks(Builder b) {
			double start = (seed & 1023L) / 163.0;
			for (int k = 0; k < 4; k++) {
				double angle = start + k * Math.PI / 2 + (hash(k, 1, 5) - 0.5) * 0.6;
				for (double d = 4.5; d < rim(angle) + 3; d += 0.5) {
					double sideways = 0.9 * Math.sin(d * 0.4 + k * 2);
					int dx = (int) Math.round(Math.cos(angle) * d - Math.sin(angle) * sideways), dz = (int) Math.round(Math.sin(angle) * d + Math.cos(angle) * sideways);
					int top = topAt(b, ox + dx, oz + dz);
					if (top != NO_GROUND) b.set(ox + dx, top, oz + dz, of(Blocks.CRYING_OBSIDIAN));
				}
			}
		}

		/** A 5 x 5 base of obsidian and crying obsidian on top of the meteor, with a 3 x 3 purpur top whose edges are stairs. */
		private void altar(Builder b) {
			for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) set(b, dx, ALTAR_TOP - 1, dz, of((dx + dz) % 2 == 0 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN));
			for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
				BlockState state = of(Blocks.PURPUR_BLOCK);
				if ((dx == 0) != (dz == 0)) state = Blocks.PURPUR_STAIRS.defaultBlockState().setValue(StairBlock.FACING, towards(-dx, -dz)).setValue(StairBlock.HALF, Half.BOTTOM);
				set(b, dx, ALTAR_TOP, dz, state);
			}
			for (int[] at : new int[][] {{2, 2}, {-2, -2}}) set(b, at[0], ALTAR_TOP, at[1], Blocks.END_ROD.defaultBlockState().setValue(EndRodBlock.FACING, Direction.UP));
		}

		/** A few clumps of rock that rolled down the wall into the bowl. */
		private void boulders(Builder b) {
			for (int k = 0; k < 4; k++) {
				double angle = (k + hash(k, 7, 1)) * Math.PI / 2, radius = rim(angle) * (0.5 + 0.2 * hash(k, 8, 1));
				int dx = (int) Math.round(Math.cos(angle) * radius), dz = (int) Math.round(Math.sin(angle) * radius);
				Block block = k % 2 == 0 ? Blocks.END_STONE : Blocks.OBSIDIAN;
				for (int[] at : new int[][] {{0, 0}, {1, 0}, {0, 1}}) {
					int top = topAt(b, ox + dx + at[0], oz + dz + at[1]);
					if (top != NO_GROUND) b.set(ox + dx + at[0], top + 1, oz + dz + at[1], of(block));
				}
				int top = topAt(b, ox + dx, oz + dz);
				if (top != NO_GROUND) b.set(ox + dx, top + 1, oz + dz, of(block));
			}
		}

		/** Streaks of thrown end stone and obsidian chunks running out from the rim over the ground, sparser the further they go. */
		private void rays(Builder b) {
			double start = ((seed >>> 32) & 255L) / 40.0;
			for (int k = 0; k < 7; k++) {
				double angle = start + (k + (hash(k, 9, 2) - 0.5) * 0.8) * 2 * Math.PI / 7, rim = rim(angle);
				for (double d = rim * 0.97; d < REACH - 0.5; d += 0.6) {
					double far = (d - rim) / (REACH - 0.5 - rim), side = (hash(k, (int) (d * 3), 11) - 0.5) * 2.2 * (1 - far * 0.5);
					if (hash(k, (int) (d * 7), 12) > 1.0 * (1 - far * 0.45)) continue;
					int dx = (int) Math.round(Math.cos(angle) * d - Math.sin(angle) * side), dz = (int) Math.round(Math.sin(angle) * d + Math.cos(angle) * side);
					int top = topAt(b, ox + dx, oz + dz);
					if (top == NO_GROUND) continue;
					double n = hash(dx, 13, dz);
					BlockState chunk = of(n < 0.2 ? Blocks.END_STONE : n < 0.8 ? Blocks.OBSIDIAN : Blocks.CRYING_OBSIDIAN);
					b.set(ox + dx, top + 1, oz + dz, chunk);
					if (far < 0.6 && hash(dx, 14, dz) < 0.45) b.set(ox + dx, top + 2, oz + dz, chunk);
					int sideTop = topAt(b, ox + dx + 1, oz + dz);
					if (far < 0.7 && sideTop != NO_GROUND && hash(dx, 15, dz) < 0.5) b.set(ox + dx + 1, sideTop + 1, oz + dz, chunk);
				}
			}
		}

		/** Angle of spike i: eleven around the ring, spaced unevenly. */
		private double spikeAngle(int i) {
			return (i + (hash(i, 1, 7) - 0.5) * 0.8) * 2 * Math.PI / SPIKES;
		}

		/** One spike of obsidian that grows from the rim or the upper wall and leans over the bowl. Two are broken short. A vein of crying obsidian runs up its side and the tip is crying obsidian. */
		private void spike(Builder b, int i) {
			double angle = spikeAngle(i), rim = rim(angle), baseR = rim * (0.88 + 0.17 * hash(i, 2, 7));
			boolean broken = i == 3 || i == 8;
			double length = broken ? 3 + hash(i, 3, 7) * 3 : 9 + hash(i, 3, 7) * 7;
			// 15 to 28 degrees off the vertical, and the tip stays over the outer part of the bowl so the spikes make a ring
			double lean = Math.min(Math.toRadians(15 + hash(i, 4, 7) * 13), Math.asin(Mth.clamp(baseR * 0.3 / length, 0.0, 1.0)));
			double bx = Math.cos(angle) * baseR, bz = Math.sin(angle) * baseR, by = oy - 1 + Math.floor(offset(baseR, rim));
			double sx = -Math.cos(angle) * Math.sin(lean), sy = Math.cos(lean), sz = -Math.sin(angle) * Math.sin(lean);
			// it starts a few blocks inside the ground, so the real ground under the foot never leaves a gap
			for (double t = -4; t <= length; t += 0.3) {
				double along = Math.max(0.0, t / length), r = Mth.lerp(along, 1.8, 0.5), px = bx + sx * t, py = by + sy * t, pz = bz + sz * t;
				BlockState state = of(along > 0.85 ? Blocks.CRYING_OBSIDIAN : Blocks.OBSIDIAN);
				for (int x = (int) Math.round(px - r); x <= Math.round(px + r); x++) for (int y = (int) Math.round(py - r); y <= Math.round(py + r); y++) for (int z = (int) Math.round(pz - r); z <= Math.round(pz + r); z++) {
					if (Math.sqrt((x - px) * (x - px) + (y - py) * (y - py) + (z - pz) * (z - pz)) <= r) b.set(ox + x, (int) y, oz + z, state);
				}
				if (!broken && along > 0.1 && along <= 0.85) b.set(ox + (int) Math.round(px - Math.sin(angle) * r * 0.75), (int) Math.round(py), oz + (int) Math.round(pz + Math.cos(angle) * r * 0.75), of(Blocks.CRYING_OBSIDIAN));
			}
			if (broken) return;
			// a small shard hangs in the air just over the tip
			int x = (int) Math.round(bx + sx * (length + 2)), y = (int) Math.round(by + sy * (length + 2)), z = (int) Math.round(bz + sz * (length + 2));
			b.set(ox + x, y, oz + z, of(i % 2 == 0 ? Blocks.END_STONE : Blocks.OBSIDIAN));
			if (hash(i, 5, 7) < 0.5) b.set(ox + x, y + 1, oz + z, of(Blocks.OBSIDIAN));
		}

		/** Three chorus plants on end stone on the outer slope of the rim: a stem, one arm, a flower on each tip. */
		private void chorus(WorldGenLevel level, Builder b) {
			List<BlockPos> plants = new ArrayList<>();
			for (double angle : new double[] {1.0, 2.9, 4.6}) {
				double radius = rim(angle) + 3.5;
				int x = ox + (int) Math.round(Math.cos(angle) * radius), z = oz + (int) Math.round(Math.sin(angle) * radius), top = topAt(b, x, z);
				if (top == NO_GROUND) continue;
				int height = 3 + (int) (hash(x, 78, z) * 2);
				Direction arm = Direction.from2DDataValue((int) (hash(x, 79, z) * 4));
				b.set(x, top, z, of(Blocks.END_STONE));
				for (int y = 1; y <= height; y++) plants.add(new BlockPos(x, top + y, z));
				plants.add(new BlockPos(x, top + 2, z).relative(arm));
				plants.add(new BlockPos(x, top + 3, z).relative(arm));
				for (BlockPos tip : new BlockPos[] {new BlockPos(x, top + height + 1, z), new BlockPos(x, top + 4, z).relative(arm)}) {
					b.set(tip.getX(), tip.getY(), tip.getZ(), Blocks.CHORUS_FLOWER.defaultBlockState().setValue(ChorusFlowerBlock.AGE, 5));
				}
			}
			for (BlockPos pos : plants) b.set(pos.getX(), pos.getY(), pos.getZ(), Blocks.CHORUS_PLANT.defaultBlockState());
			// with every block in place, each plant block can link to its neighbours
			for (BlockPos pos : plants) {
				if (b.box().isInside(pos)) b.set(pos.getX(), pos.getY(), pos.getZ(), ChorusPlantBlock.getStateWithConnections(level, pos, Blocks.CHORUS_PLANT.defaultBlockState()));
			}
		}

		private void spawnShulker(WorldGenLevel level, BoundingBox chunkBB) {
			BlockPos pos = new BlockPos(ox, oy + ALTAR_TOP + 1, oz);
			if (!chunkBB.isInside(pos)) return;
			RiftShulkerEntity shulker = RiftShulkerEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (shulker == null) return;
			shulker.setPersistenceRequired();
			shulker.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
			shulker.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			level.addFreshEntityWithPassengers(shulker);
		}

		/** Sets a block at dx/dz from the middle and y over the first free block above the old ground in the middle. */
		private void set(Builder b, int dx, int y, int dz, BlockState state) {
			b.set(ox + dx, oy + y, oz + dz, state);
		}

		private static BlockState of(Block block) {
			return block.defaultBlockState();
		}

		private double hash(int x, int y, int z) {
			long h = seed ^ (x * 341873128712L) ^ (y * 132897987541L) ^ (z * 1442695040888963407L);
			h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
			h = (h ^ (h >>> 32)) * 0x94D049BB133111EBL;
			return ((h >>> 11) & 0xFFFF) / 65536.0;
		}
	}

	/** Places blocks only inside the chunk being generated, and never over the loot chest. */
	private record Builder(WorldGenLevel level, BoundingBox box) {
		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			if (level.getBlockState(pos).is(Blocks.CHEST)) return;
			level.setBlock(pos, state, 2);
		}

		void container(int x, int y, int z, BlockState state, RandomSource random, ResourceKey<LootTable> loot) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			level.setBlock(pos, state, 2);
			RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
		}
	}
}
