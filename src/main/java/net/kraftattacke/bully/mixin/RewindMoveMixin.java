package net.kraftattacke.bully.mixin;

import java.util.Set;
import net.kraftattacke.bully.rewind.Rewind;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While a player is being rewound the client moves faster and through places the vanilla movement check rejects.
 * Positions near the recorded path skip that check; anything else gets a correction once the grace time is over.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class RewindMoveMixin {
	@Shadow
	public ServerPlayer player;

	@Shadow
	public abstract void teleport(double x, double y, double z, float yRot, float xRot);

	/** True only while one accepted position packet is being processed. */
	@Unique
	private boolean bully$bypass;

	@Inject(method = "handlePlayerPositionChange", at = @At("HEAD"), cancellable = true)
	private void bully$rewindHead(double x, double y, double z, float yRot, float xRot, boolean onGround, boolean horizontalCollision,
			CallbackInfo ci) {
		bully$bypass = false;
		if (!Rewind.isRewinding(player)) {
			return;
		}
		if (Rewind.acceptsPosition(player, x, y, z)) {
			bully$bypass = true;
		} else if (Rewind.pastGrace(player)) {
			teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
			ci.cancel();
		}
	}

	@Inject(method = "handlePlayerPositionChange", at = @At("RETURN"))
	private void bully$rewindReturn(double x, double y, double z, float yRot, float xRot, boolean onGround, boolean horizontalCollision,
			CallbackInfo ci) {
		bully$bypass = false;
	}

	@Inject(method = "shouldCheckPlayerMovement", at = @At("HEAD"), cancellable = true)
	private void bully$skipMovementCheck(boolean isElytra, CallbackInfoReturnable<Boolean> cir) {
		if (bully$bypass) {
			cir.setReturnValue(false);
		}
	}

	@ModifyConstant(method = "handlePlayerPositionChange", constant = @Constant(doubleValue = 0.0625))
	private double bully$allowMovedWrongly(double original) {
		return bully$bypass ? Double.MAX_VALUE : original;
	}

	@Inject(method = "isEntityCollidingWithAnythingNew", at = @At("HEAD"), cancellable = true)
	private void bully$skipCollisionCheck(CallbackInfoReturnable<Boolean> cir) {
		if (bully$bypass) {
			cir.setReturnValue(false);
		}
	}

	/** A server teleport makes the recorded path useless. */
	@Inject(method = "teleport(Lnet/minecraft/world/entity/PositionMoveRotation;Ljava/util/Set;)V", at = @At("HEAD"))
	private void bully$endWindowOnTeleport(PositionMoveRotation destination, Set<Relative> relatives, CallbackInfo ci) {
		Rewind.endWindow(player);
	}
}
