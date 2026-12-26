package com.forsakenblank.omen.mixin.lives;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** At the start, while a cloak or disguise of whoever did it is still on. */
	@Inject(method = "die", at = @At("HEAD"))
	private void omen$loseLife(DamageSource source, CallbackInfo callback) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		OmenServer omen = OmenServer.get();

		if (omen != null && !BotService.isBot(player)) {
			omen.lives.dying(player, source);
			omen.army.dying(player);
		}
	}
}
