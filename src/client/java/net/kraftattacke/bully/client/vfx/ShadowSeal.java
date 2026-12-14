package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.cover;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.line;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The two circles of Shadow Step, thin cold line art with the world showing through. Half of the outer rings are hidden, the rest is
 * dashed, as if the circle were only partly there. Outer ring: a band of 24 Elder Futhark runes (SHADOW STEP UNSEEN NIGHT) with a ring of
 * crescent moons under it. Inner ring: a band of slender blades, eight larger crescents and, at the centre, an eye.
 * <p>
 * The departure circle shows the eye almost shut under a waning moon, the arrival circle the eye wide open under a waxing one.
 */
public final class ShadowSeal implements SealDesign {
	public static final ShadowSeal DEPARTURE = new ShadowSeal(false);
	public static final ShadowSeal ARRIVAL = new ShadowSeal(true);

	private static final Colors COLORS = new Colors(0xA9C4D2, 0x4F7F98, 0x1F5A70, 0xA9C4D2, 0x4F7F98, 0x1F5A70, 0x1F5A70);
	private static final int[] LINE_COLOURS = {0xF0F8FF, 0xA9C4D2, 0x4F7F98, 0x1F5A70};
	/** SHADOW STEP UNSEEN NIGHT in sign numbers (see EmberSeal.SIGNS), -1 is a space. */
	private static final int[] PHRASE = {15, 8, 3, 22, 23, 7, -1, 15, 16, 18, 13, -1, 1, 9, 15, 18, 18, 9, -1, 9, 10, 6, 8, 16};
	private static final int BLADES = 24;
	private static final int MOONS = 8;
	private static final float TAU = (float) (Math.PI * 2.0);

	private final boolean arrival;

	private ShadowSeal(boolean arrival) {
		this.arrival = arrival;
	}

	@Override
	public String id() {
		return arrival ? "shadow_arrival" : "shadow_departure";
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
		return LINE_COLOURS;
	}

	@Override
	public double outerSpin() {
		return -0.15;
	}

