package com.forsakenblank.omen.mixin.identity;

import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.Mob;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Mob.class)
public interface MobInvoker {
	@Invoker("populateDefaultEquipmentSlots")
	void omen$populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty);
}
