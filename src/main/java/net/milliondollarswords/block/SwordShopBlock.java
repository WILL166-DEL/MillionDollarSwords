package net.milliondollarswords.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import net.milliondollarswords.shop.ShopService;

/** The sell counter: right-click to sell everything sellable. It keeps its old id so placed ones survive the update. */
public class SwordShopBlock extends Block {
	public SwordShopBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			ShopService.sellAll(serverPlayer);
		}

		return InteractionResult.SUCCESS;
	}
}