	@Override
	public double innerSpin() {
		return 0.22;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		// the outermost rings are only half there: a wedge of them is missing
		float v = 0.0F;
		if (!hidden(angle, 2.2F, 0.55F)) {
			v = Math.max(v, Math.min(ring(r, 0.958F, 0.0065F), dashes(angle, 40, 0.4F, 0.0F)));
		}
		v = Math.max(v, Math.min(ring(r, 0.94F, 0.003F), dashes(angle, 12, 0.25F, 0.3F)));
		v = Math.max(v, ring(r, 0.905F, 0.005F));
		v = Math.max(v, Math.min(ring(r, 0.80F, 0.005F), dashes(angle, 72, 0.3F, 0.0F)));
		v = Math.max(v, Math.min(ring(r, 0.72F, 0.004F), dashes(angle, 48, 0.45F, 0.5F)));
		// the rune band; a space is a thin blade standing in the band
		if (r > 0.80F && r < 0.905F) {
			float step = TAU / PHRASE.length;
			int k = Math.round(angle / step);
			float centre = k * step;
			int sign = PHRASE[((k % PHRASE.length) + PHRASE.length) % PHRASE.length];
			float cx = (float) Math.cos(centre) * 0.852F, cy = (float) Math.sin(centre) * 0.852F;
			if (sign >= 0) {
				v = Math.max(v, glyph(x, y, cx, cy, centre, 0.036F, EmberSeal.SIGNS[sign], 0.0042F));
			} else {
				v = Math.max(v, line(x, y, (float) Math.cos(centre) * 0.825F, (float) Math.sin(centre) * 0.825F, (float) Math.cos(centre) * 0.88F, (float) Math.sin(centre) * 0.88F, 0.0035F));
			}
		}
		// twelve crescents between the two lower rings, waxing and waning in turn, a dot between each pair
		if (r > 0.72F && r < 0.80F) {
			float step = TAU / 12.0F;
			int k = Math.round(angle / step);
			float a = k * step;
			float facing = a + (k % 2 == 0 ? (float) Math.PI / 2.0F : -(float) Math.PI / 2.0F);
			v = Math.max(v, crescent(x, y, (float) Math.cos(a) * 0.762F, (float) Math.sin(a) * 0.762F, facing, 0.03F, 0.0034F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			v = Math.max(v, disc((float) Math.hypot(x - Math.cos(mid) * 0.762F, y - Math.sin(mid) * 0.762F), 0.008F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.min(ring(r, 0.69F, 0.0055F), dashes(angle, 18, 0.35F, 0.0F));
		if (!hidden(angle, -0.9F, 0.6F)) {
			v = Math.max(v, ring(r, 0.675F, 0.003F));
		}
		v = Math.max(v, Math.max(ring(r, 0.575F, 0.0045F), ring(r, 0.56F, 0.003F)));
		v = Math.max(v, Math.min(ring(r, 0.44F, 0.005F), dashes(angle, 32, 0.4F, 0.0F)));
		v = Math.max(v, ring(r, 0.425F, 0.0032F));
		// the blade band: slender blades pointing out, long and short in turn
		if (r > 0.575F && r < 0.675F) {
			float step = TAU / BLADES;
			int k = Math.round(angle / step);
			float length = k % 2 == 0 ? 0.095F : 0.065F;
			v = Math.max(v, leafOutline(x, y, k * step, 0.582F, length, 0.012F, 0.0045F));
		}
		// eight larger crescents, the phase turning the way of the moon on this circle
		if (r > 0.44F && r < 0.57F) {
			float step = TAU / MOONS;
			int k = Math.round(angle / step);
			float a = k * step;
			float facing = a + (arrival ? -1.0F : 1.0F) * (float) Math.PI / 2.0F;
			v = Math.max(v, crescent(x, y, (float) Math.cos(a) * 0.5F, (float) Math.sin(a) * 0.5F, facing, 0.048F, 0.0036F));
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			v = Math.max(v, line(x, y, (float) Math.cos(mid) * 0.46F, (float) Math.sin(mid) * 0.46F, (float) Math.cos(mid) * 0.54F, (float) Math.sin(mid) * 0.54F, 0.0032F));
		}
		if (r < 0.40F) {
			v = Math.max(v, eye(x, y, r, angle));
		}
		return v;
	}

	/** The emblem in the middle: a closed eye under a dashed new moon, or an open eye with an iris. */
	private float eye(float x, float y, float r, float angle) {
		float v = Math.min(ring(r, 0.36F, 0.0038F), dashes(angle, 24, 0.5F, 0.0F));
		if (arrival) {
			v = Math.max(v, almond(x, y, 0.30F, 0.14F, 0.005F));
			v = Math.max(v, Math.max(ring(r, 0.075F, 0.0045F), disc(r, 0.028F)));
			v = Math.max(v, Math.min(ring(r, 0.23F, 0.0035F), dashes(angle, 24, 0.6F, 0.0F)));
			return v;
		}
		v = Math.max(v, almond(x, y, 0.30F, 0.03F, 0.0055F));
		// the new moon over the shut lid: only its rim, broken
		v = Math.max(v, Math.min(ring(r, 0.2F, 0.004F), dashes(angle, 16, 0.5F, 0.2F)));
		// lashes hanging from the lid
		for (int i = -2; i <= 2; i++) {
			float lx = i * 0.07F;
			float lid = 0.03F * (1.0F - (lx / 0.30F) * (lx / 0.30F));
			v = Math.max(v, line(x, y, lx, lid + 0.01F, lx * 1.1F, lid + 0.07F, 0.0032F));
		}
		return v;
	}

	/** An almond of half width w and half height h, as a thin outline. */
	private static float almond(float x, float y, float w, float h, float halfWidth) {
		float ax = Math.abs(x);
		if (ax > w) {
			return cover((float) Math.hypot(ax - w, y), halfWidth);
		}
		float f = h * (1.0F - (ax / w) * (ax / w));
		float slope = -2.0F * h * ax / (w * w);
		float d = Math.abs(Math.abs(y) - f) / (float) Math.sqrt(1.0F + slope * slope);
		return cover(d, halfWidth);
	}

	/** The outline of a crescent: a circle with a smaller circle taken out of the side the facing angle points to. */
	private static float crescent(float x, float y, float cx, float cy, float facing, float rho, float halfWidth) {
		float cutRadius = rho * 0.85F;
		float bx = cx + (float) Math.cos(facing) * rho * 0.45F, by = cy + (float) Math.sin(facing) * rho * 0.45F;
		float toA = (float) Math.hypot(x - cx, y - cy), toB = (float) Math.hypot(x - bx, y - by);
		float v = 0.0F;
		if (toB >= cutRadius) {
			v = cover(Math.abs(toA - rho), halfWidth);
		}
		if (toA <= rho) {
			v = Math.max(v, cover(Math.abs(toB - cutRadius), halfWidth));
		}
		return v;
	}

	/** 1 on the dashes of a ring cut into segments, 0 in the gaps (a fraction of each segment), with soft ends. */
	private static float dashes(float angle, int segments, float gap, float offset) {
		float step = TAU / segments;
		float local = ((angle / step + offset) % 1.0F + 1.0F) % 1.0F;
		float fromEdge = Math.min(local, 1.0F - local);
		return Math.max(0.0F, Math.min(1.0F, (fromEdge - gap / 2.0F) / 0.02F));
	}

	/** True inside a wedge of the ring: the circle is half hidden there. */
	private static boolean hidden(float angle, float centre, float cosLimit) {
		return Math.cos(angle - centre) > cosLimit;
	}
}
