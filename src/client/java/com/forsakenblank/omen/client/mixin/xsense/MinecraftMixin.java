package com.forsakenblank.omen.client.mixin.xsense;

import com.forsakenblank.omen.client.state.XSenseView;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	@ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
	private boolean omen$outline(boolean glowing, Entity entity) {
		return glowing || XSenseView.colour(entity) != null;
	}
}
