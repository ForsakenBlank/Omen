package com.forsakenblank.omen.mixin.event;

import com.forsakenblank.omen.event.arena.ArenaRules;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({BlockAttachedEntity.class, ItemFrame.class, ArmorStand.class})
abstract class DecorationMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void omen$protectArenas(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> callback) {
		if (ArenaRules.refusesDamage((Entity) (Object) this, source)) {
			callback.setReturnValue(false);
		}
	}
}
