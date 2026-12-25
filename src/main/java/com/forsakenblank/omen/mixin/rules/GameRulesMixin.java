package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.rules.WorldClock;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRules.class)
abstract class GameRulesMixin {
	/** The real value stays as it is, and counts again when Omen does not decide it anymore. */
	@ModifyReturnValue(method = "get", at = @At("RETURN"))
	private Object omen$decide(Object value, @Local(argsOnly = true) GameRule<?> rule) {
		Object decided = WorldClock.rule((GameRules) (Object) this, rule);
		return decided == null ? value : decided;
	}
}
