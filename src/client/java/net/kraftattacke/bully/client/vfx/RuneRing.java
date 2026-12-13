package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * A magic circle in the God Wand manner, drawn from a spell's own SealDesign. Each of its two rings arrives as a steeply tilted hoop
 * that tumbles and settles level, is written by two points of light running round it in both directions, turns for ever against the
 * other ring, flashes its halo when it locks and is unwritten by shrinking to its centre. Everything is a function of the ticks
 * since the circle began, nothing is stored.
 */
public final class RuneRing {
	private static final double LOCK_FLASH_TICKS = 7.0;
	private static final double WRITE_SHARE = 0.55;
	/** Per ring: ticks until it starts, ticks it takes, and the tilt it arrives at in degrees. */
	private static final double[][] BUILD = {{2.0, 36.0, 58.0}, {14.0, 30.0, -44.0}};

	private final SealTexture seal;
	/** 1 = the slow build of a big circle; larger opens faster (a small portal uses 4). */
	private final double speed;

	public RuneRing(SealDesign design) {
		this(design, 1.0);
	}

	public RuneRing(SealDesign design, double speed) {
		this.seal = SealTexture.of(design);
		this.speed = speed;
	}

	public SealDesign design() {
		return seal.design();
	}

	/**
	 * @param e1       the picture's right in the plane of the circle, e2 its up (their cross product is the side the picture reads from)
	 * @param ticks    ticks since the circle began (with partial tick)
	 * @param unwrite  0 while the circle stands, 0..1 while it shrinks away
	 * @param strength overall brightness
	 * @param ground   a circle lying on the ground: a semi-opaque dark red floor under white-yellow lines with an orange glow rim, so it
	 *                 reads on grass, sand, stone and at night
	 */
	public void draw(FxDraw d, Vec3 center, Vec3 e1, Vec3 e2, double radius, double ticks, double unwrite, double strength, boolean ground) {
		// seen from the other side the picture would be mirrored: turn it round so it always reads right
		if (d.camera.subtract(center).dot(e1.cross(e2)) < 0.0) {
			e1 = e1.scale(-1.0);
		}
		SealDesign design = seal.design();
		SealDesign.Colors colors = design.colors();
		for (int ring = 0; ring < 2; ring++) {
			double spin = ring == 0 ? design.outerSpin() : design.innerSpin();
			int glyph = ring == 0 ? colors.outerGlyph() : colors.innerGlyph();
			int glow = ring == 0 ? colors.outerGlow() : colors.innerGlow();
			int halo = ring == 0 ? colors.outerHalo() : colors.innerHalo();
			boolean painted = design.lineArt() || design.shade(ring, 0.5F) >= 0;
			// a design with its own colour bands carries the colours in its texture: draw it untinted
			drawRing(d, ring, center, e1, e2, radius, ticks, unwrite, strength, spin, painted ? 0xFFFFFF : ground ? FxDraw.mix(glyph, 0xFFF2B0, 0.8) : glyph, painted ? 0xFFFFFF : ground ? halo : glow, halo, colors.fill(), ground);
		}
		if (unwrite > 0.0 && unwrite < 1.0) {
			// closing blaze: a short flash at the centre that outlives the rings
			d.glow(center, radius * 0.9, colors.outerHalo(), strength * 1.4 * Math.sin(unwrite * Math.PI));
		}
	}

