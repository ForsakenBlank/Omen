package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class MobMixin {
	/** Piglins would barter with it, foxes eat it and villagers plant it. */
	@WrapOperation(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;wantsToPickUp(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;)Z"))
	private boolean omen$leaveIt(Mob mob, ServerLevel level, ItemStack stack, Operation<Boolean> original) {
		return !ItemRules.isOmenItem(stack) && original.call(mob, level, stack);
	}
}
