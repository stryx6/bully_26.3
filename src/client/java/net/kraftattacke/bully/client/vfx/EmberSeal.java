package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.outline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The circle of the Ember Lance, a fire seal in two rings that turn against each other.
 * <p>
 * Outer ring: a degree scale, double rings and a band of 24 Elder Futhark runes that spell FIRE BURNS BRIGHT FIRE (with diamonds for the
 * spaces), between thick and hairline rings.
 * <p>
 * Inner ring: a second band of small runes running the other way round, then an interlaced hexagram (the two triangles pass over and
 * under each other at the six crossings) with a sub-circle at each tip, each with its own mini rune and joined by arcs; flame tongues
 * between the tips, filigree curls in the gaps, a sun emblem with radiating lines at the centre, and a faint glow inside the main rings.
 */
public final class EmberSeal implements SealDesign {
	public static final EmberSeal INSTANCE = new EmberSeal();

	private static final int RUNES = 24;
	/** FIRE BURNS BRIGHT FIRE in sign numbers (see SIGNS), -1 is a space. */
	private static final int[] PHRASE = {0, 10, 4, 18, -1, 17, 1, 4, 9, 15, -1, 17, 4, 10, 6, 8, 16, -1, 0, 10, 4, 18, -1, -1};
	private static final int[] ORB_SIGNS = {5, 15, 22, 23, 14, 16};
	private static final float BAND = 0.82F;
	private static final float RUNE_SIZE = 0.048F;
	private static final float STAR = 0.52F;
	private static final float ORB = 0.075F;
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
			points[i * 2] = (float) (Math.cos(angle) * STAR);
			points[i * 2 + 1] = (float) (Math.sin(angle) * STAR);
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

	private static float max(float... values) {
		float best = 0.0F;
		for (float v : values) {
			best = Math.max(best, v);
		}
		return best;
	}

