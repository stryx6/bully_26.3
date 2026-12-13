package net.kraftattacke.bully.client.vfx;

import java.util.function.Supplier;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The lance: a hot head runs out to the target, behind it a white core inside a fibre sheath inside a soft body, then the tail
 * follows and the whole thing narrows away. Build, hold, unwrite. The decisive (full charge) lance is twice as thick, gets a
 * second white layer, warm gold and two spiral strands of sparks.
 */
public final class LanceBeam implements FxScene.Effect {
	private final Supplier<Vec3> origin;
	private final Vec3 end;
	private final double startedAt;
	private final boolean decisive;
	private final int core;
	private final int sheath;
	private final int body;
	/** Ticks the head needs for the way; the server flight time of the bolt. */
	private double flight;

	public LanceBeam(Supplier<Vec3> origin, Vec3 end, double startedAt, double flight, boolean decisive) {
		this.origin = origin;
		this.end = end;
		this.startedAt = startedAt;
		this.flight = flight;
		this.decisive = decisive;
		this.core = decisive ? FxPalette.GOLD_KILL : FxPalette.EMBER_HOT;
		this.sheath = decisive ? FxPalette.GOLD : FxPalette.EMBER_SOFT;
		this.body = FxPalette.EMBER;
	}

	public void setFlight(double flight) {
		this.flight = Math.max(2.0, flight);
	}

	public double startedAt() {
		return startedAt;
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		double end2 = flight + 20.0;
		if (t < 0.0) {
			return true;
		}
		if (t > end2) {
			return false;
		}
		Vec3 from = origin.get();
		Vec3 axis = end.subtract(from);
		double length = axis.length();
		if (length < 0.3) {
			return false;
		}
		Vec3 dir = axis.scale(1.0 / length);

		double headS = Math.pow(Math.min(1.0, t / flight), 0.85);
		double tailS = Math.pow(FxDraw.smooth((t - flight - 4.0) / 11.0), 1.2);
		tailS = Math.min(tailS, headS);
		double envelope = FxDraw.smooth(t / 2.0) * (1.0 - FxDraw.smooth((t - flight - 8.0) / 11.0));
		double thick = decisive ? 1.5 : 1.0;
		Vec3 head = from.add(axis.scale(headS));
		Vec3 tail = from.add(axis.scale(tailS));
		double span = headS - tailS;

		float[] light = d.screen(head);
		if (light != null && envelope > 0.01) {
			FxPost.light((float) (envelope * (1.0 - 0.5 * d.daylight)), 0.0F, light[0], light[1]);
		}

		// muzzle: a six tick flash where the lance leaves
		if (t < 6.0) {
			double m = 1.0 - t / 6.0;
			d.glow(from, 0.9 * thick * (0.5 + m), body, 0.9 * m);
			d.star(from, 0.9 * thick * m + 0.2, t * 0.25, FxPalette.WHITE, m * 0.8);
		}

		if (span > 1.0E-3 && envelope > 0.01) {
			double scroll = -t * 0.45;
			double tailKeep = 0.12;
			// soft outer light and the alpha body
			d.ribbon(Layer.GLOW, Cell.CORE, tail, head, 0.8 * thick * envelope * tailKeep, 0.8 * thick * envelope, 4.0, 0.0,
					FxPalette.EMBER_DEEP, 0.8, body, 1.1);
			d.ribbon(Layer.BODY, Cell.BODY_A, tail, head, 0.75 * thick * envelope * tailKeep, 0.75 * thick * envelope, 4.0, scroll * 0.5,
					FxPalette.EMBER_DEEP, 0.0, body, 0.95);
			// fibre sheath, flowing towards the head
			d.ribbon(Layer.GLOW, Cell.FIBRE, tail, head, 0.55 * thick * envelope * tailKeep, 0.55 * thick * envelope, 3.0, scroll,
					body, 0.6, sheath, 2.4);
			// white core, hot at the head
			d.ribbon(Layer.GLOW, Cell.CORE, tail, head, 0.22 * thick * envelope * tailKeep, 0.28 * thick * envelope, 4.0, 0.0,
					sheath, 1.2, core, 3.4);
			if (decisive) {
				d.ribbon(Layer.GLOW, Cell.CORE, tail, head, 0.09 * envelope, 0.12 * envelope, 4.0, 0.0, FxPalette.WHITE, 1.5, FxPalette.WHITE, 3.0);
				spiral(d, from, dir, headS, tailS, length, t, envelope, 0.0);
				spiral(d, from, dir, headS, tailS, length, t, envelope, Math.PI);
			}
		}

		// hot head and its glints
		if (t < flight + 9.0) {
			double h = envelope * (1.0 - FxDraw.smooth((t - flight) / 9.0));
			if (h > 0.0) {
				d.glow(head, 1.1 * thick, decisive ? FxPalette.GOLD : body, 1.7 * h);
				d.star(head, 1.0 * thick, t * 0.18, FxPalette.WHITE, h);
				for (int i = 0; i < 6; i++) {
					// side rays: thin spokes round the head, each at its own length and turning slowly
					double angle = i * Math.PI / 3.0 + t * 0.08 * (i % 2 == 0 ? 1 : -1);
					double reach = (0.9 + 0.7 * ((i * 37) % 5) / 4.0) * thick;
					Vec3 spoke = d.right.scale(Math.cos(angle)).add(d.up.scale(Math.sin(angle)));
					d.streak(head.add(spoke.scale(0.15)), head.add(spoke.scale(reach)), 0.05 * thick, sheath, 0.55 * h);
				}
			}
		}
		return true;
	}

	/** Light points winding round the lance, drawn towards the head. */
	private void spiral(FxDraw d, Vec3 from, Vec3 dir, double headS, double tailS, double length, double t, double envelope, double phase) {
		Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
		if (side.lengthSqr() < 1.0E-4) {
			side = new Vec3(1.0, 0.0, 0.0);
		}
		side = side.normalize();
		Vec3 up = dir.cross(side).normalize();
		int points = 26;
		for (int i = 0; i < points; i++) {
			double s = tailS + (headS - tailS) * (i + 1.0) / points;
			double angle = phase + s * length * 2.4 - t * 0.9;
			Vec3 at = from.add(dir.scale(s * length)).add(side.scale(Math.cos(angle) * 0.34 * envelope)).add(up.scale(Math.sin(angle) * 0.34 * envelope));
			double fade = (double) (i + 1) / points;
			d.glow(at, 0.14, FxPalette.GOLD, 0.8 * fade * envelope);
		}
	}
}
