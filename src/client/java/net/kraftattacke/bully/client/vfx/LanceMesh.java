package net.kraftattacke.bully.client.vfx;

import java.util.ArrayList;
import java.util.List;

/**
 * The Ember Lance model, baked into code from the cubes of ember_lance.bbmodel (Blockbench, GeckoLib format, no box UV): the cube
 * corners, the 45 degree turn of the blade cubes, and the uv rectangle of every face. Units are pixels, 16 to a block; the tip points
 * along -Z (z = -28), the butt is at z = 27, the flame sheath is two crossed planes from z = -18 to z = 36. The texture is 128 x 32.
 * GeckoLib is not used, this is only the list of quads.
 */
public final class LanceMesh {
	public static final float TEXTURE_WIDTH = 128.0F;
	public static final float TEXTURE_HEIGHT = 32.0F;
	/** Pixels from the tip to the end of the flame. */
	public static final double LENGTH_PIXELS = 64.0;

	/** One quad: four corners (x, y, z in pixels) and their texture coordinates (u, v in pixels). */
	public record Quad(double[][] corners, float[][] uvs) {
	}

	/** A cube: corners, a turn about its own z axis around an origin, and the uv of the six faces (north, east, south, west, up, down; null = not drawn). */
	private static final class Cube {
		final double fx, fy, fz, tx, ty, tz, rotZ, ox, oy, oz;
		final float[][] faces;

		Cube(double fx, double fy, double fz, double tx, double ty, double tz, double rotZ, double ox, double oy, double oz, float[]... faces) {
			this.fx = fx;
			this.fy = fy;
			this.fz = fz;
			this.tx = tx;
			this.ty = ty;
			this.tz = tz;
			this.rotZ = rotZ;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.faces = faces;
		}
	}

