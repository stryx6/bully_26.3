package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.distanceToSegment;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle the Storm casts on the ground, thin yellow line art, all of it sharp and angular.
 * <p>
 * Outer ring: double rings, a band of 24 runes (THUNDER STORM THUNDER), a ring of 36 zigzag lightning bolts, and a broken ring of cloud arcs.
 * <p>
 * Inner ring: a second, smaller rune band (STRIKE FLASH THUNDER STORM BOLT ZAP), twelve big zigzag bolts with a diamond between each pair,
 * three broken cloud rings, and a lightning star at the centre.
 */
public final class StormGroundSeal implements SealDesign {
	public static final StormGroundSeal INSTANCE = new StormGroundSeal();
	private static final Colors COLORS = new Colors(StormPalette.ELECTRIC, StormPalette.PALE, StormPalette.GOLD, StormPalette.ELECTRIC, StormPalette.PALE, StormPalette.GOLD, StormPalette.HALO);
	/** Runes are Elder Futhark signs (see EmberSeal.SIGNS), -1 is a gap. */
	private static final int[] OUTER_PHRASE = {16, 8, 1, 9, 22, 18, 4, -1, 15, 16, 23, 4, 19, -1, 16, 8, 1, 9, 22, 18, 4, -1, -1, -1};
	private static final int[] INNER_PHRASE = {15, 16, 4, 10, 5, 18, -1, 0, 20, 3, 15, 8, -1, 16, 8, 1, 9, 22, 18, 4, -1, 15, 16, 23, 4, 19, -1, 17, 23, 20, 16, -1, 14, 3, 13, -1};
	private static final int BOLTS = 36;
	private static final int BIG_BOLTS = 12;

	private StormGroundSeal() {
	}

