package net.kraftattacke.bully.client.vfx;

import java.util.function.Supplier;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The lance: a painted spear (see FxAtlas.paintSpear) as a long billboard that turns about its own flight axis to face the camera.
 * It flies from the wand to the target in 8 to 10 ticks, a pointed leaf-shaped head with a white-hot core, a narrower shaft, a flame
 * tail behind. The picture is drawn on the body (alpha) layer at high opacity so it reads by day; the same shape as light goes on
 * top, with a glow at the tip and fine embers winding round the shaft. The full-charge lance is bigger and golder.
 */
public final class LanceBeam implements FxScene.Effect {
	/** Blocks from the end of the flame tail to the point of the head; the sprite is 4:1. */
	private static final double LENGTH = 4.4;
	private static final double HALF_WIDTH = 0.55;

	private final Supplier<Vec3> origin;
	private final Vec3 end;
	private final double startedAt;
	private final boolean decisive;
	private final double flight;

	public LanceBeam(Supplier<Vec3> origin, Vec3 end, double startedAt, double flight, boolean decisive) {
		this.origin = origin;
		this.end = end;
		this.startedAt = startedAt;
		this.flight = flight;
		this.decisive = decisive;
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > flight + 5.0) {
			return false;
		}
		Vec3 from = origin.get();
		Vec3 axis = end.subtract(from);
		double length = axis.length();
		if (length < 0.3) {
			return false;
		}
		Vec3 dir = axis.scale(1.0 / length);

		// the tip runs out and stops at the target; the picture then fades in a few ticks
		double travel = length * Math.pow(Math.min(1.0, t / flight), 0.9);
		double fade = 1.0 - FxDraw.smooth((t - flight - 0.5) / 3.5);
		double scale = decisive ? 1.3 : 1.0;
		Vec3 tip = from.add(dir.scale(travel));

		float[] light = d.screen(tip);
		if (light != null) {
			FxPost.light((float) (fade * (1.0 - 0.5 * d.daylight)), 0.0F, light[0], light[1]);
		}
		if (t < 5.0) {
			double m = 1.0 - t / 5.0;
			d.glow(from, 1.1 * scale, FxPalette.EMBER, 0.9 * m);
			d.star(from, 0.9 * scale * m + 0.2, t * 0.3, FxPalette.WHITE, m * 0.8);
		}
		if (fade <= 0.0) {
			return true;
		}

		// the spear emerges from the wand: at the start only the front part of the picture is there
		double full = LENGTH * scale;
		double shown = Math.min(full, travel);
		float u0 = (float) (1.0 - shown / full);
		Vec3 tail = from.add(dir.scale(travel - shown));
		Vec3 side = d.sideOf(dir, tail.add(tip).scale(0.5), HALF_WIDTH * scale);
		int tint = decisive ? 0xFFF0C8 : 0xFFFFFF;
		d.quad(Layer.BODY, Cell.SPEAR, tail.subtract(side), tip.subtract(side), tip.add(side), tail.add(side), u0, 1.0F, 0.0F, 1.0F, tint, fade);
		// the same shape as light on top, never instead of the colour
		d.quad(Layer.GLOW, Cell.SPEAR_LIGHT, tail.subtract(side), tip.subtract(side), tip.add(side), tail.add(side), u0, 1.0F, 0.0F, 1.0F,
				decisive ? FxPalette.GOLD : FxPalette.EMBER_SOFT, 1.1 * fade);
		d.star(tip, 0.7 * scale, t * 0.12, FxPalette.WHITE, fade * 0.8);
		d.glow(tip, 0.9 * scale, decisive ? FxPalette.GOLD : FxPalette.EMBER, 1.0 * fade);
		embers(d, dir, tail, tip, t, scale * fade);
		return true;
	}

	/** Fine embers winding round the shaft. */
	private void embers(FxDraw d, Vec3 dir, Vec3 tail, Vec3 tip, double t, double f) {
		Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
		if (side.lengthSqr() < 1.0E-4) {
			side = new Vec3(1.0, 0.0, 0.0);
		}
		side = side.normalize();
		Vec3 up = dir.cross(side).normalize();
		double span = tip.subtract(tail).length();
		int points = 18;
		for (int strand = 0; strand < 2; strand++) {
			for (int i = 0; i < points; i++) {
				double s = (i + 0.5) / points;
				double angle = strand * Math.PI + s * span * 3.2 - t * 1.1;
				double radius = 0.5 * f;
				Vec3 at = tail.lerp(tip, s).add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
				d.glow(at, 0.09 + 0.05 * s, decisive ? FxPalette.GOLD : FxPalette.EMBER_SOFT, 0.9 * s * f);
			}
		}
	}
}
