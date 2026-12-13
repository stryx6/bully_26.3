package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;

/**
 * The Storm's back element: three charged seals over the caster's shoulders (the middle one first), each facing along the aim. While the
 * wand charges they crackle: short bolts jump across the seal and a leader stands out of its face along the firing line, growing with
 * the charge. On release each seal fires its bolt up into the cloud (StormSpell draws that) and closes.
 */
public final class StormSeals implements BackElement {
	private static final int SEALS = 3;
	/** The charge at which each seal opens: middle, left, right. */
	private static final double[] APPEARS = {0.12, 0.42, 0.72};
	private static final double RADIUS = 1.15;
	private static final double OPEN_TICKS = 6.0;
	private static final double AIM_DISTANCE = 24.0;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private final double fullTicks;
	private final RuneRing portal = new RuneRing(StormPortalSeal.INSTANCE, 4.0);

	public StormSeals(double fullTicks) {
		this.fullTicks = fullTicks;
	}

	@Override
	public double holdTicks() {
		return 6.0;
	}

	@Override
	public double unwriteTicks() {
		return 7.0;
	}

	private static Vec3 centre(BodyPose body, int index) {
		return switch (index) {
			case 0 -> body.at(1.3, 3.9, 0.0);
			case 1 -> body.at(0.7, 3.2, -2.7);
			default -> body.at(0.7, 3.2, 2.7);
		};
	}

	@Override
	public List<Vec3> launchPoints(BodyPose body, double charge) {
		List<Vec3> points = new ArrayList<>();
		for (int i = 0; i < SEALS; i++) {
			if (charge >= APPEARS[i]) {
				points.add(centre(body, i));
			}
		}
		return points;
	}

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		Vec3 aimPoint = body.eye().add(body.aim().scale(AIM_DISTANCE));
		for (int i = 0; i < SEALS; i++) {
			double age = ticks - APPEARS[i] * fullTicks;
			if (age < 0.0) {
				continue;
			}
			Vec3 at = centre(body, i);
			Vec3 aim = aimPoint.subtract(at).normalize();
			Vec3 right = aim.cross(UP);
			right = right.lengthSqr() < 1.0E-4 ? body.right() : right.normalize();
			Vec3 up = right.cross(aim).normalize();
			double open = Math.min(1.0, age / OPEN_TICKS);
			if (age < OPEN_TICKS + 4.0) {
				double f = Math.max(0.0, 1.0 - age / (OPEN_TICKS + 4.0));
				d.glow(at, 1.0, StormPalette.ELECTRIC, 1.6 * f);
				d.sprite(Layer.GLOW, Cell.RING, at, 0.15 + 1.1 * (1.0 - f), 0.0, StormPalette.WHITE_HOT, 2.0 * f);
			}
			double radius = RADIUS * (0.4 + 0.6 * open);
			portal.draw(d, at, right, up, radius, age, unwrite, strength, false);
			if (unwrite < 1.0) {
				crackle(d, at, right, up, aim, radius, ticks, age, since, charge, strength, i);
			}
		}
	}

	/** Short bolts across the seal, and before the cast a leader out of its face. */
	private static void crackle(FxDraw d, Vec3 at, Vec3 right, Vec3 up, Vec3 aim, double radius, double ticks, double age, double since, double charge, double strength, int index) {
		long shape = index * 1009L + (long) (ticks / 2.0);
		Random random = new Random(shape);
		int arcs = since >= 0.0 ? 1 : 2;
		for (int k = 0; k < arcs; k++) {
			double a = random.nextDouble() * Math.PI * 2.0, b = a + Math.PI * (0.55 + random.nextDouble() * 0.9);
			Vec3 from = at.add(right.scale(Math.cos(a) * radius * 0.92)).add(up.scale(Math.sin(a) * radius * 0.92));
			Vec3 to = at.add(right.scale(Math.cos(b) * radius * 0.92)).add(up.scale(Math.sin(b) * radius * 0.92));
			StormBolt.draw(d, from, to, shape * 7 + k, 0.025, strength * (0.5 + 0.5 * Math.min(1.0, age / 8.0)), 0);
		}
		if (since < 0.0) {
			double length = 0.9 + 1.7 * charge;
			Vec3 tip = at.add(aim.scale(length));
			StormBolt.draw(d, at, tip, shape * 3 + 1, 0.04, strength, 1);
			d.glow(tip, 0.5, StormPalette.ELECTRIC, 0.9 * strength);
			d.star(tip, 0.3, ticks * 0.3, StormPalette.WHITE_HOT, 0.9 * strength);
		}
	}
}
