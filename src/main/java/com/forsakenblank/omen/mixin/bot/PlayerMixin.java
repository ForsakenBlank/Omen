package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Bots pick nothing up, because everything they have is gone when they are. */
@Mixin(Player.class)
abstract class PlayerMixin {
	@Inject(method = "touch", at = @At("HEAD"), cancellable = true)
	private void omen$pickNothingUp(Entity entity, CallbackInfo callback) {
		if (BotService.isBot((Player) (Object) this)) {
			callback.cancel();
		}
	}
}
