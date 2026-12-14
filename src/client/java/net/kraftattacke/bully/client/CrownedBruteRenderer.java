package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.CrownedBruteEntity;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.PiglinRenderer;
import net.minecraft.client.renderer.entity.state.PiglinRenderState;
import net.minecraft.resources.Identifier;

/** Crowned Brute: the vanilla piglin brute model and animations with its own crowned, mantled texture. */
public class CrownedBruteRenderer extends PiglinRenderer {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/crowned_brute.png");

	public CrownedBruteRenderer(EntityRendererProvider.Context context) {
		super(context, ModelLayers.PIGLIN_BRUTE, ModelLayers.PIGLIN_BRUTE, ModelLayers.PIGLIN_BRUTE_ARMOR, ModelLayers.PIGLIN_BRUTE_ARMOR);
	}

	@Override
	public Identifier getTextureLocation(PiglinRenderState state) {
		return TEXTURE;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		// PiglinRenderer is typed on AbstractPiglin, so the provider is cast raw to fit EntityType<CrownedBruteEntity>.
		EntityRendererRegistry.register(CrownedBruteEntity.TYPE, (EntityRendererProvider) CrownedBruteRenderer::new);
	}
}
