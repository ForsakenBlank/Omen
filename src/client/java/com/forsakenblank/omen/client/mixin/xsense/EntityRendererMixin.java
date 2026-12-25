package com.forsakenblank.omen.client.mixin.xsense;

import com.forsakenblank.omen.client.state.XSenseView;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"))
	private int omen$outlineColour(int team, @Local(argsOnly = true) Entity entity) {
		Integer colour = XSenseView.colour(entity);
		return colour == null ? team : colour;
	}
}
