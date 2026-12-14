package net.kraftattacke.bully.client.vfx;

import java.util.List;

import net.minecraft.world.phys.Vec3;

/**
 * What a spell shows behind the caster's back while it charges: a circle, a fan of spears, anything. It is anchored to the body with
 * BodyPose and is never drawn in first person (CastCircles skips it there).
 */
public interface BackElement {
	/**
	 * @param charge  0..1
	 * @param ticks   ticks since the charge began
	 * @param unwrite 0 while it stands, 0..1 while it goes away after the cast
	 * @param since   ticks since the cast, negative while charging
	 */
	void draw(FxDraw d, BodyPose body, double charge, double ticks, double unwrite, double since, double strength);

	/** Ticks it stays as it was after the cast, before it goes away. */
	default double holdTicks() {
		return 10.0;
	}

	default double unwriteTicks() {
		return 12.0;
	}

	/** Where each projectile starts if the back element launches them, in launch order; empty to start at the wand. */
	default List<Vec3> launchPoints(BodyPose body, double charge) {
		return List.of();
	}
}
