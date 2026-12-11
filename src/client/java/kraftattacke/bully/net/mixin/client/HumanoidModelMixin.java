package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.item.MagicWandItem;
import net.kraftattacke.bully.item.ModItems;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pulls the supporting hand closer to the gripping hand in the wand's two-handed (bow) charge pose. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
	/** Extra inward turn of the supporting arm in radians; vanilla bow pose leaves a gap. Raise to close it more. */
	private static final float BULLY_HANDS_CLOSER = 0.17F;

	/** Limit of the inward turn, so the arm does not sink into the torso when the head is turned far to one side. */
	private static final float BULLY_MAX_TURN = 0.75F;

	@Shadow
	public ModelPart rightArm;
	@Shadow
	public ModelPart leftArm;

	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void bully$wandHandsCloser(HumanoidRenderState state, CallbackInfo ci) {
		if (state.rightArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW && state.rightHandItemStack.is(ModItems.MAGIC_WAND)) {
			leftArm.yRot = Math.min(leftArm.yRot + BULLY_HANDS_CLOSER, BULLY_MAX_TURN);
			bully$castPose(MagicWandItem.getModeId(state.rightHandItemStack), rightArm, leftArm, state.ageInTicks);
		} else if (state.leftArmPose == HumanoidModel.ArmPose.BOW_AND_ARROW && state.leftHandItemStack.is(ModItems.MAGIC_WAND)) {
			rightArm.yRot = Math.max(rightArm.yRot - BULLY_HANDS_CLOSER, -BULLY_MAX_TURN);
			bully$castPose(MagicWandItem.getModeId(state.leftHandItemStack), leftArm, rightArm, state.ageInTicks);
		}
	}

	/** Per-spell body language while charging: main = wand arm, off = the other arm. Offsets stack on top of the bow pose. */
	private static void bully$castPose(String mode, ModelPart main, ModelPart off, float t) {
		float sway = (float) Math.sin(t * 0.3F);
		float shake = (float) Math.sin(t * 1.7F);
		switch (mode) {
			case "red" -> { // spear throw: wand arm cocked back and up
				main.xRot -= 0.35F;
				main.yRot -= 0.25F;
				off.xRot += 0.15F;
			}
			case "blue" -> { // frost: both arms spread up and out, slow breathing
				main.xRot -= 0.45F + 0.05F * sway;
				off.xRot -= 0.45F - 0.05F * sway;
				main.zRot += 0.35F;
				off.zRot -= 0.35F;
			}
			case "green" -> { // bloom: open arms swaying like a growing plant
				main.zRot += 0.5F + 0.1F * sway;
				off.zRot -= 0.5F - 0.1F * sway;
				main.xRot -= 0.2F;
				off.xRot -= 0.2F;
			}
			case "yellow" -> { // storm: wand arm thrust straight up
				main.xRot -= 0.9F;
				off.xRot -= 0.2F;
				off.zRot -= 0.25F;
			}
			case "purple" -> { // black hole: both hands pushed forward, trembling
				main.xRot -= 0.2F + 0.02F * shake;
				off.xRot -= 0.2F - 0.02F * shake;
				main.yRot -= 0.1F;
				off.yRot += 0.1F;
			}
			case "black" -> { // shadow step: arms drawn in across the body
				main.xRot += 0.2F;
				main.yRot += 0.5F;
				off.yRot -= 0.5F;
				off.xRot += 0.25F;
			}
			default -> { }
		}
	}
}
