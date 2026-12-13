package net.kraftattacke.bully.client.vfx;

import net.minecraft.world.phys.Vec3;

/** The upright circle behind the back, a little above the head: a spell without a back element of its own can use this one. */
public final class BackCircle implements BackElement {
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	private final RuneRing ring;
	private final double radius;

	public BackCircle(RuneRing ring, double radius) {
		this.ring = ring;
		this.radius = radius;
	}

	@Override
	public void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength) {
		ring.draw(d, body.at(0.95, 2.15, 0.0), body.right(), UP, radius * (0.8 + 0.2 * charge), ticks, unwrite, strength, false);
	}
}
