package net.kraftattacke.bully.client.attack;

import com.mojang.blaze3d.vertex.PoseStack;
import net.kraftattacke.bully.client.vfx.BossSeals;
import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxDraw;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.client.vfx.FxPalette;
import net.kraftattacke.bully.client.vfx.FxPost;
import net.kraftattacke.bully.client.vfx.FxScene;
import net.kraftattacke.bully.client.vfx.RuneRing;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Holy Pillar: a gold seal on the ground that tightens for 1.2 s, then a pillar of light erupts from it and the ground keeps glowing for a moment. */
final class PillarFx {
	private static final int WHITE = FxPalette.LANCE_WHITE_HOT, PALE = FxPalette.LANCE_PALE, YELLOW = FxPalette.LANCE_YELLOW, GOLD = FxPalette.LANCE_GOLD, ORANGE = FxPalette.LANCE_ORANGE;
	private static final Vec3 EAST = new Vec3(1, 0, 0), NORTH = new Vec3(0, 0, -1);
	private static final RuneRing SEAL = new RuneRing(BossSeals.HALO);
	private static final double HEIGHT = 16.0, ERUPT = 7.0;

	private PillarFx() {
	}

	static void paint(SeraphAttackRenderer.State s, PoseStack pose, SubmitNodeCollector c, Vector3f cam) {
		Vec3 at = new Vec3(s.x, s.y + 0.05, s.z);
		double age = s.age, strike = 24 + 3 * s.b, radius = s.radius, end = s.lifetime;
		FxScene.addThisFrame(d -> draw(d, at, age, strike, radius, end));
	}

	private static boolean draw(FxDraw d, Vec3 at, double age, double strike, double radius, double end) {
		double t = age - strike;
		double fadeIn = FxDraw.smooth(age / 4.0), unwrite = FxDraw.smooth((age - (end - 8.0)) / 8.0);
		double warn = t < 0 ? 1.0 : 0.0;
		// the seal: marks the spot at once and closes in on it until the pillar comes
		double closing = 1.0 - 0.18 * FxDraw.smooth(age / strike);
		SEAL.draw(d, at, EAST, NORTH, (radius + 0.6) * closing, age, unwrite, fadeIn, true);
		if (warn > 0) {
			double beat = 0.6 + 0.4 * Math.sin(age * (0.4 + 0.5 * age / strike));
			double near = FxDraw.smooth((age - (strike - 10.0)) / 10.0);
			flat(d, Cell.RING, at.add(0, 0.01, 0), radius * closing, YELLOW, (0.5 + 1.1 * near) * beat * fadeIn);
			flat(d, Cell.HALO, at.add(0, 0.02, 0), radius * 0.9, ORANGE, 0.5 * near * fadeIn);
			d.ribbon(Layer.GLOW, Cell.CORE, at, at.add(0, 3.0 + 3.0 * near, 0), 0.05, 0.02, 5.0, 0.0, PALE, 0.7 * near * beat, PALE, 0.0);
			return true;
		}
		// the eruption: a column shooting up, widest in the first ticks, thinning out
		double up = FxDraw.smooth(t / 2.0), thin = 1.0 - FxDraw.smooth(t / ERUPT);
		double w = radius * 0.85 * (0.35 + 0.65 * thin) * up;
		Vec3 top = at.add(0, HEIGHT * up, 0);
		if (thin > 0.01) {
			d.ribbon(Layer.GLOW, Cell.CORE, at, top, w * 1.25, w * 0.9, 6.0, -age * 0.3, ORANGE, 0.45 * thin, ORANGE, 0.0);
			d.ribbon(Layer.GLOW, Cell.CORE, at, top, w, w * 0.7, 6.0, -age * 0.5, GOLD, 1.3 * thin, YELLOW, 0.2 * thin);
			d.ribbon(Layer.GLOW, Cell.CORE, at, top, w * 0.35, w * 0.25, 6.0, -age * 0.8, WHITE, 2.4 * thin, WHITE, 0.4 * thin);
			d.glow(at.add(0, 0.6, 0), radius * 1.3, YELLOW, 1.4 * thin);
			for (int i = 0; i < 10; i++) { // motes rising inside the column
				double f = ((age * 0.09 + i * 0.173) % 1.0), a = i * 2.4 + age * 0.2;
				d.star(at.add(Math.cos(a) * w * 0.6, f * 9.0, Math.sin(a) * w * 0.6), 0.25, a, i % 2 == 0 ? WHITE : PALE, 0.9 * thin);
			}
		}
		if (t < 5.0) {
			d.star(at.add(0, 0.5, 0), 2.6 * (1.0 - t / 5.0) + 0.3, t * 0.3, WHITE, 1.0 - t / 5.0);
			float[] screen = d.screen(at.add(0, 3.0, 0));
			if (screen != null) {
				float day = 1.0F - 0.5F * (float) d.daylight;
				FxPost.light((float) (0.9 * (1.0 - t / 5.0)) * day, (float) (0.5 * (1.0 - t / 5.0)) * day, screen[0], screen[1]);
			}
		}
		// the ground keeps glowing where the light stood
		double glow = FxDraw.smooth(t / 3.0) * (1.0 - FxDraw.smooth((t - 4.0) / (end - strike - 4.0)));
		flat(d, Cell.HALO, at.add(0, 0.01, 0), radius * 1.15, ORANGE, 1.1 * glow);
		flat(d, Cell.HALO, at.add(0, 0.02, 0), radius * 0.6, WHITE, 1.5 * glow);
		flat(d, Cell.RING, at.add(0, 0.03, 0), radius * (0.9 + 0.5 * FxDraw.smooth(t / 10.0)), YELLOW, 1.4 * glow);
		return true;
	}

	private static void flat(FxDraw d, Cell cell, Vec3 centre, double radius, int rgb, double alpha) {
		if (alpha <= 0.002) {
			return;
		}
		Vec3 a = EAST.scale(radius), b = NORTH.scale(radius);
		d.quad(Layer.GLOW, cell, centre.subtract(a).subtract(b), centre.add(a).subtract(b), centre.add(a).add(b), centre.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}
}
