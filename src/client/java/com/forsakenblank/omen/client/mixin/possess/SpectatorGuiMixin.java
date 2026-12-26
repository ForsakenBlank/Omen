package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import net.minecraft.client.gui.components.spectator.SpectatorGui;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The menu for spectators has nothing for someone who is inside of a mob. */
@Mixin(SpectatorGui.class)
abstract class SpectatorGuiMixin {
	@Inject(method = {"onHotbarSelected", "onHotbarActionKeyPressed"}, at = @At("HEAD"), cancellable = true)
	private void omen$noMenu(CallbackInfo callback) {
		if (MobSteering.isInside()) {
			callback.cancel();
		}
	}
}
