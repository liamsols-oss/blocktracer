package com.example.blocktracer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

public class BlockTracerClient implements ClientModInitializer {
	private static KeyMapping menuKey;

	@Override
	public void onInitializeClient() {
		TracerConfig.load();

		KeyMapping.Category category = KeyMapping.Category.register(
				Identifier.fromNamespaceAndPath("blocktracer", "main"));
		menuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.blocktracer.menu", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, category));

		TracerRenderer.register();
		ClientTickEvents.END_CLIENT_TICK.register(BlockTracerClient::tick);
	}

	private static void tick(Minecraft client) {
		while (menuKey.consumeClick()) {
			if (client.player != null) {
				client.gui.setScreen(new BlockSelectScreen());
			}
		}

		BlockScanner.tick(client);
	}
}
