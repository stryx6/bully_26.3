package net.kraftattacke.bully.client.attack;

import java.util.HashMap;
import java.util.Map;

import net.kraftattacke.bully.client.vfx.BossMeleeFx;
import net.minecraft.world.phys.Vec3;

/**
 * Times the scythe melee of the Fallen Seraph on the playing clip (strike ticks from .claude/reference/boss_timing_table.md) and hands the blade
 * positions to BossMeleeFx, which draws the arc behind the scythe and the crescent of each strike on the shared effect layer.
 */
public final class SeraphMeleeFx {
	/** Clip -> strike ticks. */
	private static final Map<String, int[]> STRIKES = Map.of("combo_a", new int[] {19}, "combo_b", new int[] {22}, "combo_c", new int[] {16, 20},
			"wing_sweep", new int[] {17});
	/** The arc is recorded from 6 ticks before a strike to 2 after. */
	private static final float WIND = 6.0F, FOLLOW = 2.0F;

	/** Per boss: the clip we saw last and its tick, the blade position of the last frame. */
	private static final class Boss {
		String clip;
		float lastT = -1;
		Vec3 lastTip;
	}

	private static final Map<Integer, Boss> BOSSES = new HashMap<>();

	private SeraphMeleeFx() {
	}

	/** True when a strike tick of the clip lies in (from, to]. */
	public static boolean struck(String clip, float from, float to) {
		for (int s : STRIKES.get(clip)) {
			if (from < s && to >= s) {
				return true;
			}
		}
		return false;
	}

	/** The melee clip that started last among the playing ones, as {name, tick}; null if none plays. */
	public static Object[] currentClip(Map<String, net.minecraft.world.entity.AnimationState> animations, float ageInTicks) {
		String best = null;
		float bestT = Float.MAX_VALUE;
		for (String name : STRIKES.keySet()) {
			net.minecraft.world.entity.AnimationState st = animations.get(name);
			if (st != null && st.isStarted()) {
				float t = st.getTimeInMillis(ageInTicks) / 50.0F;
				if (t >= 0 && t < bestT) {
					best = name;
					bestT = t;
				}
			}
		}
		return best == null ? null : new Object[] {best, bestT};
	}

	/** Called every frame with the world positions of the scythe tip and the scythe bone (grip). */
	public static void track(int id, float now, String clip, float clipT, Vec3 tip, Vec3 grip, Vec3 chest) {
		Boss b = BOSSES.computeIfAbsent(id, k -> new Boss());
		if (clip == null) {
			b.clip = null;
			b.lastT = -1;
			b.lastTip = tip;
			return;
		}
		BossMeleeFx.tip(id, tip);
		if (!clip.equals(b.clip) || clipT < b.lastT) { // new clip (or restarted): no strikes from before this frame
			b.clip = clip;
			b.lastT = clipT;
		}
		Vec3 along = grip.subtract(tip);
		double len = along.length();
		Vec3 heel = len < 1e-3 ? tip : tip.add(along.scale(Math.min(1.5, len * 0.55) / len)); // the blade part of the scythe
		for (int s : STRIKES.get(clip)) {
			if (clipT >= s - WIND && clipT <= s + FOLLOW && (b.lastTip == null || b.lastTip.distanceToSqr(tip) > 0.0025)) {
				BossMeleeFx.trail(id, tip, heel);
			}
			if (b.lastT < s && clipT >= s && clipT - s < 2.0F) { // the strike frame was crossed this frame
				Vec3 radial = tip.subtract(chest);
				double r = radial.length();
				Vec3 swing = b.lastTip != null ? tip.subtract(b.lastTip) : Vec3.ZERO;
				if (r > 0.3) {
					radial = radial.scale(1 / r);
					swing = swing.subtract(radial.scale(swing.dot(radial)));
					if (swing.lengthSqr() < 1e-5) {
						swing = radial.cross(new Vec3(0, 1, 0));
					}
					BossMeleeFx.strike(id, chest, radial, swing.normalize(), r);
				}
			}
		}
		b.lastT = clipT;
		b.lastTip = tip;
	}
}
