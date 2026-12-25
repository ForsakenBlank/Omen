package com.forsakenblank.omen.mixin.items;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CustomData.class)
public interface CustomDataAccessor {
	/** Must not be changed. */
	@Accessor("tag")
	CompoundTag omen$tag();
}
