package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The frost field on the ground for as long as the server keeps it: ice crystals grow out of the ground in a hexagonal pattern the moment
 * the shard lands, a hexagon with six spokes is frozen into the floor, and glints run over the crystal tips. When the field ends on the
 * server every crystal bursts into flying shards in the same tick.
 */
public final class FrostField implements FxScene.Effect {
	private static final double GROW_TICKS = 4.0;
	private static final double FADE_TICKS = 6.0;
	private static final double DEBRIS_LIFE = 18.0;
	private static final int DEBRIS_EACH = 3;

	private record Spike(Vec3 base, Vec3 dir, double height, double width, double delay, double roll) {
	}

	private final Vec3 centre;
	private final double radius;
	private final double startedAt;
	private final double duration;
	private final List<Spike> spikes = new ArrayList<>();
	private final double[][] debris;

	public FrostField(Vec3 centre, double groundY, double radius, double startedAt, double duration) {
		this.centre = new Vec3(centre.x, groundY + 0.03, centre.z);
		this.radius = radius;
		this.startedAt = startedAt;
		this.duration = duration;
		Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (centre.x * 31 + centre.z * 17));
		double scale = Math.max(0.6, radius / 3.0);
		spikes.add(spike(random, 0.0, 0.0, 2.4 * scale, 0.34 * scale, 0.0));
		for (int k = 0; k < 6; k++) {
			double corner = Math.PI / 2.0 + k * Math.PI / 3.0;
			spikes.add(spike(random, corner, radius * 0.6, (1.5 + random.nextDouble() * 0.4) * scale, 0.26 * scale, 1.0 + k * 0.3));
			spikes.add(spike(random, corner + Math.PI / 6.0, radius * 0.9, (0.8 + random.nextDouble() * 0.3) * scale, 0.19 * scale, 2.0 + k * 0.3));
			spikes.add(spike(random, corner + Math.PI / 6.0, radius * 0.3, (0.6 + random.nextDouble() * 0.3) * scale, 0.16 * scale, 0.6 + k * 0.2));
		}
		debris = new double[spikes.size() * DEBRIS_EACH][6];
		for (double[] s : debris) {
			double yaw = random.nextDouble() * Math.PI * 2.0, lift = 0.35 + random.nextDouble() * 0.65, speed = 0.1 + random.nextDouble() * 0.22;
			s[0] = Math.cos(yaw) * (1.0 - lift * 0.4) * speed;
			s[1] = lift * speed * 1.6;
			s[2] = Math.sin(yaw) * (1.0 - lift * 0.4) * speed;
			s[3] = DEBRIS_LIFE * (0.7 + random.nextDouble() * 0.4);
			s[4] = 0.06 + random.nextDouble() * 0.07;
			s[5] = random.nextDouble() * Math.PI * 2.0;
		}
	}

	private Spike spike(Random random, double angle, double distance, double height, double width, double delay) {
		Vec3 base = centre.add(Math.cos(angle) * distance, 0.0, Math.sin(angle) * distance);
		// every crystal leans a little outwards, none stands dead straight
		Vec3 lean = distance < 0.01 ? new Vec3(0.0, 0.0, 0.0) : new Vec3(Math.cos(angle), 0.0, Math.sin(angle)).scale(0.12 + random.nextDouble() * 0.12);
		Vec3 side = new Vec3(random.nextDouble() - 0.5, 0.0, random.nextDouble() - 0.5).scale(0.12);
		return new Spike(base, new Vec3(0.0, 1.0, 0.0).add(lean).add(side).normalize(), height, width, delay, random.nextDouble() * Math.PI);
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > duration + DEBRIS_LIFE + 2.0) {
			return false;
		}
		if (t < duration) {
			standing(d, t);
		} else {
			shattering(d, t - duration);
		}
		return true;
	}

	private void standing(FxDraw d, double t) {
		double fade = 1.0 - FxDraw.smooth((t - (duration - FADE_TICKS)) / FADE_TICKS) * 0.35;
		double appear = FxDraw.smooth(t / 3.0);
		double breath = 0.85 + 0.15 * Math.sin(t * 0.18);
		// the pool of cold, the hexagon and its six spokes frozen into the ground
		FrostImpact.flat(d, Layer.GLOW, Cell.HALO, centre, radius * 1.1, FxPalette.FROST_MID, 1.0 * appear * breath * fade);
		FrostImpact.flat(d, Layer.GLOW, Cell.HALO, centre.add(0.0, 0.003, 0.0), radius * 0.55, FxPalette.FROST_PALE, 0.9 * appear * fade);
		FrostImpact.hexagon(d, centre.add(0.0, 0.012, 0.0), radius, 0.05, FxPalette.FROST_PALE, 1.5 * appear * fade);
		FrostImpact.hexagon(d, centre.add(0.0, 0.012, 0.0), radius * 0.6, 0.035, FxPalette.FROST_PALE, 1.1 * appear * fade);
		for (int k = 0; k < 6; k++) {
			double a = Math.PI / 2.0 + k * Math.PI / 3.0;
			Vec3 to = centre.add(Math.cos(a) * radius, 0.012, Math.sin(a) * radius);
			d.ribbon(Layer.GLOW, Cell.CORE, centre.add(0.0, 0.012, 0.0), to, 0.04, 0.04, 5.0, 0.0, FxPalette.FROST_WHITE, 1.3 * appear * fade, FxPalette.FROST_PALE, 0.5 * appear * fade);
		}
		int index = 0;
		for (Spike s : spikes) {
			double grow = 1.0 - Math.pow(1.0 - Math.max(0.0, Math.min(1.0, (t - s.delay()) / GROW_TICKS)), 3.0);
			if (grow > 0.0) {
				Vec3 tip = s.base().add(s.dir().scale(s.height() * grow));
				FrostShard.draw(d, s.base().subtract(s.dir().scale(0.05)), tip, s.width() * (0.5 + 0.5 * grow), s.roll());
				// a glint now and then runs over the tip
				double twinkle = Math.pow(Math.max(0.0, Math.sin(t * 0.22 + index * 1.7)), 8.0);
				if (twinkle > 0.02) {
					d.star(tip, 0.45 * s.width() / 0.2 * twinkle, t * 0.1, FxPalette.FROST_WHITE, twinkle);
				}
			}
			index++;
		}
	}

	/** The field ends: a flash, a last ring, and every crystal comes apart. */
	private void shattering(FxDraw d, double t) {
		if (t < 8.0) {
			double f = 1.0 - t / 8.0;
			d.glow(centre.add(0.0, 0.6, 0.0), radius * 0.9, FxPalette.FROST_ICE, 1.8 * f);
			d.star(centre.add(0.0, 0.6, 0.0), radius * 0.6 * (0.4 + 0.6 * f), 0.2, FxPalette.FROST_WHITE, f);
			FrostImpact.flat(d, Layer.GLOW, Cell.RING, centre.add(0.0, 0.01, 0.0), radius * (0.7 + 0.5 * (1.0 - f)), FxPalette.FROST_PALE, 2.2 * f);
		}
		int index = 0;
		for (Spike s : spikes) {
			for (int k = 0; k < DEBRIS_EACH; k++) {
				double[] p = debris[index * DEBRIS_EACH + k];
				if (t > p[3]) {
					continue;
				}
				double f = t / p[3];
				Vec3 start = s.base().add(s.dir().scale(s.height() * (0.2 + 0.3 * k)));
				Vec3 now = flung(start, p, t), before = flung(start, p, Math.max(0.0, t - 1.0));
				Vec3 along = now.subtract(before);
				if (along.lengthSqr() < 1.0E-6) {
					continue;
				}
				double shrink = 1.0 - FxDraw.smooth((f - 0.55) / 0.45);
				double length = (0.3 + s.height() * 0.15) * shrink;
				FrostShard.draw(d, now.subtract(along.normalize().scale(length)), now, p[4] * shrink * (0.6 + s.width()), p[5]);
			}
			index++;
		}
	}

	private static Vec3 flung(Vec3 start, double[] p, double t) {
		return start.add(p[0] * t * 2.0, p[1] * t * 2.0 - 0.5 * 0.03 * t * t, p[2] * t * 2.0);
	}
}
