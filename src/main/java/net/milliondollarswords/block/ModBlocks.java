package net.milliondollarswords.block;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

import net.milliondollarswords.MillionDollarSwords;

public final class ModBlocks {
	private static final ResourceKey<Block> SHOP_BLOCK_KEY = ResourceKey.create(Registries.BLOCK, MillionDollarSwords.id("sword_shop"));
	private static final ResourceKey<Item> SHOP_ITEM_KEY = ResourceKey.create(Registries.ITEM, MillionDollarSwords.id("sword_shop"));

	private ModBlocks() {
	}

	public static void initialize() {
		Block block = new SwordShopBlock(BlockBehaviour.Properties.of()
				.strength(2.5F)
				.sound(BlockSoundSets.WOOD)
				.setId(SHOP_BLOCK_KEY));
		Registry.register(BuiltInRegistries.BLOCK, SHOP_BLOCK_KEY, block);

		Item item = new BlockItem(block, new Item.Properties().useBlockDescriptionPrefix().setId(SHOP_ITEM_KEY));
		Registry.register(BuiltInRegistries.ITEM, SHOP_ITEM_KEY, item);

		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(tab -> tab.accept(item));
	}
}
