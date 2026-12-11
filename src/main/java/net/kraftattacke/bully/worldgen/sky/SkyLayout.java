package net.kraftattacke.bully.worldgen.sky;

import net.kraftattacke.bully.block.ModBlocks;
import static net.kraftattacke.bully.worldgen.sky.SkyGeo.hash;

import java.util.ArrayList;
import java.util.List;
import net.kraftattacke.bully.Bully;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Seed-based placement of the two island rings and the bridges between them. Pure function of (seed, centre, base Y, options):
 * islands are only placed after the checks for bounds, spacing to the core and to each other pass; otherwise a slot is re-rolled and
 * finally skipped, so a bad roll never breaks the whole structure.
 */
public final class SkyLayout {
	public final List<SkyIsland> islands = new ArrayList<>(); // index 0 = core
	public final List<Bridge> bridges = new ArrayList<>();
	public final StringBuilder debug = new StringBuilder();
	/** Spacing factors on the island radius; the rock tapers, so neighbours may sit closer than their full reach. */
	private static final double CORE_GAP = 1.08, GAP = 1.2;

	public record Bridge(int ax, int az, int ay, int bx, int bz, int by, double len, double arc, int idx) {
		boolean near(int x, int z) {
			return x >= Math.min(ax, bx) - 4 && x <= Math.max(ax, bx) + 4 && z >= Math.min(az, bz) - 4 && z <= Math.max(az, bz) + 4;
		}
	}

	public static SkyLayout compute(long seed, int ox, int oz, int oy, SkyParams.Cfg cfg) {
		SkyLayout L = new SkyLayout();
		int mainTop = oy + SkyParams.MAIN_TOP;
		SkyIsland core = new SkyIsland(0, ox, oz, mainTop, null, 0, false, seed);
		L.islands.add(core);
		int n = Math.max(SkyParams.MIN_ISLANDS, Math.min(SkyParams.MAX_ISLANDS, cfg.islands()));
		int nIn = Math.max(5, Math.min(12, Math.round((n - SkyParams.CORNERS) * 0.45f)));
		L.ring(seed, ox, oz, mainTop, cfg, SkyParams.CORNERS, SkyModules.OUTER, SkyParams.CORNER_R, 3, SkyParams.OUTER_DY, 2); // corners first: they take the big modules
		L.ring(seed, ox, oz, mainTop, cfg, nIn, SkyModules.INNER, SkyParams.INNER_RING_R, SkyParams.INNER_JITTER, SkyParams.INNER_DY, 0);
		L.ring(seed, ox, oz, mainTop, cfg, n - SkyParams.CORNERS - nIn, SkyModules.OUTER, SkyParams.OUTER_RING_R, SkyParams.OUTER_JITTER, SkyParams.OUTER_DY, 1);
		L.connect(seed);
		L.debug.append("Himmelruine @").append(ox).append(',').append(oz).append(" y").append(mainTop).append(": ").append(L.islands.size() - 1)
				.append(" islands, ").append(L.bridges.size()).append(" bridges");
		for (SkyIsland i : L.islands) {
			if (i.def != null) L.debug.append("\n  #").append(i.id).append(' ').append(i.def.id()).append(" at ").append(i.cx).append(',').append(i.topY).append(',').append(i.cz)
					.append(" rot=").append(i.rot).append(i.mirror ? " mirrored" : "").append(" variant=").append(i.variant);
		}
		return L;
	}

	/** Weighted pick; every module already used in this layout loses weight, so all types show up before any repeats a lot. */
	/** Only modules with minR <= radius <= maxR are candidates, so a tight slot gets a small island instead of being skipped; null if none fits. */
	private SkyModules.Def pick(long seed, int ringMask, int i, int attempt, double maxR, int minR) {
		float total = 0;
		for (var d : SkyModules.LIBRARY) if ((d.rings() & ringMask) != 0 && d.radius() <= maxR && d.radius() >= minR) total += weight(d, ringMask);
		if (total == 0) return null;
		float r = hash(SkyGeo.sub(seed, SkyGeo.CH_MODULE), i, attempt, ringMask) * total;
		SkyModules.Def last = null;
		for (var d : SkyModules.LIBRARY) {
			if ((d.rings() & ringMask) == 0 || d.radius() > maxR || d.radius() < minR) continue;
			last = d;
			r -= weight(d, ringMask);
			if (r < 0) return d;
		}
		return last;
	}

	private float weight(SkyModules.Def d, int ringMask) {
		int used = 0;
		for (SkyIsland o : islands) if (o.def == d) used++;
		return Math.max(0.2f, ringMask == SkyModules.INNER ? d.wInner() : d.wOuter()) / (1 + 4f * used * used); // with 24+ islands repeats must stay rare
	}

