package net.milliondollarswords.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Stand on it to travel to the sword hall, or home again. The travelling itself is in SwordHall. */
public class TeleporterPadBlock extends Block {
	private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0);

	public TeleporterPadBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = 0; i < 3; i++) {
			level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 0.3 + random.nextDouble(), pos.getZ() + random.nextDouble(),
					(random.nextDouble() - 0.5) * 0.4, 0.2, (random.nextDouble() - 0.5) * 0.4);
		}

		if (random.nextDouble() < 0.5) {
			level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.1 + random.nextDouble() * 0.8, pos.getY() + 0.3, pos.getZ() + 0.1 + random.nextDouble() * 0.8, 0.0, 0.05, 0.0);
		}
	}
}
