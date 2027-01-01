package net.milliondollarswords.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.milliondollarswords.MillionDollarSwords;

/** The two floating builds, each in a dimension of its own. They are built once per world, in the background. */
public final class Builds {
	public static final ResourceKey<Level> HALL = ResourceKey.create(Registries.DIMENSION, MillionDollarSwords.id("sword_hall"));
	public static final ResourceKey<Level> COLOSSEUM = ResourceKey.create(Registries.DIMENSION, MillionDollarSwords.id("grand_colosseum"));
	/** The y level players stand on in both builds. */
	public static final int GROUND = 65;

	private static final int BLOCKS_PER_TICK = 1_500;
	private static final List<Job> JOBS = new ArrayList<>();

	private Builds() {
	}

	public static void initialize() {
		Blueprint.initialize();
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			JOBS.clear();
			queue(server, HALL, "hall");
			queue(server, COLOSSEUM, "colosseum");
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> JOBS.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!JOBS.isEmpty() && JOBS.getFirst().run(BLOCKS_PER_TICK)) {
				JOBS.removeFirst();
			}
		});
	}

	private static void queue(MinecraftServer server, ResourceKey<Level> dimension, String name) {
		ServerLevel level = server.getLevel(dimension);

		if (level == null) {
			MillionDollarSwords.LOGGER.error("Dimension {} is missing", dimension.identifier());
		} else if (!Blueprint.isBuilt(level)) {
			JOBS.add(new Job(level, Blueprint.load(name)));
		}
	}

	/** Places whatever is left right now, for players who arrive before the background work is done. */
	public static void finish(ServerLevel level) {
		JOBS.removeIf(job -> job.level == level && job.run(Integer.MAX_VALUE));
	}

	/** For the automatic test: how many blocks are not what the design says. */
	public static int damagedBlocks(ServerLevel level) {
		return Blueprint.load(level.dimension() == HALL ? "hall" : "colosseum").differences(level, BlockPos.ZERO);
	}

	private record Job(ServerLevel level, Blueprint blueprint) {
		private boolean run(int limit) {
			if (!this.blueprint.place(this.level, BlockPos.ZERO, limit)) {
				return false;
			}

			Blueprint.markBuilt(this.level);
			return true;
		}
	}
}
