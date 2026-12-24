package com.forsakenblank.omen.setting;

import com.forsakenblank.omen.core.RefusedException;
import com.forsakenblank.omen.core.Text;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

/** A length of time in milliseconds, typed as "10s", "1m30s" or "2h". A number without a unit is seconds. */
public final class DurationType extends SettingType<Long> {
	private static final Pattern WHOLE = Pattern.compile("(\\d{1,9}(ms|s|m|h|d))+");
	private static final Pattern PART = Pattern.compile("(\\d{1,9})(ms|s|m|h|d)");

	public final long min;
	public final long max;

	public DurationType(long min, long max) {
		super("duration");
		this.min = min;
		this.max = max;
	}

	/** Any time from nothing up to a number of days. */
	public static DurationType upToDays(int days) {
		return new DurationType(0, TimeUnit.DAYS.toMillis(days));
	}

	@Override
	public Long parse(String text) throws RefusedException {
		String clean = text.toLowerCase(Locale.ROOT).replace(" ", "");
		long total = 0;

		if (clean.matches("\\d{1,9}")) {
			total = TimeUnit.SECONDS.toMillis(Long.parseLong(clean));
		} else if (WHOLE.matcher(clean).matches()) {
			Matcher part = PART.matcher(clean);

			while (part.find()) {
				total += Long.parseLong(part.group(1)) * unit(part.group(2));
			}
		} else {
			throw this.refuse(text);
		}

		if (total < this.min || total > this.max) {
			throw this.refuse(text);
		}

		return total;
	}

	private static long unit(String unit) {
		return switch (unit) {
			case "ms" -> 1;
			case "s" -> TimeUnit.SECONDS.toMillis(1);
			case "m" -> TimeUnit.MINUTES.toMillis(1);
			case "h" -> TimeUnit.HOURS.toMillis(1);
			default -> TimeUnit.DAYS.toMillis(1);
		};
	}

	@Override
	public String format(Long value) {
		return text(value);
	}

	/** Writes a time such as 1m30s. */
	public static String text(long milliseconds) {
		if (milliseconds == 0) {
			return "0s";
		}

		StringBuilder text = new StringBuilder();
		long left = milliseconds;

		for (String unit : List.of("d", "h", "m", "s", "ms")) {
			long amount = left / unit(unit);

			if (amount > 0) {
				text.append(amount).append(unit);
				left -= amount * unit(unit);
			}
		}

		return text.toString();
	}

	/** Writes a time that is left, rounded up to whole seconds. */
	public static String secondsLeft(long milliseconds) {
		return text(TimeUnit.SECONDS.toMillis((milliseconds + 999) / 1000));
	}

	@Override
	public Component describe() {
		return Text.tr("type.duration", "a time from %s to %s, such as 10s or 1m30s", text(this.min), text(this.max));
	}

	@Override
	public CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder) {
		return SharedSuggestionProvider.suggest(List.of("0s", "10s", "30s", "1m", "5m", "1h"), builder);
	}
}
