package net.milliondollarswords.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.milliondollarswords.economy.Economy;
import net.milliondollarswords.economy.Money;
import net.milliondollarswords.item.ModItems;
import net.milliondollarswords.item.MoneySwordItem;
import net.milliondollarswords.item.SwordTier;
import net.milliondollarswords.network.BuySwordPayload;
import net.milliondollarswords.network.OpenShopPayload;
import net.milliondollarswords.network.ShopActionPayload;

/** Two columns of sword cards. Buttons only send a request; the server does the buying. */
public class SwordShopScreen extends Screen {
	private static final int GAP = 4;
	private static final int HEADER = 22;
	private static final int FOOTER = 24;

	private final List<Card> cards = new ArrayList<>();
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;

	public SwordShopScreen(List<OpenShopPayload.Entry> entries) {
		super(Component.translatable("screen.milliondollarswords.title"));

		for (OpenShopPayload.Entry entry : entries) {
			SwordTier tier = SwordTier.byId(entry.swordId());

			if (tier != null) {
				this.cards.add(new Card(tier, entry.price(), ModItems.stack(tier)));
			}
		}
	}

	@Override
	protected void init() {
		this.panelWidth = Math.min(this.width - 8, 420);
		this.panelHeight = Math.min(this.height - 8, 244);
		this.left = (this.width - this.panelWidth) / 2;
		this.top = (this.height - this.panelHeight) / 2;

		int rows = Math.max(1, (this.cards.size() + 1) / 2);
		int cardWidth = (this.panelWidth - GAP * 3) / 2;
		int cardHeight = (this.panelHeight - HEADER - FOOTER - GAP * (rows - 1)) / rows;

		for (int i = 0; i < this.cards.size(); i++) {
			Card card = this.cards.get(i);
			card.x = this.left + GAP + i % 2 * (cardWidth + GAP);
			card.y = this.top + HEADER + i / 2 * (cardHeight + GAP);
			card.width = cardWidth;
			card.height = cardHeight;
			card.button = this.addRenderableWidget(Button.builder(Component.translatable("screen.milliondollarswords.buy"),
							button -> ClientPlayNetworking.send(new BuySwordPayload(card.tier.id(), card.price)))
					.bounds(card.x + cardWidth - 44, card.y + cardHeight - 19, 40, 16)
					.build());
		}

		int footerY = this.top + this.panelHeight - 20;
		this.addRenderableWidget(Button.builder(Component.translatable("screen.milliondollarswords.sell_all"),
						button -> ClientPlayNetworking.send(new ShopActionPayload(ShopActionPayload.SELL_ALL)))
				.bounds(this.left + GAP, footerY, 110, 16)
				.build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> this.onClose())
				.bounds(this.left + this.panelWidth - GAP - 70, footerY, 70, 16)
				.build());
		this.updateButtons();
	}

	@Override
	public void tick() {
		super.tick();
		this.updateButtons();
	}

	private long balance() {
		return this.minecraft.player == null ? 0 : Economy.get(this.minecraft.player);
	}

	private void updateButtons() {
		long balance = this.balance();

		for (Card card : this.cards) {
			if (card.button != null) {
				card.button.active = balance >= card.price;
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		long balance = this.balance();

		graphics.fill(this.left, this.top, this.left + this.panelWidth, this.top + this.panelHeight, 0xF0101014);
		graphics.outline(this.left, this.top, this.panelWidth, this.panelHeight, 0xFFFFC61A);
		graphics.text(this.font, this.title, this.left + 8, this.top + 7, 0xFFFFC61A, true);

		String money = Money.format(balance);
		graphics.text(this.font, money, this.left + this.panelWidth - 8 - this.font.width(money), this.top + 7, 0xFF6BFF8E, true);

		for (Card card : this.cards) {
			this.extractCard(graphics, card, balance);
		}

		// Buttons draw on top of the cards.
		super.extractRenderState(graphics);

		for (Card card : this.cards) {
			if (card.contains(graphics.mouseX(), graphics.mouseY()) && !card.button.isHovered()) {
				graphics.setTooltipForNextFrame(this.font, card.tooltip(), Optional.empty(), graphics.mouseX(), graphics.mouseY());
			}
		}
	}

	private void extractCard(GuiGraphicsExtractor graphics, Card card, long balance) {
		boolean affordable = balance >= card.price;
		int accent = 0xFF000000 | card.tier.color();
		graphics.fill(card.x, card.y, card.x + card.width, card.y + card.height, affordable ? 0xFF24242C : 0xFF19191E);
		graphics.fill(card.x, card.y, card.x + 2, card.y + card.height, accent);
		graphics.item(card.stack, card.x + 7, card.y + (card.height - 16) / 2);

		int textX = card.x + 29;
		int textWidth = card.width - 33;
		graphics.text(this.font, MoneySwordItem.displayName(card.tier), textX, card.y + 5, 0xFFFFFFFF, true);

		String lore = Component.translatable(card.tier.loreKey()).getString();

		// Short windows leave no room for a lore line; it is still in the hover tooltip.
		if (card.height >= 38) {
			graphics.text(this.font, this.shorten(lore, textWidth), textX, card.y + 16, 0xFFA0A0A8, false);
		}

		graphics.text(this.font, Money.format(card.price), textX, card.y + card.height - 13, affordable ? 0xFF6BFF8E : 0xFFFF6B6B, true);
	}

	private String shorten(String text, int maxWidth) {
		if (this.font.width(text) <= maxWidth) {
			return text;
		}

		int end = text.length();

		while (end > 0 && this.font.width(text.substring(0, end) + "...") > maxWidth) {
			end--;
		}

		return text.substring(0, end).stripTrailing() + "...";
	}

	/** Keeps the world running behind the shop, like an inventory. */
	public boolean isPauseScreen() {
		return false;
	}

	private static final class Card {
		private final SwordTier tier;
		private final long price;
		private final ItemStack stack;
		private int x;
		private int y;
		private int width;
		private int height;
		private Button button;

		private Card(SwordTier tier, long price, ItemStack stack) {
			this.tier = tier;
			this.price = price;
			this.stack = stack;
		}

		private boolean contains(double mouseX, double mouseY) {
			return mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
		}

		private List<Component> tooltip() {
			return List.of(
					MoneySwordItem.displayName(this.tier),
					Component.translatable(this.tier.loreKey()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC),
					Component.translatable(this.tier.abilityKey()).withStyle(style -> style.withColor(this.tier.color())),
					Component.literal(Money.format(this.price)).withStyle(ChatFormatting.GREEN)
			);
		}
	}
}
