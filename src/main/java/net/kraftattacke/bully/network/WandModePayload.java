package net.kraftattacke.bully.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client -> server: the spell picked in the wand wheel ("red", "blue", "green", "yellow", "purple" or "black"). */
public record WandModePayload(String mode) implements CustomPacketPayload {
	public static final Type<WandModePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bully", "wand_mode"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WandModePayload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, WandModePayload::mode, WandModePayload::new);

	@Override
	public Type<WandModePayload> type() { return TYPE; }
}
