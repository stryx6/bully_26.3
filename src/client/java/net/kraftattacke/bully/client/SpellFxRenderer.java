package net.kraftattacke.bully.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.SpellFxEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the GeckoLib spell effects fullbright and translucent; the radius from the server scales the model. */
public class SpellFxRenderer extends GeoEntityRenderer<SpellFxEntity, EntityRenderState> {
	private static final DataTicket<String> KIND = DataTicket.create("bully_kind", String.class);
	private static final DataTicket<String> NAMES = DataTicket.create("bully_names", String.class);
	private static final DataTicket<Float> AGE = DataTicket.create("bully_age", Float.class);
	private static final DataTicket<Float> TAIL = DataTicket.create("bully_tail", Float.class);
	private static final DataTicket<Float> RADIUS = DataTicket.create("bully_radius", Float.class);
	private static final DataTicket<Float> YAW = DataTicket.create("bully_yaw", Float.class);
	private static final DataTicket<Float> PITCH = DataTicket.create("bully_pitch", Float.class);

	public SpellFxRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
	}

	@Override
	public void extractRenderState(SpellFxEntity entity, EntityRenderState state, float partialTick) {
		super.extractRenderState(entity, state, partialTick);
		state.lightCoords = 0xF000F0;
	}

	@Override
	public RenderType getRenderType(EntityRenderState state, Identifier texture) {
		return RenderTypes.entityTranslucent(texture);
	}

	@Override
	public boolean shouldRender(SpellFxEntity entity, Frustum frustum, double x, double y, double z, float partialTick) {
		return true;
	}

	/** Replaces the default entity facing: the effect is turned by the yaw and pitch the spawner chose. */
	@Override
	public void adjustRenderPose(RenderPassInfo<EntityRenderState> info) {
		info.poseStack().mulPose(new org.joml.Matrix4f().rotateY((float) Math.toRadians(info.getOrDefaultGeckolibData(YAW, 0.0F))));
		info.poseStack().mulPose(new org.joml.Matrix4f().rotateX((float) Math.toRadians(info.getOrDefaultGeckolibData(PITCH, 0.0F))));
	}

	@Override
	public void scaleModelForRender(RenderPassInfo<EntityRenderState> info, float widthScale, float heightScale) {
		super.scaleModelForRender(info, widthScale, heightScale);
		String kind = info.getOrDefaultGeckolibData(KIND, "");
		float radius = info.getOrDefaultGeckolibData(RADIUS, 1.0F);
		switch (kind) {
			case "hole" -> info.poseStack().scale(radius / 4.0F, radius / 4.0F, radius / 4.0F); // modelled for a radius of 4 blocks
			case "frost", "bloom" -> info.poseStack().scale(radius / 4.0F, radius / 4.0F, radius / 4.0F); // modelled for a radius of 4 blocks
			case "ember" -> info.poseStack().scale(radius, 1.0F, radius);
			case "storm_ring" -> info.poseStack().scale(radius, 1.0F, radius); // width follows the radius, the cloud stays 9 blocks up
			case "vines" -> info.poseStack().scale(radius / 2.0F, radius / 2.0F, radius / 2.0F); // modelled around a 2 block tall target; radius carries the target height
			default -> {
			}
		}
		// soft pop: grow in over 3 ticks (ease-out) and, without an own closing animation, shrink out over the last 3
		float in = Math.min(1.0F, info.getOrDefaultGeckolibData(AGE, 3.0F) / 3.0F);
		float out = Math.min(1.0F, Math.max(0.0F, info.getOrDefaultGeckolibData(TAIL, 99.0F) / 3.0F));
		float grow = 1.0F - (1.0F - in) * (1.0F - in);
		float k = Math.max(0.04F, (0.4F + 0.6F * grow) * out * out * (3.0F - 2.0F * out));
		if (!"ember_spear".equals(kind)) {
			info.poseStack().scale(k, k, k);
		}
	}

	private static final class Model extends GeoModel<SpellFxEntity> {
		/** names = "model:atlas", set per frame from the entity. */
		private static String[] names(GeoRenderState state) {
			return state.getGeckolibData(NAMES).split(":");
		}

		@Override
		public Identifier getModelResource(GeoRenderState state) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "effects/" + names(state)[0]);
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/effect/atlas_" + names(state)[1] + ".png");
		}

		@Override
		public Identifier getAnimationResource(SpellFxEntity entity) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "effects/" + entity.modelName());
		}

		@Override
		public void addAdditionalStateData(SpellFxEntity entity, Object relatedObject, GeoRenderState state) {
			state.addGeckolibData(KIND, entity.kind);
			state.addGeckolibData(NAMES, entity.modelName() + ":" + entity.atlasName());
			state.addGeckolibData(RADIUS, entity.radius);
			state.addGeckolibData(AGE, entity.age() + Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
			// ticks left until discard, only for models that have no closing animation of their own
			state.addGeckolibData(TAIL, entity.endTicks() > 0 ? 99.0F : entity.life - entity.age());
			state.addGeckolibData(YAW, entity.yawDeg);
			state.addGeckolibData(PITCH, entity.pitchDeg);
		}
	}
}
