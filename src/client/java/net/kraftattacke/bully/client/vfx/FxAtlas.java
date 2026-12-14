package net.kraftattacke.bully.client.vfx;

import com.mojang.blaze3d.platform.NativeImage;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The small effect sprites, drawn in code: 256 px cells. Nothing is loaded from disk. The magic circle seals have their own
 * 1024 px textures, see SealTexture.
 * Grey cells hold the light in rgb with alpha 255 (glow and shade layers read them premultiplied), the alpha cells in the
 * last row carry their shape in alpha for the body layer. Every falloff reaches 0 well inside its cell so no quad edge ever shows.
 */
public final class FxAtlas {
	public static final Identifier ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fx/atlas");
	private static final int CELL = 256;
	private static final int WIDTH = 1024;
	private static final int HEIGHT = 3584;
	/** Half a texel in from the cell border, so linear filtering never reaches the next cell. */
	private static final float INSET = 1.5F;

	/** column, row, width and height in cells. */
	public enum Cell {
		HALO(0, 0, 1, 1), STAR(1, 0, 1, 1), STREAK(2, 0, 1, 1), SMOKE(3, 0, 1, 1),
		RING(0, 1, 1, 1), CORE(1, 1, 1, 1), FIBRE(2, 1, 1, 1), RAYS(3, 1, 1, 1),
		SMOKE_A(0, 4, 1, 1), SOFT_A(1, 4, 1, 1), BODY_A(2, 4, 1, 1), DISC_A(3, 4, 1, 1),
			SPEAR_0(0, 7, 4, 1), SPEAR_1(0, 8, 4, 1), SPEAR_2(0, 9, 4, 1), SPEAR_3(0, 10, 4, 1),
		SPEAR_LIGHT_0(0, 11, 4, 1), SPEAR_LIGHT_1(0, 12, 4, 1), SPEAR_LIGHT_2(0, 13, 4, 1),
		/** The dark red floor of the ground circle: deep red at the rim, near black at the centre, painted with its colours. */
		FILL(0, 5, 1, 1);

		public final float u0, v0, u1, v1;
		final int col, row, size, height;

		Cell(int col, int row, int w, int h) {
			this.col = col;
			this.row = row;
			this.size = w;
			this.height = h;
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
		alpha(out, Cell.SMOKE_A, (x, y) -> smoke(x, y, 29));
		alpha(out, Cell.SOFT_A, (x, y) -> (float) Math.pow(Math.max(0.0, 1.0 - Math.hypot(x, y) / 0.94), 1.4));
		alpha(out, Cell.BODY_A, FxAtlas::bodyGradient);
		alpha(out, Cell.DISC_A, FxAtlas::disc);
		paintSpear(out);
		paintFill(out);
		return out;
	}

	private static void grey(int[] out, Cell cell, Shape shape) {
		fill(out, cell, shape, false);
	}

	private static void alpha(int[] out, Cell cell, Shape shape) {
		fill(out, cell, shape, true);
	}

	private static void fill(int[] out, Cell cell, Shape shape, boolean alphaShape) {
		int w = cell.size * CELL, h = cell.height * CELL;
		for (int py = 0; py < h; py++) {
			for (int px = 0; px < w; px++) {
				float x = ((px + 0.5F) / w) * 2.0F - 1.0F;
				float y = ((py + 0.5F) / h) * 2.0F - 1.0F;
				put(out, cell, px, py, shape.at(x, y), alphaShape);
			}
		}
	}

