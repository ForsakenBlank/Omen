package com.forsakenblank.omen.features.disguise;

import net.minecraft.world.entity.EntityType;

import org.jspecify.annotations.Nullable;

/** What someone wants to look like: a mob, or the player with this name. Exactly one of them is there. */
record DisguiseTarget(@Nullable EntityType<?> mob, @Nullable String player) {
}
