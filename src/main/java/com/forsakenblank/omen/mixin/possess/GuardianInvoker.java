package com.forsakenblank.omen.mixin.possess;

import net.minecraft.world.entity.monster.Guardian;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Guardian.class)
public interface GuardianInvoker {
	/** The entity ID of who its beam is on, or 0. */
	@Invoker("setActiveAttackTarget")
	void omen$setActiveAttackTarget(int target);
}
