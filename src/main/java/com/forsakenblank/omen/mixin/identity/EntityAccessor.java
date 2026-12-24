package com.forsakenblank.omen.mixin.identity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The numbers of the data that every entity sends to games. */
@Mixin(Entity.class)
public interface EntityAccessor {
	@Accessor("DATA_SHARED_FLAGS_ID")
	static EntityDataAccessor<Byte> omen$sharedFlags() {
		throw new AssertionError();
	}

	@Accessor("DATA_POSE")
	static EntityDataAccessor<Pose> omen$pose() {
		throw new AssertionError();
	}
}
