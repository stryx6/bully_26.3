package net.kraftattacke.bully.worldgen.sky;

import net.kraftattacke.bully.block.ModBlocks;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.hash;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.vn;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One floating island: either the fixed core (def == null) or a module instance with its own placement, rotation and mirroring.
 * Handles the rock body (shape, underside, stalactites, waterfall) and hands the surface to SkyCore / SkyModules.
 */
public final class SkyIsland {
	public final int id, cx, cz, topY;
	public final SkyModules.Def def; // null = core
	public final int rot;             // quarter turns, local -> world
	public final boolean mirror;      // mirrored in local x before rotating
	public final long vs;             // variant seed (decor, materials)
	public final long rockSeed;
	public final double r;
	public final int depth;
	public final int variant;         // 0 light, 1 grey, 2 dark palette
	public final List<int[]> usedAnchors = new ArrayList<>(); // local anchor coords that carry a bridge
	/** Waterfall source column and outward direction, or null. */
	public int[] waterfall;

	public SkyIsland(int id, int cx, int cz, int topY, SkyModules.Def def, int rot, boolean mirror, long pieceSeed) {
		this(id, cx, cz, topY, def, rot, mirror, pieceSeed, -1);
	}

	/** {@code variant >= 0} forces the stone palette (template export), -1 derives it from the seed. */
	public SkyIsland(int id, int cx, int cz, int topY, SkyModules.Def def, int rot, boolean mirror, long pieceSeed, int variant) {
		this.id = id; this.cx = cx; this.cz = cz; this.topY = topY; this.def = def; this.rot = rot; this.mirror = mirror;
		this.vs = SkyGeo.sub(pieceSeed, SkyGeo.CH_DECO * 131 + id);
		this.rockSeed = SkyGeo.sub(pieceSeed, SkyGeo.CH_ROCK * 131 + id);
		this.r = def == null ? SkyParams.MAIN_R : def.radius();
		this.depth = def == null ? SkyParams.MAIN_DEPTH : def.depth();
		this.variant = def == null ? 0 : variant >= 0 ? variant : (int) (SkyGeo.hash(SkyGeo.sub(pieceSeed, SkyGeo.CH_MAT), id, 1, 1) * 3);
		if (def != null) buildRock();
	}

	// ------------------------------------------------------------------ module rock body
	// A thick grassy "plate" with an overhanging lip, under it one leaning main spike plus 2-4 smaller hanging spikes with ridged,
	// jagged sides, and 1-3 small rocks floating next to the island. Everything is a pure function of the position (chunk-safe).

	/** Hanging rock spike: top centre offset from the island centre, top radius, length, tip drift and ridge phase. */
	private record Lobe(double ox, double oz, double rad, double len, double tx, double tz, double ph) {
	}

	private Lobe[] lobes = new Lobe[0];
	private double[][] sats = new double[0][]; // x, z offset, y offset below the top, radius

	private void buildRock() {
		long s = rockSeed;
		int n = 3 + (int) (hash(s, 1, 2, 3) * 3);
		lobes = new Lobe[n];
		double a0 = hash(s, 4, 5, 6) * Math.PI * 2;
		lobes[0] = new Lobe((hash(s, 7, 0, 0) - 0.5) * 0.3 * r, (hash(s, 8, 0, 0) - 0.5) * 0.3 * r, r * 0.64, depth * (0.95 + 0.25 * hash(s, 9, 0, 0)),
				Math.cos(a0) * r * 0.32, Math.sin(a0) * r * 0.32, hash(s, 10, 0, 0) * 6.28);
		for (int i = 1; i < n; i++) {
			double a = a0 + i * Math.PI * 2 / (n - 1) + (hash(s, i, 11, 0) - 0.5) * 1.2;
			double rad = r * (0.2 + 0.15 * hash(s, i, 13, 0));
			double dist = Math.min(r * (0.38 + 0.22 * hash(s, i, 12, 0)), r * 0.82 - rad);
			double tilt = r * (0.08 + 0.16 * hash(s, i, 15, 0));
			lobes[i] = new Lobe(Math.cos(a) * dist, Math.sin(a) * dist, rad, depth * (0.3 + 0.4 * hash(s, i, 14, 0)), Math.cos(a) * tilt, Math.sin(a) * tilt,
					hash(s, i, 16, 0) * 6.28);
		}
		int ns = 1 + (int) (hash(s, 20, 0, 0) * 3);
		sats = new double[ns][];
		for (int i = 0; i < ns; i++) {
			double a = hash(s, i, 21, 0) * Math.PI * 2, rad = 1.6 + hash(s, i, 22, 0) * Math.min(2.2, r * 0.2);
			double dist = Math.min(r * 1.4 - rad, r * 1.12 + rad + 1.5);
			sats[i] = new double[] { Math.cos(a) * dist, Math.sin(a) * dist, 3 + hash(s, i, 23, 0) * depth * 0.35, rad };
		}
	}

