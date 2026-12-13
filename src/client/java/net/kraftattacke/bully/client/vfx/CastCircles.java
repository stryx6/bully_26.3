package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The two circles every spell casts with, anchored here once for all spells:
 * <ul>
 * <li>the ground circle lies flat on the block under the caster's feet, found by a ray down (at most 4 blocks) when the charge begins.
 * It follows the caster on X and Z only, snapped to the ground, and stays where it is when the caster jumps or falls. With no ground
 * in range there is none;</li>
 * <li>the back circle stands upright behind the caster's back, a little above the head, and turns with the body yaw (not the head),
 * interpolated with the partial tick. It is never drawn in first person.</li>
 * </ul>
 * A spell only passes its own RuneRing (its own SealDesign) and its sizes.
 */
public final class CastCircles {
	private static final double GROUND_REACH = 4.0;
	private static final double HOLD_TICKS = 10.0;
	private static final double UNWRITE_TICKS = 12.0;
	private static final double BACK_HEIGHT = 2.15;
	private static final double BACK_DISTANCE = 0.95;
	private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
	/** The picture on the ground reads with north (-z) up. */
	private static final Vec3 EAST = new Vec3(1.0, 0.0, 0.0);
	private static final Vec3 NORTH = new Vec3(0.0, 0.0, -1.0);

	/** Where the circles stood on the last frame of the charge. A null centre means the circle is not there. */
	private record Pose(Vec3 groundCentre, double groundRadius, Vec3 backCentre, Vec3 backRight, double backRadius, double ticks) {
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
	public static void charging(AbstractClientPlayer player, RuneRing ring, double groundRadius, double backRadius, float partialTick, boolean firstPerson, double fullTicks) {
		double ticks = player.getTicksUsingItem() + partialTick;
		double charge = Math.min(1.0, ticks / fullTicks);
		Charge state = CHARGES.computeIfAbsent(player.getUUID(), id -> new Charge());
		Vec3 feet = player.getPosition(partialTick);
		if (ticks < state.lastTicks - 1.0 || state.lastTicks < 0.0) {
			state.groundY = groundBelow(feet.add(0.0, 0.3, 0.0));
		}
		state.lastTicks = ticks;

		double scale = 0.8 + 0.2 * charge;
		double strength = 0.7 + 0.3 * charge;
		Vec3 groundCentre = null;
		if (state.groundY != null) {
			Double y = groundBelow(new Vec3(feet.x, state.groundY + 1.2, feet.z));
			if (y != null) {
				state.groundY = y;
				groundCentre = new Vec3(feet.x, y + 0.02, feet.z);
			}
		}
		Vec3 backCentre = null, backRight = null;
		if (!firstPerson) {
			float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot);
			double rad = Math.toRadians(yaw);
			Vec3 forward = new Vec3(-Math.sin(rad), 0.0, Math.cos(rad));
			backCentre = feet.add(0.0, BACK_HEIGHT, 0.0).subtract(forward.scale(BACK_DISTANCE));
			backRight = forward.cross(UP).normalize();
		}
		Pose pose = new Pose(groundCentre, groundRadius * scale, backCentre, backRight, backRadius * scale, ticks);
		state.pose = pose;
		FxScene.addThisFrame(d -> {
			drawPose(d, ring, pose, 0.0, strength);
			double ready = ticks - fullTicks;
			if (ready >= 0.0 && ready < 8.0) {
				// full charge: the circles ring out
				double f = 1.0 - ready / 8.0;
				if (pose.groundCentre() != null) {
					d.glow(pose.groundCentre().add(0.0, 0.1, 0.0), pose.groundRadius() * 1.2, ring.design().colors().outerGlow(), 1.6 * f);
				}
				if (pose.backCentre() != null) {
					d.glow(pose.backCentre(), pose.backRadius() * 1.4, ring.design().colors().outerGlow(), 1.6 * f);
					d.star(pose.backCentre(), pose.backRadius() * 1.3 * f, 0.4, FxPalette.WHITE, f);
				}
			}
			return true;
		});
	}

	/** The cast: the circles stay where they were, hold, then unwrite. */
	public static void release(UUID caster, RuneRing ring) {
		Charge state = CHARGES.remove(caster);
		if (state == null || state.pose == null) {
			return;
		}
		Pose pose = state.pose;
		double now = FxScene.now();
		FxScene.add(d -> {
			double t = d.time - now;
			if (t > HOLD_TICKS + UNWRITE_TICKS) {
				return false;
			}
			drawPose(d, ring, new Pose(pose.groundCentre(), pose.groundRadius(), pose.backCentre(), pose.backRight(), pose.backRadius(), pose.ticks() + t),
					Math.max(0.0, (t - HOLD_TICKS) / UNWRITE_TICKS), 1.0);
			return true;
		});
	}

	private static void drawPose(FxDraw d, RuneRing ring, Pose pose, double unwrite, double strength) {
		if (pose.groundCentre() != null) {
			ring.draw(d, pose.groundCentre(), EAST, NORTH, pose.groundRadius(), pose.ticks(), unwrite, strength);
		}
		if (pose.backCentre() != null) {
			ring.draw(d, pose.backCentre(), pose.backRight(), UP, pose.backRadius(), pose.ticks(), unwrite, strength);
		}
	}

	/** Top of the block under a point, looking down at most 4 blocks, or null. */
	private static Double groundBelow(Vec3 from) {
		Minecraft client = Minecraft.getInstance();
		BlockHitResult hit = client.level.clip(new ClipContext(from, from.add(0.0, -GROUND_REACH, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : null;
	}
}
