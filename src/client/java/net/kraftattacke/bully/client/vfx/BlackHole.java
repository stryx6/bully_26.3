package net.kraftattacke.bully.client.vfx;

import java.util.UUID;
import java.util.function.Supplier;

import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.kraftattacke.bully.item.MagicWandItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Black Hole on the shared effect layer: a ground circle and a small void behind the caster build while the wand charges, a thin thread
 * runs from the wand to the target, and the hole opens there. The server pulls from the first tick and flings when the duration is over;
 * the vortex runs on the duration the server sends, so the collapse and the fling land together.
 */
public final class BlackHole {
	/** Ticks the thread needs to reach the hole, and to fade once it has. */
	private static final double THREAD_RUN = 4.0;
	private static final double THREAD_FADE = 5.0;

	private static final RuneRing RING = new RuneRing(BlackHoleGroundSeal.INSTANCE);
	private static final BlackHoleBackRing BACK = new BlackHoleBackRing();

	private BlackHole() {
	}

	/** Every frame while a player holds the charge. */
	public static void charging(AbstractClientPlayer player, float partialTick, boolean firstPerson) {
		// the ground circle is 4.2 blocks across
		CastCircles.charging(player, RING, BACK, 2.1, partialTick, firstPerson, MagicWandItem.fullChargeTicks());
	}

	/** The cast: the circles hold and unwrite, a thread runs from the wand to the aim point. */
	public static void cast(UUID caster, Supplier<Vec3> tip, Vec3 end) {
		CastCircles.release(caster, RING, BACK);
		double started = FxScene.now();
		FxScene.add(d -> thread(d, d.time - started, tip.get(), end));
	}

	/** The hole itself, from the "hole" payload: where, how far it pulls, and for how many ticks. */
	public static void open(Vec3 centre, double radius, int duration) {
		FxScene.add(new BlackHoleVortex(centre, radius, duration, FxScene.now()));
	}

	private static boolean thread(FxDraw d, double t, Vec3 from, Vec3 to) {
		if (t > THREAD_RUN + THREAD_FADE) {
			return false;
		}
		double run = Math.min(1.0, t / THREAD_RUN);
		double fade = 1.0 - Math.max(0.0, (t - THREAD_RUN) / THREAD_FADE);
		Vec3 head = from.add(to.subtract(from).scale(run * run));
		Vec3 tail = from.add(to.subtract(from).scale(Math.max(0.0, run * run - 0.5)));
		d.ribbon(Layer.GLOW, Cell.CORE, tail, head, 0.03, 0.06, 5.0, 0.0, 0xD84CFF, 1.1 * fade, 0xF6EEFF, 1.6 * fade);
		d.glow(head, 0.5, 0xD84CFF, 0.9 * fade);
		return true;
	}
}
