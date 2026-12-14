package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;

import net.kraftattacke.bully.entity.SeraphState;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import static net.kraftattacke.bully.client.vfx.BossUltimateFx.CRIMSON;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.EAST;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.GOLD;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.NORTH;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.ORANGE;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.PALE;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.UP;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.WHITE;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.flatRing;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.groundBelow;
import static net.kraftattacke.bully.client.vfx.BossUltimateFx.rnd;

/**
 * What the boss itself shows during its ultimates and the phase change: the circles on the ground under it and standing behind it, the
 * Nova charge and the transformation. Nothing is sent by the server; the client reads the boss's synced attack state and transition tick,
 * so the timing is the boss's own. Constants below mirror the boss (VaelithEntity NOVA_RISE and NOVA_RELEASE are private there).
 */
public final class BossStateFx {
	private static final int PHASE = -2;
	private static final double CLOSE_TICKS = 12.0;
	private static final int[] BLADE_LAUNCH = {51, 63, 75, 87};
	private static final double NOVA_RISE = 40.0, NOVA_RELEASE = 130.0;

	private static final RuneRing BLADES_GROUND = new RuneRing(UltimateSeal.BLADES);
	private static final RuneRing BLADES_BACK = new RuneRing(UltimateSeal.BLADES, 1.6);
	private static final RuneRing NOVA_GROUND = new RuneRing(UltimateSeal.NOVA);
	private static final RuneRing NOVA_BACK = new RuneRing(UltimateSeal.NOVA, 1.4);
	private static final RuneRing JUDGMENT_BACK = new RuneRing(UltimateSeal.JUDGMENT, 1.6);
	private static final RuneRing CLOCK_GROUND = new RuneRing(UltimateSeal.CLOCK);
	private static final RuneRing CLOCK_BACK = new RuneRing(UltimateSeal.CLOCK, 2.0);
	private static final RuneRing GOLD_GROUND = new RuneRing(UltimateSeal.PHASE_GOLD);
	private static final RuneRing CRIMSON_GROUND = new RuneRing(UltimateSeal.PHASE_CRIMSON);
	private static final RuneRing GOLD_BACK = new RuneRing(UltimateSeal.PHASE_GOLD, 1.4);
	private static final RuneRing CRIMSON_BACK = new RuneRing(UltimateSeal.PHASE_CRIMSON, 1.4);

	/** One attack of one boss as the client has seen it: which state and since when (game time). */
	private static final class Run {
		final int state;
		final double since;
		double endedAt;
		boolean fired;

		Run(int state, double since) {
			this.state = state;
			this.since = since;
		}
	}

	private static final Map<Integer, Run> RUNNING = new HashMap<>();
	private static final Map<Integer, Run> CLOSING = new HashMap<>();

	private BossStateFx() {
	}

	private static boolean isUltimate(int state) {
		return state == SeraphState.LIGHT_BLADES || state == SeraphState.NOVA || state == SeraphState.JUDGMENT || state == SeraphState.CLOCK;
	}

