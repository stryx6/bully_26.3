package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.FangRavagerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RavagerRenderer;
import net.minecraft.client.renderer.entity.state.RavagerRenderState;
import net.minecraft.resources.Identifier;

/** Fang Ravager: the vanilla ravager model and animations with its own bone-plated texture. */
public class FangRavagerRenderer extends RavagerRenderer {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/fang_ravager.png");

	public FangRavagerRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(RavagerRenderState state) {
		return TEXTURE;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		// RavagerRenderer is typed on Ravager, so the provider is cast raw to fit EntityType<FangRavagerEntity>.
		EntityRendererRegistry.register(FangRavagerEntity.TYPE, (EntityRendererProvider) FangRavagerRenderer::new);
	}
}
