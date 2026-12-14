package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.kraftattacke.bully.client.SeraphCinematicsClient;
import net.kraftattacke.bully.entity.SeraphCinematics;
import net.kraftattacke.bully.entity.SeraphState;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bully.network.SeraphCinematicPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/**
 * The Fallen Seraph's weapon in motion, on the shared effect layer: the arc behind the scythe (a white-hot edge, a gold body, an ember tail that
 * fades fast), the crescent of a strike, the short impact frame of a hit, and the light streak with its afterimages of a dash or a leap.
 * <p>
 * The arc and the strikes are fed by SeraphMeleeFx, which times them on the playing clip; hits come from the server at the hit frame, so the
 * flash lands with the damage. Marks, landings and the wing sweep are BossLandingFx.
 */
public final class BossMeleeFx {
	private static final double TRAIL_LIFE = 8.0, STRIKE_LIFE = 7.0, HIT_LIFE = 10.0, DASH_LIFE = 12.0;
	/** Blocks a tick the boss has to move to leave a streak. */
	private static final double DASH_SPEED = 0.55;
	private static final int MAX_TRAIL = 40;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private record Point(Vec3 tip, Vec3 heel, double time) {
	}

	private record Strike(Vec3 centre, Vec3 radial, Vec3 swing, double radius, double time) {
	}

	private record Hit(Vec3 at, Vec3 swing, double start, long seed) {
	}

	private record Sample(Vec3 pos, Vec3 side, double time) {
	}

	private static final class Boss {
		final List<Point> trail = new ArrayList<>();
		final List<Strike> strikes = new ArrayList<>();
		final List<Hit> hits = new ArrayList<>();
		final List<Sample> dash = new ArrayList<>();
		Vec3 lastTip, prevTip;
		double tipTime;

		boolean idle() {
			return trail.isEmpty() && strikes.isEmpty() && hits.isEmpty() && dash.isEmpty() && FxScene.now() - tipTime > 20.0;
		}
	}

	private static final Map<Integer, Boss> BOSSES = new HashMap<>();
	/** Where each boss stood on the last tick, to see how fast it moves. */
	private static final Map<Integer, Vec3> LAST_POS = new HashMap<>();
	private static boolean drawing;

	private BossMeleeFx() {
	}

	// ------------------------------------------------------------------ feeds

	/** Every frame the scythe is out and a melee clip plays: where the blade is now. */
	public static void tip(int boss, Vec3 tip) {
		Boss b = BOSSES.computeIfAbsent(boss, k -> new Boss());
		if (b.lastTip == null || b.lastTip.distanceToSqr(tip) > 1.0E-4) {
			b.prevTip = b.lastTip;
			b.lastTip = tip;
		}
		b.tipTime = FxScene.now();
	}

	/** One point of the arc behind the blade, from the cutting edge (tip) to the back of the blade (heel). */
	public static void trail(int boss, Vec3 tip, Vec3 heel) {
		Boss b = BOSSES.computeIfAbsent(boss, k -> new Boss());
		if (b.trail.size() >= MAX_TRAIL) {
			b.trail.remove(0);
		}
		b.trail.add(new Point(tip, heel, FxScene.now()));
		ensureDrawing();
	}

	/** The crescent of a strike: an arc round the chest through the tip, in the plane of the swing. */
	public static void strike(int boss, Vec3 chest, Vec3 radial, Vec3 swing, double radius) {
		Boss b = BOSSES.computeIfAbsent(boss, k -> new Boss());
		b.strikes.add(new Strike(chest, radial, swing, radius, FxScene.now()));
		ensureDrawing();
	}

