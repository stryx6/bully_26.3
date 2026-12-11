package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SculkGolemEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IronGolemRenderer;
import net.minecraft.client.renderer.entity.state.IronGolemRenderState;
import net.minecraft.resources.Identifier;

/** Sculk Golem: the vanilla iron golem model and animations with its own sculk-grown texture. */
public class SculkGolemRenderer extends IronGolemRenderer {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/sculk_golem.png");

	public SculkGolemRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(IronGolemRenderState state) {
		return TEXTURE;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		EntityRendererRegistry.register(SculkGolemEntity.TYPE, (EntityRendererProvider) SculkGolemRenderer::new);
	}
}
