package kraftattacke.bully.net.mixin.client;

import net.kraftattacke.bully.client.BossMusic;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla music quiet while the Fallen Seraph fight music plays. */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void bully$silenceDuringBoss(CallbackInfo ci) {
		if (BossMusic.active()) {
			ci.cancel();
		}
	}
}
