package com.forsakenblank.omen.client.mixin.nullskin;

import com.forsakenblank.omen.Omen;
import com.forsakenblank.omen.null_army.NullLook;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import com.mojang.authlib.GameProfile;

import net.minecraft.client.resources.SkinManager;
import net.minecraft.core.ClientAsset;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Every skin in the game is looked up here. Null members are black, whatever skin they have for games without Omen. */
@Mixin(SkinManager.class)
abstract class SkinManagerMixin {
	@Unique
	private static final PlayerSkin OMEN$BLACK = new PlayerSkin(new ClientAsset.ResourceTexture(Omen.id("entity/null")), null, null, PlayerModelType.WIDE, true);

	@Inject(method = "get", at = @At("HEAD"), cancellable = true)
	private void omen$blackSkin(GameProfile profile, CallbackInfoReturnable<CompletableFuture<Optional<PlayerSkin>>> callback) {
		if (NullLook.isBlack(profile)) {
			callback.setReturnValue(CompletableFuture.completedFuture(Optional.of(OMEN$BLACK)));
		}
	}
}
