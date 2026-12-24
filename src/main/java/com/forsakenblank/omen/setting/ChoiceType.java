package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public final class ChoiceType<E extends Enum<E> & Choice> extends SettingType<E> {
	public final List<E> choices;

	public ChoiceType(Class<E> type) {
		super("choice");
		this.choices = List.of(type.getEnumConstants());
	}

	@Override
	public E parse(String text) throws RefusedException {
		for (E choice : this.choices) {
			if (choice.id().equalsIgnoreCase(text.trim())) {
				return choice;
			}
		}

		throw this.refuse(text);
	}

	@Override
	public String format(E value) {
		return value.id();
	}

	@Override
	public Component describe() {
		return Text.tr("type.choice", "one of: %s", this.choices.stream().map(Choice::id).collect(Collectors.joining(", ")));
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(this.choices.stream().map(Choice::id), builder);
	}
}
