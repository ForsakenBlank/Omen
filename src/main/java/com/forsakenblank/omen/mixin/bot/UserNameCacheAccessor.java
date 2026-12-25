package com.forsakenblank.omen.mixin.bot;

import java.util.Map;

import net.minecraft.server.players.CachedUserNameToIdResolver;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CachedUserNameToIdResolver.class)
public interface UserNameCacheAccessor {
	/** Everyone who was here, by their name in lower case. Asking the cache itself for a name can ask Mojang too. */
	@Accessor("profilesByName")
	Map<String, ?> omen$names();
}
