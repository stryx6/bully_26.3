package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle the Ember Lance casts on the ground: the Elder Futhark rune band and degree scale of the Ember seal outside, and inside a
 * wide ornamental band of wave lines and scrolling spirals round a small hexagram and a sun. Bold strokes so it reads from afar.
 */
public final class EmberGroundSeal implements SealDesign {
	public static final EmberGroundSeal INSTANCE = new EmberGroundSeal();
	private static final Colors COLORS = new Colors(FxPalette.LANCE_PALE, FxPalette.LANCE_GOLD, FxPalette.LANCE_GOLD, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_RED);
	private static final float STAR = 0.36F;
	private static final float[] TRIANGLE_A = triangle(0);
	private static final float[] TRIANGLE_B = triangle(1);

	private EmberGroundSeal() {
	}

	private static float[] triangle(int first) {
		float[] points = new float[6];
		for (int i = 0; i < 3; i++) {
			double angle = Math.toRadians(-90.0 + 60.0 * (first + 2 * i));
			points[i * 2] = (float) (Math.cos(angle) * STAR);
			points[i * 2 + 1] = (float) (Math.sin(angle) * STAR);
		}
		return points;
	}

	@Override
	public String id() {
		return "ember_ground";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	/** Flat bands of the lance palette from the rim inwards: pale rim, yellow degree scale, gold rune band, orange rings; inside yellow scrolls, gold star, white-hot sun. */
	@Override
	public int shade(int ring, float r) {
		if (ring == 0) {
			return r >= 0.93F ? FxPalette.LANCE_PALE : r >= 0.90F ? FxPalette.LANCE_YELLOW : r >= 0.755F ? FxPalette.LANCE_GOLD : FxPalette.LANCE_ORANGE;
		}
		return r >= 0.66F ? FxPalette.LANCE_ORANGE : r >= 0.47F ? FxPalette.LANCE_YELLOW : r >= 0.16F ? FxPalette.LANCE_GOLD : FxPalette.LANCE_WHITE_HOT;
	}

	@Override
	public float outer(float x, float y) {
		return EmberSeal.INSTANCE.outer(x, y);
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.69F, 0.009F), ring(r, 0.672F, 0.0028F)), Math.max(ring(r, 0.47F, 0.008F), ring(r, 0.455F, 0.0028F)));
		// the wide band: two wave lines crossing, and a spiral scroll between them every 20 degrees
		float waveA = 0.58F + 0.026F * (float) Math.sin(angle * 18.0F);
		float waveB = 0.58F + 0.026F * (float) Math.sin(angle * 18.0F + Math.PI);
		v = Math.max(v, Math.max(cover(Math.abs(r - waveA) * 0.93F, 0.005F), cover(Math.abs(r - waveB) * 0.93F, 0.005F)));
		if (r > 0.47F && r < 0.69F) {
			float step = (float) (Math.PI / 9.0);
			int k = Math.round(angle / step);
			float centre = k * step;
			float cx = (float) Math.cos(centre) * 0.58F, cy = (float) Math.sin(centre) * 0.58F;
			v = Math.max(v, spiral(x, y, cx, cy, k % 2 == 0 ? 1.0F : -1.0F));
		}
		// a small hexagram and a sun inside
		v = Math.max(v, Math.max(outline(x, y, TRIANGLE_A, true, 0.007F), outline(x, y, TRIANGLE_B, true, 0.007F)));
		v = Math.max(v, Math.max(disc(r, 0.075F), ring(r, 0.11F, 0.005F)));
		if (r > 0.12F && r < 0.2F) {
			float step = (float) (Math.PI / 8.0);
			int k = Math.round(angle / step);
			float reach = k % 2 == 0 ? 0.2F : 0.16F;
			if (r < reach) {
				v = Math.max(v, cover(r * Math.abs(angle - k * step), 0.004F));
			}
		}
		return Math.max(v, Math.max(0.16F * (float) Math.exp(-Math.pow((r - 0.69F) / 0.025F, 2)), 0.14F * (float) Math.exp(-Math.pow(r / 0.4F, 2))));
	}

	/** A scroll: a spiral of about two turns, winding in the given direction. */
	private static float spiral(float x, float y, float cx, float cy, float turn) {
		float dx = x - cx, dy = y - cy;
		float rho = (float) Math.hypot(dx, dy);
		if (rho > 0.075F) {
			return 0.0F;
		}
		float theta = (float) Math.atan2(dy, dx) * turn;
		float best = Float.MAX_VALUE;
		for (int n = 0; n < 3; n++) {
			float t = theta + (float) (Math.PI * 2.0 * n);
			if (t < 0.0F) {
				t += (float) (Math.PI * 2.0);
			}
			if (t <= 12.0F) {
				best = Math.min(best, Math.abs(rho - (0.006F + 0.0057F * t)));
			}
		}
		return cover(best, 0.0042F);
	}
}
