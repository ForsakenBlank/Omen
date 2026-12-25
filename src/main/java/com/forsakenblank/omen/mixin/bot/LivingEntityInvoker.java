package com.forsakenblank.omen.mixin.bot;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityInvoker {
	/** Uses up a totem in one of the hands. Gives true when that saved them. */
	@Invoker("checkTotemDeathProtection")
	boolean omen$useTotem(DamageSource source);
}
