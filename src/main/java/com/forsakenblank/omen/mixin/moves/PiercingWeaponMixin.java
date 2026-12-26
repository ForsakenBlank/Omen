package com.forsakenblank.omen.mixin.moves;

import com.forsakenblank.omen.moves.Moves;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.PiercingWeapon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PiercingWeapon.class)
abstract class PiercingWeaponMixin {
	/** The attack of a spear does not go through the event for hits. */
	@Inject(method = "attack", at = @At("HEAD"))
	private void omen$record(LivingEntity attacker, EquipmentSlot slot, CallbackInfo info) {
		Moves.stabs(attacker);
	}
}
