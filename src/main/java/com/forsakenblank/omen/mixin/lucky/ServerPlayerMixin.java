package com.forsakenblank.omen.mixin.lucky;

import com.forsakenblank.omen.features.Features;
import com.forsakenblank.omen.features.lucky.LuckyTable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** The offer that was looked at last is the one that the player takes. */
	@Inject(method = "onEnchantmentPerformed", at = @At("HEAD"))
	private void omen$luckyUse(ItemStack item, int levels, CallbackInfo callback) {
		ServerPlayer player = (ServerPlayer) (Object) this;

		if (player.containerMenu instanceof LuckyTable table && table.omen$isImproved()) {
			Features.LUCKY.enchanted(player);
		}
	}
}
