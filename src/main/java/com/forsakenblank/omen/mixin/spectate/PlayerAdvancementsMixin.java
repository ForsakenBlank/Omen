package com.forsakenblank.omen.mixin.spectate;

import com.forsakenblank.omen.features.spectate.SpectateService;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.server.level.ServerPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerAdvancements.class)
abstract class PlayerAdvancementsMixin {
	@Shadow
	private ServerPlayer player;

	/** Following someone into the Nether is not going there. */
	@Inject(method = "award", at = @At("HEAD"), cancellable = true)
	private void omen$notByWatching(AdvancementHolder advancement, String criterion, CallbackInfoReturnable<Boolean> callback) {
		if (SpectateService.isWatching(this.player)) {
			callback.setReturnValue(false);
		}
	}
}
