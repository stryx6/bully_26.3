package net.kraftattacke.bully.client.vfx;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;

/** A texture from the mod's resources (assets/bully/textures/...), loaded by the texture manager on first use. */
public final class ResourceFxTexture implements FxTexture {
	private final Identifier id;

	public ResourceFxTexture(Identifier id) {
		this.id = id;
	}

	@Override
	public AbstractTexture texture() {
		return Minecraft.getInstance().getTextureManager().getTexture(id);
	}
}
