package net.milliondollarswords.world;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.milliondollarswords.MillionDollarSwords;
import net.milliondollarswords.block.ModBlocks;
import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;
import net.milliondollarswords.item.Fx;
import net.milliondollarswords.item.MoneySwordItem;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.shop.ShopService;

/** The floating sword shop: getting there by teleporter pad, the spinning swords, and buying by right-click. */
public final class SwordHall {
	/** Ticks a player has to stand on a pad. */
	private static final int CHARGE_TICKS = 30;
	/** A second click within this time buys the sword. */
	private static final int CONFIRM_TICKS = 120;
	/** Holding the button repeats the click every few ticks, so a real second click needs a pause before it. */
	private static final int CONFIRM_PAUSE = 8;

	private static final AttachmentType<ReturnPoint> RETURN_POINT = AttachmentRegistry.create(
			MillionDollarSwords.id("hall_return_point"), builder -> builder.persistent(ReturnPoint.CODEC).copyOnDeath());
	private static final AttachmentType<Boolean> GOT_PAD = AttachmentRegistry.create(
			MillionDollarSwords.id("got_pad"), builder -> builder.persistent(Codec.BOOL).copyOnDeath());
	private static final AttachmentType<Boolean> START_PAD_BUILT = AttachmentRegistry.create(
			MillionDollarSwords.id("start_pad_built"), builder -> builder.persistent(Codec.BOOL));

	private static final List<Stand> STANDS = new ArrayList<>();
	private static Vec3 arrival = Vec3.ZERO;

	private static final Map<UUID, Integer> CHARGES = new HashMap<>();
	/** Where players landed on a pad at home. They must walk away from that spot before a pad works for them again. */
	private static final Map<UUID, Vec3> LANDED_AT = new HashMap<>();
	private static final Map<UUID, Offer> OFFERS = new HashMap<>();

	private SwordHall() {
	}

	private static final class Stand {
		private final SwordTier tier;
		private final BlockPos pos;
		private final double scale;
		private @Nullable Entity sword;
		private @Nullable Entity label;

		private Stand(SwordTier tier, BlockPos pos, double scale) {
			this.tier = tier;
			this.pos = pos;
			this.scale = scale;
		}

		/** The sword models reach about 1.1 blocks below and 1.5 blocks above their centre at scale 1. */
		private double swordY() {
			return this.pos.getY() + 1.15 + 1.08 * this.scale;
		}

		private double labelY() {
			return this.swordY() + 1.5 * this.scale + 0.25;
		}

		private AABB area() {
			return new AABB(Vec3.atBottomCenterOf(this.pos), Vec3.atBottomCenterOf(this.pos.above(8))).inflate(1.0);
		}
	}

	private record Offer(SwordTier tier, long time) {
	}