	private void drawRing(FxDraw d, int ring, Vec3 center, Vec3 e1, Vec3 e2, double radius, double ticks, double unwrite, double strength,
			double spinDegPerTick, int glyph, int glow, int halo, int fill, boolean ground) {
		// a ground circle has no tumbling arrival: it grows from its centre, flat, in about 10 ticks, and unwrites the other way
		double start = ground ? 0.0 : BUILD[ring][0] / speed, duration = ground ? 10.0 : BUILD[ring][1] / speed;
		double built = (ticks - start) / duration;
		if (built <= 0.0) {
			return;
		}
		double settle = FxDraw.smooth(built);
		double shrink = unwrite <= 0.0 ? 1.0 : 1.0 - FxDraw.smooth(unwrite);
		double grow = ground ? 1.0 - Math.pow(1.0 - Math.min(1.0, built), 3.0) : 1.0;
		double r = radius * shrink * grow;
		if (r < 0.02) {
			return;
		}
		double alpha = FxDraw.smooth(built / 0.2) * (unwrite <= 0.0 ? 1.0 : Math.sqrt(1.0 - Math.min(1.0, unwrite))) * strength;

		// tilted hoop: tumbles about an axis that turns, level once built
		Vec3 normal = e1.cross(e2).normalize();
		double tilt = ground ? 0.0 : Math.toRadians(BUILD[ring][2]) * Math.pow(1.0 - settle, 2.0);
		double tumble = ticks * Math.toRadians(14.0) * (ring == 0 ? 1 : -1);
		Vec3 tiltAxis = e1.scale(Math.cos(tumble)).add(e2.scale(Math.sin(tumble)));
		double spin = Math.toRadians(spinDegPerTick) * ticks;
		Vec3 f1 = rotate(rotate(e1, normal, spin), tiltAxis, tilt);
		Vec3 f2 = rotate(rotate(e2, normal, spin), tiltAxis, tilt);

		// writers: two points leave one spot and draw the ring in both directions until they meet
		double written = ground ? 1.0 : Math.min(1.0, Math.max(0.0, built / WRITE_SHARE));
		double begin = Math.PI / 2.0 + ring * 2.1;
		double a0 = begin - written * Math.PI, a1 = begin + written * Math.PI;

		double since = ticks - (start + duration);
		double flash = since < 0.0 ? 1.0 : 1.0 + 2.0 * Math.max(0.0, 1.0 - since / LOCK_FLASH_TICKS);

		if (ring == 0 && !seal.design().lineArt()) {
			// the floor in flat bands of the palette: 60 percent opaque on the ground, lighter in a portal, coming in as the circle is written
			plane(d, Layer.BODY, Cell.FILL, center, f1, f2, r, 0xFFFFFF, (ground ? 0.6 : 0.4) * alpha * written);
		}
		d.disc(Layer.BODY, seal, ring, center, f1, f2, r, a0, a1, glyph, alpha);
		d.disc(Layer.GLOW, seal, ring, center, f1, f2, r, a0, a1, glow, 1.5 * alpha);
		if (!seal.design().lineArt()) {
			plane(d, Layer.GLOW, Cell.HALO, center, f1, f2, r * 1.12, halo, (ground ? 0.35 : 0.5) * alpha * flash * written);
		} else if (flash > 1.0) {
			// the lock flash of a line art circle: its own lines brighten, nothing is filled
			d.disc(Layer.GLOW, seal, ring, center, f1, f2, r, a0, a1, 0xFFFFFF, 0.5 * alpha * (flash - 1.0));
		}

		if (written < 1.0 && unwrite <= 0.0) {
			for (double a : new double[] {a0, a1}) {
				Vec3 tip = center.add(f1.scale(Math.cos(a) * r * 0.8)).add(f2.scale(Math.sin(a) * r * 0.8));
				d.star(tip, r * 0.16, ticks * 0.2, FxPalette.WHITE, 0.95);
				d.glow(tip, r * 0.12, halo, 0.6);
			}
		}
	}

	private static void plane(FxDraw d, Layer layer, Cell cell, Vec3 center, Vec3 f1, Vec3 f2, double radius, int rgb, double alpha) {
		Vec3 a = f1.scale(radius), b = f2.scale(radius);
		d.quad(layer, cell, center.subtract(a).subtract(b), center.add(a).subtract(b), center.add(a).add(b), center.subtract(a).add(b), 0, 1, 0, 1, rgb, alpha);
	}

	/** Rodrigues rotation of v about a unit axis. */
	static Vec3 rotate(Vec3 v, Vec3 axis, double angle) {
		double cos = Math.cos(angle), sin = Math.sin(angle);
		return v.scale(cos).add(axis.cross(v).scale(sin)).add(axis.scale(axis.dot(v) * (1.0 - cos)));
	}
}
