package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle the Frost Burst casts on the ground: thin ice blue line art with nothing filled in, built on sixes.
 * <p>
 * Outer ring: double rings, a band of 24 runes (FROST COLD ICE FROST), a ring of beads with six ice crystals standing in it, more rings.
 * <p>
 * Inner ring: a double hexagon with a diamond in every corner, a small rune band and a snowflake of six arms in the middle.
 */
public final class FrostGroundSeal implements SealDesign {
	public static final FrostGroundSeal INSTANCE = new FrostGroundSeal();
	private static final Colors COLORS = new Colors(FxPalette.FROST_PALE, FxPalette.FROST_WHITE, FxPalette.FROST_DEEP, FxPalette.FROST_PALE, FxPalette.FROST_WHITE, FxPalette.FROST_DEEP, FxPalette.FROST_DEEP);
	private static final int OUTER_RUNES = 24;
	private static final int INNER_RUNES = 36;
	/** FROST COLD ICE FROST in sign numbers (see EmberSeal.SIGNS), -1 is a space. */
	private static final int[] PHRASE = {0, 4, 23, 15, 16, -1, 5, 23, 20, 22, -1, 10, 5, 18, -1, 0, 4, 23, 15, 16, -1, -1, -1, -1};
	private static final int[] INNER_PHRASE = {0, 4, 23, 15, 16, -1};
	private static final float[] HEX_OUTER = hexagon(0.69F);
	private static final float[] HEX_INNER = hexagon(0.675F);
	private static final float[] HEX_CENTRE = hexagon(0.075F);

	private FrostGroundSeal() {
	}

	@Override
	public String id() {
		return "frost_ground";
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
		return new int[] {FxPalette.FROST_WHITE, FxPalette.FROST_PALE, FxPalette.FROST_ICE, FxPalette.FROST_DEEP};
	}

	@Override
	public double outerSpin() {
		return -0.2;
	}

	@Override
	public double innerSpin() {
		return 0.35;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.785F, 0.0032F), Math.max(ring(r, 0.745F, 0.0045F), ring(r, 0.73F, 0.0032F))));
		if (r > 0.80F && r < 0.905F) {
			float step = (float) (Math.PI * 2.0 / OUTER_RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = PHRASE[((k % OUTER_RUNES) + OUTER_RUNES) % OUTER_RUNES];
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.014F));
			}
		}
		if (r > 0.745F && r < 0.80F) {
			// 48 beads, and in place of every eighth one a long crystal: six of them, one every sixty degrees
			float step = (float) (Math.PI * 2.0 / 48.0);
			int k = Math.round(angle / step);
			float rel = angle - k * step;
			if (Math.floorMod(k, 8) == 0) {
				v = Math.max(v, diamond(x, y, (float) Math.cos(k * step) * 0.7725F, (float) Math.sin(k * step) * 0.7725F, k * step, 0.033F, 0.012F, 0.003F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(r - 0.7725F, r * rel), 0.0095F));
			}
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(outline(x, y, HEX_OUTER, true, 0.0055F), outline(x, y, HEX_INNER, true, 0.0032F));
		v = Math.max(v, Math.max(ring(r, 0.545F, 0.0045F), ring(r, 0.43F, 0.0045F)));
		// a diamond in every corner of the hexagon, a bead in the middle of every side
		float corner = (float) (Math.PI / 3.0);
		float fromTop = angle + (float) (Math.PI / 2.0);
		float vertex = Math.round(fromTop / corner) * corner - (float) (Math.PI / 2.0);
		v = Math.max(v, diamond(x, y, (float) Math.cos(vertex) * 0.615F, (float) Math.sin(vertex) * 0.615F, vertex, 0.06F, 0.024F, 0.0035F));
		float side = vertex + corner / 2.0F;
		float sideX = (float) Math.cos(side), sideY = (float) Math.sin(side);
		float nearSide = (float) Math.hypot(x - sideX * 0.6F, y - sideY * 0.6F);
		float otherSide = (float) Math.hypot(x - (float) Math.cos(side - corner) * 0.6F, y - (float) Math.sin(side - corner) * 0.6F);
		v = Math.max(v, disc(Math.min(nearSide, otherSide), 0.0085F));
		// the small rune band between the rings at 0.545 and 0.43
		if (r > 0.43F && r < 0.545F) {
			float step = (float) (Math.PI * 2.0 / INNER_RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = INNER_PHRASE[(((INNER_RUNES - k) % INNER_RUNES) + INNER_RUNES) % INNER_PHRASE.length];
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.4875F, (float) Math.sin(centre) * 0.4875F, centre + (float) Math.PI, 0.026F, EmberSeal.SIGNS[sign], 0.0034F));
			}
		}
		if (r < 0.40F) {
			v = Math.max(v, flake(x, y, 0.37F, 0.0058F));
			v = Math.max(v, outline(x, y, HEX_CENTRE, true, 0.0045F));
			v = Math.max(v, disc(r, 0.02F));
		}
		return v;
	}

	/** The corners of a regular hexagon with a corner at the top. */
	static float[] hexagon(float radius) {
		float[] points = new float[12];
		for (int i = 0; i < 6; i++) {
			double a = Math.PI / 2.0 + i * Math.PI / 3.0;
			points[i * 2] = (float) Math.cos(a) * radius;
			points[i * 2 + 1] = (float) Math.sin(a) * radius;
		}
		return points;
	}

	/**
	 * A snowflake of six arms, one pointing up: every arm carries two pairs of side branches that lean outward and ends in a small
	 * diamond. Everything is drawn in the frame of the nearest arm, so the six are the same.
	 */
	static float flake(float x, float y, float size, float halfWidth) {
		float r = (float) Math.hypot(x, y);
		if (r > size * 1.05F) {
			return 0.0F;
		}
		float arm = (float) (Math.PI / 3.0);
		float a = (float) Math.atan2(y, x) - (float) (Math.PI / 2.0);
		a -= Math.round(a / arm) * arm;
		float u = r * (float) Math.cos(a), w = Math.abs(r * (float) Math.sin(a));
		float v = line(u, w, 0.0F, 0.0F, size * 0.9F, 0.0F, halfWidth);
		v = Math.max(v, line(u, w, size * 0.30F, 0.0F, size * 0.30F + size * 0.18F, size * 0.18F, halfWidth * 0.85F));
		v = Math.max(v, line(u, w, size * 0.58F, 0.0F, size * 0.58F + size * 0.14F, size * 0.14F, halfWidth * 0.85F));
		return Math.max(v, diamond(u, w, size * 0.96F, 0.0F, 0.0F, size * 0.1F, size * 0.045F, halfWidth * 0.7F));
	}
}
