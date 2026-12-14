package net.kraftattacke.bully.client.vfx;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.kraftattacke.bully.client.vfx.FxAtlas.Cell;
import net.kraftattacke.bully.client.vfx.FxGeometry.Layer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The quad helpers every effect draws with. One instance per frame: it knows where the camera is, so everything is written camera relative.
 * Light goes to the glow layer (additive, each quad dim and stacked), smoke to the shade and body layers.
 */
public final class FxDraw {
	/** Each additive quad is dim on purpose; many overlapping ones add up to the glow. */
	public static final float GLOW_GAIN = 0.35F;

	public final Vec3 camera;
	public final Vec3 right;
	public final Vec3 up;
	public final Vec3 forward;
	/** Game time in ticks including the partial tick. */
	public final double time;
	/** 0 at midnight, 1 at noon. Additive light washes out against a bright sky, so by day it is turned down. */
	public final double daylight;

	private final Matrix4f viewProjection;

	public FxDraw(Vec3 camera, Quaternionf orientation, Matrix4f view, Matrix4f projection, double time) {
		this.camera = camera;
		this.viewProjection = new Matrix4f(projection).mul(view);
		Vector3f v = orientation.transform(new Vector3f(1.0F, 0.0F, 0.0F));
		this.right = new Vec3(v.x, v.y, v.z);
		v = orientation.transform(new Vector3f(0.0F, 1.0F, 0.0F));
		this.up = new Vec3(v.x, v.y, v.z);
		v = orientation.transform(new Vector3f(0.0F, 0.0F, -1.0F));
		this.forward = new Vec3(v.x, v.y, v.z);
		this.time = time;
		var level = net.minecraft.client.Minecraft.getInstance().level;
		this.daylight = level == null ? 0.0 : Math.max(0.0, Math.min(1.0, 0.5 + 0.9 * Math.cos(Math.PI * 2.0 * (level.getOverworldClockTime() - 6000L) / 24000.0)));
	}

	/** Where a world point lands on screen (0..1, y up), or null when it is behind the camera. */
	public float[] screen(Vec3 world) {
		Vector4f clip = new Vector4f((float) (world.x - camera.x), (float) (world.y - camera.y), (float) (world.z - camera.z), 1.0F).mul(viewProjection);
		if (clip.w <= 0.001F) {
			return null;
		}
		return new float[] {clip.x / clip.w * 0.5F + 0.5F, clip.y / clip.w * 0.5F + 0.5F};
	}

	// ------------------------------------------------------------------ colour helpers

	public static int mix(int a, int b, double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return r << 16 | g << 8 | bl;
	}

	public static double smooth(double t) {
		t = Math.max(0.0, Math.min(1.0, t));
		return t * t * (3.0 - 2.0 * t);
	}

	// ------------------------------------------------------------------ raw quads

	private void vertex(BufferBuilder b, Vec3 p, float u, float v, int rgb, double alpha, Layer layer) {
		double nominal = layer == Layer.GLOW ? alpha * GLOW_GAIN * (1.0 - 0.6 * daylight) : alpha;
		int a = (int) Math.round(Math.max(0.0, Math.min(1.0, nominal)) * 255.0);
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, bl = rgb & 0xFF;
		if (layer == Layer.SHADE) {
			// the shade layer multiplies by 1 - colour: fold the strength into the colour
			r = r * a / 255;
			g = g * a / 255;
			bl = bl * a / 255;
			a = 255;
		}
		b.addVertex((float) (p.x - camera.x), (float) (p.y - camera.y), (float) (p.z - camera.z)).setUv(u, v).setColor(r, g, bl, a);
	}

	/** A quad from four corners (counter clockwise) with the cell's uv rectangle mapped over it. */
	public void quad(Layer layer, Cell cell, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float u1, float v0, float v1, int rgb, double alpha) {
		if (alpha <= 0.002) {
			return;
		}
		BufferBuilder b = FxGeometry.begin(layer);
		vertex(b, p0, cell.u(u0), cell.v(v1), rgb, alpha, layer);
		vertex(b, p1, cell.u(u1), cell.v(v1), rgb, alpha, layer);
		vertex(b, p2, cell.u(u1), cell.v(v0), rgb, alpha, layer);
		vertex(b, p3, cell.u(u0), cell.v(v0), rgb, alpha, layer);
	}

