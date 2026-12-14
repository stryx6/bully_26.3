package net.kraftattacke.bully.worldgen.sky;

import net.kraftattacke.bully.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Shared helpers of the Himmelruine generator: seeded hashing/noise, a block painter and small block recipes. */
public final class SkyGeo {
	private SkyGeo() {
	}

	// independent random channels (same seed + config => same structure; each concern has its own stream)
	public static final long CH_MODULE = 0x11, CH_POS = 0x22, CH_ROT = 0x33, CH_BRIDGE = 0x44, CH_ROCK = 0x55, CH_VEG = 0x66, CH_DECO = 0x77, CH_MAT = 0x88;
	/** The core never depends on the world/structure seed: it is built from this constant only. */
	public static final long CORE_SEED = 0x5E4A41DL;

	public static long sub(long seed, long channel) {
		long v = seed ^ (channel * 0x9E3779B97F4A7C15L);
		v ^= v >>> 31;
		v *= 0xBF58476D1CE4E5B9L;
		return v ^ (v >>> 29);
	}

	public static float hash(long seed, int x, int y, int z) {
		long v = seed ^ (x * 341873128712L) ^ (y * 132897987541L) ^ (z * 42317861L);
		v *= 0x9E3779B97F4A7C15L;
		v ^= v >>> 29;
		v *= 0xBF58476D1CE4E5B9L;
		v ^= v >>> 32;
		return (v & 0xFFFFFF) / 16777216f;
	}

	/** Smooth value noise, 0..1. */
	public static float vn(long seed, double x, double z) {
		int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
		float fx = (float) (x - x0), fz = (float) (z - z0);
		fx = fx * fx * (3 - 2 * fx);
		fz = fz * fz * (3 - 2 * fz);
		float a = hash(seed, x0, 0, z0), b = hash(seed, x0 + 1, 0, z0), c = hash(seed, x0, 0, z0 + 1), e = hash(seed, x0 + 1, 0, z0 + 1);
		return (a + (b - a) * fx) * (1 - fz) + (c + (e - c) * fx) * fz;
	}

	public static double angle(double dx, double dz) {
		double a = Math.atan2(dz, dx);
		return a < 0 ? a + Math.PI * 2 : a;
	}

	/** Writes blocks into the level; every write is guarded by ensureCanWrite. */
	public static final class Painter {
		public final WorldGenLevel level;
		private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

		public Painter(WorldGenLevel level) {
			this.level = level;
		}

		public void set(int x, int y, int z, BlockState s) {
			p.set(x, y, z);
			if (level.ensureCanWrite(p)) place(s);
		}

		public void setIfAir(int x, int y, int z, BlockState s) {
			p.set(x, y, z);
			if (level.ensureCanWrite(p) && level.isEmptyBlock(p)) place(s);
		}

		private void place(BlockState s) {
			// decided before placing: a second setBlock here would knock off neighbouring plants
			if (s.is(ModBlocks.SKY_ROCK) || s.is(ModBlocks.SKY_ROCK_MOSSY)) {
				BlockState above = level.getBlockState(p.above());
				if (above.is(ModBlocks.SKY_ROCK)) s = ModBlocks.SKY_ROCK.defaultBlockState();
				else if (above.is(Blocks.MOSS_BLOCK)) s = ModBlocks.SKY_ROCK_MOSSY.defaultBlockState();
			}
			level.setBlock(p, s, 2);
			if (s.is(ModBlocks.SKY_ROCK) || s.is(Blocks.MOSS_BLOCK)) mossOnTop(level, p);
		}

		/** Like setIfAir, but also replaces leaves and hanging plants, so a trunk runs through a neighbouring tree's canopy without a gap. */
		public void setWood(int x, int y, int z, BlockState s) {
			p.set(x, y, z);
			if (!level.ensureCanWrite(p)) return;
			BlockState o = level.getBlockState(p);
			if (o.getFluidState().isEmpty() && (o.canBeReplaced() || o.is(net.minecraft.tags.BlockTags.LEAVES) || o.is(net.minecraft.tags.BlockTags.CAVE_VINES))) level.setBlock(p, s, 2);
		}

