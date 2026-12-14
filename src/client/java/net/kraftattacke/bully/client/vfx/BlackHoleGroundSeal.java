package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle the Black Hole casts on the ground, thin line art on nothing.
 * <p>
 * Outer ring: double rings, a band of 24 Elder Futhark runes (VOID DEVOURS ALL LIGHT), and below it five gravity rings that crowd
 * closer together toward the middle.
 * <p>
 * Inner ring: three orbit ellipses with a planet on each, three log spiral arms, a scatter of star dots, and the eye of the void at
 * the centre.
 */
public final class BlackHoleGroundSeal implements SealDesign {
	public static final BlackHoleGroundSeal INSTANCE = new BlackHoleGroundSeal();
	private static final Colors COLORS = new Colors(0xD84CFF, 0x7326D9, 0x4B35C8, 0xD84CFF, 0x7326D9, 0x4B35C8, 0x2A1070);
	/** white hot core, magenta body, deep purple edge, cold violet halo */
	private static final int[] LINES = {0xFFF6FF, 0xD84CFF, 0x7326D9, 0x4B35C8};

	private static final int RUNES = 24;
	/** VOID DEVOURS ALL LIGHT in sign numbers (see EmberSeal.SIGNS), -1 is a space. */
	private static final int[] PHRASE = {1, 23, 10, 22, -1, 22, 18, 1, 23, 1, 4, 15, -1, 3, 20, 20, -1, 20, 10, 6, 8, 16, -1, -1};
	/** each gap is a little narrower than the one outside it */
	private static final float[] GRAVITY = {0.770F, 0.735F, 0.703F, 0.675F, 0.652F};
	private static final float ARM_GROWTH = 0.42F;
	private static final float ARM_FIRST = 0.14F;
	/** orbit: semi latus rectum, eccentricity, turn; the hole sits in one focus */
	private static final float[][] ORBITS = {{0.24F, 0.60F, 0.3F}, {0.24F, 0.60F, 0.3F + (float) Math.PI}};
	private static final float[] PLANET_AT = {1.1F, 1.9F};
	private static final float STAR_CELL = 0.12F;

	private BlackHoleGroundSeal() {
	}

	@Override
	public String id() {
		return "black_hole_ground";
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
		return LINES;
	}

	@Override
	public double outerSpin() {
		return -0.2;
	}

	@Override
	public double innerSpin() {
		return 0.3;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.958F, 0.007F), ring(r, 0.94F, 0.0032F)), Math.max(ring(r, 0.905F, 0.005F), ring(r, 0.80F, 0.005F)));
		if (r > 0.80F && r < 0.905F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = PHRASE[((k % RUNES) + RUNES) % RUNES];
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, disc((float) Math.hypot(x - cx, y - cy), 0.014F));
			}
		}
		if (r > 0.62F && r < 0.79F) {
			for (float g : GRAVITY) {
				v = Math.max(v, ring(r, g, 0.0032F));
			}
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(ring(r, 0.62F, 0.0045F), ring(r, 0.607F, 0.0032F));
		if (r > ARM_FIRST && r < 0.60F) {
			v = Math.max(v, arms(r, angle));
			for (int i = 0; i < ORBITS.length; i++) {
				v = Math.max(v, orbit(r, angle, ORBITS[i]));
				v = Math.max(v, planet(x, y, ORBITS[i], PLANET_AT[i]));
			}
			v = Math.max(v, stars(x, y));
		}
		if (r < 0.135F) {
			v = Math.max(v, eye(x, y, r));
		}
		return v;
	}

	/** Three log spiral arms: r = ARM_FIRST * e^(growth * turn). */
	private static float arms(float r, float angle) {
		float third = (float) (Math.PI * 2.0 / 3.0);
		float along = (float) Math.log(r / ARM_FIRST) / ARM_GROWTH;
		float off = (angle - along) % third;
		if (off < 0.0F) {
			off += third;
		}
		float nearest = Math.min(off, third - off);
		// perpendicular distance to the curve, the arm cuts the radius at a slant
		return cover(r * nearest * 0.92F, 0.0062F);
	}

	/** An ellipse with the hole in one focus: r = p / (1 + e cos(a - turn)). */
	private static float orbit(float r, float angle, float[] o) {
		float p = o[0], e = o[1];
		float a = angle - o[2];
		float denominator = 1.0F + e * (float) Math.cos(a);
		float wanted = p / denominator;
		float slope = e * (float) Math.sin(a) / denominator;
		return cover(Math.abs(r - wanted) / (float) Math.sqrt(1.0 + slope * slope), 0.0028F);
	}

	private static float planet(float x, float y, float[] o, float at) {
		float r = o[0] / (1.0F + o[1] * (float) Math.cos(at));
		float cx = (float) Math.cos(at + o[2]) * r, cy = (float) Math.sin(at + o[2]) * r;
		float d = (float) Math.hypot(x - cx, y - cy);
		return Math.max(disc(d, 0.016F), SealPaint.ring(d, 0.03F, 0.0030F));
	}

	/** One dot at most per square of the grid, so a pixel only looks at its own square. */
	private static float stars(float x, float y) {
		int ix = (int) Math.floor(x / STAR_CELL), iy = (int) Math.floor(y / STAR_CELL);
		int h = hash(ix, iy);
		if ((h & 3) != 0) {
			return 0.0F;
		}
		float sx = (ix + 0.25F + 0.5F * ((h >> 3) & 15) / 15.0F) * STAR_CELL;
		float sy = (iy + 0.25F + 0.5F * ((h >> 7) & 15) / 15.0F) * STAR_CELL;
		float d = (float) Math.hypot(x - sx, y - sy);
		float size = 0.006F + 0.007F * ((h >> 11) & 7) / 7.0F;
		float v = disc(d, size);
		if (((h >> 14) & 3) == 0) {
			float arm = size * 3.2F;
			v = Math.max(v, Math.max(line(x, y, sx - arm, sy, sx + arm, sy, 0.0030F), line(x, y, sx, sy - arm, sx, sy + arm, 0.0030F)));
		}
		return v;
	}

	/** The eye of the void: a lens, an iris ring and a black pupil, inside a ring. */
	private static float eye(float x, float y, float r) {
		float v = ring(r, 0.125F, 0.004F);
		if (Math.abs(x) < 0.112F) {
			float u = x / 0.11F;
			float lid = 0.055F * (1.0F - u * u);
			v = Math.max(v, cover(Math.abs(Math.abs(y) - lid) * 0.9F, 0.0035F));
		}
		return Math.max(v, Math.max(ring(r, 0.034F, 0.0035F), disc(r, 0.016F)));
	}

	private static int hash(int x, int y) {
		int h = x * 374761393 + y * 668265263;
		h = (h ^ (h >>> 13)) * 1274126177;
		return h ^ (h >>> 16);
	}
}
