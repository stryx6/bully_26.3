package net.kraftattacke.bully.client.vfx;

import net.minecraft.client.renderer.texture.AbstractTexture;

/** A texture the effect layer can draw with besides its own small atlas: a spell's circle, the lance. Null while it is not ready. */
public interface FxTexture {
	AbstractTexture texture();
}
