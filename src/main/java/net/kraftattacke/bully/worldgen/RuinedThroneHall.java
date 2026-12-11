package net.kraftattacke.bully.worldgen;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.block.ModBlocks;
import net.kraftattacke.bully.entity.CrownedBruteEntity;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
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
 * Ruined Throne Hall (id "ruined_throne_hall"): a fallen piglin king's fortress on a Nether ledge, polished blackstone bricks with gold.
 * Inside (13 x 21): cracked walls that have partly fallen in, broken basalt pillars with gold capitals, a roof with holes and rubble below,
 * hanging soul lanterns, a worn red carpet up to a two-step dais. On the dais stands a blackstone throne with a gold back and a gilded
 * crown, flanked by soul campfires, one chest and one barrel. The Crowned Brute guards the throne, two piglins stand at the door. The
 * entrance faces south (+z). Outside (up to 23 x 31, about 14 high): three uneven broken corner towers, slanted buttresses, a collapsed
 * side annex, a jagged parapet with a gable over the door, braziers, hanging lanterns and a ragged rubble skirt. Placed like a desert
 * pyramid (spacing 32, separation 8) in Nether Wastes and Crimson Forest, on a solid floor between y 32 and 100 with room above. Only the
 * interior and the doorway are cleared; outside, rock stays wherever the building itself does not stand.
 */