	private static void put(int[] out, Cell cell, int px, int py, float light, boolean alphaShape) {
		int v = Math.round(Math.max(0.0F, Math.min(1.0F, light)) * 255.0F);
		int abgr = alphaShape ? (v << 24) | 0xFFFFFF : 0xFF000000 | (v << 16) | (v << 8) | v;
		out[(cell.row * CELL + py) * WIDTH + cell.col * CELL + px] = abgr;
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


	// ------------------------------------------------------------------ the lance, painted

	// ------------------------------------------------------------------ the lance, painted

	/** The lance in four frames, so its flames move when the frames are cycled. SPEAR_n holds colour and opacity, SPEAR_LIGHT_n the same shape as light (the last light frame is shared). */
	public static final Cell[] SPEAR_FRAMES = {Cell.SPEAR_0, Cell.SPEAR_1, Cell.SPEAR_2, Cell.SPEAR_3};
	public static final Cell[] SPEAR_LIGHT_FRAMES = {Cell.SPEAR_LIGHT_0, Cell.SPEAR_LIGHT_1, Cell.SPEAR_LIGHT_2, Cell.SPEAR_LIGHT_2};

	/**
	 * Half width of the fire spear at x 0..1 (tail to head) for one frame. All flame, no wood and no metal: a white-hot blade with a hard
	 * point, behind it a shaft of twisting flame tongues whose edges lick differently in every frame, and a tail of loose tongues.
	 */
	private static float spearHalfWidth(float x, int frame) {
		float phase = frame * 1.7F;
		if (x < 0.60F) {
			// shaft and tail: width swells and thins along it, the edge crawls with the frame
			float swell = 0.17F + 0.045F * (float) Math.sin(x * 23.0F - phase) + 0.025F * (float) Math.sin(x * 51.0F + phase * 1.9F);
			float tail = x < 0.28F ? (float) Math.pow(x / 0.28F, 0.8) : 1.0F;
			float tongues = x < 0.28F ? 0.55F + 0.45F * (float) Math.abs(Math.sin(x * 38.0F + phase)) : 1.0F;
			return swell * tail * tongues * (0.85F + 0.15F * (x / 0.6F));
		}
		// the head grows out of the shaft and flares into the blade: licks of flame at the base, widest a quarter in, straight edges to the point
		float t = (x - 0.60F) / 0.385F;
		if (t > 1.0F) {
			return 0.0F;
		}
		float widest = 0.26F;
		float blade = t < 0.25F ? 0.17F + (widest - 0.17F) * (float) Math.sin(0.5 * Math.PI * t / 0.25) : widest * (1.0F - t) / 0.75F;
		float licks = t < 0.12F ? 0.06F * (float) Math.abs(Math.sin(t * 60.0F + phase)) : 0.0F;
		return blade + licks;
	}

	private static void paintSpear(int[] out) {
		int w = 4 * CELL, h = CELL;
		for (int frame = 0; frame < 4; frame++) {
			float phase = frame * 1.7F;
			for (int py = 0; py < h; py++) {
				for (int px = 0; px < w; px++) {
					float x = (px + 0.5F) / w;
					float y = ((py + 0.5F) / h) * 2.0F - 1.0F;
					float half = spearHalfWidth(x, frame);
					float edge = half - Math.abs(y);
					float coverage = half <= 1.0E-4F ? 0.0F : Math.max(0.0F, Math.min(1.0F, edge / 0.014F + 0.5F));
					float rel = half <= 1.0E-4F ? 1.0F : Math.abs(y) / half;
					int rgb;
					float opacity;
					if (x < 0.60F) {
						// twisting tongues: diagonal bands of yellow-orange and red wind along the shaft
						float twist = 0.5F + 0.5F * (float) Math.sin(x * 46.0F + y * 7.0F - phase * 1.3F);
						int base = mixRgb(0xFF8A1E, 0xFFD060, twist);
						rgb = mixRgb(base, 0xFFF0A0, smooth(1.0F - rel * 1.6F) * 0.8F);
						rgb = mixRgb(rgb, 0xD83A0C, smooth((rel - 0.55F) / 0.45F) * 0.9F);
						opacity = 0.95F;
						if (x < 0.28F) {
							rgb = mixRgb(rgb, 0xD83A0C, 1.0F - x / 0.28F);
							opacity = 0.95F * (float) Math.pow(x / 0.28F, 0.5);
						}
					} else {
						// the blade: white-hot ridge and core, yellow body, orange rim, dark red outline
						int body = mixRgb(0xFFFFFF, 0xFFE060, smooth(rel * 1.4F));
						rgb = mixRgb(body, 0xFF8A1E, smooth((rel - 0.55F) / 0.4F));
						rgb = mixRgb(rgb, 0xC83A0C, smooth((rel - 0.9F) / 0.1F));
						opacity = 0.98F;
					}
					float a = coverage * opacity;
					int abgr = ((int) (a * 255.0F) << 24) | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
					Cell cell = SPEAR_FRAMES[frame];
					out[(cell.row * CELL + py) * WIDTH + px] = abgr;
					if (frame < 3) {
						float hot = (x > 0.60F ? 1.0F : 0.5F) * (1.0F - 0.6F * rel);
						float lum = coverage * Math.min(1.0F, hot + (x > 0.60F ? 0.25F : 0.0F)) * (x < 0.28F ? (float) Math.pow(x / 0.28F, 0.6) : 1.0F);
						int v = Math.round(Math.max(0.0F, Math.min(1.0F, lum)) * 255.0F);
						out[(SPEAR_LIGHT_FRAMES[frame].row * CELL + py) * WIDTH + px] = 0xFF000000 | (v << 16) | (v << 8) | v;
					}
				}
			}
		}
	}

	private static int mixRgb(int a, int b, float t) {
		t = Math.max(0.0F, Math.min(1.0F, t));
		int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return r << 16 | g << 8 | bl;
	}

	/** The ground circle's floor: a disc in flat bands of the lance palette, deep red in the middle and red towards the rim. */
	private static void paintFill(int[] out) {
		for (int py = 0; py < CELL; py++) {
			for (int px = 0; px < CELL; px++) {
				float x = ((px + 0.5F) / CELL) * 2.0F - 1.0F, y = ((py + 0.5F) / CELL) * 2.0F - 1.0F;
				float r = (float) Math.hypot(x, y);
				// flat bands, deep red inside and red towards the rim
				int rgb = r < 0.6F ? FxPalette.LANCE_DEEP_RED : FxPalette.LANCE_RED;
				float a = 1.0F - smooth((r - 0.93F) / 0.03F);
				int abgr = ((int) (a * 255.0F) << 24) | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
				out[(Cell.FILL.row * CELL + py) * WIDTH + px] = abgr;
			}
		}
	}
}
