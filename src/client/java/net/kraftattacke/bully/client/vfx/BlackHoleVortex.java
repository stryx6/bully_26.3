package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The black hole itself, from the tick the server starts pulling to the tick it flings everything away:
 * a dark sphere that dims the scene around it, a tilted accretion disc with a white hot inner edge, matter spiralling in on streaks,
 * gravity rings that tighten toward the middle, orbiting stars. In the last COLLAPSE ticks the sphere shrinks and the matter speeds up,
 * and on the tick the server flings (duration) a flash and a shock ring go out.
 */
public final class BlackHoleVortex implements FxScene.Effect {
	private static final double OPEN_TICKS = 6.0;
	private static final double COLLAPSE_TICKS = 8.0;
	private static final double AFTER_TICKS = 18.0;
	private static final int STREAKS = 64;
	private static final int STARS = 16;
	private static final int SPARKS = 36;
	private static final int DISC_SEGMENTS = 48;
	private static final double RING_EVERY = 11.0;
	private static final double RING_LIFE = 26.0;
	private static final double DISC_TILT = 0.6;

	private static final int WHITE_HOT = 0xF6EEFF;
	private static final int MAGENTA = 0xD84CFF;
	private static final int PURPLE = 0x7326D9;
	private static final int VIOLET = 0x4B35C8;
	private static final int VOID = 0x05020C;

	private final Vec3 centre;
	/** How far the pull reaches, in blocks. */
	private final double pull;
	private final double core;
	private final double duration;
	private final double startedAt;
	private final double[][] streaks = new double[STREAKS][5];
	private final double[][] stars = new double[STARS][4];
	private final double[][] sparks = new double[SPARKS][4];

