package net.kraftattacke.bully.client.vfx;

import java.util.UUID;
import java.util.function.Supplier;

import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Life Bloom on the shared effect layer: a green ground circle and a blossom seal with a halo of leaves build while the wand charges, a
 * seed leaves the wand tip, and where it lands the circle blooms open, flowers come up and petals rise. Healing, damage and timing stay
 * with the server, which waits for the seed to land; this only listens to the payloads it sends.
 */
public final class LifeBloom {
	private static final RuneRing RING = new RuneRing(BloomGroundSeal.INSTANCE);
	private static final BloomBack BACK = new BloomBack();

	private LifeBloom() {
	}

	/** Every frame while a player holds the charge: the ground circle and the blossom behind the back. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// the ground circle is 4.2 blocks across
		CastCircles.charging(player, RING, BACK, 2.1, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/** The cast: the circles hold and go, and the seed flies from the wand tip to the spot the bloom opens at. */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 serverOrigin, Vec3 target) {
		CastCircles.release(caster, RING, BACK);
		// the same flight time the server waits before the heal lands
		double flight = MagicWandItem.emberFlightTicks(serverOrigin, target);
		Double ground = groundBelow(target);
		Vec3 end = new Vec3(target.x, ground != null ? ground + 0.25 : target.y, target.z);
		FxScene.add(new BloomSeed(tip, end, FxScene.now(), flight));
	}

	/** Sent with the cast: the bloom the seed will open at pos, for zoneTicks if it leaves a zone. origin is where the seed started. */
	private static void field(Vec3 pos, Vec3 origin, double radius, int zoneTicks) {
		Double ground = groundBelow(pos);
		if (ground == null) {
			return;
		}
		double flight = MagicWandItem.emberFlightTicks(origin, pos);
		FxScene.add(new BloomField(new Vec3(pos.x, ground, pos.z), radius, zoneTicks, FxScene.now() + flight));
	}

	/** The effect payloads of this spell; true when the kind is one of ours. */
	public static boolean handle(String kind, Vec3 pos, Vec3 pos2, double radius, int duration) {
		switch (kind) {
			case "bloom" -> field(pos, pos2, radius, duration);
			case "petals" -> BloomEntity.petals(pos, radius);
			case "vines" -> BloomEntity.vines(pos, radius, duration);
			case "ix_bloom" -> {
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** Top of the block under a point, looking down at most 6 blocks from just above it, or null. */
	private static Double groundBelow(Vec3 pos) {
		Minecraft client = Minecraft.getInstance();
		Vec3 above = pos.add(0.0, 0.6, 0.0);
		BlockHitResult hit = client.level.clip(new ClipContext(above, above.add(0.0, -6.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : null;
	}
}