	private void ring(long seed, int ox, int oz, int mainTop, SkyParams.Cfg cfg, int count, int mask, int radius, int jitter, int dyMax, int ringIdx) {
		long pos = SkyGeo.sub(seed, SkyGeo.CH_POS), rot = SkyGeo.sub(seed, SkyGeo.CH_ROT);
		// the corner ring sits on the diagonals of the square box, the round rings start at a seeded angle
		double base = ringIdx == 2 ? Math.PI / 4 : hash(pos, ringIdx, 99, 99) * Math.PI * 2;
		double spread = ringIdx == 2 ? 0.12 : 1;
		for (int i = 0; i < count; i++) {
			for (int attempt = 0; attempt < 10; attempt++) {
				double ang = base + i * Math.PI * 2 / count + (hash(pos, i, attempt, ringIdx) - 0.5) * (0.3 + 0.08 * attempt) * spread;
				double rad = radius + (hash(pos, i, attempt + 20, ringIdx) - 0.5) * 2 * jitter;
				int cx = ox + (int) Math.round(Math.cos(ang) * rad), cz = oz + (int) Math.round(Math.sin(ang) * rad);
				double room = Math.min((rad - SkyParams.MAIN_R * CORE_GAP - 2) / GAP, (SkyParams.HALF - 1 - Math.max(Math.abs(cx - ox), Math.abs(cz - oz))) / 1.4);
				var def = pick(seed, mask, i + ringIdx * 50, attempt, room, ringIdx == 2 && attempt < 8 ? 12 : 0); // corners want the big modules
				if (def == null) continue;
				int id = islands.size();
				int topY = mainTop + Math.round((hash(pos, i, attempt + 40, ringIdx) - 0.5f) * 2 * dyMax);
				var isl = new SkyIsland(id, cx, cz, topY, def, (int) (hash(rot, i, attempt, ringIdx) * 4), hash(rot, i, attempt + 9, ringIdx) < 0.5, seed);
				if (!fits(isl, ox, oz)) continue;
				if (def.waterfall() && cfg.waterfalls() && hash(rot, i, attempt + 17, ringIdx) < 0.85) isl.planWaterfall((int) (hash(rot, i, attempt + 18, ringIdx) * 4));
				islands.add(isl);
				break;
			}
		}
	}

	private boolean fits(SkyIsland isl, int ox, int oz) {
		if (Math.max(Math.abs(isl.cx - ox), Math.abs(isl.cz - oz)) + isl.r * 1.4 > SkyParams.HALF - 1) return false;
		for (SkyIsland o : islands) {
			double need = (o.core() ? SkyParams.MAIN_R * CORE_GAP : o.r * GAP) + isl.r * GAP + 2;
			if (Math.hypot(isl.cx - o.cx, isl.cz - o.cz) < need) return false;
		}
		return true;
	}

	// ------------------------------------------------------------------ bridges

	private void connect(long seed) {
		long br = SkyGeo.sub(seed, SkyGeo.CH_BRIDGE);
		List<SkyIsland> inner = new ArrayList<>(), outer = new ArrayList<>();
		for (SkyIsland i : islands) {
			if (i.core()) continue;
			if (Math.hypot(i.cx - islands.get(0).cx, i.cz - islands.get(0).cz) < (SkyParams.INNER_RING_R + SkyParams.OUTER_RING_R) / 2.0) inner.add(i);
			else outer.add(i);
		}
		for (SkyIsland i : inner) if (hash(br, i.id, 1, 0) < 0.6) link(islands.get(0), i, br); // core to inner ring
		for (int k = 0; k < inner.size(); k++) if (hash(br, k, 2, 0) < 0.25) link(inner.get(k), inner.get((k + 1) % inner.size()), br);
		for (SkyIsland i : inner) { // inner to nearest outer
			if (hash(br, i.id, 3, 0) > 0.6) continue;
			SkyIsland best = null;
			for (SkyIsland o : outer) if (best == null || dist(i, o) < dist(i, best)) best = o;
			if (best != null) link(i, best, br);
		}
		for (int k = 0; k < outer.size(); k++) if (hash(br, k, 4, 0) < 0.16) link(outer.get(k), outer.get((k + 1) % outer.size()), br);
	}

	private static double dist(SkyIsland a, SkyIsland b) {
		return Math.hypot(a.cx - b.cx, a.cz - b.cz);
	}

	/** Anchor of an island facing a target; the core uses a point on its rim, modules one of their cardinal anchors. */
	private int[] anchor(SkyIsland i, SkyIsland to) {
		double dx = to.cx - i.cx, dz = to.cz - i.cz, len = Math.hypot(dx, dz);
		if (i.core()) return new int[] { i.cx + (int) Math.round(dx / len * 64), i.cz + (int) Math.round(dz / len * 64), -1 };
		int[] best = null;
		double bd = 1e9;
		var anchors = i.def.anchors();
		for (int k = 0; k < anchors.size(); k++) {
			int[] w = i.anchorWorld(anchors.get(k));
			if (i.waterfall != null && Math.signum(w[0] - i.cx) == i.waterfall[2] && Math.signum(w[1] - i.cz) == i.waterfall[3]) continue;
			double dd = Math.hypot(w[0] - to.cx, w[1] - to.cz);
			if (dd < bd) { bd = dd; best = new int[] { w[0], w[1], k }; }
		}
		return best;
	}

