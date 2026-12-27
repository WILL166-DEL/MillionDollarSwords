package net.milliondollarswords.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Util;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;

/** The cash counter, with a short "+$15" pop whenever the balance changes. */
public class MoneyHud implements HudElement {
	private static final long POP_MILLIS = 1_600;

	private LocalPlayer lastPlayer;
	private long settledAt;
	private long lastBalance;
	private long change;
	private long changedAt = -POP_MILLIS;

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		ModConfig.HudSettings hud = ModConfig.get().hud;

		if (player == null || !hud.enabled) {
			return;
		}

		long now = Util.getMillis();
		long balance = Economy.get(player);

		if (player != this.lastPlayer) {
			// New world, respawn or dimension change: give the balance a moment to arrive without a pop.
			this.lastPlayer = player;
			this.settledAt = now + 1_500;
			this.change = 0;
		}

		if (now < this.settledAt) {
			this.lastBalance = balance;
		} else if (balance != this.lastBalance) {
			// Quick successive earnings add up into one pop.
			boolean stillShowing = now - this.changedAt < POP_MILLIS;
			this.change = (stillShowing ? this.change : 0) + balance - this.lastBalance;
			this.changedAt = now;
			this.lastBalance = balance;
		}

		String text = Money.format(balance);
		int width = minecraft.font.width(text);
		graphics.fill(hud.x, hud.y, hud.x + width + 10, hud.y + 15, 0xA0000000);
		graphics.fill(hud.x, hud.y, hud.x + 2, hud.y + 15, 0xFF55FF7F);
		graphics.text(minecraft.font, text, hud.x + 6, hud.y + 4, 0xFF6BFF8E, true);

		long age = now - this.changedAt;

		if (this.change != 0 && age < POP_MILLIS) {
			String pop = (this.change > 0 ? "+" : "-") + Money.format(Math.abs(this.change));
			int alpha = age < POP_MILLIS / 2 ? 255 : (int) (255 * 2 * (POP_MILLIS - age) / POP_MILLIS);
			int color = this.change > 0 ? 0xFFD21F : 0xFF5555;

			// Text with almost no alpha is drawn fully opaque by the game, so stop slightly early.
			if (alpha > 12) {
				graphics.text(minecraft.font, pop, hud.x + width + 15, hud.y + 4, alpha << 24 | color, true);
			}
		}
	}
}