	private static final Cube[] CUBES = {
		// head_tip
		new Cube(-0.75, -0.75, -28.0, 0.75, 0.75, -26.0, 45.0, 0.0, 0.0, -27.0,
				new float[] {0.0F, 2.0F, 2.0F, 6.0F, 0.0F},
				new float[] {4.0F, 0.0F, 0.0F, 8.0F, 0.0F},
				new float[] {2.0F, 2.0F, 4.0F, 6.0F, 0.0F},
				new float[] {0.0F, 0.0F, 4.0F, 8.0F, 0.0F},
				new float[] {0.0F, 0.0F, 4.0F, 8.0F, 90.0F},
				new float[] {0.0F, 0.0F, 4.0F, 8.0F, 90.0F}),
		// head_1
		new Cube(-1.25, -1.25, -26.0, 1.25, 1.25, -24.0, 45.0, 0.0, 0.0, -25.0,
				new float[] {4.0F, 2.0F, 6.0F, 6.0F, 0.0F},
				new float[] {8.0F, 0.0F, 4.0F, 8.0F, 0.0F},
				new float[] {6.0F, 2.0F, 8.0F, 6.0F, 0.0F},
				new float[] {4.0F, 0.0F, 8.0F, 8.0F, 0.0F},
				new float[] {4.0F, 0.0F, 8.0F, 8.0F, 90.0F},
				new float[] {4.0F, 0.0F, 8.0F, 8.0F, 90.0F}),
		// head_2
		new Cube(-1.75, -1.75, -24.0, 1.75, 1.75, -22.0, 45.0, 0.0, 0.0, -23.0,
				new float[] {8.0F, 2.0F, 10.0F, 6.0F, 0.0F},
				new float[] {12.0F, 0.0F, 8.0F, 8.0F, 0.0F},
				new float[] {10.0F, 2.0F, 12.0F, 6.0F, 0.0F},
				new float[] {8.0F, 0.0F, 12.0F, 8.0F, 0.0F},
				new float[] {8.0F, 0.0F, 12.0F, 8.0F, 90.0F},
				new float[] {8.0F, 0.0F, 12.0F, 8.0F, 90.0F}),
		// head_3
		new Cube(-2.0, -2.0, -22.0, 2.0, 2.0, -19.0, 45.0, 0.0, 0.0, -20.5,
				new float[] {12.0F, 2.0F, 14.0F, 6.0F, 0.0F},
				new float[] {18.0F, 0.0F, 12.0F, 8.0F, 0.0F},
				new float[] {16.0F, 2.0F, 18.0F, 6.0F, 0.0F},
				new float[] {12.0F, 0.0F, 18.0F, 8.0F, 0.0F},
				new float[] {12.0F, 0.0F, 18.0F, 8.0F, 90.0F},
				new float[] {12.0F, 0.0F, 18.0F, 8.0F, 90.0F}),
		// head_4
		new Cube(-1.75, -1.75, -19.0, 1.75, 1.75, -17.0, 45.0, 0.0, 0.0, -18.0,
				new float[] {18.0F, 2.0F, 20.0F, 6.0F, 0.0F},
				new float[] {22.0F, 0.0F, 18.0F, 8.0F, 0.0F},
				new float[] {20.0F, 2.0F, 22.0F, 6.0F, 0.0F},
				new float[] {18.0F, 0.0F, 22.0F, 8.0F, 0.0F},
				new float[] {18.0F, 0.0F, 22.0F, 8.0F, 90.0F},
				new float[] {18.0F, 0.0F, 22.0F, 8.0F, 90.0F}),
		// head_neck
		new Cube(-1.0, -1.0, -17.0, 1.0, 1.0, -16.0, 45.0, 0.0, 0.0, -16.5,
				new float[] {22.0F, 2.0F, 24.0F, 6.0F, 0.0F},
				new float[] {24.0F, 0.0F, 22.0F, 8.0F, 0.0F},
				new float[] {22.0F, 2.0F, 24.0F, 6.0F, 0.0F},
				new float[] {22.0F, 0.0F, 24.0F, 8.0F, 0.0F},
				new float[] {22.0F, 0.0F, 24.0F, 8.0F, 90.0F},
				new float[] {22.0F, 0.0F, 24.0F, 8.0F, 90.0F}),
		// socket_ring
		new Cube(-1.5, -1.5, -16.0, 1.5, 1.5, -15.0, 0.0, 0.0, 0.0, -15.5,
				new float[] {24.0F, 2.0F, 26.0F, 6.0F, 0.0F},
				new float[] {26.0F, 0.0F, 24.0F, 8.0F, 0.0F},
				new float[] {24.0F, 2.0F, 26.0F, 6.0F, 0.0F},
				new float[] {24.0F, 0.0F, 26.0F, 8.0F, 0.0F},
				new float[] {24.0F, 0.0F, 26.0F, 8.0F, 90.0F},
				new float[] {24.0F, 0.0F, 26.0F, 8.0F, 90.0F}),
		// socket
		new Cube(-1.2, -1.2, -15.0, 1.2, 1.2, -12.0, 0.0, 0.0, 0.0, -13.5,
				new float[] {26.0F, 2.0F, 28.0F, 6.0F, 0.0F},
				new float[] {32.0F, 0.0F, 26.0F, 8.0F, 0.0F},
				new float[] {30.0F, 2.0F, 32.0F, 6.0F, 0.0F},
				new float[] {26.0F, 0.0F, 32.0F, 8.0F, 0.0F},
				new float[] {26.0F, 0.0F, 32.0F, 8.0F, 90.0F},
				new float[] {26.0F, 0.0F, 32.0F, 8.0F, 90.0F}),
		// shaft_1
		new Cube(-1.2, -1.2, -12.0, 1.2, 1.2, -2.0, 0.0, 0.0, 0.0, -7.0,
				new float[] {32.0F, 2.0F, 34.0F, 6.0F, 0.0F},
				new float[] {52.0F, 0.0F, 32.0F, 8.0F, 0.0F},
				new float[] {50.0F, 2.0F, 52.0F, 6.0F, 0.0F},
				new float[] {32.0F, 0.0F, 52.0F, 8.0F, 0.0F},
				new float[] {32.0F, 0.0F, 52.0F, 8.0F, 90.0F},
				new float[] {32.0F, 0.0F, 52.0F, 8.0F, 90.0F}),
		// shaft_2
		new Cube(-1.4, -1.4, -2.0, 1.4, 1.4, 8.0, 0.0, 0.0, 0.0, 3.0,
				new float[] {52.0F, 2.0F, 54.0F, 6.0F, 0.0F},
				new float[] {72.0F, 0.0F, 52.0F, 8.0F, 0.0F},
				new float[] {70.0F, 2.0F, 72.0F, 6.0F, 0.0F},
				new float[] {52.0F, 0.0F, 72.0F, 8.0F, 0.0F},
				new float[] {52.0F, 0.0F, 72.0F, 8.0F, 90.0F},
				new float[] {52.0F, 0.0F, 72.0F, 8.0F, 90.0F}),
		// shaft_3
		new Cube(-1.6, -1.6, 8.0, 1.6, 1.6, 14.0, 0.0, 0.0, 0.0, 11.0,
				new float[] {72.0F, 2.0F, 74.0F, 6.0F, 0.0F},
				new float[] {84.0F, 0.0F, 72.0F, 8.0F, 0.0F},
				new float[] {82.0F, 2.0F, 84.0F, 6.0F, 0.0F},
				new float[] {72.0F, 0.0F, 84.0F, 8.0F, 0.0F},
				new float[] {72.0F, 0.0F, 84.0F, 8.0F, 90.0F},
				new float[] {72.0F, 0.0F, 84.0F, 8.0F, 90.0F}),
		// vamp_1
		new Cube(-2.0, -2.0, 14.0, 2.0, 2.0, 15.0, 0.0, 0.0, 0.0, 14.5,
				new float[] {84.0F, 2.0F, 86.0F, 6.0F, 0.0F},
				new float[] {86.0F, 0.0F, 84.0F, 8.0F, 0.0F},
				new float[] {84.0F, 2.0F, 86.0F, 6.0F, 0.0F},
				new float[] {84.0F, 0.0F, 86.0F, 8.0F, 0.0F},
				new float[] {84.0F, 0.0F, 86.0F, 8.0F, 90.0F},
				new float[] {84.0F, 0.0F, 86.0F, 8.0F, 90.0F}),
		// vamp_2
		new Cube(-3.0, -3.0, 15.0, 3.0, 3.0, 16.0, 0.0, 0.0, 0.0, 15.5,
				new float[] {86.0F, 2.0F, 88.0F, 6.0F, 0.0F},
				new float[] {88.0F, 0.0F, 86.0F, 8.0F, 0.0F},
				new float[] {86.0F, 2.0F, 88.0F, 6.0F, 0.0F},
				new float[] {86.0F, 0.0F, 88.0F, 8.0F, 0.0F},
				new float[] {86.0F, 0.0F, 88.0F, 8.0F, 90.0F},
				new float[] {86.0F, 0.0F, 88.0F, 8.0F, 90.0F}),
		// vamp_3
		new Cube(-4.0, -4.0, 16.0, 4.0, 4.0, 17.0, 0.0, 0.0, 0.0, 16.5,
				new float[] {88.0F, 2.0F, 90.0F, 6.0F, 0.0F},
				new float[] {90.0F, 0.0F, 88.0F, 8.0F, 0.0F},
				new float[] {88.0F, 2.0F, 90.0F, 6.0F, 0.0F},
				new float[] {88.0F, 0.0F, 90.0F, 8.0F, 0.0F},
				new float[] {88.0F, 0.0F, 90.0F, 8.0F, 90.0F},
				new float[] {88.0F, 0.0F, 90.0F, 8.0F, 90.0F}),
		// vamp_rim
		new Cube(-4.3, -4.3, 17.0, 4.3, 4.3, 17.6, 0.0, 0.0, 0.0, 17.3,
				new float[] {90.0F, 2.0F, 92.0F, 6.0F, 0.0F},
				new float[] {91.2F, 0.0F, 90.0F, 8.0F, 0.0F},
				new float[] {89.2F, 2.0F, 91.2F, 6.0F, 0.0F},
				new float[] {90.0F, 0.0F, 91.2F, 8.0F, 0.0F},
				new float[] {90.0F, 0.0F, 91.2F, 8.0F, 90.0F},
				new float[] {90.0F, 0.0F, 91.2F, 8.0F, 90.0F}),
		// grip
		new Cube(-1.3, -1.3, 17.6, 1.3, 1.3, 24.0, 0.0, 0.0, 0.0, 20.8,
				new float[] {91.2F, 2.0F, 93.2F, 6.0F, 0.0F},
				new float[] {104.0F, 0.0F, 91.2F, 8.0F, 0.0F},
				new float[] {102.0F, 2.0F, 104.0F, 6.0F, 0.0F},
				new float[] {91.2F, 0.0F, 104.0F, 8.0F, 0.0F},
				new float[] {91.2F, 0.0F, 104.0F, 8.0F, 90.0F},
				new float[] {91.2F, 0.0F, 104.0F, 8.0F, 90.0F}),
		// wrap_1
		new Cube(-1.6, -1.6, 19.0, 1.6, 1.6, 19.6, 0.0, 0.0, 0.0, 19.3,
				new float[] {94.0F, 2.0F, 96.0F, 6.0F, 0.0F},
				new float[] {95.2F, 0.0F, 94.0F, 8.0F, 0.0F},
				new float[] {93.2F, 2.0F, 95.2F, 6.0F, 0.0F},
				new float[] {94.0F, 0.0F, 95.2F, 8.0F, 0.0F},
				new float[] {94.0F, 0.0F, 95.2F, 8.0F, 90.0F},
				new float[] {94.0F, 0.0F, 95.2F, 8.0F, 90.0F}),
		// wrap_2
		new Cube(-1.6, -1.6, 22.0, 1.6, 1.6, 22.6, 0.0, 0.0, 0.0, 22.3,
				new float[] {100.0F, 2.0F, 102.0F, 6.0F, 0.0F},
				new float[] {101.2F, 0.0F, 100.0F, 8.0F, 0.0F},
				new float[] {99.2F, 2.0F, 101.2F, 6.0F, 0.0F},
				new float[] {100.0F, 0.0F, 101.2F, 8.0F, 0.0F},
				new float[] {100.0F, 0.0F, 101.2F, 8.0F, 90.0F},
				new float[] {100.0F, 0.0F, 101.2F, 8.0F, 90.0F}),
		// butt
		new Cube(-1.7, -1.7, 24.0, 1.7, 1.7, 26.0, 0.0, 0.0, 0.0, 25.0,
				new float[] {104.0F, 2.0F, 106.0F, 6.0F, 0.0F},
				new float[] {108.0F, 0.0F, 104.0F, 8.0F, 0.0F},
				new float[] {106.0F, 2.0F, 108.0F, 6.0F, 0.0F},
				new float[] {104.0F, 0.0F, 108.0F, 8.0F, 0.0F},
				new float[] {104.0F, 0.0F, 108.0F, 8.0F, 90.0F},
				new float[] {104.0F, 0.0F, 108.0F, 8.0F, 90.0F}),
		// butt_cap
		new Cube(-1.2, -1.2, 26.0, 1.2, 1.2, 27.0, 0.0, 0.0, 0.0, 26.5,
				new float[] {108.0F, 2.0F, 110.0F, 6.0F, 0.0F},
				new float[] {110.0F, 0.0F, 108.0F, 8.0F, 0.0F},
				new float[] {108.0F, 2.0F, 110.0F, 6.0F, 0.0F},
				new float[] {108.0F, 0.0F, 110.0F, 8.0F, 0.0F},
				new float[] {108.0F, 0.0F, 110.0F, 8.0F, 90.0F},
				new float[] {108.0F, 0.0F, 110.0F, 8.0F, 90.0F}),
		// flame_v
		new Cube(0.0, -4.5, -18.0, 0.0, 4.5, 36.0, 0.0, 0.0, 0.0, 0.0,
				null,
				new float[] {128.0F, 8.0F, 20.0F, 32.0F, 0.0F},
				null,
				new float[] {20.0F, 8.0F, 128.0F, 32.0F, 0.0F},
				null,
				null),
		// flame_h
		new Cube(-4.5, 0.0, -18.0, 4.5, 0.0, 36.0, 0.0, 0.0, 0.0, 0.0,
				null,
				null,
				null,
				null,
				new float[] {20.0F, 8.0F, 128.0F, 32.0F, 90.0F},
				new float[] {20.0F, 8.0F, 128.0F, 32.0F, 90.0F})
	};

