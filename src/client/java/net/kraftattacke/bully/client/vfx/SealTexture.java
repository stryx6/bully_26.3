package net.kraftattacke.bully.client.vfx;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The 1024 px sprites of one spell's circle: outer ring on top, inner seal below, drawn from its SealDesign on a background thread.
 * Both layers hold sqrt(light) in rgb and the light in alpha, so the same sprite works as additive light (rgb times alpha) and as a
 * solid body (alpha shapes the colour).
 */
public final class SealTexture {
	public static final int SIZE = 1024;
	private static final float INSET = 1.5F;
	private static final Map<String, SealTexture> BY_ID = new HashMap<>();

	private final SealDesign design;
	private final Identifier id;
	private volatile int[] pixels;
	private DynamicTexture texture;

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
			for (int py = 0; py < SIZE; py++) {
				for (int px = 0; px < SIZE; px++) {
					float x = ((px + 0.5F) / SIZE) * 2.0F - 1.0F, y = ((py + 0.5F) / SIZE) * 2.0F - 1.0F;
					float light = Math.hypot(x, y) > 0.97 ? 0.0F : (layer == 0 ? design.outer(x, y) : design.inner(x, y));
					light = Math.max(0.0F, Math.min(1.0F, light));
					int a = Math.round(light * 255.0F);
					int c = Math.round((float) Math.sqrt(light) * 255.0F);
					out[(layer * SIZE + py) * SIZE + px] = (a << 24) | (c << 16) | (c << 8) | c;
				}
			}
		}
		pixels = out;
	}

	/** The uploaded texture, or null while it is still being drawn. Call on the render thread. */
	public AbstractTexture texture() {
		if (texture == null && pixels != null) {
			NativeImage image = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE * 2, false);
			for (int y = 0; y < SIZE * 2; y++) {
				for (int x = 0; x < SIZE; x++) {
					image.setPixelABGR(x, y, pixels[y * SIZE + x]);
				}
			}
			texture = new DynamicTexture(() -> "bully fx seal " + design.id(), image);
			Minecraft.getInstance().getTextureManager().register(id, texture);
			pixels = null;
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
