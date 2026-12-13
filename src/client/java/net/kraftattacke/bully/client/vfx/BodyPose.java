package net.kraftattacke.bully.client.vfx;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where a caster's body is and which way it faces, for anything that hangs on the body (a spell's back element). The facing is the
 * body yaw, not the head, interpolated with the partial tick, so what hangs behind the back stays behind it when only the head turns.
 *
 * @param feet    the position of the feet
 * @param forward the horizontal direction the body faces
 * @param right   the body's right side seen from behind (forward x up)
 * @param aim     where the caster looks, the 3D look direction
 * @param eye     the position of the eyes
 */
public record BodyPose(Vec3 feet, Vec3 forward, Vec3 right, Vec3 aim, Vec3 eye) {
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

	public static BodyPose of(AbstractClientPlayer player, float partialTick) {
		double yaw = Math.toRadians(Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot));
		Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
		return new BodyPose(player.getPosition(partialTick), forward, forward.cross(UP).normalize(), player.getViewVector(partialTick).normalize(), player.getEyePosition(partialTick));
	}

	/** A point relative to the body: back blocks behind it, height above the feet, side to its right (negative = left). */
	public Vec3 at(double back, double height, double side) {
		return feet.add(0.0, height, 0.0).subtract(forward.scale(back)).add(right.scale(side));
	}
}
