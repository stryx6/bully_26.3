package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The Ember Lance's back element: small fire seals that open one by one behind and above the caster's shoulders as the charge grows
 * (the middle one first), in a fan facing along the aim. Out of each seal a burning spear pushes tip first and hangs there. On release
 * every spear that is out launches, one after the other (the middle one first); the seals close after the last has gone.
 */
public final class SpearFan implements BackElement {
	private static final int SPEARS = 5;
	/** The charge at which each seal opens, by position in the fan (left to right). */
	private static final double[] APPEARS = {0.66, 0.30, 0.12, 0.48, 0.84};
	private static final double PORTAL_RADIUS = 1.1;
	/** How much of the spear is out of its seal while it waits, in blocks. */
	public static final double OUT = 2.6;
	private static final double PORTAL_TICKS = 6.0;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	/** Every seal looks at the point this far along the aim, so its spear flies out along its own line to where the caster looks. */
	private static final double AIM_DISTANCE = 24.0;

	private final double fullTicks;
	private final RuneRing portal = new RuneRing(EmberPortalSeal.INSTANCE, 4.0);

	public SpearFan(double fullTicks) {
		this.fullTicks = fullTicks;
	}

	/** Each seal closes by itself once its own spear has gone, so the element only has to stay long enough for the last one. */
	@Override
	public double holdTicks() {
		return 20.0;
	}

	@Override
	public double unwriteTicks() {
		return 1.0;
	}

	private static Vec3 centre(BodyPose body, int index) {
		int s = index - 2;
		int a = Math.abs(s);
		// a wide arc, high over the shoulders, so the seals (2.2 blocks across) keep clear gaps
		return body.at(1.3 - 0.9 * a, 4.0 - 0.45 * a, s * 3.5);
	}

	/** Spears that are out at this charge, in launch order (earliest to open first). */
	private static List<Integer> out(double charge) {
		List<Integer> list = new ArrayList<>();
		for (int i = 0; i < SPEARS; i++) {
			if (charge >= APPEARS[i]) {
				list.add(i);
			}
		}
		list.sort(Comparator.comparingDouble(i -> APPEARS[i]));
		return list;
	}

	/** Index in the fan of the launch-order position k, so the lance k can know which arc to fly. */
	public static int fanIndex(double charge, int k) {
		return out(charge).get(k);
	}

	@Override
	public List<Vec3> launchPoints(BodyPose body, double charge) {
		List<Vec3> points = new ArrayList<>();
		for (int i : out(charge)) {
			points.add(centre(body, i));
		}
		return points;
	}

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		Vec3 aimPoint = body.eye().add(body.aim().scale(AIM_DISTANCE));
		List<Integer> launched = out(charge);
		for (int i = 0; i < SPEARS; i++) {
			double age = ticks - APPEARS[i] * fullTicks;
			if (age < 0.0) {
				continue;
			}
			Vec3 at = centre(body, i);
			// the seal faces its own firing line, recomputed every frame from where the caster looks now
			Vec3 aim = aimPoint.subtract(at).normalize();
			Vec3 right = aim.cross(UP);
			right = right.lengthSqr() < 1.0E-4 ? body.right() : right.normalize();
			Vec3 up = right.cross(aim).normalize();
			double open = Math.min(1.0, age / PORTAL_TICKS);
			if (age < PORTAL_TICKS + 4.0) {
				double f = Math.max(0.0, 1.0 - age / (PORTAL_TICKS + 4.0));
				d.glow(at, 0.9, FxPalette.EMBER, 1.6 * f);
				d.sprite(Layer.GLOW, Cell.RING, at, 0.15 + 1.0 * (1.0 - f), 0.0, FxPalette.WHITE, 2.0 * f);
			}
			// the spear pushes out tip first; after the cast it stays until its own launch, and only then does its seal close
			double launchAt = since >= 0.0 && launched.contains(i) ? launched.indexOf(i) * EmberLance.STAGGER : Double.MAX_VALUE;
			double closing = since >= 0.0 ? Math.max(0.0, Math.min(1.0, (since - launchAt - 1.0) / 5.0)) : 0.0;
			if (since >= 0.0 && !launched.contains(i)) {
				closing = Math.max(closing, Math.min(1.0, since / 5.0));
			}
			portal.draw(d, at, right, up, PORTAL_RADIUS * (0.4 + 0.6 * open), age, closing, strength, false);
			if (since >= launchAt) {
				continue;
			}
			double push = FxDraw.smooth((age - 3.0) / 8.0);
			double visible = OUT * push;
			if (visible > 0.05) {
				Vec3 tip = at.add(aim.scale(visible));
				float u0 = (float) (1.0 - visible / LanceBeam.LENGTH);
				LanceModel.current().draw(d, at, tip, LanceBeam.HALF_WIDTH, u0, strength, 0xFFFFFF, (0.9 + 1.2 * Math.max(0.0, 1.0 - age / 12.0)) * strength, FxPalette.EMBER_SOFT);
				d.glow(tip, 0.5, FxPalette.EMBER, 0.8 * strength);
			}
		}
	}
}
