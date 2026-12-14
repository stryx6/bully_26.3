package net.kraftattacke.bully.worldgen.sky;

import net.kraftattacke.bully.block.ModBlocks;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.hash;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.vn;

import java.util.List;
import net.kraftattacke.bully.worldgen.CelestialRuins;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * Module library of the outer island rings. A module is a definition (size, allowed rings, weights, bridge anchors) plus a build function
 * that works in the module's own local frame (+z = front); SkyIsland rotates/mirrors that frame into the world. To add a module: add a
 * Type, a Def line in LIBRARY, a branch in {@link #build}, and optionally one in {@link #ground}.
 * <p>
 * Every open column next to a structure gets the shared detail kit ({@link #detail}): stair plinths / rubble / bushes at the wall foot,
 * ivy streaks on the wall face and an upside-down stair cornice at the top. The kit finds walls by running the neighbour's build function
 * in probe mode (records heights, writes nothing), so it stays a pure per-column function.
 */
public final class SkyModules {
	private SkyModules() {
	}

	public enum Type { TEMPLE, SHRINE, GATE, COLONNADE, GARDEN, TERRACE, WATERFALL, COURT, PILLAR, VIEWPOINT, ARCH, WALL, ROCK, HALLHOUSE, GROVE, TOWER, FOUNTAIN }

	public static final int INNER = 1, OUTER = 2;

	/** @param rings bit mask of allowed rings, wInner/wOuter selection weights, waterfall = may carry a waterfall */
	public record Def(String id, Type type, int radius, int depth, int rings, int wInner, int wOuter, boolean waterfall) {
		/** Bridge anchors in local coordinates: the four cardinal points at 60% of the radius (flat island top there). */
		public List<int[]> anchors() {
			int a = (int) Math.round(radius * 0.6);
			return List.of(new int[] { 0, a }, new int[] { 0, -a }, new int[] { a, 0 }, new int[] { -a, 0 });
		}
	}

	public static final List<Def> LIBRARY = List.of(
			new Def("temple_ruin", Type.TEMPLE, 15, 24, INNER, 5, 0, false),
			new Def("shrine", Type.SHRINE, 11, 18, INNER | OUTER, 4, 2, false),
			new Def("gate_complex", Type.GATE, 12, 16, INNER | OUTER, 3, 2, false),
			new Def("colonnade", Type.COLONNADE, 15, 18, INNER | OUTER, 3, 1, false),
			new Def("garden", Type.GARDEN, 13, 22, INNER | OUTER, 3, 2, false),
			new Def("terrace_stairs", Type.TERRACE, 12, 22, INNER | OUTER, 3, 2, false),
			new Def("waterfall_rock", Type.WATERFALL, 11, 34, INNER | OUTER, 1, 4, true),
			new Def("ruin_court", Type.COURT, 13, 22, INNER | OUTER, 2, 2, false),
			new Def("monolith_pillar", Type.PILLAR, 6, 18, OUTER, 0, 3, false),
			new Def("viewpoint", Type.VIEWPOINT, 9, 26, INNER | OUTER, 1, 3, false),
			new Def("lone_arch", Type.ARCH, 9, 14, OUTER, 0, 3, false),
			new Def("wall_remnant", Type.WALL, 11, 14, OUTER, 0, 2, false),
			new Def("rock_island", Type.ROCK, 10, 28, INNER | OUTER, 1, 3, true),
			new Def("hall_house", Type.HALLHOUSE, 13, 24, INNER | OUTER, 3, 2, false),
			new Def("grove", Type.GROVE, 12, 26, INNER | OUTER, 2, 3, false),
			new Def("bell_tower", Type.TOWER, 8, 30, INNER | OUTER, 2, 2, false),
			new Def("fountain_court", Type.FOUNTAIN, 11, 22, INNER | OUTER, 3, 1, false));

	/** Per-column drawing context in module space. In probe mode nothing is written, only the highest wall-like block is recorded. */
	public static final class Ctx {
		final SkyGeo.Painter P;
		final SkyIsland isl;
		final RandomSource random;
		final int x, z, lx, lz, ax, az, m;
		final double d;
		final SkyParams.Cfg cfg;
		boolean probe, grounded;
		int probeMax;

		Ctx(SkyGeo.Painter P, SkyIsland isl, RandomSource random, int x, int z, int lx, int lz, double d, SkyParams.Cfg cfg) {
			this.P = P; this.isl = isl; this.random = random; this.x = x; this.z = z; this.lx = lx; this.lz = lz; this.d = d; this.cfg = cfg;
			this.ax = Math.abs(lx); this.az = Math.abs(lz); this.m = Math.max(ax, az);
		}

		float h(int a, int b, int c) {
			return hash(isl.vs, a, b, c);
		}

		void put(int y, BlockState s) {
			if (probe) {
				probe(y, s);
				return;
			}
			P.set(x, isl.topY + y, z, s);
		}

		void putA(int y, BlockState s) {
			if (probe) {
				probe(y, s);
				return;
			}
			P.setIfAir(x, isl.topY + y, z, s);
		}

		private void probe(int y, BlockState s) {
			if (!wallLike(s)) return;
			if (y <= 2) grounded = true;
			probeMax = Math.max(probeMax, y);
		}

		Direction face(int ldx, int ldz) {
			return isl.worldDir(ldx, ldz);
		}

		/** Vine block in this column that clings to the local neighbour (ldx, ldz). */
		BlockState vineTo(int ldx, int ldz) {
			int[] w = isl.toWorld(ldx, ldz);
			return SkyGeo.vineToward(w[0], w[1]);
		}

		Direction.Axis axis(boolean localX) {
			return face(localX ? 1 : 0, localX ? 0 : 1).getAxis();
		}
	}

	static boolean wallLike(BlockState s) {
		return s.canOcclude() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS);
	}

	// ------------------------------------------------------------------ palettes

	/** Wall material: noise patches of 5-6 blocks per palette, damper (mossier) at the foot. */
	static BlockState wallB(Ctx c, int y) {
		float m = vn(c.isl.vs + 7, c.lx * 0.28 + y * 0.22, c.lz * 0.28 - y * 0.12) * 0.75f + c.h(c.lx, y, c.lz) * 0.25f;
		if (y <= 2) m -= 0.12f;
		return switch (c.isl.variant) {
			case 0 -> blk(m < 0.2 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : m < 0.3 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS : m < 0.62 ? ModBlocks.SKY_MARBLE_BRICKS
					: m < 0.76 ? ModBlocks.POLISHED_SKY_MARBLE : m < 0.9 ? ModBlocks.SKY_MARBLE : Blocks.CALCITE);
			case 1 -> blk(m < 0.22 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : m < 0.32 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS : m < 0.58 ? ModBlocks.SKY_MARBLE_BRICKS
					: m < 0.72 ? Blocks.STONE_BRICKS : m < 0.86 ? Blocks.CRACKED_STONE_BRICKS : Blocks.TUFF_BRICKS);
			default -> blk(m < 0.25 ? ModBlocks.OVERGROWN_SKY_MARBLE_BRICKS : m < 0.4 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : m < 0.5 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS
					: m < 0.72 ? ModBlocks.SKY_MARBLE_BRICKS : m < 0.88 ? Blocks.TUFF_BRICKS : Blocks.MOSSY_STONE_BRICKS);
		};
	}

	static BlockState blk(Block b) {
		return b.defaultBlockState();
	}

	static BlockState st(Block stairs, Direction facing, boolean top) {
		return stairs.defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
	}

	static Block stairB(Ctx c, int y) {
		return c.h(c.lx, y + 200, c.lz) < 0.35 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_STAIRS : ModBlocks.SKY_MARBLE_BRICKS_STAIRS;
	}

	static BlockState pave(Ctx c) {
		float n = vn(c.isl.vs + 13, c.lx * 0.35, c.lz * 0.35), r = c.h(c.lx, 95, c.lz);
		if (n < 0.18) return blk(r < 0.5 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
		return blk(r < 0.4 ? ModBlocks.SKY_MARBLE_BRICKS : r < 0.6 ? ModBlocks.POLISHED_SKY_MARBLE : r < 0.75 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS
				: n < 0.4 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : ModBlocks.SKY_MARBLE);
	}

	static BlockState natural(Ctx c) {
		float n = vn(c.isl.vs + 8, c.lx * 0.14, c.lz * 0.14);
		Type t = c.isl.def.type();
		if ((t == Type.WATERFALL || t == Type.ROCK) && n > 0.55f) return blk(c.h(c.lx, 5, c.lz) < 0.5 ? ModBlocks.SKY_ROCK_MOSSY : Blocks.MOSS_BLOCK);
		if (n > 0.74f) return blk(Blocks.MOSS_BLOCK);
		if (n < 0.2f) return blk(c.h(c.lx, 5, c.lz) < 0.5 ? Blocks.PODZOL : Blocks.COARSE_DIRT);
		return blk(Blocks.GRASS_BLOCK);
	}

	/** Surface block of the island top. */
	static BlockState ground(Ctx c) {
		boolean paved = switch (c.isl.def.type()) {
			case TEMPLE -> c.m <= 7 || c.ax <= 1 && c.lz > 0;
			case SHRINE -> c.m <= 5;
			case GATE -> c.ax <= 2 || c.az <= 1 && c.ax <= 9;
			case COLONNADE -> c.ax <= 4 && c.az <= 10;
			case TERRACE -> c.m <= 8;
			case COURT -> c.m <= 7;
			case PILLAR -> c.m <= 2;
			case VIEWPOINT -> c.d < 5.2 || c.ax <= 1 && c.lz > 0;
			case ARCH -> c.ax <= 5 && c.az <= 2 || c.ax <= 1;
			case WALL -> c.ax <= 9 && c.az <= 2;
			case HALLHOUSE -> c.m <= 6;
			case TOWER -> c.m <= 3;
			case FOUNTAIN -> c.d < 8 || c.ax <= 1 || c.az <= 1;
			case GARDEN -> c.ax <= 1 || c.az <= 1;
			default -> false;
		};
		if (!paved) return natural(c);
		if (c.isl.def.type() == Type.GARDEN) return blk(c.h(c.lx, 96, c.lz) < 0.5 ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE);
		if (c.isl.def.type() == Type.TEMPLE && c.m <= 4) return blk(c.m == 0 ? ModBlocks.CHISELED_SKY_MARBLE : ((c.lx + c.lz) & 1) == 0 ? ModBlocks.POLISHED_SKY_MARBLE : ModBlocks.SKY_MARBLE);
		return pave(c);
	}

	// ------------------------------------------------------------------ entry points

	static void decor(Ctx c, int top) {
		if (build(c) || detail(c)) {
			tree(c, density(c), true); // a neighbour's trunk passing this column must not break off
			return;
		}
		scatter(c);
	}

	/** The module's own structures in this column; false = column left open. */
	static boolean build(Ctx c) {
		return switch (c.isl.def.type()) {
			case TEMPLE -> temple(c);
			case COURT -> court(c);
			case SHRINE -> shrine(c);
			case GATE -> gate(c);
			case COLONNADE -> colonnade(c);
			case TERRACE -> terrace(c);
			case PILLAR -> pillar(c);
			case VIEWPOINT -> viewpoint(c);
			case ARCH -> lone(c);
			case WALL -> wall(c);
			case GARDEN -> garden(c);
			case WATERFALL, ROCK -> crag(c);
			case HALLHOUSE -> hallHouse(c);
			case GROVE -> stoneCircle(c);
			case TOWER -> tower(c);
			case FOUNTAIN -> fountain(c);
		};
	}

	/** Height of the structure in a neighbouring local column (probe run), 0 if open. */
	static int structH(Ctx c, int lx, int lz) {
		int[] w = c.isl.toWorld(lx, lz);
		int x = c.isl.cx + w[0], z = c.isl.cz + w[1];
		if (!c.isl.inside(x, z) || c.isl.pathDist(lx, lz) <= 1.6) return 0;
		Ctx p = new Ctx(c.P, c.isl, c.random, x, z, lx, lz, Math.hypot(w[0], w[1]), c.cfg);
		p.probe = true;
		build(p);
		return p.grounded ? p.probeMax : 0; // only walls standing on the ground count, not roofs or arch rings
	}

	private static final int[][] N4 = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	/** Wall-foot / wall-face / cornice detailing for an open column beside a structure. */
	static boolean detail(Ctx c) {
		int best = 0, bi = -1;
		for (int i = 0; i < 4; i++) {
			int h = structH(c, c.lx + N4[i][0], c.lz + N4[i][1]);
			if (h > best) { best = h; bi = i; }
		}
		if (best < 2) return false;
		int nx = N4[bi][0], nz = N4[bi][1];
		Direction toWall = c.face(nx, nz);
		float seg = vn(c.isl.vs + 50, (c.lx + c.lz) * 0.4, (c.lx - c.lz) * 0.15), h = c.h(c.lx, 51, c.lz);
		// foot: stair plinth segments, rubble, bushes, ferns
		if (seg < 0.38) c.put(1, st(stairB(c, 1), toWall, false));
		else if (seg < 0.52) c.put(1, h < 0.4 ? blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB) : h < 0.7 ? blk(Blocks.MOSSY_COBBLESTONE) : st(stairB(c, 1), Direction.from2DDataValue((int) (h * 40) & 3), false));
		else if (seg < 0.7) {
			BlockState leaf = blk(h < 0.5 ? Blocks.AZALEA_LEAVES : Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
			c.put(1, leaf);
			if (h < 0.35) c.put(2, leaf);
		} else c.put(1, blk(h < 0.4 ? Blocks.FERN : h < 0.7 ? ModBlocks.SKY_FERN : Blocks.MOSS_CARPET));
		// ivy streak down the face
		if (best >= 3 && vn(c.isl.vs + 52, (c.lx - c.lz) * 0.45, (c.lx + c.lz) * 0.1) > 0.48) {
			int bottom = 2 + (int) (c.h(c.lx, 53, c.lz) * (best - 1));
			for (int y = best - 1; y >= bottom; y--) c.putA(y, c.vineTo(nx, nz));
		}
		// cornice: upside-down stair along the top of taller walls
		if (best >= 5 && seg > 0.3) c.putA(best, st(stairB(c, best), toWall, true));
		if (best >= 7 && h < 0.07) { // rare lantern on a chain off the cornice
			c.putA(best - 1, blk(ModBlocks.GOLD_CHAIN));
			c.putA(best - 2, blk(ModBlocks.GOLD_LANTERN).setValue(LanternBlock.HANGING, true));
		}
		return true;
	}

	// ------------------------------------------------------------------ shared pieces

	/** Column at (px,pz): base, shaft, capital; broken ones end in rubble and sometimes carry a lantern. */
	static boolean pillarAt(Ctx c, int px, int pz, int h, int y0) {
		if (c.lx != px || c.lz != pz) return false;
		boolean ok = intact(c, px, pz);
		int hh = ok ? h : Math.max(2, (int) (h * (0.3 + 0.55 * c.h(px, 32, pz))));
		for (int i = 1; i <= hh; i++) {
			c.put(y0 + i, i == 1 ? blk(ModBlocks.COLUMN_BASE) : i == hh ? (ok ? blk(ModBlocks.COLUMN_CAPITAL) : brokenTop(c, y0 + i)) : blk(ModBlocks.COLUMN_SHAFT));
		}
		if (!ok && c.h(px, 33, pz) < 0.3) c.put(y0 + hh + 1, blk(ModBlocks.GOLD_LANTERN));
		return true;
	}

	static boolean intact(Ctx c, int px, int pz) {
		return c.h(px, 31, pz) < 0.6;
	}

	static BlockState brokenTop(Ctx c, int y) {
		float r = c.h(c.lx, y, c.lz + 90);
		if (r < 0.4) return blk(ModBlocks.BROKEN_COLUMN);
		if (r < 0.6) return blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB);
		return blk(ModBlocks.COLUMN_SHAFT);
	}

	static BlockState cap(Ctx c, int y) {
		float r = c.h(c.lx, y, c.lz + 90);
		if (r < 0.3) return st(stairB(c, y), Direction.from2DDataValue((int) (c.h(c.lz, y, c.lx) * 4)), false);
		if (r < 0.5) return blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB);
		if (r < 0.6) return blk(Blocks.MOSSY_COBBLESTONE);
		return wallB(c, y);
	}

	/** Wall column of height h with a polished plinth course and a chiseled band at y = band (0 = none). */
	static void wallCol(Ctx c, int h, int band, boolean ragged) {
		for (int i = 1; i <= h; i++) c.put(i, i == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : i == h && ragged ? cap(c, i) : i == band ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, i));
	}

	/** Lantern on a chain hanging from y = top (first chain link at top). */
	static void chainLantern(Ctx c, int top, int len) {
		for (int i = 0; i < len; i++) c.putA(top - i, blk(ModBlocks.GOLD_CHAIN));
		c.putA(top - len, blk(ModBlocks.GOLD_LANTERN).setValue(LanternBlock.HANGING, true));
	}

	/** Fallen column lying along local x (or z) from (x0,z0), length len, with a broken end. */
	static boolean fallen(Ctx c, int x0, int z0, int len, boolean alongX) {
		int along = alongX ? c.lx - x0 : c.lz - z0;
		if ((alongX ? c.lz != z0 : c.lx != x0) || along < 0 || along >= len) return false;
		c.put(1, along == len - 1 ? blk(ModBlocks.BROKEN_COLUMN) : blk(ModBlocks.COLUMN_SHAFT).setValue(RotatedPillarBlock.AXIS, c.axis(alongX)));
		if (c.h(c.lx, 34, c.lz) < 0.3) c.putA(2, blk(Blocks.MOSS_CARPET));
		return true;
	}

	/** Round arch in the local x/y plane, ring between rIn and rOut around (cx, y0); keystone chiseled with gold, one lantern on a chain. */
	static boolean archRing(Ctx c, double cx, int y0, double rIn, double rOut, boolean lantern) {
		boolean any = false;
		int apex = y0 + (int) Math.floor(rOut - 0.01);
		for (int y = y0; y <= y0 + (int) rOut + 1; y++) {
			double rr = Math.hypot(c.lx - cx, y - y0);
			if (rr >= rIn && rr <= rOut) {
				if (c.h(0, 56, 0) < 0.3 && c.lx - cx < -1 && y > y0 + rOut * 0.5) continue; // a few arches lost one shoulder
				boolean key = Math.abs(c.lx - cx) < 0.5;
				c.put(y, key && y == apex ? blk(ModBlocks.CHISELED_SKY_MARBLE) : key && y > apex ? blk(ModBlocks.GOLD_TRIM_BLOCK) : wallB(c, y));
				any = true;
			} else if (rr > rOut && rr <= rOut + 1 && y > y0 && Math.abs(c.lx - cx) > 0.5 && c.h(c.lx, y, 58) < 0.7) { // stepped extrados
				c.put(y, st(stairB(c, y), c.face(c.lx > cx ? -1 : 1, 0), false));
				any = true;
			}
		}
		if (lantern && Math.abs(c.lx - cx) < 0.5 && c.lz == 0) chainLantern(c, (int) Math.ceil(y0 + rIn) - 1, 2);
		return any;
	}

	static BlockState candles(Ctx c, int n) {
		return blk(Blocks.CANDLE).setValue(CandleBlock.CANDLES, n).setValue(CandleBlock.LIT, true);
	}

	static void tree(Ctx c, int tx, int tz, int h) {
		if (c.probe || Math.abs(c.lx - tx) > 6 || Math.abs(c.lz - tz) > 6) return;
		int[] tw = c.isl.toWorld(tx, tz);
		SkyGeo.tree(c.P, c.x, c.z, c.isl.cx + tw[0], c.isl.cz + tw[1], c.isl.topY, h, c.isl.vs + tx * 31 + tz);
	}

	// ------------------------------------------------------------------ modules

	/** Temple cella: pilastered walls collapsing toward one front corner, lintel door, half-fallen slab roof, altar, rubble. */
	static boolean temple(Ctx c) {
		final int H = 5;
		int sgn = (c.isl.vs & 1) == 0 ? 1 : -1;
		if (c.m > H + 1) return fallen(c, -9, 3 + (int) (c.h(0, 70, 0) * 3), 4, true);
		if (c.m == H + 1) { // pilasters stand one block proud of the wall every third block
			int along = c.ax == H + 1 ? c.lz : c.lx;
			if (c.ax == H + 1 && c.az == H + 1 || Math.floorMod(along, 3) != 0 || c.lz == H + 1 && c.ax <= 1) return false;
			int wh = templeH(c, c.lx - Integer.signum(c.lx) * (c.ax == H + 1 ? 1 : 0), c.lz - Integer.signum(c.lz) * (c.az == H + 1 ? 1 : 0), sgn);
			if (wh < 3) return false;
			for (int i = 1; i < wh; i++) c.put(i, i == 1 ? blk(ModBlocks.COLUMN_BASE) : i == wh - 1 ? blk(ModBlocks.COLUMN_CAPITAL) : blk(ModBlocks.COLUMN_SHAFT));
			return true;
		}
		if (c.m == H) {
			int h = templeH(c, c.lx, c.lz, sgn);
			if (c.lz == H && c.ax <= 1) { // door with stepped lintel
				if (h < 5) return false;
				c.put(4, c.lx == 0 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : st(stairB(c, 4), c.face(-Integer.signum(c.lx), 0), true));
				for (int i = 5; i <= h; i++) c.put(i, wallB(c, i));
				if (c.lx == 0) c.put(5, blk(ModBlocks.GOLD_TRIM_BLOCK));
				return true;
			}
			boolean window = c.ax != c.az && (c.ax == H ? c.az == 2 : c.ax == 2) && h >= 6;
			for (int i = 1; i <= h; i++) {
				if (window && i >= 3 && i <= 4) {
					if (i == 3 && c.h(c.lx, i, c.lz) < 0.5) c.put(i, blk(Blocks.IRON_BARS));
					continue;
				}
				c.put(i, i == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : window && i == 5 ? st(stairB(c, i), c.face(c.ax == H ? 0 : 1, c.ax == H ? 1 : 0), true)
						: i == h && h < 8 ? cap(c, i) : i == 6 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, i));
			}
			if (h >= 8 && c.ax == H && c.az == H) c.put(9, blk(ModBlocks.CHISELED_SKY_MARBLE));
			return true;
		}
		// interior
		boolean roof = c.lz <= 0 && vn(c.isl.vs + 60, c.lx * 0.5, c.lz * 0.5) > 0.3 && templeH(c, sgn * H, c.lz, sgn) >= 7;
		if (roof) c.put(8, blk(c.h(c.lx, 61, c.lz) < 0.3 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB : ModBlocks.SKY_MARBLE_BRICKS_SLAB).setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
		if (c.lz == -3 && c.ax <= 1) { // altar: chiseled block on gold, candles
			c.put(1, blk(c.lx == 0 ? ModBlocks.GOLD_TRIM_BLOCK : ModBlocks.POLISHED_SKY_MARBLE));
			c.put(2, c.lx == 0 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : st(ModBlocks.POLISHED_SKY_MARBLE_STAIRS, c.face(-Integer.signum(c.lx), 0), true));
			c.put(3, candles(c, c.lx == 0 ? 4 : 2));
			return true;
		}
		if (c.lz == -4 && c.lx == 0) {
			if (!c.probe) c.P.container(c.x, c.isl.topY + 1, c.z, SkyGeo.chest(c.face(0, 1)), c.random, CelestialRuins.CHEST_LOOT);
			return true;
		}
		if (c.lx == 0 && c.lz == 0 && roof) chainLantern(c, 7, 3);
		if (c.ax == 3 && (c.lz == -2 || c.lz == 2)) return pillarAt(c, c.lx, c.lz, 7, 0);
		if (c.ax == 4 && c.az == 4 && c.lz < 0) { c.put(7, blk(Blocks.COBWEB)); }
		if (templeH(c, sgn * H, H, sgn) < 4 && c.lx * sgn > 1 && c.lz > 1 && c.h(c.lx, 62, c.lz) < 0.45) { // rubble below the collapsed corner
			c.put(1, c.h(c.lx, 63, c.lz) < 0.5 ? blk(ModBlocks.CRACKED_SKY_MARBLE_BRICKS) : st(stairB(c, 1), Direction.from2DDataValue((int) (c.h(c.lz, 64, c.lx) * 4)), false));
			return true;
		}
		return roof;
	}

	/** Wall height of the temple: intact (8) at the back, falling off in a diagonal toward the front corner on the sgn side. */
	static int templeH(Ctx c, int lx, int lz, int sgn) {
		double fall = Math.max(0, lx * sgn * 0.8 + lz * 0.9 - 1.5);
		int h = 8 - (int) Math.round(fall + (hash(c.isl.vs, lx, 59, lz) - 0.5) * 1.6);
		return Math.max(1, Math.min(8, h));
	}

	/** Open court: low ragged walls with corner posts, benches inside, a tree, a basin and lanterns. */
	static boolean court(Ctx c) {
		final int H = 6;
		tree(c, -3, -2, 8);
		if (c.m == H) {
			boolean corner = c.ax == H && c.az == H;
			if (c.lz == H && c.ax <= 1) return false; // entrance
			if (corner) {
				for (int i = 1; i <= 4; i++) c.put(i, i == 4 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : blk(ModBlocks.POLISHED_SKY_MARBLE));
				c.put(5, blk(ModBlocks.GOLD_LANTERN));
				return true;
			}
			int h = 1 + (int) (vn(c.isl.vs + 4, c.lx * 0.35, c.lz * 0.35) * 4);
			if (h <= 1 && c.h(c.lx, 34, c.lz) < 0.5) return false;
			wallCol(c, h, 0, true);
			return true;
		}
		if (c.m == H - 1 && c.az == H - 1 && c.ax <= 3 && c.lz < 0) { // stone bench along the back wall
			c.put(1, st(ModBlocks.SKY_MARBLE_BRICKS_STAIRS, c.face(0, -1), false));
			return true;
		}
		if (c.ax <= 1 && c.az <= 1) { // small basin
			if (c.lx == 0 && c.lz == 0) { c.put(1, blk(Blocks.WATER)); return true; }
			c.put(1, c.ax == 1 && c.az == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : blk(ModBlocks.SKY_MARBLE_BRICKS_SLAB));
			if (c.ax == 1 && c.az == 1 && c.lx > 0 == c.lz > 0) c.put(2, candles(c, 2));
			return true;
		}
		if (c.lx == 3 && c.lz == 2) return pillarAt(c, 3, 2, 5, 0);
		return fallen(c, 1, -3, 3, true);
	}

	/** Shrine: two stepped tiers, four columns with arches on every side, slab dome, altar with candles and a hanging lantern. */
	static boolean shrine(Ctx c) {
		if (c.m > 5) return false;
		if (c.m == 5) { // lower step all round
			if (c.ax == 5 && c.az == 5) c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE));
			else c.put(1, st(stairB(c, 1), c.face(c.ax == 5 ? -Integer.signum(c.lx) : 0, c.az == 5 ? -Integer.signum(c.lz) : 0), false));
			return true;
		}
		c.put(1, blk(c.m == 4 ? ModBlocks.SKY_MARBLE_BRICKS : ModBlocks.POLISHED_SKY_MARBLE));
		if (c.m == 4) {
			if (c.ax == 4 && c.az == 4) c.put(2, blk(ModBlocks.GOLD_LANTERN));
			else if (c.h(c.lx, 66, c.lz) < 0.2) c.put(2, blk(Blocks.FLOWERING_AZALEA));
			return true;
		}
		if (c.ax == 3 && c.az == 3) {
			for (int i = 2; i <= 7; i++) c.put(i, i == 2 ? blk(ModBlocks.COLUMN_BASE) : i == 7 ? blk(ModBlocks.COLUMN_CAPITAL) : blk(ModBlocks.COLUMN_SHAFT));
			c.put(8, wallB(c, 8));
			return true;
		}
		if (c.m == 3) { // arches between the columns on all four sides
			int along = c.ax == 3 ? c.lz : c.lx;
			for (int y = 6; y <= 8; y++) {
				double rr = Math.hypot(along, y - 5.2);
				if (rr >= 2.1) c.put(y, y == 8 ? wallB(c, y) : st(stairB(c, y), c.face(c.ax == 3 ? 0 : Integer.signum(along), c.ax == 3 ? Integer.signum(along) : 0), true));
			}
			c.put(8, along == 0 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, 8));
			c.put(9, st(stairB(c, 9), c.face(c.ax == 3 ? -Integer.signum(c.lx) : 0, c.az == 3 ? -Integer.signum(c.lz) : 0), false));
			return true;
		}
		// dome over the inner 5x5
		c.put(9, blk(ModBlocks.SKY_MARBLE_BRICKS));
		if (c.m <= 1) c.put(10, c.m == 0 ? blk(ModBlocks.GOLD_TRIM_BLOCK) : blk(ModBlocks.POLISHED_SKY_MARBLE_SLAB));
		if (c.m == 2) c.put(10, blk(ModBlocks.SKY_MARBLE_BRICKS_SLAB));
		if (c.lx == 0 && c.lz == 0) {
			c.put(2, blk(ModBlocks.CHISELED_SKY_MARBLE));
			c.put(3, blk(ModBlocks.GOLD_TRIM_BLOCK)); // candles never stand on slabs
			c.put(4, candles(c, 3));
			chainLantern(c, 8, 2);
		} else if (c.m == 1 && c.ax != c.az) c.put(2, candles(c, 1 + (int) (c.h(c.lx, 67, c.lz) * 3)));
		return true;
	}

	/** Gate: two 2x3 pylons with bands, an arch with keystone and lantern, decaying side walls with merlons. */
	static boolean gate(Ctx c) {
		if (c.az > 1) return c.az == 3 && c.ax <= 1 && c.lz > 0 ? stepOut(c) : false;
		if (c.ax >= 3 && c.ax <= 4) {
			for (int i = 1; i <= 11; i++) c.put(i, i <= 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : i == 5 || i == 11 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, i));
			c.put(12, c.ax == 4 && c.az == 1 ? blk(ModBlocks.GOLD_LANTERN) : st(stairB(c, 12), c.face(c.ax == 4 ? -Integer.signum(c.lx) : Integer.signum(c.lx), 0), false));
			return true;
		}
		if (c.ax <= 2) return archRing(c, 0, 8, 2.6, 3.6, c.lz == 0) && true;
		if (c.ax >= 5 && c.ax <= 10 && c.az <= 0) {
			int h = 6 - (c.ax - 5) + (int) ((c.h(c.lx, 22, 0) - 0.5) * 2.5);
			if (h < 1) return false;
			wallCol(c, h, 0, false);
			if (h >= 3 && (c.ax & 1) == 0) c.put(h + 1, blk(ModBlocks.SKY_MARBLE_BRICKS_WALL)); // merlons
			return true;
		}
		return false;
	}

	static boolean stepOut(Ctx c) {
		c.put(1, st(ModBlocks.SKY_MARBLE_BRICKS_STAIRS, c.face(0, -1), false));
		return true;
	}

	/** Colonnade: two rows of five columns with an architrave and cornice over intact pairs, hanging lanterns, a fallen column. */
	static boolean colonnade(Ctx c) {
		boolean row = c.ax == 3 && c.az <= 8;
		if (row && Math.floorMod(c.lz, 4) == 0) return pillarAt(c, c.lx, c.lz, 8, 0);
		if (row) {
			int a = Math.floorDiv(c.lz, 4) * 4, b = a + 4;
			if (intact(c, c.lx, a) && intact(c, c.lx, b)) {
				c.put(9, blk(ModBlocks.SKY_MARBLE_BRICKS));
				c.put(10, blk(Math.floorMod(c.lz, 4) == 2 ? ModBlocks.CHISELED_SKY_MARBLE : ModBlocks.POLISHED_SKY_MARBLE_SLAB));
				if (Math.floorMod(c.lz, 4) == 2) chainLantern(c, 8, 1);
				return true;
			}
			return false;
		}
		if (c.ax == 2 && c.az <= 8 && Math.floorMod(c.lz, 4) == 0 && intact(c, Integer.signum(c.lx) * 3, c.lz)) { // architrave ends overhang inward
			c.put(9, st(ModBlocks.SKY_MARBLE_BRICKS_STAIRS, c.face(Integer.signum(c.lx), 0), true));
			return true;
		}
		if (c.lx == 0 && c.lz == -10) { // statue plinth closing the aisle
			c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE));
			c.put(2, blk(ModBlocks.GOLD_TRIM_BLOCK));
			c.put(3, blk(ModBlocks.CHISELED_SKY_MARBLE));
			c.put(4, blk(ModBlocks.BROKEN_COLUMN));
			return true;
		}
		return fallen(c, 5, 2, 5, false);
	}

	/** Garden: gravel cross, hedged flower beds, a leafy pergola, a little fountain and lantern posts. */
	static boolean garden(Ctx c) {
		if (c.d >= 9.5) return false;
		if (c.ax <= 1 && c.az <= 1) {
			if (c.lx == 0 && c.lz == 0) { c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE)); c.put(2, blk(Blocks.WATER)); return true; }
			c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE_SLAB));
			return true;
		}
		boolean path = c.ax <= 1 || c.az <= 1;
		if (path && c.m >= 6 && c.m <= 8 && c.lz < 0 && c.ax <= 1) return false;
		if (c.lz <= -3 && c.lz >= -8 && c.ax == 2 && Math.floorMod(c.lz, 2) == 1) { // pergola posts
			for (int i = 1; i <= 3; i++) c.put(i, blk(ModBlocks.SKY_MARBLE_BRICKS_WALL));
			c.put(4, blk(Blocks.AZALEA_LEAVES).setValue(LeavesBlock.PERSISTENT, true));
			return true;
		}
		if (c.lz <= -3 && c.lz >= -8 && c.ax <= 1) {
			c.put(4, blk(c.h(c.lx, 68, c.lz) < 0.4 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES).setValue(LeavesBlock.PERSISTENT, true));
			if (c.h(c.lx, 69, c.lz) < 0.3) c.putA(3, blk(Blocks.VINE).setValue(net.minecraft.world.level.block.VineBlock.UP, true));
			return true;
		}
		if (path) {
			if (c.m == 8 && c.ax == 2 || c.m == 8 && c.az == 2) return false;
			if ((c.ax == 2 || c.az == 2) && c.m == 7) { // lantern posts at the path ends
				c.put(1, blk(ModBlocks.SKY_MARBLE_BRICKS_WALL));
				c.put(2, blk(ModBlocks.GOLD_LANTERN));
				return true;
			}
			return false;
		}
		boolean edge = c.ax == 2 || c.az == 2 || c.m == 7;
		if (edge && c.m <= 7) { // clipped hedge round each bed
			c.put(1, blk(Blocks.OAK_LEAVES).setValue(LeavesBlock.PERSISTENT, true));
			return true;
		}
		if (c.m < 7) { // bed: one flower kind per quadrant
			int q = (c.lx > 0 ? 1 : 0) + (c.lz > 0 ? 2 : 0);
			Block[] f = { Blocks.ALLIUM, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.LILY_OF_THE_VALLEY };
			c.put(1, c.h(c.lx, 70, c.lz) < 0.75 ? blk(f[(q + (int) (c.isl.vs & 3)) & 3]) : blk(ModBlocks.GLOWING_BLOOM));
			return true;
		}
		return false;
	}

	/** Stepped terrace: three tiers with stair edges, a front stair, a small columned pavilion with slab roof on top. */
	static boolean terrace(Ctx c) {
		int hh = c.m <= 3 ? 3 : c.m <= 5 ? 2 : c.m <= 7 ? 1 : 0;
		if (hh == 0) return false;
		boolean ramp = c.ax <= 1 && c.lz > 3;
		boolean edge = c.m == 7 || c.m == 5 || c.m == 3;
		for (int i = 1; i < hh; i++) c.put(i, wallB(c, i));
		if (ramp || edge && vn(c.isl.vs + 71, c.lx * 0.4, c.lz * 0.4) < 0.55) {
			Direction out = ramp ? c.face(0, -1) : c.face(c.ax >= c.az ? -Integer.signum(c.lx) : 0, c.az > c.ax ? -Integer.signum(c.lz) : 0);
			c.put(hh, c.ax == c.az && !ramp ? wallB(c, hh) : st(stairB(c, hh), out, false));
		} else c.put(hh, edge ? blk(ModBlocks.POLISHED_SKY_MARBLE) : c.m <= 3 ? blk(((c.lx + c.lz) & 1) == 0 ? ModBlocks.POLISHED_SKY_MARBLE : ModBlocks.SKY_MARBLE) : wallB(c, hh));
		if (edge && !ramp && c.m > 3 && c.h(c.lx, 72, c.lz) < 0.18) c.put(hh + 1, blk(Blocks.FLOWERING_AZALEA));
		if (c.m <= 3) { // pavilion
			if (c.ax == 2 && c.az == 2) for (int i = 1; i <= 4; i++) c.put(hh + i, i == 1 ? blk(ModBlocks.COLUMN_BASE) : i == 4 ? blk(ModBlocks.COLUMN_CAPITAL) : blk(ModBlocks.COLUMN_SHAFT));
			c.put(hh + 5, c.m == 3 ? st(stairB(c, hh + 5), c.face(c.ax >= c.az ? -Integer.signum(c.lx) : 0, c.az > c.ax ? -Integer.signum(c.lz) : 0), false)
					: c.m == 0 ? blk(ModBlocks.GOLD_TRIM_BLOCK) : blk(ModBlocks.SKY_MARBLE_BRICKS));
			if (c.m <= 1) c.put(hh + 6, c.m == 0 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : blk(ModBlocks.SKY_MARBLE_BRICKS_SLAB));
			if (c.m == 0) chainLantern(c, hh + 4, 1);
		}
		return true;
	}

	/** Monolith: 3x3 shaft on a stepped foot, chipped corners, chiseled band, broken crown, a big fallen fragment. */
	static boolean pillar(Ctx c) {
		if (c.m == 2 && c.lz < 2) { // stepped foot
			c.put(1, c.ax == 2 && c.az == 2 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : st(stairB(c, 1), c.face(c.ax == 2 ? -Integer.signum(c.lx) : 0, c.az == 2 ? -Integer.signum(c.lz) : 0), false));
			return true;
		}
		if (c.lz >= 2 && c.lz <= 3 && c.lx >= 1 && c.lx <= 4) { // fallen crown fragment
			int k = c.lx - 1;
			if (c.h(c.lx, 73, c.lz) < 0.15) return false;
			c.put(1, k == 3 ? blk(ModBlocks.CRACKED_SKY_MARBLE_BRICKS) : wallB(c, 1));
			if (k <= 1 && c.lz == 2) c.put(2, k == 0 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : blk(ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB));
			return true;
		}
		if (c.m > 1) return false;
		int h = 11 + (int) (c.h(0, 61, 0) * 6) - (c.ax + c.az) * (int) (c.h(c.lx, 62, c.lz) * 2);
		for (int i = 1; i <= h; i++) {
			if (i > 2 && i < h - 1 && c.ax == 1 && c.az == 1 && c.h(c.lx, i, c.lz) < 0.25) continue;
			c.put(i, i <= 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : i == 7 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : i == 8 && c.m == 0 ? blk(ModBlocks.GOLD_TRIM_BLOCK)
					: c.m == 0 ? blk(ModBlocks.COLUMN_SHAFT) : wallB(c, i));
		}
		if (c.m == 0) c.put(h + 1, blk(ModBlocks.GOLD_LANTERN));
		return true;
	}

	/** Viewpoint: raised round balcony with balustrade posts, steps at the front, a bench and lanterns. */
	static boolean viewpoint(Ctx c) {
		if (c.d >= 5.2) {
			if (c.ax <= 1 && c.lz >= 5 && c.lz <= 6) { c.put(1, st(stairB(c, 1), c.face(0, -1), false)); return true; }
			return false;
		}
		c.put(1, c.d < 1 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : c.d < 2.5 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : wallB(c, 1));
		if (c.d >= 4.2 && !(c.ax <= 1 && c.lz > 0)) {
			boolean post = c.h(c.lx, 44, c.lz) < 0.3;
			if (c.h(c.lx, 45, c.lz) < 0.12) return true; // broken balustrade
			c.put(2, post ? blk(ModBlocks.POLISHED_SKY_MARBLE) : blk(ModBlocks.SKY_MARBLE_BRICKS_WALL));
			if (post) c.put(3, c.h(c.lx, 46, c.lz) < 0.5 ? blk(ModBlocks.GOLD_LANTERN) : blk(ModBlocks.POLISHED_SKY_MARBLE_SLAB));
			return true;
		}
		if (c.lz == -2 && c.ax <= 1) c.put(2, st(ModBlocks.POLISHED_SKY_MARBLE_STAIRS, c.face(0, -1), false));
		return true;
	}

	/** Lone arch: thick pylons with stepped tops, arch with keystone and extrados, one pylon broken. */
	static boolean lone(Ctx c) {
		if (c.az > 1) return false;
		if (c.ax >= 3 && c.ax <= 4) {
			boolean broken = c.lx < 0 && c.h(0, 62, 0) < 0.5;
			int h = broken ? 5 + (int) (c.h(0, 63, 0) * 3) : 9;
			for (int i = 1; i <= h; i++) c.put(i, i == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : i == h && broken ? cap(c, i) : i == 4 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, i));
			return true;
		}
		return c.ax <= 2 && archRing(c, 0, 9, 2.6, 3.8, c.lz == 0);
	}

	/** Wall remnant with buttresses, framed window arches and a diagonal collapse ending in rubble. */
	static boolean wall(Ctx c) {
		if (c.ax > 9 || c.lz < 0 || c.lz > 1) return false;
		int h = 9 - (int) Math.max(0, (c.lx + 3) * 0.7) + (int) ((c.h(c.lx, 23, 0) - 0.5) * 2);
		if (h < 1) return false;
		if (c.lz == 1) { // buttresses stepping down
			if (Math.floorMod(c.lx, 4) != 0 || h < 3) return false;
			for (int i = 1; i <= h - 3; i++) c.put(i, wallB(c, i));
			c.put(h - 2, st(stairB(c, h - 2), c.face(0, -1), false));
			return true;
		}
		boolean win = Math.floorMod(c.lx, 4) == 2 && h >= 7;
		for (int i = 1; i <= h; i++) {
			if (win && i >= 3 && i <= 5) continue;
			c.put(i, i == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : i == h ? cap(c, i) : i == 7 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, i));
		}
		if (win) c.put(5, blk(ModBlocks.CHISELED_SKY_MARBLE));
		if (!win && Math.floorMod(c.lx, 4) != 0 && h >= 7 && (Math.floorMod(c.lx, 4) == 1 || Math.floorMod(c.lx, 4) == 3))
			c.put(5, st(stairB(c, 5), c.face(Math.floorMod(c.lx, 4) == 1 ? 1 : -1, 0), true)); // window shoulders
		return true;
	}

	/** Rock islands: mossy crag with boulders, a broken marker stone. */
	static boolean crag(Ctx c) {
		float n = vn(c.isl.vs + 80, c.lx * 0.22, c.lz * 0.22);
		int h = (int) ((n - 0.55) * 14);
		if (h > 0 && c.d > 2.5 && c.d < c.isl.r * 0.7) {
			for (int i = 1; i <= h; i++) c.put(i, i == h ? blk(c.h(c.lx, 81, c.lz) < 0.6 ? Blocks.MOSS_BLOCK : ModBlocks.SKY_ROCK_MOSSY)
					: blk(c.h(c.lx, i + 82, c.lz) < 0.5 ? ModBlocks.SKY_ROCK : Blocks.ANDESITE));
			if (c.h(c.lx, 85, c.lz) < 0.3) c.put(h + 1, blk(c.h(c.lx, 86, c.lz) < 0.5 ? Blocks.FERN : Blocks.MOSS_CARPET));
			return true;
		}
		if (c.lx == -2 && c.lz == 1) return pillarAt(c, -2, 1, 4, 0);
		return false;
	}

	/** Grove: ring of mossy standing stones round the trees. */
	static boolean stoneCircle(Ctx c) {
		double a = SkyGeo.angle(c.lx, c.lz);
		int k = (int) Math.round(a / (Math.PI * 2) * 7);
		double sx = Math.cos(k * Math.PI * 2 / 7) * 6.5, sz = Math.sin(k * Math.PI * 2 / 7) * 6.5;
		if (Math.abs(c.lx - Math.round(sx)) > 0 || Math.abs(c.lz - Math.round(sz)) > 0 || c.h(k, 87, 0) < 0.2) return false;
		int h = 2 + (int) (c.h(k, 88, 0) * 3);
		for (int i = 1; i <= h; i++) c.put(i, blk(c.h(c.lx, i + 89, c.lz) < 0.5 ? Blocks.MOSSY_COBBLESTONE : ModBlocks.SKY_ROCK_MOSSY));
		if (c.h(k, 90, 0) < 0.4) c.put(h + 1, candles(c, 2));
		return true;
	}

	/** Roofed hall of the core, reused as a module: door faces the local front (+z). Not probed (written by SkyCore). */
	static boolean hallHouse(Ctx c) {
		if (c.ax > 5 || c.az > 5) return false;
		if (!c.probe) SkyCore.hall(c.P, c.random, c.x, c.z, c.lz, -c.lx, c.isl.id & 7, c.isl.worldDir(0, 1), c.isl.worldDir(-1, 0), c.isl.topY);
		return true;
	}

	/** Bell tower: buttressed shaft with windows, open belfry with bell, stepped stair roof with gold finial. */
	static boolean tower(Ctx c) {
		if (c.m == 3 && c.ax == 3 && c.az == 3) { // corner buttresses
			for (int i = 1; i <= 7; i++) c.put(i, i == 7 ? st(stairB(c, i), c.face(-Integer.signum(c.lx), 0), false) : wallB(c, i));
			return true;
		}
		if (c.m > 2) return false;
		if (c.m == 2) {
			boolean door = c.lz == 2 && c.lx == 0;
			for (int y = 1; y <= 12; y++) {
				if (door && y <= 3) continue;
				if ((y == 5 || y == 6) && (c.lx == 0 || c.lz == 0)) continue; // windows
				boolean belfry = y >= 10 && !(c.ax == 2 && c.az == 2);
				if (belfry) continue;
				c.put(y, y == 1 ? blk(ModBlocks.POLISHED_SKY_MARBLE) : (c.ax == 2 && c.az == 2 && y >= 10) ? blk(ModBlocks.COLUMN_SHAFT) : y == 9 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : wallB(c, y));
			}
			if (door) c.put(4, blk(ModBlocks.CHISELED_SKY_MARBLE));
			if (c.lx == 0 || c.lz == 0) c.put(4, c.lx == 0 && c.lz == 2 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : st(stairB(c, 4), c.face(c.lx == 0 ? 0 : -Integer.signum(c.lx), c.lz == 0 ? 0 : -Integer.signum(c.lz)), true));
		}
		c.put(13, c.m == 2 ? st(stairB(c, 13), c.face(c.ax >= c.az ? -Integer.signum(c.lx) : 0, c.az > c.ax ? -Integer.signum(c.lz) : 0), false) : blk(ModBlocks.POLISHED_SKY_MARBLE));
		if (c.m <= 1) c.put(14, c.m == 1 ? st(stairB(c, 14), c.face(c.ax >= c.az ? -Integer.signum(c.lx) : 0, c.az > c.ax ? -Integer.signum(c.lz) : 0), false) : blk(ModBlocks.SKY_MARBLE_BRICKS));
		if (c.m == 0) {
			c.put(15, blk(ModBlocks.GOLD_TRIM_BLOCK));
			c.put(16, blk(ModBlocks.SKY_MARBLE_BRICKS_WALL));
			c.put(12, blk(ModBlocks.GOLD_CHAIN));
			c.put(11, blk(Blocks.BELL));
			c.put(1, blk(ModBlocks.GOLD_LANTERN));
		}
		if (c.m == 1 && c.h(c.lx, 5, c.lz) < 0.25) c.put(8, blk(Blocks.COBWEB));
		return true;
	}

	/** Fountain court: round basin with rim, tiered centre column with water, four statue pillars with lanterns. */
	static boolean fountain(Ctx c) {
		if (c.d >= 3.6 && c.d < 4.6) {
			c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE));
			c.put(2, blk(c.h(c.lx, 74, c.lz) < 0.3 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB : ModBlocks.SKY_MARBLE_BRICKS_SLAB));
			return true;
		}
		if (c.d < 3.6) {
			if (c.lx == 0 && c.lz == 0) {
				for (int i = 1; i <= 4; i++) c.put(i, i == 3 ? blk(ModBlocks.GOLD_TRIM_BLOCK) : blk(ModBlocks.COLUMN_SHAFT));
				c.put(5, blk(Blocks.WATER));
				return true;
			}
			if (c.m == 1 && c.ax != c.az) { c.put(1, blk(ModBlocks.POLISHED_SKY_MARBLE)); c.put(2, blk(Blocks.WATER)); return true; }
			c.put(1, blk(Blocks.WATER));
			if (c.h(c.lx, 75, c.lz) < 0.12) c.put(2, blk(Blocks.LILY_PAD));
			return true;
		}
		if (c.ax == 6 && c.az == 6) {
			for (int y = 1; y <= 5; y++) c.put(y, y == 1 ? blk(ModBlocks.COLUMN_BASE) : y == 5 ? blk(ModBlocks.COLUMN_CAPITAL) : y == 4 ? blk(ModBlocks.CHISELED_SKY_MARBLE) : blk(ModBlocks.COLUMN_SHAFT));
			c.put(6, blk(ModBlocks.GOLD_LANTERN));
			return true;
		}
		if (c.d >= 4.6 && c.d < 5.6 && c.h(c.lx, 76, c.lz) < 0.25 && !(c.ax <= 1 || c.az <= 1)) { // benches round the basin
			c.put(1, st(ModBlocks.POLISHED_SKY_MARBLE_STAIRS, c.face(Integer.signum(c.lx) * (c.ax >= c.az ? 1 : 0), Integer.signum(c.lz) * (c.az > c.ax ? 1 : 0)), false));
			return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ vegetation

	/** Plants in noise clusters (grass meadows, fern and flower patches, bushes), rim boulders and trees. */
	static void scatter(Ctx c) {
		float dens = density(c);
		if (tree(c, dens, c.d <= 3 || c.d > c.isl.r * 0.62)) return;
		double re = c.isl.rEff(c.x, c.z);
		if (c.d > re - 2.2 && vn(c.isl.vs + 90, c.lx * 0.3, c.lz * 0.3) > 0.64) { // rocky lip breaks the flat rim
			c.put(1, blk(c.h(c.lx, 91, c.lz) < 0.5 ? ModBlocks.SKY_ROCK_MOSSY : Blocks.MOSSY_COBBLESTONE));
			if (c.h(c.lx, 92, c.lz) < 0.3) c.put(2, blk(c.h(c.lx, 93, c.lz) < 0.5 ? Blocks.MOSS_CARPET : ModBlocks.SKY_ROCK));
			return;
		}
		float cl = vn(c.isl.vs + 94, c.lx * 0.18, c.lz * 0.18), r = c.h(c.lx, 2, c.lz);
		if (cl > 0.72 && r < 0.6 * dens) { // bush clump
			BlockState leaf = blk(cl > 0.8 ? Blocks.FLOWERING_AZALEA_LEAVES : Blocks.AZALEA_LEAVES).setValue(LeavesBlock.PERSISTENT, true);
			c.put(1, leaf);
			if (cl > 0.77 && r < 0.4) c.put(2, leaf);
			return;
		}
		if (cl < 0.3 && r < 0.5 * dens) { // tall grass meadow
			c.put(1, blk(Blocks.TALL_GRASS).setValue(DoublePlantBlock.HALF, DoubleBlockHalf.LOWER));
			c.put(2, blk(Blocks.TALL_GRASS).setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER));
			return;
		}
		float fl = vn(c.isl.vs + 95, c.lx * 0.25, c.lz * 0.25);
		if (fl > 0.66 && r < 0.45 * dens) { // flower patch, one kind per patch
			Block[] f = { Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY };
			c.put(1, blk(f[(int) (vn(c.isl.vs + 96, c.lx * 0.1, c.lz * 0.1) * 5) % 5]));
			return;
		}
		BlockState s = r < 0.16 * dens ? blk(Blocks.SHORT_GRASS) : r < 0.2 * dens ? blk(ModBlocks.SKY_FERN) : r < 0.23 * dens ? blk(Blocks.FERN)
				: r < 0.245 * dens ? blk(ModBlocks.GLOWING_BLOOM) : r < 0.3 * dens ? blk(Blocks.MOSS_CARPET) : null;
		if (s != null) c.put(1, s);
	}

	private static float density(Ctx c) {
		Type t = c.isl.def.type();
		return c.cfg.vegetation() * (t == Type.GARDEN ? 2.2f : t == Type.GROVE ? 3.2f : t == Type.ROCK ? 1.8f : t == Type.WATERFALL ? 1.6f : 1.3f);
	}

	/** logsOnly: this column only carries trunks and branches of trees standing elsewhere, no leaves. */
	static boolean tree(Ctx c, float dens, boolean logsOnly) {
		boolean any = false; // every tree reaching this column paints here, not only the first: else its neighbour's trunk breaks off
		int cxm = Math.floorDiv(c.lx, 8), czm = Math.floorDiv(c.lz, 8); // cells of 8, canopy reaches ~9
		for (int ci = cxm - 1; ci <= cxm + 1; ci++) {
			for (int cj = czm - 1; cj <= czm + 1; cj++) {
				if (c.h(ci, 61, cj) > 0.22 * Math.min(dens, c.isl.def.type() == Type.GROVE ? 3.2f : 1.6f)) continue;
				int tx = ci * 8 + 1 + (int) (c.h(ci, 62, cj) * 6), tz = cj * 8 + 1 + (int) (c.h(ci, 63, cj) * 6);
				if (Math.hypot(tx, tz) > c.isl.r * 0.55 || Math.hypot(tx, tz) < 3.5 || Math.abs(tx - c.lx) > 9 || Math.abs(tz - c.lz) > 9) continue;
				if (c.isl.pathDist(tx, tz) < 3.5) continue;
				int h = 8 + (int) (c.h(ci, 64, cj) * 5);
				int[] tw = c.isl.toWorld(tx, tz);
				int wx = c.isl.cx + tw[0], wz = c.isl.cz + tw[1];
				long ts = c.isl.vs + ci * 31 + cj;
				long fs = SkyGeo.fitSeed(wx, wz, h, ts, false, (x, z) -> treeFoot(c, x, z), (x, z) -> decorColumn(c, x, z));
				if (fs == SkyGeo.NO_FIT) continue;
				any |= SkyGeo.tree(c.P, c.x, c.z, wx, wz, c.isl.topY, h, fs, false, logsOnly, (x, z) -> decorColumn(c, x, z));
			}
		}
		return any;
	}

	/** World column where SkyIsland runs decor() (on the rock, off the bridge paths), so a trunk passing it gets painted. */
	private static boolean decorColumn(Ctx c, int x, int z) {
		if (!c.isl.inside(x, z)) return false;
		int[] loc = c.isl.toLocal(x - c.isl.cx, z - c.isl.cz);
		return c.isl.pathDist(loc[0], loc[1]) > 1.6;
	}

	/** World column a tree foot or root may stand on: open ground of the tree band, not taken by a building or its wall-foot detail. */
	private static boolean treeFoot(Ctx c, int x, int z) {
		int dx = x - c.isl.cx, dz = z - c.isl.cz;
		double d = Math.hypot(dx, dz);
		if (d <= 3 || d > c.isl.r * 0.62 || !c.isl.inside(x, z)) return false;
		int[] loc = c.isl.toLocal(dx, dz);
		Ctx p = new Ctx(c.P, c.isl, c.random, x, z, loc[0], loc[1], d, c.cfg);
		p.probe = true;
		return !build(p) && !detail(p);
	}
}
