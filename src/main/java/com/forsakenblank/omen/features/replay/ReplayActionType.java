package com.forsakenblank.omen.features.replay;

import com.forsakenblank.omen.core.OnlineNames;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;
import com.forsakenblank.omen.setting.SettingType;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** Typed as the name of a player, or as {@code list} or {@code stop}. */
public final class ReplayActionType extends SettingType<ReplayAction> {
	static final ReplayActionType INSTANCE = new ReplayActionType();

	public static final String STOP = "stop";
	private static final String LIST = "list";
	/** Goes before a name that could be one of the other words. */
	private static final String WATCH = "watch";

	private ReplayActionType() {
		super("replay_action");
	}

	/** What to type to watch the last death of this player, whatever they are called. */
	public static String watch(String name) {
		return WATCH + " " + name;
	}

	@Override
	public ReplayAction parse(String text) throws RefusedException {
		String typed = text.trim();
		String[] parts = typed.split("\\s+", 2);

		if (typed.isEmpty()) {
			throw this.refuse(text);
		}

		return switch (typed.toLowerCase(Locale.ROOT)) {
			case LIST -> new ReplayAction.ShowAll();
			case STOP -> new ReplayAction.Stop();
			default -> new ReplayAction.Watch(parts.length > 1 && parts[0].equalsIgnoreCase(WATCH) ? parts[1] : typed);
		};
	}

	@Override
	public String format(ReplayAction value) {
		return switch (value) {
			case ReplayAction.Watch watch -> watch(watch.name());
			case ReplayAction.ShowAll all -> LIST;
			case ReplayAction.Stop stop -> STOP;
		};
	}

	@Override
	public Component describe() {
		return Text.tr("type.replay_action", "the name of a player, list or stop");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return suggest(builder, OnlineNames.get());
	}

	static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder, Stream<String> names) {
		return SharedSuggestionProvider.suggest(Stream.concat(names, Stream.of(LIST, STOP)), builder);
	}
}
