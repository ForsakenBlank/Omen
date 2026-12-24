package com.forsakenblank.omen.mixin.magnet;

import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.item.ItemEntity;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
	/** Who threw it. Also known when they are not online. */
	@Accessor("thrower")
	@Nullable EntityReference<Entity> omen$getThrower();

	/** The only one who can pick it up, or null when everyone can. */
	@Accessor("target")
	@Nullable UUID omen$getTarget();
}
