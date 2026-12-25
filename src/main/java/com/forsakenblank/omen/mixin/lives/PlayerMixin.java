package com.forsakenblank.omen.mixin.lives;

import com.forsakenblank.omen.lives.LivesService;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** Ghosts pick nothing up. */
	@Inject(method = "touch", at = @At("HEAD"), cancellable = true)
	private void omen$ghostsTouchNothing(Entity entity, CallbackInfo callback) {
		if (LivesService.isGhost((Entity) (Object) this)) {
			callback.cancel();
		}
	}
}
