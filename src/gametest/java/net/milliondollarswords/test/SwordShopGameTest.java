package net.milliondollarswords.test;

import com.mojang.blaze3d.platform.InputConstants;

import org.spongepowered.asm.mixin.MixinEnvironment;

import net.minecraft.world.entity.animal.cow.Cow;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.milliondollarswords.client.SwordShopScreen;
import net.milliondollarswords.economy.Economy;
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
