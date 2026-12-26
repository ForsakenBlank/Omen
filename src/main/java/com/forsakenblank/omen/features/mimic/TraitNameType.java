package com.forsakenblank.omen.features.mimic;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.feature.Trait;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The ID of a trait. */
final class TraitNameType extends SettingType<String> {
	static final TraitNameType INSTANCE = new TraitNameType();

	private TraitNameType() {
		super("trait_name");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String id = text.trim().toLowerCase(Locale.ROOT);

		if (!(FeatureRegistry.get(id) instanceof Trait)) {
			throw this.refuse(text);
		}

		return id;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.trait_name", "the ID of a trait, such as dash");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(FeatureRegistry.all().stream().filter(Trait.class::isInstance).map(feature -> feature.id()), builder);
	}
}
