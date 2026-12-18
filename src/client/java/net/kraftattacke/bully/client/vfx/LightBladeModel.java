package net.kraftattacke.bully.client.vfx;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the light sword anywhere: the blade circle, the cage, the blade storm and the Judgment sword. It is one flat picture
 * (light_blade.png, point up) that turns around the blade's long axis to face the camera, so it is never seen edge-on. The picture is
 * opaque and crisp, a soft glow sits along it. The fallen texture is the cold, cracked steel version for phase 3.
 */
public final class LightBladeModel {
	private static final FxTexture LIGHT = texture("light_blade"), FALLEN = texture("light_blade_fallen");
	/** Width over height of the picture, crossguard to crossguard. */
	private static final double ASPECT = 53.0 / 363.0;

	private LightBladeModel() {
	}

	/** Phase 3 only: the boss colour is nearly black there (phase 2 is dark grey and keeps the plain gold blades). */
	public static boolean isFallen(int phaseColor) {
		return Math.max((phaseColor >> 16) & 255, Math.max((phaseColor >> 8) & 255, phaseColor & 255)) < 0x30;
	}

	private static FxTexture texture(String name) {
		return new ResourceFxTexture(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/" + name + ".png"));
	}

	/**
	 * @param tip    the point of the sword
	 * @param along  unit vector from the pommel to the tip
	 * @param length pommel to tip in blocks
	 * @param cut    only the part of the sword on the tip side of the plane through this point is drawn; null draws all of it
	 */
	public static void draw(FxDraw d, Vec3 tip, Vec3 along, double length, Vec3 cut, double alpha, boolean fallen) {
		if (alpha <= 0.01) {
			return;
		}
		double shown = cut == null ? length : Math.min(length, tip.subtract(cut).dot(along));
		if (shown <= 0.01) {
			return;
		}
		Vec3 end = tip.subtract(along.scale(shown));
		Vec3 half = d.sideOf(along, tip.add(end).scale(0.5), length * ASPECT * 0.5);
		float bottom = (float) (shown / length);
		// BODY blends and the picture's empty texels are fully transparent, so only the sword itself shows
		d.texturedQuad(Layer.BODY, fallen ? FALLEN : LIGHT, new Vec3[] {tip.subtract(half), tip.add(half), end.add(half), end.subtract(half)},
				new float[][] {{0.0F, 0.0F}, {1.0F, 0.0F}, {1.0F, bottom}, {0.0F, bottom}}, alpha);
		// soft light along the blade and round the guard, never in place of the picture
		Vec3 pommel = tip.subtract(along.scale(length));
		Vec3 guard = tip.subtract(along.scale(length * 0.83));
		d.glow(guard, length * 0.2, fallen ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_PALE, 0.3 * alpha);
		d.glow(pommel, length * 0.06, FxPalette.LANCE_GOLD, 0.25 * alpha);
	}
}
