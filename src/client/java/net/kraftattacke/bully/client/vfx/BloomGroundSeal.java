package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle Life Bloom casts on the ground, thin green line art on nothing.
 * <p>
 * Outer ring: double rings with a little leaf at every rune, a band of 24 Elder Futhark runes (LIFE BLOOMS LIFE GROWS), then a vine
 * that waves round the circle with a bud and a pair of leaves at every bend, inside two more rings.
 * <p>
 * Inner ring: a second, smaller rune band the other way round (SEED ROOT LEAF BUD SUN), a ring of sixteen petals with a bud between each
 * pair, and a flower of life in the middle, closed by a ring, with a small blossom in its heart.
 */
public final class BloomGroundSeal implements SealDesign {
	public static final BloomGroundSeal INSTANCE = new BloomGroundSeal();

	private static final int[] LINES = {FxPalette.BLOOM_WHITE, FxPalette.BLOOM_PALE, FxPalette.BLOOM_SPRING, FxPalette.BLOOM_HALO};
	private static final Colors COLORS = new Colors(FxPalette.BLOOM_SPRING, FxPalette.BLOOM_LEAF, FxPalette.BLOOM_HALO, FxPalette.BLOOM_SPRING, FxPalette.BLOOM_WHITE, FxPalette.BLOOM_HALO, FxPalette.BLOOM_DEEP);
	private static final int OUTER_RUNES = 24;
	private static final int INNER_RUNES = 24;
	private static final int VINE_BENDS = 24;
	private static final int PETALS = 16;
	/** LIFE BLOOMS LIFE GROWS in sign numbers (see EmberSeal.SIGNS), -1 is a space. */
	private static final int[] LIFE = {20, 10, 0, 18, -1, 17, 20, 23, 23, 19, 15, -1, 20, 10, 0, 18, -1, 6, 4, 23, 7, 15, -1, -1};
	/** SEED ROOT LEAF BUD SUN. */
	private static final int[] SEED = {15, 18, 18, 22, -1, 4, 23, 23, 16, -1, 20, 18, 3, 0, -1, 17, 1, 22, -1, 15, 1, 9, -1, -1};
	private static final float FLOWER = 0.13F;
	private static final float[][] FLOWER_CENTRES = flowerCentres();

	private BloomGroundSeal() {
	}

