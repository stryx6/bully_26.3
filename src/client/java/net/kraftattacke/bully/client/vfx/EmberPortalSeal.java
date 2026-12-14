package net.kraftattacke.bully.client.vfx;

import static net.kraftattacke.bully.client.vfx.SealPaint.diamond;
import static net.kraftattacke.bully.client.vfx.SealPaint.disc;
import static net.kraftattacke.bully.client.vfx.SealPaint.glyph;
import static net.kraftattacke.bully.client.vfx.SealPaint.leafOutline;
import static net.kraftattacke.bully.client.vfx.SealPaint.ring;

/**
 * The seal that opens behind the caster before a spear pushes out of it: thin line art like the gold portals of the reference, with
 * fewer rings than the ground circle. Outer ring: double rings, a ring of beads and a band of 16 runes. Inner ring: eight flame tongues
 * pointing outward with a long lance head and an ember dot between each pair, round a clear sun of twelve petals.
 */
public final class EmberPortalSeal implements SealDesign {
	public static final EmberPortalSeal INSTANCE = new EmberPortalSeal();
	private static final Colors COLORS = new Colors(FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_YELLOW, FxPalette.LANCE_GOLD, FxPalette.LANCE_ORANGE, FxPalette.LANCE_ORANGE);
	private static final int RUNES = 16;
	private static final int FLAMES = 8;

	private EmberPortalSeal() {
	}

	@Override
	public String id() {
		return "ember_portal";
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
	public double outerSpin() {
		return -0.9;
	}

	@Override
	public double innerSpin() {
		return 1.3;
	}

	@Override
	public float outer(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.95F, 0.009F), ring(r, 0.925F, 0.0035F)), Math.max(ring(r, 0.865F, 0.005F), ring(r, 0.72F, 0.0065F)));
		v = Math.max(v, ring(r, 0.705F, 0.0035F));
		// a band of runes between the rings at 0.865 and 0.72
		if (r > 0.72F && r < 0.865F) {
			float step = (float) (Math.PI * 2.0 / RUNES);
			int k = Math.round(angle / step);
			float centre = k * step;
			v = Math.max(v, glyph(x, y, (float) Math.cos(centre) * 0.7925F, (float) Math.sin(centre) * 0.7925F, centre, 0.048F, EmberSeal.SIGNS[((k % RUNES) + RUNES) % RUNES], 0.0055F));
		}
		// beads between the two outer rings
		if (r > 0.865F && r < 0.925F) {
			float step = (float) (Math.PI * 2.0 / 40.0);
			float rel = angle - Math.round(angle / step) * step;
			v = Math.max(v, disc((float) Math.hypot(r - 0.895F, r * rel), 0.011F));
		}
		return v;
	}

	@Override
	public float inner(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float angle = (float) Math.atan2(y, x);
		float v = Math.max(Math.max(ring(r, 0.68F, 0.0065F), ring(r, 0.665F, 0.0035F)), Math.max(ring(r, 0.37F, 0.0055F), ring(r, 0.355F, 0.0035F)));
		// eight flame tongues pointing outward, and between each pair a lance head and an ember dot
		float step = (float) (Math.PI * 2.0 / FLAMES);
		int k = Math.round(angle / step);
		float a = k * step;
		if (r > 0.37F && r < 0.665F) {
			v = Math.max(v, leafOutline(x, y, a, 0.39F, 0.27F, 0.075F, 0.0085F));
			// the lance heads sit between two flames, so they have their own sector
			float mid = (Math.round(angle / step - 0.5F) + 0.5F) * step;
			float mx = (float) Math.cos(mid), my = (float) Math.sin(mid);
			v = Math.max(v, diamond(x, y, mx * 0.52F, my * 0.52F, mid, 0.115F, 0.04F, 0.006F));
			v = Math.max(v, disc((float) Math.hypot(x - mx * 0.405F, y - my * 0.405F), 0.014F));
		}
		// the sun: twelve petals, a ring and a core
		if (r < 0.35F) {
			float petalStep = (float) (Math.PI / 6.0);
			float petal = Math.round(angle / petalStep) * petalStep;
			v = Math.max(v, leafOutline(x, y, petal, 0.12F, 0.2F, 0.055F, 0.008F));
			v = Math.max(v, Math.max(ring(r, 0.1F, 0.0055F), disc(r, 0.045F)));
		}
		return v;
	}
}
