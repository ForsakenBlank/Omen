package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

/** A recipe, typed as its Minecraft ID. Data packs can change which ones there are, so a saved one that is gone is kept. */
public final class RecipeIdType extends SettingType<Identifier> {
	public static final RecipeIdType INSTANCE = new RecipeIdType();

	private RecipeIdType() {
		super("recipe");
	}

	@Override
	public Identifier parse(String text) throws RefusedException {
		Identifier id = Identifier.tryParse(text.trim().toLowerCase(Locale.ROOT));

		if (id == null) {
			throw this.refuse(text);
		}

		OmenServer omen = OmenServer.ifOnThread();

		// One that is in the list already can always be typed, so that it can be taken out after its data pack is gone.
		if (omen != null && omen.server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isEmpty() && !omen.recipes.isListed(id)) {
			throw this.refuse(text);
		}

		return id;
	}

	@Override
	public String format(Identifier value) {
		return value.toString();
	}

	@Override
	public Component describe() {
		return Text.tr("type.recipe", "the ID of a recipe, such as minecraft:golden_apple");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		OmenServer omen = OmenServer.ifOnThread();
		return omen == null
			? builder.buildFuture()
			: SharedSuggestionProvider.suggestResource(omen.server.getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier()), builder);
	}
}
