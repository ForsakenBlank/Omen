package com.forsakenblank.omen.client.mixin.possess;

import com.forsakenblank.omen.client.movement.MobSteering;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.gui.Gui;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Spectators have no crosshair, but whoever is inside of a mob has to aim. */
@Mixin(Gui.class)
abstract class GuiMixin {
	@ModifyReturnValue(method = "canRenderCrosshairForSpectator", at = @At("RETURN"))
	private boolean omen$aim(boolean shown) {
		return shown || MobSteering.isInside();
	}
}
