package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The charged seals behind the caster's shoulders: the ground circle's motifs with fewer rings. Outer ring: double rings, 16 runes and a
 * ring of zigzag bolts. Inner ring: a broken cloud ring, eight long bolts pointing outward and a small lightning star.
 */
public final class StormPortalSeal implements SealDesign {
	public static final StormPortalSeal INSTANCE = new StormPortalSeal();
	private static final Colors COLORS = new Colors(StormPalette.ELECTRIC, StormPalette.PALE, StormPalette.GOLD, StormPalette.ELECTRIC, StormPalette.PALE, StormPalette.GOLD, StormPalette.HALO);
	private static final int[] PHRASE = {16, 8, 1, 9, 22, 18, 4, -1, 15, 16, 23, 4, 19, -1, 23, -1};
	private static final int BOLTS = 24;
	private static final int LONG_BOLTS = 8;

	private StormPortalSeal() {
	}

	@Override
	public String id() {
		return "storm_portal";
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
		return StormGroundSeal.INSTANCE.lineColours();
	}

	@Override
	public double outerSpin() {
		return -0.9;
	}

	@Override
	public double innerSpin() {
		return 1.4;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.95F, 0.0075F), ring(r, 0.93F, 0.0035F)), Math.max(ring(r, 0.80F, 0.0055F), ring(r, 0.785F, 0.0035F)));
		v = Math.max(v, Math.max(ring(r, 0.70F, 0.005F), ring(r, 0.685F, 0.0035F)));
		if (r > 0.80F && r < 0.93F) {
			float step = (float) (Math.PI * 2.0 / PHRASE.length);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = PHRASE[((k % PHRASE.length) + PHRASE.length) % PHRASE.length];
			float cx = (float) Math.cos(centre) * 0.865F, cy = (float) Math.sin(centre) * 0.865F;
			v = Math.max(v, sign >= 0 ? glyph(x, y, cx, cy, centre, 0.048F, EmberSeal.SIGNS[sign], 0.0055F) : diamond(x, y, cx, cy, centre, 0.034F, 0.018F, 0.0045F));
		}
		if (r > 0.70F && r < 0.785F) {
			float step = (float) (Math.PI * 2.0 / BOLTS);
			v = Math.max(v, StormGroundSeal.zig(x, y, Math.round(angle / step) * step, 0.708F, 0.778F, 0.02F, 4, 0.0045F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(ring(r, 0.62F, 0.006F), ring(r, 0.605F, 0.0035F));
		v = Math.max(v, StormGroundSeal.arcs(r, angle, 0.54F, 0.005F, 8, 0.7F, 0.0F));
		if (r > 0.25F && r < 0.60F) {
			float step = (float) (Math.PI * 2.0 / LONG_BOLTS);
			v = Math.max(v, StormGroundSeal.zig(x, y, Math.round(angle / step) * step, 0.26F, 0.595F, 0.06F, 5, 0.0075F));
		}
		if (r < 0.25F) {
			v = Math.max(v, StormGroundSeal.star(x, y, 0.0F, 6, 0.22F, 0.085F, 0.0065F));
			v = Math.max(v, ring(r, 0.04F, 0.005F));
		}
		return v;
	}
}
