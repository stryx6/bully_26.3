package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The seal under a falling feather of Vaelith's rain: line art like the other boss seals, a double ring with a rune band and beads,
 * and a single feather standing in the middle.
 */
public final class FeatherSeal implements SealDesign {
	public static final FeatherSeal RAIN = new FeatherSeal();

	private static final Colors COLORS = new Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE,
			FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);

	/** Barbs of the emblem feather: x0, y0, x1, y1, drawn on both sides of the quill. */
	private static final float[][] BARBS = barbs();

	private FeatherSeal() {
	}

	private static float[][] barbs() {
		float[][] out = new float[6][];
		for (int i = 0; i < out.length; i++) {
			float y = 0.3F - i * 0.1F;
			float t = (0.44F - y) / 0.88F;
			float reach = 0.17F * (float) Math.sin(Math.PI * Math.pow(t, 0.65)) * 0.85F;
			out[i] = new float[] {0.0F, y, reach, y - 0.09F};
		}
		return out;
	}

	@Override
	public String id() {
		return "boss_feather_rain";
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
		float v = Math.max(Math.max(ring(r, 0.95F, 0.007F), ring(r, 0.932F, 0.003F)), Math.max(ring(r, 0.78F, 0.005F), ring(r, 0.765F, 0.003F)));
		v = Math.max(v, BossSeals.runes(x, y, r, angle, 0.78F, 0.932F, 24, 0.046F, 7, 3));
		v = Math.max(v, ring(r, 0.66F, 0.0035F));
		if (r > 0.66F && r < 0.765F) {
			v = Math.max(v, BossSeals.beads(r, angle, 0.713F, 48, 0.009F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		if (r > 0.62F) {
			return 0.0F;
		}
		float v = Math.max(ring(r, 0.6F, 0.005F), ring(r, 0.585F, 0.003F));
		if (r < 0.58F) {
			float angle = (float) Math.atan2(y, x);
			if (r > 0.51F) {
				v = Math.max(v, BossSeals.beads(r, angle, 0.545F, 24, 0.011F));
			}
			v = Math.max(v, emblem(x, y));
		}
		return v;
	}

	/** One feather standing up in the middle: outline, quill running a little past the foot, barbs, and a bead at the tip. */
	private static float emblem(float x, float y) {
		float v = leafOutline(x, y, (float) -Math.PI / 2.0F, -0.44F, 0.88F, 0.17F, 0.006F);
		v = Math.max(v, line(x, y, 0.0F, 0.5F, 0.0F, -0.38F, 0.006F));
		for (float[] b : BARBS) {
			v = Math.max(v, Math.max(line(x, y, b[0], b[1], b[2], b[3], 0.0045F), line(x, y, b[0], b[1], -b[2], b[3], 0.0045F)));
		}
		return Math.max(v, disc((float) Math.hypot(x, y + 0.48F), 0.012F));
	}
}
