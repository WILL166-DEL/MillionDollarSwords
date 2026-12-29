package net.milliondollarswords.shop;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.EarningEvents;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;
import net.milliondollarswords.item.AbilityScheduler;
import net.milliondollarswords.item.Fx;
import net.milliondollarswords.item.ModItems;
import net.milliondollarswords.item.MoneySwordItem;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.network.OpenShopPayload;

/** The only place that takes money and hands out swords. Always runs on the server. */
public final class ShopService {
	private ShopService() {
	}

	public static void open(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator() || !ServerPlayNetworking.canSend(player, OpenShopPayload.TYPE)) {
			return;
		}

		if (isClosed(player)) {
			return;
		}

		List<OpenShopPayload.Entry> entries = new ArrayList<>();

		for (SwordTier tier : SwordTier.values()) {
			entries.add(new OpenShopPayload.Entry(tier.id(), ModConfig.sword(tier).price));
		}

		ServerPlayNetworking.send(player, new OpenShopPayload(entries));
	}

	/** Client input is never trusted: the sword, the price and the balance are all checked here. */
	public static void buy(ServerPlayer player, String swordId, long shownPrice) {
		SwordTier tier = SwordTier.byId(swordId);

		if (tier == null || !player.isAlive() || player.isSpectator()) {
			return;
		}

		if (isClosed(player)) {
			return;
		}

		long price = ModConfig.sword(tier).price;

		if (price != shownPrice) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.price_changed").withStyle(ChatFormatting.YELLOW));
			open(player);
			return;
		}

		if (!Economy.spend(player, price)) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.too_expensive", Money.format(price - Economy.get(player)))
					.withStyle(ChatFormatting.RED));
			Fx.sound(player.level(), player.position(), "entity.villager.no", 1.0F, 1.0F);
			return;
		}

		// Drops at the player's feet when the inventory is full.
		player.getInventory().placeItemBackInInventory(ModItems.stack(tier), Prediction.SERVER_ONLY);
		player.sendOverlayMessage(Component.translatable("message.milliondollarswords.bought", MoneySwordItem.displayName(tier), Money.format(price))
				.withStyle(ChatFormatting.GREEN));
		Fx.sound(player.level(), player.position(), "entity.player.levelup", 1.0F, 1.2F);

		if (tier == SwordTier.MILLION && ModConfig.get().announceMillionDollarPurchase) {
			celebrate(player);
		}
	}

	/** Shopping time is over once a player has been taken to the arena. */
	private static boolean isClosed(ServerPlayer player) {
		if (!Deathmatch.isParticipant(player)) {
			return false;
		}

		player.sendOverlayMessage(Component.translatable("deathmatch.milliondollarswords.shop_closed").withStyle(ChatFormatting.RED));
		return true;
	}

	public static void sellAll(ServerPlayer player) {
		if (player.isAlive() && !player.isSpectator()) {
			reportSale(player, EarningEvents.sellAll(player));
		}
	}

	public static void sellHeld(ServerPlayer player) {
		if (player.isAlive() && !player.isSpectator()) {
			reportSale(player, EarningEvents.sellHeld(player));
		}
	}

	private static void reportSale(ServerPlayer player, long earned) {
		if (earned > 0) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.sold", Money.format(earned)).withStyle(ChatFormatting.GREEN));
			Fx.sound(player.level(), player.position(), "entity.experience_orb.pickup", 1.0F, 0.8F);
		} else {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.nothing_to_sell").withStyle(ChatFormatting.RED));
		}
	}

	private static void celebrate(ServerPlayer buyer) {
		ServerLevel level = buyer.level();
		Component name = Component.translatable(SwordTier.MILLION.nameKey()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
		Component message = Component.translatable("message.milliondollarswords.announcement", buyer.getDisplayName(), name)
				.withStyle(ChatFormatting.GREEN);
		level.getServer().getPlayerList().broadcastSystemMessage(message, false);

		for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
			// The subtitle must arrive before the title that displays it.
			player.connection.send(new ClientboundSetSubtitleTextPacket(
					Component.translatable("message.milliondollarswords.title_sub", buyer.getDisplayName()).withStyle(ChatFormatting.WHITE)));
			player.connection.send(new ClientboundSetTitleTextPacket(
					Component.literal("$1,000,000").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
			Fx.sound(player.level(), player.position(), "ui.toast.challenge_complete", 1.0F, 1.0F);
			Fx.sound(player.level(), player.position(), "entity.ender_dragon.growl", 0.6F, 1.2F);
		}

		int[] colors = {0xFFD21F, 0x55FF7F, 0xFFFFFF, 0x5CC8FF};

		AbilityScheduler.run(level, buyer, 100, tick -> {
			Fx.burst(level, ParticleTypes.TOTEM_OF_UNDYING, buyer.position().add(0.0, 1.0, 0.0), 6, 0.5, 0.5);

			if (tick % 8 == 0) {
				double angle = tick * 0.4;
				int index = tick / 8;
				Fx.firework(level, buyer.position().add(Math.cos(angle) * 4.0, 2.5, Math.sin(angle) * 4.0),
						colors[index % colors.length], colors[(index + 1) % colors.length]);
			}
		});
	}
}
