package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.bubble.BubbleRules;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownSplashPotion.class)
abstract class ThrownSplashPotionMixin {
	/** A potion that breaks next to a bubble does not reach those inside. The ones of null members only reach their own side. */
	@ModifyExpressionValue(method = "onHitAsPotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
	private List<LivingEntity> omen$shelter(List<LivingEntity> victims, @Local(argsOnly = true) ItemStack potion) {
		ThrownSplashPotion thrown = (ThrownSplashPotion) (Object) this;
		OmenServer omen = OmenServer.ifOnThread();
		return BubbleRules.shelter(thrown, potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY), omen == null ? victims : omen.army.reached(thrown.getOwner(), victims));
	}
}
