package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** The name of a Minecraft account. "none" is empty. */
public final class PlayerNameType extends SettingType<String> {
	public static final PlayerNameType INSTANCE = new PlayerNameType();

	private PlayerNameType() {
		super("player_name");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim();

		if (name.isEmpty() || name.equalsIgnoreCase(ShownNameType.NONE)) {
			return "";
		}

		if (!OnlineNames.isValid(name)) {
			throw this.refuse(text);
		}

		return name;
	}

	@Override
	public String format(String value) {
		return value.isEmpty() ? ShownNameType.NONE : value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.player_name", "the name of a player, who does not have to be online, or none");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(Stream.concat(Stream.of(ShownNameType.NONE), OnlineNames.get()), builder);
	}
}
