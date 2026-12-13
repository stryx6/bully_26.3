package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.BloomGroundSeal.petal;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The seal that stands upright behind the caster while Life Bloom charges: a big blossom in thin green line art.
 * <p>
 * Outer ring: double rings, a ring of beads and a band of 18 runes (LIFE BLOOMS GROW). Inner ring: eight large petals with a smaller
 * petal between each pair, a ring of eight buds, and a small flower of life at the heart.
 */
public final class BloomBackSeal implements SealDesign {
	public static final BloomBackSeal INSTANCE = new BloomBackSeal();

	private static final int[] LINES = {FxPalette.BLOOM_WHITE, FxPalette.BLOOM_PALE, FxPalette.BLOOM_SPRING, FxPalette.BLOOM_HALO};
	private static final Colors COLORS = new Colors(FxPalette.BLOOM_SPRING, FxPalette.BLOOM_LEAF, FxPalette.BLOOM_HALO, FxPalette.BLOOM_SPRING, FxPalette.BLOOM_WHITE, FxPalette.BLOOM_HALO, FxPalette.BLOOM_DEEP);
	private static final int RUNES = 18;
	/** LIFE BLOOMS GROW in sign numbers (see EmberSeal.SIGNS), -1 is a space. */
	private static final int[] PHRASE = {20, 10, 0, 18, -1, 17, 20, 23, 23, 19, 15, -1, 6, 4, 23, 7, -1, -1};
	private static final float HEART = 0.085F;

	private BloomBackSeal() {
	}

	@Override
	public String id() {
		return "bloom_back";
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

	@Override
	public double outerSpin() {
		return -0.6;
	}

	@Override
	public double innerSpin() {
		return 0.5;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.90F, 0.005F), ring(r, 0.76F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.74F, 0.0032F), ring(r, 0.72F, 0.0045F)));
		if (r > 0.76F && r < 0.90F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			float cx = (float) Math.cos(centre) * 0.83F, cy = (float) Math.sin(centre) * 0.83F;
			int sign = PHRASE[((k % RUNES) + RUNES) % RUNES];
			v = Math.max(v, sign >= 0 ? glyph(x, y, cx, cy, centre, 0.046F, EmberSeal.SIGNS[sign], 0.0045F) : disc((float) Math.hypot(x - cx, y - cy), 0.016F));
		}
		// beads between the two outer rings
		if (r > 0.90F && r < 0.94F) {
			float step = (float) (Math.PI * 2.0 / 36.0);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.92F, r * rel), 0.0095F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = ring(r, 0.69F, 0.0055F);
		float big = (float) (Math.PI / 4.0);
		// eight large petals, and eight smaller ones between them (drawn one by one, they are wider than a sector)
		for (int i = 0; i < 8; i++) {
			float a = i * big;
			v = Math.max(v, petal(x, y, a, 0.17F, 0.5F, 0.15F, 0.0045F));
			v = Math.max(v, petal(x, y, a + big / 2.0F, 0.17F, 0.38F, 0.075F, 0.004F));
		}
		// a bud on the ring in front of every large petal, a dot in front of every small one
		float bud = Math.round(angle / big) * big;
		v = Math.max(v, disc((float) Math.hypot(x - (float) Math.cos(bud) * 0.64F, y - (float) Math.sin(bud) * 0.64F), 0.014F));
		float between = (Math.round(angle / big - 0.5F) + 0.5F) * big;
		v = Math.max(v, disc((float) Math.hypot(x - (float) Math.cos(between) * 0.64F, y - (float) Math.sin(between) * 0.64F), 0.008F));
		// a small flower of life at the heart
		if (r < 0.2F) {
			v = Math.max(v, ring(r, HEART, 0.0032F));
			for (int i = 0; i < 6; i++) {
				float a = i * (float) (Math.PI / 3.0);
				v = Math.max(v, ring((float) Math.hypot(x - (float) Math.cos(a) * HEART, y - (float) Math.sin(a) * HEART), HEART, 0.0032F));
			}
			v = Math.max(v, disc(r, 0.02F));
		}
		return v;
	}
}
