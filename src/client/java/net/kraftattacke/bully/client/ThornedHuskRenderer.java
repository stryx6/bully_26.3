package net.kraftattacke.bully.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.ThornedHuskEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HuskRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;

/** Thorned Husk: the vanilla husk model and animations with its own cactus-grown texture. */
public class ThornedHuskRenderer extends HuskRenderer {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/thorned_husk.png");

	public ThornedHuskRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(ZombieRenderState state) {
		return TEXTURE;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void register() {
		// HuskRenderer is typed on Zombie, so the provider is cast raw to fit EntityType<ThornedHuskEntity>.
		EntityRendererRegistry.register(ThornedHuskEntity.TYPE, (EntityRendererProvider) ThornedHuskRenderer::new);
	}
}
