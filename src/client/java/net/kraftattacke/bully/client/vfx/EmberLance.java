package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The pilot spell on the shared effect layer: a rune ring gathers at the wand tip while the wand charges, the lance leaves through it,
 * and where it lands the impact burst plays. Damage and timing stay with the server; this only listens to the payloads it sends.
 */
public final class EmberLance {
	/** Full charge is the decisive hit: gold, thicker, and impact frames. */
	private static final float DECISIVE_CHARGE = 0.98F;
	private static final double HOLD_TICKS = 5.0;
	private static final double UNWRITE_TICKS = 10.0;

	/** What the ring looked like on the last frame of the charge, so the cast can keep it standing. */
	private record Snapshot(Vec3 centre, Vec3 axis, double radius, double ticks) {
	}

	private static final Map<UUID, Snapshot> LAST_RING = new HashMap<>();
	private static LanceBeam lastLance;
	private static ImpactBurst lastBurst;

	private EmberLance() {
	}

	private static RuneRing ring() {
		return new RuneRing(
				new RuneRing.Tier(1.0, Cell.RUNES, 4, -0.25, FxPalette.EMBER_SOFT, FxPalette.EMBER, 2.0, 36.0, 58.0),
				new RuneRing.Tier(0.62, Cell.DASHES, 3, 0.4, FxPalette.EMBER_HOT, FxPalette.EMBER_SOFT, 14.0, 30.0, -44.0));
	}

	private static final RuneRing RING = ring();

	/** Every frame while a player holds the charge: the ring at the wand tip, built up by the ticks held. */
	public static void charging(AbstractClientPlayer player, Vec3 tip, float partialTick) {
		double ticks = player.getTicksUsingItem() + partialTick;
		Vec3 axis = player.getViewVector(partialTick).normalize();
		Vec3 centre = tip.add(axis.scale(0.3));
		double charge = Math.min(1.0, ticks / MagicWandItem.fullChargeTicks());
		double radius = 0.7 + 0.25 * charge;
		double strength = 0.6 + 0.4 * charge;
		LAST_RING.put(player.getUUID(), new Snapshot(centre, axis, radius, ticks));
		FxScene.addThisFrame(d -> {
			RING.draw(d, centre, axis, radius, ticks, 0.0, strength);
			double ready = ticks - MagicWandItem.fullChargeTicks();
			if (ready >= 0.0 && ready < 8.0) {
				// full charge: the ring rings out
				d.glow(centre, radius * 1.4, FxPalette.GOLD, 1.8 * (1.0 - ready / 8.0));
				d.star(centre, radius * 1.3 * (1.0 - ready / 8.0), 0.4, FxPalette.WHITE, 1.0 - ready / 8.0);
			}
			return true;
		});
	}

	/** The cast: the lance leaves, the ring flashes and then unwrites. */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 impact, float charge) {
		double now = FxScene.now();
		boolean decisive = charge >= DECISIVE_CHARGE;
		double flight = Math.max(2.0, Math.min(14.0, Math.ceil(tip.get().distanceTo(impact) / 3.5)));
		lastLance = new LanceBeam(tip, impact, now, flight, decisive);
		FxScene.add(lastLance);
		lastBurst = new ImpactBurst(impact, groundUnder(impact), (0.8 + 0.5 * charge) * (decisive ? 1.3 : 1.0), now + flight, decisive);
		FxScene.add(lastBurst);
		Snapshot snap = LAST_RING.remove(caster);
		if (snap != null) {
			FxScene.add(d -> {
				double t = d.time - now;
				if (t > HOLD_TICKS + UNWRITE_TICKS) {
					return false;
				}
				double unwrite = Math.max(0.0, (t - HOLD_TICKS) / UNWRITE_TICKS);
				if (t < 4.0) {
					d.glow(snap.centre(), snap.radius() * 1.2, decisive ? FxPalette.GOLD : FxPalette.EMBER, 1.6 * (1.0 - t / 4.0));
				}
				RING.draw(d, snap.centre(), snap.axis(), snap.radius(), snap.ticks() + t, unwrite, 1.0);
				return true;
			});
		}
	}

	/** The server's impact payload: delay is the bolt's flight time, the lance head and the burst are lined up with it. */
	public static void impact(int delay) {
		double now = FxScene.now();
		if (lastLance != null && Math.abs(lastLance.startedAt() - now) < 3.0) {
			lastLance.setFlight(delay);
			lastBurst.setStart(lastLance.startedAt() + delay);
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
