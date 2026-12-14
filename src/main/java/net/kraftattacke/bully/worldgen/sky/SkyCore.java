package net.kraftattacke.bully.worldgen.sky;

import static net.kraftattacke.bully.worldgen.sky.SkyGeo.CORE_SEED;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.angle;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.hash;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.vn;

import net.kraftattacke.bully.block.ModBlocks;
import net.kraftattacke.bully.worldgen.CelestialRuins;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The unchangeable core: main island surface, boss arena with concentric floor rings, peristyle with arches, entrance gate with stairs,
 * altar tiers and seven ruin fragments. Everything is a pure function of the offset from the island centre and CORE_SEED, so it is
 * identical for every world seed and independent of the module library or the config.
 */
public final class SkyCore {
	private SkyCore() {
	}

	private static final long S = CORE_SEED;
	private static final double SECTOR = Math.PI / 16; // 11.25 degrees
	private static final double COL_OFF = Math.PI / 32;
	private static final int COLS = 32;
	private static final int[] COL_X = new int[COLS], COL_Z = new int[COLS], COL2_X = new int[COLS], COL2_Z = new int[COLS];
	private static final int[][] RUINS = new int[11][];
	private static final int[][] POSTS = new int[12][];
	private static final int[][] BRAZIERS = new int[8][];
	private static final int[][] STATUES = new int[4][];
	private static final java.util.List<int[]> INNER_COLS = new java.util.ArrayList<>();

	static {
		for (int k = 0; k < COLS; k++) {
			double a = COL_OFF + k * SECTOR;
			COL_X[k] = (int) Math.round(SkyParams.COL_R * Math.cos(a));
			COL_Z[k] = (int) Math.round(SkyParams.COL_R * Math.sin(a));
			COL2_X[k] = (int) Math.round(SkyParams.COL_R2 * Math.cos(a));
			COL2_Z[k] = (int) Math.round(SkyParams.COL_R2 * Math.sin(a));
		}
		for (int k = 0; k < COLS; k++) {
			double a = COL_OFF + k * SECTOR;
			int sc = Math.floorMod((int) Math.floor((a + Math.PI / 8) / (Math.PI / 4)), 8);
			if (sc == 4 || sc == 6) INNER_COLS.add(new int[] { (int) Math.round(47.5 * Math.cos(a)), (int) Math.round(47.5 * Math.sin(a)) });
		}
		int[] ruinDeg = { 0, 40, 140, 180, 220, 270, 320, 20, 160, 245, 345 };
		for (int i = 0; i < RUINS.length; i++) {
			RUINS[i] = new int[] { (int) Math.round(66 * Math.cos(Math.toRadians(ruinDeg[i]))), (int) Math.round(66 * Math.sin(Math.toRadians(ruinDeg[i]))) };
		}
		for (int i = 0; i < 12; i++) {
			POSTS[i] = new int[] { (int) Math.round(32.6 * Math.cos(Math.toRadians(i * 30))), (int) Math.round(32.6 * Math.sin(Math.toRadians(i * 30))) };
		}
		for (int i = 0; i < 8; i++) {
			BRAZIERS[i] = new int[] { (int) Math.round(16.5 * Math.cos(Math.toRadians(i * 45 + 22.5))), (int) Math.round(16.5 * Math.sin(Math.toRadians(i * 45 + 22.5))) };
		}
		for (int i = 0; i < 4; i++) {
			STATUES[i] = new int[] { (int) Math.round(33 * Math.cos(Math.toRadians(i * 90 + 45))), (int) Math.round(33 * Math.sin(Math.toRadians(i * 90 + 45))) };
		}
	}

	// ------------------------------------------------------------------ ground

	public static BlockState ground(int x, int z, int dx, int dz, double d) {
		double ang = angle(dx, dz);
		float wear = vn(S + 12, x * 0.3, z * 0.3);
		if (d <= SkyParams.ARENA_R) return arenaTile(d, ang, wear, x, z);
		if (d < SkyParams.RING_R1 + 1.5) return worn(wear, pavement(x, z), x, z);
		for (int[] r : RUINS) {
			if (Math.abs(dx - r[0]) <= 5 && Math.abs(dz - r[1]) <= 5) return worn(wear, hash(S, x, 3, z) < 0.5 ? ModBlocks.SKY_MARBLE_BRICKS.defaultBlockState() : ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState(), x, z);
		}
		if (Math.abs(dx) <= 2 && dz > 0) return hash(S, x, 4, z) < 0.6 ? Blocks.POLISHED_ANDESITE.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS.defaultBlockState();
		float n = vn(S + 8, x * 0.12, z * 0.12);
		if (n > 0.7f) return Blocks.MOSS_BLOCK.defaultBlockState();
		if (n < 0.25f) return hash(S, x, 5, z) < 0.5 ? Blocks.PODZOL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
		return Blocks.GRASS_BLOCK.defaultBlockState();
	}

	private static BlockState pavement(int x, int z) {
		float r = hash(S, x, 95, z);
		return r < 0.38 ? Blocks.SMOOTH_QUARTZ.defaultBlockState() : r < 0.6 ? ModBlocks.SKY_MARBLE_BRICKS.defaultBlockState()
				: r < 0.74 ? Blocks.CALCITE.defaultBlockState() : r < 0.88 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState() : Blocks.POLISHED_ANDESITE.defaultBlockState();
	}

	private static BlockState worn(float wear, BlockState base, int x, int z) {
		if (wear < 0.14f) return Blocks.MOSS_BLOCK.defaultBlockState();
		if (wear < 0.26f && base.is(ModBlocks.SKY_MARBLE_BRICKS)) return hash(S, x, 7, z) < 0.5 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS.defaultBlockState() : ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState();
		return base;
	}

