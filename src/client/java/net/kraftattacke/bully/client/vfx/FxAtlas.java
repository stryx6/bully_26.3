package net.kraftattacke.bully.client.vfx;

import java.util.Random;

import com.mojang.blaze3d.platform.NativeImage;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Every effect sprite, drawn in code: 256 px cells, strips are four cells wide. Nothing is loaded from disk.
 * Grey cells hold the light in rgb with alpha 255 (glow and shade layers read them premultiplied), the alpha cells in the
 * last row carry their shape in alpha for the body layer. Every falloff reaches 0 well inside its cell so no quad edge ever shows.
 */
public final class FxAtlas {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fx/atlas");
	private static final int CELL = 256;
	private static final int WIDTH = 1024;
	private static final int HEIGHT = 1536;
	/** Half a texel in from the cell border, so linear filtering never reaches the next cell. */
	private static final float INSET = 1.5F;

	/** column, row, width and height in cells. */
	public enum Cell {
		HALO(0, 0, 1, 1), STAR(1, 0, 1, 1), STREAK(2, 0, 1, 1), SMOKE(3, 0, 1, 1),
		RING(0, 1, 1, 1), CORE(1, 1, 1, 1), FIBRE(2, 1, 1, 1), RAYS(3, 1, 1, 1),
		RUNES(0, 2, 4, 1), DASHES(0, 3, 4, 1),
		SMOKE_A(0, 4, 1, 1), SOFT_A(1, 4, 1, 1), BODY_A(2, 4, 1, 1), DISC_A(3, 4, 1, 1);

		public final float u0, v0, u1, v1;
		final int col, row, width;

		Cell(int col, int row, int w, int h) {
			this.col = col;
			this.row = row;
			this.width = w;
			u0 = (col * CELL + INSET) / WIDTH;
			v0 = (row * CELL + INSET) / HEIGHT;
			u1 = ((col + w) * CELL - INSET) / WIDTH;
			v1 = ((row + h) * CELL - INSET) / HEIGHT;
		}

		public float u(float t) {
			return u0 + (u1 - u0) * t;
		}

		public float v(float t) {
			return v0 + (v1 - v0) * t;
		}
	}

	private static DynamicTexture texture;
	private static int[] pixels;
	private static Thread builder;

	private FxAtlas() {
	}

	/** Starts drawing on a background thread; the upload happens on the render thread in texture(). */
	public static void start() {
		if (builder != null) {
			return;
		}
		builder = new Thread(() -> pixels = draw(), "bully-fx-atlas");
		builder.setDaemon(true);
		builder.start();
	}

	/** The atlas once it is drawn and uploaded, otherwise null. */
	public static AbstractTexture texture() {
		if (texture == null && pixels != null) {
			NativeImage image = new NativeImage(NativeImage.Format.RGBA, WIDTH, HEIGHT, false);
			for (int y = 0; y < HEIGHT; y++) {
				for (int x = 0; x < WIDTH; x++) {
					image.setPixelABGR(x, y, pixels[y * WIDTH + x]);
				}
			}
			texture = new DynamicTexture(() -> "bully fx atlas", image);
			Minecraft.getInstance().getTextureManager().register(ID, texture);
			pixels = null;
		}
		return texture;
	}

	// ------------------------------------------------------------------ drawing

	private interface Shape {
		/** x and y run -1..1 across the cell (strips: x 0..1 along the strip, y -1..1 across it); returns 0..1. */
		float at(float x, float y);
	}

	private static int[] draw() {
		int[] out = new int[WIDTH * HEIGHT];
		grey(out, Cell.HALO, FxAtlas::halo);
		grey(out, Cell.STAR, FxAtlas::star);
		grey(out, Cell.STREAK, FxAtlas::streak);
		grey(out, Cell.SMOKE, (x, y) -> smoke(x, y, 11));
		grey(out, Cell.RING, FxAtlas::ring);
		grey(out, Cell.CORE, FxAtlas::core);
		grey(out, Cell.FIBRE, FxAtlas::fibre);
		grey(out, Cell.RAYS, FxAtlas::rays);
		grey(out, Cell.RUNES, runes());
		grey(out, Cell.DASHES, FxAtlas::dashes);
		alpha(out, Cell.SMOKE_A, (x, y) -> smoke(x, y, 29));
		alpha(out, Cell.SOFT_A, (x, y) -> (float) Math.pow(Math.max(0.0, 1.0 - Math.hypot(x, y) / 0.94), 1.4));
		alpha(out, Cell.BODY_A, FxAtlas::bodyGradient);
		alpha(out, Cell.DISC_A, FxAtlas::disc);
		return out;
	}