	/** Same, with a different colour at the two ends (p0-p3 to p1-p2 along the first axis). */
	public void quadGradient(Layer layer, Cell cell, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float u1, float v0, float v1,
			int rgbA, double alphaA, int rgbB, double alphaB) {
		if (alphaA <= 0.002 && alphaB <= 0.002) {
			return;
		}
		BufferBuilder b = FxGeometry.begin(layer);
		vertex(b, p0, cell.u(u0), cell.v(v1), rgbA, alphaA, layer);
		vertex(b, p1, cell.u(u1), cell.v(v1), rgbB, alphaB, layer);
		vertex(b, p2, cell.u(u1), cell.v(v0), rgbB, alphaB, layer);
		vertex(b, p3, cell.u(u0), cell.v(v0), rgbA, alphaA, layer);
	}

	// ------------------------------------------------------------------ camera facing

	/** A soft sprite that always faces the camera. */
	public void sprite(Layer layer, Cell cell, Vec3 center, double half, double rotation, int rgb, double alpha) {
		if (half <= 0.0 || alpha <= 0.002) {
			return;
		}
		double cos = Math.cos(rotation) * half, sin = Math.sin(rotation) * half;
		Vec3 x = right.scale(cos).add(up.scale(sin));
		Vec3 y = right.scale(-sin).add(up.scale(cos));
		quad(layer, cell, center.subtract(x).subtract(y), center.add(x).subtract(y), center.add(x).add(y), center.subtract(x).add(y), 0, 1, 0, 1, rgb, alpha);
	}

	/**
	 * Light as three stacked additive quads: a white-hot core, the tinted halo and a wide faint fan.
	 * strength 1 is a normal light, the lock flash of a ring uses 3.
	 */
	public void glow(Vec3 center, double radius, int tint, double strength) {
		sprite(Layer.GLOW, Cell.HALO, center, radius * 0.30, 0.0, 0xFFFFFF, 2.6 * strength);
		sprite(Layer.GLOW, Cell.HALO, center, radius * 0.75, 0.0, FxPalette.towardsWhite(tint, 0.35), 1.5 * strength);
		sprite(Layer.GLOW, Cell.HALO, center, radius * 1.7, 0.0, tint, 0.7 * strength);
	}

	/** A four pointed glint. */
	public void star(Vec3 center, double half, double rotation, int rgb, double alpha) {
		sprite(Layer.GLOW, Cell.STAR, center, half, rotation, rgb, alpha);
	}

	/** A streak sprite from tail to head, thickness in blocks, facing the camera. */
	public void streak(Vec3 tail, Vec3 head, double thickness, int rgb, double alpha) {
		Vec3 axis = head.subtract(tail);
		double length = axis.length();
		if (length < 1.0E-4) {
			return;
		}
		Vec3 dir = axis.scale(1.0 / length);
		Vec3 side = sideOf(dir, tail.add(head).scale(0.5), thickness);
		// the streak cell has its bright head at +x and some room past both ends
		Vec3 a = tail.subtract(dir.scale(length * 0.05)), b = head.add(dir.scale(length * 0.05));
		quad(Layer.GLOW, Cell.STREAK, a.subtract(side), b.subtract(side), b.add(side), a.add(side), 0, 1, 0, 1, rgb, alpha);
	}

	/** Perpendicular to dir in the camera's view of the point, scaled to half-width. */
	public Vec3 sideOf(Vec3 dir, Vec3 at, double halfWidth) {
		Vec3 toCamera = camera.subtract(at);
		Vec3 side = dir.cross(toCamera);
		double length = side.length();
		if (length < 1.0E-6) {
			return right.scale(halfWidth);
		}
		return side.scale(halfWidth / length);
	}

