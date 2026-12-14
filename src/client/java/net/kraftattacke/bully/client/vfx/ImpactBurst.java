package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.config.BullyConfig;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * Where the lance lands: a star flash, a fire sphere with a white rim and radial rays (about 9 ticks), a column of light, sparks on ballistic
 * arcs (about 14 ticks), a few thin warm wisps of smoke (about 20), a ground pool that opens in two ticks and ebbs over a second, and a
 * scorch that stays a little longer.
 */
public final class ImpactBurst implements FxScene.Effect {
	private static final int SPARKS = 26;
	private static final int PUFFS = 12;
	private static final double SPARK_LIFE = 14.0;
	private static final double SMOKE_LIFE = 20.0;
	private static final double POOL_LIFE = 22.0;
	private static final double SCORCH_LIFE = 70.0;

	private final Vec3 point;
	private final double ground;
	private final double size;
	private double startedAt;
	private final boolean decisive;
	/** A spear that follows the first one: flash, fire sphere and sparks only. */
	private final boolean minor;
	private final int hot;
	private final int tint;
	private final double[][] sparks = new double[SPARKS][5];
	private final double[][] puffs = new double[PUFFS][5];

	public ImpactBurst(Vec3 point, double groundY, double size, double startedAt, boolean decisive, boolean minor) {
		this.minor = minor;
		this.point = point;
		this.ground = groundY;
		this.size = size;
		this.startedAt = startedAt;
		this.decisive = decisive;
		this.hot = decisive ? FxPalette.GOLD_KILL : FxPalette.EMBER_HOT;
		this.tint = decisive ? FxPalette.GOLD : FxPalette.EMBER;
		Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (point.x * 31 + point.z * 17));
		for (double[] s : sparks) {
			double yaw = random.nextDouble() * Math.PI * 2.0, lift = 0.25 + random.nextDouble() * 0.75, speed = 0.16 + random.nextDouble() * 0.38;
			s[0] = Math.cos(yaw) * (1.0 - lift * 0.5) * speed;
			s[1] = lift * speed * 1.3;
			s[2] = Math.sin(yaw) * (1.0 - lift * 0.5) * speed;
			s[3] = SPARK_LIFE * (0.65 + random.nextDouble() * 0.5);
			s[4] = random.nextDouble();
		}
		for (double[] p : puffs) {
			p[0] = (random.nextDouble() - 0.5) * 1.6;
			p[1] = (random.nextDouble() - 0.5) * 1.6;
			p[2] = random.nextDouble() * 6.0;
			p[3] = 0.04 + random.nextDouble() * 0.035;
			p[4] = random.nextDouble() * Math.PI * 2.0;
		}
	}

	public void setStart(double startedAt) {
		this.startedAt = startedAt;
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > SCORCH_LIFE) {
			return false;
		}
		screen(d, t);
		flash(d, t);
		sphere(d, t);
		sparks(d, t);
		if (!minor) {
			column(d, t);
			smoke(d, t);
			pool(d, t);
		}
		return true;
	}

	/** Bloom towards the impact, a slight dim for the decisive hit and its impact frames. */
	private void screen(FxDraw d, double t) {
		float[] at = d.screen(point);
		if (at != null && t < 14.0) {
			float f = (float) (1.0 - t / 14.0);
			float day = 1.0F - 0.5F * (float) d.daylight;
			FxPost.light(f * 1.2F * day, f * 0.7F * day, at[0], at[1]);
		}
		if (!decisive) {
			return;
		}
		FxPost.dim((float) (0.22 * FxDraw.smooth(t / 2.0) * (1.0 - FxDraw.smooth((t - 14.0) / 16.0))));
		if (!BullyConfig.get().visuals.impactFrames || !FxPost.bloomOrInkAvailable()) {
			return;
		}
		// two ticks of ink (white on black, then black on white), then a white flash that dies with tau 2.5 ticks
		if (t < 1.0) {
			FxPost.ink(1);
		} else if (t < 2.0) {
			FxPost.ink(2);
		} else if (t < 16.0) {
			FxPost.flash((float) (0.25 * Math.exp(-(t - 2.0) / 2.5)));
		}
	}

	private void flash(FxDraw d, double t) {
		if (t > 9.0) {
			return;
		}
		double f = 1.0 - t / 9.0;
		d.glow(point, 3.4 * size * (0.6 + 0.4 * f), tint, 2.4 * f);
		d.star(point, 3.2 * size * (0.4 + 0.6 * f), 0.3, FxPalette.WHITE, f);
		d.star(point, 2.2 * size * f, 0.3 + Math.PI / 4.0, hot, f * 0.8);
	}

	/** A bright shell of fire: saturated body, a white rim and rays, growing for about 9 ticks. */
	private void sphere(FxDraw d, double t) {
		if (t > 10.0) {
			return;
		}
		double u = t / 10.0;
		double grow = 1.0 - (1.0 - u) * (1.0 - u);
		double r = size * (0.6 + 2.2 * grow);
		double fade = 1.0 - FxDraw.smooth((t - 4.0) / 6.0);
		Vec3 at = point.add(0.0, 0.2, 0.0);
		d.sprite(Layer.BODY, Cell.SOFT_A, at, r * 1.25, 0.0, 0xE8420F, 0.9 * fade);
		d.sprite(Layer.BODY, Cell.SOFT_A, at, r * 0.85, 0.0, 0xFF9A24, 0.95 * fade);
		d.sprite(Layer.BODY, Cell.SOFT_A, at, r * 0.45, 0.0, decisive ? 0xFFE9B0 : 0xFFD060, fade);
		d.sprite(Layer.GLOW, Cell.RING, at, r * 1.15, 0.0, FxPalette.WHITE, 2.4 * (1.0 - u));
		d.sprite(Layer.GLOW, Cell.HALO, at, r * 0.7, 0.0, hot, 2.0 * fade);
		d.sprite(Layer.GLOW, Cell.RAYS, at, r * 2.4, t * 0.15, tint, 1.8 * (1.0 - u));
		d.sprite(Layer.GLOW, Cell.RAYS, at, r * 1.7, -t * 0.2 + 0.5, FxPalette.WHITE, 1.2 * (1.0 - u));
	}

	/** A camera facing column of light over the point. */
	private void column(FxDraw d, double t) {
		if (t > 11.0) {
			return;
		}
		double f = 1.0 - FxDraw.smooth(t / 11.0);
		double rise = FxDraw.smooth(t / 1.5);
		Vec3 top = point.add(0.0, 5.0 * size * rise, 0.0);
		d.ribbon(Layer.GLOW, Cell.CORE, point, top, 1.0 * size * f, 0.4 * size * f, 5.0, 0.0, tint, 0.9, tint, 0.2);
		d.ribbon(Layer.GLOW, Cell.CORE, point, top, 0.3 * size * f, 0.12 * size * f, 5.0, 0.0, hot, 2.4, hot, 0.5);
	}

	private void sparks(FxDraw d, double t) {
		for (double[] s : sparks) {
			if (t > s[3]) {
				continue;
			}
			double f = t / s[3];
			Vec3 now = at(s, t), before = at(s, Math.max(0.0, t - 1.3));
			int rgb = f < 0.35 ? FxDraw.mix(FxPalette.WHITE, tint, f / 0.35) : FxDraw.mix(tint, FxPalette.EMBER_DEEP, (f - 0.35) / 0.65);
			double alpha = 1.0 - f * f;
			d.streak(before, now, 0.06 * size, rgb, alpha * 1.4);
			d.star(now, 0.14 * size, s[4] * 6.0, rgb, alpha * 0.7);
		}
	}

	private Vec3 at(double[] s, double t) {
		return point.add(s[0] * t * size, s[1] * t * size - 0.5 * 0.028 * t * t * size, s[2] * t * size);
	}

	/** Thin warm-grey wisps that rise and spread, gone in about 20 ticks. */
	private void smoke(FxDraw d, double t) {
		for (double[] p : puffs) {
			double age = t - p[2] * 0.5;
			if (age < 0.0 || age > SMOKE_LIFE) {
				continue;
			}
			double f = age / SMOKE_LIFE;
			double envelope = FxDraw.smooth(age / 4.0) * (1.0 - FxDraw.smooth((f - 0.3) / 0.7));
			Vec3 at = point.add(p[0] * size * (0.3 + f), 0.3 + age * p[3] * 2.2, p[1] * size * (0.3 + f));
			double radius = (0.4 + 0.9 * f) * size;
			int rgb = FxDraw.mix(0xB09078, 0x756860, f);
			d.sprite(Layer.BODY, Cell.SMOKE_A, at, radius, p[4] + f * 0.5, rgb, 0.3 * envelope);
		}
	}

	/** Flat on the ground: the pool, a shock ring and the scorch. */
	private void pool(FxDraw d, double t) {
		Vec3 centre = new Vec3(point.x, ground + 0.03, point.z);
		Vec3 x = new Vec3(1.0, 0.0, 0.0), z = new Vec3(0.0, 0.0, 1.0);
		if (t < POOL_LIFE) {
			double open = FxDraw.smooth(t / 2.0);
			double ebb = 1.0 - FxDraw.smooth((t - 2.0) / (POOL_LIFE - 2.0));
			double r = size * 2.6 * open * (1.0 + 0.2 * t / POOL_LIFE);
			int rgb = FxDraw.mix(FxPalette.WHITE, tint, t / 7.0);
			flat(d, Layer.GLOW, Cell.HALO, centre, x, z, r, rgb, 1.7 * ebb);
			flat(d, Layer.GLOW, Cell.HALO, centre.add(0.0, 0.004, 0.0), x, z, r * 0.45, hot, 2.2 * ebb);
		}
		if (t < 12.0) {
			double grow = FxDraw.smooth(t / 12.0);
			flat(d, Layer.GLOW, Cell.RING, centre.add(0.0, 0.008, 0.0), x, z, size * (0.8 + 2.6 * grow), tint, 2.2 * (1.0 - grow));
		}
		double scorch = FxDraw.smooth(t / 3.0) * (1.0 - FxDraw.smooth((t - 30.0) / (SCORCH_LIFE - 30.0)));
		flat(d, Layer.BODY, Cell.DISC_A, centre.add(0.0, 0.001, 0.0), x, z, size * 1.5, 0x120A06, 0.7 * scorch);
		// the only use of the shade layer: a soft darkening of the ground under the burn
		flat(d, Layer.SHADE, Cell.HALO, centre.add(0.0, 0.002, 0.0), x, z, size * 2.0, 0xFFFFFF, 0.35 * scorch);
	}

	private static void flat(FxDraw d, Layer layer, Cell cell, Vec3 centre, Vec3 x, Vec3 z, double radius, int rgb, double alpha) {
		Vec3 a = x.scale(radius), b = z.scale(radius);
		d.quad(layer, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}
}
