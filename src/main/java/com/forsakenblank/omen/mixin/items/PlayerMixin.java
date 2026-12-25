package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.items.ItemRules;

import java.util.function.Predicate;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** An Omen item that is made of an arrow is not shot. */
	@ModifyExpressionValue(method = "getProjectile", at = {
		@At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getSupportedHeldProjectiles()Ljava/util/function/Predicate;"),
		@At(value = "INVOKE", target = "Lnet/minecraft/world/item/ProjectileWeaponItem;getAllSupportedProjectiles()Ljava/util/function/Predicate;")})
	private Predicate<ItemStack> omen$noOmenItems(Predicate<ItemStack> supported) {
		return supported.and(stack -> !ItemRules.isOmenItem(stack));
	}
}
