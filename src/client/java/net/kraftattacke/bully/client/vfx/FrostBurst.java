package net.kraftattacke.bully.client.vfx;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Frost Burst on the shared effect layer: a ground circle and a frost seal with ice crystals build while the wand charges, the crystals
 * leave the seal, and where the first one lands the burst plays and the frost field grows. Damage and timing stay with the server; this
 * only listens to the payloads it sends.
 */
public final class FrostBurst {
	/** Full charge is the decisive cast: a white flash on landing. */
	private static final float DECISIVE_CHARGE = 0.98F;
	/** Ticks between one crystal leaving and the next. */
	public static final double STAGGER = 1.5;

	private static final RuneRing RING = new RuneRing(FrostGroundSeal.INSTANCE);
	private static final FrostCrown CROWN = new FrostCrown(MagicWandItem.fullChargeTicks());

	/** Where and when the last shard lands, so the frost field payload that follows starts on the same tick. */
	private static Vec3 landingPoint;
	private static double landingTime;

	private FrostBurst() {
	}

	/** Every frame while a player holds the charge: the ground circle and the frost seal, built up by the ticks held. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// the ground circle is 4.4 blocks across
		CastCircles.charging(player, RING, CROWN, 2.2, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/**
	 * The cast: every crystal that is out launches, the middle one first, one STAGGER after another, each on its own arc to the aim
	 * point. In first person there is no seal and a single crystal leaves the wand. The server lands the damage when the first one arrives.
	 */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 serverOrigin, Vec3 impact, float charge) {
		double now = FxScene.now();
		boolean decisive = charge >= DECISIVE_CHARGE;
		// the same flight time the server waits before the damage lands
		double flight = MagicWandItem.emberFlightTicks(serverOrigin, impact);
		double radius = MagicWandItem.frostRadius(charge);
		List<Vec3> launches = CastCircles.release(caster, RING, CROWN);
		landingPoint = impact;
		landingTime = now + flight;
		if (launches.isEmpty()) {
			FxScene.add(new FrostBolt(tip, impact, now, flight, 1.0, 0.0, 0.0));
			FxScene.add(new FrostImpact(impact, impact.y, radius, now + flight, decisive, false));
			return;
		}
		for (int k = 0; k < launches.size(); k++) {
			Vec3 from = launches.get(k);
			int index = FrostCrown.crystalIndex(k);
			double start = now + k * STAGGER;
			FxScene.add(new FrostBolt(() -> from, impact, start, flight, 1.0, index == 0 ? 0.3 : 0.6, (index - 3) * 0.2));
			// the others strike a little round the aim point
			Vec3 spot = impact.add((index - 3) * 0.3, 0.0, (k % 2 == 0 ? 1 : -1) * 0.25 * k);
			FxScene.add(new FrostImpact(spot, impact.y, radius, start + flight, decisive && k == 0, k > 0));
		}
	}

	/** The frost field, from the server's "frost" payload: it begins in the tick the last cast landed, or now if there was none. */
	public static void field(Vec3 pos, double radius, int duration) {
		double start = landingPoint != null && landingPoint.distanceTo(pos) < 1.5 ? landingTime : FxScene.now();
		FxScene.add(new FrostField(pos, pos.y, radius, start, duration));
	}
}
