package net.milliondollarswords.economy;

import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.item.MoneySwordItem;
import net.milliondollarswords.item.SwordTier;

/** Everything that pays the player: mining, kills, smelting, advancements and selling. */
public final class EarningEvents {
	private EarningEvents() {
	}

	public static void initialize() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			// Instantly breakable blocks (grass, torches) pay nothing, so they cannot be placed and broken for cash.
			if (!(player instanceof ServerPlayer serverPlayer) || state.getDestroySpeed(level, pos) <= 0.0F) {
				return;
			}

			ModConfig.EconomySettings economy = ModConfig.get().economy;
			long payout = economy.defaultBlockPayout;

			// Silk Touch ores can be placed again, so they only pay the default amount.
			if (!hasSilkTouch(player.getMainHandItem())) {
				String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
				payout = economy.blockPayouts.getOrDefault(id, payout);
			}

			Economy.earn(serverPlayer, payout);
		});

		ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((level, entity, killed, source) -> {
			if (entity instanceof ServerPlayer player && killed != player) {
				Economy.earn(player, killPayout(player, killed));
			}
		});
	}

	private static long killPayout(ServerPlayer player, LivingEntity killed) {
		ModConfig.EconomySettings economy = ModConfig.get().economy;

		if (killed instanceof Player) {
			return economy.playerKillPayout;
		}

		String id = BuiltInRegistries.ENTITY_TYPE.getKey(killed.getType()).toString();
		long fallback = killed instanceof Enemy ? economy.defaultHostileMobPayout : economy.defaultPassiveMobPayout;
		long payout = economy.mobPayouts.getOrDefault(id, fallback);

		if (player.getMainHandItem().getItem() instanceof MoneySwordItem sword && sword.tier() == SwordTier.SPEEDY) {
			payout = Money.clamp(Math.round(payout * economy.speedyKillMultiplier));
		}

		return payout;
	}

	/** Called by FurnaceResultSlotMixin. */
	public static void onSmelted(ServerPlayer player, ItemStack stack, int count) {
		if (count <= 0) {
			return;
		}

		ModConfig.EconomySettings economy = ModConfig.get().economy;
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
		Economy.earn(player, Money.times(economy.smeltPayouts.getOrDefault(id, economy.defaultSmeltPayout), count));
	}

	/** Called by PlayerAdvancementsMixin. */
	public static void onAdvancement(ServerPlayer player, AdvancementType type) {
		ModConfig.EconomySettings economy = ModConfig.get().economy;
		Economy.earn(player, switch (type) {
			case TASK -> economy.advancementTaskPayout;
			case GOAL -> economy.advancementGoalPayout;
			case CHALLENGE -> economy.advancementChallengePayout;
		});
	}

	/** Sells the held stack. Returns the amount earned. */
	public static long sellHeld(ServerPlayer player) {
		long earned = sell(player.getMainHandItem());
		Economy.add(player, earned);
		return earned;
	}

	/** Sells every sellable item in the hotbar and main inventory. Returns the amount earned. */
	public static long sellAll(ServerPlayer player) {
		long earned = 0;

		// Slots 0-35 are the hotbar and main inventory; armour and offhand are left alone.
		for (int slot = 0; slot < 36; slot++) {
			earned = Money.add(earned, sell(player.getInventory().getItem(slot)));
		}

		Economy.add(player, earned);
		return earned;
	}

	private static long sell(ItemStack stack) {
		if (stack.isEmpty()) {
			return 0;
		}

		Long price = ModConfig.get().economy.sellPrices.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());

		if (price == null || price <= 0) {
			return 0;
		}

		long earned = Money.times(price, stack.getCount());
		stack.setCount(0);
		return earned;
	}

	private static boolean hasSilkTouch(ItemStack stack) {
		for (Holder<Enchantment> enchantment : stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
			if (enchantment.is(Enchantments.SILK_TOUCH)) {
				return true;
			}
		}

		return false;
	}
}
