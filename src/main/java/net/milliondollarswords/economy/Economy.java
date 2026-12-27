package net.milliondollarswords.economy;

import com.mojang.serialization.Codec;

import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.config.ModConfig;

/** Player balances: saved with the player, kept on death, and synced only to their owner. */
public final class Economy {
	private static final AttachmentType<Long> BALANCE = AttachmentRegistry.create(
			MillionDollarSwords.id("balance"),
			builder -> builder
					.persistent(Codec.LONG)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly())
	);

	private Economy() {
	}

	public static void initialize() {
		ServerPlayerEvents.JOIN.register(player -> {
			if (!player.hasAttached(BALANCE)) {
				set(player, ModConfig.get().economy.startingBalance);
			}
		});

		// The client builds a fresh player object in both cases, so send the balance again.
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> resync(newPlayer));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> resync(player));
	}

	/** Works on both sides; on the client only the local player's balance is known. */
	public static long get(Player player) {
		return player.getAttachedOrElse(BALANCE, 0L);
	}

	public static void set(ServerPlayer player, long amount) {
		player.setAttached(BALANCE, Money.clamp(amount));
	}

	private static void resync(ServerPlayer player) {
		// Fabric skips syncing when the value has not changed, so remove it first.
		long balance = get(player);
		player.removeAttached(BALANCE);
		set(player, balance);
	}

	public static void add(ServerPlayer player, long amount) {
		set(player, Money.add(get(player), amount));
	}

	/** Pays for normal survival play. Creative and spectator players earn nothing unless the config allows it. */
	public static void earn(ServerPlayer player, long amount) {
		if (amount <= 0 || player.isSpectator()) {
			return;
		}

		if (player.isCreative() && !ModConfig.get().economy.earnInCreative) {
			return;
		}

		add(player, amount);
	}

	/** Takes the money only if the player can afford all of it. */
	public static boolean spend(ServerPlayer player, long price) {
		long balance = get(player);

		if (price < 0 || balance < price) {
			return false;
		}

		set(player, balance - price);
		return true;
	}
}