	/**
	 * A ribbon along a straight line, widths per end, the cell's profile across it (u) and its texture along it (v).
	 * The line is cut at multiples of texLength (shifted by scroll) so a periodic fibre texture repeats instead of stretching.
	 */
	public void ribbon(Layer layer, Cell cell, Vec3 from, Vec3 to, double halfFrom, double halfTo, double texLength, double scroll,
			int rgbFrom, double alphaFrom, int rgbTo, double alphaTo) {
		Vec3 axis = to.subtract(from);
		double length = axis.length();
		if (length < 1.0E-4) {
			return;
		}
		Vec3 dir = axis.scale(1.0 / length);
		double offset = (scroll - Math.floor(scroll)) * texLength;
		for (double start = -offset; start < length; start += texLength) {
			double s0 = Math.max(0.0, start), s1 = Math.min(length, start + texLength);
			if (s1 - s0 < 1.0E-4) {
				continue;
			}
			double t0 = s0 / length, t1 = s1 / length;
			Vec3 a = from.add(axis.scale(t0)), b = from.add(axis.scale(t1));
			Vec3 sa = sideOf(dir, a, halfFrom + (halfTo - halfFrom) * t0), sb = sideOf(dir, b, halfFrom + (halfTo - halfFrom) * t1);
			float v0 = (float) ((s0 - start) / texLength), v1 = (float) ((s1 - start) / texLength);
			double alphaA = alphaFrom + (alphaTo - alphaFrom) * t0, alphaB = alphaFrom + (alphaTo - alphaFrom) * t1;
			if (alphaA <= 0.002 && alphaB <= 0.002) {
				continue;
			}
			int rgbA = mix(rgbFrom, rgbTo, t0), rgbB = mix(rgbFrom, rgbTo, t1);
			BufferBuilder buffer = FxGeometry.begin(layer);
			vertex(buffer, a.subtract(sa), cell.u(0), cell.v(v0), rgbA, alphaA, layer);
			vertex(buffer, a.add(sa), cell.u(1), cell.v(v0), rgbA, alphaA, layer);
			vertex(buffer, b.add(sb), cell.u(1), cell.v(v1), rgbB, alphaB, layer);
			vertex(buffer, b.subtract(sb), cell.u(0), cell.v(v1), rgbB, alphaB, layer);
		}
	}

	// ------------------------------------------------------------------ rings

	private static final double RING_STEP = Math.PI * 2.0 / 96.0;

	/**
	 * An annulus in the plane spanned by e1 and e2 around center, from angle a0 to a1. The strip texture runs along the arc in
	 * `repeats` copies (repeats must divide 96, copy borders then fall on segment borders) and across the band from inner to outer
	 * edge. A halo cell passes haloColumn so the whole arc samples its centre column: a soft gradient band.
	 */
	public void annulus(Layer layer, Cell cell, Vec3 center, Vec3 e1, Vec3 e2, double inner, double outer, double a0, double a1,
			int repeats, boolean haloColumn, int rgb, double alpha) {
		if (a1 - a0 <= 1.0E-4 || alpha <= 0.002) {
			return;
		}
		double copyAngle = Math.PI * 2.0 / repeats;
		for (int k = (int) Math.floor(a0 / RING_STEP); k * RING_STEP < a1; k++) {
			double th0 = Math.max(a0, k * RING_STEP), th1 = Math.min(a1, (k + 1) * RING_STEP);
			if (th1 - th0 < 1.0E-5) {
				continue;
			}
			double copyStart = Math.floor(k * RING_STEP / copyAngle + 1.0E-9) * copyAngle;
			float u0 = (float) ((th0 - copyStart) / copyAngle), u1 = (float) ((th1 - copyStart) / copyAngle);
			if (haloColumn) {
				u0 = 0.5F;
				u1 = 0.5F;
			}
			Vec3 d0 = e1.scale(Math.cos(th0)).add(e2.scale(Math.sin(th0)));
			Vec3 d1 = e1.scale(Math.cos(th1)).add(e2.scale(Math.sin(th1)));
			BufferBuilder b = FxGeometry.begin(layer);
			// across the band: the inner edge is the bottom of the cell
			vertex(b, center.add(d0.scale(inner)), cell.u(u0), cell.v(1), rgb, alpha, layer);
			vertex(b, center.add(d0.scale(outer)), cell.u(u0), cell.v(0), rgb, alpha, layer);
			vertex(b, center.add(d1.scale(outer)), cell.u(u1), cell.v(0), rgb, alpha, layer);
			vertex(b, center.add(d1.scale(inner)), cell.u(u1), cell.v(1), rgb, alpha, layer);
		}
	}

