package net.milliondollarswords.client;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.network.OpenShopPayload;
import net.milliondollarswords.network.ShopActionPayload;

public class MillionDollarSwordsClient implements ClientModInitializer {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(MillionDollarSwords.id("main"));

	@Override
	public void onInitializeClient() {
		KeyMapping openShop = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.milliondollarswords.open_shop",
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_B,
				CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openShop.consumeClick()) {
				if (client.player != null && ClientPlayNetworking.canSend(ShopActionPayload.TYPE)) {
					ClientPlayNetworking.send(new ShopActionPayload(ShopActionPayload.OPEN));
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(OpenShopPayload.TYPE,
				(payload, context) -> context.client().gui.setScreen(new SwordShopScreen(payload.entries())));

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, MillionDollarSwords.id("balance"), new MoneyHud());
	}
}