	/** The last two cubes are the flame planes. */
	private static final int FLAME_CUBES = 2;

	/** Every quad of the solid parts (rows 0 to 7 of the texture). */
	public static final List<Quad> SOLID = bake(0, CUBES.length - FLAME_CUBES);
	/** The two crossed flame planes (rows 8 to 31, translucent). */
	public static final List<Quad> FLAME = bake(CUBES.length - FLAME_CUBES, CUBES.length);

	private LanceMesh() {
	}

	private static List<Quad> bake(int from, int to) {
		List<Quad> quads = new ArrayList<>();
		for (int i = from; i < to; i++) {
			Cube c = CUBES[i];
			for (int face = 0; face < 6; face++) {
				if (c.faces[face] != null) {
					quads.add(quad(c, face));
				}
			}
		}
		return quads;
	}

	/** Corners of a face in the order top-left, top-right, bottom-right, bottom-left as seen from outside, with the uv turned by the face's rotation. */
	private static Quad quad(Cube c, int face) {
		double[][] p = switch (face) {
			case 0 -> new double[][] {{c.tx, c.ty, c.fz}, {c.fx, c.ty, c.fz}, {c.fx, c.fy, c.fz}, {c.tx, c.fy, c.fz}};
			case 1 -> new double[][] {{c.tx, c.ty, c.tz}, {c.tx, c.ty, c.fz}, {c.tx, c.fy, c.fz}, {c.tx, c.fy, c.tz}};
			case 2 -> new double[][] {{c.fx, c.ty, c.tz}, {c.tx, c.ty, c.tz}, {c.tx, c.fy, c.tz}, {c.fx, c.fy, c.tz}};
			case 3 -> new double[][] {{c.fx, c.ty, c.fz}, {c.fx, c.ty, c.tz}, {c.fx, c.fy, c.tz}, {c.fx, c.fy, c.fz}};
			case 4 -> new double[][] {{c.fx, c.ty, c.fz}, {c.tx, c.ty, c.fz}, {c.tx, c.ty, c.tz}, {c.fx, c.ty, c.tz}};
			default -> new double[][] {{c.fx, c.fy, c.tz}, {c.tx, c.fy, c.tz}, {c.tx, c.fy, c.fz}, {c.fx, c.fy, c.fz}};
		};
		double angle = Math.toRadians(c.rotZ);
		double cos = Math.cos(angle), sin = Math.sin(angle);
		for (double[] v : p) {
			double dx = v[0] - c.ox, dy = v[1] - c.oy;
			v[0] = c.ox + dx * cos - dy * sin;
			v[1] = c.oy + dx * sin + dy * cos;
		}
		float[] uv = c.faces[face];
		float[][] corners = {{uv[0], uv[1]}, {uv[2], uv[1]}, {uv[2], uv[3]}, {uv[0], uv[3]}};
		int turns = Math.round(uv[4] / 90.0F) & 3;
		float[][] turned = new float[4][];
		for (int i = 0; i < 4; i++) {
			turned[i] = corners[(i + 4 - turns) % 4];
		}
		return new Quad(p, turned);
	}
}
