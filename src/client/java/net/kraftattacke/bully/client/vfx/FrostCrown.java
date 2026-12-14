package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The Frost Burst's back element: one upright frost seal behind and above the caster, and out of it, as the charge grows, up to seven ice
 * crystals (the middle one first, then the ring of six round it) that push out tip first along the aim and hang there. On release every
 * crystal that is out launches, one after the other. The seal faces the body, so it turns with the body yaw and is never drawn in first person.
 */
public final class FrostCrown implements BackElement {
	private static final double SEAL_RADIUS = 1.3;
	/** The crystals sit on the seal: the middle, and six round it at the corners of a hexagon. */
	private static final double RING = 0.78;
	/** The charge at which each crystal comes out, middle first, then top, upper left and right, lower left and right, bottom. */
	private static final double[] APPEARS = {0.10, 0.25, 0.40, 0.40, 0.65, 0.65, 0.88};
	private static final int CRYSTALS = APPEARS.length;
	private static final double OUT = FrostBolt.LENGTH;
	private static final double PUSH_TICKS = 8.0;
	private static final double AIM_DISTANCE = 24.0;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private final double fullTicks;
	private final RuneRing seal = new RuneRing(FrostPortalSeal.INSTANCE, 2.0);

	public FrostCrown(double fullTicks) {
		this.fullTicks = fullTicks;
	}

	@Override
	public double holdTicks() {
		return 20.0;
	}

	@Override
	public double unwriteTicks() {
		return 6.0;
	}

	private static Vec3 sealCentre(BodyPose body) {
		return body.at(1.0, 3.2, 0.0);
	}

	/** Where crystal i sits on the seal. */
	private static Vec3 base(BodyPose body, int index, double radius) {
		if (index == 0) {
			return sealCentre(body);
		}
		// top first, then round the hexagon the way the seal's own hexagon runs
		double angle = Math.PI / 2.0 + (index - 1) * Math.PI / 3.0;
		return sealCentre(body).add(body.right().scale(Math.cos(angle) * RING * radius / SEAL_RADIUS)).add(UP.scale(Math.sin(angle) * RING * radius / SEAL_RADIUS));
	}

	private static List<Integer> out(double charge) {
		List<Integer> list = new ArrayList<>();
		for (int i = 0; i < CRYSTALS; i++) {
			if (charge >= APPEARS[i]) {
				list.add(i);
			}
		}
		list.sort(Comparator.comparingDouble(i -> APPEARS[i]));
		return list;
	}

	/** Index in the crown of the launch-order position k: the crystals that are out are always the first ones of the full order. */
	public static int crystalIndex(int k) {
		return out(1.0).get(k);
	}

	@Override
	public List<Vec3> launchPoints(BodyPose body, double charge) {
		List<Vec3> points = new ArrayList<>();
		for (int i : out(charge)) {
			points.add(base(body, i, SEAL_RADIUS * (0.8 + 0.2 * charge)));
		}
		return points;
	}

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		double radius = SEAL_RADIUS * (0.8 + 0.2 * charge);
		seal.draw(d, sealCentre(body), body.right(), UP, radius, ticks, unwrite, strength, false);
		Vec3 aimPoint = body.eye().add(body.aim().scale(AIM_DISTANCE));
		List<Integer> launched = out(charge);
		for (int i = 0; i < CRYSTALS; i++) {
			double age = ticks - APPEARS[i] * fullTicks;
			if (age < 0.0) {
				continue;
			}
			Vec3 at = base(body, i, radius);
			if (age < PUSH_TICKS + 4.0) {
				double f = Math.max(0.0, 1.0 - age / (PUSH_TICKS + 4.0));
				d.glow(at, 0.9, FxPalette.FROST_ICE, 1.4 * f);
				d.sprite(Layer.GLOW, Cell.RING, at, 0.15 + 0.9 * (1.0 - f), 0.0, FxPalette.FROST_WHITE, 2.0 * f);
			}
			double launchAt = since >= 0.0 && launched.contains(i) ? launched.indexOf(i) * FrostBurst.STAGGER : Double.MAX_VALUE;
			if (since >= launchAt || (since >= 0.0 && !launched.contains(i))) {
				continue;
			}
			// the crystal pushes out tip first and stays until its own launch
			double visible = OUT * FxDraw.smooth((age - 2.0) / PUSH_TICKS);
			if (visible > 0.05) {
				Vec3 aim = aimPoint.subtract(at).normalize();
				FrostShard.draw(d, at, at.add(aim.scale(visible)), 0.3 * visible / OUT, i * 0.5);
			}
		}
	}
}