	/** Satellite rocks stay out of bridge and waterfall directions. */
	private boolean satAllowed(double[] s) {
		double a = Math.atan2(s[1], s[0]);
		for (int[] u : usedAnchors) {
			int[] w = toWorld(u[0], u[1]);
			if (angDiff(a, Math.atan2(w[1], w[0])) < 0.6) return false;
		}
		return waterfall == null || angDiff(a, Math.atan2(waterfall[3], waterfall[2])) > 0.6;
	}

	private static double angDiff(double a, double b) {
		double d = Math.abs(a - b) % (Math.PI * 2);
		return d > Math.PI ? Math.PI * 2 - d : d;
	}

	/** Solid rock of a module island at a world position. */
	boolean rock(int x, int y, int z) {
		if (y > topY) return false;
		if (waterfall != null && x == waterfall[0] + waterfall[2] && z == waterfall[1] + waterfall[3]) return false; // free fall line
		int dx = x - cx, dz = z - cz, k = topY - y;
		double d = Math.hypot(dx, dz), re = rEff(x, z);
		if (d < re) {
			double f = 1 - d / re;
			int plate = 2 + (int) (Math.min(1, f * 3) * 2 + vn(rockSeed + 21, x * 0.3, z * 0.3) * 2.5); // thin lip at the rim
			int bowl = (int) (depth * 0.4 * Math.pow(f, 0.8)); // the whole underside tapers inward like a bowl
			if (k <= Math.max(plate, bowl)) return true;
		}
		for (Lobe L : lobes) {
			double t = (k - 2) / L.len();
			if (t < 0 || t > 1) continue;
			double e = Math.pow(t, 1.4);
			double lx = dx - L.ox() - L.tx() * e, lz = dz - L.oz() - L.tz() * e;
			double a = Math.atan2(lz, lx);
			double rid = 0.84 + 0.11 * Math.sin(5 * a + L.ph()) + 0.07 * Math.sin(11 * a + 2 * L.ph()); // vertical ridges
			double jag = (hash(rockSeed, Math.floorDiv(x, 2), Math.floorDiv(y, 3), Math.floorDiv(z, 2)) - 0.5) * 1.4; // shard steps
			double R = L.rad() * Math.pow(1 - t, 0.75) * rid + jag;
			if (lx * lx + lz * lz < R * R) return true;
		}
		for (double[] s : sats) {
			double ex = dx - s[0], ez = dz - s[1], ey = (topY - s[2]) - y;
			double ry = ey > 0 ? s[3] * 0.55 : s[3] * 1.7; // flat top, pointed bottom
			double q = (ex * ex + ez * ez) / (s[3] * s[3]) + ey * ey / (ry * ry);
			if (q < 1 + (hash(rockSeed, x, y + 77, z) - 0.5) * 0.35 && satAllowed(s)) return true;
		}
		return false;
	}

