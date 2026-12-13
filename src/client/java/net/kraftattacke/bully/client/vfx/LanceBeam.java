package net.kraftattacke.bully.client.vfx;

import java.util.function.Supplier;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The lance itself: a straight, rigid spear about 3.6 blocks long that flies from the wand to the target in 8 to 10 ticks. A bright
 * white-hot spearhead, a narrow shaft of saturated red-orange fire around a white core, a short flame wake behind it and fine embers
 * winding round the shaft. The body is drawn on the alpha layer so it holds its colour by day; light is only the highlight on top.
 * The full-charge lance is thicker and gold.
 */
public final class LanceBeam implements FxScene.Effect {
	private static final double SPEAR = 3.7;
	private static final double WAKE = 2.2;

	private final Supplier<Vec3> origin;
	private final Vec3 end;
	private final double startedAt;
	private final boolean decisive;
	private final int core;
	private final int hot;
	private final double flight;

	public LanceBeam(Supplier<Vec3> origin, Vec3 end, double startedAt, double flight, boolean decisive) {
		this.origin = origin;
		this.end = end;
		this.startedAt = startedAt;
		this.flight = flight;
		this.decisive = decisive;
		this.core = decisive ? FxPalette.GOLD_KILL : FxPalette.EMBER_HOT;
		this.hot = decisive ? FxPalette.GOLD : FxPalette.EMBER_SOFT;
	}

	@Override
	public boolean draw(FxDraw d) {
		double t = d.time - startedAt;
		if (t < 0.0) {
			return true;
		}
		if (t > flight + 8.0) {
			return false;
		}
		Vec3 from = origin.get();
		Vec3 axis = end.subtract(from);
		double length = axis.length();
		if (length < 0.3) {
			return false;
		}
		Vec3 dir = axis.scale(1.0 / length);

		// the tip runs out and stops at the target; the spear and its wake then fade in a few ticks
		double travel = length * Math.pow(Math.min(1.0, t / flight), 0.9);
		double fade = 1.0 - FxDraw.smooth((t - flight - 1.0) / 3.0);
		double wakeFade = 1.0 - FxDraw.smooth((t - flight) / 7.0);
		double grow = FxDraw.smooth(t / 1.5);
		double w = (decisive ? 1.35 : 1.0) * grow;
		double tipAt = travel;
		double shaftEnd = Math.max(0.0, travel - SPEAR);
		double wakeEnd = Math.max(0.0, shaftEnd - WAKE);

		float[] light = d.screen(from.add(dir.scale(tipAt)));
		if (light != null) {
			FxPost.light((float) (fade * (1.0 - 0.5 * d.daylight)), 0.0F, light[0], light[1]);
		}
		if (t < 5.0) {
			double m = 1.0 - t / 5.0;
			d.glow(from, 1.1 * w, FxPalette.EMBER, 0.9 * m);
			d.star(from, 0.9 * w * m + 0.2, t * 0.3, FxPalette.WHITE, m * 0.8);
		}
		if (fade <= 0.0 && wakeFade <= 0.0) {
			return true;
		}

		Vec3 tip = from.add(dir.scale(tipAt));
		if (fade > 0.0) {
			double scale = (decisive ? 1.3 : 1.0) * (1.0 - FxDraw.smooth((t - flight - 1.5) / 2.0) * 0.9);
			solid(d, tip, dir, tipAt, scale);
			// glow on top of the solid, never instead of it
			Vec3 tailPoint = from.add(dir.scale(Math.max(0.0, tipAt - SPEAR * scale)));
			double f = fade * w;
			d.ribbon(Layer.GLOW, Cell.CORE, tailPoint, tip, 0.35 * f * 0.4, 0.5 * f, 4.0, 0.0, FxPalette.EMBER, 0.5, hot, 0.9);
			d.star(tip, 0.7 * f, t * 0.12, FxPalette.WHITE, fade * 0.8);
			d.glow(tip, 0.9 * f, decisive ? FxPalette.GOLD : FxPalette.EMBER, 1.0 * fade);
			embers(d, dir, from.add(dir.scale(Math.max(0.0, tipAt - SPEAR * scale))), from.add(dir.scale(Math.max(0.0, tipAt - 1.0))), t, f);
		}
		if (wakeFade > 0.0 && shaftEnd > wakeEnd) {
			wake(d, from, dir, shaftEnd, wakeEnd, t, wakeFade * w);
		}
		return true;
	}

