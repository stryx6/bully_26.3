package net.kraftattacke.bully.client;

import net.kraftattacke.bully.entity.EmberBoltEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** The Ember bolt is drawn entirely by its trail particles (flames, embers, smoke); the entity itself has no model. */
public class EmberBoltRenderer extends EntityRenderer<EmberBoltEntity, EntityRenderState> {
	public EmberBoltRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public EntityRenderState createRenderState() {
		return new EntityRenderState();
	}
}
