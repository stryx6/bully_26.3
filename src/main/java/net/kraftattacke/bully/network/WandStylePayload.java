package net.kraftattacke.bully.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client -> server once on join: the wand look from the client config ("classic", "twisted", "halo" or "rune"). */
public record WandStylePayload(String style) implements CustomPacketPayload {
	public static final Type<WandStylePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath("bully", "wand_style"));
	public static final StreamCodec<RegistryFriendlyByteBuf, WandStylePayload> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, WandStylePayload::style, WandStylePayload::new);

	@Override
	public Type<WandStylePayload> type() { return TYPE; }
}
