package com.forsakenblank.omen.mixin.bot;

import com.forsakenblank.omen.bot.BotService;

import net.minecraft.network.DisconnectionDetails;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bots never joined, so they do not leave either. Without this, a bot that is killed by a command would be saved like a
 * player, and one with the name of the host would close a singleplayer world.
 */
@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
	private void omen$removeBot(DisconnectionDetails details, CallbackInfo callback) {
		if (BotService.kicked(this.player)) {
			callback.cancel();
		}
	}
}
