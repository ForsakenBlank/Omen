package com.forsakenblank.omen.mixin.possess;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.monster.Slime;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Slime.class)
public interface SlimeInvoker {
	@Invoker("getJumpSound")
	SoundEvent omen$getJumpSound();
}
