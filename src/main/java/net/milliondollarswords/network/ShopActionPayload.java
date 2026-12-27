package net.milliondollarswords.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.milliondollarswords.MillionDollarSwords;

/** Client to server: open the shop (keybind) or sell everything sellable (shop button). */
public record ShopActionPayload(int action) implements CustomPacketPayload {
	public static final int OPEN = 0;
	public static final int SELL_ALL = 1;

	public static final CustomPacketPayload.Type<ShopActionPayload> TYPE = new CustomPacketPayload.Type<>(MillionDollarSwords.id("shop_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShopActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT,
			ShopActionPayload::action,
			ShopActionPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
