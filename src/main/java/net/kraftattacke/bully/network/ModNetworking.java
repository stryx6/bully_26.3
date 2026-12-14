package net.kraftattacke.bully.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(MagicWandBeamPayload.TYPE, MagicWandBeamPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SpellFxPayload.TYPE, SpellFxPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SeraphCinematicPayload.TYPE, SeraphCinematicPayload.CODEC);
		net.kraftattacke.bully.rewind.Rewind.register();
	}
}
