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

	private static final int VINES = 8;
	private static final int BEADS = 60;
	private static final int VINE = 0x39C25A;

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
		landing(d, floor, t);
		vines(d, floor, t, fade);
		bigBlossom(d, floor, t, unwrite);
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

	/** The seed lands: a ring of light runs out, a column of it rises and low petals are thrown out over the ground. */
	private void landing(FxDraw d, Vec3 floor, double t) {
		if (t > 16.0) {
			return;
		}
		double run = BloomDraw.easeOut(t / 10.0);
		double alpha = 1.0 - t / 16.0;
		d.annulus(Layer.GLOW, Cell.HALO, floor.add(0.0, 0.02, 0.0), EAST, NORTH, Math.max(0.0, radius * 0.5 * run - 0.5), radius * 0.5 * run + 0.05, 0.0, Math.PI * 2.0, 96, true, FxPalette.BLOOM_GOLD, 3.0 * alpha);
		d.streak(floor, floor.add(0.0, 3.2 * BloomDraw.easeOut(t / 6.0), 0.0), 0.35 * alpha, FxPalette.BLOOM_PALE, 1.1 * alpha);
		for (int i = 0; i < 26; i++) {
			double a = BloomDraw.rnd(i, 11) * Math.PI * 2.0;
			double reach = (0.8 + 2.2 * BloomDraw.rnd(i, 12)) * BloomDraw.easeOut(t / 14.0);
			double height = 0.25 + 0.9 * BloomDraw.rnd(i, 13) * Math.sin(Math.PI * Math.min(1.0, t / 16.0));
			Vec3 p = floor.add(Math.cos(a) * reach, height, Math.sin(a) * reach);
			BloomDraw.flutter(d, p, 0.13, t * 0.5 + i, i % 3 == 0 ? FxPalette.BLOOM_GOLD : FxPalette.BLOOM_WHITE, 3.0 * alpha);
		}
	}

	/** The middle of the circle: a stem pushes up, the bud on it opens in stages, breathes at every heal and closes when the zone ends. */
	private void bigBlossom(FxDraw d, Vec3 floor, double t, double unwrite) {
		double size = Math.max(0.9, Math.min(1.5, radius * 0.3));
		double rise = BloomDraw.easeOut(t / 8.0);
		double height = size * 1.1 * rise * (1.0 - unwrite);
		double open = BloomDraw.clamp((t - 7.0) / 24.0) * (1.0 - BloomDraw.clamp(unwrite * 1.6));
		double breath = 0.0;
		for (int j = 0; pulseAt(j) <= zoneTicks; j++) {
			double since = t - pulseAt(j);
			if (since >= 0.0 && since < 8.0) {
				breath = Math.max(breath, Math.sin(Math.PI * since / 8.0));
			}
		}
		for (int i = 0; i <= 12; i++) {
			double u = i / 12.0;
			BloomDraw.bead(d, floor.add(Math.sin(u * 3.0) * 0.05, height * u, 0.0), 0.1 * (1.0 - 0.3 * u) * Math.min(1.0, rise * 3.0), 0x2EA84F);
		}
		double scale = 1.0 - unwrite * unwrite;
		Vec3 top = floor.add(0.0, height, 0.0);
		BloomBlossom.draw(d, top, new Vec3(0.0, 1.0, 0.0), size * (0.35 + 0.65 * rise) * scale * (1.0 + 0.06 * breath), open, t * 0.01);
		if (breath > 0.0) {
			d.glow(top.add(0.0, size * 0.4, 0.0), size * 1.6, FxPalette.BLOOM_GOLD, 0.8 * breath);
		}
	}

	/** Eight vines run out over the ground from the middle, leafing as they go, and open a small flower where each one ends. */
	private void vines(FxDraw d, Vec3 floor, double t, double fade) {
		for (int k = 0; k < VINES; k++) {
			double grown = BloomDraw.easeOut((t - 2.0 - k * 0.6) / 15.0);
			if (grown <= 0.0) {
				continue;
			}
			double start = k * Math.PI * 2.0 / VINES;
			Vec3 last = null;
			for (int i = 0; i <= BEADS; i++) {
				double u = (double) i / BEADS;
				if (u > grown) {
					break;
				}
				double a = start + u * 1.2 + 0.25 * Math.sin(u * 7.0 + k);
				double r = radius * (0.12 + 0.78 * u);
				Vec3 p = floor.add(Math.cos(a) * r, 0.04 + 0.05 * Math.sin(u * 9.0 + k), Math.sin(a) * r);
				BloomDraw.bead(d, p, 0.085 * (1.0 - 0.45 * u) * fade, VINE);
				if (i % 4 == 0) {
					d.glow(p, 0.35, FxPalette.BLOOM_HALO, 0.5 * fade);
				}
				if (i % 8 == 5) {
					double side = (i / 8) % 2 == 0 ? 1.0 : -1.0;
					Vec3 out = new Vec3(-Math.sin(a + 1.2), 0.25, Math.cos(a + 1.2)).scale(side);
					BloomDraw.leaf(d, p, p.add(out.scale(0.45 * fade)), 0.13 * fade, FxPalette.BLOOM_LEAF);
				}
				last = p;
			}
			if (last != null && grown >= 1.0) {
				BloomDraw.flower(d, last, 0.38, BloomDraw.easeOut((t - 20.0 - k * 0.8) / 8.0) * fade, k * 1.3, 2.0);
			}
		}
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
