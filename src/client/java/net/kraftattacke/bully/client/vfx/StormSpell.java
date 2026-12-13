package net.kraftattacke.bully.client.vfx;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Storm on the shared effect layer: a ground circle and three crackling seals build while the wand charges; on release the seals fire
 * bolts up into the cloud that grows over the target, and every bolt the server sends strikes the ground (StormStrike). Damage and
 * timing stay with the server, this only listens to the payloads it sends.
 */
public final class StormSpell {
	private static final RuneRing RING = new RuneRing(StormGroundSeal.INSTANCE);
	private static final StormSeals SEALS = new StormSeals(MagicWandItem.fullChargeTicks());
	/** Ticks between one seal's bolt and the next. */
	private static final double STAGGER = 1.0;
	private static final double DISCHARGE_TICKS = 6.0;

	private StormSpell() {
	}

	/** Every frame while a player holds the charge. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// the ground circle is 4.6 blocks across
		CastCircles.charging(player, RING, SEALS, 2.3, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/**
	 * The cast: the seals fire a bolt each, from where they hang up to the cloud. In first person there are no seals and one bolt leaves
	 * the wand tip.
	 */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 centre, float charge) {
		double now = FxScene.now();
		Vec3 sky = centre.add(0.0, StormCloud.HEIGHT + 1.0, 0.0);
		List<Vec3> launches = CastCircles.release(caster, RING, SEALS);
		if (launches.isEmpty()) {
			FxScene.add(new Discharge(tip, sky, now, 0));
			return;
		}
		for (int k = 0; k < launches.size(); k++) {
			Vec3 from = launches.get(k);
			FxScene.add(new Discharge(() -> from, sky, now + k * STAGGER, k));
		}
	}

	/** Handles the payload kinds Storm draws itself; false for any other kind. */
	public static boolean handle(String kind, Vec3 pos, float radius, int duration) {
		switch (kind) {
			case "storm_ring" -> FxScene.add(new StormCloud(pos, radius, FxScene.now(), duration));
			case "bolt" -> FxScene.add(new StormStrike(pos, Math.max(0.8, radius * 0.9), FxScene.now()));
			case "ix_storm" -> {
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/** One seal's bolt, thrown from the seal (or wand) up to the cloud: a bright flicker for a few ticks. */
	private record Discharge(Supplier<Vec3> from, Vec3 sky, double startedAt, int index) implements FxScene.Effect {
		@Override
		public boolean draw(FxDraw d) {
			double t = d.time - startedAt;
			if (t < 0.0) {
				return true;
			}
			if (t > DISCHARGE_TICKS) {
				return false;
			}
			Vec3 start = from.get();
			Vec3 end = sky.add(new Random(index * 77L).nextDouble() * 3.0 - 1.5, 0.0, new Random(index * 91L + 5).nextDouble() * 3.0 - 1.5);
			double fade = 1.0 - FxDraw.smooth((t - 2.0) / (DISCHARGE_TICKS - 2.0));
			double stutter = (long) t % 2 == 0 ? 1.0 : 0.6;
			StormBolt.draw(d, start, end, index * 131L + (long) (t / 1.5), 0.09, fade * stutter, 2);
			if (t < 3.0) {
				d.glow(start, 1.4, StormPalette.ELECTRIC, 2.0 * (1.0 - t / 3.0));
				d.star(start, 1.0 * (1.0 - t / 3.0), t, StormPalette.WHITE_HOT, 1.0 - t / 3.0);
			}
			return true;
		}
	}
}
