package net.milliondollarswords.test;

import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;

import io.netty.channel.embedded.EmbeddedChannel;

import org.spongepowered.asm.mixin.MixinEnvironment;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.milliondollarswords.client.SwordShopScreen;
import net.milliondollarswords.deathmatch.Deathmatch;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.item.SwordAbilities;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.network.BuySwordPayload;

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
		world.getServer().runCommand("money set 1000010 @a");
		expectBalance(context, world, 1_000_010, "after /money set");

		context.getInput().pressKey(InputConstants.KEY_B);
		context.waitForScreen(SwordShopScreen.class);
		context.waitTicks(5);
		context.takeScreenshot("sword_shop");

		// The first Buy button belongs to the $10 sword.
		context.clickScreenButton("screen.milliondollarswords.buy");
		expectBalance(context, world, 1_000_000, "after buying the $10 sword");

		context.runOnClient(client -> ClientPlayNetworking.send(new BuySwordPayload(SwordTier.MILLION.id(), 1_000_000)));
		expectBalance(context, world, 0, "after buying the $1,000,000 sword");
		context.setScreen(() -> null);
		context.waitTicks(20);
		context.takeScreenshot("million_dollar_purchase");

		// A player with no money must not get a sword, even if their game sends the request anyway.
		int before = countItems(world);
		context.runOnClient(client -> ClientPlayNetworking.send(new BuySwordPayload(SwordTier.MILLION.id(), 1_000_000)));
		expectBalance(context, world, 0, "after a purchase that should be refused");
		check(countItems(world) == before, "The shop handed out a sword without payment");
		context.waitTicks(120); // let the celebration finish
	}

	/** A second, simulated player joins, the two fight, and the real player loses. */
	private static void playDeathmatch(ClientGameTestContext context, TestSingleplayerContext world) {
		ServerPlayer player = world.getServer().computeOnServer(server -> world.getConnection().getServerPlayer());
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("money set 1000000 @a");
		Vec3 home = world.getServer().computeOnServer(server -> player.position());
		double homeBorder = world.getServer().computeOnServer(server -> server.overworld().getWorldBorder().getSize());
		ServerPlayer rival = world.getServer().computeOnServer(SwordShopGameTest::addRival);

		// The clock must move everyone by itself when shopping time runs out.
		world.getServer().runCommand("deathmatch start 1");
		context.waitTicks(600);
		context.takeScreenshot("deathmatch_shopping_timer");
		check(Deathmatch.phase() == Deathmatch.Phase.SHOPPING, "Shopping time ended too early");
		context.waitTicks(640);
		check(Deathmatch.phase() == Deathmatch.Phase.COUNTDOWN, "The clock ran out but nobody was moved");
		world.getServer().runOnServer(server -> check(player.level().dimension() == Deathmatch.ARENA, "The clock did not move the player"));
		world.getServer().runCommand("deathmatch stop");
		context.waitTicks(40);
		world.getServer().runOnServer(server -> check(player.level() == server.overworld() && player.position().distanceTo(home) < 3.0,
				"/deathmatch stop did not send the player home"));
		System.out.println("[deathmatch test] clock works");

		world.getServer().runCommand("deathmatch now");
		context.waitTicks(80);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot("deathmatch_countdown");
		world.getServer().runOnServer(server -> {
			check(player.level().dimension() == Deathmatch.ARENA, "The player was not taken to the arena");
			check(rival.level().dimension() == Deathmatch.ARENA, "The second player was not taken to the arena");
			check(player.gameMode.getGameModeForPlayer() == GameType.ADVENTURE, "Fighters should be in adventure mode");
			player.hurtServer(player.level(), player.level().damageSources().magic(), 5.0F);
			check(player.getHealth() == player.getMaxHealth(), "Players can be hurt before the fight starts");
		});

		context.runOnClient(client -> ClientPlayNetworking.send(new BuySwordPayload(SwordTier.MILLION.id(), 1_000_000)));
		expectBalance(context, world, 1_000_000, "after trying to shop in the arena");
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
