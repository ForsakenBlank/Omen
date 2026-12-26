package com.forsakenblank.omen.mixin.possess;

import net.minecraft.world.entity.monster.Ravager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Ravager.class)
public interface RavagerAccessor {
	/** Counts down while it roars. */
	@Accessor("roarTick")
	void omen$setRoarTick(int ticks);
}
