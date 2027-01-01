package net.milliondollarswords.block;

import java.util.function.Function;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.milliondollarswords.MillionDollarSwords;

public final class ModBlocks {
	private static Block teleporterPad;
	private static Item teleporterPadItem;

	private ModBlocks() {
	}

	public static void initialize() {
		Block counter = register("sword_shop", SwordShopBlock::new, BlockBehaviour.Properties.of().strength(2.5F).sound(BlockSoundSets.WOOD));
		Item counterItem = registerItem("sword_shop", counter, new Item.Properties());

		teleporterPad = register("teleporter_pad", TeleporterPadBlock::new,
				BlockBehaviour.Properties.of().strength(2.0F).sound(BlockSoundSets.METAL).noOcclusion().lightLevel(state -> 12));
		teleporterPadItem = registerItem("teleporter_pad", teleporterPad, new Item.Properties().rarity(Rarity.RARE));

		// These two only exist inside the sword hall, so they have no item and cannot be broken.
		register("sword_stand", SwordStandBlock::new,
				BlockBehaviour.Properties.of().strength(-1.0F, 3_600_000.0F).noLootTable().noOcclusion().lightLevel(state -> 10));
		register("sword_case", SwordStandBlock::new,
				BlockBehaviour.Properties.of().strength(-1.0F, 3_600_000.0F).noLootTable().noOcclusion().lightLevel(state -> 10));

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(tab -> {
			tab.accept(teleporterPadItem);
			tab.accept(counterItem);
		});
	}

	public static Block teleporterPad() {
		return teleporterPad;
	}

	public static ItemStack teleporterPadStack() {
		return new ItemStack(teleporterPadItem);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, MillionDollarSwords.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item registerItem(String name, Block block, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, MillionDollarSwords.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, properties.useBlockDescriptionPrefix().setId(key)));
	}
}
