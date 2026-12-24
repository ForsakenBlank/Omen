package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.BigDripleafBlock;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Dripleaves do not bend under hidden players. */
@Mixin(BigDripleafBlock.class)
abstract class BigDripleafBlockMixin {
	@ModifyReturnValue(method = "canEntityTilt", at = @At("RETURN"))
	private static boolean omen$stayUp(boolean tilts, BlockPos pos, Entity entity) {
		return tilts && !IdentityService.isHidden(entity);
	}
}