		public void container(int x, int y, int z, BlockState s, RandomSource random, net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> loot) {
			p.set(x, y, z);
			if (level.ensureCanWrite(p)) {
				level.setBlock(p, s, 2);
				RandomizableContainer.setBlockEntityLootTable(level, random, p.immutable(), loot);
			}
		}
	}

	/**
	 * Moss only grows on top, like grass over dirt. Under the moss block at pos, plain sky rock turns mossy;
	 * under the plain sky rock at pos, mossy sky rock turns plain, down the whole stack.
	 */
	static void mossOnTop(WorldGenLevel level, BlockPos pos) {
		var q = pos.mutable();
		if (level.getBlockState(q).is(Blocks.MOSS_BLOCK)) {
			if (level.getBlockState(q.move(Direction.DOWN)).is(ModBlocks.SKY_ROCK)) level.setBlock(q, ModBlocks.SKY_ROCK_MOSSY.defaultBlockState(), 2);
			return;
		}
		while (level.getBlockState(q).is(ModBlocks.SKY_ROCK) && level.getBlockState(q.move(Direction.DOWN)).is(ModBlocks.SKY_ROCK_MOSSY))
			level.setBlock(q, ModBlocks.SKY_ROCK.defaultBlockState(), 2);
	}

	public static BlockState stairs(BlockState base, Direction facing) {
		return base.setValue(StairBlock.FACING, facing);
	}

