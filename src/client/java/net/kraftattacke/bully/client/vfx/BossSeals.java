package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The line art circles of Vaelith's halo, laser, chain, blade circle and wing clip cage. Gold lines on nothing, each attack with its
 * own motif: the halo carries a rune band and small halos, the chain interlocking links and a hexagram of locks, the blade circle
 * outward blades, the cage bars and a closing octagon.
 */
public final class BossSeals {
	public static final SealDesign HALO = new Halo();
	public static final SealDesign CHAIN = new Chain();
	public static final SealDesign BLADES = new Blades();
	public static final SealDesign CAGE = new Cage();

	private static final double TAU = Math.PI * 2.0;
	private static final SealDesign.Colors COLORS = new SealDesign.Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE,
			FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);

	private BossSeals() {
	}

	private abstract static class Base implements SealDesign {
		private final String id;

		Base(String id) {
			this.id = id;
		}

		@Override
		public String id() {
			return id;
		}

		@Override
		public Colors colors() {
			return COLORS;
		}

		@Override
		public boolean lineArt() {
			return true;
		}
	}

	/** A band of runes between two radii; the sign of each slot walks through the 24 Futhark signs in steps of mul. */
	private static float runes(float x, float y, float r, float angle, float inner, float outer, int count, float scale, int mul, int add) {
		if (r <= inner || r >= outer) {
			return 0.0F;
		}
		float step = (float) (TAU / count);
		int k = Math.round(angle / step);
		float centre = k * step;
		int slot = Math.floorMod(Math.floorMod(k, count) * mul + add, 24);
		float mid = (inner + outer) * 0.5F;
		return glyph(x, y, (float) Math.cos(centre) * mid, (float) Math.sin(centre) * mid, centre, scale, EmberSeal.SIGNS[slot], 0.0036F);
	}

	/** Small dots on a ring at radius at, `count` of them. */
	private static float beads(float r, float angle, float at, int count, float size) {
		float step = (float) (TAU / count);
		float rel = angle - Math.round(angle / step) * step;
		return disc((float) Math.hypot(r - at, r * rel), size);
	}

	private static float[] triangle(float radius, double start) {
		float[] p = new float[6];
		for (int i = 0; i < 3; i++) {
			p[i * 2] = (float) Math.cos(start + i * TAU / 3.0) * radius;
			p[i * 2 + 1] = (float) Math.sin(start + i * TAU / 3.0) * radius;
		}
		return p;
	}

	private static float[] polygon(float radius, int sides, double start) {
		float[] p = new float[sides * 2];
		for (int i = 0; i < sides; i++) {
			p[i * 2] = (float) Math.cos(start + i * TAU / sides) * radius;
			p[i * 2 + 1] = (float) Math.sin(start + i * TAU / sides) * radius;
		}
		return p;
	}

	// ------------------------------------------------------------------ halo and laser

	private static final class Halo extends Base {
		Halo() {
			super("boss_halo");
		}

		@Override
		public float outer(float x, float y) {
			float r = (float) Math.hypot(x, y);
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(Math.max(ring(r, 0.95F, 0.007F), ring(r, 0.932F, 0.003F)), Math.max(ring(r, 0.74F, 0.005F), ring(r, 0.724F, 0.003F)));
			v = Math.max(v, runes(x, y, r, angle, 0.74F, 0.932F, 24, 0.046F, 5, 2));
			v = Math.max(v, ring(r, 0.66F, 0.0035F));
			if (r > 0.66F && r < 0.724F) {
				v = Math.max(v, beads(r, angle, 0.692F, 60, 0.009F));
			}
			return v;
		}

		@Override
		public float inner(float x, float y) {
			float r = (float) Math.hypot(x, y);
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(ring(r, 0.62F, 0.005F), ring(r, 0.605F, 0.003F));
			// twelve small halos with a diamond between each pair
			if (r > 0.36F && r < 0.58F) {
				float step = (float) (TAU / 12.0);
				float a = Math.round(angle / step) * step;
				float d = (float) Math.hypot(x - Math.cos(a) * 0.47F, y - Math.sin(a) * 0.47F);
				v = Math.max(v, Math.max(ring(d, 0.07F, 0.0045F), disc(d, 0.014F)));
				float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
				v = Math.max(v, diamond(x, y, (float) Math.cos(mid) * 0.47F, (float) Math.sin(mid) * 0.47F, mid, 0.04F, 0.015F, 0.0035F));
			}
			// the centre: a halo of its own with eight rays
			if (r < 0.30F) {
				float petalStep = (float) (Math.PI / 4.0);
				float petal = Math.round(angle / petalStep) * petalStep;
				v = Math.max(v, leafOutline(x, y, petal, 0.09F, 0.17F, 0.025F, 0.004F));
				v = Math.max(v, Math.max(ring(r, 0.28F, 0.005F), Math.max(ring(r, 0.265F, 0.003F), Math.max(ring(r, 0.07F, 0.004F), disc(r, 0.035F)))));
			}
			return v;
		}
	}

	// ------------------------------------------------------------------ chain

	private static final float[] TRI_UP = triangle(0.55F, -Math.PI / 2.0), TRI_DOWN = triangle(0.55F, Math.PI / 2.0);

	private static final class Chain extends Base {
		Chain() {
			super("boss_chain");
		}

		@Override
		public float outer(float x, float y) {
			float r = (float) Math.hypot(x, y);
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(Math.max(ring(r, 0.95F, 0.007F), ring(r, 0.932F, 0.003F)), Math.max(ring(r, 0.78F, 0.005F), ring(r, 0.765F, 0.003F)));
			// links: a long one lying along the ring, then a short one standing across it
			if (r > 0.78F && r < 0.932F) {
				float step = (float) (TAU / 20.0);
				int k = Math.round(angle / step);
				float a = k * step;
				float cx = (float) Math.cos(a) * 0.856F, cy = (float) Math.sin(a) * 0.856F;
				v = Math.max(v, (k & 1) == 0 ? diamond(x, y, cx, cy, a + (float) Math.PI / 2, 0.052F, 0.022F, 0.0035F) : diamond(x, y, cx, cy, a, 0.034F, 0.017F, 0.0035F));
			}
			v = Math.max(v, Math.max(ring(r, 0.66F, 0.004F), ring(r, 0.645F, 0.003F)));
			v = Math.max(v, runes(x, y, r, angle, 0.66F, 0.755F, 32, 0.028F, 3, 7));
			return v;
		}

		@Override
		public float inner(float x, float y) {
			float r = (float) Math.hypot(x, y);
			if (r > 0.66F) {
				return 0.0F;
			}
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(outline(x, y, TRI_UP, true, 0.004F), outline(x, y, TRI_DOWN, true, 0.004F));
			// a small ring at each of the six tips
			float step = (float) (Math.PI / 3.0);
			float a = Math.round((angle + Math.PI / 2.0) / step) * step - (float) Math.PI / 2;
			float d = (float) Math.hypot(x - Math.cos(a) * 0.55F, y - Math.sin(a) * 0.55F);
			v = Math.max(v, Math.max(ring(d, 0.06F, 0.0045F), disc(d, 0.012F)));
			// the lock in the middle
			v = Math.max(v, Math.max(ring(r, 0.28F, 0.005F), Math.max(ring(r, 0.265F, 0.003F), Math.max(ring(r, 0.1F, 0.005F), line(x, y, 0.0F, -0.03F, 0.0F, 0.07F, 0.005F)))));
			return v;
		}
	}

	// ------------------------------------------------------------------ blade circle

	private static final class Blades extends Base {
		Blades() {
			super("boss_blades");
		}

		@Override
		public float outer(float x, float y) {
			float r = (float) Math.hypot(x, y);
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(Math.max(ring(r, 0.95F, 0.007F), ring(r, 0.932F, 0.003F)), Math.max(ring(r, 0.79F, 0.005F), ring(r, 0.775F, 0.003F)));
			// sixteen blades pointing out, a dot between each pair
			if (r > 0.79F && r < 0.932F) {
				float step = (float) (TAU / 16.0);
				float a = Math.round(angle / step) * step;
				v = Math.max(v, leafOutline(x, y, a, 0.805F, 0.12F, 0.032F, 0.0055F));
				float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
				v = Math.max(v, disc((float) Math.hypot(x - Math.cos(mid) * 0.86F, y - Math.sin(mid) * 0.86F), 0.011F));
			}
			v = Math.max(v, Math.max(ring(r, 0.66F, 0.004F), ring(r, 0.645F, 0.003F)));
			v = Math.max(v, runes(x, y, r, angle, 0.66F, 0.765F, 32, 0.028F, 7, 1));
			return v;
		}

		@Override
		public float inner(float x, float y) {
			float r = (float) Math.hypot(x, y);
			if (r > 0.64F) {
				return 0.0F;
			}
			float angle = (float) Math.atan2(y, x);
			float step = (float) (Math.PI / 4.0);
			float a = Math.round(angle / step) * step;
			float v = Math.max(ring(r, 0.6F, 0.005F), ring(r, 0.585F, 0.003F));
			v = Math.max(v, leafOutline(x, y, a, 0.22F, 0.34F, 0.06F, 0.006F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			v = Math.max(v, diamond(x, y, (float) Math.cos(mid) * 0.45F, (float) Math.sin(mid) * 0.45F, mid, 0.05F, 0.016F, 0.0035F));
			return Math.max(v, Math.max(ring(r, 0.16F, 0.005F), Math.max(ring(r, 0.145F, 0.003F), disc(r, 0.04F))));
		}
	}

	// ------------------------------------------------------------------ wing clip cage

	private static final float[] OCTAGON = polygon(0.55F, 8, Math.PI / 8.0), OCTAGON_SMALL = polygon(0.38F, 8, 0.0);

	private static final class Cage extends Base {
		Cage() {
			super("boss_cage");
		}

		@Override
		public float outer(float x, float y) {
			float r = (float) Math.hypot(x, y);
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(Math.max(ring(r, 0.95F, 0.007F), ring(r, 0.932F, 0.003F)), Math.max(ring(r, 0.80F, 0.005F), ring(r, 0.785F, 0.003F)));
			// bars, and a diamond on every second one
			if (r > 0.80F && r < 0.932F) {
				float step = (float) (TAU / 24.0);
				int k = Math.round(angle / step);
				float a = k * step;
				float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
				v = Math.max(v, (k & 1) == 0 ? line(x, y, ca * 0.80F, sa * 0.80F, ca * 0.932F, sa * 0.932F, 0.004F) : diamond(x, y, ca * 0.866F, sa * 0.866F, a, 0.06F, 0.02F, 0.0035F));
			}
			v = Math.max(v, Math.max(ring(r, 0.66F, 0.004F), ring(r, 0.645F, 0.003F)));
			v = Math.max(v, runes(x, y, r, angle, 0.66F, 0.78F, 24, 0.03F, 11, 5));
			return v;
		}

		@Override
		public float inner(float x, float y) {
			float r = (float) Math.hypot(x, y);
			if (r > 0.64F) {
				return 0.0F;
			}
			float angle = (float) Math.atan2(y, x);
			float v = Math.max(outline(x, y, OCTAGON, true, 0.0045F), outline(x, y, OCTAGON_SMALL, true, 0.004F));
			// chevrons pointing inward between the two octagons
			float step = (float) (Math.PI / 4.0);
			float a = Math.round(angle / step) * step;
			float ca = (float) Math.cos(a), sa = (float) Math.sin(a), px = -sa, py = ca;
			float tipX = ca * 0.43F, tipY = sa * 0.43F, backX = ca * 0.5F, backY = sa * 0.5F;
			v = Math.max(v, Math.max(line(x, y, tipX, tipY, backX + px * 0.04F, backY + py * 0.04F, 0.004F), line(x, y, tipX, tipY, backX - px * 0.04F, backY - py * 0.04F, 0.004F)));
			// no way out: a crossed circle at the centre
			v = Math.max(v, Math.max(ring(r, 0.16F, 0.005F), Math.max(line(x, y, -0.11F, -0.11F, 0.11F, 0.11F, 0.004F), line(x, y, -0.11F, 0.11F, 0.11F, -0.11F, 0.004F))));
			return v;
		}
	}
}
