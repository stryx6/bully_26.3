package net.kraftattacke.bully.client.vfx;

import net.minecraft.world.phys.Vec3;

/**
 * How one lance is drawn, wherever it is: flying as the projectile (LanceBeam) or hanging out of a portal (SpearFan). Both call
 * LanceModel.current() and nothing else, so the picture of the lance is replaced in one place. The glow, flame wake and embers
 * are drawn around it by the callers.
 * <p>
 * The lance is the baked Ember Lance model (BakedLanceModel). PLACEHOLDER is the old painted sprite, kept as a fallback; swap with use().
 */
public interface LanceModel {
	/**
	 * @param tail      the back end of the visible lance
	 * @param tip       the point
	 * @param halfWidth half the width of the full-size lance in blocks
	 * @param u0        0 for the whole lance, more when only the front part is out of a portal (1 - visible length / full length)
	 */
	void draw(FxDraw d, Vec3 tail, Vec3 tip, double halfWidth, float u0, double alpha, int tint, double lightAlpha, int lightRgb);

	LanceModel PLACEHOLDER = (d, tail, tip, halfWidth, u0, alpha, tint, lightAlpha, lightRgb) ->
			d.spear(tail, tip, halfWidth, u0, tint, alpha, lightRgb, lightAlpha);

	static LanceModel current() {
		return Holder.model;
	}

	static void use(LanceModel model) {
		Holder.model = model;
	}

	final class Holder {
		private static LanceModel model = new BakedLanceModel();

		private Holder() {
		}
	}
}
