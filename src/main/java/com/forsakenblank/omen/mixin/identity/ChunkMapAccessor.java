package com.forsakenblank.omen.mixin.identity;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;

import net.minecraft.server.level.ChunkMap;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChunkMap.class)
public interface ChunkMapAccessor {
	/** Everything that is shown in games, by entity ID. The values are {@code TrackedEntry}. */
	@Accessor("entityMap")
	Int2ObjectMap<?> omen$getEntityMap();
}
