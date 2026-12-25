package com.forsakenblank.omen.items;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.feature.Ability;
import com.forsakenblank.omen.feature.Feature;
import com.forsakenblank.omen.feature.FeatureRegistry;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** An ability, typed as its ID. */
public final class AbilityType extends SettingType<Ability> {
	public static final AbilityType INSTANCE = new AbilityType();

	private AbilityType() {
		super("ability");
	}

	public static Stream<Ability> all() {
		return FeatureRegistry.all().stream().filter(Ability.class::isInstance).map(Ability.class::cast);
	}

	@Override
	public Ability parse(String text) throws RefusedException {
		if (FeatureRegistry.get(text.trim().toLowerCase(Locale.ROOT)) instanceof Ability ability) {
			return ability;
		}

		throw this.refuse(text);
	}

	@Override
	public String format(Ability value) {
		return value.id();
	}

	@Override
	public Component describe() {
		return Text.tr("type.ability", "an ability such as blink");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(all().map(Feature::id), builder);
	}
}
