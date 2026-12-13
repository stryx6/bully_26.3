package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What every spell casts with, anchored here once for all spells:
 * <ul>
 * <li>the ground circle lies flat on the block under the caster's feet, found by a ray down (at most 4 blocks) when the charge begins.
 * It follows the caster on X and Z only, snapped to the ground, and stays where it is when the caster jumps or falls. With no ground
 * in range there is none;</li>
 * <li>a back element (BackElement: a circle, a fan of spears, ...) hangs on the body behind the back (see BodyPose) and turns with the
 * body yaw. It is never drawn in first person.</li>
 * </ul>
 * A spell only passes its own RuneRing (its own SealDesign) and its back element.
 */
public final class CastCircles {
	private static final double GROUND_REACH = 4.0;
	private static final double HOLD_TICKS = 10.0;
	private static final double UNWRITE_TICKS = 12.0;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	/** The picture on the ground reads with north (-z) up. */
	private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);

	/** Where everything stood on the last frame of the charge. A null centre or body means that part is not there. */
	private record Pose(Vec3 groundCentre, double groundRadius, BodyPose body, double charge, double ticks) {
	}

	private static final class Charge {
		Double groundY;
		double lastTicks = -1.0;
		Pose pose;
	}

	private static final Map<UUID, Charge> CHARGES = new HashMap<>();

	private CastCircles() {
	}

	/** Every frame while a player holds the charge. fullTicks is the length of a full charge. */
	public static void charging(AbstractClientPlayer player, RuneRing ground, BackElement back, double groundRadius, float partialTick, boolean firstPerson, double fullTicks) {
		double ticks = player.getTicksUsingItem() + partialTick;
		double charge = Math.min(1.0, ticks / fullTicks);
		Charge state = CHARGES.computeIfAbsent(player.getUUID(), id -> new Charge());
		Vec3 feet = player.getPosition(partialTick);
		if (ticks < state.lastTicks - 1.0 || state.lastTicks < 0.0) {
			state.groundY = groundBelow(feet.add(0.0, 0.3, 0.0));
		}
		state.lastTicks = ticks;

		double strength = 0.7 + 0.3 * charge;
		Vec3 groundCentre = null;
		if (state.groundY != null) {
			Double y = groundBelow(new Vec3(feet.x, state.groundY + 1.2, feet.z));
			if (y != null) {
				state.groundY = y;
				groundCentre = new Vec3(feet.x, y + 0.02, feet.z);
			}
		}
		BodyPose body = firstPerson ? null : BodyPose.of(player, partialTick);
		Pose pose = new Pose(groundCentre, groundRadius * (0.8 + 0.2 * charge), body, charge, ticks);
		state.pose = pose;
		FxScene.addThisFrame(d -> {
			drawPose(d, ground, back, pose, 0.0, strength);
			double ready = ticks - fullTicks;
			if (ready >= 0.0 && ready < 8.0 && pose.groundCentre() != null) {
				// full charge: the ground circle rings out
				d.glow(pose.groundCentre().add(0.0, 0.1, 0.0), pose.groundRadius() * 1.2, ground.design().colors().outerGlow(), 1.6 * (1.0 - ready / 8.0));
			}
			return true;
		});
	}

	/** Where this caster's ground circle stands right now, or null when there is none (no charge, or no ground in range). */
	public static Vec3 groundOf(UUID caster) {
		Charge state = CHARGES.get(caster);
		return state == null || state.pose == null ? null : state.pose.groundCentre();
	}

	/**
	 * The cast: everything stays where it was, holds, then goes away. Returns where the projectiles start if the back element
	 * launches them (third person), in launch order, otherwise an empty list.
	 */
	public static List<Vec3> release(UUID caster, RuneRing ground, BackElement back) {
		Charge state = CHARGES.remove(caster);
		if (state == null || state.pose == null) {
			return List.of();
		}
		Pose pose = state.pose;
		double now = FxScene.now();
		double holdBack = back == null ? 0.0 : back.holdTicks();
		double unwriteBack = back == null ? 0.0 : back.unwriteTicks();
		double end = Math.max(HOLD_TICKS + UNWRITE_TICKS, holdBack + unwriteBack);
		FxScene.add(d -> {
			double t = d.time - now;
			if (t > end) {
				return false;
			}
			Pose moved = new Pose(pose.groundCentre(), pose.groundRadius(), pose.body(), pose.charge(), pose.ticks() + t);
			double groundUnwrite = Math.max(0.0, (t - HOLD_TICKS) / UNWRITE_TICKS);
			double backUnwrite = Math.max(0.0, (t - holdBack) / unwriteBack);
			drawGround(d, ground, moved, Math.min(1.0, groundUnwrite), 1.0);
			drawBack(d, back, moved, Math.min(1.0, backUnwrite), t, 1.0);
			return true;
		});
		return back != null && pose.body() != null ? back.launchPoints(pose.body(), pose.charge()) : List.of();
	}

	private static void drawPose(FxDraw d, RuneRing ground, BackElement back, Pose pose, double unwrite, double strength) {
		drawGround(d, ground, pose, unwrite, strength);
		drawBack(d, back, pose, unwrite, -1.0, strength);
	}

	private static void drawGround(FxDraw d, RuneRing ground, Pose pose, double unwrite, double strength) {
		if (pose.groundCentre() != null && unwrite < 1.0) {
			ground.draw(d, pose.groundCentre(), EAST, NORTH, pose.groundRadius(), pose.ticks(), unwrite, strength, true);
		}
	}

	private static void drawBack(FxDraw d, BackElement back, Pose pose, double unwrite, double since, double strength) {
		if (back != null && pose.body() != null && unwrite < 1.0) {
			back.draw(d, pose.body(), pose.charge(), pose.ticks(), unwrite, since, strength);
		}
	}

	/** Top of the block under a point, looking down at most 4 blocks, or null. */
	private static Double groundBelow(Vec3 from) {
		Minecraft client = Minecraft.getInstance();
		BlockHitResult hit = client.level.clip(new ClipContext(from, from.add(0.0, -GROUND_REACH, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : null;
	}
}
