package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.phys.HitResult;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ThrownSplashPotion.class, ThrownLingeringPotion.class})
abstract class ThrownPotionMixin {
	/** Dispensers and witches throw potions too. */
	@Inject(method = "onHitAsPotion", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffPotion(ServerLevel level, ItemStack stack, HitResult hit, CallbackInfo callback) {
		if (Mechanics.isOff(stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY))) {
			callback.cancel();
		}
	}
}
