package net.kraftattacke.bully.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.kraftattacke.bully.Bully;
import net.kraftattacke.bully.block.SeraphAltarBlock;
import net.kraftattacke.bully.block.SeraphAltarBlockEntity;
import net.kraftattacke.bully.entity.VaelithEntity;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Unused Seraph altar: the Seraph Bow is shown on the pedestal like a dropped item that spins and bobs, and the
 * Fallen Seraph sealed in its crystal (clip "sealed", no weapons) floats above until the summon.
 */
public class SeraphAltarRenderer implements BlockEntityRenderer<SeraphAltarBlockEntity, SeraphAltarRenderer.State> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(Bully.MOD_ID, "textures/entity/vaelith_phase_1.png");

	/** Size of the shown bow; 1 = exactly as large as a dropped one. */
	private static final float BOW_SCALE = 1.4F;
	/** Top of the pedestal. */
	private static final float BOW_BOTTOM = 14.0F / 16.0F;

	public static class State extends BlockEntityRenderState {
		boolean bow;
		final ItemStackRenderState bowItem = new ItemStackRenderState();
		float bowYaw;
		float bowBob;
		boolean show;
		float time;
		int bossLight;
		final VaelithRenderState boss = new VaelithRenderState();
	}

	private final VaelithModel model;
	private final ItemModelResolver items;

	public SeraphAltarRenderer(BlockEntityRendererProvider.Context context) {
		model = new VaelithModel(context.bakeLayer(VaelithModel.LAYERS[0]), 1);
		items = context.itemModelResolver();
	}

	public static void register() {
		BlockEntityRendererRegistry.register(SeraphAltarBlockEntity.TYPE, SeraphAltarRenderer::new);
	}

	@Override
	public State createRenderState() {
		State state = new State();
		state.boss.hideWeapons = true;
		state.boss.animations.put("sealed", SealedCrystal.LOOP);
		return state;
	}

	@Override
	public void extractRenderState(SeraphAltarBlockEntity altar, State state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
		BlockEntityRenderState.extractBase(altar, state, breakProgress);
		Level level = altar.getLevel();
		state.bow = level != null && !altar.getBlockState().getValue(SeraphAltarBlock.USED);
		if (state.bow) {
			BlockPos pos = altar.getBlockPos();
			// like a dropped item (ItemEntity): spins around the vertical axis and bobs, independent of the viewer; the pos gives each altar its own phase
			float age = level.getGameTime() + partialTick;
			float phase = (pos.asLong() & 0xFF) / 255.0F * (float) (Math.PI * 2.0);
			state.bowYaw = (float) Math.toDegrees(age / 20.0F + phase);
			state.bowBob = Mth.sin(age / 10.0F + phase) * 0.1F + 0.1F;
			items.updateForTopItem(state.bowItem, new ItemStack(ModItems.SERAPH_BOW), ItemDisplayContext.GROUND, level, null, (int) pos.asLong());
		}
		// a summoned boss draws its own crystal (VaelithRenderer), so the altar's one goes the moment it exists
		state.show = level != null && !altar.getBlockState().getValue(SeraphAltarBlock.USED)
				&& level.getEntitiesOfClass(VaelithEntity.class, new AABB(altar.getBlockPos()).inflate(64)).isEmpty();
		if (!state.show) {
			return;
		}
		state.time = level.getGameTime() + partialTick;
		state.boss.ageInTicks = state.time;
		state.bossLight = LightCoordsUtil.getLightCoords(level, altar.getBlockPos().above(11));
	}

	@Override
	public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		if (state.bow) {
			submitBow(state, pose, collector);
		}
		if (!state.show) {
			return;
		}
		pose.pushPose();
		pose.translate(0.5, SealedCrystal.FEET_ABOVE_ALTAR, 0.5);
		pose.pushPose(); // same transforms as LivingEntityRenderer, facing south (body yaw 0)
		pose.rotateDegrees(Axis.YP, 180.0F);
		pose.scale(-1.0F, -1.0F, 1.0F);
		pose.translate(0.0F, -1.501F, 0.0F);
		collector.submitModel(model, state.boss, pose, RenderTypes.entityCutout(TEXTURE), state.bossLight, OverlayTexture.NO_OVERLAY, -1, null, 0);
		pose.popPose();
		pose.translate(0.0F, SealedCrystal.CENTER_ABOVE_FEET, 0.0F);
		SealedCrystal.submit(pose, collector, state.time);
		pose.popPose();
	}

	private static void submitBow(State state, PoseStack pose, SubmitNodeCollector collector) {
		// like ItemEntityRenderer: the model box gives the lowest point, so the bow rests on the pedestal at any size
		float lift = (float) -state.bowItem.getModelBoundingBox().minY * BOW_SCALE;
		pose.pushPose();
		pose.translate(0.5F, BOW_BOTTOM + lift + state.bowBob, 0.5F);
		pose.rotateDegrees(Axis.YP, state.bowYaw);
		pose.scale(BOW_SCALE, BOW_SCALE, BOW_SCALE);
		// no normal tweak: like a dropped item, both faces of the spinning bow get the same diffuse light (front and back normals are symmetric)
		state.bowItem.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}

	/** The crystal floats about 6-16 blocks above the altar: keep drawing it when the altar block itself is off screen. */
	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 128;
	}
}
