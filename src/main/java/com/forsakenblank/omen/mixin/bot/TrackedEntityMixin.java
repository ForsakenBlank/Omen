package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nobody looks at the game of a bot, so nothing is sent to it. With many bots next to each other that would be a lot. */
@Mixin(targets = "net.minecraft.server.level.ChunkMap$TrackedEntity")
abstract class TrackedEntityMixin {
	@Inject(method = "updatePlayer", at = @At("HEAD"), cancellable = true)
	private void omen$sendNothing(ServerPlayer viewer, CallbackInfo callback) {
		if (BotService.isBot(viewer)) {
			callback.cancel();
		}
	}
}
