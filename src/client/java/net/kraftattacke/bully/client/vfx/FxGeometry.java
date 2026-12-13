package net.kraftattacke.bully.client.vfx;

import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import net.kraftattacke.bully.Bully;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * Draws the effect quads in four fixed layers, one render pass on the main target.
 * Structure ported and trimmed from God Wand's GodWandGeometry (https://github.com/HyIsNoob/god-wand, MIT, Copyright (c) 2026 HyIsNoob), see NOTICE.
 * A RenderType would sort the layers by a seeded key; here smoke always darkens first, light is always added last.
 */
public final class FxGeometry {
	/** Draw order. SOLID is opaque geometry that writes depth, so a lance reads as an object from every angle; the rest blend. */
	public enum Layer { SOLID, BODY, SHADE, GLOW, INVERT }

	private static final Map<Layer, RenderPipeline> PIPELINES = new EnumMap<>(Layer.class);
	/** What one buffer holds: a layer drawn with the small effect atlas (seal null) or with the circle texture of a spell. */
	private record Key(Layer layer, SealTexture seal) {
	}

	private static final Map<Key, ByteBufferBuilder> ARENAS = new HashMap<>();
	private static final Map<Key, BufferBuilder> OPEN = new LinkedHashMap<>();
	private static final List<Object[]> PENDING = new ArrayList<>();
	private static ProjectionMatrixBuffer projectionBuffer;

	private FxGeometry() {
	}

	/** Builds and registers the pipelines; must run before the first resource reload compiles shaders. */
	public static void init() {
		try {
			Method register = RenderPipelines.class.getDeclaredMethod("register", RenderPipeline.class);
			register.setAccessible(true);
			for (Layer layer : Layer.values()) {
				RenderPipeline pipeline = buildPipeline(layer);
				PIPELINES.put(layer, pipeline);
				register.invoke(null, pipeline);
			}
		} catch (ReflectiveOperationException e) {
			Bully.LOGGER.error("Effect pipelines could not be registered, the spell effect layer stays off", e);
			PIPELINES.clear();
		}
	}

	public static boolean ready() {
		return !PIPELINES.isEmpty();
	}

