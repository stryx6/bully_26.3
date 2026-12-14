package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * Where the seed lands the circle blooms open: a big blossom seal grows out from the centre over the ground, flowers come up all over it
 * and petals rise, at the moment of the first heal and again at every heal of the zone that follows. The server pulses the zone at
 * 19 ticks after the bloom opens and then every 20.
 */
final class BloomField implements FxScene.Effect {
	private static final RuneRing SEAL = new RuneRing(BloomBackSeal.INSTANCE);
	private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);
	private static final double UNWRITE_TICKS = 12.0;
	/** A cast without a zone (the classic spell) lets the bloom stand this long. */
	private static final double SINGLE_TICKS = 26.0;
	private static final double PULSE_TICKS = 16.0;
	private static final double PETAL_TICKS = 34.0;

	private final Vec3 centre;
	private final double radius;
	private final double zoneTicks;
	private final double start;
	private final int flowers;

	/** start is the tick the bloom opens, the same tick as the heal. */
	BloomField(Vec3 centre, double radius, int zoneTicks, double start) {
		this.centre = centre;
		this.radius = radius;
		this.zoneTicks = zoneTicks;
		this.start = start;
		this.flowers = (int) Math.max(8, Math.min(26, radius * radius * 0.45));
	}

	private static double pulseAt(int j) {
		return j == 0 ? 0.0 : 19.0 + 20.0 * (j - 1);
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - start;
		if (t < 0.0) {
			return true;
		}
		double life = Math.max(zoneTicks, SINGLE_TICKS);
		if (t > life + UNWRITE_TICKS) {
			return false;
		}
		double unwrite = BloomDraw.clamp((t - life) / UNWRITE_TICKS);
		double fade = 1.0 - unwrite;
		Vec3 floor = centre.add(0.0, 0.03, 0.0);
		// the circle blooms open from its centre, and closes the same way
		SEAL.draw(d, floor, EAST, NORTH, radius, t, unwrite, 0.85, true);
		if (t < 12.0) {
			d.glow(centre.add(0.0, 0.5, 0.0), radius * 0.6, FxPalette.BLOOM_HALO, 1.6 * (1.0 - t / 12.0));
		}
		for (int i = 0; i < flowers; i++) {
			double a = BloomDraw.rnd(i, 1) * Math.PI * 2.0;
			double r = radius * 0.9 * Math.sqrt(BloomDraw.rnd(i, 2));
			double open = BloomDraw.easeOut((t - 3.0 - 10.0 * BloomDraw.rnd(i, 3)) / 9.0) * fade;
			double size = 0.5 + 0.35 * BloomDraw.rnd(i, 4);
			BloomDraw.flower(d, floor.add(Math.cos(a) * r, 0.0, Math.sin(a) * r), size, open, BloomDraw.rnd(i, 5) * 6.28 + t * 0.012, 2.0);
		}
		for (int j = 0; pulseAt(j) <= zoneTicks; j++) {
			double since = t - pulseAt(j);
			if (since < 0.0) {
				break;
			}
			if (since < PETAL_TICKS) {
				heal(d, floor, since, j, fade);
			}
		}
		return true;
	}

	/** One heal of the zone: a soft band runs out over the ground and petals rise from the whole circle. */
	private void heal(FxDraw d, Vec3 floor, double since, int pulse, double fade) {
		if (since < PULSE_TICKS) {
			double run = BloomDraw.easeOut(since / PULSE_TICKS);
			double alpha = (1.0 - since / PULSE_TICKS) * fade;
			d.annulus(Layer.GLOW, Cell.HALO, floor, EAST, NORTH, Math.max(0.0, radius * run - 1.1), radius * run + 0.05, 0.0, Math.PI * 2.0, 96, true, FxPalette.BLOOM_SPRING, 3.2 * alpha);
		}
		int petals = (int) Math.max(12, Math.min(34, radius * 4.0));
		for (int i = 0; i < petals; i++) {
			int seed = pulse * 100 + i;
			double age = since - 4.0 * BloomDraw.rnd(seed, 1);
			double life = 20.0 + 12.0 * BloomDraw.rnd(seed, 2);
			if (age < 0.0 || age > life) {
				continue;
			}
			double u = age / life;
			double a = BloomDraw.rnd(seed, 3) * Math.PI * 2.0;
			double r = radius * 0.95 * Math.sqrt(BloomDraw.rnd(seed, 4));
			double sway = Math.sin(age * 0.25 + seed) * 0.25;
			Vec3 p = floor.add(Math.cos(a) * r + sway, 0.15 + (1.2 + 1.3 * BloomDraw.rnd(seed, 5)) * BloomDraw.easeOut(u), Math.sin(a) * r - sway);
			double alpha = Math.sin(Math.PI * u) * fade;
			int rgb = i % 5 == 0 ? FxPalette.BLOOM_GOLD : i % 5 == 1 ? FxPalette.BLOOM_SPRING : FxPalette.BLOOM_WHITE;
			BloomDraw.flutter(d, p, 0.17 + 0.09 * BloomDraw.rnd(seed, 6), age * 0.35 + seed, rgb, 3.0 * alpha);
		}
	}
}
