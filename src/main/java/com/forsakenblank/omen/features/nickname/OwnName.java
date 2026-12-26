package com.forsakenblank.omen.features.nickname;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.identity.Persona;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A nickname or the name of an account that somebody types for themselves. {@code reset} is empty, and means their own. */
final class OwnName extends SettingType<String> {
	private static final String RESET = "reset";
	private static final int SHORTEST_NICKNAME = 3;
	static final OwnName NICKNAME = new OwnName("nickname", SHORTEST_NICKNAME);
	static final OwnName ACCOUNT = new OwnName("account", 1);

	private final int shortest;
	private final Pattern valid;

	private OwnName(String id, int shortest) {
		super(id);
		this.shortest = shortest;
		this.valid = Pattern.compile("[A-Za-z0-9_]{" + shortest + "," + Persona.MAX_NAME_LENGTH + "}");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim();

		if (name.equalsIgnoreCase(RESET)) {
			return "";
		}

		if (!this.valid.matcher(name).matches()) {
			throw this.refuse(text);
		}

		return name;
	}

	@Override
	public String format(String value) {
		return value.isEmpty() ? RESET : value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.own_name", "%s to %s letters from a to z, numbers and _, or reset", this.shortest, Persona.MAX_NAME_LENGTH);
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of(RESET), builder);
	}
}
