package com.forsakenblank.omen.mixin.ironstomach;

import com.forsakenblank.omen.features.Features;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.entity.player.Player;

import com.llamalad7.mixinextras.sugar.Local;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CakeBlock.class)
abstract class CakeBlockMixin {
	@WrapOperation(method = "eat", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;eat(IF)V"))
	private static void omen$ironStomach(FoodData food, int nutrition, float saturation, Operation<Void> original, @Local(argsOnly = true) Player player) {
		if (player instanceof ServerPlayer eater) {
			Features.IRON_STOMACH.cake(eater, () -> original.call(food, nutrition, saturation));
		} else {
			original.call(food, nutrition, saturation);
		}
	}
}