	public static BlockState chest(Direction facing) {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing);
	}

	/** The vine face that attaches to the neighbour in direction (nx,nz). */
	public static BlockState vineToward(int nx, int nz) {
		var v = Blocks.VINE.defaultBlockState();
		if (nx > 0) return v.setValue(VineBlock.EAST, true);
		if (nx < 0) return v.setValue(VineBlock.WEST, true);
		if (nz > 0) return v.setValue(VineBlock.SOUTH, true);
		return v.setValue(VineBlock.NORTH, true);
	}

	/** Free-hanging growth below y (first block at y-1): glow-berry cave vines, hanging roots or pale moss, chosen per column. */
	public static void hang(Painter P, int x, int y, int z, int len) {
		float k = hash(CORE_SEED, x, 31, z);
		if (k < 0.18f) { // short hanging roots
			P.setIfAir(x, y - 1, z, Blocks.HANGING_ROOTS.defaultBlockState());
			if (len > 2) P.setIfAir(x, y - 2, z, Blocks.HANGING_ROOTS.defaultBlockState());
			return;
		}
		if (k < 0.3f) { // pale moss strand
			P.setIfAir(x, y - 1, z, Blocks.PALE_HANGING_MOSS.defaultBlockState());
			return;
		}
		boolean berries = hash(CORE_SEED, x, 32, z) < 0.45f;
		for (int i = 1; i < len; i++) {
			var plant = Blocks.CAVE_VINES_PLANT.defaultBlockState();
			P.setIfAir(x, y - i, z, plant.setValue(net.minecraft.world.level.block.CaveVines.BERRIES, berries && hash(CORE_SEED, x, 33 + i, z) < 0.5f));
		}
		var tip = Blocks.CAVE_VINES.defaultBlockState();
		P.setIfAir(x, y - len, z, tip.setValue(net.minecraft.world.level.block.CaveVines.BERRIES, berries));
	}

	public static BlockState hangingVine() {
		return Blocks.VINE.defaultBlockState().setValue(VineBlock.UP, true);
	}

	/** Trunk centre of a leader at height y (relative to ground): slow lean, a gentle wobble and, above the fork, a split outwards. */
	private static int[] spine(int tx, int tz, int h, long ts, boolean big, int leader, int y) {
		double t = (double) y / h, ph = hash(ts, tx, 4, tz) * Math.PI * 2, amp = big ? 1.1 : 0.7;
		double ox = leanX(ts, tx, tz) * t * t + (Math.sin(y * 0.45 + ph) - Math.sin(ph)) * amp;
		double oz = leanZ(ts, tx, tz) * t * t + (Math.cos(y * 0.38 + ph * 1.3) - Math.cos(ph * 1.3)) * amp;
		int fy = forkY(tx, tz, h, ts, big);
		if (fy > 0 && y > fy) { // the two leaders part in opposite directions
			double af = hash(ts, tx, 6, tz) * Math.PI * 2, s = (y - fy) / (double) (h - fy) * (big ? 3.2 : 2.2) * (leader == 0 ? 1 : -1);
			ox += Math.cos(af) * s;
			oz += Math.sin(af) * s;
		}
		return new int[] { tx + (int) Math.round(ox), tz + (int) Math.round(oz) };
	}

	/** Height where the trunk forks into two leaders, or -1 for a single leader. */
	private static int forkY(int tx, int tz, int h, long ts, boolean big) {
		if (hash(ts, tx, 5, tz) >= (big ? 0.5f : 0.55f)) return -1;
		return big ? h * 7 / 10 : h * 3 / 5;
	}

	/** The second leader stops a block or two below the first, so the crown is uneven. */
	private static int leaderTop(int tx, int tz, int h, long ts, int leader) {
		return leader == 0 ? h : h - 1 - (int) (hash(ts, tx, 7, tz) * 2);
	}

	/** Branch b grows from leader b % 2 once the trunk has forked, else from the main leader. */
	private static int[] leaderAt(int tx, int tz, int h, long ts, boolean big, int b, int y) {
		int fy = forkY(tx, tz, h, ts, big);
		int leader = fy > 0 && y > fy && y <= leaderTop(tx, tz, h, ts, 1) ? b % 2 : 0;
		return spine(tx, tz, h, ts, big, leader, y);
	}

	/**
	 * Custom tree: organic trunk (flared foot, buttress roots, wobbling and often forked), forked horizontal branches and several flat leaf
	 * clusters (oak, dark oak, azalea mix) with hanging vines. Pure function of the column, so it works chunk by chunk. Returns true if this
	 * column got a block.
	 */
	public static boolean tree(Painter P, int x, int z, int tx, int tz, int top, int h, long ts) {
		return tree(P, x, z, tx, tz, top, h, ts, false);
	}

	private static int leanX(long ts, int tx, int tz) {
		return Math.round((hash(ts, tx, 2, tz) - 0.5f) * 5);
	}

	private static int leanZ(long ts, int tx, int tz) {
		return Math.round((hash(ts, tx, 3, tz) - 0.5f) * 5);
	}

	private static final int AX_Y = 0, AX_X = 1, AX_Z = 2;

	/**
	 * Wood cells {x, y, z, axis} of a tree, y relative to the ground: a flared foot with buttress roots, a trunk that thins with height,
	 * wobbles and often forks, and forked horizontal branches. Root and branch cells carry a fifth value (0 = root, b + 1 = branch b) and
	 * stop at the first column the caller does not paint (painted, null = no limit), so they end short instead of breaking off.
	 * Pure function of the tree, so every column sees the same tree.
	 */
	private static java.util.List<int[]> wood(int tx, int tz, int h, long ts, boolean big, java.util.function.BiPredicate<Integer, Integer> painted) {
		var out = new java.util.ArrayList<int[]>();
		int fy = forkY(tx, tz, h, ts, big);
		for (int leader = 0; leader < (fy > 0 ? 2 : 1); leader++) {
			int[] prev = null;
			for (int y = leader == 0 ? 1 : fy; y <= leaderTop(tx, tz, h, ts, leader); y++) {
				int[] c = spine(tx, tz, h, ts, big, leader, y);
				if (prev != null) { // walk to the new centre one layer down, so the trunk stays face-connected
					int sx = Integer.signum(c[0] - prev[0]), sz = Integer.signum(c[1] - prev[1]);
					for (int x = prev[0]; x != c[0]; x += sx) out.add(new int[] { x + sx, y - 1, prev[1], AX_Y });
					for (int z = prev[1]; z != c[1]; z += sz) out.add(new int[] { c[0], y - 1, z + sz, AX_Y });
				}
				out.add(new int[] { c[0], y, c[1], AX_Y });
				if (leader == 0) girth(out, c, y, h, ts, big);
				prev = c;
			}
		}
		int roots = big ? 5 + (int) (hash(ts, tx, 8, tz) * 3) : 3 + (int) (hash(ts, tx, 8, tz) * 2);
		for (int r = 0; r < roots; r++) { // buttress roots: two blocks tall next to a giant's trunk, one block further out
			double a = (r + hash(ts, tx, 30 + r, tz) * 0.6) * Math.PI * 2 / roots;
			int len = big ? 3 + (int) (hash(ts, tx, 40 + r, tz) * 3) : 2 + (int) (hash(ts, tx, 40 + r, tz) * 2);
			int axis = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? AX_X : AX_Z;
			for (int s = 1; s <= len; s++) {
				int px = tx + (int) Math.round(Math.cos(a) * s), pz = tz + (int) Math.round(Math.sin(a) * s);
				if (painted != null && !painted.test(px, pz)) break;
				out.add(new int[] { px, 1, pz, axis, 0 });
				if (big && s <= len / 2) out.add(new int[] { px, 2, pz, AX_Y, 0 });
			}
		}
		for (int b = 0; b < (big ? 6 : 3); b++) {
			double a = hash(ts, tx, 10 + b, tz) * Math.PI * 2;
			int len = (big ? 5 : 3) + (int) (hash(ts, tx, 20 + b, tz) * (big ? 4 : 3)), y0 = big ? h * 11 / 20 + b : h - 4 + b;
			int[] base = leaderAt(tx, tz, h, ts, big, b, y0);
			int axis = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? AX_X : AX_Z;
			for (int s = 1; s <= len; s++) {
				int px = base[0] + (int) Math.round(Math.cos(a) * s), pz = base[1] + (int) Math.round(Math.sin(a) * s);
				if (painted != null && !painted.test(px, pz)) break;
				out.add(new int[] { px, y0 + (s + 1) / 2, pz, axis, b + 1 });
			}
		}
		return out;
	}

	/** Extra trunk cells around the centre: wide at the foot, ragged on the way up, a single log with the odd bulge in the upper trunk. */
	private static void girth(java.util.List<int[]> out, int[] c, int y, int h, long ts, boolean big) {
		int full, ragged; // squared radius: cells within full always, within ragged by chance
		float chance;
		if (big) {
			if (y <= 2) { full = 2; ragged = 5; chance = 0.55f; }
			else if (y <= h * 3 / 10) { full = 1; ragged = 2; chance = 0.45f; }
			else if (y <= h * 11 / 20) { full = 0; ragged = 1; chance = 0.5f; }
			else { full = 0; ragged = 1; chance = 0.08f; }
		} else {
			if (y == 1) { full = 1; ragged = 2; chance = 0.3f; }
			else if (y == 2) { full = 0; ragged = 1; chance = 0.45f; }
			else if (y == 3) { full = 0; ragged = 1; chance = 0.18f; }
			else { full = 0; ragged = 1; chance = 0.05f; }
		}
		for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
			int d2 = dx * dx + dz * dz;
			if (d2 == 0 || d2 > ragged) continue;
			if (d2 <= full || hash(ts + 101, c[0] + dx, y, c[1] + dz) < chance) out.add(new int[] { c[0] + dx, y, c[1] + dz, AX_Y });
		}
	}

	/**
	 * Trees are painted column by column, so a tree is only planted if its foot stands on open ground (foot) and every column its trunk
	 * passes through is a column the caller paints at all (painted), else the crown floats above a cut trunk. Roots and branches end short
	 * on their own (see wood).
	 */
	private static boolean trunkFits(int tx, int tz, int h, long ts, boolean big, java.util.function.BiPredicate<Integer, Integer> foot, java.util.function.BiPredicate<Integer, Integer> painted) {
		for (int[] c : wood(tx, tz, h, ts, big, painted)) {
			if (c.length > 4) continue; // root or branch, already clipped
			boolean base = c[1] == 1 && c[0] == tx && c[2] == tz; // the flare may butt against a wall or detail (setWood never replaces them), the centre may not
			if (!(base ? foot.test(c[0], c[2]) : painted.test(c[0], c[2]))) return false;
		}
		return true;
	}

	public static final long NO_FIT = Long.MIN_VALUE;

	/** Seed of the first of three tree shapes that fits this spot (see trunkFits), or NO_FIT: a wide root or fork no longer costs the whole tree. */
	public static long fitSeed(int tx, int tz, int h, long ts, boolean big, java.util.function.BiPredicate<Integer, Integer> foot, java.util.function.BiPredicate<Integer, Integer> painted) {
		for (int k = 0; k < 3; k++) {
			long s = ts + k * 7919L;
			if (trunkFits(tx, tz, h, s, big, foot, painted)) return s;
		}
		return NO_FIT;
	}

	/** big = ancient giant: thick trunk for most of its height, six branches, wide canopy and long vine curtains. */
	public static boolean tree(Painter P, int x, int z, int tx, int tz, int top, int h, long ts, boolean big) {
		return tree(P, x, z, tx, tz, top, h, ts, big, false, null);
	}

	/**
	 * logsOnly = trunk, roots and branches only: for columns where a building or ring owns the ground but the trunk must still pass.
	 * painted = the columns the caller paints (as passed to fitSeed), so roots and branches end where the ground does.
	 */
	public static boolean tree(Painter P, int x, int z, int tx, int tz, int top, int h, long ts, boolean big, boolean logsOnly, java.util.function.BiPredicate<Integer, Integer> painted) {
		boolean dark = hash(ts, tx, 1, tz) < 0.3f;
		BlockState log = (dark ? Blocks.DARK_OAK_WOOD : Blocks.OAK_WOOD).defaultBlockState(); // wood = bark on every face, no visible end rings
		boolean any = false;
		var wood = wood(tx, tz, h, ts, big, painted);
		int[][] tips = new int[big ? 6 : 3][]; // last cell of every (clipped) branch
		for (int[] c : wood) {
			if (c.length > 4 && c[4] > 0) tips[c[4] - 1] = c;
			if (c[0] != x || c[2] != z) continue;
			var axis = c[3] == AX_X ? Direction.Axis.X : c[3] == AX_Z ? Direction.Axis.Z : Direction.Axis.Y;
			P.setWood(x, top + c[1], z, log.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, axis));
			any = true;
		}
		if (logsOnly) return any;
		int fy = forkY(tx, tz, h, ts, big);
		int[][] sph = new int[(big ? 7 : 4) + (fy > 0 ? 1 : 0)][];
		int[] topC = spine(tx, tz, h, ts, big, 0, h);
		sph[0] = new int[] { topC[0], top + h + 1, topC[1], big ? 62 : 36 };
		if (fy > 0) { // second crown on the forked leader
			int t1 = leaderTop(tx, tz, h, ts, 1);
			int[] c1 = spine(tx, tz, h, ts, big, 1, t1);
			sph[sph.length - 1] = new int[] { c1[0], top + t1 + 1, c1[1], big ? 54 : 32 };
		}
		for (int b = 0; b < tips.length; b++) // leaf cluster at every branch tip; a branch clipped to nothing gets none
			if (tips[b] != null) sph[b + 1] = new int[] { tips[b][0], top + tips[b][1] + 1, tips[b][2], big ? 44 : 27 };
		int lowest = Integer.MAX_VALUE;
		for (int y = top + 2; y <= top + h + (big ? 11 : 6); y++) {
			boolean leaf = false;
			for (int[] s : sph) {
				if (s == null) continue;
				double r2 = s[3] / 10.0, dy = (y - s[1]) / 0.62;
				double dx = x - s[0], dz = z - s[2];
				if ((dx * dx + dz * dz + dy * dy) <= r2 * r2 && hash(ts, x, y, z) > 0.13f) leaf = true;
			}
			if (!leaf) continue;
			float lr = hash(ts, x + 5, y, z - 5);
			var leafBlock = lr < 0.12 ? Blocks.FLOWERING_AZALEA_LEAVES : lr < 0.24 ? Blocks.AZALEA_LEAVES : dark ? Blocks.DARK_OAK_LEAVES : Blocks.OAK_LEAVES;
			P.setIfAir(x, y, z, leafBlock.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
			lowest = Math.min(lowest, y);
			any = true;
		}
		if (lowest != Integer.MAX_VALUE && hash(ts, x, 77, z) < (big ? 0.5f : 0.35f)) {
			int len = 1 + (int) (hash(ts, z, 78, x) * (big ? 8 : 4));
			hang(P, x, lowest, z, len);
		}
		return any;
	}

	public static Direction dirOf(int dx, int dz) {
		return Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
	}
}
