package net.milliondollarswords.item;

import net.milliondollarswords.config.ModConfig;

/**
 * Every sword in the shop, cheapest first, with its default stats.
 * Prices, damage and cooldowns can all be overridden in the config file.
 */
public enum SwordTier {
	//         id                    price      damage speed reach ability cooldown colour
	TWIG(     "twig_sword",               10,    4.5, 1.6, 0.0,   0.0,  3.0, 0xC8A165),
	SLIME(    "slime_slapper",            50,    5.0, 1.6, 0.0,   0.0,  4.0, 0x7BE05A),
	SPEEDY(   "speedy_blade",            100,    6.0, 3.2, 0.0,   0.0, 12.0, 0xF08A4B),
	VENOM(    "venom_fang",              500,    7.0, 1.7, 0.0,   5.0,  8.0, 0x9BEF4A),
	TNT(      "tnt_sword",             1_000,    8.0, 1.6, 0.0,  14.0,  3.0, 0xFF4B3E),
	FROST(    "frost_reaver",          5_000,    9.5, 1.6, 0.0,  14.0,  7.0, 0xA8E6FF),
	STORM(    "storm_blade",          10_000,   11.0, 1.7, 0.0,  18.0,  5.0, 0x5CC8FF),
	INFERNO(  "inferno_cleaver",      25_000,   13.0, 1.4, 0.0,  22.0,  6.0, 0xFF7A2E),
	VOID(     "void_katana",          50_000,   16.0, 2.2, 2.5,  24.0,  3.5, 0xB45CFF),
	SOUL(     "soul_reaper",          75_000,   20.0, 1.7, 1.0,  32.0,  9.0, 0x3FF0E0),
	METEOR(   "black_hole_sword",    100_000,   24.0, 1.7, 1.0,  45.0, 12.0, 0xFF8A1F),
	TIDAL(    "tidal_breaker",       200_000,   36.0, 1.6, 1.5,  60.0,  8.0, 0x45C8E8),
	DRAGON(   "dragon_fang",         300_000,   55.0, 1.6, 1.5,  80.0,  9.0, 0xE86BFF),
	GODSLAYER("godslayer",           500_000,   80.0, 1.4, 2.0, 100.0, 10.0, 0xFFD84D),
	MILLION(  "million_dollar_sword", 1_000_000, 500.0, 2.0, 4.0, 400.0, 6.0, 0x55FF7F);

	private final String id;
	private final long price;
	private final double damage;
	private final double attackSpeed;
	private final double extraReach;
	private final double abilityDamage;
	private final double cooldownSeconds;
	private final int color;

	SwordTier(String id, long price, double damage, double attackSpeed, double extraReach, double abilityDamage, double cooldownSeconds, int color) {
		this.id = id;
		this.price = price;
		this.damage = damage;
		this.attackSpeed = attackSpeed;
		this.extraReach = extraReach;
		this.abilityDamage = abilityDamage;
		this.cooldownSeconds = cooldownSeconds;
		this.color = color;
	}

	public String id() {
		return this.id;
	}

	/** RGB without alpha. */
	public int color() {
		return this.color;
	}

	public String nameKey() {
		return "item.milliondollarswords." + this.id;
	}

	public String loreKey() {
		return this.nameKey() + ".lore";
	}

	public String abilityKey() {
		return this.nameKey() + ".ability";
	}

	public ModConfig.SwordSettings defaults() {
		ModConfig.SwordSettings settings = new ModConfig.SwordSettings();
		settings.price = this.price;
		settings.damage = this.damage;
		settings.attackSpeed = this.attackSpeed;
		settings.extraReach = this.extraReach;
		settings.abilityDamage = this.abilityDamage;
		settings.cooldownSeconds = this.cooldownSeconds;
		return settings;
	}

	/** @return the matching tier, or null for an unknown id */
	public static SwordTier byId(String id) {
		for (SwordTier tier : values()) {
			if (tier.id.equals(id)) {
				return tier;
			}
		}

		return null;
	}
}
