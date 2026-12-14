package net.kraftattacke.bully.mixin;

import net.kraftattacke.bully.worldgen.EchoShrine;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SculkShriekerBlockEntity.class)
public abstract class SculkShriekerMixin {
	// Shriekers in an Echo Shrine never warn or summon, whatever can_summon says.
	@Inject(method = "canRespond", at = @At("HEAD"), cancellable = true)
	private void bully$noWardenInShrine(ServerLevel level, CallbackInfoReturnable<Boolean> cir) {
		if (EchoShrine.isInside(level, ((SculkShriekerBlockEntity) (Object) this).getBlockPos())) cir.setReturnValue(false);
	}

	// ...but a shriek still blinds everyone nearby, like the vanilla warning does.
	@Inject(method = "shriek", at = @At("TAIL"))
	private void bully$darknessInShrine(ServerLevel level, Entity source, CallbackInfo ci) {
		var pos = ((SculkShriekerBlockEntity) (Object) this).getBlockPos();
		if (EchoShrine.isInside(level, pos)) Warden.applyDarknessAround(level, Vec3.atCenterOf(pos), null, 40);
	}
}
