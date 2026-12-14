package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.RiftShulkerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ShulkerRenderer;
import net.minecraft.client.renderer.entity.state.ShulkerRenderState;
import net.minecraft.resources.Identifier;

/** Rift Shulker: the vanilla shulker model and animations with its own obsidian texture. */
public class RiftShulkerRenderer extends ShulkerRenderer {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/rift_shulker.png");

	public RiftShulkerRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(ShulkerRenderState state) {
		return TEXTURE;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		EntityRendererRegistry.register(RiftShulkerEntity.TYPE, (EntityRendererProvider) RiftShulkerRenderer::new);
	}
}