	/** Polar floor of the boss arena: concentric rings, checker segments, spokes and carved bands, all in the grey/cream sky marble palette. */
	private static BlockState arenaTile(double d, double ang, float wear, int x, int z) {
		BlockState b;
		d = d * 30.0 / SkyParams.ARENA_R; // pattern designed for radius 30, stretched to the real arena
		int seg = (int) (ang / (Math.PI / 12));
		BlockState light = ModBlocks.ARENA_TILE_LIGHT.defaultBlockState(), dark = ModBlocks.ARENA_TILE_DARK.defaultBlockState();
		BlockState chis = ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState(), pol = ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState();
		BlockState brk = ModBlocks.SKY_MARBLE_BRICKS.defaultBlockState();
		if (d <= 6.6) b = ((seg + (int) (d / 1.5)) & 1) == 0 ? dark : pol;
		else if (d <= 7.2) b = ModBlocks.ARENA_GOLD_INLAY.defaultBlockState();
		else if (d <= 12) b = ((seg + (int) ((d - 7.2) / 2.4)) & 1) == 0 ? light : dark;
		else if (d <= 13) b = seg % 4 == 0 && d < 12.7 ? ModBlocks.ARENA_RUNE_TILE.defaultBlockState() : chis;
		else if (d <= 18) {
			double toSpoke = Math.abs(((ang % (Math.PI / 6)) + Math.PI / 6) % (Math.PI / 6) - Math.PI / 12);
			b = (Math.PI / 12 - toSpoke) * d < 0.7 ? dark : (hash(S, x, 8, z) < 0.3 ? pol : brk);
		} else if (d <= 19) b = pol;
		else if (d <= 20) b = ModBlocks.ARENA_GOLD_INLAY.defaultBlockState();
		else if (d <= 26) b = ((seg + (int) ((d - 20) / 3)) & 1) == 0 ? light : brk;
		else if (d <= 27) b = ModBlocks.ARENA_GOLD_INLAY.defaultBlockState();
		else if (d <= 29.3) b = hash(S, x, 6, z) < 0.5 ? brk : pol;
		else b = chis;
		if (d > 7.2 && wear < 0.12f) return Blocks.MOSS_BLOCK.defaultBlockState();
		if (d > 13 && wear < 0.24f && b.is(ModBlocks.SKY_MARBLE_BRICKS)) return hash(S, x, 7, z) < 0.5 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS.defaultBlockState() : ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState();
		return b;
	}

	// ------------------------------------------------------------------ everything on top

	public static void above(SkyGeo.Painter P, SkyIsland isl, RandomSource random, int x, int z, int dx, int dz, double d, int top) {
		ribs(P, x, z, dx, dz, d, top);
		if (d < 7.2 && altar(P, x, z, dx, dz, d, top)) return;
		double ang = angle(dx, dz);
		if (d <= SkyParams.ARENA_R) {
			arenaDecor(P, x, z, dx, dz, d, top);
			return;
		}
		if (d < SkyParams.RING_R1 + 1.5) {
			temple(P, x, z, dx, dz, d, ang, top);
			tree(P, isl, x, z, dx, dz, d, top, true); // rim tree trunks lean over the temple edge
			return;
		}
		if (dx == 0 && dz == 0) return;
		gate(P, x, z, dx, dz, top);
		if (outerColumns(P, x, z, dx, dz, top)) {
			tree(P, isl, x, z, dx, dz, d, top, true);
			return;
		}
		ruins(P, random, x, z, dx, dz, top);
		if (!tree(P, isl, x, z, dx, dz, d, top, false) &&!gateDecor(P, x, z, dx, dz, top) && !insideRuin(dx, dz)) plant(P, x, z, top);
	}

