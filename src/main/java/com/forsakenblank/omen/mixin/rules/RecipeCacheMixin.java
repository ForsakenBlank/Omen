package com.forsakenblank.omen.mixin.rules;

import com.forsakenblank.omen.core.OmenServer;

import java.lang.ref.WeakReference;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.RecipeCache;
import net.minecraft.world.item.crafting.RecipeManager;

import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeCache.class)
abstract class RecipeCacheMixin {
	@Shadow
	private WeakReference<@Nullable RecipeManager> cachedRecipeManager;

	@Unique
	private int omen$version;

	/** Crafters remember what they made. Minecraft starts over when it thinks that all recipes were loaded again. */
	@Inject(method = "validateRecipeManager", at = @At("HEAD"))
	private void omen$followRules(ServerLevel level, CallbackInfo callback) {
		OmenServer omen = OmenServer.get();

		if (omen != null && omen.recipes.version() != this.omen$version) {
			this.omen$version = omen.recipes.version();
			this.cachedRecipeManager = new WeakReference<>(null);
		}
	}
}
