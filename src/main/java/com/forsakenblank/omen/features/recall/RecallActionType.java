package com.forsakenblank.omen.features.recall;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Typed as {@code set} or as {@code with} and a player. */
final class RecallActionType extends SettingType<RecallAction> {
	static final RecallActionType INSTANCE = new RecallActionType();
	private static final String SET = "set";
	private static final String WITH = "with";

	private RecallActionType() {
		super("recall_action");
	}

	@Override
	public RecallAction parse(String text) throws RefusedException {
		String[] parts = text.trim().split("\\s+", 2);
		String word = parts[0].toLowerCase(Locale.ROOT);

		if (word.equals(SET) && parts.length == 1) {
			return new RecallAction.Set();
		}

		if (word.equals(WITH) && parts.length == 2) {
			return new RecallAction.With(parts[1]);
		}

		throw this.refuse(text);
	}

	@Override
	public String format(RecallAction value) {
		return switch (value) {
			case RecallAction.Set set -> SET;
			case RecallAction.With with -> WITH + " " + with.name();
		};
	}

	@Override
	public Component describe() {
		return Text.tr("type.recall_action", "set, or with and a player name");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		String typed = builder.getRemainingLowerCase();

		if (typed.startsWith(WITH + " ")) {
			return SharedSuggestionProvider.suggest(OnlineNames.get(), builder.createOffset(builder.getStart() + WITH.length() + 1));
		}

		return SharedSuggestionProvider.suggest(List.of(SET, WITH), builder);
	}
}