	public BlackHoleVortex(Vec3 centre, double radius, int duration, double startedAt) {
		this.centre = centre;
		this.pull = Math.min(radius, 9.0);
		this.core = 0.55 + 0.1 * radius;
		// the server's first pull tick is the cast tick itself, so its collapse (age == duration) comes one tick before duration has passed
		this.duration = duration - 1;
		this.startedAt = startedAt;
		Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (centre.x * 31 + centre.z * 17));
		for (double[] s : streaks) {
			s[0] = random.nextDouble() * Math.PI * 2.0;
			s[1] = (random.nextDouble() - 0.5) * 0.7 * pull;
			s[2] = 26.0 + random.nextDouble() * 18.0;
			s[3] = random.nextDouble();
			s[4] = 0.45 + random.nextDouble() * 0.55;
		}
		for (double[] s : stars) {
			s[0] = random.nextDouble() * Math.PI * 2.0;
			s[1] = pull * (0.25 + random.nextDouble() * 0.75);
			s[2] = (random.nextDouble() - 0.5) * 0.5 * pull;
			s[3] = random.nextDouble() * Math.PI * 2.0;
		}
		for (double[] s : sparks) {
			double yaw = random.nextDouble() * Math.PI * 2.0, pitch = (random.nextDouble() - 0.5) * 1.6;
			s[0] = Math.cos(yaw) * Math.cos(pitch);
			s[1] = Math.sin(pitch);
			s[2] = Math.sin(yaw) * Math.cos(pitch);
			s[3] = 0.6 + random.nextDouble() * 0.7;
		}
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > duration + AFTER_TICKS) {
			return false;
		}
		if (t >= duration) {
			burst(d, t - duration);
			return true;
		}
		double grow = FxDraw.smooth(t / OPEN_TICKS);
		double squeeze = Math.pow(Math.max(0.0, (t - (duration - COLLAPSE_TICKS)) / COLLAPSE_TICKS), 2.0);
		double coreNow = core * grow * (1.0 - 0.7 * squeeze);
		// by the time the clock reaches the collapse, the matter is falling twice as fast
		double fall = t + 14.0 * squeeze;
		double near = FxDraw.smooth((d.camera.distanceTo(centre) - coreNow * 2.0) / (coreNow * 3.0));

		double psi = t * 0.012;
		Vec3 n = new Vec3(Math.sin(DISC_TILT) * Math.cos(psi), Math.cos(DISC_TILT), Math.sin(DISC_TILT) * Math.sin(psi));
		Vec3 e1 = new Vec3(0.0, 1.0, 0.0).cross(n).normalize();
		Vec3 e2 = n.cross(e1);

		sphere(d, coreNow, near);
		disc(d, e1, e2, coreNow, t, grow * (1.0 - 0.5 * squeeze));
		matter(d, e1, e2, n, coreNow, fall, near);
		gravityRings(d, e1, e2, coreNow, t, grow);
		orbiting(d, e1, e2, n, t, squeeze, grow);
		// the thin bright rim where light bends round the horizon
		d.sprite(Layer.GLOW, Cell.RING, centre, coreNow * 1.18 / 0.78, 0.0, 0xEFE4FF, 1.7 * grow * near);
		d.sprite(Layer.GLOW, Cell.RING, centre, coreNow * 1.7 / 0.78, 0.0, PURPLE, 0.8 * grow * near);
		d.sprite(Layer.GLOW, Cell.RING, centre, coreNow * 1.3 / 0.78, 0.0, MAGENTA, 0.9 * grow + 1.6 * squeeze);
		return true;
	}

	/** Black ball, and a soft shadow round it that darkens whatever is behind. */
	private void sphere(FxDraw d, double coreNow, double near) {
		d.sprite(Layer.SHADE, Cell.HALO, centre, coreNow * 5.0, 0.0, 0xFFFFFF, 0.7 * near);
		d.sprite(Layer.SHADE, Cell.HALO, centre, coreNow * 2.4, 0.0, 0xFFFFFF, 0.8 * near);
		d.sprite(Layer.BODY, Cell.DISC_A, centre, coreNow, 0.0, VOID, 1.0 * near);
	}

	/** The accretion disc: bands white hot to violet, brighter on the side that turns toward us, the far half hidden behind the sphere. */
	private void disc(FxDraw d, Vec3 e1, Vec3 e2, double coreNow, double t, double strength) {
		double inner = coreNow * 1.15, outer = coreNow * 3.6;
		double width = outer - inner;
		double step = Math.PI * 2.0 / DISC_SEGMENTS;
		for (int k = 0; k < DISC_SEGMENTS; k++) {
			double a0 = k * step, a1 = a0 + step * 1.05, mid = a0 + step * 0.5;
			Vec3 radial = e1.scale(Math.cos(mid)).add(e2.scale(Math.sin(mid)));
			Vec3 moving = e1.scale(-Math.sin(mid)).add(e2.scale(Math.cos(mid)));
			double seen = visible(d, radial.scale((inner + outer) * 0.5), coreNow);
			double bright = 0.55 + 0.45 * -moving.dot(d.forward);
			double a = strength * seen * bright;
			d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, inner, inner + width * 0.3, a0, a1, 1, true, WHITE_HOT, 2.6 * a);
			d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, inner + width * 0.15, inner + width * 0.65, a0, a1, 1, true, MAGENTA, 1.9 * a);
			d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, inner + width * 0.4, outer, a0, a1, 1, true, PURPLE, 1.4 * a);
		}
		// a few hot arcs that run round at their own speed, so the disc visibly turns
		for (int i = 0; i < 6; i++) {
			double r = inner + width * (0.08 + 0.15 * i);
			double start = t * 0.4 / (1.0 + i * 0.6) + i * 1.3;
			Vec3 at = e1.scale(Math.cos(start + 0.45)).add(e2.scale(Math.sin(start + 0.45))).scale(r);
			double seen = visible(d, at, coreNow);
			d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, r - width * 0.03, r + width * 0.03, start, start + 0.9, 1, true, i < 2 ? WHITE_HOT : MAGENTA, 1.5 * strength * seen);
		}
	}

	/** 1 where the point is in front of the sphere or clear of it, 0 where the sphere hides it. */
	private double visible(FxDraw d, Vec3 offset, double coreNow) {
		if (offset.dot(d.forward) <= 0.0) {
			return 1.0;
		}
		double across = Math.hypot(offset.dot(d.right), offset.dot(d.up));
		return FxDraw.smooth((across - coreNow * 0.85) / (coreNow * 0.3));
	}

	/** Matter on streaks, each one spiralling in from the edge of the pull and speeding up on the way. */
	private void matter(FxDraw d, Vec3 e1, Vec3 e2, Vec3 n, double coreNow, double fall, double near) {
		for (double[] s : streaks) {
			double u = ((fall / s[2]) + s[3]) % 1.0;
			Vec3 head = spiral(e1, e2, n, s, u, coreNow), tail = spiral(e1, e2, n, s, Math.max(0.0, u - 0.09), coreNow);
			double alpha = FxDraw.smooth(u / 0.15) * (1.0 - FxDraw.smooth((u - 0.92) / 0.08)) * near;
			int rgb = FxDraw.mix(PURPLE, WHITE_HOT, u * u);
			d.streak(tail, head, 0.07 + 0.12 * u, rgb, 1.8 * alpha);
			d.glow(head, 0.35 * u, rgb, 0.5 * alpha);
		}
	}

	private Vec3 spiral(Vec3 e1, Vec3 e2, Vec3 n, double[] s, double u, double coreNow) {
		double radius = coreNow * 1.2 + (pull * s[4] - coreNow * 1.2) * Math.pow(1.0 - u, 1.7);
		double angle = s[0] + Math.PI * 3.2 * Math.pow(u, 1.4);
		double height = s[1] * Math.pow(1.0 - u, 2.0);
		return centre.add(e1.scale(Math.cos(angle) * radius)).add(e2.scale(Math.sin(angle) * radius)).add(n.scale(height));
	}

	/** Rings that start at the edge of the pull and close in on the hole, faster the nearer they get. */
	private void gravityRings(FxDraw d, Vec3 e1, Vec3 e2, double coreNow, double t, double grow) {
		long newest = (long) Math.floor(t / RING_EVERY);
		for (long n = Math.max(0, newest - 2); n <= newest; n++) {
			double age = t - n * RING_EVERY;
			if (age >= RING_LIFE) {
				continue;
			}
			double u = age / RING_LIFE;
			double radius = coreNow * 1.5 + (pull - coreNow * 1.5) * Math.pow(1.0 - u, 1.8);
			double width = 0.08 + 0.025 * radius;
			d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, radius - width, radius + width, 0.0, Math.PI * 2.0, 1, true, VIOLET, 1.4 * Math.sin(Math.PI * u) * grow);
		}
	}

	/** Two tilted orbit ellipses with a bright body on each, and stars that circle the hole, closer ones faster. */
	private void orbiting(FxDraw d, Vec3 e1, Vec3 e2, Vec3 n, double t, double squeeze, double grow) {
		Vec3 va = e2.scale(0.45).add(n.scale(0.9)).normalize();
		Vec3 vb = e1.scale(-0.4).add(n.scale(0.9)).normalize();
		ellipse(d, e1, va, pull * 0.55, pull * 0.24, t, 0.05, grow);
		ellipse(d, e2, vb, pull * 0.42, pull * 0.2, t, 0.08, grow);
		for (double[] s : stars) {
			double radius = s[1] * (1.0 - 0.9 * squeeze);
			double angle = s[0] + t * 0.9 / Math.pow(Math.max(radius, 0.8), 1.5);
			Vec3 at = centre.add(e1.scale(Math.cos(angle) * radius)).add(e2.scale(Math.sin(angle) * radius)).add(n.scale(s[2] * (1.0 - squeeze)));
			d.star(at, 0.1 + 0.07 * (0.5 + 0.5 * Math.sin(t * 0.3 + s[3])), t * 0.05, 0xE8DCFF, 0.9 * grow);
		}
	}

	private void ellipse(FxDraw d, Vec3 u, Vec3 v, double a, double b, double t, double speed, double grow) {
		int steps = 40;
		Vec3 last = centre.add(u.scale(a));
		for (int i = 1; i <= steps; i++) {
			double phi = Math.PI * 2.0 * i / steps;
			Vec3 now = centre.add(u.scale(Math.cos(phi) * a)).add(v.scale(Math.sin(phi) * b));
			d.ribbon(Layer.GLOW, Cell.CORE, last, now, 0.04, 0.04, 5.0, 0.0, MAGENTA, 0.9 * grow, MAGENTA, 0.9 * grow);
			last = now;
		}
		double body = t * speed;
		Vec3 at = centre.add(u.scale(Math.cos(body) * a)).add(v.scale(Math.sin(body) * b));
		d.glow(at, 0.35, MAGENTA, 0.7 * grow);
	}

	/** The fling: a white flash, a ring that runs out over the ground and one that faces the camera, and sparks flying away. */
	private void burst(FxDraw d, double b) {
		double fade = 1.0 - b / AFTER_TICKS;
		if (b < 6.0) {
			double f = 1.0 - b / 6.0;
			d.glow(centre, 4.0 * f + 1.0, WHITE_HOT, 1.6 * f);
			d.star(centre, 3.2 * f + 0.4, b * 0.2, 0xFFFFFF, 1.2 * f);
			d.sprite(Layer.SHADE, Cell.HALO, centre, core * 3.0, 0.0, 0xFFFFFF, 0.5 * f);
		}
		double run = 1.0 - Math.pow(1.0 - Math.min(1.0, b / 12.0), 3.0);
		double radius = core + (pull * 1.1 - core) * run;
		double width = 0.12 + 0.05 * radius;
		double alpha = 2.0 * Math.pow(Math.max(0.0, 1.0 - b / 14.0), 1.5);
		Vec3 east = new Vec3(1.0, 0.0, 0.0), south = new Vec3(0.0, 0.0, 1.0);
		d.annulus(Layer.GLOW, Cell.HALO, centre, east, south, radius - width, radius + width, 0.0, Math.PI * 2.0, 1, true, MAGENTA, alpha);
		d.annulus(Layer.GLOW, Cell.HALO, centre, d.right, d.up, radius * 0.8 - width, radius * 0.8 + width, 0.0, Math.PI * 2.0, 1, true, WHITE_HOT, 0.8 * alpha);
		if (b < 14.0) {
			for (double[] s : sparks) {
				double travel = s[3] * 7.0 * (1.0 - Math.exp(-b / 5.0));
				Vec3 dir = new Vec3(s[0], s[1], s[2]);
				d.streak(centre.add(dir.scale(Math.max(0.0, travel - 0.9))), centre.add(dir.scale(travel)), 0.07, FxDraw.mix(WHITE_HOT, PURPLE, b / 14.0), 1.4 * fade);
			}
		}
	}
}
