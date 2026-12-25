package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.GracePeriod;
import com.forsakenblank.omen.rules.ItemLimits;
import com.forsakenblank.omen.rules.Mechanics;
import com.forsakenblank.omen.rules.RuleSettings;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	/** A totem that does nothing is like any other item in the hand, so it is not used up either. */
	@ModifyExpressionValue(method = "checkTotemDeathProtection", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
	private @Nullable Object omen$switchOffTotems(@Nullable Object protection) {
		return protection != null && Mechanics.isOff(RuleSettings.TOTEMS) ? null : protection;
	}

	/** Also for whoever was blocking already when shields were switched off. */
	@ModifyReturnValue(method = "getItemBlockingWith", at = @At("RETURN"))
	private @Nullable ItemStack omen$switchOffShields(@Nullable ItemStack shield) {
		return shield != null && Mechanics.isOff(RuleSettings.SHIELDS) ? null : shield;
	}

	@Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
	private void omen$gracePeriod(MobEffectInstance effect, @Nullable Entity source, CallbackInfoReturnable<Boolean> callback) {
		if (GracePeriod.stopsEffect((LivingEntity) (Object) this, effect, source)) {
			callback.setReturnValue(false);
		}
	}

	/** Dispensers put armour right on a player. */
	@ModifyReturnValue(method = "canEquipWithDispenser", at = @At("RETURN"))
	private boolean omen$limitDispensers(boolean allowed, @Local(argsOnly = true) ItemStack stack) {
		return allowed && (!((Object) this instanceof ServerPlayer player) || ItemLimits.room(player, stack.copyWithCount(1)) > 0);
	}
}
