package net.milliondollarswords.test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;

import org.spongepowered.asm.mixin.MixinEnvironment;

import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.milliondollarswords.block.ModBlocks;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.item.SwordAbilities;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.world.Builds;
import net.milliondollarswords.world.SwordHall;

/** Starts the real game, buys swords, uses every ability and saves screenshots. Never included in the mod jar. */
@SuppressWarnings("UnstableApiUsage")
public class SwordShopGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			MixinEnvironment.getCurrentEnvironment().audit();
			world.getServer().runCommand("gamemode survival @a");

			buySwords(context, world);

			for (SwordTier tier : SwordTier.values()) {
				hold(context, world, tier);
				context.takeScreenshot("holding_" + tier.id());
			}

			for (SwordTier tier : SwordTier.values()) {
				useAbility(context, world, tier);
			}

			playDeathmatch(context, world);
		}
	}

	private static void buySwords(ClientGameTestContext context, TestSingleplayerContext world) {
		ServerPlayer player = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer());
		world.getServer().runOnServer(server -> {
			check(player.getInventory().countItem(ModBlocks.teleporterPadStack().getItem()) == 1, "New players should start with one teleporter pad");
		});
		context.takeScreenshot("start_teleporter");

		// Travel by standing on a pad, exactly as a player would.
		BlockPos pad = world.getServer().computeOnServer(server -> {
			BlockPos feet = player.blockPosition();
			player.level().setBlock(feet, ModBlocks.teleporterPad().defaultBlockState(), 3);
			player.teleportTo(feet.getX() + 0.5, feet.getY() + 0.25, feet.getZ() + 0.5);
			return feet;
		});
		context.waitTicks(15);
		context.takeScreenshot("teleporter_charging");
		context.waitTicks(60);
		world.getServer().runOnServer(server -> {
			check(SwordHall.isInside(player), "The teleporter pad did not lead to the sword hall");
			check(player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "Visitors should be in adventure mode");
		});
		world.getConnection().waitForChunksRender();
		context.waitTicks(40);
		check(world.getServer().computeOnServer(server -> SwordHall.completeStands()) == SwordTier.values().length,
				"Some stands have no spinning sword or label");
		context.takeScreenshot("hall_arrival");
		view(context, world, player, -12.5, 65.0, 0.5, 90.0F, -5.0F, "hall_stands");
		view(context, world, player, 9.5, 65.0, 9.5, 135.0F, -20.0F, "hall_dome");
		world.getServer().runOnServer(server -> player.teleportTo(0.5, 65.0, 9.5));

		world.getServer().runCommand("money set 1000010 @a");
		expectBalance(context, world, 1_000_010, "after /money set");
		clickStand(context, world, player, SwordTier.TWIG);
		expectBalance(context, world, 1_000_010, "after only one click");
		clickStand(context, world, player, SwordTier.TWIG);
		expectBalance(context, world, 1_000_000, "after buying the $10 sword");

		clickStand(context, world, player, SwordTier.MILLION);
		clickStand(context, world, player, SwordTier.MILLION);
		expectBalance(context, world, 0, "after buying the $1,000,000 sword");
		context.waitTicks(15);
		context.takeScreenshot("million_dollar_purchase");

		// A player with no money must not get a sword.
		int before = countItems(world);
		clickStand(context, world, player, SwordTier.MILLION);
		clickStand(context, world, player, SwordTier.MILLION);
		expectBalance(context, world, 0, "after a purchase that should be refused");
		check(countItems(world) == before, "The shop handed out a sword without payment");
		context.waitTicks(120); // let the celebration finish

		// The pad in the hall leads home, and must not send the player straight back.
		for (int trip = 1; trip <= 5; trip++) {
			String where = " on trip " + trip;

			if (trip > 1) {
				// Step off the pad at home and back on again.
				world.getServer().runOnServer(server -> player.teleportTo(pad.getX() + 3.5, pad.getY() + 0.5, pad.getZ() + 0.5));
				context.waitTicks(10);
				world.getServer().runOnServer(server -> player.teleportTo(pad.getX() + 0.5, pad.getY() + 0.25, pad.getZ() + 0.5));
				context.waitTicks(60);
				world.getServer().runOnServer(server -> check(SwordHall.isInside(player),
						"The pad at home did nothing" + where + "; player at " + player.position() + " in " + player.level().dimension()));
			}

			world.getServer().runOnServer(server -> player.teleportTo(0.5, 65.25, 18.5));
			context.waitTicks(120);
			world.getServer().runOnServer(server -> check(player.level() == server.overworld(),
					"Not home" + where + "; player at " + player.position() + " in " + player.level().dimension()));
		}

		world.getServer().runOnServer(server -> {
			check(player.blockPosition().equals(pad), "The player came back to the wrong place");
			check(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "The game mode was not restored after shopping");
			player.level().setBlock(pad, Blocks.AIR.defaultBlockState(), 3);
		});
		System.out.println("[hall test] passed");
	}

	private static void view(ClientGameTestContext context, TestSingleplayerContext world, ServerPlayer player, double x, double y, double z,
			float yaw, float pitch, String name) {
		world.getServer().runOnServer(server -> player.teleportTo(player.level(), x, y, z, Set.of(), yaw, pitch, true));
		context.waitTicks(15);
		context.takeScreenshot(name);
	}

	private static void clickStand(ClientGameTestContext context, TestSingleplayerContext world, ServerPlayer player, SwordTier tier) {
		world.getServer().runOnServer(server -> SwordHall.click(player, SwordHall.standOf(tier).above(2)));
		context.waitTicks(12);
	}

	/** A second, simulated player joins, the two fight, and the real player loses. */
	private static void playDeathmatch(ClientGameTestContext context, TestSingleplayerContext world) {
		ServerPlayer player = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer());
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("money set 1000000 @a");
		Vec3 home = world.getServer().computeOnServer(server -> player.position());
		double homeBorder = world.getServer().computeOnServer(server -> server.overworld().getWorldBorder().getSize());
		ServerPlayer rival = world.getServer().computeOnServer(SwordShopGameTest::addRival);

		// The clock must move everyone by itself when shopping time runs out, even from inside the sword hall.
		world.getServer().runOnServer(server -> SwordHall.enter(player));
		world.getServer().runCommand("deathmatch start 1");
		context.waitTicks(600);
		context.takeScreenshot("deathmatch_shopping_timer");
		check(Deathmatch.phase() == Deathmatch.Phase.SHOPPING, "Shopping time ended too early");
		context.waitTicks(640);
		check(Deathmatch.phase() == Deathmatch.Phase.COUNTDOWN, "The clock ran out but nobody was moved");
		world.getServer().runOnServer(server -> check(player.level().dimension() == Builds.COLOSSEUM, "The clock did not move the player"));
		world.getServer().runCommand("deathmatch stop");
		context.waitTicks(40);
		world.getServer().runOnServer(server -> check(player.level() == server.overworld() && player.position().distanceTo(home) < 3.0,
				"/deathmatch stop did not send the player home"));
		System.out.println("[deathmatch test] clock works");

		world.getServer().runCommand("deathmatch now");
		context.waitTicks(80);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot("deathmatch_countdown");
		context.getInput().lookAt(180.0F, -25.0F);
		context.waitTicks(3);
		context.takeScreenshot("colosseum");
		world.getServer().runOnServer(server -> {
			check(player.level().dimension() == Builds.COLOSSEUM, "The player was not taken to the arena");
			check(rival.level().dimension() == Builds.COLOSSEUM, "The second player was not taken to the arena");
			check(player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "Fighters should be in adventure mode");
			player.hurtServer(player.level(), player.level().damageSources().magic(), 5.0F);
			check(player.getHealth() == player.getMaxHealth(), "Players can be hurt before the fight starts");
		});

		world.getServer().runCommand("execute as @p run shop");
		context.waitTicks(5);
		world.getServer().runOnServer(server -> check(player.level().dimension() == Builds.COLOSSEUM, "A fighter escaped to the shop"));
		context.waitTicks(200);
		double early = world.getServer().computeOnServer(server -> player.level().getWorldBorder().getSize());
		context.waitTicks(100);
		double later = world.getServer().computeOnServer(server -> player.level().getWorldBorder().getSize());
		System.out.println("[deathmatch test] border went from " + early + " to " + later);
		check(Deathmatch.phase() == Deathmatch.Phase.FIGHT, "The fight did not start");
		check(early < 100.0 && later < early, "The border is not closing in");
		check(world.getServer().computeOnServer(server -> server.overworld().getWorldBorder().getSize()) == homeBorder,
				"The arena changed the border of the normal world");
		double shown = context.computeOnClient(client -> client.level.getWorldBorder().getSize());
		check(Math.abs(shown - later) < 2.0, "The player sees a border of " + shown + " instead of " + later);

		world.getServer().runOnServer(server -> {
			rival.teleportTo(player.level(), 0.5, 65.0, 0.5, Set.of(), 0.0F, 0.0F, true);
			player.teleportTo(player.level(), 0.5, 65.0, 6.5, Set.of(), 180.0F, 0.0F, true);
		});
		context.waitTicks(20);
		context.takeScreenshot("deathmatch_fight");
		world.getServer().runOnServer(server ->
				check(SwordAbilities.activate(SwordTier.MILLION, rival.level(), rival), "The rival could not use the money beam"));
		context.waitTicks(5);
		context.takeScreenshot("deathmatch_winner");
		world.getServer().runOnServer(server -> {
			check(player.isSpectator() && player.isAlive(), "The loser should be watching as a spectator");
			check(Deathmatch.phase() == Deathmatch.Phase.CELEBRATION, "The match did not end with one player left");
			check(Economy.get(rival) >= 100_000, "The winner was not paid");
		});

		context.waitTicks(260);
		world.getServer().runOnServer(server -> {
			check(player.level() == server.overworld(), "The player was not sent home");
			check(player.position().distanceTo(home) < 3.0, "The player was sent home to the wrong place");
			check(player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL, "The player's game mode was not restored");
			check(Deathmatch.phase() == Deathmatch.Phase.OFF, "The deathmatch did not finish");
			server.getPlayerList().remove(rival);
		});
		System.out.println("[deathmatch test] passed");

		// After every fight, ability and visit, both builds must still be exactly as designed.
		world.getServer().runOnServer(server -> {
			for (ResourceKey<Level> dimension : List.of(Builds.HALL, Builds.COLOSSEUM)) {
				ServerLevel level = server.getLevel(dimension);
				int damaged = Builds.damagedBlocks(level);
				System.out.println("[hall test] " + dimension.identifier() + " has " + damaged + " damaged blocks");
				check(damaged == 0, dimension.identifier() + " has " + damaged + " damaged blocks");
				check(level.getEntitiesOfClass(EnderDragon.class, new AABB(new Vec3(-200.0, 0.0, -200.0), new Vec3(200.0, 255.0, 200.0))).isEmpty(), "There is a dragon in " + dimension.identifier());
			}
		});
	}

	private static ServerPlayer addRival(MinecraftServer server) {
		GameProfile profile = new GameProfile(UUID.randomUUID(), "Rival");
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
		ServerPlayer rival = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, rival, cookie);
		return rival;
	}

	private static void useAbility(ClientGameTestContext context, TestSingleplayerContext world, SwordTier tier) {
		hold(context, world, tier);
		world.getServer().runCommand("money set 0 @a");
		world.getServer().runCommand("kill @e[type=minecraft:cow]");
		world.getServer().runCommand("execute at @p run summon minecraft:cow ~ ~ ~4 {NoAI:1b}");
		context.getInput().lookAt(0.0F, 5.0F);
		context.waitTicks(25);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(4);
		context.takeScreenshot("ability_" + tier.id());
		context.waitTicks(70);

		if (tier == SwordTier.MILLION) {
			int cows = world.getServer().computeOnServer(server -> world.getConnection().getServerLevel()
					.getEntitiesOfClass(Cow.class, world.getConnection().getServerPlayer().getBoundingBox().inflate(20.0)).size());
			check(cows == 0, "The money beam did not defeat the cow");
			check(serverBalance(world) > 0, "Defeating a mob paid nothing");
		}
	}

	private static void hold(ClientGameTestContext context, TestSingleplayerContext world, SwordTier tier) {
		world.getServer().runCommand("item replace entity @a weapon.mainhand with milliondollarswords:" + tier.id());
		context.waitTicks(20);
	}

	private static void expectBalance(ClientGameTestContext context, TestSingleplayerContext world, long expected, String when) {
		world.getConnection().waitForServerboundPackets();
		world.getConnection().waitForClientboundPackets();
		context.waitTicks(3);
		long server = serverBalance(world);
		long client = context.computeOnClient(minecraft -> Economy.get(minecraft.player));
		check(server == expected, "Server balance " + when + " was " + server + ", expected " + expected);
		check(client == expected, "The balance shown to the player " + when + " was " + client + ", expected " + expected);
	}

	private static long serverBalance(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> Economy.get(world.getConnection().getServerPlayer()));
	}

	private static int countItems(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> {
			int count = 0;

			for (int slot = 0; slot < 36; slot++) {
				count += world.getConnection().getServerPlayer().getInventory().getItem(slot).getCount();
			}

			return count;
		});
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
