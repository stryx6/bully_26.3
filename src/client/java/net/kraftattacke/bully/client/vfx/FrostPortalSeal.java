package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The frost seal that stands behind the caster and pushes ice crystals out: double rings, a ring of beads and a band of 12 runes, then a
 * double hexagon round a snowflake. Fewer lines than the ground circle, so it still reads when it is small.
 */
public final class FrostPortalSeal implements SealDesign {
	public static final FrostPortalSeal INSTANCE = new FrostPortalSeal();
	private static final Colors COLORS = new Colors(FxPalette.FROST_PALE, FxPalette.FROST_WHITE, FxPalette.FROST_DEEP, FxPalette.FROST_PALE, FxPalette.FROST_WHITE, FxPalette.FROST_DEEP, FxPalette.FROST_DEEP);
	private static final int RUNES = 12;
	private static final float[] HEX_OUTER = FrostGroundSeal.hexagon(0.66F);
	private static final float[] HEX_INNER = FrostGroundSeal.hexagon(0.645F);

	private FrostPortalSeal() {
	}

	@Override
	public String id() {
		return "frost_portal";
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
		return FrostGroundSeal.INSTANCE.lineColours();
	}

	@Override
	public double outerSpin() {
		return -0.7;
	}

	@Override
	public double innerSpin() {
		return 1.0;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.95F, 0.009F), ring(r, 0.925F, 0.0035F)), Math.max(ring(r, 0.865F, 0.005F), ring(r, 0.72F, 0.0065F)));
		v = Math.max(v, ring(r, 0.705F, 0.0035F));
		if (r > 0.72F && r < 0.865F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			int sign = new int[] {0, 4, 23, 15, 16, 10, 5, 18, 20, 22, 8, 3}[((k % RUNES) + RUNES) % RUNES];
			float centre = k * step;
			v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.7925F, (float) Math.sin(centre) * 0.7925F, centre, 0.048F, EmberSeal.SIGNS[sign], 0.0055F));
		}
		if (r > 0.865F && r < 0.925F) {
			float step = (float) (Math.PI * 2.0 / 36.0);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.895F, r * rel), 0.011F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float v = Math.max(outline(x, y, HEX_OUTER, true, 0.0065F), outline(x, y, HEX_INNER, true, 0.0035F));
		v = Math.max(v, ring(r, 0.33F, 0.0045F));
		if (r < 0.64F) {
			v = Math.max(v, FrostGroundSeal.flake(x, y, 0.60F, 0.0075F));
			v = Math.max(v, disc(r, 0.04F));
		}
		return v;
	}
}
