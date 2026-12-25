package com.forsakenblank.omen.client.mixin.keys;

import com.forsakenblank.omen.client.KeyBinds;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
	/** Every key and mouse button that is pressed during the game comes through here, again and again while it is held. */
	@Inject(method = "click", at = @At("HEAD"), cancellable = true)
	private static void omen$pressed(InputConstants.Key key, CallbackInfo info) {
		if (KeyBinds.pressed(key)) {
			// Minecraft was already told that it is held.
			KeyMapping.set(key, false);
			info.cancel();
		}
	}
}