public final class RuinedThroneHall {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "ruined_throne_hall");
	public static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/ruined_throne_hall"));
	public static final ResourceKey<LootTable> BARREL_LOOT = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Bully.MOD_ID, "chests/ruined_throne_hall_barrel"));
	public static final MapCodec<HallStructure> CODEC = Structure.simpleCodec(HallStructure::new);
	public static StructureType<HallStructure> TYPE;
	public static StructurePieceType PIECE;

	private static final int HX = 6, ZB = -10, ZF = 10; // walls at x = +-6, back wall z = -10, front wall z = 10
	private static final int WALL_TOP = 8; // walls reach oy + 8, the roof lies on that row
	private static final int MIN_Y = 32, MAX_Y = 100, HEADROOM = 10, MAX_DROP = 6;
	private static final int REACH = 6, HEIGHT = 16; // how far the outer works stick out past the walls, and how high they rise

	private RuinedThroneHall() {
	}

	public static void register() {
		TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE, ID, () -> CODEC);
		PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE, ID, (StructurePieceType) (ctx, tag) -> new HallPiece(tag));
	}

	public static class HallStructure extends Structure {
		public HallStructure(StructureSettings settings) {
			super(settings);
		}

		/** The Nether has no usable surface heightmap, so the centre column is scanned top-down for a solid floor with headroom. */
		@Override
		protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
			int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
			NoiseColumn centre = column(ctx, x, z);
			int floor = -1;
			for (int y = MAX_Y; y > MIN_Y && floor < 0; y--) {
				if (!solid(centre.getBlock(y - 1))) continue;
				boolean open = true;
				for (int h = 0; h < HEADROOM && open; h++) open = centre.getBlock(y + h).isAir();
				if (open) floor = y;
			}
			if (floor < 0) return Optional.empty();
			// Every corner and tower needs ground close below the floor, so the hall never hangs over a lava lake.
			for (int[] c : new int[][] {{-HX, ZB}, {HX, ZB}, {-HX, ZF}, {HX, ZF}, {-HX - 2, ZF}, {HX + 2, ZB}, {HX + 2, ZF}}) {
				NoiseColumn col = column(ctx, x + c[0], z + c[1]);
				boolean ground = false;
				for (int y = floor - 1; y >= floor - MAX_DROP && !ground; y--) ground = solid(col.getBlock(y));
				if (!ground) return Optional.empty();
			}
			int y = floor;
			long seed = ctx.random().nextLong();
			return Optional.of(new GenerationStub(new BlockPos(x, y, z), b -> b.addPiece(new HallPiece(x, y, z, seed))));
		}

		private static NoiseColumn column(GenerationContext ctx, int x, int z) {
			return ctx.chunkGenerator().getBaseColumn(x, z, ctx.heightAccessor(), ctx.randomState());
		}

		private static boolean solid(BlockState s) {
			return !s.isAir() && s.getFluidState().isEmpty();
		}

		@Override
		public StructureType<?> type() {
			return TYPE;
		}
	}

	public static class HallPiece extends StructurePiece {
		private final int ox, oy, oz;
		private final long seed;

		HallPiece(int x, int y, int z, long seed) {
			super(PIECE, 0, new BoundingBox(x - HX - REACH, y - MAX_DROP - 1, z + ZB - REACH, x + HX + REACH, y + HEIGHT, z + ZF + REACH));
			this.ox = x; this.oy = y; this.oz = z; this.seed = seed;
		}

		HallPiece(CompoundTag tag) {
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
			foundation(b);
			walls(b);
			roof(b);
			pillars(b);
			dais(b);
			throne(b);
			decor(b);
			exterior(b);
			b.container(ox - 4, oy + 1, oz - 9, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH), random, CHEST_LOOT);
			b.container(ox + 4, oy + 1, oz - 9, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), random, BARREL_LOOT);
			spawn(level, chunkBB, CrownedBruteEntity.TYPE, new BlockPos(ox, oy + 2, oz - 7), 8);
			spawn(level, chunkBB, EntityTypes.PIGLIN, new BlockPos(ox - 2, oy, oz + 8), 6);
			spawn(level, chunkBB, EntityTypes.PIGLIN, new BlockPos(ox + 2, oy, oz + 8), 6);
		}

		/** Clears the inside only, lays the brick floor and packs blackstone under it; outside steps and a ragged notch lead to the door. */
		private void foundation(Builder b) {
			for (int dx = -HX; dx <= HX; dx++) for (int dz = ZB; dz <= ZF; dz++) {
				int x = ox + dx, z = oz + dz;
				if (Math.abs(dx) < HX && dz > ZB && dz < ZF) {
					for (int y = oy; y <= oy + WALL_TOP; y++) b.set(x, y, z, Blocks.AIR.defaultBlockState());
				}
				b.set(x, oy - 1, z, bricks(dx, -1, dz));
				support(b, x, z, oy - 2);
			}
			for (int dx = -2; dx <= 2; dx++) {
				b.set(ox + dx, oy - 1, oz + ZF + 1, stair(Direction.NORTH, Half.BOTTOM));
				support(b, ox + dx, oz + ZF + 1, oy - 2);
				for (int d = 1; d <= 3; d++) {
					int top = d == 3 ? 3 - Math.abs(dx) : 4 - Math.max(0, Math.abs(dx) - 1) - (hash(dx, d, 20) < 0.4 ? 1 : 0);
					for (int y = oy; y < oy + top; y++) b.set(ox + dx, y, oz + ZF + d, Blocks.AIR.defaultBlockState());
				}
			}
		}

		/** Packs blackstone from y down to the rock, so nothing outside hangs in the air. */
		private void support(Builder b, int x, int z, int y) {
			for (; y >= oy - MAX_DROP; y--) b.fill(x, y, z, Blocks.BLACKSTONE.defaultBlockState());
		}

		/** Outer walls with fallen sections; the front wall has an arched door three wide. */
		private void walls(Builder b) {
			for (int dx = -HX; dx <= HX; dx++) for (int dz = ZB; dz <= ZF; dz++) {
				boolean edge = Math.abs(dx) == HX || dz == ZB || dz == ZF;
				if (!edge) continue;
				int top = wallTop(dx, dz);
				for (int dy = 0; dy <= top; dy++) {
					boolean doorway = dz == ZF && Math.abs(dx) <= 1 && dy <= 2;
					b.set(ox + dx, oy + dy, oz + dz, doorway ? Blocks.AIR.defaultBlockState()
							: corner(dx, dz) ? Blocks.POLISHED_BLACKSTONE.defaultBlockState() : bricks(dx, dy, dz));
				}
				if (top < WALL_TOP) {
					b.set(ox + dx, oy + top + 1, oz + dz, slab(SlabType.BOTTOM)); // broken edge
					for (int y = oy + top + 2; y <= oy + WALL_TOP; y++) b.seal(ox + dx, y, oz + dz);
				}
			}
			// Door arch: rounded top corners and a gilded keystone.
			b.set(ox - 1, oy + 3, oz + ZF, stair(Direction.WEST, Half.TOP));
			b.set(ox + 1, oy + 3, oz + ZF, stair(Direction.EAST, Half.TOP));
			b.set(ox, oy + 3, oz + ZF, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
			b.set(ox, oy + 4, oz + ZF, Blocks.GILDED_BLACKSTONE.defaultBlockState());
		}

		/** Height of the wall above the floor; corners, the back wall and the door frame stand whole, other sections fall in. */
		private int wallTop(int dx, int dz) {
			if (corner(dx, dz) || dz == ZB || (dz == ZF && Math.abs(dx) <= 2)) return WALL_TOP;
			double n = hash(dx >> 1, dz >> 2, 1);
			if (n < 0.25) return 2 + (int) (hash(dx, dz, 2) * 3); // fallen section, 2 to 4 high
			if (n < 0.45) return WALL_TOP - 2 - (int) (hash(dx, dz, 3) * 2);
			return WALL_TOP;
		}

		/** Slab roof on the top row with holes where it fell in; rubble lies on the floor under each hole. */
		private void roof(Builder b) {
			for (int dx = -HX + 1; dx <= HX - 1; dx++) for (int dz = ZB + 1; dz <= ZF - 1; dz++) {
				int x = ox + dx, z = oz + dz;
				if (!roofed(dx, dz)) b.seal(x, oy + WALL_TOP + 1, z); // no lava pouring through a hole
				if (roofed(dx, dz)) {
					b.set(x, oy + WALL_TOP, z, (dx + dz) % 4 == 0 ? Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : slab(SlabType.TOP));
				} else if (dz > -5 && Math.abs(dx) > 1 && hash(dx, dz, 6) < 0.4) {
					b.set(x, oy, z, hash(dx, dz, 7) < 0.5 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : slab(SlabType.BOTTOM));
				}
			}
		}

		private boolean roofed(int dx, int dz) {
			if (dz <= -7) return true; // the roof over the throne still holds
			return hash(dx / 3, dz / 3, 8) > 0.4 && hash(dx, dz, 9) > 0.1;
		}

		/** Basalt pillars along both sides with gold capitals; some are broken off with a cracked stump. Built after the rubble. */
		private void pillars(Builder b) {
			for (int side = -1; side <= 1; side += 2) for (int dz = -6; dz <= 6; dz += 4) {
				int x = ox + side * (HX - 1), z = oz + dz;
				boolean broken = hash(side, dz, 4) < 0.35;
				int top = broken ? 2 + (int) (hash(side, dz, 5) * 3) : WALL_TOP - 1;
				b.set(x, oy, z, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
				for (int y = oy + 1; y < oy + top; y++) b.set(x, y, z, Blocks.POLISHED_BASALT.defaultBlockState());
				b.set(x, oy + top, z, broken ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState() : Blocks.GOLD_BLOCK.defaultBlockState());
				if (broken) b.set(x - side, oy, z, slab(SlabType.BOTTOM)); // a chunk of the fallen pillar
			}
		}

		/** Two-step dais across the back of the hall, stairs on its front. */
		private void dais(Builder b) {
			for (int dx = -4; dx <= 4; dx++) {
				for (int dz = -9; dz <= -6; dz++) b.set(ox + dx, oy, oz + dz, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
				b.set(ox + dx, oy, oz - 5, stair(Direction.NORTH, Half.BOTTOM));
			}
			for (int dx = -2; dx <= 2; dx++) {
				for (int dz = -9; dz <= -8; dz++) b.set(ox + dx, oy + 1, oz + dz, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				b.set(ox + dx, oy + 1, oz - 7, stair(Direction.NORTH, Half.BOTTOM));
			}
			// Gold trim on the dais edge.
			b.set(ox - 4, oy, oz - 6, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			b.set(ox + 4, oy, oz - 6, Blocks.GILDED_BLACKSTONE.defaultBlockState());
		}

		/** Blackstone throne: a seat, armrests, a gold back and a gilded crown on top; gold relief on the wall behind. */
		private void throne(Builder b) {
			int z = oz - 8;
			b.set(ox, oy + 2, z, stair(Direction.NORTH, Half.BOTTOM));
			b.set(ox - 1, oy + 2, z, stair(Direction.EAST, Half.BOTTOM));
			b.set(ox + 1, oy + 2, z, stair(Direction.WEST, Half.BOTTOM));
			b.set(ox, oy + 2, z - 1, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
			b.set(ox, oy + 3, z - 1, Blocks.GOLD_BLOCK.defaultBlockState());
			b.set(ox, oy + 4, z - 1, Blocks.GOLD_BLOCK.defaultBlockState());
			b.set(ox - 1, oy + 3, z - 1, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
			b.set(ox + 1, oy + 3, z - 1, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
			b.set(ox - 1, oy + 4, z - 1, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			b.set(ox + 1, oy + 4, z - 1, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			b.set(ox, oy + 5, z - 1, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			// Crown relief on the back wall: three gold points over a gilded band.
			int wz = oz + ZB;
			for (int dx = -3; dx <= 3; dx++) b.set(ox + dx, oy + 6, wz, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			for (int dx = -2; dx <= 2; dx += 2) b.set(ox + dx, oy + 7, wz, Blocks.GOLD_BLOCK.defaultBlockState());
		}

		/** Soul campfires beside the throne, hanging soul lanterns under the roof and a worn red carpet down the middle. */
		private void decor(Builder b) {
			b.set(ox - 3, oy + 1, oz - 8, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
			b.set(ox + 3, oy + 1, oz - 8, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
			for (int[] l : new int[][] {{-3, -3}, {3, -3}, {-3, 4}, {3, 4}, {0, -7}}) {
				if (!roofed(l[0], l[1])) continue;
				int x = ox + l[0], z = oz + l[1];
				b.set(x, oy + WALL_TOP - 1, z, ModBlocks.GOLD_CHAIN.defaultBlockState());
				b.set(x, oy + WALL_TOP - 2, z, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
			for (int dx = -1; dx <= 1; dx++) for (int dz = -4; dz <= ZF - 1; dz++) {
				if (hash(dx, dz, 10) < 0.15) continue; // worn through
				b.setOnFloor(ox + dx, oy, oz + dz, Blocks.CARPET.pick(DyeColor.RED).defaultBlockState());
			}
		}

		/** Everything outside the walls. Nothing here reaches into the hall, and nothing clears rock. */
		private void exterior(Builder b) {
			skirt(b);
			// Buttresses lean on the long sides and the back, unevenly spaced.
			for (int dz : new int[] {-5, 0, 5}) buttress(b, -HX - 1, dz, Direction.EAST);
			for (int dz : new int[] {-6, 5}) buttress(b, HX + 1, dz, Direction.WEST);
			for (int dx : new int[] {-3, 3}) buttress(b, dx, ZB - 1, Direction.SOUTH);
			annex(b);
			// Three towers of different height; the fourth corner has fallen into the skirt.
			tower(b, -HX - 2, ZF, 13);
			tower(b, HX + 2, ZB, 11);
			tower(b, HX + 2, ZF, 6);
			parapet(b);
			facade(b);
		}

		/** Ragged ring of rubble around the walls, thinning outward; the way to the door stays free. */
		private void skirt(Builder b) {
			for (int dx = -HX - REACH; dx <= HX + REACH; dx++) for (int dz = ZB - REACH; dz <= ZF + REACH; dz++) {
				int out = Math.max(Math.max(Math.abs(dx) - HX, 0), Math.max(ZB - dz, Math.max(dz - ZF, 0)));
				if (out == 0 || (dz > ZF && Math.abs(dx) <= 2)) continue;
				if (hash(dx, dz, 21) > 0.75 - 0.14 * out) continue;
				int x = ox + dx, z = oz + dz;
				double kind = hash(dx, dz, 22);
				if (kind >= 0.8) continue; // bare ground between the pieces
				// Rubble follows the terrain and is left out over a drop, so it never stands on stilts.
				int y = b.floorAt(x, oy, z, 3);
				if (y == Integer.MIN_VALUE) continue;
				BlockState rubble = kind < 0.35 ? slab(SlabType.BOTTOM)
						: kind < 0.55 ? Blocks.BLACKSTONE.defaultBlockState()
						: kind < 0.7 ? Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState()
						: kind < 0.77 ? Blocks.POLISHED_BASALT.defaultBlockState().setValue(RotatedPillarBlock.AXIS, hash(dx, dz, 37) < 0.5 ? Direction.Axis.X : Direction.Axis.Z)
						: Blocks.GILDED_BLACKSTONE.defaultBlockState();
				b.fill(x, y, z, rubble);
				if (out <= 2 && !rubble.is(Blocks.POLISHED_BLACKSTONE_BRICK_SLAB) && hash(dx, dz, 23) < 0.25) b.fill(x, y + 1, z, slab(SlabType.BOTTOM));
			}
		}

		/** Two-step slanted support: a tall step against the wall and a short one outside it. Some have broken down to stumps. */
		private void buttress(Builder b, int dx, int dz, Direction toWall) {
			boolean broken = hash(dx, dz, 24) < 0.2;
			int high = broken ? 2 : 5 + (int) (hash(dx, dz, 25) * 3);
			for (int step = 0; step < 2; step++) {
				int rx = dx - toWall.getStepX() * step, rz = dz - toWall.getStepZ() * step;
				int top = step == 0 ? high : high / 2;
				support(b, ox + rx, oz + rz, oy - 1);
				for (int y = 0; y < top; y++) b.set(ox + rx, oy + y, oz + rz, bricks(rx, y, rz));
				b.set(ox + rx, oy + top, oz + rz, broken ? slab(SlabType.BOTTOM) : stair(toWall, Half.BOTTOM));
			}
		}

		/** A side room that came down: jagged low walls east of the hall with its debris inside. */
		private void annex(Builder b) {
			for (int dx = HX + 1; dx <= HX + 5; dx++) for (int dz = -3; dz <= 2; dz++) {
				int x = ox + dx, z = oz + dz;
				support(b, x, z, oy - 2);
				b.set(x, oy - 1, z, bricks(dx, -1, dz));
				if (dx == HX + 5 || dz == -3 || dz == 2) {
					int top = (int) (hash(dx, dz, 26) * 5) - (dx == HX + 5 && dz == 2 ? 3 : 0); // one corner is knocked out
					for (int y = 0; y < top; y++) b.set(x, oy + y, z, bricks(dx, y, dz));
					if (top > 0 && hash(dx, dz, 27) < 0.6) b.set(x, oy + top, z, slab(SlabType.BOTTOM));
				} else if (hash(dx, dz, 28) < 0.5) {
					b.fill(x, oy, z, hash(dx, dz, 29) < 0.5 ? slab(SlabType.BOTTOM) : Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
				}
			}
		}

		/** Solid 5 x 5 tower with cut corners, chiseled bands, a gold-flecked collar and a slanted broken top. */
		private void tower(Builder b, int cx, int cz, int height) {
			for (int ex = -2; ex <= 2; ex++) for (int ez = -2; ez <= 2; ez++) {
				if (Math.abs(ex) == 2 && Math.abs(ez) == 2) continue;
				int dx = cx + ex, dz = cz + ez;
				if (Math.abs(dx) < HX && dz > ZB && dz < ZF) continue; // never inside the hall
				boolean rim = Math.abs(ex) == 2 || Math.abs(ez) == 2;
				// The break slants: it drops toward one side, every column is chipped differently and the core is hollowed.
				int top = height - Math.max(0, ex + ez) / 2 - (int) (hash(dx, dz, 30) * 3) - (rim ? 0 : 2);
				int x = ox + dx, z = oz + dz;
				support(b, x, z, oy - 1);
				for (int y = 0; y < top; y++) {
					BlockState s = rim && (y == 0 || y == 5) ? Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()
							: rim && y == height - 5 && hash(dx, dz, 31) < 0.5 ? Blocks.GILDED_BLACKSTONE.defaultBlockState()
							: bricks(dx, y, dz);
					b.set(x, oy + y, z, s);
				}
				if (rim && hash(dx, dz, 32) < 0.35) b.set(x, oy + top, z, Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState());
				else if (hash(dx, dz, 33) < 0.4) b.set(x, oy + top, z, slab(SlabType.BOTTOM));
			}
		}

		/** Broken merlons on the standing wall sections and basalt spikes of uneven height. */
		private void parapet(Builder b) {
			for (int dx = -HX; dx <= HX; dx++) for (int dz = ZB; dz <= ZF; dz++) {
				if (Math.abs(dx) != HX && dz != ZB) continue;
				if (wallTop(dx, dz) < WALL_TOP || ((dx + dz) & 1) != 0 || hash(dx, dz, 34) < 0.25) continue;
				int x = ox + dx, z = oz + dz;
				b.set(x, oy + WALL_TOP + 1, z, bricks(dx, WALL_TOP + 1, dz));
				if (hash(dx, dz, 35) < 0.3) {
					int spike = 2 + (int) (hash(dx, dz, 36) * 3);
					for (int y = 2; y <= spike; y++) b.set(x, oy + WALL_TOP + y, z, Blocks.POLISHED_BASALT.defaultBlockState());
				}
			}
		}

		/** Stepped gable with a gold finial, a cornice with hanging soul lanterns and two braziers beside the steps. */
		private void facade(Builder b) {
			int z = oz + ZF;
			for (int step = 0; step < 3; step++) {
				int half = 3 - step, y = oy + WALL_TOP + 1 + step;
				for (int dx = -half; dx <= half; dx++) {
					b.set(ox + dx, y, z, Math.abs(dx) == half ? stair(dx < 0 ? Direction.EAST : Direction.WEST, Half.BOTTOM) : bricks(dx, y - oy, ZF));
				}
			}
			b.set(ox, oy + WALL_TOP + 4, z, Blocks.GOLD_BLOCK.defaultBlockState());
			b.set(ox - 2, oy + 6, z, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			b.set(ox + 2, oy + 6, z, Blocks.GILDED_BLACKSTONE.defaultBlockState());
			for (int dx = -3; dx <= 3; dx++) b.set(ox + dx, oy + 5, z + 1, stair(Direction.NORTH, Half.TOP));
			for (int side = -1; side <= 1; side += 2) {
				b.set(ox + side * 2, oy + 4, z + 1, ModBlocks.GOLD_CHAIN.defaultBlockState());
				b.set(ox + side * 2, oy + 3, z + 1, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
				int x = ox + side * 3;
				support(b, x, z + 3, oy - 1);
				b.set(x, oy, z + 3, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
				b.set(x, oy + 1, z + 3, Blocks.SOUL_CAMPFIRE.defaultBlockState().setValue(CampfireBlock.SIGNAL_FIRE, false));
			}
		}

		private void spawn(WorldGenLevel level, BoundingBox chunkBB, EntityType<? extends PathfinderMob> type, BlockPos pos, int home) {
			if (!chunkBB.isInside(pos)) return;
			PathfinderMob mob = type.create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (mob == null) return;
			mob.setPersistenceRequired();
			mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F); // facing south, toward the door
			mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.STRUCTURE, null);
			mob.setHomeTo(pos, home);
			level.addFreshEntityWithPassengers(mob);
		}

		/** Wall and floor bricks: mostly polished blackstone bricks, cracked in places, a little gilded blackstone. */
		private BlockState bricks(int dx, int dy, int dz) {
			double n = hash(dx * 31 + dy, dz, 11);
			if (n < 0.06) return Blocks.GILDED_BLACKSTONE.defaultBlockState();
			if (n < 0.32) return Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
			if (n < 0.38) return Blocks.BLACKSTONE.defaultBlockState();
			return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
		}

		private static boolean corner(int dx, int dz) {
			return Math.abs(dx) == HX && (dz == ZB || dz == ZF);
		}

		private static BlockState stair(Direction facing, Half half) {
			return Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, half);
		}

		private static BlockState slab(SlabType type) {
			return Blocks.POLISHED_BLACKSTONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, type);
		}

		/** Stable 0..1 value per cell and channel, from the piece seed, so every chunk agrees on the ruin. */
		private double hash(int a, int b, int channel) {
			long h = seed ^ (a * 0x9E3779B97F4A7C15L) ^ (b * 0xC2B2AE3D27D4EB4FL) ^ (channel * 0x165667B19E3779F9L);
			h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
			h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
			h ^= h >>> 31;
			return (h >>> 11) * 0x1.0p-53;
		}
	}

	/** Places blocks only inside the chunk being generated. */
	private record Builder(WorldGenLevel level, BoundingBox box) {
		void set(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos)) level.setBlock(pos, state, 2);
		}
		/** Fills only air, lava or loose blocks, so the foundation never cuts into the rock. */
		void fill(int x, int y, int z, BlockState state) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos) && level.getBlockState(pos).canBeReplaced()) level.setBlock(pos, state, 2);
		}
		/** Highest replaceable y (at most top) resting on something within depth blocks, or Integer.MIN_VALUE. */
		int floorAt(int x, int top, int z, int depth) {
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, top, z);
			if (!box.isInside(pos)) return Integer.MIN_VALUE;
			for (int y = top; y >= top - depth; y--) {
				if (!level.getBlockState(pos.setY(y - 1)).canBeReplaced()) return y;
			}
			return Integer.MIN_VALUE;
		}
		/** Turns a fluid into blackstone, so lava next to a broken wall cannot run into the hall. */
		void seal(int x, int y, int z) {
			BlockPos pos = new BlockPos(x, y, z);
			if (box.isInside(pos) && !level.getBlockState(pos).getFluidState().isEmpty()) level.setBlock(pos, Blocks.BLACKSTONE.defaultBlockState(), 2);
		}
		/** Places only on air with a full block below, so the carpet never floats over a rubble slab. */
		void setOnFloor(int x, int y, int z, BlockState state) {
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
