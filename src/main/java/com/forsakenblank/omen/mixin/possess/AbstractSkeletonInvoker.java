package com.forsakenblank.omen.mixin.possess;

import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractSkeleton.class)
public interface AbstractSkeletonInvoker {
	/** Some kinds of skeletons have arrows with an effect. */
	@Invoker("getArrow")
	AbstractArrow omen$getArrow(ItemStack arrows, float power, @Nullable ItemStack bow);
}
