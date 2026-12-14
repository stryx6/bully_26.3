package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.client.vfx.FxPost;
import net.kraftattacke.bully.client.vfx.FxScene;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the spell effect layer and the screen pass over it after the world and before the hand and the HUD. */
@Mixin(GameRenderer.class)
public abstract class GameRendererFxMixin {
	@Inject(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render3dHud(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/OptionsRenderState;Z)V"))
	private void bully$drawEffects(CallbackInfo ci) {
		LevelRenderState level = ((GameRenderer) (Object) this).gameRenderState().levelRenderState;
		FxScene.render(level.cameraRenderState, level.worldPartialTicks);
		FxPost.run();
	}
}
