package net.kraftattacke.bully.client;

import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;

/** OLD GeckoLib renderer, kept until the vanilla VaelithRenderer is confirmed in game (switch back in BullyClient). Fallen Seraph: one GeckoLib model per boss phase (vaelith_phase_1..3). */
public class VaelithGeoRenderer extends GeoEntityRenderer<VaelithEntity, EntityRenderState> {
	private static final DataTicket<Integer> PHASE = DataTicket.create("bully_seraph_phase", Integer.class);
	private static final DataTicket<Boolean> SCYTHE = DataTicket.create("bully_seraph_scythe", Boolean.class);
	private static final DataTicket<Integer> ENTITY_ID = DataTicket.create("bully_seraph_id", Integer.class);

	public VaelithGeoRenderer(EntityRendererProvider.Context context) {
		super(context, new Model());
		// the bow is part of the model now (bones "bow"/"bow_string"), no item-in-hand layer
	}

	/** Only the weapon in hand is drawn: bone "scythe" while holdsScythe(), bone "bow" (with its strings) otherwise. Scale 0 hides a bone and its children. */
	@Override
	public void adjustRenderPose(RenderPassInfo<EntityRenderState> info) {
		super.adjustRenderPose(info);
		boolean scythe = info.getGeckolibData(SCYTHE);
		info.model().getBone(scythe ? "bow" : "scythe").ifPresent(bone -> info.addBoneUpdater((pass, bones) -> bones.get(bone).setScale(0.0F, 0.0F, 0.0F)));
		int id = info.getOrDefaultGeckolibData(ENTITY_ID, -1);
		for (String name : new String[] {"right_hand", "scythe"}) { // world positions for the slash trails (SeraphSlashFx)
			info.addBonePositionListener(name, (world, model, local) -> SeraphSlashFx.bone(id, name, world));
		}
		info.addLocatorPositionListener("scythe_tip", (world, model, local) -> SeraphSlashFx.bone(id, "scythe_tip", world)); // no-op until the model has it
	}

	private static final class Model extends GeoModel<VaelithEntity> {
		private static int phase(GeoRenderState state) {
			return Math.max(1, Math.min(3, state.getOrDefaultGeckolibData(PHASE, 1)));
		}

		@Override
		public Identifier getModelResource(GeoRenderState state) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "vaelith_phase_" + phase(state));
		}

		@Override
		public Identifier getTextureResource(GeoRenderState state) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/vaelith_phase_" + phase(state) + ".png");
		}

		@Override
		public Identifier getAnimationResource(VaelithEntity entity) {
			return Identifier.fromNamespaceAndPath(Bully.MOD_ID, "vaelith");
		}

		@Override
		public void addAdditionalStateData(VaelithEntity entity, Object relatedObject, GeoRenderState state) {
			state.addGeckolibData(PHASE, entity.syncedPhase());
			state.addGeckolibData(SCYTHE, entity.holdsScythe());
			state.addGeckolibData(ENTITY_ID, entity.getId());
		}
	}
}
