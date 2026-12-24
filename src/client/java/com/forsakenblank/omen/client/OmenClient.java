package com.forsakenblank.omen.client;

import com.forsakenblank.omen.client.net.ClientNetworking;

import net.fabricmc.api.ClientModInitializer;

public class OmenClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientNetworking.register();
	}
}
