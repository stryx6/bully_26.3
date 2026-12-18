package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * What a bloom does to a body: petals spiral up round whoever is healed, vines climb up whoever is hurt. Every one of them runs inside
 * one shared effect, so a crowd in a zone cannot push the field out of the scene's limit.
 */
final class BloomEntity {
	private static final double PETAL_TICKS = 26.0;
	private static final double VINE_GROW_TICKS = 9.0;
	/** A body this close to the camera is the caster's own, seen from inside. */
	private static final double NEAR = 1.8;
	private static final int MAX = 48;
	/** The vine itself, darker than the light round it so it holds against the sky. */
	private static final int VINE = 0x2EA84F;
	private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);

	private record Fx(boolean vines, Vec3 pos, double height, double start, double life, int seed) {
	}

	private static final List<Fx> ACTIVE = new ArrayList<>();
	/** The shared effect that is running; an older one that the scene dropped is replaced. */
	private static Object runner;
	private static double lastDrawn = -1.0E9;
	private static int seeds;

	private BloomEntity() {
	}

	static void petals(Vec3 feet, double height) {
		add(new Fx(false, feet, Math.max(0.6, height), FxScene.now(), PETAL_TICKS, seeds++));
	}

	static void vines(Vec3 feet, double height, int ticks) {
		add(new Fx(true, feet, Math.max(0.6, height), FxScene.now(), Math.max(12, ticks), seeds++));
	}

	private static void add(Fx fx) {
		if (ACTIVE.size() >= MAX) {
			ACTIVE.removeFirst();
		}
		ACTIVE.add(fx);
		if (runner == null || FxScene.now() - lastDrawn > 3.0) {
			Object mine = new Object();
			runner = mine;
			FxScene.add(d -> drawAll(d, mine));
		}
	}

	private static boolean drawAll(FxDraw d, Object mine) {
		if (runner != mine) {
			return false;
		}
		lastDrawn = d.time;
		ACTIVE.removeIf(fx -> d.time - fx.start() > fx.life());
		if (ACTIVE.isEmpty()) {
			runner = null;
			return false;
		}
		for (Fx fx : ACTIVE) {
			if (fx.vines()) {
				drawVines(d, fx);
			} else {
				drawPetals(d, fx);
			}
		}
		return true;
	}

	private static void drawPetals(FxDraw d, Fx fx) {
		double t = d.time - fx.start();
		// the caster's own petals would swirl in front of the face in first person
		if (t < 0.0 || d.camera.distanceToSqr(fx.pos().add(0.0, fx.height() * 0.5, 0.0)) < NEAR * NEAR) {
			return;
		}
		// a soft ring runs out over the feet
		if (t < 10.0) {
			double run = BloomDraw.easeOut(t / 10.0);
			d.annulus(Layer.GLOW, Cell.HALO, fx.pos().add(0.0, 0.04, 0.0), EAST, NORTH, Math.max(0.0, 0.9 * run - 0.4), 0.9 * run + 0.05, 0.0, Math.PI * 2.0, 96, true, FxPalette.BLOOM_SPRING, 3.0 * (1.0 - t / 10.0));
		}
		// two soft rings of light climb the body, the second a few ticks behind the first
		for (int k = 0; k < 2; k++) {
			double climb = (t - 3.0 * k) / 14.0;
			if (climb > 0.0 && climb < 1.0) {
				Vec3 at = fx.pos().add(0.0, fx.height() * 1.05 * BloomDraw.easeOut(climb), 0.0);
				d.annulus(Layer.GLOW, Cell.HALO, at, EAST, NORTH, 0.38, 0.62, 0.0, Math.PI * 2.0, 64, true, k == 0 ? FxPalette.BLOOM_GOLD : FxPalette.BLOOM_SPRING, 2.4 * Math.sin(Math.PI * climb));
			}
		}
		for (int i = 0; i < 18; i++) {
			int seed = fx.seed() * 31 + i;
			double age = t - 8.0 * BloomDraw.rnd(seed, 1);
			double life = 18.0;
			if (age < 0.0 || age > life) {
				continue;
			}
			double u = age / life;
			double a = BloomDraw.rnd(seed, 2) * Math.PI * 2.0 + age * 0.16;
			double r = 0.45 + 0.25 * BloomDraw.rnd(seed, 3) - 0.15 * u;
			Vec3 p = fx.pos().add(Math.cos(a) * r, 0.1 + fx.height() * 1.1 * BloomDraw.easeOut(u), Math.sin(a) * r);
			int rgb = i % 4 == 0 ? FxPalette.BLOOM_GOLD : i % 4 == 1 ? FxPalette.BLOOM_SPRING : FxPalette.BLOOM_WHITE;
			BloomDraw.flutter(d, p, 0.15 + 0.07 * BloomDraw.rnd(seed, 4), age * 0.4 + seed, rgb, 3.2 * Math.sin(Math.PI * u));
			if (i % 6 == 0) {
				d.star(p, 0.14, age * 0.3, FxPalette.BLOOM_WHITE, 0.9 * Math.sin(Math.PI * u));
			}
		}
	}

	/** Two vines wind up the body, grow in nine ticks, put out a leaf and a bud at every turn, and wither away. */
	private static void drawVines(FxDraw d, Fx fx) {
		double t = d.time - fx.start();
		if (t < 0.0) {
			return;
		}
		double grown = BloomDraw.easeOut(t / VINE_GROW_TICKS);
		double fade = BloomDraw.clamp((fx.life() - t) / 5.0);
		int steps = 44;
		for (int strand = 0; strand < 2; strand++) {
			double phase = BloomDraw.rnd(fx.seed(), strand) * 6.28 + strand * Math.PI;
			for (int i = 0; i <= steps; i++) {
				double u = (double) i / steps;
				if (u > grown) {
					break;
				}
				// the vine is a chain of solid beads along a helix, thinner towards the top
				double a = phase + u * 7.0 + t * 0.05;
				Vec3 p = fx.pos().add(Math.cos(a) * 0.42, 0.05 + u * fx.height(), Math.sin(a) * 0.42);
				BloomDraw.bead(d, p, 0.045 * (1.0 - 0.4 * u) * fade, VINE);
				if (i % 3 == 0) {
					d.glow(p, 0.16, FxPalette.BLOOM_HALO, 0.35 * fade);
				}
				if (i > 0 && i % 8 == 0) {
					Vec3 out = new Vec3(Math.cos(a), 0.45, Math.sin(a)).normalize();
					BloomDraw.leaf(d, p, p.add(out.scale(0.3 * fade)), 0.09 * fade, FxPalette.BLOOM_LEAF);
					BloomDraw.bead(d, p.add(out.scale(0.06)), 0.06 * fade, FxPalette.BLOOM_GOLD);
					d.glow(p.add(out.scale(0.06)), 0.22, FxPalette.BLOOM_GOLD, 0.8 * fade);
				}
			}
		}
	}
}
