package net.kraftattacke.bully.client;

import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SeraphArrow;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.ArrowRenderState;
import net.minecraft.resources.Identifier;

public class SeraphArrowRenderer extends ArrowRenderer<SeraphArrow, ArrowRenderState> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/projectiles/seraph_arrow.png");

	public SeraphArrowRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	protected Identifier getTextureLocation(ArrowRenderState state) {
		return TEXTURE;
	}

	/** Light arrow: always fully lit, even in caves. */
	@Override
	protected int getBlockLightLevel(SeraphArrow arrow, net.minecraft.core.BlockPos pos) {
		return 15;
	}

	@Override
	public ArrowRenderState createRenderState() {
		return new ArrowRenderState();
	}
}
