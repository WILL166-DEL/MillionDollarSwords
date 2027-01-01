package net.milliondollarswords.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import net.milliondollarswords.world.SwordHall;

/** Used for the pedestal and for the invisible space above it, so players can simply click the spinning sword. */
public class SwordStandBlock extends Block {
	public SwordStandBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer serverPlayer) {
			SwordHall.click(serverPlayer, pos);
		}

		return InteractionResult.SUCCESS;
	}
}