	private static void grey(int[] out, Cell cell, Shape shape) {
		fill(out, cell, shape, false);
	}

	private static void alpha(int[] out, Cell cell, Shape shape) {
		fill(out, cell, shape, true);
	}

	private static void fill(int[] out, Cell cell, Shape shape, boolean alphaShape) {
		int col = cell.col;
		int row = cell.row;
		int w = cell.width * CELL;
		int h = CELL;
		boolean strip = w > CELL;
		for (int py = 0; py < h; py++) {
			for (int px = 0; px < w; px++) {
				float x = strip ? (px + 0.5F) / w : ((px + 0.5F) / w) * 2.0F - 1.0F;
				float y = ((py + 0.5F) / h) * 2.0F - 1.0F;
				int v = Math.round(Math.max(0.0F, Math.min(1.0F, shape.at(x, y))) * 255.0F);
				int abgr = alphaShape ? (v << 24) | 0xFFFFFF : 0xFF000000 | (v << 16) | (v << 8) | v;
				out[(row * CELL + py) * WIDTH + col * CELL + px] = abgr;
			}
		}
	}

	private static float smooth(float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		return t * t * (3.0F - 2.0F * t);
	}

	private static float edge(float r) {
		return 1.0F - smooth((r - 0.80F) / 0.14F);
	}

	private static float halo(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float soft = (float) Math.pow(Math.max(0.0F, 1.0F - r / 0.94F), 2.4);
		float hot = (float) Math.exp(-r * r * 38.0F);
		return Math.min(1.0F, soft * 0.85F + hot * 0.6F) * edge(r * 1.05F);
	}

	private static float star(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float arm = spike(x, y, 0.030F, 0.95F) + spike(y, x, 0.030F, 0.95F);
		float diagonal = 0.35F * (spike((x + y) * 0.7071F, (x - y) * 0.7071F, 0.035F, 0.6F) + spike((x - y) * 0.7071F, (x + y) * 0.7071F, 0.035F, 0.6F));
		float core = (float) Math.exp(-r * r * 55.0F);
		return Math.min(1.0F, arm + diagonal + core) * edge(r * 1.02F);
	}

	/** One thin arm along u, fading to 0 at length. */
	private static float spike(float along, float across, float width, float length) {
		float fade = (float) Math.pow(Math.max(0.0F, 1.0F - Math.abs(along) / length), 2.2);
		return (float) Math.exp(-(across * across) / (width * width)) * fade;
	}

	/** Spark streak: bright head at +x, tail to -x. */
	private static float streak(float x, float y) {
		float tail = x > 0.55F ? 1.0F - smooth((x - 0.55F) / 0.35F) : (float) Math.pow(Math.max(0.0F, (x + 0.92F) / 1.47F), 1.7);
		float width = 0.05F + 0.04F * (x + 1.0F) * 0.5F;
		float body = (float) Math.exp(-(y * y) / (width * width));
		float head = (float) Math.exp(-((x - 0.55F) * (x - 0.55F) + y * y) * 90.0F);
		return Math.min(1.0F, body * tail + head) * edge(Math.max(Math.abs(y) * 2.0F, Math.abs(x) * 0.95F));
	}

	private static float ring(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float line = (float) Math.exp(-Math.pow((r - 0.78F) / 0.035F, 2));
		float glow = 0.25F * (float) Math.exp(-Math.pow((r - 0.78F) / 0.09F, 2));
		return Math.min(1.0F, line + glow) * edge(r);
	}

	/** Beam cross section along u; constant along v apart from a slow shimmer that repeats cleanly. */
	private static float core(float x, float y) {
		float profile = (float) Math.exp(-(x * x) / 0.07F) + 0.4F * (float) Math.exp(-(x * x) / 0.32F);
		float shimmer = 0.94F + 0.06F * (float) Math.sin(y * Math.PI * 4.0);
		return Math.min(1.0F, profile * shimmer) * edge(Math.abs(x) * 1.02F);
	}

