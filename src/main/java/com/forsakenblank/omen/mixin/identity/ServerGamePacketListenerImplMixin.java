package com.forsakenblank.omen.mixin.identity;

import com.forsakenblank.omen.identity.IdentityService;
import com.forsakenblank.omen.identity.Quiet;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin {
	@Shadow
	public ServerPlayer player;

	@Shadow
	public abstract void sendDisguisedChatMessage(Component message, ChatType.Bound chatType);

	/**
	 * A signed message has the ID of who wrote it. When this player should not know that, they get it without. This has to
	 * happen before the message is counted, because games disconnect when one is missing.
	 */
	@Inject(method = "sendPlayerChatMessage", at = @At("HEAD"), cancellable = true)
	private void omen$hideSender(PlayerChatMessage message, ChatType.Bound chatType, CallbackInfo callback) {
		IdentityService identity = IdentityService.get();

		if (identity != null && identity.mustHideSender(this.player, message.sender())) {
			Component filtered = message.filterMask().applyWithFormatting(message.signedContent());
			callback.cancel();
			this.sendDisguisedChatMessage(message.filterMask().isEmpty() || filtered == null ? message.decoratedContent() : filtered, chatType);
		}
	}

	/** Nobody can touch someone they do not know about, whatever their game says. */
	@ModifyExpressionValue(method = "handleInteract", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/game/ServerboundInteractPacket;getTarget(Lnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/world/entity/Entity;"))
	private @Nullable Entity omen$reachableTarget(@Nullable Entity target) {
		IdentityService identity = IdentityService.get();

		if (identity == null || !(target instanceof ServerPlayer other)) {
			return target;
		}

		if (!identity.mayKnow(this.player, other)) {
			return null;
		}

		identity.touched(this.player, other);
		return target;
	}

	/** Whoever reads a book sees who signed it. That is the name that others know them by. */
	@ModifyExpressionValue(method = "signBook", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getPlainTextName()Ljava/lang/String;"))
	private String omen$shownAuthor(String name) {
		IdentityService identity = IdentityService.get();
		return identity == null ? name : identity.shownProfile(this.player).name();
	}

	@WrapOperation(method = "tickPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;doTick()V"))
	private void omen$tickQuietly(ServerPlayer player, Operation<Void> original) {
		ServerPlayer before = Quiet.enter(player);

		try {
			original.call(player);
		} finally {
			Quiet.leave(before);
		}
	}
}
