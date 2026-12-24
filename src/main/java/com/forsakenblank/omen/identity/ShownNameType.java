package com.forsakenblank.omen.identity;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/** A name for a player that anyone can make up. "none" is empty, and means their own name. */
final class ShownNameType extends SettingType<String> {
	static final ShownNameType INSTANCE = new ShownNameType();
	static final String NONE = "none";

	private ShownNameType() {
		super("shown_name");
	}

	@Override
	public String parse(String text) throws RefusedException {
		String name = text.trim();

		if (name.isEmpty() || name.equalsIgnoreCase(NONE)) {
			return "";
		}

		if (name.length() > Persona.MAX_NAME_LENGTH || !name.equals(StringUtil.filterText(name))) {
			throw this.refuse(text);
		}

		return name;
	}

	@Override
	public String format(String value) {
		return value.isEmpty() ? NONE : value;
	}

	@Override
	public Component describe() {
		return Text.tr("type.shown_name", "a name of at most %s characters, or none for their own name", Persona.MAX_NAME_LENGTH);
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of(NONE), builder);
	}
}