	@Override
	public String id() {
		return "bloom_ground";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	@Override
	public int[] lineColours() {
		return LINES;
	}

	@Override
	public boolean lineArt() {
		return true;
	}

	/**
	 * The outline of a petal: a lens, pointed at both ends, from base to base + length along angle, with the given half width at its
	 * middle. Two circular arcs, so it reads as a real petal at any size.
	 */
	static float petal(float x, float y, float angle, float base, float length, float width, float halfWidth) {
		float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
		float half = length / 2.0F;
		float u = x * cos + y * sin - base - half;
		float v = -x * sin + y * cos;
		if (Math.abs(u) > half + halfWidth || Math.abs(v) > width + halfWidth) {
			return 0.0F;
		}
		float radius = (half * half + width * width) / (2.0F * width);
		float centre = radius - width;
		float a = (float) Math.hypot(u, v - centre) - radius;
		float b = (float) Math.hypot(u, v + centre) - radius;
		// the side below the axis is the arc of the circle centred above it, and the other way round; each arc only counts inside the other circle
		float edge = v < 0.0F ? Math.abs(a) : Math.abs(b);
		float other = v < 0.0F ? b : a;
		return other > halfWidth ? 0.0F : cover(edge, halfWidth);
	}

	/** The nineteen circles of the flower of life: the middle one and two rings of the hexagonal lattice round it. */
	private static float[][] flowerCentres() {
		java.util.List<float[]> list = new java.util.ArrayList<>();
		for (int q = -2; q <= 2; q++) {
			for (int p = -2; p <= 2; p++) {
				if (Math.abs(p + q) > 2) {
					continue;
				}
				// lattice point p, q: p along 0 degrees, q along 60 degrees
				list.add(new float[] {FLOWER * (p + q * 0.5F), FLOWER * q * 0.8660254F});
			}
		}
		return list.toArray(new float[0][]);
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.715F, 0.0045F), ring(r, 0.70F, 0.0032F)));
		float step = (float) (Math.PI * 2.0 / OUTER_RUNES);
		int k = Math.round(angle / step);
		float centre = k * step;
		float cx = (float) Math.cos(centre), cy = (float) Math.sin(centre);
		if (r > 0.80F && r < 0.905F) {
			int sign = LIFE[((k % OUTER_RUNES) + OUTER_RUNES) % OUTER_RUNES];
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx * 0.852F, cy * 0.852F, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx * 0.852F, y - cy * 0.852F), 0.014F));
			}
		}
		// a small leaf on the outer ring over every rune, pointing in
		if (r > 0.905F && r < 0.94F) {
			v = Math.max(v, petal(x, y, centre, 0.9F, 0.034F, 0.0115F, 0.0032F));
		}
		// the vine: a wave between the rings at 0.80 and 0.715, a bud on every outer bend and a pair of leaves on every inner one
		if (r > 0.715F && r < 0.80F) {
			float bend = (float) (Math.PI * 2.0 / VINE_BENDS);
			float wave = 0.7575F + 0.0145F * (float) Math.sin(angle * VINE_BENDS);
			v = Math.max(v, cover(Math.abs(r - wave), 0.0042F));
			float nodeStep = bend;
			int n = Math.round(angle / nodeStep);
			float na = n * nodeStep;
			float nx = (float) Math.cos(na), ny = (float) Math.sin(na);
			// the crest of the wave sits at the quarter turns of sin; the buds go on the crests facing out, the leaves on the troughs
			float crest = (Math.round(angle / bend - 0.25F) + 0.25F) * bend;
			v = Math.max(v, disc((float) Math.hypot(x - (float) Math.cos(crest) * 0.78F, y - (float) Math.sin(crest) * 0.78F), 0.0105F));
			float trough = (Math.round(angle / bend + 0.25F) - 0.25F) * bend;
			v = Math.max(v, petal(x, y, trough + 0.04F, 0.725F, 0.065F, 0.0185F, 0.0034F));
			v = Math.max(v, petal(x, y, trough - 0.04F, 0.725F, 0.065F, 0.0185F, 0.0034F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.665F, 0.0055F), ring(r, 0.65F, 0.0032F)), Math.max(ring(r, 0.555F, 0.0045F), ring(r, 0.54F, 0.0032F)));
		// the second rune band the other way round
		if (r > 0.555F && r < 0.65F) {
			float step = (float) (Math.PI * 2.0 / INNER_RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int slot = INNER_RUNES - 1 - (((k % INNER_RUNES) + INNER_RUNES) % INNER_RUNES);
			float cx = (float) Math.cos(centre) * 0.6025F, cy = (float) Math.sin(centre) * 0.6025F;
			if (SEED[slot] >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre + (float) Math.PI, 0.027F, EmberSeal.SIGNS[SEED[slot]], 0.0034F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.011F));
			}
		}
		// the petal ring: sixteen petals pointing out, a bud between each pair
		if (r > 0.43F && r < 0.54F) {
			float step = (float) (Math.PI * 2.0 / PETALS);
			int k = Math.round(angle / step);
			v = Math.max(v, petal(x, y, k * step, 0.425F, 0.115F, 0.036F, 0.0045F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			v = Math.max(v, disc((float) Math.hypot(x - (float) Math.cos(mid) * 0.5F, y - (float) Math.sin(mid) * 0.5F), 0.0085F));
		}
		// the flower of life, closed by a ring, and a little blossom at its heart
		if (r < 0.42F) {
			v = Math.max(v, ring(r, 0.405F, 0.0045F));
			for (float[] c : FLOWER_CENTRES) {
				v = Math.max(v, ring((float) Math.hypot(x - c[0], y - c[1]), FLOWER, 0.0032F));
			}
			float step = (float) (Math.PI / 3.0);
			v = Math.max(v, petal(x, y, Math.round(angle / step) * step, 0.0F, 0.125F, 0.04F, 0.004F));
			v = Math.max(v, disc(r, 0.022F));
		}
		return v;
	}
}
