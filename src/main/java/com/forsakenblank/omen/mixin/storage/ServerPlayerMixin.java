package com.forsakenblank.omen.mixin.storage;

import com.forsakenblank.omen.storage.StorageService;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** Before anything is dropped. Later on, what is on the cursor would go to a player who is already dead, and be lost. */
	@Inject(method = "die", at = @At("HEAD"))
	private void omen$closeBeforeDropping(DamageSource source, CallbackInfo callback) {
		StorageService.close((ServerPlayer) (Object) this);
	}
}
