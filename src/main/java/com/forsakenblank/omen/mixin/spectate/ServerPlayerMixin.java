package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.features.spectate.SpectateService;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.food.FoodData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While someone watches another player, everything about themselves stands still. */
@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	/** Sneaking puts them back as they were, and that is not up to Minecraft. */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;wantsToStopRiding()Z"))
	private boolean omen$keepCamera(boolean stops) {
		return stops && !SpectateService.isWatching((ServerPlayer) (Object) this);
	}

	@WrapWithCondition(method = "doTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/food/FoodData;tick(Lnet/minecraft/server/level/ServerPlayer;)V"))
	private boolean omen$keepFood(FoodData food, ServerPlayer player) {
		return !SpectateService.isWatching(player);
	}

	@Inject(method = "tickRegeneration", at = @At("HEAD"), cancellable = true)
	private void omen$keepHealth(CallbackInfo callback) {
		this.omen$cancelWhileWatching(callback);
	}

	/** Parrots would sing where the other player is. */
	@Inject(method = "handleShoulderEntities", at = @At("HEAD"), cancellable = true)
	private void omen$quietParrots(CallbackInfo callback) {
		this.omen$cancelWhileWatching(callback);
	}

	@Inject(method = "removeEntitiesOnShoulder", at = @At("HEAD"), cancellable = true)
	private void omen$keepParrots(CallbackInfo callback) {
		this.omen$cancelWhileWatching(callback);
	}

	/** A click of a spectator. */
	@Inject(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;setCamera(Lnet/minecraft/world/entity/Entity;)V"), cancellable = true)
	private void omen$clickToWatch(Entity entity, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null && omen.spectate.clicked((ServerPlayer) (Object) this, entity)) {
			callback.cancel();
		}
	}

	private void omen$cancelWhileWatching(CallbackInfo callback) {
		if (SpectateService.isWatching((ServerPlayer) (Object) this)) {
			callback.cancel();
		}
	}
}
