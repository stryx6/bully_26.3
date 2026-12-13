package net.kraftattacke.bully.client.vfx;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.renderer.texture.AbstractTexture;

/** A texture with all its mip levels given (RGBA, ABGR ints), sampled linear with linear mip filtering, so fine lines stay clean at a distance. */
final class MippedTexture extends AbstractTexture {
	MippedTexture(String label, int[][] levels, int width, int height) {
		var device = RenderSystem.getDevice();
		this.texture = device.createTexture(() -> label, GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST, GpuFormat.RGBA8_UNORM, width, height, 1, levels.length);
		this.textureView = device.createTextureView(this.texture, 0, levels.length);
		this.sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true);
		var encoder = device.createCommandEncoder();
		for (int level = 0; level < levels.length; level++) {
			int w = Math.max(1, width >> level), h = Math.max(1, height >> level);
			NativeImage image = new NativeImage(NativeImage.Format.RGBA, w, h, false);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					image.setPixelABGR(x, y, levels[level][y * w + x]);
				}
			}
			encoder.writeToTexture(this.texture, image, level, 0, 0, 0);
			image.close();
		}
	}
}
