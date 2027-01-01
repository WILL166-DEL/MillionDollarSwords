package net.milliondollarswords.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import net.fabricmc.loader.api.FabricLoader;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.item.SwordTier;

/**
 * Loaded from config/milliondollarswords.json. Missing values are filled with defaults and written back.
 *
 * <p>/swordshop reload applies everything except damage, attackSpeed and extraReach, which need a restart.
 */
public class ModConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
	private static ModConfig instance = new ModConfig();

	public EconomySettings economy = new EconomySettings();
	public HudSettings hud = new HudSettings();
	public DeathmatchSettings deathmatch = new DeathmatchSettings();
	/** When false, sword abilities never hurt or move other players outside the deathmatch. Normal melee hits still follow the PvP rules. */
	public boolean abilitiesAffectPlayers = false;
	/** When true, sword abilities skip tamed animals. */
	public boolean protectPets = true;
	public boolean announceMillionDollarPurchase = true;
	public Map<String, SwordSettings> swords = new LinkedHashMap<>();

	public static class EconomySettings {
		public long startingBalance = 0;
		public boolean earnInCreative = false;
		public long defaultBlockPayout = 1;
		public long defaultHostileMobPayout = 15;
		public long defaultPassiveMobPayout = 5;
		public long playerKillPayout = 0;
		public long defaultSmeltPayout = 1;
		public long advancementTaskPayout = 250;
		public long advancementGoalPayout = 1_000;
		public long advancementChallengePayout = 10_000;
		/** Kill money multiplier while holding the Speedy Copper Blade. */
		public double speedyKillMultiplier = 2.0;
		public Map<String, Long> blockPayouts = defaultBlocks();
		public Map<String, Long> mobPayouts = defaultMobs();
		public Map<String, Long> smeltPayouts = defaultSmelts();
		/** Only items listed here can be sold with /sell. */
		public Map<String, Long> sellPrices = defaultSales();
	}

	public static class HudSettings {
		public boolean enabled = true;
		public int x = 6;
		public int y = 6;
	}

	public static class DeathmatchSettings {
		/** Start the shopping clock by itself in every world that has not had a deathmatch yet. */
		public boolean autoStart = true;
		public int shoppingMinutes = 30;
		/** The clock waits at zero until this many players are online. */
		public int minimumPlayers = 2;
		public int countdownSeconds = 10;
		/** Border width in blocks at the start and end of the fight. The colosseum floor is 94 blocks wide, so 100 is the maximum. */
		public int arenaSize = 100;
		public int finalSize = 6;
		public int shrinkMinutes = 5;
		public long winnerPrize = 100_000;
	}

	public static class SwordSettings {
		public long price;
		public double damage;
		public double attackSpeed;
		public double extraReach;
		public double abilityDamage;
		public double cooldownSeconds;
	}

	public static ModConfig get() {
		return instance;
	}

	public static SwordSettings sword(SwordTier tier) {
		return instance.swords.get(tier.id());
	}

	/** @return false when the file was unreadable and defaults are in use */
	public static boolean load() {
		return load(FabricLoader.getInstance().getConfigDir().resolve(MillionDollarSwords.MOD_ID + ".json"));
	}

	public static boolean load(Path file) {
		ModConfig loaded = null;
		boolean readable = true;

		if (Files.exists(file)) {
			try {
				loaded = GSON.fromJson(Files.readString(file), ModConfig.class);
			} catch (IOException | JsonParseException e) {
				readable = false;
				MillionDollarSwords.LOGGER.error("Could not read {}. Using defaults; your file is kept as a .broken copy.", file, e);

				try {
					Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException copyError) {
					MillionDollarSwords.LOGGER.error("Could not back up the broken config", copyError);
				}
			}
		}

		if (loaded == null) {
			loaded = new ModConfig();
		}

		loaded.fillAndClamp();
		instance = loaded;

		try {
			if (file.getParent() != null) {
				Files.createDirectories(file.getParent());
			}

			Files.writeString(file, GSON.toJson(loaded));
		} catch (IOException e) {
			MillionDollarSwords.LOGGER.error("Could not write {}", file, e);
		}

		return readable;
	}

	private void fillAndClamp() {
		if (this.economy == null) this.economy = new EconomySettings();
		if (this.hud == null) this.hud = new HudSettings();
		if (this.deathmatch == null) this.deathmatch = new DeathmatchSettings();
		this.deathmatch.shoppingMinutes = Math.clamp(this.deathmatch.shoppingMinutes, 1, 600);
		this.deathmatch.minimumPlayers = Math.clamp(this.deathmatch.minimumPlayers, 1, 100);
		this.deathmatch.countdownSeconds = Math.clamp(this.deathmatch.countdownSeconds, 3, 60);
		this.deathmatch.arenaSize = Math.clamp(this.deathmatch.arenaSize, 30, 100);
		this.deathmatch.finalSize = Math.clamp(this.deathmatch.finalSize, 2, this.deathmatch.arenaSize);
		this.deathmatch.shrinkMinutes = Math.clamp(this.deathmatch.shrinkMinutes, 1, 60);
		this.deathmatch.winnerPrize = Math.max(0, this.deathmatch.winnerPrize);
		if (this.swords == null) this.swords = new LinkedHashMap<>();
		if (this.economy.blockPayouts == null) this.economy.blockPayouts = defaultBlocks();
		if (this.economy.mobPayouts == null) this.economy.mobPayouts = defaultMobs();
		if (this.economy.smeltPayouts == null) this.economy.smeltPayouts = defaultSmelts();
		if (this.economy.sellPrices == null) this.economy.sellPrices = defaultSales();

		for (SwordTier tier : SwordTier.values()) {
			SwordSettings settings = this.swords.get(tier.id());

			if (settings == null) {
				settings = tier.defaults();
				this.swords.put(tier.id(), settings);
			}

			settings.price = Math.max(0, settings.price);
			// Vanilla caps the attack damage attribute at 2048.
			settings.damage = Math.clamp(settings.damage, 1.0, 2048.0);
			settings.attackSpeed = Math.clamp(settings.attackSpeed, 0.1, 20.0);
			settings.extraReach = Math.clamp(settings.extraReach, 0.0, 32.0);
			settings.abilityDamage = Math.clamp(settings.abilityDamage, 0.0, 100_000.0);
			settings.cooldownSeconds = Math.clamp(settings.cooldownSeconds, 0.0, 3_600.0);
		}
	}

	private static Map<String, Long> defaultBlocks() {
		Map<String, Long> map = new LinkedHashMap<>();
		ore(map, "coal_ore", 5);
		ore(map, "copper_ore", 5);
		ore(map, "iron_ore", 15);
		ore(map, "gold_ore", 30);
		ore(map, "redstone_ore", 10);
		ore(map, "lapis_ore", 20);
		ore(map, "diamond_ore", 150);
		ore(map, "emerald_ore", 250);
		put(map, "nether_quartz_ore", 8);
		put(map, "nether_gold_ore", 10);
		put(map, "ancient_debris", 1_000);
		put(map, "obsidian", 10);

		for (String wood : new String[] {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak"}) {
			put(map, wood + "_log", 2);
		}

		return map;
	}

	private static Map<String, Long> defaultMobs() {
		Map<String, Long> map = new LinkedHashMap<>();
		put(map, "creeper", 25);
		put(map, "witch", 50);
		put(map, "enderman", 60);
		put(map, "blaze", 60);
		put(map, "ghast", 100);
		put(map, "wither_skeleton", 75);
		put(map, "piglin_brute", 150);
		put(map, "shulker", 150);
		put(map, "evoker", 500);
		put(map, "ravager", 500);
		put(map, "elder_guardian", 10_000);
		put(map, "warden", 50_000);
		put(map, "wither", 100_000);
		put(map, "ender_dragon", 250_000);
		return map;
	}

	private static Map<String, Long> defaultSmelts() {
		Map<String, Long> map = new LinkedHashMap<>();
		put(map, "copper_ingot", 4);
		put(map, "iron_ingot", 10);
		put(map, "gold_ingot", 20);
		put(map, "netherite_scrap", 500);
		return map;
	}

	private static Map<String, Long> defaultSales() {
		Map<String, Long> map = new LinkedHashMap<>();
		put(map, "cobblestone", 1);
		put(map, "wheat", 3);
		put(map, "carrot", 3);
		put(map, "potato", 3);
		put(map, "rotten_flesh", 2);
		put(map, "bone", 3);
		put(map, "string", 3);
		put(map, "gunpowder", 10);
		put(map, "coal", 5);
		put(map, "redstone", 3);
		put(map, "lapis_lazuli", 5);
		put(map, "quartz", 5);
		put(map, "copper_ingot", 5);
		put(map, "iron_ingot", 20);
		put(map, "gold_ingot", 40);
		put(map, "ender_pearl", 50);
		put(map, "blaze_rod", 50);
		put(map, "emerald", 150);
		put(map, "diamond", 500);
		put(map, "netherite_scrap", 2_500);
		put(map, "totem_of_undying", 5_000);
		put(map, "nether_star", 50_000);
		return map;
	}

	private static void ore(Map<String, Long> map, String name, long value) {
		put(map, name, value);
		put(map, "deepslate_" + name, value);
	}

	private static void put(Map<String, Long> map, String name, long value) {
		map.put("minecraft:" + name, value);
	}
}
