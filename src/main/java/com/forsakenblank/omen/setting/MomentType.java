package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.OmenServer;
import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A date and time such as "2026-01-31 18:00", or "in 2h" for a time from now, or "none". Always on the clock of the server. */
public final class MomentType extends SettingType<Moment> {
	public static final MomentType INSTANCE = new MomentType();
	private static final String NONE = "none";
	private static final String FROM_NOW = "in ";
	private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
	private static final DateTimeFormatter EXACT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
	private static final DurationType WAIT = DurationType.upToDays(3650);

	private MomentType() {
		super("moment");
	}

	@Override
	public Moment parse(String text) throws RefusedException {
		String clean = text.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");

		if (clean.isEmpty() || clean.equals(NONE)) {
			return Moment.NONE;
		}

		if (clean.startsWith(FROM_NOW)) {
			long wait = WAIT.parse(clean.substring(FROM_NOW.length()));

			// The clock of a player's own game can be another one, so it stays like it was typed until it is on the server.
			return OmenServer.ifOnThread() == null
				? new Moment(null, Math.max(1, wait))
				: Moment.at(LocalDateTime.now().plus(Duration.ofMillis(wait)).truncatedTo(ChronoUnit.SECONDS));
		}

		// Only a date is the start of that day.
		String full = clean.matches("\\d{4}-\\d{2}-\\d{2}") ? clean + " 00:00" : clean;

		for (DateTimeFormatter format : List.of(FORMAT, EXACT)) {
			try {
				return Moment.at(LocalDateTime.parse(full, format));
			} catch (DateTimeException e) {
				// Tries the next one.
			}
		}

		throw this.refuse(text);
	}

	@Override
	public String format(Moment value) {
		if (value.time() == null) {
			return value.fromNow() == 0 ? NONE : FROM_NOW + DurationType.text(value.fromNow());
		}

		return (value.time().getSecond() == 0 ? FORMAT : EXACT).format(value.time());
	}

	@Override
	public Component describe() {
		return Text.tr("type.moment", "a date and time on the clock of the server such as 2026-01-31 18:00, a time from now such as \"in 2h\", or none");
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of(NONE, "in 10m", "in 1h", "in 1d"), builder);
	}
}
