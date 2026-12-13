package net.kraftattacke.bully.client.vfx;

import java.util.List;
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

	private static final RuneRing RING = new RuneRing(EmberGroundSeal.INSTANCE);
	/** The fan of spears behind the caster; the ring is only the ground circle. */
	private static final SpearFan FAN = new SpearFan(MagicWandItem.fullChargeTicks());

	/** Every frame while a player holds the charge: the ground circle and the back circle, built up by the ticks held. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// the ground circle is 2.8 blocks across
		CastCircles.charging(player, RING, FAN, 1.4, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/** Ticks between one spear leaving and the next. */
	public static final double STAGGER = 1.5;
	/**
	 * The cast: every spear that is out launches, the middle one first, one STAGGER after another, each on its own arc to the aim point.
	 * In first person there is no fan and the single spear leaves the wand. The server lands the damage when the first spear arrives.
	 */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 serverOrigin, Vec3 impact, float charge) {
		double now = FxScene.now();
		boolean decisive = charge >= DECISIVE_CHARGE;
		// the same flight time the server waits before the damage lands
		double flight = MagicWandItem.emberFlightTicks(serverOrigin, impact);
		List<Vec3> launches = CastCircles.release(caster, RING, FAN);
		double ground = groundUnder(impact);
		double size = (0.8 + 0.5 * charge) * (decisive ? 1.3 : 1.0);
		if (launches.isEmpty()) {
			FxScene.add(new LanceBeam(tip, impact, now, flight, decisive, 0.0, 0.0, 0.0));
			FxScene.add(new ImpactBurst(impact, ground, size, now + flight, decisive, false));
			return;
		}
		for (int k = 0; k < launches.size(); k++) {
			Vec3 from = launches.get(k);
			int fan = SpearFan.fanIndex(charge, k) - 2;
			double start = now + k * STAGGER;
			FxScene.add(new LanceBeam(() -> from, impact, start, flight, decisive && k == 0, SpearFan.OUT, 0.5 + 0.25 * Math.abs(fan), fan * 0.45));
			// the others strike a little round the aim point
			Vec3 spot = impact.add(fan * 0.25, 0.0, (k % 2 == 0 ? 1 : -1) * 0.2 * k);
			FxScene.add(new ImpactBurst(spot, ground, k == 0 ? size : size * 0.6, start + flight, decisive && k == 0, k > 0));
		}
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
