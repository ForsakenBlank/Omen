package com.forsakenblank.omen.mixin.cloak;

import com.forsakenblank.omen.identity.Quiet;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.SculkShriekerBlockEntity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shriekers do not notice who sensors do not notice. */
@Mixin(SculkShriekerBlockEntity.class)
abstract class SculkShriekerBlockEntityMixin {
	@ModifyReturnValue(method = "tryGetPlayer", at = @At("RETURN"))
	private static @Nullable ServerPlayer omen$ignoreSilent(@Nullable ServerPlayer player) {
		return player != null && Quiet.hidesVibration(player) ? null : player;
	}
}
