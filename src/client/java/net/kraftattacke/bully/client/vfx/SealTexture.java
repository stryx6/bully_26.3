package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;

import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/**
 * The 1024 px sprites of one spell's circle: outer ring on top, inner seal below, drawn from its SealDesign on a background thread.
 * Both layers hold sqrt(light) in rgb and the light in alpha, so the same sprite works as additive light (rgb times alpha) and as a
 * solid body (alpha shapes the colour).
 */
public final class SealTexture implements FxTexture {
	public static final int SIZE = 1024;
	private static final float INSET = 1.5F;
	private static final Map<String, SealTexture> BY_ID = new HashMap<>();

	private final SealDesign design;
	private final Identifier id;
	private static final int MIP_LEVELS = 9;

	private volatile int[][] levels;
	private AbstractTexture texture;

	private SealTexture(SealDesign design) {
		this.design = design;
		this.id = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fx/seal_" + design.id());
		Thread thread = new Thread(this::draw, "bully-seal-" + design.id());
		thread.setDaemon(true);
		thread.start();
	}

	/** The texture of a design, started on first use. */
	public static SealTexture of(SealDesign design) {
		return BY_ID.computeIfAbsent(design.id(), key -> new SealTexture(design));
	}

	private void draw() {
		int[] out = new int[SIZE * SIZE * 2];
		for (int layer = 0; layer < 2; layer++) {
			float[] light = new float[SIZE * SIZE];
			for (int py = 0; py < SIZE; py++) {
				for (int px = 0; px < SIZE; px++) {
					float x = ((px + 0.5F) / SIZE) * 2.0F - 1.0F, y = ((py + 0.5F) / SIZE) * 2.0F - 1.0F;
					float value = Math.hypot(x, y) > 0.97 ? 0.0F : (layer == 0 ? design.outer(x, y) : design.inner(x, y));
					light[py * SIZE + px] = Math.max(0.0F, Math.min(1.0F, value));
				}
			}
			if (design.lineArt()) {
				colourLines(light, out, layer * SIZE * SIZE);
			} else {
				colourPlain(light, out, layer * SIZE * SIZE, layer);
			}
		}
		levels = mips(out, SIZE, SIZE * 2);
	}

	/** Grey (or flat band) colours: the light is the opacity. */
	private void colourPlain(float[] light, int[] out, int offset, int layer) {
		for (int py = 0; py < SIZE; py++) {
			for (int px = 0; px < SIZE; px++) {
				float value = light[py * SIZE + px];
				int a = Math.round(value * 255.0F);
				float x = ((px + 0.5F) / SIZE) * 2.0F - 1.0F, y = ((py + 0.5F) / SIZE) * 2.0F - 1.0F;
				int band = design.shade(layer, (float) Math.hypot(x, y));
				if (band >= 0) {
					out[offset + py * SIZE + px] = (a << 24) | ((band & 0xFF) << 16) | (band & 0xFF00) | ((band >> 16) & 0xFF);
				} else {
					int c = Math.round((float) Math.sqrt(value) * 255.0F);
					out[offset + py * SIZE + px] = (a << 24) | (c << 16) | (c << 8) | c;
				}
			}
		}
	}

	/** Line art: white-hot core, yellow body, gold edge, and a soft orange halo round every line. */
	private static void colourLines(float[] light, int[] out, int offset) {
		float[] halo = blur(light, 9);
		for (int py = 0; py < SIZE; py++) {
			for (int px = 0; px < SIZE; px++) {
				int i = py * SIZE + px;
				float v = light[i];
				int rgb;
				float alpha;
				if (v >= 0.5F) {
					rgb = isCore(light, px, py) ? FxPalette.LANCE_WHITE_HOT : v >= 0.95F ? FxPalette.LANCE_YELLOW : FxPalette.LANCE_GOLD;
					alpha = Math.max(v, 0.9F);
				} else {
					float glow = Math.min(0.55F, halo[i] * 2.4F);
					rgb = v > 0.08F ? FxPalette.LANCE_GOLD : FxPalette.LANCE_ORANGE;
					alpha = Math.max(v, glow);
				}
				out[offset + i] = (Math.round(alpha * 255.0F) << 24) | ((rgb & 0xFF) << 16) | (rgb & 0xFF00) | ((rgb >> 16) & 0xFF);
			}
		}
	}

