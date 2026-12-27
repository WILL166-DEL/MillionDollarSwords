package net.milliondollarswords.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;

import net.milliondollarswords.economy.EarningEvents;

/** Pays the player the first time a visible advancement is completed. Hidden recipe unlocks have no display and pay nothing. */
@Mixin(PlayerAdvancements.class)
public abstract class PlayerAdvancementsMixin {
	@Shadow
	private ServerPlayer player;

	@Shadow
	public abstract AdvancementProgress getOrStartProgress(AdvancementHolder advancement);

	@WrapMethod(method = "award")
	private boolean milliondollarswords$payForAdvancement(AdvancementHolder holder, String criterion, Operation<Boolean> original) {
		boolean wasDone = this.getOrStartProgress(holder).isDone();
		boolean result = original.call(holder, criterion);

		if (!wasDone && this.getOrStartProgress(holder).isDone()) {
			holder.value().display().ifPresent(display -> EarningEvents.onAdvancement(this.player, display.type()));
		}

		return result;
	}
}
