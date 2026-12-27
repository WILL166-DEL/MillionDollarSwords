package net.milliondollarswords.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.milliondollarswords.MillionDollarSwords;

/** Client to server: "I clicked Buy and saw this price." The server decides everything else. */
public record BuySwordPayload(String swordId, long shownPrice) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<BuySwordPayload> TYPE = new CustomPacketPayload.Type<>(MillionDollarSwords.id("buy_sword"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BuySwordPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8,
			BuySwordPayload::swordId,
			ByteBufCodecs.VAR_LONG,
			BuySwordPayload::shownPrice,
			BuySwordPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
