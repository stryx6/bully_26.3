package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * One jagged lightning bolt between two points, with branches: a broken line made by moving midpoints sideways, drawn as a wide gold glow,
 * a pale yellow body and a white-hot core. The shape depends only on the seed, so a caller keeps it for a tick or two and then
 * changes the seed, which makes the bolt flicker.
 */
final class StormBolt {
	private static final int LEVELS = 4;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private StormBolt() {
	}

	/** The broken line from a to b: 2^LEVELS segments, each level kicking the midpoints sideways by jitter times the segment length. */
	static Vec3[] path(Vec3 a, Vec3 b, long seed, double jitter, int levels) {
		Random random = new Random(seed);
		Vec3 axis = b.subtract(a);
		Vec3 dir = axis.lengthSqr() < 1.0E-8 ? UP : axis.normalize();
		Vec3 side = dir.cross(Math.abs(dir.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : UP).normalize();
		Vec3 other = dir.cross(side);
		Vec3[] points = {a, b};
		for (int level = 0; level < levels; level++) {
			Vec3[] next = new Vec3[points.length * 2 - 1];
			for (int i = 0; i < points.length - 1; i++) {
				Vec3 p = points[i], q = points[i + 1];
				double length = p.distanceTo(q);
				Vec3 kick = side.scale((random.nextDouble() * 2.0 - 1.0) * length * jitter).add(other.scale((random.nextDouble() * 2.0 - 1.0) * length * jitter));
				next[i * 2] = p;
				next[i * 2 + 1] = p.add(q).scale(0.5).add(kick);
			}
			next[next.length - 1] = points[points.length - 1];
			points = next;
		}
		return points;
	}

	/**
	 * @param width    half width of the core glow in blocks
	 * @param branches how many forks leave the main bolt
	 */
	static void draw(FxDraw d, Vec3 from, Vec3 to, long seed, double width, double alpha, int branches) {
		Vec3[] main = path(from, to, seed, 0.28, LEVELS);
		line(d, main, width, alpha);
		Random random = new Random(seed * 31 + 7);
		for (int b = 0; b < branches; b++) {
			int at = 2 + random.nextInt(Math.max(1, main.length - 6));
			Vec3 start = main[at];
			Vec3 away = main[Math.min(main.length - 1, at + 2)].subtract(main[at]).normalize();
			// a fork leans out from the bolt and keeps going roughly the same way
			Vec3 lean = new Vec3(random.nextDouble() - 0.5, (random.nextDouble() - 0.5) * 0.5, random.nextDouble() - 0.5).scale(1.6);
			double length = from.distanceTo(to) * (0.10 + random.nextDouble() * 0.12);
			Vec3 end = start.add(away.add(lean).normalize().scale(length));
			line(d, path(start, end, seed * 17 + b, 0.3, 3), width * 0.5, alpha * 0.8);
		}
	}

	private static void line(FxDraw d, Vec3[] points, double width, double alpha) {
		for (int i = 0; i < points.length - 1; i++) {
			Vec3 p = points[i], q = points[i + 1];
			d.ribbon(Layer.GLOW, Cell.CORE, p, q, width * 4.0, width * 4.0, 6.0, 0.0, StormPalette.HALO, 0.55 * alpha, StormPalette.HALO, 0.55 * alpha);
			d.ribbon(Layer.GLOW, Cell.CORE, p, q, width * 1.7, width * 1.7, 6.0, 0.0, StormPalette.ELECTRIC, 1.5 * alpha, StormPalette.ELECTRIC, 1.5 * alpha);
			d.ribbon(Layer.GLOW, Cell.CORE, p, q, width * 0.6, width * 0.6, 6.0, 0.0, StormPalette.WHITE_HOT, 3.0 * alpha, StormPalette.WHITE_HOT, 3.0 * alpha);
			// the joints would show as notches, so each gets a small round light
			d.sprite(Layer.GLOW, Cell.HALO, q, width * 2.2, 0.0, StormPalette.PALE, 1.1 * alpha);
		}
	}

	/** A quad lying in the plane of x and z round a centre. */
	static void flat(FxDraw d, Layer layer, Cell cell, Vec3 centre, double radius, int rgb, double alpha) {
		Vec3 a = new Vec3(radius, 0.0, 0.0), b = new Vec3(0.0, 0.0, radius);
		d.quad(layer, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}
}
