package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.BiFunction;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SculkGolemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Echo Shrine (id "echo_shrine"): a ruined altar sanctum that stands free in an open cave room at Ancient City height. A half-broken stepped podium
 * carries the altar with a sculk catalyst, a curved deepslate apse rises behind it and two uneven pillars flank it. A worn path leads up to the front.
 * Two shriekers never summon a warden (they blind nearby players instead, see SculkShriekerMixin). The Sculk Golem lives here and always drops the
 * Echo armor trim template; one chest and one barrel hold deep dark loot. A blobby patch of real deep_dark biome grows around the altar and sculk,
 * sensors and shriekers spread over the cave floors inside it. Same one-piece, place-only-your-own-chunk setup as ThornGrove.
 */
public final class EchoShrine {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "echo_shrine");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/echo_shrine"));
	public static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/echo_shrine_barrel"));
	public static final MapCodec<ShrineStructure> CODEC = Structure.simpleCodec(ShrineStructure::new);
	public static StructureType<ShrineStructure> TYPE;
	public static StructurePieceType PIECE;

	public static final int BIOME_R = 28; // furthest the deep dark patch can reach from the altar
	public static final int MIN_Y = -58, MAX_Y = -40; // the floor has to be in here, about Ancient City height
	public static final int NO_FLOOR = Integer.MIN_VALUE;
	private static final double ZONE_MIN = 17.0, ZONE_MAX = 25.0;
	private static final double RING_PEAK = 0.8; // zone fraction out to which the sculk stays at full strength
	private static final int HEADROOM = 6; // air blocks needed above a floor
	private static final int ROOM_R = 7; // how far out from the middle the room is checked
	private static final int CLEAR_R = 19; // the cleared dome never gets wider than this
	private static final double[] TIER_R = {8.0, 6.0, 4.4};
	private static final double[] BITE_AT = {-0.6, 2.5, 0.0}; // angle of the broken spot in each tier
	private static final double[] BITE_DEPTH = {1.8, 1.0, 0.0};
	private static final double[] RIBS = {0.08, 0.5, 0.92}; // where the apse wall is buttressed, 0 = west end, 1 = east end
	private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	private EchoShrine() {
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new ShrinePiece(tag));
	}

	public static boolean isInside(ServerLevel level, BlockPos pos) {
		return level.structureManager().getStructureWithPieceAt(pos, holder -> holder.value() instanceof ShrineStructure).isValid();
	}

	/** Y of the first air block over a cave floor in this column, or NO_FLOOR. Needs solid ground below and HEADROOM air above. */
	public static int caveFloor(NoiseColumn column) {
		for (int y = MAX_Y; y >= MIN_Y; y--) {
			if (isFloor(column, y)) return y;
		}
		return NO_FLOOR;
	}

	private static boolean isFloor(NoiseColumn column, int y) {
		BlockState below = column.getBlock(y - 1);
		if (below.isAir() || !below.getFluidState().isEmpty()) return false;
		for (int i = 0; i < HEADROOM; i++) {
			if (!column.getBlock(y + i).isAir()) return false;
		}
		return true;
	}

	/** Floor y for a shrine at x/z, but only when it is an open cave room: most columns around it need a floor within a few blocks of the same height. */
	public static OptionalInt openFloor(BiFunction<Integer, Integer, NoiseColumn> columns, int x, int z) {
		int y = caveFloor(columns.apply(x, z));
		if (y == NO_FLOOR) return OptionalInt.empty();
		int open = 0;
		for (int k = 0; k < 8; k++) {
			double a = k * Math.PI / 4;
			NoiseColumn near = columns.apply(x + (int) Math.round(Math.cos(a) * ROOM_R), z + (int) Math.round(Math.sin(a) * ROOM_R));
			for (int dy = -3; dy <= 3; dy++) {
				if (isFloor(near, y + dy)) {
					open++;
					break;
				}
			}
		}
		return open >= 6 ? OptionalInt.of(y) : OptionalInt.empty();
	}

	public static class ShrineStructure extends Structure {
		public ShrineStructure(StructureSettings settings) {
			super(settings);
		}

		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
			OptionalInt floor = openFloor((cx, cz) -> ctx.chunkGenerator().getBaseColumn(cx, cz, ctx.heightAccessor(), ctx.randomState()), x, z);
			if (floor.isEmpty()) return Optional.empty();
			int fy = floor.getAsInt();
			long seed = ctx.random().nextLong();
			return Optional.of(new GenerationStub(new BlockPos(x, fy, z), b -> b.addPiece(new ShrinePiece(x, fy, z, seed))));
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class ShrinePiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;

		public ShrinePiece(int x, int y, int z, long seed) {
			// the box is as big as the biome sphere so every chunk inside it gets a postProcess call
			super(PIECE, 0, new BoundingBox(x - BIOME_R, Math.max(y - BIOME_R, -64), z - BIOME_R, x + BIOME_R, y + BIOME_R, z + BIOME_R));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed;
		}

		ShrinePiece(CompoundTag tag) {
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
			clearing(b);
			podium(b);
			apse(b);
			approach(b);
			pillars(b);
			altar(b);
			details(b);
			// chest and barrel go in last and nothing after this may replace them
			b.container(ox - 4, standY(-4, -5), oz - 5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), random, CHEST_LOOT);
			b.container(ox + 4, standY(4, -5), oz - 5, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), random, BARREL_LOOT);
			spawnGolem(level, chunkBB);
			creep(b);
			deepDark(level, chunkPos);
		}

		/** Opens a wobbly dome of air above and around the sanctum, so it stands in free space even in a tight cave. */
		private void clearing(Builder b) {
			for (int dx = -CLEAR_R; dx <= CLEAR_R; dx++) for (int dz = -CLEAR_R; dz <= CLEAR_R; dz++) {
				double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
				double r = 14.0 + 4.0 * Mth.clamp((ring(a, 1.5, 55) - 0.25) / 0.5, 0.0, 1.0);
				if (d > r + 1.0) continue;
				for (int dy = 0; dy <= 13; dy++) {
					int x = ox + dx, y = oy + dy, z = oz + dz;
					double e = d * d / (r * r) + dy * dy / 144.0 + 0.5 * (smooth(x * 0.25, y * 0.25, z * 0.25) - 0.5);
					if (e <= 1.0) b.set(x, y, z, of(Blocks.AIR));
				}
			}
		}

		private double tierRadius(int tier, double angle) {
			double r = TIER_R[tier] * (0.97 + 0.06 * ring(angle, 1.4, 20 + tier * 13));
			// one bite out of the two lower tiers, the top one stays whole
			double off = Math.abs(Math.atan2(Math.sin(angle - BITE_AT[tier]), Math.cos(angle - BITE_AT[tier])));
			return r - BITE_DEPTH[tier] * Math.max(0.0, 1.0 - off / 0.45);
		}

		/** Highest podium tier standing at this spot (0 widest, 2 top), or -1 when there is none. */
		private int tier(int dx, int dz) {
			double d = Math.hypot(dx / 1.1, dz), a = Math.atan2(dz, dx);
			for (int t = 2; t >= 0; t--) {
				if (d <= tierRadius(t, a)) return t;
			}
			return -1;
		}

		/** Y where something standing at this spot has its feet. */
		private int standY(int dx, int dz) {
			return oy + tier(dx, dz) + 1;
		}

		private void podium(Builder b) {
			plinth(b);
			for (int dx = -11; dx <= 11; dx++) for (int dz = -11; dz <= 11; dz++) {
				int t = tier(dx, dz);
				if (t < 0) continue;
				int x = ox + dx, z = oz + dz;
				for (int y = oy; y < oy + t; y++) b.set(x, y, z, of(hash(x, y, z) < 0.08 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS));
				// the rim of every tier is a ring of stairs that step down to what lies below
				Direction lower = null;
				for (Direction side : SIDES) {
					if (tier(dx + side.getStepX(), dz + side.getStepZ()) < t) lower = side;
				}
				b.set(x, oy + t, z, lower != null ? stairs(lower.getOpposite()) : surface(x, z, t));
			}
		}

		/** Rock under the podium that narrows layer by layer with a ragged edge, so it hangs like a plinth and not like a disc. */
		private void plinth(Builder b) {
			for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) {
				double d = Math.hypot(dx / 1.1, dz);
				for (int k = 1; k <= 8; k++) {
					int x = ox + dx, y = oy - k, z = oz + dz;
					double reach = 7.8 - 0.8 * k + 2.4 * (smooth(x * 0.3, y * 0.3, z * 0.3) - 0.5);
					if (d > reach || !b.air(x, y, z)) continue;
					double n = hash(x, y, z);
					b.set(x, y, z, of(n < 0.4 ? Blocks.COBBLED_DEEPSLATE : n < 0.78 ? Blocks.DEEPSLATE : Blocks.TUFF));
				}
			}
		}

		private BlockState surface(int x, int z, int t) {
			double fine = hash(x, t, z);
			// a few veins of sculk on the lower tiers, the top one stays clean
			if (t < 2 && smooth(x * 0.3 + 5, 0, z * 0.3 - 4) > 0.8) return of(Blocks.SCULK);
			if (t == 0) return of(fine < 0.1 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES);
			if (t == 1) return of(fine < 0.08 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
			return of(fine < 0.06 ? Blocks.DEEPSLATE_BRICKS : Blocks.POLISHED_DEEPSLATE);
		}

		/** Half ring of deepslate behind the altar with a slab cap, three inward buttresses with lantern posts and two breaks. */
		private void apse(Builder b) {
			double gap = hash(1, 2, 3) < 0.5 ? 0.2 : 0.8;
			double chip = 1.0 - gap;
			for (int dx = -13; dx <= 13; dx++) for (int dz = -13; dz < 0; dz++) {
				double d = Math.hypot(dx, dz), a = Math.atan2(dz, dx);
				double s = (a + Math.PI) / Math.PI;
				if (s < 0.04 || s > 0.96) continue;
				double wallR = 9.3 + 0.6 * (ring(a, 1.7, 31) - 0.5);
				double arc = Math.PI * wallR;
				double ribDist = Math.min(Math.abs(s - RIBS[0]), Math.min(Math.abs(s - RIBS[1]), Math.abs(s - RIBS[2]))) * arc;
				boolean rib = ribDist < 1.0;
				double off = d - wallR;
				if (off < (rib ? -2.4 : -1.0) || off > 1.0) continue;
				int x = ox + dx, z = oz + dz;
				int top = (int) (5.0 + 3.0 * Math.pow(Math.sin(Math.PI * s), 0.7) + (rib ? 1.5 : 0.0));
				boolean stump = Math.abs(s - gap) * arc < 1.5;
				boolean chipped = !rib && !stump && Math.abs(s - chip) * arc < 1.3;
				if (stump) top = 1 + (int) (hash(x, 5, z) * 2);
				if (chipped) top -= 2;
				for (int dy = 0; dy < top; dy++) b.set(x, oy + dy, z, apseBlock(x, oy + dy, z, dy, top, rib, stump, chipped, dx, dz));
				if (rib && ribDist < 0.5 && off < -1.6) {
					// the lantern sits on a wall post on top of the buttress
					b.set(x, oy + top, z, of(Blocks.POLISHED_DEEPSLATE_WALL));
					b.set(x, oy + top + 1, z, of(Blocks.SOUL_LANTERN));
				}
				int foundation = 1 + (int) (hash(x, 6, z) * 4);
				for (int k = 1; k <= foundation && b.air(x, oy - k, z); k++) b.set(x, oy - k, z, of(Blocks.COBBLED_DEEPSLATE));
			}
		}

		private BlockState apseBlock(int x, int y, int z, int dy, int top, boolean rib, boolean stump, boolean chipped, int dx, int dz) {
			boolean cap = dy == top - 1;
			if (stump) return of(cap ? Blocks.COBBLED_DEEPSLATE_SLAB : Blocks.COBBLED_DEEPSLATE);
			if (cap && chipped) return stairs(Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.WEST : Direction.EAST) : Direction.SOUTH);
			if (cap) return of(rib ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICK_SLAB);
			if (rib) return of(dy % 4 == 3 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE);
			if (dy < 2 && smooth(x * 0.4 + 7, y * 0.4, z * 0.4 - 3) > 0.78) return of(Blocks.SCULK);
			if (dy == 0) return of(Blocks.POLISHED_DEEPSLATE);
			if (dy == top - 2) return of(Blocks.DEEPSLATE_TILES);
			return of(hash(x, y, z) < 0.06 ? Blocks.CRACKED_DEEPSLATE_BRICKS : Blocks.DEEPSLATE_BRICKS);
		}

		/** Straight path from the front of the podium: tiles in the middle, a slab curb on both sides, frayed at the far end and a few lantern posts. */
		private void approach(Builder b) {
			int length = 9;
			for (int i = 0; i <= length; i++) {
				int z = oz + 7 + i;
				double fray = i > 5 ? 0.18 * (i - 5) : 0.0;
				for (int x = ox - 2; x <= ox + 2; x++) {
					if (hash(x, 1, z) < fray) continue;
					if (b.air(x, oy - 1, z) || !b.air(x, oy, z)) continue;
					if (Math.abs(x - ox) == 2) {
						b.set(x, oy, z, of(Blocks.DEEPSLATE_BRICK_SLAB));
					} else {
						b.set(x, oy - 1, z, of(hash(x, 0, z) < 0.12 ? Blocks.CRACKED_DEEPSLATE_TILES : Blocks.DEEPSLATE_TILES));
					}
				}
				if (i != 1 && i != 5) continue;
				for (int side = -1; side <= 1; side += 2) {
					int px = ox + 3 * side;
					if (b.air(px, oy - 1, z) || !b.air(px, oy, z)) continue;
					b.set(px, oy, z, of(Blocks.POLISHED_DEEPSLATE));
					if (i == 1) {
						b.set(px, oy + 1, z, of(Blocks.POLISHED_DEEPSLATE_WALL));
						b.set(px, oy + 2, z, of(Blocks.SOUL_LANTERN));
					} else if (side < 0) {
						b.set(px, oy + 1, z, candles(2));
					}
				}
			}
		}

		/** One tall, whole pillar with a 2x2 foot and one snapped-off 1x1 pillar on the other side of the altar. */
		private void pillars(Builder b) {
			pillar(b, -5, -2, 7, true);
			pillar(b, 5, -1, 4, false);
		}

		private void pillar(Builder b, int dx, int dz, int height, boolean wide) {
			int x = ox + dx, z = oz + dz, y0 = standY(dx, dz);
			if (wide) {
				for (int ix = 0; ix <= 1; ix++) for (int iz = 0; iz <= 1; iz++) {
					for (int y = standY(dx + ix, dz + iz) - 1; y <= y0 + 1; y++) b.set(x + ix, y, z + iz, of(y == y0 + 1 ? Blocks.CHISELED_DEEPSLATE : Blocks.POLISHED_DEEPSLATE));
				}
			} else {
				b.set(x, y0, z, of(Blocks.CHISELED_DEEPSLATE));
			}
			for (int y = y0 + (wide ? 2 : 1); y < y0 + height - 1; y++) b.set(x, y, z, of(Blocks.POLISHED_DEEPSLATE_WALL));
			if (wide) {
				b.set(x, y0 + height - 1, z, of(Blocks.CHISELED_DEEPSLATE));
				b.set(x, y0 + height, z, of(Blocks.SOUL_LANTERN));
			} else {
				b.set(x, y0 + height - 1, z, stairs(Direction.EAST)); // the broken top
				b.set(x, y0 + height, z, of(Blocks.SOUL_LANTERN));
				b.set(x - 2, standY(dx - 2, dz + 1), z + 1, of(Blocks.COBBLED_DEEPSLATE_SLAB));
				b.set(x + 1, standY(dx + 1, dz + 2), z + 2, stairs(Direction.WEST));
			}
		}

		/** Altar on the top tier in light tuff so it stands out from the dark stone: a stepped block with the catalyst in the middle and candles at both ends. */
		private void altar(Builder b) {
			int y = oy + 3;
			for (int dx = -2; dx <= 2; dx++) {
				b.set(ox + dx, y, oz - 1, of(dx == 0 ? Blocks.CHISELED_TUFF_BRICKS : Blocks.POLISHED_TUFF));
				if (Math.abs(dx) <= 1) b.set(ox + dx, y, oz - 2, of(Blocks.POLISHED_TUFF));
				if (Math.abs(dx) <= 1) b.set(ox + dx, y, oz, Blocks.TUFF_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
			}
			b.set(ox, y + 1, oz - 1, of(Blocks.SCULK_CATALYST));
			b.set(ox - 1, y + 1, oz - 1, of(Blocks.POLISHED_TUFF_SLAB));
			b.set(ox + 1, y + 1, oz - 1, of(Blocks.POLISHED_TUFF_SLAB));
			b.set(ox - 2, y + 1, oz - 1, candles(3));
			b.set(ox + 2, y + 1, oz - 1, candles(3));
			b.set(ox, oy + 2, oz + 2, of(Blocks.POLISHED_DEEPSLATE)); // the golem always has ground under its feet
		}

		/** Two shriekers (no warden) on the podium and two sensors lower down. */
		private void details(Builder b) {
			BlockState shrieker = of(Blocks.SCULK_SHRIEKER).setValue(SculkShriekerBlock.CAN_SUMMON, false);
			for (int[] p : new int[][] {{-4, 3}, {4, 3}}) {
				int y = standY(p[0], p[1]);
				b.set(ox + p[0], y - 1, oz + p[1], of(Blocks.SCULK));
				b.set(ox + p[0], y, oz + p[1], shrieker);
			}
			for (int[] p : new int[][] {{-7, 3}, {7, 1}}) {
				int y = standY(p[0], p[1]);
				b.set(ox + p[0], y - 1, oz + p[1], of(Blocks.SCULK));
				b.set(ox + p[0], y, oz + p[1], of(Blocks.SCULK_SENSOR));
			}
		}

		private void spawnGolem(WorldGenLevel level, BoundingBox chunkBB) {
			BlockPos pos = new BlockPos(ox, oy + 3, oz + 2);
			if (!chunkBB.isInside(pos)) return;
			SculkGolemEntity golem = SculkGolemEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (golem == null) return;
			golem.setPersistenceRequired();
			golem.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
			golem.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			level.addFreshEntityWithPassengers(golem);
		}

		/**
		 * Sculk spreading over every cave surface inside the deep dark patch: veins on floors, walls and ceilings, sculk floor patches with the odd
		 * sensor or shrieker. Thickest in a ring around the podium and thinning out toward the edge of the patch, only a little on the ruin itself. Runs last.
		 */
		private void creep(Builder b) {
			BoundingBox area = getBoundingBox(), c = b.box();
			BlockState shrieker = Blocks.SCULK_SHRIEKER.defaultBlockState().setValue(SculkShriekerBlock.CAN_SUMMON, false);
			List<BlockPos> shriekers = new ArrayList<>(); // keeps shriekers apart, otherwise the zone is constant Darkness
			for (int x = Math.max(area.minX(), c.minX()); x <= Math.min(area.maxX(), c.maxX()); x++)
			for (int z = Math.max(area.minZ(), c.minZ()); z <= Math.min(area.maxZ(), c.maxZ()); z++)
			for (int y = Math.max(area.minY(), c.minY()); y <= Math.min(area.maxY(), c.maxY()); y++) {
				double f = zoneFraction(x - ox, y - oy, z - oz);
				if (f >= 1.0 || !b.air(x, y, z)) continue;
				// little on the ruin, thick in a ring around it, fading out toward the edge of the zone
				double fade = f < RING_PEAK ? 1.0 : (1.0 - f) / (1.0 - RING_PEAK);
					double weight = Math.pow(fade, 0.8) * (0.1 + 0.9 * Mth.clamp((Math.hypot(x - ox, z - oz) - 10.0) / 4.0, 0.0, 1.0));
				double threshold = 0.93 - 0.7 * weight;
				double patch = smooth(x * 0.2, y * 0.2, z * 0.2);
				if (patch < threshold) continue;
				BlockPos pos = new BlockPos(x, y, z);
				if (patch > threshold + 0.04 && b.is(x, y - 1, z, BlockTags.BASE_STONE_OVERWORLD)) {
					b.set(x, y - 1, z, Blocks.SCULK.defaultBlockState());
					double r = hash(x * 3 + 1, y, z * 3 + 2);
					if (Math.hypot(x - ox, z - oz) > 14) { // keep the shrine's own floor to the shrine's own blocks
						if (r < 0.004 && shriekers.stream().noneMatch(o -> o.distSqr(pos) < 36)) { shriekers.add(pos); b.set(x, y, z, shrieker); continue; }
						if (r > 0.985) { b.set(x, y, z, Blocks.SCULK_SENSOR.defaultBlockState()); continue; }
					}
				}
				BlockState vein = Blocks.SCULK_VEIN.defaultBlockState();
				boolean any = false;
				for (Direction dir : Direction.values()) {
					if (b.sturdy(pos.relative(dir), dir.getOpposite()) && hash(x, y * 7 + dir.ordinal(), z) < 0.8) {
						vein = vein.setValue(MultifaceBlock.getFaceProperty(dir), true);
						any = true;
					}
				}
				if (any) b.set(x, y, z, vein);
			}
		}

		/** Turns the blob around the altar into deep_dark; the rest of the chunk keeps its biome. */
		private void deepDark(WorldGenLevel level, ChunkPos chunkPos) {
			ChunkAccess chunk = level.getChunk(chunkPos.x(), chunkPos.z());
			Holder<Biome> deepDark = level.registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.DEEP_DARK);
			chunk.fillBiomesFromNoise((qx, qy, qz) -> {
				// biomes are stored per 4x4x4 cell, so look at the middle of it
				return zoneFraction(qx * 4 + 2 - ox, qy * 4 + 2 - oy, qz * 4 + 2 - oz) <= 1.0 ? deepDark : chunk.getNoiseBiome(qx, qy, qz);
			});
			chunk.markUnsaved();
		}

		/** Below 1 inside the deep dark blob, above 1 outside. The edge wanders with the angle and with height, so it is never a circle. */
		private double zoneFraction(double dx, double dy, double dz) {
			double a = Math.atan2(dz, dx);
			double n = 0.65 * ring(a, 1.8, 40) + 0.35 * ring(a, 4.5, 90);
			double radius = ZONE_MIN + (ZONE_MAX - ZONE_MIN) * Mth.clamp((n - 0.25) / 0.5, 0.0, 1.0);
			radius *= 0.88 + 0.24 * smooth(dx * 0.1, dy * 0.1, dz * 0.1);
			return Math.sqrt(dx * dx + dy * dy * 1.6 + dz * dz) / radius;
		}

		private static BlockState of(Block block) {
			return block.defaultBlockState();
		}

		private static BlockState stairs(Direction facing) {
			return Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing);
		}

		private static BlockState candles(int count) {
			return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
		}

		private double hash(int x, int y, int z) {
			long h = seed ^ (x * 341873128712L) ^ (y * 132897987541L) ^ (z * 1442695040888963407L);
			h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
			h = (h ^ (h >>> 32)) * 0x94D049BB133111EBL;
			return ((h >>> 11) & 0xFFFF) / 65536.0;
		}

		/** Smooth value noise between 0 and 1; one lattice cell is one unit. */
		private double smooth(double x, double y, double z) {
			int ix = Mth.floor(x), iy = Mth.floor(y), iz = Mth.floor(z);
			double fx = ease(x - ix), fy = ease(y - iy), fz = ease(z - iz);
			double near = Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy, iz), hash(ix + 1, iy, iz)), Mth.lerp(fx, hash(ix, iy + 1, iz), hash(ix + 1, iy + 1, iz)));
			double far = Mth.lerp(fy, Mth.lerp(fx, hash(ix, iy, iz + 1), hash(ix + 1, iy, iz + 1)), Mth.lerp(fx, hash(ix, iy + 1, iz + 1), hash(ix + 1, iy + 1, iz + 1)));
			return Mth.lerp(fz, near, far);
		}

		private static double ease(double t) {
			return t * t * (3 - 2 * t);
		}

		/** Noise that loops seamlessly around the circle, so a radius can follow it without a seam. */
		private double ring(double angle, double frequency, double salt) {
			return smooth(Math.cos(angle) * frequency + salt, 0, Math.sin(angle) * frequency + salt);
		}
	}

	/** Places blocks only inside the chunk being generated, and never over the loot containers. */
	private record Builder(WorldGenLevel level, BoundingBox box) {
		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			BlockState old = level.getBlockState(pos);
			if (old.is(Blocks.CHEST) || old.is(Blocks.BARREL)) return;
			level.setBlock(pos, state, 2);
		}

		boolean air(int x, int y, int z) {
			BlockPos pos = new BlockPos(x, y, z);
			return box.isInside(pos) && level.getBlockState(pos).isAir();
		}

		boolean is(int x, int y, int z, TagKey<Block> tag) {
			return level.getBlockState(new BlockPos(x, y, z)).is(tag);
		}

		boolean sturdy(BlockPos pos, Direction face) {
			return level.getBlockState(pos).isFaceSturdy(level, pos, face);
		}

		void container(int x, int y, int z, BlockState state, RandomSource random, ResourceKey<LootTable> loot) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			level.setBlock(pos, state, 2);
			RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
		}
	}
}
