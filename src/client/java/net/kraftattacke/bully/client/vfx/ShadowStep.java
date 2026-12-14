package net.kraftattacke.bully.client.vfx;

import java.util.Random;
import java.util.UUID;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Shadow Step on the effect layer. While the wand charges, the departure circle builds on the ground under the caster and a thin ring marks
 * where the step would land. On release the caster is already gone on the server: the departure circle stays where it was and unwrites,
 * a smoke burst goes up there, a shadow streak runs to the landing spot and the arrival circle opens on the ground there. There is no
 * damage, so there is nothing to time against; the streak just takes about five ticks.
 * <p>
 * There is no back element on purpose: the caster leaves the circle behind, so anything hung on the body would be left standing at the
 * old spot next to the smoke and fight the streak.
 */
public final class ShadowStep {
	private static final RuneRing DEPARTURE = new RuneRing(ShadowSeal.DEPARTURE);
	private static final RuneRing ARRIVAL = new RuneRing(ShadowSeal.ARRIVAL);
	/** The ground circles are 3.8 blocks across. */
	private static final double RADIUS = 1.9;
	private static final double ARRIVAL_HOLD = 14.0;
	private static final double UNWRITE = 12.0;
	private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);

	private ShadowStep() {
	}

	/** Every frame while a player holds the charge. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		CastCircles.charging(player, DEPARTURE, null, RADIUS, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
		double charge = Math.min(1.0, (player.getTicksUsingItem() + partialTick) / MagicWandItem.fullChargeTicks());
		Vec3 ground = CastCircles.groundOf(player.getUUID());
		if (ground != null) {
			// the circle draws on a darkened floor
			FxScene.addThisFrame(d -> {
				flat(d, Layer.SHADE, Cell.HALO, ground.add(0.0, 0.01, 0.0), RADIUS * 1.15, 0xFFE0C8, 0.3 * charge);
				return true;
			});
		}
		Minecraft client = Minecraft.getInstance();
		Vec3 landing = MagicWandItem.shadowStepTarget(client.level, player, (float) charge);
		if (landing != null) {
			Double floor = groundUnder(landing);
			if (floor != null) {
				Vec3 at = new Vec3(landing.x, floor + 0.03, landing.z);
				FxScene.addThisFrame(d -> {
					double pulse = 0.75 + 0.25 * Math.sin(d.time * 0.3);
					flat(d, Layer.SHADE, Cell.HALO, at, 0.9, 0xFFE0C8, 0.4);
					flat(d, Layer.GLOW, Cell.RING, at.add(0.0, 0.004, 0.0), 0.75, 0x4F7F98, 1.1 * pulse);
					return true;
				});
			}
		}
	}

	/** The step happened: the caster stood at start and now stands at end (both the feet). */
	public static void cast(Vec3 start, Vec3 end) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return;
		}
		UUID caster = casterNear(client, start);
		double now = FxScene.now();
		Double fromFloor = groundUnder(start);
		Double toFloor = groundUnder(end);
		// the circle the charge built stays where it is and unwrites; with no charge (the Rift return) the departure circle is written now
		boolean charged = CastCircles.groundOf(caster) != null;
		CastCircles.release(caster, DEPARTURE, null);
		if (!charged && fromFloor != null) {
			groundCircle(DEPARTURE, new Vec3(start.x, fromFloor + 0.02, start.z), now, 10.0);
		}
		if (toFloor != null) {
			groundCircle(ARRIVAL, new Vec3(end.x, toFloor + 0.02, end.z), now + StepEffect.STREAK_TICKS, ARRIVAL_HOLD);
		}
		FxScene.add(new StepEffect(start, end, fromFloor == null ? start.y : fromFloor, toFloor == null ? end.y : toFloor, now));
	}

	/** A world-anchored ground circle: opens from its centre, holds, unwrites. */
	private static void groundCircle(RuneRing ring, Vec3 centre, double startedAt, double hold) {
		FxScene.add(d -> {
			double t = d.time - startedAt;
			if (t > hold + UNWRITE) {
				return false;
			}
			if (t >= 0.0) {
				ring.draw(d, centre, EAST, NORTH, RADIUS, t, Math.max(0.0, (t - hold) / UNWRITE), 1.0, true);
				flat(d, Layer.SHADE, Cell.HALO, centre.add(0.0, -0.01, 0.0), RADIUS * 1.15, 0xFFE0C8, 0.3 * FxDraw.smooth(t / 6.0) * (1.0 - FxDraw.smooth((t - hold) / UNWRITE)));
			}
			return true;
		});
	}

	/** The caster is the player standing at the start of the step; an unknown one still gets the effect. */
	private static UUID casterNear(Minecraft client, Vec3 start) {
		AbstractClientPlayer best = null;
		double bestDistance = 9.0;
		for (AbstractClientPlayer player : client.level.players()) {
			double distance = player.position().distanceToSqr(start);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = player;
			}
		}
		return best != null ? best.getUUID() : new UUID(0L, 0L);
	}

	/** Top of the block under a point, looking down at most 6 blocks, or null. */
	private static Double groundUnder(Vec3 pos) {
		Minecraft client = Minecraft.getInstance();
		Vec3 above = pos.add(0.0, 0.6, 0.0);
		BlockHitResult hit = client.level.clip(new ClipContext(above, above.add(0.0, -6.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : null;
	}

	static void flat(FxDraw d, Layer layer, Cell cell, Vec3 centre, double radius, int rgb, double alpha) {
		Vec3 a = EAST.scale(radius), b = NORTH.scale(radius);
		d.quad(layer, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}

	/** The smoke burst at each end and the streak between them. */
	private static final class StepEffect implements FxScene.Effect {
		static final double STREAK_TICKS = 5.0;
		private static final int PUFFS = 26;
		private static final double PUFF_LIFE = 22.0;
		private static final int SMOKE = 0x1A2228;
		/** Takes the red out first: the shade layer multiplies by one minus this, so what is left reads cold. */
		private static final int SHADE = 0xFFE0C8;
		private static final int TEAL = 0x2E7F99;
		private static final int COLD_WHITE = 0xDCEFFF;

		private final Vec3 from;
		private final Vec3 to;
		private final double fromFloor;
		private final double toFloor;
		private final double startedAt;
		private final double[][] puffs = new double[PUFFS][6];

		StepEffect(Vec3 from, Vec3 to, double fromFloor, double toFloor, double startedAt) {
			this.from = from.add(0.0, 0.9, 0.0);
			this.to = to.add(0.0, 0.9, 0.0);
			this.fromFloor = fromFloor;
			this.toFloor = toFloor;
			this.startedAt = startedAt;
			Random random = new Random(Double.doubleToLongBits(startedAt) ^ (long) (from.x * 31 + from.z * 17));
			for (double[] p : puffs) {
				double yaw = random.nextDouble() * Math.PI * 2.0, lift = random.nextDouble() * 0.6 - 0.15, speed = 0.05 + random.nextDouble() * 0.08;
				p[0] = Math.cos(yaw) * speed;
				p[1] = lift * speed;
				p[2] = Math.sin(yaw) * speed;
				p[3] = random.nextDouble() * 3.0;
				p[4] = random.nextDouble() * Math.PI * 2.0;
				p[5] = 0.35 + random.nextDouble() * 0.35;
			}
		}

		@Override
		public boolean draw(FxDraw d) {
			double t = d.time - startedAt;
			if (t < 0.0) {
				return true;
			}
			if (t > STREAK_TICKS + PUFF_LIFE + 4.0) {
				return false;
			}
			smoke(d, from, t, 1.0);
			smoke(d, to, t - STREAK_TICKS, 0.8);
			streak(d, t);
			glints(d, t);
			pools(d, t);
			screen(d, t);
			return true;
		}

		/** Smoke that darkens what is behind it (shade layer) with a body of near-black on top, thinning into the air. */
		private void smoke(FxDraw d, Vec3 centre, double t, double scale) {
			for (double[] p : puffs) {
				double age = t - p[3];
				if (age < 0.0 || age > PUFF_LIFE) {
					continue;
				}
				double f = age / PUFF_LIFE;
				double envelope = FxDraw.smooth(age / 3.0) * (1.0 - FxDraw.smooth((f - 0.25) / 0.75));
				// the burst slows as it spreads
				double travel = age * (1.0 - 0.5 * f);
				Vec3 at = centre.add(p[0] * travel * 1.3 * scale, p[1] * travel * 1.3 + age * 0.01, p[2] * travel * 1.3 * scale);
				double radius = (0.5 + 0.8 * f) * p[5] * 1.7 * scale;
				double near = nearFade(d, at);
				d.sprite(Layer.SHADE, Cell.HALO, at, radius * 1.4, p[4] + f * 0.5, SHADE, 0.5 * envelope * near);
				d.sprite(Layer.BODY, Cell.SOFT_A, at, radius, p[4] + f * 0.5, SMOKE, 0.26 * envelope * near);
			}
		}

		/** The shadow between the two points: a dark band, a thin cold core, a dim teal halo and a few blade strokes. */
		private void streak(FxDraw d, double t) {
			Vec3 axis = to.subtract(from);
			double length = axis.length();
			if (length < 0.5) {
				return;
			}
			Vec3 dir = axis.scale(1.0 / length);
			// keep both ends away from the caster's face
			double trim = Math.min(1.2, length * 0.2);
			Vec3 a = from.add(dir.scale(trim)), b = to.subtract(dir.scale(trim));
			double head = FxDraw.smooth(t / STREAK_TICKS);
			double tail = FxDraw.smooth((t - 1.5) / (STREAK_TICKS + 1.0));
			double envelope = 1.0 - FxDraw.smooth((t - STREAK_TICKS - 1.0) / 7.0);
			if (envelope <= 0.0 || head <= tail) {
				return;
			}
			int segments = 8;
			for (int i = 0; i < segments; i++) {
				double u0 = tail + (head - tail) * i / segments, u1 = tail + (head - tail) * (i + 1) / segments;
				Vec3 p0 = a.add(b.subtract(a).scale(u0)), p1 = a.add(b.subtract(a).scale(u1));
				// brighter towards the head, and gone next to the camera
				double s0 = envelope * nearFade(d, p0) * (0.3 + 0.7 * (i / (double) segments));
				double s1 = envelope * nearFade(d, p1) * (0.3 + 0.7 * ((i + 1) / (double) segments));
				d.ribbon(Layer.SHADE, Cell.CORE, p0, p1, 0.32, 0.32, 5.0, 0.0, SHADE, 0.8 * s0, SHADE, 0.8 * s1);
				d.ribbon(Layer.GLOW, Cell.CORE, p0, p1, 0.2, 0.2, 5.0, 0.0, TEAL, 0.5 * s0, TEAL, 0.5 * s1);
				d.ribbon(Layer.GLOW, Cell.CORE, p0, p1, 0.04, 0.04, 5.0, 0.0, COLD_WHITE, 1.2 * s0, COLD_WHITE, 1.2 * s1);
			}
			// thin blade strokes that run a little faster than the band
			Vec3 side = d.sideOf(dir, a.add(b).scale(0.5), 1.0);
			for (int k = -2; k <= 2; k++) {
				if (k == 0) {
					continue;
				}
				double lead = Math.min(1.0, head * (1.0 + 0.12 * Math.abs(k)));
				double lag = Math.max(0.0, lead - 0.35 + 0.05 * Math.abs(k));
				Vec3 off = side.scale(k * 0.2).add(0.0, Math.sin(k * 2.1) * 0.12, 0.0);
				Vec3 p0 = a.add(b.subtract(a).scale(lag)).add(off), p1 = a.add(b.subtract(a).scale(lead)).add(off);
				d.streak(p0, p1, 0.012, 0xC5DCE8, 0.7 * envelope * nearFade(d, p1));
			}
		}

		/** A few cold glints and a dim teal glow where the caster leaves and where he lands. */
		private void glints(FxDraw d, double t) {
			double out = 1.0 - FxDraw.smooth(t / 8.0);
			double in = 1.0 - FxDraw.smooth((t - STREAK_TICKS) / 8.0);
			if (out > 0.0) {
				d.glow(from, 1.5, TEAL, 0.3 * out * nearFade(d, from));
				d.star(from, 0.8 * out, 0.2, COLD_WHITE, 0.3 * out * nearFade(d, from));
			}
			if (t >= STREAK_TICKS && in > 0.0) {
				d.glow(to, 1.5, TEAL, 0.3 * in * nearFade(d, to));
				d.star(to, 0.7 * in, 0.6, COLD_WHITE, 0.3 * in * nearFade(d, to));
			}
		}

		/** Flat on the ground at each end: a dark pool and a ring of dim light that opens and fades. */
		private void pools(FxDraw d, double t) {
			pool(d, new Vec3(from.x, fromFloor + 0.03, from.z), t);
			if (t >= STREAK_TICKS) {
				pool(d, new Vec3(to.x, toFloor + 0.03, to.z), t - STREAK_TICKS);
			}
		}

		private static void pool(FxDraw d, Vec3 centre, double t) {
			double open = FxDraw.smooth(t / 3.0), ebb = 1.0 - FxDraw.smooth((t - 4.0) / 20.0);
			flat(d, Layer.SHADE, Cell.HALO, centre, 1.6 * open, SHADE, 0.55 * ebb);
			double grow = FxDraw.smooth(t / 12.0);
			flat(d, Layer.GLOW, Cell.RING, centre.add(0.0, 0.006, 0.0), 0.6 + 1.9 * grow, TEAL, 1.4 * (1.0 - grow));
		}

		/** The screen dims a touch for anyone near the step. */
		private void screen(FxDraw d, double t) {
			double near = Math.min(d.camera.distanceTo(from), d.camera.distanceTo(to));
			if (near < 12.0) {
				FxPost.dim((float) (0.12 * FxDraw.smooth(t / 2.0) * (1.0 - FxDraw.smooth((t - 6.0) / 10.0))));
			}
		}

		/** 0 next to the camera, 1 from about two blocks away, so nothing hangs in front of the face. */
		private static double nearFade(FxDraw d, Vec3 at) {
			return FxDraw.smooth((d.camera.distanceTo(at) - 0.9) / 1.3);
		}
	}
}