	private BlockState rockBlock(int x, int y, int z, int k, boolean exposed) {
		float n = vn(rockSeed + 31, x * 0.16 + y * 0.05, z * 0.16 - y * 0.04), h = hash(rockSeed, x, y, z);
		double band = k + (vn(rockSeed + 32, x * 0.11, z * 0.11) - 0.5) * 6 + variant * 2.5;
		if (k <= 2 + (n > 0.6 ? 1 : 0)) { // soil layer, rock noses break through it on the cliff face
			if (exposed) { // the visible lip is green and rocky, never a bare dirt band
				if (n > 0.6) return blk(h < 0.5 ? ModBlocks.SKY_ROCK : ModBlocks.SKY_ROCK_MOSSY);
				if (k == 0) return blk(h < 0.6 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK);
				// grass block sides read as a brown dirt band, so the cliff lip below the top is moss and mossy rock
				if (k <= 2) return blk(h < 0.5 ? Blocks.MOSS_BLOCK : ModBlocks.SKY_ROCK_MOSSY);
				return blk(h < 0.5 ? ModBlocks.SKY_ROCK : ModBlocks.SKY_ROCK_MOSSY);
			}
			return blk(h < 0.18 ? Blocks.COARSE_DIRT : h < 0.3 ? Blocks.ROOTED_DIRT : k == 3 && h < 0.45 ? ModBlocks.ROOT_ROCK : Blocks.DIRT);
		}
		if (exposed && k < 10 && vn(rockSeed + 33, x * 0.2 + y * 0.09, z * 0.2) > 0.6) // moss runs down the cliff in tongues
			return blk(h < 0.45 ? Blocks.MOSS_BLOCK : ModBlocks.SKY_ROCK_MOSSY);
		if (Math.floorMod((int) Math.floor(band), 11) == 6 && n > 0.32) return blk(h < 0.7 ? Blocks.CALCITE : Blocks.DRIPSTONE_BLOCK); // light strata line
		if (band < 9) return blk(n < 0.35 ? ModBlocks.SKY_ROCK : n < 0.58 ? Blocks.STONE : n < 0.78 ? Blocks.ANDESITE : h < 0.5 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE);
		if (band < 18) return blk(n < 0.3 ? Blocks.ANDESITE : n < 0.55 ? Blocks.STONE : n < 0.8 ? Blocks.TUFF : ModBlocks.SKY_ROCK);
		if (band < 27) return blk(n < 0.4 ? Blocks.TUFF : n < 0.75 ? Blocks.DEEPSLATE : Blocks.COBBLED_DEEPSLATE);
		return blk(n < 0.5 ? Blocks.DEEPSLATE : n < 0.8 ? Blocks.DRIPSTONE_BLOCK : Blocks.TUFF);
	}

	private static BlockState blk(net.minecraft.world.level.block.Block b) {
		return b.defaultBlockState();
	}

	/** Hanging growth under the rock: own ivy, glow-berry vines, roots (shared helper). */
	private void hangMod(SkyGeo.Painter P, int x, int y, int z, int len) {
		if (hash(rockSeed, x, 51, z) < 0.4f) {
			for (int i = 1; i <= Math.min(len, 4); i++) P.setIfAir(x, y - i, z, blk(ModBlocks.HANGING_IVY));
			return;
		}
		SkyGeo.hang(P, x, y, z, len);
	}

