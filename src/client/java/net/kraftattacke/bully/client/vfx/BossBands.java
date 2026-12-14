package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.config.BullyConfig;
import net.minecraft.world.phys.Vec3;

/**
 * Small drawing helpers the boss melee effects share: flat bands of colour (crisp, not smeared), ground bars and the screen kick
 * of a hit.
 */
final class BossBands {
	static final int WHITE_HOT = FxPalette.LANCE_WHITE_HOT;
	static final int PALE = FxPalette.LANCE_PALE;
	static final int YELLOW = FxPalette.LANCE_YELLOW;
	static final int GOLD = FxPalette.LANCE_GOLD;
	static final int ORANGE = FxPalette.LANCE_ORANGE;
	static final int DARK_ORANGE = FxPalette.LANCE_DARK_ORANGE;
	static final int CRIMSON = FxPalette.LANCE_RED;
	static final int BLACK_RED = 0x1C0606;
	static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);

	/** Where each band of a strip starts and ends, from the cutting edge (0) to the heel (1). */
	private static final double[] STOPS = {0.0, 0.09, 0.26, 0.5, 0.75, 1.0};
	/** How opaque each band is; the outer ones also fade sooner (see strip). */
	private static final double[] BODY = {1.0, 0.95, 0.85, 0.7, 0.55};

	private BossBands() {
	}

	/** The five colours of a weapon arc: white-hot edge, pale gold, gold, ember, then dark orange, crimson or black as the phases go on. */
	static int[] palette(int phase) {
		return switch (phase) {
			case 1 -> new int[] {WHITE_HOT, PALE, YELLOW, GOLD, ORANGE};
			case 2 -> new int[] {WHITE_HOT, PALE, GOLD, ORANGE, CRIMSON};
			default -> new int[] {WHITE_HOT, PALE, GOLD, CRIMSON, BLACK_RED};
		};
	}

	/**
	 * A strip of light between two lines of points (edge = the sharp side, heel = the soft side), cut into flat bands of colour.
	 * alpha[i] is how bright the strip is at point i; the outer bands fade first so a dying arc shrinks to its white edge.
	 */
	static void strip(FxDraw d, Vec3[] edge, Vec3[] heel, double[] alpha, int[] colours) {
		for (int i = 1; i < edge.length; i++) {
			for (int k = 0; k < colours.length; k++) {
				double a0 = Math.pow(alpha[i - 1], 1.0 + 0.4 * k), a1 = Math.pow(alpha[i], 1.0 + 0.4 * k);
				if (a0 < 0.004 && a1 < 0.004) {
					continue;
				}
				Vec3 p0 = edge[i - 1].lerp(heel[i - 1], STOPS[k]), p3 = edge[i - 1].lerp(heel[i - 1], STOPS[k + 1]);
				Vec3 p1 = edge[i].lerp(heel[i], STOPS[k]), p2 = edge[i].lerp(heel[i], STOPS[k + 1]);
				// the body layer reads by day, the glow layer on top is the light
				d.quadGradient(Layer.BODY, Cell.SOFT_A, p0, p1, p2, p3, 0.5F, 0.5F, 0.5F, 0.5F, colours[k], 0.95 * BODY[k] * a0, colours[k], 0.95 * BODY[k] * a1);
				d.quadGradient(Layer.GLOW, Cell.HALO, p0, p1, p2, p3, 0.5F, 0.5F, 0.5F, 0.5F, colours[k], 2.2 * BODY[k] * a0, colours[k], 2.2 * BODY[k] * a1);
			}
		}
	}

	/**
	 * A line of light facing the camera from tail to head, wider at the head: solid colour on the body layer (it reads by day) with the
	 * same shape as light on top.
	 */
	static void line(FxDraw d, Vec3 tail, Vec3 head, double halfTail, double halfHead, int rgb, double alpha) {
		Vec3 along = head.subtract(tail);
		if (along.lengthSqr() < 1.0E-8 || alpha <= 0.002) {
			return;
		}
		Vec3 dir = along.normalize();
		Vec3 st = d.sideOf(dir, tail, halfTail), sh = d.sideOf(dir, head, halfHead);
		d.quad(Layer.BODY, Cell.SOFT_A, tail.subtract(st), tail.add(st), head.add(sh), head.subtract(sh), 0.5F, 0.5F, 0.5F, 0.5F, rgb, Math.min(1.0, alpha));
		d.quad(Layer.GLOW, Cell.HALO, tail.subtract(st), tail.add(st), head.add(sh), head.subtract(sh), 0.5F, 0.5F, 0.5F, 0.5F, rgb, 2.2 * alpha);
	}

	/** A four pointed glint made of two thin diamonds, solid on the body layer and as light on top. */
	static void glint(FxDraw d, Vec3 centre, double length, double width, double rotation, int rgb, double alpha) {
		for (int arm = 0; arm < 2; arm++) {
			double a = rotation + arm * Math.PI / 2.0;
			Vec3 along = d.right.scale(Math.cos(a) * length).add(d.up.scale(Math.sin(a) * length));
			Vec3 across = d.right.scale(-Math.sin(a) * width).add(d.up.scale(Math.cos(a) * width));
			d.quad(Layer.BODY, Cell.SOFT_A, centre.subtract(along), centre.subtract(across), centre.add(along), centre.add(across), 0.5F, 0.5F, 0.5F, 0.5F, rgb, Math.min(1.0, alpha));
			d.quad(Layer.GLOW, Cell.HALO, centre.subtract(along), centre.subtract(across), centre.add(along), centre.add(across), 0.5F, 0.5F, 0.5F, 0.5F, rgb, 2.2 * alpha);
		}
	}

	/** A flat bar lying in the world from a to b, soft across its width (the middle row of the halo cell). */
	static void bar(FxDraw d, Layer layer, Vec3 a, Vec3 b, double half, int rgb, double alpha) {
		Vec3 along = b.subtract(a);
		if (along.lengthSqr() < 1.0E-8) {
			return;
		}
		Vec3 side = along.cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(half);
		Cell cell = layer == Layer.BODY ? Cell.SOFT_A : Cell.HALO;
		d.quad(layer, cell, a.subtract(side), a.add(side), b.add(side), b.subtract(side), 0.0F, 1.0F, 0.5F, 0.5F, rgb, alpha);
	}

	/** A soft ring on the ground, peaking half way between the two radii. */
	static void groundRing(FxDraw d, Layer layer, Vec3 centre, double inner, double outer, double a0, double a1, int rgb, double alpha) {
		if (outer <= inner || outer < 0.05 || alpha <= 0.002) {
			return;
		}
		d.annulus(layer, Cell.HALO, centre, EAST, NORTH, Math.max(0.02, inner), outer, a0, a1, 1, true, rgb, alpha);
	}

	/**
	 * What the screen does when something lands at a point t ticks ago: bloom towards it, and with "Impact frames (flashing)" on, two
	 * ticks of ink and a white flash that dies away. Bloom itself is switched by "Spell bloom" inside FxPost.
	 */
	static void screenHit(FxDraw d, Vec3 point, double t, boolean frames) {
		float[] at = d.screen(point);
		if (at != null && t < 12.0) {
			float f = (float) (1.0 - t / 12.0);
			float day = 1.0F - 0.5F * (float) d.daylight;
			FxPost.light(f * 1.0F * day, f * 0.6F * day, at[0], at[1]);
		}
		if (!frames || !BullyConfig.get().visuals.impactFrames || !FxPost.bloomOrInkAvailable()) {
			return;
		}
		if (t < 1.0) {
			FxPost.ink(1);
		} else if (t < 2.0) {
			FxPost.ink(2);
		} else if (t < 14.0) {
			FxPost.flash((float) (0.22 * Math.exp(-(t - 2.0) / 2.5)));
		}
	}

	static double clamp01(double v) {
		return Math.max(0.0, Math.min(1.0, v));
	}

	/** Fast out, slow in: 0 to 1. */
	static double easeOut(double t) {
		t = clamp01(t);
		return 1.0 - (1.0 - t) * (1.0 - t) * (1.0 - t);
	}
}
