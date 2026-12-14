package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.entity.SeraphCinematics;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The ground side of the Seraph's melee: the marks that show where a leap, a dive or the wing sweep will land (world anchored, they are the
 * impact zone), and what comes of the landing: a shock ring, cracks of light in the floor, sparks, and for the dive a pillar of light.
 * The server says when each one starts and when it lands (SeraphCinematics.melee), so the visual lands with the damage.
 */
public final class BossLandingFx {
	static final int LEAP = 0, DIVE = 1, SWEEP = 2;
	private static final RuneRing SEAL = new RuneRing(FallenLandingSeal.INSTANCE);
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	private static final double SEAL_UNWRITE = 10.0;
	private static final double RING_LIFE = 16.0;
	private static final double CRACK_GROW = 6.0, CRACK_LIFE = 46.0;
	private static final double WING_LIFE = 14.0;
	private static final int MAX_MARKS = 8, MAX_LANDINGS = 6;

	private static final class Mark {
		final int boss, family;
		final Vec3 centre;
		final double radius, start, ticks;
		double landedAt = -1.0;

		Mark(int boss, int family, Vec3 centre, double radius, double start, double ticks) {
			this.boss = boss;
			this.family = family;
			this.centre = centre;
			this.radius = radius;
			this.start = start;
			this.ticks = ticks;
		}
	}

	private static final class Landing {
		final int family;
		final Vec3 centre;
		final double radius, start, yaw;
		/** Cracks as segments: from, to, half width, distance from the middle where the segment ends. */
		final List<double[]> cracks = new ArrayList<>();

		Landing(int family, Vec3 centre, double radius, double start, double yaw) {
			this.family = family;
			this.centre = centre;
			this.radius = radius;
			this.start = start;
			this.yaw = yaw;
			makeCracks(new Random(Double.doubleToLongBits(start) ^ (long) (centre.x * 31 + centre.z * 17)));
		}

		private void makeCracks(Random random) {
			int main = family == LEAP ? 7 : family == DIVE ? 10 : 9;
			double reach = radius * (family == SWEEP ? 0.9 : 1.15);
			int steps = 6;
			for (int i = 0; i < main; i++) {
				double angle = (i + random.nextDouble() * 0.6) * Math.PI * 2.0 / main;
				double x = Math.cos(angle) * 0.4, z = Math.sin(angle) * 0.4;
				double length = reach * (0.8 + random.nextDouble() * 0.4) / steps;
				double travelled = 0.4;
				for (int s = 0; s < steps; s++) {
					angle += (random.nextDouble() - 0.5) * 0.7;
					double nx = x + Math.cos(angle) * length, nz = z + Math.sin(angle) * length;
					double half = 0.15 * (1.0 - 0.7 * s / steps);
					travelled += length;
					cracks.add(new double[] {x, z, nx, nz, half, travelled});
					if ((s == 1 || s == 3) && random.nextBoolean()) {
						double side = angle + (random.nextBoolean() ? 0.8 : -0.8);
						cracks.add(new double[] {x, z, x + Math.cos(side) * length * 1.6, z + Math.sin(side) * length * 1.6, half * 0.6, travelled + length * 0.6});
					}
					x = nx;
					z = nz;
				}
			}
		}
	}

	private static final List<Mark> MARKS = new ArrayList<>();
	private static final List<Landing> LANDINGS = new ArrayList<>();
	private static boolean drawing;

	private BossLandingFx() {
	}

	/** A message of the server (SeraphCinematics.melee) about a mark or a landing. */
	public static void receive(int type, int boss, Vec3 pos, float radius, int ticks, float yaw) {
		double now = FxScene.now();
		switch (type) {
			case SeraphCinematics.LEAP_SEAL -> mark(boss, LEAP, pos, radius, now, ticks);
			case SeraphCinematics.DIVE_SEAL -> mark(boss, DIVE, pos, radius, now, ticks);
			case SeraphCinematics.SWEEP_SEAL -> mark(boss, SWEEP, pos, radius, now, ticks);
			case SeraphCinematics.LEAP_LAND -> land(boss, LEAP, pos, radius, now, yaw);
			case SeraphCinematics.DIVE_LAND -> land(boss, DIVE, pos, radius, now, yaw);
			case SeraphCinematics.SWEEP_HIT -> land(boss, SWEEP, pos, radius, now, yaw);
			default -> { }
		}
	}

