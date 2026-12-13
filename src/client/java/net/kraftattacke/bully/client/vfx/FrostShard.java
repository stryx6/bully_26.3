package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * One ice crystal: a six sided shard, flat shaded facet by facet from white to ice blue, drawn solid so it sorts itself against the
 * world. It is a short stub at the base, widest a fifth of the way up, then a long point. Every Frost Burst crystal (the ones behind the
 * caster, the flying one, the spikes in the ground, the debris) is drawn with this.
 */
final class FrostShard {
	private static final Vec3 LIGHT = new Vec3(0.35, 0.85, 0.4).normalize();
	private static final double[] ALONG = {0.0, 0.22, 0.72};
	private static final double[] ACROSS = {0.55, 1.0, 0.9};

	private FrostShard() {
	}

	/** roll turns the six sides about the axis. */
	static void draw(FxDraw d, Vec3 base, Vec3 tip, double width, double roll) {
		Vec3 axis = tip.subtract(base);
		double length = axis.length();
		if (length < 1.0E-3 || width <= 0.0) {
			return;
		}
		Vec3 dir = axis.scale(1.0 / length);
		Vec3 ref = Math.abs(dir.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
		Vec3 u = dir.cross(ref).normalize();
		Vec3 v = dir.cross(u);
		Vec3[][] ring = new Vec3[3][7];
		for (int i = 0; i < 3; i++) {
			Vec3 centre = base.add(dir.scale(length * ALONG[i]));
			for (int k = 0; k < 7; k++) {
				double a = roll + k * Math.PI / 3.0;
				ring[i][k] = centre.add(u.scale(Math.cos(a) * width * ACROSS[i])).add(v.scale(Math.sin(a) * width * ACROSS[i]));
			}
		}
		for (int k = 0; k < 6; k++) {
			facet(d, base, dir, 0.0, ring[0][k], ring[0][k + 1], ring[1][k + 1], ring[1][k]);
			facet(d, base, dir, 0.0, ring[1][k], ring[1][k + 1], ring[2][k + 1], ring[2][k]);
			facet(d, base, dir, 0.12, ring[2][k], ring[2][k + 1], tip, tip);
		}
		Vec3 middle = base.add(dir.scale(length * 0.5));
		d.glow(middle, Math.max(width * 4.0, length * 0.6), FxPalette.FROST_ICE, 0.35);
		d.star(tip, width * 1.6, roll, FxPalette.FROST_WHITE, 0.7);
	}

	private static void facet(FxDraw d, Vec3 base, Vec3 dir, double lift, Vec3 a, Vec3 b, Vec3 c, Vec3 e) {
		Vec3 centre = a.add(b).add(c).add(e).scale(0.25);
		Vec3 outward = centre.subtract(base).subtract(dir.scale(centre.subtract(base).dot(dir)));
		Vec3 normal = b.subtract(a).cross(e.subtract(a));
		if (normal.lengthSqr() < 1.0E-12) {
			normal = c.subtract(a).cross(e.subtract(a));
		}
		if (normal.lengthSqr() < 1.0E-12) {
			return;
		}
		normal = normal.normalize();
		if (normal.dot(outward) < 0.0) {
			normal = normal.scale(-1.0);
		}
		double light = Math.max(0.0, Math.min(1.0, 0.5 + 0.5 * normal.dot(LIGHT) + lift));
		int rgb = FxDraw.mix(FxPalette.FROST_MID, FxPalette.FROST_WHITE, Math.pow(light, 1.2));
		d.quad(Layer.SOLID, Cell.DISC_A, a, b, c, e, 0.5F, 0.5F, 0.5F, 0.5F, rgb, 1.0);
	}
}
