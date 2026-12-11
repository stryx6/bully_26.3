package kraftattacke.bully.net.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.kraftattacke.bully.client.SeraphCinematicsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fallen Seraph camera shake: rolls/pitches the world view next to the vanilla hurt tilt. */
@Mixin(GameRenderer.class)
public abstract class GameRendererShakeMixin {
	@Inject(method = "bobHurt", at = @At("HEAD"))
	private void bully$seraphShake(CameraRenderState camera, PoseStack pose, CallbackInfo ci) {
		float[] a = SeraphCinematicsClient.shakeAngles(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		if (a != null) {
			pose.rotateDegrees(Axis.ZP, a[0]);
			pose.rotateDegrees(Axis.XP, a[1]);
		}
	}
}
