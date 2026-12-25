package com.forsakenblank.omen.client.mixin.scale;

import com.forsakenblank.omen.client.ui.UiScale;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/** The window got another size while the Omen screen is open, which can have a scale of its own. */
	@ModifyArg(method = "resizeDisplay", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;setGuiScale(I)V"))
	private int omen$scale(int scale) {
		return UiScale.scale(scale);
	}
}
