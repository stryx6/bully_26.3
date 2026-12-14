package net.kraftattacke.bullyanim;

import net.fabricmc.api.ClientModInitializer;

public class AnimClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ShakeClient.register();
	}
}
