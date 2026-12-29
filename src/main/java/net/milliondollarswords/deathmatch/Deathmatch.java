package net.milliondollarswords.deathmatch;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;
import net.milliondollarswords.item.Fx;

/**
 * Shopping time, then everyone is moved to the arena dimension to fight inside a shrinking border.
 * The last player standing wins the prize, then everyone goes back to where they were.
 */
public final class Deathmatch {
	public enum Phase { OFF, SHOPPING, COUNTDOWN, FIGHT, CELEBRATION }

	public static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION, MillionDollarSwords.id("arena"));

	private static final int CELEBRATION_TICKS = 200;
	private static final int SUDDEN_DEATH_DELAY = 1_200;

	/** Shopping ticks left, saved with the world so closing the game does not reset the clock. -1 means switched off. */
	private static final AttachmentType<Long> SAVED_TIMER = AttachmentRegistry.create(
			MillionDollarSwords.id("deathmatch_timer"), builder -> builder.persistent(Codec.LONG));
	private static final AttachmentType<ReturnPoint> RETURN_POINT = AttachmentRegistry.create(
			MillionDollarSwords.id("return_point"), builder -> builder.persistent(ReturnPoint.CODEC).copyOnDeath());

	private static Phase phase = Phase.OFF;
	/** Ticks left in the shopping, countdown and celebration phases; ticks elapsed in the fight. */
	private static long clock;
	private static long shoppingTicks = 1;
	private static int startingFighters;
	private static @Nullable ServerBossEvent bar;
	/** Still in the fight. */
	private static final Set<UUID> FIGHTERS = new HashSet<>();
	/** Everyone taken to the arena this match, including those already knocked out. */
	private static final Set<UUID> PARTICIPANTS = new HashSet<>();

	private Deathmatch() {
	}

	public static void initialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(Deathmatch::load);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> reset());
		ServerTickEvents.END_SERVER_TICK.register(Deathmatch::tick);

		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isParticipant(player) && phase != Phase.FIGHT));

		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
			if (phase == Phase.FIGHT && entity instanceof ServerPlayer player && FIGHTERS.contains(player.getUUID())) {
				knockOut(player, source);
				return false; // nobody really dies, so nobody drops the swords they paid for
			}

			return true;
		});
	}

	// ---------------------------------------------------------------- questions other classes ask

	public static Phase phase() {
		return phase;
	}

	public static boolean isParticipant(Player player) {
		return PARTICIPANTS.contains(player.getUUID());
	}

	/** Sword abilities hit other players only while both are fighting, unless the config allows it everywhere. */
	public static boolean areFighting(Player first, Player second) {
		return phase == Phase.FIGHT && FIGHTERS.contains(first.getUUID()) && FIGHTERS.contains(second.getUUID());
	}

	/** True during the countdown, when abilities would only be wasted. */
	public static boolean isHoldingFire(Player player) {
		return phase == Phase.COUNTDOWN && isParticipant(player);
	}

	// ---------------------------------------------------------------- commands

	public static void startShopping(MinecraftServer server, int minutes) {
		cancel(server);
		shoppingTicks = Math.max(1, minutes * 1_200L);
		clock = shoppingTicks;
		phase = Phase.SHOPPING;
		save(server);
		broadcast(server, Component.translatable("deathmatch.milliondollarswords.shopping", minutes).withStyle(ChatFormatting.GOLD));
	}

	/** Skips straight to the arena. Allowed with one player so the arena can be tested alone. */
	public static boolean startNow(MinecraftServer server) {
		cancel(server);
		return enterArena(server);
	}

	public static void stop(MinecraftServer server) {
		cancel(server);
		save(server);
	}

	public static Component status() {
		return switch (phase) {
			case OFF -> Component.translatable("deathmatch.milliondollarswords.status_off");
			case SHOPPING -> Component.translatable("deathmatch.milliondollarswords.bar_shopping", time(clock));
			case COUNTDOWN, CELEBRATION -> Component.translatable("deathmatch.milliondollarswords.status_arena");
			case FIGHT -> Component.translatable("deathmatch.milliondollarswords.status_fight", FIGHTERS.size());
		};
	}

	// ---------------------------------------------------------------- the clock

	private static void load(MinecraftServer server) {
		reset();
		ModConfig.DeathmatchSettings settings = ModConfig.get().deathmatch;
		Long saved = server.overworld().getAttached(SAVED_TIMER);
		shoppingTicks = Math.max(1, settings.shoppingMinutes * 1_200L);

		if (saved != null && saved >= 0) {
			phase = Phase.SHOPPING;
			clock = saved;
			shoppingTicks = Math.max(shoppingTicks, saved);
		} else if (saved == null && settings.autoStart) {
			phase = Phase.SHOPPING;
			clock = shoppingTicks;
		}
	}

	private static void save(MinecraftServer server) {
		server.overworld().setAttached(SAVED_TIMER, phase == Phase.SHOPPING ? clock : -1L);
	}

	private static void reset() {
		phase = Phase.OFF;
		clock = 0;
		FIGHTERS.clear();
		PARTICIPANTS.clear();

		if (bar != null) {
			bar.removeAllPlayers();
			bar = null;
		}
	}

	/** Players are sent home by the sweep in {@link #tick}. */
	private static void cancel(MinecraftServer server) {
		reset();
		ServerLevel arena = server.getLevel(ARENA);

		if (arena != null) {
			arena.getWorldBorder().setSize(ModConfig.get().deathmatch.arenaSize);
		}
	}

	private static void tick(MinecraftServer server) {
		switch (phase) {
			case OFF -> { }
			case SHOPPING -> tickShopping(server);
			case COUNTDOWN -> tickCountdown(server);
			case FIGHT -> tickFight(server);
			case CELEBRATION -> tickCelebration(server);
		}

		if (server.getTickCount() % 10 == 0) {
			// Covers the end of a match, /deathmatch stop, players who left mid-fight, and crashes.
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				if (player.hasAttached(RETURN_POINT) && !isParticipant(player) && player.isAlive()) {
					sendHome(server, player);
				}
			}
		}
	}

	private static void tickShopping(MinecraftServer server) {
		List<ServerPlayer> ready = availablePlayers(server);

		if (ready.isEmpty()) {
			return; // the clock only runs while somebody is playing
		}

		if (clock > 0) {
			clock--;

			if (clock % 20 == 0) {
				save(server);
				long seconds = clock / 20;

				if (seconds == 600 || seconds == 300 || seconds == 60) {
					broadcast(server, Component.translatable("deathmatch.milliondollarswords.warning", time(clock)).withStyle(ChatFormatting.YELLOW));
					soundAll(server, "block.note_block.pling", 1.0F);
				} else if (seconds > 0 && seconds <= 10) {
					titleAll(server, Component.literal(Long.toString(seconds)).withStyle(ChatFormatting.RED),
							Component.translatable("deathmatch.milliondollarswords.get_ready"));
					soundAll(server, "block.note_block.pling", 0.8F);
				}
			}
		}

		int missing = ModConfig.get().deathmatch.minimumPlayers - ready.size();

		if (clock % 20 == 0) {
			Component text = clock > 0 || missing <= 0
					? Component.translatable("deathmatch.milliondollarswords.bar_shopping", time(clock))
					: Component.translatable("deathmatch.milliondollarswords.bar_waiting", missing);
			showBar(server, text, (float) clock / shoppingTicks, BossEvent.BossBarColor.YELLOW);
		}

		if (clock <= 0 && missing <= 0) {
			enterArena(server);
		}
	}

	private static boolean enterArena(MinecraftServer server) {
		ServerLevel arena = server.getLevel(ARENA);

		if (arena == null) {
			MillionDollarSwords.LOGGER.error("The arena dimension is missing, so the deathmatch cannot start");
			phase = Phase.OFF;
			save(server);
			return false;
		}

		ModConfig.DeathmatchSettings settings = ModConfig.get().deathmatch;
		ArenaBuilder.build(arena, settings.arenaSize);
		WorldBorder border = arena.getWorldBorder();
		border.setCenter(0.5, 0.5);
		border.setSize(settings.arenaSize);
		border.setSafeZone(0.0);
		border.setDamagePerBlock(1.0);
		border.setWarningBlocks(4);

		phase = Phase.COUNTDOWN;
		clock = settings.countdownSeconds * 20L;
		FIGHTERS.clear();
		PARTICIPANTS.clear();
		save(server);

		List<ServerPlayer> players = availablePlayers(server);

		for (int i = 0; i < players.size(); i++) {
			bringIn(players.get(i), arena, i, players.size());
		}

		titleAll(server, Component.translatable("deathmatch.milliondollarswords.title").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
				Component.translatable("deathmatch.milliondollarswords.last_standing"));
		soundAll(server, "entity.wither.spawn", 0.9F);
		return true;
	}

	private static void tickCountdown(MinecraftServer server) {
		ServerLevel arena = server.getLevel(ARENA);
		clock--;

		if (clock % 20 != 0) {
			return;
		}

		// Someone who was on the death screen, or joined late, can still make it in before the fight starts.
		for (ServerPlayer player : availablePlayers(server)) {
			if (!isParticipant(player)) {
				bringIn(player, arena, PARTICIPANTS.size(), PARTICIPANTS.size() + 1);
			}
		}

		long seconds = clock / 20;
		showBar(server, Component.translatable("deathmatch.milliondollarswords.bar_countdown", seconds), 1.0F, BossEvent.BossBarColor.YELLOW);

		if (seconds > 0 && seconds <= 5) {
			titleAll(server, Component.literal(Long.toString(seconds)).withStyle(ChatFormatting.GOLD), Component.empty());
			soundAll(server, "block.note_block.pling", 1.0F);
		}

		if (clock <= 0) {
			ModConfig.DeathmatchSettings settings = ModConfig.get().deathmatch;
			phase = Phase.FIGHT;
			clock = 0;
			startingFighters = FIGHTERS.size();
			arena.getWorldBorder().lerpSizeBetween(settings.arenaSize, settings.finalSize, shrinkTicks(), arena.getGameTime());
			titleAll(server, Component.translatable("deathmatch.milliondollarswords.fight").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
					Component.translatable("deathmatch.milliondollarswords.border_closing"));
			soundAll(server, "entity.ender_dragon.growl", 1.0F);
		}
	}

	private static void tickFight(MinecraftServer server) {
		ServerLevel arena = server.getLevel(ARENA);
		clock++;

		// Leaving the game or the arena counts as giving up.
		for (UUID id : List.copyOf(FIGHTERS)) {
			ServerPlayer player = server.getPlayerList().getPlayer(id);

			if (player == null || !player.isAlive() || player.level() != arena) {
				FIGHTERS.remove(id);
				PARTICIPANTS.remove(id);
			}
		}

		if (FIGHTERS.size() <= (startingFighters > 1 ? 1 : 0)) {
			finish(server, arena);
			return;
		}

		boolean suddenDeath = clock > shrinkTicks() + SUDDEN_DEATH_DELAY;

		if (clock % 20 == 0) {
			double size = arena.getWorldBorder().getSize();
			showBar(server, suddenDeath
							? Component.translatable("deathmatch.milliondollarswords.bar_sudden_death", FIGHTERS.size())
							: Component.translatable("deathmatch.milliondollarswords.bar_fight", FIGHTERS.size(), (int) Math.round(size)),
					(float) (size / ModConfig.get().deathmatch.arenaSize), BossEvent.BossBarColor.RED);

			if (suddenDeath) {
				// Hiding in the middle forever is not an option.
				for (UUID id : List.copyOf(FIGHTERS)) {
					ServerPlayer player = server.getPlayerList().getPlayer(id);

					if (player != null) {
						player.hurtServer(arena, arena.damageSources().magic(), 2.0F);
					}
				}
			}
		}
	}

	private static void tickCelebration(MinecraftServer server) {
		clock--;
		ServerLevel arena = server.getLevel(ARENA);

		if (clock % 12 == 0) {
			for (UUID id : FIGHTERS) {
				ServerPlayer winner = server.getPlayerList().getPlayer(id);

				if (winner != null && winner.level() == arena) {
					double angle = clock * 0.3;
					Fx.firework(arena, winner.position().add(Math.cos(angle) * 4.0, 2.0, Math.sin(angle) * 4.0), 0xFFD21F, 0x55FF7F);
				}
			}
		}

		if (clock <= 0) {
			reset();
			save(server);
			broadcast(server, Component.translatable("deathmatch.milliondollarswords.over").withStyle(ChatFormatting.GRAY));
		}
	}

	// ---------------------------------------------------------------- players

	/** Everyone alive and actually playing. */
	private static List<ServerPlayer> availablePlayers(MinecraftServer server) {
		List<ServerPlayer> players = new ArrayList<>();

		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isAlive() && !player.isSpectator()) {
				players.add(player);
			}
		}

		return players;
	}

	private static void bringIn(ServerPlayer player, ServerLevel arena, int index, int total) {
		if (!player.hasAttached(RETURN_POINT)) {
			player.setAttached(RETURN_POINT, new ReturnPoint(player.level().dimension().identifier(), player.getX(), player.getY(), player.getZ(),
					player.getYRot(), player.getXRot(), player.gameMode.getGameModeForPlayer().getId()));
		}

		PARTICIPANTS.add(player.getUUID());
		FIGHTERS.add(player.getUUID());

		double angle = Math.PI * 2.0 * index / Math.max(1, total);
		double radius = ArenaBuilder.spawnRadius(ModConfig.get().deathmatch.arenaSize);
		double x = 0.5 + Math.cos(angle) * radius;
		double z = 0.5 + Math.sin(angle) * radius;
		float yaw = (float) Math.toDegrees(Math.atan2(x - 0.5, 0.5 - z)); // face the middle

		player.stopRiding();
		player.teleportTo(arena, x, ArenaBuilder.FLOOR + 1.0, z, Set.of(), yaw, 0.0F, true);
		player.setGameMode(GameType.ADVENTURE);
		refresh(player);
	}

	private static void knockOut(ServerPlayer player, DamageSource source) {
		ServerLevel arena = player.level();
		FIGHTERS.remove(player.getUUID());
		Fx.lightning(arena, player.position());
		refresh(player);
		player.setGameMode(GameType.SPECTATOR);

		Component message = source.getEntity() instanceof ServerPlayer killer && killer != player
				? Component.translatable("deathmatch.milliondollarswords.knocked_out_by", player.getDisplayName(), killer.getDisplayName(), FIGHTERS.size())
				: Component.translatable("deathmatch.milliondollarswords.knocked_out", player.getDisplayName(), FIGHTERS.size());
		broadcast(arena.getServer(), message.copy().withStyle(ChatFormatting.RED));
	}

	private static void finish(MinecraftServer server, ServerLevel arena) {
		phase = Phase.CELEBRATION;
		clock = CELEBRATION_TICKS;
		arena.getWorldBorder().setSize(ModConfig.get().deathmatch.arenaSize);
		ServerPlayer winner = FIGHTERS.isEmpty() ? null : server.getPlayerList().getPlayer(FIGHTERS.iterator().next());

		if (winner == null) {
			titleAll(server, Component.translatable("deathmatch.milliondollarswords.no_winner").withStyle(ChatFormatting.GRAY), Component.empty());
			showBar(server, Component.translatable("deathmatch.milliondollarswords.no_winner"), 1.0F, BossEvent.BossBarColor.WHITE);
			return;
		}

		long prize = ModConfig.get().deathmatch.winnerPrize;
		Economy.add(winner, prize);
		Component text = Component.translatable("deathmatch.milliondollarswords.winner", winner.getDisplayName());
		titleAll(server, text.copy().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
				Component.translatable("deathmatch.milliondollarswords.prize", Money.format(prize)));
		broadcast(server, text.copy().withStyle(ChatFormatting.GOLD));
		showBar(server, text, 1.0F, BossEvent.BossBarColor.GREEN);
		soundAll(server, "ui.toast.challenge_complete", 1.0F);
	}

	private static void sendHome(MinecraftServer server, ServerPlayer player) {
		ReturnPoint point = player.removeAttached(RETURN_POINT);

		if (point == null) {
			return;
		}

		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, point.dimension()));

		if (level == null) {
			level = server.overworld();
		}

		player.stopRiding();
		player.teleportTo(level, point.x(), point.y(), point.z(), Set.of(), point.yaw(), point.pitch(), true);
		player.setGameMode(GameType.byId(point.gameMode()));
		refresh(player);
	}

	private static void refresh(ServerPlayer player) {
		player.removeAllEffects();
		player.clearFire();
		player.resetFallDistance();
		player.setDeltaMovement(Vec3.ZERO);
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
	}

	// ---------------------------------------------------------------- messages

	private static long shrinkTicks() {
		return ModConfig.get().deathmatch.shrinkMinutes * 1_200L;
	}

	private static String time(long ticks) {
		long seconds = (ticks + 19) / 20;
		return "%d:%02d".formatted(seconds / 60, seconds % 60);
	}

	private static void showBar(MinecraftServer server, Component text, float progress, BossEvent.BossBarColor color) {
		if (bar == null) {
			bar = new ServerBossEvent(UUID.randomUUID(), text, color, BossEvent.BossBarOverlay.PROGRESS);
		}

		bar.setName(text);
		bar.setColor(color);
		bar.setProgress(Math.clamp(progress, 0.0F, 1.0F));
		server.getPlayerList().getPlayers().forEach(bar::addPlayer);
	}

	private static void broadcast(MinecraftServer server, Component message) {
		server.getPlayerList().broadcastSystemMessage(message, false);
	}

	private static void titleAll(MinecraftServer server, Component title, Component subtitle) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
			player.connection.send(new ClientboundSetTitleTextPacket(title));
		}
	}

	private static void soundAll(MinecraftServer server, String sound, float pitch) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Fx.sound(player.level(), player.position(), sound, 0.7F, pitch);
		}
	}
}
