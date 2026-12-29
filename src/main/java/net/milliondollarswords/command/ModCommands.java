package net.milliondollarswords.command;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.LongArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;
import net.milliondollarswords.item.ModItems;
import net.milliondollarswords.item.MoneySwordItem;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.shop.ShopService;

/**
 * Everyone: /shop, /sell, /sell all, /money, /deathmatch.
 * Operators (or singleplayer with cheats): /money add|set, /swordshop open|give|reload, /deathmatch start|now|stop.
 */
public final class ModCommands {
	private ModCommands() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			registerPlayerCommands(dispatcher);
			registerMoney(dispatcher);
			registerSwordShop(dispatcher);
			registerDeathmatch(dispatcher);
		});
	}

	private static void registerPlayerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("shop").executes(ModCommands::openShop));

		dispatcher.register(Commands.literal("sell")
				.executes(context -> {
					ShopService.sellHeld(context.getSource().getPlayerOrException());
					return 1;
				})
				.then(Commands.literal("all").executes(context -> {
					ShopService.sellAll(context.getSource().getPlayerOrException());
					return 1;
				})));
	}

	private static void registerMoney(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("money")
				.executes(context -> {
					ServerPlayer player = context.getSource().getPlayerOrException();
					context.getSource().sendSuccess(() -> Component.translatable("command.milliondollarswords.balance",
							player.getDisplayName(), Money.format(Economy.get(player))), false);
					return 1;
				})
				.then(Commands.literal("add")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.argument("amount", LongArgument.longArg(-Money.MAX, Money.MAX))
								.executes(context -> addMoney(context, self(context)))
								.then(Commands.argument("targets", EntityArgument.players())
										.executes(context -> addMoney(context, EntityArgument.getPlayers(context, "targets"))))))
				.then(Commands.literal("set")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.then(Commands.argument("amount", LongArgument.longArg(0, Money.MAX))
								.executes(context -> setMoney(context, self(context)))
								.then(Commands.argument("targets", EntityArgument.players())
										.executes(context -> setMoney(context, EntityArgument.getPlayers(context, "targets")))))));
	}

	private static void registerSwordShop(CommandDispatcher<CommandSourceStack> dispatcher) {
		LiteralArgumentBuilder<CommandSourceStack> give = Commands.literal("give");

		// One literal per sword gives tab-completion without a custom argument type.
		for (SwordTier tier : SwordTier.values()) {
			give.then(Commands.literal(tier.id()).executes(context -> giveSword(context, tier)));
		}

		dispatcher.register(Commands.literal("swordshop")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("open").executes(ModCommands::openShop))
				.then(give)
				.then(Commands.literal("reload").executes(context -> {
					if (!ModConfig.load()) {
						context.getSource().sendFailure(Component.translatable("command.milliondollarswords.reload_failed"));
						return 0;
					}

					context.getSource().sendSuccess(() -> Component.translatable("command.milliondollarswords.reloaded"), true);
					return 1;
				})));
	}

	private static void registerDeathmatch(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("deathmatch")
				.executes(context -> {
					context.getSource().sendSuccess(Deathmatch::status, false);
					return 1;
				})
				.then(Commands.literal("start")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(context -> {
							Deathmatch.startShopping(context.getSource().getServer(), ModConfig.get().deathmatch.shoppingMinutes);
							return 1;
						})
						.then(Commands.argument("minutes", IntegerArgumentType.integer(1, 600)).executes(context -> {
							Deathmatch.startShopping(context.getSource().getServer(), IntegerArgumentType.getInteger(context, "minutes"));
							return 1;
						})))
				.then(Commands.literal("now")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(context -> {
							if (!Deathmatch.startNow(context.getSource().getServer())) {
								context.getSource().sendFailure(Component.translatable("deathmatch.milliondollarswords.no_arena"));
								return 0;
							}

							return 1;
						}))
				.then(Commands.literal("stop")
						.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
						.executes(context -> {
							Deathmatch.stop(context.getSource().getServer());
							context.getSource().sendSuccess(() -> Component.translatable("deathmatch.milliondollarswords.stopped"), true);
							return 1;
						})));
	}

	private static Collection<ServerPlayer> self(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		return List.of(context.getSource().getPlayerOrException());
	}

	private static int openShop(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ShopService.open(context.getSource().getPlayerOrException());
		return 1;
	}

	private static int addMoney(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets) {
		long amount = LongArgument.getLong(context, "amount");
		targets.forEach(player -> Economy.add(player, amount));
		return report(context, targets);
	}

	private static int setMoney(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets) {
		long amount = LongArgument.getLong(context, "amount");
		targets.forEach(player -> Economy.set(player, amount));
		return report(context, targets);
	}

	private static int report(CommandContext<CommandSourceStack> context, Collection<ServerPlayer> targets) {
		for (ServerPlayer player : targets) {
			context.getSource().sendSuccess(() -> Component.translatable("command.milliondollarswords.balance",
					player.getDisplayName(), Money.format(Economy.get(player))), true);
		}

		return targets.size();
	}

	private static int giveSword(CommandContext<CommandSourceStack> context, SwordTier tier) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		player.getInventory().placeItemBackInInventory(ModItems.stack(tier), Prediction.SERVER_ONLY);
		context.getSource().sendSuccess(() -> Component.translatable("command.milliondollarswords.given", MoneySwordItem.displayName(tier)), true);
		return 1;
	}
}
