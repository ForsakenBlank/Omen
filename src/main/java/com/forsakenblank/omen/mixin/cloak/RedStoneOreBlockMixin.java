package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Redstone ore does not light up under hidden players. */
@Mixin(RedStoneOreBlock.class)
abstract class RedStoneOreBlockMixin {
	@Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
	private void omen$stayDark(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo callback) {
		if (IdentityService.isHidden(entity)) {
			callback.cancel();
		}
	}
}
