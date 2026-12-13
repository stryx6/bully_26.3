package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.config.BullyConfig;
import net.minecraft.world.phys.Vec3;

/**
 * One bolt of the storm hitting the ground. The server hurts everything in reach on the tick it sends the strike, so this starts the same
 * tick: a leader runs down from the cloud in a tick, then the bolt stands in the sky, flickering with a new shape every second tick and
 * forking, while the ground flashes white and gold, a ring runs out, short bolts crawl over the ground and sparks fly. The first strike of
 * a cast also flashes the whole screen (when impact frames are on).
 */
public final class StormStrike implements FxScene.Effect {
	private static final double LEADER_TICKS = 1.0;
	private static final double BOLT_TICKS = 9.0;
	private static final double FLASH_TICKS = 10.0;
	private static final double SKY = 10.0;
	private static final int SPARKS = 16;
	private static final int CRAWLERS = 5;
	/** A strike this long after the last big one flashes the screen again. */
	private static final double BIG_GAP = 40.0;
	private static double lastBig = -1000.0;

	private final Vec3 point;
	private final Vec3 top;
	private final double size;
	private final double startedAt;
	private final long seed;
	private final boolean big;
	private final double[][] sparks = new double[SPARKS][5];

	public StormStrike(Vec3 point, double size, double startedAt) {
		this.point = point;
		this.size = size;
		this.startedAt = startedAt;
		this.seed = Double.doubleToLongBits(startedAt) ^ (long) (point.x * 7919 + point.z * 104729);
		Random random = new Random(seed);
		this.top = point.add((random.nextDouble() - 0.5) * 2.4, SKY, (random.nextDouble() - 0.5) * 2.4);
		this.big = startedAt - lastBig > BIG_GAP;
		if (big) {
			lastBig = startedAt;
		}
		for (double[] s : sparks) {
			double yaw = random.nextDouble() * Math.PI * 2.0, lift = 0.3 + random.nextDouble() * 0.7, speed = 0.14 + random.nextDouble() * 0.3;
			s[0] = Math.cos(yaw) * speed;
			s[1] = lift * speed * 1.4;
			s[2] = Math.sin(yaw) * speed;
			s[3] = 8.0 + random.nextDouble() * 8.0;
			s[4] = random.nextDouble() * 6.0;
		}
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > BOLT_TICKS + FLASH_TICKS) {
			return false;
		}
		bolt(d, t);
		screen(d, t);
		if (t < FLASH_TICKS) {
			flash(d, t);
			ground(d, t);
			sparks(d, t);
		}
		return true;
	}

	private void bolt(FxDraw d, double t) {
		if (t > BOLT_TICKS) {
			return;
		}
		double width = 0.09 * Math.sqrt(size);
		if (t < LEADER_TICKS) {
			// the leader: a thinner, paler bolt reaching down
			Vec3 tip = top.add(point.subtract(top).scale(t / LEADER_TICKS));
			StormBolt.draw(d, top, tip, seed, width * 0.6, 0.8, 1);
			return;
		}
		double age = t - LEADER_TICKS;
		// a new shape every second tick, and the light stutters between them
		long shape = seed + (long) (age / 2.0);
		double stutter = ((long) age % 2 == 0) ? 1.0 : 0.6;
		double fade = 1.0 - FxDraw.smooth((age - 4.0) / (BOLT_TICKS - LEADER_TICKS - 4.0));
		StormBolt.draw(d, top, point, shape, width * (1.0 + 0.6 * Math.max(0.0, 1.0 - age / 1.5)), stutter * fade, 3);
	}

	/** Bloom towards the strike on every bolt; the full screen flash only for the first one of a cast. */
	private void screen(FxDraw d, double t) {
		float[] at = d.screen(point);
		if (at != null && t < 8.0) {
			float f = (float) (1.0 - t / 8.0);
			float day = 1.0F - 0.5F * (float) d.daylight;
			FxPost.light(f * 1.1F * day, f * 0.5F * day, at[0], at[1]);
		}
		if (!big || !BullyConfig.get().visuals.impactFrames || !FxPost.bloomOrInkAvailable()) {
			return;
		}
		if (t < 1.0) {
			FxPost.ink(1);
		} else if (t < 2.0) {
			FxPost.ink(2);
		} else if (t < 14.0) {
			FxPost.flash((float) (0.3 * Math.exp(-(t - 2.0) / 2.5)));
		}
	}

	private void flash(FxDraw d, double t) {
		double f = 1.0 - t / FLASH_TICKS;
		Vec3 at = point.add(0.0, 0.4, 0.0);
		d.glow(at, 3.6 * size * (0.6 + 0.4 * f), StormPalette.ELECTRIC, 2.6 * f);
		d.star(at, 3.4 * size * (0.4 + 0.6 * f), 0.3, StormPalette.WHITE_HOT, f);
		d.star(at, 2.3 * size * f, 0.3 + Math.PI / 4.0, StormPalette.PALE, f * 0.8);
		d.sprite(Layer.GLOW, Cell.RAYS, at, 2.2 * size * (0.5 + 0.5 * f), t * 0.2, StormPalette.GOLD, 1.5 * f);
	}

	/** Flat on the ground: a pool of light, a ring running out and short bolts crawling away from the point. */
	private void ground(FxDraw d, double t) {
		Vec3 centre = point.add(0.0, 0.04, 0.0);
		double ebb = 1.0 - FxDraw.smooth(t / FLASH_TICKS);
		double open = FxDraw.smooth(t / 1.5);
		StormBolt.flat(d, Layer.GLOW, Cell.HALO, centre, size * 2.6 * open, StormPalette.GOLD, 1.6 * ebb);
		StormBolt.flat(d, Layer.GLOW, Cell.HALO, centre.add(0.0, 0.004, 0.0), size * 1.1 * open, StormPalette.WHITE_HOT, 2.2 * ebb);
		double grow = FxDraw.smooth(t / 9.0);
		StormBolt.flat(d, Layer.GLOW, Cell.RING, centre.add(0.0, 0.008, 0.0), size * (0.7 + 2.8 * grow), StormPalette.PALE, 2.2 * (1.0 - grow));
		if (t < 6.0) {
			long shape = seed * 13 + (long) (t / 2.0);
			Random random = new Random(shape);
			for (int i = 0; i < CRAWLERS; i++) {
				double a = random.nextDouble() * Math.PI * 2.0, length = (0.9 + random.nextDouble() * 1.3) * size;
				Vec3 end = centre.add(Math.cos(a) * length, 0.03, Math.sin(a) * length);
				StormBolt.draw(d, centre, end, shape * 5 + i, 0.035, 1.0 - t / 6.0, 0);
			}
		}
	}

	private void sparks(FxDraw d, double t) {
		for (double[] s : sparks) {
			if (t > s[3]) {
				continue;
			}
			double f = t / s[3];
			Vec3 now = spark(s, t), before = spark(s, Math.max(0.0, t - 1.3));
			int rgb = f < 0.3 ? FxDraw.mix(StormPalette.WHITE_HOT, StormPalette.ELECTRIC, f / 0.3) : FxDraw.mix(StormPalette.ELECTRIC, StormPalette.HALO, (f - 0.3) / 0.7);
			double alpha = 1.0 - f * f;
			d.streak(before, now, 0.05 * size, rgb, alpha * 1.4);
			d.star(now, 0.12 * size, s[4], rgb, alpha * 0.7);
		}
	}

	private Vec3 spark(double[] s, double t) {
		return point.add(s[0] * t * size, 0.1 + s[1] * t * size - 0.5 * 0.028 * t * t * size, s[2] * t * size);
	}
}
