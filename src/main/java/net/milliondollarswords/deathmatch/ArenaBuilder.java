package net.milliondollarswords.deathmatch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Lays the arena floor and cover. Fighters are in adventure mode, so it only ever changes when the size does. */
final class ArenaBuilder {
	/** The y level of the floor blocks; players stand one above. */
	static final int FLOOR = 64;

	private ArenaBuilder() {
	}

	/** Fighters start on a circle this far from the middle. */
	static double spawnRadius(int size) {
		return size * 0.4;
	}

	static void build(ServerLevel level, int size) {
		int radius = size / 2 + 2;
		BlockState dark = block("black_concrete");
		BlockState grey = block("gray_concrete");
		BlockState red = block("red_concrete");
		BlockState gold = block("gold_block");
		BlockState light = block("sea_lantern");

		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				double distance = Math.sqrt(x * x + z * z);
				BlockState state;

				if (distance < 3.5) {
					state = gold;
				} else if (Math.floorMod(x, 8) == 4 && Math.floorMod(z, 8) == 4) {
					state = light;
				} else if ((int) Math.round(distance) % 10 == 0) {
					state = red; // target rings show how far away the middle is
				} else {
					state = (int) Math.round(distance) / 10 % 2 == 0 ? dark : grey;
				}

				level.setBlock(new BlockPos(x, FLOOR, z), state, 2);
			}
		}

		// Pillars to hide behind, kept clear of the starting circle.
		for (int ring = 10; ring < spawnRadius(size) - 4; ring += 10) {
			int count = ring / 10 * 4 + 2;

			for (int i = 0; i < count; i++) {
				double angle = Math.PI * 2.0 * (i + ring / 20.0) / count;
				pillar(level, (int) Math.round(Math.cos(angle) * ring), (int) Math.round(Math.sin(angle) * ring), 3 + i % 2);
			}
		}
	}

	private static void pillar(ServerLevel level, int x, int z, int height) {
		BlockState brick = block("polished_blackstone_bricks");
		BlockState top = block("sea_lantern");

		for (int dx = 0; dx < 2; dx++) {
			for (int dz = 0; dz < 2; dz++) {
				for (int y = 1; y <= height; y++) {
					level.setBlock(new BlockPos(x + dx, FLOOR + y, z + dz), y == height ? top : brick, 2);
				}
			}
		}
	}

	private static BlockState block(String id) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id)).defaultBlockState();
	}
}
