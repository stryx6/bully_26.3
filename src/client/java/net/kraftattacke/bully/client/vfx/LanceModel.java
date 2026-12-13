package net.kraftattacke.bully.client.vfx;

import net.minecraft.world.phys.Vec3;

/**
 * How one lance is drawn, wherever it is: flying as the projectile (LanceBeam) or hanging out of a portal (SpearFan). Both call
 * LanceModel.current() and nothing else, so the picture of the lance is replaced in one place. The glow, flame wake and embers
 * are drawn around it by the callers.
 * <p>
 * Today the placeholder is the painted 2D sprite (SpriteLanceModel). To use a baked entity model instead, write a LanceModel that
 * submits the model (full bright, emissive texture, turned along tail -> tip) and set it with use(). Entity models are submitted in the
 * level's submit pass, not in this layer's own pass, so a real model has to settle its draw order against the effect layers there.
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
		private static LanceModel model = PLACEHOLDER;

		private Holder() {
		}
	}
}