	public static void initialize() {
		readLayout();

		ServerPlayerEvents.JOIN.register(SwordHall::welcome);
		ServerTickEvents.END_SERVER_TICK.register(SwordHall::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			CHARGES.clear();
			LANDED_AT.clear();
			OFFERS.clear();
			refreshDisplays();
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer player && isInside(player)));
	}

	private static void readLayout() {
		try (Reader reader = new InputStreamReader(SwordHall.class.getResourceAsStream("/blueprints/hall.json"), StandardCharsets.UTF_8)) {
			JsonObject layout = JsonParser.parseReader(reader).getAsJsonObject();
			JsonArray spot = layout.getAsJsonArray("arrival");
			arrival = new Vec3(spot.get(0).getAsDouble(), spot.get(1).getAsDouble(), spot.get(2).getAsDouble());

			for (JsonElement element : layout.getAsJsonArray("stands")) {
				JsonObject stand = element.getAsJsonObject();
				STANDS.add(new Stand(SwordTier.byId(stand.get("sword").getAsString()),
						new BlockPos(stand.get("x").getAsInt(), stand.get("y").getAsInt(), stand.get("z").getAsInt()),
						stand.get("scale").getAsDouble()));
			}
		} catch (IOException e) {
			throw new IllegalStateException("Could not read the sword hall layout", e);
		}
	}

	public static boolean isInside(ServerPlayer player) {
		return player.level().dimension() == Builds.HALL;
	}

	// ---------------------------------------------------------------- travelling

	public static void enter(ServerPlayer player) {
		if (Deathmatch.isParticipant(player)) {
			player.sendOverlayMessage(Component.translatable("deathmatch.milliondollarswords.shop_closed").withStyle(ChatFormatting.RED));
			return;
		}

		MinecraftServer server = player.level().getServer();
		ServerLevel hall = server.getLevel(Builds.HALL);

		if (hall == null || !player.isAlive() || player.isSpectator()) {
			return;
		}

		Builds.finish(hall);

		if (!isInside(player)) {
			player.setAttached(RETURN_POINT, ReturnPoint.of(player));
			departEffect(player);
		}

		LANDED_AT.remove(player.getUUID());
		player.stopRiding();
		player.teleportTo(hall, arrival.x, arrival.y, arrival.z, Set.of(), 180.0F, 0.0F, true);
		player.resetFallDistance();
		player.setGameMode(GameType.ADVENTURE); // look, don't break
		arriveEffect(player);
		player.sendOverlayMessage(Component.translatable("hall.milliondollarswords.welcome").withStyle(ChatFormatting.GOLD));
	}

	public static void leave(ServerPlayer player) {
		MinecraftServer server = player.level().getServer();
		ReturnPoint point = player.removeAttached(RETURN_POINT);
		departEffect(player);

		if (point == null) {
			// Got here some other way, such as /tp.
			Vec3 spawn = Vec3.atBottomCenterOf(server.overworld().getRespawnData().pos());
			player.teleportTo(server.overworld(), spawn.x, spawn.y, spawn.z, Set.of(), 0.0F, 0.0F, true);
			player.setGameMode(GameType.SURVIVAL);
		} else {
			point.send(server, player);
		}

		LANDED_AT.put(player.getUUID(), player.position());
		arriveEffect(player);
	}

	/** The deathmatch takes over a shopper: they will go back to where they were before shopping. */
	public static @Nullable ReturnPoint handOver(ServerPlayer player) {
		return player.removeAttached(RETURN_POINT);
	}

	private static void departEffect(ServerPlayer player) {
		Fx.burst(player.level(), ParticleTypes.REVERSE_PORTAL, player.position().add(0.0, 1.0, 0.0), 80, 0.4, 0.3);
		Fx.sound(player.level(), player.position(), "entity.enderman.teleport", 0.8F, 1.3F);
	}

	private static void arriveEffect(ServerPlayer player) {
		Fx.burst(player.level(), ParticleTypes.PORTAL, player.position().add(0.0, 1.0, 0.0), 80, 0.4, 0.5);
		Fx.sound(player.level(), player.position(), "block.beacon.activate", 0.8F, 1.6F);
	}

	// ---------------------------------------------------------------- first join

	private static void welcome(ServerPlayer player) {
		if (player.getAttachedOrElse(GOT_PAD, false)) {
			return;
		}

		player.setAttached(GOT_PAD, true);
		player.getInventory().placeItemBackInInventory(ModBlocks.teleporterPadStack(), Prediction.SERVER_ONLY);
		player.sendSystemMessage(Component.translatable("hall.milliondollarswords.first_join").withStyle(ChatFormatting.AQUA));
		ServerLevel overworld = player.level().getServer().overworld();

		// Only brand new worlds get the build, so it can never land on somebody's house.
		if (player.level() == overworld && overworld.getGameTime() < 1_200 && !overworld.getAttachedOrElse(START_PAD_BUILT, false)) {
			overworld.setAttached(START_PAD_BUILT, true);
			buildStartPad(overworld, player.blockPosition().offset(0, 0, -7));
		}
	}

	private static void buildStartPad(ServerLevel level, BlockPos near) {
		int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near.getX(), near.getZ()) - 1;
		BlockPos origin = new BlockPos(near.getX(), ground, near.getZ());

		// Legs for slopes and water.
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				for (int y = 2; y < 14 && x * x + z * z <= 13; y++) {
					BlockPos below = origin.offset(x, -y, z);

					if (level.getBlockState(below).isSolid()) {
						break;
					}

					level.setBlock(below, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 2);
				}
			}
		}

		Blueprint.load("start_pad").place(level, origin, Integer.MAX_VALUE);
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(MinecraftServer server) {
		ServerLevel hall = server.getLevel(Builds.HALL);
		boolean visitors = false;

		for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
			boolean inside = isInside(player);
			visitors |= inside;

			if (inside && player.getY() < 40.0) {
				player.teleportTo(hall, arrival.x, arrival.y, arrival.z, Set.of(), 180.0F, 0.0F, true);
			}

			// Left without the pad, for example with /tp: give the old game mode back.
			if (!inside && !Deathmatch.isParticipant(player) && player.hasAttached(RETURN_POINT)) {
				player.removeAttached(RETURN_POINT).restoreGameMode(player);
			}

			tickPad(player, inside);
		}

		if (visitors && hall != null) {
			if (server.getTickCount() % 20 == 0) {
				STANDS.forEach(stand -> maintain(server, hall, stand));
			}

			if (server.getTickCount() % 2 == 0) {
				spin(server.getTickCount());
			}
		}
	}

	private static void tickPad(ServerPlayer player, boolean inside) {
		UUID id = player.getUUID();

		Vec3 landed = LANDED_AT.get(id);

		if (landed != null) {
			// Measured by distance, because lag can make a player flicker on and off the pad right after landing.
			if (Math.hypot(player.getX() - landed.x, player.getZ() - landed.z) < 1.2) {
				CHARGES.remove(id);
				return;
			}

			LANDED_AT.remove(id);
		}

		if (!player.isAlive() || player.isSpectator() || !player.level().getBlockState(player.blockPosition()).is(ModBlocks.teleporterPad())) {
			CHARGES.remove(id);
			return;
		}

		int charge = CHARGES.merge(id, 1, Integer::sum);
		Vec3 feet = player.position();
		double angle = charge * 0.55;
		double height = 2.2 * charge / CHARGE_TICKS;
		Fx.ring(player.level(), ParticleTypes.END_ROD, feet.add(0.0, height, 0.0), 0.9, 3, angle);
		Fx.ring(player.level(), ParticleTypes.REVERSE_PORTAL, feet.add(0.0, 0.2, 0.0), 1.1, 6, -angle);

		if (charge == 1) {
			Fx.sound(player.level(), feet, "block.beacon.power_select", 0.8F, 1.5F);
			player.sendOverlayMessage(Component.translatable("hall.milliondollarswords.charging").withStyle(ChatFormatting.LIGHT_PURPLE));
		}

		if (charge >= CHARGE_TICKS) {
			CHARGES.remove(id);

			if (inside) {
				leave(player);
			} else {
				enter(player);
			}
		}
	}

	// ---------------------------------------------------------------- spinning swords

	/** Makes the labels pick up new prices. */
	public static void refreshDisplays() {
		for (Stand stand : STANDS) {
			stand.sword = null;
			stand.label = null;
		}
	}

	/** Spawns missing swords and labels and removes leftovers from an earlier session. */
	private static void maintain(MinecraftServer server, ServerLevel hall, Stand stand) {
		// Saved entities load a little after their chunk; adding ours earlier would create doubles.
		if (!hall.isPositionEntityTicking(stand.pos)) {
			return;
		}

		for (Entity entity : hall.getEntitiesOfClass(Display.class, stand.area())) {
			if (entity != stand.sword && entity != stand.label) {
				entity.discard();
			}
		}

		double x = stand.pos.getX() + 0.5;
		double z = stand.pos.getZ() + 0.5;

		if (stand.sword == null || stand.sword.isRemoved()) {
			stand.sword = summon(server, hall, stand, "item_display", x, stand.swordY(), z, String.format(Locale.ROOT,
					"{item:{id:\"milliondollarswords:%1$s\",count:1},item_display:\"none\",teleport_duration:3,view_range:2.0f,brightness:{sky:15,block:15},"
							+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[%2$.2ff,%2$.2ff,%2$.2ff]}}",
					stand.tier.id(), stand.scale));
		}

		if (stand.label == null || stand.label.isRemoved()) {
			double size = stand.tier == SwordTier.MILLION ? 1.5 : 0.85;
			stand.label = summon(server, hall, stand, "text_display", x, stand.labelY(), z, String.format(Locale.ROOT,
					"{text:[{translate:\"%1$s\",color:\"#%2$06X\",bold:true},{text:\"\\n%4$s\",color:\"green\",bold:true}],billboard:\"center\",shadow:1b,"
							+ "background:1610612736,line_width:220,brightness:{sky:15,block:15},"
							+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[%3$.2ff,%3$.2ff,%3$.2ff]}}",
					stand.tier.nameKey(), stand.tier.color(), size, Money.format(ModConfig.sword(stand.tier).price)));
		}
	}

	private static @Nullable Entity summon(MinecraftServer server, ServerLevel hall, Stand stand, String type, double x, double y, double z, String data) {
		Set<Entity> before = new HashSet<>(hall.getEntitiesOfClass(Display.class, stand.area()));
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(hall).withSuppressedOutput(),
				String.format(Locale.ROOT, "summon minecraft:%s %.3f %.3f %.3f ", type, x, y, z) + data);

		for (Entity entity : hall.getEntitiesOfClass(Display.class, stand.area())) {
			if (!before.contains(entity)) {
				return entity;
			}
		}

		MillionDollarSwords.LOGGER.error("Could not place the {} for {}", type, stand.tier.id());
		return null;
	}

	private static void spin(int ticks) {
		for (Stand stand : STANDS) {
			if (stand.sword != null && !stand.sword.isRemoved()) {
				double bob = Math.sin((ticks + stand.pos.getX() * 7) * 0.05) * 0.07;
				stand.sword.setYRot((ticks * 3.0F + stand.pos.getX() * 20.0F) % 360.0F);
				stand.sword.setPos(stand.pos.getX() + 0.5, stand.swordY() + bob, stand.pos.getZ() + 0.5);
			}
		}
	}

	/** For the automatic test: how many stands show both a sword and a label. */
	public static int completeStands() {
		int complete = 0;

		for (Stand stand : STANDS) {
			if (stand.sword != null && !stand.sword.isRemoved() && stand.label != null && !stand.label.isRemoved()) {
				complete++;
			}
		}

		return complete;
	}

	public static BlockPos standOf(SwordTier tier) {
		return STANDS.stream().filter(stand -> stand.tier == tier).findFirst().orElseThrow().pos;
	}

	// ---------------------------------------------------------------- buying

	/** The first click shows the price, a second one buys. Called for the stand and for the space the sword spins in. */
	public static void click(ServerPlayer player, BlockPos pos) {
		if (!isInside(player)) {
			return;
		}

		for (Stand stand : STANDS) {
			if (stand.pos.getX() == pos.getX() && stand.pos.getZ() == pos.getZ()) {
				offer(player, stand);
				return;
			}
		}
	}

	private static void offer(ServerPlayer player, Stand stand) {
		long now = player.level().getGameTime();
		Offer last = OFFERS.get(player.getUUID());
		long price = ModConfig.sword(stand.tier).price;

		if (last != null && last.tier == stand.tier && now - last.time >= CONFIRM_PAUSE && now - last.time <= CONFIRM_TICKS) {
			OFFERS.remove(player.getUUID());

			if (ShopService.buy(player, stand.tier)) {
				Vec3 middle = new Vec3(stand.pos.getX() + 0.5, stand.swordY(), stand.pos.getZ() + 0.5);
				Fx.burst(player.level(), ParticleTypes.TOTEM_OF_UNDYING, middle, 60, 0.4, 0.5);
			}

			return;
		}

		boolean fresh = last == null || last.tier != stand.tier || now - last.time > CONFIRM_TICKS;
		OFFERS.put(player.getUUID(), new Offer(stand.tier, now));

		if (fresh) {
			player.sendSystemMessage(MoneySwordItem.displayName(stand.tier));
			player.sendSystemMessage(Component.translatable(stand.tier.abilityKey()).withStyle(ChatFormatting.GRAY));
			Fx.sound(player.level(), player.position(), "block.note_block.pling", 0.6F, 1.4F);
		}

		player.sendOverlayMessage(Economy.get(player) >= price
				? Component.translatable("hall.milliondollarswords.click_again", Money.format(price)).withStyle(ChatFormatting.GREEN)
				: Component.translatable("message.milliondollarswords.too_expensive", Money.format(price - Economy.get(player))).withStyle(ChatFormatting.RED));
	}
}
