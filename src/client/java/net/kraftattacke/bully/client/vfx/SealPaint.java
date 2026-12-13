package net.kraftattacke.bully.client.vfx;

/** Anti-aliased drawing helpers for seal designs; all lengths are in the -1..1 square of the 1024 px sprite. */
public final class SealPaint {
	/** One and a half texels at 1024 px. */
	private static final float AA = 0.003F;

	private SealPaint() {
	}

	/** Coverage of a line of the given half width at this distance from its centre line. */
	public static float cover(float distance, float halfWidth) {
		float t = (halfWidth + AA * 0.5F - distance) / AA;
		return t <= 0.0F ? 0.0F : Math.min(1.0F, t);
	}

	public static float ring(float r, float radius, float halfWidth) {
		return cover(Math.abs(r - radius), halfWidth);
	}

	public static float disc(float r, float radius) {
		return cover(r - radius, 0.0F);
	}

	public static float dot(float x, float y, float cx, float cy, float radius) {
		return cover((float) Math.hypot(x - cx, y - cy) - radius, 0.0F);
	}

	public static float distanceToSegment(float x, float y, float x0, float y0, float x1, float y1) {
		float dx = x1 - x0, dy = y1 - y0;
		float lengthSq = dx * dx + dy * dy;
		float t = lengthSq < 1.0E-9F ? 0.0F : Math.max(0.0F, Math.min(1.0F, ((x - x0) * dx + (y - y0) * dy) / lengthSq));
		return (float) Math.hypot(x - (x0 + dx * t), y - (y0 + dy * t));
	}

	public static float line(float x, float y, float x0, float y0, float x1, float y1, float halfWidth) {
		return cover(distanceToSegment(x, y, x0, y0, x1, y1), halfWidth);
	}

	/**
	 * A polygon outline through the points (x0,y0,x1,y1,...), closed when asked.
	 */
	public static float outline(float x, float y, float[] points, boolean closed, float halfWidth) {
		float best = Float.MAX_VALUE;
		int n = points.length / 2;
		int segments = closed ? n : n - 1;
		for (int i = 0; i < segments; i++) {
			int j = (i + 1) % n;
			best = Math.min(best, distanceToSegment(x, y, points[i * 2], points[i * 2 + 1], points[j * 2], points[j * 2 + 1]));
		}
		return cover(best, halfWidth);
	}

	/**
	 * A set of strokes (x0,y0,x1,y1 each, in a box of about +-1) placed at a point with an angle and a scale: how a rune is set on a ring.
	 * up is the direction the top of the sign points, in radians.
	 */
	public static float glyph(float x, float y, float cx, float cy, float up, float scale, float[][] strokes, float halfWidth) {
		float dx = x - cx, dy = y - cy;
		if (dx * dx + dy * dy > scale * scale * 4.0F) {
			return 0.0F;
		}
		// into the sign's own frame: its up is +y
		float cos = (float) Math.cos(up), sin = (float) Math.sin(up);
		float lx = (dy * cos - dx * sin) / scale;
		float ly = (dx * cos + dy * sin) / scale;
		float best = Float.MAX_VALUE;
		for (float[] s : strokes) {
			best = Math.min(best, distanceToSegment(lx, ly, s[0], s[1], s[2], s[3]));
		}
		return cover(best * scale, halfWidth);
	}
}