	/** The middle of a line: every neighbour two pixels away is on the line too. */
	private static boolean isCore(float[] light, int px, int py) {
		if (px < 2 || py < 2 || px >= SIZE - 2 || py >= SIZE - 2) {
			return false;
		}
		for (int dy = -2; dy <= 2; dy += 2) {
			for (int dx = -2; dx <= 2; dx += 2) {
				if (light[(py + dy) * SIZE + px + dx] < 0.9F) {
					return false;
				}
			}
		}
		return true;
	}

	/** A separable box blur of the given radius. */
	private static float[] blur(float[] source, int radius) {
		float[] mid = new float[source.length], out = new float[source.length];
		float norm = 1.0F / (radius * 2 + 1);
		for (int y = 0; y < SIZE; y++) {
			float sum = 0.0F;
			for (int x = -radius; x <= radius; x++) {
				sum += source[y * SIZE + Math.max(0, Math.min(SIZE - 1, x))];
			}
			for (int x = 0; x < SIZE; x++) {
				mid[y * SIZE + x] = sum * norm;
				sum += source[y * SIZE + Math.min(SIZE - 1, x + radius + 1)] - source[y * SIZE + Math.max(0, x - radius)];
			}
		}
		for (int x = 0; x < SIZE; x++) {
			float sum = 0.0F;
			for (int y = -radius; y <= radius; y++) {
				sum += mid[Math.max(0, Math.min(SIZE - 1, y)) * SIZE + x];
			}
			for (int y = 0; y < SIZE; y++) {
				out[y * SIZE + x] = sum * norm;
				sum += mid[Math.min(SIZE - 1, y + radius + 1) * SIZE + x] - mid[Math.max(0, y - radius) * SIZE + x];
			}
		}
		return out;
	}

	/** The mip chain: each level is the 2x2 box filter of the one above, colour and alpha separately. */
	private static int[][] mips(int[] top, int width, int height) {
		int[][] chain = new int[MIP_LEVELS][];
		chain[0] = top;
		for (int level = 1; level < MIP_LEVELS; level++) {
			int w = width >> level, h = height >> level, pw = width >> (level - 1);
			int[] source = chain[level - 1], out = new int[w * h];
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					int sum0 = 0, sum1 = 0, sum2 = 0, sum3 = 0;
					for (int k = 0; k < 4; k++) {
						int p = source[(y * 2 + (k >> 1)) * pw + x * 2 + (k & 1)];
						sum0 += p & 0xFF;
						sum1 += (p >> 8) & 0xFF;
						sum2 += (p >> 16) & 0xFF;
						sum3 += (p >>> 24) & 0xFF;
					}
					out[y * w + x] = ((sum3 / 4) << 24) | ((sum2 / 4) << 16) | ((sum1 / 4) << 8) | (sum0 / 4);
				}
			}
			chain[level] = out;
		}
		return chain;
	}

	/** The uploaded texture, or null while it is still being drawn. Call on the render thread. */
	@Override
	public AbstractTexture texture() {
		if (texture == null && levels != null) {
			texture = new MippedTexture("bully fx seal " + design.id(), levels, SIZE, SIZE * 2);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			levels = null;
		}
		return texture;
	}

	public SealDesign design() {
		return design;
	}

	/** u across a layer, 0..1. */
	public float u(double t) {
		return (float) ((INSET + t * (SIZE - 2 * INSET)) / SIZE);
	}

	/** v down a layer (0 = outer ring, 1 = inner seal), t 0..1. */
	public float v(int layer, double t) {
		return (float) ((layer * SIZE + INSET + t * (SIZE - 2 * INSET)) / (SIZE * 2));
	}
}
