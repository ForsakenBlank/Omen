package com.forsakenblank.omen.client.mixin.smoke;

import com.forsakenblank.omen.client.state.SmokeView;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;

import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thick fog for whoever is inside of smoke. */
@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	/** Right after the normal fog was worked out. */
	@Inject(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(FFF)F"))
	private void omen$thicken(CallbackInfoReturnable<Vector4f> callback, @Local(argsOnly = true) Camera camera, @Local FogData fog) {
		SmokeView.Fog smoke = SmokeView.at(camera);

		if (smoke.isThere()) {
			fog.environmentalStart = smoke.shorten(Math.max(0, fog.environmentalStart), 0);
			fog.environmentalEnd = smoke.shorten(fog.environmentalEnd, smoke.sight());
			fog.skyEnd = smoke.shorten(fog.skyEnd, smoke.sight());
			fog.cloudEnd = smoke.shorten(fog.cloudEnd, smoke.sight());
		}
	}

	@ModifyReturnValue(method = "computeFogColor", at = @At("RETURN"))
	private Vector4f omen$tint(Vector4f colour, @Local(argsOnly = true) Camera camera) {
		SmokeView.Fog smoke = SmokeView.at(camera);
		return smoke.isThere() ? new Vector4f(smoke.tint(colour.x, 16), smoke.tint(colour.y, 8), smoke.tint(colour.z, 0), colour.w) : colour;
	}
}
