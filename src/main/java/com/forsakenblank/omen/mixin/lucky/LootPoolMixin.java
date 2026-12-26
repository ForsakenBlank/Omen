package com.forsakenblank.omen.mixin.lucky;

import com.forsakenblank.omen.features.Features;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.world.level.storage.loot.LootPool;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LootPool.class)
abstract class LootPoolMixin {
	/** The bonus rolls of luck are worked out here, after the conditions of the pool. */
	@ModifyExpressionValue(method = "addRandomItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;floor(F)I"))
	private int omen$extraRoll(int bonus) {
		return bonus + Features.LUCKY.takeExtraRoll();
	}
}
