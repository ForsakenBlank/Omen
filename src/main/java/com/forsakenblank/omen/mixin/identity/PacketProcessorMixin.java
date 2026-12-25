package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.Quiet;
import com.forsakenblank.omen.moderation.FreezeService;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What a player's game asks for, such as moving and breaking blocks, happens because of that player. Most of it is ignored while they are frozen. */
@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
abstract class PacketProcessorMixin {
	@WrapOperation(method = "handle", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V"))
	private void omen$handleQuietly(Packet<?> packet, PacketListener listener, Operation<Void> original) {
		if (!(listener instanceof ServerGamePacketListenerImpl game)) {
			original.call(packet, listener);
			return;
		}

		if (FreezeService.refuses(game.player, packet)) {
			return;
		}

		ServerPlayer before = Quiet.enter(game.player);

		try {
			original.call(packet, listener);
		} finally {
			Quiet.leave(before);
		}
	}
}
