package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The seals and payoffs of Vaelith's ultimates that hang on an attack entity: Judgment, the Golden Clock, Collapse, the light blades and
 * the Nova wave. The attack painters call in here every frame with the entity's age, so everything lines up with the server timing and
 * stops when the entity does. What belongs to the boss itself (the circle behind it, the Nova charge, the phase change) is BossStateFx.
 */
public final class BossUltimateFx {
	static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);
	static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	static final int WHITE = FxPalette.LANCE_WHITE_HOT;
	static final int PALE = FxPalette.LANCE_PALE;
	static final int GOLD = FxPalette.LANCE_GOLD;
	static final int ORANGE = FxPalette.LANCE_ORANGE;
	static final int CRIMSON = FxPalette.LANCE_RED;

	private static final RuneRing JUDGMENT_GROUND = new RuneRing(UltimateSeal.JUDGMENT);
	private static final RuneRing JUDGMENT_SKY = new RuneRing(UltimateSeal.JUDGMENT, 2.0);
	private static final RuneRing CLOCK_FACE = new RuneRing(UltimateSeal.CLOCK, 1.5);
	private static final RuneRing COLLAPSE_GROUND = new RuneRing(UltimateSeal.COLLAPSE);
	private static final RuneRing COLLAPSE_BACK = new RuneRing(UltimateSeal.COLLAPSE, 1.5);
	private static final RuneRing BLADE_GATE = new RuneRing(UltimateSeal.BLADES, 2.2);

	// Judgment entity timing (SeraphJudgmentEntity): sword falls 35..45, stands to 105, then dissolves
	private static final float J_FALL_START = 35, J_FALL = 45, J_FADE = 105, J_SLIDE_START = 18;
	private static final double J_SKY = 34.0, J_SWORD = 16.0, J_GUARD_SHARE = 0.9; // J_GUARD_SHARE: how far from the tip the guard sits, as a share of the sword

	/** Ages at which one-shot payoffs already fired, so a painter that runs every frame fires each once. */
	private static final Map<Long, Float> LAST_AGE = new HashMap<>();

	private BossUltimateFx() {
	}

	// ------------------------------------------------------------------ helpers

	/** True on the one frame in which the age passes `at` (also for an entity first seen a little late). */
	static boolean crossed(int event, double x, double z, float age, float at) {
		if (LAST_AGE.size() > 128) {
			LAST_AGE.clear();
		}
		Float before = LAST_AGE.put(Math.round(x) * 73856093L ^ Math.round(z) * 19349663L ^ event, age);
		float prev = before == null ? -1.0F : before;
		return prev < at && age >= at && age < at + 6.0F;
	}

	static double rnd(int i, int k) {
		double s = Math.sin(i * 12.9898 + k * 78.233) * 43758.5453;
		return s - Math.floor(s);
	}

	/** A flat ring of light on the ground (or in any horizontal plane) of the given radius. */
	static void flatRing(FxDraw d, Vec3 centre, double radius, int rgb, double alpha) {
		if (radius < 0.05 || alpha <= 0.002) {
			return;
		}
		Vec3 a = EAST.scale(radius), b = NORTH.scale(radius);
		d.quad(Layer.GLOW, Cell.RING, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}

	/** Horizontal unit vector at a right angle to the line to the camera: a circle spanned by this and UP faces the viewer. */
	static Vec3 facing(FxDraw d, Vec3 centre) {
		Vec3 toCamera = d.camera.subtract(centre);
		Vec3 side = new Vec3(toCamera.z, 0.0, -toCamera.x);
		return side.lengthSqr() < 1.0E-6 ? EAST : side.normalize();
	}

	/** Top of the first solid block under p (within 24 blocks), p itself when there is none. */
	static Vec3 groundBelow(Vec3 p) {
		Level level = Minecraft.getInstance().level;
		if (level == null) {
			return p;
		}
		BlockPos.MutableBlockPos at = BlockPos.containing(p).mutable();
		for (int i = 0; i < 24; i++, at.move(0, -1, 0)) {
			if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
				return new Vec3(p.x, at.getY() + 1.0, p.z);
			}
		}
		return p;
	}

	// ------------------------------------------------------------------ Judgment

	/**
	 * The sword of light. A circle of 11 blocks marks the danger zone on the ground; high above it another one opens, and from age 18 the
	 * sword slides out of it, hangs, and falls from age 35 to strike at age 45. The strike is a bloom, impact frames and a ring of light.
	 */
	public static void judgment(double x, double y, double z, float age, float radius, int lifetime, boolean fallen) {
		Vec3 ground = new Vec3(x, y + 0.04, z);
		FxScene.addThisFrame(d -> {
			drawJudgment(d, ground, age, radius, lifetime, fallen);
			return true;
		});
		if (crossed(1, x, z, age, J_FALL)) {
			FxScene.add(new ImpactBurst(new Vec3(x, y + 0.3, z), y, 2.8, FxScene.now(), true, false));
		}
	}

	private static void drawJudgment(FxDraw d, Vec3 ground, float age, float radius, int lifetime, boolean fallen) {
		double unwrite = FxDraw.smooth((age - J_FADE) / (lifetime - J_FADE - 2.0));
		double warn = FxDraw.smooth(age / 6.0) * (1.0 - FxDraw.smooth((age - J_FALL) / 4.0));
		JUDGMENT_GROUND.draw(d, ground, EAST, NORTH, radius, age, unwrite, 0.95, true);
		if (warn > 0.01) {
			// the danger zone pulses faster the closer the strike, and a ring closes on its middle
			double close = Math.min(1.0, age / J_FALL);
			double pulse = 0.6 + 0.4 * Math.sin(age * (0.4 + 0.8 * close));
			flatRing(d, ground.add(0, 0.01, 0), radius * 1.02, ORANGE, 0.55 * warn * pulse);
			flatRing(d, ground.add(0, 0.02, 0), radius * (1.0 - close) + 0.5, PALE, 0.9 * warn * close);
			Vec3 top = ground.add(0, J_SKY, 0);
			d.streak(ground, top, 1.0, GOLD, 0.25 * warn);
			d.streak(ground, top, 0.25, WHITE, 0.5 * warn);
		}
		Vec3 sky = ground.add(0, J_SKY, 0);
		JUDGMENT_SKY.draw(d, sky, EAST, NORTH, radius * 0.85, age, unwrite, 0.9, false);
		if (age < J_FALL + 6) {
			d.glow(sky, 7.0, GOLD, 0.5 + 0.5 * FxDraw.smooth(age / 20.0));
		}
		sword(d, ground, age, unwrite, fallen);
		strike(d, ground, age, radius);
	}

	/**
	 * The light sword emerges through the upper circle, so only the part below the circle is drawn. It slides out far enough for the whole
	 * crossguard to hang under the circle before it falls, so it reads as a sword and not as a spike.
	 */
	private static void sword(FxDraw d, Vec3 ground, float age, double unwrite, boolean fallen) {
		double k = FxDraw.smooth((age - J_SLIDE_START) / 6.0) * (1.0 - unwrite);
		if (k < 0.01) {
			return;
		}
		double hangTip = J_SKY - J_SWORD * J_GUARD_SHARE - 1.5;
		double tip;
		if (age < J_FALL_START) {
			tip = J_SKY - (J_SKY - hangTip) * FxDraw.smooth((age - J_SLIDE_START) / (J_FALL_START - J_SLIDE_START));
		} else {
			double f = Math.min(1.0, (age - J_FALL_START) / (J_FALL - J_FALL_START));
			tip = (hangTip + 2.0) * (1.0 - f * f) - 2.0;
		}
		Vec3 tipAt = ground.add(0, tip, 0), sky = ground.add(0, J_SKY, 0);
		LightBladeModel.draw(d, tipAt, new Vec3(0.0, -1.0, 0.0), J_SWORD, sky, k, fallen);
		d.glow(tipAt.add(0, 1.5, 0), 5.0, PALE, 1.1 * k);
		if (tip + J_SWORD <= J_SKY) { // the pommel has come through the circle
			d.star(ground.add(0, tip + J_SWORD, 0), 1.6, age * 0.05, PALE, 0.9 * k);
		}
	}

	/** After the strike: a flash, rings racing out over the danger zone and a column of light. */
	private static void strike(FxDraw d, Vec3 ground, float age, float radius) {
		double since = age - J_FALL;
		if (since < 0.0 || since > 16.0) {
			return;
		}
		double fade = 1.0 - since / 16.0;
		double r = 1.0 + 1.35 * since;
		flatRing(d, ground.add(0, 0.03, 0), Math.min(r, radius * 1.3), WHITE, fade);
		flatRing(d, ground.add(0, 0.04, 0), Math.min(r * 0.62, radius), GOLD, 0.8 * fade);
		d.streak(ground, ground.add(0, 32, 0), 1.6 * Math.max(0.0, 1.0 - since / 10.0), PALE, 0.9 * fade);
		d.glow(ground.add(0, 1.5, 0), 9.0 * (1.0 - since / 16.0), GOLD, 1.6 * fade);
		d.star(ground.add(0, 2.0, 0), 4.5 * fade, since * 0.1, WHITE, fade);
	}

	// ------------------------------------------------------------------ Golden Clock

	private static final double CLOCK_RUN = 240.0, CLOCK_RADIUS = 2.6, MARK_RADIUS = 0.852;
	private static final int CLOCK_HITS = 4;

	/**
	 * The clock is a clock-face seal with twelve rune hour marks and a hand that sweeps once round in the 12 seconds it runs. The marks the hand
	 * has passed stay lit, and in the last 60 ticks the hand turns crimson and pulses. When the clock is smashed it bursts; when it runs out the
	 * light folds back into it.
	 */
	public static void clock(double x, double y, double z, float age, int ticks, int hits, float end) {
		Vec3 centre = new Vec3(x, y + 1.0, z);
		float shown = ticks + (age - (float) Math.floor(age));
		FxScene.addThisFrame(d -> {
			drawClock(d, centre, age, shown, end);
			return true;
		});
		if (end >= 0.0F && crossed(3, x, z, end, 0.0F) && hits >= CLOCK_HITS) {
			FxScene.add(new ImpactBurst(centre, centre.y - 1.0, 2.2, FxScene.now(), false, false));
		}
	}

	private static void drawClock(FxDraw d, Vec3 centre, float age, float shown, float end) {
		double fade = end < 0.0F ? 1.0 : 1.0 - FxDraw.smooth(end / 10.0);
		Vec3 e1 = facing(d, centre);
		double theta = Math.PI * 2.0 * Math.min(1.0, shown / CLOCK_RUN);
		double late = FxDraw.smooth((shown - 180.0) / 60.0);
		double pulse = 1.0 + late * 0.4 * Math.sin(age * 0.9);
		CLOCK_FACE.draw(d, centre, e1, UP, CLOCK_RADIUS, age, end < 0.0F ? 0.0 : FxDraw.smooth(end / 10.0), 0.95 * pulse, false);
		int handColour = FxDraw.mix(WHITE, CRIMSON, late);
		for (int h = 0; h < 12; h++) {
			double at = h * Math.PI / 6.0;
			Vec3 mark = centre.add(e1.scale(Math.sin(at) * CLOCK_RADIUS * MARK_RADIUS)).add(UP.scale(Math.cos(at) * CLOCK_RADIUS * MARK_RADIUS));
			if (theta >= at) { // the hand has been here
				d.glow(mark, 0.9, FxDraw.mix(GOLD, CRIMSON, late), 0.7 * fade);
				d.star(mark, 0.3, 0.0, handColour, 0.9 * fade);
			}
		}
		Vec3 dir = e1.scale(Math.sin(theta)).add(UP.scale(Math.cos(theta)));
		Vec3 head = centre.add(dir.scale(CLOCK_RADIUS * 0.8)), tail = centre.subtract(dir.scale(CLOCK_RADIUS * 0.18));
		d.streak(tail, head, 0.4, FxDraw.mix(GOLD, CRIMSON, late), 0.9 * fade);
		d.streak(tail, head, 0.14, handColour, fade);
		d.streak(head, tail, 0.14, handColour, 0.8 * fade);
		d.glow(head, 0.8 + 0.4 * late, handColour, 0.8 * fade * pulse);
		d.glow(centre, 1.2, GOLD, 0.6 * fade);
		if (end >= 0.0F) {
			clockEnd(d, centre, end);
		}
	}

	/** A smashed clock throws a ring outward, one that ran out pulls it in. */
	private static void clockEnd(FxDraw d, Vec3 centre, float end) {
		double k = Math.min(1.0, end / 12.0);
		d.glow(centre, 6.0 * (1.0 - k), WHITE, 1.5 * (1.0 - k));
		Vec3 a = UP.scale(1.0);
		for (int i = 0; i < 12; i++) { // sparks fly out of the face
			double angle = i * Math.PI / 6.0 + rnd(i, 3);
			Vec3 out = facing(d, centre).scale(Math.sin(angle)).add(a.scale(Math.cos(angle))).scale(1.5 + end * 0.5 * (0.6 + rnd(i, 4)));
			d.star(centre.add(out), 0.4 * (1.0 - k), end * 0.2, PALE, 1.0 - k);
		}
	}

	// ------------------------------------------------------------------ Collapse

	private static final double HOLE_LIFT = 3.5;

	/**
	 * The pull zone is a circle of 16 blocks on the ground, and rings of light run inwards across it, faster as the end nears. Around the
	 * black hole a big vertical circle of arrows points at its middle.
	 */
	public static void collapse(double x, double y, double z, float age, int lifetime, float radius) {
		Vec3 hole = new Vec3(x, y + HOLE_LIFT, z);
		Vec3 ground = groundBelow(new Vec3(x, y, z)).add(0, 0.04, 0);
		FxScene.addThisFrame(d -> {
			drawCollapse(d, hole, ground, age, lifetime, radius);
			return true;
		});
	}

	private static void drawCollapse(FxDraw d, Vec3 hole, Vec3 ground, float age, int lifetime, float radius) {
		double k = Math.min(1.0, age / lifetime);
		double unwrite = FxDraw.smooth((age - (lifetime - 6.0)) / 8.0);
		COLLAPSE_GROUND.draw(d, ground, EAST, NORTH, radius, age, unwrite, 0.95, true);
		double speed = 1.0 / (40.0 - 22.0 * k); // rings come faster the closer the end
		for (int i = 0; i < 3; i++) {
			double phase = ((age * speed + i / 3.0) % 1.0);
			flatRing(d, ground.add(0, 0.01 * i, 0), radius * (1.0 - phase), phase > 0.7 ? WHITE : ORANGE, 0.7 * phase * (1.0 - unwrite));
		}
		Vec3 e1 = facing(d, hole);
		COLLAPSE_BACK.draw(d, hole, e1, UP, 5.0 * (0.85 + 0.15 * k), age, unwrite, 0.85, false);
		d.glow(hole, 3.0 + 3.0 * k, CRIMSON, 0.5 + 1.2 * k);
		d.star(hole, 2.0 + 2.5 * k, age * 0.05, ORANGE, 0.5 + 0.4 * k);
		if (age > lifetime - 12) { // the last 12 ticks the light pours in
			double last = (age - (lifetime - 12)) / 12.0;
			d.glow(hole, 7.0 * last, WHITE, 1.4 * last);
		}
	}

	/** The blast at the end of the collapse: the shockwave painter calls this with the wave's own age. */
	public static void collapseBlast(double x, double y, double z, float age, float radius, int lifetime) {
		Vec3 centre = new Vec3(x, y, z);
		Vec3 ground = groundBelow(centre);
		FxScene.addThisFrame(d -> {
			drawBlast(d, centre, ground.add(0, 0.05, 0), age, radius, lifetime);
			return true;
		});
		if (crossed(4, x, z, age, 0.0F)) {
			FxScene.add(new ImpactBurst(centre, ground.y, 3.4, FxScene.now(), true, false));
		}
	}

	private static void drawBlast(FxDraw d, Vec3 centre, Vec3 ground, float age, float radius, int lifetime) {
		double p = Math.min(1.0, age / Math.max(1, lifetime));
		double r = radius * (0.2 + 0.8 * (1.0 - (1.0 - p) * (1.0 - p)));
		double fade = 1.0 - FxDraw.smooth(p);
		flatRing(d, ground, r, CRIMSON, fade);
		flatRing(d, ground.add(0, 0.01, 0), r * 0.94, ORANGE, 0.9 * fade);
		flatRing(d, ground.add(0, 0.02, 0), r * 0.88, WHITE, 0.8 * fade);
		d.glow(centre, 8.0 * (1.0 - Math.min(1.0, p * 3.0)), WHITE, 1.8 * fade);
	}

	// ------------------------------------------------------------------ light blades

	private static final int BLADE_CHEVRONS = 8;

	/**
	 * A gate of light opens at the start of each lane, a circle of crossed swords standing across it. Chevrons run down the lane in the
	 * direction of flight, faster as the launch comes, and at the launch the gate flares. The blade and the lane itself are the old painter's.
	 */
	public static void lightBlade(double x, double y, double z, float age, float warn, float fly, float length, double dirX, double dirZ) {
		float f = Math.max(0.0F, Math.min(1.0F, (age - warn) / fly));
		Vec3 dir = new Vec3(dirX, 0.0, dirZ);
		Vec3 start = new Vec3(x - dirX * length * f, y, z - dirZ * length * f);
		FxScene.addThisFrame(d -> {
			drawGate(d, start, dir, age, warn, fly, length);
			return true;
		});
	}

	private static final double STORM_HEIGHT = 2.8; // the middle of the gate
	/** The volley: across the lane (right), up, ticks of delay at the launch, length. The first is the big sword. */
	private static final double[][] VOLLEY = {{0.0, 0.0, 0, 7.0}, {-1.5, 0.5, 1, 3.5}, {1.5, 0.5, 1, 3.5}, {-0.8, -0.7, 2, 3.0}, {0.8, -0.7, 2, 3.0}, {0.0, 1.1, 3, 3.0}};

	/**
	 * The swords of the blade storm: they lie flat in the gate, their points toward the flight direction, and are shot one after the other like
	 * spears. The entity is the big one, `travelled` is how far it has flown and `speed` blocks per tick; the others start a few ticks later.
	 */
	public static void stormBlade(double x, double y, double z, double dirX, double dirZ, float age, double travelled, double speed, double alpha, boolean fallen) {
		Vec3 dir = new Vec3(dirX, 0.0, dirZ);
		Vec3 right = new Vec3(dirZ, 0.0, -dirX);
		FxScene.addThisFrame(d -> {
			for (int i = 0; i < VOLLEY.length; i++) {
				double[] s = VOLLEY[i];
				double lag = s[2] * speed;
				double flown = Math.max(0.0, travelled - lag);
				Vec3 middle = new Vec3(x, y + STORM_HEIGHT + 0.12 * Math.sin(age * 0.4 + i), z).subtract(dir.scale(Math.min(travelled, lag))).add(right.scale(s[0])).add(0, s[1], 0);
				Vec3 tail = middle.subtract(dir.scale(s[3] * 0.5));
				LightBladeModel.draw(d, middle.add(dir.scale(s[3] * 0.5)), dir, s[3], null, alpha, fallen);
				// a thin streak of light behind each
				d.streak(tail.subtract(dir.scale(Math.min(10.0, flown))), tail, i == 0 ? 0.3 : 0.2, fallen ? PALE : GOLD, (i == 0 ? 0.45 : 0.35) * alpha);
			}
			return true;
		});
	}

	private static void drawGate(FxDraw d, Vec3 start, Vec3 dir, float age, float warn, float fly, float length) {
		double open = FxDraw.smooth(age / 6.0);
		double unwrite = FxDraw.smooth((age - warn - 4.0) / 10.0);
		Vec3 side = new Vec3(dir.z, 0.0, -dir.x);
		Vec3 gate = start.add(0, 2.8, 0);
		BLADE_GATE.draw(d, gate, side, UP, 3.9, age, unwrite, 0.95 * open, false);
		double launch = age - warn;
		if (launch > -2.0 && launch < 8.0) {
			double flare = launch < 0.0 ? (launch + 2.0) / 2.0 : 1.0 - launch / 8.0;
			d.glow(gate, 6.0, PALE, 1.8 * flare);
			d.star(gate, 3.2 * flare, age * 0.1, WHITE, flare);
		}
		double lane = open * (1.0 - FxDraw.smooth((age - warn - fly * 0.5) / (fly * 0.5 + 1.0)));
		if (lane < 0.02) {
			return;
		}
		double rate = 0.025 + 0.05 * Math.min(1.0, age / warn);
		for (int i = 0; i < BLADE_CHEVRONS; i++) {
			double u = (age * rate + i / (double) BLADE_CHEVRONS) % 1.0;
			Vec3 at = start.add(dir.scale(u * length)).add(0, 0.12, 0);
			double shine = Math.sin(Math.PI * u);
			d.streak(at.subtract(dir.scale(1.6)), at.add(dir.scale(1.6)), 0.3, ORANGE, 0.7 * lane * shine);
			d.streak(at.subtract(dir.scale(1.0)), at.add(dir.scale(1.0)), 0.1, WHITE, 0.8 * lane * shine);
		}
	}

	// ------------------------------------------------------------------ Nova

	private static final double NOVA_SPEED = 1.5, NOVA_RANGE = 70.0;

	/**
	 * The wave itself is the old painter's. This adds a bright front at the hit band, rays that run ahead along the ground, and at its birth the
	 * bloom, impact frames and a flash: the same moment the server spawns the hit.
	 */
	public static void nova(double x, double y, double z, float age) {
		Vec3 ground = new Vec3(x, y + 0.08, z);
		FxScene.addThisFrame(d -> {
			drawNova(d, ground, age);
			return true;
		});
		if (crossed(5, x, z, age, 0.0F)) {
			FxScene.add(new ImpactBurst(new Vec3(x, y + 0.3, z), y, 4.0, FxScene.now(), true, false));
		}
	}

	private static void drawNova(FxDraw d, Vec3 ground, float age) {
		double r = Math.min(NOVA_RANGE, age * NOVA_SPEED);
		double fade = FxDraw.smooth((NOVA_RANGE - r) / 20.0) * FxDraw.smooth(age / 2.0);
		if (fade < 0.01 || r < 0.5) {
			return;
		}
		flatRing(d, ground, r, WHITE, 0.9 * fade);
		flatRing(d, ground.add(0, 0.01, 0), r - 1.5, GOLD, 0.7 * fade);
		flatRing(d, ground.add(0, 0.02, 0), r - 3.0, ORANGE, 0.5 * fade);
		for (int i = 0; i < 16; i++) { // rays of light run ahead of the front
			double a = i * Math.PI / 8.0 + rnd(i, 1) * 0.15;
			Vec3 dir = new Vec3(Math.cos(a), 0.0, Math.sin(a));
			double lead = 4.0 + 6.0 * rnd(i, 2);
			d.streak(ground.add(dir.scale(r - 2.0)), ground.add(dir.scale(r + lead)), 0.3, PALE, 0.55 * fade);
		}
		if (age < 14.0) {
			double flash = 1.0 - age / 14.0;
			d.glow(ground.add(0, 2.0, 0), 14.0 * flash + 2.0, WHITE, 2.2 * flash);
			d.star(ground.add(0, 3.0, 0), 9.0 * flash, age * 0.08, WHITE, flash);
		}
	}
}
