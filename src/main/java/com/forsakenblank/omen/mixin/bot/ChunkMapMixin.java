package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Every player keeps the world around them loaded, up to the view distance. A whole army of bots must not do that. */
@Mixin(ChunkMap.class)
abstract class ChunkMapMixin {
	@ModifyReturnValue(method = "skipPlayer", at = @At("RETURN"))
	private boolean omen$loadNothing(boolean skipped, @Local(argsOnly = true) ServerPlayer player) {
		return skipped || BotService.loadsNothing(player);
	}
}
