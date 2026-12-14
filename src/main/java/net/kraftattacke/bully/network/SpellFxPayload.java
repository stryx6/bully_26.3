package net.kraftattacke.bully.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.kraftattacke.bully.Bully;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server -> clients: start an animated spell effect (ember, frost, bloom, storm_ring, bolt, hole, shadow). Rendering only, never touches blocks. */
public record SpellFxPayload(String kind, double x, double y, double z, double x2, double y2, double z2, float radius, int duration) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SpellFxPayload> TYPE = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "spell_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SpellFxPayload> CODEC = CustomPacketPayload.codec(SpellFxPayload::write, SpellFxPayload::read);
	private static final double TRACKING_RANGE = 96.0;

	@Override
	public CustomPacketPayload.Type<SpellFxPayload> type() {
		return TYPE;
	}

	public Vec3 pos() {
		return new Vec3(x, y, z);
	}

	public Vec3 pos2() {
		return new Vec3(x2, y2, z2);
	}

	public static void send(ServerLevel level, String kind, Vec3 pos, Vec3 pos2, double radius, int duration) {
		SpellFxPayload payload = new SpellFxPayload(kind, pos.x, pos.y, pos.z, pos2.x, pos2.y, pos2.z, (float) radius, duration);
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(pos) <= TRACKING_RANGE * TRACKING_RANGE && ServerPlayNetworking.canSend(player, TYPE)) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	/** Only the caster feels a camera kick of the given strength. */
	public static void kick(ServerPlayer player, double strength) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			Vec3 p = player.position();
			ServerPlayNetworking.send(player, new SpellFxPayload("kick", p.x, p.y, p.z, p.x, p.y, p.z, (float) strength, 0));
		}
	}

	private static SpellFxPayload read(RegistryFriendlyByteBuf b) {
		return new SpellFxPayload(b.readUtf(16), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf b) {
		b.writeUtf(kind, 16);
		b.writeDouble(x);
		b.writeDouble(y);
		b.writeDouble(z);
		b.writeDouble(x2);
		b.writeDouble(y2);
		b.writeDouble(z2);
		b.writeFloat(radius);
		b.writeVarInt(duration);
	}
}
