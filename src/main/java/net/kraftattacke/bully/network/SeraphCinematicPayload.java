package net.kraftattacke.bully.network;

import net.kraftattacke.bully.Bully;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Server -> client: start a Fallen Seraph cinematic (see SeraphCinematics.Kind) at a position; strength = impact strength or telegraph radius,
 * ticks = telegraph lead time; x2..z2 and a/b/c carry the extra arguments of SLASH and BLADE.
 */
public record SeraphCinematicPayload(int entityId, int kind, double x, double y, double z, float strength, int ticks,
		double x2, double y2, double z2, float a, float b, float c) implements CustomPacketPayload {
	public static final Type<SeraphCinematicPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Bully.MOD_ID, "seraph_cinematic"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SeraphCinematicPayload> CODEC = CustomPacketPayload.codec(SeraphCinematicPayload::write, SeraphCinematicPayload::read);

	@Override
	public Type<SeraphCinematicPayload> type() {
		return TYPE;
	}

	private static SeraphCinematicPayload read(RegistryFriendlyByteBuf buf) {
		return new SeraphCinematicPayload(buf.readVarInt(), buf.readByte(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readVarInt(),
				buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat());
	}

	private void write(RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(entityId);
		buf.writeByte(kind);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeFloat(strength);
		buf.writeVarInt(ticks);
		buf.writeDouble(x2);
		buf.writeDouble(y2);
		buf.writeDouble(z2);
		buf.writeFloat(a);
		buf.writeFloat(b);
		buf.writeFloat(c);
	}
}
