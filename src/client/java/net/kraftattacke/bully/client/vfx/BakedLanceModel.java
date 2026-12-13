package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The Ember Lance model (LanceMesh) drawn full bright along the flight direction. The solid parts go on the SOLID layer, opaque and
 * writing depth so the cubes hide each other correctly; the flame sheath goes on the body layer, translucent. A plane through `tail`
 * cuts the model off behind it, which is how a lance pushes out of a portal or leaves the wand: only the part past the plane is drawn.
 */
public final class BakedLanceModel implements LanceModel {
	private static final FxTexture TEXTURE = new ResourceFxTexture(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/ember_lance.png"));
	/** The scale of the model in the editor is 1; this is how big a full size lance is in blocks per pixel. */
	private static final double BLOCKS_PER_PIXEL = 1.0 / 16.0;
	/** halfWidth of the plain lance (LanceBeam.HALF_WIDTH), so a bigger lance means a bigger model. */
	private static final double REFERENCE_HALF_WIDTH = 0.55;
	/** Where the tip is in the model, in pixels along -z. */
	private static final double TIP = -28.0;

	@Override
	public void draw(FxDraw d, Vec3 tail, Vec3 tip, double halfWidth, float u0, double alpha, int tint, double lightAlpha, int lightRgb) {
		Vec3 axis = tip.subtract(tail);
		Vec3 dir = axis.lengthSqr() < 1.0E-6 ? null : axis.normalize();
		if (dir == null) {
			return;
		}
		Vec3 right = dir.cross(new Vec3(0.0, 1.0, 0.0));
		right = right.lengthSqr() < 1.0E-4 ? dir.cross(new Vec3(1.0, 0.0, 0.0)) : right;
		right = right.normalize();
		Vec3 up = right.cross(dir).normalize();
		double scale = BLOCKS_PER_PIXEL * halfWidth / REFERENCE_HALF_WIDTH;
		for (LanceMesh.Quad quad : LanceMesh.SOLID) {
			emit(d, Layer.SOLID, quad, tip, dir, right, up, scale, tail, alpha);
		}
		for (LanceMesh.Quad quad : LanceMesh.FLAME) {
			emit(d, Layer.BODY, quad, tip, dir, right, up, scale, tail, alpha);
		}
		// a little light on top of the flame, never in place of the model
		d.glow(tip.subtract(dir.scale(LanceMesh.LENGTH_PIXELS * 0.3 * scale)), 1.0 * halfWidth / REFERENCE_HALF_WIDTH, lightRgb, 0.35 * lightAlpha);
	}

	/** Puts a model quad into the world (tip at `tip`, model -z along dir), cut off behind the plane through `tail`. */
	private void emit(FxDraw d, Layer layer, LanceMesh.Quad quad, Vec3 tip, Vec3 dir, Vec3 right, Vec3 up, double scale, Vec3 tail, double alpha) {
		List<double[]> polygon = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			double[] c = quad.corners()[i];
			Vec3 world = tip.add(right.scale(c[0] * scale)).add(up.scale(c[1] * scale)).add(dir.scale(-(c[2] - TIP) * scale));
			polygon.add(new double[] {world.x, world.y, world.z, quad.uvs()[i][0], quad.uvs()[i][1]});
		}
		polygon = clip(polygon, tail, dir);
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
				uvs[k] = new float[] {(float) corners[k][3] / LanceMesh.TEXTURE_WIDTH, (float) corners[k][4] / LanceMesh.TEXTURE_HEIGHT};
			}
			d.texturedQuad(layer, TEXTURE, points, uvs, layer == Layer.SOLID ? 1.0 : alpha);
		}
	}

	/** Sutherland-Hodgman against the half space in front of the plane through `plane` with normal dir. */
	private static List<double[]> clip(List<double[]> polygon, Vec3 plane, Vec3 dir) {
		List<double[]> out = new ArrayList<>();
		for (int i = 0; i < polygon.size(); i++) {
			double[] a = polygon.get(i), b = polygon.get((i + 1) % polygon.size());
			double da = side(a, plane, dir), db = side(b, plane, dir);
			if (da >= 0.0) {
				out.add(a);
			}
			if ((da >= 0.0) != (db >= 0.0)) {
				double t = da / (da - db);
				double[] cut = new double[5];
				for (int k = 0; k < 5; k++) {
					cut[k] = a[k] + (b[k] - a[k]) * t;
				}
				out.add(cut);
			}
		}
		return out;
	}

	private static double side(double[] p, Vec3 plane, Vec3 dir) {
		return (p[0] - plane.x) * dir.x + (p[1] - plane.y) * dir.y + (p[2] - plane.z) * dir.z;
	}
}
