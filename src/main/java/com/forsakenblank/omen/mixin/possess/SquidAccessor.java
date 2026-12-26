package com.forsakenblank.omen.mixin.possess;

import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Squid.class)
public interface SquidAccessor {
	/** The speed that it gives itself again and again. */
	@Accessor("movementVector")
	void omen$setMovementVector(Vec3 speed);

	@Invoker("spawnInk")
	void omen$spawnInk();
}
