package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.client.RewindClient;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the rewind about server position corrections. TAIL runs once, on the client thread. */
@Mixin(ClientPacketListener.class)
public abstract class RewindPacketMixin {
	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void bully$rewind(ClientboundPlayerPositionPacket packet, CallbackInfo info) {
		RewindClient.onServerCorrection();
	}
}