	/**
	 * A spell's circle sprite (layer 0 = outer ring, 1 = inner seal) as a disc of the given radius in the plane of e1 and e2, drawn as
	 * pie slices from angle a0 to a1 so it can be written round. e1 is the picture's right, e2 its up.
	 */
	public void disc(Layer layer, SealTexture seal, int ring, Vec3 center, Vec3 e1, Vec3 e2, double radius, double a0, double a1, int rgb, double alpha) {
		if (a1 - a0 <= 1.0E-4 || alpha <= 0.002 || seal.texture() == null) {
			return;
		}
		BufferBuilder b = FxGeometry.begin(layer, seal);
		float cu = seal.u(0.5), cv = seal.v(ring, 0.5);
		for (int k = (int) Math.floor(a0 / DISC_STEP); k * DISC_STEP < a1; k++) {
			double th0 = Math.max(a0, k * DISC_STEP), th1 = Math.min(a1, (k + 1) * DISC_STEP);
			if (th1 - th0 < 1.0E-5) {
				continue;
			}
			Vec3 p0 = center.add(e1.scale(Math.cos(th0) * radius)).add(e2.scale(Math.sin(th0) * radius));
			Vec3 p1 = center.add(e1.scale(Math.cos(th1) * radius)).add(e2.scale(Math.sin(th1) * radius));
			float u0 = seal.u((1.0 + Math.cos(th0)) / 2.0), v0 = seal.v(ring, (1.0 - Math.sin(th0)) / 2.0);
			float u1 = seal.u((1.0 + Math.cos(th1)) / 2.0), v1 = seal.v(ring, (1.0 - Math.sin(th1)) / 2.0);
			vertex(b, center, cu, cv, rgb, alpha, layer);
			vertex(b, p0, u0, v0, rgb, alpha, layer);
			vertex(b, p1, u1, v1, rgb, alpha, layer);
			vertex(b, p1, u1, v1, rgb, alpha, layer);
		}
	}

	private static final double DISC_STEP = Math.PI * 2.0 / 64.0;

	/**
	 * The painted spear (FxAtlas SPEAR) as a long billboard turning about its own axis, from tail to tip: the colours on the body layer at
	 * high opacity, the same shape as light on top. u0 is where in the picture the tail starts (0 = whole spear, more = only the front part).
	 */
	public void spear(Vec3 tail, Vec3 tip, double halfWidth, float u0, int tint, double alpha, int lightRgb, double lightAlpha) {
		Vec3 axis = tip.subtract(tail);
		if (axis.lengthSqr() < 1.0E-6) {
			return;
		}
		Vec3 side = sideOf(axis.normalize(), tail.add(tip).scale(0.5), halfWidth);
		int frame = (int) Math.floor(time * 0.9) & 3;
		quad(Layer.BODY, FxAtlas.SPEAR_FRAMES[frame], tail.subtract(side), tip.subtract(side), tip.add(side), tail.add(side), u0, 1.0F, 0.0F, 1.0F, tint, alpha);
		quad(Layer.GLOW, FxAtlas.SPEAR_LIGHT_FRAMES[frame], tail.subtract(side), tip.subtract(side), tip.add(side), tail.add(side), u0, 1.0F, 0.0F, 1.0F, lightRgb, lightAlpha);
	}

	/** One quad with its own texture and uv (already 0..1), white vertex colour: full bright, nothing but the texture. */
	public void texturedQuad(Layer layer, FxTexture texture, Vec3[] corners, float[][] uvs, double alpha) {
		texturedQuad(layer, texture, corners, uvs, 0xFFFFFF, alpha);
	}

	/** The same, with the texture multiplied by a tint. */
	public void texturedQuad(Layer layer, FxTexture texture, Vec3[] corners, float[][] uvs, int tint, double alpha) {
		if (texture.texture() == null) {
			return;
		}
		BufferBuilder b = FxGeometry.begin(layer, texture);
		for (int i = 0; i < 4; i++) {
			vertex(b, corners[i], uvs[i][0], uvs[i][1], tint, alpha, layer);
		}
	}
}
