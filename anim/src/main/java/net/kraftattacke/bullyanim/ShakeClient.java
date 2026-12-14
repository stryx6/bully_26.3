package net.kraftattacke.bullyanim;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Receives shakes and turns them into a decaying camera tilt. Applied by GameRendererMixin. */
public final class ShakeClient {
	private record Shake(double x, double y, double z, float radius, float magnitude, int ticks, long start) {
	}

	private static final List<Shake> ACTIVE = new ArrayList<>();
	private static long clock;

	private ShakeClient() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(ShakePayload.TYPE, (p, ctx) ->
				ACTIVE.add(new Shake(p.x(), p.y(), p.z(), p.radius(), p.magnitude(), Math.max(1, p.ticks()), clock)));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null) {
				ACTIVE.clear();
			} else if (!mc.isPaused()) {
				clock++;
				ACTIVE.removeIf(s -> clock - s.start >= s.ticks);
			}
		});
	}

	/** Roll and pitch in degrees for this frame, or null when nothing shakes. */
	public static float[] angles(float partialTick) {
		if (ACTIVE.isEmpty() || !ScreenShake.enabled.getAsBoolean()) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) {
			return null;
		}
		Vec3 eye = mc.player.getEyePosition(partialTick);
		float now = clock + partialTick, amp = 0;
		for (Shake s : ACTIVE) {
			float distance = (float) Math.sqrt(eye.distanceToSqr(s.x, s.y, s.z));
			float falloff = Math.max(0.0F, 1.0F - distance / s.radius);
			float left = Math.max(0.0F, 1.0F - (now - s.start) / s.ticks);
			amp = Math.max(amp, s.magnitude * falloff * left * left);
		}
		if (amp < 0.01F) {
			return null;
		}
		return new float[] {amp * (Mth.sin(now * 2.1F) * 0.6F + Mth.sin(now * 5.3F) * 0.4F), amp * (Mth.sin(now * 1.7F + 1.3F) * 0.5F + Mth.sin(now * 4.1F) * 0.5F)};
	}
}