	private void link(SkyIsland a, SkyIsland b, long br) {
		for (Bridge e : bridges) { // one bridge per pair
			if ((e.ax() == a.cx && e.bx() == b.cx) || (e.ax() == b.cx && e.bx() == a.cx)) return;
		}
		int[] pa = anchor(a, b), pb = anchor(b, a);
		if (pa == null || pb == null) return;
		double len = Math.hypot(pb[0] - pa[0], pb[1] - pa[1]);
		int ay = a.topY, by = b.topY;
		if (len < 6 || len > 75 || Math.abs(by - ay) / len > 0.3) return;
		for (SkyIsland q : islands) { // the span must not run through a third island
			if (q == a || q == b) continue;
			if (segDist(q.cx, q.cz, pa[0], pa[1], pb[0], pb[1]) < (q.core() ? SkyParams.MAIN_R * 1.1 : q.r * 1.3) + 2) return;
		}
		if (pa[2] >= 0) a.usedAnchors.add(a.def.anchors().get(pa[2]));
		if (pb[2] >= 0) b.usedAnchors.add(b.def.anchors().get(pb[2]));
		bridges.add(new Bridge(pa[0], pa[1], ay, pb[0], pb[1], by, len, Math.min(4, len / 10), bridges.size()));
	}

	private static double segDist(double px, double pz, double ax, double az, double bx, double bz) {
		double dx = bx - ax, dz = bz - az, t = Math.max(0, Math.min(1, ((px - ax) * dx + (pz - az) * dz) / (dx * dx + dz * dz)));
		return Math.hypot(px - (ax + dx * t), pz - (az + dz * t));
	}

	/** Draws every bridge span that passes this column; islands are drawn afterwards and overwrite the ends. */
	public void bridgeColumn(SkyGeo.Painter P, int x, int z) {
		for (Bridge b : bridges) {
			if (!b.near(x, z)) continue;
			double dx = b.bx() - b.ax(), dz = b.bz() - b.az(), len2 = dx * dx + dz * dz;
			double t = ((x - b.ax()) * dx + (z - b.az()) * dz) / len2;
			if (t < 0 || t > 1) continue;
			double w = ((x - b.ax()) * dz - (z - b.az()) * dx) / b.len();
			if (Math.abs(w) > 2.5) continue;
			boolean onIsland = false;
			for (SkyIsland i : islands) if (i.inside(x, z)) { onIsland = true; break; }
			if (onIsland) continue;
			double yf = b.ay() + 0.5 + (b.by() - b.ay()) * t + b.arc() * Math.sin(Math.PI * t);
			int cell = (int) Math.floor(yf);
			boolean full = yf - cell >= 0.5;
			double s = t * b.len();
			if (s > 4 && s < b.len() - 4 && hash(SkyGeo.CORE_SEED, b.idx(), (int) (s / 6), 77) < 0.22f) continue; // collapsed section
			float r = hash(SkyGeo.CORE_SEED, x, 7, z);
			if (Math.abs(w) <= 2.4) {
				BlockState top = full ? (r < 0.2 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : r < 0.3 ? ModBlocks.CRACKED_SKY_MARBLE_BRICKS : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState()
						: (r < 0.25 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS_SLAB : ModBlocks.SKY_MARBLE_BRICKS_SLAB).defaultBlockState();
				P.set(x, cell, z, top);
				if (Math.abs(w) <= 1.6) P.set(x, cell - 1, z, (r < 0.3 ? ModBlocks.MOSSY_SKY_MARBLE_BRICKS : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState());
				int pier = (int) Math.floor((s + 4) / 14), pk = (int) Math.round(pier * 14 - 4 - s);
				if (Math.abs(w) <= 1.0 && Math.abs(pk) <= 1 && s > 3 && s < b.len() - 3) { // hanging pier
					int drop = 4 + (int) (hash(SkyGeo.CORE_SEED, b.idx(), pier, 5) * 6) - Math.abs(pk) * 2;
					for (int k = 2; k <= drop; k++) P.set(x, cell - k, z, (hash(SkyGeo.CORE_SEED, x, k, z) < 0.3 ? Blocks.MOSSY_COBBLESTONE : ModBlocks.SKY_MARBLE_BRICKS).defaultBlockState());
					if (hash(SkyGeo.CORE_SEED, x, 9, z) < 0.5) SkyGeo.hang(P, x, cell - drop, z, 3);
				}
			}
			if (Math.abs(w) > 1.6 && Math.abs(w) <= 2.4 && hash(SkyGeo.CORE_SEED, x, 8, z) < 0.8) { // railing with a few gaps
				P.set(x, cell + 1, z, ModBlocks.SKY_MARBLE_BRICKS_WALL.defaultBlockState());
			}
		}
	}

	public static void log(String s) {
		Bully.LOGGER.info(s);
	}
}
