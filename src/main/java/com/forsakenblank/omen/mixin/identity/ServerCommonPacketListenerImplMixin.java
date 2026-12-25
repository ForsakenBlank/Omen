package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.bot.BotService;
import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.moderation.CheatFlags;

import java.util.List;

import io.netty.channel.ChannelFutureListener;

import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everything that is sent to a player comes through here. */
@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ServerCommonPacketListenerImplMixin {
	@Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", at = @At("HEAD"), cancellable = true)
	private void omen$filter(Packet<?> packet, @Nullable ChannelFutureListener listener, CallbackInfo callback) {
		IdentityService identity = (Object) this instanceof ServerGamePacketListenerImpl ? IdentityService.get() : null;

		if (identity == null) {
			return;
		}

		ServerGamePacketListenerImpl game = (ServerGamePacketListenerImpl) (Object) this;

		// Nobody plays a bot, so what is sent to one would only pile up.
		if (BotService.isBot(game.player)) {
			callback.cancel();
			return;
		}

		CheatFlags.watch(game.player, packet);
		List<Packet<?>> changed = identity.filter(game.player, packet);

		if (changed != null) {
			callback.cancel();
			identity.sendFiltered(game.player, changed);
		}
	}
}
