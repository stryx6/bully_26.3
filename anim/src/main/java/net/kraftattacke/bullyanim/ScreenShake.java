package net.kraftattacke.bullyanim;

import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server entry point for camera shake. The client side lives in ShakeClient. */
public final class ScreenShake {
	/** Client side switch; a mod hooks its own setting in here. */
	public static BooleanSupplier enabled = () -> true;

	private ScreenShake() {
	}

	/**
	 * Shakes the camera of players within radius blocks of pos: full strength at pos, none at the edge.
	 * magnitude is the peak camera tilt in degrees (1 is a thud, 3 a slam), ticks how long it takes to die out.
	 */
	public static void send(ServerLevel level, Vec3 pos, float radius, float magnitude, int ticks) {
		ShakePayload payload = new ShakePayload(pos.x, pos.y, pos.z, radius, magnitude, ticks);
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(pos) <= radius * radius && ServerPlayNetworking.canSend(player, ShakePayload.TYPE)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}
}
