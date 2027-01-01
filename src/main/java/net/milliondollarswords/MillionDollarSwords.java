package net.milliondollarswords;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;

import net.milliondollarswords.block.ModBlocks;
import net.milliondollarswords.command.ModCommands;
import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.EarningEvents;
import net.milliondollarswords.item.AbilityScheduler;
import net.milliondollarswords.item.ModItems;
import net.milliondollarswords.world.Builds;
import net.milliondollarswords.world.SwordHall;

public class MillionDollarSwords implements ModInitializer {
	public static final String MOD_ID = "milliondollarswords";
	public static final Logger LOGGER = LoggerFactory.getLogger("MillionDollarSwords");

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		// The config must load first: sword damage is baked into the items when they register.
		ModConfig.load();
		Economy.initialize();
		ModItems.initialize();
		ModBlocks.initialize();
		Builds.initialize();
		SwordHall.initialize();
		EarningEvents.initialize();
		AbilityScheduler.initialize();
		Deathmatch.initialize();
		ModCommands.initialize();
		LOGGER.info("Sword Shop is open for business");
	}
}
