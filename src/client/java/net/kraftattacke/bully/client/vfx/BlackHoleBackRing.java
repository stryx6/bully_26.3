package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * Behind the caster's back while the black hole charges: a small void, a dark ball in a tilted spinning ring with two stars
 * circling it. It builds up with the charge and fades with the circle on the ground.
 */
public final class BlackHoleBackRing implements BackElement {
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	private static final int WHITE_HOT = 0xF6EEFF;
	private static final int MAGENTA = 0xD84CFF;
	private static final int PURPLE = 0x7326D9;

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		double grow = FxDraw.smooth(ticks / 10.0) * (1.0 - FxDraw.smooth(unwrite));
		double size = 0.6 * (0.8 + 0.2 * charge) * grow;
		if (size < 0.05) {
			return;
		}
		Vec3 centre = body.at(0.8, 2.75, 0.0);
		// the ring leans back from the body, tipped about the body's right side, and spins in its own plane
		Vec3 lean = UP.scale(Math.cos(0.9)).add(body.forward().scale(-Math.sin(0.9)));
		double spin = ticks * 0.12;
		Vec3 e1 = body.right().scale(Math.cos(spin)).add(lean.scale(Math.sin(spin)));
		Vec3 e2 = lean.scale(Math.cos(spin)).subtract(body.right().scale(Math.sin(spin)));

		d.sprite(Layer.SHADE, Cell.HALO, centre, size * 1.5, 0.0, 0xFFFFFF, 0.5 * strength);
		d.sprite(Layer.BODY, Cell.DISC_A, centre, size * 0.32, 0.0, 0x05020C, strength);
		d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, size * 0.42, size * 0.62, 0.0, Math.PI * 2.0, 1, true, WHITE_HOT, 1.6 * strength);
		d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, size * 0.55, size * 1.0, 0.0, Math.PI * 2.0, 1, true, MAGENTA, 1.0 * strength);
		d.annulus(Layer.GLOW, Cell.HALO, centre, e1, e2, size * 0.9, size * 1.3, 0.0, Math.PI * 2.0, 1, true, PURPLE, 0.7 * strength);
		for (int i = 0; i < 2; i++) {
			double angle = ticks * 0.08 * (i == 0 ? 1.0 : -1.3) + i * Math.PI;
			Vec3 at = centre.add(e1.scale(Math.cos(angle) * size * 1.5)).add(e2.scale(Math.sin(angle) * size * 0.9));
			d.star(at, size * 0.16, ticks * 0.1, 0xE8DCFF, 0.95 * strength);
		}
		d.glow(centre, size * 1.1, MAGENTA, 0.4 * strength);
	}
}
