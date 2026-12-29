package net.milliondollarswords.item;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.IntConsumer;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** Runs abilities that last longer than one tick, such as the black hole. */
public final class AbilityScheduler {
	private static final List<Task> TASKS = new ArrayList<>();
	/** Tasks started while others are ticking, so the list above is never changed mid-loop. */
	private static final List<Task> STARTING = new ArrayList<>();

	private AbilityScheduler() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			TASKS.clear();
			STARTING.clear();
			SwordAbilities.clear();
		});
	}

	/** Calls the action once per tick with 0, 1, ... ticks-1. Stops early if the owner leaves the level or dies. */
	public static void run(ServerLevel level, ServerPlayer owner, int ticks, IntConsumer action) {
		STARTING.add(new Task(level, owner, ticks, action));
	}

	private static void tick() {
		TASKS.addAll(STARTING);
		STARTING.clear();
		Iterator<Task> iterator = TASKS.iterator();

		while (iterator.hasNext()) {
			Task task = iterator.next();

			if (task.owner.isRemoved() || !task.owner.isAlive() || task.owner.isSpectator() || task.owner.level() != task.level) {
				iterator.remove();
				continue;
			}

			task.action.accept(task.age++);

			if (task.age >= task.ticks) {
				iterator.remove();
			}
		}
	}

	private static final class Task {
		private final ServerLevel level;
		private final ServerPlayer owner;
		private final int ticks;
		private final IntConsumer action;
		private int age;

		private Task(ServerLevel level, ServerPlayer owner, int ticks, IntConsumer action) {
			this.level = level;
			this.owner = owner;
			this.ticks = ticks;
			this.action = action;
		}
	}
}
