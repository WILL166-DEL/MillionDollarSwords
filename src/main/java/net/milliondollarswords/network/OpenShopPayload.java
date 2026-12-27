package net.milliondollarswords.network;

import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.milliondollarswords.MillionDollarSwords;

/** Server to client: open the shop with the server's own prices, so multiplayer clients never rely on their local config. */
public record OpenShopPayload(List<Entry> entries) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<OpenShopPayload> TYPE = new CustomPacketPayload.Type<>(MillionDollarSwords.id("open_shop"));
	public static final StreamCodec<RegistryFriendlyByteBuf, OpenShopPayload> CODEC = StreamCodec.composite(
			Entry.CODEC.apply(ByteBufCodecs.list()),
			OpenShopPayload::entries,
			OpenShopPayload::new
	);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public record Entry(String swordId, long price) {
		public static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8,
				Entry::swordId,
				ByteBufCodecs.VAR_LONG,
				Entry::price,
				Entry::new
		);
	}
}
