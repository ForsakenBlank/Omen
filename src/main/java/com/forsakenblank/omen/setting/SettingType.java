package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.network.chat.Component;

/** How the value of a setting is typed, checked, saved and shown. {@code format} always gives text that {@code parse} accepts. */
public abstract class SettingType<T> {
	/** The longest value that is sent to players, in characters. */
	public static final int MAX_TEXT = 1 << 18;

	private final String id;

	protected SettingType(String id) {
		this.id = id;
	}

	/** Tells the UI which widget to use. */
	public final String id() {
		return this.id;
	}

	/** Reads and checks a typed value, including its limits. */
	public abstract T parse(String text) throws RefusedException;

	public abstract String format(T value);

	/** What can be filled in, such as "a whole number from 1 to 10". */
	public abstract Component describe();

	public JsonElement toJson(T value) {
		return new JsonPrimitive(this.format(value));
	}

	public T fromJson(JsonElement json) throws RefusedException {
		if (!json.isJsonPrimitive()) {
			throw this.refuse(json.toString());
		}

		return this.parse(json.getAsString());
	}

	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return builder.buildFuture();
	}

	protected final RefusedException refuse(String text) {
		return new RefusedException(Text.tr("setting.wrong_value", "\"%s\" does not work here. It must be %s.", text, this.describe()));
	}
}
