package net.milliondollarswords.item;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.config.ModConfig;

public final class ModItems {
	private static final Map<SwordTier, Item> SWORDS = new EnumMap<>(SwordTier.class);

	private ModItems() {
	}

	public static void initialize() {
		for (SwordTier tier : SwordTier.values()) {
			ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MillionDollarSwords.id(tier.id()));
			Item item = new MoneySwordItem(tier, properties(tier).setId(key));
			Registry.register(BuiltInRegistries.ITEM, key, item);
			SWORDS.put(tier, item);
		}

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT)
				.register(tab -> SWORDS.values().forEach(tab::accept));
	}

	public static ItemStack stack(SwordTier tier) {
		return new ItemStack(SWORDS.get(tier));
	}

	private static Item.Properties properties(SwordTier tier) {
		ModConfig.SwordSettings settings = ModConfig.sword(tier);

		// A player has 1 base damage and 4 base attack speed, so the modifiers are the difference.
		ItemAttributeModifiers.Builder attributes = ItemAttributeModifiers.builder()
				.add(Attributes.ATTACK_DAMAGE,
						new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, settings.damage - 1.0, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND)
				.add(Attributes.ATTACK_SPEED,
						new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, settings.attackSpeed - 4.0, AttributeModifier.Operation.ADD_VALUE),
						EquipmentSlotGroup.MAINHAND);

		if (settings.extraReach > 0.0) {
			attributes.add(Attributes.ENTITY_INTERACTION_RANGE,
					new AttributeModifier(MillionDollarSwords.id("sword_reach"), settings.extraReach, AttributeModifier.Operation.ADD_VALUE),
					EquipmentSlotGroup.MAINHAND);
		}

		Item.Properties properties = new Item.Properties()
				.sword(ToolMaterial.NETHERITE, 3.0F, -2.4F) // sword behaviour; the numbers are replaced below
				.component(DataComponents.ATTRIBUTE_MODIFIERS, attributes.build())
				.component(DataComponents.UNBREAKABLE, Unit.INSTANCE)
				.rarity(rarity(tier));

		if (tier.ordinal() >= SwordTier.VOID.ordinal()) {
			properties.fireResistant();
		}

		if (tier == SwordTier.GODSLAYER || tier == SwordTier.MILLION) {
			properties.component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}

		if (tier == SwordTier.MILLION) {
			// Uses textures/gui/sprites/tooltip/million_background.png and million_frame.png.
			properties.component(DataComponents.TOOLTIP_STYLE, MillionDollarSwords.id("million"));
		}

		return properties;
	}

	private static Rarity rarity(SwordTier tier) {
		return switch (tier) {
			case TWIG, SLIME, SPEEDY, VENOM -> Rarity.COMMON;
			case TNT, FROST, STORM, INFERNO -> Rarity.UNCOMMON;
			case VOID, SOUL, METEOR, TIDAL -> Rarity.RARE;
			case DRAGON, GODSLAYER, MILLION -> Rarity.EPIC;
		};
	}
}
