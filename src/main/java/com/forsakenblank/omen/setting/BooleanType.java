package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public final class BooleanType extends SettingType<Boolean> {
	public static final BooleanType INSTANCE = new BooleanType();

	private BooleanType() {
		super("boolean");
	}

	@Override
	public Boolean parse(String text) throws RefusedException {
		return switch (text.trim().toLowerCase(Locale.ROOT)) {
			case "on", "true", "yes" -> true;
			case "off", "false", "no" -> false;
			default -> throw this.refuse(text);
		};
	}

	@Override
	public String format(Boolean value) {
		return value ? "on" : "off";
	}

	@Override
	public Component describe() {
		return Text.tr("type.boolean", "on or off");
	}

	@Override
	public JsonElement toJson(Boolean value) {
		return new JsonPrimitive(value);
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of("on", "off"), builder);
	}
}