	/** Called once per frame before the effects are drawn. */
	public static void frame(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			RUNNING.clear();
			CLOSING.clear();
			return;
		}
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		for (VaelithEntity boss : mc.level.getEntitiesOfClass(VaelithEntity.class, mc.player.getBoundingBox().inflate(96.0))) {
			int id = boss.getId();
			if (boss.isDeadOrDying()) {
				RUNNING.remove(id);
				CLOSING.remove(id);
				continue;
			}
			Vec3 pos = boss.getPosition(partial);
			double yaw = Math.toRadians(boss.getYRot());
			Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
			Vec3 ground = groundBelow(pos).add(0.0, 0.04, 0.0);
			int transition = boss.transitionTick();
			if (transition > 0) {
				phaseChange(boss, id, transition, pos, ground, forward);
			} else {
				attack(boss.getAttackState(), id, pos, ground, forward);
			}
		}
	}

	private static void attack(int state, int id, Vec3 pos, Vec3 ground, Vec3 forward) {
		double now = FxScene.now();
		Run run = RUNNING.get(id);
		if (run == null || run.state != state) {
			if (run != null && isUltimate(run.state)) {
				run.endedAt = now;
				CLOSING.put(id, run);
			}
			run = new Run(state, now);
			RUNNING.put(id, run);
		}
		if (isUltimate(state)) {
			show(run, pos, ground, forward, 0.0);
		}
		Run closing = CLOSING.get(id);
		if (closing != null) {
			double closed = (now - closing.endedAt) / CLOSE_TICKS;
			if (closed >= 1.0 || closing.state == state) {
				CLOSING.remove(id);
			} else {
				show(closing, pos, ground, forward, closed);
			}
		}
	}

	private static void show(Run run, Vec3 pos, Vec3 ground, Vec3 forward, double closed) {
		FxScene.addThisFrame(d -> {
			double t = d.time - run.since;
			switch (run.state) {
				case SeraphState.LIGHT_BLADES -> blades(d, pos, ground, forward, t, closed);
				case SeraphState.NOVA -> nova(d, pos, ground, forward, t, closed);
				case SeraphState.JUDGMENT -> back(d, JUDGMENT_BACK, pos, forward, 3.6, 5.0, t, Math.max(closed, FxDraw.smooth((t - 105.0) / 16.0)), 0.9);
				case SeraphState.CLOCK -> clock(d, pos, ground, forward, t, closed);
				default -> {
				}
			}
			return true;
		});
	}

	/** A circle standing upright behind the boss, across its line of sight. */
	private static void back(FxDraw d, RuneRing ring, Vec3 pos, Vec3 forward, double height, double radius, double t, double unwrite, double strength) {
		Vec3 centre = pos.add(forward.scale(-1.5)).add(0.0, height, 0.0);
		Vec3 across = new Vec3(forward.z, 0.0, -forward.x);
		ring.draw(d, centre, across, UP, radius, t, unwrite, strength, false);
		d.glow(centre, radius * 0.7, ORANGE, 0.5 * (1.0 - unwrite));
	}

	// ------------------------------------------------------------------ blade storm

	private static void blades(FxDraw d, Vec3 pos, Vec3 ground, Vec3 forward, double t, double closed) {
		double unwrite = Math.max(closed, FxDraw.smooth((t - 100.0) / 16.0));
		BLADES_GROUND.draw(d, ground, EAST, NORTH, 3.4, t, unwrite, 0.9, true);
		back(d, BLADES_BACK, pos, forward, 3.4, 4.6, t, unwrite, 0.95);
		Vec3 centre = pos.add(forward.scale(-1.5)).add(0.0, 3.4, 0.0);
		for (int launch : BLADE_LAUNCH) { // the circle flares at every swing
			double since = t - (launch - 7.0);
			if (since > -2.0 && since < 9.0) {
				double flare = since < 0.0 ? (since + 2.0) / 2.0 : 1.0 - since / 9.0;
				d.glow(centre, 6.0, PALE, 1.5 * flare);
				d.star(centre, 3.0 * flare, t * 0.12, WHITE, flare);
			}
		}
	}

	// ------------------------------------------------------------------ nova

	/**
	 * Eight seconds of charge. A big sun circle lies under the boss and grows, a second stands behind it, light gathers into its chest, and
	 * from the first charge tick rings run out across the floor ahead of the wave: where they pass is where the wave comes, and it is the
	 * ground that is dangerous, so a jump clears it. The wave itself, and the burst at the release, are the Nova entity's.
	 */
	private static void nova(FxDraw d, Vec3 pos, Vec3 ground, Vec3 forward, double t, double closed) {
		double unwrite = Math.max(closed, FxDraw.smooth((t - (NOVA_RELEASE + 16.0)) / 16.0));
		double charge = Math.max(0.0, Math.min(1.0, (t - NOVA_RISE) / (NOVA_RELEASE - NOVA_RISE)));
		NOVA_GROUND.draw(d, ground, EAST, NORTH, 8.0 + 3.0 * charge, t, unwrite, 0.95, true);
		back(d, NOVA_BACK, pos, forward, 3.6, 6.5, t, unwrite, 0.95);
		Vec3 core = pos.add(0.0, 1.8, 0.0);
		if (t >= NOVA_RISE && t < NOVA_RELEASE) {
			d.glow(core, 0.8 + 3.2 * charge, GOLD, 0.8 + 2.0 * charge);
			d.star(core, 1.0 + 2.5 * charge, t * 0.06, WHITE, 0.6 + 0.4 * charge);
			for (int i = 0; i < 18; i++) { // motes of light fall into the chest
				double near = 1.0 - (charge * 2.5 + rnd(i, 1)) % 1.0;
				double a = rnd(i, 2) * Math.PI * 2.0, lift = (rnd(i, 3) - 0.3) * 0.9;
				Vec3 at = core.add(new Vec3(Math.cos(a), lift, Math.sin(a)).scale(10.0 * near));
				d.star(at, 0.18 + 0.2 * (1.0 - near), t * 0.1 + i, PALE, 0.4 + 0.5 * (1.0 - near));
			}
			double lap = ((t - NOVA_RISE) % 20.0) / 20.0;
			flatRing(d, ground, 3.0 + 28.0 * lap, ORANGE, 0.5 * (1.0 - lap));
			flatRing(d, ground.add(0, 0.01, 0), 3.0 + 28.0 * ((lap + 0.5) % 1.0), GOLD, 0.3 * (1.0 - (lap + 0.5) % 1.0));
		} else if (t >= NOVA_RELEASE && t < NOVA_RELEASE + 16.0) {
			double after = 1.0 - (t - NOVA_RELEASE) / 16.0;
			d.glow(core, 9.0 * after + 1.0, WHITE, 2.4 * after);
		}
	}

	// ------------------------------------------------------------------ golden clock

	/** The sword raise before the clock appears: its circle opens under the boss and behind it. */
	private static void clock(FxDraw d, Vec3 pos, Vec3 ground, Vec3 forward, double t, double closed) {
		double unwrite = Math.max(closed, FxDraw.smooth((t - 20.0) / 12.0));
		CLOCK_GROUND.draw(d, ground, EAST, NORTH, 5.0, t, unwrite, 0.9, true);
		back(d, CLOCK_BACK, pos, forward, 3.8, 3.4, t, unwrite, 0.9);
	}

	// ------------------------------------------------------------------ phase change

	private static double crimsonOf(int phase) {
		return phase <= 1 ? 0.0 : phase == 2 ? 0.45 : 0.9;
	}

	/**
	 * The fallen angel transformation. 0-20 the boss kneels and a circle opens under it; 20-50 columns of light rise round it; 50-100 light is
	 * pulled in as it rises; at 100 the shock: bloom, impact frames, two rings and a burst of feathers. The whole palette slides from gold
	 * towards crimson between 50 and 100, further into phase 3 than into phase 2.
	 */
	private static void phaseChange(VaelithEntity boss, int id, int transition, Vec3 pos, Vec3 ground, Vec3 forward) {
		Run run = RUNNING.get(id);
		if (run == null || run.state != PHASE) {
			run = new Run(PHASE, FxScene.now() - transition);
			RUNNING.put(id, run);
		}
		int before = Math.max(1, transition < VaelithEntity.TRANSITION_SWITCH ? boss.syncedPhase() : boss.syncedPhase() - 1);
		double from = crimsonOf(before), to = crimsonOf(before + 1);
		Run r = run;
		if (!r.fired && FxScene.now() - r.since >= VaelithEntity.TRANSITION_SHOCK) {
			r.fired = true;
			FxScene.add(new ImpactBurst(pos.add(0.0, 1.0, 0.0), ground.y - 0.04, 3.6, FxScene.now(), true, false));
		}
		FxScene.addThisFrame(d -> {
			drawPhase(d, pos, ground, forward, d.time - r.since, from, to);
			return true;
		});
	}

	private static void drawPhase(FxDraw d, Vec3 pos, Vec3 ground, Vec3 forward, double t, double from, double to) {
		double m = from + (to - from) * FxDraw.smooth((t - 50.0) / 50.0);
		double unwrite = FxDraw.smooth((t - 110.0) / 26.0);
		int tint = FxDraw.mix(GOLD, CRIMSON, m);
		GOLD_GROUND.draw(d, ground, EAST, NORTH, 8.0, t, unwrite, 0.95 * (1.0 - m), true);
		CRIMSON_GROUND.draw(d, ground, EAST, NORTH, 8.0, t, unwrite, 0.95 * m, true);
		if (t > 8.0) {
			back(d, GOLD_BACK, pos, forward, 4.2, 6.5, t - 8.0, unwrite, 0.95 * (1.0 - m));
			back(d, CRIMSON_BACK, pos, forward, 4.2, 6.5, t - 8.0, unwrite, 0.95 * m);
		}
		Vec3 core = pos.add(0.0, 1.8, 0.0);
		if (t >= 20.0 && t < 112.0) { // columns of light rise round the boss
			for (int i = 0; i < 10; i++) {
				double a = i * Math.PI / 5.0 + t * 0.01;
				Vec3 base = ground.add(Math.cos(a) * 4.2, 0.0, Math.sin(a) * 4.2);
				double grow = FxDraw.smooth((t - 20.0 - i * 1.5) / 30.0) * (1.0 - FxDraw.smooth((t - 100.0) / 12.0));
				int colour = i % 2 == 0 ? tint : FxDraw.mix(ORANGE, CRIMSON, m);
				d.streak(base, base.add(0.0, 15.0 * grow, 0.0), 0.28, colour, 0.65 * grow);
				d.glow(base.add(0.0, 0.4, 0.0), 1.4, colour, 0.6 * grow);
			}
		}
		if (t >= 50.0 && t < 100.0) { // light is pulled in as the boss rises
			double k = (t - 50.0) / 50.0;
			d.glow(core, 1.0 + 5.0 * k, tint, 0.8 + 2.0 * k);
			d.star(core, 1.5 + 3.0 * k, t * 0.07, WHITE, 0.5 + 0.5 * k);
			for (int i = 0; i < 16; i++) {
				double near = 1.0 - (k * 3.0 + rnd(i, 5)) % 1.0, a = rnd(i, 6) * Math.PI * 2.0;
				Vec3 at = core.add(new Vec3(Math.cos(a), (rnd(i, 7) - 0.4) * 0.9, Math.sin(a)).scale(9.0 * near));
				d.star(at, 0.2 + 0.2 * (1.0 - near), t * 0.1 + i, i % 3 == 0 ? FxDraw.mix(WHITE, tint, 0.5) : tint, 0.5 + 0.4 * (1.0 - near));
			}
		}
		if (t >= VaelithEntity.TRANSITION_SHOCK) {
			shock(d, core, ground, t - VaelithEntity.TRANSITION_SHOCK, m);
		}
	}

	/** The burst at the end of the transformation: a gold ring and a crimson one, a flash and about twenty feathers that fall in arcs. */
	private static void shock(FxDraw d, Vec3 core, Vec3 ground, double since, double m) {
		if (since < 0.0 || since > 30.0) {
			return;
		}
		double ring = Math.max(0.0, 1.0 - since / 18.0);
		flatRing(d, ground.add(0, 0.05, 0), 1.0 + since * 1.4, FxDraw.mix(GOLD, CRIMSON, m * 0.5), ring);
		flatRing(d, ground.add(0, 0.06, 0), 0.5 + since * 1.0, FxDraw.mix(CRIMSON, ORANGE, 0.3), 0.9 * ring);
		flatRing(d, ground.add(0, 0.07, 0), since * 1.6, WHITE, 0.7 * ring);
		double flash = Math.max(0.0, 1.0 - since / 12.0);
		d.glow(core, 12.0 * flash + 1.0, FxDraw.mix(GOLD, CRIMSON, m), 2.4 * flash);
		d.star(core, 7.0 * flash, since * 0.08, WHITE, flash);
		double life = 1.0 - since / 30.0;
		for (int i = 0; i < 20; i++) {
			double a = i * Math.PI / 10.0 + rnd(i, 8) * 0.3, speed = 0.5 + 0.7 * rnd(i, 9);
			Vec3 vel = new Vec3(Math.cos(a) * speed, 0.35 + 0.5 * rnd(i, 10), Math.sin(a) * speed);
			Vec3 at = core.add(vel.scale(since)).add(0.0, -0.025 * since * since, 0.0);
			Vec3 tail = at.subtract(vel.scale(1.6)).add(0.0, 0.05 * since, 0.0);
			d.streak(tail, at, 0.18, i % 3 == 0 ? FxDraw.mix(CRIMSON, ORANGE, 0.4) : i % 3 == 1 ? PALE : CRIMSON, 0.9 * life);
		}
	}
}
