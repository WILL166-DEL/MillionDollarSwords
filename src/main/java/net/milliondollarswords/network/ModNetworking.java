package net.milliondollarswords.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.milliondollarswords.shop.ShopService;

public final class ModNetworking {
	private ModNetworking() {
	}

	public static void initialize() {
		PayloadTypeRegistry.clientboundPlay().register(OpenShopPayload.TYPE, OpenShopPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(BuySwordPayload.TYPE, BuySwordPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ShopActionPayload.TYPE, ShopActionPayload.CODEC);

		// Fabric runs these handlers on the server thread.
		ServerPlayNetworking.registerGlobalReceiver(BuySwordPayload.TYPE,
				(payload, context) -> ShopService.buy(context.player(), payload.swordId(), payload.shownPrice()));

		ServerPlayNetworking.registerGlobalReceiver(ShopActionPayload.TYPE, (payload, context) -> {
			switch (payload.action()) {
				case ShopActionPayload.OPEN -> ShopService.open(context.player());
				case ShopActionPayload.SELL_ALL -> ShopService.sellAll(context.player());
				default -> { }
			}
		});
	}
}