	/** A faint glow hugging a ring, so the main rings are lit from inside. */
	private static float halo(float r, float radius, float width, float amount) {
		return amount * (float) Math.exp(-Math.pow((r - radius) / width, 2));
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = max(ring(r, 0.958F, 0.007F), ring(r, 0.944F, 0.0028F), ring(r, 0.90F, 0.0045F), ring(r, 0.888F, 0.0028F),
				ring(r, 0.752F, 0.005F), ring(r, 0.738F, 0.0028F), ring(r, 0.715F, 0.0025F));
		// the degree scale: a tick every 3 degrees, a longer one every 15
		if (r > 0.905F && r < 0.94F) {
			float step = (float) Math.toRadians(3.0);
			float rel = Math.abs(angle - Math.round(angle / step) * step);
			boolean major = Math.round(angle / step) % 5 == 0;
			float reach = major ? 0.905F : 0.918F;
			if (r > reach) {
				v = Math.max(v, cover(r * rel, major ? 0.002F : 0.0022F));
			}
		}
		// the rune band
		if (r > 0.755F && r < 0.888F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			int slot = ((k % RUNES) + RUNES) % RUNES;
			float cx = (float) Math.cos(centre) * BAND, cy = (float) Math.sin(centre) * BAND;
			int sign = PHRASE[slot];
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, RUNE_SIZE, SIGNS[sign], 0.0075F));
			} else {
				float d = (float) Math.hypot(x - cx, y - cy);
				v = Math.max(v, Math.max(ring(d, 0.022F, 0.003F), disc(d, 0.008F)));
			}
			float rel = angle - (float) (Math.floor(angle / step) * step);
			float arc = r * Math.min(rel, step - rel);
			v = Math.max(v, cover(arc, 0.0026F) * 0.8F);
		}
		v = Math.max(v, Math.max(halo(r, 0.958F, 0.012F, 0.14F), halo(r, 0.752F, 0.012F, 0.12F)));
		return Math.max(v, halo(r, BAND, 0.09F, 0.07F));
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = max(ring(r, 0.69F, 0.006F), ring(r, 0.676F, 0.0028F), ring(r, 0.575F, 0.004F), ring(r, 0.563F, 0.0028F),
				ring(r, 0.34F, 0.0025F), ring(r, 0.20F, 0.0028F));

		// the small rune band, 36 signs running the other way round
		if (r > 0.578F && r < 0.672F) {
			float step = (float) (Math.PI * 2.0 / 36.0);
			int k = Math.round(angle / step);
			float centre = k * step;
			int slot = 35 - (((k % 36) + 36) % 36);
			v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.624F, (float) Math.sin(centre) * 0.624F, centre + (float) Math.PI, 0.026F, SIGNS[slot % RUNES], 0.0034F));
		}

		// the interlaced star: each triangle is cut away where the other passes over it
		float a = outline(x, y, TRIANGLE_A, true, 0.0065F);
		float b = outline(x, y, TRIANGLE_B, true, 0.0065F);
		float wide = 0.0065F + 0.0055F;
		for (int k = 0; k < 6; k++) {
			double crossing = Math.toRadians(-60.0 + 60.0 * k);
			float px = (float) Math.cos(crossing) * STAR / 1.7320508F, py = (float) Math.sin(crossing) * STAR / 1.7320508F;
			if (Math.hypot(x - px, y - py) < 0.05) {
				if (k % 2 == 0) {
					b *= 1.0F - cover(distanceToTriangle(x, y, TRIANGLE_A), wide);
				} else {
					a *= 1.0F - cover(distanceToTriangle(x, y, TRIANGLE_B), wide);
				}
			}
		}
		v = Math.max(v, Math.max(a, b));
		v = Math.max(v, outline(x, y, hexagon(STAR / 1.7320508F), true, 0.0026F) * 0.8F);

		// sub-circles at the tips with their own sign, and arcs joining them
		float arcs = ring(r, STAR, 0.0028F);
		for (int k = 0; k < 6; k++) {
			double angleK = Math.toRadians(-90.0 + 60.0 * k);
			float tx = (float) Math.cos(angleK) * STAR, ty = (float) Math.sin(angleK) * STAR;
			float d = (float) Math.hypot(x - tx, y - ty);
			if (d < 0.1F) {
				arcs = 0.0F;
				v = Math.max(v, max(ring(d, ORB, 0.0045F), ring(d, ORB - 0.012F, 0.0028F), ring(d, ORB + 0.012F, 0.0026F)));
				v = Math.max(v, glyph(x, y, tx, ty, (float) angleK, 0.034F, SIGNS[ORB_SIGNS[k]], 0.0042F));
			}
			// flame tongues between the tips, in the valleys of the star
			float valley = (float) Math.toRadians(-60.0 + 60.0 * k);
			v = Math.max(v, flame(x, y, valley, 0.335F, 0.21F, 0.045F));
			v = Math.max(v, flame(x, y, valley, 0.37F, 0.11F, 0.022F));
			// filigree curls beside each flame
			float vx = (float) Math.cos(valley), vy = (float) Math.sin(valley);
			v = Math.max(v, curl(x, y, vx * 0.5F - vy * 0.075F, vy * 0.5F + vx * 0.075F, 1.0F));
			v = Math.max(v, curl(x, y, vx * 0.5F + vy * 0.075F, vy * 0.5F - vx * 0.075F, -1.0F));
		}
		v = Math.max(v, arcs);

		// the sun at the centre: a burning disc, a ring and sixteen rays
		v = max(v, disc(r, 0.065F), ring(r, 0.088F, 0.004F), ring(r, 0.108F, 0.0028F));
		if (r > 0.115F && r < 0.18F) {
			float step = (float) (Math.PI / 8.0);
			int k = Math.round(angle / step);
			float rel = Math.abs(angle - k * step);
			float reach = k % 2 == 0 ? 0.18F : 0.15F;
			if (r < reach) {
				v = Math.max(v, cover(r * rel, k % 2 == 0 ? 0.0035F : 0.002F));
			}
		}
		v = Math.max(v, Math.max(halo(r, 0.69F, 0.014F, 0.14F), halo(r, 0.0F, 0.2F, 0.16F)));
		return v;
	}

	private static float[] hexagon(float radius) {
		float[] points = new float[12];
		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(-60.0 + 60.0 * i);
			points[i * 2] = (float) (Math.cos(angle) * radius);
			points[i * 2 + 1] = (float) (Math.sin(angle) * radius);
		}
		return points;
	}

	private static float distanceToTriangle(float x, float y, float[] t) {
		float best = Float.MAX_VALUE;
		for (int i = 0; i < 3; i++) {
			int j = (i + 1) % 3;
			best = Math.min(best, SealPaint.distanceToSegment(x, y, t[i * 2], t[i * 2 + 1], t[j * 2], t[j * 2 + 1]));
		}
		return best;
	}

	/** A small spiral of about one and a half turns starting at (cx, cy); turn is 1 or -1. */
	private static float curl(float x, float y, float cx, float cy, float turn) {
		float dx = x - cx, dy = y - cy;
		float rho = (float) Math.hypot(dx, dy);
		if (rho > 0.04F) {
			return 0.0F;
		}
		float theta = (float) Math.atan2(dy, dx) * turn;
		float best = Float.MAX_VALUE;
		for (int n = 0; n < 2; n++) {
			float t = theta + (float) (Math.PI * 2.0 * n);
			if (t < 0.0F) {
				t += (float) (Math.PI * 2.0);
			}
			float expected = 0.004F + 0.0058F * t;
			if (t <= 9.0F) {
				best = Math.min(best, Math.abs(rho - expected));
			}
		}
		return cover(best, 0.0028F);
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
		return cover(Math.abs(Math.abs(across) - half) * 0.85F, 0.003F);
	}
}
