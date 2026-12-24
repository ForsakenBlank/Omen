package com.forsakenblank.omen.mixin.movement;

import com.forsakenblank.omen.features.waterwalker.WaterWalker;
import com.forsakenblank.omen.movement.FluidSurface;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Falling on water stays harmless for those who can stand on it. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "checkFallDamage", at = @At("HEAD"))
	private void omen$landOnFluid(double y, boolean onGround, BlockState state, BlockPos pos, CallbackInfo callback) {
		if (onGround && (Object) this instanceof Player player && player.fallDistance > 0 && WaterWalker.level(player) > 0 && FluidSurface.under(player) != null) {
			player.resetFallDistance();
		}
	}
}
