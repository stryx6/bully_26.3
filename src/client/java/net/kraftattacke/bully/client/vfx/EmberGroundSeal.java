package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle the Ember Lance casts on the ground, thin line art on nothing: the world shows through between the lines.
 * <p>
 * Outer ring: double rings, a band of 24 Elder Futhark runes (FIRE BURNS BRIGHT FIRE), a ring of beads, more double rings.
 * <p>
 * Inner ring: a second, smaller rune band running the other way round, an ornament ring of twenty flame tongues pointing outward with
 * a diamond and an ember dot between each pair, and a sun at the centre with twelve petals.
 */
public final class EmberGroundSeal implements SealDesign {
	public static final EmberGroundSeal INSTANCE = new EmberGroundSeal();
	private static final Colors COLORS = new Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);
	private static final int OUTER_RUNES = 24;
	private static final int INNER_RUNES = 36;
	private static final int FLAMES = 20;

	private EmberGroundSeal() {
	}

	@Override
	public String id() {
		return "ember_ground";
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
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.785F, 0.0032F), Math.max(ring(r, 0.745F, 0.0045F), ring(r, 0.73F, 0.0032F))));
		// the big rune band between the rings at 0.905 and 0.80
		if (r > 0.80F && r < 0.905F) {
			float step = (float) (Math.PI * 2.0 / OUTER_RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = EmberSeal.PHRASE[((k % OUTER_RUNES) + OUTER_RUNES) % OUTER_RUNES];
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.014F));
			}
		}
		// beads on the ring between the two double rings
		if (r > 0.745F && r < 0.80F) {
			float step = (float) (Math.PI * 2.0 / 48.0);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.7725F, r * rel), 0.0095F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.69F, 0.0055F), ring(r, 0.675F, 0.0032F)), Math.max(ring(r, 0.575F, 0.0045F), ring(r, 0.56F, 0.0032F)));
		v = Math.max(v, Math.max(ring(r, 0.44F, 0.005F), ring(r, 0.425F, 0.0032F)));
		// the second rune band, smaller, reading the other way round
		if (r > 0.575F && r < 0.675F) {
			float step = (float) (Math.PI * 2.0 / INNER_RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int slot = INNER_RUNES - 1 - (((k % INNER_RUNES) + INNER_RUNES) % INNER_RUNES);
			v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.625F, (float) Math.sin(centre) * 0.625F, centre + (float) Math.PI, 0.026F, EmberSeal.SIGNS[slot % 24], 0.0034F));
		}
		// the ornament ring: flame tongues pointing outward, and between each pair a diamond and an ember dot
		if (r > 0.44F && r < 0.57F) {
			float step = (float) (Math.PI * 2.0 / FLAMES);
			int k = Math.round(angle / step);
			float a = k * step;
			v = Math.max(v, leafOutline(x, y, a, 0.45F, 0.115F, 0.03F, 0.0065F));
			// the diamonds sit between two flames, so they have their own sector
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			float mx = (float) Math.cos(mid), my = (float) Math.sin(mid);
			v = Math.max(v, diamond(x, y, mx * 0.5F, my * 0.5F, mid, 0.045F, 0.016F, 0.0035F));
			v = Math.max(v, disc((float) Math.hypot(x - mx * 0.455F, y - my * 0.455F), 0.0085F));
		}
		// the sun: twelve petals, a ring and a core
		if (r < 0.40F) {
			float petalStep = (float) (Math.PI / 6.0);
			float petal = Math.round(angle / petalStep) * petalStep;
			v = Math.max(v, leafOutline(x, y, petal, 0.13F, 0.23F, 0.05F, 0.0065F));
			v = Math.max(v, Math.max(ring(r, 0.36F, 0.0038F), Math.max(ring(r, 0.115F, 0.0045F), disc(r, 0.04F))));
		}
		return v;
	}
}
