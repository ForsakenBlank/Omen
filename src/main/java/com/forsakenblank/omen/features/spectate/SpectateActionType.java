package com.forsakenblank.omen.features.spectate;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Typed as the name of a player, or as {@code next}, {@code previous}, {@code list} or {@code stop}. */
public final class SpectateActionType extends SettingType<SpectateAction> {
	static final SpectateActionType INSTANCE = new SpectateActionType();

	public static final String NEXT = "next";
	public static final String PREVIOUS = "previous";
	public static final String STOP = "stop";
	private static final String LIST = "list";
	/** Goes before a name that could be one of the other words. */
	private static final String WATCH = "watch";

	private SpectateActionType() {
		super("spectate_action");
	}

	/** What to type to watch this player, whatever they are called. */
	public static String watch(String name) {
		return WATCH + " " + name;
	}

	@Override
	public SpectateAction parse(String text) throws RefusedException {
		String typed = text.trim();
		String[] parts = typed.split("\\s+", 2);

		if (typed.isEmpty()) {
			throw this.refuse(text);
		}

		return switch (typed.toLowerCase(Locale.ROOT)) {
			case NEXT -> new SpectateAction.Turn(1);
			case PREVIOUS -> new SpectateAction.Turn(-1);
			case LIST -> new SpectateAction.ShowAll();
			case STOP -> new SpectateAction.Stop();
			default -> new SpectateAction.Watch(parts.length > 1 && parts[0].equalsIgnoreCase(WATCH) ? parts[1] : typed);
		};
	}

	@Override
	public String format(SpectateAction value) {
		return switch (value) {
			case SpectateAction.Watch watch -> watch(watch.name());
			case SpectateAction.Turn turn -> turn.step() > 0 ? NEXT : PREVIOUS;
			case SpectateAction.ShowAll all -> LIST;
			case SpectateAction.Stop stop -> STOP;
		};
	}

	@Override
	public Component describe() {
		return Text.tr("type.spectate_action", "the name of a player, next, previous, list or stop");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return suggest(builder, OnlineNames.get());
	}

	static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, Stream<String> names) {
		return SharedSuggestionProvider.suggest(Stream.concat(names, List.of(NEXT, PREVIOUS, LIST, STOP).stream()), builder);
	}
}
