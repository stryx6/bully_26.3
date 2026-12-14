package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * Where the Fallen Seraph lands: the mark of a leap and of a dive, thin line art on the ground.
 * <p>
 * Outer ring: double rings, a band of twenty runes, a ring of beads between two more rings.
 * <p>
 * Inner ring: eight long blades falling point first into the middle, a diamond and a dot between each pair, and at the centre a
 * sword stuck point down inside a ring, the sign of the fallen.
 */
public final class FallenLandingSeal implements SealDesign {
	public static final FallenLandingSeal INSTANCE = new FallenLandingSeal();
	private static final Colors COLORS = new Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);
	private static final int RUNES = 20;
	private static final int BLADES = 8;
	private static final int BEADS = 56;
	/** Sign numbers into EmberSeal.SIGNS, -1 is a space. */
	private static final int[] PHRASE = {7, 13, 2, 20, -1, 11, 5, 16, 9, -1, 3, 21, 14, 8, -1, 19, 1, 12, 6, -1};
	/** The sword: a pointed blade down to a guard, y runs down the picture. */
	private static final float[] SWORD = {0.0F, 0.18F, 0.032F, -0.03F, 0.032F, -0.11F, -0.032F, -0.11F, -0.032F, -0.03F};

	private FallenLandingSeal() {
	}

	@Override
	public String id() {
		return "fallen_landing";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	@Override
	public boolean lineArt() {
		return true;
	}

	/** White-hot core, yellow body, gold edge, and a deep ember halo: the fallen side shows in the red. */
	@Override
	public int[] lineColours() {
		return new int[] {FxPalette.LANCE_WHITE_HOT, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, 0xD8401A};
	}

	@Override
	public double outerSpin() {
		return -0.3;
	}

	@Override
	public double innerSpin() {
		return 0.9;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.885F, 0.005F), ring(r, 0.765F, 0.005F)));
		v = Math.max(v, Math.max(ring(r, 0.74F, 0.0032F), ring(r, 0.705F, 0.0045F)));
		// the rune band between the rings at 0.885 and 0.765
		if (r > 0.765F && r < 0.885F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = PHRASE[((k % RUNES) + RUNES) % RUNES];
			float cx = (float) Math.cos(centre) * 0.825F, cy = (float) Math.sin(centre) * 0.825F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.038F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.013F));
			}
		}
		// beads between the two inner rings
		if (r > 0.705F && r < 0.74F) {
			float step = (float) (Math.PI * 2.0 / BEADS);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.7225F, r * rel), 0.0085F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.65F, 0.0055F), ring(r, 0.635F, 0.0032F)), Math.max(ring(r, 0.265F, 0.0045F), ring(r, 0.25F, 0.0032F)));
		if (r > 0.27F && r < 0.63F) {
			float step = (float) (Math.PI * 2.0 / BLADES);
			float a = Math.round(angle / step) * step;
			// a blade lies on each ray, its point towards the middle
			v = Math.max(v, leafOutline(x, y, a + (float) Math.PI, -0.60F, 0.31F, 0.085F, 0.0055F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			float mx = (float) Math.cos(mid), my = (float) Math.sin(mid);
			v = Math.max(v, diamond(x, y, mx * 0.47F, my * 0.47F, mid, 0.055F, 0.02F, 0.0035F));
			v = Math.max(v, disc((float) Math.hypot(x - mx * 0.585F, y - my * 0.585F), 0.0085F));
			v = Math.max(v, line(x, y, mx * 0.34F, my * 0.34F, mx * 0.40F, my * 0.40F, 0.0035F));
		}
		// the sword in the middle, with its guard and a pommel
		if (r < 0.24F) {
			v = Math.max(v, outline(x, y, SWORD, true, 0.0042F));
			v = Math.max(v, line(x, y, -0.095F, -0.06F, 0.095F, -0.06F, 0.0045F));
			v = Math.max(v, line(x, y, 0.0F, -0.06F, 0.0F, 0.13F, 0.003F));
			v = Math.max(v, disc((float) Math.hypot(x, y + 0.155F), 0.017F));
		}
		return v;
	}
}
