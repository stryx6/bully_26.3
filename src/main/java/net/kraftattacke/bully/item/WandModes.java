package net.kraftattacke.bully.item;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.kraftattacke.bully.network.WandModePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server side of the wand wheel: applies the spell the player picked to the wand in their hand. */
public final class WandModes {
	private WandModes() {
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(WandModePayload.TYPE, WandModePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(WandModePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			ItemStack stack = player.getMainHandItem().getItem() instanceof MagicWandItem ? player.getMainHandItem() : player.getOffhandItem();
			if (stack.getItem() instanceof MagicWandItem) {
				MagicWandItem.selectMode(player, stack, payload.mode());
			}
		});
	}
}
