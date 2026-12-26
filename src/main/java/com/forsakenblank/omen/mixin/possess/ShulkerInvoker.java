package com.forsakenblank.omen.mixin.possess;

import net.minecraft.world.entity.monster.Shulker;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Shulker.class)
public interface ShulkerInvoker {
	/** How far it is open, from 0 to 100. */
	@Invoker("setRawPeekAmount")
	void omen$setRawPeekAmount(int amount);
}