	private static RenderPipeline buildPipeline(Layer layer) {
		BlendFunction blend = switch (layer) {
			case SOLID -> null;
			case BODY -> BlendFunction.TRANSLUCENT;
			case SHADE -> new BlendFunction(BlendFactor.ZERO, BlendFactor.ONE_MINUS_SRC_COLOR);
			case GLOW -> new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE);
			case INVERT -> new BlendFunction(BlendFactor.ONE_MINUS_DST_COLOR, BlendFactor.ONE_MINUS_SRC_COLOR);
		};
		BindGroupLayout bindings = BindGroupLayout.builder()
				.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
				.withUniform("Projection", UniformType.UNIFORM_BUFFER)
				.withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
				.build();
		return RenderPipeline.builder()
				.withLocation(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "fx/" + layer.name().toLowerCase()))
				.withVertexShader("core/position_tex_color").withFragmentShader("core/position_tex_color")
				.withBindGroupLayout(bindings)
				.withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(false)
				.withColorTargetState(new ColorTargetState(Optional.ofNullable(blend), ColorTargetState.DEFAULT.format(), ColorTargetState.WRITE_ALL))
				.withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), layer == Layer.SOLID))
				.build();
	}

	/** Quad writer for one layer with the small effect atlas; the first call of a frame opens it. */
	public static BufferBuilder begin(Layer layer) {
		return begin(layer, null);
	}

	/** Quad writer for one layer with a spell's circle texture. */
	public static BufferBuilder begin(Layer layer, SealTexture seal) {
		return OPEN.computeIfAbsent(new Key(layer, seal), key -> new BufferBuilder(ARENAS.computeIfAbsent(key, k -> new ByteBufferBuilder(1 << 20)), PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR));
	}

	/** Draws everything written this frame. view = the camera rotation, geometry is camera relative. */
	public static void flush(Matrix4fc view, Matrix4f projection) {
		if (PIPELINES.isEmpty()) {
			OPEN.clear();
			return;
		}
		PENDING.clear();
		// layers in order, and inside a layer the small atlas before the circles
		List<Key> keys = new ArrayList<>(OPEN.keySet());
		keys.sort(Comparator.comparingInt((Key k) -> k.layer().ordinal()).thenComparingInt(k -> k.seal() == null ? 0 : 1));
		for (Key key : keys) {
			MeshData mesh = OPEN.remove(key).build();
			if (mesh != null) {
				PENDING.add(new Object[] {key, mesh});
			}
		}
		OPEN.clear();
		if (PENDING.isEmpty()) {
			return;
		}
		try {
			draw(view, projection);
		} finally {
			for (Object[] pending : PENDING) {
				((MeshData) pending[1]).close();
			}
			PENDING.clear();
			ARENAS.values().forEach(ByteBufferBuilder::clear);
		}
	}

	private static void draw(Matrix4fc view, Matrix4f projection) {
		Minecraft client = Minecraft.getInstance();
		AbstractTexture atlas = FxAtlas.texture();
		if (atlas == null) {
			return;
		}
		var target = client.gameRenderer.mainRenderTarget();
		var device = RenderSystem.getDevice();
		if (projectionBuffer == null) {
			projectionBuffer = new ProjectionMatrixBuffer("bully fx projection");
		}
		GpuBufferSlice projectionSlice = projectionBuffer.getBuffer(projection);
		GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTransform(new Matrix4f(view), new Vector4f(1.0F), new Vector3f(), new Matrix4f());

		int count = PENDING.size();
		int bytes = 0;
		for (Object[] pending : PENDING) {
			bytes += ((MeshData) pending[1]).vertexBuffer().remaining();
		}
		ByteBuffer upload = ByteBuffer.allocateDirect(bytes);
		long[] offsets = new long[count];
		long[] sizes = new long[count];
		GpuBuffer[] indexBuffers = new GpuBuffer[count];
		RenderSystem.AutoStorageIndexBuffer[] sequentials = new RenderSystem.AutoStorageIndexBuffer[count];
		int[] indexCounts = new int[count];
		long offset = 0;
		for (int i = 0; i < count; i++) {
			MeshData mesh = (MeshData) PENDING.get(i)[1];
			var state = mesh.drawState();
			indexCounts[i] = state.indexCount();
			sequentials[i] = RenderSystem.getSequentialBuffer(state.primitiveTopology());
			indexBuffers[i] = sequentials[i].getBuffer(indexCounts[i]);
			sizes[i] = (long) state.vertexCount() * state.format().getVertexSize();
			offsets[i] = offset;
			offset += sizes[i];
			upload.put(mesh.vertexBuffer());
		}
		upload.flip();
		GpuBuffer vertices = device.createBuffer(() -> "Bully effect geometry", GpuBuffer.USAGE_VERTEX, upload);
		try {
			var encoder = device.createCommandEncoder();
			try (var pass = encoder.createRenderPass(() -> "Bully effect layers", target.getColorTextureView(), Optional.empty(),
					target.getDepthTextureView(), OptionalDouble.empty())) {
				pass.setUniform("Projection", projectionSlice);
				for (int i = 0; i < count; i++) {
					Key key = (Key) PENDING.get(i)[0];
					AbstractTexture bound = key.seal() == null ? atlas : key.seal().texture();
					if (bound == null) {
						continue;
					}
					pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINES.get(key.layer())));
					pass.setUniform("DynamicTransforms", transform);
					pass.setUniform("Sampler0", bound.getTextureView(), bound.getSampler());
					pass.setVertexBuffer(0, vertices.slice(offsets[i], sizes[i]));
					pass.setIndexBuffer(indexBuffers[i], sequentials[i].type());
					pass.drawIndexed(indexCounts[i], 1, 0, 0, 0);
				}
			}
			encoder.submit();
		} finally {
			RenderSystem.queueFencedTask(vertices::close);
		}
	}
}
