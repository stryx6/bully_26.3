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
 * The pilot spell on the shared effect layer: a ground circle and a back circle build while the wand charges, the lance leaves the
 * wand tip, and where it lands the impact burst plays. Damage and timing stay with the server; this only listens to the payloads it sends.
 */
public final class EmberLance {
	/** Full charge is the decisive hit: gold, thicker, and impact frames. */
	private static final float DECISIVE_CHARGE = 0.98F;

	private static final RuneRing RING = new RuneRing(EmberSeal.INSTANCE);

	/** Every frame while a player holds the charge: the ground circle and the back circle, built up by the ticks held. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// 2.8 blocks across on the ground, 2 across behind the back
		CastCircles.charging(player, RING, 1.4, 1.0, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/** The cast: the lance leaves the wand, the circles stay where they stand and unwrite, the impact plays at the end of the flight. */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 impact, float charge) {
		double now = FxScene.now();
		boolean decisive = charge >= DECISIVE_CHARGE;
		// the bolt is drawn travelling for 8 to 10 ticks; the server's damage lands a few ticks earlier, only the picture is stretched
		double flight = 8.0 + Math.min(2.0, tip.get().distanceTo(impact) / 20.0);
		FxScene.add(new LanceBeam(tip, impact, now, flight, decisive));
		FxScene.add(new ImpactBurst(impact, groundUnder(impact), (0.8 + 0.5 * charge) * (decisive ? 1.3 : 1.0), now + flight, decisive));
		CastCircles.release(caster, RING);
	}

	private static double groundUnder(Vec3 pos) {
		Minecraft client = Minecraft.getInstance();
		Vec3 above = pos.add(0.0, 0.6, 0.0);
		BlockHitResult hit = client.level.clip(new ClipContext(above, above.add(0.0, -6.0, 0.0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, client.player));
		return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().y : pos.y - 0.8;
	}

	public static boolean isDecisive(float charge) {
		return charge >= DECISIVE_CHARGE;
	}
}
