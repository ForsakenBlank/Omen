package com.forsakenblank.omen.mixin.area;

import com.forsakenblank.omen.features.bubble.BubbleRules;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.vehicle.VehicleEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Things that can be hit, but do not go through what is asked for everyone who lives. */
@Mixin({BlockAttachedEntity.class, ItemFrame.class, ArmorStand.class, EndCrystal.class, VehicleEntity.class})
abstract class ThingsMixin {
	@Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
	private void omen$shelter(ServerLevel level, DamageSource source, float damage, CallbackInfoReturnable<Boolean> callback) {
		if (BubbleRules.stops((Entity) (Object) this, source, damage)) {
			callback.setReturnValue(false);
		}
	}
}
