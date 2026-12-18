package net.kraftattacke.bully.client.attack;

import java.util.HashSet;
import java.util.Set;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxDraw;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.client.vfx.FxPalette;
import net.kraftattacke.bully.client.vfx.FxScene;
import net.minecraft.world.phys.Vec3;

/** Nimbus Shockring: a gold ring runs out along the ground; feathers and dust stay behind when it is gone. */
final class RingFx {
	private static final int WHITE = FxPalette.LANCE_WHITE_HOT, PALE = FxPalette.LANCE_PALE, YELLOW = FxPalette.LANCE_YELLOW, GOLD = FxPalette.LANCE_GOLD, ORANGE = FxPalette.LANCE_ORANGE;
	private static final Vec3 EAST = new Vec3(1, 0, 0), NORTH = new Vec3(0, 0, -1);
	private static final Set<Integer> LEFT = new HashSet<>();

	private RingFx() {
	}

	static void paint(SeraphAttackRenderer.State s) {
		Vec3 centre = new Vec3(s.x, s.y + 0.08, s.z);
		double age = s.age, radius = s.radius, life = s.lifetime;
		FxScene.addThisFrame(d -> draw(d, centre, age, radius, life));
		if (s.age >= life - 1.0 && LEFT.size() < 64 && LEFT.add(s.entityId)) {
			FxScene.add(new Aftermath(centre, radius, FxScene.now()));
		}
	}

	private static boolean draw(FxDraw d, Vec3 c, double age, double radius, double life) {
		double f = Math.min(1.0, age / life), r = radius * f, fade = 1.0 - FxDraw.smooth((f - 0.75) / 0.25);
		double flash = 1.0 - FxDraw.smooth(age / 6.0);
		if (flash > 0.01) {
			d.glow(c.add(0, 0.5, 0), 3.0, YELLOW, 1.4 * flash);
			d.annulus(Layer.GLOW, Cell.HALO, c, EAST, NORTH, 0.0, 3.5 * (1.0 - flash) + 1.0, 0.0, Math.PI * 2.0, 24, true, WHITE, 1.2 * flash);
		}
		if (r < 0.4) {
			return true;
		}
		// the front: a solid gold band so it reads against the sky, light on top, a soft haze trailing behind it
		d.annulus(Layer.BODY, Cell.SOFT_A, c, EAST, NORTH, Math.max(0.0, r - 1.1), r + 0.35, 0.0, Math.PI * 2.0, 24, true, GOLD, 0.85 * fade);
		d.annulus(Layer.GLOW, Cell.RING, c.add(0, 0.02, 0), EAST, NORTH, Math.max(0.0, r - 0.6), r + 0.25, 0.0, Math.PI * 2.0, 24, true, WHITE, 1.8 * fade);
		d.annulus(Layer.GLOW, Cell.HALO, c.add(0, 0.01, 0), EAST, NORTH, Math.max(0.0, r - 3.2), r, 0.0, Math.PI * 2.0, 24, true, ORANGE, 0.55 * fade);
		int n = Math.max(24, (int) (r * 5.0));
		for (int i = 0; i < n; i++) { // sparks standing on the front, leaning outwards
			double a = i * Math.PI * 2.0 / n + age * 0.05, lift = 0.35 + 0.25 * Math.sin(age * 0.8 + i * 1.7);
			Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
			Vec3 foot = c.add(out.scale(r)), head = foot.add(out.scale(0.5)).add(0, lift + 0.4, 0);
			d.streak(foot, head, 0.07, i % 3 == 0 ? WHITE : PALE, 1.3 * fade);
		}
		return true;
	}

	/** Feathers floating down and dust drifting over the floor the ring crossed. */
	private record Aftermath(Vec3 c, double radius, double born) implements FxScene.Effect {
		private static final double LIFE = 50.0;

		@Override
		public boolean draw(FxDraw d) {
			double t = d.time - born;
			if (t < 0.0) {
				return true;
			}
			if (t > LIFE) {
				return false;
			}
			double fade = FxDraw.smooth(t / 3.0) * (1.0 - FxDraw.smooth((t - 25.0) / (LIFE - 25.0)));
			for (int i = 0; i < 44; i++) {
				double a = hash(i, 1) * Math.PI * 2.0, dist = 1.5 + hash(i, 2) * (radius - 2.0);
				Vec3 spot = c.add(Math.cos(a) * dist, 0, Math.sin(a) * dist);
				double rise = 0.3 + hash(i, 3) * 1.4;
				if (i % 2 == 0) { // feather: drifts down from a little above, tilted, turning slowly
					double y = Math.max(0.1, rise * 2.0 - t * 0.04 * (1.0 + hash(i, 4)));
					double turn = i + t * 0.12;
					Vec3 at = spot.add(Math.sin(t * 0.05 + i) * 0.4, y, Math.cos(t * 0.05 + i * 2.0) * 0.4);
					Vec3 along = new Vec3(Math.cos(turn) * 0.35, 0.12, Math.sin(turn) * 0.35);
					d.streak(at.subtract(along), at.add(along), 0.09, i % 4 == 0 ? WHITE : PALE, 1.4 * fade);
					d.sprite(Layer.BODY, Cell.SOFT_A, at, 0.07, 0.0, GOLD, 0.8 * fade);
				} else { // dust: low pale puffs
					d.sprite(Layer.GLOW, Cell.SMOKE_A, spot.add(0, 0.25 + 0.35 * (t / LIFE), 0), 0.5 + 0.5 * hash(i, 5), t * 0.02 + i, YELLOW, 0.25 * fade);
				}
			}
			return true;
		}

		private static double hash(int i, int slot) {
			double x = Math.sin(i * 12.9898 + slot * 78.233) * 43758.5453;
			return x - Math.floor(x);
		}
	}
}
