package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.config.BullyConfig;
import net.minecraft.world.phys.Vec3;

/**
 * Where the frost shard lands: a six pointed flash, a frost ring and a hexagonal front running out over the ground, ice shards flung out
 * on ballistic arcs, and a few pale puffs of cold mist. A shard that follows the first one (minor) only flashes and throws a few shards.
 */
public final class FrostImpact implements FxScene.Effect {
	private static final int SHARDS = 18;
	private static final double SHARD_LIFE = 16.0;
	private static final double MIST_LIFE = 22.0;
	private static final double RING_LIFE = 12.0;
	private static final Vec3 X = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 Z = new Vec3(0.0, 0.0, 1.0);

	private final Vec3 point;
	private final double ground;
	/** How wide the burst reaches on the ground, in blocks: the radius of the spell. */
	private final double radius;
	private final double startedAt;
	private final boolean decisive;
	private final boolean minor;
	private final double[][] shards = new double[SHARDS][6];
	private final double[][] puffs = new double[8][4];

	public FrostImpact(Vec3 point, double groundY, double radius, double startedAt, boolean decisive, boolean minor) {
		this.point = point;
		this.ground = groundY;
		this.radius = radius;
		this.startedAt = startedAt;
		this.decisive = decisive;
		this.minor = minor;
		Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (point.x * 31 + point.z * 17));
		for (double[] s : shards) {
			double yaw = random.nextDouble() * Math.PI * 2.0, lift = 0.3 + random.nextDouble() * 0.7, speed = 0.12 + random.nextDouble() * 0.2;
			s[0] = Math.cos(yaw) * (1.0 - lift * 0.4) * speed;
			s[1] = lift * speed * 1.5;
			s[2] = Math.sin(yaw) * (1.0 - lift * 0.4) * speed;
			s[3] = SHARD_LIFE * (0.7 + random.nextDouble() * 0.5);
			s[4] = 0.07 + random.nextDouble() * 0.07;
			s[5] = random.nextDouble() * Math.PI * 2.0;
		}
		for (double[] p : puffs) {
			p[0] = (random.nextDouble() - 0.5) * 2.0;
			p[1] = (random.nextDouble() - 0.5) * 2.0;
			p[2] = random.nextDouble() * 5.0;
			p[3] = random.nextDouble() * Math.PI * 2.0;
		}
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > MIST_LIFE + 6.0) {
			return false;
		}
		double size = Math.min(1.6, radius / 3.0) * (minor ? 0.6 : 1.0);
		screen(d, t);
		flash(d, t, size);
		shards(d, t, size);
		if (!minor) {
			ground(d, t);
			mist(d, t, size);
		}
		return true;
	}

	/** Bloom towards the impact; the full charge also dims the world a little and flashes white. */
	private void screen(FxDraw d, double t) {
		float[] at = d.screen(point);
		if (at != null && t < 12.0) {
			float f = (float) (1.0 - t / 12.0);
			float day = 1.0F - 0.5F * (float) d.daylight;
			FxPost.light(f * 1.0F * day, f * 0.5F * day, at[0], at[1]);
		}
		if (!decisive || minor) {
			return;
		}
		FxPost.dim((float) (0.2 * FxDraw.smooth(t / 2.0) * (1.0 - FxDraw.smooth((t - 12.0) / 14.0))));
		if (BullyConfig.get().visuals.impactFrames && FxPost.bloomOrInkAvailable() && t > 0.0 && t < 14.0) {
			FxPost.flash((float) (0.22 * Math.exp(-t / 2.5)));
		}
	}

	/** A six pointed glint: three four pointed stars turned by thirty degrees each. */
	private void flash(FxDraw d, double t, double size) {
		if (t > 9.0) {
			return;
		}
		double f = 1.0 - t / 9.0;
		d.glow(point, 3.2 * size * (0.6 + 0.4 * f), FxPalette.FROST_ICE, 2.2 * f);
		for (int i = 0; i < 3; i++) {
			d.star(point, (3.0 - 0.5 * i) * size * (0.4 + 0.6 * f), i * Math.PI / 6.0 + t * 0.03, i == 0 ? FxPalette.FROST_WHITE : FxPalette.FROST_PALE, f * (1.0 - 0.15 * i));
		}
	}

	private void shards(FxDraw d, double t, double size) {
		for (double[] s : shards) {
			if (t > s[3] || (minor && s[5] > 3.0)) {
				continue;
			}
			double f = t / s[3];
			Vec3 now = shardAt(s, t, size), before = shardAt(s, Math.max(0.0, t - 1.0), size);
			Vec3 along = now.subtract(before);
			if (along.lengthSqr() < 1.0E-6) {
				along = new Vec3(0.0, 1.0, 0.0);
			}
			double shrink = 1.0 - FxDraw.smooth((f - 0.6) / 0.4);
			double length = (0.35 + 0.5 * s[4] * 6.0) * size * shrink;
			FrostShard.draw(d, now.subtract(along.normalize().scale(length)), now, s[4] * size * shrink, s[5]);
		}
	}

	private Vec3 shardAt(double[] s, double t, double size) {
		return point.add(0.0, 0.2, 0.0).add(s[0] * t * size * 2.0, s[1] * t * size * 2.0 - 0.5 * 0.03 * t * t * size, s[2] * t * size * 2.0);
	}

	/** Flat on the ground: a frost ring, a hexagonal front, the cold pool under it. */
	private void ground(FxDraw d, double t) {
		Vec3 centre = new Vec3(point.x, ground + 0.03, point.z);
		if (t < RING_LIFE) {
			double grow = 1.0 - Math.pow(1.0 - t / RING_LIFE, 3.0);
			double fade = 1.0 - FxDraw.smooth((t - 3.0) / (RING_LIFE - 3.0));
			double r = radius * (0.15 + 0.85 * grow);
			flat(d, Layer.GLOW, Cell.RING, centre.add(0.0, 0.008, 0.0), r, FxPalette.FROST_PALE, 2.4 * fade);
			flat(d, Layer.GLOW, Cell.HALO, centre, r * 1.05, FxPalette.FROST_ICE, 1.3 * fade);
			hexagon(d, centre.add(0.0, 0.012, 0.0), r * 0.97, 0.06 * (1.0 - 0.5 * grow), FxPalette.FROST_WHITE, 1.8 * fade);
		}
		double pool = FxDraw.smooth(t / 2.0) * (1.0 - FxDraw.smooth((t - 6.0) / 12.0));
		flat(d, Layer.GLOW, Cell.HALO, centre.add(0.0, 0.004, 0.0), radius * 0.5, FxPalette.FROST_WHITE, 2.0 * pool);
	}

	/** The six sides of a hexagon with a corner at the top, as thin ribbons lying on the ground. */
	static void hexagon(FxDraw d, Vec3 centre, double radius, double halfWidth, int rgb, double alpha) {
		for (int i = 0; i < 6; i++) {
			double a0 = Math.PI / 2.0 + i * Math.PI / 3.0, a1 = a0 + Math.PI / 3.0;
			Vec3 from = centre.add(Math.cos(a0) * radius, 0.0, Math.sin(a0) * radius);
			Vec3 to = centre.add(Math.cos(a1) * radius, 0.0, Math.sin(a1) * radius);
			d.ribbon(Layer.GLOW, Cell.CORE, from, to, halfWidth, halfWidth, 5.0, 0.0, rgb, alpha, rgb, alpha);
		}
	}

	/** Pale, cold puffs that rise slowly and thin out. */
	private void mist(FxDraw d, double t, double size) {
		for (double[] p : puffs) {
			double age = t - p[2] * 0.5;
			if (age < 0.0 || age > MIST_LIFE) {
				continue;
			}
			double f = age / MIST_LIFE;
			double envelope = FxDraw.smooth(age / 4.0) * (1.0 - FxDraw.smooth((f - 0.3) / 0.7));
			Vec3 at = point.add(p[0] * size * (0.4 + f), 0.3 + age * 0.05, p[1] * size * (0.4 + f));
			d.sprite(Layer.BODY, Cell.SMOKE_A, at, (0.5 + 1.0 * f) * size, p[3] + f * 0.4, FxDraw.mix(0xDCF4FF, 0x9CC8F0, f), 0.28 * envelope);
		}
	}

	static void flat(FxDraw d, Layer layer, Cell cell, Vec3 centre, double radius, int rgb, double alpha) {
		Vec3 a = X.scale(radius), b = Z.scale(radius);
		d.quad(layer, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}
}
