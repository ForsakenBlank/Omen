package com.forsakenblank.omen.mixin.hearts;

import com.forsakenblank.omen.features.hearts.MaxHearts;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps the health of players under the limit of {@link MaxHearts}. */
@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@ModifyVariable(method = "setHealth", at = @At("HEAD"), argsOnly = true)
	private float omen$limitHealth(float health) {
		return (Object) this instanceof ServerPlayer player ? Math.min(health, MaxHearts.limit(player)) : health;
	}

	@Inject(method = "setHealth", at = @At("TAIL"))
	private void omen$trimAbsorption(float health, CallbackInfo callback) {
		if ((Object) this instanceof ServerPlayer player) {
			MaxHearts.trimAbsorption(player);
		}
	}

	/** Comes before Minecraft lowers the health to the new maximum. */
	@Inject(method = "onAttributeUpdated", at = @At("HEAD"))
	private void omen$limitMaxHealth(Holder<Attribute> attribute, CallbackInfo callback) {
		if (attribute.is(Attributes.MAX_HEALTH) && (Object) this instanceof ServerPlayer player) {
			MaxHearts.refresh(player);
		}
	}
}
