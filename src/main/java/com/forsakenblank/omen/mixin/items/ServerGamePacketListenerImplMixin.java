package com.forsakenblank.omen.mixin.items;

import com.forsakenblank.omen.core.OmenServer;

import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	/** A left click in the air only tells the server that the arm swings. */
	@Inject(method = "handleAnimate", at = @At("TAIL"))
	private void omen$leftClickAir(ServerboundSwingPacket packet, CallbackInfo callback) {
		OmenServer omen = OmenServer.ifOnThread();

		if (omen != null && packet.getHand() == InteractionHand.MAIN_HAND) {
			omen.items.swung(this.player);
		}
	}
}
