package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The thunder cloud over the storm and its mark on the ground. The cloud grows for the first 12 ticks (the same lead the server waits
 * before the first bolt), then stays dark and flickers with light inside until the last bolt is down and it fades. On the ground a broken
 * ring of storm-cloud arcs shows the circle the bolts fall in.
 */
public final class StormCloud implements FxScene.Effect {
	/** Blocks from the ground to the underside of the cloud. */
	public static final double HEIGHT = 9.0;
	private static final double GROW_TICKS = 12.0;
	private static final double FADE_TICKS = 8.0;
	private static final int PUFFS = 20;

	private final Vec3 centre;
	private final double radius;
	private final double startedAt;
	private final double duration;
	private final double[][] puffs = new double[PUFFS][5];

	public StormCloud(Vec3 centre, double radius, double startedAt, double duration) {
		this.centre = centre;
		this.radius = radius;
		this.startedAt = startedAt;
		this.duration = duration;
		Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (centre.x * 31 + centre.z * 17));
		for (double[] p : puffs) {
			double a = random.nextDouble() * Math.PI * 2.0, r = Math.sqrt(random.nextDouble()) * 0.85;
			p[0] = Math.cos(a) * r;
			p[1] = Math.sin(a) * r;
			p[2] = (random.nextDouble() - 0.5) * 1.0;
			p[3] = 1.7 + random.nextDouble() * 1.5;
			p[4] = random.nextDouble() * Math.PI * 2.0;
		}
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > duration) {
			return false;
		}
		double grow = FxDraw.smooth(t / GROW_TICKS);
		double fade = 1.0 - FxDraw.smooth((t - (duration - FADE_TICKS)) / FADE_TICKS);
		cloud(d, t, grow, fade);
		markGround(d, t, grow, fade);
		return true;
	}

	private void cloud(FxDraw d, double t, double grow, double fade) {
		Vec3 base = centre.add(0.0, HEIGHT + 1.0, 0.0);
		for (int i = 0; i < PUFFS; i++) {
			double[] p = puffs[i];
			Vec3 at = base.add(p[0] * radius * grow, p[2], p[1] * radius * grow);
			double size = p[3] * (0.3 + 0.7 * grow) * (0.8 + 0.25 * radius / 5.0);
			int rgb = FxDraw.mix(StormPalette.CLOUD_DARK, StormPalette.CLOUD_LIGHT, (i % 4) / 4.0);
			d.sprite(Layer.BODY, Cell.SMOKE_A, at, size, p[4] + t * 0.01, rgb, 0.85 * fade);
			// light flickers inside now and then, a different puff each couple of ticks
			long slot = (long) (t / 1.5);
			if (new Random(slot * 31 + i).nextInt(7) == 0) {
				d.glow(at.add(0.0, -0.4, 0.0), size * 2.2, StormPalette.GOLD, 0.45 * fade * grow);
			}
		}
		// the underside is lit from within
		StormBolt.flat(d, Layer.GLOW, Cell.HALO, base.add(0.0, -0.9, 0.0), radius * 0.9 * grow, StormPalette.HALO, 0.5 * fade);
	}

	/** A broken ring of arcs on the ground at the radius of the storm, turning slowly, and one more in the sky under the cloud. */
	private void markGround(FxDraw d, double t, double grow, double fade) {
		Vec3 east = new Vec3(1.0, 0.0, 0.0), north = new Vec3(0.0, 0.0, -1.0);
		Vec3 ground = centre.add(0.0, 0.05, 0.0);
		double r = radius * grow;
		for (int k = 0; k < 10; k++) {
			double a0 = t * 0.03 + k * Math.PI * 2.0 / 10.0;
			double a1 = a0 + Math.PI * 2.0 / 10.0 * 0.62;
			d.annulus(Layer.GLOW, Cell.HALO, ground, east, north, r - 0.22, r + 0.22, a0, a1, 1, true, StormPalette.GOLD, 2.0 * fade);
			d.annulus(Layer.GLOW, Cell.HALO, ground.add(0.0, 0.005, 0.0), east, north, r - 0.07, r + 0.07, a0, a1, 1, true, StormPalette.WHITE_HOT, 3.0 * fade);
		}
	}
}
