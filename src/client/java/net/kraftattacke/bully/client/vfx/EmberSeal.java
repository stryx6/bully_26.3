package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle of the Ember Lance. Outer ring: a band of the 24 runes of the Elder Futhark, set upright round the circle between
 * double rings. Inner seal: a hexagram of two triangles with a node at every tip, and flames (a large and a small one inside it)
 * pointing at the tips, round a burning centre.
 */
public final class EmberSeal implements SealDesign {
	public static final EmberSeal INSTANCE = new EmberSeal();

	private static final int RUNES = 24;
	private static final float BAND = 0.80F;
	private static final float RUNE_SIZE = 0.052F;
	private static final float HEX = 0.585F;
	private static final Colors COLORS = new Colors(0xFFA820, 0xFFC48A, 0xFF9C45, 0xFF6A14, 0xFFF1DC, 0xFFC48A, 0xD0480E);

	/** The 24 signs in order: fehu uruz thurisaz ansuz raido kenaz gebo wunjo hagalaz naudiz isa jera eihwaz perthro algiz sowilo tiwaz berkano ehwaz mannaz laguz ingwaz dagaz othala. */
	private static final float[][][] SIGNS = {
			{{0, -1, 0, 1}, {0, 0.1F, 0.5F, 0.55F}, {0, 0.6F, 0.5F, 1.0F}},
			{{-0.45F, -1, -0.45F, 1}, {-0.45F, 1, 0.45F, 0.3F}, {0.45F, 0.3F, 0.45F, -1}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 0.6F, 0.4F, 0.2F}, {0.4F, 0.2F, -0.3F, -0.2F}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 1, 0.4F, 0.4F}, {-0.3F, 0.2F, 0.4F, -0.4F}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 1, 0.4F, 0.5F}, {0.4F, 0.5F, -0.3F, 0}, {-0.3F, 0, 0.4F, -1}},
			{{0.35F, 0.7F, -0.3F, 0}, {-0.3F, 0, 0.35F, -0.7F}},
			{{-0.4F, -0.9F, 0.4F, 0.9F}, {-0.4F, 0.9F, 0.4F, -0.9F}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 1, 0.4F, 0.5F}, {0.4F, 0.5F, -0.3F, 0}},
			{{-0.35F, -1, -0.35F, 1}, {0.35F, -1, 0.35F, 1}, {-0.35F, 0.25F, 0.35F, -0.25F}},
			{{0, -1, 0, 1}, {-0.4F, -0.2F, 0.4F, 0.4F}},
			{{0, -1, 0, 1}},
			{{0, 0.9F, -0.4F, 0.4F}, {-0.4F, 0.4F, 0, -0.1F}, {0, 0.1F, 0.4F, -0.4F}, {0.4F, -0.4F, 0, -0.9F}},
			{{0, -1, 0, 1}, {0, 1, 0.35F, 0.55F}, {0, -1, -0.35F, -0.55F}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 0.9F, 0.4F, 0.55F}, {0.4F, 0.55F, 0.4F, -0.55F}, {0.4F, -0.55F, -0.3F, -0.9F}},
			{{0, -1, 0, 1}, {0, 0.1F, -0.45F, 0.8F}, {0, 0.1F, 0.45F, 0.8F}},
			{{0.3F, 1, -0.3F, 0.35F}, {-0.3F, 0.35F, 0.3F, -0.35F}, {0.3F, -0.35F, -0.3F, -1}},
			{{0, -1, 0, 1}, {0, 1, -0.4F, 0.45F}, {0, 1, 0.4F, 0.45F}},
			{{-0.3F, -1, -0.3F, 1}, {-0.3F, 1, 0.35F, 0.5F}, {0.35F, 0.5F, -0.3F, 0.05F}, {-0.3F, 0.05F, 0.35F, -0.5F}, {0.35F, -0.5F, -0.3F, -1}},
			{{-0.4F, -1, -0.4F, 1}, {0.4F, -1, 0.4F, 1}, {-0.4F, 1, 0, 0.2F}, {0.4F, 1, 0, 0.2F}},
			{{-0.4F, -1, -0.4F, 1}, {0.4F, -1, 0.4F, 1}, {-0.4F, 1, 0.4F, 0}, {0.4F, 1, -0.4F, 0}},
			{{-0.1F, -1, -0.1F, 1}, {-0.1F, 1, 0.4F, 0.5F}},
			{{0, 0.9F, 0.4F, 0}, {0.4F, 0, 0, -0.9F}, {0, -0.9F, -0.4F, 0}, {-0.4F, 0, 0, 0.9F}},
			{{-0.4F, -0.9F, -0.4F, 0.9F}, {0.4F, -0.9F, 0.4F, 0.9F}, {-0.4F, 0.9F, 0.4F, -0.9F}, {-0.4F, -0.9F, 0.4F, 0.9F}},
			{{0, 0.9F, 0.38F, 0.45F}, {0.38F, 0.45F, 0, 0}, {0, 0, -0.38F, 0.45F}, {-0.38F, 0.45F, 0, 0.9F}, {0, 0, -0.4F, -0.9F}, {0, 0, 0.4F, -0.9F}},
	};

	private static final float[] TRIANGLE_A = triangle(0);
	private static final float[] TRIANGLE_B = triangle(1);

	private EmberSeal() {
	}

	private static float[] triangle(int first) {
		float[] points = new float[6];
		for (int i = 0; i < 3; i++) {
			double angle = Math.toRadians(-90.0 + 60.0 * (first + 2 * i));
			points[i * 2] = (float) (Math.cos(angle) * HEX);
			points[i * 2 + 1] = (float) (Math.sin(angle) * HEX);
		}
		return points;
	}

	@Override
	public String id() {
		return "ember";
	}

	@Override
	public Colors colors() {
		return COLORS;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float v = Math.max(Math.max(ring(r, 0.935F, 0.0045F), ring(r, 0.912F, 0.0022F)), Math.max(ring(r, 0.705F, 0.004F), ring(r, 0.685F, 0.002F)));
		if (r > 0.69F && r < 0.92F) {
			float angle = (float) Math.atan2(y, x);
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = ((k % RUNES) + RUNES) % RUNES;
			v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * BAND, (float) Math.sin(centre) * BAND, centre, RUNE_SIZE, SIGNS[sign], 0.0078F));
			// a hairline between neighbouring signs
			float rel = angle - (float) (Math.floor(angle / step) * step);
			float arc = r * Math.min(rel, step - rel);
			if (r > 0.715F && r < 0.90F) {
				v = Math.max(v, cover(arc, 0.0016F) * 0.85F);
			}
		}
		return Math.max(v, 0.08F * (float) Math.exp(-Math.pow((r - BAND) / 0.1F, 2)));
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float v = Math.max(Math.max(ring(r, 0.645F, 0.005F), ring(r, 0.62F, 0.0022F)), Math.max(ring(r, 0.35F, 0.004F), ring(r, 0.14F, 0.0035F)));
		v = Math.max(v, Math.max(outline(x, y, TRIANGLE_A, true, 0.0042F), outline(x, y, TRIANGLE_B, true, 0.0042F)));
		for (int k = 0; k < 6; k++) {
			double angle = Math.toRadians(-90.0 + 60.0 * k);
			float tx = (float) Math.cos(angle) * HEX, ty = (float) Math.sin(angle) * HEX;
			float d = (float) Math.hypot(x - tx, y - ty);
			v = Math.max(v, Math.max(disc(d, 0.026F), ring(d, 0.045F, 0.0025F)));
			v = Math.max(v, flame(x, y, (float) angle, 0.17F, 0.17F, 0.052F));
			v = Math.max(v, flame(x, y, (float) angle, 0.21F, 0.09F, 0.026F));
		}
		v = Math.max(v, disc(r, 0.085F));
		if (r > 0.15F && r < 0.21F) {
			float angle = (float) Math.atan2(y, x);
			float step = (float) (Math.PI / 6.0);
			float rel = Math.abs(angle - Math.round(angle / step) * step);
			v = Math.max(v, cover(r * rel, 0.003F));
		}
		return Math.max(v, 0.07F * (float) Math.exp(-Math.pow(r / 0.5F, 2)));
	}

	/** Outline of a flame pointing along angle: widest near the base, curling a little, pointed at the tip. */
	private static float flame(float x, float y, float angle, float base, float length, float width) {
		float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
		float along = x * cos + y * sin - base;
		float t = along / length;
		if (t < 0.0F || t > 1.0F) {
			return 0.0F;
		}
		float across = -x * sin + y * cos - 0.3F * width * (float) Math.sin(Math.PI * t);
		float half = width * (float) Math.sin(Math.PI * Math.pow(t, 0.65));
		return cover(Math.abs(Math.abs(across) - half) * 0.85F, 0.0035F);
	}
}
