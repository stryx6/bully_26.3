package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The small fire seals that open behind the caster before the spears push out of them (about a block across, so bold strokes):
 * outer ring with an ornamental band of beads and a wave line between concentric rings, inner ring with a sun and sixteen rays.
 */
public final class EmberPortalSeal implements SealDesign {
	public static final EmberPortalSeal INSTANCE = new EmberPortalSeal();
	private static final Colors COLORS = new Colors(FxPalette.LANCE_GOLD, FxPalette.LANCE_YELLOW, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_RED);

	private EmberPortalSeal() {
	}

	@Override
	public String id() {
		return "ember_portal";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	/** Flat bands from the rim inwards: pale rim ring, yellow beads, gold wave; orange rings, gold rays, white-hot sun. */
	@Override
	public int shade(int ring, float r) {
		if (ring == 0) {
			return r >= 0.92F ? FxPalette.LANCE_PALE : r >= 0.8F ? FxPalette.LANCE_YELLOW : FxPalette.LANCE_GOLD;
		}
		return r >= 0.5F ? FxPalette.LANCE_ORANGE : r >= 0.2F ? FxPalette.LANCE_GOLD : FxPalette.LANCE_WHITE_HOT;
	}

	@Override
	public double outerSpin() {
		return -0.9;
	}

	@Override
	public double innerSpin() {
		return 1.3;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.945F, 0.016F), ring(r, 0.895F, 0.006F)), Math.max(ring(r, 0.80F, 0.01F), ring(r, 0.68F, 0.007F)));
		// a band of beads between the first two rings
		if (r > 0.80F && r < 0.9F) {
			float step = (float) (Math.PI * 2.0 / 28.0);
			float rel = angle - Math.round(angle / step) * step;
			float d = (float) Math.hypot(r - 0.85F, r * rel);
			v = Math.max(v, disc(d, 0.022F));
		}
		// a wave line between the inner two rings
		float wave = 0.74F + 0.028F * (float) Math.sin(angle * 14.0F);
		v = Math.max(v, cover(Math.abs(r - wave) * 0.92F, 0.007F));
		return Math.max(v, 0.16F * (float) Math.exp(-Math.pow((r - 0.945F) / 0.03F, 2)));
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.60F, 0.012F), ring(r, 0.54F, 0.006F)), Math.max(ring(r, 0.33F, 0.006F), ring(r, 0.215F, 0.009F)));
		v = Math.max(v, disc(r, 0.14F));
		// sixteen rays, alternately long and short
		if (r > 0.22F && r < 0.54F) {
			float step = (float) (Math.PI / 8.0);
			int k = Math.round(angle / step);
			float rel = Math.abs(angle - k * step);
			float reach = k % 2 == 0 ? 0.52F : 0.42F;
			if (r < reach) {
				v = Math.max(v, cover(r * rel, k % 2 == 0 ? 0.011F : 0.007F));
			}
		}
		return Math.max(v, 0.2F * (float) Math.exp(-Math.pow(r / 0.45F, 2)));
	}
}
