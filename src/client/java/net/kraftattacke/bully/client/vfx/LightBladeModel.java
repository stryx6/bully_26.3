package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the light sword (LightBladeMesh) anywhere: the blade circle, the cage, the blade storm and the Judgment sword. Full bright
 * like the lance, solid while it is whole and translucent while it fades in or out, with a soft glow along it. The fallen texture has
 * crimson edges for phase 3.
 */
public final class LightBladeModel {
	private static final FxTexture LIGHT = texture("light_blade"), FALLEN = texture("light_blade_fallen");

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
	 * @param span   which way the crossguard points; any direction not along the blade will do
	 * @param length pommel to tip in blocks
	 * @param widen  1 for the true proportions, more makes the blade, the guard and the thickness fatter without making it longer
	 * @param cut    only the part of the sword on the tip side of the plane through this point is drawn; null draws all of it
	 */
	public static void draw(FxDraw d, Vec3 tip, Vec3 along, Vec3 span, double length, double widen, Vec3 cut, double alpha, boolean fallen) {
		if (alpha <= 0.01) {
			return;
		}
		Vec3 right = span.subtract(along.scale(span.dot(along)));
		right = right.lengthSqr() < 1.0E-4 ? along.cross(new Vec3(1.0, 0.0, 0.0)) : right;
		right = right.normalize();
		Vec3 up = right.cross(along).normalize();
		double scale = length / LightBladeMesh.LENGTH_PIXELS;
		Layer layer = alpha >= 0.99 ? Layer.SOLID : Layer.BODY;
		FxTexture texture = fallen ? FALLEN : LIGHT;
		for (LanceMesh.Quad quad : LightBladeMesh.QUADS) {
			emit(d, layer, texture, quad, tip, along, right.scale(widen), up.scale(widen), scale, cut, alpha);
		}
		// soft light along the blade and round the guard, never in place of the model
		Vec3 pommel = tip.subtract(along.scale(length));
		Vec3 guard = tip.subtract(along.scale(length * 0.66));
		d.streak(tip.subtract(along.scale(length * 0.62)), tip, 0.35 * scale * 16.0 * widen, fallen ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_GOLD, 0.35 * alpha);
		d.glow(guard, length * 0.35 * Math.sqrt(widen), fallen ? FxPalette.LANCE_ORANGE : FxPalette.LANCE_PALE, 0.4 * alpha);
		d.glow(pommel, length * 0.1, FxPalette.LANCE_GOLD, 0.25 * alpha);
	}

	private static void emit(FxDraw d, Layer layer, FxTexture texture, LanceMesh.Quad quad, Vec3 tip, Vec3 along, Vec3 right, Vec3 up, double scale, Vec3 cut, double alpha) {
		List<double[]> polygon = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			double[] c = quad.corners()[i];
			Vec3 world = tip.add(right.scale(c[0] * scale)).add(up.scale(c[1] * scale)).add(along.scale(-(c[2] - LightBladeMesh.TIP) * scale));
			polygon.add(new double[] {world.x, world.y, world.z, quad.uvs()[i][0], quad.uvs()[i][1]});
		}
		if (cut != null) {
			polygon = BakedLanceModel.clip(polygon, cut, along);
		}
		if (polygon.size() < 3) {
			return;
		}
		// the polygon is convex: a fan of quads from its first corner
		for (int i = 1; i + 1 < polygon.size(); i += 2) {
			int third = Math.min(i + 2, polygon.size() - 1);
			double[][] corners = {polygon.get(0), polygon.get(i), polygon.get(i + 1), polygon.get(third)};
			Vec3[] points = new Vec3[4];
			float[][] uvs = new float[4][];
			for (int k = 0; k < 4; k++) {
				points[k] = new Vec3(corners[k][0], corners[k][1], corners[k][2]);
				uvs[k] = new float[] {(float) corners[k][3] / LightBladeMesh.TEXTURE_WIDTH, (float) corners[k][4] / LightBladeMesh.TEXTURE_HEIGHT};
			}
			d.texturedQuad(layer, texture, points, uvs, alpha);
		}
	}
}