	private void moduleColumn(SkyGeo.Painter P, RandomSource random, int x, int z, SkyParams.Cfg cfg) {
		int dx = x - cx, dz = z - cz;
		if (waterfall != null && cfg.waterfalls() && x - waterfall[2] == waterfall[0] && z - waterfall[3] == waterfall[1]) { // the fall itself
			P.set(x, topY + 1, z, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1));
			for (int y = topY; y > topY - FALL; y--) P.setIfAir(x, y, z, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
			return;
		}
		double d = Math.hypot(dx, dz);
		boolean onTop = d < rEff(x, z);
		int[] loc = toLocal(dx, dz);
		SkyModules.Ctx c = new SkyModules.Ctx(P, this, random, x, z, loc[0], loc[1], d, cfg);
		int lowest = topY - (int) (depth * 1.25) - 6;
		boolean above = false; // rock at y+1
		for (int y = topY; y >= lowest; y--) {
			boolean s = rock(x, y, z);
			int k = topY - y;
			if (s) {
				BlockState b;
				if (!above && onTop && k == 0) b = SkyModules.ground(c);
				else if (!above) { // top of a satellite or of a spike poking out under the lip
					b = k <= 8 ? blk(hash(rockSeed, x, y, z) < 0.6 ? Blocks.GRASS_BLOCK : Blocks.MOSS_BLOCK) : blk(ModBlocks.SKY_ROCK_MOSSY);
					if (k <= 8 && hash(rockSeed, x, y + 1, z) < 0.35) P.setIfAir(x, y + 1, z, blk(hash(rockSeed, z, y, x) < 0.5 ? ModBlocks.SKY_FERN : Blocks.SHORT_GRASS));
				} else {
					boolean exposed = !rock(x + 1, y, z) || !rock(x - 1, y, z) || !rock(x, y, z + 1) || !rock(x, y, z - 1);
					b = rockBlock(x, y, z, k, exposed);
				}
				P.set(x, y, z, b);
			} else if (above && k >= 3) { // underside of a rock run: dripstone at the deep tips, hanging growth in clusters elsewhere
				float cl = vn(rockSeed + 40, x * 0.22, z * 0.22), h = hash(rockSeed, x, y, z + 3);
				if (k > depth * 0.55 && h < 0.3) {
					boolean two = h < 0.12;
					var drip = Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN);
					P.setIfAir(x, y, z, drip);
					if (two) P.setIfAir(x, y - 1, z, drip);
				} else if (cl > 0.5 && h < 0.75) hangMod(P, x, y + 1, z, 1 + (int) ((cl - 0.5) * 18 * hash(rockSeed, z, 52, x)));
			} else if (!above && k >= 1 && k < 20) { // vine streaks on the cliff faces
				float st = vn(rockSeed + 41, x * 0.35, z * 0.35);
				if (st > 0.57 && k <= 2 + vn(rockSeed + 42, x * 0.2, z * 0.2) * 18) {
					int[][] N = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
					for (int[] o : N) if (rock(x + o[0], y, z + o[1])) {
						P.setIfAir(x, y, z, SkyGeo.vineToward(o[0], o[1]));
						break;
					}
				}
			}
			above = s;
		}
		if (onTop) {
			if (pathDist(loc[0], loc[1]) > 1.6) { if (!SkyParams.ISLAND_TEMPLATES) SkyModules.decor(c, topY); } // else: IslandTemplatePiece
			else P.setIfAir(x, topY + 1, z, Blocks.MOSS_CARPET.defaultBlockState()); // keep bridge paths clear
		}
		if (waterfall != null && cfg.waterfalls()) waterfallBasin(P, x, z, topY);
	}

	/** Template export: ground block plus surface decor of one top column, ignoring bridge paths and the template switch. */
	public void decorColumn(SkyGeo.Painter P, RandomSource random, int x, int z, SkyParams.Cfg cfg) {
		if (core() || !inside(x, z)) return;
		int dx = x - cx, dz = z - cz;
		int[] loc = toLocal(dx, dz);
		SkyModules.Ctx c = new SkyModules.Ctx(P, this, random, x, z, loc[0], loc[1], Math.hypot(dx, dz), cfg);
		P.set(x, topY, z, SkyModules.ground(c));
		SkyModules.decor(c, topY);
	}

	public boolean core() {
		return def == null;
	}

	/** Noisy island radius at a world column (non-round contours). */
	public double rEff(int x, int z) {
		if (def == null) return r * (0.97 + 0.13 * vn(SkyGeo.CORE_SEED + 5, x * 0.045, z * 0.045));
		double ang = SkyGeo.angle(x - cx, z - cz);
		double lobes = 1 + 0.17 * Math.sin(2 * ang + (rockSeed & 7)) + 0.08 * Math.sin(3 * ang + ((rockSeed >> 3) & 7));
		return r * (0.78 + 0.32 * vn(rockSeed, x * 0.09, z * 0.09)) * lobes;
	}

	public boolean inside(int x, int z) {
		return Math.hypot(x - cx, z - cz) < rEff(x, z);
	}

	// local (module) frame: +z is the front. world = rotate(mirror(local))
	public int[] toLocal(int dx, int dz) {
		int x = dx, z = dz;
		for (int i = 0; i < rot; i++) {
			int t = x;
			x = z;
			z = -t;
		}
		return new int[] { mirror ? -x : x, z };
	}

	public int[] toWorld(int lx, int lz) {
		int x = mirror ? -lx : lx, z = lz;
		for (int i = 0; i < rot; i++) {
			int t = x;
			x = -z;
			z = t;
		}
		return new int[] { x, z };
	}

	public Direction worldDir(int ldx, int ldz) {
		int[] w = toWorld(ldx, ldz);
		return SkyGeo.dirOf(w[0], w[1]);
	}

	/** Distance of a local point to the paths that run from the centre to bridge anchors (these stay free of decor). */
	public double pathDist(int lx, int lz) {
		double best = 99;
		for (int[] a : usedAnchors) {
			double len2 = a[0] * a[0] + a[1] * a[1];
			double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, (lx * a[0] + lz * a[1]) / len2));
			best = Math.min(best, Math.hypot(lx - a[0] * t, lz - a[1] * t));
		}
		return best;
	}

	public int[] anchorWorld(int[] a) {
		int[] w = toWorld(a[0], a[1]);
		return new int[] { cx + w[0], cz + w[1] };
	}

	/** Picks the waterfall column: walk from the centre along a cardinal direction to the last inside column. */
	public void planWaterfall(int dirIdx) {
		Direction d = Direction.from2DDataValue(dirIdx);
		int x = cx, z = cz;
		for (int i = 0; i < 80 && inside(x + d.getStepX(), z + d.getStepZ()); i++) {
			x += d.getStepX();
			z += d.getStepZ();
		}
		waterfall = new int[] { x, z, d.getStepX(), d.getStepZ() };
	}

	/** The waterfall falls freely into the void below the island. */
	private static final int FALL = 30;

	/**
	 * Main island underside: a shallow, uneven shell plus four off-centre spurs of different length and width, so it reads as one broken
	 * rock mass instead of a cone. Pure function of the position (chunk-safe).
	 */
	private double coreDepth(int x, int z, double f) {
		double raw = depth * 0.2 * Math.pow(f, 0.6) * (0.7 + 0.6 * vn(rockSeed + 6, x * 0.05, z * 0.05));
		for (int i = 0; i < 4; i++) {
			double a = hash(rockSeed, i, 31, 0) * Math.PI * 2;
			double dist = r * (0.1 + 0.42 * hash(rockSeed, i, 32, 0));
			double rad = r * (i == 0 ? 0.36 : 0.15 + 0.12 * hash(rockSeed, i, 33, 0));
			double len = depth * (i == 0 ? 1.0 : 0.4 + 0.4 * hash(rockSeed, i, 34, 0));
			double ex = x - (cx + Math.cos(a) * dist), ez = z - (cz + Math.sin(a) * dist);
			double d = Math.hypot(ex, ez);
			double rr = rad * (0.82 + 0.18 * Math.sin(5 * Math.atan2(ez, ex) + i * 2.1)); // ridged, not round
			if (d < rr) raw = Math.max(raw, len * Math.pow(1 - d / rr, i == 0 ? 0.9 : 1.3));
		}
		return raw + (hash(rockSeed, Math.floorDiv(x, 2), 5, Math.floorDiv(z, 2)) - 0.5) * 3; // chunky steps
	}

	public void column(SkyGeo.Painter P, RandomSource random, int x, int z, SkyParams.Cfg cfg) {
		if (!core()) {
			moduleColumn(P, random, x, z, cfg);
			return;
		}
		int dx = x - cx, dz = z - cz;
		if (waterfall != null && cfg.waterfalls()) {
			int ox = x - waterfall[2], oz = z - waterfall[3];
			if (ox == waterfall[0] && oz == waterfall[1]) { // the fall itself: one column outside the rim
				BlockState flow = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 1);
				BlockState fall = Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
				P.set(x, topY + 1, z, flow);
				for (int y = topY; y > topY - FALL; y--) P.setIfAir(x, y, z, fall);
				return;
			}
		}
		double d = Math.hypot(dx, dz), re = rEff(x, z);
		if (d >= re) return;
		double f = 1 - d / re;
		int top = topY;
		double raw = coreDepth(x, z, f) + vn(rockSeed + 3, x * 0.2, z * 0.2) * 3;
		if (vn(rockSeed + 4, x * 0.07, z * 0.07) > 0.5) raw = Math.round(raw / 3.0) * 3.0; // terraced rock faces
		int bottom = top - Math.max(2, (int) Math.round(raw));
		boolean stal = f < 0.6 && hash(rockSeed, x, 0, z) < 0.05;
		if (stal) bottom -= 3 + (int) (hash(rockSeed, x, 9, z) * (core() ? 8 : 6));
		int[] loc = core() ? new int[] { dx, dz } : toLocal(dx, dz);
		SkyModules.Ctx c = core() ? null : new SkyModules.Ctx(P, this, random, x, z, loc[0], loc[1], d, cfg);
		for (int y = bottom; y <= top; y++) {
			int depthBelow = top - y;
			BlockState s;
			if (depthBelow == 0) s = core() ? SkyCore.ground(x, z, dx, dz, d) : SkyModules.ground(c);
			else if (depthBelow <= 3 && f > 0.14) s = hash(rockSeed, x, y, z) < 0.15 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.DIRT.defaultBlockState();
			else if (depthBelow <= 5 && f <= 0.14) { // rim: moss and mossy rock instead of bare dirt
				float h = hash(rockSeed, x, y, z);
				s = h < 0.4 ? ModBlocks.SKY_ROCK_MOSSY.defaultBlockState() : h < 0.75 ? ModBlocks.SKY_ROCK.defaultBlockState() : ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState();
			}
			else {
				float r = hash(rockSeed, x, y, z), n = vn(rockSeed + 11, x * 0.2 + y * 0.1, z * 0.2);
				if (y - bottom < 8 && n > 0.55) s = r < 0.5 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
				else s = r < 0.45 ? Blocks.STONE.defaultBlockState() : r < 0.65 ? Blocks.COBBLESTONE.defaultBlockState()
						: r < 0.78 ? Blocks.ANDESITE.defaultBlockState() : r < 0.9 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.TUFF.defaultBlockState();
			}
			P.set(x, y, z, s);
		}
		if (stal || (f < 0.7 && hash(rockSeed, z, 14, x) < 0.04)) {
			P.set(x, bottom - 1, z, Blocks.POINTED_DRIPSTONE.defaultBlockState().setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN));
		} else if (f < 0.3 && hash(rockSeed, x, 1, z) < 0.4) {
			int len = 2 + (int) (hash(rockSeed, z, 2, x) * 9);
			SkyGeo.hang(P, x, bottom, z, len);
		}
		if (f < 0.12 && hash(rockSeed, x, 3, z) < 0.55) { // curtains of vines down the rim and cliff face
			int len = 3 + (int) (hash(rockSeed, z, 4, x) * 12);
			SkyGeo.hang(P, x, bottom, z, len);
		}
		if (core() && SkyCore.barrelColumn(dx, dz)) { // hidden barrel in the underside
			P.set(x, bottom, z, Blocks.AIR.defaultBlockState());
			P.set(x, bottom + 1, z, Blocks.AIR.defaultBlockState());
			P.container(x, bottom + 2, z, SkyCore.barrel(), random, net.kraftattacke.bully.worldgen.CelestialRuins.BARREL_LOOT);
		}
		if (core()) { if (!SkyParams.USE_TEMPLATE) SkyCore.above(P, this, random, x, z, dx, dz, d, top); }
		else if (pathDist(loc[0], loc[1]) > 1.6) SkyModules.decor(c, top);
		else P.setIfAir(x, top + 1, z, Blocks.MOSS_CARPET.defaultBlockState()); // keep bridge paths clear
		if (waterfall != null && cfg.waterfalls()) waterfallBasin(P, x, z, top);
	}

	/** Source on the rim, walled in on the three inner sides so the water only runs over the edge. */
	private void waterfallBasin(SkyGeo.Painter P, int x, int z, int top) {
		int sx = waterfall[0], sz = waterfall[1], ox = waterfall[2], oz = waterfall[3];
		if (x == sx && z == sz) P.set(x, top + 1, z, Blocks.WATER.defaultBlockState());
		else if (x == sx - ox && z == sz - oz || (Math.abs(x - sx) + Math.abs(z - sz) == 1 && !(x == sx + ox && z == sz + oz))) {
			P.set(x, top + 1, z, ModBlocks.MOSSY_SKY_MARBLE_BRICKS.defaultBlockState());
			P.set(x, top + 2, z, Blocks.AIR.defaultBlockState());
		}
	}
}
