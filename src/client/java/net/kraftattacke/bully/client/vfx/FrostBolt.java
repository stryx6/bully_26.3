package net.kraftattacke.bully.client.vfx;

import java.util.function.Supplier;

import net.minecraft.world.phys.Vec3;

/**
 * The frost shard in flight: an ice crystal that flies from the wand (or out of its seal) to the aim point in the same number of ticks
 * the server waits before the damage lands, with a pale trail of streaks and glints. It shrinks to nothing on arrival, where
 * FrostImpact takes over.
 */
public final class FrostBolt implements FxScene.Effect {
	/** Blocks from the base of the crystal to its point; the same as how far a crystal sticks out of its seal. */
	public static final double LENGTH = 2.0;
	private static final double WIDTH = 0.3;

	private final Supplier<Vec3> origin;
	private final Vec3 end;
	private final double startedAt;
	private final double flight;
	private final double scale;
	private final double arcUp;
	private final double arcSide;

	public FrostBolt(Supplier<Vec3> origin, Vec3 end, double startedAt, double flight, double scale, double arcUp, double arcSide) {
		this.origin = origin;
		this.end = end;
		this.startedAt = startedAt;
		this.flight = flight;
		this.scale = scale;
		this.arcUp = arcUp;
		this.arcSide = arcSide;
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > flight + 3.0) {
			return false;
		}
		Vec3 from = origin.get();
		Vec3 axis = end.subtract(from);
		double length = axis.length();
		if (length < 0.3) {
			return false;
		}
		Vec3 dir = axis.scale(1.0 / length);
		Vec3 bend = new Vec3(0.0, arcUp, 0.0).add(dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(arcSide));
		double travel = LENGTH * scale + (length - LENGTH * scale) * Math.pow(Math.min(1.0, t / flight), 0.9);
		double arrived = FxDraw.smooth((t - flight) / 2.5);
		Vec3 tip = pathPoint(from, dir, length, bend, travel);
		Vec3 tail = pathPoint(from, dir, length, bend, Math.max(0.0, travel - LENGTH * scale));
		if (t < 4.0) {
			double m = 1.0 - t / 4.0;
			d.glow(from, 1.0 * scale, FxPalette.FROST_ICE, 0.9 * m);
			d.star(from, 0.8 * scale * m + 0.2, t * 0.3, FxPalette.FROST_WHITE, m * 0.8);
		}
		double size = scale * (1.0 - arrived);
		if (size > 0.02) {
			FrostShard.draw(d, tail, tip, WIDTH * size, t * 0.35);
			d.glow(tip, 0.8 * size, FxPalette.FROST_PALE, 1.0);
		}
		trail(d, from, dir, length, bend, travel, t, size);
		return true;
	}

	/** Pale streaks behind the crystal and a few glints hanging in its wake. */
	private void trail(FxDraw d, Vec3 from, Vec3 dir, double length, Vec3 bend, double travel, double t, double size) {
		double back = Math.max(0.0, travel - LENGTH * scale);
		for (int i = 1; i <= 6; i++) {
			double s0 = back - i * 0.7, s1 = back - (i - 0.6) * 0.7;
			if (s0 < 0.0) {
				break;
			}
			double fade = 1.0 - i / 7.0;
			d.streak(pathPoint(from, dir, length, bend, s0), pathPoint(from, dir, length, bend, Math.max(0.0, s1)), 0.1 * size, FxPalette.FROST_PALE, fade * 0.9);
		}
		Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
		side = side.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
		for (int i = 0; i < 8; i++) {
			double s = back - 0.4 - i * 0.55;
			if (s < 0.0) {
				break;
			}
			double offset = Math.sin(i * 2.4 + 1.0) * 0.3 * size;
			Vec3 at = pathPoint(from, dir, length, bend, s).add(side.scale(offset)).add(0.0, Math.cos(i * 1.9) * 0.2 * size, 0.0);
			d.star(at, 0.13 * size, i + t * 0.2, FxPalette.FROST_WHITE, (1.0 - i / 8.0) * 0.9);
		}
	}

	private static Vec3 pathPoint(Vec3 from, Vec3 dir, double length, Vec3 bend, double along) {
		double f = Math.max(0.0, Math.min(1.0, along / length));
		return from.add(dir.scale(along)).add(bend.scale(4.0 * f * (1.0 - f)));
	}
}
