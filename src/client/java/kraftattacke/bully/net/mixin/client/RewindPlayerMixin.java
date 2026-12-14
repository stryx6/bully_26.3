package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.client.RewindClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the rewind place the player right before the movement packet is built. */
@Mixin(LocalPlayer.class)
public abstract class RewindPlayerMixin {
	@Inject(method = "sendPosition", at = @At("HEAD"))
	private void bully$rewind(CallbackInfo info) {
		RewindClient.beforeSendPosition((LocalPlayer) (Object) this);
	}
}
