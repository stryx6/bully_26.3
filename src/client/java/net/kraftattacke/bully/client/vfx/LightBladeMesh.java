package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;

import net.kraftattacke.bully.client.vfx.LanceMesh.Cube;
import net.kraftattacke.bully.client.vfx.LanceMesh.Quad;

/**
 * The light sword of Vaelith's blade attacks, built from boxes the same way as the Ember Lance (LanceMesh). Pixels, 16 to a block,
 * the tip points along -z at z = -30 and the pommel ends at z = 9.5. A slim double edged blade with a bright fuller, a crossguard whose
 * ends sweep forward like folded wings, a short grip and a pommel. Every material is one 8 x 8 tile of light_blade.png (64 x 32).
 */
public final class LightBladeMesh {
	public static final float TEXTURE_WIDTH = 64.0F;
	public static final float TEXTURE_HEIGHT = 32.0F;
	/** Pixels from the tip to the pommel. */
	public static final double LENGTH_PIXELS = 39.5;
	/** Where the tip is in the model, along -z. */
	public static final double TIP = -30.0;

	private static final int EDGE = 0, BODY = 1, GUARD = 2, GRIP = 3, POMMEL = 4, RIDGE = 5, WING = 6;

	/** Every quad of the sword. */
	public static final List<Quad> QUADS = bake();

	private LightBladeMesh() {
	}

	private static List<Quad> bake() {
		List<Cube> cubes = new ArrayList<>();
		// the blade, tip first: a stepped taper, a thin edge on both sides of a pale body
		box(cubes, 0.3, 0.3, -30.0, -27.0, EDGE);
		box(cubes, 0.5, 0.4, -27.0, -23.0, BODY);
		box(cubes, 0.9, 0.5, -23.0, -17.0, BODY);
		box(cubes, 1.2, 0.55, -17.0, -5.0, BODY);
		for (int side = -1; side <= 1; side += 2) {
			sideBox(cubes, side, 0.5, 0.9, 0.25, -27.0, -23.0, EDGE);
			sideBox(cubes, side, 0.9, 1.3, 0.25, -23.0, -17.0, EDGE);
			sideBox(cubes, side, 1.2, 1.7, 0.25, -17.0, -5.0, EDGE);
		}
		// the fuller: a raised white line down the middle
		box(cubes, 0.4, 0.8, -23.0, -6.0, RIDGE);
		// the guard: a block in the middle and a wing on each side, every step reaching further out and further toward the tip
		box(cubes, 2.2, 1.0, -5.5, -2.5, GUARD);
		for (int side = -1; side <= 1; side += 2) {
			sideBox(cubes, side, 2.2, 5.0, 0.8, -5.5, -2.5, GUARD);
			sideBox(cubes, side, 5.0, 7.2, 0.7, -7.0, -3.0, WING);
			sideBox(cubes, side, 7.2, 8.8, 0.6, -9.0, -4.0, WING);
			sideBox(cubes, side, 8.8, 9.6, 0.45, -10.5, -5.0, EDGE);
		}
		// grip and pommel
		box(cubes, 0.75, 0.75, -2.5, 5.0, GRIP);
		box(cubes, 1.3, 1.3, 5.0, 7.5, POMMEL);
		box(cubes, 0.7, 0.7, 7.5, 9.5, POMMEL);

		List<Quad> quads = new ArrayList<>();
		for (Cube c : cubes) {
			for (int face = 0; face < 6; face++) {
				quads.add(LanceMesh.quad(c, face));
			}
		}
		return quads;
	}

	/** A box centred on the blade axis, halfWidth to each side (x) and halfThick up and down (y). */
	private static void box(List<Cube> cubes, double halfWidth, double halfThick, double z0, double z1, int tile) {
		cubes.add(cube(-halfWidth, -halfThick, z0, halfWidth, halfThick, z1, tile));
	}

	/** A box from x0 to x1 on one side (side = 1 or -1) of the axis. */
	private static void sideBox(List<Cube> cubes, int side, double x0, double x1, double halfThick, double z0, double z1, int tile) {
		double a = side * x0, b = side * x1;
		cubes.add(cube(Math.min(a, b), -halfThick, z0, Math.max(a, b), halfThick, z1, tile));
	}

	private static Cube cube(double fx, double fy, double fz, double tx, double ty, double tz, int tile) {
		float u = (tile % 8) * 8.0F, v = (tile / 8) * 8.0F;
		float[] face = {u, v, u + 8.0F, v + 8.0F, 0.0F};
		return new Cube(fx, fy, fz, tx, ty, tz, 0.0, 0.0, 0.0, 0.0, face, face, face, face, face, face);
	}
}