	private static final int HEAD_SIDES = 6;
	private static final int SHAFT_SIDES = 8;
	private static final double HEAD_LENGTH = 0.95;
	private static final double COLLAR_LENGTH = 0.14;

	/**
	 * The solid spear: a hexagonal spearhead (pointed, widest 60 percent back, then narrowing to the neck), a collar ring and an
	 * octagonal shaft ending in a short cone. Opaque, flat shaded: yellow-white head, orange collar, red-orange shaft.
	 * available = how far the tip has flown from the wand, so the spear emerges from the hand at the start.
	 */
	private void solid(FxDraw d, Vec3 tip, Vec3 dir, double available, double scale) {
		Vec3 b1 = dir.cross(new Vec3(0.0, 1.0, 0.0));
		if (b1.lengthSqr() < 1.0E-4) {
			b1 = new Vec3(1.0, 0.0, 0.0);
		}
		b1 = b1.normalize();
		Vec3 b2 = dir.cross(b1).normalize();
		double headLen = HEAD_LENGTH * scale, collarLen = COLLAR_LENGTH * scale;
		double shaftLen = Math.max(0.0, Math.min(SPEAR * scale - headLen - collarLen, available - headLen - collarLen));
		Vec3 axisMid = tip.subtract(dir.scale(headLen));

		// spearhead
		Vec3[] widest = ring(tip, dir, b1, b2, headLen * 0.6, 0.26 * scale, HEAD_SIDES);
		Vec3[] neck = ring(tip, dir, b1, b2, headLen, 0.1 * scale, HEAD_SIDES);
		for (int i = 0; i < HEAD_SIDES; i++) {
			int j = (i + 1) % HEAD_SIDES;
			d.solidFace(i % 2 == 0 ? 0xFFF4B8 : 0xFFE070, axisMid, tip, widest[i], widest[j]);
			d.solidFace(i % 2 == 0 ? 0xFFD860 : 0xFFC040, axisMid, widest[i], widest[j], neck[j], neck[i]);
		}
		// collar
		Vec3[] collarFront = ring(tip, dir, b1, b2, headLen, 0.2 * scale, SHAFT_SIDES);
		Vec3[] collarBack = ring(tip, dir, b1, b2, headLen + collarLen, 0.2 * scale, SHAFT_SIDES);
		Vec3[] neckRound = ring(tip, dir, b1, b2, headLen, 0.1 * scale, SHAFT_SIDES);
		Vec3 collarAxis = tip.subtract(dir.scale(headLen + collarLen * 0.5));
		for (int i = 0; i < SHAFT_SIDES; i++) {
			int j = (i + 1) % SHAFT_SIDES;
			d.solidFace(0xFFB02E, collarAxis, collarFront[i], collarFront[j], collarBack[j], collarBack[i]);
			d.solidFace(0xFFD060, collarAxis, neckRound[i], neckRound[j], collarFront[j], collarFront[i]);
		}
		// shaft and tail
		double shaftStart = headLen + collarLen;
		Vec3[] shaftFront = ring(tip, dir, b1, b2, shaftStart, 0.11 * scale, SHAFT_SIDES);
		Vec3[] shaftBack = ring(tip, dir, b1, b2, shaftStart + shaftLen, 0.085 * scale, SHAFT_SIDES);
		Vec3 shaftAxis = tip.subtract(dir.scale(shaftStart + shaftLen * 0.5));
		Vec3 tail = tip.subtract(dir.scale(shaftStart + shaftLen + 0.3 * scale));
		for (int i = 0; i < SHAFT_SIDES; i++) {
			int j = (i + 1) % SHAFT_SIDES;
			d.solidFace(i % 2 == 0 ? 0xFF5A14 : 0xD83A0C, shaftAxis, shaftFront[i], shaftFront[j], shaftBack[j], shaftBack[i]);
			d.solidFace(i % 2 == 0 ? 0xE8420F : 0xB02008, shaftAxis, shaftBack[i], shaftBack[j], tail);
		}
	}

