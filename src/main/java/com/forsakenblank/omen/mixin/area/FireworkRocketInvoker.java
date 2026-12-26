package com.forsakenblank.omen.mixin.area;

import java.util.List;

import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.component.FireworkExplosion;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FireworkRocketEntity.class)
public interface FireworkRocketInvoker {
	@Invoker("isAttachedToEntity")
	boolean omen$isAttachedToEntity();

	@Invoker("getExplosions")
	List<FireworkExplosion> omen$getExplosions();
}
