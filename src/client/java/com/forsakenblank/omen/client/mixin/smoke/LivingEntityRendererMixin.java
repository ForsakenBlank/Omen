package com.forsakenblank.omen.client.mixin.smoke;

import com.forsakenblank.omen.client.state.SmokeView;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	/** Name tags are drawn through fog, so whoever is inside of smoke would see the ones of everyone outside. */
	@ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("RETURN"))
	private boolean omen$hideInFog(boolean shows, LivingEntity entity, double distance) {
		if (!shows) {
			return false;
		}

		SmokeView.Fog smoke = SmokeView.at(Minecraft.getInstance().gameRenderer.getMainCamera());
		return !smoke.isThere() || distance <= (smoke.sight() + 1) * (smoke.sight() + 1);
	}
}