	/** Three stepped tiers around the altar, with candles and lanterns on the rims. */
	private static boolean altar(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, int top) {
		if (dx == 0 && dz == 0) {
			P.set(x, top + 1, z, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
			P.set(x, top + 2, z, Blocks.CHISELED_DEEPSLATE.defaultBlockState());
			P.set(x, top + SkyParams.ALTAR_LIFT, z, ModBlocks.SERAPH_ALTAR.defaultBlockState());
			return true;
		}
		if (d < 2.8) {
			BlockState s = d > 2.1 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState();
			P.set(x, top + 1, z, s);
			P.set(x, top + 2, z, d > 2.1 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState() : s);
			if (d > 2.1 && hash(S, x, 41, z) < 0.5) {
				P.set(x, top + 3, z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2 + (int) (hash(S, z, 42, x) * 3)).setValue(CandleBlock.LIT, true));
			}
			return true;
		}
		if (d < 4.8) {
			P.set(x, top + 1, z, d > 4.0 ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState() : ModBlocks.GILDED_SKY_MARBLE_BRICKS.defaultBlockState());
			if (d > 4.0 && ((Math.abs(dx) + Math.abs(dz)) % 4 == 0)) P.set(x, top + 2, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			return true;
		}
		if (d < 6.6) {
			P.set(x, top + 1, z, (hash(S, x, 43, z) < 0.3 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB : ModBlocks.SKY_MARBLE_BRICKS_SLAB).defaultBlockState());
			return true;
		}
		return false;
	}

	private static void arenaDecor(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, int top) {
		for (int[] b : new int[0][]) { // lantern posts on the spoke ring
			if (dx == b[0] && dz == b[1]) {
				P.set(x, top + 1, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
				P.set(x, top + 2, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
				P.set(x, top + 3, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
				return;
			}
		}
		for (int[] s : STATUES) { // broken winged statues on pedestals
			int lx = dx - s[0], lz = dz - s[1];
			if (Math.abs(lx) > 2 || Math.abs(lz) > 1) continue;
			if (Math.abs(lx) <= 1) P.set(x, top + 1, z, ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
			if (lx == 0 && lz == 0) {
				for (int y = 2; y <= 4; y++) P.set(x, top + y, z, ModBlocks.COLUMN_SHAFT.defaultBlockState());
				if (hash(S, s[0], 81, s[1]) < 0.7) P.set(x, top + 5, z, ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState());
			} else if (lz == 0 && Math.abs(lx) == 1 && hash(S, s[0] + lx, 82, s[1]) < 0.75) {
				P.set(x, top + 4, z, Blocks.QUARTZ_SLAB.defaultBlockState());
				P.set(x, top + 3, z, Blocks.CALCITE.defaultBlockState());
			}
			return;
		}
		float r = hash(S, x, 93, z);
		if (d > 7.2 && r < 0.012) P.set(x, top + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
	}

	// ------------------------------------------------------------------ peristyle and arches

	// One closed two-storey arcade runs all the way round the arena. The sides differ only by decay (collapsed bays, broken columns, growth).
	// Sectors of 45 degrees, 0 = east, 2 = south (main entrance), 4 = west, 6 = north.
	private static final float[] INTACT = { 0.94f, 0.86f, 0.98f, 0.90f, 0.95f, 0.82f, 0.97f, 0.86f }; // share of intact bays
	private static final float[] BROKEN = { 0.08f, 0.16f, 0.0f, 0.12f, 0.06f, 0.20f, 0.03f, 0.18f };    // share of broken columns
	private static final int COL_FULL = 11;
	private static final float[] OVERGROWN = { 0.3f, 0.55f, 0.2f, 0.3f, 0.2f, 0.7f, 0.1f, 0.5f };

	/** Sector (0..7) of column / bay k. */
	private static int sec(int k) {
		double a = COL_OFF + Math.floorMod(k, COLS) * SECTOR;
		return Math.floorMod((int) Math.floor((a + Math.PI / 8) / (Math.PI / 4)), 8);
	}

	private static int fullH(int k) {
		return COL_FULL;
	}

	/** Bay 7 is the portal bay in front of the main entrance (south): a higher arch. */
	private static int rise(int s) {
		return Math.floorMod(s, COLS) == 7 ? 6 : 4;
	}

	private static int colH(int k) {
		k = Math.floorMod(k, COLS);
		return k != 7 && k != 8 && hash(S, k, 101, 0) < BROKEN[sec(k)] ? 4 + (int) (hash(S, k, 102, 0) * (COL_FULL - 5)) : COL_FULL;
	}

	private static int colAt(int[] cx, int[] cz, int dx, int dz, double ang) {
		int k0 = Math.floorMod((int) Math.round((ang - COL_OFF) / SECTOR), COLS);
		for (int k = k0 - 1; k <= k0 + 1; k++) {
			int kk = Math.floorMod(k, COLS);
			if (dx >= cx[kk] && dx <= cx[kk] + 1 && dz >= cz[kk] && dz <= cz[kk] + 1) return kk;
		}
		return -1;
	}

	private static void temple(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, double ang, int top) {
		if (d < SkyParams.RING_R0 + 0.8 || d >= SkyParams.RING_R1) return; // flush with the arena and the grass: nothing to step over
		// flat colonnade ring at ground level (no terraces): the pavement replaces the ground block, everything above is built from there
		top = top - 1;
		BlockState pav = pavement(x, z);
		BlockState paved = worn(vn(S + 12, x * 0.3, z * 0.3), pav, x, z);
		if (paved.is(Blocks.MOSS_BLOCK) && d < SkyParams.RING_R0 + 4) paved = ModBlocks.CRACKED_SKY_MARBLE_BRICKS.defaultBlockState(); // no grass holes around the arena
		P.set(x, top + 1, z, Math.abs(d - (SkyParams.COL_R - 1.5)) < 0.5 ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState() : paved);
		for (int[] p : new int[0][]) {
			if (dx == p[0] && dz == p[1]) {
				P.set(x, top + 2, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
				P.set(x, top + 3, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
				return;
			}
		}
		ring(P, x, z, dx, dz, d, ang, top, SkyParams.COL_R, COL_X, COL_Z);
		ring(P, x, z, dx, dz, d, ang, top, SkyParams.COL_R2, COL2_X, COL2_Z); // Colosseum: a second arcade right behind the first
		if (d > SkyParams.COL_R + 1.3 && d < SkyParams.COL_R2 - 1.3) { // vault over the corridor between the two rings, under intact bays only
			double u = (ang - COL_OFF) / SECTOR;
			int s = Math.floorMod((int) Math.floor(u), COLS);
			if (intactBay(s) && vn(S + 67, x * 0.2, z * 0.2) < 0.8f) P.set(x, top + E1, z, ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
		}
	}

	/** One ring of columns and arches at radius R; cx/cz hold its column positions. */
	private static void ring(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, double ang, int top, double R, int[] cx, int[] cz) {
		if (Math.abs(d - R) > 3) return;
		int k = colAt(cx, cz, dx, dz, ang);
		if (k >= 0) {
			int h = colH(k);
				for (int i = 1; i <= h; i++) {
					boolean full = h == fullH(k);
					BlockState s = i == 1 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState()
							: i == 2 ? ModBlocks.COLUMN_BASE.defaultBlockState()
							: full && i == h ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState()
							: full && i == h - 1 ? ModBlocks.COLUMN_CAPITAL.defaultBlockState()
							: i == h ? brokenTop(x, i, z)
							: (i == h / 2 && hash(S, x, 91, z) < 0.35f ? ModBlocks.GILDED_COLUMN_SHAFT : ModBlocks.COLUMN_SHAFT).defaultBlockState();
					if (i > 3 && i < h && hash(S, x, top + i + 400, z) < 0.05) continue;
					P.set(x, top + 1 + i, z, s);
				}
			if (h < fullH(k) && hash(S, k, 103, 0) < 0.35 && ((dx - cx[k]) & 1) == 0 && ((dz - cz[k]) & 1) == 0) P.set(x, top + 2 + h, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			for (int i = 2; i <= Math.min(h, 10); i++) { // vines on the shaft
				int[][] n = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
				for (int[] o : n) {
					if (colAt(cx, cz, dx + o[0], dz + o[1], angle(dx + o[0], dz + o[1])) == k) continue;
					if (hash(S, x * 3 + o[0], i + 500, z * 3 + o[1]) < 0.42 - 0.025 * i) P.setIfAir(x + o[0], top + 1 + i, z + o[1], SkyGeo.vineToward(-o[0], -o[1]));
				}
			}
			if (h == fullH(k) && upperPier(k)) { // upper storey pier, carried down as one continuous masonry pier from the lower capital
					for (int y = h + 2; y <= E1 + 1; y++) P.set(x, top + y, z, y == E1 ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState() : y % 4 == 0 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState() : brick(x, y, z, 900));
				for (int i = 1; i <= UP_H; i++) P.set(x, top + E1 + 1 + i, z, i == 1 ? ModBlocks.COLUMN_BASE.defaultBlockState() : i == UP_H ? ModBlocks.COLUMN_CAPITAL.defaultBlockState() : ModBlocks.COLUMN_SHAFT.defaultBlockState());
			}
		} else colRing(P, x, z, dx, dz, ang, top, cx, cz);
		if (Math.abs(d - R) <= 1.3) arch(P, x, z, dx, dz, d, ang, top, R);
	}

	/** Stepped plinth around the foot of a column and a flared abacus (upside-down stairs) around its capital. */
	private static void colRing(SkyGeo.Painter P, int x, int z, int dx, int dz, double ang, int top, int[] cx, int[] cz) {
		int k0 = Math.floorMod((int) Math.round((ang - COL_OFF) / SECTOR), COLS);
		for (int k = k0 - 1; k <= k0 + 1; k++) {
			int kk = Math.floorMod(k, COLS), bx = cx[kk], bz = cz[kk];
			if (dx < bx - 1 || dx > bx + 2 || dz < bz - 1 || dz > bz + 2) continue;
			int cx2 = 2 * dx - (2 * bx + 1), cz2 = 2 * dz - (2 * bz + 1);
			int ox = Math.abs(cx2) == 3 ? Integer.signum(cx2) : 0, oz = Math.abs(cz2) == 3 ? Integer.signum(cz2) : 0;
			boolean corner = ox != 0 && oz != 0;
			Direction out = SkyGeo.dirOf(ox, oz);
			BlockState stair = SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), out);
			P.set(x, top + 2, z, corner ? ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState() : stair);
			double ua = COL_OFF + kk * SECTOR;
			boolean radialFace = !corner && Math.abs(ox * Math.cos(ua) + oz * Math.sin(ua)) > 0.6; // pilaster on the in/out faces only
			if (radialFace && colH(kk) == fullH(kk)) {
				int ph = fullH(kk) - 6 + (int) (hash(S, kk, 110, 0) * 3);
				for (int i = 3; i <= ph; i++) {
					float r = hash(S, x, top + i + 600, z);
					P.set(x, top + i, z, i == ph ? SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), out).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP)
							: (r < 0.2 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : r < 0.32 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState());
				}
				if (Math.abs(cz2 + cx2) % 4 == 1) P.set(x, top + ph + 1, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			}
			if (colH(kk) == fullH(kk)) {
				P.set(x, top + fullH(kk), z, corner ? ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP)
						: stair.setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
			}
			return;
		}
	}

	private static BlockState brokenTop(int x, int y, int z) {
		float r = hash(S, x, y, z);
		return r < 0.4 ? ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.from2DDataValue((int) (hash(S, z, y, x) * 4)))
				: r < 0.7 ? ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState() : ModBlocks.BROKEN_COLUMN.defaultBlockState();
	}

	private static boolean intactBay(int s) {
		s = Math.floorMod(s, COLS);
		return hash(S, s, 201, 0) < INTACT[sec(s)] && colH(s) == fullH(s) && colH(s + 1) == fullH(s + 1);
	}

	private static boolean upperPier(int k) {
		k = Math.floorMod(k, COLS);
		return k != 7 && k != 8 && hash(S, k, 231, 0) < 0.97f && colH(k) == fullH(k) && (intactBay(k - 1) || intactBay(k));
	}

	private static boolean upperBay(int s) {
		return Math.floorMod(s, COLS) != 7 && intactBay(s) && upperPier(s) && upperPier(s + 1);
	}

	private static final int E1 = 19;            // flat entablature of the lower arcade (above ground level of the platform)
	private static final int UP_H = 8;           // height of the upper piers above the entablature
	private static final int E2 = E1 + 2 + UP_H + 2 + 5; // flat top cornice of the upper arcade

	private static BlockState brick(int x, int y, int z, int salt) {
		float r = hash(S, x, y + salt, z);
		return (r > 0.97 ? ModBlocks.GILDED_SKY_MARBLE_BRICKS : r < 0.2 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : r < 0.32 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState();
	}

	private static void cornice(SkyGeo.Painter P, int x, int y, int z, int dx, int dz, double d, double R) {
		var up = net.minecraft.world.level.block.state.properties.Half.TOP;
		boolean outer = d > R + 0.4, inner = d < R - 0.4;
		Direction rad = SkyGeo.dirOf(dx, dz);
		P.set(x, y, z, ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
		if (outer) P.set(x, y + 1, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), rad).setValue(net.minecraft.world.level.block.StairBlock.HALF, up));
		else if (inner) P.set(x, y + 1, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), rad.getOpposite()).setValue(net.minecraft.world.level.block.StairBlock.HALF, up));
		else P.set(x, y + 1, z, hash(S, x, 207, z) < 0.3f ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState());
	}

	/** Two-course arch ring with a half-slab step in the intrados, an outer archivolt band and a chiselled keystone. */
	static void archRing(SkyGeo.Painter P, int x, int z, int y, boolean half, double d, double t) {
		archRing(P, x, z, y, half, d, t, SkyParams.COL_R);
	}

	private static void archRing(SkyGeo.Painter P, int x, int z, int y, boolean half, double d, double t, double R) {
		int r0 = half ? y + 1 : y;
		if (half) P.set(x, y, z, ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
		boolean key = Math.abs(t - 0.5) < 0.07;
		boolean outer = d > R + 0.5;
		for (int i = 0; i < 2; i++) {
			var b = key ? ModBlocks.GILDED_SKY_MARBLE_BRICKS : (hash(S, x, r0 + i, z) < 0.12f) ? ModBlocks.CHISELED_SKY_MARBLE : hash(S, x, r0 + i, z + 5) > 0.93f ? ModBlocks.GILDED_SKY_MARBLE_BRICKS : (outer || i == 0) ? ModBlocks.POLISHED_SKY_MARBLE : ModBlocks.SKY_MARBLE_BRICKS;
			P.set(x, r0 + i, z, b.defaultBlockState());
		}
		if (key && outer) P.set(x, r0 + 2, z, ModBlocks.GILDED_SKY_MARBLE.defaultBlockState()); // keystone stands proud
	}

	/** One arch bay: arch ring, brick spandrel up to a flat entablature; the upper storey repeats it smaller. Decay cuts holes and removes bays. */
	private static void arch(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, double ang, int top, double R) {
		double u = (ang - COL_OFF) / SECTOR;
		int s = Math.floorMod((int) Math.floor(u), COLS);
		double t = u - Math.floor(u);
		boolean intact = intactBay(s);
		double tc = 0.15 + 0.25 * hash(S, s, 202, 0);
		boolean keep = intact || (t < tc && colH(s) == fullH(s)) || (t > 1 - tc && colH(s + 1) == fullH(s + 1));
		if (!keep) return;
		double f1 = rise(s) * Math.sin(Math.PI * t);
		int hh = (int) Math.floor(f1);
		boolean half1 = f1 - hh >= 0.5; // half-block step in the intrados
		int yLow = top + fullH(s) + hh;
		archRing(P, x, z, yLow, half1, d, t, R);
		if (intact) {
			boolean wall = Math.abs(d - R) < 1.1;
			boolean pil = t < 0.09 || t > 0.91;
			if (wall) for (int y = yLow + (half1 ? 3 : 2); y < top + E1; y++) { // spandrel masonry, recessed on the outside between pilasters
				if (d > R + 0.5 && !pil) continue;
				if (vn(S + 61, x * 0.2 + y * 0.13, z * 0.2) > 0.80f - 0.25f * (1 - INTACT[sec(s)])) continue; // decay holes
				P.set(x, y, z, y % 5 == 0 && pil ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState() : brick(x, y, z, 700));
			}
			if (d > R + 0.5 && d < R + 1.9 && !pil) {
				if (((x + z) & 1) == 0) P.set(x, top + E1 - 1, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), SkyGeo.dirOf(dx, dz)).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP)); // dentils
				if (Math.abs(t - 0.5) >= 0.07 && yLow + (half1 ? 3 : 2) < top + E1 - 1) P.set(x, yLow + (half1 ? 3 : 2), z, ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState()); // extrados step
			}
			if (vn(S + 62, x * 0.17, z * 0.17) < 0.9f - 0.3f * (1 - INTACT[sec(s)])) cornice(P, x, top + E1, z, dx, dz, d, R);
			if (upperBay(s)) {
				int base2 = E1 + 2 + UP_H; // springing line of the upper arches
				double f2 = 4 * Math.sin(Math.PI * t); // same rise as the lower row (Colosseum: two equal arch rows)
				int h2 = (int) Math.floor(f2);
				boolean half2 = f2 - h2 >= 0.5;
				int y2 = top + base2 + h2;
				archRing(P, x, z, y2, half2, d, t, R);
				boolean pil2 = t < 0.1 || t > 0.9;
				if (wall) for (int y = y2 + (half2 ? 3 : 2); y < top + E2; y++) {
					if (d > R + 0.5 && !pil2) continue; // recessed panel
					if (vn(S + 64, x * 0.23 + y * 0.15, z * 0.23) > 0.84f) continue; // decay
					P.set(x, y, z, brick(x, y, z, 800));
				}
				if (d > R + 0.5 && d < R + 1.9 && !pil2 && ((x + z) & 1) == 0) { // dentil frieze under the cornice
					var st = net.kraftattacke.bully.block.ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState();
					P.set(x, top + E2 - 1, z, SkyGeo.stairs(st, SkyGeo.dirOf(dx, dz)).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
				}
				if (Math.abs(d - R) < 0.6 && t > 0.14 && t < 0.86 && vn(S + 66, x * 0.3, z * 0.3) < 0.75f) // balcony rail across the open bay
					P.set(x, top + E1 + 2, z, hash(S, x, 212, z) < 0.3f ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_WALL.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
				if (d > R + 0.5 && d < R + 1.5 && !pil2 && Math.abs(t - 0.5) >= 0.07) // stepped extrados above the archivolt
					P.set(x, y2 + (half2 ? 3 : 2), z, ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState());
				if (d > R + 0.5 && d < R + 2.4 && pil2) { // engaged pilaster: plinth, shaft, capital
					int yb = top + E1 + 2;
					P.set(x, yb, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), SkyGeo.dirOf(dx, dz)));
					for (int y = yb + 1; y < top + E2 - 1; y++) P.set(x, y, z, y == yb + 1 ? ModBlocks.COLUMN_BASE.defaultBlockState() : ModBlocks.COLUMN_SHAFT.defaultBlockState());
					P.set(x, top + E2 - 1, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), SkyGeo.dirOf(dx, dz)).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
				}
				cornice(P, x, top + E2, z, dx, dz, d, R);
				if (Math.abs(d - R) < 0.6) { // balustrade: posts with lanterns, wall between, decayed in places
					boolean post = t < 0.05 || t > 0.95;
					if (post) {
						P.set(x, top + E2 + 2, z, ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
						P.set(x, top + E2 + 3, z, hash(S, x, 209, z) < 0.5f ? ModBlocks.GOLD_LANTERN.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS_SLAB.defaultBlockState());
					} else if (vn(S + 65, x * 0.3, z * 0.3) < 0.7f) {
						P.set(x, top + E2 + 2, z, hash(S, x, 208, z) < 0.3f ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_WALL.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
					}
				}
				if (Math.abs(t - 0.5) < 0.08 && d < R + 0.5 && d > R - 0.6 && hash(S, s, 210, 0) < 0.6f) SkyGeo.hang(P, x, y2 - 1 + (half2 ? 1 : 0), z, 1 + (int) (hash(S, x, 211, z) * 3));
				if (d > R - 0.6 && d < R + 0.6 && hash(S, x, 214, z) < 0.62f + 0.3f * OVERGROWN[sec(s)]) SkyGeo.hang(P, x, y2 - 1 + (half2 ? 1 : 0), z, 3 + (int) (hash(S, z, 215, x) * 7)); // vines along the upper intrados
				if (d > R + 1.6 && d < R + 2.3 && hash(S, x, 216, z) < 0.5f) SkyGeo.hang(P, x, top + E2 - 2, z, 3 + (int) (hash(S, z, 217, x) * 9)); // curtains from the cornice
			} else if (vn(S + 63, x * 0.2, z * 0.2) < 0.55f) { // parapet where there is no upper storey
				if (Math.abs(d - R) < 0.6) P.set(x, top + E1 + 2, z, hash(S, x, 208, z) < 0.3f ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_WALL.defaultBlockState() : ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
				if (Math.abs(d - R) < 0.6 && (Math.abs(t - 0.25) < 0.04 || Math.abs(t - 0.75) < 0.04)) P.set(x, top + E1 + 3, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			}
		}
		if (intact && Math.abs(t - 0.5) < 0.055 && Math.abs(d - R) < 0.6) {
			P.set(x, yLow - 1, z, ModBlocks.GOLD_CHAIN.defaultBlockState());
			P.set(x, yLow - 2, z, ModBlocks.GOLD_CHAIN.defaultBlockState());
			P.set(x, yLow - 3, z, ModBlocks.GOLD_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		} else if (hash(S, x, 205, z) < 0.15f + 0.25f * OVERGROWN[sec(s)]) {
			int len = 1 + (int) (hash(S, z, 206, x) * 5);
			SkyGeo.hang(P, x, yLow, z, len);
		}
	}

	private static final double[] RIB_ANG = { 0, Math.PI / 4, Math.PI / 2, 3 * Math.PI / 4 };

	/** Four huge crossing arch ribs over the arena, resting on the upper arcade. Two of them are partly collapsed. */
	private static void ribs(SkyGeo.Painter P, int x, int z, int dx, int dz, double d, int top) {
		if (d > SkyParams.COL_R + 0.5) return;
		final double span = SkyParams.COL_R, a = 18;
		for (int i = 0; i < 4; i++) {
			double c = Math.cos(RIB_ANG[i]), sn = Math.sin(RIB_ANG[i]);
			double v = -dx * sn + dz * c, uu = dx * c + dz * sn;
			if (Math.abs(v) > 1.4) continue;
			if ((i == 1 || i == 3) && Math.abs(uu) < span - 9 && vn(S + 70 + i, uu * 0.09, 5) > 0.66f) continue; // collapsed stretch
			int y1 = ribY(uu - 0.5, span, a), y2 = ribY(uu + 0.5, span, a);
			int lo = Math.min(y1, y2) - 1, hi = Math.max(y1, y2) + 1;
			for (int y = lo; y <= hi; y++) {
				boolean edge = Math.abs(v) > 0.8 || y == lo && hi - lo > 1;
				P.set(x, top + y, z, (hash(S, x, y, z) < 0.12 ? ModBlocks.CHISELED_SKY_MARBLE : edge ? ModBlocks.POLISHED_SKY_MARBLE : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState());
			}
			if (hash(S, x, 710 + i, z) < 0.12f) SkyGeo.hang(P, x, top + lo, z, 2 + (int) (hash(S, z, 711, x) * 5));
		}
		if (dx == 0 && dz == 0) { // lantern chain from the keystone
			int apex = ribY(0, SkyParams.COL_R, 18);
			for (int y = apex - 2; y > apex - 9; y--) P.set(x, top + y, z, ModBlocks.GOLD_CHAIN.defaultBlockState());
			P.set(x, top + apex - 9, z, ModBlocks.GOLD_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		}
	}

	private static int ribY(double u, double span, double amp) {
		double r = Math.min(1, Math.abs(u) / span);
		return E2 + 3 + (int) Math.round(amp * Math.sqrt(1 - r * r));
	}


	private static final int[][] RING2 = new int[40][];

	static {
		for (int i = 0; i < RING2.length; i++) {
			double a = Math.toRadians(i * 9 + 2.5);
			RING2[i] = new int[] { (int) Math.round(63.5 * Math.cos(a)), (int) Math.round(63.5 * Math.sin(a)) };
		}
	}

	/** Outer wreath of column ruins along the rim of the main island. */
	private static boolean outerColumns(SkyGeo.Painter P, int x, int z, int dx, int dz, int top) {
		for (int i = 0; i < RING2.length; i++) {
			int cx = dx - RING2[i][0], cz = dz - RING2[i][1];
			if (cx < 0 || cx > 1 || cz < 0 || cz > 1) continue;
			if (insideRuin(RING2[i][0], RING2[i][1]) || insideRuin(RING2[i][0] + 1, RING2[i][1] + 1) || Math.abs(RING2[i][0]) <= 4 && RING2[i][1] > 0 || hash(S, i, 241, 0) < 0.22f) return false;
			int h = 5 + (int) (hash(S, i, 242, 0) * 7);
			for (int y = 1; y <= h; y++) {
				P.set(x, top + y, z, y == 1 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState() : y == 2 ? ModBlocks.COLUMN_BASE.defaultBlockState()
						: y == h ? (hash(S, i, 243, 0) < 0.5f ? ModBlocks.COLUMN_CAPITAL.defaultBlockState() : brokenTop(x, y, z)) : ModBlocks.COLUMN_SHAFT.defaultBlockState());
			}
			if (cx == 0 && cz == 0 && hash(S, i, 244, 0) < 0.4f) P.set(x, top + h + 1, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ main entrance gate (south)

	private static void gate(SkyGeo.Painter P, int x, int z, int dx, int dz, int top) {
		if (dz < 66 || dz > 67) return;
		int ax = Math.abs(dx);
		if (ax >= 5 && ax <= 6) { // gate columns
			for (int i = 1; i <= 16; i++) {
				BlockState s = i <= 2 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState() : i == 16 ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState()
						: ModBlocks.COLUMN_SHAFT.defaultBlockState();
				P.set(x, top + i, z, s);
			}
		}
		if (ax <= 6) { // arch over the entrance
			for (int y = top + 11; y <= top + 18; y++) {
				double rr = Math.hypot(dx, y - (top + 11));
				if (rr >= 4.6 && rr <= 6.4 && hash(S, x, y, z) > 0.04) {
					P.set(x, y, z, dx == 0 && y == top + 17 ? ModBlocks.CHISELED_SKY_MARBLE.defaultBlockState() : ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
				}
			}
			if (ax == 3 && dz == 66) {
				P.set(x, top + 15, z, ModBlocks.GOLD_CHAIN.defaultBlockState());
				P.set(x, top + 14, z, ModBlocks.GOLD_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
			}
		}
		if (ax >= 7 && ax <= 16) { // ruined wings
			int h = vn(S + 21, dx * 0.35, 7) < 0.4 ? 1 : 2 + (int) (vn(S + 22, dx * 0.3, 3) * 5);
			if (hash(S, dx, 33, 0) < 0.12) h = 0;
			for (int i = 1; i <= h; i++) P.set(x, top + i, z, i == h ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB.defaultBlockState() : hash(S, x, i, z) < 0.3 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS.defaultBlockState() : ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState());
			if (h > 3 && hash(S, dx, 34, 0) < 0.4) P.setIfAir(x, top + h, z + 1, SkyGeo.vineToward(0, -1));
		}
	}

	/** Lantern posts along the entrance path. */
	private static boolean gateDecor(SkyGeo.Painter P, int x, int z, int dx, int dz, int top) {
		if (false) {
			P.set(x, top + 1, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
			P.set(x, top + 2, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
			P.set(x, top + 3, z, ModBlocks.GOLD_LANTERN.defaultBlockState());
			return true;
		}
		return Math.abs(dx) <= 2 && dz > 58; // the path stays clear
	}

	// ------------------------------------------------------------------ ruin fragments with chests

	private static boolean insideRuin(int dx, int dz) {
		for (int[] r : RUINS) if (Math.abs(dx - r[0]) <= 5 && Math.abs(dz - r[1]) <= 5) return true;
		return false;
	}

	private static void ruins(SkyGeo.Painter P, RandomSource random, int x, int z, int dx, int dz, int top) {
		for (int i = 0; i < RUINS.length; i++) {
			int rx = dx - RUINS[i][0], rz = dz - RUINS[i][1];
			if (Math.abs(rx) > 5 || Math.abs(rz) > 5) continue;
			Direction door = SkyGeo.dirOf(-RUINS[i][0], -RUINS[i][1]); // the open front faces the arena
			int sx = door.getStepX(), sz = door.getStepZ();
			int a = rx * sx + rz * sz, b = -rx * sz + rz * sx; // a: towards the arena, b: sideways
			Direction towardPlus = SkyGeo.dirOf(-sz, sx); // world direction of +b
			hall(P, random, x, z, a, b, i, door, towardPlus, top);
			return;
		}
	}

	/** Roofed temple hall (9x7) with corner columns, arched windows, gabled roof, partly collapsed and overgrown. */
	static void hall(SkyGeo.Painter P, RandomSource random, int x, int z, int a, int b, int idx, Direction door, Direction plusB, int top) {
		int aa = Math.abs(a), ab = Math.abs(b);
		BlockState brick = ModBlocks.SKY_MARBLE_BRICKS.defaultBlockState();
		final int H = 7;
		if (a == 0 && b == 0) {
			if (idx % 2 == 0) { P.container(x, top + 1, z, SkyGeo.chest(door), random, CelestialRuins.CHEST_LOOT); return; }
			P.set(x, top + 1, z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 4).setValue(CandleBlock.LIT, true));
			return;
		}
		if (aa == 5 || ab == 4) { // ivy curtains on the outside of the walls
			if (a == 5 && ab <= 1 || aa == 5 && ab > 3 || ab == 4 && aa > 4) return;
			Direction t = aa == 5 ? (a > 0 ? door.getOpposite() : door) : (b > 0 ? plusB.getOpposite() : plusB);
			for (int y = 2; y <= 7; y++) if (hash(S, x, y + 60, z) < 0.62 - 0.05 * y) P.setIfAir(x, top + y, z, SkyGeo.vineToward(t.getStepX(), t.getStepZ()));
			return;
		}
		boolean wall = aa == 4 || ab == 3;
		if (aa <= 4 && ab <= 3 && wall) {
			boolean corner = aa == 4 && ab == 3;
			boolean entrance = a == 4 && ab <= 1;
			float w = hash(S, x, 90 + idx, z);
			int h = corner ? H + 1 : H;
			if (vn(S + 9 + idx, x * 0.45, z * 0.45) < 0.3) h = 2 + (int) (w * 4); // collapsed section
			for (int y = 1; y <= h; y++) {
				if (entrance && y <= 4) continue;
				boolean window = !corner && !entrance && y >= 3 && y <= 5 && (a == -4 ? ab == 1 : (ab == 3 && (aa == 2 || a == 0)));
				if (window) { if (y == 5) P.set(x, top + y, z, SkyGeo.stairs(ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState(), door).setValue(net.minecraft.world.level.block.StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP)); continue; }
				BlockState s = corner ? (y == 1 ? ModBlocks.COLUMN_BASE.defaultBlockState() : y >= H ? ModBlocks.COLUMN_CAPITAL.defaultBlockState() : ModBlocks.COLUMN_SHAFT.defaultBlockState())
						: y == 1 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState()
						: y == 5 && entrance ? ModBlocks.GILDED_SKY_MARBLE_BRICKS.defaultBlockState()
						: y == H ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState()
						: hash(S, x, y + 7 * idx, z) < 0.22 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState()
						: hash(S, x, y, z + idx) < 0.15 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS.defaultBlockState() : brick;
				P.set(x, top + y, z, s);
			}
			return;
		}
		if (aa <= 4 && ab <= 3) { // interior: roof, moss, a hanging lantern
			if (a == 0 && ab == 2 && hash(S, idx, 98, 0) < 0.6) { P.set(x, top + H - 1, z, ModBlocks.GOLD_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true)); }
		}
		// gabled roof over the interior and the wall tops: ridge along a at b == 0
		if (aa <= 4 && ab <= 3) {
			boolean broken = vn(S + 31 + idx, x * 0.35, z * 0.35) > 0.62;
			int ry = H + 1 + (3 - ab);
			if (broken) {
				if (hash(S, x, 97, z) < 0.5) P.setIfAir(x, top + ry, z, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
			} else {
				P.set(x, top + ry, z, ab == 0 ? ModBlocks.POLISHED_SKY_MARBLE.defaultBlockState()
						: hash(S, x, 96, z) < 0.3 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, b < 0 ? plusB : plusB.getOpposite())
						: ModBlocks.SKY_MARBLE_BRICKS_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, b < 0 ? plusB : plusB.getOpposite()));
				if (hash(S, x, 95, z) < 0.25) P.setIfAir(x, top + ry + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
			}
			if (hash(S, x, 94, z) < 0.04) P.setIfAir(x, top + 1, z, Blocks.COBWEB.defaultBlockState());
		}
	}

	private static net.minecraft.world.level.block.state.properties.BooleanProperty vineSide(Direction plusB, int b) {
		Direction d = b > 0 ? plusB.getOpposite() : plusB; // face towards the wall from outside is handled by placement; this picks the attached side
		return switch (d) { case NORTH -> net.minecraft.world.level.block.VineBlock.NORTH; case SOUTH -> net.minecraft.world.level.block.VineBlock.SOUTH; case EAST -> net.minecraft.world.level.block.VineBlock.EAST; default -> net.minecraft.world.level.block.VineBlock.WEST; };
	}

	// ------------------------------------------------------------------ vegetation

	/** logsOnly: the column belongs to the temple rim or an outer column, so it only carries trunks of rim trees standing nearby. */
	private static boolean tree(SkyGeo.Painter P, SkyIsland isl, int x, int z, int dx, int dz, double d, int top, boolean logsOnly) {
		if (d < 60.5 || d > 72) return false;
		int ox = x - dx, oz = z - dz; // island centre in world space
		// above() reaches tree() (full or logs-only) for every column on the rock from d 60.5 out, so a trunk is only cut off the rock
		java.util.function.BiPredicate<Integer, Integer> painted = (wx, wz) -> isl.inside(wx, wz) && Math.hypot(wx - ox, wz - oz) >= 60.5;
		boolean any = false; // every tree reaching this column paints here, not only the first: else its neighbour's trunk breaks off
		int bcx = Math.floorDiv(dx, 17), bcz = Math.floorDiv(dz, 17);
		for (int ci = bcx - 1; ci <= bcx + 1; ci++) for (int cj = bcz - 1; cj <= bcz + 1; cj++) { // ancient giants around the rim
			if (hash(S, ci, 161, cj) > 0.62) continue;
			int tx = ci * 17 + 2 + (int) (hash(S, ci, 162, cj) * 13), tz = cj * 17 + 2 + (int) (hash(S, ci, 163, cj) * 13);
			double td = Math.hypot(tx, tz);
			if (td < 61 || td > 69 || Math.abs(tx) < 10 && tz > 0 || insideRuin(tx, tz) || Math.abs(tx - dx) > 16 || Math.abs(tz - dz) > 16) continue;
			int h = 15 + (int) (hash(S, ci, 164, cj) * 6);
			long ts = S + ci * 53 + cj * 7;
			long fs = SkyGeo.fitSeed(ox + tx, oz + tz, h, ts, true, painted, painted);
			if (fs == SkyGeo.NO_FIT) continue;
			any |= SkyGeo.tree(P, x, z, ox + tx, oz + tz, top, h, fs, true, logsOnly, painted);
		}
		int cxm = Math.floorDiv(dx, 11), czm = Math.floorDiv(dz, 11);
		for (int ci = cxm - 1; ci <= cxm + 1; ci++) {
			for (int cj = czm - 1; cj <= czm + 1; cj++) {
				if (hash(S, ci, 61, cj) > 0.45) continue;
				int tx = ci * 11 + 1 + (int) (hash(S, ci, 62, cj) * 9), tz = cj * 11 + 1 + (int) (hash(S, ci, 63, cj) * 9);
				double td = Math.hypot(tx, tz);
				if (td < 61.5 || td > 70 || Math.abs(tx) < 8 && tz > 0 || insideRuin(tx, tz) || insideRuin(tx + 2, tz + 2) || insideRuin(tx - 2, tz - 2)
						|| Math.abs(tx - dx) > 9 || Math.abs(tz - dz) > 9) continue;
				int h = 8 + (int) (hash(S, ci, 64, cj) * 5);
				long ts = S + ci * 31 + cj;
				long fs = SkyGeo.fitSeed(ox + tx, oz + tz, h, ts, false, painted, painted);
				if (fs == SkyGeo.NO_FIT) continue;
				any |= SkyGeo.tree(P, x, z, ox + tx, oz + tz, top, h, fs, false, logsOnly, painted);
			}
		}
		return any;
	}

	private static void plant(SkyGeo.Painter P, int x, int z, int top) {
		float r = hash(S, x, 2, z);
		BlockState s = r < 0.10 ? Blocks.SHORT_GRASS.defaultBlockState() : r < 0.13 ? Blocks.FERN.defaultBlockState()
				: r < 0.145 ? Blocks.POPPY.defaultBlockState() : r < 0.16 ? Blocks.AZURE_BLUET.defaultBlockState() : r < 0.17 ? Blocks.DANDELION.defaultBlockState()
				: r < 0.185 ? Blocks.FLOWERING_AZALEA.defaultBlockState() : r < 0.20 ? Blocks.AZALEA.defaultBlockState()
				: r < 0.23 ? Blocks.MOSS_CARPET.defaultBlockState() : r < 0.245 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : null;
		if (s != null) P.set(x, top + 1, z, s);
	}

	/** Hidden barrel in the underside of the main island, under a hole in the rock. */
	public static boolean barrelColumn(int dx, int dz) {
		return dx == 6 && dz == 3;
	}

	public static BlockState barrel() {
		return Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.DOWN);
	}
}
