package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.Mechanics;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.alchemy.PotionContents;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PotionContents.class)
abstract class PotionContentsMixin {
	/** For whoever was drinking already when the potion was switched off. */
	@Inject(method = "applyToLivingEntity", at = @At("HEAD"), cancellable = true)
	private void omen$switchOffPotion(LivingEntity entity, float duration, CallbackInfo callback) {
		if (Mechanics.isOff((PotionContents) (Object) this)) {
			callback.cancel();
		}
	}
}
