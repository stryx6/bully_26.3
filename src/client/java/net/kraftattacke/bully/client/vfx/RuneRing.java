package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * A magic circle in the God Wand manner: every tier arrives as a steeply tilted hoop that tumbles and settles level, is written by two
 * points of light running round it in both directions, turns for ever in alternating directions, flashes its halo when it locks and is
 * unwritten by shrinking to its centre. Everything is a function of the ticks since the ring began, nothing is stored.
 */
public final class RuneRing {
	/** One concentric band. radius is a share of the ring radius, build* are ticks since the ring began. */
	public record Tier(double radius, Cell strip, int repeats, double spinDegPerTick, int color, int haloColor, double buildStart, double buildTicks, double tiltDeg) {
	}

	private static final double LOCK_FLASH_TICKS = 7.0;
	private static final double WRITE_SHARE = 0.55;

	private final Tier[] tiers;

	public RuneRing(Tier... tiers) {
		this.tiers = tiers;
	}

	/**
	 * @param ticks    ticks since the ring began (with partial tick)
	 * @param unwrite  0 while the ring stands, 0..1 while it shrinks away
	 * @param strength overall brightness
	 */
	public void draw(FxDraw d, Vec3 center, Vec3 axis, double radius, double ticks, double unwrite, double strength) {
		Vec3 b1 = perpendicular(axis);
		Vec3 b2 = axis.cross(b1).normalize();
		int index = 0;
		for (Tier tier : tiers) {
			drawTier(d, tier, index++, center, axis, b1, b2, radius, ticks, unwrite, strength);
		}
		if (unwrite > 0.0 && unwrite < 1.0) {
			// closing blaze: a short flash at the centre that outlives the rings
			d.glow(center, radius * 0.9, FxPalette.EMBER_SOFT, strength * 1.4 * Math.sin(unwrite * Math.PI));
		}
	}

	private void drawTier(FxDraw d, Tier tier, int index, Vec3 center, Vec3 axis, Vec3 b1, Vec3 b2, double radius, double ticks, double unwrite, double strength) {
		double build = FxDraw.smooth((ticks - tier.buildStart()) / tier.buildTicks());
		if (build <= 0.0) {
			return;
		}
		double settled = (ticks - tier.buildStart()) / tier.buildTicks();
		double fadeIn = FxDraw.smooth(settled / 0.2);
		double shrink = unwrite <= 0.0 ? 1.0 : 1.0 - FxDraw.smooth(unwrite);
		double r = radius * tier.radius() * shrink;
		if (r < 0.02) {
			return;
		}
		double alpha = fadeIn * (unwrite <= 0.0 ? 1.0 : Math.sqrt(1.0 - Math.min(1.0, unwrite))) * strength;

		// tilted hoop: tumbles about an axis that turns, level once built
		double tilt = Math.toRadians(tier.tiltDeg()) * Math.pow(1.0 - build, 2.0);
		double tumble = ticks * Math.toRadians(14.0) * (index % 2 == 0 ? 1 : -1);
		Vec3 tiltAxis = b1.scale(Math.cos(tumble)).add(b2.scale(Math.sin(tumble)));
		double spin = Math.toRadians(tier.spinDegPerTick()) * ticks;
		Vec3 f1 = rotate(rotate(b1, axis, spin), tiltAxis, tilt);
		Vec3 f2 = rotate(rotate(b2, axis, spin), tiltAxis, tilt);

		// writers: two points leave one spot and draw the ring in both directions until they meet
		double written = Math.min(1.0, Math.max(0.0, settled / WRITE_SHARE));
		double start = index * 2.1;
		double a0 = start - written * Math.PI, a1 = start + written * Math.PI;

		double since = ticks - (tier.buildStart() + tier.buildTicks());
		double flash = since < 0.0 ? 1.0 : 1.0 + 2.0 * Math.max(0.0, 1.0 - since / LOCK_FLASH_TICKS);
		double length = 2.0 * Math.PI * r / tier.repeats();
		double half = length / 8.0;

		// a dark ember underlay so the ring still reads against bright ground and sky
		d.annulus(Layer.BODY, Cell.SOFT_A, center, f1, f2, r - half * 1.5, r + half * 1.5, a0, a1, 1, true, 0x3A1408, 0.85 * alpha);
		d.annulus(Layer.GLOW, Cell.HALO, center, f1, f2, r - half * 2.2, r + half * 2.2, a0, a1, 1, true, tier.haloColor(), 0.55 * alpha * flash);
		d.annulus(Layer.GLOW, tier.strip(), center, f1, f2, r - half, r + half, a0, a1, tier.repeats(), false, tier.color(), 2.4 * alpha);
		d.annulus(Layer.GLOW, Cell.HALO, center, f1, f2, r + half * 0.8, r + half * 1.1, a0, a1, 1, true, FxPalette.WHITE, 0.9 * alpha);
		d.annulus(Layer.GLOW, Cell.HALO, center, f1, f2, r - half * 1.1, r - half * 0.8, a0, a1, 1, true, FxPalette.WHITE, 0.6 * alpha);

		if (written < 1.0 && unwrite <= 0.0) {
			for (double a : new double[] {a0, a1}) {
				Vec3 tip = center.add(f1.scale(Math.cos(a) * r)).add(f2.scale(Math.sin(a) * r));
				d.star(tip, half * 2.4, ticks * 0.2, FxPalette.WHITE, 0.95);
				d.glow(tip, half * 2.0, tier.haloColor(), 0.6);
			}
		}
	}

	private static Vec3 perpendicular(Vec3 axis) {
		Vec3 p = axis.cross(new Vec3(0.0, 1.0, 0.0));
		if (p.lengthSqr() < 1.0E-4) {
			p = axis.cross(new Vec3(1.0, 0.0, 0.0));
		}
		return p.normalize();
	}

	/** Rodrigues rotation of v about a unit axis. */
	static Vec3 rotate(Vec3 v, Vec3 axis, double angle) {
		double cos = Math.cos(angle), sin = Math.sin(angle);
		return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1.0 - cos)));
	}
}
