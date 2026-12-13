package net.kraftattacke.bully.client.vfx;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.serialization.JsonOps;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.config.BullyConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostChainConfig;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;

/**
 * The screen pass over the finished world: bloom (bright pass, separable 9 tap blur, 8 god-ray taps towards a light), a dim for big
 * moments and the impact frames. Loading a chain from resources gives immutable uniform buffers, so the buffers of the passes that
 * change every frame are swapped for writable ones (the technique of God Wand's GodWandPostChain, MIT, see NOTICE).
 * Any failure switches the chain off for the rest of the session and the halo sprites carry the glow alone.
 */
public final class FxPost {
	private static final Identifier CHAIN_ID = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fx_bloom");

	private static PostChain chain;
	private static CrossFrameResourcePool pool;
	private static Projection projection;
	private static ProjectionMatrixBuffer projectionBuffer;
	private static boolean failed;
	private static int width, height;
	/** Writable uniform buffers by pass index (blur passes 1-4, composite 5). */
	private static final Map<Integer, GpuBuffer> BUFFERS = new HashMap<>();

	// what the effects ask for this frame, reset after every pass
	private static float bloomBoost;
	private static float burst, lightX = 0.5F, lightY = 0.5F;
	private static float dim;
	private static int ink;
	private static float flash;

	private FxPost() {
	}

	/** Effects call these while they draw; the values are used once by the next run() and cleared. */
	public static void light(float strength, float shafts, float screenX, float screenY) {
		bloomBoost = Math.max(bloomBoost, strength);
		burst = Math.max(burst, shafts);
		lightX = screenX;
		lightY = screenY;
	}

	public static void dim(float amount) {
		dim = Math.max(dim, amount);
	}

	public static void ink(int stage) {
		ink = Math.max(ink, stage);
	}

	public static void flash(float amount) {
		flash = Math.max(flash, amount);
	}

	/** False once the chain has failed: nothing can ink the frame then. */
	public static boolean bloomOrInkAvailable() {
		return !failed;
	}

	public static boolean bloomOn() {
		return BullyConfig.get().visuals.bloom;
	}

	/** True when some screen effect is wanted this frame. */
	private static boolean wanted() {
		return (bloomOn() && bloomBoost > 0.001F) || dim > 0.001F || ink > 0 || flash > 0.001F;
	}

	public static void run() {
		try {
			if (failed || !wanted()) {
				return;
			}
			Minecraft client = Minecraft.getInstance();
			int w = client.getWindow().getWidth(), h = client.getWindow().getHeight();
			if (w <= 0 || h <= 0) {
				return;
			}
			if (chain == null || w != width || h != height) {
				load(client, w, h);
			}
			var encoder = RenderSystem.getDevice().createCommandEncoder();
			write(encoder, 1, 1.0F, 0.0F, lightX, lightY, 0.0F, 3.0F);
			write(encoder, 2, 0.0F, 1.0F, lightX, lightY, burst, 3.0F);
			write(encoder, 3, 1.0F, 0.0F, lightX, lightY, 0.0F, 6.0F);
			write(encoder, 4, 0.0F, 1.0F, lightX, lightY, burst, 6.0F);
			float strength = bloomOn() ? 0.7F + bloomBoost * 0.3F : 0.0F;
			writeComposite(encoder, strength, dim, ink, flash);
			encoder.submit();
			chain.process(client.gameRenderer.mainRenderTarget(), pool);
			pool.endFrame();
		} catch (Exception e) {
			failed = true;
			Bully.LOGGER.error("Bloom pass failed and is switched off, the effects glow with halo sprites only", e);
			close();
		} finally {
			bloomBoost = 0.0F;
			burst = 0.0F;
			dim = 0.0F;
			ink = 0;
			flash = 0.0F;
		}
	}

	private static void load(Minecraft client, int w, int h) throws Exception {
		close();
		pool = new CrossFrameResourcePool(2);
		JsonObject definition;
		try (var reader = client.getResourceManager().openAsReader(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "post_effect/fx_bloom.json"))) {
			definition = JsonParser.parseReader(reader).getAsJsonObject();
		}
		var config = PostChainConfig.CODEC.parse(JsonOps.INSTANCE, definition).getOrThrow();
		projection = new Projection();
		projection.setupOrtho(0.1F, 1000.0F, w, h, false);
		projectionBuffer = new ProjectionMatrixBuffer("bully fx post projection");
		chain = PostChain.load(config, client.getTextureManager(), Set.of(PostChain.MAIN_TARGET_ID), CHAIN_ID, projection, projectionBuffer);
		List<PostPass> passes = field(PostChain.class, "passes", chain);
		for (int i = 1; i <= 5; i++) {
			Map<String, GpuBuffer> uniforms = field(PostPass.class, "customUniforms", passes.get(i));
			String block = i == 5 ? "CompositeConfig" : "BlurConfig";
			GpuBuffer old = uniforms.get(block);
			GpuBuffer writable = RenderSystem.getDevice().createBuffer(() -> "bully fx post uniforms", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, old.size());
			uniforms.put(block, writable);
			old.close();
			BUFFERS.put(i, writable);
		}
		width = w;
		height = h;
	}

	@SuppressWarnings("unchecked")
	private static <T> T field(Class<?> type, String name, Object owner) throws ReflectiveOperationException {
		Field f = type.getDeclaredField(name);
		f.setAccessible(true);
		return (T) f.get(owner);
	}

	private static void write(com.mojang.renderpearl.api.commands.CommandEncoder encoder, int pass, float ax, float ay, float cx, float cy, float shafts, float step) {
		GpuBuffer buffer = BUFFERS.get(pass);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			var data = Std140Builder.onStack(stack, (int) buffer.size()).putVec4(ax, ay, cx, cy).putVec4(shafts, step, 0.0F, 0.0F).get();
			encoder.writeToBuffer(buffer.slice(), data);
		}
	}

	private static void writeComposite(com.mojang.renderpearl.api.commands.CommandEncoder encoder, float strength, float dim, int ink, float flash) {
		GpuBuffer buffer = BUFFERS.get(5);
		try (MemoryStack stack = MemoryStack.stackPush()) {
			var data = Std140Builder.onStack(stack, (int) buffer.size()).putVec4(strength, dim, 0.0F, 0.0F).putVec4(ink, flash, 0.0F, 0.0F).get();
			encoder.writeToBuffer(buffer.slice(), data);
		}
	}

	public static void close() {
		if (chain != null) {
			chain.close();
			chain = null;
		}
		BUFFERS.clear();
		if (pool != null) {
			pool.close();
			pool = null;
		}
		if (projectionBuffer != null) {
			projectionBuffer.close();
			projectionBuffer = null;
		}
		width = 0;
		height = 0;
	}
}
