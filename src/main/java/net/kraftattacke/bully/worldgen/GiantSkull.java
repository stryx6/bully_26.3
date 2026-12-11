package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.FangRavagerEntity;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.SpeleothemThickness;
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
 * Giant Skull (id "giant_skull"): the bleached skull of a huge horned beast, about 30 blocks long, half sunk in the badlands with its spine
 * trailing behind. The shape is modelled as a smooth distance field (cranium, snout, cheekbones, curled horns, loose lower jaw, with the
 * braincase, mouth, eye sockets, nose and temple holes cut out) and turned into blocks, stairs and slabs, so it reads as one organic bone
 * instead of stacked boxes. The way in is through the open mouth between dripstone teeth; inside the braincase wait one chest, one barrel and
 * the Fang Ravager, which always drops the Fang armor trim template. A few cacti grow around it. Placed like a desert pyramid (spacing 32,
 * separation 8). One code-built piece; the shape is pure maths, so every chunk places exactly its own part and nothing twice. The snout faces
 * south (+z).
 */
public final class GiantSkull {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "giant_skull");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/giant_skull"));
	public static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/giant_skull_barrel"));
	public static final MapCodec<SkullStructure> CODEC = Structure.simpleCodec(SkullStructure::new);
	public static StructureType<SkullStructure> TYPE;
	public static StructurePieceType PIECE;

	private static final int HX = 15, ZN = 25, ZS = 20; // ground footprint: x radius, reach north (spine) and south (yard)
	private static final int SX = 14, SY0 = -1, SY1 = 15, SZ0 = -19, SZ1 = 16; // block range the skull shape can reach
	private static final int MAX_SLOPE = 8;
	private static final double PITCH = Math.toRadians(3), ROLL = Math.toRadians(4); // nose a little down, head a little tilted
	private static final double PC = Math.cos(PITCH), PS = Math.sin(PITCH), RC = Math.cos(ROLL), RS = Math.sin(ROLL), PIVOT_Y = 3.0;
	/** Horn centre line, root to tip: x, y, z, radius. Mirrored to both sides. */
	private static final double[][] HORN = {{6, 9, -6, 2.2}, {9.5, 11.5, -8, 1.7}, {11.8, 11.2, -12, 1.3}, {12, 8.5, -15, 0.9}, {11, 6.5, -16.5, 0.45}};
	/** Cacti around the skull: x, z, height. */
	private static final int[][] CACTI = {{-12, 8, 3}, {12, 2, 2}, {7, 17, 3}};

	private GiantSkull() {
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new SkullPiece(tag));
	}

	public static class SkullStructure extends Structure {
		public SkullStructure(StructureSettings settings) {
			super(settings);
		}

		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
			int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
			for (int[] c : new int[][] {{0, 0}, {-HX + 1, -ZN + 1}, {HX - 1, -ZN + 1}, {-HX + 1, ZS - 1}, {HX - 1, ZS - 1}}) {
				int surface = height(ctx, x + c[0], z + c[1], Heightmap.Types.WORLD_SURFACE_WG);
				if (surface != height(ctx, x + c[0], z + c[1], Heightmap.Types.OCEAN_FLOOR_WG)) return Optional.empty(); // water on the footprint
				lo = Math.min(lo, surface);
				hi = Math.max(hi, surface);
			}
			if (hi - lo > MAX_SLOPE) return Optional.empty();
			int y = height(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG);
			long seed = ctx.random().nextLong();
			return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> b.addPiece(new SkullPiece(x, y, z, seed))));
		}

		private static int height(GenerationContext ctx, int x, int z, Heightmap.Types type) {
			return ctx.chunkGenerator().getBaseHeight(x, z, type, ctx.heightAccessor(), ctx.randomState());
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class SkullPiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;

		SkullPiece(int x, int y, int z, long seed) {
			super(PIECE, 0, new BoundingBox(x - HX, y - 5, z - ZN, x + HX, y + SY1 + 1, z + ZS));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed;
		}

		SkullPiece(CompoundTag tag) {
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
			RandomSource rnd = RandomSource.create(seed);
			ground(b);
			skull(b);
			teeth(b);
			lair(b);
			spine(b, rnd);
			scatter(b, rnd);
			cacti(b);
			b.container(ox - 2, oy, oz - 10, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), random, CHEST_LOOT);
			b.container(ox + 2, oy, oz - 10, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), random, BARREL_LOOT);
			spawnRavager(level, chunkBB);
		}

		/** Packs terracotta under the footprint, lays red sand on top and clears everything above it, so the skull lies in a flat sandy hollow. */
		private void ground(Builder b) {
			for (int dx = -HX; dx <= HX; dx++) for (int dz = -ZN; dz <= ZS; dz++) {
				double fz = dz < 0 ? dz / (double) ZN : dz / (double) ZS;
				if (sq(dx / (double) HX) + sq(fz) > 1.0) continue;
				int x = ox + dx, z = oz + dz;
				for (int y = oy - 4; y <= oy - 2; y++) b.fill(x, y, z, Blocks.TERRACOTTA.defaultBlockState());
				b.set(x, oy - 1, z, noise(dx, dz) < 0.2 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.RED_SAND.defaultBlockState());
				for (int y = oy; y <= oy + SY1; y++) b.set(x, y, z, Blocks.AIR.defaultBlockState());
			}
		}

		/** Turns the distance field into blocks, only for the cells inside this chunk. */
		private void skull(Builder b) {
			BoundingBox box = b.box();
			for (int i = Math.max(-SX, box.minX() - ox); i <= Math.min(SX, box.maxX() - ox); i++)
				for (int j = Math.max(SY0, box.minY() - oy); j <= Math.min(SY1, box.maxY() - oy); j++)
					for (int k = Math.max(SZ0, box.minZ() - oz); k <= Math.min(SZ1, box.maxZ() - oz); k++) {
						BlockState s = cell(i, j, k);
						if (s != null) b.set(ox + i, oy + j, oz + k, s);
					}
		}

		/**
		 * One block of the skull, or null where the shape leaves the world as it is. Eight samples per block decide between a full
		 * block, a stair (a lower half plus one raised side) and a slab, so the curved surface steps in half blocks. Cells whose centre lies
		 * in the braincase, mouth or another hole become air, which keeps the way in and the room inside clear.
		 */
		private BlockState cell(int i, int j, int k) {
			double cy = j + 0.5;
			if (j >= 0 && cavity(i, cy, k) < 0) return Blocks.AIR.defaultBlockState();
			int mask = 0;
			for (int s = 0; s < 8; s++) {
				double dx = (s & 1) != 0 ? 0.25 : -0.25, dy = (s & 2) != 0 ? 0.25 : -0.25, dz = (s & 4) != 0 ? 0.25 : -0.25;
				if (shape(i + dx, cy + dy, k + dz) < 0) mask |= 1 << s;
			}
			int n = Integer.bitCount(mask);
			if (n == 0) return null;
			if (n >= 7) return full(i, j, k);
			boolean bottom = (mask & 0x33) == 0x33, top = (mask & 0xCC) == 0xCC;
			if (bottom) {
				Direction side = side(mask & 0xCC, 0x88, 0x44, 0xC0, 0x0C);
				if (side != null) return stair(i, j, k, side, Half.BOTTOM);
				if (Integer.bitCount(mask & 0xCC) <= 1) return slab(i, j, k, SlabType.BOTTOM);
			}
			if (top) {
				Direction side = side(mask & 0x33, 0x22, 0x11, 0x30, 0x03);
				if (side != null) return stair(i, j, k, side, Half.TOP);
				if (Integer.bitCount(mask & 0x33) <= 1) return slab(i, j, k, SlabType.TOP);
			}
			return n >= 5 ? full(i, j, k) : null;
		}

		/** Which side a pair of samples sits on (east, west, south, north masks), or null if they are not one side. */
		private static Direction side(int pair, int east, int west, int south, int north) {
			if (pair == east) return Direction.EAST;
			if (pair == west) return Direction.WEST;
			if (pair == south) return Direction.SOUTH;
			if (pair == north) return Direction.NORTH;
			return null;
		}

		private boolean solidAt(int i, int j, int k) {
			BlockState s = cell(i, j, k);
			return s != null && !s.isAir();
		}

		/**
		 * Full blocks: bone, with calcite and a little smooth quartz in noisy patches so the surface is weathered, not uniform, and white
		 * terracotta where the skull meets the sand. The bone grain runs along the surface, so no ring face ever looks outward.
		 */
		private BlockState full(int i, int j, int k) {
			if (j <= 0 && hash(i, j, k) < 0.45) return Blocks.DYED_TERRACOTTA.pick(DyeColor.WHITE).defaultBlockState();
			double v = valueNoise(i / 3.5, j / 3.5, k / 3.5);
			if (v < 0.2) return Blocks.CALCITE.defaultBlockState();
			if (v > 0.85) return Blocks.SMOOTH_QUARTZ.defaultBlockState();
			int ex = open(i + 1, j, k) + open(i - 1, j, k), ey = open(i, j + 1, k) + open(i, j - 1, k), ez = open(i, j, k + 1) + open(i, j, k - 1);
			return bone(ey <= ex && ey <= ez ? Direction.Axis.Y : ex <= ez ? Direction.Axis.X : Direction.Axis.Z);
		}

		/** 1 if the neighbouring cell is open to the air (outside the bone or inside a hole), so the ring end of a bone block should not face it. */
		private static int open(int i, int j, int k) {
			double cy = j + 0.5;
			return shape(i, cy, k) >= 0 || j >= 0 && cavity(i, cy, k) < 0 ? 1 : 0;
		}

		/** Stairs and slabs: smooth quartz, with polished diorite for variation and near the ground. */
		private boolean dusty(int i, int j, int k) {
			return j <= 1 || valueNoise(i / 3.5 + 7.3, j / 3.5, k / 3.5) < 0.3;
		}

		private BlockState stair(int i, int j, int k, Direction facing, Half half) {
			BlockState s = dusty(i, j, k) ? Blocks.POLISHED_DIORITE_STAIRS.defaultBlockState() : Blocks.SMOOTH_QUARTZ_STAIRS.defaultBlockState();
			return s.setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
		}

		private BlockState slab(int i, int j, int k, SlabType type) {
			BlockState s = dusty(i, j, k) ? Blocks.POLISHED_DIORITE_SLAB.defaultBlockState() : Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState();
			return s.setValue(SlabBlock.TYPE, type);
		}

		/**
		 * Dripstone teeth: upper teeth hang from the palate along both edges of the mouth, with a longer canine on each side; lower teeth
		 * stand on the jaw bones. Positions come from the shape maths, so every chunk agrees.
		 */
		private void teeth(Builder b) {
			for (int z = 1; z <= 13; z += 2) for (int s = -1; s <= 1; s += 2) {
				for (int k = 5; k >= 1; k--) {
					int x = s * k, j0 = -1;
					if (cavity(x, 0.5, z) >= 0) continue; // not inside the mouth
					for (int j = 0; j <= 8 && j0 < 0; j++) if (solidAt(x, j, z)) j0 = j;
					if (j0 < 2) continue;
					if (z == 9 && k >= 2 && j0 >= 3) {
						b.set(ox + x, oy + j0 - 1, oz + z, tooth(Direction.DOWN, SpeleothemThickness.FRUSTUM));
						b.set(ox + x, oy + j0 - 2, oz + z, tooth(Direction.DOWN, SpeleothemThickness.TIP));
					} else {
						b.set(ox + x, oy + j0 - 1, oz + z, tooth(Direction.DOWN, SpeleothemThickness.TIP));
					}
					break;
				}
			}
			for (int z = 2; z <= 12; z += 2) for (int s = -1; s <= 1; s += 2) {
				placed:
				for (int k = 4; k >= 1; k--) for (int j = 2; j >= 0; j--) {
					int x = s * k;
					if (solidAt(x, j, z) && !solidAt(x, j + 1, z) && cavity(x, j + 1.5, z) < 0) {
						b.set(ox + x, oy + j + 1, oz + z, tooth(Direction.UP, SpeleothemThickness.TIP));
						break placed;
					}
				}
			}
		}

		/** Cobwebs under the dome and an old skull on the floor of the braincase. */
		private void lair(Builder b) {
			b.set(ox - 2, oy + 8, oz - 8, Blocks.COBWEB.defaultBlockState());
			b.set(ox + 3, oy + 6, oz - 5, Blocks.COBWEB.defaultBlockState());
			b.set(ox - 1, oy, oz - 8, Blocks.SKELETON_SKULL.defaultBlockState());
		}

		/** The spine trailing north out of the back of the skull, half sunk in the sand, with broken rib pairs. */
		private void spine(Builder b, RandomSource rnd) {
			for (int dz = -24; dz <= -16; dz++) b.set(ox, oy - 1, oz + dz, bone(Direction.Axis.Z));
			for (int dz = -23; dz <= -18; dz += 2) {
				b.set(ox, oy, oz + dz, bone(Direction.Axis.Y));
				for (int s = -1; s <= 1; s += 2) {
					int len = 2 + rnd.nextInt(3); // 2-4 pieces survive
					int[][] rib = {{2 * s, 0}, {3 * s, 1}, {3 * s, 2}, {2 * s, 3}};
					for (int i = 0; i < len; i++) b.set(ox + rib[i][0], oy + rib[i][1], oz + dz, bone(Direction.Axis.Y));
				}
			}
		}

		/** Dead bushes, loose bones and a few lost teeth around the skull, kept off the skull, the mouth path, the spine and the cacti. */
		private void scatter(Builder b, RandomSource rnd) {
			for (int i = 0; i < 40; i++) {
				int dx = rnd.nextInt(2 * HX - 1) - HX + 1, dz = rnd.nextInt(ZN + ZS - 1) - ZN + 1;
				int k = rnd.nextInt(6);
				boolean skull = Math.abs(dx) <= SX && dz >= SZ0 && dz <= SZ1, path = Math.abs(dx) <= 4 && dz > SZ1, spine = Math.abs(dx) <= 5 && dz < SZ0;
				if (skull || path || spine || nearCactus(dx, dz)) continue;
				BlockState s = k < 3 ? Blocks.DEAD_BUSH.defaultBlockState() : k < 5 ? bone(rnd.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z) : tooth(Direction.UP, SpeleothemThickness.TIP);
				b.setOnGround(ox + dx, oy, oz + dz, s);
			}
		}

		private static boolean nearCactus(int dx, int dz) {
			for (int[] c : CACTI) if (Math.abs(dx - c[0]) <= 2 && Math.abs(dz - c[1]) <= 2) return true;
			return false;
		}

		/** Two or three cacti on red sand around the skull, free on all sides so they survive. */
		private void cacti(Builder b) {
			for (int[] c : CACTI) {
				int x = ox + c[0], z = oz + c[1];
				b.set(x, oy - 1, z, Blocks.RED_SAND.defaultBlockState());
				for (int h = 0; h < c[2]; h++) b.set(x, oy + h, z, Blocks.CACTUS.defaultBlockState());
			}
		}

		/** The Fang Ravager waits inside the braincase and stays near it. */
		private void spawnRavager(WorldGenLevel level, BoundingBox chunkBB) {
			BlockPos pos = new BlockPos(ox, oy, oz - 5);
			if (!chunkBB.isInside(pos)) return;
			FangRavagerEntity ravager = FangRavagerEntity.TYPE.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (ravager == null) return;
			ravager.setPersistenceRequired();
			ravager.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180.0F, 0.0F);
			ravager.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			ravager.setHomeTo(pos, 6);
			level.addFreshEntityWithPassengers(ravager);
		}

		private static BlockState bone(Direction.Axis axis) {
			return Blocks.BONE_BLOCK.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
		}

		private static BlockState tooth(Direction dir, SpeleothemThickness thickness) {
			return Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, dir).setValue(PointedDripstoneBlock.THICKNESS, thickness);
		}

		private double noise(int dx, int dz) {
			return hash(dx, 0, dz);
		}

		private double hash(int x, int y, int z) {
			long h = seed ^ (x * 341873128712L) ^ (y * 0x9E3779B97F4A7C15L) ^ (z * 132897987541L);
			h = (h ^ (h >>> 29)) * 0xBF58476D1CE4E5B9L;
			h = (h ^ (h >>> 32)) * 0x94D049BB133111EBL;
			return ((h >>> 11) & 0xFFFF) / 65536.0;
		}

		/** Smooth value noise in [0, 1), for weathering patches a few blocks wide. */
		private double valueNoise(double x, double y, double z) {
			int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
			double fx = fade(x - x0), fy = fade(y - y0), fz = fade(z - z0), v = 0;
			for (int c = 0; c < 8; c++) {
				int cx = c & 1, cy = (c >> 1) & 1, cz = (c >> 2) & 1;
				v += hash(x0 + cx, y0 + cy, z0 + cz) * (cx == 1 ? fx : 1 - fx) * (cy == 1 ? fy : 1 - fy) * (cz == 1 ? fz : 1 - fz);
			}
			return v;
		}

		private static double fade(double t) {
			return t * t * (3 - 2 * t);
		}
	}

	// --- Skull shape as a signed distance field: negative inside. Local coordinates: block (i, j, k) has its centre at (i, j + 0.5, k),
	// the sand surface is y = 0 and the snout points to +z. ---

	/** The finished shape: bone minus all holes, in world-local coordinates (the tilt is applied here). */
	static double shape(double x, double y, double z) {
		double[] m = model(x, y, z);
		return Math.max(bone(m[0], m[1], m[2]), -holes(m[0], m[1], m[2]));
	}

	/** The holes alone (braincase, mouth, eye sockets, nose, temples), in world-local coordinates. */
	static double cavity(double x, double y, double z) {
		double[] m = model(x, y, z);
		return holes(m[0], m[1], m[2]);
	}

	/** Undoes the tilt: nose pitched down by PITCH, head rolled by ROLL, both around a pivot 3 blocks above the sand. */
	private static double[] model(double x, double y, double z) {
		y -= PIVOT_Y;
		double y1 = y * PC + z * PS, z1 = -y * PS + z * PC;
		double x2 = x * RC + y1 * RS, y2 = -x * RS + y1 * RC;
		return new double[] {x2, y2 + PIVOT_Y, z1};
	}

	/** Cranium blended into the snout, cheekbone arches and curled horns, plus the loose lower jaw bones lying in the sand. */
	private static double bone(double x, double y, double z) {
		double ax = Math.abs(x);
		double d = ellipsoid(x, y, z, 0, 5, -7, 7.5, 6.5, 8);
		d = smin(d, cone(x, y, z, 0, 5, -1, 5, 0, 2.8, 13, 2.7), 3);
		d = smin(d, cone(ax, y, z, 7.2, 4.6, -5, 1.4, 5.6, 3.4, 3, 1.4), 1.5);
		double horn = Double.MAX_VALUE;
		for (int i = 0; i + 1 < HORN.length; i++) {
			double[] a = HORN[i], c = HORN[i + 1];
			double seg = cone(ax, y, z, a[0], a[1], a[2], a[3], c[0], c[1], c[2], c[3]);
			horn = i == 0 ? seg : smin(horn, seg, 0.8);
		}
		d = smin(d, horn, 1.2);
		double jaw = Math.min(cone(ax, y, z, 5, 1.2, -4, 1.3, 3, 0.2, 11, 1.0), cone(ax, y, z, 5, 1.2, -4, 1.2, 5.6, 4, -6.5, 1.1));
		return Math.min(d, jaw);
	}

	private static double holes(double x, double y, double z) {
		double ax = Math.abs(x);
		double c = ellipsoid(x, y, z, 0, 5, -7, 5.6, 6.0, 6.2); // braincase, floor just under the sand
		c = Math.min(c, cone(x, y, z, 0, 2.4, -4, 3.2, 0, 1.7, 13, 2.3)); // mouth and throat, open at the front
		c = Math.min(c, Math.sqrt(sq(ax - 4.6) + sq(y - 7.2) + sq(z - 0.5)) - 2.7); // eye sockets
		c = Math.min(c, ellipsoid(x, y, z, 0, 5.3, 9.5, 1.5, 1.3, 3)); // nose
		return Math.min(c, ellipsoid(ax, y, z, 6.8, 6.5, -6.5, 1.4, 2.2, 2.6)); // temple holes
	}

	private static double ellipsoid(double x, double y, double z, double cx, double cy, double cz, double rx, double ry, double rz) {
		double px = (x - cx) / rx, py = (y - cy) / ry, pz = (z - cz) / rz;
		double k0 = Math.sqrt(px * px + py * py + pz * pz), k1 = Math.sqrt(sq(px / rx) + sq(py / ry) + sq(pz / rz));
		return k1 == 0 ? -Math.min(rx, Math.min(ry, rz)) : k0 * (k0 - 1.0) / k1;
	}

	/** Capsule from a (radius ra) to b (radius rb), radius changing linearly along it. */
	private static double cone(double x, double y, double z, double ax, double ay, double az, double ra, double bx, double by, double bz, double rb) {
		double dx = bx - ax, dy = by - ay, dz = bz - az, px = x - ax, py = y - ay, pz = z - az;
		double t = Math.max(0, Math.min(1, (px * dx + py * dy + pz * dz) / (dx * dx + dy * dy + dz * dz)));
		return Math.sqrt(sq(px - dx * t) + sq(py - dy * t) + sq(pz - dz * t)) - (ra + (rb - ra) * t);
	}

	/** Smooth union: like min, but fills a fillet of size k where the two shapes meet. */
	private static double smin(double a, double b, double k) {
		double h = Math.max(k - Math.abs(a - b), 0) / k;
		return Math.min(a, b) - h * h * k * 0.25;
	}

	private static double sq(double v) {
		return v * v;
	}

	/** Places blocks only inside the chunk being generated. */
	private record Builder(WorldGenLevel level, BoundingBox box) {
		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos)) level.setBlock(pos, state, 2);
		}

		/** Fills only air or loose blocks, so foundations never cut into the hills. */
		void fill(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos) && level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, state, 2);
		}

		/** Places on the red sand only where nothing stands yet. */
		void setOnGround(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos) && level.getBlockState(pos).isAir() && level.getBlockState(pos.below()).isSolid()) level.setBlock(pos, state, 2);
		}

		void container(int x, int y, int z, BlockState state, RandomSource random, ResourceKey<LootTable> loot) {
			BlockPos pos = new BlockPos(x, y, z);
			if (!box.isInside(pos)) return;
			level.setBlock(pos, state, 2);
			RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
		}
	}
}