	@Override
	public String id() {
		return "storm_ground";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	@Override
	public boolean lineArt() {
		return true;
	}

	@Override
	public int[] lineColours() {
		return new int[] {StormPalette.WHITE_HOT, 0xFFF55A, StormPalette.GOLD, StormPalette.HALO};
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.785F, 0.0032F), Math.max(ring(r, 0.745F, 0.0045F), ring(r, 0.73F, 0.0032F))));
		// the rune band between 0.905 and 0.80
		if (r > 0.80F && r < 0.905F) {
			float step = (float) (Math.PI * 2.0 / OUTER_PHRASE.length);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = OUTER_PHRASE[((k % OUTER_PHRASE.length) + OUTER_PHRASE.length) % OUTER_PHRASE.length];
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, diamond(x, y, cx, cy, centre, 0.026F, 0.014F, 0.0035F));
			}
		}
		// a ring of zigzag bolts between the double rings
		if (r > 0.745F && r < 0.80F) {
			float step = (float) (Math.PI * 2.0 / BOLTS);
			v = Math.max(v, zig(x, y, Math.round(angle / step) * step, 0.752F, 0.793F, 0.012F, 4, 0.0035F));
		}
		// cloud arcs, a broken ring just inside the outer rim
		if (r > 0.91F && r < 0.935F) {
			v = Math.max(v, arcs(r, angle, 0.9225F, 0.0035F, 12, 0.7F, 0.0F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.69F, 0.0055F), ring(r, 0.675F, 0.0032F)), Math.max(ring(r, 0.575F, 0.0045F), ring(r, 0.56F, 0.0032F)));
		v = Math.max(v, Math.max(ring(r, 0.44F, 0.005F), ring(r, 0.425F, 0.0032F)));
		// the smaller rune band, reading the other way round
		if (r > 0.575F && r < 0.675F) {
			int n = INNER_PHRASE.length;
			float step = (float) (Math.PI * 2.0 / n);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = INNER_PHRASE[n - 1 - (((k % n) + n) % n)];
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.625F, (float) Math.sin(centre) * 0.625F, centre + (float) Math.PI, 0.026F, EmberSeal.SIGNS[sign], 0.0034F));
			}
		}
		// twelve big bolts pointing outward, a diamond and a dot between each pair
		if (r > 0.44F && r < 0.57F) {
			float step = (float) (Math.PI * 2.0 / BIG_BOLTS);
			v = Math.max(v, zig(x, y, Math.round(angle / step) * step, 0.452F, 0.566F, 0.03F, 5, 0.0055F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			float mx = (float) Math.cos(mid), my = (float) Math.sin(mid);
			v = Math.max(v, diamond(x, y, mx * 0.5F, my * 0.5F, mid, 0.05F, 0.014F, 0.0035F));
			v = Math.max(v, disc((float) Math.hypot(x - mx * 0.47F, y - my * 0.47F), 0.008F));
		}
		if (r < 0.40F) {
			v = Math.max(v, Math.max(arcs(r, angle, 0.375F, 0.0045F, 6, 0.75F, 0.0F), Math.max(arcs(r, angle, 0.325F, 0.004F, 8, 0.6F, 0.5F), arcs(r, angle, 0.275F, 0.0035F, 10, 0.5F, 0.25F))));
			// the lightning star: two sharp eight pointed stars, one inside the other
			v = Math.max(v, Math.max(star(x, y, 0.0F, 8, 0.235F, 0.075F, 0.0055F), star(x, y, (float) (Math.PI / 8.0), 8, 0.15F, 0.05F, 0.0045F)));
			v = Math.max(v, Math.max(ring(r, 0.03F, 0.004F), disc(r, 0.012F)));
		}
		return v;
	}

	/** A zigzag bolt along the radial line at angle a from radius r0 to r1, swinging amp to each side in n segments. */
	static float zig(float x, float y, float a, float r0, float r1, float amp, int n, float halfWidth) {
		float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
		float u = x * cos + y * sin, v = -x * sin + y * cos;
		if (u < r0 - 0.03F || u > r1 + 0.03F) {
			return 0.0F;
		}
		float best = Float.MAX_VALUE;
		float pu = r0, pv = 0.0F;
		for (int i = 1; i <= n; i++) {
			float nu = r0 + (r1 - r0) * i / n;
			float nv = i == n ? 0.0F : (i % 2 == 1 ? amp : -amp);
			best = Math.min(best, distanceToSegment(u, v, pu, pv, nu, nv));
			pu = nu;
			pv = nv;
		}
		return cover(best, halfWidth);
	}

	/** An n pointed star outline round the origin, points at radius big, notches at small. */
	static float star(float x, float y, float turn, int n, float big, float small, float halfWidth) {
		if (x * x + y * y > (big + 0.02F) * (big + 0.02F)) {
			return 0.0F;
		}
		float best = Float.MAX_VALUE;
		float px = (float) Math.cos(turn) * big, py = (float) Math.sin(turn) * big;
		for (int k = 1; k <= n * 2; k++) {
			float a = turn + k * (float) Math.PI / n;
			float radius = k % 2 == 0 ? big : small;
			float nx = (float) Math.cos(a) * radius, ny = (float) Math.sin(a) * radius;
			best = Math.min(best, distanceToSegment(x, y, px, py, nx, ny));
			px = nx;
			py = ny;
		}
		return cover(best, halfWidth);
	}

	/** A ring cut into segs arcs, each filling the given share of its slot, with hard ends. phase shifts the arcs round the ring. */
	static float arcs(float r, float angle, float radius, float halfWidth, int segs, float fill, float phase) {
		float line = ring(r, radius, halfWidth);
		if (line <= 0.0F) {
			return 0.0F;
		}
		float slot = angle / (float) (Math.PI * 2.0) * segs + phase;
		float f = slot - (float) Math.floor(slot);
		float edge = 0.01F;
		return line * Math.min(1.0F, Math.max(0.0F, Math.min((fill - f) / edge, f / edge)));
	}
}
