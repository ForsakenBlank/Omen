package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.tracking.ItemTracker;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
abstract class LevelMixin {
	/** Every change to what is in a block comes here, also from hoppers. */
	@Inject(method = "blockEntityChanged", at = @At("HEAD"))
	private void omen$tellTrackers(BlockPos pos, CallbackInfo callback) {
		if ((Object) this instanceof ServerLevel level) {
			ItemTracker.blockChanged(level, pos);
		}
	}
}
