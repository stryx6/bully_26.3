package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/** The small shapes the Life Bloom effects are made of: soft leaves and petals, and a flower that opens. All of it is light. */
final class BloomDraw {
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private BloomDraw() {
	}

	/** A repeatable pseudo random number in 0..1 for a seed and an index, so an effect needs no stored state. */
	static double rnd(int seed, int k) {
		double v = Math.sin(seed * 12.9898 + k * 78.233) * 43758.5453;
		return v - Math.floor(v);
	}

	static double clamp(double t) {
		return Math.max(0.0, Math.min(1.0, t));
	}

	static double easeOut(double t) {
		double u = 1.0 - clamp(t);
		return 1.0 - u * u * u;
	}

	/** A soft leaf or petal, an ellipse of light from base to tip that faces the camera. */
	static void blade(FxDraw d, Vec3 base, Vec3 tip, double halfWidth, int rgb, double alpha) {
		Vec3 axis = tip.subtract(base);
		if (axis.lengthSqr() < 1.0E-8 || alpha <= 0.002) {
			return;
		}
		Vec3 side = d.sideOf(axis.normalize(), base.add(tip).scale(0.5), halfWidth);
		d.quad(Layer.GLOW, Cell.HALO, base.subtract(side), tip.subtract(side), tip.add(side), base.add(side), 0, 1, 0, 1, rgb, alpha);
	}

	/** A solid disc, for a vine or a bud: it covers what is behind it instead of adding light. */
	static void bead(FxDraw d, Vec3 at, double radius, int rgb) {
		d.sprite(Layer.BODY, Cell.DISC_A, at, radius, 0.0, rgb, 1.0);
	}

	/** A solid leaf, an ellipse from base to tip that faces the camera. */
	static void leaf(FxDraw d, Vec3 base, Vec3 tip, double halfWidth, int rgb) {
		solid(d, base, tip, halfWidth, rgb, 1.0);
	}

	private static void solid(FxDraw d, Vec3 base, Vec3 tip, double halfWidth, int rgb, double alpha) {
		Vec3 axis = tip.subtract(base);
		if (axis.lengthSqr() < 1.0E-8 || alpha <= 0.01) {
			return;
		}
		Vec3 side = d.sideOf(axis.normalize(), base.add(tip).scale(0.5), halfWidth);
		d.quad(Layer.BODY, Cell.DISC_A, base.subtract(side), tip.subtract(side), tip.add(side), base.add(side), 0, 1, 0, 1, rgb, Math.min(1.0, alpha));
	}

	/**
	 * A petal tumbling in the air: a small blade that turns in the camera's plane. It is solid with light round it, so it shows against
	 * a bright sky as well as in the dark. alpha is the strength of the light, the solid part follows it.
	 */
	static void flutter(FxDraw d, Vec3 at, double size, double spin, int rgb, double alpha) {
		Vec3 half = d.right.scale(Math.cos(spin) * size).add(d.up.scale(Math.sin(spin) * size));
		solid(d, at.subtract(half.scale(0.8)), at.add(half.scale(0.8)), size * 0.3, rgb, alpha / 2.5);
		blade(d, at.subtract(half), at.add(half), size * 0.55, rgb, alpha * 0.6);
	}

	/** A petal rising from base along a horizontal direction, tilted up by the given angle, so a flower seen from any side is a cup. */
	private static void petal(FxDraw d, Vec3 base, Vec3 dir, double length, double tilt, double halfWidth, int rgb, double alpha) {
		Vec3 axis = dir.scale(Math.cos(tilt)).add(UP.scale(Math.sin(tilt)));
		Vec3 side = dir.cross(UP).normalize().scale(halfWidth);
		Vec3 tip = base.add(axis.scale(length));
		d.quad(Layer.GLOW, Cell.HALO, base.subtract(side), tip.subtract(side), tip.add(side), base.add(side), 0, 1, 0, 1, rgb, alpha);
	}

	/**
	 * A blossom on the ground: two leaves, six white petals and five gold ones inside them, a bright heart. open 0 is a bud, 1 is
	 * in full bloom; size is the length of a petal in blocks.
	 */
	static void flower(FxDraw d, Vec3 at, double size, double open, double turn, double alpha) {
		if (open <= 0.01) {
			return;
		}
		double len = size * open;
		for (int i = 0; i < 2; i++) {
			double a = turn + 0.6 + i * 3.4;
			petal(d, at, new Vec3(Math.cos(a), 0.0, Math.sin(a)), len * 1.3, Math.toRadians(14.0), size * 0.2, FxPalette.BLOOM_LEAF, alpha * 1.1);
		}
		double tilt = Math.toRadians(80.0 - 42.0 * open);
		for (int i = 0; i < 6; i++) {
			double a = turn + i * Math.PI / 3.0;
			petal(d, at, new Vec3(Math.cos(a), 0.0, Math.sin(a)), len, tilt, size * 0.3, FxPalette.BLOOM_WHITE, alpha);
		}
		for (int i = 0; i < 5; i++) {
			double a = turn + 0.5 + i * Math.PI * 2.0 / 5.0;
			petal(d, at, new Vec3(Math.cos(a), 0.0, Math.sin(a)), len * 0.62, tilt + Math.toRadians(22.0), size * 0.2, FxPalette.BLOOM_GOLD, alpha * 1.1);
		}
		d.glow(at.add(0.0, size * 0.25, 0.0), size * 0.9, FxPalette.BLOOM_GOLD, 0.7 * alpha * open);
	}
}
