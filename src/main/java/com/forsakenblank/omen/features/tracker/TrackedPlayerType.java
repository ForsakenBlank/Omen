package com.forsakenblank.omen.features.tracker;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The name of a player who is online. Names that admins made up can have other characters too. */
final class TrackedPlayerType extends SettingType<String> {
	static final TrackedPlayerType INSTANCE = new TrackedPlayerType();

	private TrackedPlayerType() {
		super("tracked_player");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim();

		if (name.isEmpty()) {
			throw this.refuse(text);
		}

		return name;
	}

	@Override
	public String format(String value) {
		return value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.tracked_player", "the name of a player who is online");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(OnlineNames.get(), builder);
	}
}
