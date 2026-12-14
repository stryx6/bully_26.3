package net.kraftattacke.bullyanim;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client: shake the camera of everyone within radius of a point. */
public record ShakePayload(double x, double y, double z, float radius, float magnitude, int ticks) implements CustomPacketPayload {
	public static final Type<ShakePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bully_anim", "shake"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShakePayload> CODEC = CustomPacketPayload.codec(ShakePayload::write, ShakePayload::read);

	@Override
	public Type<ShakePayload> type() {
		return TYPE;
	}

	private static ShakePayload read(RegistryFriendlyByteBuf buf) {
		return new ShakePayload(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readVarInt());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeFloat(radius);
		buf.writeFloat(magnitude);
		buf.writeVarInt(ticks);
	}
}