	/** Strands running along v, periodic in v so the texture can be repeated along a beam. */
	private static float fibre(float x, float y) {
		float envelope = (float) Math.pow(Math.max(0.0F, 1.0F - Math.abs(x) / 0.94F), 1.2);
		float sum = 0.0F;
		for (int k = 0; k < 9; k++) {
			float centre = -0.78F + 0.195F * k + 0.05F * (float) Math.sin(2.0 * Math.PI * (y * 0.5F * (1 + k % 3) + k * 0.37F));
			float width = 0.020F + 0.012F * (k % 3);
			sum += (0.45F + 0.1F * (k % 4)) * (float) Math.exp(-Math.pow((x - centre) / width, 2));
		}
		return Math.min(1.0F, envelope * (0.18F + sum)) * edge(Math.abs(x) * 1.02F);
	}

	private static float rays(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float a = (float) Math.atan2(y, x);
		float spokes = (float) Math.pow(0.5 + 0.5 * Math.cos(14.0F * a + 1.7F * Math.sin(5.0F * a)), 5);
		float fine = (float) Math.pow(0.5 + 0.5 * Math.cos(37.0F * a), 8) * 0.5F;
		return Math.min(1.0F, (spokes + fine) * (float) Math.pow(Math.max(0.0F, 1.0F - r / 0.94F), 1.3)) * smooth(r / 0.1F);
	}

	private static float fbm(float x, float y, int seed) {
		float sum = 0.0F, amp = 0.5F, freq = 3.0F;
		for (int i = 0; i < 5; i++) {
			sum += amp * noise(x * freq, y * freq, seed + i * 17);
			amp *= 0.5F;
			freq *= 2.03F;
		}
		return sum;
	}