	/** A regular polygon round the axis, a back blocks behind the tip. */
	private static Vec3[] ring(Vec3 tip, Vec3 dir, Vec3 b1, Vec3 b2, double back, double radius, int sides) {
		Vec3 centre = tip.subtract(dir.scale(back));
		Vec3[] points = new Vec3[sides];
		for (int i = 0; i < sides; i++) {
			double angle = Math.PI * 2.0 * i / sides + Math.PI / sides;
			points[i] = centre.add(b1.scale(Math.cos(angle) * radius)).add(b2.scale(Math.sin(angle) * radius));
		}
		return points;
	}

	/** A short flame wake: a tapering red-orange body and tongues of fire licking back from the end of the shaft. */
	private void wake(FxDraw d, Vec3 from, Vec3 dir, double shaftEnd, double wakeEnd, double t, double f) {
		Vec3 a = from.add(dir.scale(shaftEnd)), b = from.add(dir.scale(wakeEnd));
		d.ribbon(Layer.BODY, Cell.BODY_A, b, a, 0.0, 0.42 * f, 4.0, -t * 0.3, 0xB02008, 0.0, 0xE8501A, 0.85);
		d.ribbon(Layer.GLOW, Cell.CORE, b, a, 0.0, 0.22 * f, 4.0, 0.0, FxPalette.EMBER_DEEP, 0.0, FxPalette.EMBER_SOFT, 1.2);
		Vec3 side = d.sideOf(dir, a, 1.0);
		for (int i = 0; i < 6; i++) {
			double flicker = 0.75 + 0.25 * Math.sin(t * 1.7 + i * 2.3);
			double lateral = (i - 2.5) * 0.11 * f;
			double reach = (0.7 + 1.5 * ((i * 53) % 7) / 6.0) * flicker * Math.min(1.0, shaftEnd - wakeEnd + 0.001);
			Vec3 start = a.add(side.scale(lateral));
			d.streak(start.subtract(dir.scale(reach)), start, 0.1 * f, i % 2 == 0 ? FxPalette.EMBER : FxPalette.EMBER_SOFT, 0.9 * f);
		}
	}

	/** Fine embers winding round the shaft, and a few drifting off behind it. */
	private void embers(FxDraw d, Vec3 dir, Vec3 shaftA, Vec3 headStart, double t, double f) {
		Vec3 side = dir.cross(new Vec3(0.0, 1.0, 0.0));
		if (side.lengthSqr() < 1.0E-4) {
			side = new Vec3(1.0, 0.0, 0.0);
		}
		side = side.normalize();
		Vec3 up = dir.cross(side).normalize();
		double span = headStart.subtract(shaftA).length();
		int points = 18;
		for (int strand = 0; strand < 2; strand++) {
			for (int i = 0; i < points; i++) {
				double s = (i + 0.5) / points;
				double angle = strand * Math.PI + s * span * 3.2 - t * 1.1;
				double radius = 0.5 * f;
				Vec3 at = shaftA.lerp(headStart, s).add(side.scale(Math.cos(angle) * radius)).add(up.scale(Math.sin(angle) * radius));
				d.glow(at, 0.09 + 0.05 * s, decisive ? FxPalette.GOLD : FxPalette.EMBER_SOFT, 0.9 * s * f);
			}
		}
	}
}
