package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * One solid, flat shaded blossom, the model of Life Bloom: a bud that opens in stages. The green sepals let go first, then the outer
 * white petals unfold, then a ring of gold-tipped ones, then the inner gold cup, and last the stamens light up. The seed flies as the
 * closed bud, the big flower in the bloom field is the same model opened all the way. It is drawn on the solid layer so it sorts itself
 * against the world; only the heart glows.
 */
final class BloomBlossom {
	private static final Vec3 LIGHT = new Vec3(0.3, 0.85, 0.45).normalize();
	private static final int SHADOW = 0x1B5A34;
	private static final int SEGMENTS = 3;
	private static final double[] WIDTH = {0.4, 0.95, 0.85, 0.0};

	private BloomBlossom() {
	}

	/**
	 * base is the middle of the flower, axis the way it points. size is the length of an outer petal in blocks; open runs from 0 (a closed
	 * bud) to 1 (in full bloom); turn spins it round its axis.
	 */
	static void draw(FxDraw d, Vec3 base, Vec3 axis, double size, double open, double turn) {
		if (size <= 0.0) {
			return;
		}
		Vec3 ref = Math.abs(axis.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
		Vec3 u = axis.cross(ref).normalize();
		Vec3 v = axis.cross(u);
		double sepal = stage(open, 0.0, 0.4);
		double outer = stage(open, 0.2, 0.7);
		double middle = stage(open, 0.4, 0.88);
		double inner = stage(open, 0.55, 1.0);
		double stamens = stage(open, 0.8, 1.0);

		// from the back to the front: sepals, outer petals, middle ring, inner cup
		for (int i = 0; i < 5; i++) {
			petal(d, base, radial(u, v, turn + i * Math.PI * 0.4), axis, size * 0.62, size * 0.2, lerp(0.08, 1.7, sepal), 0.12, FxPalette.BLOOM_DEEP, FxPalette.BLOOM_LEAF);
		}
		for (int i = 0; i < 8; i++) {
			petal(d, base.add(axis.scale(size * 0.04)), radial(u, v, turn + 0.2 + i * Math.PI / 4.0), axis, size, size * 0.3, lerp(0.1, 0.95, outer), -0.24, FxPalette.BLOOM_SPRING, FxPalette.BLOOM_WHITE);
		}
		for (int i = 0; i < 8; i++) {
			petal(d, base.add(axis.scale(size * 0.07)), radial(u, v, turn + 0.2 + Math.PI / 8.0 + i * Math.PI / 4.0), axis, size * 0.82, size * 0.26, lerp(0.07, 0.62, middle), -0.2, FxPalette.BLOOM_WHITE, FxPalette.BLOOM_GOLD);
		}
		for (int i = 0; i < 6; i++) {
			petal(d, base.add(axis.scale(size * 0.1)), radial(u, v, turn + 0.9 + i * Math.PI / 3.0), axis, size * 0.55, size * 0.2, lerp(0.05, 0.3, inner), -0.12, FxPalette.BLOOM_GOLD, FxPalette.BLOOM_WHITE);
		}
		if (stamens > 0.0) {
			for (int i = 0; i < 10; i++) {
				double reach = size * (0.28 + 0.12 * BloomDraw.rnd(i, 7)) * stamens;
				Vec3 root = base.add(axis.scale(size * 0.14));
				Vec3 tip = root.add(axis.scale(reach * 0.9)).add(radial(u, v, turn + i * 2.4).scale(reach * 0.45));
				d.streak(root, tip, size * 0.012, FxPalette.BLOOM_GOLD, 0.9);
				BloomDraw.bead(d, tip, size * 0.034, FxPalette.BLOOM_GOLD);
			}
		}
		double heart = Math.max(sepal * 0.25, stamens);
		d.glow(base.add(axis.scale(size * 0.3)), size * (0.5 + 0.7 * open), FxPalette.BLOOM_GOLD, 0.2 + 0.45 * heart);
		if (stamens > 0.0) {
			d.star(base.add(axis.scale(size * 0.35)), size * 0.55, turn * 0.5, FxPalette.BLOOM_WHITE, 0.8 * stamens);
		}
	}

	private static Vec3 radial(Vec3 u, Vec3 v, double angle) {
		return u.scale(Math.cos(angle)).add(v.scale(Math.sin(angle)));
	}

	private static double stage(double open, double from, double to) {
		return FxDraw.smooth(BloomDraw.clamp((open - from) / (to - from)));
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * t;
	}

	/**
	 * A petal from base: three flat segments that start at tilt (radians away from the axis, outwards) and curl further by curl at every
	 * segment, so an open petal is a cup. A ridge runs down the middle and each half is shaded on its own.
	 */
	private static void petal(FxDraw d, Vec3 base, Vec3 out, Vec3 axis, double length, double halfWidth, double tilt, double curl, int rgbBase, int rgbTip) {
		Vec3 side = out.cross(axis).normalize();
		Vec3[] spine = new Vec3[SEGMENTS + 1];
		Vec3[] ridge = new Vec3[SEGMENTS + 1];
		Vec3[] left = new Vec3[SEGMENTS + 1];
		Vec3[] right = new Vec3[SEGMENTS + 1];
		spine[0] = base;
		for (int i = 0; i < SEGMENTS; i++) {
			double a = tilt + curl * i;
			Vec3 dir = axis.scale(Math.cos(a)).add(out.scale(Math.sin(a)));
			spine[i + 1] = spine[i].add(dir.scale(length / SEGMENTS));
		}
		for (int i = 0; i <= SEGMENTS; i++) {
			double a = tilt + curl * Math.min(i, SEGMENTS - 1);
			Vec3 dir = axis.scale(Math.cos(a)).add(out.scale(Math.sin(a)));
			Vec3 lift = dir.cross(side).normalize().scale(halfWidth * 0.22 * WIDTH[i]);
			ridge[i] = spine[i].add(lift);
			left[i] = spine[i].subtract(side.scale(halfWidth * WIDTH[i]));
			right[i] = spine[i].add(side.scale(halfWidth * WIDTH[i]));
		}
		for (int i = 0; i < SEGMENTS; i++) {
			int rgb = FxDraw.mix(rgbBase, rgbTip, (i + 0.5) / SEGMENTS);
			facet(d, base, axis, left[i], ridge[i], ridge[i + 1], left[i + 1], rgb);
			facet(d, base, axis, ridge[i], right[i], right[i + 1], ridge[i + 1], rgb);
		}
	}

	private static void facet(FxDraw d, Vec3 base, Vec3 axis, Vec3 a, Vec3 b, Vec3 c, Vec3 e, int rgb) {
		Vec3 normal = b.subtract(a).cross(e.subtract(a));
		if (normal.lengthSqr() < 1.0E-12) {
			normal = c.subtract(a).cross(e.subtract(a));
		}
		if (normal.lengthSqr() < 1.0E-12) {
			return;
		}
		normal = normal.normalize();
		// the face that looks away from the axis is the one that is lit
		Vec3 centre = a.add(b).add(c).add(e).scale(0.25);
		Vec3 away = centre.subtract(base);
		away = away.subtract(axis.scale(away.dot(axis)));
		if (normal.dot(away) < 0.0) {
			normal = normal.scale(-1.0);
		}
		double light = Math.max(0.0, Math.min(1.0, 0.55 + 0.45 * normal.dot(LIGHT)));
		int shaded = FxDraw.mix(FxDraw.mix(rgb, SHADOW, 0.5), FxDraw.mix(rgb, FxPalette.WHITE, 0.25), light);
		d.quad(Layer.SOLID, Cell.DISC_A, a, b, c, e, 0.5F, 0.5F, 0.5F, 0.5F, shaded, 1.0);
	}
}