	private static void mark(int boss, int family, Vec3 pos, double radius, double now, int ticks) {
		Vec3 centre = family == SWEEP ? onGround(pos, 0.4) : onGround(pos, 2.5);
		if (MARKS.size() >= MAX_MARKS) {
			MARKS.remove(0);
		}
		MARKS.add(new Mark(boss, family, centre, radius, now, Math.max(1, ticks)));
		ensureDrawing();
	}

	private static void land(int boss, int family, Vec3 pos, double radius, double now, float yaw) {
		Mark mark = null;
		for (Mark m : MARKS) {
			if (m.boss == boss && m.family == family && m.landedAt < 0.0) {
				mark = m;
			}
		}
		Vec3 centre;
		double r = radius;
		if (mark != null) {
			mark.landedAt = now;
			centre = mark.centre;
			r = mark.radius;
		} else {
			centre = onGround(pos, family == SWEEP ? 0.4 : 2.5);
		}
		if (LANDINGS.size() >= MAX_LANDINGS) {
			LANDINGS.remove(0);
		}
		LANDINGS.add(new Landing(family, centre, r, now, yaw));
		ensureDrawing();
	}

	/** The top of the block under pos (looking from a little above it), at most 8 blocks down; pos itself when there is none. */
	static Vec3 onGround(Vec3 pos, double above) {
		Minecraft client = Minecraft.getInstance();
		if (client.level == null) {
			return pos;
		}
		Vec3 from = pos.add(0.0, above, 0.0);
		BlockHitResult hit = client.level.clip(new ClipContext(from, from.add(0.0, -8.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? new Vec3(pos.x, hit.getLocation().y + 0.03, pos.z) : pos;
	}

	/** Starts the texture of the seal, which is painted on a background thread: the first leap should not wait for it. */
	public static void warm() {
		SEAL.design();
	}

	private static void ensureDrawing() {
		if (!drawing) {
			drawing = true;
			FxScene.add(BossLandingFx::draw);
		}
	}

	private static boolean draw(FxDraw d) {
		for (Iterator<Mark> it = MARKS.iterator(); it.hasNext();) {
			Mark m = it.next();
			if (!drawMark(d, m)) {
				it.remove();
			}
		}
		for (Iterator<Landing> it = LANDINGS.iterator(); it.hasNext();) {
			if (!drawLanding(d, it.next())) {
				it.remove();
			}
		}
		drawing = !MARKS.isEmpty() || !LANDINGS.isEmpty();
		return drawing;
	}

	// ------------------------------------------------------------------ marks

	private static boolean drawMark(FxDraw d, Mark m) {
		double t = d.time - m.start;
		// a mark that never landed (the boss died, the attack broke off) goes quietly a few ticks after it should have
		double end = m.landedAt >= 0.0 ? m.landedAt - m.start + 2.0 : m.ticks + 6.0;
		double unwrite = (t - end) / SEAL_UNWRITE;
		if (unwrite >= 1.0 || t < 0.0) {
			return unwrite < 1.0;
		}
		double progress = BossBands.clamp01(t / m.ticks);
		if (m.family == SWEEP) {
			sweepMark(d, m, t, progress, Math.max(0.0, unwrite));
		} else {
			sealMark(d, m, t, progress, Math.max(0.0, unwrite));
		}
		return true;
	}

	/** Leap and dive: the seal turns on the ground, a ring closes in on it until the moment of the landing, and it burns brighter as it does. */
	private static void sealMark(FxDraw d, Mark m, double t, double progress, double unwrite) {
		Vec3 c = m.centre;
		SEAL.draw(d, c, BossBands.EAST, BossBands.NORTH, m.radius, t, unwrite, 0.9 + 0.3 * progress, true);
		if (unwrite > 0.0) {
			return;
		}
		double closing = m.radius * (1.0 + 0.7 * Math.pow(1.0 - progress, 2.0));
		double fade = BossBands.clamp01(t / 4.0);
		BossBands.groundRing(d, Layer.GLOW, c.add(0.0, 0.02, 0.0), closing - 0.12, closing + 0.12, 0.0, Math.PI * 2.0, 0xFFFFFF, 2.4 * fade);
		BossBands.groundRing(d, Layer.BODY, c.add(0.0, 0.02, 0.0), m.radius - 0.5, m.radius + 0.15, 0.0, Math.PI * 2.0, BossBands.CRIMSON, (0.25 + 0.35 * progress) * fade);
		if (progress > 0.7) { // the last stretch: the whole mark flares, so the moment is unmistakable
			double k = (progress - 0.7) / 0.3;
			d.glow(c.add(0.0, 0.15, 0.0), m.radius * 1.1, BossBands.GOLD, 0.35 * k * k);
		}
	}

	/**
	 * Wing sweep: two arcs of light write the ring of the sweep from its top round to its bottom, in both directions, and meet exactly at the
	 * moment of the hit, on a faint crimson rim at the edge of the zone.
	 */
	private static void sweepMark(FxDraw d, Mark m, double t, double progress, double unwrite) {
		Vec3 c = m.centre.add(0.0, 0.02, 0.0);
		double fade = BossBands.clamp01(t / 3.0) * (1.0 - unwrite);
		double r = m.radius;
		BossBands.groundRing(d, Layer.BODY, c, r - 0.9, r + 0.1, 0.0, Math.PI * 2.0, BossBands.CRIMSON, (0.12 + 0.3 * progress) * fade);
		double written = BossBands.easeOut(progress) * Math.PI;
		double top = Math.PI / 2.0;
		BossBands.groundRing(d, Layer.BODY, c, r - 0.5, r + 0.12, top - written, top + written, 0xFFFFFF, 0.95 * fade);
		BossBands.groundRing(d, Layer.BODY, c, r - 1.4, r - 0.3, top - written, top + written, BossBands.YELLOW, 0.6 * fade);
		BossBands.groundRing(d, Layer.GLOW, c, r - 0.28, r + 0.1, top - written, top + written, 0xFFFFFF, 2.2 * fade);
		BossBands.groundRing(d, Layer.GLOW, c, r - 1.1, r - 0.1, top - written, top + written, BossBands.GOLD, 1.1 * fade);
		BossBands.groundRing(d, Layer.GLOW, c, r * 0.66 - 0.1, r * 0.66 + 0.1, 0.0, Math.PI * 2.0, BossBands.YELLOW, 0.9 * progress * fade);
		for (double a : new double[] {top - written, top + written}) { // the two writing points
			Vec3 tip = c.add(Math.cos(a) * (r - 0.1), 0.05, -Math.sin(a) * (r - 0.1));
			d.star(tip, 0.9, d.time * 0.2, 0xFFFFFF, 0.95 * fade);
		}
	}

	// ------------------------------------------------------------------ landings

	private static boolean drawLanding(FxDraw d, Landing l) {
		double t = d.time - l.start;
		if (t < 0.0) {
			return true;
		}
		if (t > CRACK_LIFE) {
			return false;
		}
		Vec3 c = l.centre;
		BossBands.screenHit(d, c.add(0.0, 0.6, 0.0), t, l.family != LEAP);
		if (t < RING_LIFE) {
			shockRing(d, l, t);
			centreFlash(d, l, t);
		}
		if (l.family == SWEEP) {
			wings(d, l, t);
		}
		if (l.family == DIVE && t < 6.0) {
			pillar(d, c, t);
		}
		if (t < 12.0) {
			sparks(d, l, t);
		}
		cracks(d, l, t);
		return true;
	}

	/** The ring races out to the edge of the zone: a white-hot front, a gold band behind it, and dark crimson behind that. */
	private static void shockRing(FxDraw d, Landing l, double t) {
		double life = l.family == SWEEP ? 9.0 : 11.0;
		double r = l.radius * (0.15 + 0.85 * BossBands.easeOut(t / life));
		double fade = 1.0 - BossBands.clamp01((t - 4.0) / (RING_LIFE - 4.0));
		Vec3 c = l.centre.add(0.0, 0.04, 0.0);
		BossBands.groundRing(d, Layer.BODY, c, r - 3.0, r - 1.1, 0.0, Math.PI * 2.0, 0x2A0A08, 0.45 * fade);
		BossBands.groundRing(d, Layer.BODY, c, r - 2.1, r, 0.0, Math.PI * 2.0, BossBands.ORANGE, 0.55 * fade);
		BossBands.groundRing(d, Layer.BODY, c, r - 0.9, r + 0.05, 0.0, Math.PI * 2.0, BossBands.YELLOW, 0.85 * fade);
		BossBands.groundRing(d, Layer.BODY, c, r - 0.4, r + 0.1, 0.0, Math.PI * 2.0, 0xFFFFFF, 0.95 * fade);
		BossBands.groundRing(d, Layer.GLOW, c, r - 1.7, r - 0.1, 0.0, Math.PI * 2.0, BossBands.GOLD, 1.5 * fade);
		BossBands.groundRing(d, Layer.GLOW, c, r - 0.55, r + 0.2, 0.0, Math.PI * 2.0, 0xFFFFFF, 2.6 * fade);
		double second = r * 0.7; // a thinner echo a few ticks behind
		if (t > 3.0) {
			BossBands.groundRing(d, Layer.GLOW, c, second - 0.25, second + 0.1, 0.0, Math.PI * 2.0, BossBands.YELLOW, 1.2 * fade);
		}
	}

	private static void centreFlash(FxDraw d, Landing l, double t) {
		if (t > 8.0) {
			return;
		}
		double f = 1.0 - t / 8.0;
		double size = l.radius / 5.0;
		Vec3 at = l.centre.add(0.0, 0.3, 0.0);
		d.glow(at, 3.2 * size * (0.6 + 0.4 * f), BossBands.GOLD, 2.2 * f);
		BossBands.glint(d, at.add(0.0, 0.5, 0.0), 3.4 * size * (0.4 + 0.6 * f), 0.3 * size * f, 0.3, 0xFFFFFF, f);
		BossBands.glint(d, at.add(0.0, 0.5, 0.0), 2.2 * size * f, 0.2 * size * f, 0.3 + Math.PI / 4.0, BossBands.PALE, 0.9 * f);
	}

	private static void pillar(FxDraw d, Vec3 c, double t) {
		double f = 1.0 - t / 6.0;
		Vec3 top = c.add(0.0, 8.0, 0.0);
		BossBands.line(d, c, top, 0.9 * f + 0.2, 0.5 * f + 0.1, BossBands.GOLD, 0.7 * f);
		BossBands.line(d, c, top, 0.3 * f + 0.05, 0.15 * f + 0.03, 0xFFFFFF, f);
	}

	/** Embers thrown up from the break, on ballistic arcs. */
	private static void sparks(FxDraw d, Landing l, double t) {
		Random random = new Random(Double.doubleToLongBits(l.start));
		int n = l.family == LEAP ? 10 : 16;
		for (int i = 0; i < n; i++) {
			double yaw = random.nextDouble() * Math.PI * 2.0, speed = 0.18 + random.nextDouble() * 0.3, up = 0.3 + random.nextDouble() * 0.5;
			double life = 8.0 + random.nextDouble() * 4.0;
			if (t > life) {
				continue;
			}
			double out = speed * (0.4 + random.nextDouble() * 0.5) * l.radius / 3.0;
			Vec3 head = l.centre.add(Math.cos(yaw) * out * t, 0.2 + up * t - 0.035 * t * t, Math.sin(yaw) * out * t);
			Vec3 tail = l.centre.add(Math.cos(yaw) * out * (t - 1.5), 0.2 + up * (t - 1.5) - 0.035 * (t - 1.5) * (t - 1.5), Math.sin(yaw) * out * (t - 1.5));
			double f = 1.0 - t / life;
			BossBands.line(d, tail, head, 0.01, 0.06, i % 3 == 0 ? 0xFFFFFF : BossBands.ORANGE, f);
		}
	}

	/**
	 * Cracks of light in the floor: they run out from the middle for a few ticks, glow white-gold on a dark seam, then cool to a dull ember and
	 * close up.
	 */
	private static void cracks(FxDraw d, Landing l, double t) {
		double grow = BossBands.easeOut(t / CRACK_GROW);
		double reach = grow * (l.radius * 1.4);
		double fade = 1.0 - BossBands.clamp01((t - (CRACK_LIFE - 14.0)) / 14.0);
		double heat = 0.4 + 0.6 * (1.0 - BossBands.clamp01((t - 2.0) / 28.0));
		Vec3 base = l.centre.add(0.0, 0.03, 0.0);
		for (double[] s : l.cracks) {
			if (s[5] - Math.hypot(s[2] - s[0], s[3] - s[1]) > reach) {
				continue; // this segment has not been reached yet
			}
			Vec3 a = base.add(s[0], 0.0, s[1]), b = base.add(s[2], 0.0, s[3]);
			if (s[5] > reach) { // the front of the crack: cut the last segment short
				double keep = 1.0 - (s[5] - reach) / Math.hypot(s[2] - s[0], s[3] - s[1]);
				b = a.lerp(b, BossBands.clamp01(keep));
			}
			BossBands.bar(d, Layer.BODY, a, b, s[4] * 1.8, 0x140806, 0.85 * fade);
			BossBands.bar(d, Layer.BODY, a, b, s[4] * 1.2, BossBands.ORANGE, 0.95 * heat * fade);
			BossBands.bar(d, Layer.BODY, a, b, s[4] * 0.75, BossBands.YELLOW, 0.95 * heat * fade);
			BossBands.bar(d, Layer.BODY, a, b, s[4] * 0.3, 0xFFFFFF, 0.95 * heat * fade);
			BossBands.bar(d, Layer.GLOW, a, b, s[4] * 1.6, BossBands.ORANGE, 1.2 * heat * fade);
		}
	}

	/**
	 * The wing sweep itself: two crescents of light, one from each wing, race from behind the boss round to the front while they grow to the
	 * edge of the zone, white-hot on their outer edge, tapering to a thin tail.
	 */
	private static void wings(FxDraw d, Landing l, double t) {
		if (t > WING_LIFE) {
			return;
		}
		double sweep = BossBands.easeOut(t / 8.0);
		double radius = l.radius * (0.4 + 0.6 * BossBands.easeOut(t / 6.0));
		double env = 1.0 - BossBands.clamp01((t - 8.0) / (WING_LIFE - 8.0));
		double yaw = Math.toRadians(l.yaw);
		Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw)), side = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
		int[] colours = BossBands.palette(2);
		int points = 28;
		for (int wing = -1; wing <= 1; wing += 2) {
			Vec3[] edge = new Vec3[points + 1], heel = new Vec3[points + 1];
			double[] alpha = new double[points + 1];
			double head = Math.toRadians(150.0 - 145.0 * sweep) * wing;
			for (int j = 0; j <= points; j++) {
				double u = (double) j / points;
				double psi = head + wing * Math.toRadians(80.0) * u;
				Vec3 dir = forward.scale(Math.cos(psi)).add(side.scale(Math.sin(psi)));
				double width = 1.5 * Math.pow(1.0 - u, 0.9);
				double lift = 1.1 + 0.5 * Math.sin(Math.PI * u);
				edge[j] = l.centre.add(dir.scale(radius)).add(0.0, lift, 0.0);
				heel[j] = l.centre.add(dir.scale(Math.max(0.2, radius - width))).add(0.0, lift - 0.25 * (1.0 - u), 0.0);
				alpha[j] = Math.pow(1.0 - u, 1.2) * env;
			}
			BossBands.strip(d, edge, heel, alpha, colours);
		}
	}
}
