package net.milliondollarswords.item;

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.economy.Money;

/** One class for every shop sword. What each sword does lives in {@link SwordAbilities}. */
public class MoneySwordItem extends Item {
	private final SwordTier tier;

	public MoneySwordItem(SwordTier tier, Properties properties) {
		super(properties);
		this.tier = tier;
	}

	public SwordTier tier() {
		return this.tier;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResult.PASS;
		}

		if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
			if (!SwordAbilities.activate(this.tier, serverLevel, serverPlayer)) {
				return InteractionResult.FAIL;
			}

			int ticks = (int) Math.round(ModConfig.sword(this.tier).cooldownSeconds * 20.0);

			if (ticks > 0) {
				// Shows the white cooldown sweep on the hotbar and blocks the next right-click until it ends.
				serverPlayer.getCooldowns().addCooldown(player.getItemInHand(hand), ticks);
			}
		}

		return InteractionResult.SUCCESS;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);

		if (attacker instanceof ServerPlayer player) {
			SwordAbilities.onHit(this.tier, player.level(), player, target);
		}
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot) {
		boolean immune = this.tier == SwordTier.GODSLAYER || this.tier == SwordTier.MILLION;

		if (immune && slot == EquipmentSlot.MAINHAND && entity instanceof LivingEntity holder) {
			if (holder.hasEffect(MobEffects.WITHER)) {
				holder.removeEffect(MobEffects.WITHER);
			}

			if (holder.hasEffect(MobEffects.SLOWNESS)) {
				holder.removeEffect(MobEffects.SLOWNESS);
			}
		}
	}

	@Override
	public Component getName(ItemStack stack) {
		return displayName(this.tier);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable(this.tier.loreKey()).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
		lines.accept(Component.translatable(this.tier.abilityKey()).withStyle(style -> style.withColor(this.tier.color())));
		lines.accept(Component.translatable("tooltip.milliondollarswords.value", Money.format(ModConfig.sword(this.tier).price))
				.withStyle(ChatFormatting.GREEN));
	}

	/** The coloured name. The $1,000,000 Sword gets a moving gold-to-green shimmer. */
	public static Component displayName(SwordTier tier) {
		MutableComponent name = Component.translatable(tier.nameKey());

		if (tier != SwordTier.MILLION) {
			return name.withStyle(style -> style.withColor(tier.color()));
		}

		String text = name.getString();

		if (text.equals(tier.nameKey())) {
			// A server without the language file: let the client translate it instead.
			return name.withStyle(style -> style.withColor(tier.color()).withBold(true));
		}

		MutableComponent shimmer = Component.empty();
		double time = Util.getMillis() / 220.0;

		for (int i = 0; i < text.length(); i++) {
			double wave = (Math.sin(time - i * 0.45) + 1.0) / 2.0;
			int color = blend(0xFFC61A, 0x6BFF8E, wave);
			shimmer.append(Component.literal(text.substring(i, i + 1)).withStyle(style -> style.withColor(color).withBold(true)));
		}

		return shimmer;
	}

	private static int blend(int from, int to, double amount) {
		int red = (int) ((from >> 16 & 255) + ((to >> 16 & 255) - (from >> 16 & 255)) * amount);
		int green = (int) ((from >> 8 & 255) + ((to >> 8 & 255) - (from >> 8 & 255)) * amount);
		int blue = (int) ((from & 255) + ((to & 255) - (from & 255)) * amount);
		return red << 16 | green << 8 | blue;
	}
}
