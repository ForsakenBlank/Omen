package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.IdentityService;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A cloak makes a player invisible without giving them the effect. So it has no particles, milk does not end it, their own
 * potions stay as they are, and nothing about it is saved with the player.
 */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@Inject(method = "updateInvisibilityStatus", at = @At("TAIL"))
	private void omen$stayInvisible(CallbackInfo callback) {
		ServerPlayer player = (ServerPlayer) (Object) this;

		if (IdentityService.cloak(player) > 0) {
			player.setInvisible(true);
		}
	}
}
