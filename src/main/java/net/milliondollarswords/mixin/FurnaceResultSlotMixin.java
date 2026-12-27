package net.milliondollarswords.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.item.ItemStack;

import net.milliondollarswords.economy.EarningEvents;

/** Pays the player when they take smelted items out of a furnace, smoker or blast furnace. */
@Mixin(FurnaceResultSlot.class)
public abstract class FurnaceResultSlotMixin {
	@Shadow
	@Final
	private Player player;

	@Shadow
	private int removeCount;

	@Inject(method = "checkTakeAchievements(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
	private void milliondollarswords$payForSmelting(ItemStack carried, CallbackInfo ci) {
		if (this.player instanceof ServerPlayer serverPlayer) {
			EarningEvents.onSmelted(serverPlayer, carried, this.removeCount);
		}
	}
}