	private static float noise(float x, float y, int seed) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
		float fx = smooth(x - ix), fy = smooth(y - iy);
		float a = hash(ix, iy, seed), b = hash(ix + 1, iy, seed), c = hash(ix, iy + 1, seed), d = hash(ix + 1, iy + 1, seed);
		return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
	}

	private static float hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1442695041;
		h = (h ^ (h >>> 13)) * 1274126177;
		return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0F;
	}

	private static float smoke(float x, float y, int seed) {
		float r = (float) Math.hypot(x, y);
		float cloud = fbm(x + 3.1F, y + 1.7F, seed);
		float mask = (float) Math.pow(Math.max(0.0F, 1.0F - r / 0.9F), 1.3);
		return smooth((cloud - 0.22F) * 2.2F) * mask * edge(r);
	}

	private static float bodyGradient(float x, float y) {
		float across = (float) Math.pow(Math.max(0.0F, 1.0F - Math.abs(x) / 0.94F), 1.5);
		float rays = 0.7F + 0.3F * (float) Math.pow(0.5 + 0.5 * Math.sin(Math.PI * 2.0 * (x * 3.0F + y * 2.0F)), 6);
		return across * rays * edge(Math.abs(x) * 1.02F);
	}

	/** Ragged scorch disc. */
	private static float disc(float x, float y) {
		float r = (float) Math.hypot(x, y);
		float ragged = 0.62F + 0.22F * fbm(x * 1.5F + 7.0F, y * 1.5F + 2.0F, 5);
		return smooth((ragged - r) / 0.25F) * 0.9F * edge(r);
	}

	// ------------------------------------------------------------------ rune strips

	/** Our own glyph set: eight signs per strip made of a stem and a few branches, ticks, triangles and dots, between two rails. */
	private static Shape runes() {
		float[][][] glyphs = new float[8][][];
		Random random = new Random(7741);
		for (int g = 0; g < glyphs.length; g++) {
			glyphs[g] = glyph(random);
		}
		return (x, y) -> {
			float railDistance = Math.min(Math.abs(y + 0.74F), Math.abs(y - 0.74F));
			float rails = (float) Math.exp(-Math.pow(railDistance / 0.018F, 2)) * 0.8F + 0.18F * (float) Math.exp(-Math.pow(railDistance / 0.07F, 2));
			float tick = Math.abs(y) > 0.66F && Math.abs(y) < 0.74F && (int) (x * 128.0F) % 2 == 0 ? 0.35F : 0.0F;
			int g = Math.min(7, (int) (x * 8.0F));
			float gx = (x * 8.0F - g) * 2.0F - 1.0F;
			float line = 0.0F;
			for (float[] stroke : glyphs[g]) {
				line = Math.max(line, strokeLight(gx * 0.5F, y * 0.62F, stroke));
			}
			float mask = 1.0F - smooth((Math.abs(y) - 0.86F) / 0.1F);
			return Math.min(1.0F, rails + tick + line) * mask;
		};
	}

	/** Strokes as x0,y0,x1,y1 in a box of about +-0.45. */
	private static float[][] glyph(Random random) {
		java.util.List<float[]> strokes = new java.util.ArrayList<>();
		strokes.add(new float[] {0.0F, -0.42F, 0.0F, 0.42F});
		int branches = 2 + random.nextInt(3);
		for (int i = 0; i < branches; i++) {
			float y0 = -0.35F + random.nextFloat() * 0.7F;
			float side = random.nextBoolean() ? 1.0F : -1.0F;
			float dx = 0.14F + random.nextFloat() * 0.26F;
			float dy = (random.nextFloat() - 0.5F) * 0.5F;
			strokes.add(new float[] {0.0F, y0, side * dx, y0 + dy});
		}
		switch (random.nextInt(4)) {
			case 0 -> {
				strokes.add(new float[] {-0.3F, 0.4F, 0.3F, 0.4F});
			}
			case 1 -> {
				strokes.add(new float[] {-0.25F, -0.42F, 0.0F, -0.2F});
				strokes.add(new float[] {0.25F, -0.42F, 0.0F, -0.2F});
			}
			case 2 -> {
				strokes.add(new float[] {0.0F, 0.0F, 0.24F, 0.0F});
				strokes.add(new float[] {0.24F, 0.0F, 0.24F, 0.2F});
			}
			default -> {
				strokes.add(new float[] {-0.2F, -0.1F, -0.2F, -0.1F});
			}
		}
		return strokes.toArray(new float[0][]);
	}

	private static float strokeLight(float x, float y, float[] s) {
		float dx = s[2] - s[0], dy = s[3] - s[1];
		float lengthSq = dx * dx + dy * dy;
		float t = lengthSq < 1.0E-6F ? 0.0F : Math.max(0.0F, Math.min(1.0F, ((x - s[0]) * dx + (y - s[1]) * dy) / lengthSq));
		float d = (float) Math.hypot(x - (s[0] + dx * t), y - (s[1] + dy * t));
		return (float) Math.exp(-Math.pow(d / 0.022F, 2)) * 0.95F + 0.22F * (float) Math.exp(-Math.pow(d / 0.06F, 2));
	}

	/** Second strip: a dashed rail, a swirl line and a row of dots. */
	private static float dashes(float x, float y) {
		float dashPhase = (x * 32.0F) % 1.0F;
		float dash = dashPhase < 0.62F ? 1.0F : 0.0F;
		float soft = smooth(dashPhase / 0.04F) * (1.0F - smooth((dashPhase - 0.58F) / 0.04F));
		float band = (float) Math.exp(-Math.pow((y + 0.55F) / 0.05F, 2));
		float swirlY = 0.1F + 0.28F * (float) Math.sin(x * Math.PI * 2.0 * 6.0);
		float swirl = (float) Math.exp(-Math.pow((y - swirlY) / 0.028F, 2)) * 0.9F;
		float dotPhase = (x * 64.0F) % 1.0F;
		float dots = (float) Math.exp(-(Math.pow((dotPhase - 0.5F) / 0.14F, 2) + Math.pow((y - 0.68F) / 0.05F, 2)));
		float rim = (float) Math.exp(-Math.pow((y + 0.86F) / 0.012F, 2)) * 0.7F;
		float mask = 1.0F - smooth((Math.abs(y) - 0.86F) / 0.1F);
		return Math.min(1.0F, band * soft * dash + swirl + dots * 0.9F + rim) * mask;
	}
}