	/** Client tick: leaves a sample behind a boss that is dashing, leaping, lunging or diving, and drops old ones. */
	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			BOSSES.clear();
			LAST_POS.clear();
			return;
		}
		double now = FxScene.now();
		for (VaelithEntity e : mc.level.getEntitiesOfClass(VaelithEntity.class, mc.player.getBoundingBox().inflate(96.0))) {
			BossLandingFx.warm();
			Vec3 pos = e.position(), before = LAST_POS.put(e.getId(), pos);
			if (before == null || e.isDeadOrDying() || !dashing(e.getAttackState())) {
				continue;
			}
			Vec3 step = pos.subtract(before);
			if (step.length() > DASH_SPEED) {
				Vec3 flat = new Vec3(step.x, 0.0, step.z);
				Vec3 side = flat.lengthSqr() < 1.0E-6 ? UP.cross(new Vec3(1.0, 0.0, 0.0)) : flat.normalize().cross(UP);
				BOSSES.computeIfAbsent(e.getId(), k -> new Boss()).dash.add(new Sample(pos, side, now));
				ensureDrawing();
			}
		}
		for (Boss b : BOSSES.values()) {
			b.dash.removeIf(s -> now - s.time() > DASH_LIFE);
		}
		BOSSES.values().removeIf(Boss::idle);
	}

	private static boolean dashing(int state) {
		return switch (state) {
			case SeraphState.DASH, SeraphState.DASH_SWEEP, SeraphState.LEAP, SeraphState.LEAP_COMBO, SeraphState.LEAP_DIVE, SeraphState.DIVE,
					SeraphState.COMBO_A, SeraphState.COMBO_B, SeraphState.COMBO_C, SeraphState.COMBO_D -> true;
			default -> false;
		};
	}

	/** A message of the server: a hit of the combo, or one of the ground messages (BossLandingFx). */
	public static void receive(SeraphCinematicPayload p) {
		Vec3 pos = new Vec3(p.x(), p.y(), p.z());
		int type = (int) p.a();
		if (type != SeraphCinematics.COMBO_HIT && type != SeraphCinematics.COMBO_FINISH) {
			BossLandingFx.receive(type, p.entityId(), pos, p.strength(), p.ticks(), p.b());
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		double distance = mc.player == null ? 0.0 : Math.sqrt(mc.player.distanceToSqr(pos));
		SeraphCinematicsClient.kick(p.strength() * (float) Math.max(0.0, 1.0 - distance / 32.0));
		Boss b = BOSSES.computeIfAbsent(p.entityId(), k -> new Boss());
		double now = FxScene.now();
		// the flash sits on the blade when we know where it is, otherwise where the server put the hit
		Vec3 at = b.lastTip != null && now - b.tipTime < 3.0 && b.lastTip.distanceToSqr(pos) < 25.0 ? b.lastTip : pos;
		Vec3 swing = b.prevTip != null && b.lastTip != null && b.lastTip.distanceToSqr(b.prevTip) > 1.0E-4 ? b.lastTip.subtract(b.prevTip).normalize()
				: new Vec3(-Math.cos(Math.toRadians(p.b())), 0.0, -Math.sin(Math.toRadians(p.b())));
		b.hits.add(new Hit(at, swing, now, (long) (now * 1000.0) ^ p.entityId()));
		if (type == SeraphCinematics.COMBO_FINISH) {
			BossLandingFx.receive(SeraphCinematics.LEAP_LAND, p.entityId(), pos, 4.5F, 0, p.b());
		}
		ensureDrawing();
	}

	private static void ensureDrawing() {
		if (!drawing) {
			drawing = true;
			FxScene.add(BossMeleeFx::draw);
		}
	}

	private static int phase(int boss) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getEntity(boss) instanceof VaelithEntity e ? Math.max(1, Math.min(3, e.syncedPhase())) : 1;
	}

	// ------------------------------------------------------------------ drawing

	private static boolean draw(FxDraw d) {
		for (Iterator<Map.Entry<Integer, Boss>> it = BOSSES.entrySet().iterator(); it.hasNext();) {
			Map.Entry<Integer, Boss> entry = it.next();
			Boss b = entry.getValue();
			b.trail.removeIf(p -> d.time - p.time() > TRAIL_LIFE);
			b.strikes.removeIf(s -> d.time - s.time() > STRIKE_LIFE);
			b.hits.removeIf(h -> d.time - h.start() > HIT_LIFE);
			int[] colours = BossBands.palette(phase(entry.getKey()));
			trail(d, b, colours);
			for (Strike s : b.strikes) {
				crescent(d, s, colours);
			}
			for (Hit h : b.hits) {
				hit(d, h);
			}
			dash(d, b);
		}
		drawing = BOSSES.values().stream().anyMatch(b -> !b.idle());
		return drawing;
	}

	private static double fade(double age, double life) {
		double f = BossBands.clamp01(1.0 - age / life);
		return f * f;
	}

	/** The arc behind the blade: every point fades on its own, the oldest are thin, and a glint rides the tip. */
	private static void trail(FxDraw d, Boss b, int[] colours) {
		int n = b.trail.size();
		if (n < 2) {
			return;
		}
		Vec3[] edge = new Vec3[n], heel = new Vec3[n];
		double[] alpha = new double[n];
		for (int i = 0; i < n; i++) {
			Point p = b.trail.get(i);
			double u = (double) i / (n - 1);
			edge[i] = p.tip();
			heel[i] = p.tip().lerp(p.heel(), 1.6 * (0.3 + 0.7 * u));
			alpha[i] = fade(d.time - p.time(), TRAIL_LIFE);
		}
		BossBands.strip(d, edge, heel, alpha, colours);
		Point last = b.trail.get(n - 1);
		double f = alpha[n - 1];
		d.star(last.tip(), 0.5 + 0.3 * f, d.time * 0.4, 0xFFFFFF, 0.9 * f);
		d.glow(last.tip(), 0.8, BossBands.GOLD, 0.5 * f);
	}

	/** A sharp crescent round the chest, long behind the tip and short ahead of it, thin enough to read as an edge. */
	private static void crescent(FxDraw d, Strike s, int[] colours) {
		double age = d.time - s.time(), t = age / STRIKE_LIFE;
		if (t >= 1.0) {
			return;
		}
		int segments = 18;
		double radius = s.radius() * (1.0 + 0.3 * BossBands.easeOut(t)) + 0.3, width = 0.9 * (1.0 + 0.4 * t);
		Vec3[] edge = new Vec3[segments + 1], heel = new Vec3[segments + 1];
		double[] alpha = new double[segments + 1];
		for (int i = 0; i <= segments; i++) {
			double f = (double) i / segments, a = -1.4 + 2.0 * f;
			double w = width * Math.sin(Math.PI * f); // pointed at both ends
			Vec3 dir = s.radial().scale(Math.cos(a)).add(s.swing().scale(Math.sin(a)));
			edge[i] = s.centre().add(dir.scale(radius));
			heel[i] = s.centre().add(dir.scale(radius - w));
			alpha[i] = fade(age, STRIKE_LIFE) * (0.25 + 0.75 * f); // the front of the crescent is the brightest
		}
		BossBands.strip(d, edge, heel, alpha, colours);
	}

	/** The impact frame: a white cross of light on the blade, two cut lines, a few embers, and the screen kick. */
	private static void hit(FxDraw d, Hit h) {
		double t = d.time - h.start();
		if (t < 0.0) {
			return;
		}
		BossBands.screenHit(d, h.at(), t, true);
		double f = BossBands.clamp01(1.0 - t / 8.0);
		if (f > 0.0) {
			d.glow(h.at(), 2.4, BossBands.GOLD, 1.8 * f);
			BossBands.glint(d, h.at(), 2.0 * (0.4 + 0.6 * f), 0.22 * f, 0.3, 0xFFFFFF, f);
			BossBands.glint(d, h.at(), 1.3 * f, 0.16 * f, 0.3 + Math.PI / 4.0, BossBands.PALE, 0.9 * f);
			Vec3 across = h.swing().cross(UP);
			across = across.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : across.normalize();
			Vec3 mid = h.at().add(h.swing().scale(0.5 * (1.0 - f)));
			BossBands.line(d, mid.subtract(h.swing().scale(2.4)), mid.add(h.swing().scale(1.5)), 0.01, 0.05 + 0.16 * f, BossBands.GOLD, f);
			BossBands.line(d, mid.subtract(h.swing().scale(2.2)), mid.add(h.swing().scale(1.3)), 0.01, 0.03 + 0.07 * f, 0xFFFFFF, f);
			BossBands.line(d, h.at().subtract(across.scale(0.9)), h.at().add(across.scale(0.9)), 0.02, 0.02, BossBands.PALE, f);
		}
		if (t < 10.0) {
			Random random = new Random(h.seed());
			for (int i = 0; i < 9; i++) {
				double yaw = random.nextDouble() * Math.PI * 2.0, speed = 0.15 + random.nextDouble() * 0.3, lift = 0.1 + random.nextDouble() * 0.35;
				double life = 6.0 + random.nextDouble() * 4.0;
				if (t > life) {
					continue;
				}
				Vec3 vel = new Vec3(Math.cos(yaw) * speed, lift, Math.sin(yaw) * speed);
				Vec3 head = h.at().add(vel.scale(t)).add(0.0, -0.03 * t * t, 0.0);
				Vec3 tail = h.at().add(vel.scale(Math.max(0.0, t - 1.5))).add(0.0, -0.03 * Math.max(0.0, t - 1.5) * Math.max(0.0, t - 1.5), 0.0);
				BossBands.line(d, tail, head, 0.01, 0.05, i % 3 == 0 ? 0xFFFFFF : BossBands.ORANGE, 1.0 - t / life);
			}
		}
	}

	/**
	 * Dash, leap, lunge and dive: one long streak through the chest of the boss, white-hot inside gold inside ember, and behind it the
	 * afterimages, a standing bar of light with its wings, one every other tick, each fainter than the one before.
	 */
	private static void dash(FxDraw d, Boss b) {
		int n = b.dash.size();
		if (n == 0) {
			return;
		}
		Sample first = b.dash.get(0), last = b.dash.get(n - 1);
		double f = fade(d.time - last.time(), DASH_LIFE);
		Vec3 chest = new Vec3(0.0, 1.2, 0.0);
		if (n > 1 && f > 0.0) {
			Vec3 tail = first.pos().add(chest), head = last.pos().add(chest);
			BossBands.line(d, tail, head, 0.02, 0.4, BossBands.ORANGE, 0.6 * f);
			BossBands.line(d, tail, head, 0.02, 0.22, BossBands.GOLD, 0.9 * f);
			BossBands.line(d, tail, head, 0.01, 0.08, 0xFFFFFF, f);
		}
		for (int i = 0; i < n; i += 2) {
			Sample s = b.dash.get(i);
			double k = fade(d.time - s.time(), DASH_LIFE);
			if (k < 0.02) {
				continue;
			}
			Vec3 feet = s.pos().add(0.0, 0.1, 0.0);
			Vec3 shoulder = s.pos().add(0.0, 1.9, 0.0);
			// a lens of light, widest at the chest
			Vec3 waist = s.pos().add(0.0, 1.3, 0.0);
			BossBands.line(d, feet, waist, 0.02, 0.2, BossBands.GOLD, 0.45 * k);
			BossBands.line(d, s.pos().add(0.0, 2.9, 0.0), waist, 0.02, 0.2, BossBands.GOLD, 0.45 * k);
			BossBands.line(d, feet.add(0.0, 0.2, 0.0), s.pos().add(0.0, 2.7, 0.0), 0.02, 0.02, 0xFFFFFF, 0.8 * k);
			for (int wing = -1; wing <= 1; wing += 2) {
				Vec3 tipOfWing = shoulder.add(s.side().scale(1.7 * wing)).add(0.0, 0.8, 0.0);
				BossBands.line(d, shoulder, tipOfWing, 0.08, 0.02, BossBands.PALE, 0.8 * k);
			}
		}
	}
}
